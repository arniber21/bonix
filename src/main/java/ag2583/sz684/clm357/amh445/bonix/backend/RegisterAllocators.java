package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.regalloc.GraphColoringRegAlloc;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// Registry of [RegisterAllocatorProvider]s. Resolves a short name (e.g.
/// `"graph"`, `"spillall"`) to a provider; falls back to the default
/// allocator when unset.
///
/// Selection precedence:
/// 1. Explicit name passed to [#byNameOrDefault].
/// 2. The `bonix.regalloc` system property (used for A/B testing — set
///    `-Dbonix.regalloc=spillall` to fall back to the baseline).
/// 3. [#defaultProvider] — currently [GraphColoringRegAlloc], the
///    Briggs-style graph-coloring allocator with iterated coalescing.
///    [SpillAllRegAlloc] remains available as the correctness baseline.
public final class RegisterAllocators {

    /// Short name of the currently shipping default allocator.
    public static final String DEFAULT_NAME = "graph";

    /// System-property key consulted by [#fromSystemProperty]. Setting
    /// `-Dbonix.regalloc=graph` on a Gradle test run forces the whole
    /// pipeline through the graph-coloring allocator.
    public static final String SYSTEM_PROPERTY = "bonix.regalloc";

    private static final Map<String, RegisterAllocatorProvider> REGISTRY = buildRegistry();

    private RegisterAllocators() {}

    private static Map<String, RegisterAllocatorProvider> buildRegistry() {
        var m = new LinkedHashMap<String, RegisterAllocatorProvider>();
        register(m, new SpillAllProvider());
        register(m, new GraphColoringProvider());
        return Map.copyOf(m);
    }

    private static void register(Map<String, RegisterAllocatorProvider> m,
                                 RegisterAllocatorProvider p) {
        m.put(p.name(), p);
    }

    /// All registered providers, in registration order.
    public static List<RegisterAllocatorProvider> all() {
        return List.copyOf(REGISTRY.values());
    }

    /// Names of all registered providers (useful for `--report-opts`).
    public static List<String> names() {
        return List.copyOf(REGISTRY.keySet());
    }

    /// Look up a provider by name. Returns [Maybe.none] if unknown.
    public static Maybe<RegisterAllocatorProvider> byName(String name) {
        return Maybe.from(REGISTRY.get(name));
    }

    /// Look up by name, falling back to the default if unknown or absent.
    public static RegisterAllocatorProvider byNameOrDefault(String name) {
        return byName(name).orElseGet(RegisterAllocators::defaultProvider);
    }

    /// The default provider (used when no explicit selection is made).
    public static RegisterAllocatorProvider defaultProvider() {
        return byName(DEFAULT_NAME).orElseGet(GraphColoringProvider::new);
    }

    /// Read the `bonix.regalloc` system property and resolve to a provider.
    /// If the property is unset or names an unknown allocator, returns
    /// [#defaultProvider].
    public static RegisterAllocatorProvider fromSystemProperty() {
        return byNameOrDefault(System.getProperty(SYSTEM_PROPERTY, DEFAULT_NAME));
    }

    // ── Built-in providers ────────────────────────────────────────────────

    private static final class SpillAllProvider implements RegisterAllocatorProvider {
        @Override public String name() { return "spillall"; }
        @Override public String description() {
            return "Spill every temporary to a stack slot. No register reuse; "
                 + "intended as a correctness baseline.";
        }
        @Override public RegAlloc create() { return new SpillAllRegAlloc(); }
    }

    private static final class GraphColoringProvider implements RegisterAllocatorProvider {
        @Override public String name() { return "graph"; }
        @Override public String description() {
            return "Briggs-style graph-coloring register allocator with "
                 + "iterated move coalescing.";
        }
        @Override public RegAlloc create() { return new GraphColoringRegAlloc(); }
    }
}
