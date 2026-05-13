package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;

import java.util.ArrayList;
import java.util.List;

/// Configuration for the graph-coloring register allocator.
///
/// Production wires `defaultConfig()` (K = 14, full ALLOCATABLE list).
/// Tests construct restricted configs (e.g. K = 2, `{RAX, RBX}`) so that
/// small hand-written instruction lists can deterministically force spills
/// and coalesce decisions.
public record RegAllocConfig(
        int k,
        List<X86Register> allocatable,
        List<X86Register> callerSaved,
        boolean elideSelfMoves) {

    public RegAllocConfig {
        if (k <= 0) throw new IllegalArgumentException("k must be > 0");
        if (k > allocatable.size())
            throw new IllegalArgumentException("k exceeds allocatable count");
        allocatable = List.copyOf(allocatable);
        callerSaved = List.copyOf(callerSaved);
    }

    /// Production config: all 14 GP registers allocatable, self-move
    /// elimination on.
    ///
    /// `allocatable` includes both caller-saved (`CALLER_SAVED`) and
    /// callee-saved (`CALLEE_SAVED`) so that values live across calls
    /// can pick a register that survives the call. `callerSaved` stays
    /// limited to the SysV caller-saved set because that is what the
    /// `call` instruction actually clobbers — the interference graph
    /// uses this to add edges between caller-saveds and live-out temps
    /// at every call site, which biases the colorer toward CSRs for
    /// across-call values automatically. The emitter is responsible
    /// for saving/restoring each CSR the allocator reports back via
    /// `AllocResult.usedCalleeSaved`.
    public static RegAllocConfig defaultConfig() {
        var allocatable = new ArrayList<X86Register>();
        allocatable.addAll(X86Register.CALLER_SAVED);
        allocatable.addAll(X86Register.CALLEE_SAVED);
        return new RegAllocConfig(
                allocatable.size(),
                List.copyOf(allocatable),
                X86Register.CALLER_SAVED,
                true);
    }

    /// Toy config for tests: caller picks K and the allocatable register list.
    /// The caller-saved set defaults to the same list (worst-case clobber).
    public static RegAllocConfig of(int k, List<X86Register> regs) {
        return new RegAllocConfig(k, regs, regs, true);
    }
}
