package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.util.List;
import java.util.function.LongPredicate;
import java.util.function.ToIntFunction;

/// Tree patterns for optimal instruction selection via bottom-up DP tiling.
///
/// A [Pattern] describes a tree shape to match against canonical IR.
/// - Leaf patterns ([MatchConst], [MatchTemp], [MatchName]) match terminals.
/// - Composite patterns ([MatchBinOp], [MatchMem], [MatchMove], ...) match
///   a node kind and recursively match children.
/// - [Any] (wildcard) matches any subtree — a "hole" tiled independently by DP.
///
/// A [Tile] pairs a pattern with a cost heuristic and emission function.
public sealed interface Pattern permits
        Pattern.Any,
        Pattern.MatchConst,
        Pattern.MatchConstWhere,
        Pattern.MatchTemp,
        Pattern.MatchName,
        Pattern.MatchBinOp,
        Pattern.MatchMem,
        Pattern.MatchMove,
        Pattern.MatchCJump,
        Pattern.MatchJump,
        Pattern.MatchCallStmt,
        Pattern.MatchReturn,
        Pattern.MatchLabel,
        Pattern.MatchExp {

    /// Wildcard — matches any IR subtree. Each [Any] becomes a "hole"
    /// that the tiler fills recursively; its result is an [Operand]
    /// passed to the parent tile's emitter.
    record Any() implements Pattern {}

    /// Matches any `CONST(n)`. Absorbs the constant into the tile.
    record MatchConst() implements Pattern {}

    /// Matches `CONST(n)` only when `predicate.test(n)` holds.
    /// Use for constraints like "fits in 32 bits", "power of 2", etc.
    record MatchConstWhere(LongPredicate predicate, String description) implements Pattern {}

    /// Matches any `TEMP(name)`.
    record MatchTemp() implements Pattern {}

    /// Matches any `NAME(label)`.
    record MatchName() implements Pattern {}

    // ── Expression composite patterns ────────────────────────────────

    /// Matches `BINOP(op, left, right)` with the given op and child patterns.
    record MatchBinOp(IRNode.OpType op, Pattern left, Pattern right) implements Pattern {}

    /// Matches `MEM(address)` with the given address sub-pattern.
    record MatchMem(Pattern address) implements Pattern {}

    /// Matches `MOVE(target, source)`.
    record MatchMove(Pattern target, Pattern source) implements Pattern {}

    /// Matches `CJUMP(cond, trueLabel, falseLabel)`.
    record MatchCJump(Pattern cond) implements Pattern {}

    /// Matches `JUMP(target)`.
    record MatchJump(Pattern target) implements Pattern {}

    /// Matches `CALL_STMT(target, nReturns, args...)`.
    record MatchCallStmt(Pattern target) implements Pattern {}

    /// Matches `RETURN(exprs...)`.
    record MatchReturn() implements Pattern {}

    /// Matches `LABEL(name)`.
    record MatchLabel() implements Pattern {}

    /// Matches `EXP(expr)` — evaluate expression for side effects.
    record MatchExp(Pattern expr) implements Pattern {}

    /// A tile: pattern + cost heuristic + emission function.
    /// The tiler picks the minimum-cost covering via DP.
    ///
    /// @param name    debug name, e.g. `"lea_base_index_scale"`
    /// @param pattern the IR tree shape this tile covers
    /// @param cost    heuristic cost given the matched IR node
    /// @param emit    produces instructions from the matched node and
    ///                the operands from tiling each [Any] hole (left-to-right)
    record Tile(
            String name,
            Pattern pattern,
            ToIntFunction<IRNode> cost,
            TileEmitter emit
    ) {}

    @FunctionalInterface
    interface TileEmitter {
        /// Emit instructions for the matched node.
        TileResult emit(IRNode node, List<Operand> holeResults);
    }

    /// Result of emitting a tile: instructions + the operand holding
    /// the result (none for statement tiles).
    record TileResult(List<Instruction> instructions, Maybe<Operand> result) {
        /// Statement tile result (no value produced).
        public TileResult(List<Instruction> instructions) {
            this(instructions, Maybe.none());
        }
    }
}
