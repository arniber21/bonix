package ag2583.sz684.clm357.amh445.bonix.ast;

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

    static private String listSExpression(List<? extends ASTNode> lst) {
        StringBuilder sb = new StringBuilder();

        sb.append("(");
        for (ASTNode n : lst) {
            sb.append(sExpression(n));
        }
        sb.append(")");

        return sb.toString();
    }

    static public String sExpression(ASTNode node) {
        StringBuilder sb = new StringBuilder();

        switch (node) {
            case Program program:
                sb.append("(");
                sb.append(listSExpression(program.useStatements()));
                sb.append(listSExpression(program.definitions()));
                sb.append(")");
                break;
            case Interface i:
                sb.append("(");
                sb.append(listSExpression(i.methodSignatures()));
                sb.append(")");
                break;
            case UseStatement u:
                sb.append("(use ").append(u.moduleName()).append(")");
                break;
            case MethodSignature m:
                sb.append("(").append(m.name());
                sb.append(listSExpression(m.parameters()));
                sb.append(listSExpression(m.returnTypes()));
                sb.append(")");
                break;
            // Types
            case IntType ignored:
                sb.append("int");
                break;
            case BoolType ignored:
                sb.append("bool");
                break;
            case ArrayType a:
                sb.append("([] ");
                sb.append(sExpression(a.baseType()));
                a.size().thenDo(size -> sb.append(" ").append(sExpression(size)));
                sb.append(")");
                break;
            // Definitions
            case FunctionDefinition f:
                sb.append("(").append(f.name());
                sb.append(listSExpression(f.parameters()));
                sb.append(listSExpression(f.returnTypes()));
                sb.append(sExpression(f.body()));
                sb.append(")");
                break;
            case GlobalVariableDeclaration g:
                sb.append("(:global ").append(g.name()).append(" ");
                sb.append(sExpression(g.type()));
                g.initializer().thenDo(init -> sb.append(" ").append(sExpression(init)));
                sb.append(")");
                break;
            // Statements
            case Block b:
                sb.append(listSExpression(b.statements()));
                break;
            case VariableDeclaration v:
                sb.append("(");
                for (VariableDeclarator d : v.declarators()) {
                    sb.append(sExpression(d));
                }
                v.initializer().thenDo(init -> sb.append(" ").append(sExpression(init)));
                sb.append(")");
                break;
            case Assignment a:
                sb.append("(= ");
                for (AssignmentTarget t : a.targets()) {
                    sb.append(sExpression(t));
                }
                for (Expression e : a.value()) {
                    sb.append(" ").append(sExpression(e));
                }
                sb.append(")");
                break;
            case IfStatement i:
                sb.append("(if ");
                sb.append(sExpression(i.condition()));
                sb.append(" ").append(sExpression(i.body()));
                sb.append(")");
                break;
            case IfElseStatement i:
                sb.append("(if ");
                sb.append(sExpression(i.condition()));
                sb.append(" ").append(sExpression(i.ifBody()));
                sb.append(" ").append(sExpression(i.elseBody()));
                sb.append(")");
                break;
            case WhileStatement w:
                sb.append("(while ");
                sb.append(sExpression(w.condition()));
                sb.append(" ").append(sExpression(w.body()));
                sb.append(")");
                break;
            case ReturnStatement r:
                sb.append("(return");
                for (Expression e : r.values()) {
                    sb.append(" ").append(sExpression(e));
                }
                sb.append(")");
                break;
            case BreakStatement ignored:
                sb.append("(break)");
                break;
            case ProcedureCall p:
                sb.append("(").append(p.name());
                for (Expression e : p.arguments()) {
                    sb.append(" ").append(sExpression(e));
                }
                sb.append(")");
                break;
            // Assignment targets
            case IdentifierTarget i:
                sb.append(i.name());
                break;
            case ArrayAccessTarget a:
                sb.append("([] ");
                sb.append(sExpression(a.array()));
                sb.append(" ").append(sExpression(a.index()));
                sb.append(")");
                break;
            case UnderscoreTarget ignored:
                sb.append("_");
                break;
            case DeclarationTarget d:
                sb.append("(").append(d.name()).append(" ");
                sb.append(sExpression(d.type()));
                sb.append(")");
                break;
            // Expressions
            case IntLiteral i:
                sb.append(i.value());
                break;
            case BoolLiteral b:
                sb.append(b.value() ? "true" : "false");
                break;
            case CharLiteral c:
                sb.append("'").append((char) c.value()).append("'");
                break;
            case StringLiteral s:
                sb.append("\"").append(s.value()).append("\"");
                break;
            case ArrayLiteral a:
                sb.append(listSExpression(a.elements()));
                break;
            case ArithmeticBinaryOperation a:
                sb.append("(").append(arithmeticOpToString(a.op())).append(" ");
                sb.append(sExpression(a.left()));
                sb.append(" ").append(sExpression(a.right()));
                sb.append(")");
                break;
            case BooleanBinaryOperation b:
                sb.append("(").append(booleanOpToString(b.op())).append(" ");
                sb.append(sExpression(b.left()));
                sb.append(" ").append(sExpression(b.right()));
                sb.append(")");
                break;
            case ComparisonOperation c:
                sb.append("(").append(comparisonOpToString(c.op())).append(" ");
                sb.append(sExpression(c.left()));
                sb.append(" ").append(sExpression(c.right()));
                sb.append(")");
                break;
            case ArithmeticUnaryOperation a:
                sb.append("(").append(arithmeticUnaryOpToString(a.op())).append(" ");
                sb.append(sExpression(a.operand()));
                sb.append(")");
                break;
            case BooleanUnaryOperation b:
                sb.append("(").append(booleanUnaryOpToString(b.op())).append(" ");
                sb.append(sExpression(b.operand()));
                sb.append(")");
                break;
            case FunctionCall f:
                sb.append("(").append(f.name());
                for (Expression e : f.arguments()) {
                    sb.append(" ").append(sExpression(e));
                }
                sb.append(")");
                break;
            case LengthExpression l:
                sb.append("(length ");
                sb.append(sExpression(l.array()));
                sb.append(")");
                break;
            case VariableIdentifier v:
                sb.append(v.name());
                break;
            case ArrayAccess a:
                sb.append("([] ");
                sb.append(sExpression(a.array()));
                sb.append(" ").append(sExpression(a.index()));
                sb.append(")");
                break;
            // Other
            case Parameter p:
                sb.append("(").append(p.name()).append(" ");
                sb.append(sExpression(p.type()));
                sb.append(")");
                break;
            case VariableDeclarator v:
                sb.append("(").append(v.name()).append(" ");
                sb.append(sExpression(v.type()));
                sb.append(")");
                break;
        }

        return sb.toString();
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

