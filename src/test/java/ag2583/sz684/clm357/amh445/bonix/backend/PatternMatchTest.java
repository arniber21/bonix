package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import org.junit.jupiter.api.Test;

import java.util.List;

class PatternMatchTest {

    private static <T> T unwrap(Maybe<T> m) {
        assertThat(m.isPresent()).isTrue();
        return m.orElse(null);
    }

    // ── Any ─────────────────────────────────────────────────────────

    @Test
    void anyMatchesAnyExpr() {
        var result = Pattern.match(new Pattern.Any(), new IRConst(5));
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).containsExactly(new IRConst(5));
    }

    @Test
    void anyRejectsStmt() {
        var result = Pattern.match(new Pattern.Any(), new IRLabel("x"));
        assertThat(result.isPresent()).isFalse();
    }

    // ── MatchConst ──────────────────────────────────────────────────

    @Test
    void matchConstAccepts() {
        var result = Pattern.match(new Pattern.MatchConst(), new IRConst(42));
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).isEmpty();
    }

    @Test
    void matchConstRejects() {
        var result = Pattern.match(new Pattern.MatchConst(), new IRTemp("x"));
        assertThat(result.isPresent()).isFalse();
    }

    // ── MatchConstWhere ─────────────────────────────────────────────

    @Test
    void matchConstWhereAccepts() {
        var pat = new Pattern.MatchConstWhere(
                v -> v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE, "fits i32");
        var result = Pattern.match(pat, new IRConst(42));
        assertThat(result.isPresent()).isTrue();
    }

    @Test
    void matchConstWhereRejects() {
        var pat = new Pattern.MatchConstWhere(
                v -> v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE, "fits i32");
        var result = Pattern.match(pat, new IRConst(Long.MAX_VALUE));
        assertThat(result.isPresent()).isFalse();
    }

    // ── MatchTemp ───────────────────────────────────────────────────

    @Test
    void matchTempAccepts() {
        var result = Pattern.match(new Pattern.MatchTemp(), new IRTemp("x"));
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).isEmpty();
    }

    @Test
    void matchTempRejects() {
        var result = Pattern.match(new Pattern.MatchTemp(), new IRConst(1));
        assertThat(result.isPresent()).isFalse();
    }

    // ── MatchName ───────────────────────────────────────────────────

    @Test
    void matchNameAccepts() {
        var result = Pattern.match(new Pattern.MatchName(), new IRName("_f"));
        assertThat(result.isPresent()).isTrue();
    }

    @Test
    void matchNameRejects() {
        var result = Pattern.match(new Pattern.MatchName(), new IRConst(0));
        assertThat(result.isPresent()).isFalse();
    }

    // ── MatchBinOp ──────────────────────────────────────────────────

    @Test
    void matchBinOpAcceptsWithHoles() {
        var pat = new Pattern.MatchBinOp(OpType.ADD, new Pattern.Any(), new Pattern.Any());
        var node = new IRBinOp(OpType.ADD, new IRConst(1), new IRTemp("x"));
        var result = Pattern.match(pat, node);
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).containsExactly(new IRConst(1), new IRTemp("x"));
    }

    @Test
    void matchBinOpRejectsWrongOp() {
        var pat = new Pattern.MatchBinOp(OpType.ADD, new Pattern.Any(), new Pattern.Any());
        var node = new IRBinOp(OpType.SUB, new IRConst(1), new IRConst(2));
        var result = Pattern.match(pat, node);
        assertThat(result.isPresent()).isFalse();
    }

    // ── MatchMem ────────────────────────────────────────────────────

    @Test
    void matchMemAcceptsWithHole() {
        var pat = new Pattern.MatchMem(new Pattern.Any());
        var node = new IRMem(new IRTemp("x"));
        var result = Pattern.match(pat, node);
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).containsExactly(new IRTemp("x"));
    }

    // ── MatchMove ───────────────────────────────────────────────────

    @Test
    void matchMoveAccepts() {
        var pat = new Pattern.MatchMove(new Pattern.MatchTemp(), new Pattern.Any());
        var node = new IRMove(new IRTemp("dst"), new IRConst(7));
        var result = Pattern.match(pat, node);
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).containsExactly(new IRConst(7));
    }

    // ── MatchCJump ──────────────────────────────────────────────────

    @Test
    void matchCJumpAccepts() {
        var pat = new Pattern.MatchCJump(new Pattern.Any());
        var node = new IRCJump(new IRTemp("flag"), "lt", "lf");
        var result = Pattern.match(pat, node);
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).containsExactly(new IRTemp("flag"));
    }

    // ── MatchJump ───────────────────────────────────────────────────

    @Test
    void matchJumpAccepts() {
        var pat = new Pattern.MatchJump(new Pattern.MatchName());
        var node = new IRJump(new IRName("l"));
        var result = Pattern.match(pat, node);
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).isEmpty();
    }

    // ── MatchLabel ──────────────────────────────────────────────────

    @Test
    void matchLabelAccepts() {
        var result = Pattern.match(new Pattern.MatchLabel(), new IRLabel("foo"));
        assertThat(result.isPresent()).isTrue();
    }

    @Test
    void matchLabelRejects() {
        var result = Pattern.match(new Pattern.MatchLabel(), new IRConst(0));
        assertThat(result.isPresent()).isFalse();
    }

    // ── MatchExp ────────────────────────────────────────────────────

    @Test
    void matchExpAccepts() {
        var pat = new Pattern.MatchExp(new Pattern.Any());
        var node = new IRExp(new IRConst(0));
        var result = Pattern.match(pat, node);
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).containsExactly(new IRConst(0));
    }

    // ── Nested patterns ─────────────────────────────────────────────

    @Test
    void nestedPatternCollectsHolesLeftToRight() {
        var pat = new Pattern.MatchBinOp(OpType.ADD,
                new Pattern.MatchBinOp(OpType.MUL, new Pattern.Any(), new Pattern.Any()),
                new Pattern.Any());
        var node = new IRBinOp(OpType.ADD,
                new IRBinOp(OpType.MUL, new IRConst(2), new IRConst(3)),
                new IRConst(4));
        var result = Pattern.match(pat, node);
        assertThat(result.isPresent()).isTrue();
        assertThat(unwrap(result)).containsExactly(
                new IRConst(2), new IRConst(3), new IRConst(4));
    }

    // ── MatchCallStmt / MatchReturn ─────────────────────────────────

    @Test
    void matchCallStmtAccepts() {
        var pat = new Pattern.MatchCallStmt(new Pattern.MatchName());
        var node = new IRCallStmt(new IRName("_f"), 1, List.of(new IRConst(1)));
        var result = Pattern.match(pat, node);
        assertThat(result.isPresent()).isTrue();
    }

    @Test
    void matchReturnAccepts() {
        var result = Pattern.match(new Pattern.MatchReturn(), new IRReturn(List.of()));
        assertThat(result.isPresent()).isTrue();
    }
}
