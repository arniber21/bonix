package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.F;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.cfg;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.must;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.site;
import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AvailableCopiesAnalysisTest {

    @Test
    void copySurvivesOnlyWhenAvailableOnAllIncomingPaths() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRCJump(F.IRTemp("c"), "_then", "_else"),
            F.IRLabel("_then"),
            F.IRMove(F.IRTemp("x"), F.IRTemp("y")),
            F.IRJump(F.IRName("_join")),
            F.IRLabel("_else"),
            F.IRMove(F.IRTemp("z"), F.IRConst(0)),
            F.IRLabel("_join"),
            F.IRMove(F.IRTemp("w"), F.IRTemp("x")),
            F.IRReturn(F.IRTemp("w"))
        );

        var result = DataflowSolver.solve(cfg, new AvailableCopiesAnalysis(CopyUniverse.collect(cfg)));
        assertThat(must(result.in(site("_join", 0)))).doesNotContain(new CopyFact("x", "y"));
    }

    @Test
    void redefiningEitherSideKillsTheCopy() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRMove(F.IRTemp("x"), F.IRTemp("y")),
            F.IRMove(F.IRTemp("y"), F.IRConst(1)),
            F.IRReturn(F.IRTemp("x"))
        );

        var result = DataflowSolver.solve(cfg, new AvailableCopiesAnalysis(CopyUniverse.collect(cfg)));
        assertThat(must(result.out(site("_entry", 0)))).containsExactly(new CopyFact("x", "y"));
        assertThat(must(result.out(site("_entry", 1)))).doesNotContain(new CopyFact("x", "y"));
    }

    @Test
    void phiDestinationsKillButDoNotGenerateCopies() {
        var fact = new CopyFact("x", "y");
        var analysis = new AvailableCopiesAnalysis(Set.of(fact));
        var phi = new IRPhi("x", Map.of("_left", "y", "_right", "z"));

        assertThat(analysis.transfer(phi, Set.of(fact))).isEmpty();
    }
}
