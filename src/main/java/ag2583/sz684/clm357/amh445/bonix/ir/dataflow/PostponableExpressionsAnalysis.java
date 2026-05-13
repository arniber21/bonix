package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;

import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/// Forward must analysis for the postponable relation used by lazy code motion.
public final class PostponableExpressionsAnalysis implements DataflowAnalysis<Set<ExpressionKey>> {

    private final Set<ExpressionKey> universe;
    private final Map<IRStmt, Set<ExpressionKey>> earliestByStmt;

    public PostponableExpressionsAnalysis(Set<ExpressionKey> universe, Map<IRStmt, Set<ExpressionKey>> earliestByStmt) {
        this.universe = Set.copyOf(universe);
        this.earliestByStmt = new IdentityHashMap<>(earliestByStmt);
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
        var result = new LinkedHashSet<>(input);
        result.addAll(earliestByStmt.getOrDefault(stmt, Set.of()));
        result.removeAll(effects.generatedExpressions());
        result.removeIf(key -> IRSemantics.killedBy(key, effects.defs()));
        return Set.copyOf(result);
    }
}
