package ag2583.sz684.clm357.amh445.bonix.ir;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTRenamer;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java_cup.runtime.Symbol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

public class IRLowererTest {

    private static final Path DIR = Path.of("src/test/resources/examples/lowerer");
    private static final Path LIB_DIR = Path.of("eth/tests/pa4");

    private IRNodeFactory f;
    private IRLowerer lowerer;

    @BeforeEach
    void setUp() {
        f = new IRNodeFactory_c();
        lowerer = new IRLowerer();
    }

    static Stream<Arguments> filesToLower() throws Exception {
        return Files.list(DIR)
            .filter(Files::isRegularFile)
            .filter(path -> path.getFileName().toString().endsWith(".eta"))
            .sorted(Comparator.comparing(path -> path.getFileName().toString()))
            .map(path -> Arguments.of(path.getFileName().toString()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("filesToLower")
    void testLowering(String fileName) throws Exception {
        IRCompUnit ir = generateIR(fileName);
        IRCompUnit lowered = lowerer.lowerCompUnit(ir);

        String rawActual = lowered.toSExp();
        String actual = normalize(rawActual);

        String baseName = fileName.replace(".eta", "");

        String rawExpected = Files.readString(DIR.resolve(baseName + ".lowered"));
        String expected = normalize(rawExpected);

        assertThat(actual).isEqualTo(expected);
    }

    private IRCompUnit generateIR(String fileName) throws Exception {
        Path sourcePath = DIR.resolve(fileName);
        String source = Files.readString(sourcePath);

        Lexer lexer = new Lexer(new StringReader(source));
        Parser parser = new Parser(lexer);
        Symbol parsed = parser.parse();
        ASTNode.Program program = (ASTNode.Program) parsed.value;

        TypeChecker typeChecker = new TypeChecker(
            new FileControllerImpl(Maybe.some(DIR), Maybe.some(LIB_DIR), Maybe.none()));
        TypedProgram typed = typeChecker.check(program);

        TypedProgram renamed = TypedASTRenamer.abiRename(
            TypedASTRenamer.alphaRename(typed), typeChecker.getContext());
        return new IRGenerator().generate(renamed);
    }

    private String normalize(String s) {
        return s.strip().replaceAll("\\s+", "");
    }

    // Unit tests: build IR nodes directly and verify lowering behavior

    private List<IRStmt> lowerBody(IRStmt body) {
        return lowerer.lower(body);
    }

    private void assertNoESeqOrSeq(List<IRStmt> stmts) {
        for (IRStmt s : stmts) {
            assertThat(s).isNotInstanceOf(IRSeq.class);
            assertThat(s.toSExp()).doesNotContain("ESEQ");
        }
    }

    // Passthrough cases 

    @Test
    void lowersConstInsideMoveDirectly() {
        List<IRStmt> stmts = lowerBody(f.IRMove(f.IRTemp("x"), f.IRConst(42)));
        assertThat(stmts).hasSize(1);
        assertThat(stmts.get(0).toSExp()).contains("CONST 42");
    }

    @Test
    void lowersTempInsideMoveDirectly() {
        List<IRStmt> stmts = lowerBody(f.IRMove(f.IRTemp("x"), f.IRTemp("y")));
        assertThat(stmts).hasSize(1);
        assertThat(stmts.get(0).toSExp()).contains("TEMP x").contains("TEMP y");
    }

    @Test
    void lowersNameInsideMoveDirectly() {
        List<IRStmt> stmts = lowerBody(f.IRMove(f.IRTemp("x"), f.IRName("foo")));
        assertThat(stmts).hasSize(1);
        assertThat(stmts.get(0).toSExp()).contains("NAME foo");
    }

    // IRSeq flattening 

    @Test
    void flattensNestedIRSeq() {
        IRStmt seq = f.IRSeq(
            f.IRSeq(
                f.IRMove(f.IRTemp("a"), f.IRConst(1)),
                f.IRMove(f.IRTemp("b"), f.IRConst(2))),
            f.IRMove(f.IRTemp("c"), f.IRConst(3)));
        List<IRStmt> stmts = lowerBody(seq);
        stmts.forEach(s -> assertThat(s).isNotInstanceOf(IRSeq.class));
        assertThat(stmts).hasSize(3);
    }

    @Test
    void flattensEmptyIRSeq() {
        assertThat(lowerBody(f.IRSeq())).isEmpty();
    }

    // IRESeq elimination 

    @Test
    void eliminatesIRESeqFromBinOp() {
        // MOVE(x, ESEQ(MOVE(t,1), CONST 2) + CONST 3) — ESEQ must be lifted out
        IRESeq eseq = f.IRESeq(f.IRMove(f.IRTemp("t"), f.IRConst(1)), f.IRConst(2));
        IRStmt move = f.IRMove(f.IRTemp("x"), f.IRBinOp(OpType.ADD, eseq, f.IRConst(3)));
        List<IRStmt> stmts = lowerBody(move);
        assertNoESeqOrSeq(stmts);
        String all = stmts.stream().map(IRStmt::toSExp).reduce("", String::concat);
        assertThat(all).contains("CONST 1").contains("CONST 2").contains("CONST 3").contains("ADD");
    }

    @Test
    void eliminatesIRESeqFromMoveSource() {
        IRESeq eseq = f.IRESeq(f.IRMove(f.IRTemp("t"), f.IRConst(99)), f.IRTemp("t"));
        List<IRStmt> stmts = lowerBody(f.IRMove(f.IRTemp("x"), eseq));
        assertNoESeqOrSeq(stmts);
        assertThat(stmts.stream().map(IRStmt::toSExp).reduce("", String::concat))
            .contains("CONST 99");
    }

    // IRBinOp hoisting 

    @Test
    void keepsPureLeftAtomInlineInLoweredBinOp() {
        IRStmt move = f.IRMove(f.IRTemp("x"), f.IRBinOp(OpType.ADD, f.IRConst(1), f.IRConst(2)));
        List<IRStmt> stmts = lowerBody(move);
        assertNoESeqOrSeq(stmts);
        assertThat(stmts).hasSize(1);
        assertThat(normalize(stmts.get(0).toSExp())).contains("(MOVE(TEMPx)(ADD(CONST1)(CONST2)))");
    }

    @Test
    void canonicalizesCommutativeConstLeftToConstRightBeforeLowering() {
        IRStmt move = f.IRMove(f.IRTemp("x"), f.IRBinOp(OpType.MUL, f.IRConst(3), f.IRTemp("n")));
        List<IRStmt> stmts = lowerBody(move);
        assertNoESeqOrSeq(stmts);
        assertThat(stmts).hasSize(1);
        assertThat(normalize(stmts.get(0).toSExp())).contains("(MOVE(TEMPx)(MUL(TEMPn)(CONST3)))");
    }

    @Test
    void stillHoistsNonAtomicLeftOperandToTemp() {
        IRStmt move = f.IRMove(
            f.IRTemp("x"),
            f.IRBinOp(OpType.ADD, f.IRMem(f.IRTemp("base")), f.IRConst(1)));
        List<IRStmt> stmts = lowerBody(move);
        assertNoESeqOrSeq(stmts);
        assertThat(stmts).hasSize(2);
        assertThat(((IRMove) stmts.get(0)).target()).isInstanceOf(IRTemp.class);
        assertThat(stmts.get(1).toSExp()).contains("ADD");
    }

    // IRCall hoisting 

    @Test
    void lowersIRCallInsideMoveToCallStmtAndRV1() {
        List<IRStmt> stmts = lowerBody(f.IRMove(f.IRTemp("x"), f.IRCall(f.IRName("foo"))));
        assertNoESeqOrSeq(stmts);
        String all = stmts.stream().map(IRStmt::toSExp).reduce("", String::concat);
        assertThat(all).contains("CALL_STMT").contains("RV1");
    }

    @Test
    void lowersIRCallWithArgsHoistsEachArgToTemp() {
        List<IRStmt> stmts = lowerBody(
            f.IRExp(f.IRCall(f.IRName("foo"), f.IRConst(1), f.IRConst(2))));
        assertNoESeqOrSeq(stmts);
        assertThat(((IRCallStmt) stmts.getLast()).args()).allMatch(a -> a instanceof IRTemp);
    }

    // IRCallStmt 

    @Test
    void lowersIRCallStmtHoistsArgs() {
        List<IRStmt> stmts = lowerBody(f.IRCallStmt(f.IRName("bar"), 0, List.of(f.IRConst(5))));
        assertThat(stmts).hasSize(2);
        IRCallStmt cs = (IRCallStmt) stmts.getLast();
        assertThat(cs.target()).isInstanceOf(IRName.class);
        assertThat(cs.args()).allMatch(a -> a instanceof IRTemp);
    }

    @Test
    void lowersIRCallStmtNoArgsPassthrough() {
        List<IRStmt> stmts = lowerBody(f.IRCallStmt(f.IRName("bar"), 0, List.of()));
        assertThat(stmts).hasSize(1);
        assertThat(stmts.getLast()).isInstanceOf(IRCallStmt.class);
    }

    // IRReturn 

    @Test
    void lowersEmptyReturnDirectly() {
        List<IRStmt> stmts = lowerBody(f.IRReturn());
        assertThat(((IRReturn) stmts.getLast()).rets()).isEmpty();
    }

    @Test
    void lowersReturnWithOneValueToRV1() {
        List<IRStmt> stmts = lowerBody(f.IRReturn(f.IRConst(7)));
        assertNoESeqOrSeq(stmts);
        IRReturn ret = (IRReturn) stmts.getLast();
        assertThat(ret.rets()).hasSize(1);
        assertThat(ret.rets().get(0).toSExp()).contains("RV1");
    }

    @Test
    void lowersReturnWithTwoValuesToRV1AndRV2() {
        List<IRStmt> stmts = lowerBody(f.IRReturn(f.IRConst(1), f.IRConst(2)));
        assertNoESeqOrSeq(stmts);
        IRReturn ret = (IRReturn) stmts.getLast();
        assertThat(ret.rets()).hasSize(2);
        assertThat(ret.rets().get(0).toSExp()).contains("RV1");
        assertThat(ret.rets().get(1).toSExp()).contains("RV2");
    }

    // IRFuncDecl 

    @Test
    void lowersFuncDeclStartsWithLabel() {
        List<IRStmt> stmts = lowerer.lower(f.IRFuncDecl("_If_p", f.IRReturn()));
        assertThat(stmts.get(0)).isInstanceOf(IRLabel.class);
        assertThat(((IRLabel) stmts.get(0)).name()).isEqualTo("_If_p");
    }

    @Test
    void lowersFuncDeclAddsReturnWhenBodyLacksOne() {
        List<IRStmt> stmts = lowerer.lower(
            f.IRFuncDecl("_If_p", f.IRMove(f.IRTemp("x"), f.IRConst(1))));
        assertThat(stmts.getLast()).isInstanceOf(IRReturn.class);
    }

    @Test
    void lowersFuncDeclDoesNotDoubleReturn() {
        List<IRStmt> stmts = lowerer.lower(f.IRFuncDecl("_If_p",
            f.IRSeq(f.IRMove(f.IRTemp("x"), f.IRConst(1)), f.IRReturn())));
        assertThat(stmts.stream().filter(s -> s instanceof IRReturn).count()).isEqualTo(1);
    }

    // IRCJump 

    @Test
    void lowersCJumpWithSimpleConditionPreserved() {
        List<IRStmt> stmts = lowerBody(f.IRCJump(f.IRConst(1), "t", "f"));
        assertThat(stmts.getLast()).isInstanceOf(IRCJump.class);
    }

    @Test
    void lowersCJumpEliminatesESeqInCondition() {
        IRESeq eseq = f.IRESeq(f.IRMove(f.IRTemp("t"), f.IRConst(1)), f.IRConst(1));
        List<IRStmt> stmts = lowerBody(f.IRCJump(eseq, "t", "f"));
        assertNoESeqOrSeq(stmts);
        assertThat(stmts.getLast()).isInstanceOf(IRCJump.class);
    }

    // IRJump 

    @Test
    void lowersJumpWithSimpleTarget() {
        List<IRStmt> stmts = lowerBody(f.IRJump(f.IRName("lbl")));
        assertThat(stmts.getLast()).isInstanceOf(IRJump.class);
    }

    @Test
    void lowersJumpEliminatesESeqInTarget() {
        IRESeq eseq = f.IRESeq(f.IRMove(f.IRTemp("t"), f.IRConst(1)), f.IRName("lbl"));
        List<IRStmt> stmts = lowerBody(f.IRJump(eseq));
        assertNoESeqOrSeq(stmts);
        assertThat(stmts.getLast()).isInstanceOf(IRJump.class);
    }

    // IRMove with complex MEM destination 

    @Test
    void lowersMoveWithESeqInMemDestHoistAddress() {
        // MOVE(MEM(ESEQ(MOVE(t, NAME(g)), t)), CONST 5)
        // The address has side effects → it must be saved before evaluating the source
        IRESeq addrESeq = f.IRESeq(f.IRMove(f.IRTemp("t"), f.IRName("g")), f.IRTemp("t"));
        List<IRStmt> stmts = lowerBody(f.IRMove(f.IRMem(addrESeq), f.IRConst(5)));
        assertNoESeqOrSeq(stmts);
        assertThat(((IRMem) ((IRMove) stmts.getLast()).target()).expr()).isInstanceOf(IRTemp.class);
    }

    // IRLabel passthrough 

    @Test
    void lowersLabelPassthrough() {
        IRLabel lbl = f.IRLabel("my_label");
        List<IRStmt> stmts = lowerBody(lbl);
        assertThat(stmts).hasSize(1);
        assertThat(stmts.get(0)).isEqualTo(lbl);
    }

    // IRExp 

    @Test
    void lowersIRExpKeepsSideEffectsDiscardsValue() {
        // EXP(ESEQ(MOVE(t,1), CONST 2)) keeps MOVE(t,1), discards CONST 2
        IRESeq eseq = f.IRESeq(f.IRMove(f.IRTemp("t"), f.IRConst(1)), f.IRConst(2));
        List<IRStmt> stmts = lowerBody(f.IRExp(eseq));
        assertNoESeqOrSeq(stmts);
        assertThat(stmts.stream().map(IRStmt::toSExp).reduce("", String::concat))
            .contains("CONST 1");
    }

    // IRMem 

    @Test
    void lowersMoveFromMemAddress() {
        List<IRStmt> stmts = lowerBody(f.IRMove(f.IRTemp("x"), f.IRMem(f.IRConst(100))));
        assertNoESeqOrSeq(stmts);
        assertThat(stmts.getLast().toSExp()).contains("MEM").contains("CONST 100");
    }
}
