package ag2583.sz684.clm357.amh445.bonix.cli;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Program;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
import ag2583.sz684.clm357.amh445.bonix.exceptions.EtaFrontendException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.LexingException;
import ag2583.sz684.clm357.amh445.bonix.lexer.BufferedScanner;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileController;
import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.CodeWriterSExpPrinter;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java_cup.runtime.Symbol;

/// Business Logic for handling CLI
public class CliController {

    private final TypeChecker typeChecker;
    private final FileController fileController;

    public CliController(TypeChecker typeChecker, FileController fileController) {
        this.typeChecker = typeChecker;
        this.fileController = fileController;
    }

    /// Main entrypoint
    ///
    /// @return exit code
    public int run(CliOptions options) {
        boolean success = true;
        for (Path sourceFile : options.getSourceFiles()) {
            if (options.isVerbose()) {
                System.out.println("Processing: " + sourceFile);
            }

            Path realSourceFile = fileController.resolveSourceFile(sourceFile);
            String fileName = sourceFile.getFileName().toString();

            Maybe<List<Symbol>> maybeTokenList = lexSource(realSourceFile);
            if (!maybeTokenList.isPresent()) {
                success = false;
                continue;
            }
            List<Symbol> tokenList = maybeTokenList.orElse(null);

            boolean fileSuccess = true;
            if (!requestsDiagnosticOutput(options)) {
                fileSuccess = checkFrontendOnly(tokenList, fileName);
                success &= fileSuccess;
                continue;
            }

            if (options.writeLexedFile()) {
                fileSuccess = writeLexedFile(sourceFile, tokenList, options);
            }

            if (options.writeParsedFile()) {
                try {
                    Symbol ast = parseTokens(tokenList);
                    fileSuccess = writeParsedFile(sourceFile, ast, options);
                } catch (EtaFrontendException e) {
                    System.out.println(e.toConsoleMessage(fileName));
                    fileSuccess = writeErrorFile(sourceFile, e.toFileMessage(),
                        "parsed");
                } catch (Exception e) {
                    System.err.println("Fatal error: " + e.getMessage());
                    fileSuccess = false;
                }
            }

            if (options.writeTypeCheckFile()) {
                try {
                    fileSuccess = writeTypeCheckFile(sourceFile, tokenList, options);
                } catch (EtaFrontendException e) {
                    System.out.println(e.toConsoleMessage(fileName));
                    fileSuccess = writeErrorFile(sourceFile, e.toFileMessage(),
                        "typed");
                }
                catch (Exception e) {
                    System.err.println("Fatal error: " + e.getMessage());
                    fileSuccess = false;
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

        if (!fileController.exists(sourceFile)) {
            System.err.println("Error: Source file not found: " + sourceFile);
            return Maybe.none();
        }

        Maybe<String> sourceContents = fileController.readString(sourceFile);
        if (!sourceContents.isPresent()) {
            System.err.println("Error: I/O error processing " + sourceFile);
            return Maybe.none();
        }

        try (StringReader reader = new StringReader(sourceContents.orElse(""))) {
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
        } catch (Exception e) {
            System.err.println("Error: I/O error processing " + sourceFile + ": " + e.getMessage());
            return Maybe.none();
        }
    }

    /// Writes lexed tokens to the `.lexed` diagnostic file.
    ///
    /// @return whether the file was written successfully
    private boolean writeLexedFile(Path sourceFile, List<Symbol> tokenList,
        CliOptions options) {

        Path outputFile = fileController.createOutputPath(sourceFile, "lexed");
        List<String> lines = tokenList.stream().map(token -> token.value.toString()).toList();
        if (!fileController.writeLines(outputFile, lines)) {
            System.err.println("Error writing .lexed file: " + outputFile);
            return false;
        }
        if (options.isVerbose()) {
            System.out.println("Lexed output written to: " + outputFile);
        }
        return true;
    }

    /// Parses tokens into an AST.
    ///
    /// @throws EtaFrontendException on lexical or syntax error
    private Symbol parseTokens(List<Symbol> tokens) throws Exception {
        BufferedScanner scanner = new BufferedScanner(tokens);
        Parser parser = new Parser(scanner);
        return parser.parse();
    }

    /// Writes the parsed AST as an S-expression to the `.parsed` diagnostic file.
    ///
    /// @return whether the file was written successfully
    private boolean writeParsedFile(Path sourceFile, Symbol ast,
        CliOptions options) {
        Path outputFile = fileController.createOutputPath(sourceFile, "parsed");
        String serialized;
        try {
            StringWriter stringWriter = new StringWriter();
            PrintWriter printWriter = new PrintWriter(stringWriter);
            CodeWriterSExpPrinter sExpPrinter = new CodeWriterSExpPrinter(
                printWriter);
            ASTNode.printSExp(sExpPrinter, (ASTNode) ast.value);
            sExpPrinter.close();
            serialized = stringWriter.toString();
        } catch (Exception e) {
            System.err.println("Error serializing parsed output: " + e.getMessage());
            return false;
        }
        if (!fileController.writeString(outputFile, serialized + System.lineSeparator())) {
            System.err.println("Error writing .parsed file: " + outputFile);
            return false;
        }
        if (options.isVerbose()) {
            System.out.println("Parsed output written to: " + outputFile);
        }
        return true;
    }

    /// Writes an error message to a diagnostic file.
    ///
    /// @return whether the file was written successfully
    private boolean writeErrorFile(Path sourceFile, String errorMessage,
        String fileExtension) {
        Path outputFile = fileController.createOutputPath(sourceFile, fileExtension);
        if (!fileController.writeString(outputFile, errorMessage + System.lineSeparator())) {
            System.err.println("Error writing ." + fileExtension + " file: " + outputFile);
            return false;
        }
        return true;
    }

    private boolean writeTypeCheckFile(Path sourceFile, List<Symbol> tokenList,
        CliOptions options) throws Exception {
        Path outputFile = fileController.createOutputPath(sourceFile, "typed");
        var ast = (Program) parseTokens(tokenList).value;
        EtaFrontendException caught = null;
        String outputContents;
        try {
            TypedASTNode.TypedProgram _ = typeChecker.check(ast);
            outputContents = "Valid Eta Program";
        } catch (EtaFrontendException e) {
            outputContents = e.toFileMessage();
            caught = e;
        }
        if (!fileController.writeString(outputFile, outputContents + System.lineSeparator())) {
            System.err.println("Error writing .typed file: " + outputFile);
            return false;
        }
        if (caught != null) {
            throw caught; // re-throw so caller prints console message
        }
        return true;
    }

    private boolean requestsDiagnosticOutput(CliOptions options) {
        return options.writeLexedFile() || options.writeParsedFile() || options.writeTypeCheckFile();
    }

    /// Validate lexing/parsing/type-checking with no diagnostic file output.
    private boolean checkFrontendOnly(List<Symbol> tokenList, String fileName) {
        try {
            for (Symbol token : tokenList) {
                if (token.value instanceof Lexer.Token.LexError err) {
                    throw new LexingException(err.message(), err.line(), err.column());
                }
            }
            Program ast = (Program) parseTokens(tokenList).value;
            TypedASTNode.TypedProgram _ = typeChecker.check(ast);
            return true;
        } catch (EtaFrontendException e) {
            System.out.println(e.toConsoleMessage(fileName));
            return false;
        } catch (Exception e) {
            System.err.println("Fatal error: " + e.getMessage());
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

}
