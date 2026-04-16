package ag2583.sz684.clm357.amh445.bonix.backend;

import java.util.List;

/// Rewrites abstract assembly (with Temps) into concrete assembly (with only physical registers
/// and stack references). Implementations may use different strategies (spill-everything,
/// graph-coloring, linear scan, etc.).
public interface RegAlloc {

    /// Result of register allocation for a single function.
    record AllocResult(List<Instruction> instructions, int frameSize) {}

    /// Allocate registers for a single function's instruction list.
    AllocResult allocate(List<Instruction> instructions);
}
