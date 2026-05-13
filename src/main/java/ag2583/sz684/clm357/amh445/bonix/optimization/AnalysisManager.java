package ag2583.sz684.clm357.amh445.bonix.optimization;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/// Small analysis cache keyed by analysis name.
public final class AnalysisManager<Target> {

    public record AnalysisKey<Target, Analysis>(String name, Function<Target, Analysis> compute) {}

    private final Target target;
    private final Map<String, Object> cache;

    public AnalysisManager(Target target) {
        this(target, new LinkedHashMap<>());
    }

    private AnalysisManager(Target target, Map<String, Object> cache) {
        this.target = target;
        this.cache = cache;
    }

    public Target target() {
        return target;
    }

    @SuppressWarnings("unchecked")
    public <Analysis> Analysis getOrCompute(AnalysisKey<Target, Analysis> key) {
        return (Analysis) cache.computeIfAbsent(key.name(), _ -> key.compute().apply(target));
    }

    public AnalysisManager<Target> afterPass(Target nextTarget, PassResult<?> result) {
        if (result.changed()) {
            return new AnalysisManager<>(nextTarget);
        }

        if (result.preservedAnalyses().preserveAll()) {
            return new AnalysisManager<>(nextTarget, new LinkedHashMap<>(cache));
        }

        Map<String, Object> preserved = new LinkedHashMap<>();
        for (var entry : cache.entrySet()) {
            if (result.preservedAnalyses().preserves(entry.getKey())) {
                preserved.put(entry.getKey(), entry.getValue());
            }
        }
        return new AnalysisManager<>(nextTarget, preserved);
    }
}
