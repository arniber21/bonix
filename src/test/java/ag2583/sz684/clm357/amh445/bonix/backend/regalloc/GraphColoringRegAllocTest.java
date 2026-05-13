package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;

import org.junit.jupiter.api.Test;

import java.util.List;

class GraphColoringRegAllocTest {

    private static Operand.Temp t(String n) { return new Operand.Temp(n); }
    private static Operand.Imm i(long v) { return new Operand.Imm(v); }
    private static Operand.Reg r(X86Register x) { return new Operand.Reg(x); }

    private static Instruction.Op add(Operand.Temp dst, Operand src) {
        var uses = new java.util.ArrayList<Operand.Temp>();
        uses.add(dst);
        if (src instanceof Operand.Temp s) uses.add(s);
        return new Instruction.Op(OpCode.ADD, List.of(dst, src),
                List.of(dst), List.copyOf(uses));
    }

    /// Toy 2-color config so tests can deterministically force coalescing
    /// and spilling on tiny instruction lists.
    private static RegAllocConfig twoColors() {
        return RegAllocConfig.of(2, List.of(X86Register.RAX, X86Register.RBX));
    }

    /// Assert no abstract Temp operands remain anywhere in the output.
    private static void assertFullyAllocated(List<Instruction> insns) {
        for (Instruction insn : insns) {
            switch (insn) {
                case Instruction.Mov mov -> {
                    assertThat(mov.dst()).isNotInstanceOf(Operand.Temp.class);
                    assertThat(mov.src()).isNotInstanceOf(Operand.Temp.class);
                }
                case Instruction.Op op -> {
                    for (Operand o : op.operands()) {
                        assertThat(o).isNotInstanceOf(Operand.Temp.class);
                    }
                }
                case Instruction.Jump jmp ->
                        assertThat(jmp.target()).isNotInstanceOf(Operand.Temp.class);
                default -> {}
            }
        }
    }

    @Test
    void emptyInputProducesEmptyOutput() {
        var alloc = new GraphColoringRegAlloc(twoColors());
        var result = alloc.allocate(List.of());
        assertThat(result.instructions()).isEmpty();
        assertThat(result.frameSize()).isEqualTo(0);
    }

    @Test
    void noTemps_returnsInputUnchanged_modulo_selfMoveElision() {
        var alloc = new GraphColoringRegAlloc(twoColors());
        var insns = List.<Instruction>of(
                new Instruction.Mov(r(X86Register.RAX), i(5)));
        var result = alloc.allocate(insns);
        assertThat(result.instructions()).hasSize(1);
        assertThat(result.frameSize()).isEqualTo(0);
    }

    @Test
    void singleTempColored() {
        var alloc = new GraphColoringRegAlloc(twoColors());
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(5)),
                new Instruction.Mov(r(X86Register.RAX), t("a")));
        var result = alloc.allocate(insns);
        assertFullyAllocated(result.instructions());
        // No actual spills → frame size 0.
        assertThat(result.frameSize()).isEqualTo(0);
    }

    @Test
    void twoConflictingTempsAreColoredDifferently_withK2() {
        var alloc = new GraphColoringRegAlloc(twoColors());
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(1)),
                new Instruction.Mov(t("b"), i(2)),
                add(t("a"), t("b")),
                new Instruction.Mov(r(X86Register.RAX), t("a")));
        var result = alloc.allocate(insns);
        assertFullyAllocated(result.instructions());
        assertThat(result.frameSize()).isEqualTo(0);
    }

    @Test
    void threeMutuallyLiveTempsForceSpill_withK2() {
        // a, b, c all live simultaneously across an op → at least one must
        // spill when K=2. Construct this by making each used after its def
        // around a common point.
        var alloc = new GraphColoringRegAlloc(twoColors());
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(1)),
                new Instruction.Mov(t("b"), i(2)),
                new Instruction.Mov(t("c"), i(3)),
                add(t("a"), t("b")),
                add(t("a"), t("c")),
                new Instruction.Mov(r(X86Register.RAX), t("a")));
        var result = alloc.allocate(insns);
        assertFullyAllocated(result.instructions());
        // At least 1 stack slot was needed.
        assertThat(result.frameSize()).isGreaterThanOrEqualTo(16);
    }

    @Test
    void coalesceNonConflictingMove_eliminatesIt() {
        // mov a, 5
        // mov b, a    <- t1 is dead immediately after; coalesce candidate
        // mov rax, b
        var alloc = new GraphColoringRegAlloc(twoColors());
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(5)),
                new Instruction.Mov(t("b"), t("a")),
                new Instruction.Mov(r(X86Register.RAX), t("b")));
        var result = alloc.allocate(insns);
        assertFullyAllocated(result.instructions());

        // After coalesce, the mov b, a should be elided OR collapsed to
        // a self-move that gets dropped — total instruction count drops.
        assertThat(result.instructions().size()).isLessThanOrEqualTo(2);
    }

    @Test
    void selfMoveIsElided() {
        // After register allocation, a `mov rax, rax` should be dropped.
        var alloc = new GraphColoringRegAlloc(twoColors());
        var insns = List.<Instruction>of(
                new Instruction.Mov(r(X86Register.RAX), r(X86Register.RAX)));
        var result = alloc.allocate(insns);
        assertThat(result.instructions()).isEmpty();
    }

    @Test
    void manyTempsForceIteratedSpill_convergesAndProducesValidOutput() {
        // 6 mutually live temps with K = 2 must force at least 4 to spill,
        // and likely a second iteration of the outer loop.
        var alloc = new GraphColoringRegAlloc(twoColors());
        var insns = new java.util.ArrayList<Instruction>();
        for (int k = 0; k < 6; k++) insns.add(new Instruction.Mov(t("v" + k), i(k)));
        // Make them all live simultaneously by feeding into chained adds.
        insns.add(add(t("v0"), t("v1")));
        insns.add(add(t("v0"), t("v2")));
        insns.add(add(t("v0"), t("v3")));
        insns.add(add(t("v0"), t("v4")));
        insns.add(add(t("v0"), t("v5")));
        insns.add(new Instruction.Mov(r(X86Register.RAX), t("v0")));
        var result = alloc.allocate(insns);
        assertFullyAllocated(result.instructions());
        assertThat(result.frameSize()).isGreaterThan(0);
        assertThat(result.frameSize() % 16).isZero();
    }

    @Test
    void allocatorIsDeterministic_sameInputProducesSameOutput() {
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(1)),
                new Instruction.Mov(t("b"), t("a")),
                new Instruction.Mov(r(X86Register.RAX), t("b")));
        var r1 = new GraphColoringRegAlloc(twoColors()).allocate(insns);
        var r2 = new GraphColoringRegAlloc(twoColors()).allocate(insns);
        assertThat(r1.instructions().toString()).isEqualTo(r2.instructions().toString());
        assertThat(r1.frameSize()).isEqualTo(r2.frameSize());
    }

    @Test
    void tryAllocate_returnsOkOnSuccess() {
        var alloc = new GraphColoringRegAlloc(twoColors());
        var result = alloc.tryAllocate(List.of());
        assertThat(result).isInstanceOf(
                ag2583.sz684.clm357.amh445.util.Result.Ok.class);
    }

    @Test
    void frameSizeIs16ByteAligned() {
        // Force a single spill → frame should round up to 16.
        var alloc = new GraphColoringRegAlloc(twoColors());
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(1)),
                new Instruction.Mov(t("b"), i(2)),
                new Instruction.Mov(t("c"), i(3)),
                add(t("a"), t("b")),
                add(t("a"), t("c")),
                new Instruction.Mov(r(X86Register.RAX), t("a")));
        var result = alloc.allocate(insns);
        assertThat(result.frameSize() % 16).isZero();
    }

    // ── Callee-saved register allocation ────────────────────────────────

    @Test
    void leafTempColorsToCallerSaved_withDefaultConfig() {
        // No call → temp `a` doesn't interfere with any caller-saved phys
        // reg, so the bias picks a caller-saved color (RAX is preferred
        // because it's first in the allocatable list).
        var alloc = new GraphColoringRegAlloc();
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(5)),
                new Instruction.Mov(r(X86Register.RAX), t("a")));
        var result = alloc.allocate(insns);
        assertThat(result.usedCalleeSaved()).isEmpty();
    }

    @Test
    void acrossCallTempColorsToCalleeSaved_withDefaultConfig() {
        // The call clobbers all caller-saveds, so `a` must color to a
        // callee-saved (or spill). With K=14, a CSR is available so no
        // spill is needed.
        var alloc = new GraphColoringRegAlloc();
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(5)),
                new Instruction.Jump(OpCode.CALL,
                        new Operand.Label("_foo"), List.of()),
                new Instruction.Mov(r(X86Register.RAX), t("a")));
        var result = alloc.allocate(insns);

        // The mov rax, <color-of-a> reveals the color picked.
        Instruction.Mov movRaxA = (Instruction.Mov) result.instructions()
                .get(result.instructions().size() - 1);
        var aColor = ((Operand.Reg) movRaxA.src()).reg();
        assertThat(X86Register.CALLEE_SAVED).contains(aColor);
        assertThat(result.usedCalleeSaved()).contains(aColor);
        assertThat(result.frameSize()).isZero();   // no spill
    }

    @Test
    void usedCalleeSavedIsEmptyWhenNoTempCrossesCall() {
        var alloc = new GraphColoringRegAlloc();
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(1)),
                new Instruction.Mov(t("b"), i(2)),
                add(t("a"), t("b")),
                new Instruction.Mov(r(X86Register.RAX), t("a")));
        var result = alloc.allocate(insns);
        assertThat(result.usedCalleeSaved()).isEmpty();
    }
}
