package ag2583.sz684.clm357.amh445.bonix.types;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.List;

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

    TypingContext copy();
}
