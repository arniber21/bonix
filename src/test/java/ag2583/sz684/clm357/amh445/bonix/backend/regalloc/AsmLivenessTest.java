package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;

import org.junit.jupiter.api.Test;

import java.util.List;

/// Liveness analysis correctness on hand-written abstract assembly. The
/// tests cover: linear flow, branches, joins, self-loops, dead defs, and
/// the two-address `add t, x` pattern.
class AsmLivenessTest {

    private static Operand.Temp t(String n) { return new Operand.Temp(n); }
    private static Operand.Imm i(long v) { return new Operand.Imm(v); }
    private static Operand.Reg r(X86Register x) { return new Operand.Reg(x); }

    /// Helper: an `add t, src` op whose def AND use list both contain `t`
    /// and uses also contains `src` (if it's a temp).
    private static Instruction.Op add(Operand.Temp dst, Operand src) {
        var uses = new java.util.ArrayList<Operand.Temp>();
        uses.add(dst);
        if (src instanceof Operand.Temp s) uses.add(s);
        return new Instruction.Op(OpCode.ADD, List.of(dst, src),
                List.of(dst), List.copyOf(uses));
    }

    @Test
    void singleMovDeadDef_liveOutEmpty() {
        var insns = List.<Instruction>of(new Instruction.Mov(t("a"), i(5)));
        var live = AsmLiveness.analyze(insns);
        assertThat(live.in(0)).isEmpty();
        assertThat(live.out(0)).isEmpty();
    }

    @Test
    void linearChain_liveTempPropagatesBackward() {
        // mov a, 5
        // mov b, a
        // (b is dead after; but a is live after insn 0 because used in insn 1)
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(5)),
                new Instruction.Mov(t("b"), t("a")));
        var live = AsmLiveness.analyze(insns);
        assertThat(live.out(0)).containsExactlyInAnyOrder(t("a"));
        assertThat(live.in(1)).containsExactlyInAnyOrder(t("a"));
        assertThat(live.out(1)).isEmpty();
    }

    @Test
    void deadDef_overwrittenBeforeUse_notLive() {
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(7)),
                new Instruction.Mov(t("a"), i(8)),
                new Instruction.Mov(t("b"), t("a")));
        var live = AsmLiveness.analyze(insns);
        // The first def of "a" is dead — its liveOut after insn 0 should
        // not include "a" because insn 1 overwrites before any use.
        assertThat(live.out(0)).doesNotContain(t("a"));
        assertThat(live.out(1)).containsExactly(t("a"));
    }

    @Test
    void twoAddressAdd_makesDestLiveBackward() {
        // mov a, 1
        // add a, b   -- a is both def and use; b is use
        // mov rax, a
        var insns = List.<Instruction>of(
                new Instruction.Mov(t("a"), i(1)),
                add(t("a"), t("b")),
                new Instruction.Mov(r(X86Register.RAX), t("a")));
        var live = AsmLiveness.analyze(insns);
        assertThat(live.in(1)).containsExactlyInAnyOrder(t("a"), t("b"));
        assertThat(live.out(0)).contains(t("a"));
    }

    @Test
    void branchingControlFlow_joinUnion() {
        // L0: cmp eax, 0
        //     je L_then
        //     mov c, 1
        //     jmp L_join
        // L_then: mov c, 2
        // L_join: mov rax, c
        var insns = List.<Instruction>of(
                new Instruction.Op(OpCode.CMP, List.of(r(X86Register.RAX), i(0)),
                        List.of(), List.of()),
                new Instruction.Jump(OpCode.JE, new Operand.Label("L_then"),
                        List.of("L_then")),
                new Instruction.Mov(t("c"), i(1)),
                new Instruction.Jump("L_join"),
                new Instruction.Label("L_then"),
                new Instruction.Mov(t("c"), i(2)),
                new Instruction.Label("L_join"),
                new Instruction.Mov(r(X86Register.RAX), t("c")));
        var live = AsmLiveness.analyze(insns);
        // At L_join entry, c must be live (used by the final mov).
        // Find the index of L_join's mov.
        int joinMovIdx = -1;
        for (int k = 0; k < insns.size(); k++) {
            if (insns.get(k) instanceof Instruction.Mov m
                    && m.dst() instanceof Operand.Reg) {
                joinMovIdx = k;
            }
        }
        assertThat(live.in(joinMovIdx)).contains(t("c"));
    }

    @Test
    void selfLoop_keepsTempsLive() {
        // L: add a, b
        //    jmp L
        var insns = List.<Instruction>of(
                new Instruction.Label("L"),
                add(t("a"), t("b")),
                new Instruction.Jump("L"));
        var live = AsmLiveness.analyze(insns);
        // a and b are live across the loop body forever.
        assertThat(live.in(1)).containsExactlyInAnyOrder(t("a"), t("b"));
        assertThat(live.out(1)).containsExactlyInAnyOrder(t("a"), t("b"));
    }

    @Test
    void liveSetsContainOnlyTempsNotPhysRegs() {
        var insns = List.<Instruction>of(
                new Instruction.Mov(r(X86Register.RDI), t("arg")),
                new Instruction.Mov(t("y"), r(X86Register.RAX)));
        var live = AsmLiveness.analyze(insns);
        for (var s : live.liveIn()) {
            for (var e : s) {
                assertThat(e).isInstanceOf(Operand.Temp.class);
            }
        }
    }
}
