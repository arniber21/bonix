package ag2583.sz684.clm357.amh445;

import ag2583.sz684.clm357.amh445.bonix.cli.CliOptions;
import picocli.CommandLine;

/// Program Entrypoint Connnects to the PicoCLI setup in `CliOptions.java`
public class Main {

    public static void main(String[] args) {
        int exitCode = new CommandLine(new CliOptions()).execute(args);
        System.exit(exitCode);
    }
}
