package ag2583.sz684.clm357.amh445.bonix.ast;

import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.SExpPrinter;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.List;

public sealed interface ASTNode {

    static private String arithmeticOpToString(ArithmeticBinaryOperationType op) {
        return switch (op) {
            case PLUS -> "+";
            case MINUS -> "-";
            case TIMES -> "*";
            case DIVIDE -> "/";
            case MODULO -> "%";
            case HIGH_MULT -> "*>>";
        };
    }

    static private String booleanOpToString(BooleanBinaryOperationType op) {
        return switch (op) {
            case AND -> "&";
            case OR -> "|";
        };
    }

    static private String comparisonOpToString(ComparisonOperationType op) {
        return switch (op) {
            case LESS_THAN -> "<";
            case LESS_THAN_OR_EQUAL -> "<=";
            case GREATER_THAN -> ">";
            case GREATER_THAN_OR_EQUAL -> ">=";
            case EQUAL -> "==";
            case NOT_EQUAL -> "!=";
        };
    }

    static private String arithmeticUnaryOpToString(ArithmeticUnaryOperationType op) {
        return switch (op) {
            case MINUS -> "-";
        };
    }

    static private String booleanUnaryOpToString(BooleanUnaryOperationType op) {
        return switch (op) {
            case NOT -> "!";
        };
    }

    private static String escapeString(String s) {
        StringBuilder sb = new StringBuilder();
        for (int cp : s.codePoints().toArray()) {
            sb.append(switch (cp) {
                case '\n' -> "\\n";
                case '\t' -> "\\t";
                case '\r' -> "\\r";
                case '\f' -> "\\f";
                case '\\' -> "\\";
                case '\'' -> "'";
                case '\"' -> "\"";
                default -> cp < 256 ? String.valueOf((char) cp)
                        : String.format("\\x{%x}", cp);
            });
        }
        return sb.toString();
    }

    static private void printList(SExpPrinter p, List<? extends ASTNode> lst) {
        p.startList();
        for (ASTNode n : lst) {
            printSExp(p, n);
        }
        p.endList();
    }

    static public void printSExp(SExpPrinter p, ASTNode node) {
        switch (node) {
            case Program program:
                p.startList();
                p.printAtom("");  // space after (
                printList(p, program.useStatements());
                printList(p, program.definitions());
                p.endList();
                break;
            case Interface i:
                p.startList();
                p.printAtom("");  // space after (
                printList(p, i.methodSignatures());
                p.endList();
                break;
            case UseStatement u:
                p.startList();
                p.printAtom("use");
                p.printAtom(u.moduleName());
                p.endList();
                break;
            case MethodSignature m:
                p.startList();
                p.printAtom(m.name());
                printList(p, m.parameters());
                printList(p, m.returnTypes());
                p.endList();
                break;
            // Types
            case IntType ignored:
                p.printAtom("int");
                break;
            case BoolType ignored:
                p.printAtom("bool");
                break;
            case ArrayType a:
                p.startList();
                p.printAtom("[]");
                printSExp(p, a.baseType());
                a.size().thenDo(size -> printSExp(p, size));
                p.endList();
                break;
            // Definitions
            case FunctionDefinition f:
                p.startList();
                p.printAtom(f.name());
                printList(p, f.parameters());
                printList(p, f.returnTypes());
                printSExp(p, f.body());
                p.endList();
                break;
            case GlobalVariableDeclaration g:
                p.startList();
                p.printAtom(":global");
                p.printAtom(g.name());
                printSExp(p, g.type());
                g.initializer().thenDo(init -> printSExp(p, init));
                p.endList();
                break;
            // Statements
            case Block b:
                p.startList();
                for (Statement statement : b.statements()) {
                    printSExp(p, statement);
                }
                p.endList();
                break;
            case VariableDeclaration v:
                if (v.declarators().size() == 1 && v.initializer().isEmpty()) {
                    printSExp(p, v.declarators().getFirst());
                } else {
                    p.startList();
                    for (VariableDeclarator d : v.declarators()) {
                        printSExp(p, d);
                    }
                    v.initializer().thenDo(init -> printSExp(p, init));
                    p.endList();
                }
                break;
            case Assignment a:
                p.startList();
                p.printAtom("=");
                if (a.targets().size() == 1) {
                    printSExp(p, a.targets().getFirst());
                } else {
                    p.startList();
                    for (AssignmentTarget t : a.targets()) {
                        printSExp(p, t);
                    }
                    p.endList();
                }
                for (Expression e : a.value()) {
                    printSExp(p, e);
                }
                p.endList();
                break;
            case IfStatement i:
                p.startList();
                p.printAtom("if");
                printSExp(p, i.condition());
                printSExp(p, i.body());
                p.endList();
                break;
            case IfElseStatement i:
                p.startList();
                p.printAtom("if");
                printSExp(p, i.condition());
                printSExp(p, i.ifBody());
                printSExp(p, i.elseBody());
                p.endList();
                break;
            case WhileStatement w:
                p.startList();
                p.printAtom("while");
                printSExp(p, w.condition());
                printSExp(p, w.body());
                p.endList();
                break;
            case ReturnStatement r:
                p.startList();
                p.printAtom("return");
                for (Expression e : r.values()) {
                    printSExp(p, e);
                }
                p.endList();
                break;
            case BreakStatement ignored:
                p.startList();
                p.printAtom("break");
                p.endList();
                break;
            case ProcedureCall pc:
                p.startList();
                p.printAtom(pc.name());
                for (Expression e : pc.arguments()) {
                    printSExp(p, e);
                }
                p.endList();
                break;
            // Assignment targets
            case IdentifierTarget i:
                p.printAtom(i.name());
                break;
            case ArrayAccessTarget a:
                p.startList();
                p.printAtom("[]");
                printSExp(p, a.array());
                printSExp(p, a.index());
                p.endList();
                break;
            case UnderscoreTarget ignored:
                p.printAtom("_");
                break;
            case DeclarationTarget d:
                p.startList();
                p.printAtom(d.name());
                printSExp(p, d.type());
                p.endList();
                break;
            // Expressions
            case IntLiteral i:
                p.printAtom(String.valueOf(i.value()));
                break;
            case BoolLiteral b:
                p.printAtom(b.value() ? "true" : "false");
                break;
            case CharLiteral c:
                p.printAtom("'" + escapeString(String.valueOf((char) c.value())) + "'");
                break;
            case StringLiteral s:
                p.printAtom("\"" + escapeString(s.value()) + "\"");
                break;
            case ArrayLiteral a:
                printList(p, a.elements());
                break;
            case ArithmeticBinaryOperation a:
                p.startList();
                p.printAtom(arithmeticOpToString(a.op()));
                printSExp(p, a.left());
                printSExp(p, a.right());
                p.endList();
                break;
            case BooleanBinaryOperation b:
                p.startList();
                p.printAtom(booleanOpToString(b.op()));
                printSExp(p, b.left());
                printSExp(p, b.right());
                p.endList();
                break;
            case ComparisonOperation c:
                p.startList();
                p.printAtom(comparisonOpToString(c.op()));
                printSExp(p, c.left());
                printSExp(p, c.right());
                p.endList();
                break;
            case ArithmeticUnaryOperation a:
                p.startList();
                p.printAtom(arithmeticUnaryOpToString(a.op()));
                printSExp(p, a.operand());
                p.endList();
                break;
            case BooleanUnaryOperation b:
                p.startList();
                p.printAtom(booleanUnaryOpToString(b.op()));
                printSExp(p, b.operand());
                p.endList();
                break;
            case FunctionCall f:
                p.startList();
                p.printAtom(f.name());
                for (Expression e : f.arguments()) {
                    printSExp(p, e);
                }
                p.endList();
                break;
            case LengthExpression l:
                p.startList();
                p.printAtom("length");
                printSExp(p, l.array());
                p.endList();
                break;
            case VariableIdentifier v:
                p.printAtom(v.name());
                break;
            case ArrayAccess a:
                p.startList();
                p.printAtom("[]");
                printSExp(p, a.array());
                printSExp(p, a.index());
                p.endList();
                break;
            // Other
            case Parameter param:
                p.startList();
                p.printAtom(param.name());
                printSExp(p, param.type());
                p.endList();
                break;
            case VariableDeclarator v:
                p.startList();
                p.printAtom(v.name());
                printSExp(p, v.type());
                p.endList();
                break;
        }
    }

    default String toJson() {
        return AstJsonSerializer.serialize(this);
    }

    enum ArithmeticBinaryOperationType {
        PLUS, MINUS, TIMES, DIVIDE, MODULO, HIGH_MULT
    }

    enum BooleanBinaryOperationType {
        AND, OR
    }

    enum ComparisonOperationType {
        LESS_THAN, LESS_THAN_OR_EQUAL, GREATER_THAN, GREATER_THAN_OR_EQUAL, EQUAL, NOT_EQUAL
    }

    enum ArithmeticUnaryOperationType {
        MINUS
    }

    enum BooleanUnaryOperationType {
        NOT
    }

    sealed interface Type extends ASTNode permits IntType, BoolType, ArrayType {

    }

    sealed interface Definition extends ASTNode permits FunctionDefinition,
            GlobalVariableDeclaration {

    }

    sealed interface Statement extends ASTNode permits Block,
            VariableDeclaration, Assignment,
            IfStatement, IfElseStatement, WhileStatement, ReturnStatement,
            BreakStatement,
            ProcedureCall {

    }

    sealed interface AssignmentTarget extends ASTNode permits IdentifierTarget,
            ArrayAccessTarget,
            UnderscoreTarget, DeclarationTarget {

    }

    sealed interface Expression extends ASTNode {

    }

    sealed interface ArithmeticExpression extends Expression {

    }

    sealed interface BooleanExpression extends Expression {

    }

    record Program(List<UseStatement> useStatements,
                   List<Definition> definitions) implements
            ASTNode {

    }

    record Interface(List<MethodSignature> methodSignatures) implements
            ASTNode {

    }

    record UseStatement(String moduleName) implements ASTNode {

    }

    record MethodSignature(String name, List<Parameter> parameters,
                           List<Type> returnTypes) implements ASTNode {

    }

    record IntType() implements Type {

    }

    record BoolType() implements Type {

    }

    record ArrayType(Type baseType, Maybe<Expression> size) implements Type {

    }

    record FunctionDefinition(String name, List<Parameter> parameters,
                              List<Type> returnTypes,
                              Block body, boolean isProcedure) implements
            Definition {

    }

    record GlobalVariableDeclaration(String name, Type type,
                                     Maybe<Expression> initializer) implements
            Definition {

    }

    record Block(List<Statement> statements) implements Statement {

    }

    record VariableDeclaration(List<VariableDeclarator> declarators,
                               Maybe<Expression> initializer) implements
            Statement {

    }

    record Assignment(List<AssignmentTarget> targets,
                      List<Expression> value) implements Statement {

    }

    record IfStatement(Expression condition, Statement body) implements
            Statement {

    }

    record IfElseStatement(Expression condition, Statement ifBody,
                           Statement elseBody) implements
            Statement {

    }

    record WhileStatement(Expression condition, Statement body) implements
            Statement {

    }

    record ReturnStatement(List<Expression> values) implements Statement {

    }

    record BreakStatement() implements Statement {

    }

    record ProcedureCall(String name, List<Expression> arguments) implements
            Statement {

    }

    record IdentifierTarget(String name) implements AssignmentTarget {

    }

    record ArrayAccessTarget(Expression array, Expression index) implements
            AssignmentTarget {

    }

    record UnderscoreTarget() implements AssignmentTarget {

    }

    record DeclarationTarget(String name, Type type) implements
            AssignmentTarget {

    }

    record IntLiteral(Long value) implements ArithmeticExpression {

    }

    record BoolLiteral(boolean value) implements BooleanExpression {

    }

    record CharLiteral(int value) implements ArithmeticExpression {

    }

    record StringLiteral(String value) implements ArithmeticExpression {

    }

    record ArrayLiteral(List<Expression> elements) implements
            ArithmeticExpression {

    }

    record ArithmeticBinaryOperation(Expression left,
                                     ArithmeticBinaryOperationType op,
                                     Expression right) implements
            ArithmeticExpression {

    }

    record BooleanBinaryOperation(Expression left,
                                  BooleanBinaryOperationType op,
                                  Expression right) implements
            BooleanExpression {

    }

    record ComparisonOperation(Expression left, ComparisonOperationType op,
                               Expression right) implements BooleanExpression {

    }

    record ArithmeticUnaryOperation(ArithmeticUnaryOperationType op,
                                    Expression operand) implements
            ArithmeticExpression {

    }

    record BooleanUnaryOperation(BooleanUnaryOperationType op,
                                 Expression operand) implements
            BooleanExpression {

    }

    record FunctionCall(String name, List<Expression> arguments) implements
            Expression {

    }

    record LengthExpression(Expression array) implements ArithmeticExpression {

    }

    record VariableIdentifier(String name) implements Expression {

    }

    record ArrayAccess(Expression array, Expression index) implements
            Expression {

    }

    record Parameter(String name, Type type) implements ASTNode {

    }

    record VariableDeclarator(String name, Type type) implements ASTNode {

    }
}

