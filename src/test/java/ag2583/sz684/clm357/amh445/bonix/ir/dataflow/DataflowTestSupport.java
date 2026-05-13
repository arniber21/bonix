package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.List;

final class DataflowTestSupport {

    static final IRNodeFactory F = new IRNodeFactory_c();

    private DataflowTestSupport() {}

    static CFG cfg(IRStmt... stmts) {
        return CFG.build(List.of(stmts));
    }

    static StmtSite site(String blockLabel, int stmtIndex) {
        return new StmtSite(blockLabel, stmtIndex);
    }

    static <T> T must(Maybe<T> maybe) {
        return maybe.orElseThrow(IllegalStateException::new);
    }

    static ExpressionKey key(IRExpr expr) {
        return IRSemantics.expressionKey(expr).orElseThrow(IllegalArgumentException::new);
    }
}
