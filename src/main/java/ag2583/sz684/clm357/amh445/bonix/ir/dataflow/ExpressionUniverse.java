package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;

import java.util.LinkedHashSet;
import java.util.Set;

/// Collects the finite universe of optimizable expressions appearing in a CFG.
public final class ExpressionUniverse {

    private ExpressionUniverse() {}

    public static Set<ExpressionKey> collect(CFG cfg) {
        var result = new LinkedHashSet<ExpressionKey>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            for (var stmt : block.allStmts()) {
                result.addAll(IRSemantics.generatedExpressions(stmt));
            }
        }
        return Set.copyOf(result);
    }
}
