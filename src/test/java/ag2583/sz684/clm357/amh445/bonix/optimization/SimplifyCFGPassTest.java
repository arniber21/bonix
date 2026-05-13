package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SimplifyCFGPassTest {

    private final IRNodeFactory f = new IRNodeFactory_c();
    private final SimplifyCFGPass pass = new SimplifyCFGPass();

    @Test
    void constantTrueConditionalBecomesJumpAndRemovesDeadFalseBranch() {
        SsaFunction function = function(
            "entry",
            f.IRCJump(f.IRConst(1), "then", "else"),
            "then",
            f.IRReturn(f.IRConst(1)),
            "else",
            f.IRReturn(f.IRConst(0))
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isTrue();
        assertThat(labels(result.result())).containsExactly("entry", "then");
        assertJumpTarget(result.result(), "entry", "then");
    }

    @Test
    void constantFalseConditionalBecomesJumpToExplicitFalseTarget() {
        SsaFunction function = function(
            "entry",
            f.IRCJump(f.IRConst(0), "then", "else"),
            "then",
            f.IRReturn(f.IRConst(1)),
            "else",
            f.IRReturn(f.IRConst(0))
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isTrue();
        assertThat(labels(result.result())).containsExactly("entry", "else");
        assertJumpTarget(result.result(), "entry", "else");
    }

    @Test
    void constantFalseFallthroughRemovesTerminalAndDeadTrueBranch() {
        SsaFunction function = function(
            "entry",
            f.IRCJump(f.IRConst(0), "then"),
            "fallthrough",
            f.IRReturn(f.IRConst(0)),
            "then",
            f.IRReturn(f.IRConst(1))
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isTrue();
        assertThat(labels(result.result())).containsExactly("entry", "fallthrough");
        assertThat(result.result().cfg().labelToBlock().get("entry").terminal().isPresent()).isFalse();
        assertThat(result.result().cfg().successors("entry")).containsExactly("fallthrough");
    }

    @Test
    void sameTargetConditionalBecomesJump() {
        SsaFunction function = function(
            "entry",
            f.IRCJump(f.IRTemp("cond"), "join", "join"),
            "join",
            f.IRReturn(f.IRConst(7))
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isTrue();
        assertJumpTarget(result.result(), "entry", "join");
    }

    @Test
    void unreachableCleanupPrunesPhiSourcesFromRemovedPredecessor() {
        SsaFunction function = function(
            "entry",
            f.IRCJump(f.IRConst(1), "left", "right"),
            "left",
            f.IRJump(f.IRName("merge")),
            "right",
            f.IRJump(f.IRName("merge")),
            "merge",
            new IRPhi("x_v2", new LinkedHashMap<>(Map.of(
                "left", "x_v0",
                "right", "x_v1"
            ))),
            f.IRReturn(f.IRTemp("x_v2"))
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isTrue();
        assertThat(labels(result.result())).containsExactly("entry", "left", "merge");
        IRPhi phi = (IRPhi) result.result().cfg().labelToBlock().get("merge").body().getFirst();
        assertThat(phi.sources()).containsExactly(Map.entry("left", "x_v0"));
    }

    @Test
    void passIsStableAtFixpoint() {
        SsaFunction function = function(
            "entry",
            f.IRCJump(f.IRConst(1), "then", "else"),
            "then",
            f.IRReturn(f.IRConst(1)),
            "else",
            f.IRReturn(f.IRConst(0))
        );

        PassResult<SsaFunction> first = runPass(function);
        PassResult<SsaFunction> second = runPass(first.result());

        assertThat(first.changed()).isTrue();
        assertThat(second.changed()).isFalse();
        assertThat(second.result().cfg().flatten()).isEqualTo(first.result().cfg().flatten());
    }

    @Test
    void alreadySimpleCfgIsNoOpAndCanonical() {
        SsaFunction function = function(
            "entry",
            f.IRCJump(f.IRTemp("cond"), "then", "else"),
            "then",
            f.IRReturn(f.IRConst(1)),
            "else",
            f.IRReturn(f.IRConst(0))
        );

        PassResult<SsaFunction> result = runPass(function);

        assertThat(result.changed()).isFalse();
        assertThat(result.result().cfg().flatten()).isEqualTo(function.cfg().flatten());
        assertThat(result.preservedAnalyses().preserveAll()).isTrue();
    }

    private PassResult<SsaFunction> runPass(SsaFunction function) {
        return pass.run(function, new AnalysisManager<>(function));
    }

    private SsaFunction function(Object... parts) {
        String name = "test";
        String prefix = "test_bb";
        List<IRStmt> stmts = new java.util.ArrayList<>();
        for (Object part : parts) {
            if (part instanceof String label) {
                stmts.add(f.IRLabel(label));
            } else {
                stmts.add((IRStmt) part);
            }
        }
        return new SsaFunction(name, prefix, CFG.build(stmts, prefix));
    }

    private List<String> labels(SsaFunction function) {
        return function.cfg().blocks().stream().map(CFG.BasicBlock::label).toList();
    }

    private void assertJumpTarget(SsaFunction function, String blockLabel, String target) {
        IRJump jump = (IRJump) function.cfg().labelToBlock().get(blockLabel).terminal().orElse(null);
        assertThat(jump.target()).isEqualTo(f.IRName(target));
    }
}
