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
            case Program(
                List<UseStatement> useStatements, List<ASTNode> statements, int line, int col
            ) -> {
                p.startList();
                printList(p, useStatements);
                printList(p, statements);
                p.endList();
            }
            case Interface(List<MethodSignature> signatures, List<RecordDefinition> recordDefs,
                           int line, int col) -> {
                p.startList();
                if (!recordDefs.isEmpty()) {
                    printList(p, recordDefs);
                }
                printList(p, signatures);
                p.endList();
            }
            case UseStatement(String moduleName, int line, int col) -> {
                p.startList();
                p.printAtom("use");
                p.printAtom(moduleName);
                p.endList();
            }
            case MethodSignature(
                String name, List<Parameter> parameters, List<Type> returnTypes, int line, int col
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
            case RecordType(String name, int line, int col) -> p.printAtom(name);
            case ArrayType(Type baseType, Maybe<Expression> size, int line, int col) -> {
                p.startList();
                p.printAtom("[]");
                printSExp(p, baseType);
                size.thenDo(arraySize -> printSExp(p, arraySize));
                p.endList();
            }
            // Definitions
            case FunctionDefinition(
                String name, List<Parameter> parameters, List<Type> returnTypes, Block body,
                boolean isProcedure, int line, int col
            ) -> {
                p.startList();
                p.printAtom(name);
                printList(p, parameters);
                printList(p, returnTypes);
                printSExp(p, body);
                p.endList();
            }
            case RecordDefinition(String name, List<FieldDeclaration> fields, int line, int col) -> {
                p.startList();
                p.printAtom("record");
                p.printAtom(name);
                printList(p, fields);
                p.endList();
            }
            case GlobalVariableDeclaration(
                String name, Type type, Maybe<Expression> initializer, int line, int col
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
            case Block(List<Statement> statements, int line, int col) -> {
                p.startList();
                for (Statement statement : statements) {
                    printSExp(p, statement);
                }
                p.endList();
            }
            case VariableDeclaration(
                List<VariableDeclarator> declarators, Maybe<Expression> initializer, int line,
                int col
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
            case Assignment(
                List<AssignmentTarget> targets, List<Expression> value, int line, int col
            ) -> {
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
            case IfStatement(Expression condition, Statement body, int line, int col) -> {
                p.startList();
                p.printAtom("if");
                printSExp(p, condition);
                printSExp(p, body);
                p.endList();
            }
            case IfElseStatement(
                Expression condition, Statement ifBody, Statement elseBody, int line, int col
            ) -> {
                p.startList();
                p.printAtom("if");
                printSExp(p, condition);
                printSExp(p, ifBody);
                printSExp(p, elseBody);
                p.endList();
            }
            case WhileStatement(Expression condition, Statement body, int line, int col) -> {
                p.startList();
                p.printAtom("while");
                printSExp(p, condition);
                printSExp(p, body);
                p.endList();
            }
            case ReturnStatement(List<Expression> values, int line, int col) -> {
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
            case ProcedureCall(String name, List<Expression> arguments, int line, int col) -> {
                p.startList();
                p.printAtom(name);
                for (Expression e : arguments) {
                    printSExp(p, e);
                }
                p.endList();
            }
            // Assignment targets
            case IdentifierTarget(String name, int line, int col) -> p.printAtom(name);
            case ArrayAccessTarget(Expression array, Expression index, int line, int col) -> {
                p.startList();
                p.printAtom("[]");
                printSExp(p, array);
                printSExp(p, index);
                p.endList();
            }
            case UnderscoreTarget _ -> p.printAtom("_");
            case FieldAccessTarget(Expression object, String field, int line, int col) -> {
                p.startList();
                p.printAtom(".");
                printSExp(p, object);
                p.printAtom(field);
                p.endList();
            }
            case DeclarationTarget(String name, Type type, boolean _, int _, int _) -> {
                p.startList();
                p.printAtom(name);
                printSExp(p, type);
                p.endList();
            }

            // Expressions
            case IntLiteral(Long value, int line, int col) -> p.printAtom(String.valueOf(value));
            case BoolLiteral(boolean value, int line, int col) ->
                p.printAtom(value ? "true" : "false");
            case CharLiteral(int value, int line, int col) ->
                p.printAtom("'" + escapeString(String.valueOf((char) value)) + "'");
            case StringLiteral(String value, int line, int col) ->
                p.printAtom("\"" + escapeString(value) + "\"");
            case NullLiteral _ -> p.printAtom("null");
            case ArrayLiteral(List<Expression> elements, int line, int col) ->
                printList(p, elements);
            case ArithmeticBinaryOperation(
                Expression left, ArithmeticBinaryOperationType op, Expression right, int line,
                int col
            ) -> {
                p.startList();
                p.printAtom(arithmeticOpToString(op));
                printSExp(p, left);
                printSExp(p, right);
                p.endList();
            }
            case BooleanBinaryOperation(
                Expression left, BooleanBinaryOperationType op, Expression right, int line, int col
            ) -> {
                p.startList();
                p.printAtom(booleanOpToString(op));
                printSExp(p, left);
                printSExp(p, right);
                p.endList();
            }
            case ComparisonOperation(
                Expression left, ComparisonOperationType op, Expression right, int line, int col
            ) -> {
                p.startList();
                p.printAtom(comparisonOpToString(op));
                printSExp(p, left);
                printSExp(p, right);
                p.endList();
            }
            case ArithmeticUnaryOperation(
                ArithmeticUnaryOperationType op, Expression operand, int line, int col
            ) -> {
                p.startList();
                p.printAtom(arithmeticUnaryOpToString(op));
                printSExp(p, operand);
                p.endList();
            }
            case BooleanUnaryOperation(
                BooleanUnaryOperationType op, Expression operand, int line, int col
            ) -> {
                p.startList();
                p.printAtom(booleanUnaryOpToString(op));
                printSExp(p, operand);
                p.endList();
            }
            case FunctionCall(String name, List<Expression> arguments, int line, int col) -> {
                p.startList();
                p.printAtom(name);
                for (Expression e : arguments) {
                    printSExp(p, e);
                }
                p.endList();
            }
            case LengthExpression(Expression array, int line, int col) -> {
                p.startList();
                p.printAtom("length");
                printSExp(p, array);
                p.endList();
            }
            case VariableIdentifier(String name, int line, int col) -> p.printAtom(name);
            case ArrayAccess(Expression array, Expression index, int line, int col) -> {
                p.startList();
                p.printAtom("[]");
                printSExp(p, array);
                printSExp(p, index);
                p.endList();
            }
            case FieldAccess(Expression object, String field, int line, int col) -> {
                p.startList();
                p.printAtom(".");
                printSExp(p, object);
                p.printAtom(field);
                p.endList();
            }
            // Other
            case Parameter(String name, Type type, int line, int col) -> {
                p.startList();
                p.printAtom(name);
                printSExp(p, type);
                p.endList();
            }
            case VariableDeclarator(String name, Type type, boolean global, int line, int col) -> {
                p.startList();
                p.printAtom(name);
                printSExp(p, type);
                p.endList();
            }
            case FieldDeclaration(String name, Type type, int line, int col) -> {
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

    int line();

    int column();

    sealed interface Type extends ASTNode permits IntType, BoolType, ArrayType, RecordType {

    }

    sealed interface Definition extends ASTNode permits FunctionDefinition,
        GlobalVariableDeclaration, RecordDefinition {

    }

    sealed interface Statement extends ASTNode permits Block, VariableDeclaration, Assignment,
        IfStatement, IfElseStatement, WhileStatement, ReturnStatement, BreakStatement,
        ProcedureCall {

    }

    sealed interface AssignmentTarget extends ASTNode permits IdentifierTarget, ArrayAccessTarget,
        UnderscoreTarget, DeclarationTarget, FieldAccessTarget {
        String name();
    }

    sealed interface Expression extends ASTNode {

    }

    sealed interface ArithmeticExpression extends Expression {

    }

    sealed interface BooleanExpression extends Expression {

    }

    record Program(List<UseStatement> useStatements, List<ASTNode> defsAndDecls, int line,
                   int column) implements
        ASTNode {

        public Program(List<UseStatement> uses, List<ASTNode> defsAndDecls) {
            this(uses, defsAndDecls, 0, 0);
        }
    }

    record Interface(List<MethodSignature> methodSignatures, List<RecordDefinition> recordDefinitions,
                     int line, int column) implements ASTNode {

        public Interface(List<MethodSignature> methodSignatures,
                         List<RecordDefinition> recordDefinitions) {
            this(methodSignatures, recordDefinitions, 0, 0);
        }
    }

    record UseStatement(String moduleName, int line, int column) implements ASTNode {

        public UseStatement(String moduleName) {
            this(moduleName, 0, 0);
        }
    }

    record MethodSignature(String name, List<Parameter> parameters,
                           List<Type> returnTypes, int line, int column) implements ASTNode {

        public MethodSignature(String name, List<Parameter> parameters, List<Type> returnTypes) {
            this(name, parameters, returnTypes, 0, 0);
        }
    }

    record IntType(int line, int column) implements Type {

        public IntType() {
            this(0, 0);
        }
    }

    record BoolType(int line, int column) implements Type {

        public BoolType() {
            this(0, 0);
        }
    }

    record ArrayType(Type baseType, Maybe<Expression> size, int line, int column) implements Type {

        public ArrayType(Type baseType, Maybe<Expression> size) {
            this(baseType, size, 0, 0);
        }
    }

    record FunctionDefinition(String name, List<Parameter> parameters, List<Type> returnTypes,
                              Block body, boolean isProcedure, int line, int column) implements
        Definition {

        public FunctionDefinition(String name, List<Parameter> parameters, List<Type> returnTypes,
            Block body, boolean isProcedure) {
            this(name, parameters, returnTypes, body, isProcedure, 0, 0);
        }
    }

    record GlobalVariableDeclaration(String name, Type type,
                                     Maybe<Expression> initializer, int line, int column) implements
        Definition {

        public GlobalVariableDeclaration(String name, Type type, Maybe<Expression> initializer) {
            this(name, type, initializer, 0, 0);
        }
    }

    record Block(List<Statement> statements, int line, int column) implements Statement {

        public Block(List<Statement> statements) {
            this(statements, 0, 0);
        }
    }

    record VariableDeclaration(List<VariableDeclarator> declarators,
                               Maybe<Expression> initializer, int line, int column) implements
        Statement {

        public VariableDeclaration(List<VariableDeclarator> declarators,
            Maybe<Expression> initializer) {
            this(declarators, initializer, 0, 0);
        }
    }

    record Assignment(List<AssignmentTarget> targets, List<Expression> value, int line,
                      int column) implements Statement {

        public Assignment(List<AssignmentTarget> targets, List<Expression> value) {
            this(targets, value, 0, 0);
        }
    }

    record IfStatement(Expression condition, Statement body, int line, int column) implements
        Statement {

        public IfStatement(Expression condition, Statement body) {
            this(condition, body, 0, 0);
        }
    }

    record IfElseStatement(Expression condition, Statement ifBody, Statement elseBody, int line,
                           int column) implements
        Statement {

        public IfElseStatement(Expression condition, Statement ifBody, Statement elseBody) {
            this(condition, ifBody, elseBody, 0, 0);
        }
    }

    record WhileStatement(Expression condition, Statement body, int line, int column) implements
        Statement {

        public WhileStatement(Expression condition, Statement body) {
            this(condition, body, 0, 0);
        }
    }

    record ReturnStatement(List<Expression> values, int line, int column) implements Statement {

        public ReturnStatement(List<Expression> values) {
            this(values, 0, 0);
        }
    }

    record BreakStatement(int line, int column) implements Statement {

        public BreakStatement() {
            this(0, 0);
        }
    }

    record ProcedureCall(String name, List<Expression> arguments, int line, int column) implements
        Statement {

        public ProcedureCall(String name, List<Expression> arguments) {
            this(name, arguments, 0, 0);
        }
    }

    record IdentifierTarget(String name, int line, int column) implements AssignmentTarget {

        public IdentifierTarget(String name) {
            this(name, 0, 0);
        }
    }

    record ArrayAccessTarget(Expression array, Expression index, int line, int column) implements
        AssignmentTarget {

        public ArrayAccessTarget(Expression array, Expression index) {
            this(array, index, 0, 0);
        }

        public String name() {
            return array.toString() + "[" +  index.toString() + "]";
        }
    }

    record UnderscoreTarget(int line, int column) implements AssignmentTarget {

        public UnderscoreTarget() {
            this(0, 0);
        }
        public String name() {
            return "_";
        }
    }

    record DeclarationTarget(String name, Type type, boolean global, int line,
                             int column) implements
        AssignmentTarget {

        public DeclarationTarget(String name, Type type, boolean global) {
            this(name, type, global, 0, 0);
        }

        public DeclarationTarget(String name, Type type) {
            this(name, type, false, 0, 0);
        }
    }

    record IntLiteral(Long value, int line, int column) implements ArithmeticExpression {

        public IntLiteral(Long value) {
            this(value, 0, 0);
        }
    }

    record BoolLiteral(boolean value, int line, int column) implements BooleanExpression {

        public BoolLiteral(boolean value) {
            this(value, 0, 0);
        }
    }

    record CharLiteral(int value, int line, int column) implements ArithmeticExpression {

        public CharLiteral(int value) {
            this(value, 0, 0);
        }
    }

    record StringLiteral(String value, int line, int column) implements ArithmeticExpression {

        public StringLiteral(String value) {
            this(value, 0, 0);
        }
    }

    record ArrayLiteral(List<Expression> elements, int line, int column) implements
        ArithmeticExpression {

        public ArrayLiteral(List<Expression> elements) {
            this(elements, 0, 0);
        }
    }

    record ArithmeticBinaryOperation(Expression left, ArithmeticBinaryOperationType op,
                                     Expression right, int line, int column) implements
        ArithmeticExpression {

        public ArithmeticBinaryOperation(Expression left, ArithmeticBinaryOperationType op,
            Expression right) {
            this(left, op, right, 0, 0);
        }
    }

    record BooleanBinaryOperation(Expression left, BooleanBinaryOperationType op,
                                  Expression right, int line, int column) implements
        BooleanExpression {

        public BooleanBinaryOperation(Expression left, BooleanBinaryOperationType op,
            Expression right) {
            this(left, op, right, 0, 0);
        }
    }

    record ComparisonOperation(Expression left, ComparisonOperationType op,
                               Expression right, int line, int column) implements
        BooleanExpression {

        public ComparisonOperation(Expression left, ComparisonOperationType op, Expression right) {
            this(left, op, right, 0, 0);
        }
    }

    record ArithmeticUnaryOperation(ArithmeticUnaryOperationType op, Expression operand, int line,
                                    int column) implements
        ArithmeticExpression {

        public ArithmeticUnaryOperation(ArithmeticUnaryOperationType op, Expression operand) {
            this(op, operand, 0, 0);
        }
    }

    record BooleanUnaryOperation(BooleanUnaryOperationType op, Expression operand, int line,
                                 int column) implements
        BooleanExpression {

        public BooleanUnaryOperation(BooleanUnaryOperationType op, Expression operand) {
            this(op, operand, 0, 0);
        }
    }

    record FunctionCall(String name, List<Expression> arguments, int line, int column) implements
        Expression {

        public FunctionCall(String name, List<Expression> arguments) {
            this(name, arguments, 0, 0);
        }
    }

    record LengthExpression(Expression array, int line, int column) implements
        ArithmeticExpression {

        public LengthExpression(Expression array) {
            this(array, 0, 0);
        }
    }

    record VariableIdentifier(String name, int line, int column) implements Expression {

        public VariableIdentifier(String name) {
            this(name, 0, 0);
        }
    }

    record ArrayAccess(Expression array, Expression index, int line, int column) implements
        Expression {

        public ArrayAccess(Expression array, Expression index) {
            this(array, index, 0, 0);
        }
    }

    record Parameter(String name, Type type, int line, int column) implements ASTNode {

        public Parameter(String name, Type type) {
            this(name, type, 0, 0);
        }
    }

    record VariableDeclarator(String name, Type type, boolean global, int line,
                              int column) implements ASTNode {

        public VariableDeclarator(String name, Type type, boolean global) {
            this(name, type, global, 0, 0);
        }

        public VariableDeclarator(String name, Type type) {
            this(name, type, false, 0, 0);
        }
    }

    record RecordType(String name, int line, int column) implements Type {

        public RecordType(String name) {
            this(name, 0, 0);
        }
    }

    record NullLiteral(int line, int column) implements Expression {

        public NullLiteral() {
            this(0, 0);
        }
    }

    record FieldAccess(Expression object, String field, int line, int column) implements Expression {

        public FieldAccess(Expression object, String field) {
            this(object, field, 0, 0);
        }
    }

    record FieldAccessTarget(Expression object, String field, int line,
                             int column) implements AssignmentTarget {

        public FieldAccessTarget(Expression object, String field) {
            this(object, field, 0, 0);
        }

        public String name() {
            return object.toString() + "." + field;
        }
    }

    record FieldDeclaration(String name, Type type, int line, int column) implements ASTNode {

        public FieldDeclaration(String name, Type type) {
            this(name, type, 0, 0);
        }
    }

    record RecordDefinition(String name, List<FieldDeclaration> fields, int line,
                            int column) implements Definition {

        public RecordDefinition(String name, List<FieldDeclaration> fields) {
            this(name, fields, 0, 0);
        }
    }
}
