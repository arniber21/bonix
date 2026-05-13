package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import java.util.Objects;

/// Abstract heap locations used by the intraprocedural points-to analysis.
public sealed interface HeapLocation permits HeapLocation.RecordField, HeapLocation.ArrayElements,
    HeapLocation.ArrayLength, HeapLocation.UnknownHeap {

    record RecordField(AllocationSite site, String recordName, String fieldName) implements HeapLocation {
        public RecordField {
            site = Objects.requireNonNull(site);
            recordName = Objects.requireNonNull(recordName);
            fieldName = Objects.requireNonNull(fieldName);
        }
    }

    record ArrayElements(AllocationSite site) implements HeapLocation {
        public ArrayElements {
            site = Objects.requireNonNull(site);
        }
    }

    record ArrayLength(AllocationSite site) implements HeapLocation {
        public ArrayLength {
            site = Objects.requireNonNull(site);
        }
    }

    record UnknownHeap() implements HeapLocation {}
}
