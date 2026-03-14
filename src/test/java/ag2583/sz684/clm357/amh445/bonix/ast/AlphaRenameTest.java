package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedAssignment;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBlock;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedDeclarationTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedGlobalVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIdentifierTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedParameter;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclarator;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableIdentifier;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AlphaRenameTest {

    static TypedIntLiteral intLit(long v) {
        return new TypedIntLiteral(v, Type.IntegerType);
    }

    static TypedVariableIdentifier varRef(String name) {
        return new TypedVariableIdentifier(name, Type.IntegerType);
    }

    static TypedBlock block(TypedASTNode.TypedStatement... stmts) {
        Type resultType = stmts.length == 0 ? Type.UNIT
            : stmts[stmts.length - 1].resultType();
        return new TypedBlock(List.of(stmts), resultType);
    }

    @Test
    void renamesSimpleParameter() {
        // fun f(x: int): int { return x; }
        var body = block(
            new TypedReturnStatement(List.of(varRef("x")), Type.VOID));
        var func = new TypedFunctionDefinition(
            "f", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(func));

        TypedProgram result = TypedASTRenamer.alphaRename(prog);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();

        // Parameter should be renamed to x$N for some N
        String paramName = rf.parameters().getFirst().name();
        assertThat(paramName).startsWith("x$");

        // Return expression should reference the same renamed name
        TypedReturnStatement ret = (TypedReturnStatement) rf.body().statements().getFirst();
        TypedVariableIdentifier retVar = (TypedVariableIdentifier) ret.values().getFirst();
        assertThat(retVar.name()).isEqualTo(paramName);
    }

    @Test
    void shadowedVariablesGetUniqueNames() {
        // fun f(): int {
        //   x: int = 1;        ← x (outer)
        //   {
        //     x: int = 2;      ← x (inner, shadows outer)
        //     return x;         ← should refer to inner x
        //   }
        // }
        var outerDecl = new TypedVariableDeclaration(
            List.of(new TypedVariableDeclarator("x", Type.IntegerType, 0, 0)),
            Maybe.some(intLit(1)), Type.UNIT);
        var innerDecl = new TypedVariableDeclaration(
            List.of(new TypedVariableDeclarator("x", Type.IntegerType, 0, 0)),
            Maybe.some(intLit(2)), Type.UNIT);
        var innerReturn = new TypedReturnStatement(List.of(varRef("x")), Type.VOID);
        var innerBlock = block(innerDecl, innerReturn);
        var body = block(outerDecl, innerBlock);

        var func = new TypedFunctionDefinition(
            "f", List.of(), List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(func));

        TypedProgram result = TypedASTRenamer.alphaRename(prog);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();

        // Extract the two declaration names
        TypedVariableDeclaration outerRenamedDecl =
            (TypedVariableDeclaration) rf.body().statements().getFirst();
        String outerName = outerRenamedDecl.declarators().getFirst().name();

        TypedBlock innerRenamedBlock = (TypedBlock) rf.body().statements().get(1);
        TypedVariableDeclaration innerRenamedDecl =
            (TypedVariableDeclaration) innerRenamedBlock.statements().getFirst();
        String innerName = innerRenamedDecl.declarators().getFirst().name();

        // Both should be renamed, and should be DIFFERENT
        assertThat(outerName).startsWith("x$");
        assertThat(innerName).startsWith("x$");
        assertThat(outerName).isNotEqualTo(innerName);

        // The return statement should refer to the INNER x
        TypedReturnStatement ret =
            (TypedReturnStatement) innerRenamedBlock.statements().get(1);
        TypedVariableIdentifier retVar = (TypedVariableIdentifier) ret.values().getFirst();
        assertThat(retVar.name()).isEqualTo(innerName);
    }

    @Test
    void functionNamesNotRenamed() {
        // fun f(x: int): int { return f(x); }
        var callExpr = new TypedASTNode.TypedFunctionCall(
            "f", List.of(varRef("x")), Type.IntegerType);
        var body = block(new TypedReturnStatement(List.of(callExpr), Type.VOID));
        var func = new TypedFunctionDefinition(
            "f", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(func));

        TypedProgram result = TypedASTRenamer.alphaRename(prog);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();

        // Function name preserved
        assertThat(rf.name()).isEqualTo("f");

        // Function call name preserved
        TypedReturnStatement ret = (TypedReturnStatement) rf.body().statements().getFirst();
        TypedASTNode.TypedFunctionCall call =
            (TypedASTNode.TypedFunctionCall) ret.values().getFirst();
        assertThat(call.name()).isEqualTo("f");

        // But the argument should be renamed
        TypedVariableIdentifier arg = (TypedVariableIdentifier) call.arguments().getFirst();
        assertThat(arg.name()).startsWith("x$");
    }

    @Test
    void globalVariableRenamed() {
        // global g: int
        // fun f(): int { return g; }
        var globalDecl = new TypedGlobalVariableDeclaration(
            "g", Type.IntegerType, Maybe.none());
        var body = block(new TypedReturnStatement(
            List.of(new TypedVariableIdentifier("g", Type.IntegerType)), Type.VOID));
        var func = new TypedFunctionDefinition(
            "f", List.of(), List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(globalDecl, func));

        TypedProgram result = TypedASTRenamer.alphaRename(prog);

        TypedGlobalVariableDeclaration renamedGlobal =
            (TypedGlobalVariableDeclaration) result.definitions().getFirst();
        String globalName = renamedGlobal.name();
        assertThat(globalName).startsWith("g$");

        // Function body should reference the same renamed global
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().get(1);
        TypedReturnStatement ret = (TypedReturnStatement) rf.body().statements().getFirst();
        TypedVariableIdentifier retVar = (TypedVariableIdentifier) ret.values().getFirst();
        assertThat(retVar.name()).isEqualTo(globalName);
    }

    @Test
    void declarationTargetRenamed() {
        // fun f() { x: int = 5; }
        var target = new TypedDeclarationTarget("x", Type.IntegerType, 0, 0);
        var assign = new TypedAssignment(
            List.of(target), List.of(intLit(5)), Type.UNIT);
        var body = block(assign);
        var func = new TypedFunctionDefinition("f", List.of(), List.of(), body, true);
        var prog = new TypedProgram(List.of(func));

        TypedProgram result = TypedASTRenamer.alphaRename(prog);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();
        TypedAssignment renamedAssign = (TypedAssignment) rf.body().statements().getFirst();
        TypedDeclarationTarget renamedTarget =
            (TypedDeclarationTarget) renamedAssign.targets().getFirst();
        assertThat(renamedTarget.name()).startsWith("x$");
    }

    @Test
    void identifierTargetRenamed() {
        // fun f(x: int) { x = 5; }
        var target = new TypedIdentifierTarget("x", Type.IntegerType, 0, 0);
        var assign = new TypedAssignment(
            List.of(target), List.of(intLit(5)), Type.UNIT);
        var body = block(assign);
        var func = new TypedFunctionDefinition(
            "f", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(), body, true);
        var prog = new TypedProgram(List.of(func));

        TypedProgram result = TypedASTRenamer.alphaRename(prog);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();
        String paramName = rf.parameters().getFirst().name();
        TypedAssignment renamedAssign = (TypedAssignment) rf.body().statements().getFirst();
        TypedIdentifierTarget renamedTarget =
            (TypedIdentifierTarget) renamedAssign.targets().getFirst();
        assertThat(renamedTarget.name()).isEqualTo(paramName);
    }

    @Test
    void allNamesGloballyUnique() {
        // Two functions each with parameter named x
        var body1 = block(new TypedReturnStatement(List.of(varRef("x")), Type.VOID));
        var func1 = new TypedFunctionDefinition(
            "f", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType), body1, false);
        var body2 = block(new TypedReturnStatement(List.of(varRef("x")), Type.VOID));
        var func2 = new TypedFunctionDefinition(
            "g", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType), body2, false);
        var prog = new TypedProgram(List.of(func1, func2));

        TypedProgram result = TypedASTRenamer.alphaRename(prog);

        TypedFunctionDefinition rf1 = (TypedFunctionDefinition) result.definitions().get(0);
        TypedFunctionDefinition rf2 = (TypedFunctionDefinition) result.definitions().get(1);
        String name1 = rf1.parameters().getFirst().name();
        String name2 = rf2.parameters().getFirst().name();

        assertThat(name1).isNotEqualTo(name2);
    }

    @Test
    void procedureCallNameNotRenamed() {
        // fun f(x: int) { print(x); }
        var procCall = new TypedASTNode.TypedProcedureCall(
            "print", List.of(varRef("x")), Type.UNIT);
        var body = block(procCall);
        var func = new TypedFunctionDefinition(
            "f", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(), body, true);
        var prog = new TypedProgram(List.of(func));

        TypedProgram result = TypedASTRenamer.alphaRename(prog);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();
        TypedASTNode.TypedProcedureCall renamedCall =
            (TypedASTNode.TypedProcedureCall) rf.body().statements().getFirst();
        assertThat(renamedCall.name()).isEqualTo("print");
        TypedVariableIdentifier arg = (TypedVariableIdentifier) renamedCall.arguments().getFirst();
        assertThat(arg.name()).startsWith("x$");
    }

    @Test
    void unboundVariableThrows() {
        // fun f(): int { return y; }  — y is never declared
        var body = block(new TypedReturnStatement(
            List.of(varRef("y")), Type.VOID));
        var func = new TypedFunctionDefinition(
            "f", List.of(), List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(func));

        assertThatThrownBy(() -> TypedASTRenamer.alphaRename(prog))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("unbound variable");
    }

    @Test
    void renamesSurviveOptimizationPasses() {
        // Verify that running optimization passes on a renamed program doesn't crash
        var decl = new TypedVariableDeclaration(
            List.of(new TypedVariableDeclarator("x", Type.IntegerType, 0, 0)),
            Maybe.some(intLit(42)), Type.UNIT);
        var body = block(decl,
            new TypedReturnStatement(List.of(varRef("x")), Type.VOID));
        var func = new TypedFunctionDefinition(
            "f", List.of(), List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(func));

        TypedProgram renamed = TypedASTRenamer.alphaRename(prog);
        TypedProgram optimized = TypedASTOptimizer.runAllOptimizationPasses(renamed);

        assertThat(optimized.definitions()).hasSize(1);
    }
}
