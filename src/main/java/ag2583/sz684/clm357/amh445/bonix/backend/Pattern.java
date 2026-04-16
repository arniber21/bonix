package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongPredicate;
import java.util.function.Predicate;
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
        Pattern.MatchTempBind,
        Pattern.MatchTempRef,
        Pattern.MatchName,
        Pattern.MatchBinOp,
        Pattern.MatchMem,
        Pattern.MatchMove,
        Pattern.MatchSeq,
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

    /// Matches `TEMP(name)` and binds the name to `key`.
    record MatchTempBind(String key, Predicate<String> predicate, String description) implements Pattern {}

    /// Matches `TEMP(name)` iff `name` equals the temp previously bound to `key`.
    record MatchTempRef(String key) implements Pattern {}

    /// Matches any `NAME(label)`.
    record MatchName() implements Pattern {}

    /// Matches `BINOP(op, left, right)` with the given op and child patterns.
    record MatchBinOp(IRNode.OpType op, Pattern left, Pattern right) implements Pattern {}

    /// Matches `MEM(address)` with the given address sub-pattern.
    record MatchMem(Pattern address) implements Pattern {}

    /// Matches `MOVE(target, source)`.
    record MatchMove(Pattern target, Pattern source) implements Pattern {}

    /// Matches `SEQ(stmt_1, ..., stmt_n)` with the given child statement patterns.
    record MatchSeq(List<Pattern> stmts) implements Pattern {
        public MatchSeq {
            stmts = List.copyOf(stmts);
        }
    }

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

    /// Attempts to match this pattern against `node`. Returns the list of
    /// hole sub-expressions (one per [Any] in left-to-right order) on success,
    /// or empty on failure. The DP tiler calls this to discover which tiles
    /// apply at each IR node.
    static Maybe<List<IRExpr>> match(Pattern pattern, IRNode node) {
        var holes = new ArrayList<IRExpr>();
        if (matchRec(pattern, node, holes, new HashMap<>())) {
            return Maybe.some(List.copyOf(holes));
        }
        return Maybe.none();
    }

    private static boolean matchRec(Pattern pattern, IRNode node, List<IRExpr> holes,
        Map<String, String> tempBindings) {
        return switch (pattern) {
            case Any() -> {
                if (node instanceof IRExpr e) {
                    holes.add(e);
                    yield true;
                }
                yield false;
            }
            case MatchConst() -> node instanceof IRConst;
            case MatchConstWhere(var pred, var _desc) ->
                node instanceof IRConst c && pred.test(c.value());
            case MatchTemp() -> node instanceof IRTemp;
            case MatchTempBind(var key, var pred, var _desc) -> {
                if (!(node instanceof IRTemp t) || !pred.test(t.name())) {
                    yield false;
                }
                var existing = tempBindings.get(key);
                if (existing == null) {
                    tempBindings.put(key, t.name());
                    yield true;
                }
                yield existing.equals(t.name());
            }
            case MatchTempRef(var key) ->
                node instanceof IRTemp t && t.name().equals(tempBindings.get(key));
            case MatchName() -> node instanceof IRName;
            case MatchBinOp(var op, var left, var right) ->
                node instanceof IRBinOp b && b.opType() == op
                    && matchRec(left, b.left(), holes, tempBindings)
                    && matchRec(right, b.right(), holes, tempBindings);
            case MatchMem(var addr) ->
                node instanceof IRMem m && matchRec(addr, m.expr(), holes, tempBindings);
            case MatchMove(var target, var source) ->
                node instanceof IRMove m
                    && matchRec(target, m.target(), holes, tempBindings)
                    && matchRec(source, m.source(), holes, tempBindings);
            case MatchSeq(var stmts) -> {
                if (!(node instanceof IRSeq seq) || seq.stmts().size() != stmts.size()) {
                    yield false;
                }
                boolean matched = true;
                for (int i = 0; i < stmts.size(); i++) {
                    if (!matchRec(stmts.get(i), seq.stmts().get(i), holes, tempBindings)) {
                        matched = false;
                        break;
                    }
                }
                yield matched;
            }
            case MatchCJump(var cond) ->
                node instanceof IRCJump cj && matchRec(cond, cj.cond(), holes, tempBindings);
            case MatchJump(var target) ->
                node instanceof IRJump j && matchRec(target, j.target(), holes, tempBindings);
            case MatchCallStmt(var target) ->
                node instanceof IRCallStmt c && matchRec(target, c.target(), holes, tempBindings);
            case MatchReturn() -> node instanceof IRReturn;
            case MatchLabel() -> node instanceof IRLabel;
            case MatchExp(var expr) ->
                node instanceof IRExp e && matchRec(expr, e.expr(), holes, tempBindings);
        };
    }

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
