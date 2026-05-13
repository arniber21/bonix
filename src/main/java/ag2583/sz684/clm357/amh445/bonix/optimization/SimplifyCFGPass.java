package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Conservative CFG simplifier for lowered IR.
///
/// v1 intentionally limits itself to local branch folding and unreachable block
/// cleanup. This keeps the first live optimization pass easy to reason about and
/// well covered by unit tests.
public final class SimplifyCFGPass implements IrFunctionPass {

    private final IRNodeFactory f = new IRNodeFactory_c();

    @Override
    public String name() {
        return "simplifycfg";
    }

    @Override
    public PassResult<SsaFunction> run(
        SsaFunction function,
        AnalysisManager<SsaFunction> analyses
    ) {
        analyses.getOrCompute(IrAnalyses.CFG);

        boolean changed = false;
        SsaFunction current = function;

        SimplifiedBranches branchSimplification = simplifyBranches(current);
        current = branchSimplification.function();
        changed |= branchSimplification.changed();

        ReachabilityCleanup reachabilityCleanup = pruneUnreachableBlocks(current);
        current = reachabilityCleanup.function();
        changed |= reachabilityCleanup.changed();

        PhiCleanup phiCleanup = pruneDeadPhiSources(current);
        current = phiCleanup.function();
        changed |= phiCleanup.changed();

        if (!changed) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(current.canonicalize(), PreservedAnalyses.none());
    }

    private SimplifiedBranches simplifyBranches(SsaFunction function) {
        List<CFG.BasicBlock> rewritten = new ArrayList<>(function.cfg().blocks().size());
        boolean changed = false;

        for (CFG.BasicBlock block : function.cfg().blocks()) {
            Maybe<IRStmt> newTerminal = block.terminal();
            if (block.terminal() instanceof Maybes.Some<IRStmt>(var terminal)
                && terminal instanceof IRCJump cjump) {
                Maybe<IRStmt> simplified = simplifyConditional(cjump);
                if (!sameTerminal(block.terminal(), simplified)) {
                    changed = true;
                    newTerminal = simplified;
                }
            }
            rewritten.add(new CFG.BasicBlock(block.label(), block.body(), newTerminal));
        }

        return new SimplifiedBranches(changed ? function.rebuild(rewritten) : function, changed);
    }

    private Maybe<IRStmt> simplifyConditional(IRCJump cjump) {
        if (cjump.hasFalseLabel() && cjump.trueLabel().equals(cjump.falseLabel())) {
            return Maybe.some(f.IRJump(f.IRName(cjump.trueLabel())));
        }

        if (cjump.cond() instanceof IRConst(long value)) {
            if (value != 0) {
                return Maybe.some(f.IRJump(f.IRName(cjump.trueLabel())));
            }
            if (cjump.hasFalseLabel()) {
                return Maybe.some(f.IRJump(f.IRName(cjump.falseLabel())));
            }
            return Maybe.none();
        }

        return Maybe.some(cjump);
    }

    private ReachabilityCleanup pruneUnreachableBlocks(SsaFunction function) {
        Set<String> reachable = reachableLabels(function.cfg());
        if (reachable.size() == function.cfg().blocks().size()) {
            return new ReachabilityCleanup(function, false);
        }

        List<CFG.BasicBlock> keptBlocks = function.cfg().blocks().stream()
            .filter(block -> reachable.contains(block.label()))
            .toList();
        return new ReachabilityCleanup(function.rebuild(keptBlocks), true);
    }

    private PhiCleanup pruneDeadPhiSources(SsaFunction function) {
        CFG cfg = function.cfg();
        List<CFG.BasicBlock> rewritten = new ArrayList<>(cfg.blocks().size());
        boolean changed = false;

        for (CFG.BasicBlock block : cfg.blocks()) {
            Set<String> allowedPreds = cfg.predecessors(block.label());
            List<IRStmt> newBody = new ArrayList<>(block.body().size());
            for (IRStmt stmt : block.body()) {
                if (stmt instanceof IRPhi(
                    String dest, Map<String, String> sources
                )) {
                    Map<String, String> filteredSources = new LinkedHashMap<>();
                    for (var entry : sources.entrySet()) {
                        if (allowedPreds.contains(entry.getKey())) {
                            filteredSources.put(entry.getKey(), entry.getValue());
                        }
                    }
                    if (!filteredSources.equals(sources)) {
                        changed = true;
                        newBody.add(new IRPhi(dest, filteredSources));
                    } else {
                        newBody.add(stmt);
                    }
                } else {
                    newBody.add(stmt);
                }
            }
            rewritten.add(changed
                ? new CFG.BasicBlock(block.label(), newBody, block.terminal())
                : block);
        }

        return new PhiCleanup(changed ? function.rebuild(rewritten) : function, changed);
    }

    private Set<String> reachableLabels(CFG cfg) {
        Set<String> reachable = new LinkedHashSet<>();
        ArrayDeque<String> worklist = new ArrayDeque<>();
        worklist.add(cfg.entry().label());
        while (!worklist.isEmpty()) {
            String label = worklist.removeFirst();
            if (!reachable.add(label)) {
                continue;
            }
            for (String succ : cfg.successors(label)) {
                if (!reachable.contains(succ)) {
                    worklist.addLast(succ);
                }
            }
        }
        return reachable;
    }

    private boolean sameTerminal(Maybe<IRStmt> left, Maybe<IRStmt> right) {
        return left.equals(right);
    }

    private record SimplifiedBranches(SsaFunction function, boolean changed) {}

    private record ReachabilityCleanup(SsaFunction function, boolean changed) {}

    private record PhiCleanup(SsaFunction function, boolean changed) {}
}
