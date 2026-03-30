package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRData;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class AssemblyEmitterTest {

    private final AssemblyEmitter emitter = new AssemblyEmitter();

    private static Operand.Reg reg(X86Register r) { return new Operand.Reg(r); }
    private static Operand.Imm imm(long v) { return new Operand.Imm(v); }

    private IRCompUnit emptyCompUnit() {
        return new IRCompUnit("test", Map.of(), List.of(), Map.of());
    }

    private String emitSingle(String funcName, List<Instruction> instrs, int frameSize) {
        var alloc = new RegAlloc.AllocResult(instrs, frameSize);
        var map = new LinkedHashMap<String, RegAlloc.AllocResult>();
        map.put(funcName, alloc);
        return emitter.emit(emptyCompUnit(), map);
    }

    @Test
    void emitsIntelSyntaxHeader() {
        var asm = emitSingle("_f", List.of(), 0);
        assertThat(asm).startsWith(".intel_syntax noprefix\n.text\n");
    }

    @Test
    void emitsFunctionGloblAndLabel() {
        var asm = emitSingle("_f", List.of(), 0);
        assertThat(asm).contains(".globl _f\n");
        assertThat(asm).contains("_f:\n");
    }

    @Test
    void emitsPrologueWithFrameSize() {
        var asm = emitSingle("_f", List.of(), 16);
        assertThat(asm).contains("push rbp");
        assertThat(asm).contains("mov rbp, rsp");
        assertThat(asm).contains("sub rsp, 16");
    }

    @Test
    void emitsPrologueNoSubWhenFrameZero() {
        var asm = emitSingle("_f", List.of(), 0);
        assertThat(asm).contains("push rbp");
        assertThat(asm).contains("mov rbp, rsp");
        assertThat(asm).doesNotContain("sub rsp");
    }

    @Test
    void emitsMovRegImm() {
        var instrs = List.<Instruction>of(new Instruction.Mov(reg(X86Register.RAX), imm(42)));
        var asm = emitSingle("_f", instrs, 0);
        assertThat(asm).contains("mov rax, 42");
    }

    @Test
    void emitsOpWithOperands() {
        var instrs = List.<Instruction>of(new Instruction.Op(
                OpCode.ADD, List.of(reg(X86Register.RAX), reg(X86Register.RBX)),
                List.of(), List.of()));
        var asm = emitSingle("_f", instrs, 0);
        assertThat(asm).contains("add rax, rbx");
    }

    @Test
    void emitsLabel() {
        var instrs = List.<Instruction>of(new Instruction.Label("my_label"));
        var asm = emitSingle("_f", instrs, 0);
        assertThat(asm).contains("my_label:");
    }

    @Test
    void emitsJump() {
        var instrs = List.<Instruction>of(new Instruction.Jump("target_label"));
        var asm = emitSingle("_f", instrs, 0);
        assertThat(asm).contains("jmp target_label");
    }

    @Test
    void emitsMemOperand() {
        var mem = new Operand.Mem(reg(X86Register.RBP), -8);
        var instrs = List.<Instruction>of(new Instruction.Mov(reg(X86Register.RAX), mem));
        var asm = emitSingle("_f", instrs, 0);
        assertThat(asm).contains("qword ptr [rbp - 8]");
    }

    @Test
    void emitsMemOperandWithIndexAndScale() {
        var mem = new Operand.Mem(
                ag2583.sz684.clm357.amh445.util.maybe.Maybe.some(reg(X86Register.RAX)),
                ag2583.sz684.clm357.amh445.util.maybe.Maybe.some(reg(X86Register.RCX)),
                Operand.Scale.X8, 16);
        var instrs = List.<Instruction>of(new Instruction.Mov(reg(X86Register.RDX), mem));
        var asm = emitSingle("_f", instrs, 0);
        assertThat(asm).contains("qword ptr [rax + rcx*8 + 16]");
    }

    @Test
    void emitsSetccByteReg() {
        var instrs = List.<Instruction>of(
                new Instruction.Op(OpCode.SETE, List.of(reg(X86Register.RAX)),
                        List.of(), List.of()),
                new Instruction.Op(OpCode.MOVZX, List.of(reg(X86Register.RAX), reg(X86Register.RAX)),
                        List.of(), List.of()));
        var asm = emitSingle("_f", instrs, 0);
        assertThat(asm).contains("sete al");
        assertThat(asm).contains("movzx rax, al");
    }

    @Test
    void emitsLeaRipRelative() {
        var instrs = List.<Instruction>of(
                new Instruction.Op(OpCode.LEA,
                        List.of(reg(X86Register.RAX), new Operand.Label("_data")),
                        List.of(), List.of()));
        var asm = emitSingle("_f", instrs, 0);
        assertThat(asm).contains("lea rax, [rip + _data]");
    }

    @Test
    void emitsDataSection() {
        var dataMap = new LinkedHashMap<String, IRData>();
        dataMap.put("_data", new IRData("_data", new long[]{42}));
        var compUnit = new IRCompUnit("test", Map.of(), List.of(), dataMap);
        var alloc = new RegAlloc.AllocResult(List.of(), 0);
        var map = new LinkedHashMap<String, RegAlloc.AllocResult>();
        map.put("_f", alloc);
        var asm = emitter.emit(compUnit, map);
        assertThat(asm).contains(".data");
        assertThat(asm).contains(".align 8");
        assertThat(asm).contains("_data:");
        assertThat(asm).contains(".quad 42");
    }

    @Test
    void noDataSectionWhenEmpty() {
        var asm = emitSingle("_f", List.of(), 0);
        assertThat(asm).doesNotContain(".data");
    }
}
