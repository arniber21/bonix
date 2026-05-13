package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;

import java.util.LinkedHashSet;
import java.util.Set;

/// Forward must analysis for SSA temp-to-temp copy availability.
public final class AvailableCopiesAnalysis implements DataflowAnalysis<Set<CopyFact>> {

    private final Set<CopyFact> universe;

    public AvailableCopiesAnalysis(Set<CopyFact> universe) {
        this.universe = Set.copyOf(universe);
    }

    @Override
    public Direction direction() { return Direction.FORWARD; }

    @Override
    public Set<CopyFact> top() { return universe; }

    @Override
    public Set<CopyFact> boundary() { return Set.of(); }

    @Override
    public Set<CopyFact> meet(Set<CopyFact> left, Set<CopyFact> right) {
        if (left.isEmpty() || right.isEmpty()) return Set.of();
        var result = new LinkedHashSet<>(left);
        result.retainAll(right);
        return Set.copyOf(result);
    }

    @Override
    public Set<CopyFact> transfer(IRStmt stmt, Set<CopyFact> input) {
        Set<String> defs = IRSemantics.effects(stmt).defs();
        var result = new LinkedHashSet<CopyFact>();
        for (CopyFact fact : input) {
            boolean killed = false;
            for (String def : defs) {
                if (fact.mentions(def)) {
                    killed = true;
                    break;
                }
            }
            if (!killed) result.add(fact);
        }
        IRSemantics.tempCopy(stmt).thenDo(result::add);
        return Set.copyOf(result);
    }
}
