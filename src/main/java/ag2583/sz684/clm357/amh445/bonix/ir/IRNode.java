package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ir.visit.AggregateVisitor;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.CheckCanonicalIRVisitor;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.CheckConstFoldedIRVisitor;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.IRVisitor;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.InsnMapsBuilder;
import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.CodeWriterSExpPrinter;
import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.SExpPrinter;
import ag2583.sz684.clm357.amh445.util.polyglot.util.InternalCompilerError;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A node in an intermediate-representation abstract syntax tree. */
public sealed interface IRNode permits IRNode.IRExpr, IRNode.IRStmt,
        IRNode.IRFuncDecl, IRNode.IRCompUnit {

    IRNode visitChildren(IRVisitor v);

    <T> T aggregateChildren(AggregateVisitor<T> v);

    InsnMapsBuilder buildInsnMapsEnter(InsnMapsBuilder v);

    IRNode buildInsnMaps(InsnMapsBuilder v);

    CheckCanonicalIRVisitor checkCanonicalEnter(CheckCanonicalIRVisitor v);

    boolean isCanonical(CheckCanonicalIRVisitor v);

    boolean isConstFolded(CheckConstFoldedIRVisitor v);

    String label();

    void printSExp(SExpPrinter p);

    default String toSExp() {
        StringWriter sw = new StringWriter();
        try (PrintWriter pw = new PrintWriter(sw);
             SExpPrinter sp = new CodeWriterSExpPrinter(pw)) {
            printSExp(sp);
        }
        return sw.toString();
    }

    sealed interface IRExpr extends IRNode permits IRConst, IRTemp, IRName, IRMem,
            IRBinOp, IRCall, IRESeq, IRGet, IRUndef {

        default boolean isConstant() { return false; }

        default long constant() { throw new UnsupportedOperationException(); }

        @Override
        default CheckCanonicalIRVisitor checkCanonicalEnter(CheckCanonicalIRVisitor v) {
            return v.enterExpr();
        }

        @Override
        default boolean isCanonical(CheckCanonicalIRVisitor v) {
            return v.inExpr() || !v.inExp();
        }

        @Override
        default boolean isConstFolded(CheckConstFoldedIRVisitor v) { return true; }

        @Override
        default InsnMapsBuilder buildInsnMapsEnter(InsnMapsBuilder v) { return v; }

        @Override
        default IRNode buildInsnMaps(InsnMapsBuilder v) { v.addInsn(this); return this; }

        @Override
        default <T> T aggregateChildren(AggregateVisitor<T> v) { return v.unit(); }

        @Override
        default IRNode visitChildren(IRVisitor v) { return this; }
    }

    sealed interface IRStmt extends IRNode permits IRExp, IRMove, IRReturn, IRSeq,
            IRLabel, IRJump, IRCJump, IRCallStmt, IRPhi, IRSet {

        @Override
        default CheckCanonicalIRVisitor checkCanonicalEnter(CheckCanonicalIRVisitor v) { return v; }

        @Override
        default boolean isCanonical(CheckCanonicalIRVisitor v) { return true; }

        @Override
        default boolean isConstFolded(CheckConstFoldedIRVisitor v) { return true; }

        @Override
        default InsnMapsBuilder buildInsnMapsEnter(InsnMapsBuilder v) { return v; }

        @Override
        default IRNode buildInsnMaps(InsnMapsBuilder v) { v.addInsn(this); return this; }

        @Override
        default <T> T aggregateChildren(AggregateVisitor<T> v) { return v.unit(); }

        @Override
        default IRNode visitChildren(IRVisitor v) { return this; }
    }


    enum OpType {
        ADD, SUB, MUL, HMUL, DIV, MOD,
        AND, OR, XOR, LSHIFT, RSHIFT, ARSHIFT,
        EQ, NEQ, LT, ULT, GT, LEQ, GEQ
    }

    enum MemType {
        NORMAL, IMMUTABLE;

        @Override
        public String toString() {
            return switch (this) {
                case NORMAL -> "MEM";
                case IMMUTABLE -> "MEM_I";
            };
        }
    }

    /** A 64-bit integer constant. CONST(n) */
    record IRConst(long value) implements IRExpr {
        @Override
        public boolean isConstant() { return true; }

        @Override
        public long constant() { return value; }

        @Override
        public String label() { return "CONST(" + value + ")"; }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("CONST");
            p.printAtom(String.valueOf(value));
            p.endList();
        }
    }

    /** A temporary register. TEMP(name) */
    record IRTemp(String name) implements IRExpr {
        @Override
        public String label() { return "TEMP(" + name + ")"; }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("TEMP");
            p.printAtom(name);
            p.endList();
        }
    }

    /** A named memory address. NAME(n) */
    record IRName(String name) implements IRExpr {
        @Override
        public String label() { return "NAME(" + name + ")"; }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("NAME");
            p.printAtom(name);
            p.endList();
        }
    }

    /** A shadow-variable lookup used by the release SSA form. GET(var) */
    record IRGet(String var) implements IRExpr {
        @Override
        public String label() { return "GET(" + var + ")"; }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("GET");
            p.printAtom(var);
            p.endList();
        }
    }

    /** An undefined value used by the release SSA form. UNDEF */
    record IRUndef() implements IRExpr {
        @Override
        public String label() { return "UNDEF"; }

        @Override
        public void printSExp(SExpPrinter p) {
            p.printAtom("UNDEF");
        }
    }

    /** A memory location. MEM(e) */
    record IRMem(IRExpr expr, MemType memType) implements IRExpr {
        public IRMem(IRExpr expr) {
            this(expr, MemType.NORMAL);
        }

        @Override
        public String label() { return memType.toString(); }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            IRExpr newExpr = (IRExpr) v.visit(this, this.expr);
            if (newExpr != this.expr) return v.nodeFactory().IRMem(newExpr);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(expr));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom(memType.toString());
            expr.printSExp(p);
            p.endList();
        }
    }

    /** A binary operation. OP(left, right) */
    record IRBinOp(OpType opType, IRExpr left, IRExpr right) implements IRExpr {
        @Override
        public boolean isConstant() {
            return left.isConstant() && right.isConstant();
        }

        @Override
        public boolean isConstFolded(CheckConstFoldedIRVisitor v) {
            if (isConstant()) {
                return switch (opType) {
                    case DIV, MOD -> right.constant() == 0;
                    default -> false;
                };
            }
            return true;
        }

        @Override
        public String label() { return opType.toString(); }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            IRExpr newLeft = (IRExpr) v.visit(this, this.left);
            IRExpr newRight = (IRExpr) v.visit(this, this.right);
            if (newLeft != this.left || newRight != this.right)
                return v.nodeFactory().IRBinOp(opType, newLeft, newRight);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(left));
            result = v.bind(result, v.visit(right));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom(opType.toString());
            left.printSExp(p);
            right.printSExp(p);
            p.endList();
        }
    }

    /** A function call expression. CALL(e_target, e_1, ..., e_n) */
    record IRCall(IRExpr target, List<IRExpr> args) implements IRExpr {
        public IRCall {
            args = List.copyOf(args);
        }

        public IRCall(IRExpr target, IRExpr... args) {
            this(target, Arrays.asList(args));
        }

        @Override
        public boolean isCanonical(CheckCanonicalIRVisitor v) {
            return !v.inExpr() && !v.inExp() && !v.inMove();
        }

        @Override
        public String label() { return "CALL"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            boolean modified = false;
            IRExpr newTarget = (IRExpr) v.visit(this, this.target);
            if (newTarget != this.target) modified = true;

            List<IRExpr> results = new ArrayList<>(args.size());
            for (IRExpr arg : args) {
                IRExpr newExpr = (IRExpr) v.visit(this, arg);
                if (newExpr != arg) modified = true;
                results.add(newExpr);
            }

            if (modified) return v.nodeFactory().IRCall(newTarget, results);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(target));
            for (IRExpr arg : args) result = v.bind(result, v.visit(arg));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("CALL");
            target.printSExp(p);
            for (IRExpr arg : args) arg.printSExp(p);
            p.endList();
        }
    }

    /** An expression evaluated under side effects. ESEQ(stmt, expr) */
    record IRESeq(IRStmt stmt, IRExpr expr) implements IRExpr {
        @Override
        public boolean isCanonical(CheckCanonicalIRVisitor v) { return false; }

        @Override
        public String label() { return "ESEQ"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            IRStmt newStmt = (IRStmt) v.visit(this, this.stmt);
            IRExpr newExpr = (IRExpr) v.visit(this, this.expr);
            if (newExpr != this.expr || newStmt != this.stmt)
                return v.nodeFactory().IRESeq(newStmt, newExpr);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(stmt));
            result = v.bind(result, v.visit(expr));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("ESEQ");
            stmt.printSExp(p);
            expr.printSExp(p);
            p.endList();
        }
    }


    /** Evaluate an expression for side effects, discarding the result. EXP(e) */
    record IRExp(IRExpr expr) implements IRStmt {
        @Override
        public CheckCanonicalIRVisitor checkCanonicalEnter(CheckCanonicalIRVisitor v) {
            return v.enterExp();
        }

        @Override
        public String label() { return "EXP"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            IRExpr newExpr = (IRExpr) v.visit(this, this.expr);
            if (newExpr != this.expr) return v.nodeFactory().IRExp(newExpr);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(expr));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("EXP");
            expr.printSExp(p);
            p.endList();
        }
    }

    /** A move statement. MOVE(target, source) */
    record IRMove(IRExpr target, IRExpr source) implements IRStmt {
        @Override
        public CheckCanonicalIRVisitor checkCanonicalEnter(CheckCanonicalIRVisitor v) {
            return v.enterMove();
        }

        @Override
        public String label() { return "MOVE"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            IRExpr newTarget = (IRExpr) v.visit(this, this.target);
            IRExpr newSource = (IRExpr) v.visit(this, this.source);
            if (newTarget != this.target || newSource != this.source)
                return v.nodeFactory().IRMove(newTarget, newSource);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(target));
            result = v.bind(result, v.visit(source));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("MOVE");
            target.printSExp(p);
            source.printSExp(p);
            p.endList();
        }
    }

    /** A return statement. RETURN(e_1, ..., e_n) */
    record IRReturn(List<IRExpr> rets) implements IRStmt {
        public IRReturn {
            rets = List.copyOf(rets);
        }

        public IRReturn(IRExpr... rets) {
            this(Arrays.asList(rets));
        }

        @Override
        public String label() { return "RETURN"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            boolean modified = false;
            List<IRExpr> results = new ArrayList<>(rets.size());
            for (IRExpr ret : rets) {
                IRExpr newExpr = (IRExpr) v.visit(this, ret);
                if (newExpr != ret) modified = true;
                results.add(newExpr);
            }
            if (modified) return v.nodeFactory().IRReturn(results);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            for (IRExpr ret : rets) result = v.bind(result, v.visit(ret));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("RETURN");
            for (IRExpr ret : rets) ret.printSExp(p);
            p.endList();
        }
    }

    /** A sequence of statements. SEQ(s_1, ..., s_n) */
    record IRSeq(List<IRStmt> stmts) implements IRStmt {
        public IRSeq {
            stmts = List.copyOf(stmts);
        }

        public IRSeq(IRStmt... stmts) {
            this(Arrays.asList(stmts));
        }

        @Override
        public CheckCanonicalIRVisitor checkCanonicalEnter(CheckCanonicalIRVisitor v) {
            return v.enterSeq();
        }

        @Override
        public boolean isCanonical(CheckCanonicalIRVisitor v) {
            return !v.inSeq();
        }

        @Override
        public String label() { return "SEQ"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            boolean modified = false;
            List<IRStmt> results = new ArrayList<>(stmts.size());
            for (IRStmt stmt : stmts) {
                IRStmt newStmt = (IRStmt) v.visit(this, stmt);
                if (newStmt != stmt) modified = true;
                results.add(newStmt);
            }
            if (modified) return v.nodeFactory().IRSeq(results);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            for (IRStmt stmt : stmts) result = v.bind(result, v.visit(stmt));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startUnifiedList();
            p.printAtom("SEQ");
            for (IRStmt stmt : stmts) stmt.printSExp(p);
            p.endList();
        }
    }

    /** A label (naming a memory address). LABEL(name) */
    record IRLabel(String name) implements IRStmt {
        @Override
        public String label() { return "LABEL(" + name + ")"; }

        @Override
        public InsnMapsBuilder buildInsnMapsEnter(InsnMapsBuilder v) {
            v.addNameToCurrentIndex(name);
            return v;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("LABEL");
            p.printAtom(name);
            p.endList();
        }
    }

    /** An unconditional jump. JUMP(e) */
    record IRJump(IRExpr target) implements IRStmt {
        @Override
        public String label() { return "JUMP"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            IRExpr newTarget = (IRExpr) v.visit(this, this.target);
            if (newTarget != this.target) return v.nodeFactory().IRJump(newTarget);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(target));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("JUMP");
            target.printSExp(p);
            p.endList();
        }
    }

    /** A conditional jump. CJUMP(cond, trueLabel, falseLabel) */
    record IRCJump(IRExpr cond, String trueLabel, String falseLabel) implements IRStmt {
        /** Construct a CJUMP with fall-through on false. */
        public IRCJump(IRExpr cond, String trueLabel) {
            this(cond, trueLabel, null);
        }

        public boolean hasFalseLabel() {
            return falseLabel != null;
        }

        @Override
        public boolean isCanonical(CheckCanonicalIRVisitor v) {
            return !hasFalseLabel();
        }

        @Override
        public String label() { return "CJUMP"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            IRExpr newCond = (IRExpr) v.visit(this, this.cond);
            if (newCond != this.cond)
                return v.nodeFactory().IRCJump(newCond, trueLabel, falseLabel);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(cond));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("CJUMP");
            cond.printSExp(p);
            p.printAtom(trueLabel);
            if (hasFalseLabel()) p.printAtom(falseLabel);
            p.endList();
        }
    }

    /** A call statement. CALL_STMT(target, n_returns, e_1, ..., e_n) */
    record IRCallStmt(IRExpr target, long nReturns, List<IRExpr> args) implements IRStmt {
        public IRCallStmt {
            args = List.copyOf(args);
        }

        public IRCallStmt(IRExpr target, long nReturns, IRExpr... args) {
            this(target, nReturns, Arrays.asList(args));
        }

        @Override
        public boolean isCanonical(CheckCanonicalIRVisitor v) {
            return !v.inExpr();
        }

        @Override
        public String label() { return "CALL_STMT"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            boolean modified = false;
            IRExpr newTarget = (IRExpr) v.visit(this, this.target);
            if (newTarget != this.target) modified = true;

            List<IRExpr> results = new ArrayList<>(args.size());
            for (IRExpr arg : args) {
                IRExpr newExpr = (IRExpr) v.visit(this, arg);
                if (newExpr != arg) modified = true;
                results.add(newExpr);
            }

            if (modified) return v.nodeFactory().IRCallStmt(newTarget, nReturns, results);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(target));
            for (IRExpr arg : args) result = v.bind(result, v.visit(arg));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("CALL_STMT");
            p.printAtom(Long.toString(nReturns));
            target.printSExp(p);
            for (IRExpr arg : args) arg.printSExp(p);
            p.endList();
        }
    }

    /** A shadow-variable assignment used by the release SSA form. SET(var, value) */
    record IRSet(String var, IRExpr value) implements IRStmt {
        @Override
        public String label() { return "SET"; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            IRExpr newValue = (IRExpr) v.visit(this, this.value);
            if (newValue != this.value) return v.nodeFactory().IRSet(var, newValue);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(value));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("SET");
            p.printAtom(var);
            value.printSExp(p);
            p.endList();
        }
    }


    /// SSA φ-function: selects a value based on which predecessor block control came from.
    /// `dest` is the SSA-versioned variable defined by this φ.
    /// `sources` maps predecessor block label → SSA-versioned source variable name.
    record IRPhi(String dest, Map<String, String> sources) implements IRStmt {
        public IRPhi { sources = Map.copyOf(sources); }

        @Override public String label() { return "PHI"; }
        @Override public CheckCanonicalIRVisitor checkCanonicalEnter(CheckCanonicalIRVisitor v) { return v; }
        @Override public boolean isCanonical(CheckCanonicalIRVisitor v) { return true; }
        @Override public boolean isConstFolded(CheckConstFoldedIRVisitor v) { return true; }
        @Override public InsnMapsBuilder buildInsnMapsEnter(InsnMapsBuilder v) { return v; }
        @Override public IRNode buildInsnMaps(InsnMapsBuilder v) { return this; }
        @Override public IRNode visitChildren(IRVisitor v) { return this; }
        @Override public <T> T aggregateChildren(AggregateVisitor<T> v) { return v.unit(); }
        @Override public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("PHI");
            p.printAtom(dest);
            for (var e : sources.entrySet()) {
                p.startList();
                p.printAtom(e.getKey());
                p.printAtom(e.getValue());
                p.endList();
            }
            p.endList();
        }
    }

    /** An IR function declaration. */
    record IRFuncDecl(String name, IRStmt body) implements IRNode {
        @Override
        public String label() { return "FUNC " + name; }

        @Override
        public CheckCanonicalIRVisitor checkCanonicalEnter(CheckCanonicalIRVisitor v) { return v; }

        @Override
        public boolean isCanonical(CheckCanonicalIRVisitor v) { return true; }

        @Override
        public boolean isConstFolded(CheckConstFoldedIRVisitor v) { return true; }

        @Override
        public InsnMapsBuilder buildInsnMapsEnter(InsnMapsBuilder v) {
            v.addNameToCurrentIndex(name);
            v.addInsn(this);
            return v;
        }

        @Override
        public IRNode buildInsnMaps(InsnMapsBuilder v) { return this; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            IRStmt newBody = (IRStmt) v.visit(this, body);
            if (newBody != body) return v.nodeFactory().IRFuncDecl(name, newBody);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            result = v.bind(result, v.visit(body));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("FUNC");
            p.printAtom(name);
            body.printSExp(p);
            p.endList();
        }
    }

    /** A compilation unit. */
    record IRCompUnit(String name, Map<String, IRFuncDecl> functions,
                      List<String> ctors, Map<String, IRData> dataMap) implements IRNode {
        public IRCompUnit {
            functions = Map.copyOf(functions);
            ctors = List.copyOf(ctors);
            dataMap = Map.copyOf(dataMap);
        }

        public IRCompUnit(String name) {
            this(name, Map.of(), List.of(), Map.of());
        }

        public IRCompUnit(String name, Map<String, IRFuncDecl> functions) {
            this(name, functions, List.of(), Map.of());
        }

        public IRFuncDecl getFunction(String name) {
            return functions.get(name);
        }

        public IRData getData(String name) {
            return dataMap.get(name);
        }

        @Override
        public String label() { return "COMPUNIT"; }

        @Override
        public CheckCanonicalIRVisitor checkCanonicalEnter(CheckCanonicalIRVisitor v) { return v; }

        @Override
        public boolean isCanonical(CheckCanonicalIRVisitor v) { return true; }

        @Override
        public boolean isConstFolded(CheckConstFoldedIRVisitor v) { return true; }

        @Override
        public InsnMapsBuilder buildInsnMapsEnter(InsnMapsBuilder v) { return v; }

        @Override
        public IRNode buildInsnMaps(InsnMapsBuilder v) { v.addInsn(this); return this; }

        @Override
        public IRNode visitChildren(IRVisitor v) {
            boolean modified = false;
            Map<String, IRFuncDecl> results = new LinkedHashMap<>();
            for (IRFuncDecl func : functions.values()) {
                IRFuncDecl newFunc = (IRFuncDecl) v.visit(this, func);
                if (newFunc != func) modified = true;
                results.put(newFunc.name(), newFunc);
            }
            if (modified) return new IRCompUnit(name, results, ctors, dataMap);
            return this;
        }

        @Override
        public <T> T aggregateChildren(AggregateVisitor<T> v) {
            T result = v.unit();
            for (IRFuncDecl func : functions.values()) result = v.bind(result, v.visit(func));
            return result;
        }

        @Override
        public void printSExp(SExpPrinter p) {
            p.startList();
            p.printAtom("COMPUNIT");
            p.printAtom(name);
            for (String ctor : ctors) {
                p.printAtom(ctor);
            }
            dataMap.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .forEach(data -> {
                    p.startList();
                    p.printAtom("DATA");
                    p.printAtom(data.name());
                    p.startList();
                    for (long value : data.data()) {
                        p.printAtom(String.valueOf(value));
                    }
                    p.endList();
                    p.endList();
                });
            functions.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .forEach(func -> func.printSExp(p));
            p.endList();
        }
    }


    /** Static data declaration. */
    record IRData(String name, long[] data) {
        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof IRData otherData)) return false;
            return name.equals(otherData.name) && Arrays.equals(data, otherData.data);
        }

        @Override
        public int hashCode() {
            return name.hashCode() * 31 + Arrays.hashCode(data);
        }
    }
}
