package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/// Single source of truth for the optimization names recognized by `etac`.
///
/// Each [OptimizationSpec] records the standard PA6 short name (e.g. `"cse"`,
/// `"reg"`), a human description, whether the corresponding pass is actually
/// implemented in this build, and a callback that flips the appropriate phase
/// flags on an [OptimizationConfig.Builder].
///
/// Rationale: adding a new optimization is a one-line registry edit; the CLI
/// (`-O<opt>`, `--report-opts`) and the optimization config plumbing pick it up
/// automatically. Names follow the spec's `pa6.pdf` §11 vocabulary.
public final class OptimizationRegistry {

    /// Description of a single optimization the compiler nominally knows about.
    ///
    /// `implemented = false` entries still parse on the command line (so users
    /// don't get errors from passing `-Oinl`), but they are not reported by
    /// `--report-opts` and their `apply` is a no-op.
    public record OptimizationSpec(
        String name,
        String description,
        boolean implemented,
        BiConsumer<OptimizationConfig.Builder, Boolean> apply
    ) {
        public OptimizationSpec {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Optimization name must be non-blank");
            }
        }
    }

    private static final Map<String, OptimizationSpec> REGISTRY = buildRegistry();

    private OptimizationRegistry() {}

    /// All registered optimization specs, in canonical (registration) order.
    public static List<OptimizationSpec> all() {
        return List.copyOf(REGISTRY.values());
    }

    /// Subset of [#all] whose passes are actually implemented in this build.
    /// This is what `--report-opts` should print.
    public static List<OptimizationSpec> implemented() {
        return REGISTRY.values().stream().filter(OptimizationSpec::implemented).toList();
    }

    /// Look up an optimization by its short name (e.g. `"cse"`).
    public static Maybe<OptimizationSpec> find(String name) {
        return Maybe.from(REGISTRY.get(name));
    }

    private static Map<String, OptimizationSpec> buildRegistry() {
        var m = new LinkedHashMap<String, OptimizationSpec>();

        // Constant folding lives in the frontend AST optimizer plus the
        // post-lowering IRConstFoldVisitor; both are gated by the same two
        // OptimizationConfig phase flags.
        register(m, "cf", "constant folding", true,
            (b, on) -> b.frontendAst(on).loweredIrCleanup(on));

        // Register allocation is always injected, but its *quality* is
        // toggleable: with -Oreg on the pipeline uses the graph-coloring
        // allocator (with move coalescing); with -Oreg off it falls back
        // to SpillAllRegAlloc, the naive baseline that spills every temp
        // to a stack slot. -Omc selects the same toggle, since move
        // coalescing is integral to the graph-coloring allocator.
        register(m, "reg", "register allocation", true,
            (b, on) -> b.regAlloc(on));
        register(m, "mc", "move coalescing", true,
            (b, on) -> b.regAlloc(on));

        // Algebraic simplification: InstCombine + Reassociate run in the SSA
        // phase. There is no separate flag for them today, so we gate them on
        // the SSA phase as a whole.
        register(m, "alg", "algebraic simplification", true,
            (b, on) -> b.ssaPhase(on));

        // Copy propagation and DCE cascade through SSA + post-loop cleanup.
        register(m, "copy", "copy propagation", true,
            (b, on) -> b.ssaPhase(on).postLoopCleanup(on));
        register(m, "dce", "dead code elimination", true,
            (b, on) -> b.ssaPhase(on).postLoopCleanup(on));

        // Common subexpression elimination is performed by GVNCSEPass in the
        // SSA phase.
        register(m, "cse", "common subexpression elimination", true,
            (b, on) -> b.ssaPhase(on));

        // Sparse Conditional Constant Propagation lives in the SSA phase.
        register(m, "cp", "constant propagation", true,
            (b, on) -> b.ssaPhase(on));

        // Loop-invariant code motion runs in the loop phase.
        register(m, "licm", "loop-invariant code motion", true,
            (b, on) -> b.loopPhase(on));

        // IR-level function inliner: runs as a module pass pre-SSA.
        register(m, "inl", "function inlining", true,
            (b, on) -> b.irInliner(on));
        register(m, "sr", "strength reduction", false, (b, on) -> {});
        register(m, "lu", "loop unrolling", false, (b, on) -> {});
        register(m, "pre", "partial redundancy elimination", false, (b, on) -> {});
        register(m, "vn", "local value numbering", false, (b, on) -> {});
        register(m, "sa", "stack allocation of non-escaping records", false,
            (b, on) -> {});

        return Map.copyOf(m);
    }

    private static void register(Map<String, OptimizationSpec> m, String name,
                                 String description, boolean implemented,
                                 BiConsumer<OptimizationConfig.Builder, Boolean> apply) {
        m.put(name, new OptimizationSpec(name, description, implemented, apply));
    }
}
