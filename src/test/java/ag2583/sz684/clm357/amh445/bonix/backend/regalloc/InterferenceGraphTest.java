package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;

import org.junit.jupiter.api.Test;

class InterferenceGraphTest {

    private static Node t(String n) { return Node.of(new Operand.Temp(n)); }
    private static Node r(X86Register x) { return Node.of(x); }

    @Test
    void addEdge_isUndirectedAndIdempotent() {
        var g = new InterferenceGraph();
        g.addEdge(t("a"), t("b"));
        g.addEdge(t("a"), t("b")); // duplicate — should not double-count
        assertThat(g.degree(t("a"))).isEqualTo(1);
        assertThat(g.degree(t("b"))).isEqualTo(1);
        assertThat(g.neighbors(t("a"))).containsExactly(t("b"));
        assertThat(g.neighbors(t("b"))).containsExactly(t("a"));
        assertThat(g.interferes(t("a"), t("b"))).isTrue();
        assertThat(g.interferes(t("b"), t("a"))).isTrue();
    }

    @Test
    void selfEdges_areNoOps() {
        var g = new InterferenceGraph();
        g.addEdge(t("a"), t("a"));
        assertThat(g.degree(t("a"))).isEqualTo(0);
        assertThat(g.interferes(t("a"), t("a"))).isFalse();
    }

    @Test
    void removeNode_decrementsNeighborDegrees_andReturnsSavedSet() {
        var g = new InterferenceGraph();
        g.addEdge(t("a"), t("b"));
        g.addEdge(t("a"), t("c"));
        g.addEdge(t("b"), t("c"));

        var saved = g.removeNode(t("a"));
        assertThat(saved.isPresent()).isTrue();
        assertThat(saved.iterator().next()).containsExactlyInAnyOrder(t("b"), t("c"));
        assertThat(g.nodes()).doesNotContain(t("a"));
        assertThat(g.degree(t("b"))).isEqualTo(1); // only c left
        assertThat(g.degree(t("c"))).isEqualTo(1);
    }

    @Test
    void removeNode_onAbsentNode_returnsNoneAndDoesNotMutate() {
        var g = new InterferenceGraph();
        g.addEdge(t("a"), t("b"));
        var result = g.removeNode(t("nonexistent"));
        assertThat(result.isPresent()).isFalse();
        assertThat(g.degree(t("a"))).isEqualTo(1);
    }

    @Test
    void coalesce_unionsNeighbors_andRecordsAlias() {
        var g = new InterferenceGraph();
        g.addEdge(t("a"), t("x"));
        g.addEdge(t("a"), t("y"));
        g.addEdge(t("b"), t("y"));
        g.addEdge(t("b"), t("z"));

        g.coalesce(t("a"), t("b"));

        // a now has all of {x, y, z}; b is removed.
        assertThat(g.nodes()).doesNotContain(t("b"));
        assertThat(g.neighbors(t("a")))
                .containsExactlyInAnyOrder(t("x"), t("y"), t("z"));
        assertThat(g.alias(t("b"))).isEqualTo(t("a"));
        assertThat(g.alias(t("a"))).isEqualTo(t("a"));
    }

    @Test
    void buildAddsPairwiseEdgesAmongPhysicalRegs() {
        // No instructions; just checking that the build seeds phys-reg
        // interference correctly.
        var cfg = RegAllocConfig.of(2, java.util.List.of(X86Register.RAX, X86Register.RBX));
        var live = new LiveSets(java.util.List.of(), java.util.List.of());
        var g = InterferenceGraph.build(java.util.List.of(), live, cfg);
        assertThat(g.interferes(r(X86Register.RAX), r(X86Register.RBX))).isTrue();
    }

    @Test
    void isEmpty_trueAfterRemovingAllNodes() {
        var g = new InterferenceGraph();
        g.addNode(t("a"));
        g.addNode(t("b"));
        assertThat(g.isEmpty()).isFalse();
        g.removeNode(t("a"));
        g.removeNode(t("b"));
        assertThat(g.isEmpty()).isTrue();
    }

    @Test
    void buildAddsCallerSavedInterferenceAtCallSites() {
        // mov t1, 5
        // call f          (clobbers caller-saved: includes RAX in our toy config)
        // mov rax, t1     (t1 used after call -> interferes with caller-saved)
        var insns = java.util.List.<ag2583.sz684.clm357.amh445.bonix.backend.Instruction>of(
                new ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Mov(
                        new Operand.Temp("t1"),
                        new Operand.Imm(5)),
                new ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Jump(
                        ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode.CALL,
                        new Operand.Label("f"),
                        java.util.List.of()),
                new ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Mov(
                        new Operand.Reg(X86Register.RAX),
                        new Operand.Temp("t1")));
        var live = AsmLiveness.analyze(insns);
        var cfg = RegAllocConfig.of(2, java.util.List.of(X86Register.RAX, X86Register.RBX));
        var g = InterferenceGraph.build(insns, live, cfg);
        // t1 is live across the call → must interfere with every caller-saved reg.
        for (X86Register cs : cfg.callerSaved()) {
            assertThat(g.interferes(t("t1"), r(cs)))
                    .as("t1 should interfere with caller-saved %s", cs)
                    .isTrue();
        }
    }

    @Test
    void mergedSignificantDegree_zeroWhenNoHighDegreeNeighbors() {
        var g = new InterferenceGraph();
        g.addEdge(t("a"), t("x"));
        g.addEdge(t("b"), t("x"));
        // x has degree 2; with K = 5 it's not significant.
        assertThat(g.mergedSignificantDegree(t("a"), t("b"), 5)).isEqualTo(0);
        // With K = 2 it IS significant.
        assertThat(g.mergedSignificantDegree(t("a"), t("b"), 2)).isEqualTo(1);
    }
}
