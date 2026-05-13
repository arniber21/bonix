package ag2583.sz684.clm357.amh445.bonix.cli;

import ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationConfig;
import ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationRegistry;
import ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationRegistry.OptimizationSpec;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParseResult;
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

    /// Print supported optimizations and exit.
    @Option(names = {"--report-opts"}, description = "List supported optimizations and exit")
    private boolean reportOpts;

    /// Phases at which to dump IR (e.g. `--optir initial --optir final`).
    /// Repeatable. Names match those in {@link
    /// ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationPipeline#ALL_PHASES}.
    @Option(names = {"--optir"}, paramLabel = "<phase>",
        description = "Emit IR at phase (initial|ssa|memory|loop|post-loop-cleanup|final). Repeatable.")
    private List<String> optIrPhases = new ArrayList<>();

    /// Phases at which to dump CFG dot files (per function). Repeatable.
    @Option(names = {"--optcfg"}, paramLabel = "<phase>",
        description = "Emit CFG dot file at phase (initial|ssa|memory|loop|post-loop-cleanup|final). Repeatable.")
    private List<String> optCfgPhases = new ArrayList<>();

    /// Enable verbose mode, which just prints more things.
    @Option(names = {"-v", "--verbose"}, description = "Verbose output")
    private boolean verbose;

    // -O and -O<opt> are added programmatically via [#buildCommandLine]
    // (picocli's CommandSpec API) so the registry of optimizations stays
    // the single source of truth. Their values are read back from the
    // parse result in [#getOptimizationConfig] below.

    /// Build a fully configured [CommandLine] for parsing `etac` arguments.
    /// Registers `-O` and one `-O<opt>` flag per [OptimizationRegistry]
    /// entry. Both [Main] and tests should use this factory rather than
    /// constructing [CommandLine] directly so the `-O*` flags are always
    /// in scope.
    public static CommandLine buildCommandLine(CliOptions options) {
        CommandLine cli = new CommandLine(options);
        // Disable POSIX clustering so `-Ocf` is parsed as the literal option
        // name "-Ocf" rather than as `-O -c -f`. Picocli matches exact option
        // names first, so `-O` and `-Ocf` coexist cleanly.
        cli.setPosixClusteredShortOptionsAllowed(false);

        CommandSpec spec = cli.getCommandSpec();
        spec.addOption(OptionSpec.builder("-O")
            .arity("0").type(boolean.class)
            .description("Disable all optimizations").build());
        for (OptimizationSpec opt : OptimizationRegistry.all()) {
            String suffix = opt.implemented() ? "" : " (not implemented in this build)";
            spec.addOption(OptionSpec.builder("-O" + opt.name())
                .arity("0").type(boolean.class)
                .description("Enable " + opt.description() + suffix)
                .build());
        }
        return cli;
    }

    @Override
    public Integer call() {
        // --report-opts is a "list capabilities and exit" flag and must run
        // before any source-file validation (it doesn't need any source files).
        if (reportOpts) {
            for (OptimizationSpec opt : OptimizationRegistry.implemented()) {
                System.out.println(opt.name());
            }
            return 0;
        }

        if (!validatePhases("--optir", optIrPhases)) {
            return 1;
        }
        if (!validatePhases("--optcfg", optCfgPhases)) {
            return 1;
        }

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
        if (!validateSourceFiles(sourceFiles)) {
            return 1;
        }
        FileControllerImpl fileController = new FileControllerImpl(
            Maybe.from(sourcePath), Maybe.from(libPath),
            Maybe.from(diagnosticDir));
        return new CliController(() -> new TypeChecker(fileController),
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

    /// Resolve the user's `-O` / `-O<opt>` selection into an
    /// [OptimizationConfig]. Semantics (per pa6.pdf §11):
    /// - No `-O*` flags at all → all optimizations enabled (default).
    /// - Only `-O` (no specific opts) → all disabled.
    /// - Any `-O<opt>` present → start from disabled, then enable the
    ///   listed opts. Plain `-O` alongside specific opts has no extra effect.
    public OptimizationConfig getOptimizationConfig() {
        ParseResult parsed = spec.commandLine().getParseResult();
        boolean disableAll = parsed.hasMatchedOption("-O");

        List<OptimizationSpec> selected = new ArrayList<>();
        for (OptimizationSpec opt : OptimizationRegistry.all()) {
            if (parsed.hasMatchedOption("-O" + opt.name())) {
                selected.add(opt);
            }
        }

        if (selected.isEmpty() && !disableAll) {
            return OptimizationConfig.allEnabled();
        }

        OptimizationConfig.Builder builder = OptimizationConfig.builder();
        for (OptimizationSpec opt : selected) {
            opt.apply().accept(builder, true);
        }
        return builder.build();
    }

    public boolean isReportOpts() { return reportOpts; }

    public List<String> getOptIrPhases() { return List.copyOf(optIrPhases); }

    public List<String> getOptCfgPhases() { return List.copyOf(optCfgPhases); }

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

    private boolean validatePhases(String optionName, List<String> phases) {
        if (phases == null || phases.isEmpty()) {
            return true;
        }
        Set<String> known = Set.copyOf(
            ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationPipeline.ALL_PHASES);
        boolean ok = true;
        for (String phase : phases) {
            if (!known.contains(phase)) {
                System.err.println("Error: invalid " + optionName + " phase: " + phase
                    + ". Known phases: " + String.join(", ",
                        ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationPipeline.ALL_PHASES));
                ok = false;
            }
        }
        return ok;
    }

    private boolean validateSourceFiles(List<Path> files) {
        boolean valid = true;
        for (Path sourceFile : files) {
            Path cwdRelative = sourceFile.isAbsolute() ? sourceFile : Path.of(".").resolve(sourceFile);
            Path resolved = Files.exists(cwdRelative) ? cwdRelative
                : (sourcePath != null ? sourcePath.resolve(sourceFile) : cwdRelative);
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
