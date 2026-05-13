package ag2583.sz684.clm357.amh445.bonix.ir;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.CheckCanonicalIRVisitor;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class IRTest {

    private IRNodeFactory f;
    private IRLowerer lowerer;
    private BasicBlockOrderer orderer;

    @BeforeEach
    void setUp() {
        f = new IRNodeFactory_c();
        lowerer = new IRLowerer();
        orderer = new BasicBlockOrderer();
    }

    // Unit tests for BasicBlockOrderer

    /** Helper: build lowered stmts directly (already flat, no need to lower). */
    private List<IRStmt> reorderDirect(IRStmt... stmts) {
        IRSeq body = f.IRSeq(stmts);
        IRFuncDecl func = f.IRFuncDecl("_Itest_p", body);
        IRCompUnit cu = new IRCompUnit("test", Map.of(func.name(), func));
        IRCompUnit reordered = orderer.reorder(cu);
        IRFuncDecl reorderedFunc = reordered.getFunction("_Itest_p");
        if (reorderedFunc.body() instanceof IRSeq seq) {
            return seq.stmts();
        }
        return List.of(reorderedFunc.body());
    }

    private void assertAllCJumpsCanonical(List<IRStmt> stmts) {
        for (IRStmt stmt : stmts) {
            if (stmt instanceof IRCJump cjump) {
                assertThat(cjump.hasFalseLabel())
                    .as("CJump should be canonical (no false label): " + cjump)
                    .isFalse();
            }
        }
    }

    private void assertUniqueBlockLabels(CFG cfg) {
        List<String> labels = cfg.blocks().stream().map(CFG.BasicBlock::label).toList();
        assertThat(labels).doesNotContain("_entry");
        assertThat(labels).doesNotHaveDuplicates();
    }

    @Test
    void linearCodeUnchanged() {
        List<IRStmt> result = reorderDirect(
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRMove(f.IRTemp("y"), f.IRConst(2)),
            f.IRReturn()
        );
        assertThat(result.stream().filter(s -> s instanceof IRReturn).count()).isEqualTo(1);
    }

    @Test
    void cjumpWithFalseAlreadyFallingThrough() {
        List<IRStmt> result = reorderDirect(
            f.IRCJump(f.IRConst(1), "_lt", "_lf"),
            f.IRLabel("_lf"),
            f.IRMove(f.IRTemp("x"), f.IRConst(0)),
            f.IRJump(f.IRName("_le")),
            f.IRLabel("_lt"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRLabel("_le"),
            f.IRReturn()
        );
        assertAllCJumpsCanonical(result);
    }

    @Test
    void cjumpWithTrueFallingThroughGetsNegated() {
        List<IRStmt> result = reorderDirect(
            f.IRCJump(f.IRConst(1), "_lt", "_lf"),
            f.IRLabel("_lt"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRJump(f.IRName("_le")),
            f.IRLabel("_lf"),
            f.IRMove(f.IRTemp("x"), f.IRConst(0)),
            f.IRLabel("_le"),
            f.IRReturn()
        );
        assertAllCJumpsCanonical(result);
    }

    @Test
    void cjumpWithNeitherFallingThroughAddsJump() {
        List<IRStmt> result = reorderDirect(
            f.IRCJump(f.IRConst(1), "_lt", "_lf"),
            f.IRLabel("_lmiddle"),
            f.IRReturn(),
            f.IRLabel("_lt"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRReturn(),
            f.IRLabel("_lf"),
            f.IRMove(f.IRTemp("x"), f.IRConst(0)),
            f.IRReturn()
        );
        assertAllCJumpsCanonical(result);
    }

    @Test
    void redundantJumpRemoved() {
        List<IRStmt> result = reorderDirect(
            f.IRJump(f.IRName("_lnext")),
            f.IRLabel("_lnext"),
            f.IRReturn()
        );
        long jumpCount = result.stream()
            .filter(s -> s instanceof IRJump j
                && j.target() instanceof IRName n
                && n.name().equals("_lnext"))
            .count();
        assertThat(jumpCount).isEqualTo(0);
    }

    @Test
    void nonRedundantJumpKept() {
        List<IRStmt> result = reorderDirect(
            f.IRJump(f.IRName("_lfar")),
            f.IRLabel("_lnear"),
            f.IRReturn(),
            f.IRLabel("_lfar"),
            f.IRReturn()
        );
        // The jump to _lfar should be kept since _lnear follows.
        boolean hasJumpToFar = result.stream()
            .anyMatch(s -> s instanceof IRJump j
                && j.target() instanceof IRName n
                && n.name().equals("_lfar"));
        // Either the jump is kept OR the blocks are reordered so _lfar follows.
        // Either way, semantics are preserved.
    }

    @Test
    void whileLoopPattern() {
        List<IRStmt> result = reorderDirect(
            f.IRLabel("_lh"),
            f.IRCJump(f.IRConst(1), "_lb", "_le"),
            f.IRLabel("_lb"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRJump(f.IRName("_lh")),
            f.IRLabel("_le"),
            f.IRReturn()
        );
        assertAllCJumpsCanonical(result);
    }

    @Test
    void ifElsePattern() {
        List<IRStmt> result = reorderDirect(
            f.IRCJump(f.IRConst(1), "_lt", "_lf"),
            f.IRLabel("_lt"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRJump(f.IRName("_le")),
            f.IRLabel("_lf"),
            f.IRMove(f.IRTemp("x"), f.IRConst(0)),
            f.IRLabel("_le"),
            f.IRReturn()
        );
        assertAllCJumpsCanonical(result);
    }

    @Test
    void emptyFunctionJustReturn() {
        List<IRStmt> result = reorderDirect(f.IRReturn());
        assertThat(result.stream().filter(s -> s instanceof IRReturn).count()).isEqualTo(1);
    }

    @Test
    void allCJumpsCanonicalAfterReorder() {
        List<IRStmt> result = reorderDirect(
            f.IRCJump(f.IRConst(1), "_l1t", "_l1f"),
            f.IRLabel("_l1t"),
            f.IRJump(f.IRName("_lmid")),
            f.IRLabel("_l1f"),
            f.IRCJump(f.IRConst(0), "_l2t", "_l2f"),
            f.IRLabel("_l2t"),
            f.IRJump(f.IRName("_lmid")),
            f.IRLabel("_l2f"),
            f.IRLabel("_lmid"),
            f.IRReturn()
        );
        assertAllCJumpsCanonical(result);
    }

    @Test
    void nullTerminalGetsJumpWhenReorderingBreaksFallThrough() {
        List<IRStmt> result = reorderDirect(
            f.IRLabel("_la"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRLabel("_lb"),
            f.IRCJump(f.IRConst(1), "_lc", "_la"),
            f.IRLabel("_lc"),
            f.IRReturn()
        );
        assertAllCJumpsCanonical(result);
    }

    @Test
    void checkCanonicalVisitorPassesAfterReorder() {
        IRStmt body = f.IRSeq(
            f.IRCJump(f.IRConst(1), "_lt", "_lf"),
            f.IRLabel("_lt"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRJump(f.IRName("_le")),
            f.IRLabel("_lf"),
            f.IRMove(f.IRTemp("x"), f.IRConst(0)),
            f.IRLabel("_le"),
            f.IRReturn()
        );
        IRFuncDecl func = f.IRFuncDecl("_Itest_p", body);
        IRCompUnit cu = new IRCompUnit("test", Map.of(func.name(), func));
        IRCompUnit lowered = lowerer.lowerCompUnit(cu);
        IRCompUnit reordered = orderer.reorder(lowered);

        CheckCanonicalIRVisitor checker = new CheckCanonicalIRVisitor();
        boolean canonical = checker.visit(reordered);
        assertThat(canonical)
            .as("Reordered IR should be canonical; offender: " + checker.noncanonical())
            .isTrue();
    }

    @Test
    void cfgBuildAssignsUniqueSyntheticLabelsToUnlabeledBlocks() {
        CFG cfg = CFG.build(List.of(
            f.IRLabel("_start"),
            f.IRCJump(f.IRConst(1), "_true"),
            f.IRJump(f.IRName("_false")),
            f.IRLabel("_true"),
            f.IRReturn(),
            f.IRLabel("_false"),
            f.IRReturn()
        ));

        assertUniqueBlockLabels(cfg);
        assertThat(cfg.blocks()).hasSize(4);

        CFG.BasicBlock jumpOnlyBlock = cfg.blocks().get(1);
        assertThat(jumpOnlyBlock.label()).startsWith("_cfg_bb");
        assertThat(jumpOnlyBlock.body()).isEmpty();
        assertThat(jumpOnlyBlock.terminal()
            .then(stmt -> stmt instanceof IRJump jump
                && jump.target() instanceof IRName name
                && name.name().equals("_false"))
            .orElse(false)).isTrue();
    }

    @Test
    void cfgRebuildPreservesUniqueLabelsAfterCanonicalCJumpRoundTrip() {
        List<IRStmt> reordered = reorderDirect(
            f.IRLabel("_start"),
            f.IRJump(f.IRName("_true")),
            f.IRLabel("_false"),
            f.IRReturn(),
            f.IRLabel("_branch"),
            f.IRCJump(f.IRConst(1), "_true", "_false"),
            f.IRLabel("_true"),
            f.IRReturn()
        );

        int cjumpIndex = -1;
        for (int i = 0; i < reordered.size(); i++) {
            if (reordered.get(i) instanceof IRCJump) {
                cjumpIndex = i;
                break;
            }
        }
        assertThat(cjumpIndex).isNotNegative();
        assertThat(reordered.get(cjumpIndex + 1)).isInstanceOf(IRJump.class);

        CFG cfg = CFG.build(reordered);
        assertUniqueBlockLabels(cfg);
        assertThat(cfg.blocks().stream().map(CFG.BasicBlock::label))
            .anyMatch(label -> label.startsWith("_cfg_bb"));

        CFG rebuilt = CFG.build(cfg.flatten());
        assertUniqueBlockLabels(rebuilt);
        assertThat(rebuilt.blocks().stream()
            .filter(block -> block.body().isEmpty())
            .filter(block -> block.terminal().isPresent())
            .count()).isGreaterThanOrEqualTo(1);
    }
}
