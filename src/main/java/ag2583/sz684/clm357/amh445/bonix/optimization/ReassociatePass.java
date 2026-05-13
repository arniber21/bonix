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
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.util.ArrayList;
import java.util.List;

/// Reassociates simple associative IR trees and combines nested constants.
public final class ReassociatePass implements IrFunctionPass {

    private final IRNodeFactory f = new IRNodeFactory_c();

    @Override
    public String name() {
        return "reassociate";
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
            case IRBinOp(var opType, var left, var right) -> reassociate(opType, rewriteExpr(left), rewriteExpr(right));
            case IRMem(var inner, var memType) -> new IRMem(rewriteExpr(inner), memType);
            case IRCall(var target, var args) ->
                f.IRCall(rewriteExpr(target), args.stream().map(this::rewriteExpr).toList());
            case IRConst _, IRTemp _, IRName _, IRGet _, IRUndef _ -> expr;
            case IRESeq _ -> throw new IllegalStateException("IRESeq should not appear in lowered SSA IR");
        };
    }

    private IRExpr reassociate(OpType opType, IRExpr left, IRExpr right) {
        if (!isAssociative(opType)) {
            return new IRBinOp(opType, left, right);
        }

        List<IRExpr> terms = new ArrayList<>();
        flatten(opType, left, terms);
        flatten(opType, right, terms);

        return switch (opType) {
            case ADD -> rebuildWithTrailingConst(opType, terms, 0L, Long::sum, true);
            case MUL -> {
                long product = 1L;
                List<IRExpr> nonConsts = new ArrayList<>();
                boolean sawConst = false;
                for (IRExpr term : terms) {
                    if (term instanceof IRConst(long c)) {
                        sawConst = true;
                        product *= c;
                    } else {
                        nonConsts.add(term);
                    }
                }
                if (sawConst && product == 0L) {
                    yield f.IRConst(0);
                }
                yield rebuildProduct(nonConsts,
                    sawConst ? Maybe.some(product) : Maybe.none());
            }
            case OR -> rebuildWithTrailingConst(opType, terms, 0L, (a, b) -> a | b, true);
            case XOR -> rebuildWithTrailingConst(opType, terms, 0L, (a, b) -> a ^ b, true);
            case AND -> rebuildAnd(terms);
            default -> new IRBinOp(opType, left, right);
        };
    }

    private IRExpr rebuildWithTrailingConst(
        OpType opType,
        List<IRExpr> terms,
        long identity,
        LongAccumulator accumulator,
        boolean elideIdentity
    ) {
        List<IRExpr> nonConsts = new ArrayList<>();
        long combinedConst = identity;
        boolean sawConst = false;
        for (IRExpr term : terms) {
            if (term instanceof IRConst(long c)) {
                sawConst = true;
                combinedConst = accumulator.apply(combinedConst, c);
            } else {
                nonConsts.add(term);
            }
        }
        if (sawConst && (!elideIdentity || combinedConst != identity)) {
            nonConsts.add(f.IRConst(combinedConst));
        }
        return rebuildLeftAssociated(opType, nonConsts,
            sawConst ? Maybe.some(f.IRConst(combinedConst)) : Maybe.none(),
            identity);
    }

    private IRExpr rebuildProduct(List<IRExpr> nonConsts,
        Maybe<Long> constProduct) {
        if (constProduct instanceof Maybes.Some<Long>(Long value)
            && value != 1L) {
            nonConsts.add(f.IRConst(value));
        }
        if (nonConsts.isEmpty()) {
            return f.IRConst(constProduct.orElse(1L));
        }
        return leftAssociate(OpType.MUL, nonConsts);
    }

    private IRExpr rebuildAnd(List<IRExpr> terms) {
        List<IRExpr> nonConsts = new ArrayList<>();
        Maybe<Long> combinedConst = Maybe.none();
        for (IRExpr term : terms) {
            if (term instanceof IRConst(long c)) {
                combinedConst = combinedConst
                    .then(prev -> prev & c)
                    .orElseMaybe(() -> Maybe.some(c));
            } else {
                nonConsts.add(term);
            }
        }
        if (combinedConst instanceof Maybes.Some<Long>(Long value)) {
            if (value == 0L) {
                return f.IRConst(0);
            }
            nonConsts.add(f.IRConst(value));
        }
        if (nonConsts.isEmpty()) {
            return f.IRConst(combinedConst.orElse(0L));
        }
        return leftAssociate(OpType.AND, nonConsts);
    }

    private IRExpr rebuildLeftAssociated(
        OpType opType,
        List<IRExpr> nonConsts,
        Maybe<IRConst> combinedConst,
        long identity
    ) {
        if (nonConsts.isEmpty()) {
            return combinedConst.<IRExpr>then(c -> c).orElse(f.IRConst(identity));
        }
        return leftAssociate(opType, nonConsts);
    }

    private IRExpr leftAssociate(OpType opType, List<IRExpr> terms) {
        IRExpr current = terms.getFirst();
        for (int i = 1; i < terms.size(); i++) {
            current = new IRBinOp(opType, current, terms.get(i));
        }
        return current;
    }

    private void flatten(OpType opType, IRExpr expr, List<IRExpr> out) {
        if (expr instanceof IRBinOp(var exprOp, var left, var right) && exprOp == opType) {
            flatten(opType, left, out);
            flatten(opType, right, out);
            return;
        }
        out.add(expr);
    }

    private boolean isAssociative(OpType opType) {
        return switch (opType) {
            case ADD, MUL, AND, OR, XOR -> true;
            default -> false;
        };
    }

    @FunctionalInterface
    private interface LongAccumulator {
        long apply(long left, long right);
    }
}
