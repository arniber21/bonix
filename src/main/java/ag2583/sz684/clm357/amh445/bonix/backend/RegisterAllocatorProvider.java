package ag2583.sz684.clm357.amh445.bonix.backend;

/// Strategy hook for selecting a register allocator. Each provider
/// describes a single allocator ([SpillAllRegAlloc],
/// [ag2583.sz684.clm357.amh445.bonix.backend.regalloc.GraphColoringRegAlloc],
/// future linear-scan, etc.) and produces a fresh instance on demand.
///
/// Providers are looked up by short name through [RegisterAllocators]
/// — the registry that drives both the system-property A/B switch and,
/// later, the `--report-opts` / `-O<opt>` CLI surface area for PA6.
public interface RegisterAllocatorProvider {

    /// Stable short identifier (matches `-Oreg`, `-Omc`, system property
    /// values, etc.). Lower-case ASCII, no spaces.
    String name();

    /// One-line human-readable description for diagnostics and
    /// `--report-opts`-style listings.
    String description();

    /// Construct a fresh allocator instance. Implementations should be
    /// cheap to call — typically just `new ...()`.
    RegAlloc create();
}
