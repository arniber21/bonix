package ag2583.sz684.clm357.amh445.bonix.ir;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/// Tests for CFG.toDot() and CFG.BasicBlock.toDot().
///
/// Verifies that a CFG renders as a Graphviz digraph with one node per
/// basic block (label + contents) and a directed edge for every
/// successor relation.
public class CFGToDotTest {

    private IRNodeFactory f;

    @BeforeEach
    void setUp() {
        f = new IRNodeFactory_c();
    }

    @Test
    void singleBlockReturnHasNoEdges() {
        CFG cfg = CFG.build(List.of(
            f.IRLabel("entry"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRReturn()
        ));
        String dot = cfg.toDot();
        assertThat(dot).startsWith("digraph");
        assertThat(dot).contains("entry");
        long edgeCount = dot.lines().filter(l -> l.contains("->")).count();
        assertThat(edgeCount).isEqualTo(0);
    }

    @Test
    void linearTwoBlockFallthroughHasOneEdge() {
        // Block A falls through to block B (no terminal on A).
        CFG cfg = CFG.build(List.of(
            f.IRLabel("A"),
            f.IRMove(f.IRTemp("x"), f.IRConst(1)),
            f.IRLabel("B"),
            f.IRReturn()
        ));
        String dot = cfg.toDot();
        assertThat(dot).contains("A");
        assertThat(dot).contains("B");
        assertThat(dot).contains("\"A\" -> \"B\"");
    }

    @Test
    void cjumpProducesEdgesToBothTargets() {
        // CJump with explicit true/false labels.
        CFG cfg = CFG.build(List.of(
            f.IRLabel("A"),
            f.IRCJump(f.IRTemp("c"), "T", "F"),
            f.IRLabel("T"),
            f.IRReturn(),
            f.IRLabel("F"),
            f.IRReturn()
        ));
        String dot = cfg.toDot();
        assertThat(dot).contains("\"A\" -> \"T\"");
        assertThat(dot).contains("\"A\" -> \"F\"");
        long edgeCount = dot.lines().filter(l -> l.contains("->")).count();
        assertThat(edgeCount).isEqualTo(2);
    }

    @Test
    void jumpProducesSingleEdge() {
        CFG cfg = CFG.build(List.of(
            f.IRLabel("A"),
            f.IRJump(f.IRName("C")),
            f.IRLabel("B"),
            f.IRReturn(),
            f.IRLabel("C"),
            f.IRReturn()
        ));
        String dot = cfg.toDot();
        assertThat(dot).contains("\"A\" -> \"C\"");
        // A should NOT fall through to B since it has an unconditional jump.
        assertThat(dot).doesNotContain("\"A\" -> \"B\"");
    }

    @Test
    void blockToDotShowsLabelAndContents() {
        CFG cfg = CFG.build(List.of(
            f.IRLabel("blk"),
            f.IRMove(f.IRTemp("y"), f.IRConst(99)),
            f.IRReturn()
        ));
        CFG.BasicBlock b = cfg.blocks().get(0);
        String dot = b.toDot();
        assertThat(dot).contains("blk");
        // Contents should mention MOVE and the constant 99.
        assertThat(dot).contains("MOVE");
        assertThat(dot).contains("99");
    }

    @Test
    void cfgOutputIsBalancedBraces() {
        CFG cfg = CFG.build(List.of(
            f.IRLabel("A"),
            f.IRCJump(f.IRTemp("c"), "T", "F"),
            f.IRLabel("T"),
            f.IRReturn(),
            f.IRLabel("F"),
            f.IRReturn()
        ));
        String dot = cfg.toDot();
        long open = dot.chars().filter(ch -> ch == '{').count();
        long close = dot.chars().filter(ch -> ch == '}').count();
        assertThat(open).isEqualTo(close);
    }

    @Test
    void emptyCfgFromReturnOnly() {
        // Edge case: just a return with no preceding label produces a
        // synthetic block. toDot should still emit valid dot.
        CFG cfg = CFG.build(List.of(f.IRReturn()));
        String dot = cfg.toDot();
        assertThat(dot).startsWith("digraph");
        assertThat(dot).endsWith("}\n");
    }
}
