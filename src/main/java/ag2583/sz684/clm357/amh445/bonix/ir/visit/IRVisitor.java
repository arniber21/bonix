package ag2583.sz684.clm357.amh445.bonix.ir.visit;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.util.Copy;
import ag2583.sz684.clm357.amh445.util.polyglot.util.InternalCompilerError;

public abstract class IRVisitor implements Copy<IRVisitor> {

    protected IRNodeFactory inf;

    public IRVisitor(IRNodeFactory inf) {
        this.inf = inf;
    }

    public IRNodeFactory nodeFactory() {
        return inf;
    }

    /** Recursively traverse the IR subtree rooted at {@code n} */
    public IRNode visit(IRNode parent, IRNode n) {
        if (n == null) return null;

        IRNode overrideValue = override(parent, n);
        if (overrideValue != null) return overrideValue;

        IRVisitor v2 = enter(parent, n);
        if (v2 == null) throw new InternalCompilerError("IRVisitor.enter() returned null!");

        IRNode n2 = n.visitChildren(v2);
        if (n2 == null) throw new InternalCompilerError("IRVisitor.visitChildren() returned null!");

        IRNode n3 = leave(parent, n, n2, v2);
        if (n3 == null) throw new InternalCompilerError("IRVisitor.leave() returned null!");

        return n3;
    }

    /** Recursively traverse the IR subtree rooted at {@code n} */
    public IRNode visit(IRNode node) {
        return visit(null, node);
    }

    protected IRNode override(IRNode parent, IRNode n) {
        return null;
    }

    protected IRVisitor enter(IRNode parent, IRNode n) {
        return this;
    }

    protected IRNode leave(IRNode parent, IRNode n, IRNode n2, IRVisitor v2) {
        return n2;
    }

    protected <V extends IRVisitor> V copyIfNeeded(V v) {
        if (v == this) return Copy.Util.copy(v);
        return v;
    }

    @Override
    public IRVisitor copy() {
        try {
            return (IRVisitor) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new InternalCompilerError("Java clone() weirdness.");
        }
    }
}
