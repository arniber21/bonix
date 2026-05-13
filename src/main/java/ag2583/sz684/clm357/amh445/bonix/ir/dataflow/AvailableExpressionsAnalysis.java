package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;

import java.util.LinkedHashSet;
import java.util.Set;

/// Forward must analysis for pure scalar expressions and immutable loads.
public final class AvailableExpressionsAnalysis implements DataflowAnalysis<Set<ExpressionKey>> {

    private final Set<ExpressionKey> universe;

    public AvailableExpressionsAnalysis(Set<ExpressionKey> universe) {
        this.universe = Set.copyOf(universe);
    }

    @Override
    public Direction direction() { return Direction.FORWARD; }

    @Override
    public Set<ExpressionKey> top() { return universe; }

    @Override
    public Set<ExpressionKey> boundary() { return Set.of(); }

    @Override
    public Set<ExpressionKey> meet(Set<ExpressionKey> left, Set<ExpressionKey> right) {
        if (left.isEmpty() || right.isEmpty()) return Set.of();
        var result = new LinkedHashSet<>(left);
        result.retainAll(right);
        return Set.copyOf(result);
    }

    @Override
    public Set<ExpressionKey> transfer(IRStmt stmt, Set<ExpressionKey> input) {
        Effects effects = IRSemantics.effects(stmt);
        var result = new LinkedHashSet<ExpressionKey>();
        for (ExpressionKey key : input) {
            if (!IRSemantics.killedBy(key, effects.defs())) {
                result.add(key);
            }
        }
        result.addAll(effects.generatedExpressions());
        return Set.copyOf(result);
    }
}
