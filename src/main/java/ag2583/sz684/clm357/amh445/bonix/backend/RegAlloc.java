package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;

import java.util.List;
import java.util.Set;

/// Rewrites abstract assembly (with Temps) into concrete assembly (with only physical registers
/// and stack references). Implementations may use different strategies (spill-everything,
/// graph-coloring, linear scan, etc.).
public interface RegAlloc {

    /// Result of register allocation for a single function.
    ///
    /// `usedCalleeSaved` is the set of System V callee-saved registers
    /// (RBX, R12–R15) that the allocator actually assigned to a temp. The
    /// emitter must push these at function entry and pop them before each
    /// return — otherwise the function corrupts its caller's state. An
    /// allocator that never touches callee-saved registers (e.g.
    /// [SpillAllRegAlloc]) returns the empty set.
    record AllocResult(List<Instruction> instructions, int frameSize,
                       Set<X86Register> usedCalleeSaved) {
        public AllocResult {
            usedCalleeSaved = Set.copyOf(usedCalleeSaved);
        }

        /// Backwards-compatible constructor: assumes no callee-saved regs
        /// were used (true for spill-everything allocators).
        public AllocResult(List<Instruction> instructions, int frameSize) {
            this(instructions, frameSize, Set.of());
        }
    }

    /// Allocate registers for a single function's instruction list.
    AllocResult allocate(List<Instruction> instructions);
}
