package ag2583.sz684.clm357.amh445.util;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.ThrowingSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/// A type-safe monadic result type representing either a success value of type `T` or an error
/// of type `E`. This is a specialization of [Either] for error handling, where `Err` constrains
/// `E` to [Exception].
///
/// Like [Either], `Result` is **success-biased**: monadic operations ([then], [thenResult])
/// operate on the `Ok` value, short-circuiting on `Err`. This mirrors Rust's `Result<T, E>` and
/// how [Maybe.then] operates on `Some`.
///
/// ### Monadic laws
/// `Result` satisfies the standard monad laws with [ok] as unit and [thenResult] as bind:
/// - **Left identity**: `ok(a).thenResult(f)` = `f(a)`
/// - **Right identity**: `m.thenResult(Result::ok)` = `m`
/// - **Associativity**: `m.thenResult(f).thenResult(g)` = `m.thenResult(x -> f(x).thenResult(g))`
///
/// ### Relationship to Either
/// `Result<T, E>` is isomorphic to `Either<E, T>`. Use [toEither] and [fromEither] to convert
/// between the two. Prefer `Result` when modeling computations that can fail; prefer `Either`
/// when modeling a general disjoint union with no error semantics.
///
/// @param <T> the type of the success value
/// @param <E> the type of the error (must extend [Exception])
public sealed interface Result<T, E extends Exception> permits Result.Ok, Result.Err {

    /// Creates a successful result containing `value`.
    static <T, E extends Exception> Result<T, E> ok(T value) {
        return new Ok<>(value);
    }

    /// Creates an error result containing `error`.
    static <T, E extends Exception> Result<T, E> err(E error) {
        return new Err<>(error);
    }

    /// Runs `supplier` and wraps the return value in [Ok]. If the supplier throws an exception
    /// of type `exnClass`, wraps it in [Err]. Any other thrown exception propagates unchanged.
    /// This mirrors [Maybe#fromCatching].
    ///
    /// Example:
    /// ```
    /// Result<Integer, NumberFormatException> r =
    ///     Result.fromCatching(() -> Integer.parseInt(s), NumberFormatException.class);
    /// ```
    @SuppressWarnings("unchecked")
    static <T, E extends Exception> Result<T, E> fromCatching(
        ThrowingSupplier<T, E> supplier, Class<? super E> exnClass) {
        try {
            return ok(supplier.get());
        } catch (Throwable e) {
            if (exnClass.isInstance(e)) {
                return err((E) e);
            } else {
                UnsafeUtils.unsafeThrowUnchecked(e);
                throw new IllegalStateException(
                    "Impossible to reach this point; unsafeThrowUnchecked always throws");
            }
        }
    }

    /// Creates a `Result` from a [Maybe]: `Some(v)` becomes `Ok(v)`, `None` becomes
    /// `Err(errorSupplier.get())`.
    static <T, E extends Exception> Result<T, E> fromMaybe(Maybe<? extends T> maybe,
        Supplier<? extends E> errorSupplier) {
        return maybe.<Result<T, E>>then(Result::ok)
            .orElseGet(() -> err(errorSupplier.get()));
    }

    /// Creates a `Result` from an [Either]: `Right(v)` becomes `Ok(v)`, `Left(e)` becomes
    /// `Err(e)`.
    static <T, E extends Exception> Result<T, E> fromEither(Either<E, T> either) {
        return either.match(Result::err, Result::ok);
    }

    /// Covariant cast: convert a `Result<T1, E1>` to `Result<T, E>` when `T1 extends T` and
    /// `E1 extends E`. Safe because `Result` is immutable.
    @SuppressWarnings("unchecked")
    static <T, E extends Exception, T1 extends T, E1 extends E> Result<T, E> cast(
        Result<T1, E1> in) {
        return (Result<T, E>) in;
    }

    /// Returns `true` if this is an `Ok`.
    boolean isOk();

    /// Returns `true` if this is an `Err`.
    default boolean isErr() {
        return !isOk();
    }

    /// If this is `Ok(t)`, returns `f(t)` (which must itself be a `Result`).
    /// If this is an `Err`, returns this `Err` unchanged.
    /// This is the monadic bind (flatMap).
    ///
    /// @param f   the function to apply to the success value
    /// @param <U> the new success type
    /// @return the `Result` produced by `f`, or this `Err`
    <U> Result<U, E> thenResult(Function<? super T, ? extends Result<? extends U, E>> f);

    /// If this is `Ok(t)`, returns `Ok(f(t))`. Otherwise, returns this `Err` unchanged.
    /// This is `fmap` / `map` on the success side.
    ///
    /// @param f   the function to apply to the success value
    /// @param <U> the new success type
    /// @return a new `Result` with the mapped success value
    <U> Result<U, E> then(Function<? super T, ? extends U> f);

    /// If this is `Err(e)`, returns `Err(f(e))`. Otherwise, returns this `Ok` unchanged.
    /// This is `fmap` / `map` on the error side.
    ///
    /// @param f    the function to apply to the error
    /// @param <E2> the new error type
    /// @return a new `Result` with the mapped error
    <E2 extends Exception> Result<T, E2> mapErr(Function<? super E, ? extends E2> f);

    /// If this is `Err(e)`, returns `f(e)` (which must itself be a `Result`).
    /// If this is `Ok`, returns this `Ok` unchanged.
    /// This is the monadic bind on the error side, useful for error recovery.
    ///
    /// @param f    the recovery function to apply to the error
    /// @param <E2> the new error type
    /// @return the `Result` produced by `f`, or this `Ok`
    <E2 extends Exception> Result<T, E2> orElseResult(
        Function<? super E, ? extends Result<? extends T, ? extends E2>> f);

    /// Applies `errFn` or `okFn` depending on the case, collapsing both sides into a single
    /// value of type `U`. This is the catamorphism / fold / eliminator.
    ///
    /// @param errFn function to apply if `Err`
    /// @param okFn  function to apply if `Ok`
    /// @param <U>   the result type
    /// @return the result of applying the appropriate function
    <U> U match(Function<? super E, ? extends U> errFn,
        Function<? super T, ? extends U> okFn);

    /// Performs a side effect on whichever value is contained.
    ///
    /// @param errCons consumer for the error
    /// @param okCons  consumer for the success value
    void matchDo(Consumer<? super E> errCons, Consumer<? super T> okCons);

    /// Returns the success value, or `other` if this is an `Err`.
    T orElse(T other);

    /// Returns the success value, or `other.get()` if this is an `Err`.
    T orElseGet(Supplier<? extends T> other);

    /// Returns the success value, or throws the contained error if this is an `Err`.
    T orElseThrow() throws E;

    /// Returns the success value, or throws an exception produced by `f` from the contained
    /// error.
    <E2 extends Exception> T orElseThrow(Function<? super E, ? extends E2> f) throws E2;

    /// Converts to a [Maybe]: `Ok(t)` becomes `Some(t)`, `Err` becomes `None`.
    Maybe<T> toMaybe();

    /// Converts to an error-biased [Maybe]: `Err(e)` becomes `Some(e)`, `Ok` becomes `None`.
    Maybe<E> toMaybeErr();

    /// Converts to an [Either]: `Ok(t)` becomes `Right(t)`, `Err(e)` becomes `Left(e)`.
    Either<E, T> toEither();

    /// The success case. Holds a value of type `T`.
    record Ok<T, E extends Exception>(T value) implements Result<T, E> {

        @Override
        public boolean isOk() {
            return true;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <U> Result<U, E> thenResult(
            Function<? super T, ? extends Result<? extends U, E>> f) {
            return (Result<U, E>) f.apply(value);
        }

        @Override
        public <U> Result<U, E> then(Function<? super T, ? extends U> f) {
            return Result.ok(f.apply(value));
        }

        @Override
        @SuppressWarnings("unchecked")
        public <E2 extends Exception> Result<T, E2> mapErr(
            Function<? super E, ? extends E2> f) {
            return (Result<T, E2>) this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <E2 extends Exception> Result<T, E2> orElseResult(
            Function<? super E, ? extends Result<? extends T, ? extends E2>> f) {
            return (Result<T, E2>) this;
        }

        @Override
        public <U> U match(Function<? super E, ? extends U> errFn,
            Function<? super T, ? extends U> okFn) {
            return okFn.apply(value);
        }

        @Override
        public void matchDo(Consumer<? super E> errCons, Consumer<? super T> okCons) {
            okCons.accept(value);
        }

        @Override
        public T orElse(T other) {
            return value;
        }

        @Override
        public T orElseGet(Supplier<? extends T> other) {
            return value;
        }

        @Override
        public T orElseThrow() {
            return value;
        }

        @Override
        public <E2 extends Exception> T orElseThrow(Function<? super E, ? extends E2> f) {
            return value;
        }

        @Override
        public Maybe<T> toMaybe() {
            return Maybe.some(value);
        }

        @Override
        public Maybe<E> toMaybeErr() {
            return Maybe.none();
        }

        @Override
        public Either<E, T> toEither() {
            return Either.right(value);
        }

        @Override
        public String toString() {
            return "Ok(" + value + ")";
        }
    }

    /// The error case. Holds an error of type `E`.
    record Err<T, E extends Exception>(E error) implements Result<T, E> {

        @Override
        public boolean isOk() {
            return false;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <U> Result<U, E> thenResult(
            Function<? super T, ? extends Result<? extends U, E>> f) {
            return (Result<U, E>) this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <U> Result<U, E> then(Function<? super T, ? extends U> f) {
            return (Result<U, E>) this;
        }

        @Override
        public <E2 extends Exception> Result<T, E2> mapErr(
            Function<? super E, ? extends E2> f) {
            return Result.err(f.apply(error));
        }

        @Override
        @SuppressWarnings("unchecked")
        public <E2 extends Exception> Result<T, E2> orElseResult(
            Function<? super E, ? extends Result<? extends T, ? extends E2>> f) {
            return (Result<T, E2>) f.apply(error);
        }

        @Override
        public <U> U match(Function<? super E, ? extends U> errFn,
            Function<? super T, ? extends U> okFn) {
            return errFn.apply(error);
        }

        @Override
        public void matchDo(Consumer<? super E> errCons, Consumer<? super T> okCons) {
            errCons.accept(error);
        }

        @Override
        public T orElse(T other) {
            return other;
        }

        @Override
        public T orElseGet(Supplier<? extends T> other) {
            return other.get();
        }

        @Override
        public T orElseThrow() throws E {
            throw error;
        }

        @Override
        public <E2 extends Exception> T orElseThrow(
            Function<? super E, ? extends E2> f) throws E2 {
            throw f.apply(error);
        }

        @Override
        public Maybe<T> toMaybe() {
            return Maybe.none();
        }

        @Override
        public Maybe<E> toMaybeErr() {
            return Maybe.some(error);
        }

        @Override
        public Either<E, T> toEither() {
            return Either.left(error);
        }

        @Override
        public String toString() {
            return "Err(" + error + ")";
        }
    }
}
