package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Lowers an [Instruction.ParCopy] into a cycle-safe sequence of
/// [Instruction.Mov] / `xchg` instructions, given the post-allocation
/// color map.
///
/// Strategy:
/// 1. Apply coloring to each pair's `dst` and `src`. Pairs whose
///    endpoints both resolve to the same physical register collapse
///    into self-moves and are dropped.
/// 2. Partition the remaining pairs into "register-to-register" pairs
///    (which contribute to the move graph for cycle detection) and
///    "non-reg-to-reg" pairs (mov from imm/mem/label, lower as plain
///    `mov` without cycle concern).
/// 3. Build the reg-to-reg move graph (`dst → src` per pair).
///    Topologically drain leaves first; the residue is a disjoint
///    union of pure cycles. Break each cycle of length n with n − 1
///    `xchg` instructions.
/// 4. Emit non-reg-to-reg pairs at the end (they don't read any
///    register that the cycle-breaking code might have clobbered, so
///    their order relative to the cycle-resolution sequence is
///    interchangeable; we emit them after the chain for stable output).
final class ParCopyLowering {

    private ParCopyLowering() {}

    static List<Instruction> lower(Instruction.ParCopy pc,
                                   Map<Node, X86Register> color) {
        // Resolve each pair's endpoints through coloring.
        List<Instruction.ParCopy.Pair> resolved = new ArrayList<>(pc.pairs().size());
        for (var p : pc.pairs()) {
            Operand dst = rewriteOperand(p.dst(), color);
            Operand src = rewriteOperand(p.src(), color);
            // Drop self-moves.
            if (dst instanceof Operand.Reg dr
                    && src instanceof Operand.Reg sr
                    && dr.reg() == sr.reg()) {
                continue;
            }
            resolved.add(new Instruction.ParCopy.Pair(dst, src));
        }

        // Split into reg↔reg pairs (cycle-graph) and others (literal/mem moves).
        Map<X86Register, X86Register> regToReg = new LinkedHashMap<>();
        List<Instruction.ParCopy.Pair> others = new ArrayList<>();
        for (var p : resolved) {
            if (p.dst() instanceof Operand.Reg dr
                    && p.src() instanceof Operand.Reg sr) {
                regToReg.put(dr.reg(), sr.reg());
            } else {
                others.add(p);
            }
        }

        var emitted = new ArrayList<Instruction>();
        // Topologically drain non-cyclic moves: emit any move whose dst
        // is not still needed as a source by another remaining move.
        boolean progress = true;
        while (progress && !regToReg.isEmpty()) {
            progress = false;
            Set<X86Register> srcs = new LinkedHashSet<>(regToReg.values());
            X86Register pick = null;
            for (var d : regToReg.keySet()) {
                if (!srcs.contains(d)) { pick = d; break; }
            }
            if (pick != null) {
                emitted.add(new Instruction.Mov(
                        new Operand.Reg(pick),
                        new Operand.Reg(regToReg.remove(pick))));
                progress = true;
            }
        }
        // Remainder is a disjoint union of pure cycles. Break each with
        // (n − 1) xchg instructions.
        while (!regToReg.isEmpty()) {
            X86Register first = regToReg.keySet().iterator().next();
            List<X86Register> cycle = new ArrayList<>();
            X86Register cur = first;
            while (true) {
                cycle.add(cur);
                X86Register next = regToReg.get(cur);
                if (next == null || next.equals(first)) break;
                cur = next;
            }
            for (int k = 0; k < cycle.size() - 1; k++) {
                emitted.add(new Instruction.Op(
                        OpCode.XCHG,
                        List.of(new Operand.Reg(cycle.get(k)),
                                new Operand.Reg(cycle.get(k + 1))),
                        List.of(), List.of()));
            }
            for (var c : cycle) regToReg.remove(c);
        }
        // Emit literal-source moves last. Their source operands are
        // immediates / memory loads / labels — independent of the
        // register-shuffle state, so they're order-insensitive relative
        // to the cycle resolution above.
        for (var p : others) {
            emitted.add(new Instruction.Mov(p.dst(), p.src()));
        }
        return emitted;
    }

    private static Operand rewriteOperand(Operand o, Map<Node, X86Register> color) {
        return switch (o) {
            case Operand.Temp t -> new Operand.Reg(
                    Maybe.from(color.get(Node.of(t))).orElseThrow(
                            () -> new IllegalStateException(
                                    "Uncolored temp in ParCopy: " + t.name())));
            case Operand.Mem m -> new Operand.Mem(
                    m.base().then(b -> rewriteOperand(b, color)),
                    m.index().then(i -> rewriteOperand(i, color)),
                    m.scale(), m.displacement());
            case Operand.Reg _, Operand.Imm _, Operand.Label _ -> o;
        };
    }
}
