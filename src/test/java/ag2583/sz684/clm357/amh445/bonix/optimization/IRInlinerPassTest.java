package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRLabel;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IRInlinerPassTest {

    // --- Builders ------------------------------------------------------------

    private static IRTemp t(String name) {
        return new IRTemp(name);
    }

    private static IRConst c(long v) {
        return new IRConst(v);
    }

    private static IRName n(String name) {
        return new IRName(name);
    }

    private static IRMove move(IRTemp dst, ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr src) {
        return new IRMove(dst, src);
    }

    private static IRSeq seq(IRStmt... stmts) {
        return new IRSeq(List.of(stmts));
    }

    private static IRCallStmt call(String callee, long nReturns,
        ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr... args) {
        return new IRCallStmt(n(callee), nReturns, List.of(args));
    }

    private static IRReturn ret(ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr... vals) {
        return new IRReturn(List.of(vals));
    }

    private static IRFuncDecl func(String name, IRStmt body) {
        return new IRFuncDecl(name, body);
    }

    private static IRCompUnit unit(IRFuncDecl... funcs) {
        Map<String, IRFuncDecl> map = new java.util.LinkedHashMap<>();
        for (IRFuncDecl f : funcs) {
            map.put(f.name(), f);
        }
        return new IRCompUnit("test", map);
    }

    private static PassResult<IRCompUnit> runPass(IRCompUnit module) {
        IRInlinerPass pass = new IRInlinerPass();
        return pass.run(module, new AnalysisManager<>(module));
    }

    // --- Helper: collect all IRCallStmt callee names in a module ------------

    private static List<String> calleesInBody(IRStmt stmt) {
        List<String> out = new ArrayList<>();
        collectCalleeNames(stmt, out);
        return out;
    }

    private static void collectCalleeNames(IRStmt stmt, List<String> out) {
        switch (stmt) {
            case IRSeq(List<IRStmt> stmts) ->
                stmts.forEach(s -> collectCalleeNames(s, out));
            case IRCallStmt(ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr target,
                long _, List<ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr> _) -> {
                if (target instanceof IRName(String name)) {
                    out.add(name);
                }
            }
            default -> {}
        }
    }

    private static boolean containsLabel(IRStmt stmt, String label) {
        return switch (stmt) {
            case IRSeq(List<IRStmt> stmts) ->
                stmts.stream().anyMatch(s -> containsLabel(s, label));
            case IRLabel(String name) -> name.equals(label);
            default -> false;
        };
    }

    private static boolean containsTemp(IRStmt stmt, String prefix) {
        return switch (stmt) {
            case IRSeq(List<IRStmt> stmts) ->
                stmts.stream().anyMatch(s -> containsTemp(s, prefix));
            case IRMove(ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr tgt,
                ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr src) ->
                containsTempExpr(tgt, prefix) || containsTempExpr(src, prefix);
            case IRReturn(List<ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr> vals) ->
                vals.stream().anyMatch(v -> containsTempExpr(v, prefix));
            default -> false;
        };
    }

    private static boolean containsTempExpr(
        ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr expr, String prefix) {
        return switch (expr) {
            case IRTemp(String name) -> name.startsWith(prefix);
            case IRBinOp(IRBinOp.OpType _, var l, var r) ->
                containsTempExpr(l, prefix) || containsTempExpr(r, prefix);
            default -> false;
        };
    }

    // =========================================================================
    // Tests
    // =========================================================================

    /// A small leaf callee should be inlined into its caller. After inlining
    /// the caller's body must contain no IRCallStmt to the callee, and must
    /// contain a renamed arg temp (_ARG1_inl...) and a post-inline label.
    @Test
    void leafFunctionIsInlined() {
        // add(a, b): int — body: { _RV1 = _ARG1 + _ARG2; return _RV1 }
        IRFuncDecl add = func("add", seq(
            new IRLabel("add_entry"),
            move(t("_RV1"),
                new IRBinOp(IRBinOp.OpType.ADD, t("_ARG1"), t("_ARG2"))),
            ret(t("_RV1"))
        ));

        // caller: { add(3, 4); r = _RV1; return r }
        IRFuncDecl caller = func("caller", seq(
            new IRLabel("caller_entry"),
            call("add", 1, c(3), c(4)),
            move(t("r"), t("_RV1")),
            ret(t("r"))
        ));

        IRCompUnit module = unit(add, caller);
        PassResult<IRCompUnit> result = runPass(module);

        assertThat(result.changed()).isTrue();
        IRFuncDecl rewrittenCaller = result.result().getFunction("caller");
        assertThat(rewrittenCaller).isNotNull();

        // No call to "add" remains in the caller.
        assertThat(calleesInBody(rewrittenCaller.body())).doesNotContain("add");

        // A post-inline label must be present.
        boolean hasPostLabel = anyMatchLabel(rewrittenCaller.body(), l -> l.startsWith("_inl"));
        assertThat(hasPostLabel)
            .as("Expected a post-inline label in caller body")
            .isTrue();

        // The renamed arg temp must appear (e.g. _ARG1_inl0).
        assertThat(containsTemp(rewrittenCaller.body(), "_ARG1_inl"))
            .as("Expected renamed _ARG1 in inlined body")
            .isTrue();
    }

    private static boolean anyMatchLabel(IRStmt stmt, java.util.function.Predicate<String> p) {
        return switch (stmt) {
            case IRSeq(List<IRStmt> stmts) ->
                stmts.stream().anyMatch(s -> anyMatchLabel(s, p));
            case IRLabel(String name) -> p.test(name);
            default -> false;
        };
    }

    /// A recursive function must never be inlined — it has no finite unrolling.
    @Test
    void recursiveFunctionNotInlined() {
        // rec calls itself directly.
        IRFuncDecl rec = func("rec", seq(
            new IRLabel("rec_entry"),
            call("rec", 1, t("_ARG1")),
            ret(t("_RV1"))
        ));

        // caller calls rec.
        IRFuncDecl caller = func("caller", seq(
            new IRLabel("caller_entry"),
            call("rec", 1, c(0)),
            ret(t("_RV1"))
        ));

        IRCompUnit module = unit(rec, caller);
        PassResult<IRCompUnit> result = runPass(module);

        // rec is recursive, so it must NOT have been inlined into caller.
        IRFuncDecl callerAfter = result.result().getFunction("caller");
        assertThat(calleesInBody(callerAfter.body())).contains("rec");
    }

    /// The main function must not be inlinable (even if it's small).
    @Test
    void mainFunctionNotInlined() {
        // A tiny _Imain_paai.
        IRFuncDecl main = func("_Imain_paai", seq(
            new IRLabel("main_entry"),
            ret()
        ));

        // A caller that tries to call _Imain_paai (unusual, but legal IR).
        IRFuncDecl caller = func("caller", seq(
            new IRLabel("entry"),
            call("_Imain_paai", 0),
            ret()
        ));

        IRCompUnit module = unit(main, caller);
        PassResult<IRCompUnit> result = runPass(module);

        // _Imain_paai must not have been inlined — it is the entry point.
        IRFuncDecl callerAfter = result.result().getFunction("caller");
        assertThat(calleesInBody(callerAfter.body())).contains("_Imain_paai");
    }

    /// An over-budget function (node count > BUDGET_LEAF) must not be inlined
    /// when it has multiple call sites.
    @Test
    void overBudgetFunctionNotInlined() {
        // Build a large leaf function body: lots of MOVE statements.
        List<IRStmt> bigBody = new ArrayList<>();
        bigBody.add(new IRLabel("big_entry"));
        for (int i = 0; i < IRInlinerPass.BUDGET_LEAF + 5; i++) {
            bigBody.add(move(t("_t" + i), c(i)));
        }
        bigBody.add(move(t("_RV1"), c(0)));
        bigBody.add(ret(t("_RV1")));

        IRFuncDecl big = func("big", new IRSeq(bigBody));

        // Two callers — so "big" is not single-caller.
        IRFuncDecl callerA = func("callerA", seq(
            new IRLabel("a_entry"),
            call("big", 1),
            ret(t("_RV1"))
        ));
        IRFuncDecl callerB = func("callerB", seq(
            new IRLabel("b_entry"),
            call("big", 1),
            ret(t("_RV1"))
        ));

        IRCompUnit module = unit(big, callerA, callerB);
        PassResult<IRCompUnit> result = runPass(module);

        // "big" exceeds BUDGET_LEAF and has 2 call sites, so it must not be inlined.
        assertThat(calleesInBody(result.result().getFunction("callerA").body()))
            .contains("big");
        assertThat(calleesInBody(result.result().getFunction("callerB").body()))
            .contains("big");
    }

    /// A function with a single call site should be inlined even if it
    /// exceeds the general budget, up to BUDGET_SINGLE_CALLER.
    @Test
    void singleCallerAlwaysInlined() {
        // Build a body above BUDGET_LEAF but within BUDGET_SINGLE_CALLER.
        // Each IRMove(IRTemp, IRConst) counts as 3 nodes (stmt + 2 exprs);
        // fixed overhead (IRSeq + IRLabel + final-move + IRReturn) = 7 nodes.
        // 30 loop iterations → 7 + 30*3 = 97 nodes: > BUDGET_LEAF(60) but
        // ≤ BUDGET_SINGLE_CALLER(200), so should be inlined for the one caller.
        List<IRStmt> body = new ArrayList<>();
        body.add(new IRLabel("once_entry"));
        for (int i = 0; i < 30; i++) {
            body.add(move(t("_s" + i), c(i)));
        }
        body.add(move(t("_RV1"), c(42)));
        body.add(ret(t("_RV1")));

        IRFuncDecl once = func("once", new IRSeq(body));

        // Exactly one call site.
        IRFuncDecl caller = func("caller", seq(
            new IRLabel("entry"),
            call("once", 1),
            move(t("x"), t("_RV1")),
            ret(t("x"))
        ));

        IRCompUnit module = unit(once, caller);
        PassResult<IRCompUnit> result = runPass(module);

        assertThat(result.changed()).isTrue();
        // "once" must have been inlined (single-caller budget applies).
        assertThat(calleesInBody(result.result().getFunction("caller").body()))
            .doesNotContain("once");
    }

    /// Multiple inlining rounds: after callee A is inlined into B, B may
    /// become small enough to be inlined into C in the next round.
    @Test
    void fixpointInliningMultipleRounds() {
        // tiny: tiny leaf body with 3 nodes.
        IRFuncDecl tiny = func("tiny", seq(
            new IRLabel("tiny_entry"),
            move(t("_RV1"), c(1)),
            ret(t("_RV1"))
        ));

        // wrapper: calls tiny, budget within BUDGET_LEAF.
        // After round 1, tiny is inlined into wrapper; wrapper node count
        // grows slightly but stays within budget for round 2.
        IRFuncDecl wrapper = func("wrapper", seq(
            new IRLabel("wrapper_entry"),
            call("tiny", 1),
            move(t("r"), t("_RV1")),
            ret(t("r"))
        ));

        // top: calls wrapper once.
        IRFuncDecl top = func("top", seq(
            new IRLabel("top_entry"),
            call("wrapper", 1),
            move(t("res"), t("_RV1")),
            ret(t("res"))
        ));

        IRCompUnit module = unit(tiny, wrapper, top);
        PassResult<IRCompUnit> result = runPass(module);

        assertThat(result.changed()).isTrue();
        IRFuncDecl topAfter = result.result().getFunction("top");
        // At minimum, "wrapper" must be gone from top (either direct inline
        // in round 1, or wrapper was inlined first then top inlined wrapper).
        // "tiny" must also not appear (it was inlined into wrapper, which was
        // inlined into top — or at least not visible as a direct call).
        List<String> callees = calleesInBody(topAfter.body());
        assertThat(callees).doesNotContain("wrapper");
    }

    /// A module with no eligible callees must be returned unchanged.
    @Test
    void noEligibleCalleesReturnsUnchanged() {
        // Single function with no outgoing calls.
        IRFuncDecl lone = func("lone", seq(
            new IRLabel("lone_entry"),
            move(t("_RV1"), c(0)),
            ret(t("_RV1"))
        ));

        IRCompUnit module = unit(lone);
        PassResult<IRCompUnit> result = runPass(module);

        // lone has no callers (it's the only function), so nothing is inlined.
        assertThat(result.changed()).isFalse();
    }
}
