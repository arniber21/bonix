package ag2583.sz684.clm357.amh445.bonix.optimization;

import java.util.LinkedHashSet;
import java.util.Set;

/// Describes which cached analyses remain valid after a pass runs.
public record PreservedAnalyses(boolean preserveAll, Set<String> names) {

    public PreservedAnalyses {
        names = Set.copyOf(names);
    }

    public static PreservedAnalyses all() {
        return new PreservedAnalyses(true, Set.of());
    }

    public static PreservedAnalyses none() {
        return new PreservedAnalyses(false, Set.of());
    }

    public static PreservedAnalyses of(String... names) {
        Set<String> preserved = new LinkedHashSet<>();
        for (String name : names) {
            preserved.add(name);
        }
        return new PreservedAnalyses(false, preserved);
    }

    public boolean preserves(String name) {
        return preserveAll || names.contains(name);
    }
}
