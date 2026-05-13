package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;

/// A node in the interference graph. Either an abstract temporary
/// ([TempNode]) that needs to be colored, or a physical register
/// ([RegNode]) that is pre-colored.
public sealed interface Node permits Node.TempNode, Node.RegNode {

    /// True if this node already has a fixed physical-register assignment
    /// (i.e. is pre-colored). Pre-colored nodes are never simplified or
    /// spilled, and are only coalesced with non-pre-colored nodes.
    boolean isPrecolored();

    /// Abstract temporary; must be colored by the allocator.
    record TempNode(String name) implements Node {
        @Override public boolean isPrecolored() { return false; }
        @Override public String toString() { return name; }
    }

    /// Physical register; pre-colored.
    record RegNode(X86Register reg) implements Node {
        @Override public boolean isPrecolored() { return true; }
        @Override public String toString() { return "$" + reg.name(); }
    }

    /// Build a node for an abstract temporary.
    static Node of(Operand.Temp t) { return new TempNode(t.name()); }

    /// Build a node for a physical register.
    static Node of(X86Register r) { return new RegNode(r); }
}
