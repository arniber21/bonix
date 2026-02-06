package ag2583.sz684.clm357.amh445.bonix.cli;

import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import java.io.BufferedWriter;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/// Business Logic for handling CLI
public class CliController {

    /// Main entrypoint
    ///
    /// @return exit code
    public int run(CliOptions options) {
        // Ensure diagnostic directory exists
        if (!ensureDirectoryExists(options.getDiagnosticDir())) {
            return 1;
        }

        // Process each source file
        boolean success = true;
        for (Path sourceFile : options.getSourceFiles()) {
            if (options.isVerbose()) {
                System.out.println("Processing: " + sourceFile);
            }

            boolean fileSuccess = options.isLexOnly() ? runLexPhase(sourceFile, options)
                : runFullCompilation(sourceFile, options);

            // super tuff bitwise and
            success &= fileSuccess;
        }

        return success ? 0 : 1;
    }

    /// Executes lexical analysis on a source file and writes tokens to .lexed file.
    ///
    /// @return if the run was successful
    private boolean runLexPhase(Path sourceFile, CliOptions options) {
        try {
            Path outputFile = createLexedOutputPath(sourceFile, options.getDiagnosticDir());

            try (FileReader reader = new FileReader(
                sourceFile.toFile()); BufferedWriter writer = new BufferedWriter(
                new FileWriter(outputFile.toFile()))) {

                Lexer lexer = new Lexer(reader);
                var token = lexer.nextToken();

                while (token != null) {
                    writer.write(token.value.toString());
                    writer.newLine();

                    // Stop if we hit an error
                    if (token.value instanceof Lexer.Token.LexError) {
                        break;
                    }

                    token = lexer.nextToken();
                }

                if (options.isVerbose()) {
                    System.out.println("Lexed output written to: " + outputFile);
                }
                return true;
            }

        } catch (FileNotFoundException e) {
            System.err.println("Error: Source file not found: " + sourceFile);
            return false;
        } catch (IOException e) {
            System.err.println("Error: I/O error processing " + sourceFile + ": " + e.getMessage());
            return false;
        }
    }

    /// Bo Nix
    private boolean runFullCompilation(Path sourceFile, CliOptions options) {
        if (options.isVerbose()) {
            System.out.println(
                "Bo Nix will reunite with his father Adam Hoskin when he finds the promsied land.");
        }
        return true;
    }

    /// Creates and returns the output path for lexed token file.
    private Path createLexedOutputPath(Path sourceFile, Path diagnosticDir) {
        String fileName = sourceFile.getFileName().toString();
        String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
        return diagnosticDir.resolve(baseName + ".lexed");
    }

    /// Ensures the specified directory exists, creating it if not.
    ///
    /// @return true if directory exists or was created, false on error
    private boolean ensureDirectoryExists(Path dir) {
        try {
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
            }
            return true;
        } catch (IOException e) {
            System.err.println("Error: Cannot create diagnostic directory: " + dir);
            return false;
        }
    }
}
