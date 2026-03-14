package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBreakStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProcedureCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.bonix.types.TypingContext;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.Test;

class BranchCoverageEdgeCasesTest {

    @Test
    void foldConstantsHandlesTopLevelStatementAndBreakPassthrough() {
        TypedProgram program = topLevelBreakProgram();

        TypedProgram result = TypedASTOptimizer.foldConstants(program);

        assertThat(result.statements()).hasSize(1);
        assertThat(result.statements().getFirst()).isInstanceOf(TypedBreakStatement.class);
    }

    @Test
    void eliminateUnreachableHandlesTopLevelStatement() {
        TypedProgram program = topLevelBreakProgram();

        TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(program);

        assertThat(result.statements()).hasSize(1);
        assertThat(result.statements().getFirst()).isInstanceOf(TypedBreakStatement.class);
    }

    @Test
    void simplifyControlFlowHandlesTopLevelStatement() {
        TypedProgram program = topLevelBreakProgram();

        TypedProgram result = TypedASTOptimizer.simplifyControlFlow(program);

        assertThat(result.statements()).hasSize(1);
        assertThat(result.statements().getFirst()).isInstanceOf(TypedBreakStatement.class);
    }

    @Test
    void alphaRenameHandlesTopLevelStatementAndBreakPassthrough() {
        TypedProgram result = TypedASTRenamer.alphaRename(topLevelBreakProgram());

        assertThat(result.statements()).hasSize(1);
        assertThat(result.statements().getFirst()).isInstanceOf(TypedBreakStatement.class);
    }

    @Test
    void abiRenameHandlesTopLevelStatementAndBreakPassthrough() {
        TypingContext ctx = TypingContext.create();

        TypedProgram result = TypedASTRenamer.abiRename(topLevelBreakProgram(), ctx);

        assertThat(result.statements()).hasSize(1);
        assertThat(result.statements().getFirst()).isInstanceOf(TypedBreakStatement.class);
    }

    @Test
    void foldConstantsHandlesTopLevelProcedureCallStatement() {
        TypedProgram program = new TypedProgram(
            List.of((TypedASTNode) new TypedProcedureCall("noop", List.of(), Type.UNIT, 0, 0)),
            new LiteralRegistry(), 0, 0);

        TypedProgram result = TypedASTOptimizer.foldConstants(program);

        assertThat(result.statements()).hasSize(1);
        assertThat(result.statements().getFirst()).isInstanceOf(TypedProcedureCall.class);
    }

    @Test
    void toElementsThrowsOnNonStringNonArray() {
        assertThatThrownBy(() -> invokePrivateToElements(
            new TypedIntLiteral(7, Type.IntegerType, 0, 0)))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("expected string or array literal");
    }

    private static TypedProgram topLevelBreakProgram() {
        return new TypedProgram(
            List.of((TypedASTNode) new TypedBreakStatement(Type.UNIT, 0, 0)),
            new LiteralRegistry(), 0, 0);
    }

    private static Object invokePrivateToElements(TypedExpression expr) {
        try {
            Method method = TypedASTOptimizer.class.getDeclaredMethod("toElements",
                TypedExpression.class);
            method.setAccessible(true);
            return method.invoke(null, expr);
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
