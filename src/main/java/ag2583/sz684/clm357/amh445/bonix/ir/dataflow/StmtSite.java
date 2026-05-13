package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import java.util.Objects;

/// A statement position identified by its block label and zero-based index inside that block.
public record StmtSite(String blockLabel, int stmtIndex) {
    public StmtSite {
        blockLabel = Objects.requireNonNull(blockLabel);
        if (stmtIndex < 0) {
            throw new IllegalArgumentException("stmtIndex must be non-negative");
        }
    }
}
