package ag2583.sz684.clm357.amh445.util;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/// A type-safe disjoint union (coproduct) of two types. An `Either<L, R>` contains exactly one
/// value: either a [Left] of type `L` or a [Right] of type `R`.
///
/// By convention, `Either` is **right-biased**: monadic operations ([then], [thenEither]) operate
/// on the `Right` value, passing `Left` through unchanged. This mirrors how [Maybe.then] operates
/// on `Some`.
///
/// ### Monadic laws
/// `Either` satisfies the standard monad laws with [right] as unit and [thenEither] as bind:
/// - **Left identity**: `right(a).thenEither(f)` = `f(a)`
/// - **Right identity**: `m.thenEither(Either::right)` = `m`
/// - **Associativity**: `m.thenEither(f).thenEither(g)` = `m.thenEither(x -> f(x).thenEither(g))`
///
/// @param <L> the type of the left (alternative/error) value
/// @param <R> the type of the right (primary/success) value
public sealed interface Either<L, R> permits Either.Left, Either.Right {

    /// Creates a `Left` value.
    static <L, R> Either<L, R> left(L value) {
        return new Left<>(value);
    }

    /// Creates a `Right` value.
    static <L, R> Either<L, R> right(R value) {
        return new Right<>(value);
    }

    /// Creates an `Either` from a [Maybe]: `Some(v)` becomes `Right(v)`, `None` becomes
    /// `Left(leftSupplier.get())`.
    static <L, R> Either<L, R> fromMaybe(Maybe<? extends R> maybe,
        Supplier<? extends L> leftSupplier) {
        return maybe.<Either<L, R>>then(Either::right)
            .orElseGet(() -> left(leftSupplier.get()));
    }

    /// Covariant cast: convert an `Either<L1, R1>` to `Either<L, R>` when `L1 extends L` and
    /// `R1 extends R`. Safe because `Either` is immutable.
    @SuppressWarnings("unchecked")
    static <L, R, L1 extends L, R1 extends R> Either<L, R> cast(Either<L1, R1> in) {
        return (Either<L, R>) in;
    }

    /// Returns `true` if this is a `Right`.
    boolean isRight();

    /// Returns `true` if this is a `Left`.
    default boolean isLeft() {
        return !isRight();
    }

    /// If this is a `Right(r)`, returns `f(r)` (which must itself be an `Either`).
    /// If this is a `Left`, returns the `Left` unchanged.
    /// This is the monadic bind (flatMap) for the right-biased `Either`.
    ///
    /// @param f   the function to apply to the right value
    /// @param <U> the new right type
    /// @return the `Either` produced by `f`, or this `Left`
    <U> Either<L, U> thenEither(Function<? super R, ? extends Either<L, ? extends U>> f);

    /// If this is a `Right(r)`, returns `Right(f(r))`. Otherwise, returns this `Left` unchanged.
    /// This is `fmap` / `map` on the right side.
    ///
    /// @param f   the function to apply to the right value
    /// @param <U> the new right type
    /// @return a new `Either` with the mapped right value
    <U> Either<L, U> then(Function<? super R, ? extends U> f);

    /// If this is a `Left(l)`, returns `Left(f(l))`. Otherwise, returns this `Right` unchanged.
    /// This is `fmap` / `map` on the left side.
    ///
    /// @param f   the function to apply to the left value
    /// @param <M> the new left type
    /// @return a new `Either` with the mapped left value
    <M> Either<M, R> mapLeft(Function<? super L, ? extends M> f);

    /// If this is a `Left(l)`, returns `f(l)` (which must itself be an `Either`).
    /// If this is a `Right`, returns this `Right` unchanged.
    /// This is the monadic bind on the left side.
    ///
    /// @param f   the function to apply to the left value
    /// @param <M> the new left type
    /// @return the `Either` produced by `f`, or this `Right`
    <M> Either<M, R> orElseEither(Function<? super L, ? extends Either<? extends M, ? extends R>> f);

    /// Applies `leftFn` or `rightFn` depending on the case, collapsing both sides into a
    /// single value of type `T`. This is the catamorphism / fold / eliminator.
    ///
    /// @param leftFn  function to apply if `Left`
    /// @param rightFn function to apply if `Right`
    /// @param <T>     the result type
    /// @return the result of applying the appropriate function
    <T> T match(Function<? super L, ? extends T> leftFn,
        Function<? super R, ? extends T> rightFn);

    /// Performs a side effect on whichever value is contained.
    ///
    /// @param leftCons  consumer for `Left` values
    /// @param rightCons consumer for `Right` values
    void matchDo(Consumer<? super L> leftCons, Consumer<? super R> rightCons);

    /// Returns the right value, or `other` if this is a `Left`.
    R orElse(R other);

    /// Returns the right value, or `other.get()` if this is a `Left`.
    R orElseGet(Supplier<? extends R> other);

    /// Returns the right value, or throws the supplied exception if this is a `Left`.
    <E extends Exception> R orElseThrow(Supplier<E> throwable) throws E;

    /// Converts to a [Maybe]: `Right(r)` becomes `Some(r)`, `Left` becomes `None`.
    Maybe<R> toMaybe();

    /// Converts to a left-biased [Maybe]: `Left(l)` becomes `Some(l)`, `Right` becomes `None`.
    Maybe<L> toMaybeLeft();

    /// Swaps the sides: `Left(l)` becomes `Right(l)` and `Right(r)` becomes `Left(r)`.
    Either<R, L> swap();

    /// The left case. Holds a value of type `L`.
    record Left<L, R>(L value) implements Either<L, R> {

        @Override
        public boolean isRight() {
            return false;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <U> Either<L, U> thenEither(
            Function<? super R, ? extends Either<L, ? extends U>> f) {
            return (Either<L, U>) this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <U> Either<L, U> then(Function<? super R, ? extends U> f) {
            return (Either<L, U>) this;
        }

        @Override
        public <M> Either<M, R> mapLeft(Function<? super L, ? extends M> f) {
            return Either.left(f.apply(value));
        }

        @Override
        @SuppressWarnings("unchecked")
        public <M> Either<M, R> orElseEither(
            Function<? super L, ? extends Either<? extends M, ? extends R>> f) {
            return (Either<M, R>) f.apply(value);
        }

        @Override
        public <T> T match(Function<? super L, ? extends T> leftFn,
            Function<? super R, ? extends T> rightFn) {
            return leftFn.apply(value);
        }

        @Override
        public void matchDo(Consumer<? super L> leftCons, Consumer<? super R> rightCons) {
            leftCons.accept(value);
        }

        @Override
        public R orElse(R other) {
            return other;
        }

        @Override
        public R orElseGet(Supplier<? extends R> other) {
            return other.get();
        }

        @Override
        public <E extends Exception> R orElseThrow(Supplier<E> throwable) throws E {
            throw throwable.get();
        }

        @Override
        public Maybe<R> toMaybe() {
            return Maybe.none();
        }

        @Override
        public Maybe<L> toMaybeLeft() {
            return Maybe.some(value);
        }

        @Override
        public Either<R, L> swap() {
            return Either.right(value);
        }

        @Override
        public String toString() {
            return "Left(" + value + ")";
        }
    }

    /// The right case. Holds a value of type `R`.
    record Right<L, R>(R value) implements Either<L, R> {

        @Override
        public boolean isRight() {
            return true;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <U> Either<L, U> thenEither(
            Function<? super R, ? extends Either<L, ? extends U>> f) {
            return (Either<L, U>) f.apply(value);
        }

        @Override
        public <U> Either<L, U> then(Function<? super R, ? extends U> f) {
            return Either.right(f.apply(value));
        }

        @Override
        @SuppressWarnings("unchecked")
        public <M> Either<M, R> mapLeft(Function<? super L, ? extends M> f) {
            return (Either<M, R>) this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <M> Either<M, R> orElseEither(
            Function<? super L, ? extends Either<? extends M, ? extends R>> f) {
            return (Either<M, R>) this;
        }

        @Override
        public <T> T match(Function<? super L, ? extends T> leftFn,
            Function<? super R, ? extends T> rightFn) {
            return rightFn.apply(value);
        }

        @Override
        public void matchDo(Consumer<? super L> leftCons, Consumer<? super R> rightCons) {
            rightCons.accept(value);
        }

        @Override
        public R orElse(R other) {
            return value;
        }

        @Override
        public R orElseGet(Supplier<? extends R> other) {
            return value;
        }

        @Override
        public <E extends Exception> R orElseThrow(Supplier<E> throwable) {
            return value;
        }

        @Override
        public Maybe<R> toMaybe() {
            return Maybe.some(value);
        }

        @Override
        public Maybe<L> toMaybeLeft() {
            return Maybe.none();
        }

        @Override
        public Either<R, L> swap() {
            return Either.left(value);
        }

        @Override
        public String toString() {
            return "Right(" + value + ")";
        }
    }
}
