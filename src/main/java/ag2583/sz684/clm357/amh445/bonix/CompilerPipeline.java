package ag2583.sz684.clm357.amh445.bonix;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Program;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTOptimizer;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTRenamer;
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
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java_cup.runtime.Symbol;

/// Shared compiler pipeline used by both the CLI and tests. Provides compilation (source → IR) and
/// execution (IR → output) with uniform, graceful error handling.
public final class CompilerPipeline {

    private final TypeChecker typeChecker;
    private final FileController fileController;
    private final boolean optimize;

    public CompilerPipeline(TypeChecker typeChecker, FileController fileController,
        boolean optimize) {
        this.typeChecker = typeChecker;
        this.fileController = fileController;
        this.optimize = optimize;
    }

    /// Executes an IR compilation unit by finding the main function and simulating it. Captures all
    /// stdout/stderr output produced during simulation.
    ///
    /// @throws IRSimulator.Trap     on runtime errors (div by zero, OOB, etc.)
    /// @throws EtaFrontendException on frontend errors surfaced at runtime
    public static String execute(IRCompUnit compUnit) {
        String mainFn = compUnit.functions().keySet().stream()
            .filter(name -> name.startsWith("_Imain_")).findFirst()
            .orElseThrow(() -> new IRSimulator.Trap("No main function found"));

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
            case LexingException lex ->
                "Lexical error at " + lex.getLine() + ":" + lex.getCol() + ": " + lex.getMessage();
            case ParsingException parse ->
                "Syntax error at " + parse.getLine() + ":" + parse.getCol() + ": "
                    + parse.getMessage();
            case SemanticException sem ->
                "Semantic error at " + sem.getLine() + ":" + sem.getCol() + ": " + sem.getMessage();
        };
    }

    /// Formats a runtime (IR simulator) error into a readable error message.
    public static String formatRuntimeError(IRSimulator.Trap e) {
        if (e instanceof IRSimulator.OutOfBoundTrap) {
            return "Runtime error (out of bounds): " + e.getMessage();
        }
        return "Runtime error: " + e.getMessage();
    }

    /// Compiles source through staged pipeline up to {@code targetStage}, notifying
    /// {@code listener} at each stage. This is the single source of truth for the compilation
    /// pipeline.
    public StageResult<IRCompUnit> compileStaged(String source, Stage targetStage,
        StageListener listener) {
        return StageResult.success(source)
            .flatMap(Stage.LEX, targetStage, this::lex, this::lexDebugRepr, listener)
            .flatMap(Stage.PARSE, targetStage, this::parse, this::parseDebugRepr, listener)
            .flatMap(Stage.TYPECHECK, targetStage, this::typecheck, this::typecheckDebugRepr,
                listener)
            .flatMap(Stage.IRGEN, targetStage, this::irgen, this::irgenDebugRepr, listener);
    }

    /// Compiles source code through the full pipeline. Throws on error.
    ///
    /// @throws EtaFrontendException on lexing, parsing, or semantic errors
    public IRCompUnit compile(String source) {
        return switch (compileStaged(source, Stage.IRGEN, StageListener.NOOP)) {
            case StageResult.Success<IRCompUnit> s -> s.value();
            case StageResult.Failed<IRCompUnit> f -> throw f.error();
            case StageResult.Skipped<IRCompUnit> _ ->
                throw new IllegalStateException("unreachable: IRGEN == IRGEN");
        };
    }

    /// Runs the full pipeline (compile + execute) with graceful error handling. Never throws — all
    /// errors are captured in the returned {@link PipelineResult}.
    public PipelineResult run(String source) {
        IRCompUnit compUnit;
        try {
            compUnit = compile(source);
        } catch (EtaFrontendException e) {
            return new PipelineResult.CompileError(formatFrontendError(e));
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
            return new PipelineResult.RuntimeError(compUnit, "",
                "Unexpected runtime error: " + e.getMessage());
        }
    }

    private Result<List<Symbol>, EtaFrontendException> lex(String source) {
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

    private Result<ASTNode, EtaFrontendException> parse(List<Symbol> tokens) {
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

    private Result<TypedProgram, EtaFrontendException> typecheck(ASTNode ast) {
        if (!(ast instanceof Program program)) {
            return Result.err(new ParsingException("Cannot typecheck interface files", 0, 0));
        }
        try {
            return Result.ok(typeChecker.check(program));
        } catch (EtaFrontendException e) {
            return Result.err(e);
        }
    }

    private Result<IRCompUnit, EtaFrontendException> irgen(TypedProgram typed) {
        try {
            typed = TypedASTRenamer.abiRename(TypedASTRenamer.alphaRename(typed),
                typeChecker.getContext());
            if (optimize) {
                typed = TypedASTOptimizer.runAllOptimizationPasses(typed);
            }

            IRCompUnit ir = new IRGenerator().generate(typed);
            IRCompUnit lowered = new IRLowerer().lowerCompUnit(ir);
            if (optimize) {
                lowered = (IRCompUnit) new IRConstFoldVisitor(new IRNodeFactory_c()).visit(lowered);
            }
            IRCompUnit reordered = new BasicBlockOrderer().reorder(lowered);

            Map<String, String> funcOrigin = new HashMap<>();
            reordered.functions().keySet().forEach(n -> funcOrigin.put(n, ""));

            reordered = new IRModuleLinker(fileController, optimize).link(reordered,
                typed.importedModules(), funcOrigin);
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

    public enum Stage {LEX, PARSE, TYPECHECK, IRGEN}

    /// Observer for pipeline stage events. The CLI provides a listener that writes debug files;
    /// tests and the programmatic API use {@link StageListener#NOOP}.
    public interface StageListener {

        StageListener NOOP = new StageListener() {
            @Override
            public void onSuccess(Stage stage, String debugRepr) {
            }

            @Override
            public void onError(Stage stage, EtaFrontendException error) {
            }
        };

        void onSuccess(Stage stage, String debugRepr);

        void onError(Stage stage, EtaFrontendException error);
    }

    /// Monadic result of a single pipeline stage. {@code flatMap} chains stages together,
    /// propagating {@link Failed} and {@link Skipped} automatically.
    public sealed interface StageResult<T> {

        static <T> StageResult<T> success(T value) {
            return new Success<>(value);
        }

        /// Monadic bind. Executes {@code stageFn} if this is {@link Success} and
        /// {@code stage <= targetStage}. Propagates {@link Failed}/{@link Skipped} unchanged.
        /// Notifies {@code listener} on success/error.
        default <O> StageResult<O> flatMap(Stage stage, Stage targetStage,
            Function<T, Result<O, EtaFrontendException>> stageFn, Function<O, String> debugRepr,
            StageListener listener) {
            return switch (this) {
                case Failed<T> f -> new Failed<>(f.error());
                case Skipped<T> _ -> new Skipped<>();
                case Success<T>(T value) -> {
                    if (stage.ordinal() > targetStage.ordinal()) {
                        yield new Skipped<>();
                    }
                    Result<O, EtaFrontendException> result = stageFn.apply(value);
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

        record Failed<T>(EtaFrontendException error) implements StageResult<T> {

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

        record RuntimeError(IRCompUnit compUnit, String partialOutput,
                            String errorMessage) implements PipelineResult {

        }
    }
}
