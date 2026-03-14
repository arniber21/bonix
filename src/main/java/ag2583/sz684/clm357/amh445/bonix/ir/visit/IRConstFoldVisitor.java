package ag2583.sz684.clm357.amh445.bonix.ir.visit;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import java.util.List;

public class IRConstFoldVisitor extends IRVisitor {

    public IRConstFoldVisitor(IRNodeFactory inf) {
        super(inf);
    }

    @Override
    protected IRNode leave(IRNode parent, IRNode n, IRNode n2, IRVisitor v) {
        if (n2 instanceof IRBinOp) {
            return foldBinOp((IRBinOp) n2);
        }
        if (n2 instanceof IRCJump) {
            return foldCJump((IRCJump) n2);
        }
        return n2;
    }

    private IRNode foldBinOp(IRBinOp binOp) {
        IRExpr left = binOp.left();
        IRExpr right = binOp.right();

        if (!left.isConstant() || !right.isConstant()) {
            return binOp;
        }

        long lv = left.constant();
        long rv = right.constant();

        if ((binOp.opType() == OpType.DIV || binOp.opType() == OpType.MOD)
            && rv == 0) {
            return binOp; // we want this to fail at runtime, not compile time
        }
        return inf.IRConst(switch (binOp.opType()) {
            case ADD -> lv + rv;
            case SUB -> lv - rv;
            case MUL -> lv * rv;
            case HMUL -> Math.multiplyHigh(lv, rv);
            case DIV -> lv / rv;
            case MOD -> lv % rv;
            case AND -> lv & rv;
            case OR -> lv | rv;
            case XOR -> lv ^ rv;
            case LSHIFT -> lv << rv;
            case RSHIFT -> lv >>> rv;
            case ARSHIFT -> lv >> rv;
            case EQ -> lv == rv ? 1L : 0L;
            case NEQ -> lv != rv ? 1L : 0L;
            case LT -> lv < rv ? 1L : 0L;
            case ULT -> Long.compareUnsigned(lv, rv) < 0 ? 1L : 0L;
            case GT -> lv > rv ? 1L : 0L;
            case LEQ -> lv <= rv ? 1L : 0L;
            case GEQ -> lv >= rv ? 1L : 0L;
        });
    }

    private IRNode foldCJump(IRCJump cj) {
        IRExpr c = cj.cond();
        if (!c.isConstant()) {
            return cj;
        }
        long cv = c.constant();
        String label = cv != 0 ? cj.trueLabel() : cj.falseLabel();
        return label == null ? inf.IRSeq(List.of())
            : inf.IRJump(inf.IRName(label));
    }
}
