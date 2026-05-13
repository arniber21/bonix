package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;

import java.util.Objects;
import java.util.Set;

/// A canonicalized optimizable expression used by CSE/PRE-style analyses.
public sealed interface ExpressionKey permits ExpressionKey.Scalar, ExpressionKey.ImmutableLoad {

    IRExpr expression();

    Set<String> temps();

    record Scalar(IRExpr expression, Set<String> temps) implements ExpressionKey {
        public Scalar {
            expression = Objects.requireNonNull(expression);
            temps = Set.copyOf(temps);
        }
    }

    record ImmutableLoad(IRExpr expression, Set<String> temps) implements ExpressionKey {
        public ImmutableLoad {
            expression = Objects.requireNonNull(expression);
            temps = Set.copyOf(temps);
        }
    }
}
