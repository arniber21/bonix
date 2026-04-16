package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.SSAConstructor;

import java.util.LinkedHashSet;
import java.util.Set;

/// Reaching definitions analysis on SSA-form IR.
///
/// ### Mathematical definition
/// ```
/// L = P(Definitions)                                — powerset of (variable, stmtId) pairs
/// ⊤ = ∅                                             — no definitions reach initially
/// ⊓ = ∪                                             — union (may-analysis)
/// f_s(X) = gen(s) ∪ (X \ kill(s))                  — gen-kill transfer
/// Direction = FORWARD
/// ```
///
/// In SSA form, reaching definitions is trivially precise: each use has
/// exactly one reaching definition (the unique def of that SSA variable).
/// This analysis is still useful for verifying SSA correctness and for
/// non-SSA analyses when the framework is used on pre-SSA IR.
///
/// A definition is represented as a [Definition] record: `(varName, stmtId)`.
/// The `stmtId` is the statement's identity hash code (since IR statements
/// are records with structural equality, we use System.identityHashCode
/// for unique identification within a function).
///
/// φ-nodes generate a definition for their destination variable and kill
/// any previous definitions of that variable.
public final class ReachingDefsAnalysis implements DataflowAnalysis<Set<ReachingDefsAnalysis.Definition>> {

    /// A definition: a variable defined at a particular statement.
    public record Definition(String variable, int stmtId) {}

    @Override
    public Direction direction() { return Direction.FORWARD; }

    @Override
    public Set<Definition> top() { return Set.of(); }

    @Override
    public Set<Definition> boundary() { return Set.of(); }

    @Override
    public Set<Definition> meet(Set<Definition> a, Set<Definition> b) {
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        var result = new LinkedHashSet<>(a);
        result.addAll(b);
        return Set.copyOf(result);
    }

    @Override
    public Set<Definition> transfer(IRStmt stmt, Set<Definition> reachIn) {
        Set<String> defs = SSAConstructor.defsOf(stmt);
        if (defs.isEmpty()) return reachIn;

        int stmtId = System.identityHashCode(stmt);
        var result = new LinkedHashSet<>(reachIn);

        for (String var : defs) {
            // Kill: remove all previous definitions of this variable
            result.removeIf(d -> d.variable().equals(var));
            // Gen: add the new definition
            result.add(new Definition(var, stmtId));
        }

        return Set.copyOf(result);
    }
}
