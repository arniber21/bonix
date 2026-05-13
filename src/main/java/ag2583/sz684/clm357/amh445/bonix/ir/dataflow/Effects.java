package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.Set;

/// Per-statement summary facts shared by multiple analyses.
public record Effects(
    Set<String> defs,
    Set<String> uses,
    Set<ExpressionKey> generatedExpressions,
    Maybe<CopyFact> generatedCopy,
    boolean writesMutableMemory,
    boolean unknownCall
) {
    public Effects {
        defs = Set.copyOf(defs);
        uses = Set.copyOf(uses);
        generatedExpressions = Set.copyOf(generatedExpressions);
    }
}
