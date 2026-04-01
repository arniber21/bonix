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
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRLabel;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class DPTilerTest {

    private List<Instruction> tileFunc(IRStmt body) {
        var func = new IRFuncDecl("_test", body);
        var funcs = new LinkedHashMap<String, IRFuncDecl>();
        funcs.put("_test", func);
        var cu = new IRCompUnit("test", funcs, List.of(), Map.of());
        return new DPTiler().tile(cu).get("_test");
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
}
