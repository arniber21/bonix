package ag2583.sz684.clm357.amh445.bonix.optimization;

import java.util.Map;

/// Per-function side-effect summaries shared across optimization passes.
///
/// Acts as a thread-safe registry populated once per module-pipeline run
/// by [FunctionEffectsPass], then consulted by `IRSemantics.isUnknownCall`
/// (and through it by every analysis using `Effects.unknownCall()`).
///
/// Tier semantics:
/// - `PURE`: no mutable-memory writes, no calls to non-pure functions, no
///   external/unknown calls. Safe to treat as side-effect-free for CSE,
///   LICM, DSE, and load-elimination decisions.
/// - `UNKNOWN`: assume the worst — may write any memory, call any external
///   function. Default for all functions before analysis runs.
public final class EffectSummaries {

    public enum Tier {PURE, UNKNOWN}

    private static volatile Map<String, Tier> summaries = Map.of();

    private EffectSummaries() {
    }

    public static void set(Map<String, Tier> next) {
        summaries = Map.copyOf(next);
    }

    public static void clear() {
        summaries = Map.of();
    }

    public static boolean isPure(String functionName) {
        Tier t = summaries.get(functionName);
        return t == Tier.PURE;
    }

    public static Map<String, Tier> snapshot() {
        return summaries;
    }
}
