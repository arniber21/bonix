package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import java.util.Objects;

/// A fresh abstract allocation identified by its enclosing function and statement site.
public record AllocationSite(String functionName, StmtSite site, AllocationKind kind) {
    public AllocationSite {
        functionName = Objects.requireNonNull(functionName);
        site = Objects.requireNonNull(site);
        kind = Objects.requireNonNull(kind);
    }
}
