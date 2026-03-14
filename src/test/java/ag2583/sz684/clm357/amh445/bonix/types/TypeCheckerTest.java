package ag2583.sz684.clm357.amh445.bonix.types;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.*;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.exceptions.SemanticException;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TypeCheckerTest {

    private TypeChecker tc;
    private TypedProgram tp;

    @BeforeEach
    void setUp() {
        tc = new TypeChecker();
        tp = new TypedProgram(List.of());
    }

    static FunctionDefinition fn(String name, List<Parameter> params,
                                 List<ASTNode.Type> rets, Block body) {
        return new FunctionDefinition(name, params, rets, body, rets.isEmpty());
    }

    static FunctionDefinition proc(String name, List<Parameter> params, Block body) {
        return new FunctionDefinition(name, params, List.of(), body, true);
    }

    static Program program(Definition... defs) {
        return new Program(List.of(), List.of(defs));
    }

    static Block block(Statement... stmts) {
        return new Block(List.of(stmts));
    }

    static final ASTNode.IntType INT = new ASTNode.IntType();
    static final ASTNode.BoolType BOOL = new ASTNode.BoolType();

    static ASTNode.ArrayType arrayType(ASTNode.Type base) {
        return new ASTNode.ArrayType(base, Maybe.none());
    }

    @Nested
    class ExpressionTests {

        @Test
        void intLiteralHasIntType() throws SemanticException {
            assertThat(tc.checkExpr(new IntLiteral(42L), tp).type())
                    .isEqualTo(Type.IntegerType);
        }

        @Test
        void charLiteralHasIntType() throws SemanticException {
            assertThat(tc.checkExpr(new CharLiteral('a'), tp).type())
                    .isEqualTo(Type.IntegerType);
        }

        @Test
        void boolLiteralHasBoolType() throws SemanticException {
            assertThat(tc.checkExpr(new BoolLiteral(true), tp).type())
                    .isEqualTo(Type.BooleanType);
            assertThat(tc.checkExpr(new BoolLiteral(false), tp).type())
                    .isEqualTo(Type.BooleanType);
        }

        @Test
        void stringLiteralHasIntArrayType() throws SemanticException {
            assertThat(tc.checkExpr(new StringLiteral("hello"), tp).type())
                    .isEqualTo(Type.StringType);
        }

        @Test
        void unboundVariableThrows() {
            assertThatThrownBy(() -> tc.checkExpr(new VariableIdentifier("x"), tp))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("Undeclared");
        }

        @Test
        void arithmeticBinaryOpIntPlusInt() throws SemanticException {
            Expression expr = new ArithmeticBinaryOperation(
                    new IntLiteral(3L),
                    ArithmeticBinaryOperationType.PLUS,
                    new IntLiteral(4L));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.IntegerType);
        }

        @Test
        void arithmeticBinaryOpIntTimesInt() throws SemanticException {
            Expression expr = new ArithmeticBinaryOperation(
                    new IntLiteral(3L),
                    ArithmeticBinaryOperationType.TIMES,
                    new IntLiteral(4L));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.IntegerType);
        }

        @Test
        void arithmeticBinaryOpIntPlusBoolThrows() {
            Expression expr = new ArithmeticBinaryOperation(
                    new IntLiteral(3L),
                    ArithmeticBinaryOperationType.PLUS,
                    new BoolLiteral(true));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void arithmeticBinaryOpBoolPlusBoolThrows() {
            Expression expr = new ArithmeticBinaryOperation(
                    new BoolLiteral(true),
                    ArithmeticBinaryOperationType.PLUS,
                    new BoolLiteral(false));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void comparisonLessThanIntInt() throws SemanticException {
            Expression expr = new ComparisonOperation(
                    new IntLiteral(3L),
                    ComparisonOperationType.LESS_THAN,
                    new IntLiteral(4L));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void comparisonLessThanBoolBoolThrows() {
            Expression expr = new ComparisonOperation(
                    new BoolLiteral(true),
                    ComparisonOperationType.LESS_THAN,
                    new BoolLiteral(false));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void equalityIntInt() throws SemanticException {
            Expression expr = new ComparisonOperation(
                    new IntLiteral(3L),
                    ComparisonOperationType.EQUAL,
                    new IntLiteral(3L));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void equalityBoolBool() throws SemanticException {
            Expression expr = new ComparisonOperation(
                    new BoolLiteral(true),
                    ComparisonOperationType.EQUAL,
                    new BoolLiteral(false));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void equalityMismatchThrows() {
            Expression expr = new ComparisonOperation(
                    new IntLiteral(3L),
                    ComparisonOperationType.EQUAL,
                    new BoolLiteral(true));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void notEqualIntInt() throws SemanticException {
            Expression expr = new ComparisonOperation(
                    new IntLiteral(1L),
                    ComparisonOperationType.NOT_EQUAL,
                    new IntLiteral(2L));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void booleanAndBoolBool() throws SemanticException {
            Expression expr = new BooleanBinaryOperation(
                    new BoolLiteral(true),
                    BooleanBinaryOperationType.AND,
                    new BoolLiteral(false));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void booleanOrBoolBool() throws SemanticException {
            Expression expr = new BooleanBinaryOperation(
                    new BoolLiteral(true),
                    BooleanBinaryOperationType.OR,
                    new BoolLiteral(false));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void booleanAndIntIntThrows() {
            Expression expr = new BooleanBinaryOperation(
                    new IntLiteral(3L),
                    BooleanBinaryOperationType.AND,
                    new IntLiteral(4L));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void unaryMinusInt() throws SemanticException {
            Expression expr = new ArithmeticUnaryOperation(
                    ArithmeticUnaryOperationType.MINUS,
                    new IntLiteral(5L));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.IntegerType);
        }

        @Test
        void unaryMinusBoolThrows() {
            Expression expr = new ArithmeticUnaryOperation(
                    ArithmeticUnaryOperationType.MINUS,
                    new BoolLiteral(true));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void unaryNotBool() throws SemanticException {
            Expression expr = new BooleanUnaryOperation(
                    BooleanUnaryOperationType.NOT,
                    new BoolLiteral(true));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void unaryNotIntThrows() {
            Expression expr = new BooleanUnaryOperation(
                    BooleanUnaryOperationType.NOT,
                    new IntLiteral(5L));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void arrayLiteralAllInt() throws SemanticException {
            Expression expr = new ArrayLiteral(
                    List.of(new IntLiteral(1L), new IntLiteral(2L), new IntLiteral(3L)));
            assertThat(tc.checkExpr(expr, tp).type())
                    .isEqualTo(new Type.ArrayType(Type.IntegerType));
        }

        @Test
        void arrayLiteralAllBool() throws SemanticException {
            Expression expr = new ArrayLiteral(
                    List.of(new BoolLiteral(true), new BoolLiteral(false)));
            assertThat(tc.checkExpr(expr, tp).type())
                    .isEqualTo(new Type.ArrayType(Type.BooleanType));
        }

        @Test
        void arrayLiteralMixedTypesThrows() {
            Expression expr = new ArrayLiteral(
                    List.of(new BoolLiteral(true), new IntLiteral(1L)));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void arrayLiteralEmpty() throws SemanticException {
            Expression expr = new ArrayLiteral(List.of());
            assertThat(tc.checkExpr(expr, tp).type()).isInstanceOf(Type.ArrayType.class);
        }

        @Test
        void lengthOfArrayReturnsInt() throws SemanticException {
            Expression expr = new LengthExpression(
                    new ArrayLiteral(List.of(new IntLiteral(1L), new IntLiteral(2L))));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.IntegerType);
        }

        @Test
        void lengthOfNonArrayThrows() {
            Expression expr = new LengthExpression(new IntLiteral(5L));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void arrayAccessIntArray() throws SemanticException {
            Expression expr = new ArrayAccess(
                    new ArrayLiteral(List.of(new IntLiteral(1L), new IntLiteral(2L))),
                    new IntLiteral(0L));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.IntegerType);
        }

        @Test
        void arrayAccessNonArrayThrows() {
            Expression expr = new ArrayAccess(
                    new IntLiteral(5L),
                    new IntLiteral(0L));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void arrayAccessNonIntIndexThrows() {
            Expression expr = new ArrayAccess(
                    new ArrayLiteral(List.of(new IntLiteral(1L))),
                    new BoolLiteral(true));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void arrayConcatSameType() throws SemanticException {
            Expression expr = new ArithmeticBinaryOperation(
                    new ArrayLiteral(List.of(new IntLiteral(1L))),
                    ArithmeticBinaryOperationType.PLUS,
                    new ArrayLiteral(List.of(new IntLiteral(2L))));
            assertThat(tc.checkExpr(expr, tp).type())
                    .isEqualTo(new Type.ArrayType(Type.IntegerType));
        }

        @Test
        void arrayConcatDifferentTypesThrows() {
            Expression expr = new ArithmeticBinaryOperation(
                    new ArrayLiteral(List.of(new IntLiteral(1L))),
                    ArithmeticBinaryOperationType.PLUS,
                    new ArrayLiteral(List.of(new BoolLiteral(true))));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void arrayConcatWithIntThrows() {
            Expression expr = new ArithmeticBinaryOperation(
                    new ArrayLiteral(List.of(new IntLiteral(1L))),
                    ArithmeticBinaryOperationType.PLUS,
                    new IntLiteral(5L));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void functionCallMatchingArgs() throws SemanticException {
            tc.collectTopLevel(fn("f",
                    List.of(new Parameter("x", INT)),
                    List.of(INT),
                    block(new ReturnStatement(List.of(new IntLiteral(0L))))));
            Expression expr = new FunctionCall("f", List.of(new IntLiteral(42L)));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.IntegerType);
        }

        @Test
        void functionCallWrongArgTypeThrows() throws SemanticException {
            tc.collectTopLevel(fn("f",
                    List.of(new Parameter("x", INT)),
                    List.of(INT),
                    block(new ReturnStatement(List.of(new IntLiteral(0L))))));
            Expression expr = new FunctionCall("f", List.of(new BoolLiteral(true)));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void functionCallWrongArgCountThrows() throws SemanticException {
            tc.collectTopLevel(fn("f",
                    List.of(new Parameter("x", INT)),
                    List.of(INT),
                    block(new ReturnStatement(List.of(new IntLiteral(0L))))));
            Expression expr = new FunctionCall("f",
                    List.of(new IntLiteral(1L), new IntLiteral(2L)));
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void procedureAsExpressionThrows() throws SemanticException {
            tc.collectTopLevel(proc("p", List.of(),
                    block(new ReturnStatement(List.of()))));
            Expression expr = new FunctionCall("p", List.of());
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("exactly one value");
        }

        @Test
        void undeclaredFunctionThrows() {
            Expression expr = new FunctionCall("unknown", List.of());
            assertThatThrownBy(() -> tc.checkExpr(expr, tp))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("Undeclared");
        }

        @Test
        void stringConcatenation() throws SemanticException {
            Expression expr = new ArithmeticBinaryOperation(
                    new StringLiteral("hello"),
                    ArithmeticBinaryOperationType.PLUS,
                    new StringLiteral("world"));
            assertThat(tc.checkExpr(expr, tp).type())
                    .isEqualTo(Type.StringType);
        }

        @Test
        void nestedArrayAccess() throws SemanticException {
            Expression inner = new ArrayAccess(
                    new ArrayLiteral(List.of(
                            new ArrayLiteral(List.of(new IntLiteral(1L), new IntLiteral(2L))),
                            new ArrayLiteral(List.of(new IntLiteral(3L), new IntLiteral(4L))))),
                    new IntLiteral(0L));
            Expression expr = new ArrayAccess(inner, new IntLiteral(1L));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.IntegerType);
        }

        @Test
        void equalityOnArrays() throws SemanticException {
            Expression expr = new ComparisonOperation(
                    new ArrayLiteral(List.of(new IntLiteral(1L))),
                    ComparisonOperationType.EQUAL,
                    new ArrayLiteral(List.of(new IntLiteral(2L))));
            assertThat(tc.checkExpr(expr, tp).type()).isEqualTo(Type.BooleanType);
        }
    }


    @Nested
    class StatementTests {

        @Test
        void emptyBlockIsUnit() throws SemanticException {
            assertThat(tc.checkStmt(block(), tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void blockWithReturnIsVoid() throws SemanticException {
            Program prog = program(
                    proc("main", List.of(), block(new ReturnStatement(List.of())))
            );
            tc.check(prog);
        }

        @Test
        void ifStatementBoolConditionUnit() throws SemanticException {
            Statement stmt = new IfStatement(
                    new BoolLiteral(true),
                    block());
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void ifStatementNonBoolConditionThrows() {
            Statement stmt = new IfStatement(
                    new IntLiteral(1L),
                    block());
            assertThatThrownBy(() -> tc.checkStmt(stmt, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void ifElseBothReturnIsVoid() throws SemanticException {
            Program prog = program(
                    proc("main", List.of(),
                            block(new IfElseStatement(
                                    new BoolLiteral(true),
                                    block(new ReturnStatement(List.of())),
                                    block(new ReturnStatement(List.of())))))
            );
            tc.check(prog);
        }

        @Test
        void ifElseOneReturnsIsUnit() throws SemanticException {
            Statement stmt = new IfElseStatement(
                    new BoolLiteral(true),
                    block(),
                    block());
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void whileBoolConditionUnit() throws SemanticException {
            Statement stmt = new WhileStatement(
                    new BoolLiteral(true),
                    block());
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void whileNonBoolConditionThrows() {
            Statement stmt = new WhileStatement(
                    new IntLiteral(0L),
                    block());
            assertThatThrownBy(() -> tc.checkStmt(stmt, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void returnMatchingTypesIsVoid() throws SemanticException {
            Program prog = program(
                    fn("f", List.of(), List.of(INT),
                            block(new ReturnStatement(List.of(new IntLiteral(42L)))))
            );
            tc.check(prog);
        }

        @Test
        void returnMismatchedTypesThrows() {
            Program prog = program(
                    fn("f", List.of(), List.of(INT),
                            block(new ReturnStatement(List.of(new BoolLiteral(true)))))
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("Return type mismatch");
        }

        @Test
        void returnWrongArityThrows() {
            Program prog = program(
                    fn("f", List.of(), List.of(INT),
                            block(new ReturnStatement(
                                    List.of(new IntLiteral(1L), new IntLiteral(2L)))))
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("arity");
        }

        @Test
        void procedureCallMatchingArgs() throws SemanticException {
            tc.collectTopLevel(proc("p",
                    List.of(new Parameter("x", INT)),
                    block(new ReturnStatement(List.of()))));
            Statement stmt = new ProcedureCall("p", List.of(new IntLiteral(42L)));
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void procedureCallWrongArgTypeThrows() throws SemanticException {
            tc.collectTopLevel(proc("p",
                    List.of(new Parameter("x", INT)),
                    block(new ReturnStatement(List.of()))));
            Statement stmt = new ProcedureCall("p", List.of(new BoolLiteral(true)));
            assertThatThrownBy(() -> tc.checkStmt(stmt, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void callingFunctionAsProcedureThrows() throws SemanticException {
            tc.collectTopLevel(fn("f", List.of(), List.of(INT),
                    block(new ReturnStatement(List.of(new IntLiteral(0L))))));
            Statement stmt = new ProcedureCall("f", List.of());
            assertThatThrownBy(() -> tc.checkStmt(stmt, tp))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("not a procedure");
        }

        @Test
        void variableDeclarationFreshName() throws SemanticException {
            Statement stmt = new VariableDeclaration(
                    List.of(new VariableDeclarator("x", INT)),
                    Maybe.none());
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void variableDeclarationWithInit() throws SemanticException {
            Statement stmt = new VariableDeclaration(
                    List.of(new VariableDeclarator("x", INT)),
                    Maybe.some(new IntLiteral(42L)));
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void variableDeclarationInitTypeMismatchThrows() {
            Statement stmt = new VariableDeclaration(
                    List.of(new VariableDeclarator("x", INT)),
                    Maybe.some(new BoolLiteral(true)));
            assertThatThrownBy(() -> tc.checkStmt(stmt, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void variableDeclarationDuplicateInScopeThrows() throws SemanticException {
            tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("x", INT)),
                    Maybe.none()), tp);
            assertThatThrownBy(() -> tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("x", INT)),
                    Maybe.none()), tp))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("Duplicate");
        }

        @Test
        void variableDeclarationArrayWithDimension() throws SemanticException {
            Statement stmt = new VariableDeclaration(
                    List.of(new VariableDeclarator("x",
                            new ASTNode.ArrayType(INT, Maybe.some(new IntLiteral(3L))))),
                    Maybe.none());
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void variableDeclarationArrayWithBoolDimensionThrows() {
            Statement stmt = new VariableDeclaration(
                    List.of(new VariableDeclarator("x",
                            new ASTNode.ArrayType(INT, Maybe.some(new BoolLiteral(true))))),
                    Maybe.none());
            assertThatThrownBy(() -> tc.checkStmt(stmt, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void assignmentTypeMatch() throws SemanticException {
            tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("x", INT)),
                    Maybe.none()), tp);
            Statement stmt = new Assignment(
                    List.of(new IdentifierTarget("x")),
                    List.of(new IntLiteral(5L)));
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void assignmentTypeMismatchThrows() throws SemanticException {
            tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("x", INT)),
                    Maybe.none()), tp);
            Statement stmt = new Assignment(
                    List.of(new IdentifierTarget("x")),
                    List.of(new BoolLiteral(true)));
            assertThatThrownBy(() -> tc.checkStmt(stmt, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void arrayAssignment() throws SemanticException {
            tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("arr", arrayType(INT))),
                    Maybe.none()), tp);
            Statement stmt = new Assignment(
                    List.of(new ArrayAccessTarget(
                            new VariableIdentifier("arr"),
                            new IntLiteral(0L))),
                    List.of(new IntLiteral(5L)));
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void multiAssignFromFunctionCall() throws SemanticException {
            tc.collectTopLevel(fn("f", List.of(),
                    List.of(INT, BOOL),
                    block(new ReturnStatement(
                            List.of(new IntLiteral(0L), new BoolLiteral(true))))));
            tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("x", INT)),
                    Maybe.none()), tp);
            tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("y", BOOL)),
                    Maybe.none()), tp);
            Statement stmt = new Assignment(
                    List.of(new IdentifierTarget("x"), new IdentifierTarget("y")),
                    List.of(new FunctionCall("f", List.of())));
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void multiAssignWithUnderscore() throws SemanticException {
            tc.collectTopLevel(fn("f", List.of(),
                    List.of(INT, BOOL),
                    block(new ReturnStatement(
                            List.of(new IntLiteral(0L), new BoolLiteral(true))))));
            tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("y", BOOL)),
                    Maybe.none()), tp);
            Statement stmt = new Assignment(
                    List.of(new UnderscoreTarget(), new IdentifierTarget("y")),
                    List.of(new FunctionCall("f", List.of())));
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void multiAssignArityMismatchThrows() throws SemanticException {
            tc.collectTopLevel(fn("f", List.of(),
                    List.of(INT),
                    block(new ReturnStatement(List.of(new IntLiteral(0L))))));
            tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("x", INT)),
                    Maybe.none()), tp);
            tc.checkStmt(new VariableDeclaration(
                    List.of(new VariableDeclarator("y", INT)),
                    Maybe.none()), tp);
            Statement stmt = new Assignment(
                    List.of(new IdentifierTarget("x"), new IdentifierTarget("y")),
                    List.of(new FunctionCall("f", List.of())));
            assertThatThrownBy(() -> tc.checkStmt(stmt, tp))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void multiAssignWithDeclarationTarget() throws SemanticException {
            tc.collectTopLevel(fn("f", List.of(),
                    List.of(INT),
                    block(new ReturnStatement(List.of(new IntLiteral(0L))))));
            Statement stmt = new Assignment(
                    List.of(new DeclarationTarget("x", INT)),
                    List.of(new FunctionCall("f", List.of())));
            assertThat(tc.checkStmt(stmt, tp).resultType()).isEqualTo(Type.UNIT);
        }

        @Test
        void unreachableCodeAfterReturnThrows() {
            Program prog = program(
                    proc("main", List.of(),
                            block(
                                    new ReturnStatement(List.of()),
                                    new VariableDeclaration(
                                            List.of(new VariableDeclarator("x", INT)),
                                            Maybe.none())))
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("Unreachable");
        }
    }

    @Nested
    class TopLevelTests {

        @Test
        void validProgramWithFunction() throws SemanticException {
            Program prog = program(
                    fn("f", List.of(new Parameter("x", INT)),
                            List.of(INT),
                            block(new ReturnStatement(
                                    List.of(new VariableIdentifier("x")))))
            );
            tc.check(prog);
        }

        @Test
        void validProgramWithProcedure() throws SemanticException {
            Program prog = program(
                    proc("p", List.of(), block())
            );
            tc.check(prog);
        }

        @Test
        void functionBodyMissingReturnThrows() {
            Program prog = program(
                    fn("f", List.of(), List.of(INT), block())
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("does not return");
        }

        @Test
        void duplicateFunctionNameThrows() {
            Program prog = program(
                    proc("f", List.of(), block()),
                    proc("f", List.of(), block())
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("Duplicate");
        }

        @Test
        void duplicateGlobalVarThrows() {
            Program prog = program(
                    new GlobalVariableDeclaration("x", INT, Maybe.none()),
                    new GlobalVariableDeclaration("x", BOOL, Maybe.none())
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("Duplicate");
        }

        @Test
        void globalVarTypeMismatchThrows() {
            Program prog = program(
                    new GlobalVariableDeclaration("x", INT,
                            Maybe.some(new BoolLiteral(true)))
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class);
        }

        @Test
        void globalVarCorrectInit() throws SemanticException {
            Program prog = program(
                    new GlobalVariableDeclaration("x", INT,
                            Maybe.some(new IntLiteral(42L)))
            );
            tc.check(prog);
        }

        @Test
        void mutualRecursion() throws SemanticException {
            Program prog = program(
                    fn("f", List.of(new Parameter("n", INT)),
                            List.of(INT),
                            block(new ReturnStatement(
                                    List.of(new FunctionCall("g",
                                            List.of(new IntLiteral(0L))))))),
                    fn("g", List.of(new Parameter("n", INT)),
                            List.of(INT),
                            block(new ReturnStatement(
                                    List.of(new FunctionCall("f",
                                            List.of(new IntLiteral(0L)))))))
            );
            tc.check(prog);
        }

        @Test
        void functionCanUseGlobalVar() throws SemanticException {
            Program prog = program(
                    new GlobalVariableDeclaration("count", INT, Maybe.some(new IntLiteral(0L))),
                    fn("getCount", List.of(), List.of(INT),
                            block(new ReturnStatement(
                                    List.of(new VariableIdentifier("count")))))
            );
            tc.check(prog);
        }

        @Test
        void functionWithMultipleReturns() throws SemanticException {
            Program prog = program(
                    fn("f", List.of(),
                            List.of(INT, BOOL),
                            block(new ReturnStatement(
                                    List.of(new IntLiteral(0L), new BoolLiteral(true)))))
            );
            tc.check(prog);
        }

        @Test
        void functionReturnsThroughIfElse() throws SemanticException {
            Program prog = program(
                    fn("f", List.of(), List.of(INT),
                            block(new IfElseStatement(
                                    new BoolLiteral(true),
                                    block(new ReturnStatement(List.of(new IntLiteral(1L)))),
                                    block(new ReturnStatement(List.of(new IntLiteral(2L)))))))
            );
            tc.check(prog);
        }

        @Test
        void functionDoesNotReturnOnAllPathsThrows() {
            Program prog = program(
                    fn("f", List.of(), List.of(INT),
                            block(new IfStatement(
                                    new BoolLiteral(true),
                                    block(new ReturnStatement(List.of(new IntLiteral(1L)))))))
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("does not return");
        }

        @Test
        void duplicateParameterThrows() {
            Program prog = program(
                    proc("f",
                            List.of(new Parameter("x", INT), new Parameter("x", BOOL)),
                            block())
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("Duplicate parameter");
        }

        @Test
        void procedureWithReturnNoValuesSucceeds() throws SemanticException {
            Program prog = program(
                    proc("p", List.of(),
                            block(new ReturnStatement(List.of())))
            );
            tc.check(prog);
        }

        @Test
        void functionWithWhileAndReturn() {
            Program prog = program(
                    fn("f", List.of(), List.of(INT),
                            block(new WhileStatement(
                                    new BoolLiteral(true),
                                    block(new ReturnStatement(List.of(new IntLiteral(0L)))))))
            );
            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("does not return");
        }

        @Test
        void functionWithVarDeclAndReturn() throws SemanticException {
            Program prog = program(
                    fn("f", List.of(), List.of(INT),
                            block(
                                    new VariableDeclaration(
                                            List.of(new VariableDeclarator("x", INT)),
                                            Maybe.some(new IntLiteral(42L))),
                                    new ReturnStatement(
                                            List.of(new VariableIdentifier("x")))))
            );
            tc.check(prog);
        }

        @Test
        void procedureWithVoidBody() throws SemanticException {
            Program prog = program(
                    proc("p", List.of(),
                            block(new ReturnStatement(List.of())))
            );
            tc.check(prog);
        }

        @Test
        void programWithArrayOperations() throws SemanticException {
            Program prog = program(
                    fn("f", List.of(), List.of(arrayType(INT)),
                            block(new ReturnStatement(
                                    List.of(new ArrayLiteral(
                                            List.of(new IntLiteral(1L),
                                                    new IntLiteral(2L),
                                                    new IntLiteral(3L)))))))
            );
            tc.check(prog);
        }

        @Test
        void globalInitializerMustBeLiteral() {
            Program prog = new Program(
                    List.of(),
                    List.of(
                            new Assignment(
                                    List.of(new DeclarationTarget("a", INT, true)),
                                    List.of(new ArithmeticBinaryOperation(
                                            new IntLiteral(1L),
                                            ArithmeticBinaryOperationType.PLUS,
                                            new IntLiteral(2L)))),
                            proc("main", List.of(), block())
                    )
            );

            assertThatThrownBy(() -> tc.check(prog))
                    .isInstanceOf(SemanticException.class)
                    .hasMessageContaining("Global initializer must be a literal");
        }
    }

    @Nested
    class ResolveTypeTests {

        @Test
        void intTypeResolvesToIntegerType() {
            assertThat(tc.resolveType(INT)).isEqualTo(Type.IntegerType);
        }

        @Test
        void boolTypeResolvesToBooleanType() {
            assertThat(tc.resolveType(BOOL)).isEqualTo(Type.BooleanType);
        }

        @Test
        void arrayTypeResolvesToArrayType() {
            assertThat(tc.resolveType(arrayType(INT)))
                    .isEqualTo(new Type.ArrayType(Type.IntegerType));
        }

        @Test
        void nestedArrayTypeResolves() {
            assertThat(tc.resolveType(arrayType(arrayType(INT))))
                    .isEqualTo(new Type.ArrayType(new Type.ArrayType(Type.IntegerType)));
        }
    }
}
