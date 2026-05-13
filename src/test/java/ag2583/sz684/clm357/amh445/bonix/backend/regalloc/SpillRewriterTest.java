package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.Scale;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

class SpillRewriterTest {

    private static Operand.Temp t(String n) { return new Operand.Temp(n); }
    private static Operand.Imm i(long v) { return new Operand.Imm(v); }
    private static Operand.Reg r(X86Register x) { return new Operand.Reg(x); }

    @Test
    void emptySpillSet_returnsInputUnchanged() {
        var rewriter = new SpillRewriter(new SpillRewriter.SlotAllocator());
        var insns = List.<Instruction>of(new Instruction.Mov(t("a"), i(5)));
        var result = rewriter.rewrite(insns, Set.of());
        assertThat(result.instructions()).isSameAs(insns);
        assertThat(result.extraSlots()).isZero();
    }

    @Test
    void labelsAndDirectivesPassThrough() {
        var rewriter = new SpillRewriter(new SpillRewriter.SlotAllocator());
        var insns = List.<Instruction>of(
                new Instruction.Label("L1"),
                new Instruction.Directive(".globl foo"),
                new Instruction.Mov(t("a"), i(5)));
        var result = rewriter.rewrite(insns, Set.of("a"));
        // Label and directive remain; the mov-to-spilled-temp becomes
        // mov [stack], 5
        assertThat(result.instructions()).hasSize(3);
        assertThat(result.instructions().get(0)).isInstanceOf(Instruction.Label.class);
        assertThat(result.instructions().get(1)).isInstanceOf(Instruction.Directive.class);
    }

    @Test
    void movToSpilledTemp_storesDirectlyToStack() {
        var rewriter = new SpillRewriter(new SpillRewriter.SlotAllocator());
        var insns = List.<Instruction>of(new Instruction.Mov(t("a"), i(5)));
        var result = rewriter.rewrite(insns, Set.of("a"));
        // Single store: mov [rbp-8], 5
        assertThat(result.instructions()).hasSize(1);
        var only = (Instruction.Mov) result.instructions().get(0);
        assertThat(only.dst()).isInstanceOf(Operand.Mem.class);
        assertThat(only.src()).isEqualTo(i(5));
    }

    @Test
    void movFromSpilledTemp_loadsViaFreshTemp() {
        var rewriter = new SpillRewriter(new SpillRewriter.SlotAllocator());
        var insns = List.<Instruction>of(new Instruction.Mov(r(X86Register.RAX), t("a")));
        var result = rewriter.rewrite(insns, Set.of("a"));
        // Two insns: mov fresh, [rbp-8]; mov rax, fresh
        assertThat(result.instructions()).hasSize(2);
        var load = (Instruction.Mov) result.instructions().get(0);
        var move = (Instruction.Mov) result.instructions().get(1);
        assertThat(load.src()).isInstanceOf(Operand.Mem.class);
        assertThat(load.dst()).isInstanceOf(Operand.Temp.class);
        assertThat(((Operand.Temp) load.dst()).name()).startsWith("a.sp");
        assertThat(move.dst()).isEqualTo(r(X86Register.RAX));
        assertThat(move.src()).isEqualTo(load.dst());
    }

    @Test
    void opWithSpilledTwoAddressTemp_loadsAndStores() {
        // add a, b   where a is spilled (a is both def and use)
        var rewriter = new SpillRewriter(new SpillRewriter.SlotAllocator());
        var op = new Instruction.Op(OpCode.ADD, List.of(t("a"), t("b")),
                List.of(t("a")), List.of(t("a"), t("b")));
        var result = rewriter.rewrite(List.<Instruction>of(op), Set.of("a"));
        // Expect: load a (use), the op, store a (def). b is untouched.
        // Plus possibly an extra load for the use side (separate from def).
        assertThat(result.instructions().size()).isGreaterThanOrEqualTo(3);
        // First insn should be a load from stack into a fresh temp.
        var first = (Instruction.Mov) result.instructions().get(0);
        assertThat(first.src()).isInstanceOf(Operand.Mem.class);
        // Last insn should be a store to stack.
        var last = (Instruction.Mov) result.instructions().get(result.instructions().size() - 1);
        assertThat(last.dst()).isInstanceOf(Operand.Mem.class);
    }

    @Test
    void jumpWithSpilledTempTarget_loadsBeforeJump() {
        // Indirect jump through a spilled temp: jmp t
        var rewriter = new SpillRewriter(new SpillRewriter.SlotAllocator());
        var insns = List.<Instruction>of(
                new Instruction.Jump(OpCode.JMP, t("a"), List.of()));
        var result = rewriter.rewrite(insns, Set.of("a"));
        assertThat(result.instructions()).hasSize(2);
        assertThat(result.instructions().get(0)).isInstanceOf(Instruction.Mov.class);
        var jmp = (Instruction.Jump) result.instructions().get(1);
        assertThat(jmp.target()).isInstanceOf(Operand.Temp.class);
        assertThat(((Operand.Temp) jmp.target()).name()).startsWith("a.sp");
    }

    @Test
    void memOperandInOp_rewritesAddressTempsInsideMem() {
        // mov rax, [a + 8]   where a is spilled
        var mem = new Operand.Mem(Maybe.some(t("a")), Maybe.none(), Scale.X1, 8);
        var op = new Instruction.Op(OpCode.MOV, List.of(r(X86Register.RAX), mem),
                List.of(), List.of(t("a")));
        var rewriter = new SpillRewriter(new SpillRewriter.SlotAllocator());
        var result = rewriter.rewrite(List.<Instruction>of(op), Set.of("a"));
        // Expect a load of `a` into a fresh temp, then the rewritten op
        // whose Mem references the fresh temp instead of `a`.
        assertThat(result.instructions().size()).isGreaterThanOrEqualTo(2);
        var load = (Instruction.Mov) result.instructions().get(0);
        assertThat(load.src()).isInstanceOf(Operand.Mem.class);
    }

    @Test
    void slotAllocator_givesStableSlotsAcrossCalls() {
        var slots = new SpillRewriter.SlotAllocator();
        int s1 = slots.slotFor("a");
        int s2 = slots.slotFor("b");
        int s1Again = slots.slotFor("a");
        assertThat(s1).isEqualTo(s1Again);
        assertThat(s1).isNotEqualTo(s2);
        assertThat(slots.totalSlots()).isEqualTo(2);
    }

    @Test
    void slotAllocator_stackMemUsesNegativeRbpOffsets() {
        var slots = new SpillRewriter.SlotAllocator();
        var mem = slots.stackMem("first");
        assertThat(mem.displacement()).isEqualTo(-8L);
        var mem2 = slots.stackMem("second");
        assertThat(mem2.displacement()).isEqualTo(-16L);
    }
}
