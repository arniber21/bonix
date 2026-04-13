package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.*;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.bonix.types.TypingContext;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.List;
import org.junit.jupiter.api.Test;

class ABIRenameTest {

    static TypedIntLiteral intLit(long v) {
        return new TypedIntLiteral(v, Type.IntegerType);
    }

    static TypedVariableIdentifier varRef(String name) {
        return new TypedVariableIdentifier(name, Type.IntegerType);
    }

    static TypedBlock block(TypedStatement... stmts) {
        Type resultType = stmts.length == 0 ? Type.UNIT
            : stmts[stmts.length - 1].resultType();
        return new TypedBlock(List.of(stmts), resultType);
    }

    @Test
    void renamesFunctionToABI() {
        // fun foo(x: int): int { return x; }
        var body = block(new TypedReturnStatement(List.of(varRef("x")), Type.VOID));
        var func = new TypedFunctionDefinition(
            "foo", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(func));

        TypingContext ctx = TypingContext.create();
        ctx.bind("foo", new Type.FnType(List.of(Type.IntegerType), List.of(Type.IntegerType)));

        TypedProgram result = TypedASTRenamer.abiRename(prog, ctx);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();

        assertThat(rf.name()).isEqualTo("_Ifoo_ii");
    }

    @Test
    void renamesProcedureToABI() {
        // fun bar(x: int) { }
        var body = block();
        var func = new TypedFunctionDefinition(
            "bar", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(), body, true);
        var prog = new TypedProgram(List.of(func));

        TypingContext ctx = TypingContext.create();
        ctx.bind("bar", new Type.FnType(List.of(Type.IntegerType), List.of()));

        TypedProgram result = TypedASTRenamer.abiRename(prog, ctx);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();

        // Procedure: no return type → "p"
        assertThat(rf.name()).isEqualTo("_Ibar_pi");
    }

    @Test
    void renamesFunctionCallToABI() {
        // fun f(x: int): int { return f(x); }
        var callExpr = new TypedFunctionCall("f", List.of(varRef("x")), Type.IntegerType);
        var body = block(new TypedReturnStatement(List.of(callExpr), Type.VOID));
        var func = new TypedFunctionDefinition(
            "f", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(func));

        TypingContext ctx = TypingContext.create();
        ctx.bind("f", new Type.FnType(List.of(Type.IntegerType), List.of(Type.IntegerType)));

        TypedProgram result = TypedASTRenamer.abiRename(prog, ctx);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();
        TypedReturnStatement ret = (TypedReturnStatement) rf.body().statements().getFirst();
        TypedFunctionCall call = (TypedFunctionCall) ret.values().getFirst();

        assertThat(call.name()).isEqualTo("_If_ii");
    }

    @Test
    void renamesProcedureCallToABI() {
        // fun main() { print(42); }
        // print is imported (not in definitions), resolved via ctx
        var procCall = new TypedProcedureCall("print", List.of(intLit(42)), Type.UNIT);
        var body = block(procCall);
        var func = new TypedFunctionDefinition(
            "main", List.of(), List.of(), body, true);
        var prog = new TypedProgram(List.of(func));

        TypingContext ctx = TypingContext.create();
        ctx.bind("main", new Type.FnType(List.of(), List.of()));
        ctx.bind("print", new Type.FnType(
            List.of(new Type.ArrayType(Type.IntegerType)), List.of()));

        TypedProgram result = TypedASTRenamer.abiRename(prog, ctx);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();
        TypedProcedureCall renamedCall = (TypedProcedureCall) rf.body().statements().getFirst();

        assertThat(renamedCall.name()).isEqualTo("_Iprint_pai");
    }

    @Test
    void prefixesGlobalsWithUnderscore() {
        // global g$0: int
        // fun f(): int { return g$0; }
        var globalDecl = new TypedGlobalVariableDeclaration(
            "g$0", Type.IntegerType, Maybe.none());
        var body = block(new TypedReturnStatement(
            List.of(new TypedVariableIdentifier("g$0", Type.IntegerType)), Type.VOID));
        var func = new TypedFunctionDefinition(
            "f", List.of(), List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(globalDecl, func));

        TypingContext ctx = TypingContext.create();
        ctx.bind("f", new Type.FnType(List.of(), List.of(Type.IntegerType)));

        TypedProgram result = TypedASTRenamer.abiRename(prog, ctx);
        TypedGlobalVariableDeclaration rg =
            (TypedGlobalVariableDeclaration) result.definitions().getFirst();
        assertThat(rg.name()).isEqualTo("_Vg$0");

        // Variable reference in function body should also be renamed
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().get(1);
        TypedReturnStatement ret = (TypedReturnStatement) rf.body().statements().getFirst();
        TypedVariableIdentifier retVar = (TypedVariableIdentifier) ret.values().getFirst();
        assertThat(retVar.name()).isEqualTo("_Vg$0");
    }

    @Test
    void globalIdentifierTargetRenamed() {
        // global g$0: int
        // fun f() { g$0 = 5; }
        var globalDecl = new TypedGlobalVariableDeclaration(
            "g$0", Type.IntegerType, Maybe.none());
        var assign = new TypedAssignment(
            List.of(new TypedIdentifierTarget("g$0", Type.IntegerType, 0, 0)),
            List.of(intLit(5)), Type.UNIT);
        var body = block(assign);
        var func = new TypedFunctionDefinition(
            "f", List.of(), List.of(), body, true);
        var prog = new TypedProgram(List.of(globalDecl, func));

        TypingContext ctx = TypingContext.create();
        ctx.bind("f", new Type.FnType(List.of(), List.of()));

        TypedProgram result = TypedASTRenamer.abiRename(prog, ctx);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().get(1);
        TypedAssignment ra = (TypedAssignment) rf.body().statements().getFirst();
        TypedIdentifierTarget rt = (TypedIdentifierTarget) ra.targets().getFirst();
        assertThat(rt.name()).isEqualTo("_Vg$0");
    }

    @Test
    void multiReturnFunctionABI() {
        // fun swap(a: int, b: int): int, int { return b, a; }
        var body = block(new TypedReturnStatement(
            List.of(varRef("b"), varRef("a")), Type.VOID));
        var func = new TypedFunctionDefinition(
            "swap",
            List.of(
                new TypedParameter("a", Type.IntegerType, 0, 0),
                new TypedParameter("b", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType, Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(func));

        TypingContext ctx = TypingContext.create();
        ctx.bind("swap", new Type.FnType(
            List.of(Type.IntegerType, Type.IntegerType),
            List.of(Type.IntegerType, Type.IntegerType)));

        TypedProgram result = TypedASTRenamer.abiRename(prog, ctx);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();
        // Multi-return: t2ii
        assertThat(rf.name()).isEqualTo("_Iswap_t2iiii");
    }

    @Test
    void underscoreInNameEscaped() {
        // fun my_func(): int { return 0; }
        var body = block(new TypedReturnStatement(List.of(intLit(0)), Type.VOID));
        var func = new TypedFunctionDefinition(
            "my_func", List.of(), List.of(Type.IntegerType), body, false);
        var prog = new TypedProgram(List.of(func));

        TypingContext ctx = TypingContext.create();
        ctx.bind("my_func", new Type.FnType(List.of(), List.of(Type.IntegerType)));

        TypedProgram result = TypedASTRenamer.abiRename(prog, ctx);
        TypedFunctionDefinition rf = (TypedFunctionDefinition) result.definitions().getFirst();
        // Underscore in name → double underscore
        assertThat(rf.name()).isEqualTo("_Imy__func_i");
    }

    @Test
    void unknownFunctionThrows() {
        // A procedure call to an unknown function not in ctx
        var procCall = new TypedProcedureCall("unknown", List.of(), Type.UNIT);
        var body = block(procCall);
        var func = new TypedFunctionDefinition(
            "main", List.of(), List.of(), body, true);
        var prog = new TypedProgram(List.of(func));

        TypingContext ctx = TypingContext.create();
        ctx.bind("main", new Type.FnType(List.of(), List.of()));

        assertThatThrownBy(() -> TypedASTRenamer.abiRename(prog, ctx))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("unknown function");
    }
}
