package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRESeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRGet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRLabel;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRUndef;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.MemType;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

record SThenE(List<IRStmt> S, Maybe<IRExpr> E) {

}

public final class IRLowerer {

    private final IRNodeFactory IRNodeFactory;
    private int tempCtr;

    public IRLowerer() {
        IRNodeFactory = new IRNodeFactory_c();
        tempCtr = 0;
    }

    public List<IRStmt> lower(IRNode node) {
        SThenE sThenE = lowerInternal(node);
        expectEEmpty(sThenE);
        return sThenE.S();
    }

    /**
     * Lowers an {@link IRCompUnit} by lowering each function body while preserving data sections
     * and constructors. The {@link #lower(IRNode)} path for {@link IRCompUnit} flattens everything
     * into a plain statement list and drops the data map; this method produces a well-formed
     * {@link IRCompUnit} instead.
     */
    public IRCompUnit lowerCompUnit(IRCompUnit compUnit) {
        Map<String, IRFuncDecl> loweredFuncs = new java.util.LinkedHashMap<>();
        for (IRFuncDecl func : compUnit.functions().entrySet().stream()
                .sorted(java.util.Map.Entry.comparingByKey())
                .map(java.util.Map.Entry::getValue)
                .toList()) {
            // lower(IRFuncDecl) → [IRLabel(name), ...body_stmts..., IRReturn?]
            List<IRStmt> flat = lower(func);
            List<IRStmt> body = flat.subList(1, flat.size()); // drop leading IRLabel
            loweredFuncs.put(func.name(),
                IRNodeFactory.IRFuncDecl(func.name(), IRNodeFactory.IRSeq(body)));
        }
        return new IRCompUnit(compUnit.name(), loweredFuncs, compUnit.ctors(), compUnit.dataMap());
    }

    private String makeNewTempName() {
        return "t" + tempCtr++;
    }

    private void expectEEmpty(SThenE sThenE) {
        if (sThenE.E().isPresent()) {
            throw new IllegalStateException("SThenE " + sThenE + " expression should be empty");
        }
    }

    private IRExpr expectAndGetENotEmpty(SThenE sThenE) {
        return sThenE.E().orElseThrow(
            () -> new IllegalStateException("Expression did not return expression " + sThenE)
        );
    }

    private static boolean isCommutative(OpType opType) {
        return switch (opType) {
            case ADD, MUL, AND, OR, XOR, EQ, NEQ -> true;
            default -> false;
        };
    }

    private static boolean isPureAtom(IRExpr expr) {
        return expr instanceof IRConst || expr instanceof IRTemp || expr instanceof IRName
            || expr instanceof IRGet || expr instanceof IRUndef;
    }

    private static IRBinOp canonicalizeBinOp(IRBinOp binOp) {
        if (isCommutative(binOp.opType())
            && binOp.left() instanceof IRConst
            && !(binOp.right() instanceof IRConst)) {
            return new IRBinOp(binOp.opType(), binOp.right(), binOp.left());
        }
        return binOp;
    }

    private SThenE lowerInternal(IRNode node) {
        List<IRStmt> nodes = new ArrayList<>();
        return switch (node) {
            case IRCall(IRExpr target, List<IRExpr> args) -> {
                SThenE sThenET = lowerInternal(target);
                nodes.addAll(sThenET.S());
                String targetName = makeNewTempName();
                nodes.add(IRNodeFactory.IRMove(IRNodeFactory.IRTemp(targetName),
                    expectAndGetENotEmpty(sThenET)));
                List<IRExpr> argTemps = new ArrayList<>();
                for (IRExpr arg : args) {
                    SThenE sThenEA = lowerInternal(arg);
                    nodes.addAll(sThenEA.S());
                    String argName = makeNewTempName();
                    nodes.add(IRNodeFactory.IRMove(IRNodeFactory.IRTemp(argName),
                        expectAndGetENotEmpty(sThenEA)));
                    argTemps.add(IRNodeFactory.IRTemp(argName));
                }
                nodes.add(IRNodeFactory.IRCallStmt(IRNodeFactory.IRTemp(targetName), 1, argTemps));
                yield new SThenE(nodes, Maybe.some(IRNodeFactory.IRTemp("RV1")));
            }
            case IRFuncDecl(String name, IRStmt body) -> {
                nodes.add(IRNodeFactory.IRLabel(name));
                SThenE sThenEB = lowerInternal(body);
                expectEEmpty(sThenEB);
                nodes.addAll(sThenEB.S());
                List<IRStmt> bodyStmts = sThenEB.S();
                if (bodyStmts.isEmpty() || !(bodyStmts.getLast() instanceof IRReturn)) {
                    nodes.add(IRNodeFactory.IRReturn());
                }
                yield new SThenE(nodes, Maybe.none());
            }
            case IRCallStmt(IRExpr target, long nReturns, List<IRExpr> args) -> {
                SThenE sThenET = lowerInternal(target);
                nodes.addAll(sThenET.S());
                List<IRExpr> argTemps = new ArrayList<>();
                for (IRExpr arg : args) {
                    SThenE sThenEA = lowerInternal(arg);
                    nodes.addAll(sThenEA.S());
                    String argName = makeNewTempName();
                    nodes.add(IRNodeFactory.IRMove(IRNodeFactory.IRTemp(argName),
                        expectAndGetENotEmpty(sThenEA)));
                    argTemps.add(IRNodeFactory.IRTemp(argName));
                }
                nodes.add(
                    IRNodeFactory.IRCallStmt(target, nReturns, argTemps));
                yield new SThenE(nodes, Maybe.none());
            }
            case IRReturn(List<IRExpr> rets) -> {
                List<String> retTemps = new ArrayList<>();
                for (IRExpr ret : rets) {
                    SThenE sThenER = lowerInternal(ret);
                    nodes.addAll(sThenER.S());
                    String retName = makeNewTempName();
                    nodes.add(IRNodeFactory.IRMove(IRNodeFactory.IRTemp(retName),
                        expectAndGetENotEmpty(sThenER)));
                    retTemps.add(retName);
                }
                List<IRExpr> rvTemps = new ArrayList<>();
                for (int i = 0; i < retTemps.size(); i++) {
                    IRTemp rv = IRNodeFactory.IRTemp("_RV" + (i + 1));
                    nodes.add(IRNodeFactory.IRMove(rv, IRNodeFactory.IRTemp(retTemps.get(i))));
                    rvTemps.add(rv);
                }
                nodes.add(IRNodeFactory.IRReturn(rvTemps));
                yield new SThenE(nodes, Maybe.none());
            }
            case IRExp(IRExpr expr) -> {
                SThenE sThenE = lowerInternal(expr);
                nodes.addAll(sThenE.S());
                yield new SThenE(nodes, Maybe.none());
            }
            case IRMove(IRExpr target, IRExpr source) -> {
                SThenE sThenET = lowerInternal(target);
                SThenE sThenES = lowerInternal(source);
                if (sThenET.S().isEmpty()) {
                    nodes.addAll(sThenES.S());
                    nodes.add(IRNodeFactory.IRMove(expectAndGetENotEmpty(sThenET),
                        expectAndGetENotEmpty(sThenES)));
                    yield new SThenE(nodes, Maybe.none());
                }

                nodes.addAll(sThenET.S());
                String name = makeNewTempName();
                IRMem destMem = (IRMem) expectAndGetENotEmpty(sThenET);
                nodes.add(IRNodeFactory.IRMove(IRNodeFactory.IRTemp(name), destMem.expr()));
                nodes.addAll(sThenES.S());
                nodes.add(IRNodeFactory.IRMove(IRNodeFactory.IRMem(IRNodeFactory.IRTemp(name)),
                    expectAndGetENotEmpty(sThenES)));
                yield new SThenE(nodes, Maybe.none());
            }
            case IRBinOp(OpType opType, IRExpr left, IRExpr right) -> {
                IRBinOp canonical = canonicalizeBinOp(new IRBinOp(opType, left, right));
                SThenE sThenEL = lowerInternal(left);
                SThenE sThenER = lowerInternal(right);
                if (canonical != left) {
                    sThenEL = lowerInternal(canonical.left());
                    sThenER = lowerInternal(canonical.right());
                }
                nodes.addAll(sThenEL.S());
                IRExpr loweredLeft = expectAndGetENotEmpty(sThenEL);
                if (!isPureAtom(loweredLeft)) {
                    String name = makeNewTempName();
                    nodes.add(IRNodeFactory.IRMove(IRNodeFactory.IRTemp(name), loweredLeft));
                    loweredLeft = IRNodeFactory.IRTemp(name);
                }
                nodes.addAll(sThenER.S());
                yield new SThenE(nodes, Maybe.some(IRNodeFactory.IRBinOp(
                    canonical.opType(), loweredLeft, expectAndGetENotEmpty(sThenER))));
            }
            case IRMem(IRExpr expr, MemType memType) -> {
                SThenE sThenE = lowerInternal(expr);
                yield new SThenE(sThenE.S(), Maybe.some(
                    IRNodeFactory.IRMem(expectAndGetENotEmpty(sThenE))));
            }
            case IRCJump(IRExpr cond, String trueLabel, String falseLabel) -> {
                SThenE sThenE = lowerInternal(cond);
                nodes.addAll(sThenE.S());
                nodes.add(
                    IRNodeFactory.IRCJump(expectAndGetENotEmpty(sThenE), trueLabel, falseLabel));
                yield new SThenE(nodes, Maybe.none());
            }
            case IRJump(IRExpr target1) -> {
                SThenE sThenE = lowerInternal(target1);
                nodes.addAll(sThenE.S());
                nodes.add(IRNodeFactory.IRJump(expectAndGetENotEmpty(sThenE)));
                yield new SThenE(nodes, Maybe.none());
            }
            case IRLabel irLabel -> {
                nodes.add(irLabel);
                yield new SThenE(nodes, Maybe.none());
            }
            case IRTemp irTemp -> {
                yield new SThenE(nodes, Maybe.some(irTemp));
            }
            case IRName irName -> {
                yield new SThenE(nodes, Maybe.some(irName));
            }
            case IRConst irConst -> {
                yield new SThenE(nodes, Maybe.some(irConst));
            }
            case IRGet irGet -> {
                yield new SThenE(nodes, Maybe.some(irGet));
            }
            case IRUndef irUndef -> {
                yield new SThenE(nodes, Maybe.some(irUndef));
            }
            case IRESeq(IRStmt stmt, IRExpr expr) -> {
                SThenE sThenE = lowerInternal(stmt);
                nodes.addAll(sThenE.S());
                expectEEmpty(sThenE);
                sThenE = lowerInternal(expr);
                nodes.addAll(sThenE.S());
                yield new SThenE(nodes, sThenE.E());
            }
            case IRSet(String var, IRExpr value) -> {
                SThenE sThenE = lowerInternal(value);
                nodes.addAll(sThenE.S());
                nodes.add(IRNodeFactory.IRSet(var, expectAndGetENotEmpty(sThenE)));
                yield new SThenE(nodes, Maybe.none());
            }
            case IRSeq(List<IRStmt> stmts) -> {
                for (IRStmt stmt : stmts) {
                    SThenE sThenE = lowerInternal(stmt);
                    nodes.addAll(sThenE.S());
                    expectEEmpty(sThenE);
                }
                yield new SThenE(nodes, Maybe.none());
            }
            case IRPhi phi -> {
                // φ nodes only exist in SSA form; pass through unchanged during lowering.
                nodes.add(phi);
                yield new SThenE(nodes, Maybe.none());
            }
            case IRCompUnit irCompUnit -> {
                for (IRFuncDecl funcDecl : irCompUnit.functions().values()) {
                    SThenE sThenEF = lowerInternal(funcDecl);
                    expectEEmpty(sThenEF);
                    nodes.addAll(sThenEF.S());
                }
                yield new SThenE(nodes, Maybe.none());
            }
        };
    }
}
