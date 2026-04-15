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

    private Tiles() {
    }

    // ---------------------------------------------------------------------------
    // Reciprocal throughput costs (×100) from uops.info Table.csv, first
    // architecture column (Intel Skylake-family). Values are worst-case across
    // operand-size variants for 64-bit register operands.
    // ---------------------------------------------------------------------------

    // Data movement
    static final int TP_MOV_RR = 17;   // MOV (R64, R64)  — reg-to-reg
    static final int TP_XCHG_RR = 17;   // XCHG (R64, R64)
    static final int TP_MOV_RI64 = 18;   // MOV (R64, I64)  — MOVABS large immediate
    static final int TP_MOV_RM = 33;   // MOV (R64, M64)  — load from memory
    static final int TP_MOV_MR = 50;   // MOV (M64, R64)  — store to memory
    static final int TP_MOV_MI = 50;   // MOV (M64, I32)  — store immediate
    // Address computation
    static final int TP_LEA_BI = 17;   // LEA [base+index*1 or base+disp]  (LEA_B / LEA_B_D)
    static final int TP_LEA_BIS = 33;   // LEA [base+index*scale]            (LEA_B_IS, scale≠1)
    // Integer ALU (register/immediate source) — all 0.17 on Skylake
    static final int TP_ADD = 17;   // ADD (R64, R64/I)
    static final int TP_SUB = 17;   // SUB (R64, R64/I)
    static final int TP_AND = 17;   // AND (R64, R64/I)
    static final int TP_OR = 17;   // OR  (R64, R64/I)
    static final int TP_XOR = 17;   // XOR (R64, R64/I)
    static final int TP_INC = 17;   // INC (R64)
    static final int TP_DEC = 17;   // DEC (R64)
    static final int TP_NEG = 17;   // NEG (R64)
    // Multiply / divide
    static final int TP_IMUL_RR = 36;   // IMUL (R64, R64)        — 2-arg form
    static final int TP_IMUL_3 = 33;   // IMUL (R64, R64, I32)   — 3-arg immediate form
    static final int TP_IMUL_1 = 100;  // IMUL (R64)             — 1-arg RDX:RAX form
    static final int TP_IDIV = 1060; // IDIV (R64)             — very expensive
    static final int TP_CQO = 50;   // CQO                    — not in table; ~0.5 cycles
    // Shifts
    static final int TP_SHL_I = 33;   // SHL (R64, I8)
    static final int TP_SHR_I = 33;   // SHR (R64, I8)
    static final int TP_SAR_I = 33;   // SAR (R64, I8)
    static final int TP_SHL_CL = 38;   // SHL (R64, CL)
    static final int TP_SHR_CL = 38;   // SHR (R64, CL)
    static final int TP_SAR_CL = 38;   // SAR (R64, CL)
    // Compare / test
    static final int TP_CMP = 17;   // CMP (R64, R64/I)
    static final int TP_TEST = 17;   // TEST (R64, R64)
    // Set-on-condition (all conditions share the same throughput on R8l)
    static final int TP_SETCC = 18;   // SETE/SETNE/SETL/SETG/SETLE/SETGE/SETB/SETS/SETNS
    // Zero-extend
    static final int TP_MOVZX_RR = 12;   // MOVZX (R64, R8l)
    // Jumps
    static final int TP_JMP_REL = 30;   // JMP (Rel32)  — direct
    static final int TP_JMP_REG = 100;  // JMP (R64)    — indirect
    static final int TP_JE = 35;   // JE  / JZ
    static final int TP_JNE = 43;   // JNE / JNZ
    static final int TP_JL = 35;   // JL
    static final int TP_JG = 43;   // JG  / JNLE
    static final int TP_JLE = 35;   // JLE
    static final int TP_JGE = 43;   // JGE / JNL
    static final int TP_JB = 33;   // JB  (unsigned less-than)
    static final int TP_JNB = 33;   // JNB / JAE    (unsigned >=)
    static final int TP_JS = 35;   // JS  (sign flag set)
    static final int TP_JNS = 35;   // JNS (sign flag clear)

    /// Decomposed x86-64 SIB address: `[base + index*scale + displacement]`.
    record AddressMode(IRExpr base, Maybe<IRExpr> index, int scale, long displacement) {

        AddressMode(IRExpr base) {
            this(base, Maybe.none(), 1, 0);
        }

        AddressMode(IRExpr base, long displacement) {
            this(base, Maybe.none(), 1, displacement);
        }

        boolean hasIndex() {
            return index.isPresent();
        }

        boolean isComplex() {
            return hasIndex() || displacement != 0;
        }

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

    private static boolean isNonZeroI32(long v) {
        return v != 0 && fitsI32(v);
    }

    private static boolean isPowerOf2(long v) {
        return v > 0 && (v & (v - 1)) == 0;
    }

    private static int log2(long v) {
        return Long.numberOfTrailingZeros(v);
    }

    private static boolean isShiftImmediate(long v) {
        return v >= 0 && v <= 63;
    }

    /// Tries to extract a scaled index from `MUL(x, CONST(s))` or
    /// `MUL(CONST(s), x)` where s is a valid scale.
    private record ScaledIndex(IRExpr index, int scale) {

    }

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
    private record BaseAndScaled(IRExpr base, IRExpr index, int scale) {

    }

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
                if (mode.displacementFitsI32()) {
                    return mode;
                }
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
                if (mode.displacementFitsI32()) {
                    return mode;
                }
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

    private static boolean isGeneratedSwapTemp(String name) {
        return name.startsWith("_t") || name.startsWith("_ssa_tmp");
    }

    /// All tiles available for instruction selection.
    public static List<Tile> all(TileContext ctx) {
        var tiles = new ArrayList<Tile>();

        // ── Leaves ──
        tiles.add(constSmall(ctx));
        tiles.add(constLarge(ctx));
        tiles.add(temp(ctx));
        tiles.add(name(ctx));

        // ── Memory loads: specialized displacement ──
        tiles.add(memLoadDisp(ctx));
        tiles.add(memLoadDispLeft(ctx));
        tiles.add(memLoadSubDisp(ctx));
        // ── Memory loads: generic fallback ──
        tiles.add(memLoad(ctx));

        // ── LEA: base + index*scale (existing) ──
        tiles.add(leaBaseIndexScale(ctx));
        tiles.add(leaBaseIndexScaleCommuted(ctx));
        tiles.add(leaBaseIndexScaleConstLeft(ctx));
        tiles.add(leaBaseIndexScaleConstLeftCommuted(ctx));

        // ── LEA: add-with-constant, non-destructive add ──
        tiles.add(leaAddConst(ctx));
        tiles.add(leaAddConstLeft(ctx));
        tiles.add(leaAdd(ctx));

        // ── Strength reduction: multiply by 3/5/9 via LEA ──
        tiles.add(mulBy3(ctx));
        tiles.add(mulBy3Left(ctx));
        tiles.add(mulBy5(ctx));
        tiles.add(mulBy5Left(ctx));
        tiles.add(mulBy9(ctx));
        tiles.add(mulBy9Left(ctx));

        // ── INC / DEC / NEG ──
        tiles.add(incTile(ctx));
        tiles.add(incTileLeft(ctx));
        tiles.add(decTile(ctx));
        tiles.add(negTile(ctx));

        // ── ALU with immediate operand ──
        tiles.add(addImm(ctx));
        tiles.add(addImmLeft(ctx));
        tiles.add(subImm(ctx));
        tiles.add(andImm(ctx));
        tiles.add(andImmLeft(ctx));
        tiles.add(orImm(ctx));
        tiles.add(orImmLeft(ctx));
        tiles.add(xorImm(ctx));
        tiles.add(xorImmLeft(ctx));
        tiles.add(mulImm(ctx));
        tiles.add(mulImmLeft(ctx));

        // ── Generic ALU (fallback) ──
        tiles.add(add(ctx));
        tiles.add(sub(ctx));
        tiles.add(and_(ctx));
        tiles.add(or_(ctx));
        tiles.add(xor_(ctx));
        tiles.add(mul(ctx));
        tiles.add(hmul(ctx));
        tiles.add(divPow2(ctx));
        tiles.add(div(ctx));
        tiles.add(mod(ctx));

        // ── Shifts ──
        tiles.add(lshiftImm(ctx));
        tiles.add(rshiftImm(ctx));
        tiles.add(arshiftImm(ctx));
        tiles.add(lshift(ctx));
        tiles.add(rshift(ctx));
        tiles.add(arshift(ctx));

        // ── Comparisons: signed zero-check ──
        tiles.add(ltZero(ctx));
        tiles.add(geqZero(ctx));
        tiles.add(gtZeroLeft(ctx));
        tiles.add(leqZeroLeft(ctx));
        // ── Comparisons: existing zero-check ──
        tiles.add(eqZeroRight(ctx));
        tiles.add(eqZeroLeft(ctx));
        tiles.add(neqZeroRight(ctx));
        tiles.add(neqZeroLeft(ctx));
        // ── Comparisons: generic ──
        tiles.add(eq(ctx));
        tiles.add(neq(ctx));
        tiles.add(lt(ctx));
        tiles.add(gt(ctx));
        tiles.add(leq(ctx));
        tiles.add(geq(ctx));
        tiles.add(ult(ctx));

        // ── Statement tiles ──
        tiles.add(label(ctx));
        tiles.add(jumpName(ctx));
        tiles.add(jumpAny(ctx));
        tiles.add(xchgSwap(ctx));
        tiles.add(xchgSwapCycle(ctx));
        tiles.add(moveToTemp(ctx));
        tiles.add(moveToMemDisp(ctx));
        tiles.add(moveToMemSubDisp(ctx));
        tiles.add(moveImmToMem(ctx));
        tiles.add(moveToMem(ctx));
        // ── CJump: zero-fused (TEST + Jcc) ──
        tiles.add(cjumpEqZero(ctx));
        tiles.add(cjumpEqZeroLeft(ctx));
        tiles.add(cjumpNeqZero(ctx));
        tiles.add(cjumpNeqZeroLeft(ctx));
        tiles.add(cjumpLtZero(ctx));
        tiles.add(cjumpGeqZero(ctx));
        // ── CJump: immediate-fused (CMP imm + Jcc) ──
        tiles.add(cjumpEqImm(ctx));
        tiles.add(cjumpNeqImm(ctx));
        tiles.add(cjumpLtImm(ctx));
        tiles.add(cjumpGtImm(ctx));
        tiles.add(cjumpLeqImm(ctx));
        tiles.add(cjumpGeqImm(ctx));
        tiles.add(cjumpUltImm(ctx));
        // ── CJump: generic ──
        tiles.add(cjumpEq(ctx));
        tiles.add(cjumpNeq(ctx));
        tiles.add(cjumpLt(ctx));
        tiles.add(cjumpGt(ctx));
        tiles.add(cjumpLeq(ctx));
        tiles.add(cjumpGeq(ctx));
        tiles.add(cjumpUlt(ctx));
        tiles.add(cjumpFallback(ctx));
        tiles.add(expDiscard(ctx));

        return List.copyOf(tiles);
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
            _n -> TP_MOV_RI64,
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

    /// MEM(addr) → mov t, [addr] (fallback — prefer memLoadDisp for known offsets)
    public static Tile memLoad(TileContext ctx) {
        return new Tile("memLoad",
            new Pattern.MatchMem(new Pattern.Any()),
            _n -> TP_MOV_RM,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var addr = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Mov(t, new Operand.Mem(addr)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    public static Tile add(TileContext ctx) {
        return simpleAluBinop(ctx, OpType.ADD, OpCode.ADD);
    }

    public static Tile sub(TileContext ctx) {
        return simpleAluBinop(ctx, OpType.SUB, OpCode.SUB);
    }

    public static Tile and_(TileContext ctx) {
        return simpleAluBinop(ctx, OpType.AND, OpCode.AND);
    }

    public static Tile or_(TileContext ctx) {
        return simpleAluBinop(ctx, OpType.OR, OpCode.OR);
    }

    public static Tile xor_(TileContext ctx) {
        return simpleAluBinop(ctx, OpType.XOR, OpCode.XOR);
    }

    private static Tile simpleAluBinop(TileContext ctx, OpType irOp, OpCode x86Op) {
        return new Tile(irOp.name().toLowerCase(),
            new Pattern.MatchBinOp(irOp, new Pattern.Any(), new Pattern.Any()),
            _n -> TP_MOV_RR + TP_ADD,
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
            _n -> TP_MOV_RR + TP_IMUL_RR,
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
            _n -> TP_MOV_RR + TP_MOV_RR + TP_IMUL_1 + TP_MOV_RR,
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
            _n -> TP_MOV_RR + TP_MOV_RR + TP_CQO + TP_IDIV + TP_MOV_RR,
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
            _n -> TP_MOV_RR + TP_MOV_RR + TP_CQO + TP_IDIV + TP_MOV_RR,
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

    public static Tile lshift(TileContext ctx) {
        return shiftTile(ctx, OpType.LSHIFT, OpCode.SHL);
    }

    public static Tile rshift(TileContext ctx) {
        return shiftTile(ctx, OpType.RSHIFT, OpCode.SHR);
    }

    public static Tile arshift(TileContext ctx) {
        return shiftTile(ctx, OpType.ARSHIFT, OpCode.SAR);
    }

    public static Tile lshiftImm(TileContext ctx) {
        return shiftImmTile(ctx, OpType.LSHIFT, OpCode.SHL);
    }

    public static Tile rshiftImm(TileContext ctx) {
        return shiftImmTile(ctx, OpType.RSHIFT, OpCode.SHR);
    }

    public static Tile arshiftImm(TileContext ctx) {
        return shiftImmTile(ctx, OpType.ARSHIFT, OpCode.SAR);
    }

    private static Tile shiftImmTile(TileContext ctx, OpType irOp, OpCode x86Op) {
        return new Tile(irOp.name().toLowerCase() + "_imm",
            new Pattern.MatchBinOp(
                irOp,
                new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::isShiftImmediate, "shift imm")),
            _n -> TP_MOV_RR + TP_SHL_I,  // SHL/SHR/SAR all have same TP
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
            _n -> TP_MOV_RR + TP_MOV_RR + TP_SHL_CL,  // SHL/SHR/SAR CL all have same TP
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

    // CMP + SETcc + MOVZX
    private static final int COST_CMP_SETCC = TP_CMP + TP_SETCC + TP_MOVZX_RR;
    // TEST + SETcc + MOVZX  (compare-to-zero: one hole instead of two)
    private static final int COST_TEST_SETCC = TP_TEST + TP_SETCC + TP_MOVZX_RR;

    public static Tile eq(TileContext ctx) {
        return cmpTile(ctx, OpType.EQ, OpCode.SETE);
    }

    public static Tile neq(TileContext ctx) {
        return cmpTile(ctx, OpType.NEQ, OpCode.SETNE);
    }

    public static Tile lt(TileContext ctx) {
        return cmpTile(ctx, OpType.LT, OpCode.SETL);
    }

    public static Tile gt(TileContext ctx) {
        return cmpTile(ctx, OpType.GT, OpCode.SETG);
    }

    public static Tile leq(TileContext ctx) {
        return cmpTile(ctx, OpType.LEQ, OpCode.SETLE);
    }

    public static Tile geq(TileContext ctx) {
        return cmpTile(ctx, OpType.GEQ, OpCode.SETGE);
    }

    public static Tile ult(TileContext ctx) {
        return cmpTile(ctx, OpType.ULT, OpCode.SETB);
    }

    public static Tile eqZeroRight(TileContext ctx) {
        return cmpZeroTile(ctx, "eqZeroRight", OpType.EQ, OpCode.SETE, false);
    }

    public static Tile eqZeroLeft(TileContext ctx) {
        return cmpZeroTile(ctx, "eqZeroLeft", OpType.EQ, OpCode.SETE, true);
    }

    public static Tile neqZeroRight(TileContext ctx) {
        return cmpZeroTile(ctx, "neqZeroRight", OpType.NEQ, OpCode.SETNE, false);
    }

    public static Tile neqZeroLeft(TileContext ctx) {
        return cmpZeroTile(ctx, "neqZeroLeft", OpType.NEQ, OpCode.SETNE, true);
    }

    private static Tile cmpZeroTile(TileContext ctx, String name, OpType irOp, OpCode setcc,
        boolean zeroOnLeft) {
        Pattern pattern = zeroOnLeft
            ? new Pattern.MatchBinOp(irOp,
            new Pattern.MatchConstWhere(Tiles::isZero, "zero"),
            new Pattern.Any())
            : new Pattern.MatchBinOp(irOp,
                new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::isZero, "zero"));

        return new Tile(name, pattern, _n -> COST_TEST_SETCC, (node, holes) -> {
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
            _n -> COST_CMP_SETCC,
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

    private static Pattern.TileResult emitSetccResult(TileContext ctx, List<Instruction> instrs,
        OpCode setcc) {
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
            _n -> TP_JMP_REL,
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
            _n -> TP_JMP_REG,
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
            _n -> TP_MOV_RR,
            (node, holes) -> {
                var dst = ((IRTemp) ((IRMove) node).target()).name();
                return new Pattern.TileResult(List.of(
                    new Instruction.Mov(new Operand.Temp(dst), holes.get(0))
                ));
            });
    }

    /// SEQ(_t0 = y, _t1 = x, x = _t0, y = _t1) → xchg x, y
    public static Tile xchgSwap(TileContext ctx) {
        return new Tile("xchgSwap",
            new Pattern.MatchSeq(List.of(
                new Pattern.MatchMove(
                    new Pattern.MatchTempBind("tmp0", Tiles::isGeneratedSwapTemp, "generated swap temp"),
                    new Pattern.MatchTempBind("src0", _ -> true, "source temp")),
                new Pattern.MatchMove(
                    new Pattern.MatchTempBind("tmp1", Tiles::isGeneratedSwapTemp, "generated swap temp"),
                    new Pattern.MatchTempBind("src1", _ -> true, "source temp")),
                new Pattern.MatchMove(new Pattern.MatchTempRef("src1"), new Pattern.MatchTempRef("tmp0")),
                new Pattern.MatchMove(new Pattern.MatchTempRef("src0"), new Pattern.MatchTempRef("tmp1"))
            )),
            _n -> TP_XCHG_RR,
            (node, holes) -> {
                var seq = (IRSeq) node;
                var dst0 = ((IRTemp) ((IRMove) seq.stmts().get(2)).target()).name();
                var dst1 = ((IRTemp) ((IRMove) seq.stmts().get(3)).target()).name();
                var left = new Operand.Temp(dst0);
                var right = new Operand.Temp(dst1);
                return new Pattern.TileResult(List.of(
                    new Instruction.Op(
                        OpCode.XCHG, List.of(left, right),
                        List.of(left, right), List.of(left, right))
                ));
            });
    }

    /// SEQ(_t = x, x = y, y = _t) → xchg x, y
    public static Tile xchgSwapCycle(TileContext ctx) {
        return new Tile("xchgSwapCycle",
            new Pattern.MatchSeq(List.of(
                new Pattern.MatchMove(
                    new Pattern.MatchTempBind("tmp", Tiles::isGeneratedSwapTemp, "generated swap temp"),
                    new Pattern.MatchTempBind("left", _ -> true, "left temp")),
                new Pattern.MatchMove(
                    new Pattern.MatchTempRef("left"),
                    new Pattern.MatchTempBind("right", _ -> true, "right temp")),
                new Pattern.MatchMove(new Pattern.MatchTempRef("right"), new Pattern.MatchTempRef("tmp"))
            )),
            _n -> TP_XCHG_RR,
            (node, holes) -> {
                var seq = (IRSeq) node;
                var left = new Operand.Temp(((IRTemp) ((IRMove) seq.stmts().get(1)).target()).name());
                var right = new Operand.Temp(((IRTemp) ((IRMove) seq.stmts().get(2)).target()).name());
                return new Pattern.TileResult(List.of(
                    new Instruction.Op(
                        OpCode.XCHG, List.of(left, right),
                        List.of(left, right), List.of(left, right))
                ));
            });
    }

    /// MOVE(MEM(addr), src) → mov [addr], src
    public static Tile moveToMem(TileContext ctx) {
        return new Tile("moveToMem",
            new Pattern.MatchMove(new Pattern.MatchMem(new Pattern.Any()), new Pattern.Any()),
            _n -> TP_MOV_MR,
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

    public static Tile cjumpEq(TileContext ctx) {
        return cjumpCmp(ctx, OpType.EQ, OpCode.JE, TP_CMP + TP_JE);
    }

    public static Tile cjumpNeq(TileContext ctx) {
        return cjumpCmp(ctx, OpType.NEQ, OpCode.JNE, TP_CMP + TP_JNE);
    }

    public static Tile cjumpLt(TileContext ctx) {
        return cjumpCmp(ctx, OpType.LT, OpCode.JL, TP_CMP + TP_JL);
    }

    public static Tile cjumpGt(TileContext ctx) {
        return cjumpCmp(ctx, OpType.GT, OpCode.JG, TP_CMP + TP_JG);
    }

    public static Tile cjumpLeq(TileContext ctx) {
        return cjumpCmp(ctx, OpType.LEQ, OpCode.JLE, TP_CMP + TP_JLE);
    }

    public static Tile cjumpGeq(TileContext ctx) {
        return cjumpCmp(ctx, OpType.GEQ, OpCode.JGE, TP_CMP + TP_JGE);
    }

    public static Tile cjumpUlt(TileContext ctx) {
        return cjumpCmp(ctx, OpType.ULT, OpCode.JB, TP_CMP + TP_JB);
    }

    private static Tile cjumpCmp(TileContext ctx, OpType cmpOp, OpCode jcc, int tileCost) {
        return new Tile("cjump_" + cmpOp.name().toLowerCase(),
            new Pattern.MatchCJump(
                new Pattern.MatchBinOp(cmpOp, new Pattern.Any(), new Pattern.Any())),
            _n -> tileCost,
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

    /// CJUMP(expr) fallback → test val, val; jne trueLabel
    public static Tile cjumpFallback(TileContext ctx) {
        return new Tile("cjumpFallback",
            new Pattern.MatchCJump(new Pattern.Any()),
            _n -> TP_TEST + TP_JNE,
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

    private static Tile leaAddrTile(TileContext ctx, String name, Pattern pattern, int baseHoleIdx,
        int indexHoleIdx) {
        return new Tile(name, pattern, _n -> TP_LEA_BIS, (node, holes) -> {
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

    // ─── Immediate-operand ALU tiles ────────────────────────────────────

    /// ADD(any, CONST(i32)) → mov t, lhs; add t, imm
    public static Tile addImm(TileContext ctx) {
        return aluImmRight(ctx, OpType.ADD, OpCode.ADD);
    }

    /// ADD(CONST(i32), any) → mov t, rhs; add t, imm (commutative)
    public static Tile addImmLeft(TileContext ctx) {
        return aluImmLeft(ctx, OpType.ADD, OpCode.ADD);
    }

    /// SUB(any, CONST(i32)) → mov t, lhs; sub t, imm
    public static Tile subImm(TileContext ctx) {
        return aluImmRight(ctx, OpType.SUB, OpCode.SUB);
    }

    /// AND(any, CONST(i32)) → mov t, lhs; and t, imm
    public static Tile andImm(TileContext ctx) {
        return aluImmRight(ctx, OpType.AND, OpCode.AND);
    }

    /// AND(CONST(i32), any) → mov t, rhs; and t, imm
    public static Tile andImmLeft(TileContext ctx) {
        return aluImmLeft(ctx, OpType.AND, OpCode.AND);
    }

    /// OR(any, CONST(i32)) → mov t, lhs; or t, imm
    public static Tile orImm(TileContext ctx) {
        return aluImmRight(ctx, OpType.OR, OpCode.OR);
    }

    /// OR(CONST(i32), any) → mov t, rhs; or t, imm
    public static Tile orImmLeft(TileContext ctx) {
        return aluImmLeft(ctx, OpType.OR, OpCode.OR);
    }

    /// XOR(any, CONST(i32)) → mov t, lhs; xor t, imm
    public static Tile xorImm(TileContext ctx) {
        return aluImmRight(ctx, OpType.XOR, OpCode.XOR);
    }

    /// XOR(CONST(i32), any) → mov t, rhs; xor t, imm
    public static Tile xorImmLeft(TileContext ctx) {
        return aluImmLeft(ctx, OpType.XOR, OpCode.XOR);
    }

    /// BinOp(any, CONST(i32)) → mov t, hole; op t, imm
    private static Tile aluImmRight(TileContext ctx, OpType irOp, OpCode x86Op) {
        return new Tile(irOp.name().toLowerCase() + "_imm",
            new Pattern.MatchBinOp(irOp, new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32")),
            _n -> TP_MOV_RR + TP_ADD,
            (node, holes) -> {
                var imm = new Operand.Imm(((IRBinOp) node).right().constant());
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                instrs.add(new Instruction.Op(
                    x86Op, List.of(t, imm), List.of(t), List.of(t)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// BinOp(CONST(i32), any) → mov t, hole; op t, imm (for commutative ops)
    private static Tile aluImmLeft(TileContext ctx, OpType irOp, OpCode x86Op) {
        return new Tile(irOp.name().toLowerCase() + "_imm_left",
            new Pattern.MatchBinOp(irOp,
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32"),
                new Pattern.Any()),
            _n -> TP_MOV_RR + TP_ADD,
            (node, holes) -> {
                var imm = new Operand.Imm(((IRBinOp) node).left().constant());
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                instrs.add(new Instruction.Op(
                    x86Op, List.of(t, imm), List.of(t), List.of(t)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// MUL(any, CONST(i32)) → imul t, src, imm (3-operand form)
    public static Tile mulImm(TileContext ctx) {
        return new Tile("mul_imm",
            new Pattern.MatchBinOp(OpType.MUL, new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32")),
            _n -> TP_IMUL_3,
            (node, holes) -> {
                var imm = new Operand.Imm(((IRBinOp) node).right().constant());
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var srcOp = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.IMUL, List.of(t, srcOp, imm),
                    List.of(t), collectTemps(srcOp)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// MUL(CONST(i32), any) → imul t, src, imm (3-operand form, commuted)
    public static Tile mulImmLeft(TileContext ctx) {
        return new Tile("mul_imm_left",
            new Pattern.MatchBinOp(OpType.MUL,
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32"),
                new Pattern.Any()),
            _n -> TP_IMUL_3,
            (node, holes) -> {
                var imm = new Operand.Imm(((IRBinOp) node).left().constant());
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var srcOp = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.IMUL, List.of(t, srcOp, imm),
                    List.of(t), collectTemps(srcOp)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    // ─── LEA expansion ─────────────────────────────────────────────────

    /// ADD(any, CONST(i32)) → lea t, [a + d] (non-destructive add-with-constant)
    public static Tile leaAddConst(TileContext ctx) {
        return new Tile("lea_add_const",
            new Pattern.MatchBinOp(OpType.ADD, new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32")),
            _n -> TP_LEA_BI,
            (node, holes) -> {
                long disp = ((IRBinOp) node).right().constant();
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var base = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.LEA, List.of(t, new Operand.Mem(base, disp)),
                    List.of(t), collectTemps(base)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// ADD(CONST(i32), any) → lea t, [a + d] (commuted)
    public static Tile leaAddConstLeft(TileContext ctx) {
        return new Tile("lea_add_const_left",
            new Pattern.MatchBinOp(OpType.ADD,
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32"),
                new Pattern.Any()),
            _n -> TP_LEA_BI,
            (node, holes) -> {
                long disp = ((IRBinOp) node).left().constant();
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var base = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.LEA, List.of(t, new Operand.Mem(base, disp)),
                    List.of(t), collectTemps(base)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// ADD(any, any) → lea t, [a + b] (non-destructive 3-operand add)
    public static Tile leaAdd(TileContext ctx) {
        return new Tile("lea_add",
            new Pattern.MatchBinOp(OpType.ADD, new Pattern.Any(), new Pattern.Any()),
            _n -> TP_LEA_BI,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var base = ctx.ensureNonImmediate(holes.get(0), instrs);
                var idx = ctx.ensureNonImmediate(holes.get(1), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.LEA,
                    List.of(t, new Operand.Mem(
                        Maybe.some(base), Maybe.some(idx),
                        Operand.Scale.X1, 0)),
                    List.of(t), collectTemps(base, idx)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    // ─── Strength reduction via LEA ─────────────────────────────────────

    /// MUL(any, CONST(3)) → lea t, [x + x*2]
    public static Tile mulBy3(TileContext ctx) {
        return mulByScale(ctx, 3, 2, false);
    }

    /// MUL(CONST(3), any) → lea t, [x + x*2]
    public static Tile mulBy3Left(TileContext ctx) {
        return mulByScale(ctx, 3, 2, true);
    }

    /// MUL(any, CONST(5)) → lea t, [x + x*4]
    public static Tile mulBy5(TileContext ctx) {
        return mulByScale(ctx, 5, 4, false);
    }

    /// MUL(CONST(5), any) → lea t, [x + x*4]
    public static Tile mulBy5Left(TileContext ctx) {
        return mulByScale(ctx, 5, 4, true);
    }

    /// MUL(any, CONST(9)) → lea t, [x + x*8]
    public static Tile mulBy9(TileContext ctx) {
        return mulByScale(ctx, 9, 8, false);
    }

    /// MUL(CONST(9), any) → lea t, [x + x*8]
    public static Tile mulBy9Left(TileContext ctx) {
        return mulByScale(ctx, 9, 8, true);
    }

    private static Tile mulByScale(TileContext ctx, int multiplier, int scale,
        boolean constOnLeft) {
        Pattern pattern = constOnLeft
            ? new Pattern.MatchBinOp(OpType.MUL,
            new Pattern.MatchConstWhere(v -> v == multiplier, "×" + multiplier),
            new Pattern.Any())
            : new Pattern.MatchBinOp(OpType.MUL,
                new Pattern.Any(),
                new Pattern.MatchConstWhere(v -> v == multiplier, "×" + multiplier));
        return new Tile("mul_by_" + multiplier + (constOnLeft ? "_left" : ""),
            pattern, _n -> TP_LEA_BIS,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var x = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.LEA,
                    List.of(t, new Operand.Mem(
                        Maybe.some(x), Maybe.some(x),
                        Operand.Scale.fromInt(scale), 0)),
                    List.of(t), collectTemps(x)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    // ─── CJump-with-zero tiles (fused TEST + Jcc) ─────────────────────

    public static Tile cjumpEqZero(TileContext ctx) {
        return cjumpZeroTile(ctx, "cjumpEqZero", OpType.EQ, OpCode.JE, TP_TEST + TP_JE, false);
    }

    public static Tile cjumpEqZeroLeft(TileContext ctx) {
        return cjumpZeroTile(ctx, "cjumpEqZeroLeft", OpType.EQ, OpCode.JE, TP_TEST + TP_JE, true);
    }

    public static Tile cjumpNeqZero(TileContext ctx) {
        return cjumpZeroTile(ctx, "cjumpNeqZero", OpType.NEQ, OpCode.JNE, TP_TEST + TP_JNE, false);
    }

    public static Tile cjumpNeqZeroLeft(TileContext ctx) {
        return cjumpZeroTile(ctx, "cjumpNeqZeroLeft", OpType.NEQ, OpCode.JNE, TP_TEST + TP_JNE, true);
    }

    public static Tile cjumpLtZero(TileContext ctx) {
        return cjumpZeroTile(ctx, "cjumpLtZero", OpType.LT, OpCode.JS, TP_TEST + TP_JS, false);
    }

    public static Tile cjumpGeqZero(TileContext ctx) {
        return cjumpZeroTile(ctx, "cjumpGeqZero", OpType.GEQ, OpCode.JNS, TP_TEST + TP_JNS, false);
    }

    private static Tile cjumpZeroTile(TileContext ctx, String name, OpType cmpOp, OpCode jcc,
        int tileCost, boolean zeroOnLeft) {
        Pattern cond = zeroOnLeft
            ? new Pattern.MatchBinOp(cmpOp,
            new Pattern.MatchConstWhere(Tiles::isZero, "zero"),
            new Pattern.Any())
            : new Pattern.MatchBinOp(cmpOp,
                new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::isZero, "zero"));
        return new Tile(name,
            new Pattern.MatchCJump(cond),
            _n -> tileCost,
            (node, holes) -> {
                var cj = (IRCJump) node;
                var instrs = new ArrayList<Instruction>();
                var val = ctx.ensureTemp(holes.get(0), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.TEST, List.of(val, val),
                    List.of(), List.of(val)));
                instrs.add(new Instruction.Jump(
                    jcc, new Operand.Label(cj.trueLabel()),
                    List.of(cj.trueLabel())));
                return new Pattern.TileResult(List.copyOf(instrs));
            });
    }

    public static Tile cjumpEqImm(TileContext ctx) {
        return cjumpImmTile(ctx, OpType.EQ,  OpCode.JE,  TP_CMP + TP_JE);
    }

    public static Tile cjumpNeqImm(TileContext ctx) {
        return cjumpImmTile(ctx, OpType.NEQ, OpCode.JNE, TP_CMP + TP_JNE);
    }

    public static Tile cjumpLtImm(TileContext ctx) {
        return cjumpImmTile(ctx, OpType.LT,  OpCode.JL,  TP_CMP + TP_JL);
    }

    public static Tile cjumpGtImm(TileContext ctx) {
        return cjumpImmTile(ctx, OpType.GT,  OpCode.JG,  TP_CMP + TP_JG);
    }

    public static Tile cjumpLeqImm(TileContext ctx) {
        return cjumpImmTile(ctx, OpType.LEQ, OpCode.JLE, TP_CMP + TP_JLE);
    }

    public static Tile cjumpGeqImm(TileContext ctx) {
        return cjumpImmTile(ctx, OpType.GEQ, OpCode.JGE, TP_CMP + TP_JGE);
    }

    public static Tile cjumpUltImm(TileContext ctx) {
        return cjumpImmTile(ctx, OpType.ULT, OpCode.JB,  TP_CMP + TP_JB);
    }

    private static Tile cjumpImmTile(TileContext ctx, OpType cmpOp, OpCode jcc, int tileCost) {
        return new Tile("cjump_" + cmpOp.name().toLowerCase() + "_imm",
            new Pattern.MatchCJump(new Pattern.MatchBinOp(cmpOp,
                new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::isNonZeroI32, "nonzero i32"))),
            _n -> tileCost,
            (node, holes) -> {
                var cj = (IRCJump) node;
                var cond = (IRBinOp) cj.cond();
                var imm = new Operand.Imm(cond.right().constant());
                var instrs = new ArrayList<Instruction>();
                var lhs = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.CMP, List.of(lhs, imm),
                    List.of(), collectTemps(lhs)));
                instrs.add(new Instruction.Jump(
                    jcc, new Operand.Label(cj.trueLabel()),
                    List.of(cj.trueLabel())));
                return new Pattern.TileResult(List.copyOf(instrs));
            });
    }

    /// LT(any, CONST(0)) → test a, a; sets al; movzx t, al
    public static Tile ltZero(TileContext ctx) {
        return cmpZeroTile(ctx, "ltZero", OpType.LT, OpCode.SETS, false);
    }

    /// GEQ(any, CONST(0)) → test a, a; setns al; movzx t, al
    public static Tile geqZero(TileContext ctx) {
        return cmpZeroTile(ctx, "geqZero", OpType.GEQ, OpCode.SETNS, false);
    }

    /// GT(CONST(0), any) → test a, a; sets al; movzx t, al (0 > x ↔ x < 0)
    public static Tile gtZeroLeft(TileContext ctx) {
        return cmpZeroTile(ctx, "gtZeroLeft", OpType.GT, OpCode.SETS, true);
    }

    /// LEQ(CONST(0), any) → test a, a; setns al; movzx t, al (0 ≤ x ↔ x ≥ 0)
    public static Tile leqZeroLeft(TileContext ctx) {
        return cmpZeroTile(ctx, "leqZeroLeft", OpType.LEQ, OpCode.SETNS, true);
    }

    /// MOVE(MEM(addr), CONST(i32)) → mov qword ptr [addr], imm
    public static Tile moveImmToMem(TileContext ctx) {
        return new Tile("moveImmToMem",
            new Pattern.MatchMove(
                new Pattern.MatchMem(new Pattern.Any()),
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32")),
            _n -> TP_MOV_MI,
            (node, holes) -> {
                var move = (IRMove) node;
                var imm = new Operand.Imm(move.source().constant());
                var instrs = new ArrayList<Instruction>();
                var addr = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Mov(new Operand.Mem(addr), imm));
                return new Pattern.TileResult(List.copyOf(instrs));
            });
    }

    /// ADD(any, CONST(1)) → mov t, a; inc t
    public static Tile incTile(TileContext ctx) {
        return new Tile("inc",
            new Pattern.MatchBinOp(OpType.ADD, new Pattern.Any(),
                new Pattern.MatchConstWhere(v -> v == 1, "one")),
            _n -> TP_MOV_RR + TP_INC,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                instrs.add(new Instruction.Op(OpCode.INC, List.of(t), List.of(t), List.of(t)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// ADD(CONST(1), any) → mov t, a; inc t
    public static Tile incTileLeft(TileContext ctx) {
        return new Tile("inc_left",
            new Pattern.MatchBinOp(OpType.ADD,
                new Pattern.MatchConstWhere(v -> v == 1, "one"),
                new Pattern.Any()),
            _n -> TP_MOV_RR + TP_INC,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                instrs.add(new Instruction.Op(OpCode.INC, List.of(t), List.of(t), List.of(t)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// SUB(any, CONST(1)) → mov t, a; dec t
    public static Tile decTile(TileContext ctx) {
        return new Tile("dec",
            new Pattern.MatchBinOp(OpType.SUB, new Pattern.Any(),
                new Pattern.MatchConstWhere(v -> v == 1, "one")),
            _n -> TP_MOV_RR + TP_DEC,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                instrs.add(new Instruction.Op(OpCode.DEC, List.of(t), List.of(t), List.of(t)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// SUB(CONST(0), any) → mov t, a; neg t (unary negation)
    public static Tile negTile(TileContext ctx) {
        return new Tile("neg",
            new Pattern.MatchBinOp(OpType.SUB,
                new Pattern.MatchConstWhere(Tiles::isZero, "zero"),
                new Pattern.Any()),
            _n -> TP_MOV_RR + TP_NEG,
            (node, holes) -> {
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                instrs.add(new Instruction.Op(OpCode.NEG, List.of(t), List.of(t), List.of(t)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// DIV(any, CONST(2^k)) → signed division by power of 2 via shift
    /// For negative dividends, rounds toward zero (matching IDIV semantics):
    ///   t = a; t2 = t >> 63; t2 >>> (64-k); t += t2; t >>= k
    public static Tile divPow2(TileContext ctx) {
        return new Tile("div_pow2",
            new Pattern.MatchBinOp(OpType.DIV, new Pattern.Any(),
                new Pattern.MatchConstWhere(v -> v > 1 && isPowerOf2(v), "pow2")),
            _n -> TP_MOV_RR + TP_MOV_RR + TP_SAR_I + TP_SHR_I + TP_ADD + TP_SAR_I,
            (node, holes) -> {
                int k = log2(((IRBinOp) node).right().constant());
                var t = ctx.freshTemp();
                var t2 = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(t, holes.get(0)));
                // t2 = t (copy for sign bit extraction)
                instrs.add(new Instruction.Mov(t2, t));
                // t2 >>= 63 (arithmetic: all 1s if negative, all 0s if positive)
                instrs.add(new Instruction.Op(
                    OpCode.SAR, List.of(t2, new Operand.Imm(63)),
                    List.of(t2), List.of(t2)));
                // t2 >>>= (64 - k) (logical shift: gives 2^k - 1 if negative, 0 if positive)
                instrs.add(new Instruction.Op(
                    OpCode.SHR, List.of(t2, new Operand.Imm(64 - k)),
                    List.of(t2), List.of(t2)));
                // t += t2 (bias for rounding toward zero)
                instrs.add(new Instruction.Op(
                    OpCode.ADD, List.of(t, t2),
                    List.of(t), List.of(t, t2)));
                // t >>= k (arithmetic shift gives the quotient)
                instrs.add(new Instruction.Op(
                    OpCode.SAR, List.of(t, new Operand.Imm(k)),
                    List.of(t), List.of(t)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// MEM(ADD(any, CONST(i32))) → mov t, [base + disp]
    public static Tile memLoadDisp(TileContext ctx) {
        return new Tile("memLoadDisp",
            new Pattern.MatchMem(new Pattern.MatchBinOp(OpType.ADD,
                new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32"))),
            _n -> TP_MOV_RM,
            (node, holes) -> {
                long disp = ((IRBinOp) ((IRMem) node).expr()).right().constant();
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var base = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Mov(t, new Operand.Mem(base, disp)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// MEM(ADD(CONST(i32), any)) → mov t, [base + disp] (commuted)
    public static Tile memLoadDispLeft(TileContext ctx) {
        return new Tile("memLoadDispLeft",
            new Pattern.MatchMem(new Pattern.MatchBinOp(OpType.ADD,
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32"),
                new Pattern.Any())),
            _n -> TP_MOV_RM,
            (node, holes) -> {
                long disp = ((IRBinOp) ((IRMem) node).expr()).left().constant();
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var base = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Mov(t, new Operand.Mem(base, disp)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// MEM(SUB(any, CONST(i32))) → mov t, [base - disp]
    public static Tile memLoadSubDisp(TileContext ctx) {
        return new Tile("memLoadSubDisp",
            new Pattern.MatchMem(new Pattern.MatchBinOp(OpType.SUB,
                new Pattern.Any(),
                new Pattern.MatchConstWhere(Tiles::fitsI32, "i32"))),
            _n -> TP_MOV_RM,
            (node, holes) -> {
                long disp = -((IRBinOp) ((IRMem) node).expr()).right().constant();
                var t = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                var base = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Mov(t, new Operand.Mem(base, disp)));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(t));
            });
    }

    /// MOVE(MEM(ADD(any, CONST(i32))), any) → mov [base+d], src
    public static Tile moveToMemDisp(TileContext ctx) {
        return new Tile("moveToMemDisp",
            new Pattern.MatchMove(
                new Pattern.MatchMem(new Pattern.MatchBinOp(OpType.ADD,
                    new Pattern.Any(),
                    new Pattern.MatchConstWhere(Tiles::fitsI32, "i32"))),
                new Pattern.Any()),
            _n -> TP_MOV_MR,
            (node, holes) -> {
                long disp = ((IRBinOp) ((IRMem) ((IRMove) node).target()).expr()).right()
                    .constant();
                var instrs = new ArrayList<Instruction>();
                var base = ctx.ensureNonImmediate(holes.get(0), instrs);
                var src = holes.get(1);
                if (src instanceof Operand.Label || src instanceof Operand.Mem) {
                    src = ctx.ensureTemp(src, instrs);
                }
                instrs.add(new Instruction.Mov(new Operand.Mem(base, disp), src));
                return new Pattern.TileResult(List.copyOf(instrs));
            });
    }

    /// MOVE(MEM(SUB(any, CONST(i32))), any) → mov [base-d], src
    public static Tile moveToMemSubDisp(TileContext ctx) {
        return new Tile("moveToMemSubDisp",
            new Pattern.MatchMove(
                new Pattern.MatchMem(new Pattern.MatchBinOp(OpType.SUB,
                    new Pattern.Any(),
                    new Pattern.MatchConstWhere(Tiles::fitsI32, "i32"))),
                new Pattern.Any()),
            _n -> TP_MOV_MR,
            (node, holes) -> {
                long disp = -((IRBinOp) ((IRMem) ((IRMove) node).target()).expr()).right()
                    .constant();
                var instrs = new ArrayList<Instruction>();
                var base = ctx.ensureNonImmediate(holes.get(0), instrs);
                var src = holes.get(1);
                if (src instanceof Operand.Label || src instanceof Operand.Mem) {
                    src = ctx.ensureTemp(src, instrs);
                }
                instrs.add(new Instruction.Mov(new Operand.Mem(base, disp), src));
                return new Pattern.TileResult(List.copyOf(instrs));
            });
    }
}
