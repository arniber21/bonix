package ag2583.sz684.clm357.amh445.bonix.types;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Size;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/// Abstract test suite for any [TypingContext] implementation.
/// Subclass and override [createContext] to test a specific implementation.
abstract class TypingContextTest {

    private TypingContext ctx;

    /// Subclasses provide the implementation under test.
    abstract TypingContext createContext();

    @BeforeEach
    void setUp() {
        ctx = createContext();
    }

    @Test
    void lookupOnEmptyContextReturnsNone() {
        assertThat(ctx.lookup("x").isPresent()).isFalse();
    }

    @Test
    void isDefinedOnEmptyContextReturnsFalse() {
        assertThat(ctx.isDefined("x")).isFalse();
    }

    @Test
    void bindThenLookupReturnsSameType() {
        ctx.bind("x", new Type.VarType(Type.IntegerType));
        Maybe<Type> result = ctx.lookup("x");
        assertThat(result.isPresent()).isTrue();
        assertThat(result.orElse(null)).isEqualTo(new Type.VarType(Type.IntegerType));
    }

    @Test
    void bindThenIsDefinedReturnsTrue() {
        ctx.bind("x", new Type.VarType(Type.BooleanType));
        assertThat(ctx.isDefined("x")).isTrue();
    }

    @Test
    void lookupAllReturnsCorrectOrder() {
        ctx.bind("a", Type.IntegerType);
        ctx.bind("b", Type.BooleanType);
        List<Maybe<Type>> results = ctx.lookupAll("b", "a", "c");
        assertThat(results).hasSize(3);
        assertThat(results.get(0).orElse(null)).isEqualTo(Type.BooleanType);
        assertThat(results.get(1).orElse(null)).isEqualTo(Type.IntegerType);
        assertThat(results.get(2).isPresent()).isFalse();
    }

    @Test
    void bindDoesNotOverwriteInSameScope() {
        ctx.bind("x", Type.IntegerType);
        ctx.bind("x", Type.BooleanType);
        assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.IntegerType);
    }

    @Test
    void bindDifferentNamesAreIndependent() {
        ctx.bind("x", Type.IntegerType);
        ctx.bind("y", Type.BooleanType);
        assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.IntegerType);
        assertThat(ctx.lookup("y").orElse(null)).isEqualTo(Type.BooleanType);
    }

    @Test
    void innerScopeShadowsOuterBinding() {
        ctx.bind("x", Type.IntegerType);
        ctx.enterScope();
        ctx.bind("x", Type.BooleanType);
        assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.BooleanType);
    }

    @Test
    void leaveScopeRestoresOuterBinding() {
        ctx.bind("x", Type.IntegerType);
        ctx.enterScope();
        ctx.bind("x", Type.BooleanType);
        ctx.leaveScope();
        assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.IntegerType);
    }

    @Test
    void leaveScopeRemovesInnerOnlyBindings() {
        ctx.enterScope();
        ctx.bind("y", Type.BooleanType);
        assertThat(ctx.isDefined("y")).isTrue();
        ctx.leaveScope();
        assertThat(ctx.isDefined("y")).isFalse();
    }

    @Test
    void innerScopeCanSeeOuterBindings() {
        ctx.bind("x", Type.IntegerType);
        ctx.enterScope();
        assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.IntegerType);
    }

    @Test
    void leaveBaseScopeIsNoOp() {
        ctx.bind("x", Type.IntegerType);
        ctx.leaveScope(); // should not crash or lose base scope
        assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.IntegerType);
    }

    @Test
    void deeplyNestedScopes() {
        ctx.bind("x", Type.IntegerType);
        ctx.enterScope();
        ctx.bind("x", Type.BooleanType);
        ctx.enterScope();
        ctx.bind("x", Type.StringType);
        assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.StringType);
        ctx.leaveScope();
        assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.BooleanType);
        ctx.leaveScope();
        assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.IntegerType);
    }

    @Test
    void bindAndLookupFnType() {
        Type fn = new Type.FnType(
                List.of(Type.IntegerType, Type.BooleanType),
                List.of(Type.IntegerType));
        ctx.bind("f", fn);
        assertThat(ctx.lookup("f").orElse(null)).isEqualTo(fn);
    }

    @Test
    void bindAndLookupProcedureType() {
        Type proc = new Type.FnType(List.of(Type.IntegerType), List.of());
        ctx.bind("p", proc);
        assertThat(ctx.lookup("p").orElse(null)).isEqualTo(proc);
    }

    @Test
    void bindAndLookupRetType() {
        Type ret = new Type.RetType(List.of(Type.IntegerType, Type.BooleanType));
        ctx.bind("ρ", ret);
        assertThat(ctx.lookup("ρ").orElse(null)).isEqualTo(ret);
    }

    @Test
    void bindAndLookupArrayType() {
        Type arr = new Type.ArrayType(new Type.ArrayType(Type.IntegerType));
        ctx.bind("matrix", new Type.VarType(arr));
        assertThat(ctx.lookup("matrix").orElse(null))
                .isEqualTo(new Type.VarType(arr));
    }

    @Test
    void enterScopeReturnsSameContext() {
        assertThat(ctx.enterScope()).isSameAs(ctx);
    }

    @Test
    void leaveScopeReturnsSameContext() {
        ctx.enterScope();
        assertThat(ctx.leaveScope()).isSameAs(ctx);
    }

    @Test
    void lubBothVoidIsVoid() {
        assertThat(TypingContext.lub(Type.VOID, Type.VOID)).isEqualTo(Type.VOID);
    }

    @Test
    void lubUnitAndVoidIsUnit() {
        assertThat(TypingContext.lub(Type.UNIT, Type.VOID)).isEqualTo(Type.UNIT);
    }

    @Test
    void lubVoidAndUnitIsUnit() {
        assertThat(TypingContext.lub(Type.VOID, Type.UNIT)).isEqualTo(Type.UNIT);
    }

    @Test
    void lubBothUnitIsUnit() {
        assertThat(TypingContext.lub(Type.UNIT, Type.UNIT)).isEqualTo(Type.UNIT);
    }

    /// Tests that specifically enforce the LIFO ordering of the scope stack.
    /// Each test is designed so that a single wrong-end operation (e.g. peek
    /// returning the base instead of the top, or pop removing the base instead
    /// of the top) causes an independent, deterministic failure.
    @Nested
    class ScopeOrderingTests {

        @Test
        void bindGoesToCurrentScopeNotBase() {
            ctx.bind("base_var", Type.IntegerType);
            ctx.enterScope();
            ctx.bind("inner_var", Type.BooleanType);
            // inner_var was bound in the inner scope
            assertThat(ctx.isDefinedInCurrentScope("inner_var")).isTrue();
            // base_var lives in the outer scope, NOT the current one
            assertThat(ctx.isDefinedInCurrentScope("base_var")).isFalse();
        }

        @Test
        void leaveInnerScopePreservesBaseBindings() {
            ctx.bind("x", Type.IntegerType);
            ctx.enterScope();
            ctx.leaveScope();
            // the base scope should survive an enter/leave cycle
            assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.IntegerType);
        }

        @Test
        void repeatedEnterLeavePreservesBase() {
            ctx.bind("x", Type.IntegerType);
            for (int i = 0; i < 5; i++) {
                ctx.enterScope();
                ctx.leaveScope();
            }
            assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.IntegerType);
        }

        @Test
        void leaveRemovesInnermostNotIntermediate() {
            ctx.bind("base", Type.IntegerType);
            ctx.enterScope();
            ctx.bind("middle", Type.BooleanType);
            ctx.enterScope();
            ctx.bind("top", Type.StringType);

            ctx.leaveScope(); // removes the top scope only

            assertThat(ctx.isDefined("base")).isTrue();
            assertThat(ctx.isDefined("middle")).isTrue();
            assertThat(ctx.isDefined("top")).isFalse();
        }

        @Test
        void isDefinedInCurrentScopeDistinguishesScopes() {
            ctx.bind("outer", Type.IntegerType);
            ctx.enterScope();
            ctx.bind("inner", Type.BooleanType);

            // isDefinedInCurrentScope only sees the innermost scope
            assertThat(ctx.isDefinedInCurrentScope("inner")).isTrue();
            assertThat(ctx.isDefinedInCurrentScope("outer")).isFalse();
            // isDefined sees through all scopes
            assertThat(ctx.isDefined("outer")).isTrue();
            assertThat(ctx.isDefined("inner")).isTrue();
        }

        @Test
        void shadowedBindingInInnerScopeIsIndependent() {
            ctx.bind("x", Type.IntegerType);
            ctx.enterScope();
            ctx.bind("x", Type.BooleanType);

            // inner scope has its own binding
            assertThat(ctx.isDefinedInCurrentScope("x")).isTrue();
            assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.BooleanType);

            ctx.leaveScope();

            // outer binding is untouched
            assertThat(ctx.lookup("x").orElse(null)).isEqualTo(Type.IntegerType);
        }

        @Test
        void interleaveBindAndScopeOperations() {
            // scope 0 (base)
            ctx.bind("a", Type.IntegerType);
            ctx.enterScope();
            // scope 1
            ctx.bind("b", Type.BooleanType);
            ctx.bind("a", Type.StringType); // shadows outer "a"
            ctx.enterScope();
            // scope 2
            ctx.bind("c", Type.IntegerType);

            // all visible from scope 2
            assertThat(ctx.lookup("a").orElse(null)).isEqualTo(Type.StringType);
            assertThat(ctx.lookup("b").orElse(null)).isEqualTo(Type.BooleanType);
            assertThat(ctx.lookup("c").orElse(null)).isEqualTo(Type.IntegerType);

            ctx.leaveScope(); // back to scope 1
            assertThat(ctx.isDefined("c")).isFalse();
            assertThat(ctx.lookup("a").orElse(null)).isEqualTo(Type.StringType);

            ctx.leaveScope(); // back to scope 0
            assertThat(ctx.isDefined("b")).isFalse();
            assertThat(ctx.lookup("a").orElse(null)).isEqualTo(Type.IntegerType);
        }
    }

    @Nested
    class PropertyTests {

        /// Arbitrary identifiers: short alphanumeric strings
        @Provide
        Arbitrary<String> identifiers() {
            return Arbitraries.strings()
                    .withCharRange('a', 'z')
                    .ofMinLength(1).ofMaxLength(5);
        }

        /// Arbitrary ordinary types (τ): int, bool, or nested arrays
        @Provide
        Arbitrary<Type> types() {
            return Arbitraries.lazyOf(
                    () -> Arbitraries.of(Type.IntegerType, Type.BooleanType),
                    () -> types().map(Type.ArrayType::new)
            );
        }

        /// Arbitrary σ entries wrapping ordinary types
        @Provide
        Arbitrary<Type> sigmaEntries() {
            Arbitrary<Type> varType = types().map(Type.VarType::new);
            Arbitrary<Type> fnType = Combinators.combine(
                    types().list().ofMaxSize(3),
                    types().list().ofMaxSize(3)
            ).as(Type.FnType::new);
            Arbitrary<Type> retType = types().list().ofMaxSize(3)
                    .map(Type.RetType::new);
            return Arbitraries.oneOf(varType, fnType, retType);
        }

        @Property
        void bindThenLookupAlwaysFindsBinding(
                @ForAll("identifiers") String name,
                @ForAll("sigmaEntries") Type sigma
        ) {
            TypingContext c = createContext();
            c.bind(name, sigma);
            assertThat(c.lookup(name).orElse(null)).isEqualTo(sigma);
            assertThat(c.isDefined(name)).isTrue();
        }

        @Property
        void unboundNameIsNeverDefined(
                @ForAll("identifiers") String name
        ) {
            TypingContext c = createContext();
            assertThat(c.lookup(name).isPresent()).isFalse();
            assertThat(c.isDefined(name)).isFalse();
        }

        @Property
        void innerScopeAlwaysShadows(
                @ForAll("identifiers") String name,
                @ForAll("sigmaEntries") Type outer,
                @ForAll("sigmaEntries") Type inner
        ) {
            TypingContext c = createContext();
            c.bind(name, outer);
            c.enterScope();
            c.bind(name, inner);
            assertThat(c.lookup(name).orElse(null)).isEqualTo(inner);
            c.leaveScope();
            assertThat(c.lookup(name).orElse(null)).isEqualTo(outer);
        }

        @Property
        void scopeIsolatesBindings(
                @ForAll("identifiers") String name,
                @ForAll("sigmaEntries") Type sigma
        ) {
            TypingContext c = createContext();
            c.enterScope();
            c.bind(name, sigma);
            assertThat(c.isDefined(name)).isTrue();
            c.leaveScope();
            assertThat(c.isDefined(name)).isFalse();
        }

        @Property
        void manyBindingsAllRetrievable(
                @ForAll @Size(min = 1, max = 20) List<String> names,
                @ForAll("sigmaEntries") Type sigma
        ) {
            TypingContext c = createContext();
            for (String name : names) {
                c.bind(name, sigma);
            }
            for (String name : names) {
                assertThat(c.isDefined(name)).isTrue();
                assertThat(c.lookup(name).isPresent()).isTrue();
            }
        }

        @Property
        void randomScopeSequenceNeverCrashes(
                @ForAll @IntRange(min = 1, max = 50) int ops,
                @ForAll("identifiers") String name,
                @ForAll("sigmaEntries") Type sigma
        ) {
            TypingContext c = createContext();
            java.util.Random rng = new java.util.Random(ops);
            int depth = 0;
            for (int i = 0; i < ops; i++) {
                switch (rng.nextInt(4)) {
                    case 0 -> c.bind(name + i, sigma);
                    case 1 -> c.lookup(name + i);
                    case 2 -> { c.enterScope(); depth++; }
                    case 3 -> { if (depth > 0) { c.leaveScope(); depth--; } }
                }
            }
        }

        @Property
        void deepNestingShadowsCorrectly(
                @ForAll("identifiers") String name,
                @ForAll @IntRange(min = 1, max = 20) int depth
        ) {
            TypingContext c = createContext();
            List<Type> layers = new ArrayList<>();
            for (int i = 0; i < depth; i++) {
                Type t = new Type.VarType(new Type.BaseType("layer" + i));
                layers.add(t);
                c.bind(name, t);
                c.enterScope();
            }
            // innermost scope has no binding for name — should see layer depth-1
            assertThat(c.lookup(name).orElse(null)).isEqualTo(layers.getLast());
            for (int i = depth - 1; i >= 0; i--) {
                c.leaveScope();
                assertThat(c.lookup(name).orElse(null)).isEqualTo(layers.get(i));
            }
        }

        @Property
        void firstBindWinsInSameScope(
                @ForAll("identifiers") String name,
                @ForAll("sigmaEntries") Type first,
                @ForAll("sigmaEntries") Type second
        ) {
            TypingContext c = createContext();
            c.bind(name, first);
            c.bind(name, second);
            assertThat(c.lookup(name).orElse(null)).isEqualTo(first);
        }

        @Property
        void enterThenLeavePreservesAllBindings(
                @ForAll @Size(min = 1, max = 10) List<@From("identifiers") String> names,
                @ForAll("sigmaEntries") Type sigma
        ) {
            TypingContext c = createContext();
            for (String name : names) {
                c.bind(name, sigma);
            }
            // enter and leave several scopes — original bindings must survive
            for (int i = 0; i < 5; i++) {
                c.enterScope();
                c.leaveScope();
            }
            for (String name : names) {
                assertThat(c.lookup(name).orElse(null))
                        .as("binding for '%s' lost after enter/leave cycle", name)
                        .isEqualTo(sigma);
            }
        }

        @Property
        void bindInInnerScopeIsIsolatedFromOuter(
                @ForAll("identifiers") String outerName,
                @ForAll("identifiers") String innerName,
                @ForAll("sigmaEntries") Type outerType,
                @ForAll("sigmaEntries") Type innerType
        ) {
            Assume.that(!outerName.equals(innerName));
            TypingContext c = createContext();
            c.bind(outerName, outerType);
            c.enterScope();
            c.bind(innerName, innerType);
            // inner binding is in current scope, outer is not
            assertThat(c.isDefinedInCurrentScope(innerName)).isTrue();
            assertThat(c.isDefinedInCurrentScope(outerName)).isFalse();
            c.leaveScope();
            // inner binding is gone, outer survives
            assertThat(c.isDefined(innerName)).isFalse();
            assertThat(c.lookup(outerName).orElse(null)).isEqualTo(outerType);
        }

        @Property
        void lookupAllMatchesIndividualLookups(
                @ForAll @Size(min = 1, max = 10) List<@From("identifiers") String> names,
                @ForAll("sigmaEntries") Type sigma
        ) {
            TypingContext c = createContext();
            // bind half the names
            for (int i = 0; i < names.size(); i += 2) {
                c.bind(names.get(i), sigma);
            }
            String[] arr = names.toArray(String[]::new);
            List<Maybe<Type>> bulk = c.lookupAll(arr);
            for (int i = 0; i < names.size(); i++) {
                Maybe<Type> individual = c.lookup(names.get(i));
                assertThat(bulk.get(i).isPresent()).isEqualTo(individual.isPresent());
                if (individual.isPresent()) {
                    assertThat(bulk.get(i).orElse(null))
                            .isEqualTo(individual.orElse(null));
                }
            }
        }
    }
}
