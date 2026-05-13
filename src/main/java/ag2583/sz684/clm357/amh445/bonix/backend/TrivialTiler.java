package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.backend.Pattern.Tile;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static ag2583.sz684.clm357.amh445.bonix.backend.TileContext.collectTemps;

/// Switch-based recursive tiler. For each IR node, recursively tiles children
/// then delegates emission to reusable [Pattern.Tile] objects from [Tiles].
public final class TrivialTiler implements Tiler {

    private static final String MULTI_RET_PTR = "__tile_retptr";

    private final TileContext ctx = new TileContext();
    private final List<Tile> seqTiles = Tiles.all(ctx).stream()
        .filter(tile -> tile.pattern() instanceof Pattern.MatchSeq)
        .toList();

    private final Tile constSmallTile = Tiles.constSmall(ctx);
    private final Tile constLargeTile = Tiles.constLarge(ctx);
    private final Tile tempTile       = Tiles.temp(ctx);
    private final Tile nameTile       = Tiles.name(ctx);
    private final Tile memLoadTile    = Tiles.memLoad(ctx);

    private final Map<OpType, Tile> binopTiles = Map.ofEntries(
        Map.entry(OpType.ADD, Tiles.add(ctx)),
        Map.entry(OpType.SUB, Tiles.sub(ctx)),
        Map.entry(OpType.AND, Tiles.and_(ctx)),
        Map.entry(OpType.OR, Tiles.or_(ctx)),
        Map.entry(OpType.XOR, Tiles.xor_(ctx)),
        Map.entry(OpType.MUL, Tiles.mul(ctx)),
        Map.entry(OpType.HMUL, Tiles.hmul(ctx)),
        Map.entry(OpType.DIV, Tiles.div(ctx)),
        Map.entry(OpType.MOD, Tiles.mod(ctx)),
        Map.entry(OpType.LSHIFT, Tiles.lshift(ctx)),
        Map.entry(OpType.RSHIFT, Tiles.rshift(ctx)),
        Map.entry(OpType.ARSHIFT, Tiles.arshift(ctx)),
        Map.entry(OpType.EQ, Tiles.eq(ctx)),
        Map.entry(OpType.NEQ, Tiles.neq(ctx)),
        Map.entry(OpType.LT, Tiles.lt(ctx)),
        Map.entry(OpType.GT, Tiles.gt(ctx)),
        Map.entry(OpType.LEQ, Tiles.leq(ctx)),
        Map.entry(OpType.GEQ, Tiles.geq(ctx)),
        Map.entry(OpType.ULT, Tiles.ult(ctx))
    );

    private final Tile labelTile       = Tiles.label(ctx);
    private final Tile jumpNameTile    = Tiles.jumpName(ctx);
    private final Tile jumpAnyTile     = Tiles.jumpAny(ctx);
    private final Tile moveToTempTile  = Tiles.moveToTemp(ctx);
    private final Tile moveToMemTile   = Tiles.moveToMem(ctx);
    private final Tile expDiscardTile  = Tiles.expDiscard(ctx);
    private final Tile cjumpFallback   = Tiles.cjumpFallback(ctx);

    private final Map<OpType, Tile> cjumpTiles = Map.ofEntries(
        Map.entry(OpType.EQ, Tiles.cjumpEq(ctx)),
        Map.entry(OpType.NEQ, Tiles.cjumpNeq(ctx)),
        Map.entry(OpType.LT, Tiles.cjumpLt(ctx)),
        Map.entry(OpType.GT, Tiles.cjumpGt(ctx)),
        Map.entry(OpType.LEQ, Tiles.cjumpLeq(ctx)),
        Map.entry(OpType.GEQ, Tiles.cjumpGeq(ctx)),
        Map.entry(OpType.ULT, Tiles.cjumpUlt(ctx))
    );

    @Override
    public Map<String, List<Instruction>> tile(IRCompUnit compUnit) {
        Map<String, List<Instruction>> result = new LinkedHashMap<>();
        for (var entry : compUnit.functions().entrySet()) {
            ctx.reset();
            result.put(entry.getKey(), tileFunction(entry.getValue()));
        }
        return result;
    }

    private List<Instruction> tileFunction(IRFuncDecl func) {
        var instrs = new ArrayList<Instruction>();

        int nArgs = countArgs(func.body());
        int nReturns = countReturns(func.body());
        int argShift = nReturns > 2 ? 1 : 0;

        // Register-passed parameters → ParCopy (see DPTiler for rationale).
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

    private Pattern.TileResult tileExpr(IRExpr expr) {
        return switch (expr) {
            case IRConst c -> {
                long v = c.value();
                var tile = (v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE)
                    ? constSmallTile : constLargeTile;
                yield tile.emit().emit(c, List.of());
            }
            case IRTemp t  -> tempTile.emit().emit(t, List.of());
            case IRName n  -> nameTile.emit().emit(n, List.of());
            case IRMem m   -> tileMemLoad(m);
            case IRBinOp b -> applyTile(binopTiles.get(b.opType()), b, b.left(), b.right());
            case IRCall _  -> throw new UnsupportedOperationException("IRCall should have been lowered to IRCallStmt");
            case IRESeq _  -> throw new UnsupportedOperationException("IRESeq should have been lowered away");
            case IRGet _   -> throw new UnsupportedOperationException("IRGet SSA shadow variables are not supported by the tiler");
            case IRUndef _ -> throw new UnsupportedOperationException("IRUndef should be eliminated before tiling");
        };
    }

    /// Tile each hole expression, then invoke the tile emitter with the
    /// collected operands and prepend hole instructions.
    private Pattern.TileResult applyTile(Tile tile, IRNode node, IRExpr... holes) {
        var preInstrs = new ArrayList<Instruction>();
        var holeOperands = new ArrayList<Operand>();
        for (IRExpr hole : holes) {
            var result = tileExpr(hole);
            preInstrs.addAll(result.instructions());
            holeOperands.add(result.result().orElseThrow(
                () -> new IllegalStateException("Expression tile returned no operand")
            ));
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
            case IRLabel lbl -> {
                var result = labelTile.emit().emit(lbl, List.of());
                instrs.addAll(result.instructions());
            }
            case IRJump jmp -> {
                if (jmp.target() instanceof IRName(_)) {
                    var result = jumpNameTile.emit().emit(jmp, List.of());
                    instrs.addAll(result.instructions());
                } else {
                    var result = applyTile(jumpAnyTile, jmp, jmp.target());
                    instrs.addAll(result.instructions());
                }
            }
            case IRCJump cj -> tileCJump(cj, instrs);
            case IRMove move -> tileMove(move, instrs);
            case IRCallStmt call -> tileCallStmt(call, instrs);
            case IRReturn ret -> tileReturn(ret, instrs);
            case IRExp exp -> {
                var result = applyTile(expDiscardTile, exp, exp.expr());
                instrs.addAll(result.instructions());
            }
            case IRPhi _ -> {} // φ nodes only exist in SSA form; no-op in trivial tiler
            case IRSet _ -> throw new UnsupportedOperationException("IRSet SSA shadow variables are not supported by the tiler");
        }
    }

    private void tileSeq(List<IRStmt> stmts, List<Instruction> instrs) {
        int i = 0;
        while (i < stmts.size()) {
            var match = applySeqTile(stmts, i);
            if (match.isPresent()) {
                var tileResult = match.orElseThrow(IllegalStateException::new);
                instrs.addAll(tileResult.instructions());
                i += tileResult.consumed();
                continue;
            }
            tileStmt(stmts.get(i), instrs);
            i++;
        }
    }

    private record SeqTileResult(int consumed, List<Instruction> instructions) {}

    private Maybe<SeqTileResult> applySeqTile(List<IRStmt> stmts, int start) {
        for (Tile tile : seqTiles) {
            var pattern = (Pattern.MatchSeq) tile.pattern();
            int len = pattern.stmts().size();
            if (start + len > stmts.size()) continue;

            var seq = new IRSeq(stmts.subList(start, start + len));
            var match = Pattern.match(tile.pattern(), seq);
            if (match.isPresent()) {
                var preInstrs = new ArrayList<Instruction>();
                var holeOperands = new ArrayList<Operand>();
                for (IRExpr hole : match.orElseThrow(IllegalStateException::new)) {
                    var result = tileExpr(hole);
                    preInstrs.addAll(result.instructions());
                    holeOperands.add(result.result().orElseThrow(
                        () -> new IllegalStateException("Expression tile returned no operand")));
                }
                var emitted = tile.emit().emit(seq, holeOperands);
                var combined = new ArrayList<Instruction>(preInstrs.size() + emitted.instructions().size());
                combined.addAll(preInstrs);
                combined.addAll(emitted.instructions());
                return Maybe.some(new SeqTileResult(len, List.copyOf(combined)));
            }
        }
        return Maybe.none();
    }

    private void tileCJump(IRCJump cj, List<Instruction> instrs) {
        if (cj.cond() instanceof IRBinOp bin && isComparisonOp(bin.opType())) {
            var result = applyTile(cjumpTiles.get(bin.opType()), cj, bin.left(), bin.right());
            instrs.addAll(result.instructions());
        } else {
            var result = applyTile(cjumpFallback, cj, cj.cond());
            instrs.addAll(result.instructions());
        }
    }

    /// Tiles `MEM(addr)` by decomposing `addr` into SIB components,
    /// producing `mov t, [base + index*scale + disp]` when possible.
    private Pattern.TileResult tileMemLoad(IRMem mem) {
        var mode = Tiles.decomposeAddress(mem.expr());
        var instrs = new ArrayList<Instruction>();
        var memOp = buildMemOperand(mode, instrs);
        var t = ctx.freshTemp();
        instrs.add(new Instruction.Mov(t, memOp));
        return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
    }

    /// Builds an [Operand.Mem] from a decomposed [Tiles.AddressMode],
    /// tiling the base and optional index sub-expressions.
    private Operand.Mem buildMemOperand(Tiles.AddressMode mode, List<Instruction> instrs) {
        var baseResult = tileExpr(mode.base());
        instrs.addAll(baseResult.instructions());
        var baseOp = ctx.ensureNonImmediate(
            baseResult.result().orElseThrow(
                () -> new IllegalStateException("base tile returned no operand")),
            instrs);

        if (mode.hasIndex()) {
            var idxExpr = mode.index().orElseThrow(
                () -> new IllegalStateException("hasIndex but no index expr"));
            var idxResult = tileExpr(idxExpr);
            instrs.addAll(idxResult.instructions());
            var idxOp = ctx.ensureNonImmediate(
                idxResult.result().orElseThrow(
                    () -> new IllegalStateException("index tile returned no operand")),
                instrs);
            return new Operand.Mem(
                Maybe.some(baseOp), Maybe.some(idxOp),
                Operand.Scale.fromInt(mode.scale()), mode.displacement());
        }
        if (mode.displacement() != 0) {
            return new Operand.Mem(baseOp, mode.displacement());
        }
        return new Operand.Mem(baseOp);
    }

    private void tileMove(IRMove move, List<Instruction> instrs) {
        if (move.target() instanceof IRTemp(_)) {
            var result = applyTile(moveToTempTile, move, move.source());
            instrs.addAll(result.instructions());
        } else if (move.target() instanceof IRMem mem) {
            tileMoveToMem(mem, move.source(), instrs);
        } else {
            throw new UnsupportedOperationException("Move target must be TEMP or MEM, got: " + move.target());
        }
    }

    /// Tiles `MOVE(MEM(addr), src)` by decomposing `addr` into SIB components.
    private void tileMoveToMem(IRMem mem, IRExpr srcExpr, List<Instruction> instrs) {
        var mode = Tiles.decomposeAddress(mem.expr());
        var memOp = buildMemOperand(mode, instrs);
        var srcResult = tileExpr(srcExpr);
        instrs.addAll(srcResult.instructions());
        var src = srcResult.result().orElseThrow(
            () -> new IllegalStateException("source tile returned no operand"));
        if (src instanceof Operand.Label || src instanceof Operand.Mem) {
            src = ctx.ensureTemp(src, instrs);
        }
        instrs.add(new Instruction.Mov(memOp, src));
    }

    private void tileCallStmt(IRCallStmt call, List<Instruction> instrs) {
        var argRegs = X86Register.ARG_REGS;
        int nReturns = (int) call.nReturns();
        int nArgs = call.args().size();
        boolean hasMultiRet = nReturns > 2;

        List<Pattern.TileResult> argResults = new ArrayList<>();
        for (IRExpr arg : call.args()) {
            argResults.add(tileExpr(arg));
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

        // Call-site argument-register loads → ParCopy (see DPTiler).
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
            var targetResult = tileExpr(call.target());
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
        for (IRExpr r : rets) retResults.add(tileExpr(r));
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

    private static boolean isComparisonOp(OpType op) {
        return switch (op) {
            case EQ, NEQ, LT, GT, LEQ, GEQ, ULT -> true;
            default -> false;
        };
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
                    yield Math.max(max, Integer.parseInt(name.substring(4)));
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
