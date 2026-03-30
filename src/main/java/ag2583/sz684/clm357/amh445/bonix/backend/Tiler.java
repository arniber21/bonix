package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;

import java.util.List;
import java.util.Map;

/// Translates lowered, canonical IR into abstract assembly (instructions with Temps).
/// Implementations may use different strategies (trivial switch-based, DP optimal, etc.).
public interface Tiler {

    /// Tile every function in the compilation unit.
    /// @return function name → list of abstract assembly instructions
    Map<String, List<Instruction>> tile(IRCompUnit compUnit);
}
