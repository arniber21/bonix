package ag2583.sz684.clm357.amh445.bonix.types;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/// Implementation of a Typing Context as a mutable stack of maps
public class MapStackTypingContext implements TypingContext {

    /// Invariant: stack.size() >= 1 === !stack.isEmpty()
    private final Deque<Map<String, Type>> stack;

    /// Creates a new MapStackTypingContext with
    public MapStackTypingContext() {
        stack = new LinkedList<>();
        stack.addLast(new HashMap<>());
    }

    private MapStackTypingContext(Deque<Map<String, Type>> stack) {
        this.stack = stack;
    }

    @Override
    public Maybe<Type> lookup(String name) {
        return stack.reversed().stream().map(scope -> scope.get(name)).filter(Objects::nonNull).findFirst().map(Maybe::some).orElse(Maybe.none());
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
    public TypingContext copy() {
        return new MapStackTypingContext(new LinkedList<>(this.stack.stream().map(HashMap::new).collect(Collectors.toList())));
    }
}
