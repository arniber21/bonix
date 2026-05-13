package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;

import java.util.LinkedHashSet;
import java.util.Set;

/// Backward must analysis for expression anticipation.
public final class AnticipatedExpressionsAnalysis implements DataflowAnalysis<Set<ExpressionKey>> {

    private final Set<ExpressionKey> universe;

    public AnticipatedExpressionsAnalysis(Set<ExpressionKey> universe) {
        this.universe = Set.copyOf(universe);
    }

    @Override
    public Direction direction() { return Direction.BACKWARD; }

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
    public Set<ExpressionKey> transfer(IRStmt stmt, Set<ExpressionKey> output) {
        Effects effects = IRSemantics.effects(stmt);
        var result = new LinkedHashSet<ExpressionKey>();
        for (ExpressionKey key : output) {
            if (!IRSemantics.killedBy(key, effects.defs())) {
                result.add(key);
            }
        }
        result.addAll(effects.generatedExpressions());
        return Set.copyOf(result);
    }
}
