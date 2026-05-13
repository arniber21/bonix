package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReassociatePassTest {

    private final IRNodeFactory f = new IRNodeFactory_c();
    private final ReassociatePass pass = new ReassociatePass();

    @Test
    void combinesNestedAddConstants() {
        SsaFunction function = function(
            "entry",
            f.IRMove(
                f.IRTemp("x"),
                f.IRBinOp(OpType.ADD,
                    f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRConst(2)),
                    f.IRConst(3))
            ),
            f.IRReturn(f.IRTemp("x"))
        );

        PassResult<SsaFunction> result = runPass(function);

        IRMove move = (IRMove) result.result().cfg().labelToBlock().get("entry").body().getFirst();
        assertThat(move.source()).isEqualTo(
            f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRConst(5))
        );
    }

    @Test
    void combinesNestedMulConstants() {
        SsaFunction function = function(
            "entry",
            f.IRMove(
                f.IRTemp("x"),
                f.IRBinOp(OpType.MUL,
                    f.IRConst(2),
                    f.IRBinOp(OpType.MUL, f.IRTemp("a"), f.IRConst(3)))
            ),
            f.IRReturn(f.IRTemp("x"))
        );

        PassResult<SsaFunction> result = runPass(function);

        IRMove move = (IRMove) result.result().cfg().labelToBlock().get("entry").body().getFirst();
        assertThat(move.source()).isEqualTo(
            f.IRBinOp(OpType.MUL, f.IRTemp("a"), f.IRConst(6))
        );
    }

    @Test
    void combinesNestedXorConstants() {
        SsaFunction function = function(
            "entry",
            f.IRMove(
                f.IRTemp("x"),
                f.IRBinOp(OpType.XOR,
                    f.IRBinOp(OpType.XOR, f.IRTemp("a"), f.IRConst(7)),
                    f.IRConst(3))
            ),
            f.IRReturn(f.IRTemp("x"))
        );

        PassResult<SsaFunction> result = runPass(function);

        IRMove move = (IRMove) result.result().cfg().labelToBlock().get("entry").body().getFirst();
        assertThat(move.source()).isEqualTo(
            f.IRBinOp(OpType.XOR, f.IRTemp("a"), f.IRConst(4))
        );
    }

    @Test
    void keepsNonAssociativeSubtreeUntouched() {
        SsaFunction function = function(
            "entry",
            f.IRMove(
                f.IRTemp("x"),
                f.IRBinOp(OpType.SUB,
                    f.IRBinOp(OpType.SUB, f.IRTemp("a"), f.IRConst(2)),
                    f.IRConst(3))
            ),
            f.IRReturn(f.IRTemp("x"))
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isFalse();
        assertThat(result.result().cfg().flatten()).isEqualTo(function.cfg().flatten());
    }

    @Test
    void passReachesFixpoint() {
        SsaFunction function = function(
            "entry",
            f.IRMove(
                f.IRTemp("x"),
                f.IRBinOp(OpType.ADD,
                    f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRConst(2)),
                    f.IRConst(3))
            ),
            f.IRReturn(f.IRTemp("x"))
        );

        PassResult<SsaFunction> first = runPass(function);
        PassResult<SsaFunction> second = runPass(first.result());

        assertThat(first.changed()).isTrue();
        assertThat(second.changed()).isFalse();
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
