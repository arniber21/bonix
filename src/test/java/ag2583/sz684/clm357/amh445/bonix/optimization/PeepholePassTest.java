package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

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
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import java.util.List;
import org.junit.jupiter.api.Test;

class PeepholePassTest {

    private final PeepholePass pass = new PeepholePass();

    private PassResult<MachineFunction> run(Instruction... insns) {
        var fn = new MachineFunction("test", List.of(insns));
        return pass.run(fn, new AnalysisManager<>(fn));
    }

    @Test
    void dropsSelfMoveBetweenSameTemps() {
        var t = new Temp("t1");
        var result = run(new Mov(t, t));
        assertThat(result.changed()).isTrue();
        assertThat(result.result().instructions()).isEmpty();
    }

    @Test
    void dropsSelfMoveBetweenSameRegs() {
        var rax = new Reg(X86Register.RAX);
        var result = run(new Mov(rax, rax));
        assertThat(result.changed()).isTrue();
        assertThat(result.result().instructions()).isEmpty();
    }

    @Test
    void keepsMoveBetweenDifferentRegs() {
        var rax = new Reg(X86Register.RAX);
        var rbx = new Reg(X86Register.RBX);
        var result = run(new Mov(rax, rbx));
        assertThat(result.changed()).isFalse();
        assertThat(result.result().instructions()).hasSize(1);
    }

    @Test
    void rewritesImulByPowerOfTwoToShl() {
        var t = new Temp("t1");
        var imul = new Op(OpCode.IMUL, List.of(t, new Imm(8)),
            List.of(t), List.of(t));
        var result = run(imul);
        assertThat(result.changed()).isTrue();
        var rewritten = result.result().instructions().get(0);
        assertThat(rewritten).isInstanceOf(Op.class);
        var op = (Op) rewritten;
        assertThat(op.opcode()).isEqualTo(OpCode.SHL);
        assertThat(op.operands().get(1)).isEqualTo(new Imm(3));
    }

    @Test
    void leavesImulByNonPowerOfTwoAlone() {
        var t = new Temp("t1");
        var imul = new Op(OpCode.IMUL, List.of(t, new Imm(7)),
            List.of(t), List.of(t));
        var result = run(imul);
        assertThat(result.changed()).isFalse();
    }

    @Test
    void leavesImulByZeroAlone() {
        // Multiplying by 0 isn't a power of two; we deliberately leave it
        // (rewriting to MOV would change flag behavior).
        var t = new Temp("t1");
        var imul = new Op(OpCode.IMUL, List.of(t, new Imm(0)),
            List.of(t), List.of(t));
        var result = run(imul);
        assertThat(result.changed()).isFalse();
    }

    @Test
    void rewritesCmpZeroToTest() {
        var t = new Temp("t1");
        var cmp = new Op(OpCode.CMP, List.of(t, new Imm(0)),
            List.of(), List.of(t));
        var result = run(cmp);
        assertThat(result.changed()).isTrue();
        var op = (Op) result.result().instructions().get(0);
        assertThat(op.opcode()).isEqualTo(OpCode.TEST);
        assertThat(op.operands()).containsExactly(t, t);
    }

    @Test
    void leavesCmpAgainstNonZeroAlone() {
        var t = new Temp("t1");
        var cmp = new Op(OpCode.CMP, List.of(t, new Imm(5)),
            List.of(), List.of(t));
        var result = run(cmp);
        assertThat(result.changed()).isFalse();
    }

    @Test
    void dropsJmpToImmediatelyFollowingLabel() {
        var jmp = new Jump("L1");
        var label = new Label("L1");
        var result = run(jmp, label);
        assertThat(result.changed()).isTrue();
        assertThat(result.result().instructions())
            .containsExactly((Instruction) label);
    }

    @Test
    void keepsJmpToDistantLabel() {
        var jmp = new Jump("L2");
        var l1 = new Label("L1");
        var l2 = new Label("L2");
        var result = run(jmp, l1, l2);
        assertThat(result.changed()).isFalse();
        assertThat(result.result().instructions()).hasSize(3);
    }

    @Test
    void iteratesToFixedPoint() {
        // mov r,r ; mov r,r — both must be removed in one pass call.
        var t = new Temp("t1");
        var result = run(new Mov(t, t), new Mov(t, t));
        assertThat(result.changed()).isTrue();
        assertThat(result.result().instructions()).isEmpty();
    }

    @Test
    void chainedRewritesCompose() {
        // imul t, 4 ; mov t, t ; cmp t, 0  → shl t, 2 ; test t, t
        var t = new Temp("t1");
        var result = run(
            new Op(OpCode.IMUL, List.of(t, new Imm(4)), List.of(t), List.of(t)),
            new Mov(t, t),
            new Op(OpCode.CMP, List.of(t, new Imm(0)), List.of(), List.of(t))
        );
        assertThat(result.changed()).isTrue();
        var insns = result.result().instructions();
        assertThat(insns).hasSize(2);
        assertThat(((Op) insns.get(0)).opcode()).isEqualTo(OpCode.SHL);
        assertThat(((Op) insns.get(1)).opcode()).isEqualTo(OpCode.TEST);
    }

    @Test
    void unchangedFunctionReturnsUnchangedResult() {
        var rax = new Reg(X86Register.RAX);
        var rbx = new Reg(X86Register.RBX);
        var result = run(
            new Mov(rax, rbx),
            new Op(OpCode.ADD, List.of(rax, new Imm(5)),
                List.of(), List.of()));
        assertThat(result.changed()).isFalse();
    }

    @Test
    void preservesOperandTempsForRegAllocator() {
        // The rewrite must keep the original defs/uses lists so that
        // post-rewrite liveness analysis sees the same temps.
        var t = new Temp("t1");
        var imul = new Op(OpCode.IMUL, List.of(t, new Imm(16)),
            List.of(t), List.of(t));
        var result = run(imul);
        var op = (Op) result.result().instructions().get(0);
        assertThat(op.defs()).containsExactly(t);
        assertThat(op.uses()).containsExactly(t);
    }

    @Test
    void emptyFunctionIsUnchanged() {
        var result = run();
        assertThat(result.changed()).isFalse();
        assertThat(result.result().instructions()).isEmpty();
    }
}
