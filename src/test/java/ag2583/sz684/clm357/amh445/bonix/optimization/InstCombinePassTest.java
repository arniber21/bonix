package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import java.util.List;
import org.junit.jupiter.api.Test;

class InstCombinePassTest {

    private final IRNodeFactory f = new IRNodeFactory_c();
    private final InstCombinePass pass = new InstCombinePass();

    @Test
    void foldsConstantArithmetic() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRBinOp(OpType.ADD, f.IRConst(2), f.IRConst(3))),
            f.IRReturn(f.IRTemp("x"))
        );

        PassResult<SsaFunction> result = runPass(function);

        IRMove move = (IRMove) result.result().cfg().labelToBlock().get("entry").body().getFirst();
        assertThat(move.source()).isEqualTo(f.IRConst(5));
    }

    @Test
    void removesAddZeroIdentity() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRBinOp(OpType.ADD, f.IRTemp("y"), f.IRConst(0))),
            f.IRReturn(f.IRTemp("x"))
        );

        PassResult<SsaFunction> result = runPass(function);

        IRMove move = (IRMove) result.result().cfg().labelToBlock().get("entry").body().getFirst();
        assertThat(move.source()).isEqualTo(f.IRTemp("y"));
    }

    @Test
    void removesMultiplyByOneAndZero() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRBinOp(OpType.MUL, f.IRTemp("y"), f.IRConst(1))),
            f.IRMove(f.IRTemp("z"), f.IRBinOp(OpType.MUL, f.IRTemp("y"), f.IRConst(0))),
            f.IRReturn(f.IRTemp("x"), f.IRTemp("z"))
        );

        PassResult<SsaFunction> result = runPass(function);

        List<IRStmt> body = result.result().cfg().labelToBlock().get("entry").body();
        assertThat(((IRMove) body.get(0)).source()).isEqualTo(f.IRTemp("y"));
        assertThat(((IRMove) body.get(1)).source()).isEqualTo(f.IRConst(0));
    }

    @Test
    void removesBitwiseAndShiftIdentities() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("a"), f.IRBinOp(OpType.OR, f.IRTemp("x"), f.IRConst(0))),
            f.IRMove(f.IRTemp("b"), f.IRBinOp(OpType.XOR, f.IRTemp("x"), f.IRConst(0))),
            f.IRMove(f.IRTemp("c"), f.IRBinOp(OpType.LSHIFT, f.IRTemp("x"), f.IRConst(0))),
            f.IRReturn(f.IRTemp("a"), f.IRTemp("b"), f.IRTemp("c"))
        );

        PassResult<SsaFunction> result = runPass(function);

        List<IRStmt> body = result.result().cfg().labelToBlock().get("entry").body();
        assertThat(((IRMove) body.get(0)).source()).isEqualTo(f.IRTemp("x"));
        assertThat(((IRMove) body.get(1)).source()).isEqualTo(f.IRTemp("x"));
        assertThat(((IRMove) body.get(2)).source()).isEqualTo(f.IRTemp("x"));
    }

    @Test
    void simplifiesReflexiveComparisonsForPureValues() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("eq"), f.IRBinOp(OpType.EQ, f.IRTemp("x"), f.IRTemp("x"))),
            f.IRMove(f.IRTemp("lt"), f.IRBinOp(OpType.LT, f.IRTemp("x"), f.IRTemp("x"))),
            f.IRReturn(f.IRTemp("eq"), f.IRTemp("lt"))
        );

        PassResult<SsaFunction> result = runPass(function);

        List<IRStmt> body = result.result().cfg().labelToBlock().get("entry").body();
        assertThat(((IRMove) body.get(0)).source()).isEqualTo(f.IRConst(1));
        assertThat(((IRMove) body.get(1)).source()).isEqualTo(f.IRConst(0));
    }

    @Test
    void rewritesCollatzParityCheckToLowBitTest() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("even"), f.IRBinOp(
                OpType.EQ,
                f.IRBinOp(OpType.MUL,
                    f.IRBinOp(OpType.DIV, f.IRTemp("n"), f.IRConst(2)),
                    f.IRConst(2)),
                f.IRTemp("n"))),
            f.IRReturn(f.IRTemp("even"))
        );

        PassResult<SsaFunction> result = runPass(function);

        IRMove move = (IRMove) result.result().cfg().labelToBlock().get("entry").body().getFirst();
        assertThat(move.source()).isEqualTo(
            f.IRBinOp(OpType.EQ,
                f.IRBinOp(OpType.AND, f.IRTemp("n"), f.IRConst(1)),
                f.IRConst(0)));
    }

    @Test
    void rewritesPow2RoundTripInequalityToMaskComparison() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("notDivisible"), f.IRBinOp(
                OpType.NEQ,
                f.IRTemp("x"),
                f.IRBinOp(OpType.MUL,
                    f.IRConst(8),
                    f.IRBinOp(OpType.DIV, f.IRTemp("x"), f.IRConst(8))))),
            f.IRReturn(f.IRTemp("notDivisible"))
        );

        PassResult<SsaFunction> result = runPass(function);

        IRMove move = (IRMove) result.result().cfg().labelToBlock().get("entry").body().getFirst();
        assertThat(move.source()).isEqualTo(
            f.IRBinOp(OpType.NEQ,
                f.IRBinOp(OpType.AND, f.IRTemp("x"), f.IRConst(7)),
                f.IRConst(0)));
    }

    @Test
    void keepsDivisionByZeroExpressionUnfolded() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRBinOp(OpType.DIV, f.IRConst(8), f.IRConst(0))),
            f.IRReturn(f.IRTemp("x"))
        );

        PassResult<SsaFunction> result = runPass(function);

        IRMove move = (IRMove) result.result().cfg().labelToBlock().get("entry").body().getFirst();
        assertThat(move.source()).isInstanceOf(IRBinOp.class);
    }

    @Test
    void alreadyMinimalCodeIsNoOp() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRReturn(f.IRTemp("x"))
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isFalse();
        assertThat(result.result().cfg().flatten()).isEqualTo(function.cfg().flatten());
    }

    private PassResult<SsaFunction> runPass(SsaFunction function) {
        return pass.run(function, new AnalysisManager<>(function));
    }

    private SsaFunction function(Object... parts) {
        String prefix = "test_bb";
        List<IRStmt> stmts = new java.util.ArrayList<>();
        for (Object part : parts) {
            if (part instanceof String label) {
                stmts.add(f.IRLabel(label));
            } else {
                stmts.add((IRStmt) part);
            }
        }
        return new SsaFunction("test", prefix, CFG.build(stmts, prefix));
    }
}
