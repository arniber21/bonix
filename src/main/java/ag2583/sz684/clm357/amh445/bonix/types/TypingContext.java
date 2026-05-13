package ag2583.sz684.clm357.amh445.bonix.types;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.List;
import java.util.Map;
import org.graalvm.collections.Pair;

/// A typing context Γ: a scoped mapping from identifiers to type bindings σ.
///
/// σ ::= var τ | fn (τ1,...,τn) -> (τ'1,...,τ'm) | ret T
public interface TypingContext {

    /// Create a new empty Γ with a single base scope.
    static TypingContext create() {
        return new MapStackTypingContext();
    }

    /// lub(R1, R2): void iff both are void, otherwise unit.
    static Type lub(Type r1, Type r2) {
        if (r1 instanceof Type.VoidType && r2 instanceof Type.VoidType) {
            return Type.VOID;
        }
        return Type.UNIT;
    }

    /// Γ(name): look up σ from innermost scope outward.
    Maybe<Type> lookup(String name);

    /// Look up multiple names at once; shorthand for mapping [lookup].
    List<Maybe<Type>> lookupAll(String... names);

    /// name ∈ dom(Γ)?
    boolean isDefined(String name);

    /// name ∈ dom(current scope of Γ)?
    boolean isDefinedInCurrentScope(String name);

    /// Γ[name->σ]. Does not overwrite an existing binding in the current scope.
    void bind(String name, Type type);

    /// Push a new scope. New bindings shadow enclosing ones.
    TypingContext enterScope();

    /// Pop the innermost scope. The base scope is never popped.
    TypingContext leaveScope();

    // Rho record environment (κ ::= record C { (f₁, τ₁), …, (fₙ, τₙ) }).
    // Record names live in their own globally-scoped namespace, distinct from σ.

    /// Define a record schema for `name`. Re-defining is a no-op (callers must guard
    /// duplicates); use [#isRecordDefined] to detect them. Empty `fields` is allowed
    /// during the name-registration sub-pass that enables recursive record types.
    void defineRecord(String name, List<Pair<String, Type>> fields);

    /// Is `name` a known record type name?
    boolean isRecordDefined(String name);

    /// The schema of record `name`, if defined.
    Maybe<List<Pair<String, Type>>> recordFields(String name);

    /// All record schemas known to this context (populated from definitions and imported interfaces).
    Map<String, List<Pair<String, Type>>> getAllRecords();
}
