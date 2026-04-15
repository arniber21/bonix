package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

class TilesTest {

    private TileContext ctx;

    @BeforeEach
    void setUp() { ctx = new TileContext(); }

    // ── helpers ─────────────────────────────────────────────────────

    private static Operand.Temp temp(String n) { return new Operand.Temp(n); }
    private static Operand.Imm imm(long v) { return new Operand.Imm(v); }
    private static Operand.Reg reg(X86Register r) { return new Operand.Reg(r); }

    private static boolean hasOpcode(List<Instruction> instrs, OpCode code) {
        return instrs.stream().anyMatch(i ->
            (i instanceof Instruction.Op op && op.opcode() == code) ||
            (i instanceof Instruction.Jump jmp && jmp.opcode() == code));
    }

    private static boolean hasMov(List<Instruction> instrs) {
        return instrs.stream().anyMatch(i -> i instanceof Instruction.Mov);
    }

    // ── constSmall ──────────────────────────────────────────────────

    @Test
    void constSmallReturnsImmNoInstructions() {
        var tile = Tiles.constSmall(ctx);
        var result = tile.emit().emit(new IRConst(42), List.of());
        assertThat(result.instructions()).isEmpty();
        assertThat(result.result().isPresent()).isTrue();
        assertThat(result.result().orElse(null)).isEqualTo(imm(42));
    }

    // ── constLarge ──────────────────────────────────────────────────

    @Test
    void constLargeEmitsMovabs() {
        var tile = Tiles.constLarge(ctx);
        var result = tile.emit().emit(new IRConst(Long.MAX_VALUE), List.of());
        assertThat(result.instructions()).hasSize(1);
        assertThat(result.instructions().get(0)).isInstanceOf(Instruction.Mov.class);
        assertThat(result.result().orElse(null)).isInstanceOf(Operand.Temp.class);
    }

    // ── temp ────────────────────────────────────────────────────────

    @Test
    void tempReturnsOperandNoInstructions() {
        var tile = Tiles.temp(ctx);
        var result = tile.emit().emit(new IRTemp("x"), List.of());
        assertThat(result.instructions()).isEmpty();
        assertThat(result.result().orElse(null)).isEqualTo(temp("x"));
    }

    // ── name ────────────────────────────────────────────────────────

    @Test
    void nameReturnsLabelNoInstructions() {
        var tile = Tiles.name(ctx);
        var result = tile.emit().emit(new IRName("_f"), List.of());
        assertThat(result.instructions()).isEmpty();
        assertThat(result.result().orElse(null)).isEqualTo(new Operand.Label("_f"));
    }

    // ── memLoad ─────────────────────────────────────────────────────

    @Test
    void memLoadEmitsMovFromMem() {
        var tile = Tiles.memLoad(ctx);
        var result = tile.emit().emit(new IRMem(new IRTemp("addr")), List.of(temp("addr")));
        assertThat(result.result().orElse(null)).isInstanceOf(Operand.Temp.class);
        assertThat(hasMov(result.instructions())).isTrue();
    }

    // ── add ─────────────────────────────────────────────────────────

    @Test
    void addEmitsMovThenAdd() {
        var tile = Tiles.add(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.ADD, new IRConst(1), new IRTemp("x")),
                List.of(imm(1), temp("x")));
        assertThat(hasMov(result.instructions())).isTrue();
        assertThat(hasOpcode(result.instructions(), OpCode.ADD)).isTrue();
        assertThat(result.result().orElse(null)).isInstanceOf(Operand.Temp.class);
    }

    @Test
    void addWithLargeImmMaterializesRhs() {
        var tile = Tiles.add(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.ADD, new IRConst(1), new IRConst(Long.MAX_VALUE)),
                List.of(imm(1), imm(Long.MAX_VALUE)));
        // Extra mov to materialize the imm64 rhs into a temp
        long movCount = result.instructions().stream()
                .filter(i -> i instanceof Instruction.Mov).count();
        assertThat(movCount).isGreaterThanOrEqualTo(2);
    }

    // ── sub ─────────────────────────────────────────────────────────

    @Test
    void subEmitsMovThenSub() {
        var tile = Tiles.sub(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.SUB, new IRConst(5), new IRConst(3)),
                List.of(imm(5), imm(3)));
        assertThat(hasOpcode(result.instructions(), OpCode.SUB)).isTrue();
    }

    // ── mul ─────────────────────────────────────────────────────────

    @Test
    void mulEmitsMovThenImul() {
        var tile = Tiles.mul(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.MUL, new IRTemp("a"), new IRTemp("b")),
                List.of(temp("a"), temp("b")));
        assertThat(hasMov(result.instructions())).isTrue();
        assertThat(hasOpcode(result.instructions(), OpCode.IMUL)).isTrue();
    }

    // ── hmul ────────────────────────────────────────────────────────

    @Test
    void hmulUsesRaxRdxR10() {
        var tile = Tiles.hmul(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.HMUL, new IRConst(3), new IRConst(4)),
                List.of(imm(3), imm(4)));
        var instrs = result.instructions();
        // Mov r10, rhs; Mov rax, lhs; IMUL r10; Mov t, rdx
        assertThat(instrs).hasSize(4);
        assertThat(((Instruction.Mov) instrs.get(0)).dst()).isEqualTo(reg(X86Register.R10));
        assertThat(((Instruction.Mov) instrs.get(1)).dst()).isEqualTo(reg(X86Register.RAX));
        assertThat(((Instruction.Op) instrs.get(2)).opcode()).isEqualTo(OpCode.IMUL);
        assertThat(((Instruction.Mov) instrs.get(3)).src()).isEqualTo(reg(X86Register.RDX));
    }

    // ── div ─────────────────────────────────────────────────────────

    @Test
    void divUsesCqoIdiv() {
        var tile = Tiles.div(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.DIV, new IRConst(10), new IRConst(3)),
                List.of(imm(10), imm(3)));
        var instrs = result.instructions();
        // Mov r10; Mov rax; CQO; IDIV r10; Mov t, rax
        assertThat(instrs).hasSize(5);
        assertThat(hasOpcode(instrs, OpCode.CQO)).isTrue();
        assertThat(hasOpcode(instrs, OpCode.IDIV)).isTrue();
        assertThat(((Instruction.Mov) instrs.get(4)).src()).isEqualTo(reg(X86Register.RAX));
    }

    // ── mod ─────────────────────────────────────────────────────────

    @Test
    void modReturnsDivRemainder() {
        var tile = Tiles.mod(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.MOD, new IRConst(10), new IRConst(3)),
                List.of(imm(10), imm(3)));
        var instrs = result.instructions();
        assertThat(instrs).hasSize(5);
        // Result is from rdx (remainder)
        assertThat(((Instruction.Mov) instrs.get(4)).src()).isEqualTo(reg(X86Register.RDX));
    }

    // ── lshift ──────────────────────────────────────────────────────

    @Test
    void lshiftMovsCountToRcx() {
        var tile = Tiles.lshift(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.LSHIFT, new IRTemp("v"), new IRConst(2)),
                List.of(temp("v"), imm(2)));
        var instrs = result.instructions();
        // Mov t, lhs; Mov rcx, rhs; SHL t, rcx
        assertThat(instrs).hasSize(3);
        assertThat(((Instruction.Mov) instrs.get(1)).dst()).isEqualTo(reg(X86Register.RCX));
        assertThat(hasOpcode(instrs, OpCode.SHL)).isTrue();
    }

    @Test
    void lshiftImmUsesImmediateOperand() {
        var tile = Tiles.lshiftImm(ctx);
        var node = new IRBinOp(OpType.LSHIFT, new IRTemp("v"), new IRConst(5));
        var result = tile.emit().emit(node, List.of(temp("v")));
        assertThat(result.instructions()).hasSize(2);
        assertThat(hasOpcode(result.instructions(), OpCode.SHL)).isTrue();
        var op = (Instruction.Op) result.instructions().get(1);
        assertThat(op.operands().get(1)).isEqualTo(imm(5));
    }

    // ── eq (comparison) ─────────────────────────────────────────────

    @Test
    void eqEmitsCmpSeteMzx() {
        var tile = Tiles.eq(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.EQ, new IRTemp("a"), new IRTemp("b")),
                List.of(temp("a"), temp("b")));
        var instrs = result.instructions();
        assertThat(hasOpcode(instrs, OpCode.CMP)).isTrue();
        assertThat(hasOpcode(instrs, OpCode.SETE)).isTrue();
        assertThat(hasOpcode(instrs, OpCode.MOVZX)).isTrue();
    }

    @Test
    void cmpWithImmLhsEnsuresNonImmediate() {
        var tile = Tiles.eq(ctx);
        var result = tile.emit().emit(
                new IRBinOp(OpType.EQ, new IRConst(1), new IRTemp("b")),
                List.of(imm(1), temp("b")));
        // LHS imm should be materialized into a temp via Mov
        assertThat(hasMov(result.instructions())).isTrue();
    }

    // ── cjump tiles ─────────────────────────────────────────────────

    @Test
    void cjumpEqEmitsCmpJe() {
        var tile = Tiles.cjumpEq(ctx);
        var cond = new IRBinOp(OpType.EQ, new IRTemp("a"), new IRTemp("b"));
        var node = new IRCJump(cond, "lt", "lf");
        var result = tile.emit().emit(node, List.of(temp("a"), temp("b")));
        assertThat(hasOpcode(result.instructions(), OpCode.CMP)).isTrue();
        assertThat(hasOpcode(result.instructions(), OpCode.JE)).isTrue();
    }

    @Test
    void cjumpFallbackEmitsCmp1Je() {
        var tile = Tiles.cjumpFallback(ctx);
        var node = new IRCJump(new IRTemp("flag"), "lt", "lf");
        var result = tile.emit().emit(node, List.of(temp("flag")));
        assertThat(hasOpcode(result.instructions(), OpCode.TEST)).isTrue();
        assertThat(hasOpcode(result.instructions(), OpCode.JNE)).isTrue();
    }

    // ── moveToTemp ──────────────────────────────────────────────────

    @Test
    void moveToTempEmitsMov() {
        var tile = Tiles.moveToTemp(ctx);
        var node = new IRMove(new IRTemp("dst"), new IRConst(5));
        var result = tile.emit().emit(node, List.of(imm(5)));
        assertThat(result.instructions()).hasSize(1);
        var mov = (Instruction.Mov) result.instructions().get(0);
        assertThat(mov.dst()).isEqualTo(temp("dst"));
        assertThat(mov.src()).isEqualTo(imm(5));
    }

    // ── moveToMem ───────────────────────────────────────────────────

    @Test
    void moveToMemEmitsMovToMem() {
        var tile = Tiles.moveToMem(ctx);
        var node = new IRMove(new IRMem(new IRTemp("addr")), new IRConst(7));
        var result = tile.emit().emit(node, List.of(temp("addr"), imm(7)));
        assertThat(hasMov(result.instructions())).isTrue();
    }

    @Test
    void xchgSwapEmitsSingleXchg() {
        var tile = Tiles.xchgSwap(ctx);
        var node = new IRSeq(List.of(
            new IRMove(new IRTemp("_t0"), new IRTemp("y")),
            new IRMove(new IRTemp("_t1"), new IRTemp("x")),
            new IRMove(new IRTemp("x"), new IRTemp("_t0")),
            new IRMove(new IRTemp("y"), new IRTemp("_t1"))
        ));
        var result = tile.emit().emit(node, List.of());
        assertThat(result.instructions()).hasSize(1);
        var op = (Instruction.Op) result.instructions().get(0);
        assertThat(op.opcode()).isEqualTo(OpCode.XCHG);
        assertThat(op.operands()).containsExactly(temp("x"), temp("y"));
    }

    @Test
    void xchgSwapCycleEmitsSingleXchg() {
        var tile = Tiles.xchgSwapCycle(ctx);
        var node = new IRSeq(List.of(
            new IRMove(new IRTemp("_ssa_tmp0"), new IRTemp("x")),
            new IRMove(new IRTemp("x"), new IRTemp("y")),
            new IRMove(new IRTemp("y"), new IRTemp("_ssa_tmp0"))
        ));
        var result = tile.emit().emit(node, List.of());
        assertThat(result.instructions()).hasSize(1);
        var op = (Instruction.Op) result.instructions().get(0);
        assertThat(op.opcode()).isEqualTo(OpCode.XCHG);
        assertThat(op.operands()).containsExactly(temp("x"), temp("y"));
    }

    // ── jumpName ────────────────────────────────────────────────────

    @Test
    void jumpNameEmitsJmpLabel() {
        var tile = Tiles.jumpName(ctx);
        var node = new IRJump(new IRName("loop"));
        var result = tile.emit().emit(node, List.of());
        assertThat(result.instructions()).hasSize(1);
        var jmp = (Instruction.Jump) result.instructions().get(0);
        assertThat(jmp.opcode()).isEqualTo(OpCode.JMP);
        assertThat(jmp.target()).isEqualTo(new Operand.Label("loop"));
    }

    // ── jumpAny ─────────────────────────────────────────────────────

    @Test
    void jumpAnyEmitsJmpOperand() {
        var tile = Tiles.jumpAny(ctx);
        var node = new IRJump(new IRTemp("target"));
        var result = tile.emit().emit(node, List.of(temp("target")));
        assertThat(result.instructions()).hasSize(1);
        var jmp = (Instruction.Jump) result.instructions().get(0);
        assertThat(jmp.opcode()).isEqualTo(OpCode.JMP);
    }

    // ── label ───────────────────────────────────────────────────────

    @Test
    void labelEmitsLabelInsn() {
        var tile = Tiles.label(ctx);
        var result = tile.emit().emit(new IRLabel("my_label"), List.of());
        assertThat(result.instructions()).hasSize(1);
        assertThat(result.instructions().get(0)).isInstanceOf(Instruction.Label.class);
        assertThat(((Instruction.Label) result.instructions().get(0)).name()).isEqualTo("my_label");
    }

    // ── expDiscard ──────────────────────────────────────────────────

    @Test
    void expDiscardEmitsNothing() {
        var tile = Tiles.expDiscard(ctx);
        var result = tile.emit().emit(new IRExp(new IRConst(0)), List.of());
        assertThat(result.instructions()).isEmpty();
    }

    // ── lea (accessed via Tiles.all) ────────────────────────────────

    @Test
    void leaTileEmitsLeaForScaledAdd() {
        var leaTile = Tiles.all(ctx).stream()
                .filter(t -> t.name().equals("leaBaseIndexScale"))
                .findFirst().orElseThrow();
        var node = new IRBinOp(OpType.ADD,
                new IRTemp("base"),
                new IRBinOp(OpType.MUL, new IRTemp("idx"), new IRConst(8)));
        var result = leaTile.emit().emit(node, List.of(temp("base"), temp("idx")));
        assertThat(hasOpcode(result.instructions(), OpCode.LEA)).isTrue();
        assertThat(result.result().orElse(null)).isInstanceOf(Operand.Temp.class);
    }
}
