package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.RegAlloc;
import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.DominatorTree;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import ag2583.sz684.clm357.amh445.bonix.ir.SSAConstructor;
import ag2583.sz684.clm357.amh445.bonix.ir.SSADestructor;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// Fixed-order optimization pipeline spanning SSA IR and machine-code phases.
public final class OptimizationPipeline {

    /// Standard phase name emitted before any optimization runs.
    public static final String PHASE_INITIAL = "initial";
    /// Standard phase name emitted after all optimizations complete.
    public static final String PHASE_FINAL = "final";
    public static final String PHASE_SSA = "ssa";
    public static final String PHASE_MEMORY = "memory";
    public static final String PHASE_LOOP = "loop";
    public static final String PHASE_POST_LOOP_CLEANUP = "post-loop-cleanup";

    /// All phase names this pipeline can emit, in order. Useful for help text
    /// and validation in the CLI layer.
    public static final List<String> ALL_PHASES = List.of(
        PHASE_INITIAL, PHASE_SSA, PHASE_MEMORY, PHASE_LOOP,
        PHASE_POST_LOOP_CLEANUP, PHASE_FINAL
    );

    /// Observer for IR-level optimization phase boundaries. The CLI uses
    /// this to drive `--optir <phase>` and `--optcfg <phase>`.
    public interface PhaseListener {

        void onPhase(String phaseName, IRCompUnit ir);

        /// Whether this listener wants a snapshot for the given phase.
        /// Reassembling an [IRCompUnit] from per-function state is non-trivial,
        /// so listeners that don't care should override and return `false` to
        /// skip that work.
        default boolean wantsPhase(String phaseName) { return true; }

        PhaseListener NOOP = new PhaseListener() {
            @Override public void onPhase(String phaseName, IRCompUnit ir) {}
            @Override public boolean wantsPhase(String phaseName) { return false; }
        };
    }

    private final OptimizationConfig config;

    // Compute per-function effect summaries before per-function passes
    // run so analyses inside the SSA/memory/loop phases can treat calls
    // to in-module pure functions as side-effect-free.
    private final IrModulePass effectSummaries = new FunctionEffectsPass();

    private final List<IrModulePass> modulePasses;

    private final List<IrFunctionPass> ssaPhasePasses = List.of(
        new InstCombinePass(),
        new SimplifyCFGPass(),
        new DCEPass(),
        new ReassociatePass(),
        new SCCPPass(),
        // SCCP folds constant-conditioned branches into unconditional jumps;
        // re-run SimplifyCFG + DCE so the now-dead targets are cleaned and
        // the now-dead defs they contained are removed.
        new SimplifyCFGPass(),
        new DCEPass(),
        new NamedNoOpIrFunctionPass("correlated-value-propagation"),
        new NamedNoOpIrFunctionPass("jump-threading"),
        new GVNCSEPass(),
        new NamedNoOpIrFunctionPass("gvn-pre")
    );

    private final List<IrFunctionPass> memoryPhasePasses = List.of(
        new NamedNoOpIrFunctionPass("store-to-load-forwarding"),
        new NamedNoOpIrFunctionPass("redundant-load-elimination"),
        new DSEPass()
    );

    private final List<IrFunctionPass> loopPhasePasses = List.of(
        // LoopSimplifyPass disabled pending debug: regresses ~50 e2e
        // fixtures (likely a CFG/predecessor-rewriting edge case in
        // multi-loop or multi-function programs). See LoopSimplifyPass.java.
        new NamedNoOpIrFunctionPass("loop-simplify"),
        new NamedNoOpIrFunctionPass("loop-rotation"),
        new LICMPass(),
        new NamedNoOpIrFunctionPass("iv-canonicalization"),
        new NamedNoOpIrFunctionPass("strength-reduction"),
        new NamedNoOpIrFunctionPass("loop-deletion"),
        new NamedNoOpIrFunctionPass("loop-unswitching"),
        new NamedNoOpIrFunctionPass("loop-peeling"),
        new NamedNoOpIrFunctionPass("loop-unrolling")
    );

    private final List<IrFunctionPass> postLoopCleanupPasses = List.of(
        // Self-recursive tail-call → loop must run after SSA destruct
        // (it touches `_ARG_n` and `_RV_n` directly, not their SSA-versioned
        // forms) and before final cleanup so DCE/SimplifyCFG can prune
        // any now-dead post-recursion code.
        new SelfRecursiveTailCallPass(),
        // Sibling tail-call recognizer: identifies cross-function tail calls
        // and publishes them to SiblingTailCallFacts for the machine pass.
        // Runs after SelfRecursiveTailCallPass so self-calls are already loops.
        new SiblingTailCallPass(),
        new DCEPass(),
        new SimplifyCFGPass()
    );

    private final List<MachineFunctionPass> machinePreRegisterAllocationPasses = List.of(
        new NamedNoOpMachineFunctionPass("addressing-mode-folding"),
        new PeepholePass(),
        new NamedNoOpMachineFunctionPass("branch-inversion"),
        new NamedNoOpMachineFunctionPass("block-layout")
    );

    private final List<MachineFunctionPass> machinePostRegisterAllocationPasses = List.of(
        new NamedNoOpMachineFunctionPass("spill-cleanup"),
        // Direct tail-call rewrite must run before peephole so the
        // peephole can clean up the LEAVE; JMP sequence we generate
        // (e.g. drop a redundant JMP if the callee label is the next
        // instruction — though for cross-function calls that won't
        // typically happen).
        new DirectTailCallElimPass(),
        new PeepholePass()
    );

    public OptimizationPipeline(OptimizationConfig config) {
        this.config = config;
        // Build the module-pass list dynamically so config-gated passes
        // (e.g., IRInlinerPass) can be included or excluded at construction.
        List<IrModulePass> passes = new java.util.ArrayList<>();
        passes.add(new NamedNoOpIrModulePass("module-canonicalization"));
        if (config.irInlinerEnabled()) {
            // IR-level inliner runs before effect summaries so that inlined
            // bodies are visible when effect purity is computed.
            passes.add(new IRInlinerPass());
        }
        passes.add(effectSummaries);
        this.modulePasses = List.copyOf(passes);
    }

    public IRCompUnit optimizeIr(IRCompUnit compUnit) {
        return optimizeIr(compUnit, PhaseListener.NOOP);
    }

    /// Optimize an IR compilation unit, notifying `listener` at each phase
    /// boundary. The "initial" snapshot is the input as-is; "final" is the
    /// returned value. Intermediate phases (`ssa`, `memory`, `loop`,
    /// `post-loop-cleanup`) are emitted only if their config flag is enabled.
    public IRCompUnit optimizeIr(IRCompUnit compUnit, PhaseListener listener) {
        emitSnapshot(listener, PHASE_INITIAL, compUnit);

        if (!config.midendEnabled()) {
            emitSnapshot(listener, PHASE_FINAL, compUnit);
            return compUnit;
        }

        IRCompUnit module = runModulePasses(compUnit);

        // Carry per-function SSA-domain state across phases so we can emit
        // module-level snapshots between phases without losing intermediate
        // results.
        Map<String, FunctionState> states = new LinkedHashMap<>();
        for (var entry : module.functions().entrySet()) {
            IRFuncDecl original = entry.getValue();
            String prefix = syntheticBlockPrefix(original.name());
            states.put(entry.getKey(),
                new FunctionState(original, prefix, SsaFunction.fromFunction(original, prefix)));
        }

        if (config.ssaPhaseEnabled()) {
            for (FunctionState state : states.values()) {
                // Construct SSA once, run all SSA-mode passes, destruct once.
                // Per-pass construct/destruct would chop the IR repeatedly
                // and require heavy cleanup between every pass.
                state.function = withSsa(state.function, state.prefix,
                    inSsa -> runIrFunctionPasses(inSsa, ssaPhasePasses));
            }
            emitSnapshot(listener, PHASE_SSA, module, states);
        }
        if (config.memoryPhaseEnabled()) {
            for (FunctionState state : states.values()) {
                state.function = runIrFunctionPasses(state.function, memoryPhasePasses);
            }
            emitSnapshot(listener, PHASE_MEMORY, module, states);
        }
        if (config.loopPhaseEnabled()) {
            for (FunctionState state : states.values()) {
                state.function = runIrFunctionPasses(state.function, loopPhasePasses);
            }
            emitSnapshot(listener, PHASE_LOOP, module, states);
        }
        if (config.postLoopCleanupPhaseEnabled()) {
            for (FunctionState state : states.values()) {
                state.function = runIrFunctionPasses(state.function, postLoopCleanupPasses);
            }
            emitSnapshot(listener, PHASE_POST_LOOP_CLEANUP, module, states);
        }

        IRCompUnit result = assemble(module, states);
        emitSnapshot(listener, PHASE_FINAL, result);
        return result;
    }

    /// Per-function carry-state across optimization phases.
    private static final class FunctionState {
        final IRFuncDecl original;
        final String prefix;
        SsaFunction function;

        FunctionState(IRFuncDecl original, String prefix, SsaFunction function) {
            this.original = original;
            this.prefix = prefix;
            this.function = function;
        }
    }

    /// Reassemble an [IRCompUnit] from per-function state, skipping the
    /// rebuild if no function changed.
    private static IRCompUnit assemble(IRCompUnit module, Map<String, FunctionState> states) {
        IRNodeFactory_c factory = new IRNodeFactory_c();
        Map<String, IRFuncDecl> rewrittenFunctions = new LinkedHashMap<>();
        boolean changed = false;
        for (var entry : states.entrySet()) {
            FunctionState state = entry.getValue();
            IRFuncDecl rewritten = state.function.toFunction(factory);
            rewrittenFunctions.put(entry.getKey(), rewritten);
            changed |= !rewritten.equals(state.original);
        }
        if (!changed) {
            return module;
        }
        return new IRCompUnit(module.name(), rewrittenFunctions, module.ctors(), module.dataMap());
    }

    private static void emitSnapshot(PhaseListener listener, String phase, IRCompUnit ir) {
        if (listener.wantsPhase(phase)) {
            listener.onPhase(phase, ir);
        }
    }

    private static void emitSnapshot(PhaseListener listener, String phase, IRCompUnit module,
                                     Map<String, FunctionState> states) {
        if (!listener.wantsPhase(phase)) {
            return;
        }
        listener.onPhase(phase, assemble(module, states));
    }

    public Map<String, List<Instruction>> optimizePreRegisterAllocation(
        Map<String, List<Instruction>> tiledFunctions
    ) {
        if (!config.machinePreRegisterAllocationPhaseEnabled()) {
            return tiledFunctions;
        }

        Map<String, List<Instruction>> rewritten = new LinkedHashMap<>();
        for (var entry : tiledFunctions.entrySet()) {
            MachineFunction function = new MachineFunction(entry.getKey(), entry.getValue());
            function = runMachinePasses(function, machinePreRegisterAllocationPasses);
            rewritten.put(entry.getKey(), function.instructions());
        }
        return rewritten;
    }

    public Map<String, RegAlloc.AllocResult> optimizePostRegisterAllocation(
        Map<String, RegAlloc.AllocResult> allocatedFunctions
    ) {
        if (!config.machinePostRegisterAllocationPhaseEnabled()) {
            return allocatedFunctions;
        }

        Map<String, RegAlloc.AllocResult> rewritten = new LinkedHashMap<>();
        for (var entry : allocatedFunctions.entrySet()) {
            RegAlloc.AllocResult allocResult = entry.getValue();
            MachineFunction function = new MachineFunction(entry.getKey(), allocResult.instructions());
            function = runMachinePasses(function, machinePostRegisterAllocationPasses);
            rewritten.put(
                entry.getKey(),
                new RegAlloc.AllocResult(
                    function.instructions(),
                    allocResult.frameSize(),
                    allocResult.usedCalleeSaved()
                )
            );
        }
        return rewritten;
    }

    private IRCompUnit runModulePasses(IRCompUnit compUnit) {
        IRCompUnit current = compUnit;
        AnalysisManager<IRCompUnit> analyses = new AnalysisManager<>(current);
        for (IrModulePass pass : modulePasses) {
            PassResult<IRCompUnit> result = pass.run(current, analyses);
            current = result.result();
            analyses = analyses.afterPass(current, result);
        }
        return current;
    }

    private SsaFunction runIrFunctionPasses(
        SsaFunction function,
        List<IrFunctionPass> passes
    ) {
        SsaFunction current = function;
        AnalysisManager<SsaFunction> analyses = new AnalysisManager<>(current);
        for (IrFunctionPass pass : passes) {
            PassResult<SsaFunction> result = pass.run(current, analyses);
            current = result.result();
            analyses = analyses.afterPass(current, result);
        }
        return current.canonicalize();
    }

    private MachineFunction runMachinePasses(
        MachineFunction function,
        List<MachineFunctionPass> passes
    ) {
        MachineFunction current = function;
        AnalysisManager<MachineFunction> analyses = new AnalysisManager<>(current);
        for (MachineFunctionPass pass : passes) {
            PassResult<MachineFunction> result = pass.run(current, analyses);
            current = result.result();
            analyses = analyses.afterPass(current, result);
        }
        return current;
    }

    private static String syntheticBlockPrefix(String functionName) {
        return functionName + "_cfg_bb";
    }

    /// Wraps an SSA-required body of work: construct SSA, run, destruct.
    /// Called once per phase rather than per pass to keep the IR readable
    /// between passes.
    private static SsaFunction withSsa(SsaFunction function, String prefix,
        java.util.function.UnaryOperator<SsaFunction> body) {
        DominatorTree preDom = DominatorTree.compute(function.cfg());
        CFG ssaCfg = new SSAConstructor()
            .construct(function.cfg(), preDom, prefix);
        SsaFunction inSsa = new SsaFunction(function.name(), prefix, ssaCfg);
        SsaFunction afterPasses = body.apply(inSsa);
        List<IRStmt> destructed = new SSADestructor()
            .destruct(afterPasses.cfg());
        return new SsaFunction(function.name(), prefix,
            CFG.build(destructed, prefix));
    }

    private record NamedNoOpIrFunctionPass(String name) implements IrFunctionPass {
        @Override
        public PassResult<SsaFunction> run(
            SsaFunction function,
            AnalysisManager<SsaFunction> analyses
        ) {
            analyses.getOrCompute(IrAnalyses.CFG);
            analyses.getOrCompute(IrAnalyses.DOMINATORS);
            analyses.getOrCompute(IrAnalyses.LOOP_INFO);
            analyses.getOrCompute(IrAnalyses.VALUE_FACTS);
            analyses.getOrCompute(IrAnalyses.POINTS_TO);
            return PassResult.unchanged(function);
        }
    }

    private record NamedNoOpIrModulePass(String name) implements IrModulePass {
        @Override
        public PassResult<IRCompUnit> run(
            IRCompUnit module,
            AnalysisManager<IRCompUnit> analyses
        ) {
            return PassResult.unchanged(module);
        }
    }

    private record NamedNoOpMachineFunctionPass(String name) implements MachineFunctionPass {
        @Override
        public PassResult<MachineFunction> run(
            MachineFunction function,
            AnalysisManager<MachineFunction> analyses
        ) {
            analyses.getOrCompute(IrAnalyses.MACHINE_LIVENESS);
            return PassResult.unchanged(function);
        }
    }
}
