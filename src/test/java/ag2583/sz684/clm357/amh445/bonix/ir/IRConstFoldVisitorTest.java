package ag2583.sz684.clm357.amh445.bonix.ir;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.IRConstFoldVisitor;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.CheckConstFoldedIRVisitor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class IRConstFoldVisitorTest {

    IRConstFoldVisitor visitor;
    IRNodeFactory inf;

    @BeforeEach
    void setUp() {
        inf = new IRNodeFactory_c();
        visitor = new IRConstFoldVisitor(inf);
    }

    static IRConst c(long v) {
        return new IRConst(v);
    }

    static IRTemp t(String name) {
        return new IRTemp(name);
    }

    static IRBinOp binop(OpType op, IRNode.IRExpr left, IRNode.IRExpr right) {
        return new IRBinOp(op, left, right);
    }

    IRNode fold(IRNode n) {
        return visitor.visit(n);
    }

    @Nested
    class ArithmeticFolding {

        @Test
        void foldAdd() {
            assertThat(fold(binop(OpType.ADD, c(3), c(4)))).isEqualTo(c(7));
        }

        @Test
        void foldSub() {
            assertThat(fold(binop(OpType.SUB, c(10), c(3)))).isEqualTo(c(7));
        }

        @Test
        void foldMul() {
            assertThat(fold(binop(OpType.MUL, c(3), c(4)))).isEqualTo(c(12));
        }

        @Test
        void foldDiv() {
            assertThat(fold(binop(OpType.DIV, c(10), c(3)))).isEqualTo(c(3));
        }

        @Test
        void foldMod() {
            assertThat(fold(binop(OpType.MOD, c(10), c(3)))).isEqualTo(c(1));
        }

        @Test
        void foldHMul() {
            long expected = Math.multiplyHigh(Long.MAX_VALUE, 2);
            assertThat(
                fold(binop(OpType.HMUL, c(Long.MAX_VALUE), c(2)))).isEqualTo(
                c(expected));
        }

        @Test
        void foldNested() {
            // (3 + 4) * 2 = 14
            var inner = binop(OpType.ADD, c(3), c(4));
            var outer = binop(OpType.MUL, inner, c(2));
            assertThat(fold(outer)).isEqualTo(c(14));
        }

        @Test
        void foldDeeplyNested() {
            // ((2 + 3) * (4 - 1)) / (10 mod 4) = (5 * 3) / 2 = 15 / 2 = 7
            var left = binop(OpType.MUL,
                binop(OpType.ADD, c(2), c(3)),
                binop(OpType.SUB, c(4), c(1)));
            var right = binop(OpType.MOD, c(10), c(4));
            var expr = binop(OpType.DIV, left, right);
            assertThat(fold(expr)).isEqualTo(c(7));
        }
    }

    @Nested
    class DivisionByZero {

        @Test
        void divByZeroNotFolded() {
            var expr = binop(OpType.DIV, c(10), c(0));
            assertThat(fold(expr)).isInstanceOf(IRBinOp.class);
        }

        @Test
        void modByZeroNotFolded() {
            var expr = binop(OpType.MOD, c(10), c(0));
            assertThat(fold(expr)).isInstanceOf(IRBinOp.class);
        }
    }

    @Nested
    class BitwiseFolding {

        @Test
        void foldAnd() {
            assertThat(fold(binop(OpType.AND, c(0b1100), c(0b1010)))).isEqualTo(
                c(0b1000));
        }

        @Test
        void foldOr() {
            assertThat(fold(binop(OpType.OR, c(0b1100), c(0b1010)))).isEqualTo(
                c(0b1110));
        }

        @Test
        void foldXor() {
            assertThat(fold(binop(OpType.XOR, c(0b1100), c(0b1010)))).isEqualTo(
                c(0b0110));
        }

        @Test
        void foldLShift() {
            assertThat(fold(binop(OpType.LSHIFT, c(1), c(3)))).isEqualTo(c(8));
        }

        @Test
        void foldRShift() {
            // logical right shift: unsigned
            assertThat(fold(binop(OpType.RSHIFT, c(-1L), c(1)))).isEqualTo(
                c(-1L >>> 1));
        }

        @Test
        void foldARShift() {
            // arithmetic right shift: sign-extending
            assertThat(fold(binop(OpType.ARSHIFT, c(-8L), c(2)))).isEqualTo(
                c(-2L));
        }
    }

    @Nested
    class ComparisonFolding {

        @Test
        void foldEqTrue() {
            assertThat(fold(binop(OpType.EQ, c(5), c(5)))).isEqualTo(c(1));
        }

        @Test
        void foldEqFalse() {
            assertThat(fold(binop(OpType.EQ, c(5), c(6)))).isEqualTo(c(0));
        }

        @Test
        void foldNeq() {
            assertThat(fold(binop(OpType.NEQ, c(5), c(6)))).isEqualTo(c(1));
        }

        @Test
        void foldNeqFalse() {
            assertThat(fold(binop(OpType.NEQ, c(5), c(5)))).isEqualTo(c(0));
        }

        @Test
        void foldLt() {
            assertThat(fold(binop(OpType.LT, c(3), c(4)))).isEqualTo(c(1));
        }

        @Test
        void foldLtFalse() {
            assertThat(fold(binop(OpType.LT, c(4), c(3)))).isEqualTo(c(0));
        }

        @Test
        void foldGt() {
            assertThat(fold(binop(OpType.GT, c(10), c(5)))).isEqualTo(c(1));
        }

        @Test
        void foldGtFalse() {
            assertThat(fold(binop(OpType.GT, c(3), c(5)))).isEqualTo(c(0));
        }

        @Test
        void foldLeq() {
            assertThat(fold(binop(OpType.LEQ, c(4), c(4)))).isEqualTo(c(1));
        }

        @Test
        void foldLeqFalse() {
            assertThat(fold(binop(OpType.LEQ, c(5), c(4)))).isEqualTo(c(0));
        }

        @Test
        void foldGeq() {
            assertThat(fold(binop(OpType.GEQ, c(5), c(3)))).isEqualTo(c(1));
        }

        @Test
        void foldGeqFalse() {
            assertThat(fold(binop(OpType.GEQ, c(3), c(5)))).isEqualTo(c(0));
        }

        @Test
        void foldUlt() {
            // unsigned: large positive value treated as unsigned
            assertThat(fold(binop(OpType.ULT, c(1), c(2)))).isEqualTo(c(1));
        }

        @Test
        void foldUltNegativeValues() {
            // -1 as unsigned is larger than 1
            assertThat(fold(binop(OpType.ULT, c(1), c(-1L)))).isEqualTo(c(1));
        }

        @Test
        void foldUltFalse() {
            assertThat(fold(binop(OpType.ULT, c(-1L), c(1)))).isEqualTo(c(0));
        }
    }

    @Nested
    class NonConstantExpressions {

        @Test
        void tempNotFolded() {
            assertThat(fold(t("x"))).isEqualTo(t("x"));
        }

        @Test
        void mixedConstAndTempNotFolded() {
            var expr = binop(OpType.ADD, t("x"), c(3));
            assertThat(fold(expr)).isInstanceOf(IRBinOp.class);
        }

        @Test
        void partialFoldInNestedExpr() {
            // x + (3 + 4) -> x + 7
            var inner = binop(OpType.ADD, c(3), c(4));
            var outer = binop(OpType.ADD, t("x"), inner);
            IRNode result = fold(outer);
            assertThat(result).isInstanceOf(IRBinOp.class);
            var binOp = (IRBinOp) result;
            assertThat(binOp.right()).isEqualTo(c(7));
            assertThat(binOp.left()).isEqualTo(t("x"));
        }
    }

    @Nested
    class CJumpFolding {

        @Test
        void cjumpTrueCondJumpsToTrueLabel() {
            var cj = new IRCJump(c(1), "then", "else");
            IRNode result = fold(cj);
            assertThat(result).isInstanceOf(IRJump.class);
            var jump = (IRJump) result;
            assertThat(jump.target()).isEqualTo(new IRName("then"));
        }

        @Test
        void cjumpFalseCondJumpsToFalseLabel() {
            var cj = new IRCJump(c(0), "then", "else");
            IRNode result = fold(cj);
            assertThat(result).isInstanceOf(IRJump.class);
            var jump = (IRJump) result;
            assertThat(jump.target()).isEqualTo(new IRName("else"));
        }

        @Test
        void cjumpFalseCondWithNoFalseLabelBecomesEmptySeq() {
            // false branch is fall-through (no false label)
            var cj = new IRCJump(c(0), "then");
            IRNode result = fold(cj);
            assertThat(result).isInstanceOf(IRSeq.class);
            var seq = (IRSeq) result;
            assertThat(seq.stmts()).isEmpty();
        }

        @Test
        void cjumpNonConstCondNotFolded() {
            var cj = new IRCJump(t("x"), "then", "else");
            assertThat(fold(cj)).isInstanceOf(IRCJump.class);
        }
    }

    @Nested
    class CheckConstFoldedVerification {

        @Test
        void foldedTreePassesChecker() {
            // Build a tree with foldable nodes, fold it, verify checker is satisfied
            var tree = binop(OpType.ADD, binop(OpType.MUL, c(3), c(4)), c(2));
            IRNode folded = fold(tree);
            var checker = new CheckConstFoldedIRVisitor();
            checker.visit(folded);
            assertThat(checker.unfolded()).isNull();
        }

        @Test
        void unfoldedTreeFailsChecker() {
            // A raw binop of two consts without folding should fail
            var tree = binop(OpType.ADD, c(1), c(2));
            var checker = new CheckConstFoldedIRVisitor();
            checker.visit(tree);
            assertThat(checker.unfolded()).isNotNull();
        }
    }
}
