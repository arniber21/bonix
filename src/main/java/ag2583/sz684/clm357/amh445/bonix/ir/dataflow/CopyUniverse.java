package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;

import java.util.LinkedHashSet;
import java.util.Set;

/// Collects the finite universe of temp-to-temp copy facts in a CFG.
public final class CopyUniverse {

    private CopyUniverse() {}

    public static Set<CopyFact> collect(CFG cfg) {
        var result = new LinkedHashSet<CopyFact>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            for (var stmt : block.allStmts()) {
                IRSemantics.tempCopy(stmt).thenDo(result::add);
            }
        }
        return Set.copyOf(result);
    }
}
