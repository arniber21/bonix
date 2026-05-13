package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/// Immutable environment + heap state for intraprocedural points-to analysis.
public record PointsToState(Map<String, PointsToValue> env, Map<HeapLocation, PointsToValue> heap) {
    public PointsToState {
        env = Map.copyOf(env);
        heap = Map.copyOf(heap);
    }

    public static PointsToState empty() {
        return new PointsToState(Map.of(), Map.of());
    }

    public PointsToState withEnv(String temp, PointsToValue value) {
        Objects.requireNonNull(temp);
        Objects.requireNonNull(value);
        var nextEnv = new LinkedHashMap<>(env);
        nextEnv.put(temp, value);
        return new PointsToState(nextEnv, heap);
    }

    public PointsToState withoutEnv(String temp) {
        if (!env.containsKey(temp)) return this;
        var nextEnv = new LinkedHashMap<>(env);
        nextEnv.remove(temp);
        return new PointsToState(nextEnv, heap);
    }

    public PointsToState withHeap(HeapLocation location, PointsToValue value) {
        Objects.requireNonNull(location);
        Objects.requireNonNull(value);
        var nextHeap = new LinkedHashMap<>(heap);
        nextHeap.put(location, value);
        return new PointsToState(env, nextHeap);
    }
}
