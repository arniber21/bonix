package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;

import java.util.List;
import java.util.Map;

public interface IRNodeFactory {

    IRBinOp IRBinOp(OpType type, IRExpr left, IRExpr right);

    IRCall IRCall(IRExpr target, IRExpr... args);

    IRCall IRCall(IRExpr target, List<IRExpr> args);

    IRCJump IRCJump(IRExpr expr, String trueLabel);

    IRCJump IRCJump(IRExpr expr, String trueLabel, String falseLabel);

    IRCompUnit IRCompUnit(String name);

    IRCompUnit IRCompUnit(String name, Map<String, IRFuncDecl> functions);

    IRConst IRConst(long value);

    IRESeq IRESeq(IRStmt stmt, IRExpr expr);

    IRExp IRExp(IRExpr expr);

    IRFuncDecl IRFuncDecl(String name, IRStmt stmt);

    IRJump IRJump(IRExpr expr);

    IRLabel IRLabel(String name);

    IRMem IRMem(IRExpr expr);

    IRCallStmt IRCallStmt(IRExpr target, long nReturns, List<IRExpr> args);

    IRMove IRMove(IRExpr target, IRExpr expr);

    IRName IRName(String name);

    IRSet IRSet(String var, IRExpr value);

    IRGet IRGet(String var);

    IRUndef IRUndef();

    IRReturn IRReturn(List<IRExpr> rets);

    IRReturn IRReturn(IRExpr... rets);

    IRSeq IRSeq(IRStmt... stmts);

    IRSeq IRSeq(List<IRStmt> stmts);

    IRTemp IRTemp(String name);
}
