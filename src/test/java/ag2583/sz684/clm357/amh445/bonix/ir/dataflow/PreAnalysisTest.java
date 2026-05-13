package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.F;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.cfg;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.key;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.must;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.site;
import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import org.junit.jupiter.api.Test;

class PreAnalysisTest {

    @Test
    void anticipatedFactsPropagateAcrossADiamond() {
        IRExpr add = F.IRBinOp(OpType.ADD, F.IRTemp("x"), F.IRTemp("y"));
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRCJump(F.IRTemp("c"), "_then", "_else"),
            F.IRLabel("_then"),
            F.IRMove(F.IRTemp("t"), add),
            F.IRJump(F.IRName("_join")),
            F.IRLabel("_else"),
            F.IRMove(F.IRTemp("u"), add),
            F.IRLabel("_join"),
            F.IRReturn()
        );

        var facts = new PreAnalysis(ExpressionUniverse.collect(cfg)).analyze(cfg);
        assertThat(must(facts.anticipated().in(site("_entry", 0)))).contains(key(add));
    }

    @Test
    void earliestAndLatestFactsExistForAPartiallyRedundantExpression() {
        IRExpr add = F.IRBinOp(OpType.ADD, F.IRTemp("x"), F.IRTemp("y"));
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRCJump(F.IRTemp("c"), "_then", "_else"),
            F.IRLabel("_then"),
            F.IRMove(F.IRTemp("t"), add),
            F.IRJump(F.IRName("_join")),
            F.IRLabel("_else"),
            F.IRMove(F.IRTemp("u"), F.IRConst(0)),
            F.IRLabel("_join"),
            F.IRMove(F.IRTemp("v"), add),
            F.IRReturn(F.IRTemp("v"))
        );

        var facts = new PreAnalysis(ExpressionUniverse.collect(cfg)).analyze(cfg);
        assertThat(must(facts.earliest(site("_join", 0)))).contains(key(add));
        assertThat(must(facts.latest(site("_join", 0)))).contains(key(add));
    }

    @Test
    void loopDoesNotMarkUnavailableExpressionsAsInsertable() {
        IRExpr add = F.IRBinOp(OpType.ADD, F.IRTemp("x"), F.IRTemp("y"));
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRCJump(F.IRTemp("c"), "_loop", "_exit"),
            F.IRLabel("_loop"),
            F.IRMove(F.IRTemp("i"), F.IRBinOp(OpType.ADD, F.IRTemp("i"), F.IRConst(1))),
            F.IRCJump(F.IRTemp("again"), "_loop", "_exit"),
            F.IRLabel("_exit"),
            F.IRMove(F.IRTemp("v"), add),
            F.IRReturn(F.IRTemp("v"))
        );

        var facts = new PreAnalysis(ExpressionUniverse.collect(cfg)).analyze(cfg);
        assertThat(must(facts.latest(site("_entry", 0)))).doesNotContain(key(add));
    }
}
