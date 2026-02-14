package ag2583.sz684.clm357.amh445.bonix.cli;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.lexer.BufferedScanner;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.CodeWriterSExpPrinter;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.BufferedWriter;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java_cup.runtime.Symbol;

/// Business Logic for handling CLI
public class CliController {

    /// Main entrypoint
    ///
    /// @return exit code
    public int run(CliOptions options) {
//        // Ensure diagnostic directory exists TODO remove because we do this later in pipeline
//        if (!ensureDirectoryExists(options.getDiagnosticDir())) {
//            return 1;
//        }

        // TODO: decide on error code semantics & print errors when some files succeed and others fail
        boolean success = true;
        for (Path sourceFile : options.getSourceFiles()) {
            if (options.isVerbose()) {
                System.out.println("Processing: " + sourceFile);
            }

            // handle -sourcepath
            Path sourceRoot = Path.of(".");
            if (options.getSourcePath() != null) {
                sourceRoot = options.getSourcePath();
            }
            Path realSourceFile = sourceRoot.resolve(sourceFile);

            Maybe<List<Symbol>> maybeTokenList = lexSource(realSourceFile);
            if (!maybeTokenList.isPresent()) {
                success = false;
                continue;
            }
            List<Symbol> tokenList = maybeTokenList.orElse(null);

            boolean fileSuccess = true;

            if (options.writeLexedFile()) {
                fileSuccess = writeLexedFile(sourceFile, tokenList, options);
            }

            if (options.writeParsedFile()) {
                try {
                    Symbol ast = parseTokens(tokenList, options);
                    fileSuccess = writeParsedFile(sourceFile, ast, options);
                } catch (Exception e) {
                    System.err.println(e.getMessage());
                    fileSuccess = writeErrorFile(sourceFile, e.getMessage(),
                        options, "parsed");
                }
            }

            success &= fileSuccess;
        }

        return success ? 0 : 1;
    }

    /// Lexes `sourceFile` without writing output.
    ///
    /// @return the token list, or `Maybe.none()` on I/O error
    private Maybe<List<Symbol>> lexSource(Path sourceFile) {
        List<Symbol> tokenList = new ArrayList<>();

        try (FileReader reader = new FileReader(sourceFile.toFile())) {
            Lexer lexer = new Lexer(reader);
            var token = lexer.next_token();

            while (token != null) {
                tokenList.add(token);

                if (token.value instanceof Lexer.Token.LexError) {
                    break;
                }

                token = lexer.next_token();
            }
            return Maybe.some(tokenList);
        } catch (FileNotFoundException e) {
            System.err.println("Error: Source file not found: " + sourceFile);
            return Maybe.none();
        } catch (IOException e) {
            System.err.println(
                "Error: I/O error processing " + sourceFile + ": "
                    + e.getMessage());
            return Maybe.none();
        }
    }

    /// Writes lexed tokens to the `.lexed` diagnostic file.
    ///
    /// @return whether the file was written successfully
    private boolean writeLexedFile(Path sourceFile, List<Symbol> tokenList,
        CliOptions options) {

        Path outputFile = createOutputPath(sourceFile,
            options, "lexed");
        try (BufferedWriter writer = new BufferedWriter(
            new FileWriter(outputFile.toFile()))) {
            for (Symbol token : tokenList) {
                writer.write(token.value.toString());
                writer.newLine();
            }
            if (options.isVerbose()) {
                System.out.println("Lexed output written to: " + outputFile);
            }
            return true;
        } catch (IOException e) {
            System.err.println("Error writing .lexed file: " + e.getMessage());
            return false;
        }
    }

    /// Parses tokens into an AST.
    ///
    /// @throws Exception on syntax error
    private Symbol parseTokens(List<Symbol> tokens, CliOptions options)
        throws Exception {
        BufferedScanner scanner = new BufferedScanner(tokens);
        Parser parser = new Parser(scanner);
        return parser.parse();
    }

    /// Writes the parsed AST as an S-expression to the `.parsed` diagnostic
    /// file.
    ///
    /// @return whether the file was written successfully
    private boolean writeParsedFile(Path sourceFile, Symbol ast,
        CliOptions options) {
        Path outputFile = createOutputPath(sourceFile,
            options, "parsed");
        try (BufferedWriter writer = new BufferedWriter(
            new FileWriter(outputFile.toFile()))) {
            PrintWriter printWriter = new PrintWriter(writer);
            CodeWriterSExpPrinter sExpPrinter = new CodeWriterSExpPrinter(
                printWriter);
            ASTNode.printSExp(sExpPrinter, (ASTNode) ast.value);
            sExpPrinter.close();
            if (options.isVerbose()) {
                System.out.println("Parsed output written to: " + outputFile);
            }
            return true;
        } catch (IOException e) {
            System.err.println("Error writing .parsed file: " + e.getMessage());
            return false;
        }
    }

    /// Writes an error message to the `.{fileExtension}` diagnostic file.
    ///
    /// @return whether the file was written successfully
    private boolean writeErrorFile(Path sourceFile, String errorMessage,
        CliOptions options, String fileExtension) {
        Path outputFile = createOutputPath(sourceFile,
            options, fileExtension);
        try (BufferedWriter writer = new BufferedWriter(
            new FileWriter(outputFile.toFile()))) {
            writer.write(errorMessage);
            writer.newLine();
            return true;
        } catch (IOException e) {
            System.err.println(
                "Error writing ." + fileExtension + " file: "
                    + e.getMessage());
            return false;
        }
    }

    /// Builds the output path: `diagnosticDir/{baseName}.{fileExtension}`.
    private Path createOutputPath(Path relativeSourcePath, CliOptions options,
        String fileExtension) {
        String fileName = relativeSourcePath.getFileName().toString();
        String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
        String newFileName = baseName + "." + fileExtension;

        // When -D is specified: only use the base filename
        if (options.getDiagnosticDir() != null) {
            Path diagnosticDir = options.getDiagnosticDir();
            Path outputFile = diagnosticDir.resolve(newFileName);

            // Ensure diagnostic directory exists
            try {
                Files.createDirectories(diagnosticDir);
            } catch (IOException e) {
                System.err.println(
                    "Error creating diagnostic directory: " + e.getMessage());
            }

            return outputFile;
        }

        // When -D is NOT specified: preserve the directory structure from command line
        Path parent = relativeSourcePath.getParent();
        Path outputPath;
        if (parent != null) {
            outputPath = parent.resolve(newFileName);
            // Ensure parent directories exist
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                System.err.println(
                    "Error creating output directory: " + e.getMessage());
            }
        } else {
            outputPath = Path.of(newFileName);
        }

        return outputPath;
    }

    /// Bo Nix
    private boolean runFullCompilation(Path sourceFile, CliOptions options) {
        if (options.isVerbose()) {
            System.out.println(
                "Bo Nix will reunite with his father Adam Hoskin when he finds the promsied land.");
        }
        return true;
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
            System.err.println(
                "Error: Cannot create diagnostic directory: " + dir);
            return false;
        }
    }
}
