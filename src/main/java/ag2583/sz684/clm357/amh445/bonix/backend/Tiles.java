package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.backend.Pattern.Tile;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.ArrayList;
import java.util.List;
import static ag2583.sz684.clm357.amh445.bonix.backend.TileContext.collectTemps;

/// Tile catalogue for x86-64 instruction selection.
///
/// Each factory method takes a [TileContext] and returns a [Pattern.Tile].
/// The emitter lambda captures `ctx` for temp allocation and operand helpers.
/// [all(TileContext)] returns every tile for DP-based tiling.
public final class Tiles {

    private Tiles() {}

    /// Decomposed x86-64 SIB address: `[base + index*scale + displacement]`.
    record AddressMode(IRExpr base, Maybe<IRExpr> index, int scale, long displacement) {
        AddressMode(IRExpr base) { this(base, Maybe.none(), 1, 0); }
        AddressMode(IRExpr base, long displacement) { this(base, Maybe.none(), 1, displacement); }

        boolean hasIndex() { return index.isPresent(); }
        boolean isComplex() { return hasIndex() || displacement != 0; }

        /// Displacement fits in a signed 32-bit immediate (x86-64 requirement).
        boolean displacementFitsI32() {
            return displacement >= Integer.MIN_VALUE && displacement <= Integer.MAX_VALUE;
        }
    }

    /// Returns true if `s` is a valid x86 SIB scale factor.
    static boolean isValidScale(long s) {
        return s == 1 || s == 2 || s == 4 || s == 8;
    }

    private static boolean fitsI32(long v) {
        return v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE;
    }

    private static boolean isZero(long v) {
        return v == 0;
    }

    private static boolean isShiftImmediate(long v) {
        return v >= 0 && v <= 63;
    }

    /// Tries to extract a scaled index from `MUL(x, CONST(s))` or
    /// `MUL(CONST(s), x)` where s is a valid scale.
    private record ScaledIndex(IRExpr index, int scale) {}

    private static Maybe<ScaledIndex> tryExtractScaled(IRExpr expr) {
        if (expr instanceof IRBinOp(var op, var left, var right) && op == OpType.MUL) {
            if (right instanceof IRConst(long s) && isValidScale(s)) {
                return Maybe.some(new ScaledIndex(left, (int) s));
            }
            if (left instanceof IRConst(long s) && isValidScale(s)) {
                return Maybe.some(new ScaledIndex(right, (int) s));
            }
        }
        return Maybe.none();
    }

    /// Given two sides of an ADD, tries to identify one as a scaled index
    /// and the other as a base.
    private record BaseAndScaled(IRExpr base, IRExpr index, int scale) {}

    private static Maybe<BaseAndScaled> tryExtractScaledPair(IRExpr a, IRExpr b) {
        return tryExtractScaled(b)
            .then(s -> new BaseAndScaled(a, s.index, s.scale))
            .orElseMaybe(() -> tryExtractScaled(a)
                .then(s -> new BaseAndScaled(b, s.index, s.scale)));
    }

    /// Decomposes an IR address expression into x86-64 SIB components.
    ///
    /// Recognized patterns (handles both commutative orderings):
    /// - `ADD(ADD(base, MUL(idx, CONST(s))), CONST(d))` → full SIB
    /// - `ADD(base, MUL(idx, CONST(s)))` → base + index*scale
    /// - `ADD(base, CONST(d))` → base + displacement
    /// - `SUB(base, CONST(d))` → base + (-d) displacement
    /// - fallback → base only
    static AddressMode decomposeAddress(IRExpr expr) {
        if (!(expr instanceof IRBinOp(var op, var left, var right))) {
            return new AddressMode(expr);
        }

        // SUB(base, CONST(d)) → base + displacement(-d)
        if (op == OpType.SUB && right instanceof IRConst(long d)) {
            long neg = -d;
            if (neg >= Integer.MIN_VALUE && neg <= Integer.MAX_VALUE) {
                return new AddressMode(left, neg);
            }
        }

        if (op != OpType.ADD) {
            return new AddressMode(expr);
        }

        // Full SIB: ADD(ADD(base, MUL(idx, CONST(s))), CONST(d))
        if (right instanceof IRConst(long d)
                && left instanceof IRBinOp(var innerOp, var iL, var iR)
                && innerOp == OpType.ADD) {
            var result = tryExtractScaledPair(iL, iR);
            if (result.isPresent()) {
                var pair = result.orElseThrow(IllegalStateException::new);
                var mode = new AddressMode(pair.base, Maybe.some(pair.index), pair.scale, d);
                if (mode.displacementFitsI32()) return mode;
            }
        }
        // Commuted: ADD(CONST(d), ADD(base, MUL(idx, CONST(s))))
        if (left instanceof IRConst(long d)
                && right instanceof IRBinOp(var innerOp, var iL, var iR)
                && innerOp == OpType.ADD) {
            var result = tryExtractScaledPair(iL, iR);
            if (result.isPresent()) {
                var pair = result.orElseThrow(IllegalStateException::new);
                var mode = new AddressMode(pair.base, Maybe.some(pair.index), pair.scale, d);
                if (mode.displacementFitsI32()) return mode;
            }
        }

        // Base + index*scale: ADD(base, MUL(idx, CONST(s)))
        var pairResult = tryExtractScaledPair(left, right);
        if (pairResult.isPresent()) {
            var pair = pairResult.orElseThrow(IllegalStateException::new);
            return new AddressMode(pair.base, Maybe.some(pair.index), pair.scale, 0);
        }

        // Base + displacement: ADD(base, CONST(d))
        if (right instanceof IRConst(long d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) {
            return new AddressMode(left, d);
        }
        if (left instanceof IRConst(long d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) {
            return new AddressMode(right, d);
        }

        return new AddressMode(expr);
    }

    /// All tiles available for instruction selection.
    public static List<Tile> all(TileContext ctx) {
        return List.of(
            // Expression tiles
            constSmall(ctx), constLarge(ctx), temp(ctx), name(ctx), memLoad(ctx),
            leaBaseIndexScale(ctx), leaBaseIndexScaleCommuted(ctx),
            leaBaseIndexScaleConstLeft(ctx), leaBaseIndexScaleConstLeftCommuted(ctx),
            add(ctx), sub(ctx), and_(ctx), or_(ctx), xor_(ctx),
            mul(ctx), hmul(ctx), div(ctx), mod(ctx),
            lshiftImm(ctx), rshiftImm(ctx), arshiftImm(ctx),
            lshift(ctx), rshift(ctx), arshift(ctx),
            eqZeroRight(ctx), eqZeroLeft(ctx), neqZeroRight(ctx), neqZeroLeft(ctx),
            eq(ctx), neq(ctx), lt(ctx), gt(ctx), leq(ctx), geq(ctx), ult(ctx),
            // Statement tiles
            label(ctx), jumpName(ctx), jumpAny(ctx),
            moveToTemp(ctx), moveToMem(ctx),
            cjumpEq(ctx), cjumpNeq(ctx), cjumpLt(ctx), cjumpGt(ctx),
            cjumpLeq(ctx), cjumpGeq(ctx), cjumpUlt(ctx),
            cjumpFallback(ctx),
            expDiscard(ctx)
        );
    }

    /// CONST that fits in 32 bits → immediate operand, no instructions.
    public static Tile constSmall(TileContext ctx) {
        return new Tile("constSmall",
            new Pattern.MatchConstWhere(
                Tiles::fitsI32,
                "fits i32"),
            _n -> 0,
            (node, holes) -> {
                long v = ((IRConst) node).value();
                return new Pattern.TileResult(List.of(), Maybe.some(new Operand.Imm(v)));
            });
    }

    /// CONST that does NOT fit in 32 bits → movabs into temp.
    public static Tile constLarge(TileContext ctx) {
        return new Tile("constLarge",
            new Pattern.MatchConst(),
            _n -> 1,
            (node, holes) -> {
                long v = ((IRConst) node).value();
                var t = ctx.freshTemp();
                return new Pattern.TileResult(
                    List.of(new Instruction.Mov(t, new Operand.Imm(v))),
                    Maybe.some(t));
            });
    }

    /// TEMP → operand, no instructions.
    public static Tile temp(TileContext ctx) {
        return new Tile("temp",
            new Pattern.MatchTemp(),
            _n -> 0,
            (node, holes) -> {
                var name = ((IRTemp) node).name();
                return new Pattern.TileResult(List.of(), Maybe.some(new Operand.Temp(name)));
            });
    }

    /// NAME → label operand, no instructions.
    public static Tile name(TileContext ctx) {
        return new Tile("name",
            new Pattern.MatchName(),
            _n -> 0,
            (node, holes) -> {
                var lbl = ((IRName) node).name();
                return new Pattern.TileResult(List.of(), Maybe.some(new Operand.Label(lbl)));
            });
    }

    /// MEM(addr) → mov t, [addr]
    public static Tile memLoad(TileContext ctx) {
        return new Tile("memLoad",
            new Pattern.MatchMem(new Pattern.Any()),
            _n -> 3,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var addr = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Mov(t, new Operand.Mem(addr)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    public static Tile add(TileContext ctx) { return simpleAluBinop(ctx, OpType.ADD, OpCode.ADD); }
    public static Tile sub(TileContext ctx) { return simpleAluBinop(ctx, OpType.SUB, OpCode.SUB); }
    public static Tile and_(TileContext ctx) { return simpleAluBinop(ctx, OpType.AND, OpCode.AND); }
    public static Tile or_(TileContext ctx) { return simpleAluBinop(ctx, OpType.OR, OpCode.OR); }
    public static Tile xor_(TileContext ctx) { return simpleAluBinop(ctx, OpType.XOR, OpCode.XOR); }

    private static Tile simpleAluBinop(TileContext ctx, OpType irOp, OpCode x86Op) {
        return new Tile(irOp.name().toLowerCase(),
            new Pattern.MatchBinOp(irOp, new Pattern.Any(), new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                var rhs = holes.get(1);
                // x86 doesn't allow imm64 as src for ALU ops
                if (rhs instanceof Operand.Imm imm
                        && (imm.value() < Integer.MIN_VALUE || imm.value() > Integer.MAX_VALUE)) {
                    rhs = ctx.ensureTemp(rhs, instrs);
                }
                instrs.add(new Instruction.Op(
                    x86Op, List.of(t, rhs),
                    List.of(t),
                    List.of(t, rhs).stream()
                        .filter(o -> o instanceof Operand.Temp).map(o -> (Operand.Temp) o).toList()
                ));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    public static Tile mul(TileContext ctx) {
        return new Tile("mul",
            new Pattern.MatchBinOp(OpType.MUL, new Pattern.Any(), new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                var rhs = ctx.ensureNonImmediate(holes.get(1), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.IMUL, List.of(t, rhs),
                    List.of(t), collectTemps(t, rhs)
                ));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    public static Tile hmul(TileContext ctx) {
        return new Tile("hmul",
            new Pattern.MatchBinOp(OpType.HMUL, new Pattern.Any(), new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                var rax = new Operand.Reg(X86Register.RAX);
                var rdx = new Operand.Reg(X86Register.RDX);
                var r10 = new Operand.Reg(X86Register.R10);
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(r10, holes.get(1)));
                instrs.add(new Instruction.Mov(rax, holes.get(0)));
                instrs.add(new Instruction.Op(
                    OpCode.IMUL, List.of(r10), List.of(), List.of()));
                var t = ctx.freshTemp();
                instrs.add(new Instruction.Mov(t, rdx));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    public static Tile div(TileContext ctx) {
        return new Tile("div",
            new Pattern.MatchBinOp(OpType.DIV, new Pattern.Any(), new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                var rax = new Operand.Reg(X86Register.RAX);
                var r10 = new Operand.Reg(X86Register.R10);
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(r10, holes.get(1)));
                instrs.add(new Instruction.Mov(rax, holes.get(0)));
                instrs.add(new Instruction.Op(OpCode.CQO, List.of(), List.of(), List.of()));
                instrs.add(new Instruction.Op(
                    OpCode.IDIV, List.of(r10), List.of(), List.of()));
                var t = ctx.freshTemp();
                instrs.add(new Instruction.Mov(t, rax));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    public static Tile mod(TileContext ctx) {
        return new Tile("mod",
            new Pattern.MatchBinOp(OpType.MOD, new Pattern.Any(), new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                var rax = new Operand.Reg(X86Register.RAX);
                var rdx = new Operand.Reg(X86Register.RDX);
                var r10 = new Operand.Reg(X86Register.R10);
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(r10, holes.get(1)));
                instrs.add(new Instruction.Mov(rax, holes.get(0)));
                instrs.add(new Instruction.Op(OpCode.CQO, List.of(), List.of(), List.of()));
                instrs.add(new Instruction.Op(
                    OpCode.IDIV, List.of(r10), List.of(), List.of()));
                var t = ctx.freshTemp();
                instrs.add(new Instruction.Mov(t, rdx));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    public static Tile lshift(TileContext ctx) { return shiftTile(ctx, OpType.LSHIFT, OpCode.SHL); }
    public static Tile rshift(TileContext ctx) { return shiftTile(ctx, OpType.RSHIFT, OpCode.SHR); }
    public static Tile arshift(TileContext ctx) { return shiftTile(ctx, OpType.ARSHIFT, OpCode.SAR); }
    public static Tile lshiftImm(TileContext ctx) { return shiftImmTile(ctx, OpType.LSHIFT, OpCode.SHL); }
    public static Tile rshiftImm(TileContext ctx) { return shiftImmTile(ctx, OpType.RSHIFT, OpCode.SHR); }
    public static Tile arshiftImm(TileContext ctx) { return shiftImmTile(ctx, OpType.ARSHIFT, OpCode.SAR); }

    private static Tile shiftImmTile(TileContext ctx, OpType irOp, OpCode x86Op) {
        return new Tile(irOp.name().toLowerCase() + "_imm",
            new Pattern.MatchBinOp(
                irOp,
                new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::isShiftImmediate, "shift imm")),
            _n -> 0,
            (node, holes) -> {
                var shift = ((IRConst) ((IRBinOp) node).right()).value();
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                instrs.add(new Instruction.Op(
                    x86Op, List.of(t, new Operand.Imm(shift)),
                    List.of(t), List.of(t)
                ));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    private static Tile shiftTile(TileContext ctx, OpType irOp, OpCode x86Op) {
        return new Tile(irOp.name().toLowerCase(),
            new Pattern.MatchBinOp(irOp, new Pattern.Any(), new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var rcx = new Operand.Reg(X86Register.RCX);
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                instrs.add(new Instruction.Mov(rcx, holes.get(1)));
                instrs.add(new Instruction.Op(
                    x86Op, List.of(t, new Operand.Reg(X86Register.RCX)),
                    List.of(t), List.of(t)
                ));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    public static Tile eq(TileContext ctx)  { return cmpTile(ctx, OpType.EQ, OpCode.SETE); }
    public static Tile neq(TileContext ctx) { return cmpTile(ctx, OpType.NEQ, OpCode.SETNE); }
    public static Tile lt(TileContext ctx)  { return cmpTile(ctx, OpType.LT, OpCode.SETL); }
    public static Tile gt(TileContext ctx)  { return cmpTile(ctx, OpType.GT, OpCode.SETG); }
    public static Tile leq(TileContext ctx) { return cmpTile(ctx, OpType.LEQ, OpCode.SETLE); }
    public static Tile geq(TileContext ctx) { return cmpTile(ctx, OpType.GEQ, OpCode.SETGE); }
    public static Tile ult(TileContext ctx) { return cmpTile(ctx, OpType.ULT, OpCode.SETB); }
    public static Tile eqZeroRight(TileContext ctx) { return cmpZeroTile(ctx, "eqZeroRight", OpType.EQ, OpCode.SETE, false); }
    public static Tile eqZeroLeft(TileContext ctx) { return cmpZeroTile(ctx, "eqZeroLeft", OpType.EQ, OpCode.SETE, true); }
    public static Tile neqZeroRight(TileContext ctx) { return cmpZeroTile(ctx, "neqZeroRight", OpType.NEQ, OpCode.SETNE, false); }
    public static Tile neqZeroLeft(TileContext ctx) { return cmpZeroTile(ctx, "neqZeroLeft", OpType.NEQ, OpCode.SETNE, true); }

    private static Tile cmpZeroTile(TileContext ctx, String name, OpType irOp, OpCode setcc, boolean zeroOnLeft) {
        Pattern pattern = zeroOnLeft
            ? new Pattern.MatchBinOp(irOp,
                new Pattern.MatchConstWhere(Tiles::isZero, "zero"),
                new Pattern.Any())
            : new Pattern.MatchBinOp(irOp,
                new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::isZero, "zero"));

        return new Tile(name, pattern, _n -> 0, (node, holes) -> {
            var instrs = new ArrayList<Instruction>();
            var value = ctx.ensureTemp(holes.get(0), instrs);
            instrs.add(new Instruction.Op(
                OpCode.TEST, List.of(value, value),
                List.of(), List.of(value)
            ));
            return emitSetccResult(ctx, instrs, setcc);
        });
    }

    private static Tile cmpTile(TileContext ctx, OpType irOp, OpCode setcc) {
        return new Tile(irOp.name().toLowerCase(),
            new Pattern.MatchBinOp(irOp, new Pattern.Any(), new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                var instrs = new ArrayList<Instruction>();
                var lhs = ctx.ensureNonImmediate(holes.get(0), instrs);
                var rhs = holes.get(1);
                if (rhs instanceof Operand.Imm imm
                        && (imm.value() < Integer.MIN_VALUE || imm.value() > Integer.MAX_VALUE)) {
                    rhs = ctx.ensureTemp(rhs, instrs);
                }
                instrs.add(new Instruction.Op(
                    OpCode.CMP, List.of(lhs, rhs),
                    List.of(), collectTemps(lhs, rhs)
                ));
                var tByte = ctx.freshTemp();
                instrs.add(new Instruction.Op(
                    setcc, List.of(tByte),
                    List.of(tByte), List.of()
                ));
                var t = ctx.freshTemp();
                instrs.add(new Instruction.Op(
                    OpCode.MOVZX, List.of(t, tByte),
                    List.of(t), List.of(tByte)
                ));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    private static Pattern.TileResult emitSetccResult(TileContext ctx, List<Instruction> instrs, OpCode setcc) {
        var tByte = ctx.freshTemp();
        instrs.add(new Instruction.Op(
            setcc, List.of(tByte),
            List.of(tByte), List.of()
        ));
        var t = ctx.freshTemp();
        instrs.add(new Instruction.Op(
            OpCode.MOVZX, List.of(t, tByte),
            List.of(t), List.of(tByte)
        ));
        return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
    }

    /// LABEL(name) → label pseudo-instruction
    public static Tile label(TileContext ctx) {
        return new Tile("label",
            new Pattern.MatchLabel(),
            _n -> 0,
            (node, holes) -> {
                var lbl = ((IRLabel) node).name();
                return new Pattern.TileResult(List.of(new Instruction.Label(lbl)));
            });
    }

    /// JUMP(NAME(l)) → jmp l
    public static Tile jumpName(TileContext ctx) {
        return new Tile("jumpName",
            new Pattern.MatchJump(new Pattern.MatchName()),
            _n -> 0,
            (node, holes) -> {
                var target = ((IRJump) node).target();
                var lbl = ((IRName) target).name();
                return new Pattern.TileResult(List.of(new Instruction.Jump(lbl)));
            });
    }

    /// JUMP(expr) → jmp reg (indirect jump)
    public static Tile jumpAny(TileContext ctx) {
        return new Tile("jumpAny",
            new Pattern.MatchJump(new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                return new Pattern.TileResult(List.of(
                    new Instruction.Jump(OpCode.JMP, holes.get(0), List.of())
                ));
            });
    }

    /// MOVE(TEMP(t), src) → mov t, src
    public static Tile moveToTemp(TileContext ctx) {
        return new Tile("moveToTemp",
            new Pattern.MatchMove(new Pattern.MatchTemp(), new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                var dst = ((IRTemp) ((IRMove) node).target()).name();
                return new Pattern.TileResult(List.of(
                    new Instruction.Mov(new Operand.Temp(dst), holes.get(0))
                ));
            });
    }

    /// MOVE(MEM(addr), src) → mov [addr], src
    public static Tile moveToMem(TileContext ctx) {
        return new Tile("moveToMem",
            new Pattern.MatchMove(new Pattern.MatchMem(new Pattern.Any()), new Pattern.Any()),
            _n -> 3,
            (node, holes) -> {
                var instrs = new ArrayList<Instruction>();
                var addr = ctx.ensureNonImmediate(holes.get(0), instrs);
                var src = holes.get(1);
                if (src instanceof Operand.Label || src instanceof Operand.Mem) {
                    src = ctx.ensureTemp(src, instrs);
                }
                instrs.add(new Instruction.Mov(new Operand.Mem(addr), src));
                return new Pattern.TileResult(List.copyOf(instrs));
            });
    }

    public static Tile cjumpEq(TileContext ctx)  { return cjumpCmp(ctx, OpType.EQ, OpCode.JE); }
    public static Tile cjumpNeq(TileContext ctx) { return cjumpCmp(ctx, OpType.NEQ, OpCode.JNE); }
    public static Tile cjumpLt(TileContext ctx)  { return cjumpCmp(ctx, OpType.LT, OpCode.JL); }
    public static Tile cjumpGt(TileContext ctx)  { return cjumpCmp(ctx, OpType.GT, OpCode.JG); }
    public static Tile cjumpLeq(TileContext ctx) { return cjumpCmp(ctx, OpType.LEQ, OpCode.JLE); }
    public static Tile cjumpGeq(TileContext ctx) { return cjumpCmp(ctx, OpType.GEQ, OpCode.JGE); }
    public static Tile cjumpUlt(TileContext ctx) { return cjumpCmp(ctx, OpType.ULT, OpCode.JB); }

    private static Tile cjumpCmp(TileContext ctx, OpType cmpOp, OpCode jcc) {
        return new Tile("cjump_" + cmpOp.name().toLowerCase(),
            new Pattern.MatchCJump(new Pattern.MatchBinOp(cmpOp, new Pattern.Any(), new Pattern.Any())),
            _n -> 1,
            (node, holes) -> {
                var cj = (IRCJump) node;
                var instrs = new ArrayList<Instruction>();
                var lhs = ctx.ensureNonImmediate(holes.get(0), instrs);
                var rhs = holes.get(1);
                if (rhs instanceof Operand.Imm imm
                        && (imm.value() < Integer.MIN_VALUE || imm.value() > Integer.MAX_VALUE)) {
                    rhs = ctx.ensureTemp(rhs, instrs);
                }
                instrs.add(new Instruction.Op(
                    OpCode.CMP, List.of(lhs, rhs),
                    List.of(), collectTemps(lhs, rhs)
                ));
                instrs.add(new Instruction.Jump(
                    jcc, new Operand.Label(cj.trueLabel()),
                    List.of(cj.trueLabel())
                ));
                return new Pattern.TileResult(List.copyOf(instrs));
            });
    }

    /// CJUMP(expr) fallback → cmp val, 1; je trueLabel
    public static Tile cjumpFallback(TileContext ctx) {
        return new Tile("cjumpFallback",
            new Pattern.MatchCJump(new Pattern.Any()),
            _n -> 1,
            (node, holes) -> {
                var cj = (IRCJump) node;
                var instrs = new ArrayList<Instruction>();
                var cond = ctx.ensureTemp(holes.get(0), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.TEST, List.of(cond, cond),
                    List.of(), List.of(cond)
                ));
                instrs.add(new Instruction.Jump(
                    OpCode.JNE, new Operand.Label(cj.trueLabel()),
                    List.of(cj.trueLabel())
                ));
                return new Pattern.TileResult(List.copyOf(instrs));
            });
    }

    /// EXP(expr) → evaluate expr for side effects, discard result
    public static Tile expDiscard(TileContext ctx) {
        return new Tile("expDiscard",
            new Pattern.MatchExp(new Pattern.Any()),
            _n -> 0,
            (node, holes) -> new Pattern.TileResult(List.of()));
    }

    private static Tile leaBaseIndexScale(TileContext ctx) {
        return leaAddrTile(
            ctx,
            "leaBaseIndexScale",
            new Pattern.MatchBinOp(
                OpType.ADD,
                new Pattern.Any(),
                new Pattern.MatchBinOp(
                    OpType.MUL,
                    new Pattern.Any(),
                    new Pattern.MatchConstWhere(Tiles::isValidScale, "scale"))),
            0, 1
        );
    }

    private static Tile leaBaseIndexScaleConstLeft(TileContext ctx) {
        return leaAddrTile(
            ctx,
            "leaBaseIndexScaleConstLeft",
            new Pattern.MatchBinOp(
                OpType.ADD,
                new Pattern.Any(),
                new Pattern.MatchBinOp(
                    OpType.MUL,
                    new Pattern.MatchConstWhere(Tiles::isValidScale, "scale"),
                    new Pattern.Any())),
            0, 1
        );
    }

    private static Tile leaBaseIndexScaleCommuted(TileContext ctx) {
        return leaAddrTile(
            ctx,
            "leaBaseIndexScaleCommuted",
            new Pattern.MatchBinOp(
                OpType.ADD,
                new Pattern.MatchBinOp(
                    OpType.MUL,
                    new Pattern.Any(),
                    new Pattern.MatchConstWhere(Tiles::isValidScale, "scale")),
                new Pattern.Any()),
            1, 0
        );
    }

    private static Tile leaBaseIndexScaleConstLeftCommuted(TileContext ctx) {
        return leaAddrTile(
            ctx,
            "leaBaseIndexScaleConstLeftCommuted",
            new Pattern.MatchBinOp(
                OpType.ADD,
                new Pattern.MatchBinOp(
                    OpType.MUL,
                    new Pattern.MatchConstWhere(Tiles::isValidScale, "scale"),
                    new Pattern.Any()),
                new Pattern.Any()),
            1, 0
        );
    }

    private static Tile leaAddrTile(TileContext ctx, String name, Pattern pattern, int baseHoleIdx, int indexHoleIdx) {
        return new Tile(name, pattern, _n -> 0, (node, holes) -> {
            var mode = decomposeAddress((IRExpr) node);
            var t = ctx.freshTemp();
            var instrs = new ArrayList<Instruction>();
            var baseOp = ctx.ensureNonImmediate(holes.get(baseHoleIdx), instrs);
            var indexOp = ctx.ensureNonImmediate(holes.get(indexHoleIdx), instrs);
            instrs.add(new Instruction.Op(
                OpCode.LEA,
                List.of(t, new Operand.Mem(
                    Maybe.some(baseOp),
                    Maybe.some(indexOp),
                    Operand.Scale.fromInt(mode.scale()),
                    mode.displacement())),
                List.of(t),
                collectTemps(baseOp, indexOp)
            ));
            return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
        });
    }
}
