package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

/// Internal optimization configuration for the compiler pipeline.
///
/// Eight phase-level flags drive the actual optimization passes. The flags do
/// not map 1:1 to the user-facing `-O<opt>` names (a single phase can host
/// several "optimizations", and one optimization name can target multiple
/// phases) — that translation lives in [OptimizationRegistry]. Use
/// [#builder] (or one of the factories) to construct values.
public record OptimizationConfig(
    boolean frontendAstPhaseEnabled,
    boolean loweredIrCleanupEnabled,
    boolean ssaPhaseEnabled,
    boolean memoryPhaseEnabled,
    boolean loopPhaseEnabled,
    boolean postLoopCleanupPhaseEnabled,
    boolean machinePreRegisterAllocationPhaseEnabled,
    boolean machinePostRegisterAllocationPhaseEnabled,
    /// Whether the IR-level function inliner ([IRInlinerPass]) is enabled.
    /// Set by `-Oinl`. The pass runs as a module-level pass before SSA so
    /// that inlined bodies are visible to all per-function analyses.
    boolean irInlinerEnabled,
    /// Whether the graph-coloring register allocator (with move coalescing)
    /// is used. When false, the pipeline falls back to [SpillAllRegAlloc],
    /// the naive baseline that spills every temporary to a stack slot.
    /// RegAlloc still always runs — only its quality is toggleable.
    /// Set by `-Oreg` and `-Omc`.
    boolean regAllocEnabled
) {

    public static OptimizationConfig disabled() {
        return new OptimizationConfig(false, false, false, false, false, false,
            false, false, false, false);
    }

    public static OptimizationConfig allEnabled() {
        return new OptimizationConfig(true, true, true, true, true, true,
            true, true, true, true);
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean frontendOptimizationsEnabled() {
        return frontendAstPhaseEnabled || loweredIrCleanupEnabled;
    }

    public boolean midendEnabled() {
        return ssaPhaseEnabled
            || memoryPhaseEnabled
            || loopPhaseEnabled
            || postLoopCleanupPhaseEnabled
            || irInlinerEnabled;
    }

    public boolean machinePipelineEnabled() {
        return machinePreRegisterAllocationPhaseEnabled || machinePostRegisterAllocationPhaseEnabled;
    }

    /// Mutable builder for [OptimizationConfig]. Starts with all phases
    /// disabled; setters return `this` for fluent chaining.
    ///
    /// `withOpt(name)` consults [OptimizationRegistry] and applies whatever
    /// phase flips that optimization implies (a no-op for unknown or
    /// unimplemented names, so callers don't have to special-case those).
    public static final class Builder {
        private boolean frontendAst;
        private boolean loweredIrCleanup;
        private boolean ssaPhase;
        private boolean memoryPhase;
        private boolean loopPhase;
        private boolean postLoopCleanup;
        private boolean machinePreRegAlloc;
        private boolean machinePostRegAlloc;
        private boolean irInliner;
        private boolean regAlloc;

        private Builder() {}

        public Builder enableAllPhases() {
            frontendAst = true;
            loweredIrCleanup = true;
            ssaPhase = true;
            memoryPhase = true;
            loopPhase = true;
            postLoopCleanup = true;
            machinePreRegAlloc = true;
            machinePostRegAlloc = true;
            irInliner = true;
            regAlloc = true;
            return this;
        }

        public Builder frontendAst(boolean enabled) { this.frontendAst = enabled; return this; }
        public Builder loweredIrCleanup(boolean enabled) { this.loweredIrCleanup = enabled; return this; }
        public Builder ssaPhase(boolean enabled) { this.ssaPhase = enabled; return this; }
        public Builder memoryPhase(boolean enabled) { this.memoryPhase = enabled; return this; }
        public Builder loopPhase(boolean enabled) { this.loopPhase = enabled; return this; }
        public Builder postLoopCleanup(boolean enabled) { this.postLoopCleanup = enabled; return this; }
        public Builder machinePreRegAlloc(boolean enabled) { this.machinePreRegAlloc = enabled; return this; }
        public Builder machinePostRegAlloc(boolean enabled) { this.machinePostRegAlloc = enabled; return this; }
        public Builder irInliner(boolean enabled) { this.irInliner = enabled; return this; }
        public Builder regAlloc(boolean enabled) { this.regAlloc = enabled; return this; }

        /// Toggle the phase flags implied by an `-O<opt>` short name.
        /// Unknown or unimplemented names silently no-op.
        public Builder withOpt(String name, boolean enabled) {
            Maybe<OptimizationRegistry.OptimizationSpec> spec = OptimizationRegistry.find(name);
            spec.thenDo(s -> s.apply().accept(this, enabled));
            return this;
        }

        public OptimizationConfig build() {
            return new OptimizationConfig(
                frontendAst,
                loweredIrCleanup,
                ssaPhase,
                memoryPhase,
                loopPhase,
                postLoopCleanup,
                machinePreRegAlloc,
                machinePostRegAlloc,
                irInliner,
                regAlloc
            );
        }
    }
}
