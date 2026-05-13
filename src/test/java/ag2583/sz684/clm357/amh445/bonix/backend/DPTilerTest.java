package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRLabel;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class DPTilerTest {

    private static final String MULTI_RET_PTR = "__tile_retptr";

    private List<Instruction> tileFunc(IRStmt body) {
        var func = new IRFuncDecl("_test", body);
        var funcs = new LinkedHashMap<String, IRFuncDecl>();
        funcs.put("_test", func);
        var cu = new IRCompUnit("test", funcs, List.of(), Map.of());
        return new DPTiler().tile(cu).get("_test");
    }

    private List<Instruction> tileCompUnit(IRCompUnit cu, String funcName) {
        return new DPTiler().tile(cu).get(funcName);
    }

    @Test
    void choosesLeaForScaledAddressArithmetic() {
        IRExpr expr = new IRBinOp(
            OpType.ADD,
            new IRTemp("base"),
            new IRBinOp(OpType.MUL, new IRTemp("idx"), new IRConst(8))
        );
        var body = new IRReturn(List.of(expr));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Op op && op.opcode() == OpCode.LEA);
        assertThat(instrs).noneMatch(i -> i instanceof Instruction.Op op && op.opcode() == OpCode.IMUL);
    }

    @Test
    void foldsScaledIndexedLoadIntoMemOperand() {
        IRExpr addr = new IRBinOp(
            OpType.ADD,
            new IRTemp("base"),
            new IRBinOp(OpType.MUL, new IRTemp("idx"), new IRConst(8))
        );
        var body = new IRSeq(List.of(
            new IRMove(new IRTemp("x"), new IRMem(addr)),
            new IRReturn(List.of())
        ));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.src() instanceof Operand.Mem mem
            && mem.index().isPresent()
            && mem.scale() == Operand.Scale.X8);
    }

    @Test
    void foldsScaledIndexedStoreWithDisplacementIntoMemOperand() {
        IRExpr addr = new IRBinOp(
            OpType.ADD,
            new IRBinOp(
                OpType.ADD,
                new IRTemp("base"),
                new IRBinOp(OpType.MUL, new IRTemp("idx"), new IRConst(8))
            ),
            new IRConst(16)
        );
        var body = new IRSeq(List.of(
            new IRMove(new IRMem(addr), new IRTemp("value")),
            new IRReturn(List.of())
        ));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst() instanceof Operand.Mem mem
            && mem.index().isPresent()
            && mem.scale() == Operand.Scale.X8
            && mem.displacement() == 16);
    }

    @Test
    void choosesImmediateShiftTileWithoutRcxMove() {
        IRExpr expr = new IRBinOp(OpType.LSHIFT, new IRTemp("value"), new IRConst(3));
        var body = new IRReturn(List.of(expr));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Op op && op.opcode() == OpCode.SHL);
        assertThat(instrs).noneMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Reg(Operand.X86Register.RCX)));
    }

    @Test
    void lowersBooleanFallbackBranchToTestAndJne() {
        var body = new IRSeq(List.of(
            new IRCJump(new IRTemp("flag"), "lt", "lf"),
            new IRLabel("lt"),
            new IRLabel("lf"),
            new IRReturn(List.of())
        ));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Op op && op.opcode() == OpCode.TEST);
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Jump jmp && jmp.opcode() == OpCode.JNE);
    }

    @Test
    void collapsesCanonicalSwapMovesIntoXchg() {
        var body = new IRSeq(List.of(
            new IRMove(new IRTemp("_t0"), new IRTemp("y")),
            new IRMove(new IRTemp("_t1"), new IRTemp("x")),
            new IRMove(new IRTemp("x"), new IRTemp("_t0")),
            new IRMove(new IRTemp("y"), new IRTemp("_t1")),
            new IRReturn(List.of())
        ));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Op op && op.opcode() == OpCode.XCHG);
        assertThat(instrs).noneMatch(i -> i instanceof Instruction.Mov);
    }

    @Test
    void collapsesSsaSwapCycleIntoXchg() {
        var body = new IRSeq(List.of(
            new IRMove(new IRTemp("_ssa_tmp0"), new IRTemp("x")),
            new IRMove(new IRTemp("x"), new IRTemp("y")),
            new IRMove(new IRTemp("y"), new IRTemp("_ssa_tmp0")),
            new IRReturn(List.of())
        ));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Op op && op.opcode() == OpCode.XCHG);
        assertThat(instrs).noneMatch(i -> i instanceof Instruction.Mov);
    }

    @Test
    void lowersIndirectCallWithStackArgumentsAndCleanup() {
        var body = new IRSeq(List.of(
            new IRCallStmt(new IRTemp("callee"), 1, List.of(
                new IRConst(1), new IRConst(2), new IRConst(3), new IRConst(4),
                new IRConst(5), new IRConst(6), new IRConst(7)
            )),
            new IRReturn(List.of())
        ));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.src().equals(new Operand.Imm(7))
            && mov.dst() instanceof Operand.Temp);
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Op op
            && op.opcode() == OpCode.PUSH);
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Jump jmp
            && jmp.opcode() == OpCode.CALL
            && jmp.target().equals(new Operand.Temp("callee")));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Op op
            && op.opcode() == OpCode.ADD
            && op.operands().equals(List.of(
                new Operand.Reg(Operand.X86Register.RSP), new Operand.Imm(16))));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Temp("_RV1"))
            && mov.src().equals(new Operand.Reg(Operand.X86Register.RAX)));
    }

    @Test
    void lowersMultiReturnCallUsingHiddenReturnBuffer() {
        var body = new IRSeq(List.of(
            new IRCallStmt(new IRName("_f"), 4, List.of(new IRConst(11), new IRConst(22))),
            new IRReturn(List.of())
        ));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Op op
            && op.opcode() == OpCode.SUB
            && op.operands().equals(List.of(
                new Operand.Reg(Operand.X86Register.RSP), new Operand.Imm(16))));
        // The hidden return buffer is passed via the first argument
        // register (rdi); call-site argument loads are emitted as a
        // ParCopy.
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.ParCopy pc
            && pc.pairs().stream().anyMatch(p ->
                p.dst().equals(new Operand.Reg(Operand.X86Register.RDI))
                && p.src() instanceof Operand.Temp));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Jump jmp
            && jmp.opcode() == OpCode.CALL
            && jmp.target().equals(new Operand.Label("_f")));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Temp("_RV3"))
            && mov.src().equals(new Operand.Mem(new Operand.Reg(Operand.X86Register.RSP), 0)));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Temp("_RV4"))
            && mov.src().equals(new Operand.Mem(new Operand.Reg(Operand.X86Register.RSP), 8)));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Op op
            && op.opcode() == OpCode.ADD
            && op.operands().equals(List.of(
                new Operand.Reg(Operand.X86Register.RSP), new Operand.Imm(16))));
    }

    @Test
    void lowersExtraReturnValuesThroughMultiRetPointer() {
        var body = new IRReturn(List.of(
            new IRConst(1), new IRConst(2), new IRConst(3), new IRConst(4)
        ));
        var instrs = tileFunc(body);

        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Mem(new Operand.Temp(MULTI_RET_PTR), 0))
            && mov.src().equals(new Operand.Imm(3)));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Mem(new Operand.Temp(MULTI_RET_PTR), 8))
            && mov.src().equals(new Operand.Imm(4)));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Reg(Operand.X86Register.RDX))
            && mov.src().equals(new Operand.Imm(2)));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Reg(Operand.X86Register.RAX))
            && mov.src().equals(new Operand.Imm(1)));
    }

    @Test
    void shiftsIncomingArgumentRegistersWhenFunctionReturnsMoreThanTwoValues() {
        var body = new IRReturn(List.of(
            new IRTemp("_ARG1"),
            new IRTemp("_ARG7"),
            new IRConst(0)
        ));
        var func = new IRFuncDecl("_test", body);
        var funcs = new LinkedHashMap<String, IRFuncDecl>();
        funcs.put("_test", func);
        var cu = new IRCompUnit("test", funcs, List.of(), Map.of());
        var instrs = tileCompUnit(cu, "_test");

        // Register-passed parameters (multi-ret ptr + first 5 args) are
        // emitted as a single ParCopy. Stack-passed parameters (_ARG6,
        // _ARG7) remain plain Movs from memory.
        assertThat(hasParCopyPair(instrs,
            new Operand.Temp(MULTI_RET_PTR),
            new Operand.Reg(Operand.X86Register.RDI))).isTrue();
        assertThat(hasParCopyPair(instrs,
            new Operand.Temp("_ARG1"),
            new Operand.Reg(Operand.X86Register.RSI))).isTrue();
        assertThat(hasParCopyPair(instrs,
            new Operand.Temp("_ARG5"),
            new Operand.Reg(Operand.X86Register.R9))).isTrue();
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Temp("_ARG6"))
            && mov.src().equals(new Operand.Mem(new Operand.Reg(Operand.X86Register.RBP), 16)));
        assertThat(instrs).anyMatch(i -> i instanceof Instruction.Mov mov
            && mov.dst().equals(new Operand.Temp("_ARG7"))
            && mov.src().equals(new Operand.Mem(new Operand.Reg(Operand.X86Register.RBP), 24)));
    }

    private static boolean hasParCopyPair(List<Instruction> instrs,
                                          Operand expectedDst, Operand expectedSrc) {
        return instrs.stream().anyMatch(i ->
            i instanceof Instruction.ParCopy pc
            && pc.pairs().stream().anyMatch(p ->
                p.dst().equals(expectedDst) && p.src().equals(expectedSrc)));
    }
}
