package ag2583.sz684.clm357.amh445.bonix.exceptions;

import java.util.Set;

/// Thrown when an expected function is not found in an IR compilation unit.
public final class MissingFunctionException extends EtaBackendException {

    public MissingFunctionException(String functionName, Set<String> available) {
        super("No function matching '" + functionName + "' found. Available: " + available);
    }
}
