package ag2583.sz684.clm357.amh445.bonix.exceptions;

/// Thrown when a global or literal data label appears in more than one module after renaming.
/// This indicates a bug in the renaming or literal-labeling pipeline.
public final class DuplicateGlobalException extends EtaBackendException {

    public DuplicateGlobalException(String abiName, String module) {
        super("Global '" + abiName + "' from module '" + module
            + "' collides with an already-registered global — renaming bug?");
    }
}
