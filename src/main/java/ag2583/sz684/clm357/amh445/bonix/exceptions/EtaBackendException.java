package ag2583.sz684.clm357.amh445.bonix.exceptions;

/// Base class for backend compiler errors (IR generation, lowering, simulation).
public abstract class EtaBackendException extends RuntimeException {

    protected EtaBackendException(String message) {
        super(message);
    }

    protected EtaBackendException(String message, Throwable cause) {
        super(message, cause);
    }
}
