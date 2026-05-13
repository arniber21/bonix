package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LICMPassTest {

    private final IRNodeFactory f = new IRNodeFactory_c();
    private final LICMPass pass = new LICMPass();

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
        return new SsaFunction("test", prefix, CFG.build(stmts, prefix));
    }

    @Test
    void hoistsInvariantArithIntoPreheader() {
        // preheader: jmp header
        // header: x = a + b ; cjump c, body, exit
        // body: jmp header
        // exit: return
        SsaFunction fn = function(
            "preheader",
            f.IRJump(f.IRName("header")),
            "header",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRCJump(f.IRTemp("c"), "body", "exit"),
            "body",
            f.IRJump(f.IRName("header")),
            "exit",
            f.IRReturn()
        );
        var result = runPass(fn);
        assertThat(result.changed()).isTrue();
        var preheader = result.result().cfg()
            .labelToBlock().get("preheader");
        assertThat(preheader.body()).hasSize(1); // the hoisted move
    }

    @Test
    void doesNotHoistDivisionWithLoopInvariantOperands() {
        // Division could trap; weak version refuses to hoist DIV/MOD.
        SsaFunction fn = function(
            "preheader",
            f.IRJump(f.IRName("header")),
            "header",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.DIV, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRCJump(f.IRTemp("c"), "body", "exit"),
            "body",
            f.IRJump(f.IRName("header")),
            "exit",
            f.IRReturn()
        );
        var result = runPass(fn);
        assertThat(result.changed()).isFalse();
    }

    @Test
    void doesNotHoistDependentOnLoopVariableDef() {
        SsaFunction fn = function(
            "preheader",
            f.IRJump(f.IRName("header")),
            "header",
            f.IRMove(f.IRTemp("i"),
                f.IRBinOp(OpType.ADD, f.IRTemp("i"), f.IRConst(1))),
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.MUL, f.IRTemp("i"), f.IRConst(2))),
            f.IRCJump(f.IRTemp("c"), "body", "exit"),
            "body",
            f.IRJump(f.IRName("header")),
            "exit",
            f.IRReturn()
        );
        var result = runPass(fn);
        // x depends on i, which is loop-defined → not hoistable.
        // i depends on i (self) → not hoistable.
        assertThat(result.changed()).isFalse();
    }

    @Test
    void noPreheaderMeansNoHoist() {
        // Header has two outside predecessors → no unique preheader.
        SsaFunction fn = function(
            "entry",
            f.IRCJump(f.IRTemp("c"), "predA", "predB"),
            "predA",
            f.IRJump(f.IRName("header")),
            "predB",
            f.IRJump(f.IRName("header")),
            "header",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRCJump(f.IRTemp("c"), "body", "exit"),
            "body",
            f.IRJump(f.IRName("header")),
            "exit",
            f.IRReturn()
        );
        var result = runPass(fn);
        assertThat(result.changed()).isFalse();
    }

    @Test
    void noLoopsLeavesFunctionAlone() {
        SsaFunction fn = function(
            "entry",
            f.IRMove(f.IRTemp("x"),
                f.IRBinOp(OpType.ADD, f.IRTemp("a"), f.IRTemp("b"))),
            f.IRReturn()
        );
        var result = runPass(fn);
        assertThat(result.changed()).isFalse();
    }

    @Test
    void doesNotHoistMemoryWrites() {
        // Stores write mutable state; never safe to hoist.
        SsaFunction fn = function(
            "preheader",
            f.IRJump(f.IRName("header")),
            "header",
            f.IRMove(f.IRMem(f.IRTemp("addr")), f.IRConst(42)),
            f.IRCJump(f.IRTemp("c"), "body", "exit"),
            "body",
            f.IRJump(f.IRName("header")),
            "exit",
            f.IRReturn()
        );
        var result = runPass(fn);
        assertThat(result.changed()).isFalse();
    }
}
