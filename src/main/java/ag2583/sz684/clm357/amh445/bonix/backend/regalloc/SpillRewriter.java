package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Rewrites an instruction list, inserting loads before uses and stores
/// after defs for every spilled temp. Each occurrence of a spilled temp in
/// an instruction is replaced with a fresh short-lived temp (`t.spill.k`),
/// so the new temps will color trivially on the next allocator iteration.
///
/// Stack slots are assigned to the spilled temps via the supplied
/// [SlotAllocator] (which threads through across allocator iterations so
/// the same temp keeps its slot if respilled).
public final class SpillRewriter {

    /// Allocates 8-byte stack slots for spilled temps. Slot 0 = `[rbp-8]`.
    public static final class SlotAllocator {
        private final Map<String, Integer> slot = new LinkedHashMap<>();
        public int slotFor(String tempName) {
            return slot.computeIfAbsent(tempName, k -> slot.size());
        }
        public int totalSlots() { return slot.size(); }
        public Operand.Mem stackMem(String tempName) {
            int s = slotFor(tempName);
            return new Operand.Mem(new Operand.Reg(X86Register.RBP), -8L * (s + 1));
        }
    }

    public record Result(List<Instruction> instructions, int extraSlots) {}

    private final SlotAllocator slots;
    private int spillCounter = 0;

    public SpillRewriter(SlotAllocator slots) {
        this.slots = slots;
    }

    public Result rewrite(List<Instruction> insns, Set<String> spilledNames) {
        if (spilledNames.isEmpty()) {
            return new Result(insns, 0);
        }
        int slotsBefore = slots.totalSlots();
        var out = new ArrayList<Instruction>(insns.size() + spilledNames.size() * 4);
        for (Instruction insn : insns) {
            rewriteOne(insn, spilledNames, out);
        }
        return new Result(List.copyOf(out), slots.totalSlots() - slotsBefore);
    }

    private void rewriteOne(Instruction insn, Set<String> spilled, List<Instruction> out) {
        switch (insn) {
            case Instruction.Label _, Instruction.Directive _ -> out.add(insn);
            case Instruction.Mov mov -> rewriteMov(mov, spilled, out);
            case Instruction.Op op -> rewriteOp(op, spilled, out);
            case Instruction.Jump jmp -> rewriteJump(jmp, spilled, out);
            case Instruction.ParCopy pc -> rewriteParCopy(pc, spilled, out);
        }
    }

    /// Per-pair rewriting of a parallel copy. Each pair becomes a (possibly
    /// spilled) source-load and destination-store while preserving the
    /// pair's identity within the ParCopy. The result is still a single
    /// `Instruction.ParCopy` so that the register allocator's coloring and
    /// cycle-aware lowering see one parallel-copy primitive.
    private void rewriteParCopy(Instruction.ParCopy pc, Set<String> spilled,
                                List<Instruction> out) {
        var newPairs = new ArrayList<Instruction.ParCopy.Pair>();
        for (var p : pc.pairs()) {
            Operand src = p.src();
            Operand dst = p.dst();
            if (src instanceof Operand.Mem m) src = rewriteMemTemps(m, spilled, out);
            if (dst instanceof Operand.Mem m) dst = rewriteMemTemps(m, spilled, out);
            // Spilled source: load into a fresh temp before the parallel
            // copy executes, so all reads complete before any write.
            if (src instanceof Operand.Temp t && spilled.contains(t.name())) {
                Operand.Temp fresh = freshTemp(t.name());
                out.add(new Instruction.Mov(fresh, slots.stackMem(t.name())));
                src = fresh;
            }
            newPairs.add(new Instruction.ParCopy.Pair(dst, src));
        }
        out.add(new Instruction.ParCopy(newPairs));
        // Spilled destinations: store from each pair's dst to its stack slot
        // *after* the parallel copy executes. The dst is still a temp at
        // this point; coloring will assign it a register, then we store
        // that register's value back to the slot.
        for (var p : pc.pairs()) {
            if (p.dst() instanceof Operand.Temp t && spilled.contains(t.name())) {
                out.add(new Instruction.Mov(slots.stackMem(t.name()),
                        new Operand.Temp(t.name())));
            }
        }
    }

    /// `mov dst, src`. If `dst` is a spilled temp, store result directly to
    /// stack. If `src` is a spilled temp, load via fresh temp first.
    private void rewriteMov(Instruction.Mov mov, Set<String> spilled, List<Instruction> out) {
        Operand src = mov.src();
        Operand dst = mov.dst();

        // Rewrite address temps inside Mem operands first.
        if (src instanceof Operand.Mem m) src = rewriteMemTemps(m, spilled, out);
        if (dst instanceof Operand.Mem m) dst = rewriteMemTemps(m, spilled, out);

        // Source is a spilled temp → load via fresh temp.
        if (src instanceof Operand.Temp t && spilled.contains(t.name())) {
            Operand.Temp fresh = freshTemp(t.name());
            out.add(new Instruction.Mov(fresh, slots.stackMem(t.name())));
            src = fresh;
        }

        // Dest is a spilled temp → store directly to its stack slot.
        if (dst instanceof Operand.Temp t && spilled.contains(t.name())) {
            out.add(new Instruction.Mov(slots.stackMem(t.name()), src));
            return;
        }

        out.add(new Instruction.Mov(dst, src));
    }

    /// General op: load each spilled use, emit the op with fresh temps,
    /// store each spilled def back. Uses & defs may overlap (two-address);
    /// in that case the same fresh temp serves both.
    private void rewriteOp(Instruction.Op op, Set<String> spilled, List<Instruction> out) {
        // Map: spilled-name -> fresh temp (for this single instruction).
        Map<String, Operand.Temp> freshes = new LinkedHashMap<>();
        // Determine which spilled temps appear in uses or defs of this op.
        for (var u : op.uses()) if (spilled.contains(u.name()))
            freshes.computeIfAbsent(u.name(), this::freshTemp);
        for (var d : op.defs()) if (spilled.contains(d.name()))
            freshes.computeIfAbsent(d.name(), this::freshTemp);

        // Collect names also appearing inside Mem operands.
        for (Operand o : op.operands()) {
            if (o instanceof Operand.Mem mem) {
                for (var t : mem.temps()) if (spilled.contains(t.name()))
                    freshes.computeIfAbsent(t.name(), this::freshTemp);
            }
        }

        // Loads before the op for every spilled use.
        for (var u : op.uses()) {
            if (spilled.contains(u.name())) {
                out.add(new Instruction.Mov(freshes.get(u.name()), slots.stackMem(u.name())));
            }
        }
        // Loads for spilled temps used as address bases inside Mem operands.
        // (They appear as `uses` already by virtue of Op.use(), but in case
        // the caller distinguishes them, double-loading is harmless when
        // there are no intervening defs.)

        // Substitute spilled temps in operands.
        var newOperands = new ArrayList<Operand>(op.operands().size());
        for (Operand o : op.operands()) {
            newOperands.add(substituteSpilled(o, freshes));
        }
        // Rebuild defs/uses with fresh temps.
        var newDefs = new ArrayList<Operand.Temp>();
        for (var d : op.defs()) newDefs.add(freshes.getOrDefault(d.name(), d));
        var newUses = new ArrayList<Operand.Temp>();
        for (var u : op.uses()) newUses.add(freshes.getOrDefault(u.name(), u));

        out.add(new Instruction.Op(op.opcode(), newOperands, newDefs, newUses));

        // Stores after the op for every spilled def.
        for (var d : op.defs()) {
            if (spilled.contains(d.name())) {
                out.add(new Instruction.Mov(slots.stackMem(d.name()), freshes.get(d.name())));
            }
        }
    }

    private void rewriteJump(Instruction.Jump jmp, Set<String> spilled, List<Instruction> out) {
        Operand t = jmp.target();
        if (t instanceof Operand.Temp tt && spilled.contains(tt.name())) {
            Operand.Temp fresh = freshTemp(tt.name());
            out.add(new Instruction.Mov(fresh, slots.stackMem(tt.name())));
            out.add(new Instruction.Jump(jmp.opcode(), fresh, jmp.possibleTargets()));
        } else if (t instanceof Operand.Mem m) {
            out.add(new Instruction.Jump(jmp.opcode(),
                    rewriteMemTemps(m, spilled, out), jmp.possibleTargets()));
        } else {
            out.add(jmp);
        }
    }

    /// Replace any spilled-temp references inside a Mem operand with the
    /// fresh temp stand-ins, emitting any necessary loads.
    private Operand.Mem rewriteMemTemps(Operand.Mem mem, Set<String> spilled,
                                        List<Instruction> out) {
        Maybe<Operand> base = mem.base();
        Maybe<Operand> index = mem.index();
        return new Operand.Mem(
                base.then(b -> loadIfSpilled(b, spilled, out)),
                index.then(i -> loadIfSpilled(i, spilled, out)),
                mem.scale(), mem.displacement());
    }

    private Operand loadIfSpilled(Operand o, Set<String> spilled, List<Instruction> out) {
        if (o instanceof Operand.Temp t && spilled.contains(t.name())) {
            Operand.Temp fresh = freshTemp(t.name());
            out.add(new Instruction.Mov(fresh, slots.stackMem(t.name())));
            return fresh;
        }
        return o;
    }

    private Operand substituteSpilled(Operand o, Map<String, Operand.Temp> freshes) {
        return switch (o) {
            case Operand.Temp t -> freshes.getOrDefault(t.name(), t);
            case Operand.Mem m -> new Operand.Mem(
                    m.base().then(b -> substituteSpilled(b, freshes)),
                    m.index().then(i -> substituteSpilled(i, freshes)),
                    m.scale(), m.displacement());
            case Operand.Reg _, Operand.Imm _, Operand.Label _ -> o;
        };
    }

    private Operand.Temp freshTemp(String origName) {
        return new Operand.Temp(origName + ".sp" + (spillCounter++));
    }
}
