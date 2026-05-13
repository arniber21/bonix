package ag2583.sz684.clm357.amh445.bonix.optimization;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/// Per-function sibling tail-call facts shared across optimization passes.
///
/// Populated by [SiblingTailCallPass] (runs in the `post-loop-cleanup` phase)
/// and consulted by [DirectTailCallElimPass] (machine phase) so the machine
/// pass can skip its independent tail-position derivation for calls that have
/// already been verified at the IR level.
///
/// A call from `callerName` to `calleeName` is a confirmed sibling tail call
/// when every path between the `IRCallStmt` and the block's `IRReturn` is a
/// side-effect-free temp-to-temp move of `_RV` descendants — the same
/// condition [DirectTailCallElimPass] derives from the instruction stream.
///
/// Keyed by caller function name; values are the set of callee names that
/// appear in tail position within that function.
public final class SiblingTailCallFacts {

    private static volatile Map<String, Set<String>> facts = Map.of();

    private SiblingTailCallFacts() {}

    /// Records confirmed sibling tail-call targets for [callerName].
    public static void record(String callerName, Set<String> callees) {
        if (!callees.isEmpty()) {
            Map<String, Set<String>> next = new ConcurrentHashMap<>(facts);
            next.put(callerName, Set.copyOf(callees));
            facts = Map.copyOf(next);
        }
    }

    public static void clear() {
        facts = Map.of();
    }

    /// Returns true when the call from [callerName] to [calleeName] has been
    /// confirmed by [SiblingTailCallPass] to be a sibling tail call.
    public static boolean isConfirmed(String callerName, String calleeName) {
        Set<String> callees = facts.get(callerName);
        return callees != null && callees.contains(calleeName);
    }

    public static Map<String, Set<String>> snapshot() {
        return facts;
    }
}
