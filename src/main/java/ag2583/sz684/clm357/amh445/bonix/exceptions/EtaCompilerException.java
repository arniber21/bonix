package ag2583.sz684.clm357.amh445.bonix.exceptions;

/// Common base for all compiler errors (frontend and backend).
/// Provides uniform formatting for console and diagnostic file output.
public abstract class EtaCompilerException extends RuntimeException {

    protected EtaCompilerException(String message) {
        super(message);
    }

    protected EtaCompilerException(String message, Throwable cause) {
        super(message, cause);
    }

    /// Format for console output (System.out), including the source file name.
    public abstract String toConsoleMessage(String fileName);

    /// Format for diagnostic file output.
    public abstract String toFileMessage();
}
