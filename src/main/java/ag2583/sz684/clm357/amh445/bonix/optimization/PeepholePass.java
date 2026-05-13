package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Jump;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Label;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Mov;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Op;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.Imm;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.Reg;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.Temp;
import java.util.ArrayList;
import java.util.List;

/// Machine-level peephole optimizer. Runs a forward sweep over the
/// instruction list, applying flag-safe rewrites and dropping no-op
/// instructions. Iterates to fixed-point.
///
/// Patterns covered:
/// - Mov-elimination: `mov R, R` → drop (post-coalescer cleanup).
/// - Strength reduction: `imul R, 2^k` → `shl R, k`.
/// - Compare-test folding: `cmp R, 0` → `test R, R` (shorter encoding,
///   identical SF/ZF for the next Jcc).
/// - Jump-to-fallthrough: unconditional `jmp L` immediately followed by
///   `L:` → drop the jump.
public final class PeepholePass implements MachineFunctionPass {

    @Override
    public String name() {
        return "peephole";
    }

    @Override
    public PassResult<MachineFunction> run(MachineFunction function,
        AnalysisManager<MachineFunction> analyses) {
        List<Instruction> current = function.instructions();
        boolean anyChange = false;
        while (true) {
            Round r = sweep(current);
            current = r.instructions();
            anyChange |= r.changed();
            if (!r.changed()) {
                break;
            }
        }
        if (!anyChange) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(function.withInstructions(current),
            PreservedAnalyses.none());
    }

    private record Round(List<Instruction> instructions, boolean changed) {

    }

    private static Round sweep(List<Instruction> input) {
        List<Instruction> out = new ArrayList<>(input.size());
        boolean changed = false;
        int i = 0;
        while (i < input.size()) {
            Instruction insn = input.get(i);

            // Pattern: jmp L ; L:  →  drop the jmp.
            if (insn instanceof Jump j && j.opcode() == OpCode.JMP
                && i + 1 < input.size()
                && input.get(i + 1) instanceof Label nextLabel
                && j.target() instanceof Operand.Label tgt
                && tgt.name().equals(nextLabel.name())) {
                changed = true;
                i++; // skip the jump; keep the label on next iteration
                continue;
            }

            // Pattern: mov X, X  →  drop.
            if (insn instanceof Mov mov && sameOperand(mov.dst(), mov.src())) {
                changed = true;
                i++;
                continue;
            }

            // Pattern: imul R, 2^k  →  shl R, k.
            if (insn instanceof Op op && op.opcode() == OpCode.IMUL
                && op.operands().size() == 2
                && op.operands().get(1) instanceof Imm(long n)
                && isPositivePowerOfTwo(n)) {
                int k = Long.numberOfTrailingZeros(n);
                Operand dst = op.operands().get(0);
                out.add(new Op(OpCode.SHL,
                    List.of(dst, new Imm(k)), op.defs(), op.uses()));
                changed = true;
                i++;
                continue;
            }

            // Pattern: cmp R, 0  →  test R, R (same SF/ZF, shorter encoding).
            if (insn instanceof Op op && op.opcode() == OpCode.CMP
                && op.operands().size() == 2
                && op.operands().get(1) instanceof Imm(long zero)
                && zero == 0L) {
                Operand r = op.operands().get(0);
                out.add(new Op(OpCode.TEST, List.of(r, r),
                    op.defs(), op.uses()));
                changed = true;
                i++;
                continue;
            }

            out.add(insn);
            i++;
        }
        return new Round(List.copyOf(out), changed);
    }

    private static boolean sameOperand(Operand a, Operand b) {
        if (a instanceof Reg(var ra) && b instanceof Reg(var rb)) {
            return ra == rb;
        }
        if (a instanceof Temp(String an) && b instanceof Temp(String bn)) {
            return an.equals(bn);
        }
        return false;
    }

    private static boolean isPositivePowerOfTwo(long n) {
        return n > 0 && (n & (n - 1)) == 0;
    }
}
