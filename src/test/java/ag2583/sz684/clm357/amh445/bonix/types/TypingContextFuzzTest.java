package ag2583.sz684.clm357.amh445.bonix.types;

import com.code_intelligence.jazzer.junit.FuzzTest;
import com.code_intelligence.jazzer.mutation.annotation.NotNull;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/// Jazzer fuzz tests for [TypingContext] implementations.
/// Each test drives a random sequence of operations and checks invariants.
public class TypingContextFuzzTest {

    // ── Operation encoding ──────────────────────────────────────────
    // Each byte in the input is interpreted as an operation:
    //   0 = bind(name_i, type_j)
    //   1 = lookup(name_i) and verify consistency with isDefined
    //   2 = enterScope
    //   3 = leaveScope (only if depth > 0)
    //   4 = bind + shadow in new scope, then leave and verify restore
    //   5 = lookupAll on recent names and verify against individual lookups

    private static final Type[] TYPE_POOL = {
            new Type.VarType(Type.IntegerType),
            new Type.VarType(Type.BooleanType),
            new Type.VarType(Type.StringType),
            new Type.VarType(new Type.ArrayType(Type.IntegerType)),
            new Type.FnType(List.of(Type.IntegerType), List.of(Type.BooleanType)),
            new Type.FnType(List.of(Type.IntegerType, Type.BooleanType), List.of()),
            new Type.FnType(List.of(), List.of(Type.IntegerType)),
            new Type.RetType(List.of(Type.IntegerType)),
            new Type.RetType(List.of(Type.IntegerType, Type.BooleanType)),
            new Type.RetType(List.of()),
    };

    private static String nameFor(int b) {
        return "v" + (Byte.toUnsignedInt((byte) b) % 26);
    }

    private static Type typeFor(int b) {
        return TYPE_POOL[Byte.toUnsignedInt((byte) b) % TYPE_POOL.length];
    }

    /// Random operation sequences never crash and maintain lookup/isDefined consistency.
    @FuzzTest
    void operationSequenceNeverCrashes(byte @NotNull [] data) {
        TypingContext ctx = TypingContext.create();
        int depth = 0;
        int i = 0;

        while (i < data.length) {
            int op = Byte.toUnsignedInt(data[i]) % 6;
            i++;

            switch (op) {
                case 0 -> { // bind
                    if (i >= data.length) break;
                    String name = nameFor(data[i++]);
                    if (i >= data.length) break;
                    Type type = typeFor(data[i++]);
                    ctx.bind(name, type);
                    // after bind, must be defined and lookup must return something
                    assertThat(ctx.isDefined(name)).isTrue();
                    assertThat(ctx.lookup(name).isPresent()).isTrue();
                }
                case 1 -> { // lookup + isDefined consistency
                    if (i >= data.length) break;
                    String name = nameFor(data[i++]);
                    boolean defined = ctx.isDefined(name);
                    boolean present = ctx.lookup(name).isPresent();
                    assertThat(defined).isEqualTo(present);
                }
                case 2 -> { // enterScope
                    TypingContext ret = ctx.enterScope();
                    assertThat(ret).isSameAs(ctx);
                    depth++;
                }
                case 3 -> { // leaveScope
                    if (depth > 0) {
                        TypingContext ret = ctx.leaveScope();
                        assertThat(ret).isSameAs(ctx);
                        depth--;
                    }
                }
                case 4 -> { // shadow-and-restore: bind, enter, rebind, leave, check original
                    if (i + 2 >= data.length) break;
                    String name = nameFor(data[i++]);
                    Type outerType = typeFor(data[i++]);
                    Type innerType = typeFor(data[i++]);
                    ctx.bind(name, outerType);
                    Type afterBind = ctx.lookup(name).orElse(null);
                    ctx.enterScope();
                    depth++;
                    ctx.bind(name, innerType);
                    // inner must shadow
                    assertThat(ctx.lookup(name).orElse(null)).isEqualTo(innerType);
                    ctx.leaveScope();
                    depth--;
                    // outer must be restored
                    assertThat(ctx.lookup(name).orElse(null)).isEqualTo(afterBind);
                }
                case 5 -> { // lookupAll consistency
                    if (i + 2 >= data.length) break;
                    String n1 = nameFor(data[i++]);
                    String n2 = nameFor(data[i++]);
                    String n3 = nameFor(data[i++]);
                    var bulk = ctx.lookupAll(n1, n2, n3);
                    assertThat(bulk).hasSize(3);
                    assertThat(bulk.get(0).isPresent()).isEqualTo(ctx.lookup(n1).isPresent());
                    assertThat(bulk.get(1).isPresent()).isEqualTo(ctx.lookup(n2).isPresent());
                    assertThat(bulk.get(2).isPresent()).isEqualTo(ctx.lookup(n3).isPresent());
                }
            }
        }
    }

    /// Scope isolation: bindings made in an inner scope are invisible after leaving.
    @FuzzTest
    void scopeIsolation(byte @NotNull [] data) {
        TypingContext ctx = TypingContext.create();
        List<String> outerNames = new ArrayList<>();

        // bind some names in the base scope
        int i = 0;
        int bindCount = (data.length > 0) ? (Byte.toUnsignedInt(data[0]) % 5) + 1 : 1;
        i++;
        for (int b = 0; b < bindCount && i < data.length; b++) {
            String name = nameFor(data[i++]);
            if (i >= data.length) break;
            Type type = typeFor(data[i++]);
            ctx.bind(name, type);
            outerNames.add(name);
        }

        // snapshot what the outer scope knows
        List<Boolean> outerDefined = outerNames.stream()
                .map(ctx::isDefined).toList();

        // enter inner scope, bind fresh names
        ctx.enterScope();
        List<String> innerNames = new ArrayList<>();
        int innerCount = (i < data.length) ? (Byte.toUnsignedInt(data[i]) % 5) + 1 : 1;
        i++;
        for (int b = 0; b < innerCount && i < data.length; b++) {
            // use a prefix to guarantee these are distinct from outer names
            String name = "inner_" + nameFor(data[i++]);
            if (i >= data.length) break;
            Type type = typeFor(data[i++]);
            ctx.bind(name, type);
            innerNames.add(name);
            assertThat(ctx.isDefined(name)).isTrue();
        }

        // outer names should still be visible
        for (int j = 0; j < outerNames.size(); j++) {
            assertThat(ctx.isDefined(outerNames.get(j))).isEqualTo(outerDefined.get(j));
        }

        ctx.leaveScope();

        // inner names must now be invisible
        for (String inner : innerNames) {
            assertThat(ctx.isDefined(inner)).isFalse();
            assertThat(ctx.lookup(inner).isPresent()).isFalse();
        }

        // outer names unchanged
        for (int j = 0; j < outerNames.size(); j++) {
            assertThat(ctx.isDefined(outerNames.get(j))).isEqualTo(outerDefined.get(j));
        }
    }

    /// Deep nesting: push N scopes, bind in each, verify shadow chain on the way back.
    @FuzzTest
    void deepNestingShadowChain(byte @NotNull [] data) {
        if (data.length < 2) return;

        TypingContext ctx = TypingContext.create();
        String name = nameFor(data[0]);
        int depth = Byte.toUnsignedInt(data[1]) % 20 + 1;

        List<Type> layerTypes = new ArrayList<>();
        int idx = 2;
        for (int d = 0; d < depth; d++) {
            Type t = (idx < data.length) ? typeFor(data[idx++]) : TYPE_POOL[d % TYPE_POOL.length];
            ctx.bind(name, t);
            layerTypes.add(ctx.lookup(name).orElse(null));
            ctx.enterScope();
        }

        // innermost scope: should see the last layer's binding
        assertThat(ctx.lookup(name).orElse(null)).isEqualTo(layerTypes.getLast());

        // unwind and verify each layer
        for (int d = depth - 1; d >= 0; d--) {
            ctx.leaveScope();
            assertThat(ctx.lookup(name).orElse(null)).isEqualTo(layerTypes.get(d));
        }
    }

    /// First-bind-wins: repeated binds of the same name in one scope keep the first type.
    @FuzzTest
    void firstBindWins(byte @NotNull [] data) {
        if (data.length < 4) return;

        TypingContext ctx = TypingContext.create();
        String name = nameFor(data[0]);
        Type first = typeFor(data[1]);
        ctx.bind(name, first);

        // try to overwrite with different types
        for (int i = 2; i < data.length; i++) {
            ctx.bind(name, typeFor(data[i]));
            assertThat(ctx.lookup(name).orElse(null)).isEqualTo(first);
        }
    }
}
