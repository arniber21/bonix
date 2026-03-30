package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.backend.Pattern.Tile;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static ag2583.sz684.clm357.amh445.bonix.backend.TileContext.collectTemps;

/// Tile catalogue for x86-64 instruction selection.
///
/// Each factory method takes a [TileContext] and returns a [Pattern.Tile].
/// The emitter lambda captures `ctx` for temp allocation and operand helpers.
/// [all(TileContext)] returns every tile for DP-based tiling.
public final class Tiles {

    private Tiles() {}

    /// All tiles available for instruction selection.
    public static List<Tile> all(TileContext ctx) {
        return List.of(
            // Expression tiles
            constSmall(ctx), constLarge(ctx), temp(ctx), name(ctx), memLoad(ctx),
            add(ctx), sub(ctx), and_(ctx), or_(ctx), xor_(ctx),
            mul(ctx), hmul(ctx), div(ctx), mod(ctx),
            lshift(ctx), rshift(ctx), arshift(ctx),
            eq(ctx), neq(ctx), lt(ctx), gt(ctx), leq(ctx), geq(ctx), ult(ctx),
            // Statement tiles
            label(ctx), jumpName(ctx), jumpAny(ctx),
            moveToTemp(ctx), moveToMem(ctx),
            cjumpEq(ctx), cjumpNeq(ctx), cjumpLt(ctx), cjumpGt(ctx),
            cjumpLeq(ctx), cjumpGeq(ctx), cjumpUlt(ctx),
            cjumpFallback(ctx),
            expDiscard(ctx),
            // Fancy multi-node tiles
            vfmadd132pd(ctx)
        );
    }

    /// CONST that fits in 32 bits → immediate operand, no instructions.
    public static Tile constSmall(TileContext ctx) {
        return new Tile("constSmall",
            new Pattern.MatchConstWhere(
                v -> v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE,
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
            _n -> 1,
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

    // ── MUL: two-operand imul ────────────────────────────────────────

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

    // ── HMUL: single-operand imul, result in RDX ─────────────────────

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

    // ── DIV: idiv, quotient from RAX ─────────────────────────────────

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

    // ── MOD: idiv, remainder from RDX ────────────────────────────────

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
            _n -> 1,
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
            _n -> 2,
            (node, holes) -> {
                var cj = (IRCJump) node;
                var instrs = new ArrayList<Instruction>();
                var cond = ctx.ensureNonImmediate(holes.get(0), instrs);
                instrs.add(new Instruction.Op(
                    OpCode.CMP, List.of(cond, new Operand.Imm(1)),
                    List.of(), collectTemps(cond)
                ));
                instrs.add(new Instruction.Jump(
                    OpCode.JE, new Operand.Label(cj.trueLabel()),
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

    /// Matches `ADD(MUL(a, b), c)` and emits `vfmadd132pd`.
    private static Tile vfmadd132pd(TileContext ctx) {
        return new Tile(
            "vfmadd132pd",
            new Pattern.MatchBinOp(
                OpType.ADD,
                new Pattern.MatchBinOp(
                    OpType.MUL,
                    new Pattern.Any(),
                    new Pattern.Any()
                ),
                new Pattern.Any()
            ),
            _node -> 1,
            (node, holes) -> {
                var a = holes.get(0);
                var b = holes.get(1);
                var c = holes.get(2);
                var dst = ctx.freshTemp();
                var instrs = new ArrayList<Instruction>();
                instrs.add(new Instruction.Mov(dst, a));
                instrs.add(new Instruction.Op(
                    OpCode.VFMADD132PD,
                    List.of(dst, c, b),
                    List.of(dst),
                    Stream.of(dst, c, b)
                        .flatMap(op -> op.temps().stream())
                        .toList()
                ));
                return new Pattern.TileResult(List.copyOf(instrs), Maybe.some(dst));
            });
    }
}
