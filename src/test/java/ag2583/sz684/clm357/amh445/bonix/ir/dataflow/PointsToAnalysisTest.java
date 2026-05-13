package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.F;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.cfg;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.must;
import static ag2583.sz684.clm357.amh445.bonix.ir.dataflow.DataflowTestSupport.site;
import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PointsToAnalysisTest {

    @Test
    void freshEtaAllocCreatesDistinctAllocationSites() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(8))),
            F.IRMove(F.IRTemp("a"), F.IRTemp("_RV1")),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(8))),
            F.IRMove(F.IRTemp("b"), F.IRTemp("_RV1")),
            F.IRReturn(F.IRTemp("a"), F.IRTemp("b"))
        );

        var result = DataflowSolver.solve(cfg, new PointsToAnalysis("_Ifoo_p", cfg));
        var state = must(result.out(site("_entry", 3)));

        assertThat(state.env().get("a")).isInstanceOf(PointsToValue.Locations.class);
        assertThat(state.env().get("b")).isInstanceOf(PointsToValue.Locations.class);
        var aSites = ((PointsToValue.Locations) state.env().get("a")).sites();
        var bSites = ((PointsToValue.Locations) state.env().get("b")).sites();
        assertThat(aSites).hasSize(1);
        assertThat(bSites).hasSize(1);
        assertThat(aSites).isNotEqualTo(bSites);
    }

    @Test
    void tempCopiesAndPhiJoinsUnionPointeeSets() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRCJump(F.IRTemp("c"), "_left", "_right"),
            F.IRLabel("_left"),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(8))),
            F.IRMove(F.IRTemp("a"), F.IRTemp("_RV1")),
            F.IRJump(F.IRName("_join")),
            F.IRLabel("_right"),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(8))),
            F.IRMove(F.IRTemp("b"), F.IRTemp("_RV1")),
            F.IRLabel("_join"),
            new ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi("p", Map.of("_left", "a", "_right", "b")),
            F.IRReturn(F.IRTemp("p"))
        );

        var result = DataflowSolver.solve(cfg, new PointsToAnalysis("_Ifoo_p", cfg));
        var state = must(result.out(site("_join", 0)));

        assertThat(state.env().get("p")).isInstanceOf(PointsToValue.Locations.class);
        assertThat(((PointsToValue.Locations) state.env().get("p")).sites()).hasSize(2);
    }

    @Test
    void recordFieldStoreAndLoadIsFieldSensitive() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRCallStmt(F.IRName("_IPair_r4Pairii"), 1, List.of(F.IRConst(1), F.IRConst(2))),
            F.IRMove(F.IRTemp("rec"), F.IRTemp("_RV1")),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(8))),
            F.IRMove(F.IRMem(F.IRTemp("rec")), F.IRTemp("_RV1")),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(8))),
            F.IRMove(
                F.IRMem(F.IRBinOp(OpType.ADD, F.IRTemp("rec"), F.IRConst(8))),
                F.IRTemp("_RV1")
            ),
            F.IRMove(F.IRTemp("x"), F.IRMem(F.IRTemp("rec"))),
            F.IRReturn(F.IRTemp("x"))
        );

        var result = DataflowSolver.solve(cfg, new PointsToAnalysis("_Ifoo_p", cfg));
        var state = must(result.out(site("_entry", 6)));
        var field0 = ((PointsToValue.Locations) state.env().get("x")).sites();
        var field1 = ((PointsToValue.Locations) state.env().get("_RV1")).sites();

        assertThat(field0).hasSize(1);
        assertThat(field0).isNotEqualTo(field1);
    }

    @Test
    void arrayElementsUseASummarizedLocation() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(32))),
            F.IRMove(F.IRTemp("base"), F.IRTemp("_RV1")),
            F.IRMove(F.IRMem(F.IRTemp("base")), F.IRConst(3)),
            F.IRMove(F.IRTemp("arr"), F.IRBinOp(OpType.ADD, F.IRTemp("base"), F.IRConst(8))),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(8))),
            F.IRMove(
                F.IRMem(F.IRBinOp(OpType.ADD, F.IRTemp("arr"), F.IRBinOp(OpType.MUL, F.IRTemp("i"), F.IRConst(8)))),
                F.IRTemp("_RV1")
            ),
            F.IRMove(F.IRTemp("x"), F.IRMem(F.IRTemp("arr"))),
            F.IRReturn(F.IRTemp("x"))
        );

        var result = DataflowSolver.solve(cfg, new PointsToAnalysis("_Ifoo_p", cfg));
        var state = must(result.out(site("_entry", 6)));

        assertThat(state.env().get("x")).isInstanceOf(PointsToValue.Locations.class);
        assertThat(((PointsToValue.Locations) state.env().get("x")).sites())
            .isEqualTo(((PointsToValue.Locations) state.env().get("_RV1")).sites());
    }

    @Test
    void unknownCallHavocsMutableHeapButPreservesKnownArrayLengths() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(32))),
            F.IRMove(F.IRTemp("base"), F.IRTemp("_RV1")),
            F.IRMove(F.IRMem(F.IRTemp("base")), F.IRConst(3)),
            F.IRMove(F.IRTemp("arr"), F.IRBinOp(OpType.ADD, F.IRTemp("base"), F.IRConst(8))),
            F.IRCallStmt(F.IRName("_eta_alloc"), 1, List.of(F.IRConst(8))),
            F.IRMove(F.IRMem(F.IRTemp("arr")), F.IRTemp("_RV1")),
            F.IRCallStmt(F.IRName("_Iunknown_p"), 0, List.of()),
            F.IRReturn()
        );

        var result = DataflowSolver.solve(cfg, new PointsToAnalysis("_Ifoo_p", cfg));
        var state = must(result.out(site("_entry", 7)));
        AllocationSite arraySite = ((PointsToValue.Locations) state.env().get("base")).sites().iterator().next();

        assertThat(state.heap()).containsKey(new HeapLocation.ArrayLength(arraySite));
        assertThat(state.heap().get(new HeapLocation.ArrayElements(arraySite)))
            .isEqualTo(new PointsToValue.Unknown());
    }

    @Test
    void unresolvedHeapAccessDegradesToUnknown() {
        CFG cfg = cfg(
            F.IRLabel("_entry"),
            F.IRMove(F.IRTemp("x"), F.IRMem(F.IRTemp("p"))),
            F.IRReturn(F.IRTemp("x"))
        );

        var result = DataflowSolver.solve(cfg, new PointsToAnalysis("_Ifoo_p", cfg));
        var state = must(result.out(site("_entry", 0)));

        assertThat(state.env().get("x")).isEqualTo(new PointsToValue.Unknown());
    }
}
