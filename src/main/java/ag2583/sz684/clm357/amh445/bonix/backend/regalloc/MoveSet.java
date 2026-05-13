package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/// Bookkeeping for the coalescing worklists in Briggs-style allocation.
///
/// Each candidate `mov` in the instruction stream is classified into one of:
/// - **worklistMoves**: candidate, not yet examined this iteration
/// - **activeMoves**: candidate but currently constrained (e.g., one side is
///   high-degree); may be re-examined later
/// - **frozenMoves**: ruled out because we chose to freeze its endpoints
/// - **constrainedMoves**: endpoints interfere — cannot coalesce
/// - **coalescedMoves**: successfully coalesced (will be elided in output)
public final class MoveSet {

    /// A coalesce-candidate move: dst and src are the two graph nodes, and
    /// `originalIndex` is the position of the corresponding [Instruction.Mov]
    /// in the instruction list (for later elision).
    public record Move(Node dst, Node src, int originalIndex) {}

    private final Set<Move> worklistMoves = new LinkedHashSet<>();
    private final Set<Move> activeMoves = new LinkedHashSet<>();
    private final Set<Move> frozenMoves = new LinkedHashSet<>();
    private final Set<Move> constrainedMoves = new LinkedHashSet<>();
    private final Set<Move> coalescedMoves = new LinkedHashSet<>();

    private final Map<Node, Set<Move>> nodeMoves = new LinkedHashMap<>();

    public void addMove(Move m) {
        if (m.dst.equals(m.src)) {
            // Trivially self-move; already redundant.
            coalescedMoves.add(m);
            return;
        }
        worklistMoves.add(m);
        nodeMoves.computeIfAbsent(m.dst, k -> new LinkedHashSet<>()).add(m);
        nodeMoves.computeIfAbsent(m.src, k -> new LinkedHashSet<>()).add(m);
    }

    public Set<Move> worklistMoves() { return worklistMoves; }
    public Set<Move> activeMoves() { return activeMoves; }
    public Set<Move> frozenMoves() { return frozenMoves; }
    public Set<Move> constrainedMoves() { return constrainedMoves; }
    public Set<Move> coalescedMoves() { return coalescedMoves; }

    /// Moves involving `n` that are still candidates (worklist or active).
    public Set<Move> movesOf(Node n) {
        Set<Move> all = nodeMoves.getOrDefault(n, Set.of());
        var live = new LinkedHashSet<Move>();
        for (Move m : all) {
            if (worklistMoves.contains(m) || activeMoves.contains(m)) live.add(m);
        }
        return live;
    }

    /// True iff `n` is involved in at least one live move.
    public boolean isMoveRelated(Node n) {
        for (Move m : nodeMoves.getOrDefault(n, Set.of())) {
            if (worklistMoves.contains(m) || activeMoves.contains(m)) return true;
        }
        return false;
    }

    public void markActive(Move m) {
        worklistMoves.remove(m);
        activeMoves.add(m);
    }

    public void enableMove(Move m) {
        if (activeMoves.remove(m)) worklistMoves.add(m);
    }

    public void markCoalesced(Move m) {
        worklistMoves.remove(m);
        activeMoves.remove(m);
        coalescedMoves.add(m);
    }

    public void markConstrained(Move m) {
        worklistMoves.remove(m);
        activeMoves.remove(m);
        constrainedMoves.add(m);
    }

    public void markFrozen(Move m) {
        worklistMoves.remove(m);
        activeMoves.remove(m);
        frozenMoves.add(m);
    }
}
