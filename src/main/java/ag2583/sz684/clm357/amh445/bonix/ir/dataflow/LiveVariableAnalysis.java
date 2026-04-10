package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.SSAConstructor;

import java.util.LinkedHashSet;
import java.util.Set;

/// Live variable analysis on SSA-form IR.
///
/// ### Mathematical definition
/// ```
/// L = P(Variables)                    — powerset lattice
/// ⊤ = ∅                              — no variables live initially
/// ⊓ = ∪                              — union (may-analysis)
/// f_s(X) = use(s) ∪ (X \ def(s))    — gen-kill transfer
/// Direction = BACKWARD
/// ```
///
/// In SSA form, each variable has exactly one definition, so the liveness
/// information is more precise than in non-SSA form. φ-nodes are handled as:
/// - **def**: the φ destination variable
/// - **use**: all φ source variables (from all predecessor paths)
///
/// Note: In a more refined analysis, φ-uses would be attributed to specific
/// predecessor edges. This implementation conservatively treats all φ-sources
/// as live at the φ-node, which is correct but slightly less precise for
/// per-edge liveness queries.
public final class LiveVariableAnalysis implements DataflowAnalysis<Set<String>> {

    @Override
    public Direction direction() { return Direction.BACKWARD; }

    @Override
    public Set<String> top() { return Set.of(); }

    @Override
    public Set<String> boundary() { return Set.of(); }

    @Override
    public Set<String> meet(Set<String> a, Set<String> b) {
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        var result = new LinkedHashSet<>(a);
        result.addAll(b);
        return Set.copyOf(result);
    }

    @Override
    public Set<String> transfer(IRStmt stmt, Set<String> liveOut) {
        Set<String> defs = SSAConstructor.defsOf(stmt);
        Set<String> uses = SSAConstructor.usesOf(stmt);

        if (defs.isEmpty() && uses.isEmpty()) return liveOut;

        var result = new LinkedHashSet<>(liveOut);
        result.removeAll(defs);   // kill
        result.addAll(uses);      // gen
        return Set.copyOf(result);
    }
}
