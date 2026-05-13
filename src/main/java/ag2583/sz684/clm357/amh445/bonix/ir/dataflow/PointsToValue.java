package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/// Abstract pointer values tracked by the points-to analysis.
public sealed interface PointsToValue permits PointsToValue.Null, PointsToValue.Unknown, PointsToValue.Locations {

    static PointsToValue union(PointsToValue left, PointsToValue right) {
        if (left.equals(right)) return left;
        if (left instanceof Unknown || right instanceof Unknown) return new Unknown();
        if (left instanceof Null && right instanceof Null) return new Null();
        if (left instanceof Locations(var leftSites) && right instanceof Locations(var rightSites)) {
            var merged = new LinkedHashSet<>(leftSites);
            merged.addAll(rightSites);
            return new Locations(merged);
        }
        return new Unknown();
    }

    record Null() implements PointsToValue {}

    record Unknown() implements PointsToValue {}

    record Locations(Set<AllocationSite> sites) implements PointsToValue {
        public Locations {
            Objects.requireNonNull(sites);
            sites = Set.copyOf(sites);
        }
    }
}
