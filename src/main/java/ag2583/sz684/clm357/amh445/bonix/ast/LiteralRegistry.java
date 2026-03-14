package ag2583.sz684.clm357.amh445.bonix.ast;

import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedExpression;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/// Deduplicating, ref-counted store for string and array literal constants.
/// Identical values share a single ID; entries are removed when their refcount hits zero.
public class LiteralRegistry {

    /// Canonical value key ("S:hello", "A:[...]") → assigned constant ID
    private final Map<String, String> valueToId = new HashMap<>();
    private final Map<String, TypedExpression> idToExpr = new HashMap<>();
    private final Map<String, Integer> refCount = new HashMap<>();
    private int stringCtr = 0;
    private int arrayCtr = 0;

    /// Returns existing ID if this value was already registered (bumps refcount), else assigns a new one.
    public String registerString(String value) {
        String key = "S:" + value;
        String existing = valueToId.get(key);
        if (existing != null) {
            refCount.merge(existing, 1, Integer::sum);
            return existing;
        }
        String id = "string_const" + stringCtr++;
        valueToId.put(key, id);
        refCount.put(id, 1);
        return id;
    }

    /// Same as {@link #registerString} but for array literals. Dedup key is the elements' toString.
    public String registerArray(List<TypedExpression> elements) {
        String key = "A:" + elements.toString();
        String existing = valueToId.get(key);
        if (existing != null) {
            refCount.merge(existing, 1, Integer::sum);
            return existing;
        }
        String id = "array_const" + arrayCtr++;
        valueToId.put(key, id);
        refCount.put(id, 1);
        return id;
    }

    /// Stores the actual expression for an ID. Called after record construction
    /// since the record doesn't exist yet when registerX returns the ID.
    public void updateExpression(String id, TypedExpression expr) {
        idToExpr.put(id, expr);
    }

    /// Decrements refcount; removes the entry entirely when it reaches zero.
    public void release(String id) {
        Integer count = refCount.get(id);
        if (count == null) {
            return;
        }
        if (count <= 1) {
            refCount.remove(id);
            idToExpr.remove(id);
            valueToId.values().remove(id);
        } else {
            refCount.put(id, count - 1);
        }
    }

    /// Stores a global variable's initializer expression, keyed by variable name.
    /// The variable name is used directly as the ID (no deduplication or refcounting).
    public void registerGlobal(String name, TypedExpression initializer) {
        idToExpr.put(name, initializer);
    }

    /// Unmodifiable view of all ID → expression mappings (string/array literals and global inits).
    public Map<String, TypedExpression> getAllLiterals() {
        return Collections.unmodifiableMap(idToExpr);
    }

    public int getRefCount(String id) {
        return refCount.getOrDefault(id, 0);
    }

    public boolean containsId(String id) {
        return idToExpr.containsKey(id);
    }
}
