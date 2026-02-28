package ag2583.sz684.clm357.amh445.bonix.exceptions;

public final class SemanticException extends EtaFrontendException {

    public SemanticException(String description, int line, int col) {
        super(description, line, col);
    }

    @Override
    protected String kind() {
        return "Semantic";
    }
}
