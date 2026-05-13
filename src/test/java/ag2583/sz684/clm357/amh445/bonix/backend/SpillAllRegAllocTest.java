package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;

import org.junit.jupiter.api.Test;

import java.util.List;

class SpillAllRegAllocTest {

    private final SpillAllRegAlloc alloc = new SpillAllRegAlloc();

    private static Operand.Temp temp(String n) { return new Operand.Temp(n); }
    private static Operand.Imm imm(long v) { return new Operand.Imm(v); }
    private static Operand.Reg reg(X86Register r) { return new Operand.Reg(r); }

    @Test
    void emptyInstructionsReturnsEmpty() {
        var result = alloc.allocate(List.of());
        assertThat(result.instructions()).isEmpty();
        assertThat(result.frameSize()).isEqualTo(0);
    }

    @Test
    void singleMovTempToTemp() {
        var insns = List.<Instruction>of(new Instruction.Mov(temp("a"), temp("b")));
        var result = alloc.allocate(insns);
        // Should contain loads/stores, no abstract temps
        assertThat(result.instructions()).isNotEmpty();
        assertNoTemps(result);
    }

    @Test
    void frameSizeAligned16() {
        // 1 temp → 8 bytes → aligned to 16
        var r1 = alloc.allocate(List.<Instruction>of(new Instruction.Mov(temp("a"), imm(5))));
        assertThat(r1.frameSize()).isEqualTo(16);

        // 2 temps → 16 bytes → aligned to 16
        var r2 = alloc.allocate(List.<Instruction>of(new Instruction.Mov(temp("a"), temp("b"))));
        assertThat(r2.frameSize()).isEqualTo(16);

        // 3 temps → 24 bytes → aligned to 32
        var r3 = alloc.allocate(List.<Instruction>of(
                new Instruction.Mov(temp("a"), temp("b")),
                new Instruction.Mov(temp("c"), imm(1))));
        assertThat(r3.frameSize()).isEqualTo(32);
    }

    @Test
    void noTempsNoRewriting() {
        var insns = List.<Instruction>of(new Instruction.Mov(reg(X86Register.RAX), imm(5)));
        var result = alloc.allocate(insns);
        assertThat(result.instructions()).hasSize(1);
        assertThat(result.frameSize()).isEqualTo(0);
    }

    @Test
    void tempInOpOperandLoadedFromStack() {
        var insns = List.<Instruction>of(
                new Instruction.Op(OpCode.ADD, List.of(temp("a"), temp("b")),
                        List.of(temp("a")), List.of(temp("a"), temp("b"))));
        var result = alloc.allocate(insns);
        assertNoTemps(result);
        // Should have load-from-stack before the op and store-back after
        assertThat(result.instructions().size()).isGreaterThan(1);
    }

    @Test
    void tempDefsStoredBack() {
        var insns = List.<Instruction>of(
                new Instruction.Op(OpCode.ADD, List.of(temp("a"), imm(1)),
                        List.of(temp("a")), List.of(temp("a"))));
        var result = alloc.allocate(insns);
        assertNoTemps(result);
        // After the op, the temp's scratch should be stored back to stack
        long movCount = result.instructions().stream()
                .filter(i -> i instanceof Instruction.Mov).count();
        assertThat(movCount).isGreaterThanOrEqualTo(2); // load + store-back
    }

    @Test
    void memOperandWithTempBaseRewritten() {
        var mem = new Operand.Mem(temp("addr"));
        var insns = List.<Instruction>of(new Instruction.Mov(temp("x"), mem));
        var result = alloc.allocate(insns);
        assertNoTemps(result);
    }

    @Test
    void jumpTargetTempRewritten() {
        var insns = List.<Instruction>of(
                new Instruction.Jump(OpCode.JMP, temp("target"), List.of()));
        var result = alloc.allocate(insns);
        assertNoTemps(result);
    }

    @Test
    void labelPassedThrough() {
        var insns = List.<Instruction>of(new Instruction.Label("foo"));
        var result = alloc.allocate(insns);
        assertThat(result.instructions()).hasSize(1);
        assertThat(result.instructions().get(0)).isInstanceOf(Instruction.Label.class);
    }

    @Test
    void directivePassedThrough() {
        var insns = List.<Instruction>of(new Instruction.Directive(".globl _main"));
        var result = alloc.allocate(insns);
        assertThat(result.instructions()).hasSize(1);
        assertThat(result.instructions().get(0)).isInstanceOf(Instruction.Directive.class);
    }

    @Test
    void memToMemRoutedThroughScratch() {
        // Mov from one stack slot to another — needs scratch
        var insns = List.<Instruction>of(new Instruction.Mov(temp("x"), temp("y")));
        var result = alloc.allocate(insns);
        assertNoTemps(result);
        // Should have at least: load y → scratch, store scratch → x's slot
        assertThat(result.instructions().size()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void labelSrcRoutedThroughLea() {
        var insns = List.<Instruction>of(new Instruction.Mov(temp("x"), new Operand.Label("_data")));
        var result = alloc.allocate(insns);
        assertNoTemps(result);
        // Label source should use LEA for RIP-relative loading
        boolean hasLea = result.instructions().stream()
                .anyMatch(i -> i instanceof Instruction.Op op && op.opcode() == OpCode.LEA);
        assertThat(hasLea).isTrue();
    }

    @Test
    void tempSourceToPhysicalRegisterLoadsFromStackOnly() {
        var insns = List.<Instruction>of(new Instruction.Mov(reg(X86Register.RDX), temp("x")));
        var result = alloc.allocate(insns);

        assertNoTemps(result);
        assertThat(result.instructions()).containsExactly(
            new Instruction.Mov(reg(X86Register.RAX),
                new Operand.Mem(reg(X86Register.RBP), -8)),
            new Instruction.Mov(reg(X86Register.RDX), reg(X86Register.RAX))
        );
    }

    @Test
    void storeToMemoryWithLargeImmediateUsesScratchForAddressAndValue() {
        var insns = List.<Instruction>of(
            new Instruction.Mov(new Operand.Mem(temp("addr")), imm(Long.MAX_VALUE)));
        var result = alloc.allocate(insns);

        assertNoTemps(result);
        assertThat(result.instructions()).containsExactly(
            new Instruction.Mov(reg(X86Register.R10),
                new Operand.Mem(reg(X86Register.RBP), -8)),
            new Instruction.Mov(reg(X86Register.RAX), imm(Long.MAX_VALUE)),
            new Instruction.Mov(new Operand.Mem(reg(X86Register.R10)), reg(X86Register.RAX))
        );
    }

    @Test
    void jumpThroughMemoryOperandLoadsBaseAndIndexTemps() {
        var target = new Operand.Mem(
            ag2583.sz684.clm357.amh445.util.maybe.Maybe.some(temp("base")),
            ag2583.sz684.clm357.amh445.util.maybe.Maybe.some(temp("idx")),
            Operand.Scale.X4, 8);
        var insns = List.<Instruction>of(new Instruction.Jump(OpCode.JMP, target, List.of("L1")));
        var result = alloc.allocate(insns);

        assertNoTemps(result);
        assertThat(result.instructions()).containsExactly(
            new Instruction.Mov(reg(X86Register.RAX),
                new Operand.Mem(reg(X86Register.RBP), -8)),
            new Instruction.Mov(reg(X86Register.R11),
                new Operand.Mem(reg(X86Register.RBP), -16)),
            new Instruction.Jump(
                OpCode.JMP,
                new Operand.Mem(
                    ag2583.sz684.clm357.amh445.util.maybe.Maybe.some(reg(X86Register.RAX)),
                    ag2583.sz684.clm357.amh445.util.maybe.Maybe.some(reg(X86Register.R11)),
                    Operand.Scale.X4, 8),
                List.of("L1"))
        );
    }

    private static void assertNoTemps(RegAlloc.AllocResult result) {
        for (Instruction insn : result.instructions()) {
            switch (insn) {
                case Instruction.Mov mov -> {
                    assertThat(mov.dst()).isNotInstanceOf(Operand.Temp.class);
                    assertThat(mov.src()).isNotInstanceOf(Operand.Temp.class);
                    assertNoTempInMem(mov.dst());
                    assertNoTempInMem(mov.src());
                }
                case Instruction.Op op -> {
                    for (var operand : op.operands()) {
                        assertThat(operand).isNotInstanceOf(Operand.Temp.class);
                        assertNoTempInMem(operand);
                    }
                }
                case Instruction.Jump jmp -> {
                    assertThat(jmp.target()).isNotInstanceOf(Operand.Temp.class);
                }
                case Instruction.ParCopy pc -> {
                    for (var p : pc.pairs()) {
                        assertThat(p.dst()).isNotInstanceOf(Operand.Temp.class);
                        assertThat(p.src()).isNotInstanceOf(Operand.Temp.class);
                    }
                }
                case Instruction.Label _, Instruction.Directive _ -> {}
            }
        }
    }

    private static void assertNoTempInMem(Operand op) {
        if (op instanceof Operand.Mem mem) {
            assertThat(mem.temps()).isEmpty();
        }
    }
}
