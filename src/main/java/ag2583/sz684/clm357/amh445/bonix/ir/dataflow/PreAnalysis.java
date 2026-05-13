package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Derives lazy-code-motion placement facts without mutating the IR.
public final class PreAnalysis {

    private final Set<ExpressionKey> universe;

    public PreAnalysis(Set<ExpressionKey> universe) {
        this.universe = Set.copyOf(universe);
    }

    public PreFacts analyze(CFG cfg) {
        var available = DataflowSolver.solve(cfg, new AvailableExpressionsAnalysis(universe));
        var anticipated = DataflowSolver.solve(cfg, new AnticipatedExpressionsAnalysis(universe));

        Map<StmtSite, Set<ExpressionKey>> earliest = computeEarliest(cfg, available, anticipated);
        Map<IRStmt, Set<ExpressionKey>> earliestByStmt = mapEarliestByStmt(cfg, earliest);

        var postponable = DataflowSolver.solve(
            cfg,
            new PostponableExpressionsAnalysis(universe, earliestByStmt)
        );
        Map<StmtSite, Set<ExpressionKey>> latest = computeLatest(cfg, earliest, postponable);

        return new PreFacts(available, anticipated, earliest, postponable, latest);
    }

    private Map<StmtSite, Set<ExpressionKey>> computeEarliest(
        CFG cfg,
        DataflowSolver.AnalysisResult<Set<ExpressionKey>> available,
        DataflowSolver.AnalysisResult<Set<ExpressionKey>> anticipated
    ) {
        var earliest = new LinkedHashMap<StmtSite, Set<ExpressionKey>>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            List<IRStmt> stmts = block.allStmts();
            for (int i = 0; i < stmts.size(); i++) {
                StmtSite site = new StmtSite(block.label(), i);
                Set<ExpressionKey> anticipatedIn = anticipated.in(site).orElse(Set.of());
                Set<ExpressionKey> availableIn = available.in(site).orElse(Set.of());
                var set = new LinkedHashSet<>(anticipatedIn);
                set.removeAll(availableIn);
                earliest.put(site, Set.copyOf(set));
            }
        }
        return Map.copyOf(earliest);
    }

    private Map<IRStmt, Set<ExpressionKey>> mapEarliestByStmt(CFG cfg, Map<StmtSite, Set<ExpressionKey>> earliest) {
        var byStmt = new IdentityHashMap<IRStmt, Set<ExpressionKey>>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            List<IRStmt> stmts = block.allStmts();
            for (int i = 0; i < stmts.size(); i++) {
                byStmt.put(stmts.get(i), earliest.getOrDefault(new StmtSite(block.label(), i), Set.of()));
            }
        }
        return byStmt;
    }

    private Map<StmtSite, Set<ExpressionKey>> computeLatest(
        CFG cfg,
        Map<StmtSite, Set<ExpressionKey>> earliest,
        DataflowSolver.AnalysisResult<Set<ExpressionKey>> postponable
    ) {
        var latest = new LinkedHashMap<StmtSite, Set<ExpressionKey>>();
        Map<StmtSite, Set<ExpressionKey>> ready = new LinkedHashMap<>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            List<IRStmt> stmts = block.allStmts();
            for (int i = 0; i < stmts.size(); i++) {
                StmtSite site = new StmtSite(block.label(), i);
                var siteReady = new LinkedHashSet<>(earliest.getOrDefault(site, Set.of()));
                siteReady.addAll(postponable.in(site).orElse(Set.of()));
                ready.put(site, Set.copyOf(siteReady));
            }
        }

        for (CFG.BasicBlock block : cfg.blocks()) {
            List<IRStmt> stmts = block.allStmts();
            for (int i = 0; i < stmts.size(); i++) {
                IRStmt stmt = stmts.get(i);
                StmtSite site = new StmtSite(block.label(), i);
                Set<ExpressionKey> readyHere = ready.getOrDefault(site, Set.of());
                Set<ExpressionKey> succReadyIntersection = successorReadyIntersection(cfg, ready, block, i);

                var placement = new LinkedHashSet<ExpressionKey>();
                Set<ExpressionKey> usedHere = IRSemantics.generatedExpressions(stmt);
                for (ExpressionKey key : readyHere) {
                    if (usedHere.contains(key) || !succReadyIntersection.contains(key)) {
                        placement.add(key);
                    }
                }
                latest.put(site, Set.copyOf(placement));
            }
        }

        return Map.copyOf(latest);
    }

    private Set<ExpressionKey> successorReadyIntersection(
        CFG cfg,
        Map<StmtSite, Set<ExpressionKey>> ready,
        CFG.BasicBlock block,
        int stmtIndex
    ) {
        List<StmtSite> successors = successorSites(cfg, block, stmtIndex);
        if (successors.isEmpty()) return Set.of();

        Set<ExpressionKey> result = null;
        for (StmtSite succ : successors) {
            Set<ExpressionKey> readyAtSucc = ready.getOrDefault(succ, Set.of());
            if (result == null) {
                result = new LinkedHashSet<>(readyAtSucc);
            } else {
                result.retainAll(readyAtSucc);
            }
        }
        return result == null ? Set.of() : Set.copyOf(result);
    }

    private List<StmtSite> successorSites(CFG cfg, CFG.BasicBlock block, int stmtIndex) {
        List<IRStmt> stmts = block.allStmts();
        if (stmtIndex + 1 < stmts.size()) {
            return List.of(new StmtSite(block.label(), stmtIndex + 1));
        }

        var successors = new LinkedHashSet<StmtSite>();
        for (String succLabel : cfg.successors(block.label())) {
            CFG.BasicBlock succBlock = cfg.labelToBlock().get(succLabel);
            if (succBlock != null && !succBlock.allStmts().isEmpty()) {
                successors.add(new StmtSite(succLabel, 0));
            }
        }
        return List.copyOf(successors);
    }
}
