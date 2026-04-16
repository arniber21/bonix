package ag2583.sz684.clm357.amh445.bonix.exceptions;

/// Backend error during code generation (tiling, register allocation, or assembly emission).
public class CodegenException extends EtaBackendException {

    public CodegenException(String message) {
        super(message);
    }

    public CodegenException(String message, Throwable cause) {
        super(message, cause);
    }
}
