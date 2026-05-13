package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.DominatorTree;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRGet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRUndef;
import ag2583.sz684.clm357.amh445.bonix.ir.dataflow.ExpressionKey;
import ag2583.sz684.clm357.amh445.bonix.ir.dataflow.IRSemantics;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/// Dominator-tree-scoped Global Value Numbering / Common Subexpression
/// Elimination.
///
/// **Invariant: this pass requires the input to be in SSA form** (every
/// temp defined at most once). The pipeline constructs SSA before the SSA
/// phase and destructs after; running this pass on hybrid/non-SSA IR will
/// produce incorrect results because it relies on the single-def property
/// to skip kill-on-write bookkeeping.
///
/// Replacement: at each statement, a pure scalar expression or immutable
/// load whose value is already held by a temp defined by a dominating
/// statement is rewritten to reference that temp. DFS over the dominator
/// tree threads an `ExpressionKey → defining temp` map; entries added at
/// a node are popped on backtrack so siblings in the dom tree don't share.
public final class GVNCSEPass implements IrFunctionPass {

    @Override
    public String name() {
        return "gvn-cse";
    }

    @Override
    public PassResult<SsaFunction> run(SsaFunction function,
        AnalysisManager<SsaFunction> analyses) {
        analyses.getOrCompute(IrAnalyses.CFG);
        DominatorTree dom = analyses.getOrCompute(IrAnalyses.DOMINATORS);

        Map<String, CFG.BasicBlock> rewrittenBlocks = new HashMap<>();
        boolean[] changed = {false};

        String entry = function.cfg().entry().label();
        visit(entry, function.cfg(), dom, rewrittenBlocks,
            new HashMap<>(), changed);

        if (!changed[0]) {
            return PassResult.unchanged(function);
        }
        List<CFG.BasicBlock> newBlocks = new ArrayList<>(
            function.cfg().blocks().size());
        for (CFG.BasicBlock b : function.cfg().blocks()) {
            newBlocks.add(rewrittenBlocks.getOrDefault(b.label(), b));
        }
        return PassResult.changed(function.rebuild(newBlocks).canonicalize(),
            PreservedAnalyses.none());
    }

    private void visit(String label, CFG cfg, DominatorTree dom,
        Map<String, CFG.BasicBlock> rewrittenBlocks,
        Map<ExpressionKey, String> available, boolean[] changed) {

        CFG.BasicBlock block = cfg.labelToBlock().get(label);
        List<ExpressionKey> addedHere = new ArrayList<>();
        List<IRStmt> newAllStmts = new ArrayList<>(block.allStmts().size());
        boolean blockChanged = false;

        for (IRStmt stmt : block.allStmts()) {
            IRStmt rewritten = rewriteStmt(stmt, available);
            if (!rewritten.equals(stmt)) {
                blockChanged = true;
            }
            newAllStmts.add(rewritten);

            // Record def of pure expression for descendants to reuse.
            if (rewritten instanceof IRMove(IRTemp(String t), IRExpr src)) {
                Maybe<ExpressionKey> key = IRSemantics.expressionKey(src);
                if (key instanceof Maybes.Some<ExpressionKey>(ExpressionKey k)
                    && !available.containsKey(k)) {
                    available.put(k, t);
                    addedHere.add(k);
                }
            }
        }

        if (blockChanged) {
            // Re-split into body + terminal.
            List<IRStmt> newBody = new ArrayList<>();
            Maybe<IRStmt> terminal = Maybe.none();
            for (int i = 0; i < newAllStmts.size(); i++) {
                IRStmt s = newAllStmts.get(i);
                if (i == newAllStmts.size() - 1 && isTerminal(s)) {
                    terminal = Maybe.some(s);
                } else {
                    newBody.add(s);
                }
            }
            rewrittenBlocks.put(label,
                new CFG.BasicBlock(label, newBody, terminal));
            changed[0] = true;
        }

        for (String child : dom.children(label)) {
            visit(child, cfg, dom, rewrittenBlocks, available, changed);
        }

        // Pop scope.
        for (ExpressionKey k : addedHere) {
            available.remove(k);
        }
    }

    private static boolean isTerminal(IRStmt s) {
        return s instanceof IRJump || s instanceof IRCJump
            || s instanceof IRReturn;
    }

    private static IRStmt rewriteStmt(IRStmt stmt,
        Map<ExpressionKey, String> avail) {
        return switch (stmt) {
            case IRMove(IRTemp t, IRExpr src) ->
                new IRMove(t, rewriteExpr(src, avail));
            case IRMove(IRExpr target, IRExpr src) -> new IRMove(
                rewriteExpr(target, avail), rewriteExpr(src, avail));
            case IRCJump(IRExpr cond, String tl, String fl) ->
                new IRCJump(rewriteExpr(cond, avail), tl, fl);
            case IRReturn(List<IRExpr> rets) -> new IRReturn(
                rets.stream().map(e -> rewriteExpr(e, avail)).toList());
            case IRCallStmt(IRExpr target, long n, List<IRExpr> args) ->
                new IRCallStmt(rewriteExpr(target, avail), n,
                    args.stream().map(a -> rewriteExpr(a, avail)).toList());
            case IRExp(IRExpr e) -> new IRExp(rewriteExpr(e, avail));
            case IRSet(String name, IRExpr v) ->
                new IRSet(name, rewriteExpr(v, avail));
            default -> stmt;
        };
    }

    private static IRExpr rewriteExpr(IRExpr expr,
        Map<ExpressionKey, String> avail) {
        return switch (expr) {
            case IRBinOp(var op, IRExpr l, IRExpr r) -> {
                IRExpr lp = rewriteExpr(l, avail);
                IRExpr rp = rewriteExpr(r, avail);
                IRBinOp rebuilt = new IRBinOp(op, lp, rp);
                yield reuseIfAvailable(rebuilt, avail);
            }
            case IRMem(IRExpr addr, var memType) -> {
                IRMem rebuilt = new IRMem(rewriteExpr(addr, avail), memType);
                yield reuseIfAvailable(rebuilt, avail);
            }
            case IRCall(IRExpr target, List<IRExpr> args) -> new IRCall(
                rewriteExpr(target, avail),
                args.stream().map(a -> rewriteExpr(a, avail)).toList());
            case IRConst _, IRTemp _, IRName _, IRGet _, IRUndef _ -> expr;
            default -> expr;
        };
    }

    private static IRExpr reuseIfAvailable(IRExpr expr,
        Map<ExpressionKey, String> avail) {
        Maybe<ExpressionKey> keyMaybe = IRSemantics.expressionKey(expr);
        if (keyMaybe instanceof Maybes.Some<ExpressionKey>(ExpressionKey k)
            && avail.containsKey(k)) {
            return new IRTemp(avail.get(k));
        }
        return expr;
    }
}
