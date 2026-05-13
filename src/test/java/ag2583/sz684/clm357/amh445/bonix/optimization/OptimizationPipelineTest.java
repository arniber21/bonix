package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.DominatorTree;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import java.util.List;
import org.junit.jupiter.api.Test;

class OptimizationPipelineTest {

    private final IRNodeFactory f = new IRNodeFactory_c();

    @Test
    void rewriteHelpersAreImmutableAndRebuildCanonicalOrder() {
        CFG cfg = CFG.build(List.of(
            f.IRLabel("L0"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRReturn(f.IRTemp("x"))
        ), "test_bb");
        SsaFunction original = new SsaFunction("test", "test_bb", cfg);

        SsaFunction rewritten = original.insertBefore(
            new StmtSite("L0", 1),
            List.of(f.IRMove(f.IRTemp("y"), f.IRConst(2)))
        );

        assertThat(original.statement(new StmtSite("L0", 0))).hasValueSatisfying(stmt -> {
            IRMove move = (IRMove) stmt;
            assertThat(move.target()).isEqualTo(f.IRTemp("x"));
        });
        assertThat(rewritten.statement(new StmtSite("L0", 0))).hasValueSatisfying(stmt -> {
            IRMove move = (IRMove) stmt;
            assertThat(move.target()).isEqualTo(f.IRTemp("x"));
        });
        assertThat(rewritten.statement(new StmtSite("L0", 1))).hasValueSatisfying(stmt -> {
            IRMove move = (IRMove) stmt;
            assertThat(move.target()).isEqualTo(f.IRTemp("y"));
        });
        assertThat(rewritten.cfg().blocks()).hasSize(1);
        assertThat(rewritten.cfg().blocks().getFirst().allStmts()).hasSize(3);
    }

    @Test
    void loopInfoFindsNaturalLoopFromBackedge() {
        CFG cfg = CFG.build(List.of(
            f.IRLabel("entry"),
            f.IRJump(f.IRName("header")),
            f.IRLabel("header"),
            f.IRCJump(f.IRTemp("cond"), "body", "exit"),
            f.IRLabel("body"),
            f.IRJump(f.IRName("header")),
            f.IRLabel("exit"),
            f.IRReturn()
        ), "loop_bb");

        SsaFunction function = new SsaFunction("loop", "loop_bb", cfg);
        LoopInfo loopInfo = LoopInfo.compute(function, DominatorTree.compute(cfg));

        assertThat(loopInfo.naturalLoops()).singleElement().satisfies(loop -> {
            assertThat(loop.header()).isEqualTo("header");
            assertThat(loop.latches()).containsExactly("body");
            assertThat(loop.body()).contains("header", "body");
        });
    }
}
