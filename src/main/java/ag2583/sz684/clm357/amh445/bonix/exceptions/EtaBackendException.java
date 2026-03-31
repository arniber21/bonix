package ag2583.sz684.clm357.amh445.bonix.exceptions;

/// Base class for backend compiler errors (codegen, register allocation, assembly emission).
public abstract class EtaBackendException extends EtaCompilerException {

    protected EtaBackendException(String message) {
        super(message);
    }

    protected EtaBackendException(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public String toConsoleMessage(String fileName) {
        return "Backend error in " + fileName + ": " + getMessage();
    }

    @Override
    public String toFileMessage() {
        return "error:" + getMessage();
    }
}
