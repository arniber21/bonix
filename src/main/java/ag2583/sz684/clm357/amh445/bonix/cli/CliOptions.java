package ag2583.sz684.clm357.amh445.bonix.cli;

import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

/// Entrypoint for PicoCLI. Stores user input from CLI and handles execution.
/// Execution logic is delegated to CliController
@Command(name = "etac", description = "The Bo Nix Campiler for the Eta language. ", mixinStandardHelpOptions = true,  // Adds --help and --version
    version = "Bo Nix 1.0")
public class CliOptions implements Callable<Integer> {

    @Spec
    CommandSpec spec;

    /// List of source files to compile
    @Parameters(description = "Source files to compile (.eta, .eti)")
    private List<Path> sourceFiles;

    /// Whether we should lex only or not
    @Option(names = {"-L",
        "--lex"}, description = "Generate lexical analysis output (.lexed)")
    private boolean lex;

    /// Whether we should parse only or not
    @Option(names = {"-P",
        "--parse"}, description = "Output pretty-printed AST (.parsed)")
    private boolean parse;

    /// Whether we should typecheck only or not
    @Option(names = {"-T",
        "--typecheck"}, description = "Attempt to type-check the AST (.typed)")
    private boolean typeCheck;

    /// Generate intermediate representation (IR) code
    @Option(names = {
        "--irgen"}, description = "Generate intermediate representation (IR) code (.ir)")
    private boolean irgen;

    /// Generate and interpret intermediate representation (IR) code
    @Option(names = {
        "--irrun"}, description = "Generate and interpret intermediate representation (IR) code")
    private boolean irrun;

    /// Base directory for diagnostics
    @Option(names = {"-D",
        "--diagnostic-dir"}, description = "Directory for diagnostic output")
    private Path diagnosticDir;

    /// Enable specifying where to find input source files.
    @Option(names = {
        "-sourcepath"}, description = "Specify where to find input source files")
    private Path sourcePath;

    /// Enable specifying where to find interface files.
    @Option(names = {
        "-libpath"}, description = "Specify where to find library interface files")
    private Path libPath;

    /// Directory for generated assembly output files
    @Option(names = {"-d"}, description = "Directory for generated assembly output files")
    private Path assemblyDir;

    /// Target operating system for code generation
    @Option(names = {"-target"}, description = "Specify the target operating system (default: linux)")
    private String target = "linux";

    /// Disable optimizations (constant folding, etc.).
    @Option(names = {"-O", "--optimize"}, description = "Disable optimizations")
    private boolean disableOptimizations;

    /// Enable verbose mode, which just prints more things.
    @Option(names = {"-v", "--verbose"}, description = "Verbose output")
    private boolean verbose;

    @Override
    public Integer call() {
        if (sourceFiles == null || sourceFiles.isEmpty()) {
            spec.commandLine().usage(System.out);
            return 0;
        }
        if (!validateDirectoryOption("-sourcepath", sourcePath, true)) {
            return 1;
        }
        if (!validateDirectoryOption("-libpath", libPath, true)) {
            return 1;
        }
        if (!validateDiagnosticDirOption(diagnosticDir)) {
            return 1;
        }
        if (!validateDiagnosticDirOption(assemblyDir)) {
            return 1;
        }
        if (!Set.of("linux", "windows", "macos").contains(target)) {
            System.err.println("Error: unsupported target: " + target
                + ". Supported targets: linux, windows, macos");
            return 1;
        }
        Path effectiveSourceRoot =
            sourcePath != null ? sourcePath : Path.of(".");
        if (!validateSourceFiles(effectiveSourceRoot, sourceFiles)) {
            return 1;
        }
        FileControllerImpl fileController = new FileControllerImpl(
            Maybe.from(sourcePath), Maybe.from(libPath),
            Maybe.from(diagnosticDir));
        return new CliController(new TypeChecker(fileController),
            fileController).run(this);
    }

    public List<Path> getSourceFiles() {
        return sourceFiles;
    }

    public boolean writeLexedFile() {
        return lex;
    }

    public boolean writeParsedFile() {
        return parse;
    }

    public boolean writeTypeCheckFile() {
        return typeCheck;
    }

    public boolean writeIRGenFile() {
        return irgen;
    }

    public boolean runIR() {
        return irrun;
    }

    public Path getDiagnosticDir() {
        return diagnosticDir;
    }

    public boolean isOptimizationDisabled() {
        return disableOptimizations;
    }

    public boolean isVerbose() {
        return verbose;
    }

    public Path getSourcePath() {
        return sourcePath;
    }

    public Path getLibPath() {
        return libPath;
    }

    public Path getAssemblyDir() {
        return assemblyDir;
    }

    public String getTarget() {
        return target;
    }

    private boolean validateDirectoryOption(String optionName, Path path,
        boolean mustExist) {
        if (path == null) {
            return true;
        }
        if (mustExist && !Files.exists(path)) {
            System.err.println(
                "Error: invalid " + optionName + " (does not exist): " + path);
            return false;
        }
        if (Files.exists(path) && !Files.isDirectory(path)) {
            System.err.println(
                "Error: invalid " + optionName + " (not a directory): " + path);
            return false;
        }
        return true;
    }

    private boolean validateDiagnosticDirOption(Path path) {
        if (path == null) {
            return true;
        }
        if (Files.exists(path) && !Files.isDirectory(path)) {
            System.err.println(
                "Error: invalid -D/--diagnostic-dir (not a directory): "
                    + path);
            return false;
        }
        if (!Files.exists(path)) {
            try {
                Files.createDirectories(path);
            } catch (IOException e) {
                System.err.println(
                    "Error: invalid -D/--diagnostic-dir (cannot create directory): "
                        + path);
                return false;
            }
        }
        return true;
    }

    private boolean validateSourceFiles(Path sourceRoot, List<Path> files) {
        boolean valid = true;
        for (Path sourceFile : files) {
            Path resolved = sourceRoot.resolve(sourceFile);
            if (!Files.exists(resolved)) {
                System.err.println("Error: source file not found: " + resolved);
                valid = false;
                continue;
            }
            if (!Files.isRegularFile(resolved)) {
                System.err.println(
                    "Error: source path is not a file: " + resolved);
                valid = false;
            }
        }
        return valid;
    }
}
