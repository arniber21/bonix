package ag2583.sz684.clm357.amh445.bonix.exceptions;

/// Thrown when two distinct source modules define a function with the same ABI name.
public final class DuplicateFunctionException extends EtaBackendException {

    public DuplicateFunctionException(String abiName, String moduleA, String moduleB) {
        super("Function '" + abiName + "' is defined in both module '" + moduleA
            + "' and module '" + moduleB + "'");
    }
}
