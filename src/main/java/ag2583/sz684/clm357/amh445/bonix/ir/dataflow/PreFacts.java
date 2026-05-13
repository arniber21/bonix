package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.Map;
import java.util.Set;

/// Fact bundle for lazy code motion style PRE reasoning.
public record PreFacts(
    DataflowSolver.AnalysisResult<Set<ExpressionKey>> available,
    DataflowSolver.AnalysisResult<Set<ExpressionKey>> anticipated,
    Map<StmtSite, Set<ExpressionKey>> earliest,
    DataflowSolver.AnalysisResult<Set<ExpressionKey>> postponable,
    Map<StmtSite, Set<ExpressionKey>> latest
) {
    public PreFacts {
        earliest = Map.copyOf(earliest);
        latest = Map.copyOf(latest);
    }

    public Maybe<Set<ExpressionKey>> earliest(StmtSite site) {
        return Maybe.from(earliest.get(site));
    }

    public Maybe<Set<ExpressionKey>> latest(StmtSite site) {
        return Maybe.from(latest.get(site));
    }
}
