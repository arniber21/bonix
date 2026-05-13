package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.ArrayList;
import java.util.List;

/// Self-recursive tail-call elimination.
///
/// For each block whose terminal is `IRReturn`, looks for the pattern:
///
///     ... no intervening side-effecting statements ...
///     IRCallStmt(IRName(currentFunctionName), n, args)
///     IRReturn(... matching the call's _RV temps, or empty for void ...)
///
/// and rewrites it as:
///
///     ... pre-call statements ...
///     <fresh tmp_i = arg_i, in order>     // evaluate args first
///     <_ARG_(i+1) = tmp_i>                // then bind into the parameter
///                                          // receiver temps the function
///                                          // reads from at entry
///     IRJump(entry_label)                  // loop back
///
/// The function never calls itself; tail recursion becomes a loop and the
/// stack stays bounded. Cross-function (sibling) tail calls are NOT handled
/// here — they require backend frame-teardown coordination and are deferred.
///
/// **Match shape**:
/// - The latest self-`IRCallStmt` in the block is in *tail position*: every
///   statement between it and the terminal `IRReturn` is a side-effect-free
///   `IRMove(IRTemp(t), pureExpr)` — typically the codegen-emitted captures
///   `IRMove(IRTemp(_tN), IRTemp(_RV1))`. We treat these as dead in the
///   loop-rewritten form (the function never returns this iteration's
///   value) and drop them; DCE collects the rest.
/// - Multi-return (any arity): handled. If the lowering injects non-temp-to-temp
///   moves (e.g., return-buffer writes) between the call and the terminal
///   `IRReturn`, the tail-position check above catches them and bails
///   naturally — no explicit arity guard is needed.
public final class SelfRecursiveTailCallPass implements IrFunctionPass {

    private static final String TCO_TMP_PREFIX = "_tco_arg_";

    @Override
    public String name() {
        return "self-recursive-tco";
    }

    @Override
    public PassResult<SsaFunction> run(SsaFunction function,
        AnalysisManager<SsaFunction> analyses) {
        analyses.getOrCompute(IrAnalyses.CFG);

        String entryLabel = function.cfg().entry().label();
        String funcName = function.name();
        int counter = 0;
        boolean anyChange = false;
        List<CFG.BasicBlock> rewritten = new ArrayList<>(
            function.cfg().blocks().size());

        for (CFG.BasicBlock block : function.cfg().blocks()) {
            Rewrite r = tryRewrite(block, funcName, entryLabel, counter);
            if (r.changed()) {
                anyChange = true;
                counter = r.nextCounter();
                rewritten.add(r.block());
            } else {
                rewritten.add(block);
            }
        }

        if (!anyChange) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(function.rebuild(rewritten).canonicalize(),
            PreservedAnalyses.none());
    }

    private record Rewrite(CFG.BasicBlock block, boolean changed,
                           int nextCounter) {

    }

    private static Rewrite tryRewrite(CFG.BasicBlock block, String funcName,
        String entryLabel, int counter) {

        if (!(block.terminal() instanceof
            ag2583.sz684.clm357.amh445.util.maybe.Maybes.Some<IRStmt>(
                IRStmt term))) {
            return new Rewrite(block, false, counter);
        }
        if (!(term instanceof IRReturn(List<IRExpr> retVals))) {
            return new Rewrite(block, false, counter);
        }
        List<IRStmt> body = block.body();
        if (body.isEmpty()) {
            return new Rewrite(block, false, counter);
        }
        // Find the latest IRCallStmt to self in this block.
        int callIdx = -1;
        for (int i = body.size() - 1; i >= 0; i--) {
            if (body.get(i) instanceof IRCallStmt(
                IRExpr target, long _, List<IRExpr> _)
                && target instanceof IRName(String calleeName)
                && calleeName.equals(funcName)) {
                callIdx = i;
                break;
            }
        }
        if (callIdx < 0) {
            return new Rewrite(block, false, counter);
        }
        IRCallStmt call = (IRCallStmt) body.get(callIdx);
        long nReturns = call.nReturns();
        List<IRExpr> args = call.args();
        // Tail-position check: every statement between the call and the
        // terminal must be a temp-to-temp move whose source is _RV_i (or a
        // transitively-renamed alias of one). Anything else — arithmetic,
        // memory ops, calls — means the call's return participates in a
        // non-trivial computation, so the call is NOT in tail position.
        java.util.Set<String> returnDerived = new java.util.HashSet<>();
        for (int i = 1; i <= nReturns; i++) {
            returnDerived.add("_RV" + i);
        }
        for (int i = callIdx + 1; i < body.size(); i++) {
            if (!(body.get(i) instanceof IRMove(IRTemp(String t),
                IRTemp(String s)))) {
                return new Rewrite(block, false, counter);
            }
            if (!returnDerived.contains(s)) {
                return new Rewrite(block, false, counter);
            }
            returnDerived.add(t);
        }
        // The IRReturn must return only return-derived temps, in the right
        // count and shape.
        if (retVals.size() != nReturns) {
            return new Rewrite(block, false, counter);
        }
        for (IRExpr v : retVals) {
            if (!(v instanceof IRTemp(String n)
                && returnDerived.contains(n))) {
                return new Rewrite(block, false, counter);
            }
        }
        // Build the rewritten body.
        // 1. Keep all body stmts BEFORE the IRCallStmt. Drop the call and
        //    everything after it (the trailing return-capture moves are dead
        //    once we loop instead of returning; DCE will tidy any survivors).
        List<IRStmt> newBody = new ArrayList<>(callIdx + args.size() * 2);
        for (int i = 0; i < callIdx; i++) {
            newBody.add(body.get(i));
        }
        // 2. Evaluate each arg into a fresh temp (parallel-eval semantics:
        //    each arg sees the original _ARGn values, not partially-updated).
        List<String> argTmps = new ArrayList<>(args.size());
        int nextCounter = counter;
        for (IRExpr arg : args) {
            String tmp = TCO_TMP_PREFIX + nextCounter++;
            argTmps.add(tmp);
            newBody.add(new IRMove(new IRTemp(tmp), arg));
        }
        // 3. Copy temps into _ARGn (1-indexed).
        for (int i = 0; i < args.size(); i++) {
            newBody.add(new IRMove(
                new IRTemp("_ARG" + (i + 1)),
                new IRTemp(argTmps.get(i))));
        }

        // 4. Replace terminal with jump to entry.
        return new Rewrite(
            new CFG.BasicBlock(block.label(), newBody,
                Maybe.some(new IRJump(new IRName(entryLabel)))),
            true,
            nextCounter
        );
    }

}
