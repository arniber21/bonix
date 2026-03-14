package ag2583.sz684.clm357.amh445.bonix.ir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArithmeticBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedAssignmentTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBlock;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBoolLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBreakStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedDeclarationTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedParameter;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedUnderscoreTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclarator;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableIdentifier;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.Test;

class IRGeneratorBranchCoverageTest {

    private static TypedIntLiteral intLit(long v) {
        return new TypedIntLiteral(v, Type.IntegerType, 0, 0);
    }

    private static TypedBoolLiteral boolLit(boolean v) {
        return new TypedBoolLiteral(v, Type.BooleanType, 0, 0);
    }

    private static TypedVariableIdentifier varRef(String name) {
        return new TypedVariableIdentifier(name, Type.IntegerType, 0, 0);
    }

    private static TypedBlock block(TypedASTNode.TypedStatement... stmts) {
        Type resultType = stmts.length == 0 ? Type.UNIT : stmts[stmts.length - 1].resultType();
        return new TypedBlock(List.of(stmts), resultType, 0, 0);
    }

    private static TypedFunctionDefinition proc(String name, TypedBlock body) {
        return new TypedFunctionDefinition(name, List.of(), List.of(), body, true, 0, 0);
    }

    private static TypedProgram program(TypedASTNode.TypedDefinition... defs) {
        return new TypedProgram(List.of(defs));
    }

    @Test
    void translatesHighMultToHmul() {
        var expr = new TypedArithmeticBinaryOperation(
            varRef("x"), ArithmeticBinaryOperationType.HIGH_MULT, intLit(7), Type.IntegerType, 0, 0);
        var fn = new TypedFunctionDefinition("_If_i",
            List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType),
            block(new TypedReturnStatement(List.of(expr), Type.VOID, 0, 0)),
            false, 0, 0);

        IRCompUnit ir = new IRGenerator().generate(program(fn));
        assertThat(ir.getFunction("_If_i").toSExp()).contains("HMUL");
    }

    @Test
    void multiDeclarationWithNonCallInitializerUsesFallbackMove() {
        var decl = new TypedVariableDeclaration(
            List.of(
                new TypedVariableDeclarator("x", Type.IntegerType, 0, 0),
                new TypedVariableDeclarator("y", Type.IntegerType, 0, 0)),
            Maybe.some(intLit(5)), Type.UNIT, 0, 0);
        var fn = new TypedFunctionDefinition("_If_i", List.of(), List.of(Type.IntegerType),
            block(decl, new TypedReturnStatement(List.of(varRef("x")), Type.VOID, 0, 0)),
            false, 0, 0);

        IRCompUnit ir = new IRGenerator().generate(program(fn));
        String sexp = ir.getFunction("_If_i").toSExp();
        assertThat(sexp).contains("TEMP x");
        assertThat(sexp).contains("CONST 5");
    }

    @Test
    void breakOutsideLoopThrows() {
        var fn = proc("_If_p", block(new TypedBreakStatement(Type.VOID, 0, 0)));

        assertThatThrownBy(() -> new IRGenerator().generate(program(fn)))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Break outside of loop");
    }

    @Test
    void literalToDataRejectsUnexpectedExpressionType() {
        IRGenerator generator = new IRGenerator();

        assertThatThrownBy(() -> invokePrivate(generator, "literalToData",
            new Class<?>[]{TypedExpression.class},
            new Object[]{varRef("x")}))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Unexpected literal type");
    }

    @Test
    void constValueRejectsNonConstantExpression() {
        IRGenerator generator = new IRGenerator();

        assertThatThrownBy(() -> invokePrivate(generator, "constValue",
            new Class<?>[]{TypedExpression.class},
            new Object[]{varRef("x")}))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Non-constant in literal data");
    }

    @Test
    void translateTargetRejectsUnderscoreTarget() {
        IRGenerator generator = new IRGenerator();
        var underscore = new TypedUnderscoreTarget(Type.IntegerType, 0, 0);

        assertThatThrownBy(() -> invokePrivate(generator, "translateTarget",
            new Class<?>[]{TypedAssignmentTarget.class},
            new Object[]{underscore}))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Cannot translate underscore target");
    }

    @Test
    void literalToDataSupportsBoolScalar() {
        IRGenerator generator = new IRGenerator();
        Object raw = invokePrivate(generator, "literalToData",
            new Class<?>[]{TypedExpression.class},
            new Object[]{boolLit(true)});

        assertThat((long[]) raw).containsExactly(1L);
    }

    @Test
    void literalToDataSupportsBoolAndCharArrayElements() {
        IRGenerator generator = new IRGenerator();
        var emptyProgram = new TypedProgram(List.of());

        var boolArray = new TypedASTNode.TypedArrayLiteral(
            List.of(boolLit(true), boolLit(false)),
            new Type.ArrayType(Type.BooleanType),
            0, 0, emptyProgram);
        Object boolRaw = invokePrivate(generator, "literalToData",
            new Class<?>[]{TypedExpression.class},
            new Object[]{boolArray});
        assertThat((long[]) boolRaw).containsExactly(2L, 1L, 0L);

        var charArray = new TypedASTNode.TypedArrayLiteral(
            List.of(new TypedASTNode.TypedCharLiteral('A', Type.IntegerType, 0, 0)),
            new Type.ArrayType(Type.IntegerType),
            0, 0, emptyProgram);
        Object charRaw = invokePrivate(generator, "literalToData",
            new Class<?>[]{TypedExpression.class},
            new Object[]{charArray});
        assertThat((long[]) charRaw).containsExactly(1L, 65L);
    }

    private static Object invokePrivate(Object target, String methodName,
        Class<?>[] paramTypes, Object[] args) {
        try {
            Method method = target.getClass().getDeclaredMethod(methodName, paramTypes);
            method.setAccessible(true);
            return method.invoke(target, args);
        } catch (InvocationTargetException ite) {
            if (ite.getCause() instanceof RuntimeException re) {
                throw re;
            }
            if (ite.getCause() instanceof Error err) {
                throw err;
            }
            throw new RuntimeException(ite.getCause());
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
