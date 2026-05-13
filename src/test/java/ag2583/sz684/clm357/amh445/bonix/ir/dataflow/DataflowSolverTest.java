package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.F;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.cfg;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.must;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.site;
import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DataflowSolverTest {

    @Test
    void forwardStatementFactsFollowTransferOrder() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRMove(F.IRTemp("x"), F.IRConst(1)),
            F.IRMove(F.IRTemp("y"), F.IRTemp("x")),
            F.IRReturn(F.IRTemp("y"))
        );

        IRStmt defX = cfg.blocks().getFirst().allStmts().get(0);
        IRStmt defY = cfg.blocks().getFirst().allStmts().get(1);
        var dx = new ReachingDefsAnalysis.Definition("x", System.identityHashCode(defX));
        var dy = new ReachingDefsAnalysis.Definition("y", System.identityHashCode(defY));

        var result = DataflowSolver.solve(cfg, new ReachingDefsAnalysis());

        assertThat(must(result.in(site("_entry", 0)))).isEmpty();
        assertThat(must(result.out(site("_entry", 0)))).containsExactly(dx);
        assertThat(must(result.in(site("_entry", 1)))).containsExactly(dx);
        assertThat(must(result.out(site("_entry", 1)))).containsExactlyInAnyOrder(dx, dy);
        assertThat(must(result.blockIn("_entry"))).isEmpty();
        assertThat(must(result.blockOut("_entry"))).containsExactlyInAnyOrder(dx, dy);
    }

    @Test
    void backwardStatementFactsFollowTransferOrder() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRMove(F.IRTemp("x"), F.IRConst(1)),
            F.IRMove(F.IRTemp("y"), F.IRTemp("x")),
            F.IRReturn(F.IRTemp("y"))
        );

        var result = DataflowSolver.solve(cfg, new LiveVariableAnalysis());

        assertThat(must(result.out(site("_entry", 2)))).isEmpty();
        assertThat(must(result.in(site("_entry", 2)))).containsExactly("y");
        assertThat(must(result.out(site("_entry", 1)))).containsExactly("y");
        assertThat(must(result.in(site("_entry", 1)))).containsExactly("x");
        assertThat(must(result.out(site("_entry", 0)))).containsExactly("x");
        assertThat(must(result.in(site("_entry", 0)))).isEmpty();
        assertThat(must(result.blockIn("_entry"))).isEmpty();
        assertThat(must(result.blockOut("_entry"))).isEmpty();
    }
}
