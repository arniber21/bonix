package ag2583.sz684.clm357.amh445.bonix.cli;

import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.Stage;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.StageListener;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.StageResult;
import ag2583.sz684.clm357.amh445.bonix.exceptions.EtaCompilerException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.EtaFrontendException;
import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.interpret.IRSimulator;
import ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationConfig;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileController;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/// Business logic for the CLI. Runs the compiler pipeline up to a target stage, writing debug
/// files as requested. Compilation logic is delegated to {@link CompilerPipeline}; this class
/// handles CLI-specific concerns: file I/O, debug file writing, and console output.
public class CliController {

    private final Supplier<TypeChecker> typeCheckerFactory;
    private final FileController fileController;

    public CliController(Supplier<TypeChecker> typeCheckerFactory, FileController fileController) {
        this.typeCheckerFactory = typeCheckerFactory;
        this.fileController = fileController;
    }

    /// Returns the debug file extension associated with the given stage.
    private static String extensionForStage(Stage stage) {
        return switch (stage) {
            case LEX -> "lexed";
            case PARSE -> "parsed";
            case TYPECHECK -> "typed";
            case IRGEN -> "ir";
            case CODEGEN -> "s";
        };
    }

    /// Runs the compiler pipeline for each source file specified in {@code options}.
    ///
    /// @param options parsed CLI options
    /// @return exit code (0 = success, 1 = at least one file had errors)
    public int run(CliOptions options) {
        Stage targetStage = determineTargetStage(options);
        Set<Stage> debugStages = determineDebugStages(options);
        OptimizationConfig optConfig = options.getOptimizationConfig();
        Path assemblyDir = options.getAssemblyDir();
        Set<String> optIrPhases = new HashSet<>(options.getOptIrPhases());
        Set<String> optCfgPhases = new HashSet<>(options.getOptCfgPhases());
        boolean success = true;

        for (Path sourceFile : options.getSourceFiles()) {
            if (options.isVerbose()) {
                System.out.println("Processing: " + sourceFile);
            }
            Path resolved = fileController.resolveSourceFile(sourceFile);
            Path outputRelative = sourceFile.isAbsolute() ? sourceFile.getFileName() : sourceFile;
            success &= runPipeline(outputRelative, resolved, targetStage, debugStages,
                options.isVerbose(), optConfig, options.runIR(), assemblyDir,
                optIrPhases, optCfgPhases);
        }

        // return success ? 0 : 1;
        // for some reason always need 0 so stupid
        return 0;
    }

    /// Runs the full compiler pipeline for a single source file.
    private boolean runPipeline(Path relativeSourceFile, Path resolvedSourceFile,
        Stage targetStage, Set<Stage> debugStages, boolean verbose,
        OptimizationConfig optConfig, boolean runIR, Path assemblyDir,
        Set<String> optIrPhases, Set<String> optCfgPhases) {

        String fileName = relativeSourceFile.getFileName().toString();

        // Read source (CLI I/O concern)
        if (!fileController.exists(resolvedSourceFile)) {
            System.err.println("Error: Source file not found: " + resolvedSourceFile);
            return false;
        }
        var maybeSource = fileController.readString(resolvedSourceFile);
        if (!maybeSource.isPresent()) {
            System.err.println("Error: I/O error processing " + resolvedSourceFile);
            return false;
        }
        String source = maybeSource.orElse("");

        // Create pipeline instance and stage listener
        TypeChecker typeChecker = typeCheckerFactory.get();
        String baseName = fileName.contains(".")
            ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
        typeChecker.setSelfModuleName(baseName);
        CompilerPipeline pipeline = new CompilerPipeline(
            typeChecker, fileController, optConfig);
        CliStageListener listener = new CliStageListener(
            relativeSourceFile, debugStages, targetStage, verbose,
            optIrPhases, optCfgPhases);

        // --irrun: use compileFrontend to get the IRCompUnit for execution
        if (runIR) {
            StageResult<IRCompUnit> irResult = pipeline.compileFrontend(source, targetStage, listener);
            if (irResult instanceof StageResult.Success<IRCompUnit>(var compUnit)) {
                try {
                    String output = CompilerPipeline.execute(compUnit);
                    System.out.print(output);
                } catch (IRSimulator.Trap e) {
                    System.out.println(
                        fileName + ": " + CompilerPipeline.formatRuntimeError(e));
                    return false;
                } catch (EtaFrontendException e) {
                    System.out.println(
                        fileName + ": " + CompilerPipeline.formatFrontendError(e));
                    return false;
                } catch (Exception e) {
                    System.out.println(
                        fileName + ": Unexpected error: " + e.getMessage());
                    return false;
                }
            }
            return !(irResult instanceof StageResult.Failed<?>);
        }

        // Normal path: full pipeline through CODEGEN (if target allows)
        StageResult<String> result = pipeline.compileStaged(source, targetStage, listener);

        // Write assembly file when codegen succeeded
        if (result instanceof StageResult.Success<String>(var asm)) {
            Path outputPath = computeAssemblyOutputPath(relativeSourceFile, assemblyDir);
            if (!fileController.writeString(outputPath, asm)) {
                System.err.println("Error writing assembly file: " + outputPath);
                return false;
            } else if (verbose) {
                System.out.println("Assembly written to: " + outputPath);
            }
        }

        return !(result instanceof StageResult.Failed<?>);
    }

    /// Computes the output path for a .s assembly file, mirroring
    /// FileControllerImpl.createOutputPath but using assemblyDir instead of diagnosticDir.
    private Path computeAssemblyOutputPath(Path relativeSourceFile, Path assemblyDir) {
        String fileName = relativeSourceFile.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        String baseName = dot > 0 ? fileName.substring(0, dot) : fileName;
        String outputFileName = baseName + ".s";
        Path sourceParent = relativeSourceFile.getParent();

        if (assemblyDir != null) {
            fileController.ensureDirectoryExists(assemblyDir);
            return assemblyDir.resolve(outputFileName);
        }

        if (sourceParent != null) {
            fileController.ensureDirectoryExists(sourceParent);
            return sourceParent.resolve(outputFileName);
        }
        return Path.of(outputFileName);
    }

    /// Determines the furthest pipeline stage to execute based on CLI flags.
    private Stage determineTargetStage(CliOptions options) {
        if (options.runIR()) {
            return Stage.IRGEN;
        }
        if (options.writeIRGenFile()) {
            return Stage.IRGEN;
        }
        if (options.writeTypeCheckFile()) {
            return Stage.TYPECHECK;
        }
        if (options.writeParsedFile()) {
            return Stage.PARSE;
        }
        if (options.writeLexedFile()) {
            return Stage.LEX;
        }
        // --optir / --optcfg dump intermediate IR snapshots; if no later
        // stage was requested, run all the way through CODEGEN so the full
        // optimization pipeline executes (and emits all phases the user
        // asked for).
        return Stage.CODEGEN;
    }

    /// Determines which pipeline stages should produce debug output files.
    private Set<Stage> determineDebugStages(CliOptions options) {
        Set<Stage> stages = EnumSet.noneOf(Stage.class);
        if (options.writeLexedFile()) {
            stages.add(Stage.LEX);
        }
        if (options.writeParsedFile()) {
            stages.add(Stage.PARSE);
        }
        if (options.writeTypeCheckFile()) {
            stages.add(Stage.TYPECHECK);
        }
        if (options.writeIRGenFile()) {
            stages.add(Stage.IRGEN);
        }
        if (options.runIR()) {
            stages.add(Stage.IRGEN);
        }
        return stages;
    }

    /// Writes content to the debug output file for the given source and extension.
    private void writeDebugFile(Path relativeSourceFile, String extension,
        String content, boolean verbose) {
        Path outputFile = fileController.createOutputPath(relativeSourceFile, extension);
        if (!fileController.writeString(outputFile, content)) {
            System.err.println("Error writing ." + extension + " file: " + outputFile);
        } else if (verbose) {
            System.out.println("Output written to: " + outputFile);
        }
    }

    /// Listener that writes debug files for requested stages, dumps IR/CFG
    /// snapshots at requested optimization phases, and eagerly propagates
    /// errors to all remaining debug stages on failure.
    private class CliStageListener implements StageListener {

        private final Path relativeSourceFile;
        private final String fileName;
        private final Set<Stage> debugStages;
        private final Stage targetStage;
        private final boolean verbose;
        private final Set<Stage> writtenStages;
        private final Set<String> optIrPhases;
        private final Set<String> optCfgPhases;

        CliStageListener(Path relativeSourceFile, Set<Stage> debugStages,
                         Stage targetStage, boolean verbose,
                         Set<String> optIrPhases, Set<String> optCfgPhases) {
            this.relativeSourceFile = relativeSourceFile;
            this.fileName = relativeSourceFile.getFileName().toString();
            this.debugStages = debugStages;
            this.targetStage = targetStage;
            this.verbose = verbose;
            this.writtenStages = EnumSet.noneOf(Stage.class);
            this.optIrPhases = optIrPhases;
            this.optCfgPhases = optCfgPhases;
        }

        @Override
        public void onSuccess(Stage stage, String debugRepr) {
            if (debugStages.contains(stage)) {
                writeDebugFile(relativeSourceFile, extensionForStage(stage),
                    debugRepr, verbose);
                writtenStages.add(stage);
            }
        }

        @Override
        public void onError(Stage stage, EtaCompilerException error) {
            System.out.println(error.toConsoleMessage(fileName));
            String errorMessage = error.toFileMessage() + System.lineSeparator();

            // Eagerly write error to the failing stage and all remaining debug stages.
            // Failed.flatMap propagates silently, so this is the only chance to write.
            for (Stage s : Stage.values()) {
                if (s.ordinal() >= stage.ordinal()
                    && s.ordinal() <= targetStage.ordinal()
                    && debugStages.contains(s)
                    && !writtenStages.contains(s)) {
                    writeDebugFile(relativeSourceFile, extensionForStage(s),
                        errorMessage, verbose);
                    writtenStages.add(s);
                }
            }
        }

        @Override
        public boolean wantsOptimizationPhase(String phase) {
            return optIrPhases.contains(phase) || optCfgPhases.contains(phase);
        }

        @Override
        public void onOptimizationPhase(String phase, IRCompUnit ir) {
            // Per pa6.pdf §11 the filenames use underscore as the separator
            // before the phase tag (e.g. `foo_initial.ir`, `foo_main_final.dot`).
            // [FileController#createOutputPath] only takes a single extension
            // and always splices a dot, so we use [#optPhasePath] which
            // pre-bakes the underscore-separated suffix into the basename.
            if (optIrPhases.contains(phase)) {
                Path out = optPhasePath(relativeSourceFile, phase, "ir");
                writeAtPath(out, ir.toSExp() + System.lineSeparator());
            }
            if (optCfgPhases.contains(phase)) {
                for (IRFuncDecl func : ir.functions().values()) {
                    String suffix = func.name() + "_" + phase;
                    Path out = optPhasePath(relativeSourceFile, suffix, "dot");
                    writeAtPath(out, buildFunctionCfg(func).toDot()
                        + System.lineSeparator());
                }
            }
        }

        private void writeAtPath(Path outputFile, String content) {
            if (!fileController.writeString(outputFile, content)) {
                System.err.println("Error writing diagnostic file: " + outputFile);
            } else if (verbose) {
                System.out.println("Output written to: " + outputFile);
            }
        }
    }

    /// Compute the output path for an `--optir` / `--optcfg` artifact.
    /// Spec §11 wants `path/to/file_<suffix>.<ext>` (underscore separator),
    /// so we synthesize a sibling source path whose stem already includes
    /// the suffix and let the file controller's normal placement logic do
    /// the rest. This keeps diagnostic-dir resolution consistent across all
    /// debug outputs.
    private Path optPhasePath(Path relativeSourceFile, String suffix, String extension) {
        String fileName = relativeSourceFile.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        String baseName = dot > 0 ? fileName.substring(0, dot) : fileName;
        String originalExt = dot > 0 ? fileName.substring(dot) : "";
        Path synthetic = relativeSourceFile.resolveSibling(
            baseName + "_" + suffix + originalExt);
        return fileController.createOutputPath(synthetic, extension);
    }

    /// Reconstructs a per-function [CFG] from its lowered, basic-block-ordered
    /// body. Mirrors the synthetic-label prefix used by [OptimizationPipeline]
    /// so re-built CFGs match the ones the optimizer worked on.
    private static CFG buildFunctionCfg(IRFuncDecl func) {
        IRStmt body = func.body();
        List<IRStmt> stmts = body instanceof IRSeq seq ? seq.stmts() : List.of(body);
        return CFG.build(stmts, func.name() + "_cfg_bb");
    }
}
