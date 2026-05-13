package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.Operand;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;

import org.junit.jupiter.api.Test;

class MoveSetTest {

    private static Node t(String n) { return Node.of(new Operand.Temp(n)); }
    private static Node r(X86Register x) { return Node.of(x); }
    private static MoveSet.Move mv(Node d, Node s, int idx) {
        return new MoveSet.Move(d, s, idx);
    }

    @Test
    void addMove_initiallyOnWorklist_andLinkedToBothNodes() {
        var ms = new MoveSet();
        var m = mv(t("a"), t("b"), 0);
        ms.addMove(m);
        assertThat(ms.worklistMoves()).contains(m);
        assertThat(ms.movesOf(t("a"))).contains(m);
        assertThat(ms.movesOf(t("b"))).contains(m);
        assertThat(ms.isMoveRelated(t("a"))).isTrue();
        assertThat(ms.isMoveRelated(t("b"))).isTrue();
    }

    @Test
    void selfMove_immediatelyCoalesced_neverWorklist() {
        var ms = new MoveSet();
        var m = mv(t("a"), t("a"), 7);
        ms.addMove(m);
        assertThat(ms.worklistMoves()).doesNotContain(m);
        assertThat(ms.coalescedMoves()).contains(m);
    }

    @Test
    void markConstrained_movesToConstrainedSet() {
        var ms = new MoveSet();
        var m = mv(t("a"), t("b"), 0);
        ms.addMove(m);
        ms.markConstrained(m);
        assertThat(ms.worklistMoves()).doesNotContain(m);
        assertThat(ms.constrainedMoves()).contains(m);
    }

    @Test
    void markFrozen_movesToFrozenSet() {
        var ms = new MoveSet();
        var m = mv(t("a"), t("b"), 0);
        ms.addMove(m);
        ms.markFrozen(m);
        assertThat(ms.frozenMoves()).contains(m);
        assertThat(ms.worklistMoves()).doesNotContain(m);
        // After freezing, the node should no longer be move-related via this move.
        assertThat(ms.isMoveRelated(t("a"))).isFalse();
    }

    @Test
    void enableMove_returnsActiveMoveToWorklist() {
        var ms = new MoveSet();
        var m = mv(t("a"), t("b"), 0);
        ms.addMove(m);
        ms.markActive(m);
        assertThat(ms.activeMoves()).contains(m);
        assertThat(ms.worklistMoves()).doesNotContain(m);

        ms.enableMove(m);
        assertThat(ms.worklistMoves()).contains(m);
        assertThat(ms.activeMoves()).doesNotContain(m);
    }

    @Test
    void enableMove_onNonActiveMove_isNoOp() {
        var ms = new MoveSet();
        var m = mv(t("a"), t("b"), 0);
        ms.addMove(m);
        // m is on worklist, not active. enableMove shouldn't add a duplicate.
        ms.enableMove(m);
        assertThat(ms.worklistMoves()).hasSize(1);
    }

    @Test
    void physRegMoveCandidate_isStillCoalesceable() {
        var ms = new MoveSet();
        var m = mv(t("a"), r(X86Register.RAX), 3);
        ms.addMove(m);
        assertThat(ms.movesOf(r(X86Register.RAX))).contains(m);
        assertThat(ms.movesOf(t("a"))).contains(m);
    }
}
