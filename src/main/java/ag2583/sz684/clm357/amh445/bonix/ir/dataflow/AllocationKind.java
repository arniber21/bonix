package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import java.util.Objects;

/// The abstract heap shape created by an allocation site.
public sealed interface AllocationKind permits AllocationKind.Array, AllocationKind.Record, AllocationKind.Unknown {

    record Array() implements AllocationKind {}

    record Record(String recordName) implements AllocationKind {
        public Record {
            recordName = Objects.requireNonNull(recordName);
        }
    }

    record Unknown() implements AllocationKind {}
}
