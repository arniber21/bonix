package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Dominator tree and dominance frontiers for a [CFG].
///
/// Uses the iterative algorithm from Cooper, Harvey, and Kennedy (2001).
/// For each block, computes:
/// - `idom(n)`: the immediate dominator
/// - `children(n)`: blocks immediately dominated by n
/// - `domFrontier(n)`: the dominance frontier — join points needing φ-functions
///   for variables defined in n
public final class DominatorTree {

    private final Map<String, String> idom;
    private final Map<String, Set<String>> children;
    private final Map<String, Set<String>> domFrontier;

    private DominatorTree(Map<String, String> idom, Map<String, Set<String>> children,
                          Map<String, Set<String>> domFrontier) {
        this.idom = idom;
        this.children = children;
        this.domFrontier = domFrontier;
    }

    /// Immediate dominator of `label`. [Maybe.none()] for unlisted blocks.
    public Maybe<String> idom(String label) { return Maybe.from(idom.get(label)); }

    /// Children in the dominator tree (blocks immediately dominated).
    public Set<String> children(String label) { return children.getOrDefault(label, Set.of()); }

    /// Dominance frontier of `label`.
    public Set<String> domFrontier(String label) { return domFrontier.getOrDefault(label, Set.of()); }

    /// All block labels in the dominator tree.
    public Set<String> allBlocks() { return idom.keySet(); }

    /// Returns true if `a` dominates `b` (i.e. `a` is on every path from entry to `b`).
    public boolean dominates(String a, String b) {
        String cursor = b;
        while (true) {
            if (cursor.equals(a)) return true;
            String parent = idom.get(cursor);
            if (parent == null || parent.equals(cursor)) return false;
            cursor = parent;
        }
    }

    /// Compute the dominator tree for the given CFG using iterative fixpoint.
    public static DominatorTree compute(CFG cfg) {
        List<String> rpo = cfg.reversePostOrder();
        Map<String, Integer> rpoIndex = new LinkedHashMap<>();
        for (int i = 0; i < rpo.size(); i++) rpoIndex.put(rpo.get(i), i);

        String entryLabel = cfg.entry().label();
        Map<String, String> idom = new LinkedHashMap<>();
        idom.put(entryLabel, entryLabel);

        boolean changed = true;
        while (changed) {
            changed = false;
            for (String b : rpo) {
                if (b.equals(entryLabel)) continue;

                // Find first processed predecessor as initial idom candidate
                Maybe<String> newIdom = Maybe.none();
                for (String p : cfg.predecessors(b)) {
                    if (!idom.containsKey(p)) continue;
                    newIdom = newIdom
                        .then(current -> intersect(current, p, idom, rpoIndex))
                        .orElseMaybe(() -> Maybe.some(p));
                }

                String candidate = newIdom.orElse(entryLabel);
                if (!candidate.equals(idom.get(b))) {
                    idom.put(b, candidate);
                    changed = true;
                }
            }
        }

        Map<String, Set<String>> children = buildChildrenMap(rpo, idom);
        Map<String, Set<String>> df = buildDominanceFrontiers(rpo, cfg, idom, entryLabel);

        return new DominatorTree(idom, children, df);
    }

    private static Map<String, Set<String>> buildChildrenMap(List<String> rpo, Map<String, String> idom) {
        Map<String, Set<String>> children = new LinkedHashMap<>();
        for (String b : rpo) children.put(b, new LinkedHashSet<>());
        for (var e : idom.entrySet()) {
            if (!e.getKey().equals(e.getValue())) {
                children.computeIfAbsent(e.getValue(), _ -> new LinkedHashSet<>()).add(e.getKey());
            }
        }
        return children;
    }

    private static Map<String, Set<String>> buildDominanceFrontiers(
            List<String> rpo, CFG cfg, Map<String, String> idom, String entryLabel) {
        Map<String, Set<String>> df = new LinkedHashMap<>();
        for (String b : rpo) df.put(b, new LinkedHashSet<>());

        for (String b : rpo) {
            var preds = cfg.predecessors(b);
            if (preds.size() >= 2) {
                for (String p : preds) {
                    String runner = p;
                    while (!runner.equals(idom.getOrDefault(b, entryLabel))) {
                        df.computeIfAbsent(runner, _ -> new LinkedHashSet<>()).add(b);
                        String parent = idom.get(runner);
                        if (parent == null || runner.equals(parent)) break;
                        runner = parent;
                    }
                }
            }
        }
        return df;
    }

    /// Walk up the dominator tree from two nodes until they meet.
    private static String intersect(String b1, String b2, Map<String, String> idom,
                                     Map<String, Integer> rpoIndex) {
        String f1 = b1, f2 = b2;
        while (!f1.equals(f2)) {
            while (rpoIndex.getOrDefault(f1, Integer.MAX_VALUE) > rpoIndex.getOrDefault(f2, Integer.MAX_VALUE)) {
                String parent = idom.get(f1);
                if (parent == null || parent.equals(f1)) return f2;
                f1 = parent;
            }
            while (rpoIndex.getOrDefault(f2, Integer.MAX_VALUE) > rpoIndex.getOrDefault(f1, Integer.MAX_VALUE)) {
                String parent = idom.get(f2);
                if (parent == null || parent.equals(f2)) return f1;
                f2 = parent;
            }
        }
        return f1;
    }

    /// Compute the iterated dominance frontier of a set of definition sites.
    /// Returns the set of blocks needing φ-functions for variables defined in
    /// the given blocks.
    public Set<String> iteratedDomFrontier(Set<String> defSites) {
        Set<String> idf = new LinkedHashSet<>();
        var worklist = new ArrayList<>(defSites);
        while (!worklist.isEmpty()) {
            String b = worklist.remove(worklist.size() - 1);
            for (String d : domFrontier(b)) {
                if (idf.add(d)) {
                    worklist.add(d);
                }
            }
        }
        return idf;
    }
}
