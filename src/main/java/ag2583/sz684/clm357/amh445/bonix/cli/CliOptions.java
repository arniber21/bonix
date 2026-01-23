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
        description = "The Bo Nix Campiler for the Eta language. ",
        mixinStandardHelpOptions = true,  // Adds --help and --version
        version = "Bo Nix 1.0"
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
        System.out.println("Bo Nix compiler starting...");
        return 0;
    }

    public List<Path> getSourceFiles() { return sourceFiles; }
    public boolean isLexOnly() { return lexOnly; }
    public Path getDiagnosticDir() { return diagnosticDir; }
    public int getOptimizationLevel() { return optimizationLevel; }
    public boolean isVerbose() { return verbose; }
}