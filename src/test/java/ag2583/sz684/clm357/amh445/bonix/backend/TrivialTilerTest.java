package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class TrivialTilerTest {

    private List<Instruction> tileFunc(IRStmt body) {
        var func = new IRFuncDecl("_test", body);
        var funcs = new LinkedHashMap<String, IRFuncDecl>();
        funcs.put("_test", func);
        var cu = new IRCompUnit("test", funcs, List.of(), Map.of());
        return new TrivialTiler().tile(cu).get("_test");
    }

    private static boolean hasOpcode(List<Instruction> instrs, OpCode code) {
        return instrs.stream().anyMatch(i ->
            (i instanceof Instruction.Op op && op.opcode() == code) ||
            (i instanceof Instruction.Jump jmp && jmp.opcode() == code));
    }

    private static boolean hasMov(List<Instruction> instrs) {
        return instrs.stream().anyMatch(i -> i instanceof Instruction.Mov);
    }

    private static boolean hasLabel(List<Instruction> instrs, String name) {
        return instrs.stream().anyMatch(i ->
            i instanceof Instruction.Label lbl && lbl.name().equals(name));
    }

    // ── Basic assignments ───────────────────────────────────────────

    @Test
    void tilesConstAssignment() {
        var body = new IRSeq(List.of(
                new IRMove(new IRTemp("x"), new IRConst(5)),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);
        assertThat(hasMov(instrs)).isTrue();
    }

    @Test
    void tilesBinopAdd() {
        var body = new IRSeq(List.of(
                new IRMove(new IRTemp("x"),
                        new IRBinOp(OpType.ADD, new IRConst(1), new IRConst(2))),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);
        assertThat(hasOpcode(instrs, OpCode.ADD)).isTrue();
    }

    // ── Memory ──────────────────────────────────────────────────────

    @Test
    void tilesMemLoad() {
        var body = new IRSeq(List.of(
                new IRMove(new IRTemp("x"), new IRMem(new IRTemp("addr"))),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);
        boolean hasMemSrc = instrs.stream().anyMatch(i ->
            i instanceof Instruction.Mov mov && mov.src() instanceof Operand.Mem);
        assertThat(hasMemSrc).isTrue();
    }

    @Test
    void tilesMemStore() {
        var body = new IRSeq(List.of(
                new IRMove(new IRMem(new IRTemp("addr")), new IRConst(7)),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);
        boolean hasMemDst = instrs.stream().anyMatch(i ->
            i instanceof Instruction.Mov mov && mov.dst() instanceof Operand.Mem);
        assertThat(hasMemDst).isTrue();
    }

    // ── CJump ───────────────────────────────────────────────────────

    @Test
    void tilesCJumpWithComparison() {
        var body = new IRSeq(List.of(
                new IRCJump(
                        new IRBinOp(OpType.LT, new IRTemp("a"), new IRTemp("b")),
                        "lt", "lf"),
                new IRLabel("lt"),
                new IRLabel("lf"),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);
        assertThat(hasOpcode(instrs, OpCode.CMP)).isTrue();
        assertThat(hasOpcode(instrs, OpCode.JL)).isTrue();
    }

    @Test
    void tilesCJumpFallbackNonComparison() {
        var body = new IRSeq(List.of(
                new IRCJump(new IRTemp("flag"), "lt", "lf"),
                new IRLabel("lt"),
                new IRLabel("lf"),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);
        assertThat(hasOpcode(instrs, OpCode.TEST)).isTrue();
        assertThat(hasOpcode(instrs, OpCode.JNE)).isTrue();
    }

    // ── Jump ────────────────────────────────────────────────────────

    @Test
    void tilesJumpToName() {
        var body = new IRSeq(List.of(
                new IRJump(new IRName("loop")),
                new IRLabel("loop"),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);
        boolean hasJmpToLoop = instrs.stream().anyMatch(i ->
            i instanceof Instruction.Jump jmp
            && jmp.opcode() == OpCode.JMP
            && jmp.target().equals(new Operand.Label("loop")));
        assertThat(hasJmpToLoop).isTrue();
    }

    // ── Return ──────────────────────────────────────────────────────

    @Test
    void tilesReturn0() {
        var body = new IRReturn(List.of());
        var instrs = tileFunc(body);
        assertThat(hasOpcode(instrs, OpCode.LEAVE)).isTrue();
        assertThat(hasOpcode(instrs, OpCode.RET)).isTrue();
    }

    @Test
    void tilesReturn1() {
        var body = new IRReturn(List.of(new IRConst(42)));
        var instrs = tileFunc(body);
        boolean movToRax = instrs.stream().anyMatch(i ->
            i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Reg(X86Register.RAX)));
        assertThat(movToRax).isTrue();
        assertThat(hasOpcode(instrs, OpCode.LEAVE)).isTrue();
        assertThat(hasOpcode(instrs, OpCode.RET)).isTrue();
    }

    @Test
    void tilesReturn2() {
        var body = new IRReturn(List.of(new IRConst(1), new IRConst(2)));
        var instrs = tileFunc(body);
        boolean movToRax = instrs.stream().anyMatch(i ->
            i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Reg(X86Register.RAX)));
        boolean movToRdx = instrs.stream().anyMatch(i ->
            i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Reg(X86Register.RDX)));
        assertThat(movToRax).isTrue();
        assertThat(movToRdx).isTrue();
    }

    // ── CallStmt ────────────────────────────────────────────────────

    @Test
    void tilesCallStmt() {
        var body = new IRSeq(List.of(
                new IRCallStmt(new IRName("_f"), 1, List.of(new IRConst(1))),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);
        // The first arg lives in rdi: emitted as a ParCopy pair so the
        // register allocator can resolve cycles when callsite operands
        // happen to alias arg-reg sources.
        boolean parCopyToRdi = instrs.stream().anyMatch(i ->
            i instanceof Instruction.ParCopy pc
            && pc.pairs().stream().anyMatch(p ->
                p.dst().equals(new Operand.Reg(X86Register.RDI))));
        assertThat(parCopyToRdi).isTrue();
        assertThat(hasOpcode(instrs, OpCode.CALL)).isTrue();
    }

    @Test
    void collapsesCanonicalSwapMovesIntoXchg() {
        var body = new IRSeq(List.of(
                new IRMove(new IRTemp("_t0"), new IRTemp("y")),
                new IRMove(new IRTemp("_t1"), new IRTemp("x")),
                new IRMove(new IRTemp("x"), new IRTemp("_t0")),
                new IRMove(new IRTemp("y"), new IRTemp("_t1")),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);

        assertThat(hasOpcode(instrs, OpCode.XCHG)).isTrue();
        assertThat(hasMov(instrs)).isFalse();
    }

    @Test
    void collapsesSsaSwapCycleIntoXchg() {
        var body = new IRSeq(List.of(
                new IRMove(new IRTemp("_ssa_tmp0"), new IRTemp("x")),
                new IRMove(new IRTemp("x"), new IRTemp("y")),
                new IRMove(new IRTemp("y"), new IRTemp("_ssa_tmp0")),
                new IRReturn(List.of())));
        var instrs = tileFunc(body);

        assertThat(hasOpcode(instrs, OpCode.XCHG)).isTrue();
        assertThat(hasMov(instrs)).isFalse();
    }

    // ── Full pipeline sanity ────────────────────────────────────────

    @Test
    void noLeftoverTempsAfterPipeline() {
        var body = new IRSeq(List.of(
                new IRMove(new IRTemp("x"),
                        new IRBinOp(OpType.ADD, new IRConst(1), new IRConst(2))),
                new IRReturn(List.of(new IRTemp("x")))));
        var func = new IRFuncDecl("_test", body);
        var funcs = new LinkedHashMap<String, IRFuncDecl>();
        funcs.put("_test", func);
        var cu = new IRCompUnit("test", funcs, List.of(), Map.of());

        var tiled = new TrivialTiler().tile(cu);
        var regAlloc = new SpillAllRegAlloc();
        var allocated = new LinkedHashMap<String, RegAlloc.AllocResult>();
        for (var entry : tiled.entrySet()) {
            allocated.put(entry.getKey(), regAlloc.allocate(entry.getValue()));
        }
        var asm = new AssemblyEmitter().emit(cu, allocated);
        assertThat(asm).doesNotContain("<TEMP:");
    }
}
