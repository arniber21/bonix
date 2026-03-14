package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ComparisonOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Program;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArithmeticBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArithmeticUnaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedAssignment;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBlock;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBoolLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBooleanBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBooleanUnaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedCharLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedComparisonOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIdentifierTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIfStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedLengthExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedStringLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableIdentifier;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedWhileStatement;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ConstantFolderTest {


    static TypedIntLiteral intLit(long v) {
        return new TypedIntLiteral(v, Type.IntegerType);
    }

    static TypedBoolLiteral boolLit(boolean v) {
        return new TypedBoolLiteral(v, Type.BooleanType);
    }

    static TypedCharLiteral charLit(int v) {
        return new TypedCharLiteral(v, Type.IntegerType);
    }

    static TypedStringLiteral strLit(String v, TypedProgram p) {
        return new TypedStringLiteral(v, Type.StringType, 0, 0, p);
    }

    static TypedVariableIdentifier varRef(String name) {
        return new TypedVariableIdentifier(name, Type.IntegerType);
    }

    static TypedVariableIdentifier boolVarRef(String name) {
        return new TypedVariableIdentifier(name, Type.BooleanType);
    }

    static TypedProgram program() {
        return new TypedProgram(List.of());
    }

    @Nested
    class ArithmeticFolding {

        @Test
        void foldAddition() {
            var expr = new TypedArithmeticBinaryOperation(intLit(3),
                ArithmeticBinaryOperationType.PLUS, intLit(4), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(7));
        }

        @Test
        void foldSubtraction() {
            var expr = new TypedArithmeticBinaryOperation(intLit(10),
                ArithmeticBinaryOperationType.MINUS, intLit(3), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(7));
        }

        @Test
        void foldMultiplication() {
            var expr = new TypedArithmeticBinaryOperation(intLit(3),
                ArithmeticBinaryOperationType.TIMES, intLit(4), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(12));
        }

        @Test
        void foldDivision() {
            var expr = new TypedArithmeticBinaryOperation(intLit(10),
                ArithmeticBinaryOperationType.DIVIDE, intLit(3), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(3));
        }

        @Test
        void foldModulo() {
            var expr = new TypedArithmeticBinaryOperation(intLit(10),
                ArithmeticBinaryOperationType.MODULO, intLit(3), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(1));
        }

        @Test
        void foldHighMult() {
            var expr = new TypedArithmeticBinaryOperation(intLit(Long.MAX_VALUE),
                ArithmeticBinaryOperationType.HIGH_MULT, intLit(2), Type.IntegerType);
            long expected = Math.multiplyHigh(Long.MAX_VALUE, 2);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(expected));
        }

        @Test
        void foldNested() {
            // (3 + 4) * 2 = 14
            var inner = new TypedArithmeticBinaryOperation(intLit(3),
                ArithmeticBinaryOperationType.PLUS, intLit(4), Type.IntegerType);
            var expr = new TypedArithmeticBinaryOperation(inner,
                ArithmeticBinaryOperationType.TIMES, intLit(2), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(14));
        }

        @Test
        void foldCharPlusInt() {
            // 'a' + 1 = 98
            var expr = new TypedArithmeticBinaryOperation(charLit('a'),
                ArithmeticBinaryOperationType.PLUS, intLit(1), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(98));
        }
    }


    @Nested
    class DivisionByZero {

        @Test
        void divisionByZeroNotFolded() {
            var expr = new TypedArithmeticBinaryOperation(intLit(10),
                ArithmeticBinaryOperationType.DIVIDE, intLit(0), Type.IntegerType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedArithmeticBinaryOperation.class);
        }

        @Test
        void moduloByZeroNotFolded() {
            var expr = new TypedArithmeticBinaryOperation(intLit(10),
                ArithmeticBinaryOperationType.MODULO, intLit(0), Type.IntegerType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedArithmeticBinaryOperation.class);
        }
    }


    @Nested
    class BooleanFolding {

        @Test
        void foldAnd() {
            var expr = new TypedBooleanBinaryOperation(boolLit(true),
                BooleanBinaryOperationType.AND, boolLit(false), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(false));
        }

        @Test
        void foldOr() {
            var expr = new TypedBooleanBinaryOperation(boolLit(false),
                BooleanBinaryOperationType.OR, boolLit(true), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(true));
        }

        @Test
        void foldNot() {
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT, boolLit(true),
                Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(false));
        }

        @Test
        void foldNestedNot() {
            // !(true & false) = !false = true
            var inner = new TypedBooleanBinaryOperation(boolLit(true),
                BooleanBinaryOperationType.AND, boolLit(false), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT, inner,
                Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(true));
        }
    }


    @Nested
    class ComparisonFolding {

        @Test
        void foldLessThan() {
            var expr = new TypedComparisonOperation(intLit(3), ComparisonOperationType.LESS_THAN,
                intLit(4), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(true));
        }

        @Test
        void foldEqualInt() {
            var expr = new TypedComparisonOperation(intLit(5), ComparisonOperationType.EQUAL,
                intLit(5), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(true));
        }

        @Test
        void foldEqualBool() {
            var expr = new TypedComparisonOperation(boolLit(true), ComparisonOperationType.EQUAL,
                boolLit(false), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(false));
        }

        @Test
        void foldNotEqualBool() {
            var expr = new TypedComparisonOperation(boolLit(true),
                ComparisonOperationType.NOT_EQUAL, boolLit(false), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(true));
        }

        @Test
        void foldGreaterThan() {
            var expr = new TypedComparisonOperation(intLit(10),
                ComparisonOperationType.GREATER_THAN, intLit(5), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(true));
        }
    }

    @Nested
    class NonConstantExpressions {

        @Test
        void variableRefNotFolded() {
            TypedExpression result = TypedASTOptimizer.foldExpression(varRef("x"), program());
            assertThat(result).isEqualTo(varRef("x"));
        }

        @Test
        void functionCallNotFolded() {
            var expr = new TypedFunctionCall("f", List.of(intLit(1)), Type.IntegerType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedFunctionCall.class);
        }

        @Test
        void mixedConstantAndVariableNotFullyFolded() {
            // x + 3 stays as-is
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.PLUS, intLit(3), Type.IntegerType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedArithmeticBinaryOperation.class);
        }

        @Test
        void partialFoldInMixedExpression() {
            // x + (3 + 4) -> x + 7
            var inner = new TypedArithmeticBinaryOperation(intLit(3),
                ArithmeticBinaryOperationType.PLUS, intLit(4), Type.IntegerType);
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.PLUS, inner, Type.IntegerType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedArithmeticBinaryOperation.class);
            var binOp = (TypedArithmeticBinaryOperation) result;
            assertThat(binOp.right()).isEqualTo(intLit(7));
        }
    }

    @Nested
    class StatementFolding {

        @Test
        void foldReturnExpression() {
            var stmt = new TypedReturnStatement(List.of(
                new TypedArithmeticBinaryOperation(intLit(3), ArithmeticBinaryOperationType.PLUS,
                    intLit(4), Type.IntegerType)), Type.VOID);
            TypedStatement result = TypedASTOptimizer.foldStatement(stmt, program());
            assertThat(result).isInstanceOf(TypedReturnStatement.class);
            var ret = (TypedReturnStatement) result;
            assertThat(ret.values().getFirst()).isEqualTo(intLit(7));
        }

        @Test
        void foldIfCondition() {
            var stmt = new TypedIfStatement(
                new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT, boolLit(false),
                    Type.BooleanType), new TypedBlock(List.of(), Type.UNIT), Type.UNIT);
            TypedStatement result = TypedASTOptimizer.foldStatement(stmt, program());
            assertThat(result).isInstanceOf(TypedIfStatement.class);
            var ifStmt = (TypedIfStatement) result;
            assertThat(ifStmt.condition()).isEqualTo(boolLit(true));
        }

        @Test
        void foldWhileCondition() {
            var stmt = new TypedWhileStatement(
                new TypedBooleanBinaryOperation(boolLit(true), BooleanBinaryOperationType.AND,
                    boolLit(true), Type.BooleanType), new TypedBlock(List.of(), Type.UNIT),
                Type.UNIT);
            TypedStatement result = TypedASTOptimizer.foldStatement(stmt, program());
            assertThat(result).isInstanceOf(TypedWhileStatement.class);
            var whileStmt = (TypedWhileStatement) result;
            assertThat(whileStmt.condition()).isEqualTo(boolLit(true));
        }

        @Test
        void foldAssignmentValue() {
            var stmt = new TypedAssignment(
                List.of(new TypedIdentifierTarget("x", Type.IntegerType)), List.of(
                new TypedArithmeticBinaryOperation(intLit(5), ArithmeticBinaryOperationType.TIMES,
                    intLit(3), Type.IntegerType)), Type.UNIT);
            TypedStatement result = TypedASTOptimizer.foldStatement(stmt, program());
            assertThat(result).isInstanceOf(TypedAssignment.class);
            var assign = (TypedAssignment) result;
            assertThat(assign.values().getFirst()).isEqualTo(intLit(15));
        }
    }

    @Nested
    class IsConstantTests {

        @Test
        void literalsAreConstant() {
            assertThat(TypedASTOptimizer.isConstant(intLit(42))).isTrue();
            assertThat(TypedASTOptimizer.isConstant(boolLit(true))).isTrue();
            assertThat(TypedASTOptimizer.isConstant(charLit('a'))).isTrue();
            assertThat(TypedASTOptimizer.isConstant(strLit("hello", program()))).isTrue();
        }

        @Test
        void variablesAreNotConstant() {
            assertThat(TypedASTOptimizer.isConstant(varRef("x"))).isFalse();
        }

        @Test
        void opsOfConstantsAreConstant() {
            var expr = new TypedArithmeticBinaryOperation(intLit(3),
                ArithmeticBinaryOperationType.PLUS, intLit(4), Type.IntegerType);
            assertThat(TypedASTOptimizer.isConstant(expr)).isTrue();
        }

        @Test
        void opsWithVariablesAreNotConstant() {
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.PLUS, intLit(4), Type.IntegerType);
            assertThat(TypedASTOptimizer.isConstant(expr)).isFalse();
        }

        @Test
        void nestedConstantOpsAreConstant() {
            var inner = new TypedBooleanBinaryOperation(boolLit(true),
                BooleanBinaryOperationType.AND, boolLit(false), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT, inner,
                Type.BooleanType);
            assertThat(TypedASTOptimizer.isConstant(expr)).isTrue();
        }

        @Test
        void functionCallIsNotConstant() {
            var expr = new TypedFunctionCall("f", List.of(), Type.IntegerType);
            assertThat(TypedASTOptimizer.isConstant(expr)).isFalse();
        }

        @Test
        void arrayLiteralOfConstantsIsConstant() {
            var expr = new TypedArrayLiteral(List.of(intLit(1), intLit(2), intLit(3)),
                new Type.ArrayType(Type.IntegerType), 0, 0, program());
            assertThat(TypedASTOptimizer.isConstant(expr)).isTrue();
        }

        @Test
        void arrayLiteralWithVariableIsNotConstant() {
            var expr = new TypedArrayLiteral(List.of(intLit(1), varRef("x")),
                new Type.ArrayType(Type.IntegerType), 0, 0, program());
            assertThat(TypedASTOptimizer.isConstant(expr)).isFalse();
        }

        @Test
        void unaryMinusOfConstantIsConstant() {
            var expr = new TypedArithmeticUnaryOperation(ArithmeticUnaryOperationType.MINUS,
                intLit(5), Type.IntegerType);
            assertThat(TypedASTOptimizer.isConstant(expr)).isTrue();
        }

        @Test
        void comparisonOfConstantsIsConstant() {
            var expr = new TypedComparisonOperation(intLit(3), ComparisonOperationType.LESS_THAN,
                intLit(4), Type.BooleanType);
            assertThat(TypedASTOptimizer.isConstant(expr)).isTrue();
        }
    }

    @Nested
    class AlgebraicSimplifications {

        @Test
        void xPlusZero() {
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.PLUS, intLit(0), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(varRef("x"));
        }

        @Test
        void zeroPlusX() {
            var expr = new TypedArithmeticBinaryOperation(intLit(0),
                ArithmeticBinaryOperationType.PLUS, varRef("x"), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(varRef("x"));
        }

        @Test
        void xMinusZero() {
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.MINUS, intLit(0), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(varRef("x"));
        }

        @Test
        void xTimesOne() {
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.TIMES, intLit(1), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(varRef("x"));
        }

        @Test
        void oneTimesX() {
            var expr = new TypedArithmeticBinaryOperation(intLit(1),
                ArithmeticBinaryOperationType.TIMES, varRef("x"), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(varRef("x"));
        }

        @Test
        void xTimesZeroPure() {
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.TIMES, intLit(0), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(0));
        }

        @Test
        void zeroTimesXPure() {
            var expr = new TypedArithmeticBinaryOperation(intLit(0),
                ArithmeticBinaryOperationType.TIMES, varRef("x"), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(intLit(0));
        }

        @Test
        void xTimesZeroWithSideEffectsNotFolded() {
            // f() * 0 should NOT fold to 0 because f() may have side effects
            var call = new TypedFunctionCall("f", List.of(), Type.IntegerType);
            var expr = new TypedArithmeticBinaryOperation(call,
                ArithmeticBinaryOperationType.TIMES, intLit(0), Type.IntegerType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedArithmeticBinaryOperation.class);
        }

        @Test
        void xDivideOne() {
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.DIVIDE, intLit(1), Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(varRef("x"));
        }

        @Test
        void xTimesTwo_strengthReduction() {
            // x * 2 → x + x (x86: add is faster than imul)
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.TIMES, intLit(2), Type.IntegerType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedArithmeticBinaryOperation.class);
            var binOp = (TypedArithmeticBinaryOperation) result;
            assertThat(binOp.op()).isEqualTo(ArithmeticBinaryOperationType.PLUS);
            assertThat(binOp.left()).isEqualTo(varRef("x"));
            assertThat(binOp.right()).isEqualTo(varRef("x"));
        }

        @Test
        void twoTimesX_strengthReduction() {
            var expr = new TypedArithmeticBinaryOperation(intLit(2),
                ArithmeticBinaryOperationType.TIMES, varRef("x"), Type.IntegerType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedArithmeticBinaryOperation.class);
            var binOp = (TypedArithmeticBinaryOperation) result;
            assertThat(binOp.op()).isEqualTo(ArithmeticBinaryOperationType.PLUS);
            assertThat(binOp.left()).isEqualTo(varRef("x"));
            assertThat(binOp.right()).isEqualTo(varRef("x"));
        }

        @Test
        void doubleArithmeticNegation() {
            // -(-x) → x
            var inner = new TypedArithmeticUnaryOperation(ArithmeticUnaryOperationType.MINUS,
                varRef("x"), Type.IntegerType);
            var expr = new TypedArithmeticUnaryOperation(ArithmeticUnaryOperationType.MINUS,
                inner, Type.IntegerType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(varRef("x"));
        }
    }

    @Nested
    class BooleanSimplifications {

        @Test
        void falseAndX() {
            // false & x → false (short-circuit: x never evaluated)
            var expr = new TypedBooleanBinaryOperation(boolLit(false),
                BooleanBinaryOperationType.AND, boolVarRef("x"), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(false));
        }

        @Test
        void trueAndX() {
            // true & x → x
            var expr = new TypedBooleanBinaryOperation(boolLit(true),
                BooleanBinaryOperationType.AND, boolVarRef("x"), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolVarRef("x"));
        }

        @Test
        void trueOrX() {
            // true | x → true (short-circuit: x never evaluated)
            var expr = new TypedBooleanBinaryOperation(boolLit(true),
                BooleanBinaryOperationType.OR, boolVarRef("x"), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolLit(true));
        }

        @Test
        void falseOrX() {
            // false | x → x
            var expr = new TypedBooleanBinaryOperation(boolLit(false),
                BooleanBinaryOperationType.OR, boolVarRef("x"), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolVarRef("x"));
        }

        @Test
        void xAndTrue_pureSimplifies() {
            // x & true → x (when x is side-effect-free)
            var expr = new TypedBooleanBinaryOperation(boolVarRef("x"),
                BooleanBinaryOperationType.AND, boolLit(true), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolVarRef("x"));
        }

        @Test
        void xOrFalse_pureSimplifies() {
            // x | false → x (when x is side-effect-free)
            var expr = new TypedBooleanBinaryOperation(boolVarRef("x"),
                BooleanBinaryOperationType.OR, boolLit(false), Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolVarRef("x"));
        }

        @Test
        void doubleNegation() {
            // !!x → x
            var inner = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT,
                boolVarRef("x"), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT,
                inner, Type.BooleanType);
            assertThat(TypedASTOptimizer.foldExpression(expr, program())).isEqualTo(boolVarRef("x"));
        }

        @Test
        void negateComparisonLessThan() {
            // !(a < b) → a >= b
            var cmp = new TypedComparisonOperation(varRef("a"),
                ComparisonOperationType.LESS_THAN, varRef("b"), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT,
                cmp, Type.BooleanType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedComparisonOperation.class);
            var resultCmp = (TypedComparisonOperation) result;
            assertThat(resultCmp.op()).isEqualTo(ComparisonOperationType.GREATER_THAN_OR_EQUAL);
        }

        @Test
        void negateComparisonEqual() {
            // !(a == b) → a != b
            var cmp = new TypedComparisonOperation(varRef("a"),
                ComparisonOperationType.EQUAL, varRef("b"), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT,
                cmp, Type.BooleanType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedComparisonOperation.class);
            var resultCmp = (TypedComparisonOperation) result;
            assertThat(resultCmp.op()).isEqualTo(ComparisonOperationType.NOT_EQUAL);
        }

        @Test
        void negateComparisonGreaterThanOrEqual() {
            // !(a >= b) → a < b
            var cmp = new TypedComparisonOperation(varRef("a"),
                ComparisonOperationType.GREATER_THAN_OR_EQUAL, varRef("b"), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT,
                cmp, Type.BooleanType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedComparisonOperation.class);
            var resultCmp = (TypedComparisonOperation) result;
            assertThat(resultCmp.op()).isEqualTo(ComparisonOperationType.LESS_THAN);
        }

        @Test
        void negateComparisonNotEqual() {
            // !(a != b) → a == b
            var cmp = new TypedComparisonOperation(varRef("a"),
                ComparisonOperationType.NOT_EQUAL, varRef("b"), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT,
                cmp, Type.BooleanType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedComparisonOperation.class);
            var resultCmp = (TypedComparisonOperation) result;
            assertThat(resultCmp.op()).isEqualTo(ComparisonOperationType.EQUAL);
        }

        @Test
        void negateComparisonLessThanOrEqual() {
            // !(a <= b) → a > b
            var cmp = new TypedComparisonOperation(varRef("a"),
                ComparisonOperationType.LESS_THAN_OR_EQUAL, varRef("b"), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT,
                cmp, Type.BooleanType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedComparisonOperation.class);
            var resultCmp = (TypedComparisonOperation) result;
            assertThat(resultCmp.op()).isEqualTo(ComparisonOperationType.GREATER_THAN);
        }

        @Test
        void negateComparisonGreaterThan() {
            // !(a > b) → a <= b
            var cmp = new TypedComparisonOperation(varRef("a"),
                ComparisonOperationType.GREATER_THAN, varRef("b"), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT,
                cmp, Type.BooleanType);
            TypedExpression result = TypedASTOptimizer.foldExpression(expr, program());
            assertThat(result).isInstanceOf(TypedComparisonOperation.class);
            var resultCmp = (TypedComparisonOperation) result;
            assertThat(resultCmp.op()).isEqualTo(ComparisonOperationType.LESS_THAN_OR_EQUAL);
        }
    }

    @Nested
    class IsLiteralValueTests {

        @Test
        void intLiteralIsLiteralValue() {
            assertThat(TypedASTOptimizer.isLiteralValue(intLit(42))).isTrue();
        }

        @Test
        void boolLiteralIsLiteralValue() {
            assertThat(TypedASTOptimizer.isLiteralValue(boolLit(true))).isTrue();
        }

        @Test
        void charLiteralIsLiteralValue() {
            assertThat(TypedASTOptimizer.isLiteralValue(charLit('z'))).isTrue();
        }

        @Test
        void stringLiteralIsLiteralValue() {
            assertThat(TypedASTOptimizer.isLiteralValue(strLit("hello", program()))).isTrue();
        }

        @Test
        void arrayOfIntLiteralsIsStaticData() {
            var arr = new TypedArrayLiteral(List.of(intLit(1), intLit(2), intLit(3)),
                new Type.ArrayType(Type.IntegerType), 0, 0, program());
            assertThat(TypedASTOptimizer.isStaticData(arr)).isTrue();
        }

        @Test
        void arrayOfBoolLiteralsIsStaticData() {
            var arr = new TypedArrayLiteral(List.of(boolLit(true), boolLit(false)),
                new Type.ArrayType(Type.BooleanType), 0, 0, program());
            assertThat(TypedASTOptimizer.isStaticData(arr)).isTrue();
        }

        @Test
        void arrayOfCharLiteralsIsStaticData() {
            var arr = new TypedArrayLiteral(List.of(charLit('a'), charLit('b')),
                new Type.ArrayType(Type.IntegerType), 0, 0, program());
            assertThat(TypedASTOptimizer.isStaticData(arr)).isTrue();
        }

        @Test
        void arrayOfStringLiteralsIsNotStaticData() {
            var p = program();
            var arr = new TypedArrayLiteral(List.of(strLit("x", p), strLit("y", p)),
                new Type.ArrayType(Type.StringType), 0, 0, p);
            assertThat(TypedASTOptimizer.isStaticData(arr)).isFalse();
        }

        @Test
        void nestedArrayLiteralIsNotStaticData() {
            var inner = new TypedArrayLiteral(List.of(intLit(1), intLit(2)),
                new Type.ArrayType(Type.IntegerType), 0, 0, program());
            var outer = new TypedArrayLiteral(List.of(inner),
                new Type.ArrayType(new Type.ArrayType(Type.IntegerType)), 0, 0, program());
            assertThat(TypedASTOptimizer.isStaticData(outer)).isFalse();
        }

        @Test
        void functionCallIsNotLiteralValue() {
            var call = new TypedFunctionCall("f", List.of(), Type.IntegerType);
            assertThat(TypedASTOptimizer.isLiteralValue(call)).isFalse();
        }

        @Test
        void variableIsNotLiteralValue() {
            assertThat(TypedASTOptimizer.isLiteralValue(varRef("x"))).isFalse();
        }

        @Test
        void arithmeticOpIsNotLiteralValue() {
            var expr = new TypedArithmeticBinaryOperation(intLit(1),
                ArithmeticBinaryOperationType.PLUS, intLit(2), Type.IntegerType);
            assertThat(TypedASTOptimizer.isLiteralValue(expr)).isFalse();
        }
    }

    @Nested
    class ArrayLiteralLiteralsRegistrationTests {

        @Test
        void intArrayAddedToLiterals() {
            var p = program();
            var arr = new TypedArrayLiteral(List.of(intLit(1), intLit(2)),
                new Type.ArrayType(Type.IntegerType), 0, 0, p);
            assertThat(p.literals().containsId(arr.id())).isTrue();
        }

        @Test
        void boolArrayAddedToLiterals() {
            var p = program();
            var arr = new TypedArrayLiteral(List.of(boolLit(true), boolLit(false)),
                new Type.ArrayType(Type.BooleanType), 0, 0, p);
            assertThat(p.literals().containsId(arr.id())).isTrue();
        }

        @Test
        void charArrayAddedToLiterals() {
            var p = program();
            var arr = new TypedArrayLiteral(List.of(charLit('a'), charLit('b')),
                new Type.ArrayType(Type.IntegerType), 0, 0, p);
            assertThat(p.literals().containsId(arr.id())).isTrue();
        }

        @Test
        void stringArrayNotAddedToLiterals() {
            var p = program();
            var arr = new TypedArrayLiteral(List.of(strLit("hi", p), strLit("world", p)),
                new Type.ArrayType(Type.StringType), 0, 0, p);
            assertThat(p.literals().containsId(arr.id())).isFalse();
        }

        @Test
        void nestedLiteralArrayNotAddedToLiterals() {
            var p = program();
            var inner = new TypedArrayLiteral(List.of(intLit(1), intLit(2)),
                new Type.ArrayType(Type.IntegerType), 0, 0, p);
            var outer = new TypedArrayLiteral(List.of(inner),
                new Type.ArrayType(new Type.ArrayType(Type.IntegerType)), 0, 0, p);
            assertThat(p.literals().containsId(outer.id())).isFalse();
        }

        @Test
        void arrayWithFunctionCallNotAddedToLiterals() {
            var p = program();
            var call = new TypedFunctionCall("f", List.of(), Type.IntegerType);
            var arr = new TypedArrayLiteral(List.of(intLit(1), call),
                new Type.ArrayType(Type.IntegerType), 0, 0, p);
            assertThat(p.literals().containsId(arr.id())).isFalse();
        }

        @Test
        void arrayWithVariableNotAddedToLiterals() {
            var p = program();
            var arr = new TypedArrayLiteral(List.of(intLit(1), varRef("x")),
                new Type.ArrayType(Type.IntegerType), 0, 0, p);
            assertThat(p.literals().containsId(arr.id())).isFalse();
        }
    }

    @Nested
    class IsSideEffectFreeTests {

        @Test
        void literalsArePure() {
            assertThat(TypedASTOptimizer.isSideEffectFree(intLit(42))).isTrue();
            assertThat(TypedASTOptimizer.isSideEffectFree(boolLit(true))).isTrue();
            assertThat(TypedASTOptimizer.isSideEffectFree(charLit('a'))).isTrue();
            assertThat(TypedASTOptimizer.isSideEffectFree(strLit("hi", program()))).isTrue();
        }

        @Test
        void variablesArePure() {
            assertThat(TypedASTOptimizer.isSideEffectFree(varRef("x"))).isTrue();
        }

        @Test
        void functionCallsAreNotPure() {
            var expr = new TypedFunctionCall("f", List.of(), Type.IntegerType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isFalse();
        }

        @Test
        void arithmeticOfPureIsPure() {
            var expr = new TypedArithmeticBinaryOperation(varRef("x"),
                ArithmeticBinaryOperationType.PLUS, intLit(1), Type.IntegerType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isTrue();
        }

        @Test
        void arithmeticWithCallIsNotPure() {
            var call = new TypedFunctionCall("f", List.of(), Type.IntegerType);
            var expr = new TypedArithmeticBinaryOperation(call,
                ArithmeticBinaryOperationType.PLUS, intLit(1), Type.IntegerType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isFalse();
        }

        @Test
        void lengthOfPureIsPure() {
            var expr = new TypedLengthExpression(varRef("arr"),
                Type.IntegerType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isTrue();
        }

        @Test
        void booleanBinaryPureIsPure() {
            var expr = new TypedBooleanBinaryOperation(
                boolVarRef("a"), BooleanBinaryOperationType.AND, boolVarRef("b"), Type.BooleanType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isTrue();
        }

        @Test
        void booleanBinaryWithCallIsNotPure() {
            var call = new TypedFunctionCall("f", List.of(), Type.BooleanType);
            var expr = new TypedBooleanBinaryOperation(
                call, BooleanBinaryOperationType.OR, boolLit(false), Type.BooleanType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isFalse();
        }

        @Test
        void comparisonPureIsPure() {
            var expr = new TypedComparisonOperation(
                varRef("x"), ComparisonOperationType.LESS_THAN, intLit(10), Type.BooleanType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isTrue();
        }

        @Test
        void comparisonWithCallIsNotPure() {
            var call = new TypedFunctionCall("f", List.of(), Type.IntegerType);
            var expr = new TypedComparisonOperation(
                call, ComparisonOperationType.EQUAL, intLit(0), Type.BooleanType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isFalse();
        }

        @Test
        void arithmeticUnaryPureIsPure() {
            var expr = new TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType.MINUS, varRef("x"), Type.IntegerType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isTrue();
        }

        @Test
        void arithmeticUnaryWithCallIsNotPure() {
            var call = new TypedFunctionCall("f", List.of(), Type.IntegerType);
            var expr = new TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType.MINUS, call, Type.IntegerType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isFalse();
        }

        @Test
        void booleanUnaryPureIsPure() {
            var expr = new TypedBooleanUnaryOperation(
                BooleanUnaryOperationType.NOT, boolVarRef("x"), Type.BooleanType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isTrue();
        }

        @Test
        void booleanUnaryWithCallIsNotPure() {
            var call = new TypedFunctionCall("f", List.of(), Type.BooleanType);
            var expr = new TypedBooleanUnaryOperation(
                BooleanUnaryOperationType.NOT, call, Type.BooleanType);
            assertThat(TypedASTOptimizer.isSideEffectFree(expr)).isFalse();
        }

        @Test
        void arrayLiteralAllPureIsPure() {
            var p = program();
            var arr = new TypedArrayLiteral(List.of(intLit(1), charLit('a'), strLit("x", p)),
                new Type.ArrayType(Type.IntegerType), 0, 0, p);
            assertThat(TypedASTOptimizer.isSideEffectFree(arr)).isTrue();
        }

        @Test
        void arrayLiteralWithCallIsNotPure() {
            var p = program();
            var arr = new TypedArrayLiteral(
                List.of(intLit(1), new TypedFunctionCall("f", List.of(), Type.IntegerType)),
                new Type.ArrayType(Type.IntegerType), 0, 0, p);
            assertThat(TypedASTOptimizer.isSideEffectFree(arr)).isFalse();
        }
    }
}
