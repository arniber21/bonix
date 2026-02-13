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
        // Ensure diagnostic directory exists
        if (!ensureDirectoryExists(options.getDiagnosticDir())) {
            return 1;
        }

        // Process each source file
        boolean success = true;
        // TODO: decide what to do with error codes & document this
        // TODO: print error statements when some files output correctly and others dont
        // right now we only turn success to false if there is an actual error with the program -- if the program they gave is wrong/doesn't compile, we dont set error code to 0, just put that output in the files themselves
        for (Path sourceFile : options.getSourceFiles()) {
            if (options.isVerbose()) {
                System.out.println("Processing: " + sourceFile);
            }

            // lex (if we are processing a file we always need to lex)
            Maybe<List<Symbol>> maybeTokenList = lexSource(sourceFile);
            if (!maybeTokenList.isPresent()) {
                success = false; // TODO print error statement in this case
                continue; // go to next file
            }
            // safe since we just checked isPresent
            List<Symbol> tokenList = maybeTokenList.orElse(null);

            boolean fileSuccess = true;

            if (options.writeLexedFile()) {
                fileSuccess = writeLexedFile(sourceFile, tokenList, options);
            }

            // parse if needed
            if (options.writeParsedFile()) { // expand this conditional with logical or of further options once we have the option to compile etc.
                Maybe<Symbol> maybeAst = parseTokens(tokenList, options);
                if (!maybeAst.isPresent()) {
                    success = false; // TODO print error statement in this case
                    continue; // go to next file
                }
                Symbol ast = maybeAst.orElse(null);

                // output parsed file
                fileSuccess = writeParsedFile(sourceFile, ast, options);
            }

            // super tuff bitwise and
            success &= fileSuccess;
        }

        return success ? 0 : 1;
    }

    /**
     * Executes lexical analysis on a source file. Does NOT write output to a
     * file.
     *
     * @param sourceFile The file containing the eta code to be lexed.
     * @return Maybe.some(list) containing lexed tokens from
     * {@code sourceFile) or Maybe.none() if there is an IO error reading the
     * file
     */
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

    /**
     * Puts the output from a completed lexer run on an Eta program into the
     * .lexed path associated with the Eta program's source file
     *
     * @param sourceFile Eta program that was lexed
     * @param tokenList  List of lexed tokens from {@code sourceFile}
     * @param options    CLI Options associated with write
     * @return Whether the .lexed file output was written successfully
     */
    private boolean writeLexedFile(Path sourceFile, List<Symbol> tokenList,
        CliOptions options) {
        Path outputFile = createOutputPath(sourceFile,
            options.getDiagnosticDir(), "lexed");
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

    /**
     * @param tokens  Lexed tokens representing an Eta program
     * @param options CLI options associated with write
     * @return The root of the AST given by executing the parser on the given
     * tokens.
     */
    private Maybe<Symbol> parseTokens(List<Symbol> tokens, CliOptions options) {
        // we don't currently use options here, but we would if we want to print some output only on verbose mode.

        BufferedScanner scanner = new BufferedScanner(tokens);
        Parser parser = new Parser(scanner);
        try {
            return Maybe.some(parser.parse());
        } catch (Exception e) {
            System.err.println("Syntax Error: " + e.getMessage());
            return Maybe.none();
        }
    }

    /**
     * Puts the output from a completed parser run on an Eta program into the
     * .parsed path associated with the Eta program's source file
     *
     * @param sourceFile Eta program that was parsed
     * @param ast        AST representing parsed Eta program from
     *                   {@code sourceFile}
     * @param options    CLI Options associated with write
     * @return Whether the .parsed file output was written successfully
     */
    private boolean writeParsedFile(Path sourceFile, Symbol ast,
        CliOptions options) {
        Path outputFile = createOutputPath(sourceFile,
            options.getDiagnosticDir(), "parsed");
        try (BufferedWriter writer = new BufferedWriter(
            new FileWriter(outputFile.toFile()))) {
            // writer.write(ast.value.toString());
            PrintWriter printWriter = new PrintWriter(writer);
            CodeWriterSExpPrinter sExpPrinter = new CodeWriterSExpPrinter(printWriter);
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

    /**
     * Generates a valid file path as a modification of sourceFile's path with a
     * specified extension
     *
     * @param sourceFile    the source file for the Eta program which was used
     * @param diagnosticDir the diagnosticDir of the CliOptions object for this
     *                      file output
     * @param fileExtension the file extension to use, excluding the dot.
     * @return Output path to write file output to
     */
    private Path createOutputPath(Path sourceFile, Path diagnosticDir,
        String fileExtension) {
        String fileName = sourceFile.getFileName().toString();
        String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
        return diagnosticDir.resolve(baseName + "." + fileExtension);
    }

    // TODO delete once the refactor works
//    /// Executes lexical analysis on a source file and writes tokens to .lexed
//    /// file.
//    ///
//    /// @return if the run was successful
//    private Maybe<List<Symbol>> runLexPhase(Path sourceFile,
//        CliOptions options) {
//
//        List<Symbol> tokenList = new ArrayList<>();
//        try {
//            Path outputFile = createLexedOutputPath(sourceFile,
//                options.getDiagnosticDir());
//
//            try (FileReader reader = new FileReader(
//                sourceFile.toFile()); BufferedWriter writer = new BufferedWriter(
//                new FileWriter(outputFile.toFile()))) {
//
//                Lexer lexer = new Lexer(reader);
//                var token = lexer.nextToken();
//
//                while (token != null) {
//                    writer.write(token.value.toString());
//                    writer.newLine();
//
//                    // Stop if we hit an error
//
//                    token = lexer.nextToken();
//                }
//
//                if (options.isVerbose()) {
//                    System.out.println(
//                        "Lexed output written to: " + outputFile);
//                }
//                return Maybe.some(tokenList);
//            }
//
//        } catch (FileNotFoundException e) {
//            System.err.println("Error: Source file not found: " + sourceFile);
//            return Maybe.none();
//        } catch (IOException e) {
//            System.err.println(
//                "Error: I/O error processing " + sourceFile + ": "
//                    + e.getMessage());
//            return Maybe.none();
//        }
//    }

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
