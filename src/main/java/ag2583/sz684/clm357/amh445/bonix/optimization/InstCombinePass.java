package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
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
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.ArrayList;
import java.util.List;

/// Local algebraic simplification and constant folding for SSA IR expressions.
public final class InstCombinePass implements IrFunctionPass {

    private final IRNodeFactory f = new IRNodeFactory_c();

    @Override
    public String name() {
        return "instcombine";
    }

    @Override
    public PassResult<SsaFunction> run(
        SsaFunction function,
        AnalysisManager<SsaFunction> analyses
    ) {
        analyses.getOrCompute(IrAnalyses.CFG);

        List<CFG.BasicBlock> rewritten = new ArrayList<>(function.cfg().blocks().size());
        boolean changed = false;

        for (CFG.BasicBlock block : function.cfg().blocks()) {
            List<IRStmt> newBody = new ArrayList<>(block.body().size());
            for (IRStmt stmt : block.body()) {
                IRStmt rewrittenStmt = rewriteStmt(stmt);
                changed |= !rewrittenStmt.equals(stmt);
                newBody.add(rewrittenStmt);
            }

            var newTerminal = block.terminal().then(this::rewriteStmt);
            changed |= !newTerminal.equals(block.terminal());
            rewritten.add(changed
                ? new CFG.BasicBlock(block.label(), newBody, newTerminal)
                : block);
        }

        if (!changed) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(function.rebuild(rewritten).canonicalize(), PreservedAnalyses.none());
    }

    private IRStmt rewriteStmt(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(var target, var source) -> f.IRMove(rewriteExpr(target), rewriteExpr(source));
            case IRCJump(var cond, var trueLabel, var falseLabel) -> new IRCJump(
                rewriteExpr(cond), trueLabel, falseLabel);
            case IRReturn(var rets) -> f.IRReturn(rets.stream().map(this::rewriteExpr).toList());
            case IRCallStmt(var target, var nReturns, var args) ->
                f.IRCallStmt(rewriteExpr(target), nReturns, args.stream().map(this::rewriteExpr).toList());
            case IRExp(var expr) -> f.IRExp(rewriteExpr(expr));
            case IRSet(var shadowVar, var value) -> f.IRSet(shadowVar, rewriteExpr(value));
            case IRJump _, IRPhi _, ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRLabel _ -> stmt;
            case ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq _ ->
                throw new IllegalStateException("IRSeq should not appear in lowered SSA IR");
        };
    }

    private IRExpr rewriteExpr(IRExpr expr) {
        return switch (expr) {
            case IRBinOp(var opType, var left, var right) -> {
                Maybe<IRExpr> divisibilityTest =
                    tryRewritePow2DivisibilityComparison(opType, left, right);
                if (divisibilityTest instanceof
                    ag2583.sz684.clm357.amh445.util.maybe.Maybes.Some<IRExpr>(
                    IRExpr rewritten)) {
                    yield rewritten;
                }
                yield combineBinOp(opType, rewriteExpr(left), rewriteExpr(right));
            }
            case IRMem(var inner, var memType) -> new IRMem(rewriteExpr(inner), memType);
            case IRCall(var target, var args) ->
                f.IRCall(rewriteExpr(target), args.stream().map(this::rewriteExpr).toList());
            case IRConst _, IRTemp _, IRName _, IRGet _, IRUndef _ -> expr;
            case IRESeq _ -> throw new IllegalStateException("IRESeq should not appear in lowered SSA IR");
        };
    }

    /// Strength reduction for divisibility tests of the form
    /// `((x / 2^k) * 2^k) == x`, which appear in Collatz-style parity checks.
    /// For two's-complement signed ints, this is equivalent to testing that
    /// the low k bits are zero.
    private Maybe<IRExpr> tryRewritePow2DivisibilityComparison(OpType opType,
        IRExpr left, IRExpr right) {
        if (opType != OpType.EQ && opType != OpType.NEQ) {
            return Maybe.none();
        }

        return rewritePow2DivisibilityComparisonSide(opType, left, right)
            .orElseMaybe(() ->
                rewritePow2DivisibilityComparisonSide(opType, right, left));
    }

    private Maybe<IRExpr> rewritePow2DivisibilityComparisonSide(OpType opType,
        IRExpr roundTrip, IRExpr original) {
        return extractPow2DivRoundTrip(roundTrip)
            .onlyIf(match -> match.value().equals(original))
            .then(match -> {
                IRExpr value = rewriteExpr(match.value());
                IRExpr masked = combineBinOp(OpType.AND, value,
                    f.IRConst(match.divisor() - 1));
                return combineBinOp(opType, masked, f.IRConst(0));
            });
    }

    private Maybe<Pow2DivRoundTrip> extractPow2DivRoundTrip(IRExpr expr) {
        if (!(expr instanceof IRBinOp(var opType, var left, var right))
            || opType != OpType.MUL) {
            return Maybe.none();
        }

        return matchMulDivBySamePow2(left, right)
            .orElseMaybe(() -> matchMulDivBySamePow2(right, left));
    }

    private Maybe<Pow2DivRoundTrip> matchMulDivBySamePow2(IRExpr maybeDiv,
        IRExpr maybeConst) {
        if (!(maybeConst instanceof IRConst(long divisor)) || divisor <= 1
            || log2IfPow2(maybeConst) < 0) {
            return Maybe.none();
        }
        if (!(maybeDiv instanceof IRBinOp(var opType, var dividend, var divRhs))
            || opType != OpType.DIV
            || !(divRhs instanceof IRConst(long divConst))
            || divConst != divisor) {
            return Maybe.none();
        }
        return Maybe.some(new Pow2DivRoundTrip(dividend, divisor));
    }

    private record Pow2DivRoundTrip(IRExpr value, long divisor) {}

    private IRExpr combineBinOp(OpType opType, IRExpr left, IRExpr right) {
        if (left instanceof IRConst(long l) && right instanceof IRConst(long r)) {
            return foldConstants(opType, l, r);
        }

        return switch (opType) {
            case ADD -> {
                if (isConst(right, 0)) yield left;
                if (isConst(left, 0)) yield right;
                yield new IRBinOp(opType, left, right);
            }
            case SUB -> isConst(right, 0) ? left : new IRBinOp(opType, left, right);
            case MUL -> {
                if (isConst(right, 1)) yield left;
                if (isConst(left, 1)) yield right;
                if (isConst(right, 0) || isConst(left, 0)) yield f.IRConst(0);
                // Strength reduction: x * 2^k → x << k.
                int rk = log2IfPow2(right);
                if (rk >= 0) yield new IRBinOp(OpType.LSHIFT, left, f.IRConst(rk));
                int lk = log2IfPow2(left);
                if (lk >= 0) yield new IRBinOp(OpType.LSHIFT, right, f.IRConst(lk));
                yield new IRBinOp(opType, left, right);
            }
            case DIV -> {
                // Strength reduction: x / 2^k (signed) → sign-corrected
                // arithmetic shift. The expression `x + ((x >>> 63) & (2^k - 1))`
                // adjusts negative dividends so that (after ARSHIFT k) the
                // result rounds toward zero like Eta's `/`.
                int k = log2IfPow2(right);
                if (k > 0) {
                    if (k == 1) {
                        // Slightly tighter sequence for /2: shift sign-bit
                        // into a 0-or-1 bias.
                        IRExpr bias = new IRBinOp(OpType.RSHIFT, left, f.IRConst(63));
                        yield new IRBinOp(OpType.ARSHIFT,
                            new IRBinOp(OpType.ADD, left, bias),
                            f.IRConst(1));
                    }
                    IRExpr signMask = new IRBinOp(OpType.ARSHIFT, left, f.IRConst(63));
                    IRExpr bias = new IRBinOp(OpType.AND, signMask, f.IRConst((1L << k) - 1));
                    yield new IRBinOp(OpType.ARSHIFT,
                        new IRBinOp(OpType.ADD, left, bias),
                        f.IRConst(k));
                }
                yield new IRBinOp(opType, left, right);
            }
            case MOD -> {
                // x % 2^k (signed): compute x - ((x / 2^k) << k). We expand
                // by reusing the strength-reduced DIV sequence inline.
                int k = log2IfPow2(right);
                if (k > 0) {
                    IRExpr signMask = new IRBinOp(OpType.ARSHIFT, left, f.IRConst(63));
                    IRExpr bias = new IRBinOp(OpType.AND, signMask, f.IRConst((1L << k) - 1));
                    IRExpr quotient = new IRBinOp(OpType.ARSHIFT,
                        new IRBinOp(OpType.ADD, left, bias),
                        f.IRConst(k));
                    IRExpr product = new IRBinOp(OpType.LSHIFT, quotient, f.IRConst(k));
                    yield new IRBinOp(OpType.SUB, left, product);
                }
                yield new IRBinOp(opType, left, right);
            }
            case AND -> {
                if (isConst(right, 0) || isConst(left, 0)) yield f.IRConst(0);
                yield new IRBinOp(opType, left, right);
            }
            case OR -> {
                if (isConst(right, 0)) yield left;
                if (isConst(left, 0)) yield right;
                yield new IRBinOp(opType, left, right);
            }
            case XOR -> {
                if (isConst(right, 0)) yield left;
                if (isConst(left, 0)) yield right;
                yield new IRBinOp(opType, left, right);
            }
            case LSHIFT, RSHIFT, ARSHIFT -> isConst(right, 0) ? left : new IRBinOp(opType, left, right);
            case EQ, NEQ, LT, GT, LEQ, GEQ -> simplifyReflexiveComparison(opType, left, right);
            default -> new IRBinOp(opType, left, right);
        };
    }

    private IRExpr simplifyReflexiveComparison(OpType opType, IRExpr left, IRExpr right) {
        if (!isObviouslyPure(left) || !isObviouslyPure(right) || !left.equals(right)) {
            return new IRBinOp(opType, left, right);
        }
        return switch (opType) {
            case EQ, LEQ, GEQ -> f.IRConst(1);
            case NEQ, LT, GT -> f.IRConst(0);
            default -> new IRBinOp(opType, left, right);
        };
    }

    private IRExpr foldConstants(OpType opType, long left, long right) {
        return switch (opType) {
            case ADD -> f.IRConst(left + right);
            case SUB -> f.IRConst(left - right);
            case MUL -> f.IRConst(left * right);
            case HMUL -> f.IRConst(Math.multiplyHigh(left, right));
            case DIV -> right == 0 ? new IRBinOp(opType, f.IRConst(left), f.IRConst(right)) : f.IRConst(left / right);
            case MOD -> right == 0 ? new IRBinOp(opType, f.IRConst(left), f.IRConst(right)) : f.IRConst(left % right);
            case AND -> f.IRConst(left & right);
            case OR -> f.IRConst(left | right);
            case XOR -> f.IRConst(left ^ right);
            case LSHIFT -> f.IRConst(left << right);
            case RSHIFT -> f.IRConst(left >>> right);
            case ARSHIFT -> f.IRConst(left >> right);
            case EQ -> f.IRConst(left == right ? 1 : 0);
            case NEQ -> f.IRConst(left != right ? 1 : 0);
            case LT -> f.IRConst(left < right ? 1 : 0);
            case ULT -> f.IRConst(Long.compareUnsigned(left, right) < 0 ? 1 : 0);
            case GT -> f.IRConst(left > right ? 1 : 0);
            case LEQ -> f.IRConst(left <= right ? 1 : 0);
            case GEQ -> f.IRConst(left >= right ? 1 : 0);
        };
    }

    private boolean isConst(IRExpr expr, long value) {
        return expr instanceof IRConst(long constant) && constant == value;
    }

    /// log2 of a positive power of two, or -1.
    private static int log2IfPow2(IRExpr expr) {
        if (!(expr instanceof IRConst(long n))) return -1;
        if (n <= 0) return -1;
        if ((n & (n - 1)) != 0) return -1;
        return Long.numberOfTrailingZeros(n);
    }

    private boolean isObviouslyPure(IRExpr expr) {
        return switch (expr) {
            case IRConst _, IRTemp _, IRName _, IRGet _, IRUndef _ -> true;
            case IRBinOp(_, var left, var right) -> isObviouslyPure(left) && isObviouslyPure(right);
            case IRMem _, IRCall _ -> false;
            case IRESeq _ -> throw new IllegalStateException("IRESeq should not appear in lowered SSA IR");
        };
    }
}
