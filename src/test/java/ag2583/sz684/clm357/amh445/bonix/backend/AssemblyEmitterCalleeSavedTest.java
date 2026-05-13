package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/// Focused unit tests for the [AssemblyEmitter]'s callee-saved-register
/// prologue/epilogue and rbp-displacement shift behavior.
class AssemblyEmitterCalleeSavedTest {

    private static Operand.Reg r(X86Register x) { return new Operand.Reg(x); }

    private static IRCompUnit unitWithFunc(String name) {
        // Body content doesn't matter — only the name appears in emitted asm.
        Map<String, IRFuncDecl> funcs = new LinkedHashMap<>();
        funcs.put(name, new IRFuncDecl(name, new IRSeq(List.of())));
        return new IRCompUnit(name, funcs, List.of(), Map.of());
    }

    private static String emit(IRCompUnit unit, RegAlloc.AllocResult alloc) {
        Map<String, RegAlloc.AllocResult> map = new LinkedHashMap<>();
        map.put(unit.functions().keySet().iterator().next(), alloc);
        return new AssemblyEmitter().emit(unit, map);
    }

    @Test
    void noCalleeSaved_emitsClassicPrologueAndLeave() {
        var unit = unitWithFunc("_foo");
        var alloc = new RegAlloc.AllocResult(
                List.of(new Instruction.Op(OpCode.LEAVE, List.of(),
                        List.of(), List.of())),
                0);
        String asm = emit(unit, alloc);

        assertThat(asm).contains("    push rbp\n    mov rbp, rsp\n");
        // No frame, no CSR saves
        assertThat(asm).doesNotContain("sub rsp,");
        assertThat(asm).doesNotContain("rbx");
        // Epilogue: bare leave (no extra restore movs)
        assertThat(asm).contains("    leave\n");
    }

    @Test
    void singleCalleeSaved_emitsSaveAfterSubRspAndRestoreBeforeLeave() {
        var unit = unitWithFunc("_foo");
        var csrs = new LinkedHashSet<X86Register>();
        csrs.add(X86Register.RBX);

        // Body: one spill access via [rbp - 8] and a LEAVE.
        var spillAccess = new Instruction.Mov(
                r(X86Register.RAX),
                new Operand.Mem(r(X86Register.RBP), -8));
        var leave = new Instruction.Op(OpCode.LEAVE,
                List.of(), List.of(), List.of());

        // frameSize = 8 (one spill slot). totalFrame = 8 + 8 (csr) = 16.
        var alloc = new RegAlloc.AllocResult(
                List.of(spillAccess, leave), 8, csrs);

        String asm = emit(unit, alloc);

        // 1. Prologue reserves room for spill + saved-CSR area, aligned to 16.
        assertThat(asm).contains("    sub rsp, 16\n");

        // 2. Saved-CSR mov lives in the prologue, between sub rsp and the body.
        int subIdx     = asm.indexOf("sub rsp, 16");
        int saveIdx    = asm.indexOf("mov qword ptr [rbp - 8], rbx");
        int spillIdx   = asm.indexOf("mov rax, qword ptr [rbp - 16]");
        int restoreIdx = asm.indexOf("mov rbx, qword ptr [rbp - 8]");
        int leaveIdx   = asm.indexOf("leave");

        assertThat(subIdx).isPositive();
        assertThat(saveIdx).isGreaterThan(subIdx);
        assertThat(spillIdx).isGreaterThan(saveIdx);
        assertThat(restoreIdx).isGreaterThan(spillIdx);
        assertThat(leaveIdx).isGreaterThan(restoreIdx);
    }

    @Test
    void multipleCalleeSaved_orderedByOrdinal() {
        var unit = unitWithFunc("_foo");
        var csrs = new LinkedHashSet<X86Register>();
        // Insert in reverse-ordinal order to verify the emitter sorts.
        csrs.add(X86Register.R14);
        csrs.add(X86Register.RBX);
        csrs.add(X86Register.R12);

        var alloc = new RegAlloc.AllocResult(
                List.of(new Instruction.Op(OpCode.LEAVE,
                        List.of(), List.of(), List.of())),
                0, csrs);

        String asm = emit(unit, alloc);

        // Save order: RBX (slot 1, [rbp-8]), R12 (slot 2, [rbp-16]),
        //             R14 (slot 3, [rbp-24]) — by ordinal ascending.
        int saveRbx = asm.indexOf("mov qword ptr [rbp - 8], rbx");
        int saveR12 = asm.indexOf("mov qword ptr [rbp - 16], r12");
        int saveR14 = asm.indexOf("mov qword ptr [rbp - 24], r14");
        assertThat(saveRbx).isPositive();
        assertThat(saveR12).isGreaterThan(saveRbx);
        assertThat(saveR14).isGreaterThan(saveR12);

        // Restore order: reverse — R14, R12, RBX — before leave.
        int restR14 = asm.indexOf("mov r14, qword ptr [rbp - 24]");
        int restR12 = asm.indexOf("mov r12, qword ptr [rbp - 16]");
        int restRbx = asm.indexOf("mov rbx, qword ptr [rbp - 8]");
        int leaveIdx = asm.indexOf("leave");
        assertThat(restR14).isGreaterThan(saveR14);
        assertThat(restR12).isGreaterThan(restR14);
        assertThat(restRbx).isGreaterThan(restR12);
        assertThat(leaveIdx).isGreaterThan(restRbx);
    }

    @Test
    void positiveRbpDisplacementsAreNotShifted() {
        var unit = unitWithFunc("_foo");
        var csrs = new LinkedHashSet<X86Register>();
        csrs.add(X86Register.RBX);

        // [rbp + 16] is a stack-arg load — must NOT be shifted by the
        // saved-CSR offset.
        var stackArgLoad = new Instruction.Mov(
                r(X86Register.RAX),
                new Operand.Mem(r(X86Register.RBP), 16));
        var leave = new Instruction.Op(OpCode.LEAVE,
                List.of(), List.of(), List.of());

        var alloc = new RegAlloc.AllocResult(
                List.of(stackArgLoad, leave), 0, csrs);

        String asm = emit(unit, alloc);

        assertThat(asm).contains("mov rax, qword ptr [rbp + 16]");
        assertThat(asm).doesNotContain("[rbp + 8]");
        assertThat(asm).doesNotContain("[rbp + 24]");
    }

    @Test
    void totalFrameAlignedTo16WhenCsrsPresent() {
        var unit = unitWithFunc("_foo");
        var csrs = new LinkedHashSet<X86Register>();
        // Three CSRs (24 bytes) + frameSize=8 = 32 → already 16-aligned.
        csrs.add(X86Register.RBX);
        csrs.add(X86Register.R12);
        csrs.add(X86Register.R13);

        var alloc = new RegAlloc.AllocResult(
                List.of(new Instruction.Op(OpCode.LEAVE,
                        List.of(), List.of(), List.of())),
                8, csrs);

        String asm = emit(unit, alloc);
        assertThat(asm).contains("    sub rsp, 32\n");
    }
}
