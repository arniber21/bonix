package ag2583.sz684.clm357.amh445;

import ag2583.sz684.clm357.amh445.bonix.cli.CliOptions;

/// Program entrypoint. Delegates to [CliOptions#buildCommandLine] which
/// registers the modular `-O<opt>` flag per [
/// ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationRegistry] entry.
public class Main {

    public static void main(String[] args) {
        int exitCode = CliOptions.buildCommandLine(new CliOptions()).execute(args);
        System.exit(exitCode);
    }
}
