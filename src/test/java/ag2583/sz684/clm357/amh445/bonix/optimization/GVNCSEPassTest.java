package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GVNCSEPassTest {

    private final IRNodeFactory f = new IRNodeFactory_c();
    private final GVNCSEPass pass = new GVNCSEPass();

    private PassResult<SsaFunction> runPass(SsaFunction function) {
        return pass.run(function, new AnalysisManager<>(function));
    }

    private SsaFunction function(Object... parts) {
        String prefix = "test_bb";
        List<IRStmt> stmts = new ArrayList<>();
        for (Object part : parts) {
            if (part instanceof String label) {
                stmts.add(f.IRLabel(label));
            } else {
                stmts.add((IRStmt) part);
            }
        }
        return new SsaFunction("test", prefix,
            CFG.build(stmts, prefix));
    }

    @Test
    void replacesRedundantArithmeticInSameBlock() {
        // x = a + b ; y = a + b ; return y  →  y becomes a reference to x
        SsaFunction fn = function(
            "entry",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRMove(f.IRTemp("y"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRReturn(f.IRTemp("y"))
        );
        var result = runPass(fn);
        assertThat(result.changed()).isTrue();
        var entry = result.result().cfg().labelToBlock().get("entry");
        // Second move's source should now be IRTemp("x")
        IRStmt second = entry.body().get(1);
        assertThat(second).isInstanceOf(IRMove.class);
        IRMove mv = (IRMove) second;
        assertThat(mv.source()).isEqualTo(new IRTemp("x"));
    }

    @Test
    void doesNotReplaceIfDefDoesNotDominate() {
        // entry → t/f branches → join. Defining x = a + b only on t-branch
        // must not flow to a use in f-branch (no domination).
        SsaFunction fn = function(
            "entry",
            f.IRCJump(f.IRTemp("c"), "t", "f"),
            "t",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRJump(f.IRName("join")),
            "f",
            f.IRMove(f.IRTemp("y"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRJump(f.IRName("join")),
            "join",
            f.IRReturn()
        );
        var result = runPass(fn);
        // The "f" block's add must remain — neither dominates the other.
        var fBlock = result.result().cfg().labelToBlock().get("f");
        IRMove mv = (IRMove) fBlock.body().get(0);
        assertThat(mv.source()).isInstanceOf(IRBinOp.class);
    }

    @Test
    void replacesAcrossDominatingBlock() {
        // entry: x = a + b ; jmp join.  join: y = a + b ; return y
        // entry dominates join, so y = a + b → y = x.
        SsaFunction fn = function(
            "entry",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRJump(f.IRName("join")),
            "join",
            f.IRMove(f.IRTemp("y"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRReturn(f.IRTemp("y"))
        );
        var result = runPass(fn);
        assertThat(result.changed()).isTrue();
        var join = result.result().cfg().labelToBlock().get("join");
        IRMove mv = (IRMove) join.body().get(0);
        assertThat(mv.source()).isEqualTo(new IRTemp("x"));
    }

    @Test
    void doesNotReplaceCalls() {
        // Calls are not pure scalar expressions — they shouldn't be CSE'd.
        SsaFunction fn = function(
            "entry",
            f.IRCallStmt(f.IRName("foo"), 0, List.of()),
            f.IRCallStmt(f.IRName("foo"), 0, List.of()),
            f.IRReturn()
        );
        var result = runPass(fn);
        assertThat(result.changed()).isFalse();
    }

    @Test
    void unchangedWhenNoRedundancy() {
        SsaFunction fn = function(
            "entry",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRMove(f.IRTemp("y"),
                f.IRBinOp(OpType.SUB, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRReturn()
        );
        var result = runPass(fn);
        assertThat(result.changed()).isFalse();
    }

    @Test
    void replacesNestedSubexpression() {
        // x = a + b ; y = (a + b) * c → y = x * c
        SsaFunction fn = function(
            "entry",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRMove(f.IRTemp("y"),
                f.IRBinOp(OpType.MUL,
                    f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b")),
                    f.IRTemp("c"))),
            f.IRReturn()
        );
        var result = runPass(fn);
        assertThat(result.changed()).isTrue();
        IRMove second = (IRMove) result.result().cfg().labelToBlock()
            .get("entry").body().get(1);
        IRBinOp mul = (IRBinOp) second.source();
        assertThat(mul.left()).isEqualTo(new IRTemp("x"));
    }

    @Test
    void siblingDomTreeNodesDoNotShareDefs() {
        // entry → branchA / branchB. Both compute a + b.
        // Neither dominates the other; both should keep the computation.
        SsaFunction fn = function(
            "entry",
            f.IRCJump(f.IRTemp("c"), "A", "B"),
            "A",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRReturn(),
            "B",
            f.IRMove(f.IRTemp("y"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRReturn()
        );
        var result = runPass(fn);
        // A is processed first (DFS); when we backtrack and visit B, x's
        // definition must NOT be visible.
        IRMove mvB = (IRMove) result.result().cfg()
            .labelToBlock().get("B").body().get(0);
        assertThat(mvB.source()).isInstanceOf(IRBinOp.class);
    }

    @Test
    void emptyFunctionUnchanged() {
        SsaFunction fn = function("entry", f.IRReturn());
        var result = runPass(fn);
        assertThat(result.changed()).isFalse();
    }
}
