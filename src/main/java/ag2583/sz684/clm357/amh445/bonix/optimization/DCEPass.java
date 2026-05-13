package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRESeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRGet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRUndef;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Conservative dead-code elimination for SSA IR.
///
/// v1 only removes temp-defining statements whose results are unused and whose
/// right-hand sides are side-effect-free and non-trapping.
public final class DCEPass implements IrFunctionPass {

    @Override
    public String name() {
        return "dce";
    }

    @Override
    public PassResult<SsaFunction> run(
        SsaFunction function,
        AnalysisManager<SsaFunction> analyses
    ) {
        analyses.getOrCompute(IrAnalyses.CFG);

        SsaFunction current = function;
        boolean changed = false;

        while (true) {
            EliminationRound round = eliminateOnce(current);
            current = round.function();
            changed |= round.changed();
            if (!round.changed()) {
                break;
            }
        }

        if (!changed) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(current.canonicalize(), PreservedAnalyses.none());
    }

    private EliminationRound eliminateOnce(SsaFunction function) {
        Map<String, Integer> useCounts = useCounts(function);
        List<CFG.BasicBlock> rewritten = new ArrayList<>(function.cfg().blocks().size());
        boolean changed = false;

        for (CFG.BasicBlock block : function.cfg().blocks()) {
            List<IRStmt> newBody = new ArrayList<>(block.body().size());
            for (IRStmt stmt : block.body()) {
                if (isDead(stmt, useCounts)) {
                    changed = true;
                    continue;
                }
                newBody.add(stmt);
            }
            rewritten.add(changed
                ? new CFG.BasicBlock(block.label(), newBody, block.terminal())
                : block);
        }

        return new EliminationRound(changed ? function.rebuild(rewritten) : function, changed);
    }

    private Map<String, Integer> useCounts(SsaFunction function) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (CFG.BasicBlock block : function.cfg().blocks()) {
            for (IRStmt stmt : block.allStmts()) {
                for (String use : usesOfStmt(stmt)) {
                    counts.merge(use, 1, Integer::sum);
                }
            }
        }
        return counts;
    }

    private boolean isDead(IRStmt stmt, Map<String, Integer> useCounts) {
        Set<String> defs = switch (stmt) {
            case IRMove(IRTemp(var temp), _) -> Set.of(temp);
            case IRPhi(var dest, _) -> Set.of(dest);
            default -> Set.of();
        };
        if (defs.isEmpty()) {
            return false;
        }
        if (defs.stream().anyMatch(def -> useCounts.getOrDefault(def, 0) != 0)) {
            return false;
        }
        return isSafelyRemovable(stmt);
    }

    private boolean isSafelyRemovable(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(IRTemp _, var source) -> isPureAndNonTrapping(source);
            case IRPhi _ -> true;
            default -> false;
        };
    }

    private Set<String> usesOfStmt(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(IRTemp _, var source) -> usesOfExpr(source);
            case IRMove(var target, var source) -> union(usesOfExpr(target), usesOfExpr(source));
            case ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump(var cond, _, _) -> usesOfExpr(cond);
            case ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn(var rets) -> collectExprUses(rets);
            case ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt(var target, _, var args) -> {
                List<IRExpr> exprs = new ArrayList<>(args.size() + 1);
                exprs.add(target);
                exprs.addAll(args);
                yield collectExprUses(exprs);
            }
            case ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExp(var expr) -> usesOfExpr(expr);
            case ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSet(_, var value) -> usesOfExpr(value);
            case IRPhi(_, var sources) -> Set.copyOf(sources.values());
            default -> Set.of();
        };
    }

    private Set<String> collectExprUses(List<IRExpr> exprs) {
        Set<String> uses = new java.util.LinkedHashSet<>();
        for (IRExpr expr : exprs) {
            uses.addAll(usesOfExpr(expr));
        }
        return Set.copyOf(uses);
    }

    private Set<String> usesOfExpr(IRExpr expr) {
        return switch (expr) {
            case IRTemp(var name) -> Set.of(name);
            case IRBinOp(_, var left, var right) -> union(usesOfExpr(left), usesOfExpr(right));
            case IRMem(var inner, _) -> usesOfExpr(inner);
            case IRCall(var target, var args) -> {
                List<IRExpr> exprs = new ArrayList<>(args.size() + 1);
                exprs.add(target);
                exprs.addAll(args);
                yield collectExprUses(exprs);
            }
            case IRConst _, IRName _, IRGet _, IRUndef _ -> Set.of();
            case IRESeq _ -> throw new IllegalStateException("IRESeq should not appear in lowered SSA IR");
        };
    }

    private boolean isPureAndNonTrapping(IRExpr expr) {
        return switch (expr) {
            case IRConst _, IRTemp _, IRName _, IRGet _, IRUndef _ -> true;
            case IRMem _, IRCall _ -> false;
            case IRBinOp(var opType, var left, var right) -> switch (opType) {
                case DIV, MOD -> false;
                default -> isPureAndNonTrapping(left) && isPureAndNonTrapping(right);
            };
            case IRESeq _ -> throw new IllegalStateException("IRESeq should not appear in lowered SSA IR");
        };
    }

    private Set<String> union(Set<String> left, Set<String> right) {
        Set<String> result = new java.util.LinkedHashSet<>(left);
        result.addAll(right);
        return Set.copyOf(result);
    }

    private record EliminationRound(SsaFunction function, boolean changed) {}
}
