package ag2583.sz684.clm357.amh445.bonix.exceptions;

/// Base class for all frontend compiler errors (lexical, syntax, semantic).
///
/// Provides two standard error formats per the PA3 spec:
/// - Console: `<kind> error beginning at <filename>:<line>:<column>: <description>`
/// - File:    `<line>:<column> error:<description>`
public sealed abstract class EtaFrontendException extends EtaCompilerException
    permits LexingException, ParsingException, SemanticException {

    private final int line;
    private final int col;

    protected EtaFrontendException(String description, int line, int col) {
        super(description);
        this.line = line;
        this.col = col;
    }

    /// The kind label used in console output (e.g. "Lexical", "Syntax", "Semantic").
    protected abstract String kind();

    public int getLine() {
        return line;
    }

    public int getCol() {
        return col;
    }

    /// Format for console output (System.out):
    /// `<kind> error beginning at <filename>:<line>:<column>: <description>`
    public String toConsoleMessage(String fileName) {
        return kind() + " error beginning at "
            + fileName + ":" + line + ":" + col + ": " + getMessage();
    }

    /// Format for diagnostic file output:
    /// `<line>:<column> error:<description>`
    public String toFileMessage() {
        return line + ":" + col + " error:" + getMessage();
    }
}
