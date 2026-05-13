package ag2583.sz684.clm357.amh445.bonix.exceptions;

import java.util.List;

/// An accumulator of one or more [SemanticException]s, used as the error type of
/// the type checker's internal `Result`s. Not part of the sealed
/// [EtaFrontendException] hierarchy: callers always unwrap to a single
/// `SemanticException` (the first one) at the public API boundary so that the
/// existing test surface — which expects a single `SemanticException` — is
/// preserved. Internal code path can still walk the full list when desired.
public final class SemanticErrorList extends Exception {

    private final List<SemanticException> errors;

    public SemanticErrorList(List<SemanticException> errors) {
        super(errors.isEmpty() ? "" : errors.get(0).getMessage());
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("SemanticErrorList must be non-empty");
        }
        this.errors = List.copyOf(errors);
    }

    public static SemanticErrorList single(SemanticException e) {
        return new SemanticErrorList(List.of(e));
    }

    public List<SemanticException> errors() {
        return errors;
    }

    /// The first error — what gets surfaced through `check()`'s public throw.
    public SemanticException first() {
        return errors.get(0);
    }

    /// Concatenate two error lists.
    public SemanticErrorList combine(SemanticErrorList other) {
        java.util.ArrayList<SemanticException> merged =
            new java.util.ArrayList<>(this.errors.size() + other.errors.size());
        merged.addAll(this.errors);
        merged.addAll(other.errors);
        return new SemanticErrorList(merged);
    }
}
