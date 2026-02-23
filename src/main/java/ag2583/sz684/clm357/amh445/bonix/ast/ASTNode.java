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
                default -> cp < 256 ? String.valueOf((char) cp) : String.format("\\x{%x}", cp);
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

    static void printSExp(SExpPrinter p, ASTNode node) {
        switch (node) {
            case Program(List<UseStatement> useStatements, List<Definition> definitions) -> {
                p.startList();
                printList(p, useStatements);
                printList(p, definitions);
                p.endList();
            }
            case Interface(List<MethodSignature> signatures) -> {
                p.startList();
                printList(p, signatures);
                p.endList();
            }
            case UseStatement(String moduleName) -> {
                p.startList();
                p.printAtom("use");
                p.printAtom(moduleName);
                p.endList();
            }
            case MethodSignature(
                    String name, List<Parameter> parameters, List<Type> returnTypes
            ) -> {
                p.startList();
                p.printAtom(name);
                printList(p, parameters);
                printList(p, returnTypes);
                p.endList();
            }
            // Types
            case IntType _ -> {
                p.printAtom("int");
            }
            case BoolType _ -> {
                p.printAtom("bool");
            }
            case ArrayType(Type baseType, Maybe<Expression> size) -> {
                p.startList();
                p.printAtom("[]");
                printSExp(p, baseType);
                size.thenDo(arraySize -> printSExp(p, arraySize));
                p.endList();
            }
            // Definitions
            case FunctionDefinition(
                    String name, List<Parameter> parameters, List<Type> returnTypes, Block body,
                    boolean isProcedure
            ) -> {
                p.startList();
                p.printAtom(name);
                printList(p, parameters);
                printList(p, returnTypes);
                printSExp(p, body);
                p.endList();
            }
            case GlobalVariableDeclaration(
                    String name, Type type, Maybe<Expression> initializer
            ) -> {
                p.startList();
                p.printAtom(":global");
                initializer.thenDo(_ -> p.printAtom("="));
                initializer.thenDo(_ -> p.startList());
                p.printAtom(name);
                printSExp(p, type);
                initializer.thenDo(_ -> p.endList());
                initializer.thenDo(init -> printSExp(p, init));
                p.endList();
            }
            // Statements
            case Block(List<Statement> statements) -> {
                p.startList();
                for (Statement statement : statements) {
                    printSExp(p, statement);
                }
                p.endList();
            }
            case VariableDeclaration(
                    List<VariableDeclarator> declarators, Maybe<Expression> initializer
            ) -> {
                if (declarators.size() == 1 && initializer.isEmpty()) {
                    printSExp(p, declarators.getFirst());
                } else {
                    p.startList();
                    for (VariableDeclarator d : declarators) {
                        printSExp(p, d);
                    }
                    initializer.thenDo(init -> printSExp(p, init));
                    p.endList();
                }
            }
            case Assignment(List<AssignmentTarget> targets, List<Expression> value) -> {
                p.startList();
                p.printAtom("=");
                if (targets.size() == 1) {
                    printSExp(p, targets.getFirst());
                } else {
                    p.startList();
                    for (AssignmentTarget t : targets) {
                        printSExp(p, t);
                    }
                    p.endList();
                }
                for (Expression e : value) {
                    printSExp(p, e);
                }
                p.endList();
            }
            case IfStatement(Expression condition, Statement body) -> {
                p.startList();
                p.printAtom("if");
                printSExp(p, condition);
                printSExp(p, body);
                p.endList();
            }
            case IfElseStatement(Expression condition, Statement ifBody, Statement elseBody) -> {
                p.startList();
                p.printAtom("if");
                printSExp(p, condition);
                printSExp(p, ifBody);
                printSExp(p, elseBody);
                p.endList();
            }
            case WhileStatement(Expression condition, Statement body) -> {
                p.startList();
                p.printAtom("while");
                printSExp(p, condition);
                printSExp(p, body);
                p.endList();
            }
            case ReturnStatement(List<Expression> values) -> {
                p.startList();
                p.printAtom("return");
                for (Expression e : values) {
                    printSExp(p, e);
                }
                p.endList();
            }
            case BreakStatement _ -> {
                p.startList();
                p.printAtom("break");
                p.endList();
            }
            case ProcedureCall(String name, List<Expression> arguments) -> {
                p.startList();
                p.printAtom(name);
                for (Expression e : arguments) {
                    printSExp(p, e);
                }
                p.endList();
            }
            // Assignment targets
            case IdentifierTarget(String name) -> p.printAtom(name);
            case ArrayAccessTarget(Expression array, Expression index) -> {
                p.startList();
                p.printAtom("[]");
                printSExp(p, array);
                printSExp(p, index);
                p.endList();
            }
            case UnderscoreTarget _ -> p.printAtom("_");
            case DeclarationTarget(String name, Type type) -> {
                p.startList();
                p.printAtom(name);
                printSExp(p, type);
                p.endList();
            }

            // Expressions
            case IntLiteral(Long value) -> p.printAtom(String.valueOf(value));
            case BoolLiteral(boolean value) -> p.printAtom(value ? "true" : "false");
            case CharLiteral(int value) -> p.printAtom("'" + escapeString(String.valueOf((char) value)) + "'");
            case StringLiteral(String value) -> p.printAtom("\"" + escapeString(value) + "\"");
            case ArrayLiteral(List<Expression> elements) -> printList(p, elements);
            case ArithmeticBinaryOperation(
                    Expression left, ArithmeticBinaryOperationType op, Expression right
            ) -> {
                p.startList();
                p.printAtom(arithmeticOpToString(op));
                printSExp(p, left);
                printSExp(p, right);
                p.endList();
            }
            case BooleanBinaryOperation(
                    Expression left, BooleanBinaryOperationType op, Expression right
            ) -> {
                p.startList();
                p.printAtom(booleanOpToString(op));
                printSExp(p, left);
                printSExp(p, right);
                p.endList();
            }
            case ComparisonOperation(
                    Expression left, ComparisonOperationType op, Expression right
            ) -> {
                p.startList();
                p.printAtom(comparisonOpToString(op));
                printSExp(p, left);
                printSExp(p, right);
                p.endList();
            }
            case ArithmeticUnaryOperation(ArithmeticUnaryOperationType op, Expression operand) -> {
                p.startList();
                p.printAtom(arithmeticUnaryOpToString(op));
                printSExp(p, operand);
                p.endList();
            }
            case BooleanUnaryOperation(BooleanUnaryOperationType op, Expression operand) -> {
                p.startList();
                p.printAtom(booleanUnaryOpToString(op));
                printSExp(p, operand);
                p.endList();
            }
            case FunctionCall(String name, List<Expression> arguments) -> {
                p.startList();
                p.printAtom(name);
                for (Expression e : arguments) {
                    printSExp(p, e);
                }
                p.endList();
            }
            case LengthExpression(Expression array) -> {
                p.startList();
                p.printAtom("length");
                printSExp(p, array);
                p.endList();
            }
            case VariableIdentifier(String name) -> p.printAtom(name);
            case ArrayAccess(Expression array, Expression index) -> {
                p.startList();
                p.printAtom("[]");
                printSExp(p, array);
                printSExp(p, index);
                p.endList();
            }
            // Other
            case Parameter(String name, Type type) -> {
                p.startList();
                p.printAtom(name);
                printSExp(p, type);
                p.endList();
            }
            case VariableDeclarator(String name, Type type) -> {
                p.startList();
                p.printAtom(name);
                printSExp(p, type);
                p.endList();
            }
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

    sealed interface Statement extends ASTNode permits Block, VariableDeclaration, Assignment,
            IfStatement, IfElseStatement, WhileStatement, ReturnStatement, BreakStatement,
            ProcedureCall {

    }

    sealed interface AssignmentTarget extends ASTNode permits IdentifierTarget, ArrayAccessTarget,
            UnderscoreTarget, DeclarationTarget {

    }

    sealed interface Expression extends ASTNode {

    }

    sealed interface ArithmeticExpression extends Expression {

    }

    sealed interface BooleanExpression extends Expression {

    }

    record Program(List<UseStatement> useStatements, List<Definition> definitions) implements
            ASTNode {

    }

    record Interface(List<MethodSignature> methodSignatures) implements ASTNode {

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

    record FunctionDefinition(String name, List<Parameter> parameters, List<Type> returnTypes,
                              Block body, boolean isProcedure) implements Definition {

    }

    record GlobalVariableDeclaration(String name, Type type,
                                     Maybe<Expression> initializer) implements Definition {

    }

    record Block(List<Statement> statements) implements Statement {

    }

    record VariableDeclaration(List<VariableDeclarator> declarators,
                               Maybe<Expression> initializer) implements Statement {

    }

    record Assignment(List<AssignmentTarget> targets, List<Expression> value) implements Statement {

    }

    record IfStatement(Expression condition, Statement body) implements Statement {

    }

    record IfElseStatement(Expression condition, Statement ifBody, Statement elseBody) implements
            Statement {

    }

    record WhileStatement(Expression condition, Statement body) implements Statement {

    }

    record ReturnStatement(List<Expression> values) implements Statement {

    }

    record BreakStatement() implements Statement {

    }

    record ProcedureCall(String name, List<Expression> arguments) implements Statement {

    }

    record IdentifierTarget(String name) implements AssignmentTarget {

    }

    record ArrayAccessTarget(Expression array, Expression index) implements AssignmentTarget {

    }

    record UnderscoreTarget() implements AssignmentTarget {

    }

    record DeclarationTarget(String name, Type type) implements AssignmentTarget {

    }

    record IntLiteral(Long value) implements ArithmeticExpression {

    }

    record BoolLiteral(boolean value) implements BooleanExpression {

    }

    record CharLiteral(int value) implements ArithmeticExpression {

    }

    record StringLiteral(String value) implements ArithmeticExpression {

    }

    record ArrayLiteral(List<Expression> elements) implements ArithmeticExpression {

    }

    record ArithmeticBinaryOperation(Expression left, ArithmeticBinaryOperationType op,
                                     Expression right) implements ArithmeticExpression {

    }

    record BooleanBinaryOperation(Expression left, BooleanBinaryOperationType op,
                                  Expression right) implements BooleanExpression {

    }

    record ComparisonOperation(Expression left, ComparisonOperationType op,
                               Expression right) implements BooleanExpression {

    }

    record ArithmeticUnaryOperation(ArithmeticUnaryOperationType op, Expression operand) implements
            ArithmeticExpression {

    }

    record BooleanUnaryOperation(BooleanUnaryOperationType op, Expression operand) implements
            BooleanExpression {

    }

    record FunctionCall(String name, List<Expression> arguments) implements Expression {

    }

    record LengthExpression(Expression array) implements ArithmeticExpression {

    }

    record VariableIdentifier(String name) implements Expression {

    }

    record ArrayAccess(Expression array, Expression index) implements Expression {

    }

    record Parameter(String name, Type type) implements ASTNode {

    }

    record VariableDeclarator(String name, Type type) implements ASTNode {

    }
}
