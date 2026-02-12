package ag2583.sz684.clm357.amh445.bonix.ast;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.List;
import java.util.function.Function;

public sealed interface ASTNode {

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
                              Block body) implements Definition {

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
                      Expression value) implements Statement {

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

    static String sExpression(ASTNode node) {
        return switch (node) {
            case Program(
                List<UseStatement> useStatements, List<Definition> definitions
            ) -> "hi mom";

            case AssignmentTarget assignmentTarget -> "hi dad";
            case Definition definition -> "hi mom";
            case Expression expression ->
                "hi mom"; // TODO split this up into the many different types of expression. This is also necessary for statement, definition, etc.
            case Interface anInterface -> "hi mom";
            case MethodSignature methodSignature -> "hi mom";
            case Parameter parameter -> "hi mom";
            case Statement statement -> "hi mom";
            case Type type -> "hi mom";
            case UseStatement useStatement -> "hi mom";
            case VariableDeclarator variableDeclarator -> "hi mom";
        };
    }

    static void PrettyPrint(ASTNode node) {

    }
}

