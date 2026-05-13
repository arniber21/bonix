package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArithmeticBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedAssignment;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedAssignmentTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBlock;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBoolLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIdentifierTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedParameter;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProcedureCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclarator;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableIdentifier;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FunctionInlinerTest {

    // --- Builders ---------------------------------------------------------

    private static TypedIntLiteral intLit(long v) {
        return new TypedIntLiteral(v, Type.IntegerType);
    }

    private static TypedVariableIdentifier intVar(String name) {
        return new TypedVariableIdentifier(name, Type.IntegerType);
    }

    private static TypedParameter intParam(String name) {
        return new TypedParameter(name, Type.IntegerType, 0, 0);
    }

    private static TypedVariableDeclarator intDeclarator(String name) {
        return new TypedVariableDeclarator(name, Type.IntegerType, 0, 0);
    }

    private static TypedFunctionDefinition procedure(String name,
        List<TypedParameter> params, TypedStatement... body) {
        return new TypedFunctionDefinition(name, params, List.of(),
            block(body), true, 0, 0);
    }

    private static TypedFunctionDefinition function(String name,
        List<TypedParameter> params, Type returnType, TypedStatement... body) {
        return new TypedFunctionDefinition(name, params, List.of(returnType),
            block(body), false, 0, 0);
    }

    private static TypedBlock block(TypedStatement... stmts) {
        Type rt = stmts.length == 0 ? Type.UNIT
            : stmts[stmts.length - 1].resultType();
        return new TypedBlock(List.of(stmts), rt, 0, 0);
    }

    private static TypedProcedureCall pcall(String name,
        TypedExpression... args) {
        return new TypedProcedureCall(name, List.of(args), Type.UNIT, 0, 0);
    }

    private static TypedFunctionCall fcall(String name, Type retType,
        TypedExpression... args) {
        return new TypedFunctionCall(name, List.of(args), retType, 0, 0);
    }

    private static TypedAssignment assign(String name, Type type,
        TypedExpression value) {
        return new TypedAssignment(
            List.of(new TypedIdentifierTarget(name, type, 0, 0)),
            List.of(value), Type.UNIT, 0, 0);
    }

    private static TypedVariableDeclaration declInit(String name, Type type,
        TypedExpression init) {
        return new TypedVariableDeclaration(List.of(intDeclarator(name)),
            Maybe.some(init), Type.UNIT, 0, 0);
    }

    private static TypedReturnStatement returns(TypedExpression... values) {
        return new TypedReturnStatement(List.of(values), Type.VOID, 0, 0);
    }

    private static TypedReturnStatement returnsVoid() {
        return new TypedReturnStatement(List.of(), Type.VOID, 0, 0);
    }

    private static TypedProgram program(TypedDefinition... defs) {
        return new TypedProgram(List.of(defs));
    }

    private static TypedProgram replaceCaller(TypedProgram p,
        TypedFunctionDefinition newCaller) {
        List<TypedASTNode> nodes = new ArrayList<>(p.defsAndStmts());
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i) instanceof TypedFunctionDefinition d
                && d.name().equals(newCaller.name())) {
                nodes.set(i, newCaller);
                return new TypedProgram(nodes, p.literals(),
                    p.importedModules(), p.line(), p.column());
            }
        }
        nodes.add(newCaller);
        return new TypedProgram(nodes, p.literals(),
            p.importedModules(), p.line(), p.column());
    }

    private static TypedFunctionDefinition findFunc(TypedProgram p,
        String name) {
        return p.definitions().stream()
            .filter(d -> d instanceof TypedFunctionDefinition f
                && f.name().equals(name))
            .map(d -> (TypedFunctionDefinition) d)
            .findFirst().orElseThrow();
    }

    private static List<TypedStatement> bodyOf(TypedProgram p, String name) {
        return findFunc(p, name).body().statements();
    }

    private static List<String> collectVarNames(TypedASTNode node) {
        List<String> names = new ArrayList<>();
        walk(node, names);
        return names;
    }

    private static void walk(TypedASTNode node, List<String> names) {
        switch (node) {
            case TypedVariableIdentifier v -> names.add(v.name());
            case TypedVariableDeclarator d -> names.add(d.name());
            case TypedIdentifierTarget t -> names.add(t.name());
            case TypedParameter p -> names.add(p.name());
            default -> { }
        }
        if (node instanceof TypedBlock b) {
            for (var s : b.statements()) {
                walk(s, names);
            }
        }
        if (node instanceof TypedVariableDeclaration vd) {
            for (var d : vd.declarators()) {
                walk(d, names);
            }
            vd.initializer().thenDo(e -> walk(e, names));
        }
        if (node instanceof TypedAssignment a) {
            for (var t : a.targets()) {
                walk(t, names);
            }
            for (var v : a.values()) {
                walk(v, names);
            }
        }
        if (node instanceof TypedReturnStatement r) {
            for (var v : r.values()) {
                walk(v, names);
            }
        }
        if (node instanceof TypedProcedureCall pc) {
            for (var v : pc.arguments()) {
                walk(v, names);
            }
        }
        if (node instanceof TypedFunctionCall fc) {
            for (var v : fc.arguments()) {
                walk(v, names);
            }
        }
        if (node instanceof TypedArithmeticBinaryOperation op) {
            walk(op.left(), names);
            walk(op.right(), names);
        }
        if (node instanceof TypedFunctionDefinition fd) {
            for (var p : fd.parameters()) {
                walk(p, names);
            }
            walk(fd.body(), names);
        }
    }

    private static long countCalls(TypedASTNode node, String name) {
        long[] c = {0};
        countCallsHelper(node, name, c);
        return c[0];
    }

    private static void countCallsHelper(TypedASTNode node, String name,
        long[] c) {
        if (node instanceof TypedFunctionCall fc && fc.name().equals(name)) {
            c[0]++;
        }
        if (node instanceof TypedProcedureCall pc && pc.name().equals(name)) {
            c[0]++;
        }
        if (node instanceof TypedBlock b) {
            for (var s : b.statements()) {
                countCallsHelper(s, name, c);
            }
        }
        if (node instanceof TypedFunctionDefinition fd) {
            countCallsHelper(fd.body(), name, c);
        }
        if (node instanceof TypedVariableDeclaration vd) {
            vd.initializer().thenDo(e -> countCallsHelper(e, name, c));
        }
        if (node instanceof TypedAssignment a) {
            for (var t : a.targets()) {
                if (t instanceof
                    ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayAccessTarget aat) {
                    countCallsHelper(aat.array(), name, c);
                    countCallsHelper(aat.index(), name, c);
                }
            }
            for (var v : a.values()) {
                countCallsHelper(v, name, c);
            }
        }
        if (node instanceof TypedReturnStatement r) {
            for (var v : r.values()) {
                countCallsHelper(v, name, c);
            }
        }
        if (node instanceof TypedFunctionCall fc) {
            for (var v : fc.arguments()) {
                countCallsHelper(v, name, c);
            }
        }
        if (node instanceof TypedProcedureCall pc) {
            for (var v : pc.arguments()) {
                countCallsHelper(v, name, c);
            }
        }
        if (node instanceof TypedArithmeticBinaryOperation op) {
            countCallsHelper(op.left(), name, c);
            countCallsHelper(op.right(), name, c);
        }
    }

    // --- Tests ------------------------------------------------------------

    @Test
    void inlinesEmptyProcedure_callBecomesEmptyBlock() {
        var callee = procedure("noop", List.of());
        var caller = procedure("caller", List.of(), pcall("noop"));
        var prog = program(callee, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "noop")).isZero();
        var stmts = bodyOf(result, "caller");
        assertThat(stmts).hasSize(1);
        assertThat(stmts.get(0)).isInstanceOf(TypedBlock.class);
        assertThat(((TypedBlock) stmts.get(0)).statements()).isEmpty();
    }

    @Test
    void inlinesSingleStatementProcedure_substitutesParam() {
        // proc setX(v: int) { x = v }
        var setX = procedure("setX", List.of(intParam("v$0")),
            assign("x$global", Type.IntegerType, intVar("v$0")));
        // proc caller() { setX(42) }
        var caller = procedure("caller", List.of(), pcall("setX", intLit(42)));
        var prog = program(setX, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "setX")).isZero();
        // The inlined block should bind v$0 to 42, then assign x$global.
        var stmts = bodyOf(result, "caller");
        assertThat(stmts).hasSize(1);
        var inlined = (TypedBlock) stmts.get(0);
        assertThat(inlined.statements()).hasSize(2);
        assertThat(inlined.statements().get(0)).isInstanceOf(
            TypedVariableDeclaration.class);
        assertThat(inlined.statements().get(1)).isInstanceOf(
            TypedAssignment.class);
        // Param decl initializer is the literal 42
        var paramDecl = (TypedVariableDeclaration) inlined.statements().get(0);
        assertThat(paramDecl.initializer()).isInstanceOf(Maybes.Some.class);
        if (paramDecl.initializer() instanceof Maybes.Some<TypedExpression>(
            TypedExpression init)) {
            assertThat(init).isEqualTo(intLit(42));
        }
    }

    @Test
    void tooLargeProcedure_notInlined() {
        // Build a procedure with 30 trivial statements (var x: int = 0 each).
        TypedStatement[] big = new TypedStatement[30];
        for (int i = 0; i < big.length; i++) {
            big[i] = new TypedVariableDeclaration(
                List.of(intDeclarator("u" + i + "$0")),
                Maybe.some(intLit(0)), Type.UNIT, 0, 0);
        }
        var bigProc = procedure("big", List.of(), big);
        var caller = procedure("caller", List.of(), pcall("big"));
        var prog = program(bigProc, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "big")).isOne();
    }

    @Test
    void recursiveProcedure_notInlined() {
        // proc rec() { rec() }
        var rec = procedure("rec", List.of(), pcall("rec"));
        var caller = procedure("caller", List.of(), pcall("rec"));
        var prog = program(rec, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "rec")).isOne();
    }

    @Test
    void mutuallyRecursive_neitherInlined() {
        // proc f() { g() }   proc g() { f() }   proc caller() { f(); g() }
        var f = procedure("f", List.of(), pcall("g"));
        var g = procedure("g", List.of(), pcall("f"));
        var caller = procedure("caller", List.of(), pcall("f"), pcall("g"));
        var prog = program(f, g, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "f")).isOne();
        assertThat(countCalls(findFunc(result, "caller"), "g")).isOne();
    }

    @Test
    void procedureWithEarlyReturn_notInlined() {
        // proc earlyExit() { return; x = 1 }
        var earlyExit = procedure("earlyExit", List.of(),
            returnsVoid(),
            assign("x$0", Type.IntegerType, intLit(1)));
        var caller = procedure("caller", List.of(), pcall("earlyExit"));
        var prog = program(earlyExit, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "earlyExit"))
            .isOne();
    }

    @Test
    void tooManyCallSites_notInlined() {
        var p = procedure("p", List.of(), assign("x$0", Type.IntegerType,
            intLit(1)));
        // Default budget = 3, so 4 calls means none should be inlined.
        var caller = procedure("caller", List.of(),
            pcall("p"), pcall("p"), pcall("p"), pcall("p"));
        var prog = program(p, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "p")).isEqualTo(4);
    }

    @Test
    void inlinesFunctionAtAssignmentSite() {
        // fn add1(a: int): int { return a + 1 }
        var add1 = function("add1", List.of(intParam("a$0")), Type.IntegerType,
            returns(new TypedArithmeticBinaryOperation(intVar("a$0"),
                ArithmeticBinaryOperationType.PLUS, intLit(1),
                Type.IntegerType, 0, 0)));
        // proc caller() { x = add1(5) }
        var caller = procedure("caller", List.of(),
            assign("x$0", Type.IntegerType,
                fcall("add1", Type.IntegerType, intLit(5))));
        var prog = program(add1, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "add1")).isZero();
        var stmts = bodyOf(result, "caller");
        assertThat(stmts).hasSize(1);
        assertThat(stmts.get(0)).isInstanceOf(TypedBlock.class);
        var inlined = (TypedBlock) stmts.get(0);
        // param binding + final assignment to x$0
        assertThat(inlined.statements()).hasSize(2);
        assertThat(inlined.statements().get(1)).isInstanceOf(
            TypedAssignment.class);
        var finalAssign = (TypedAssignment) inlined.statements().get(1);
        assertThat(finalAssign.targets()).hasSize(1);
        assertThat(finalAssign.targets().get(0)).isInstanceOf(
            TypedIdentifierTarget.class);
        assertThat(((TypedIdentifierTarget) finalAssign.targets().get(0))
            .name()).isEqualTo("x$0");
    }

    @Test
    void varDeclSite_notInlined_dueToScoping() {
        // The weak inliner refuses to touch `var x: int = f(...)` because the
        // inlined body would declare `x` inside a fresh block, hiding it from
        // subsequent caller statements. The IR-level inliner can handle this.
        var add1 = function("add1", List.of(intParam("a$0")), Type.IntegerType,
            returns(new TypedArithmeticBinaryOperation(intVar("a$0"),
                ArithmeticBinaryOperationType.PLUS, intLit(1),
                Type.IntegerType, 0, 0)));
        var caller = procedure("caller", List.of(),
            declInit("x$0", Type.IntegerType,
                fcall("add1", Type.IntegerType, intLit(5))));
        var prog = program(add1, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "add1")).isOne();
    }

    @Test
    void assignmentToArrayTarget_notInlined() {
        // `a[f()] = f()` — both target and value have side effects. Inlining
        // the value's body would reorder relative to target evaluation. The
        // weak inliner refuses any non-identifier target.
        var f = function("f", List.of(), Type.IntegerType, returns(intLit(7)));
        var caller = procedure("caller", List.of(),
            new TypedAssignment(
                List.of(new ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayAccessTarget(
                    intVar("a$0"),
                    fcall("f", Type.IntegerType),
                    Type.IntegerType, 0, 0)),
                List.of(fcall("f", Type.IntegerType)),
                Type.UNIT, 0, 0));
        var prog = program(f, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        // Both call sites must remain — neither target nor value gets inlined.
        assertThat(countCalls(findFunc(result, "caller"), "f")).isEqualTo(2);
    }

    @Test
    void inlinesFunctionAtTailReturn() {
        var add1 = function("add1", List.of(intParam("a$0")), Type.IntegerType,
            returns(new TypedArithmeticBinaryOperation(intVar("a$0"),
                ArithmeticBinaryOperationType.PLUS, intLit(1),
                Type.IntegerType, 0, 0)));
        // fn caller(): int { return add1(5) }
        var caller = function("caller", List.of(), Type.IntegerType,
            returns(fcall("add1", Type.IntegerType, intLit(5))));
        var prog = program(add1, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "add1")).isZero();
        var stmts = bodyOf(result, "caller");
        assertThat(stmts).hasSize(1);
        var inlined = (TypedBlock) stmts.get(0);
        var last = inlined.statements().get(inlined.statements().size() - 1);
        assertThat(last).isInstanceOf(TypedReturnStatement.class);
    }

    @Test
    void nestedFunctionCallNotInlined() {
        var add1 = function("add1", List.of(intParam("a$0")), Type.IntegerType,
            returns(new TypedArithmeticBinaryOperation(intVar("a$0"),
                ArithmeticBinaryOperationType.PLUS, intLit(1),
                Type.IntegerType, 0, 0)));
        // x = 1 + add1(5)  — call is nested inside an arithmetic op
        var caller = procedure("caller", List.of(),
            assign("x$0", Type.IntegerType,
                new TypedArithmeticBinaryOperation(intLit(1),
                    ArithmeticBinaryOperationType.PLUS,
                    fcall("add1", Type.IntegerType, intLit(5)),
                    Type.IntegerType, 0, 0)));
        var prog = program(add1, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "add1")).isOne();
    }

    @Test
    void freshNamesAcrossInstantiations_noAliasing() {
        // proc set(v: int) { x = v }
        var set = procedure("setV", List.of(intParam("v$0")),
            assign("x$global", Type.IntegerType, intVar("v$0")));
        // proc caller() { setV(1); setV(2) }  — two call sites of same proc
        var caller = procedure("caller", List.of(),
            pcall("setV", intLit(1)), pcall("setV", intLit(2)));
        var prog = program(set, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "setV")).isZero();
        // Collect every declarator name across both inlined copies — they
        // must not collide (each instantiation gets a unique suffix).
        var names = collectVarNames(findFunc(result, "caller").body());
        // Filter to declarator-style names (those introduced by inlining
        // start with "v$0" base).
        var paramNames = names.stream()
            .filter(n -> n.startsWith("v$0"))
            .distinct()
            .toList();
        // We expect two distinct generated names — one per instantiation.
        assertThat(paramNames).hasSize(2);
    }

    @Test
    void paramShadowsCallerLocal_noCollision() {
        // proc dbl(x: int) { y = x }
        var dbl = procedure("dbl", List.of(intParam("x$2")),
            assign("y$global", Type.IntegerType, intVar("x$2")));
        // proc caller() { var x: int = 7; dbl(x) }
        // Caller already has "x$0" — the inlined param "x$2" must be renamed
        // to something distinct that doesn't shadow caller's x$0.
        var caller = procedure("caller", List.of(),
            declInit("x$0", Type.IntegerType, intLit(7)),
            pcall("dbl", intVar("x$0")));
        var prog = program(dbl, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "dbl")).isZero();
        var names = collectVarNames(findFunc(result, "caller").body());
        // Caller's own var x$0 is preserved.
        assertThat(names).contains("x$0");
        // The renamed parameter must NOT be x$0 (would collide with caller).
        // It should have an inline suffix.
        var renamedParams = names.stream()
            .filter(n -> n.startsWith("x$2"))
            .distinct()
            .toList();
        assertThat(renamedParams).isNotEmpty();
        assertThat(renamedParams).allSatisfy(
            n -> assertThat(n).isNotEqualTo("x$0"));
    }

    @Test
    void mainNotInlined() {
        // _Imain_paai is the entry point; even if eligible, never inline.
        var main = procedure("_Imain_paai", List.of(),
            assign("x$0", Type.IntegerType, intLit(1)));
        var caller = procedure("caller", List.of(), pcall("_Imain_paai"));
        var prog = program(main, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "_Imain_paai"))
            .isOne();
    }

    @Test
    void multiReturn_notInlined() {
        // fn pair(): int, int { return 1, 2 }
        var pair = new TypedFunctionDefinition("pair", List.of(),
            List.of(Type.IntegerType, Type.IntegerType),
            block(returns(intLit(1), intLit(2))), false, 0, 0);
        // proc caller() { x = pair() }   — single-target assignment
        // (pair returns two but assignment uses one target — pretend AST allows
        // for the test; what matters is the inliner refuses)
        var caller = procedure("caller", List.of(),
            new TypedAssignment(
                List.of(new TypedIdentifierTarget("x$0", Type.IntegerType, 0,
                    0)),
                List.of(fcall("pair", Type.IntegerType)),
                Type.UNIT, 0, 0));
        var prog = program(pair, caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "pair")).isOne();
    }

    @Test
    void unknownCallee_leftUntouched() {
        // Caller invokes "external" which is not defined in the program.
        var caller = procedure("caller", List.of(), pcall("external"));
        var prog = program(caller);

        var result = TypedASTOptimizer.inlineFunctions(prog);

        assertThat(countCalls(findFunc(result, "caller"), "external"))
            .isOne();
    }
}
