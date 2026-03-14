package ag2583.sz684.clm357.amh445.bonix.ir;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ComparisonOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.*;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.List;
import org.junit.jupiter.api.Test;

class IRGeneratorTest {

    static TypedIntLiteral intLit(long v) {
        return new TypedIntLiteral(v, Type.IntegerType, 0, 0);
    }

    static TypedBoolLiteral boolLit(boolean v) {
        return new TypedBoolLiteral(v, Type.BooleanType, 0, 0);
    }

    static TypedCharLiteral charLit(int v) {
        return new TypedCharLiteral(v, Type.IntegerType, 0, 0);
    }

    static TypedVariableIdentifier varRef(String name) {
        return new TypedVariableIdentifier(name, Type.IntegerType, 0, 0);
    }

    static TypedReturnStatement ret(TypedExpression... vals) {
        return new TypedReturnStatement(List.of(vals), Type.VOID, 0, 0);
    }

    static TypedBlock block(TypedStatement... stmts) {
        Type resultType = stmts.length == 0 ? Type.UNIT
            : stmts[stmts.length - 1].resultType();
        return new TypedBlock(List.of(stmts), resultType, 0, 0);
    }

    static TypedFunctionDefinition func(String name, TypedBlock body) {
        return new TypedFunctionDefinition(name, List.of(), List.of(), body, true, 0, 0);
    }

    static TypedFunctionDefinition func(String name, List<TypedParameter> params,
        List<Type> retTypes, TypedBlock body) {
        return new TypedFunctionDefinition(name, params, retTypes, body, retTypes.isEmpty(), 0, 0);
    }

    static TypedProgram program(TypedDefinition... defs) {
        return new TypedProgram(List.of(defs));
    }

    // --- Literal tests ---

    @Test
    void translatesIntLiteral() {
        var f = func("_If_i", List.of(), List.of(Type.IntegerType),
            block(ret(intLit(42))));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        assertThat(ir.functions()).containsKey("_If_i");
        assertThat(ir.getFunction("_If_i").toSExp()).contains("CONST 42");
    }

    @Test
    void translatesBoolLiteral() {
        var f = func("_If_b", List.of(), List.of(Type.BooleanType),
            block(ret(boolLit(true))));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        assertThat(ir.getFunction("_If_b").toSExp()).contains("CONST 1");
    }

    @Test
    void translatesFalseLiteral() {
        var f = func("_If_b", List.of(), List.of(Type.BooleanType),
            block(ret(boolLit(false))));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        assertThat(ir.getFunction("_If_b").toSExp()).contains("CONST 0");
    }

    @Test
    void translatesCharLiteral() {
        var f = func("_If_i", List.of(), List.of(Type.IntegerType),
            block(ret(charLit(65))));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        assertThat(ir.getFunction("_If_i").toSExp()).contains("CONST 65");
    }

    // --- Arithmetic tests ---

    @Test
    void translatesAdd() {
        var add = new TypedArithmeticBinaryOperation(intLit(1), ArithmeticBinaryOperationType.PLUS,
            intLit(2), Type.IntegerType, 0, 0);
        var f = func("_If_i", List.of(), List.of(Type.IntegerType), block(ret(add)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_i").toSExp();
        assertThat(sexp).contains("ADD");
        assertThat(sexp).contains("CONST 1");
        assertThat(sexp).contains("CONST 2");
    }

    @Test
    void translatesUnaryMinus() {
        var neg = new TypedArithmeticUnaryOperation(ArithmeticUnaryOperationType.MINUS,
            intLit(5), Type.IntegerType, 0, 0);
        var f = func("_If_i", List.of(), List.of(Type.IntegerType), block(ret(neg)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_i").toSExp();
        assertThat(sexp).contains("SUB");
        assertThat(sexp).contains("CONST 0");
        assertThat(sexp).contains("CONST 5");
    }

    @Test
    void translatesBoolNot() {
        var not = new TypedBooleanUnaryOperation(BooleanUnaryOperationType.NOT,
            boolLit(true), Type.BooleanType, 0, 0);
        var f = func("_If_b", List.of(), List.of(Type.BooleanType), block(ret(not)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        assertThat(ir.getFunction("_If_b").toSExp()).contains("XOR");
    }

    @Test
    void translatesComparison() {
        var cmp = new TypedComparisonOperation(intLit(1), ComparisonOperationType.LESS_THAN,
            intLit(2), Type.BooleanType, 0, 0);
        var f = func("_If_b", List.of(), List.of(Type.BooleanType), block(ret(cmp)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        assertThat(ir.getFunction("_If_b").toSExp()).contains("LT");
    }

    // --- Variable tests ---

    @Test
    void translatesLocalVariable() {
        var f = func("_If_ii", List.of(new TypedParameter("x", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType), block(ret(varRef("x"))));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_ii").toSExp();
        assertThat(sexp).contains("TEMP x");
        assertThat(sexp).contains("TEMP _ARG1");
    }

    @Test
    void translatesGlobalVariable() {
        var globalDecl = new TypedGlobalVariableDeclaration(
            "_g$0", Type.IntegerType, Maybe.none(), 0, 0);
        var f = func("_If_i", List.of(), List.of(Type.IntegerType),
            block(ret(new TypedVariableIdentifier("_g$0", Type.IntegerType, 0, 0))));
        IRCompUnit ir = new IRGenerator().generate(program(globalDecl, f));
        String sexp = ir.getFunction("_If_i").toSExp();
        assertThat(sexp).contains("MEM");
        assertThat(sexp).contains("NAME _g$0");
        assertThat(ir.dataMap()).containsKey("_g$0");
    }

    // --- Statement tests ---

    @Test
    void translatesVariableDeclaration() {
        var decl = new TypedVariableDeclaration(
            List.of(new TypedVariableDeclarator("x", Type.IntegerType, 0, 0)),
            Maybe.some(intLit(42)), Type.UNIT, 0, 0);
        var f = func("_If_i", List.of(), List.of(Type.IntegerType),
            block(decl, ret(varRef("x"))));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_i").toSExp();
        assertThat(sexp).contains("MOVE");
        assertThat(sexp).contains("TEMP x");
        assertThat(sexp).contains("CONST 42");
    }

    @Test
    void translatesUninitializedDeclaration() {
        var decl = new TypedVariableDeclaration(
            List.of(new TypedVariableDeclarator("x", Type.IntegerType, 0, 0)),
            Maybe.none(), Type.UNIT, 0, 0);
        var f = func("_If_p", block(decl));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        assertThat(ir.functions()).containsKey("_If_p");
    }

    @Test
    void translatesIfStatement() {
        var ifStmt = new TypedIfStatement(boolLit(true),
            block(ret(intLit(1))), Type.UNIT, 0, 0);
        var f = func("_If_p", block(ifStmt));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_p").toSExp();
        assertThat(sexp).contains("CJUMP");
        assertThat(sexp).contains("LABEL");
    }

    @Test
    void translatesIfElseStatement() {
        var ifElse = new TypedIfElseStatement(boolLit(true),
            block(ret(intLit(1))), block(ret(intLit(2))),
            Type.VOID, 0, 0);
        var f = func("_If_p", block(ifElse));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_p").toSExp();
        assertThat(sexp).contains("CJUMP");
        assertThat(sexp).contains("JUMP");
    }

    @Test
    void translatesWhileStatement() {
        var whileStmt = new TypedWhileStatement(boolLit(true),
            block(new TypedBreakStatement(Type.VOID, 0, 0)), Type.UNIT, 0, 0);
        var f = func("_If_p", block(whileStmt));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_p").toSExp();
        assertThat(sexp).contains("CJUMP");
        assertThat(sexp).contains("JUMP");
    }

    @Test
    void translatesProcedureCall() {
        var call = new TypedProcedureCall("_Iprint_pai",
            List.of(intLit(42)), Type.UNIT, 0, 0);
        var f = func("_Imain_p", block(call));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_Imain_p").toSExp();
        assertThat(sexp).contains("CALL_STMT");
        assertThat(sexp).contains("NAME _Iprint_pai");
    }

    // --- Short circuit tests ---

    @Test
    void translatesShortCircuitAnd() {
        var and = new TypedBooleanBinaryOperation(boolLit(true),
            BooleanBinaryOperationType.AND, boolLit(false), Type.BooleanType, 0, 0);
        var f = func("_If_b", List.of(), List.of(Type.BooleanType), block(ret(and)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_b").toSExp();
        assertThat(sexp).contains("ESEQ");
        assertThat(sexp).contains("CJUMP");
    }

    @Test
    void translatesShortCircuitOr() {
        var or = new TypedBooleanBinaryOperation(boolLit(false),
            BooleanBinaryOperationType.OR, boolLit(true), Type.BooleanType, 0, 0);
        var f = func("_If_b", List.of(), List.of(Type.BooleanType), block(ret(or)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_b").toSExp();
        assertThat(sexp).contains("ESEQ");
        assertThat(sexp).contains("CJUMP");
    }

    // --- Function call tests ---

    @Test
    void translatesSingleReturnFunctionCall() {
        var call = new TypedFunctionCall("_Ig_ii", List.of(intLit(1)),
            Type.IntegerType, 0, 0);
        var f = func("_If_i", List.of(), List.of(Type.IntegerType), block(ret(call)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_i").toSExp();
        assertThat(sexp).contains("ESEQ");
        assertThat(sexp).contains("CALL_STMT");
        assertThat(sexp).contains("TEMP _RV1");
    }

    @Test
    void translatesMultiReturnAssignment() {
        var call = new TypedFunctionCall("_Iswap_t2iiii",
            List.of(intLit(1), intLit(2)), Type.IntegerType, 0, 0);
        var assign = new TypedAssignment(
            List.of(
                new TypedDeclarationTarget("a", Type.IntegerType, 0, 0),
                new TypedDeclarationTarget("b", Type.IntegerType, 0, 0)),
            List.of((TypedExpression) call), Type.UNIT, 0, 0);
        var f = func("_If_p", block(assign));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_p").toSExp();
        assertThat(sexp).contains("CALL_STMT");
        assertThat(sexp).contains("TEMP _RV1");
        assertThat(sexp).contains("TEMP _RV2");
    }

    // --- Array tests ---

    @Test
    void translatesArrayAccess() {
        var access = new TypedArrayAccess(varRef("arr"), intLit(0), Type.IntegerType, 0, 0);
        var f = func("_If_i", List.of(
                new TypedParameter("arr", new Type.ArrayType(Type.IntegerType), 0, 0)),
            List.of(Type.IntegerType), block(ret(access)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_i").toSExp();
        assertThat(sexp).contains("ULT");
        assertThat(sexp).contains("NAME _eta_out_of_bounds");
    }

    @Test
    void translatesLengthExpression() {
        var len = new TypedLengthExpression(varRef("arr"), Type.IntegerType, 0, 0);
        var f = func("_If_i", List.of(
                new TypedParameter("arr", new Type.ArrayType(Type.IntegerType), 0, 0)),
            List.of(Type.IntegerType), block(ret(len)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_If_i").toSExp();
        assertThat(sexp).contains("MEM");
        assertThat(sexp).contains("SUB");
        assertThat(sexp).contains("CONST 8");
    }

    // --- Global initializer test ---

    @Test
    void emitsGlobalInitializer() {
        var globalDecl = new TypedGlobalVariableDeclaration(
            "_g$0", Type.IntegerType, Maybe.some(intLit(99)), 0, 0);
        var f = func("_If_p", block());
        IRCompUnit ir = new IRGenerator().generate(program(globalDecl, f));

        assertThat(ir.functions()).containsKey("_I_init__bonix");
        assertThat(ir.ctors()).contains("_I_init__bonix");
        String sexp = ir.getFunction("_I_init__bonix").toSExp();
        assertThat(sexp).contains("CONST 99");
        assertThat(sexp).contains("NAME _g$0");
    }

    // --- String literal test ---

    @Test
    void emitsStringLiteralData() {
        var prog = new TypedProgram(List.of());
        var strLit = new TypedStringLiteral("hi", Type.StringType, 0, 0, prog);
        var f = func("_If_ai", List.of(), List.of(Type.StringType),
            block(ret(strLit)));
        var fullProg = new TypedProgram(List.of(f), prog.literals(), 0, 0);
        IRCompUnit ir = new IRGenerator().generate(fullProg);
        assertThat(ir.dataMap()).isNotEmpty();
        IRData data = ir.dataMap().values().iterator().next();
        assertThat(data.data()).containsExactly(2, 104, 105);
    }

    // --- Multi-parameter function ---

    @Test
    void translatesMultiParameterFunction() {
        var add = new TypedArithmeticBinaryOperation(
            varRef("a"), ArithmeticBinaryOperationType.PLUS, varRef("b"),
            Type.IntegerType, 0, 0);
        var f = func("_Iadd_iii",
            List.of(
                new TypedParameter("a", Type.IntegerType, 0, 0),
                new TypedParameter("b", Type.IntegerType, 0, 0)),
            List.of(Type.IntegerType), block(ret(add)));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        String sexp = ir.getFunction("_Iadd_iii").toSExp();
        assertThat(sexp).contains("TEMP _ARG1");
        assertThat(sexp).contains("TEMP _ARG2");
        assertThat(sexp).contains("TEMP a");
        assertThat(sexp).contains("TEMP b");
    }

    // --- Underscore target skip ---

    @Test
    void skipsUnderscoreTargetInAssignment() {
        var assign = new TypedAssignment(
            List.of((TypedAssignmentTarget) new TypedUnderscoreTarget(Type.IntegerType, 0, 0)),
            List.of((TypedExpression) intLit(5)), Type.UNIT, 0, 0);
        var f = func("_If_p", block(assign));
        IRCompUnit ir = new IRGenerator().generate(program(f));
        assertThat(ir.functions()).containsKey("_If_p");
    }
}
