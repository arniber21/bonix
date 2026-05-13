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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/// Cross-function (sibling) tail-call recognizer — IR analysis pass.
///
/// Identifies calls in blocks whose terminal is `IRReturn` and where every
/// statement between the call and the `IRReturn` is a side-effect-free
/// `IRMove(IRTemp, IRTemp)` of `_RV` descendants (exactly the same tail-
/// position check as [SelfRecursiveTailCallPass], but for *any* callee name).
///
/// **This pass does NOT rewrite.** It collects confirmed sibling tail-call
/// sites and publishes them via [SiblingTailCallFacts] so that downstream
/// passes — in particular the machine-level [DirectTailCallElimPass] — can
/// use the pre-computed facts instead of re-deriving them from the instruction
/// stream. This decoupling makes [DirectTailCallElimPass] a pure
/// code-emission step rather than an independent analysis.
///
/// Note: self-recursive calls are excluded (they are already rewritten to
/// loops by [SelfRecursiveTailCallPass], which runs before this pass in the
/// `post-loop-cleanup` phase).
///
/// Slot: `postLoopCleanupPasses` in [OptimizationPipeline], after
/// [SelfRecursiveTailCallPass].
public final class SiblingTailCallPass implements IrFunctionPass {

    @Override
    public String name() {
        return "sibling-tail-call";
    }

    @Override
    public PassResult<SsaFunction> run(SsaFunction function,
        AnalysisManager<SsaFunction> analyses) {
        String funcName = function.name();
        Set<String> confirmed = new HashSet<>();

        for (CFG.BasicBlock block : function.cfg().blocks()) {
            if (!(block.terminal() instanceof
                ag2583.sz684.clm357.amh445.util.maybe.Maybes.Some<IRStmt>(
                    IRStmt term))) {
                continue;
            }
            if (!(term instanceof IRReturn(List<IRExpr> retVals))) {
                continue;
            }
            List<IRStmt> body = block.body();
            if (body.isEmpty()) {
                continue;
            }

            // Find the latest direct call in the block (skip self-recursive —
            // those are already loops after SelfRecursiveTailCallPass).
            int callIdx = -1;
            String calleeName = null;
            for (int i = body.size() - 1; i >= 0; i--) {
                if (body.get(i) instanceof IRCallStmt(
                    IRExpr target, long _, List<IRExpr> _)
                    && target instanceof IRName(String cName)
                    && !cName.equals(funcName)) {
                    callIdx = i;
                    calleeName = cName;
                    break;
                }
            }
            if (callIdx < 0) {
                continue;
            }

            IRCallStmt call = (IRCallStmt) body.get(callIdx);
            long nReturns = call.nReturns();

            // Tail-position check: same as SelfRecursiveTailCallPass.
            Set<String> returnDerived = new HashSet<>();
            for (int i = 1; i <= nReturns; i++) {
                returnDerived.add("_RV" + i);
            }
            boolean tailPosition = true;
            for (int i = callIdx + 1; i < body.size(); i++) {
                if (!(body.get(i) instanceof IRMove(IRTemp(String t),
                    IRTemp(String s)))) {
                    tailPosition = false;
                    break;
                }
                if (!returnDerived.contains(s)) {
                    tailPosition = false;
                    break;
                }
                returnDerived.add(t);
            }
            if (!tailPosition) {
                continue;
            }
            if (retVals.size() != nReturns) {
                continue;
            }
            boolean retOk = true;
            for (IRExpr v : retVals) {
                if (!(v instanceof IRTemp(String n) && returnDerived.contains(n))) {
                    retOk = false;
                    break;
                }
            }
            if (!retOk) {
                continue;
            }

            confirmed.add(calleeName);
        }

        // Publish the confirmed sibling tail-call targets for this function.
        SiblingTailCallFacts.record(funcName, confirmed);
        return PassResult.unchanged(function);
    }
}
