package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;

/// Generic dataflow analysis interface parameterized by lattice type `L`.
///
/// To define a new analysis, implement this interface with the appropriate:
/// - **Direction**: forward (entry→exit) or backward (exit→entry)
/// - **Lattice**: the abstract domain of values
/// - **Meet operator**: how values from multiple paths combine (∪ for may, ∩ for must)
/// - **Transfer function**: how a single statement transforms the lattice value
/// - **Boundary/top values**: initialization for entry/exit and interior blocks
///
/// The framework operates on SSA-form IR, so φ-nodes appear as regular
/// statements in the transfer function. Analyses should handle [IRPhi]
/// explicitly for correct semantics.
///
/// ### Mathematical definition
/// For a forward analysis:
/// ```
///   in[B]  = ⊓{ out[P] | P ∈ pred(B) }     (meet over predecessors)
///   out[B] = f_B(in[B])                       (block transfer = composition of stmt transfers)
/// ```
/// For a backward analysis:
/// ```
///   out[B] = ⊓{ in[S] | S ∈ succ(B) }       (meet over successors)
///   in[B]  = f_B(out[B])                      (block transfer = reverse composition)
/// ```
public interface DataflowAnalysis<L> {

    enum Direction { FORWARD, BACKWARD }

    /// Analysis direction: FORWARD propagates from entry to exit,
    /// BACKWARD propagates from exit to entry.
    Direction direction();

    /// The top element of the lattice — initial value for all interior blocks.
    /// For may-analysis (e.g., liveness): typically ∅.
    /// For must-analysis (e.g., available expressions): typically the universe set.
    L top();

    /// The boundary value for the entry block (forward) or exit blocks (backward).
    /// This seeds the analysis at the starting point.
    L boundary();

    /// Meet operator: combines lattice values from multiple paths.
    /// For may-analysis: union (∪). For must-analysis: intersection (∩).
    /// Must be commutative, associative, and idempotent.
    L meet(L a, L b);

    /// Transfer function for a single IR statement.
    ///
    /// For forward analysis: computes `out[s] = transfer(s, in[s])`.
    /// For backward analysis: computes `in[s] = transfer(s, out[s])`.
    ///
    /// The statement may be an [IRPhi] in SSA form — implementations should
    /// handle this case explicitly for correct φ-semantics.
    L transfer(IRStmt stmt, L input);
}
