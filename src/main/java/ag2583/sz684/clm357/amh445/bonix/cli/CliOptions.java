package ag2583.sz684.clm357.amh445.bonix.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;

@Command(
        name = "etac",
        description = "Bonix compiler for eta/rho languages",
        mixinStandardHelpOptions = true,  // Adds --help and --version
        version = "Bonix 1.0"
)
public class CliOptions implements Callable<Integer> {
    @Parameters(
            description = "Source files to compile (.eta, .eti)"
    )
    private List<Path> sourceFiles;

    @Option(
            names = {"-L", "--lex"},
            description = "Generate lexical analysis output (.lexed)"
    )
    private boolean lexOnly;

    @Option(
            names = {"-D", "--diagnostic-dir"},
            description = "Directory for diagnostic output",
            defaultValue = "."
    )
    private Path diagnosticDir;

    @Option(
            names = {"-O", "--optimize"},
            description = "Optimization level (0-3)",
            defaultValue = "0"
    )
    private int optimizationLevel;

    @Option(
            names = {"-v", "--verbose"},
            description = "Verbose output"
    )
    private boolean verbose;

    @Override
    public Integer call() {
        // This is where your compiler driver logic will go
        System.out.println("Bonix compiler starting...");

        if (verbose) {
            System.out.println("Source files: " + sourceFiles);
            System.out.println("Diagnostic dir: " + diagnosticDir);
            System.out.println("Lex only: " + lexOnly);
        }

        // For PA1, you'll add lexer logic here
        // For now, just print that we'd compile
        if (sourceFiles != null && !sourceFiles.isEmpty()) {
            for (Path file : sourceFiles) {
                System.out.println("Would compile: " + file);
            }
        }

        return 0;  // Exit code: 0 = success
    }

    public List<Path> getSourceFiles() { return sourceFiles; }
    public boolean isLexOnly() { return lexOnly; }
    public Path getDiagnosticDir() { return diagnosticDir; }
    public int getOptimizationLevel() { return optimizationLevel; }
    public boolean isVerbose() { return verbose; }
}