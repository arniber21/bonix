package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DCEPassTest {

    private final IRNodeFactory f = new IRNodeFactory_c();
    private final DCEPass pass = new DCEPass();

    @Test
    void removesDeadTempMove() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRReturn()
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isTrue();
        assertThat(result.result().cfg().labelToBlock().get("entry").body()).isEmpty();
    }

    @Test
    void preservesLiveDefinitionChain() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRMove(f.IRTemp("y"), f.IRTemp("x")),
            f.IRReturn(f.IRTemp("y"))
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isFalse();
        assertThat(result.result().cfg().flatten()).isEqualTo(function.cfg().flatten());
    }

    @Test
    void removesTransitiveDeadChainToFixpoint() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRMove(f.IRTemp("y"), f.IRTemp("x")),
            f.IRReturn()
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isTrue();
        assertThat(result.result().cfg().labelToBlock().get("entry").body()).isEmpty();
    }

    @Test
    void keepsPotentiallyTrappingDivisionEvenWhenUnused() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRBinOp(
                ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType.DIV,
                f.IRConst(8),
                f.IRTemp("d")
            )),
            f.IRReturn()
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isFalse();
    }

    @Test
    void keepsMemoryLoadEvenWhenUnused() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRMem(f.IRTemp("addr"))),
            f.IRReturn()
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isFalse();
    }

    @Test
    void removesDeadPhi() {
        SsaFunction function = function(
            "entry",
            f.IRJump(f.IRName("join")),
            "join",
            new IRPhi("x_v1", new LinkedHashMap<>(Map.of("entry", "x_v0"))),
            f.IRReturn()
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isTrue();
        assertThat(result.result().cfg().labelToBlock().get("join").body()).isEmpty();
    }

    @Test
    void passIsStableAtFixpoint() {
        SsaFunction function = function(
            "entry",
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRReturn()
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
