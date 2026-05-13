package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBlock;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBoolLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBreakStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedAssignment;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIdentifierTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIfElseStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIfStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedParameter;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProcedureCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclarator;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableIdentifier;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedWhileStatement;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SemanticPassesTest {

    static TypedIntLiteral intLit(long v) {
        return new TypedIntLiteral(v, Type.IntegerType);
    }

    static TypedBoolLiteral boolLit(boolean v) {
        return new TypedBoolLiteral(v, Type.BooleanType);
    }

    static TypedVariableIdentifier varRef(String name) {
        return new TypedVariableIdentifier(name, Type.IntegerType);
    }

    static TypedVariableIdentifier boolVarRef(String name) {
        return new TypedVariableIdentifier(name, Type.BooleanType);
    }

    static TypedReturnStatement ret(TypedExpression... values) {
        return new TypedReturnStatement(List.of(values), Type.VOID);
    }

    static TypedBlock block(TypedStatement... stmts) {
        Type resultType = stmts.length == 0 ? Type.UNIT
            : stmts[stmts.length - 1].resultType();
        return new TypedBlock(List.of(stmts), resultType);
    }

    static TypedProcedureCall proc(String name) {
        return new TypedProcedureCall(name, List.of(), Type.UNIT);
    }

    static TypedVariableDeclaration declInit(String name, TypedExpression init) {
        return new TypedVariableDeclaration(
            List.of(new TypedVariableDeclarator(name, Type.IntegerType, 0, 0)),
            Maybe.some(init), Type.UNIT);
    }

    static TypedAssignment assign(String name, TypedExpression value) {
        return new TypedAssignment(
            List.of(new TypedIdentifierTarget(name, Type.IntegerType)),
            List.of(value), Type.UNIT);
    }

    static TypedProgram wrapInProgram(TypedBlock body) {
        return new TypedProgram(List.of(
            new TypedFunctionDefinition("test", List.of(), List.of(), body, true)));
    }

    static TypedBlock getBody(TypedProgram prog) {
        return ((TypedFunctionDefinition) prog.definitions().getFirst()).body();
    }

    @Nested
    class EliminateUnreachableCode {

        @Test
        void removesStatementsAfterReturn() {
            // { return 1; x = 2; } → { return 1; }
            var body = block(
                ret(intLit(1)),
                new TypedProcedureCall("unreachable", List.of(), Type.UNIT));
            TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(wrapInProgram(body));
            TypedBlock resultBody = getBody(result);
            assertThat(resultBody.statements()).hasSize(1);
            assertThat(resultBody.statements().getFirst()).isInstanceOf(TypedReturnStatement.class);
            assertThat(resultBody.resultType()).isEqualTo(Type.VOID);
        }

        @Test
        void removesStatementsAfterBreak() {
            // { break; x = 2; } → { break; }
            var body = block(
                new TypedBreakStatement(Type.VOID),
                proc("unreachable"));
            TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(wrapInProgram(body));
            TypedBlock resultBody = getBody(result);
            assertThat(resultBody.statements()).hasSize(1);
            assertThat(resultBody.statements().getFirst()).isInstanceOf(TypedBreakStatement.class);
        }

        @Test
        void preservesReachableStatements() {
            // { x = 1; y = 2; return 3; } → unchanged
            var body = block(proc("a"), proc("b"), ret(intLit(3)));
            TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(wrapInProgram(body));
            TypedBlock resultBody = getBody(result);
            assertThat(resultBody.statements()).hasSize(3);
        }

        @Test
        void removesMultipleUnreachableStatements() {
            // { return 1; a(); b(); c(); } → { return 1; }
            var body = block(ret(intLit(1)), proc("a"), proc("b"), proc("c"));
            TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(wrapInProgram(body));
            TypedBlock resultBody = getBody(result);
            assertThat(resultBody.statements()).hasSize(1);
        }

        @Test
        void handlesNestedBlocks() {
            // { { return 1; a(); }; b(); } → { { return 1; } }
            var inner = block(ret(intLit(1)), proc("a"));
            var outer = new TypedBlock(List.of(inner, proc("b")), Type.VOID);
            TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(wrapInProgram(outer));
            TypedBlock resultBody = getBody(result);
            assertThat(resultBody.statements()).hasSize(1);
            TypedBlock innerResult = (TypedBlock) resultBody.statements().getFirst();
            assertThat(innerResult.statements()).hasSize(1);
        }

        @Test
        void emptyBlockUnchanged() {
            var body = block();
            TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(wrapInProgram(body));
            TypedBlock resultBody = getBody(result);
            assertThat(resultBody.statements()).isEmpty();
        }

        @Test
        void recursesIntoIfBody() {
            // if (x) { return 1; a(); } → if (x) { return 1; }
            var ifBody = block(ret(intLit(1)), proc("a"));
            var ifStmt = new TypedIfStatement(boolVarRef("x"), ifBody, Type.UNIT);
            var body = block(ifStmt);
            TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(wrapInProgram(body));
            TypedBlock resultBody = getBody(result);
            TypedIfStatement resultIf = (TypedIfStatement) resultBody.statements().getFirst();
            TypedBlock resultIfBody = (TypedBlock) resultIf.body();
            assertThat(resultIfBody.statements()).hasSize(1);
        }

        @Test
        void recursesIntoWhileBody() {
            var whileBody = block(ret(intLit(1)), proc("a"));
            var whileStmt = new TypedWhileStatement(boolVarRef("x"), whileBody, Type.UNIT);
            var body = block(whileStmt);
            TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(wrapInProgram(body));
            TypedBlock resultBody = getBody(result);
            TypedWhileStatement resultWhile =
                (TypedWhileStatement) resultBody.statements().getFirst();
            TypedBlock resultWhileBody = (TypedBlock) resultWhile.body();
            assertThat(resultWhileBody.statements()).hasSize(1);
        }

        @Test
        void removesAfterIfElseThatAlwaysReturns() {
            // { if (x) { return 1; } else { return 2; }; a(); }
            // → { if (x) { return 1; } else { return 2; } }
            var ifElse = new TypedIfElseStatement(
                boolVarRef("x"),
                block(ret(intLit(1))),
                block(ret(intLit(2))),
                Type.VOID);
            var body = new TypedBlock(List.of(ifElse, proc("a")), Type.VOID);
            TypedProgram result = TypedASTOptimizer.eliminateUnreachableCode(wrapInProgram(body));
            TypedBlock resultBody = getBody(result);
            assertThat(resultBody.statements()).hasSize(1);
            assertThat(resultBody.statements().getFirst()).isInstanceOf(TypedIfElseStatement.class);
        }
    }

    @Nested
    class SimplifyControlFlow {

        @Test
        void ifTrueBecomesBody() {
            // if (true) { a(); } → { a(); }
            var body = block(proc("a"));
            var ifStmt = new TypedIfStatement(boolLit(true), body, Type.UNIT);
            var prog = wrapInProgram(block(ifStmt));
            TypedProgram result = TypedASTOptimizer.simplifyControlFlow(prog);
            TypedBlock resultBody = getBody(result);
            TypedStatement inner = resultBody.statements().getFirst();
            assertThat(inner).isInstanceOf(TypedBlock.class);
            assertThat(((TypedBlock) inner).statements().getFirst())
                .isInstanceOf(TypedProcedureCall.class);
        }

        @Test
        void ifFalseBecomesEmptyBlock() {
            // if (false) { a(); } → {}
            var body = block(proc("a"));
            var ifStmt = new TypedIfStatement(boolLit(false), body, Type.UNIT);
            var prog = wrapInProgram(block(ifStmt));
            TypedProgram result = TypedASTOptimizer.simplifyControlFlow(prog);
            TypedBlock resultBody = getBody(result);
            TypedStatement inner = resultBody.statements().getFirst();
            assertThat(inner).isInstanceOf(TypedBlock.class);
            assertThat(((TypedBlock) inner).statements()).isEmpty();
        }

        @Test
        void ifElseTrueBecomesIfBody() {
            // if (true) { a(); } else { b(); } → { a(); }
            var ifElse = new TypedIfElseStatement(
                boolLit(true), block(proc("a")), block(proc("b")), Type.UNIT);
            var prog = wrapInProgram(block(ifElse));
            TypedProgram result = TypedASTOptimizer.simplifyControlFlow(prog);
            TypedBlock resultBody = getBody(result);
            TypedStatement inner = resultBody.statements().getFirst();
            assertThat(inner).isInstanceOf(TypedBlock.class);
            TypedBlock innerBlock = (TypedBlock) inner;
            assertThat(innerBlock.statements()).hasSize(1);
            TypedProcedureCall call = (TypedProcedureCall) innerBlock.statements().getFirst();
            assertThat(call.name()).isEqualTo("a");
        }

        @Test
        void ifElseFalseBecomesElseBody() {
            // if (false) { a(); } else { b(); } → { b(); }
            var ifElse = new TypedIfElseStatement(
                boolLit(false), block(proc("a")), block(proc("b")), Type.UNIT);
            var prog = wrapInProgram(block(ifElse));
            TypedProgram result = TypedASTOptimizer.simplifyControlFlow(prog);
            TypedBlock resultBody = getBody(result);
            TypedStatement inner = resultBody.statements().getFirst();
            assertThat(inner).isInstanceOf(TypedBlock.class);
            TypedBlock innerBlock = (TypedBlock) inner;
            assertThat(innerBlock.statements()).hasSize(1);
            TypedProcedureCall call = (TypedProcedureCall) innerBlock.statements().getFirst();
            assertThat(call.name()).isEqualTo("b");
        }

        @Test
        void whileFalseBecomesEmptyBlock() {
            // while (false) { a(); } → {}
            var whileStmt = new TypedWhileStatement(boolLit(false), block(proc("a")), Type.UNIT);
            var prog = wrapInProgram(block(whileStmt));
            TypedProgram result = TypedASTOptimizer.simplifyControlFlow(prog);
            TypedBlock resultBody = getBody(result);
            TypedStatement inner = resultBody.statements().getFirst();
            assertThat(inner).isInstanceOf(TypedBlock.class);
            assertThat(((TypedBlock) inner).statements()).isEmpty();
        }

        @Test
        void whileTruePreserved() {
            // while (true) { a(); } → while (true) { a(); }  (infinite loop is valid)
            var whileStmt = new TypedWhileStatement(boolLit(true), block(proc("a")), Type.UNIT);
            var prog = wrapInProgram(block(whileStmt));
            TypedProgram result = TypedASTOptimizer.simplifyControlFlow(prog);
            TypedBlock resultBody = getBody(result);
            assertThat(resultBody.statements().getFirst()).isInstanceOf(TypedWhileStatement.class);
        }

        @Test
        void nonConstantConditionPreserved() {
            // if (x) { a(); } → if (x) { a(); }
            var ifStmt = new TypedIfStatement(boolVarRef("x"), block(proc("a")), Type.UNIT);
            var prog = wrapInProgram(block(ifStmt));
            TypedProgram result = TypedASTOptimizer.simplifyControlFlow(prog);
            TypedBlock resultBody = getBody(result);
            assertThat(resultBody.statements().getFirst()).isInstanceOf(TypedIfStatement.class);
        }

        @Test
        void recursesIntoNestedBlocks() {
            // { { if (true) { a(); } } } → { { { a(); } } }
            var ifStmt = new TypedIfStatement(boolLit(true), block(proc("a")), Type.UNIT);
            var inner = block(ifStmt);
            var outer = block(inner);
            var prog = wrapInProgram(outer);
            TypedProgram result = TypedASTOptimizer.simplifyControlFlow(prog);
            TypedBlock resultBody = getBody(result);
            TypedBlock innerResult = (TypedBlock) resultBody.statements().getFirst();
            assertThat(innerResult.statements().getFirst()).isInstanceOf(TypedBlock.class);
        }

        @Test
        void ifElseWithReturnPreservesVoidType() {
            // if (true) { return 1; } else { return 2; } → { return 1; }
            var ifElse = new TypedIfElseStatement(
                boolLit(true),
                block(ret(intLit(1))),
                block(ret(intLit(2))),
                Type.VOID);
            var prog = wrapInProgram(block(ifElse));
            TypedProgram result = TypedASTOptimizer.simplifyControlFlow(prog);
            TypedBlock resultBody = getBody(result);
            TypedStatement inner = resultBody.statements().getFirst();
            assertThat(inner).isInstanceOf(TypedBlock.class);
            TypedBlock innerBlock = (TypedBlock) inner;
            assertThat(innerBlock.statements().getFirst()).isInstanceOf(TypedReturnStatement.class);
        }
    }

    @Nested
    class PassComposition {

        @Test
        void foldThenSimplifyThenEliminate() {
            // Demonstrates the pipeline: foldConstants → simplifyControlFlow → eliminateUnreachableCode
            // Original: { if (1 == 1) { return 42; } else { return 0; }; a(); }
            // After fold: { if (true) { return 42; } else { return 0; }; a(); }
            // After simplify: { { return 42; }; a(); }
            // After eliminate: { { return 42; } }
            var cond = new TypedASTNode.TypedComparisonOperation(
                intLit(1), ASTNode.ComparisonOperationType.EQUAL, intLit(1), Type.BooleanType);
            var ifElse = new TypedIfElseStatement(
                cond,
                block(ret(intLit(42))),
                block(ret(intLit(0))),
                Type.VOID);
            var body = new TypedBlock(List.of(ifElse, proc("a")), Type.VOID);
            var prog = wrapInProgram(body);

            TypedProgram program = TypedASTOptimizer.runAllOptimizationPasses(prog);
            TypedBlock resultBody = getBody(program);
            assertThat(resultBody.statements()).hasSize(1);
            TypedBlock innerBlock = (TypedBlock) resultBody.statements().getFirst();
            assertThat(innerBlock.statements()).hasSize(1);
            assertThat(innerBlock.statements().getFirst()).isInstanceOf(TypedReturnStatement.class);
            TypedReturnStatement ret = (TypedReturnStatement) innerBlock.statements().getFirst();
            assertThat(ret.values().getFirst()).isEqualTo(intLit(42));
        }

        @Test
        void propagatesConstantsAcrossStraightLineStatements() {
            var plus = new TypedASTNode.TypedArithmeticBinaryOperation(
                varRef("x"), ASTNode.ArithmeticBinaryOperationType.PLUS,
                intLit(4), Type.IntegerType);
            var body = block(
                declInit("x", intLit(3)),
                assign("y", plus),
                ret(varRef("y")));

            TypedProgram program = TypedASTOptimizer.runAllOptimizationPasses(
                wrapInProgram(body));
            TypedBlock resultBody = getBody(program);

            assertThat(resultBody.statements()).hasSize(3);
            TypedAssignment yAssign = (TypedAssignment) resultBody.statements()
                .get(1);
            assertThat(yAssign.values().getFirst()).isEqualTo(intLit(7));
            TypedReturnStatement ret = (TypedReturnStatement) resultBody
                .statements().get(2);
            assertThat(ret.values().getFirst()).isEqualTo(intLit(7));
        }

        @Test
        void reassignmentToUnknownValueStopsPropagation() {
            var body = block(
                declInit("x", intLit(3)),
                assign("x", new TypedFunctionCall("f", List.of(),
                    Type.IntegerType)),
                assign("y", new TypedASTNode.TypedArithmeticBinaryOperation(
                    varRef("x"), ASTNode.ArithmeticBinaryOperationType.PLUS,
                    intLit(4), Type.IntegerType)));

            TypedProgram program = TypedASTOptimizer.runAllOptimizationPasses(
                wrapInProgram(body));
            TypedBlock resultBody = getBody(program);

            TypedAssignment yAssign = (TypedAssignment) resultBody.statements()
                .get(2);
            assertThat(yAssign.values().getFirst()).isInstanceOf(
                TypedASTNode.TypedArithmeticBinaryOperation.class);
        }

        @Test
        void collapsesStaticCountedLoopToFinalConstantAssignment() {
            var cond = new TypedASTNode.TypedComparisonOperation(
                varRef("i"), ASTNode.ComparisonOperationType.LESS_THAN,
                intLit(5), Type.BooleanType);
            var step = assign("i", new TypedASTNode.TypedArithmeticBinaryOperation(
                varRef("i"), ASTNode.ArithmeticBinaryOperationType.PLUS,
                intLit(1), Type.IntegerType));
            var body = block(
                declInit("i", intLit(0)),
                new TypedWhileStatement(cond, block(step), Type.UNIT),
                ret(varRef("i")));

            TypedProgram program = TypedASTOptimizer.runAllOptimizationPasses(
                wrapInProgram(body));
            TypedBlock resultBody = getBody(program);

            assertThat(resultBody.statements()).hasSize(3);
            TypedAssignment summarized = (TypedAssignment) resultBody
                .statements().get(1);
            assertThat(summarized.values().getFirst()).isEqualTo(intLit(5));
            TypedReturnStatement ret = (TypedReturnStatement) resultBody
                .statements().get(2);
            assertThat(ret.values().getFirst()).isEqualTo(intLit(5));
        }

        @Test
        void rewritesCanonicalCollatzLoopToOne() {
            var evenCond = new TypedASTNode.TypedComparisonOperation(
                new TypedASTNode.TypedArithmeticBinaryOperation(
                    new TypedASTNode.TypedArithmeticBinaryOperation(
                        varRef("n"), ASTNode.ArithmeticBinaryOperationType.DIVIDE,
                        intLit(2), Type.IntegerType),
                    ASTNode.ArithmeticBinaryOperationType.TIMES,
                    intLit(2), Type.IntegerType),
                ASTNode.ComparisonOperationType.EQUAL,
                varRef("n"), Type.BooleanType);
            var thenBody = block(assign("n",
                new TypedASTNode.TypedArithmeticBinaryOperation(
                    varRef("n"), ASTNode.ArithmeticBinaryOperationType.DIVIDE,
                    intLit(2), Type.IntegerType)));
            var elseBody = block(assign("n",
                new TypedASTNode.TypedArithmeticBinaryOperation(
                    new TypedASTNode.TypedArithmeticBinaryOperation(
                        intLit(3), ASTNode.ArithmeticBinaryOperationType.TIMES,
                        varRef("n"), Type.IntegerType),
                    ASTNode.ArithmeticBinaryOperationType.PLUS,
                    intLit(1), Type.IntegerType)));
            var collatzBody = new TypedIfElseStatement(evenCond, thenBody,
                elseBody, Type.UNIT);
            var loopCond = new TypedASTNode.TypedComparisonOperation(
                varRef("n"), ASTNode.ComparisonOperationType.GREATER_THAN,
                intLit(1), Type.BooleanType);
            var body = block(
                new TypedWhileStatement(loopCond, block(collatzBody),
                    Type.UNIT),
                ret(varRef("n")));

            TypedProgram program = TypedASTOptimizer.runAllOptimizationPasses(
                wrapInProgram(body));
            TypedBlock resultBody = getBody(program);

            assertThat(resultBody.statements()).hasSize(2);
            TypedAssignment collapsed = (TypedAssignment) resultBody
                .statements().getFirst();
            assertThat(collapsed.targets().getFirst()).isEqualTo(
                new TypedIdentifierTarget("n", Type.IntegerType));
            assertThat(collapsed.values().getFirst()).isEqualTo(intLit(1));
            TypedReturnStatement ret = (TypedReturnStatement) resultBody
                .statements().get(1);
            assertThat(ret.values().getFirst()).isEqualTo(intLit(1));
        }

        @Test
        void doesNotRewriteCollatzLoopWithExtraEffects() {
            var evenCond = new TypedASTNode.TypedComparisonOperation(
                new TypedASTNode.TypedArithmeticBinaryOperation(
                    new TypedASTNode.TypedArithmeticBinaryOperation(
                        varRef("n"), ASTNode.ArithmeticBinaryOperationType.DIVIDE,
                        intLit(2), Type.IntegerType),
                    ASTNode.ArithmeticBinaryOperationType.TIMES,
                    intLit(2), Type.IntegerType),
                ASTNode.ComparisonOperationType.EQUAL,
                varRef("n"), Type.BooleanType);
            var thenBody = block(assign("n",
                new TypedASTNode.TypedArithmeticBinaryOperation(
                    varRef("n"), ASTNode.ArithmeticBinaryOperationType.DIVIDE,
                    intLit(2), Type.IntegerType)));
            var elseBody = block(
                proc("tick"),
                assign("n",
                    new TypedASTNode.TypedArithmeticBinaryOperation(
                        new TypedASTNode.TypedArithmeticBinaryOperation(
                            intLit(3),
                            ASTNode.ArithmeticBinaryOperationType.TIMES,
                            varRef("n"), Type.IntegerType),
                        ASTNode.ArithmeticBinaryOperationType.PLUS,
                        intLit(1), Type.IntegerType)));
            var loop = new TypedWhileStatement(
                new TypedASTNode.TypedComparisonOperation(
                    varRef("n"),
                    ASTNode.ComparisonOperationType.GREATER_THAN,
                    intLit(1), Type.BooleanType),
                block(new TypedIfElseStatement(evenCond, thenBody, elseBody,
                    Type.UNIT)),
                Type.UNIT);
            var body = block(loop, ret(varRef("n")));

            TypedProgram program = TypedASTOptimizer.runAllOptimizationPasses(
                wrapInProgram(body));
            TypedBlock resultBody = getBody(program);

            assertThat(resultBody.statements().getFirst()).isInstanceOf(
                TypedWhileStatement.class);
        }
    }
}
