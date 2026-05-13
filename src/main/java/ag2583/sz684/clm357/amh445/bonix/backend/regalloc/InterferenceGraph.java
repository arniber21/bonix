package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Interference graph used by the graph-coloring register allocator.
///
/// Nodes are [Node]s — either temps or pre-colored physical registers. The
/// graph maintains both an adjacency *set* (`Map<Node, Set<Node>>`) for
/// efficient neighbor iteration and an adjacency *predicate* (a hash-set of
/// canonical edges) for O(1) interference queries.
///
/// Mutating operations support the simplify→select cycle of Briggs:
/// - [#removeNode] hides a node from the graph (decrementing neighbors'
///   degrees). The node and its edges are kept so [#restoreNode] can put it
///   back exactly.
/// - [#coalesce] merges `b` into `a`, redirecting `b`'s neighbor edges to
///   `a` and marking `b` as a coalesced alias of `a`.
public final class InterferenceGraph {

    private record Edge(Node a, Node b) {
        Edge {
            // Canonicalize: lexicographically smaller node first.
            if (a.toString().compareTo(b.toString()) > 0) {
                Node tmp = a; a = b; b = tmp;
            }
        }
    }

    private final Map<Node, Set<Node>> adj = new LinkedHashMap<>();
    private final Set<Edge> edges = new LinkedHashSet<>();

    // Coalesce alias map: alias[b] = a means b has been merged into a.
    private final Map<Node, Node> aliases = new LinkedHashMap<>();

    /// Add a node (idempotent).
    public void addNode(Node n) {
        adj.computeIfAbsent(n, k -> new LinkedHashSet<>());
    }

    /// Add an undirected edge. Self-edges and duplicates are no-ops.
    public void addEdge(Node a, Node b) {
        if (a.equals(b)) return;
        addNode(a);
        addNode(b);
        Edge e = new Edge(a, b);
        if (edges.add(e)) {
            adj.get(a).add(b);
            adj.get(b).add(a);
        }
    }

    public boolean interferes(Node a, Node b) {
        if (a.equals(b)) return false;
        return edges.contains(new Edge(a, b));
    }

    public Set<Node> neighbors(Node n) {
        return adj.getOrDefault(n, Set.of());
    }

    public int degree(Node n) {
        return neighbors(n).size();
    }

    /// All nodes currently visible (not hidden by [#removeNode]).
    public Set<Node> nodes() {
        return adj.keySet();
    }

    /// Hide `n` from the graph: remove it and all incident edges, then
    /// return the snapshot of its neighbors *before* removal. Callers
    /// (the select-stack walker in [GraphColoringRegAlloc]) keep the
    /// snapshot and use it during color assignment, since we never need
    /// to put the node back into the live graph.
    ///
    /// If `n` is not present, returns [Maybe.none] — no throw, no
    /// mutation.
    public Maybe<Set<Node>> removeNode(Node n) {
        return Maybe.from(adj.get(n)).then(current -> {
            Set<Node> saved = Set.copyOf(current);
            for (Node m : saved) {
                adj.get(m).remove(n);
                edges.remove(new Edge(n, m));
            }
            adj.remove(n);
            return saved;
        });
    }

    /// Returns true iff there are no live nodes left in the graph.
    public boolean isEmpty() {
        return adj.isEmpty();
    }

    /// Coalesce node `b` into node `a`. Every edge `(b, x)` becomes `(a, x)`
    /// (skipping `(a, a)` self-edges and duplicates), then `b` is removed
    /// from the graph and `aliases[b] = a` is recorded. Pre-colored `a`
    /// stays pre-colored.
    ///
    /// Idempotent against `b` already absent (e.g., a previous coalesce
    /// or simplify took it out): the call becomes a no-op rather than a
    /// crash. The Pass-level worklist driver should still avoid this
    /// case, but the defensive check makes the operation total.
    public void coalesce(Node a, Node b) {
        if (a.equals(b)) return;
        Maybe<Set<Node>> existing = Maybe.from(adj.get(b));
        if (!existing.isPresent()) return;
        Set<Node> bNeighbors = Set.copyOf(existing.iterator().next());
        for (Node x : bNeighbors) {
            adj.get(x).remove(b);
            edges.remove(new Edge(b, x));
            if (!x.equals(a)) addEdge(a, x);
        }
        adj.remove(b);
        aliases.put(b, a);
    }

    /// Return the canonical (post-coalesce) node for `n`. Walks the alias
    /// chain to its root.
    public Node alias(Node n) {
        Node cur = n;
        while (aliases.containsKey(cur)) cur = aliases.get(cur);
        return cur;
    }

    /// All nodes that have been coalesced into another node. Each key is a
    /// node that was merged in; values are the immediate parent (one alias
    /// step). Use [#alias] to walk to the root.
    public Set<Node> coalescedNodes() {
        return aliases.keySet();
    }

    /// Read-only view of the alias map: entry `(child, parent)` records one
    /// step of coalescing. Useful for debugging.
    public Map<Node, Node> aliasMap() {
        return Map.copyOf(aliases);
    }

    /// Number of neighbors of the merged node `a∪b` whose degree is ≥ K.
    /// Used by the Briggs coalescing test: coalesce only if this count is
    /// less than K, guaranteeing the merged node is K-colorable.
    public int mergedSignificantDegree(Node a, Node b, int k) {
        Set<Node> merged = new LinkedHashSet<>(adj.getOrDefault(a, Set.of()));
        merged.addAll(adj.getOrDefault(b, Set.of()));
        merged.remove(a);
        merged.remove(b);
        int count = 0;
        for (Node n : merged) {
            // A neighbor that's adjacent to both a and b will have its
            // degree decrease by 1 after coalescing — but for the simple
            // Briggs test we just count nodes with degree >= K.
            if (degree(n) >= k) count++;
        }
        return count;
    }

    /// Build an interference graph for an instruction list given the
    /// per-instruction live sets and an allocator config.
    ///
    /// Edges added:
    /// 1. **Pairwise edges among physical registers** that appear at all in
    ///    the instruction list — they are inherently distinct.
    /// 2. For each non-move instruction with `def(d)` and `liveOut(L)`,
    ///    add `(d, l)` for every `l ∈ L \ {d}`.
    /// 3. For each `mov d, s` with both sides as temps, add `(d, l)` for
    ///    `l ∈ liveOut \ {d, s}` — `s` is exempted so the move is a
    ///    coalesce candidate rather than a forced interference.
    /// 4. **Caller-saved clobbering**: at each `call`, every CALLER_SAVED
    ///    physical register interferes with every temp in liveOut.
    /// 5. **Pre-colored hooks**: a `mov rPhys, t` or `mov t, rPhys` adds the
    ///    appropriate edges: the phys reg interferes with everything in
    ///    liveOut on the def side except the source.
    public static InterferenceGraph build(List<Instruction> insns,
                                          LiveSets live,
                                          RegAllocConfig cfg) {
        InterferenceGraph g = new InterferenceGraph();

        // Physical-register nodes are always pre-colored and pairwise distinct.
        List<Node> regNodes = new ArrayList<>();
        for (X86Register r : cfg.allocatable()) regNodes.add(Node.of(r));
        for (Node n : regNodes) g.addNode(n);
        for (int i = 0; i < regNodes.size(); i++) {
            for (int j = i + 1; j < regNodes.size(); j++) {
                g.addEdge(regNodes.get(i), regNodes.get(j));
            }
        }

        // Add nodes for every temp that appears *anywhere* in the
        // instruction stream — including inside `Mem` operands. The Op
        // record's explicit defs/uses lists cover what flows through
        // dataflow, but Mem-base/Mem-index temps are also live and must
        // get nodes so the coloring step can substitute them. (Otherwise
        // we'd hit "Uncolored temp" at applyColoring time.)
        for (Instruction insn : insns) {
            for (var t : insn.def()) g.addNode(Node.of(t));
            for (var t : insn.use()) g.addNode(Node.of(t));
            switch (insn) {
                case Instruction.Op op -> {
                    for (Operand o : op.operands()) {
                        for (var t : o.temps()) g.addNode(Node.of(t));
                    }
                }
                case Instruction.Mov mov -> {
                    for (var t : mov.dst().temps()) g.addNode(Node.of(t));
                    for (var t : mov.src().temps()) g.addNode(Node.of(t));
                }
                case Instruction.ParCopy pc -> {
                    for (var p : pc.pairs()) {
                        for (var t : p.dst().temps()) g.addNode(Node.of(t));
                        for (var t : p.src().temps()) g.addNode(Node.of(t));
                    }
                }
                case Instruction.Jump jmp -> {
                    for (var t : jmp.target().temps()) g.addNode(Node.of(t));
                }
                case Instruction.Label _, Instruction.Directive _ -> {}
            }
        }

        // Walk instructions and add interference edges.
        for (int i = 0; i < insns.size(); i++) {
            Instruction insn = insns.get(i);
            Set<Operand.Temp> out = live.out(i);

            // Caller-saved clobber at calls.
            if (insn instanceof Instruction.Jump j
                    && j.opcode() == Instruction.OpCode.CALL) {
                for (X86Register cs : cfg.callerSaved()) {
                    Node csNode = Node.of(cs);
                    for (Operand.Temp t : out) {
                        g.addEdge(csNode, Node.of(t));
                    }
                }
                continue;
            }

            // ParCopy: each pair contributes the same edges as a single
            // Mov(dst, src), with each pair's source exempted only from
            // its own destination's interferences. All sources are read
            // before any destination is written, so cross-pair edges (e.g.
            // d_i ↔ s_j for i ≠ j) only need to be added when s_j happens
            // to be in liveOut — which is captured by the standard def-loop.
            if (insn instanceof Instruction.ParCopy pc) {
                for (var p : pc.pairs()) {
                    Maybe<Operand.Temp> pairSrc = (p.src() instanceof Operand.Temp t)
                            ? Maybe.some(t) : Maybe.none();
                    Maybe<Node> pairDstReg = (p.dst() instanceof Operand.Reg r)
                            ? Maybe.some(Node.of(r.reg())) : Maybe.none();
                    if (p.dst() instanceof Operand.Temp d) {
                        Node dNode = Node.of(d);
                        for (Operand.Temp l : out) {
                            if (l.equals(d)) continue;
                            if (pairSrc.then(s -> s.equals(l)).orElse(false)) continue;
                            g.addEdge(dNode, Node.of(l));
                        }
                    }
                    pairDstReg.thenDo(dr -> {
                        for (Operand.Temp l : out) {
                            if (pairSrc.then(s -> s.equals(l)).orElse(false)) continue;
                            g.addEdge(dr, Node.of(l));
                        }
                    });
                }
                continue;
            }

            // For mov d,s: exempt s from interference with d (coalesce hint).
            Maybe<Operand.Temp> moveSourceTemp = Maybe.none();
            Maybe<Node> moveDestRegNode = Maybe.none();
            if (insn instanceof Instruction.Mov mov) {
                if (mov.src() instanceof Operand.Temp t) moveSourceTemp = Maybe.some(t);
                if (mov.dst() instanceof Operand.Reg r) moveDestRegNode = Maybe.some(Node.of(r.reg()));
            }
            final Maybe<Operand.Temp> moveSrc = moveSourceTemp;

            // Add edges between defs and liveOut, exempting move source.
            for (Operand.Temp d : insn.def()) {
                Node dNode = Node.of(d);
                for (Operand.Temp l : out) {
                    if (l.equals(d)) continue;
                    if (moveSrc.then(s -> s.equals(l)).orElse(false)) continue;
                    g.addEdge(dNode, Node.of(l));
                }
            }

            // Mov-with-phys-reg dst: phys reg interferes with everything
            // live across except a temp source (which is the coalesce candidate).
            moveDestRegNode.thenDo(dst -> {
                for (Operand.Temp l : out) {
                    if (moveSrc.then(s -> s.equals(l)).orElse(false)) continue;
                    g.addEdge(dst, Node.of(l));
                }
            });
        }

        return g;
    }
}
