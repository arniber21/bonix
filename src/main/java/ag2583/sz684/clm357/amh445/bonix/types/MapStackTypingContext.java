package ag2583.sz684.clm357.amh445.bonix.types;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.graalvm.collections.Pair;

/// Implementation of a Typing Context as a mutable stack of maps.
public class MapStackTypingContext implements TypingContext {

    /// Invariant: stack.size() >= 1 === !stack.isEmpty()
    private final Deque<Map<String, Type>> stack;

    /// Record name → ordered field schema. Records inhabit a single global namespace.
    private final Map<String, List<Pair<String, Type>>> records;

    public MapStackTypingContext() {
        stack = new LinkedList<>();
        stack.addLast(new HashMap<>());
        records = new HashMap<>();
    }

    @Override
    public Maybe<Type> lookup(String name) {
        return stack.reversed().stream().map(scope -> scope.get(name))
            .filter(Objects::nonNull).findFirst().map(Maybe::some)
            .orElse(Maybe.none());
    }

    @Override
    public List<Maybe<Type>> lookupAll(String... names) {
        return Arrays.stream(names).map(this::lookup).toList();
    }

    @Override
    public boolean isDefined(String name) {
        return stack.stream().anyMatch(scope -> scope.containsKey(name));
    }

    @Override
    public boolean isDefinedInCurrentScope(String name) {
        assert !stack.isEmpty();
        return stack.peekLast().containsKey(name);
    }

    @Override
    public void bind(String name, Type type) {
        assert !stack.isEmpty();
        stack.peekLast().putIfAbsent(name, type);
    }

    @Override
    public TypingContext enterScope() {
        stack.addLast(new HashMap<>());
        return this;
    }

    @Override
    public TypingContext leaveScope() {
        if (stack.size() > 1) {
            stack.removeLast();
        }
        return this;
    }

    @Override
    public void defineRecord(String name, List<Pair<String, Type>> fields) {
        records.put(name, fields);
    }

    @Override
    public boolean isRecordDefined(String name) {
        return records.containsKey(name);
    }

    @Override
    public Maybe<List<Pair<String, Type>>> recordFields(String name) {
        List<Pair<String, Type>> fs = records.get(name);
        return fs == null ? Maybe.none() : Maybe.some(fs);
    }

    @Override
    public Map<String, List<Pair<String, Type>>> getAllRecords() {
        return Collections.unmodifiableMap(records);
    }
}
