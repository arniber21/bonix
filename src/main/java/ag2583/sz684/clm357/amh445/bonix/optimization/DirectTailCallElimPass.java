package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Jump;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Label;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Mov;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Op;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.ParCopy;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import java.util.ArrayList;
import java.util.List;

/// Direct (cross-function) tail-call elimination at the machine level.
/// Rewrites the pattern
///
///     CALL target
///     [optional Mov captures of return regs]
///     LEAVE
///     RET
///
/// into
///
///     LEAVE
///     JMP target
///
/// dropping the captures (the function never returns this iteration's
/// value, so they're dead by definition).
///
/// **Conservative scope** — only fires when the call has no stack-passed
/// args. Detected by scanning backward from the CALL to the previous
/// `Label` (or instruction-list start); if any `PUSH` or RSP-modifying
/// arithmetic appears, we skip — those would need their stack slots
/// re-laid-out beneath the callee's frame to satisfy SystemV ABI, which
/// this minimal pass doesn't do. Fully-register-arg (≤ 6 args) calls are
/// the common case; multi-return (> 2) calls also push, so they're
/// excluded by the same guard.
///
/// Runs **post-register-allocation** so the only intervening operations
/// between CALL and LEAVE are register-level moves of return values; that
///'s also when the assembly emitter expands `LEAVE` into the
/// callee-saved-restore + actual `leave` sequence — keeping this peephole
/// purely syntactic on the instruction stream.
public final class DirectTailCallElimPass implements MachineFunctionPass {

    @Override
    public String name() {
        return "direct-tail-call-elim";
    }

    @Override
    public PassResult<MachineFunction> run(MachineFunction function,
        AnalysisManager<MachineFunction> analyses) {
        List<Instruction> in = function.instructions();
        List<Instruction> out = new ArrayList<>(in.size());
        boolean changed = false;

        int i = 0;
        while (i < in.size()) {
            Instruction insn = in.get(i);
            if (insn instanceof Jump j && j.opcode() == OpCode.CALL
                && noStackArgsBefore(in, i, out.size())
                && tailFollows(in, i)) {
                int next = nextNonMovIndex(in, i + 1);
                // Replace CALL...LEAVE...RET with LEAVE; JMP target.
                out.add(new Op(OpCode.LEAVE, List.of(), List.of(), List.of()));
                out.add(new Jump(OpCode.JMP, j.target(), List.of()));
                // Skip past CALL, captures, LEAVE, RET.
                i = next + 2;
                changed = true;
                continue;
            }
            out.add(insn);
            i++;
        }

        if (!changed) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(
            function.withInstructions(List.copyOf(out)),
            PreservedAnalyses.none());
    }

    /// Scans forward from after CALL, skipping register-only `Mov`
    /// instructions (return-value captures) but **not** stores into memory.
    /// A `Mov` with a memory destination is a side-effecting store that
    /// would be lost if we collapsed CALL+stores+LEAVE+RET into LEAVE+JMP,
    /// which is exactly the bug that caused record constructors to return
    /// uninitialized memory.
    private static int nextNonMovIndex(List<Instruction> in, int from) {
        int p = from;
        while (p < in.size()
            && in.get(p) instanceof Mov m
            && !(m.dst() instanceof Operand.Mem)) {
            p++;
        }
        return p;
    }

    /// True iff after the CALL at `callIdx`, the next non-Mov instructions
    /// are exactly `LEAVE` then `RET`.
    private static boolean tailFollows(List<Instruction> in, int callIdx) {
        int p = nextNonMovIndex(in, callIdx + 1);
        if (p + 1 >= in.size()) return false;
        if (!(in.get(p) instanceof Op leave
            && leave.opcode() == OpCode.LEAVE)) return false;
        if (!(in.get(p + 1) instanceof Op ret
            && ret.opcode() == OpCode.RET)) return false;
        return true;
    }

    /// True iff between the previous `Label`/start and the CALL at
    /// `callIdx` there are no `PUSH` instructions and no `SUB rsp, _` or
    /// `ADD rsp, _` arithmetic — i.e. this call doesn't pass args on the
    /// stack and doesn't use a multi-return buffer that needed an explicit
    /// stack carve-out.
    private static boolean noStackArgsBefore(List<Instruction> in,
        int callIdx, int outSize) {
        // Output emitted up to this point. We have to consult both the
        // already-rewritten output and the input up to callIdx, in case a
        // prior tail-call rewrite changed things — but since rewrites only
        // collapse a CALL+LEAVE+RET sequence at the call point, anything
        // before this point is unchanged.
        for (int k = callIdx - 1; k >= 0; k--) {
            Instruction p = in.get(k);
            if (p instanceof Label) return true;
            if (p instanceof Op op) {
                if (op.opcode() == OpCode.PUSH) return false;
                if (touchesRsp(op)) return false;
            }
            if (p instanceof Jump || p instanceof ParCopy) {
                // ParCopy is the arg-register parallel copy; safe.
                // A jump between us and the previous label means we
                // entered this block from elsewhere — we'd have hit a
                // label by now if so, so this shouldn't happen, but
                // bail conservatively.
                if (p instanceof Jump) return false;
            }
        }
        // No earlier label seen; we're in the very first stretch of the
        // function, before any explicit label. Treat as safe.
        return true;
    }

    private static boolean touchesRsp(Op op) {
        if (op.opcode() != OpCode.SUB && op.opcode() != OpCode.ADD) {
            return false;
        }
        if (op.operands().isEmpty()) return false;
        return op.operands().get(0) instanceof
            ag2583.sz684.clm357.amh445.bonix.backend.Operand.Reg r
            && r.reg() == ag2583.sz684.clm357.amh445.bonix.backend.Operand
                .X86Register.RSP;
    }
}
