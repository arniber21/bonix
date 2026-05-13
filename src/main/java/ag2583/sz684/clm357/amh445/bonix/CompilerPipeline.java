package ag2583.sz684.clm357.amh445.bonix;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Program;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTOptimizer;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTRenamer;
import ag2583.sz684.clm357.amh445.bonix.backend.AssemblyEmitter;
import ag2583.sz684.clm357.amh445.bonix.backend.DPTiler;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.RegAlloc;
import ag2583.sz684.clm357.amh445.bonix.backend.RegisterAllocators;
import ag2583.sz684.clm357.amh445.bonix.backend.SpillAllRegAlloc;
import ag2583.sz684.clm357.amh445.bonix.backend.Tiler;
import ag2583.sz684.clm357.amh445.bonix.exceptions.CodegenException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.EtaBackendException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.EtaCompilerException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.EtaFrontendException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.LexingException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.ParsingException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.SemanticException;
import ag2583.sz684.clm357.amh445.bonix.ir.BasicBlockOrderer;
import ag2583.sz684.clm357.amh445.bonix.ir.IRGenerator;
import ag2583.sz684.clm357.amh445.bonix.ir.IRLowerer;
import ag2583.sz684.clm357.amh445.bonix.ir.IRModuleLinker;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import ag2583.sz684.clm357.amh445.bonix.ir.interpret.IRSimulator;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.IRConstFoldVisitor;
import ag2583.sz684.clm357.amh445.bonix.lexer.BufferedScanner;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer.Token.LexError;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationConfig;
import ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationPipeline;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileController;
import ag2583.sz684.clm357.amh445.util.Result;
import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.CodeWriterSExpPrinter;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java_cup.runtime.Symbol;

/// Shared compiler pipeline used by both the CLI and tests. Provides compilation
/// (source → IR → assembly) and execution (IR → output) with uniform, graceful error handling.
public final class CompilerPipeline {

    private final TypeChecker typeChecker;
    private final FileController fileController;
    private final OptimizationConfig optimizationConfig;
    private final OptimizationPipeline optimizationPipeline;

    public CompilerPipeline(TypeChecker typeChecker, FileController fileController, boolean optimize) {
        this(typeChecker, fileController, optimize ? OptimizationConfig.allEnabled() : OptimizationConfig.disabled());
    }

    public CompilerPipeline(
        TypeChecker typeChecker,
        FileController fileController,
        OptimizationConfig optimizationConfig
    ) {
        this.typeChecker = typeChecker;
        this.fileController = fileController;
        this.optimizationConfig = optimizationConfig;
        this.optimizationPipeline = new OptimizationPipeline(optimizationConfig);
    }

    /// Executes an IR compilation unit by finding the main function and simulating it. Captures all stdout/stderr output produced during simulation.
    ///
    /// @throws IRSimulator.Trap     on runtime errors (div by zero, OOB, etc.)
    /// @throws EtaFrontendException on frontend errors surfaced at runtime
    public static String execute(IRCompUnit compUnit) {
        String mainFn = compUnit.functions().keySet().stream().filter(name -> name.startsWith("_Imain_")).findFirst().orElseThrow(() -> new IRSimulator.Trap("No main function found"));

        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(baos));
            System.setErr(new PrintStream(baos));
            new IRSimulator(compUnit, 65536).call(mainFn, 0);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        return baos.toString();
    }

    /// Formats a frontend exception into a readable error message.
    public static String formatFrontendError(EtaFrontendException e) {
        return switch (e) {
            case LexingException lex -> "Lexical error at " + lex.getLine() + ":" + lex.getCol() + ": " + lex.getMessage();
            case ParsingException parse -> "Syntax error at " + parse.getLine() + ":" + parse.getCol() + ": " + parse.getMessage();
            case SemanticException sem -> "Semantic error at " + sem.getLine() + ":" + sem.getCol() + ": " + sem.getMessage();
        };
    }

    /// Formats a runtime (IR simulator) error into a readable error message.
    public static String formatRuntimeError(IRSimulator.Trap e) {
        if (e instanceof IRSimulator.OutOfBoundTrap) {
            return "Runtime error (out of bounds): " + e.getMessage();
        }
        return "Runtime error: " + e.getMessage();
    }

    /// Compiles source through the frontend pipeline (lex → parse → typecheck → irgen)
    /// up to {@code targetStage}, notifying {@code listener} at each stage.
    /// Use this when you need the {@link IRCompUnit} directly (e.g. for {@code --irrun}).
    public StageResult<IRCompUnit> compileFrontend(String source, Stage targetStage, StageListener listener) {
        return StageResult.<String>success(source)
            .flatMap(Stage.LEX, targetStage, this::lex, this::lexDebugRepr, listener)
            .flatMap(Stage.PARSE, targetStage, this::parse, this::parseDebugRepr, listener)
            .flatMap(Stage.TYPECHECK, targetStage, this::typecheck, this::typecheckDebugRepr, listener)
            .flatMap(Stage.IRGEN, targetStage, typed -> irgen(typed, listener), this::irgenDebugRepr, listener);
    }

    /// Compiles source through the full pipeline including backend codegen (lex → parse →
    /// typecheck → irgen → codegen) up to {@code targetStage}, notifying {@code listener}
    /// at each stage. This is the single source of truth for the compilation pipeline.
    public StageResult<String> compileStaged(String source, Stage targetStage, StageListener listener) {
        return compileFrontend(source, targetStage, listener)
            .flatMap(Stage.CODEGEN, targetStage, this::codegen, this::codegenDebugRepr, listener);
    }

    /// Compiles source code through the frontend pipeline. Throws on error.
    ///
    /// @throws EtaCompilerException on lexing, parsing, or semantic errors
    public IRCompUnit compile(String source) {
        return switch (compileFrontend(source, Stage.IRGEN, StageListener.NOOP)) {
            case StageResult.Success<IRCompUnit> s -> s.value();
            case StageResult.Failed<IRCompUnit> f -> throw f.error();
            case StageResult.Skipped<IRCompUnit> _ -> throw new IllegalStateException("unreachable: IRGEN == IRGEN");
        };
    }

    /// Runs the full pipeline (compile + execute) with graceful error handling. Never throws — all errors are captured in the returned {@link PipelineResult}.
    public PipelineResult run(String source) {
        IRCompUnit compUnit;
        try {
            compUnit = compile(source);
        } catch (EtaCompilerException e) {
            return new PipelineResult.CompileError(e.toConsoleMessage("unknown"));
        } catch (Exception e) {
            return new PipelineResult.CompileError("Compilation error: " + e.getMessage());
        }

        try {
            String output = execute(compUnit);
            return new PipelineResult.Success(compUnit, output);
        } catch (IRSimulator.Trap e) {
            return new PipelineResult.RuntimeError(compUnit, "", formatRuntimeError(e));
        } catch (EtaFrontendException e) {
            return new PipelineResult.RuntimeError(compUnit, "", formatFrontendError(e));
        } catch (Exception e) {
            return new PipelineResult.RuntimeError(compUnit, "", "Unexpected runtime error: " + e.getMessage());
        }
    }

    private Result<List<Symbol>, EtaCompilerException> lex(String source) {
        List<Symbol> tokens = new ArrayList<>();
        try (StringReader reader = new StringReader(source)) {
            Lexer lexer = new Lexer(reader);
            Symbol token = lexer.next_token();
            while (token != null) {
                tokens.add(token);
                if (token.value instanceof LexError) {
                    break;
                }
                token = lexer.next_token();
            }
            return Result.ok(tokens);
        } catch (Exception e) {
            return Result.err(new LexingException(e.getMessage(), 0, 0));
        }
    }

    private Result<ASTNode, EtaCompilerException> parse(List<Symbol> tokens) {
        try {
            BufferedScanner scanner = new BufferedScanner(tokens);
            Parser parser = new Parser(scanner);
            Symbol result = parser.parse();
            return Result.ok((ASTNode) result.value);
        } catch (EtaFrontendException e) {
            return Result.err(e);
        } catch (Exception e) {
            if (e.getCause() instanceof EtaFrontendException efe) {
                return Result.err(efe);
            }
            for (Symbol token : tokens) {
                if (token.value instanceof LexError(int line, int column, String message)) {
                    return Result.err(new LexingException(message, line, column));
                }
            }
            return Result.err(new ParsingException(e.getMessage()));
        }
    }

    private Result<TypedProgram, EtaCompilerException> typecheck(ASTNode ast) {
        if (!(ast instanceof Program program)) {
            return Result.err(new ParsingException("Cannot typecheck interface files", 0, 0));
        }
        try {
            return Result.ok(typeChecker.check(program));
        } catch (EtaFrontendException e) {
            return Result.err(e);
        }
    }

    private Result<IRCompUnit, EtaCompilerException> irgen(TypedProgram typed, StageListener listener) {
        try {
            typed = TypedASTRenamer.abiRename(TypedASTRenamer.alphaRename(typed), typeChecker.getContext());
            if (optimizationConfig.frontendAstPhaseEnabled()) {
                typed = TypedASTOptimizer.runAllOptimizationPasses(typed);
            }

            IRGenerator gen = new IRGenerator();
            gen.addExtraRecordSchemas(typeChecker.getImportedRecordSchemas());
            IRCompUnit ir = gen.generate(typed);
            IRCompUnit lowered = new IRLowerer().lowerCompUnit(ir);
            if (optimizationConfig.loweredIrCleanupEnabled()) {
                lowered = (IRCompUnit) new IRConstFoldVisitor(new IRNodeFactory_c()).visit(lowered);
            }
            IRCompUnit reordered = new BasicBlockOrderer().reorder(lowered);

            Map<String, String> funcOrigin = new HashMap<>();
            reordered.functions().keySet().forEach(n -> funcOrigin.put(n, ""));

            reordered = new IRModuleLinker(fileController, optimizationConfig).link(
                reordered,
                typed.importedModules(),
                funcOrigin,
                typeChecker.getSelfModuleName()
            );
            reordered = optimizationPipeline.optimizeIr(reordered, adaptPhaseListener(listener));
            return Result.ok(reordered);
        } catch (EtaFrontendException e) {
            return Result.err(e);
        } catch (Exception e) {
            if (e.getCause() instanceof EtaFrontendException efe) {
                return Result.err(efe);
            }
            return Result.err(new LexingException(e.getMessage(), 0, 0));
        }
    }

    /// Bridge a [StageListener] to an [OptimizationPipeline.PhaseListener] so
    /// the optimization pipeline can notify the CLI / tests at each phase
    /// boundary without depending on the CompilerPipeline-level listener type.
    private static OptimizationPipeline.PhaseListener adaptPhaseListener(StageListener listener) {
        return new OptimizationPipeline.PhaseListener() {
            @Override
            public void onPhase(String phaseName, IRCompUnit ir) {
                listener.onOptimizationPhase(phaseName, ir);
            }

            @Override
            public boolean wantsPhase(String phaseName) {
                return listener.wantsOptimizationPhase(phaseName);
            }
        };
    }

    private Result<String, EtaCompilerException> codegen(IRCompUnit compUnit) {
        try {
            Tiler tiler = new DPTiler();
            Map<String, List<Instruction>> tiled =
                optimizationPipeline.optimizePreRegisterAllocation(tiler.tile(compUnit));
            RegAlloc regAlloc = selectRegAlloc(optimizationConfig);
            Map<String, RegAlloc.AllocResult> allocated = new LinkedHashMap<>();
            for (var entry : tiled.entrySet()) {
                allocated.put(entry.getKey(), regAlloc.allocate(entry.getValue()));
            }
            allocated = optimizationPipeline.optimizePostRegisterAllocation(allocated);
            return Result.ok(new AssemblyEmitter().emit(compUnit, allocated));
        } catch (EtaBackendException e) {
            return Result.err(e);
        } catch (Exception e) {
            // Print the full stacktrace for debugging diagnostic loops; the
            // wrapped exception only carries the message.
            if (Boolean.getBoolean("bonix.debug")) e.printStackTrace();
            return Result.err(new CodegenException("Code generation failed: " + e.getMessage(), e));
        }
    }

    /// Pick a register allocator. With `-Oreg`/`-Omc` on we use the
    /// graph-coloring allocator (with move coalescing); without, we
    /// fall back to [SpillAllRegAlloc], the naive baseline that spills
    /// every temp to a stack slot.
    ///
    /// The `bonix.regalloc` system property still overrides this
    /// selection (used by A/B tests that want to force one allocator
    /// regardless of CLI flags).
    private static RegAlloc selectRegAlloc(OptimizationConfig cfg) {
        String prop = System.getProperty(RegisterAllocators.SYSTEM_PROPERTY);
        if (prop != null) {
            return RegisterAllocators.byNameOrDefault(prop).create();
        }
        String name = cfg.regAllocEnabled()
            ? RegisterAllocators.DEFAULT_NAME
            : "spillall";
        return RegisterAllocators.byNameOrDefault(name).create();
    }

    String lexDebugRepr(List<Symbol> tokens) {
        if (tokens.isEmpty()) {
            return "";
        }
        List<String> lines = tokens.stream().map(t -> t.value.toString()).toList();
        return String.join(System.lineSeparator(), lines) + System.lineSeparator();
    }

    String parseDebugRepr(ASTNode ast) {
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        CodeWriterSExpPrinter sExpPrinter = new CodeWriterSExpPrinter(printWriter);
        ASTNode.printSExp(sExpPrinter, ast);
        sExpPrinter.close();
        return stringWriter + System.lineSeparator();
    }

    String typecheckDebugRepr(TypedProgram typed) {
        return "Valid Eta Program" + System.lineSeparator();
    }

    String irgenDebugRepr(IRCompUnit compUnit) {
        return compUnit.toSExp() + System.lineSeparator();
    }

    String codegenDebugRepr(String assembly) {
        return assembly;
    }

    public enum Stage {LEX, PARSE, TYPECHECK, IRGEN, CODEGEN}

    /// Observer for pipeline stage events. The CLI provides a listener that
    /// writes debug files; tests and the programmatic API use
    /// {@link StageListener#NOOP}.
    ///
    /// `onOptimizationPhase` fires zero or more times during the IRGEN stage
    /// (between {@link #onSuccess onSuccess(IRGEN, ...)} firing and IR being
    /// returned), once per optimization phase boundary. Listeners that don't
    /// care about phase snapshots can leave the default no-op in place; the
    /// pipeline asks via [#wantsOptimizationPhase] before assembling each
    /// snapshot, so unused listeners pay no cost.
    public interface StageListener {

        StageListener NOOP = new StageListener() {
            @Override
            public void onSuccess(Stage stage, String debugRepr) {
            }

            @Override
            public void onError(Stage stage, EtaCompilerException error) {
            }

            @Override
            public boolean wantsOptimizationPhase(String phase) { return false; }
        };

        void onSuccess(Stage stage, String debugRepr);

        void onError(Stage stage, EtaCompilerException error);

        /// Notification of an IR snapshot at an optimization phase boundary.
        /// Default no-op.
        default void onOptimizationPhase(String phase, IRCompUnit ir) {}

        /// Whether this listener wants snapshots for the given phase. Default
        /// `true` — override to `false` to skip the cost of snapshot
        /// reassembly when not needed.
        default boolean wantsOptimizationPhase(String phase) { return true; }
    }

    /// Monadic result of a single pipeline stage. {@code flatMap} chains stages together, propagating {@link Failed} and {@link Skipped} automatically.
    public sealed interface StageResult<T> {

        static <T> StageResult<T> success(T value) {
            return new Success<>(value);
        }

        /// Monadic bind. Executes {@code stageFn} if this is {@link Success} and {@code stage <= targetStage}. Propagates {@link Failed}/{@link Skipped} unchanged. Notifies {@code listener} on success/error.
        default <O> StageResult<O> flatMap(Stage stage, Stage targetStage, Function<T, Result<O, EtaCompilerException>> stageFn, Function<O, String> debugRepr, StageListener listener) {
            return switch (this) {
                case Failed<T> f -> new Failed<>(f.error());
                case Skipped<T> _ -> new Skipped<>();
                case Success<T>(T value) -> {
                    if (stage.ordinal() > targetStage.ordinal()) {
                        yield new Skipped<>();
                    }
                    Result<O, EtaCompilerException> result = stageFn.apply(value);
                    yield result.match(err -> {
                        listener.onError(stage, err);
                        return new Failed<O>(err);
                    }, ok -> {
                        listener.onSuccess(stage, debugRepr.apply(ok));
                        return new Success<O>(ok);
                    });
                }
            };
        }

        record Success<T>(T value) implements StageResult<T> {

        }

        record Failed<T>(EtaCompilerException error) implements StageResult<T> {

        }

        record Skipped<T>() implements StageResult<T> {

        }
    }

    /// Result of running the full pipeline (compile + execute).
    public sealed interface PipelineResult {

        record Success(IRCompUnit compUnit, String output) implements PipelineResult {

        }

        record CompileError(String message) implements PipelineResult {

        }

        record RuntimeError(IRCompUnit compUnit, String partialOutput, String errorMessage) implements PipelineResult {

        }
    }
}
