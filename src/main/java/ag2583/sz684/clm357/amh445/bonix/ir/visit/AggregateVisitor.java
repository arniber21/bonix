package ag2583.sz684.clm357.amh445.bonix.ir.visit;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;
import ag2583.sz684.clm357.amh445.util.Copy;
import ag2583.sz684.clm357.amh445.util.polyglot.util.InternalCompilerError;

public abstract class AggregateVisitor<T> implements Copy<AggregateVisitor<T>> {

    public abstract T unit();

    public abstract T bind(T r1, T r2);

    /** Recursively traverse the IR subtree rooted at {@code n} */
    public T visit(IRNode parent, IRNode n) {
        if (n == null) return null;

        T overrideValue = override(parent, n);
        if (overrideValue != null) return overrideValue;

        AggregateVisitor<T> v_ = enter(parent, n);
        if (v_ == null) throw new InternalCompilerError("AggregateVisitor.enter() returned null!");

        T r = n.aggregateChildren(v_);
        if (r == null)
            throw new InternalCompilerError("AggregateVisitor.visitChildren() returned null!");

        r = leave(parent, n, r, v_);
        if (r == null) throw new InternalCompilerError("AggregateVisitor.leave() returned null!");

        return r;
    }

    /** Recursively traverse the IR subtree rooted at {@code n} */
    public T visit(IRNode node) {
        return visit(null, node);
    }

    protected T override(IRNode parent, IRNode n) {
        return null;
    }

    protected AggregateVisitor<T> enter(IRNode parent, IRNode n) {
        return this;
    }

    protected T leave(IRNode parent, IRNode n, T r, AggregateVisitor<T> v_) {
        return r;
    }

    protected <V extends AggregateVisitor<T>> V copyIfNeeded(V v) {
        if (v == this) return Copy.Util.copy(v);
        return v;
    }

    @Override
    @SuppressWarnings("unchecked")
    public AggregateVisitor<T> copy() {
        try {
            return (AggregateVisitor<T>) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new InternalCompilerError("Java clone() weirdness.");
        }
    }
}
