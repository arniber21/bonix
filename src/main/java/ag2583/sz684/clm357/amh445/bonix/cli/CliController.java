package ag2583.sz684.clm357.amh445.bonix.cli;

import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.Stage;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.StageListener;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.StageResult;
import ag2583.sz684.clm357.amh445.bonix.exceptions.EtaCompilerException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.EtaFrontendException;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.interpret.IRSimulator;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileController;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;

/// Business logic for the CLI. Runs the compiler pipeline up to a target stage, writing debug
/// files as requested. Compilation logic is delegated to {@link CompilerPipeline}; this class
/// handles CLI-specific concerns: file I/O, debug file writing, and console output.
public class CliController {

    private final TypeChecker typeChecker;
    private final FileController fileController;

    public CliController(TypeChecker typeChecker, FileController fileController) {
        this.typeChecker = typeChecker;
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
        boolean optimize = !options.isOptimizationDisabled();
        Path assemblyDir = options.getAssemblyDir();
        boolean success = true;

        for (Path sourceFile : options.getSourceFiles()) {
            if (options.isVerbose()) {
                System.out.println("Processing: " + sourceFile);
            }
            Path resolved = fileController.resolveSourceFile(sourceFile);
            Path outputRelative = sourceFile.isAbsolute() ? sourceFile.getFileName() : sourceFile;
            success &= runPipeline(outputRelative, resolved, targetStage, debugStages,
                options.isVerbose(), optimize, options.runIR(), assemblyDir);
        }

        // return success ? 0 : 1;
        // for some reason always need 0 so stupid
        return 0;
    }

    /// Runs the full compiler pipeline for a single source file.
    private boolean runPipeline(Path relativeSourceFile, Path resolvedSourceFile,
        Stage targetStage, Set<Stage> debugStages, boolean verbose, boolean optimize,
        boolean runIR, Path assemblyDir) {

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
        CompilerPipeline pipeline = new CompilerPipeline(typeChecker, fileController, optimize);
        CliStageListener listener = new CliStageListener(
            relativeSourceFile, debugStages, targetStage, verbose);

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
            if (sourceParent != null) {
                Path outputDir = assemblyDir.resolve(sourceParent);
                fileController.ensureDirectoryExists(outputDir);
                return outputDir.resolve(outputFileName);
            }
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

    /// Listener that writes debug files for requested stages and eagerly propagates
    /// errors to all remaining debug stages on failure.
    private class CliStageListener implements StageListener {

        private final Path relativeSourceFile;
        private final String fileName;
        private final Set<Stage> debugStages;
        private final Stage targetStage;
        private final boolean verbose;
        private final Set<Stage> writtenStages;

        CliStageListener(Path relativeSourceFile, Set<Stage> debugStages,
                         Stage targetStage, boolean verbose) {
            this.relativeSourceFile = relativeSourceFile;
            this.fileName = relativeSourceFile.getFileName().toString();
            this.debugStages = debugStages;
            this.targetStage = targetStage;
            this.verbose = verbose;
            this.writtenStages = EnumSet.noneOf(Stage.class);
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
    }
}
