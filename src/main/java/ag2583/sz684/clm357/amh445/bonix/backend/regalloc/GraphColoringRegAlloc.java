package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.backend.RegAlloc;
import ag2583.sz684.clm357.amh445.util.Result;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Briggs-style graph-coloring register allocator with iterated move
/// coalescing (Appel, *Modern Compiler Implementation*, ch. 11).
///
/// ### Pipeline (one outer iteration)
/// 1. **Liveness**: per-instruction live-temp sets via [AsmLiveness].
/// 2. **Build**: interference graph + move worklist via [InterferenceGraph]
///    and [MoveSet].
/// 3. **Make worklists**: split temps into simplify (low-degree, non-move),
///    freeze (low-degree, move-related), and spill (high-degree).
/// 4. **Main loop**: while any worklist is non-empty, do exactly one of
///    simplify, coalesce, freeze, select-spill.
/// 5. **Assign colors**: pop the select stack and color each node, picking
///    a color not used by any neighbor; if none exists, mark for actual
///    spilling.
/// 6. If actual spills exist, [SpillRewriter] inserts loads/stores, then
///    we iterate. Otherwise, rewrite operands with assigned colors and
///    drop self-moves.
public final class GraphColoringRegAlloc implements RegAlloc {

    private final RegAllocConfig cfg;

    public GraphColoringRegAlloc() { this(RegAllocConfig.defaultConfig()); }
    public GraphColoringRegAlloc(RegAllocConfig cfg) { this.cfg = cfg; }

    /// Adapter to the [RegAlloc] interface. Internally calls
    /// [#tryAllocate] and surfaces a programmer-visible failure via the
    /// single throw at this boundary if the algorithm fails to converge.
    /// Internals are exception-free.
    @Override
    public AllocResult allocate(List<Instruction> instructions) {
        Result<AllocResult, RegAllocError> r = tryAllocate(instructions);
        return switch (r) {
            case Result.Ok<AllocResult, RegAllocError> ok -> ok.value();
            case Result.Err<AllocResult, RegAllocError> err ->
                    throw new IllegalStateException(err.error().getMessage());
        };
    }

    /// Failure-typed allocation. Returns `Err` only if the algorithm fails
    /// to converge within a generous safety budget — which would indicate a
    /// bug in the allocator, not a property of the input. By construction
    /// the algorithm terminates; the budget is a defensive bound.
    public Result<AllocResult, RegAllocError> tryAllocate(List<Instruction> instructions) {
        SpillRewriter.SlotAllocator slots = new SpillRewriter.SlotAllocator();
        List<Instruction> current = instructions;
        int safetyBudget = 32;

        while (safetyBudget-- > 0) {
            Pass pass = new Pass(current, cfg);
            pass.run();
            if (!pass.actualSpills.isEmpty()) {
                Set<String> spillNames = new LinkedHashSet<>();
                for (Node n : pass.actualSpills) {
                    if (n instanceof Node.TempNode(String name)) spillNames.add(
                        name);
                }
                SpillRewriter rewriter = new SpillRewriter(slots);
                current = rewriter.rewrite(current, spillNames).instructions();
                continue;
            }
            List<Instruction> finalInsns = applyColoring(current, pass.colorOf,
                    pass.coalescedMoveIndices(), cfg);
            // Count only CSRs assigned to *temp* nodes — the per-color
            // pre-coloring of phys-reg nodes (Pass ctor) seeds colorOf
            // with every allocatable phys reg mapped to itself, so a
            // naive value-scan would always report all 5 CSRs as "used."
            Set<X86Register> usedCsr = new LinkedHashSet<>();
            for (var e : pass.colorOf.entrySet()) {
                if (e.getKey() instanceof Node.TempNode
                        && X86Register.CALLEE_SAVED.contains(e.getValue())) {
                    usedCsr.add(e.getValue());
                }
            }
            return Result.ok(new AllocResult(
                    finalInsns,
                    alignFrame(slots.totalSlots() * 8),
                    usedCsr));
        }
        return Result.err(RegAllocError.of(
                "Register allocator exceeded safety budget (32 outer iterations)"));
    }

    private static int alignFrame(int bytes) {
        if (bytes % 16 == 0) return bytes;
        return ((bytes / 16) + 1) * 16;
    }

    /// Substitute physical registers for temps in operands, drop coalesced
    /// `mov` instructions, and (optionally) drop self-moves like
    /// `mov rax, rax`. By the time we reach this point, every temp has
    /// either been assigned a color or has been actual-spilled and rewritten
    /// in a previous iteration — so [#rewriteOperand] cannot fail by
    /// construction. The single boundary throw inside it documents that
    /// invariant.
    private List<Instruction> applyColoring(
            List<Instruction> insns,
            Map<Node, X86Register> color,
            Set<Integer> dropIndices,
            RegAllocConfig cfg) {
        var out = new ArrayList<Instruction>(insns.size());
        for (int i = 0; i < insns.size(); i++) {
            Instruction insn = insns.get(i);
            // ParCopy instructions are always lowered (never dropped wholesale)
            // because individual pair coalesces share the ParCopy's originalIndex
            // — dropping the whole ParCopy would lose the still-active pairs.
            // Self-moves inside the lowering are filtered there.
            if (insn instanceof Instruction.ParCopy pc) {
                out.addAll(ParCopyLowering.lower(pc, color));
                continue;
            }
            if (dropIndices.contains(i)) continue;
            Instruction r = rewriteInstruction(insn, color);
            if (!(cfg.elideSelfMoves() && isSelfMove(r))) out.add(r);
        }
        return List.copyOf(out);
    }

    private static boolean isSelfMove(Instruction insn) {
        if (!(insn instanceof Instruction.Mov(Operand dst, Operand src))) return false;
        if (!(dst instanceof Operand.Reg(X86Register reg))) return false;
        if (!(src instanceof Operand.Reg(X86Register reg1))) return false;
        return reg == reg1;
    }

    private static Instruction rewriteInstruction(Instruction insn,
                                                  Map<Node, X86Register> color) {
        return switch (insn) {
            case Instruction.Label _, Instruction.Directive _ -> insn;
            case Instruction.Mov mov -> new Instruction.Mov(
                    rewriteOperand(mov.dst(), color),
                    rewriteOperand(mov.src(), color));
            case Instruction.ParCopy _ -> throw new IllegalStateException(
                    "ParCopy should have been lowered before rewriteInstruction");
            case Instruction.Op op -> {
                var newOperands = new ArrayList<Operand>(op.operands().size());
                for (Operand o : op.operands()) newOperands.add(rewriteOperand(o, color));
                // Defs/uses lists are no longer needed post-allocation but we
                // keep them to preserve the record's invariants. Substitute
                // there too in case downstream emitters look at them.
                var newDefs = op.defs(); // physical regs aren't temps; leave empty
                var newUses = op.uses();
                yield new Instruction.Op(op.opcode(), newOperands, List.of(), List.of());
            }
            case Instruction.Jump jmp -> new Instruction.Jump(jmp.opcode(),
                    rewriteOperand(jmp.target(), color), jmp.possibleTargets());
        };
    }

    private static Operand rewriteOperand(Operand o, Map<Node, X86Register> color) {
        return switch (o) {
            case Operand.Temp t -> new Operand.Reg(
                    Maybe.from(color.get(Node.of(t))).orElseThrow(
                            () -> new IllegalStateException("Uncolored temp: " + t.name())));
            case Operand.Mem m -> new Operand.Mem(
                    m.base().then(b -> rewriteOperand(b, color)),
                    m.index().then(i -> rewriteOperand(i, color)),
                    m.scale(), m.displacement());
            case Operand.Reg _, Operand.Imm _, Operand.Label _ -> o;
        };
    }

    // ──────────────────────────────────────────────────────────────────────
    // Per-iteration allocation pass
    // ──────────────────────────────────────────────────────────────────────

    /// Single pass = one Build + one set of worklists + Color. If any temp
    /// fails to color, the corresponding nodes are added to `actualSpills`
    /// and the caller iterates after rewriting the instruction list.
    private static final class Pass {

        final List<Instruction> insns;
        final RegAllocConfig cfg;
        final InterferenceGraph g;
        final MoveSet moves;

        // Worklists.
        final Set<Node> simplifyWorklist = new LinkedHashSet<>();
        final Set<Node> freezeWorklist   = new LinkedHashSet<>();
        final Set<Node> spillWorklist    = new LinkedHashSet<>();

        /// A frame on the select stack: the simplified node and a snapshot
        /// of its neighbors at the moment of removal, used during
        /// [#assignColors].
        private record Frame(Node node, Set<Node> savedNeighbors) {}

        // Coloring outputs.
        final List<Frame> selectStack = new ArrayList<>();
        final Set<Node> selectStackSet = new LinkedHashSet<>();
        final Set<Node> actualSpills  = new LinkedHashSet<>();
        final Map<Node, X86Register> colorOf = new LinkedHashMap<>();

        // For elision of coalesced moves.
        final Set<Integer> coalescedMoveIndices = new LinkedHashSet<>();

        Pass(List<Instruction> insns, RegAllocConfig cfg) {
            this.insns = insns;
            this.cfg = cfg;
            LiveSets live = AsmLiveness.analyze(insns);
            this.g = InterferenceGraph.build(insns, live, cfg);
            this.moves = collectMoves(insns);
            // Pre-colored nodes get their colors immediately.
            for (X86Register r : cfg.allocatable()) colorOf.put(Node.of(r), r);
        }

        Set<Integer> coalescedMoveIndices() { return coalescedMoveIndices; }

        void run() {
            makeWorklists();
            while (true) {
                if (!simplifyWorklist.isEmpty()) simplify();
                else if (!moves.worklistMoves().isEmpty()) coalesce();
                else if (!freezeWorklist.isEmpty()) freeze();
                else if (!spillWorklist.isEmpty()) selectSpill();
                else break;
            }
            assignColors();
        }

        // ── Initial worklist construction ────────────────────────────────

        private void makeWorklists() {
            for (Node n : new LinkedHashSet<>(g.nodes())) {
                if (n.isPrecolored()) continue;
                if (g.degree(n) >= cfg.k()) {
                    spillWorklist.add(n);
                } else if (moves.isMoveRelated(n)) {
                    freezeWorklist.add(n);
                } else {
                    simplifyWorklist.add(n);
                }
            }
        }

        // ── Simplify ─────────────────────────────────────────────────────

        private void simplify() {
            Node n = pop(simplifyWorklist);
            // Snapshot neighbors *before* mutating the graph so assignColors
            // can later reconstruct interference without ever needing to
            // restore the graph.
            Set<Node> snapshot = Set.copyOf(g.neighbors(n));
            pushSelect(n, snapshot);
            for (Node m : new LinkedHashSet<>(snapshot)) {
                decrementDegree(m);
            }
            g.removeNode(n);
        }

        private void decrementDegree(Node m) {
            if (m.isPrecolored()) return;
            if (selectStackSet.contains(m)) return;
            int dBefore = g.degree(m);
            if (dBefore == cfg.k()) {
                // m's degree was = K → after decrement it becomes K-1.
                // Move associated active moves back to worklist.
                enableMovesAround(m);
                spillWorklist.remove(m);
                if (moves.isMoveRelated(m)) freezeWorklist.add(m);
                else simplifyWorklist.add(m);
            }
        }

        private void enableMovesAround(Node n) {
            for (var mov : new ArrayList<>(moves.movesOf(n))) {
                moves.enableMove(mov);
            }
            for (Node nb : g.neighbors(n)) {
                for (var mov : new ArrayList<>(moves.movesOf(nb))) {
                    moves.enableMove(mov);
                }
            }
        }

        // ── Coalesce ─────────────────────────────────────────────────────

        private void coalesce() {
            // Pick an arbitrary candidate move from the worklist.
            MoveSet.Move m = moves.worklistMoves().iterator().next();
            Node x = g.alias(m.dst());
            Node y = g.alias(m.src());

            // If either endpoint is a non-allocatable physical register
            // (RSP, RBP, or any callee-saved reg outside our color pool),
            // refuse to coalesce. Coalescing into RSP/RBP is semantically
            // unsafe because their value mutates over the function; and
            // coalescing into a non-allocatable reg leaves the merged temp
            // without a valid color in [#colorOf]. Treat the move as
            // constrained — a normal rewrite step will still substitute the
            // temp with its assigned color.
            if (isNonAllocatablePhys(x) || isNonAllocatablePhys(y)) {
                moves.markConstrained(m);
                return;
            }

            // Canonicalize: if y is precolored, swap so x is precolored.
            Node u, v;
            if (y.isPrecolored()) { u = y; v = x; } else { u = x; v = y; }

            if (u.equals(v)) {
                moves.markCoalesced(m);
                coalescedMoveIndices.add(m.originalIndex());
                addWorkIfSimplifiable(u);
            } else if (v.isPrecolored() || g.interferes(u, v)) {
                moves.markConstrained(m);
                addWorkIfSimplifiable(u);
                addWorkIfSimplifiable(v);
            } else if (canCoalesce(u, v) && combinable(u, v)) {
                moves.markCoalesced(m);
                coalescedMoveIndices.add(m.originalIndex());
                combine(u, v);
                addWorkIfSimplifiable(u);
            } else {
                moves.markActive(m);
            }
        }

        /// Briggs test: coalescing u and v is safe if the merged node has
        /// fewer than K neighbors of significant degree (≥ K).
        private boolean canCoalesce(Node u, Node v) {
            // Special-case: if u is precolored, fall back to the conservative
            // "all v's neighbors must be ok with u" check (George's test would
            // be sharper here; we approximate by Briggs).
            return g.mergedSignificantDegree(u, v, cfg.k()) < cfg.k();
        }

        /// Verify the live-graph state permits coalescing. Both endpoints
        /// must still be in the graph; neither may be on the select stack.
        /// Without this guard, coalescing into an already-simplified node
        /// would resurrect it via `addEdge`'s computeIfAbsent, leaving the
        /// node both on the select stack and re-attached to the live
        /// graph — a state the snapshot mechanism cannot reconcile.
        private boolean combinable(Node u, Node v) {
            if (!g.nodes().contains(u) || !g.nodes().contains(v)) return false;
            if (selectStackSet.contains(u) || selectStackSet.contains(v)) return false;
            return true;
        }

        private void combine(Node u, Node v) {
            // If either endpoint is no longer in the live graph (already
            // simplified onto the select stack or coalesced under another
            // chain), refuse to merge. Coalescing into a removed node
            // would resurrect it via `addEdge`'s computeIfAbsent and
            // produce a graph state inconsistent with the snapshots
            // captured at simplify time.
            if (!g.nodes().contains(v)) return;
            if (!g.nodes().contains(u)) return;
            if (selectStackSet.contains(u) || selectStackSet.contains(v)) return;
            if (freezeWorklist.contains(v)) freezeWorklist.remove(v);
            else if (spillWorklist.contains(v)) spillWorklist.remove(v);
            else simplifyWorklist.remove(v);
            // Compute new degree by merging.
            g.coalesce(u, v);
            // Move u from freeze to spill if its degree exceeded K.
            if (g.degree(u) >= cfg.k() && freezeWorklist.contains(u)) {
                freezeWorklist.remove(u);
                spillWorklist.add(u);
            }
        }

        private void addWorkIfSimplifiable(Node n) {
            if (n.isPrecolored()) return;
            if (g.degree(n) < cfg.k() && !moves.isMoveRelated(n)) {
                if (freezeWorklist.remove(n)) simplifyWorklist.add(n);
                else if (!simplifyWorklist.contains(n)
                        && !spillWorklist.contains(n)
                        && !selectStackSet.contains(n)
                        && g.nodes().contains(n)) {
                    simplifyWorklist.add(n);
                }
            }
        }

        // ── Freeze ───────────────────────────────────────────────────────

        private void freeze() {
            Node n = pop(freezeWorklist);
            simplifyWorklist.add(n);
            freezeMoves(n);
        }

        private void freezeMoves(Node n) {
            for (var mov : new ArrayList<>(moves.movesOf(n))) {
                Node other;
                Node aliasD = g.alias(mov.dst());
                Node aliasS = g.alias(mov.src());
                if (g.alias(n).equals(aliasD)) other = aliasS;
                else other = aliasD;
                moves.markFrozen(mov);
                if (!other.isPrecolored() && !moves.isMoveRelated(other)
                        && g.degree(other) < cfg.k()
                        && freezeWorklist.remove(other)) {
                    simplifyWorklist.add(other);
                }
            }
        }

        // ── Select Spill ─────────────────────────────────────────────────

        private void selectSpill() {
            // Caller guards `!spillWorklist.isEmpty()`, so the iterator has
            // at least one element. Pick the highest-degree node by walking
            // through with a running best — no sentinels, no throw.
            var it = spillWorklist.iterator();
            Node best = it.next();
            int bestDegree = g.degree(best);
            while (it.hasNext()) {
                Node n = it.next();
                int d = g.degree(n);
                if (d > bestDegree) { bestDegree = d; best = n; }
            }
            spillWorklist.remove(best);
            simplifyWorklist.add(best);
            freezeMoves(best);
        }

        // ── Color assignment ─────────────────────────────────────────────

        private void assignColors() {
            for (int i = selectStack.size() - 1; i >= 0; i--) {
                Frame frame = selectStack.get(i);
                Node n = frame.node();
                Set<X86Register> okColors = new LinkedHashSet<>(cfg.allocatable());
                // Walk the *saved* neighbors (taken before removal). For
                // each, follow the alias chain to its post-coalesce root
                // and exclude its color.
                for (Node w : frame.savedNeighbors()) {
                    Node a = g.alias(w);
                    Maybe.from(colorOf.get(a)).thenDo(okColors::remove);
                }
                if (okColors.isEmpty()) {
                    actualSpills.add(n);
                } else {
                    colorOf.put(n, okColors.iterator().next());
                }
            }
            // Coalesced aliases inherit their root's color. Includes nodes
            // already removed from the live graph during merging.
            for (Node n : new LinkedHashSet<>(g.coalescedNodes())) {
                Node root = g.alias(n);
                Maybe.from(colorOf.get(root)).thenDo(c -> colorOf.put(n, c));
            }
        }

        // ── Misc helpers ─────────────────────────────────────────────────

        private void pushSelect(Node n, Set<Node> savedNeighbors) {
            selectStack.add(new Frame(n, savedNeighbors));
            selectStackSet.add(n);
        }

        private static Node pop(Set<Node> s) {
            Node n = s.iterator().next();
            s.remove(n);
            return n;
        }

        private MoveSet collectMoves(List<Instruction> insns) {
            MoveSet ms = new MoveSet();
            for (int i = 0; i < insns.size(); i++) {
                final int idx = i;
                Instruction insn = insns.get(i);
                if (insn instanceof Instruction.Mov(Operand dst1, Operand src1)) {
                    nodeOf(dst1).thenDo(dst ->
                            nodeOf(src1).thenDo(src ->
                                    ms.addMove(new MoveSet.Move(dst, src, idx))));
                } else if (insn instanceof Instruction.ParCopy pc) {
                    // Each pair of a parallel copy is an independent
                    // coalesce candidate. They share `originalIndex` so
                    // applyColoring can find the ParCopy by index, but
                    // post-coloring lowering does not consult that map —
                    // it lowers based on the resolved colors directly.
                    for (var p : pc.pairs()) {
                        nodeOf(p.dst()).thenDo(dst ->
                                nodeOf(p.src()).thenDo(src ->
                                        ms.addMove(new MoveSet.Move(dst, src, idx))));
                    }
                }
            }
            return ms;
        }

        /// `Maybe.some(node)` for `Temp` and `Reg` operands; `none` otherwise.
        /// `Imm`, `Mem`, and `Label` aren't graph nodes, so a move whose
        /// source or destination is one of those isn't a coalesce candidate.
        /// True iff `n` is a physical register that the allocator does not
        /// own (e.g. RSP, RBP, or callee-saved regs in the current config).
        /// Such nodes appear in `Operand.Reg` operands inside the
        /// instruction stream but should never be merged with temps.
        private boolean isNonAllocatablePhys(Node n) {
            if (!(n instanceof Node.RegNode(X86Register reg))) return false;
            return !cfg.allocatable().contains(reg);
        }

        private static Maybe<Node> nodeOf(Operand o) {
            return switch (o) {
                case Operand.Temp t -> Maybe.some(Node.of(t));
                case Operand.Reg r -> Maybe.some(Node.of(r.reg()));
                case Operand.Imm _, Operand.Mem _, Operand.Label _ -> Maybe.none();
            };
        }
    }
}
