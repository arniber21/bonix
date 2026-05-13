package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.backend.Pattern.Tile;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static ag2583.sz684.clm357.amh445.bonix.backend.TileContext.collectTemps;

/// Optimal instruction selector using bottom-up dynamic programming.
///
/// For each IR node, tries every tile in the catalogue. If a tile's pattern
/// matches, computes `tile_cost + sum(optimal cost of each hole)`. The
/// minimum-cost tile wins. Emission is a top-down pass that calls each
/// winning tile's emitter with the hole operands from recursive emission.
///
/// The DP tiler is agnostic to what instructions the tiles emit — it only
/// sees patterns, costs, and holes. All x86 knowledge lives in [Tiles].
public final class DPTiler implements Tiler {

    private static final String MULTI_RET_PTR = "__tile_retptr";

    private final TileContext ctx = new TileContext();
    private final List<Tile> tiles = Tiles.all(ctx);
    private final List<Tile> seqTiles = tiles.stream()
        .filter(tile -> tile.pattern() instanceof Pattern.MatchSeq)
        .toList();

    /// Memoized optimal tiling for each expression node.
    /// `Maybe.none()` means "tried all tiles, none matched."
    private final Map<IRExpr, Maybe<TilingChoice>> memo = new HashMap<>();

    private record TilingChoice(Tile tile, List<IRExpr> holes, int totalCost) {}
    private record SeqChoice(Tile tile, IRSeq seq, List<IRExpr> holes, int consumed, int totalCost) {}

    @Override
    public Map<String, List<Instruction>> tile(IRCompUnit compUnit) {
        Map<String, List<Instruction>> result = new LinkedHashMap<>();
        for (var entry : compUnit.functions().entrySet()) {
            ctx.reset();
            memo.clear();
            result.put(entry.getKey(), tileFunction(entry.getValue()));
        }
        return result;
    }

    private List<Instruction> tileFunction(IRFuncDecl func) {
        var instrs = new ArrayList<Instruction>();

        int nArgs = countArgs(func.body());
        int nReturns = countReturns(func.body());
        int argShift = nReturns > 2 ? 1 : 0;

        // Register-passed parameters (multi-ret pointer + first 6 - argShift
        // arguments) form a parallel copy from incoming arg regs into temps.
        // Emitting them as a single `ParCopy` preserves the simultaneous-read
        // semantics through the register allocator, which lowers it with
        // cycle-safe `xchg` if coloring permutes the parameter registers.
        var pairs = new ArrayList<Instruction.ParCopy.Pair>();
        if (argShift > 0) {
            pairs.add(new Instruction.ParCopy.Pair(
                new Operand.Temp(MULTI_RET_PTR),
                new Operand.Reg(X86Register.ARG_REGS.get(0))));
        }
        for (int i = 0; i < Math.min(nArgs, 6 - argShift); i++) {
            pairs.add(new Instruction.ParCopy.Pair(
                new Operand.Temp("_ARG" + (i + 1)),
                new Operand.Reg(X86Register.ARG_REGS.get(i + argShift))));
        }
        if (!pairs.isEmpty()) instrs.add(new Instruction.ParCopy(pairs));

        // Stack-passed parameters are independent memory loads, not a
        // parallel copy — each reads from a distinct stack slot. Emit
        // as plain `Mov`s.
        for (int i = Math.max(0, 6 - argShift); i < nArgs; i++) {
            instrs.add(new Instruction.Mov(
                new Operand.Temp("_ARG" + (i + 1)),
                new Operand.Mem(new Operand.Reg(X86Register.RBP),
                    16 + 8 * (i - (6 - argShift)))
            ));
        }

        tileStmt(func.body(), instrs);
        return instrs;
    }

    /// Computes the optimal tiling for `expr` and memoizes it.
    private Maybe<TilingChoice> dpExpr(IRExpr expr) {
        var cached = Maybe.from(memo.get(expr));
        if(cached instanceof Maybes.Some(var val))
            return val;

        Maybe<TilingChoice> best = Maybe.none();

        for (Tile tile : tiles) {
            var matchResult = Pattern.match(tile.pattern(), expr);
            if (!(matchResult instanceof Maybes.Some<List<IRExpr>>(var holes))) continue;

            int totalCost = tile.cost().applyAsInt(expr);
            boolean valid = true;
            for (IRExpr hole : holes) {
                if (dpExpr(hole) instanceof Maybes.Some<TilingChoice>(var holeTiling)) {
                    totalCost += holeTiling.totalCost;
                } else {
                    valid = false;
                    break;
                }
            }
            if (!valid) continue;

            int finalCost = totalCost;
            boolean better = switch (best) {
                case Maybes.Some<TilingChoice>(var prev) -> finalCost < prev.totalCost;
                case Maybes.None<TilingChoice> _ -> true;
            };
            if (better) {
                best = Maybe.some(new TilingChoice(tile, holes, finalCost));
            }
        }

        memo.put(expr, best);
        return best;
    }

    /// Emits instructions for `expr` using its DP-optimal tile.
    private Pattern.TileResult emitExpr(IRExpr expr) {
        if (expr instanceof IRMem mem) {
            return tileMemLoad(mem);
        }
        var choice = dpExpr(expr).orElseThrow(
            () -> new IllegalStateException("No tile matched expression: " + expr));
        return emitWithTile(choice.tile, expr, choice.holes);
    }

    /// Recursively emits each hole, then invokes the tile's emitter,
    /// prepending hole instructions.
    private Pattern.TileResult emitWithTile(Tile tile, IRNode node, List<IRExpr> holes) {
        var preInstrs = new ArrayList<Instruction>();
        var holeOperands = new ArrayList<Operand>();
        for (IRExpr hole : holes) {
            var result = emitExpr(hole);
            preInstrs.addAll(result.instructions());
            holeOperands.add(result.result().orElseThrow(
                () -> new IllegalStateException("Expression tile returned no operand")));
        }
        var emitted = tile.emit().emit(node, holeOperands);
        var combined = new ArrayList<Instruction>(preInstrs.size() + emitted.instructions().size());
        combined.addAll(preInstrs);
        combined.addAll(emitted.instructions());
        return new Pattern.TileResult(combined, emitted.result());
    }

    private void tileStmt(IRStmt stmt, List<Instruction> instrs) {
        switch (stmt) {
            case IRSeq seq -> tileSeq(seq.stmts(), instrs);
            case IRMove move when move.target() instanceof IRMem mem -> tileMoveToMem(mem, move.source(), instrs);
            case IRCallStmt call -> tileCallStmt(call, instrs);
            case IRReturn ret -> tileReturn(ret, instrs);
            case IRSet _ -> throw new UnsupportedOperationException("IRSet SSA shadow variables are not supported by the tiler");
            default -> {
                var result = dpStmt(stmt);
                instrs.addAll(result.instructions());
            }
        }
    }

    private void tileSeq(List<IRStmt> stmts, List<Instruction> instrs) {
        int i = 0;
        while (i < stmts.size()) {
            var choice = bestSeqChoice(stmts, i);
            if (choice.isPresent()) {
                var match = choice.orElseThrow(IllegalStateException::new);
                instrs.addAll(emitWithTile(match.tile(), match.seq(), match.holes()).instructions());
                i += match.consumed();
                continue;
            }
            tileStmt(stmts.get(i), instrs);
            i++;
        }
    }

    private Maybe<SeqChoice> bestSeqChoice(List<IRStmt> stmts, int start) {
        Maybe<SeqChoice> best = Maybe.none();

        for (Tile tile : seqTiles) {
            var pattern = (Pattern.MatchSeq) tile.pattern();
            int len = pattern.stmts().size();
            if (start + len > stmts.size()) continue;

            var seq = new IRSeq(stmts.subList(start, start + len));
            var match = Pattern.match(tile.pattern(), seq);
            if (!(match instanceof Maybes.Some<List<IRExpr>>(var holes))) continue;

            int totalCost = tile.cost().applyAsInt(seq);
            boolean valid = true;
            for (IRExpr hole : holes) {
                if (dpExpr(hole) instanceof Maybes.Some<TilingChoice>(var holeTiling)) {
                    totalCost += holeTiling.totalCost;
                } else {
                    valid = false;
                    break;
                }
            }
            if (!valid) continue;

            int finalCost = totalCost;
            boolean better = switch (best) {
                case Maybes.Some<SeqChoice>(var prev) -> finalCost < prev.totalCost();
                case Maybes.None<SeqChoice> _ -> true;
            };
            if (better) {
                best = Maybe.some(new SeqChoice(tile, seq, holes, len, finalCost));
            }
        }

        return best;
    }

    private Pattern.TileResult tileMemLoad(IRMem mem) {
        var mode = Tiles.decomposeAddress(mem.expr());
        var instrs = new ArrayList<Instruction>();
        var memOp = buildMemOperand(mode, instrs);
        var t = ctx.freshTemp();
        instrs.add(new Instruction.Mov(t, memOp));
        return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
    }

    private Operand.Mem buildMemOperand(Tiles.AddressMode mode, List<Instruction> instrs) {
        var baseResult = emitExpr(mode.base());
        instrs.addAll(baseResult.instructions());
        var baseOp = ctx.ensureNonImmediate(
            baseResult.result().orElseThrow(
                () -> new IllegalStateException("base tile returned no operand")),
            instrs);

        if (mode.hasIndex()) {
            var idxExpr = mode.index().orElseThrow(
                () -> new IllegalStateException("hasIndex but no index expr"));
            var idxResult = emitExpr(idxExpr);
            instrs.addAll(idxResult.instructions());
            var idxOp = ctx.ensureNonImmediate(
                idxResult.result().orElseThrow(
                    () -> new IllegalStateException("index tile returned no operand")),
                instrs);
            return new Operand.Mem(
                Maybe.some(baseOp), Maybe.some(idxOp),
                Operand.Scale.fromInt(mode.scale()), mode.displacement());
        }

        return mode.displacement() == 0
            ? new Operand.Mem(baseOp)
            : new Operand.Mem(baseOp, mode.displacement());
    }

    private void tileMoveToMem(IRMem mem, IRExpr source, List<Instruction> instrs) {
        var mode = Tiles.decomposeAddress(mem.expr());
        var memOp = buildMemOperand(mode, instrs);
        var srcResult = emitExpr(source);
        instrs.addAll(srcResult.instructions());
        var src = srcResult.result().orElseThrow(
            () -> new IllegalStateException("source tile returned no operand"));
        if (src instanceof Operand.Label || src instanceof Operand.Mem) {
            src = ctx.ensureTemp(src, instrs);
        }
        instrs.add(new Instruction.Mov(memOp, src));
    }

    /// Finds the best tile for a statement node and emits it.
    private Pattern.TileResult dpStmt(IRStmt stmt) {
        Maybe<Pattern.TileResult> best = Maybe.none();
        int bestCost = Integer.MAX_VALUE;

        for (Tile tile : tiles) {
            if (!(Pattern.match(tile.pattern(), stmt)
                instanceof Maybes.Some<List<IRExpr>>(var holes))) continue;

            int totalCost = tile.cost().applyAsInt(stmt);
            boolean valid = true;
            for (IRExpr hole : holes) {
                if (dpExpr(hole) instanceof Maybes.Some<TilingChoice>(var holeTiling)) {
                    totalCost += holeTiling.totalCost;
                } else {
                    valid = false;
                    break;
                }
            }
            if (!valid) continue;

            if (totalCost < bestCost) {
                bestCost = totalCost;
                best = Maybe.some(emitWithTile(tile, stmt, holes));
            }
        }

        return best.orElseThrow(
            () -> new IllegalStateException("No tile matched statement: " + stmt));
    }

    private void tileCallStmt(IRCallStmt call, List<Instruction> instrs) {
        var argRegs = X86Register.ARG_REGS;
        int nReturns = (int) call.nReturns();
        int nArgs = call.args().size();
        boolean hasMultiRet = nReturns > 2;

        List<Pattern.TileResult> argResults = new ArrayList<>();
        for (IRExpr arg : call.args()) {
            argResults.add(emitExpr(arg));
        }
        for (var ar : argResults) instrs.addAll(ar.instructions());

        Maybe<Operand.Temp> retBuf = Maybe.none();
        if (hasMultiRet) {
            int bufSize = (nReturns - 2) * 8;
            if (bufSize % 16 != 0) bufSize = ((bufSize / 16) + 1) * 16;
            instrs.add(new Instruction.Op(
                OpCode.SUB, List.of(new Operand.Reg(X86Register.RSP), new Operand.Imm(bufSize)),
                List.of(), List.of()
            ));
            var buf = ctx.freshTemp();
            retBuf = Maybe.some(buf);
            instrs.add(new Instruction.Mov(buf, new Operand.Reg(X86Register.RSP)));
        }

        int totalArgs = nArgs + (hasMultiRet ? 1 : 0);
        int stackArgs = Math.max(0, totalArgs - 6);
        if (stackArgs % 2 != 0) {
            instrs.add(new Instruction.Op(
                OpCode.SUB, List.of(new Operand.Reg(X86Register.RSP), new Operand.Imm(8)),
                List.of(), List.of()
            ));
        }
        for (int logIdx = totalArgs - 1; logIdx >= 6; logIdx--) {
            Operand argOp;
            if (hasMultiRet && logIdx == 0) {
                argOp = retBuf.orElseThrow(
                    () -> new IllegalStateException("retBuf missing for multi-return"));
            } else {
                int realIdx = hasMultiRet ? logIdx - 1 : logIdx;
                argOp = ctx.ensureNonImmediate(
                    argResults.get(realIdx).result().orElseThrow(
                        () -> new IllegalStateException("arg tile returned no operand")),
                    instrs);
            }
            instrs.add(new Instruction.Op(
                OpCode.PUSH, List.of(argOp),
                List.of(), collectTemps(argOp)
            ));
        }

        // Call-site argument-register loads form a parallel copy: each
        // ARG_REG is written from one source value, and all sources are
        // semantically read before any ARG_REG is written. Emitting as a
        // single `ParCopy` lets the register allocator break cycles with
        // `xchg` if coloring causes one source to alias another's
        // destination register.
        var argCopyPairs = new ArrayList<Instruction.ParCopy.Pair>();
        for (int logIdx = 0; logIdx < Math.min(totalArgs, 6); logIdx++) {
            Operand argOp;
            if (hasMultiRet && logIdx == 0) {
                argOp = retBuf.orElseThrow(
                    () -> new IllegalStateException("retBuf missing for multi-return"));
            } else {
                int realIdx = hasMultiRet ? logIdx - 1 : logIdx;
                argOp = argResults.get(realIdx).result().orElseThrow(
                    () -> new IllegalStateException("arg tile returned no operand"));
            }
            argCopyPairs.add(new Instruction.ParCopy.Pair(
                new Operand.Reg(argRegs.get(logIdx)), argOp));
        }
        if (!argCopyPairs.isEmpty()) instrs.add(new Instruction.ParCopy(argCopyPairs));

        Operand target;
        if (call.target() instanceof IRName(String name)) {
            target = new Operand.Label(name);
        } else {
            var targetResult = emitExpr(call.target());
            instrs.addAll(targetResult.instructions());
            target = targetResult.result().orElseThrow(
                () -> new IllegalStateException("call target tile returned no operand"));
        }
        instrs.add(new Instruction.Jump(OpCode.CALL, target, List.of()));

        int stackCleanup = stackArgs * 8 + (stackArgs % 2 != 0 ? 8 : 0);
        if (stackCleanup > 0) {
            instrs.add(new Instruction.Op(
                OpCode.ADD, List.of(new Operand.Reg(X86Register.RSP), new Operand.Imm(stackCleanup)),
                List.of(), List.of()
            ));
        }

        if (nReturns >= 1) {
            instrs.add(new Instruction.Mov(
                new Operand.Temp("_RV1"),
                new Operand.Reg(X86Register.RAX)
            ));
        }
        if (nReturns >= 2) {
            instrs.add(new Instruction.Mov(
                new Operand.Temp("_RV2"),
                new Operand.Reg(X86Register.RDX)
            ));
        }
        if (hasMultiRet) {
            for (int i = 3; i <= nReturns; i++) {
                instrs.add(new Instruction.Mov(
                    new Operand.Temp("_RV" + i),
                    new Operand.Mem(new Operand.Reg(X86Register.RSP), (i - 3) * 8)
                ));
            }
            int bufSize = (nReturns - 2) * 8;
            if (bufSize % 16 != 0) bufSize = ((bufSize / 16) + 1) * 16;
            instrs.add(new Instruction.Op(
                OpCode.ADD, List.of(new Operand.Reg(X86Register.RSP), new Operand.Imm(bufSize)),
                List.of(), List.of()
            ));
        }
    }

    private void tileReturn(IRReturn ret, List<Instruction> instrs) {
        List<IRExpr> rets = ret.rets();

        List<Pattern.TileResult> retResults = new ArrayList<>();
        for (IRExpr r : rets) retResults.add(emitExpr(r));
        for (var rr : retResults) instrs.addAll(rr.instructions());

        for (int i = 2; i < rets.size(); i++) {
            var src = retResults.get(i).result().orElseThrow(
                () -> new IllegalStateException("return tile returned no operand"));
            var dst = new Operand.Mem(
                new Operand.Temp(MULTI_RET_PTR), (i - 2) * 8
            );
            instrs.add(new Instruction.Mov(dst, src));
        }

        if (rets.size() >= 2) {
            instrs.add(new Instruction.Mov(
                new Operand.Reg(X86Register.RDX),
                retResults.get(1).result().orElseThrow(
                    () -> new IllegalStateException("return tile returned no operand"))));
        }
        if (!rets.isEmpty()) {
            instrs.add(new Instruction.Mov(
                new Operand.Reg(X86Register.RAX),
                retResults.get(0).result().orElseThrow(
                    () -> new IllegalStateException("return tile returned no operand"))));
        }

        instrs.add(new Instruction.Op(OpCode.LEAVE, List.of(), List.of(), List.of()));
        instrs.add(new Instruction.Op(OpCode.RET, List.of(), List.of(), List.of()));
    }

    private int countArgs(IRStmt body) {
        return countArgsInStmt(body, 0);
    }

    private int countArgsInStmt(IRStmt stmt, int max) {
        return switch (stmt) {
            case IRSeq seq -> {
                int m = max;
                for (IRStmt s : seq.stmts()) m = countArgsInStmt(s, m);
                yield m;
            }
            case IRMove move -> Math.max(countArgsInExpr(move.target(), max), countArgsInExpr(move.source(), max));
            case IRCJump cj -> countArgsInExpr(cj.cond(), max);
            case IRCallStmt call -> {
                int m = countArgsInExpr(call.target(), max);
                for (IRExpr arg : call.args()) m = countArgsInExpr(arg, m);
                yield m;
            }
            case IRReturn ret -> {
                int m = max;
                for (IRExpr r : ret.rets()) m = countArgsInExpr(r, m);
                yield m;
            }
            case IRExp exp -> countArgsInExpr(exp.expr(), max);
            case IRSet set -> countArgsInExpr(set.value(), max);
            case IRLabel _, IRJump _, IRPhi _ -> max;
        };
    }

    private int countArgsInExpr(IRExpr expr, int max) {
        return switch (expr) {
            case IRTemp(String name) -> {
                if (name.startsWith("_ARG")) {
                    // Only count canonical _ARGn temps (suffix is purely digits).
                    // Inliner-renamed temps like _ARG1_inl0 are internal variables,
                    // not arguments of the surrounding function — skip them.
                    String rest = name.substring(4);
                    if (!rest.isEmpty() && rest.chars().allMatch(Character::isDigit)) {
                        yield Math.max(max, Integer.parseInt(rest));
                    }
                }
                yield max;
            }
            case IRBinOp bin -> Math.max(countArgsInExpr(bin.left(), max), countArgsInExpr(bin.right(), max));
            case IRMem mem -> countArgsInExpr(mem.expr(), max);
            case IRCall call -> {
                int m = countArgsInExpr(call.target(), max);
                for (IRExpr arg : call.args()) m = countArgsInExpr(arg, m);
                yield m;
            }
            case IRESeq eseq -> Math.max(countArgsInStmt(eseq.stmt(), max), countArgsInExpr(eseq.expr(), max));
            case IRConst _, IRName _, IRUndef _ -> max;
            case IRGet _ -> max;
        };
    }

    private int countReturns(IRStmt body) {
        return countReturnsInStmt(body, 0);
    }

    private int countReturnsInStmt(IRStmt stmt, int max) {
        return switch (stmt) {
            case IRSeq seq -> {
                int m = max;
                for (IRStmt s : seq.stmts()) m = countReturnsInStmt(s, m);
                yield m;
            }
            case IRMove move -> Math.max(countReturnsInExpr(move.target(), max), countReturnsInExpr(move.source(), max));
            case IRReturn ret -> Math.max(max, ret.rets().size());
            case IRCJump cj -> countReturnsInExpr(cj.cond(), max);
            case IRCallStmt call -> {
                int m = countReturnsInExpr(call.target(), max);
                for (IRExpr arg : call.args()) m = countReturnsInExpr(arg, m);
                yield m;
            }
            case IRExp exp -> countReturnsInExpr(exp.expr(), max);
            case IRSet set -> countReturnsInExpr(set.value(), max);
            case IRLabel _, IRJump _, IRPhi _ -> max;
        };
    }

    private int countReturnsInExpr(IRExpr expr, int max) {
        return switch (expr) {
            case IRBinOp bin -> Math.max(countReturnsInExpr(bin.left(), max), countReturnsInExpr(bin.right(), max));
            case IRMem mem -> countReturnsInExpr(mem.expr(), max);
            case IRCall call -> {
                int m = countReturnsInExpr(call.target(), max);
                for (IRExpr arg : call.args()) m = countReturnsInExpr(arg, m);
                yield m;
            }
            case IRESeq eseq -> Math.max(countReturnsInStmt(eseq.stmt(), max), countReturnsInExpr(eseq.expr(), max));
            case IRTemp _, IRConst _, IRName _, IRUndef _ -> max;
            case IRGet _ -> max;
        };
    }
}
