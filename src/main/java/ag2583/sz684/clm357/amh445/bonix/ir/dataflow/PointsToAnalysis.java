package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/// Flow-sensitive intraprocedural points-to analysis on lowered SSA CFGs.
public final class PointsToAnalysis implements DataflowAnalysis<PointsToState> {

    private final String functionName;
    private final Map<IRStmt, StmtSite> stmtSites;

    public PointsToAnalysis(String functionName, CFG cfg) {
        this.functionName = Objects.requireNonNull(functionName);
        this.stmtSites = new IdentityHashMap<>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            var stmts = block.allStmts();
            for (int i = 0; i < stmts.size(); i++) {
                stmtSites.put(stmts.get(i), new StmtSite(block.label(), i));
            }
        }
    }

    @Override
    public Direction direction() { return Direction.FORWARD; }

    @Override
    public PointsToState top() { return PointsToState.empty(); }

    @Override
    public PointsToState boundary() { return PointsToState.empty(); }

    @Override
    public PointsToState meet(PointsToState left, PointsToState right) {
        var env = new LinkedHashMap<String, PointsToValue>();
        var heap = new LinkedHashMap<HeapLocation, PointsToValue>();

        var envKeys = new LinkedHashSet<String>();
        envKeys.addAll(left.env().keySet());
        envKeys.addAll(right.env().keySet());
        for (String key : envKeys) {
            PointsToValue leftValue = left.env().get(key);
            PointsToValue rightValue = right.env().get(key);
            if (leftValue == null) {
                env.put(key, rightValue);
            } else if (rightValue == null) {
                env.put(key, leftValue);
            } else {
                env.put(key, PointsToValue.union(leftValue, rightValue));
            }
        }

        var heapKeys = new LinkedHashSet<HeapLocation>();
        heapKeys.addAll(left.heap().keySet());
        heapKeys.addAll(right.heap().keySet());
        for (HeapLocation key : heapKeys) {
            PointsToValue leftValue = left.heap().get(key);
            PointsToValue rightValue = right.heap().get(key);
            if (leftValue == null) {
                heap.put(key, rightValue);
            } else if (rightValue == null) {
                heap.put(key, leftValue);
            } else {
                heap.put(key, PointsToValue.union(leftValue, rightValue));
            }
        }

        return new PointsToState(env, heap);
    }

    @Override
    public PointsToState transfer(IRStmt stmt, PointsToState input) {
        return switch (stmt) {
            case IRPhi(var dest, var sources) -> assignEnv(dest, phiValue(input, sources), input);
            case IRMove(IRTemp(var dest), var source) -> assignEnv(dest, evalForEnv(source, input), input);
            case IRMove(IRMem(var address, _), var source) -> store(address, source, input);
            case IRCallStmt(_, var nReturns, _) -> handleCall(stmt, nReturns, input);
            case IRSet(var dest, var value) -> assignEnv(dest, evalForEnv(value, input), input);
            default -> input;
        };
    }

    private PointsToState handleCall(IRStmt stmt, long nReturns, PointsToState input) {
        var state = input;
        var maybeAllocation = IRSemantics.freshAllocation(stmt, functionName, stmtSites.get(stmt));
        if (maybeAllocation.isPresent()) {
            AllocationSite site = maybeAllocation.orElseThrow(IllegalStateException::new);
            return state.withEnv("_RV1", new PointsToValue.Locations(Set.of(site)));
        }

        if (!IRSemantics.isUnknownCall(stmt)) return state;

        for (int i = 1; i <= nReturns; i++) {
            state = state.withEnv("_RV" + i, new PointsToValue.Unknown());
        }

        var nextHeap = new LinkedHashMap<HeapLocation, PointsToValue>();
        for (var entry : state.heap().entrySet()) {
            if (entry.getKey() instanceof HeapLocation.ArrayLength) {
                nextHeap.put(entry.getKey(), entry.getValue());
            } else {
                nextHeap.put(entry.getKey(), new PointsToValue.Unknown());
            }
        }
        nextHeap.put(new HeapLocation.UnknownHeap(), new PointsToValue.Unknown());
        return new PointsToState(state.env(), nextHeap);
    }

    private PointsToState assignEnv(String dest, Maybe<PointsToValue> value, PointsToState input) {
        var state = input.withoutEnv(dest);
        return value.then(v -> state.withEnv(dest, v)).orElse(state);
    }

    private Maybe<PointsToValue> phiValue(PointsToState input, Map<String, String> sources) {
        PointsToValue result = null;
        for (String temp : sources.values()) {
            PointsToValue value = input.env().get(temp);
            if (value == null) continue;
            result = result == null ? value : PointsToValue.union(result, value);
        }
        return result == null ? Maybe.none() : Maybe.some(result);
    }

    private Maybe<PointsToValue> evalForEnv(IRExpr expr, PointsToState input) {
        return switch (expr) {
            case IRConst(long value) when value == 0 -> Maybe.some(new PointsToValue.Null());
            case IRTemp(var name) -> maybeEnv(name, input);
            case IRGet(var name) -> maybeEnv(name, input);
            case IRMem(var address, _) -> load(address, input);
            case IRBinOp(var opType, var left, IRConst(long value))
                when opType == OpType.ADD && value == 8 -> arrayPointerFromBase(left, input);
            case IRBinOp(var opType, IRConst(long value), var right)
                when opType == OpType.ADD && value == 8 -> arrayPointerFromBase(right, input);
            default -> Maybe.none();
        };
    }

    private Maybe<PointsToValue> maybeEnv(String temp, PointsToState input) {
        PointsToValue value = input.env().get(temp);
        return value == null ? Maybe.none() : Maybe.some(value);
    }

    private Maybe<PointsToValue> arrayPointerFromBase(IRExpr expr, PointsToState input) {
        Maybe<PointsToValue> base = evalForEnv(expr, input);
        if (!(base.orElse(null) instanceof PointsToValue.Locations(var sites))) return Maybe.none();
        boolean allArrays = sites.stream().allMatch(site -> site.kind() instanceof AllocationKind.Array);
        return allArrays ? Maybe.some(new PointsToValue.Locations(sites)) : Maybe.none();
    }

    private PointsToState store(IRExpr address, IRExpr source, PointsToState input) {
        ResolvedLocations resolved = resolveStoreLocations(address, input);
        if (resolved.locations().isEmpty() && !resolved.touchUnknownHeap()) {
            return input.withHeap(new HeapLocation.UnknownHeap(), new PointsToValue.Unknown());
        }

        PointsToValue stored = evalForHeap(source, input);
        var state = input;
        for (HeapLocation location : resolved.locations()) {
            state = state.withHeap(location, stored);
        }
        if (resolved.touchUnknownHeap()) {
            state = state.withHeap(new HeapLocation.UnknownHeap(), new PointsToValue.Unknown());
        }
        return state;
    }

    private Maybe<PointsToValue> load(IRExpr address, PointsToState input) {
        ResolvedLocations resolved = resolveStoreLocations(address, input);
        PointsToValue result = null;
        for (HeapLocation location : resolved.locations()) {
            PointsToValue value = input.heap().get(location);
            if (value == null) {
                if (location instanceof HeapLocation.ArrayLength) continue;
                value = new PointsToValue.Unknown();
            }
            result = result == null ? value : PointsToValue.union(result, value);
        }
        if (resolved.touchUnknownHeap()) {
            PointsToValue unknownHeap = input.heap().getOrDefault(new HeapLocation.UnknownHeap(), new PointsToValue.Unknown());
            result = result == null ? unknownHeap : PointsToValue.union(result, unknownHeap);
        }
        return result == null ? Maybe.some(new PointsToValue.Unknown()) : Maybe.some(result);
    }

    private PointsToValue evalForHeap(IRExpr expr, PointsToState input) {
        return switch (expr) {
            case IRConst(long value) when value == 0 -> new PointsToValue.Null();
            default -> evalForEnv(expr, input).orElse(new PointsToValue.Unknown());
        };
    }

    private ResolvedLocations resolveStoreLocations(IRExpr address, PointsToState input) {
        AddressPattern pattern = AddressPattern.parse(address);
        Maybe<PointsToValue> baseValue = evalForEnv(pattern.base(), input);
        if (!(baseValue.orElse(null) instanceof PointsToValue.Locations(var sites))) {
            return new ResolvedLocations(Set.of(), true);
        }

        var locations = new LinkedHashSet<HeapLocation>();
        boolean touchUnknownHeap = false;
        for (AllocationSite site : sites) {
            switch (site.kind()) {
                case AllocationKind.Array _ -> {
                    if (pattern.kind() == AddressKind.ARRAY_LENGTH
                        || (pattern.directBase()
                        && pattern.constantOffset() == 0
                        && !input.heap().containsKey(new HeapLocation.ArrayLength(site)))) {
                        locations.add(new HeapLocation.ArrayLength(site));
                    } else {
                        locations.add(new HeapLocation.ArrayElements(site));
                    }
                }
                case AllocationKind.Record(var recordName) -> {
                    if (pattern.kind() == AddressKind.RECORD_FIELD && pattern.constantOffset() % 8 == 0) {
                        locations.add(new HeapLocation.RecordField(
                            site,
                            recordName,
                            "#" + (pattern.constantOffset() / 8)
                        ));
                    } else {
                        touchUnknownHeap = true;
                    }
                }
                case AllocationKind.Unknown _ -> touchUnknownHeap = true;
            }
        }

        return new ResolvedLocations(Set.copyOf(locations), touchUnknownHeap || pattern.unresolved());
    }

    private enum AddressKind { ARRAY_LENGTH, RECORD_FIELD, OTHER }

    private record AddressPattern(
        IRExpr base,
        AddressKind kind,
        long constantOffset,
        boolean directBase,
        boolean unresolved
    ) {
        static AddressPattern parse(IRExpr address) {
            return switch (address) {
                case IRBinOp(var opType, var base, IRConst(long value))
                    when opType == OpType.SUB && value == 8 ->
                    new AddressPattern(base, AddressKind.ARRAY_LENGTH, -8, false, false);
                case IRBinOp(var opType, var base, IRConst(long value)) when opType == OpType.ADD ->
                    new AddressPattern(base, AddressKind.RECORD_FIELD, value, false, false);
                case IRBinOp(var opType, IRConst(long value), var base) when opType == OpType.ADD ->
                    new AddressPattern(base, AddressKind.RECORD_FIELD, value, false, false);
                case IRTemp _, IRGet _ -> new AddressPattern(address, AddressKind.RECORD_FIELD, 0, true, false);
                case IRBinOp(var opType, var base, _) when opType == OpType.ADD ->
                    new AddressPattern(base, AddressKind.OTHER, 0, false, false);
                default -> new AddressPattern(address, AddressKind.OTHER, 0, false, true);
            };
        }
    }

    private record ResolvedLocations(Set<HeapLocation> locations, boolean touchUnknownHeap) {}
}
