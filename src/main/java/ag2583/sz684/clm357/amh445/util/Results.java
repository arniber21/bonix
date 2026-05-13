package ag2583.sz684.clm357.amh445.util;

import ag2583.sz684.clm357.amh445.bonix.exceptions.SemanticErrorList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.graalvm.collections.Pair;

/// Applicative-flavored helpers for [Result] specialized to the type checker's
/// error type [SemanticErrorList]. Unlike [Result#thenResult] (monadic bind,
/// short-circuiting), these combinators **accumulate** errors from sibling
/// computations so that one bad expression does not hide unrelated bad
/// expressions in the same scope.
///
/// Use these at peer boundaries (operands of `+`, elements of `{...}`, function
/// arguments, statements in a block, top-level definitions). Use
/// [Result#thenResult] where downstream checks depend on upstream success
/// (e.g. field access must know the record type before looking up the field).
public final class Results {

    private Results() {
    }

    /// Combine two `Result`s, accumulating errors from both sides if both are
    /// `Err`. Equivalent in spirit to `liftA2 Pair.create`.
    public static <A, B> Result<Pair<A, B>, SemanticErrorList> combine(
        Result<A, SemanticErrorList> a, Result<B, SemanticErrorList> b) {
        if (a instanceof Result.Ok<A, SemanticErrorList>(A av)) {
            if (b instanceof Result.Ok<B, SemanticErrorList>(B bv)) {
                return Result.ok(Pair.create(av, bv));
            }
            return Result.err(((Result.Err<B, SemanticErrorList>) b).error());
        }
        SemanticErrorList ea = ((Result.Err<A, SemanticErrorList>) a).error();
        if (b instanceof Result.Err<B, SemanticErrorList>(SemanticErrorList eb)) {
            return Result.err(ea.combine(eb));
        }
        return Result.err(ea);
    }

    /// Sequence a list of `Result`s, accumulating errors. If any are `Err`,
    /// returns an `Err` whose payload is the concatenation of every error.
    public static <T> Result<List<T>, SemanticErrorList> sequence(
        List<Result<T, SemanticErrorList>> rs) {
        List<T> values = new ArrayList<>(rs.size());
        SemanticErrorList errors = null;
        for (Result<T, SemanticErrorList> r : rs) {
            if (r instanceof Result.Ok<T, SemanticErrorList>(T v)) {
                if (errors == null) {
                    values.add(v);
                }
            } else {
                SemanticErrorList e =
                    ((Result.Err<T, SemanticErrorList>) r).error();
                errors = (errors == null) ? e : errors.combine(e);
            }
        }
        return errors == null ? Result.ok(values) : Result.err(errors);
    }

    /// Map then sequence. Useful for `traverse(items, this::check)`.
    public static <T, U> Result<List<U>, SemanticErrorList> traverse(
        List<T> ts, Function<? super T, Result<U, SemanticErrorList>> f) {
        List<Result<U, SemanticErrorList>> rs = new ArrayList<>(ts.size());
        for (T t : ts) {
            rs.add(f.apply(t));
        }
        return sequence(rs);
    }
}
