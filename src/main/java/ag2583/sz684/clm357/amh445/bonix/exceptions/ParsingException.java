package ag2583.sz684.clm357.amh445.bonix.exceptions;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;

public final class ParsingException extends EtaFrontendException {

    public ParsingException(String message) {
        super(message, 0, 0);
    }

    public ParsingException(ASTNode node, String description) {
        super(description, node.line(), node.column());
    }

    public ParsingException(String description, int line, int col) {
        super(description, line, col);
    }

    @Override
    protected String kind() {
        return "Syntax";
    }
}
