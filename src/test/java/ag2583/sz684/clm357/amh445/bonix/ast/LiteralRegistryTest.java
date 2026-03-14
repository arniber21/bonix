package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArithmeticBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedStringLiteral;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LiteralRegistryTest {

    static TypedProgram program() {
        return new TypedProgram(List.of());
    }

    @Nested
    class StringDedup {

        @Test
        void twoIdenticalStringLiteralsShareId() {
            TypedProgram p = program();
            TypedStringLiteral s1 = new TypedStringLiteral("hello", Type.StringType, 0, 0, p);
            TypedStringLiteral s2 = new TypedStringLiteral("hello", Type.StringType, 0, 0, p);
            assertThat(s1.id()).isEqualTo(s2.id());
            assertThat(p.literals().getRefCount(s1.id())).isEqualTo(2);
        }

        @Test
        void differentStringLiteralsGetDifferentIds() {
            TypedProgram p = program();
            TypedStringLiteral s1 = new TypedStringLiteral("hello", Type.StringType, 0, 0, p);
            TypedStringLiteral s2 = new TypedStringLiteral("world", Type.StringType, 0, 0, p);
            assertThat(s1.id()).isNotEqualTo(s2.id());
        }
    }

    @Nested
    class RefCounting {

        @Test
        void releaseDecrements() {
            TypedProgram p = program();
            TypedStringLiteral s1 = new TypedStringLiteral("hello", Type.StringType, 0, 0, p);
            new TypedStringLiteral("hello", Type.StringType, 0, 0, p);
            assertThat(p.literals().getRefCount(s1.id())).isEqualTo(2);

            p.literals().release(s1.id());
            assertThat(p.literals().getRefCount(s1.id())).isEqualTo(1);
            assertThat(p.literals().containsId(s1.id())).isTrue();
        }

        @Test
        void releaseToZeroRemovesEntry() {
            TypedProgram p = program();
            TypedStringLiteral s = new TypedStringLiteral("hello", Type.StringType, 0, 0, p);
            String id = s.id();
            p.literals().release(id);
            assertThat(p.literals().getRefCount(id)).isEqualTo(0);
            assertThat(p.literals().containsId(id)).isFalse();
            assertThat(p.literals().getAllLiterals()).doesNotContainKey(id);
        }

        @Test
        void releaseNonexistentIdIsNoOp() {
            LiteralRegistry reg = new LiteralRegistry();
            reg.release("nonexistent");
            // should not throw
        }
    }

    @Nested
    class ArrayDedup {

        @Test
        void twoIdenticalArrayLiteralsShareId() {
            TypedProgram p = program();
            List<TypedExpression> elems = List.of(
                new TypedIntLiteral(1, Type.IntegerType),
                new TypedIntLiteral(2, Type.IntegerType)
            );
            TypedArrayLiteral a1 = new TypedArrayLiteral(elems,
                new Type.ArrayType(Type.IntegerType), 0, 0, p);
            TypedArrayLiteral a2 = new TypedArrayLiteral(elems,
                new Type.ArrayType(Type.IntegerType), 0, 0, p);
            assertThat(a1.id()).isEqualTo(a2.id());
            assertThat(p.literals().getRefCount(a1.id())).isEqualTo(2);
        }
    }

    @Nested
    class FoldingIntegration {

        @Test
        void afterFoldConstantsNoStringLiteralsRemain() {
            TypedProgram p = program();
            TypedStringLiteral s = new TypedStringLiteral("abc", Type.StringType, 1, 1, p);

            // Fold a program that contains the string literal in a return statement
            var func = new TypedASTNode.TypedFunctionDefinition(
                "test", List.of(),
                List.of(new Type.ArrayType(Type.IntegerType)),
                new TypedASTNode.TypedBlock(List.of(
                    new TypedASTNode.TypedReturnStatement(List.of(s), Type.VOID)
                ), Type.VOID),
                false
            );
            TypedProgram prog = new TypedProgram(List.of(func), p.literals(), 0, 0);
            TypedProgram folded = TypedASTOptimizer.foldConstants(prog);

            // The return value should now be a TypedArrayLiteral, not a TypedStringLiteral
            var foldedFunc = (TypedASTNode.TypedFunctionDefinition) folded.definitions().getFirst();
            var ret = (TypedASTNode.TypedReturnStatement) foldedFunc.body().statements().getFirst();
            assertThat(ret.values().getFirst()).isInstanceOf(TypedArrayLiteral.class);

            // The old string literal ID should be gone from the registry
            assertThat(folded.literals().containsId(s.id())).isFalse();
        }

        @Test
        void afterFoldingConcatenationOldLiteralsGone() {
            TypedProgram p = program();
            TypedStringLiteral s1 = new TypedStringLiteral("ab", Type.StringType, 1, 1, p);
            TypedStringLiteral s2 = new TypedStringLiteral("cd", Type.StringType, 1, 1, p);

            // "ab" + "cd" as an arithmetic binary operation
            var concat = new TypedArithmeticBinaryOperation(
                s1, ArithmeticBinaryOperationType.PLUS, s2, Type.StringType, 1, 1);

            TypedExpression result = TypedASTOptimizer.foldExpression(concat, p);
            assertThat(result).isInstanceOf(TypedArrayLiteral.class);
            var arr = (TypedArrayLiteral) result;
            assertThat(arr.elements()).hasSize(4); // 'a','b','c','d'

            // Old string literal IDs should be gone
            assertThat(p.literals().containsId(s1.id())).isFalse();
            assertThat(p.literals().containsId(s2.id())).isFalse();

            // New array literal should be in registry
            assertThat(p.literals().containsId(arr.id())).isTrue();
        }
    }
}
