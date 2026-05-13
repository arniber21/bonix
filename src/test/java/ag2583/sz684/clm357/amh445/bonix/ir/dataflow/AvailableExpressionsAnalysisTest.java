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

class AvailableExpressionsAnalysisTest {

    @Test
    void straightLineGenKillAndRedefinitionWork() {
        IRExpr add = F.IRBinOp(OpType.ADD, F.IRTemp("x"), F.IRTemp("y"));
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRMove(F.IRTemp("x"), F.IRConst(1)),
            F.IRMove(F.IRTemp("y"), F.IRConst(2)),
            F.IRMove(F.IRTemp("z"), add),
            F.IRMove(F.IRTemp("w"), add),
            F.IRMove(F.IRTemp("x"), F.IRConst(3)),
            F.IRReturn(F.IRTemp("w"))
        );

        ExpressionKey addKey = key(add);
        var result = DataflowSolver.solve(cfg, new AvailableExpressionsAnalysis(ExpressionUniverse.collect(cfg)));

        assertThat(must(result.in(site("_entry", 2)))).doesNotContain(addKey);
        assertThat(must(result.out(site("_entry", 2)))).contains(addKey);
        assertThat(must(result.in(site("_entry", 3)))).contains(addKey);
        assertThat(must(result.out(site("_entry", 4)))).doesNotContain(addKey);
    }

    @Test
    void diamondJoinUsesIntersectionNotUnion() {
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

        var result = DataflowSolver.solve(cfg, new AvailableExpressionsAnalysis(ExpressionUniverse.collect(cfg)));
        assertThat(must(result.in(site("_join", 0)))).doesNotContain(key(add));
    }

    @Test
    void loopReachesFixpointCorrectly() {
        IRExpr add = F.IRBinOp(OpType.ADD, F.IRTemp("x"), F.IRTemp("y"));
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRJump(F.IRName("_loop")),
            F.IRLabel("_loop"),
            F.IRMove(F.IRTemp("z"), add),
            F.IRCJump(F.IRTemp("c"), "_loop", "_exit"),
            F.IRLabel("_exit"),
            F.IRMove(F.IRTemp("w"), add),
            F.IRReturn(F.IRTemp("w"))
        );

        var result = DataflowSolver.solve(cfg, new AvailableExpressionsAnalysis(ExpressionUniverse.collect(cfg)));
        assertThat(must(result.in(site("_exit", 0)))).contains(key(add));
    }

    @Test
    void mutableMemLoadsAreExcluded() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRMove(F.IRTemp("x"), F.IRMem(F.IRTemp("p"))),
            F.IRReturn(F.IRTemp("x"))
        );

        assertThat(ExpressionUniverse.collect(cfg)).isEmpty();
    }

    @Test
    void arrayLengthLoadsAreTrackedAsImmutableExpressions() {
        IRExpr len = F.IRMem(F.IRBinOp(OpType.SUB, F.IRTemp("arr"), F.IRConst(8)));
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRMove(F.IRTemp("len"), len),
            F.IRReturn(F.IRTemp("len"))
        );

        ExpressionKey lenKey = key(len);
        var universe = ExpressionUniverse.collect(cfg);
        var result = DataflowSolver.solve(cfg, new AvailableExpressionsAnalysis(universe));

        assertThat(universe).contains(lenKey);
        assertThat(must(result.out(site("_entry", 0)))).contains(lenKey);
    }
}
