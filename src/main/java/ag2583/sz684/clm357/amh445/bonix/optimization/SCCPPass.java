package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRESeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRGet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRUndef;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/// Sparse Conditional Constant Propagation (CP variant — drops the
/// edge-executability "C" of full SCCP for implementation simplicity).
///
/// **Requires SSA form.** Iterates the temp lattice (TOP / CONST(v) /
/// BOTTOM) to fixed point over all statements, then rewrites every
/// constant-valued use to an `IRConst` and every constant-conditioned
/// `IRCJump` to an unconditional `IRJump`. The follow-up `SimplifyCFGPass`
/// then prunes the now-unreachable target.
///
/// Cut from full SCCP: without edge tracking, a phi like `phi(1, 2)` from
/// two branches always degrades to BOTTOM even when one branch is
/// statically dead. The dead-branch case still gets cleaned by the
/// subsequent SimplifyCFG → DCE chain after CJUMP-folding here.
public final class SCCPPass implements IrFunctionPass {

    @Override
    public String name() {
        return "sccp";
    }

    @Override
    public PassResult<SsaFunction> run(SsaFunction function,
        AnalysisManager<SsaFunction> analyses) {
        analyses.getOrCompute(IrAnalyses.CFG);

        Map<String, CV> values = new HashMap<>();

        boolean lattcChanged = true;
        while (lattcChanged) {
            lattcChanged = false;
            for (CFG.BasicBlock b : function.cfg().blocks()) {
                for (IRStmt s : b.allStmts()) {
                    if (updateLattice(s, values)) {
                        lattcChanged = true;
                    }
                }
            }
        }

        // Rewrite phase.
        List<CFG.BasicBlock> rewritten = new ArrayList<>(
            function.cfg().blocks().size());
        boolean changed = false;
        for (CFG.BasicBlock b : function.cfg().blocks()) {
            List<IRStmt> newAll = new ArrayList<>(b.allStmts().size());
            boolean blockChanged = false;
            for (IRStmt s : b.allStmts()) {
                IRStmt rs = rewriteStmt(s, values);
                if (!rs.equals(s)) {
                    blockChanged = true;
                }
                newAll.add(rs);
            }
            if (blockChanged) {
                changed = true;
                rewritten.add(splitBodyAndTerminal(b.label(), newAll));
            } else {
                rewritten.add(b);
            }
        }

        if (!changed) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(function.rebuild(rewritten).canonicalize(),
            PreservedAnalyses.none());
    }

    // --- Lattice ---------------------------------------------------------

    private enum Tag {TOP, CONST, BOTTOM}

    private record CV(Tag tag, long value) {

        static final CV TOP = new CV(Tag.TOP, 0);
        static final CV BOTTOM = new CV(Tag.BOTTOM, 0);

        static CV constant(long v) {
            return new CV(Tag.CONST, v);
        }
    }

    private static CV meet(CV a, CV b) {
        if (a.tag() == Tag.TOP) return b;
        if (b.tag() == Tag.TOP) return a;
        if (a.tag() == Tag.BOTTOM || b.tag() == Tag.BOTTOM) return CV.BOTTOM;
        // both CONST
        return a.value() == b.value() ? a : CV.BOTTOM;
    }

    // --- Lattice update --------------------------------------------------

    private static boolean updateLattice(IRStmt stmt,
        Map<String, CV> values) {
        return switch (stmt) {
            case IRMove(IRTemp(String t), IRExpr src) -> {
                CV n = evaluate(src, values);
                CV old = values.getOrDefault(t, CV.TOP);
                if (!n.equals(old)) {
                    values.put(t, n);
                    yield true;
                }
                yield false;
            }
            case IRPhi(String t, Map<String, String> sources) -> {
                CV joined = CV.TOP;
                for (String src : sources.values()) {
                    joined = meet(joined,
                        values.getOrDefault(src, CV.BOTTOM));
                }
                CV old = values.getOrDefault(t, CV.TOP);
                if (!joined.equals(old)) {
                    values.put(t, joined);
                    yield true;
                }
                yield false;
            }
            default -> false;
        };
    }

    private static CV evaluate(IRExpr expr, Map<String, CV> values) {
        return switch (expr) {
            case IRConst(long v) -> CV.constant(v);
            case IRTemp(String name) -> values.getOrDefault(name, CV.BOTTOM);
            case IRBinOp(OpType op, IRExpr l, IRExpr r) -> {
                CV lv = evaluate(l, values);
                CV rv = evaluate(r, values);
                if (lv.tag() == Tag.TOP || rv.tag() == Tag.TOP) yield CV.TOP;
                if (lv.tag() == Tag.CONST && rv.tag() == Tag.CONST) {
                    Maybe<Long> folded = fold(op, lv.value(), rv.value());
                    yield folded instanceof Maybes.Some<Long>(Long v)
                        ? CV.constant(v)
                        : CV.BOTTOM;
                }
                yield CV.BOTTOM;
            }
            // Memory loads, calls, names, get/undef: not statically known.
            case IRMem _, IRCall _, IRName _, IRGet _, IRUndef _ -> CV.BOTTOM;
            case IRESeq _ -> CV.BOTTOM;
        };
    }

    private static Maybe<Long> fold(OpType op, long l, long r) {
        return switch (op) {
            case ADD -> Maybe.some(l + r);
            case SUB -> Maybe.some(l - r);
            case MUL -> Maybe.some(l * r);
            case DIV -> r == 0 ? Maybe.none() : Maybe.some(l / r);
            case MOD -> r == 0 ? Maybe.none() : Maybe.some(l % r);
            case AND -> Maybe.some(l & r);
            case OR -> Maybe.some(l | r);
            case XOR -> Maybe.some(l ^ r);
            case LSHIFT -> Maybe.some(l << r);
            case RSHIFT -> Maybe.some(l >>> r);
            case ARSHIFT -> Maybe.some(l >> r);
            case EQ -> Maybe.some(l == r ? 1L : 0L);
            case NEQ -> Maybe.some(l != r ? 1L : 0L);
            case LT -> Maybe.some(l < r ? 1L : 0L);
            case ULT -> Maybe.some(Long.compareUnsigned(l, r) < 0 ? 1L : 0L);
            case GT -> Maybe.some(l > r ? 1L : 0L);
            case LEQ -> Maybe.some(l <= r ? 1L : 0L);
            case GEQ -> Maybe.some(l >= r ? 1L : 0L);
            case HMUL -> Maybe.some(Math.multiplyHigh(l, r));
        };
    }

    // --- Rewrite ---------------------------------------------------------

    private static IRStmt rewriteStmt(IRStmt stmt, Map<String, CV> values) {
        return switch (stmt) {
            // IRTemp targets are defs — never rewrite them to a constant.
            case IRMove(IRTemp t, IRExpr src) ->
                new IRMove(t, rewriteExpr(src, values));
            // For mem targets, rewrite the address (a use) but keep the IRMem.
            case IRMove(IRMem(IRExpr addr, var memType), IRExpr src) ->
                new IRMove(new IRMem(rewriteExpr(addr, values), memType),
                    rewriteExpr(src, values));
            case IRMove(IRExpr target, IRExpr src) ->
                new IRMove(target, rewriteExpr(src, values));
            case IRCJump(IRExpr cond, String tl, String fl) -> {
                IRExpr c = rewriteExpr(cond, values);
                // Only fold to an unconditional jump when both branch labels
                // exist — a null falseLabel means "fall through to next
                // block" which we can't materialize without knowing that
                // block's label. Leave the CJUMP for SimplifyCFG to handle.
                if (stmt instanceof IRCJump original
                    && c instanceof IRConst(long v)
                    && original.hasFalseLabel()) {
                    yield new IRJump(new IRName(v != 0 ? tl : fl));
                }
                yield new IRCJump(c, tl, fl);
            }
            case IRReturn(List<IRExpr> rets) -> new IRReturn(
                rets.stream().map(e -> rewriteExpr(e, values)).toList());
            case IRCallStmt(IRExpr target, long n, List<IRExpr> args) ->
                new IRCallStmt(rewriteExpr(target, values), n,
                    args.stream().map(a -> rewriteExpr(a, values)).toList());
            case IRExp(IRExpr e) -> new IRExp(rewriteExpr(e, values));
            case IRSet(String name, IRExpr v) ->
                new IRSet(name, rewriteExpr(v, values));
            default -> stmt;
        };
    }

    private static IRExpr rewriteExpr(IRExpr expr, Map<String, CV> values) {
        return switch (expr) {
            case IRTemp(String name) -> {
                CV v = values.getOrDefault(name, CV.BOTTOM);
                yield v.tag() == Tag.CONST
                    ? new IRConst(v.value())
                    : expr;
            }
            case IRBinOp(OpType op, IRExpr l, IRExpr r) -> new IRBinOp(op,
                rewriteExpr(l, values), rewriteExpr(r, values));
            case IRMem(IRExpr addr, var memType) -> new IRMem(
                rewriteExpr(addr, values), memType);
            case IRCall(IRExpr target, List<IRExpr> args) -> new IRCall(
                rewriteExpr(target, values),
                args.stream().map(a -> rewriteExpr(a, values)).toList());
            default -> expr;
        };
    }

    private static CFG.BasicBlock splitBodyAndTerminal(String label,
        List<IRStmt> all) {
        if (all.isEmpty()) {
            return new CFG.BasicBlock(label, List.of(), Maybe.none());
        }
        IRStmt last = all.get(all.size() - 1);
        if (last instanceof IRJump || last instanceof IRCJump
            || last instanceof IRReturn) {
            return new CFG.BasicBlock(label,
                all.subList(0, all.size() - 1), Maybe.some(last));
        }
        return new CFG.BasicBlock(label, all, Maybe.none());
    }
}
