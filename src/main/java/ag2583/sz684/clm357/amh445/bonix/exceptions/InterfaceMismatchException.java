package ag2583.sz684.clm357.amh445.bonix.exceptions;

public final class InterfaceMismatchException extends EtaBackendException {

    public InterfaceMismatchException(String moduleName, String detail) {
        super("Interface mismatch in module '" + moduleName + "': " + detail);
    }
}
