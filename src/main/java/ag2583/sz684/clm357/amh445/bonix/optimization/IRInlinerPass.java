package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRLabel;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// IR-level function inliner (module pass, runs pre-SSA).
///
/// Replaces direct calls to small, non-recursive callees with the callee body
/// in-place, renaming all temps and labels with a per-call-site suffix. Runs
/// up to [MAX_ROUNDS] fixpoint rounds so that inlining a callee can expose
/// further inline opportunities (e.g., the newly-inlined body itself calls
/// another small function).
///
/// **Inlining criteria** (all must hold for a callee to be eligible):
/// - Not [MAIN_NAME] (the program entry point must not be inlined).
/// - Not directly or transitively self-recursive.
/// - No indirect calls in its body (a callee pointer could point anywhere;
///   we conservatively skip).
/// - Body node-count ≤ [BUDGET_LEAF] if the callee makes no outgoing calls
///   (leaf function); ≤ [BUDGET_GENERAL] otherwise; OR
///   single call-site (unique caller) with node-count ≤ [BUDGET_SINGLE_CALLER].
///
/// **Rewrite**: for each eligible `IRCallStmt(IRName(callee), nReturns, args)`:
/// 1. Emit `MOVE(TEMP(_ARGi{suffix}), args[i])` for each argument.
/// 2. Emit the callee body with all `IRTemp` and label `IRName` references
///    renamed `name → name + suffix`. Every `IRReturn(rets)` is replaced by
///    `MOVE(TEMP(_RVi), rets[i]); ... ; JUMP(_post{suffix})`.
/// 3. Emit `LABEL(_post{suffix})` — the merge point after inlining.
///
/// The caller then reads `_RV1`, `_RV2`, etc. exactly as if the call had
/// been executed normally.
///
/// Enabled by `-Oinl`; gated behind [OptimizationConfig#irInlinerEnabled].
public final class IRInlinerPass implements IrModulePass {

    /// Node-count budget for leaf callees (no outgoing calls).
    static final int BUDGET_LEAF = 60;
    /// Node-count budget for general (non-leaf) callees.
    static final int BUDGET_GENERAL = 40;
    /// Node-count budget for single-call-site callees (always pay to inline
    /// the one caller — the callee body disappears after dead-function removal).
    static final int BUDGET_SINGLE_CALLER = 200;
    /// Maximum fixpoint rounds before giving up.
    private static final int MAX_ROUNDS = 4;

    private static final String MAIN_NAME = "_Imain_paai";
    private static final String INLINE_PREFIX = "_inl";

    @Override
    public String name() {
        return "ir-inliner";
    }

    @Override
    public PassResult<IRCompUnit> run(IRCompUnit module,
        AnalysisManager<IRCompUnit> analyses) {
        // A single counter that monotonically increases across ALL rounds so
        // that every inlined call site gets a globally unique suffix.
        // If we reset per round, round-1 labels collide with round-0 labels
        // in the same assembly file (x86-64 labels are global symbols).
        int[] counter = {0};
        IRCompUnit current = module;
        for (int round = 0; round < MAX_ROUNDS; round++) {
            IRCompUnit next = runRound(current, counter);
            if (next == current) {
                break;
            }
            current = next;
        }
        if (current == module) {
            return PassResult.unchanged(module);
        }
        return PassResult.changed(current, PreservedAnalyses.none());
    }

    // =========================================================================
    // One fixpoint round
    // =========================================================================

    private static IRCompUnit runRound(IRCompUnit module, int[] counter) {
        Map<String, IRFuncDecl> funcs = module.functions();

        Map<String, Set<String>> calleeGraph = buildCallGraph(funcs);
        Set<String> recursive = findRecursive(calleeGraph);
        Map<String, Integer> siteCounts = countCallSites(funcs);

        Set<String> eligible = new HashSet<>();
        for (var entry : funcs.entrySet()) {
            if (isInlinable(entry.getValue(), recursive, calleeGraph, siteCounts)) {
                eligible.add(entry.getKey());
            }
        }
        if (eligible.isEmpty()) {
            return module;
        }

        Map<String, IRFuncDecl> rewritten = new LinkedHashMap<>(funcs);
        boolean changed = false;
        for (var entry : funcs.entrySet()) {
            IRFuncDecl result = inlineInFunction(entry.getValue(), funcs, eligible, counter);
            if (result != entry.getValue()) {
                rewritten.put(entry.getKey(), result);
                changed = true;
            }
        }
        if (!changed) {
            return module;
        }
        return new IRCompUnit(module.name(), rewritten, module.ctors(), module.dataMap());
    }

    // =========================================================================
    // Eligibility analysis
    // =========================================================================

    /// Builds a call graph: function name → set of directly called function names.
    /// Only tracks direct calls to in-module functions; indirect calls and
    /// library calls are ignored for call-graph purposes (but mark the callee
    /// as having indirect calls, making it ineligible).
    private static Map<String, Set<String>> buildCallGraph(Map<String, IRFuncDecl> funcs) {
        Map<String, Set<String>> graph = new HashMap<>();
        for (var entry : funcs.entrySet()) {
            Set<String> callees = new HashSet<>();
            collectCallees(entry.getValue().body(), callees);
            // Retain only in-module edges; external calls are tracked as the
            // special sentinel so inlinability checks can reject them.
            graph.put(entry.getKey(), callees);
        }
        return graph;
    }

    private static void collectCallees(IRStmt stmt, Set<String> out) {
        switch (stmt) {
            case IRSeq(List<IRStmt> stmts) -> stmts.forEach(s -> collectCallees(s, out));
            case IRMove(IRExpr t, IRExpr s) -> {
                collectCalleesExpr(t, out);
                collectCalleesExpr(s, out);
            }
            case IRCallStmt(IRExpr target, long _, List<IRExpr> args) -> {
                // Extract the callee name directly. collectCalleesExpr does NOT
                // handle IRName (names aren't call-producing expressions); we must
                // extract the direct-call target name here at the statement level.
                if (target instanceof IRName(String name)) {
                    out.add(name);
                } else {
                    out.add("__indirect__");
                }
                args.forEach(a -> collectCalleesExpr(a, out));
            }
            case IRCJump(IRExpr cond, String _, String _) -> collectCalleesExpr(cond, out);
            case IRReturn(List<IRExpr> rets) -> rets.forEach(r -> collectCalleesExpr(r, out));
            case IRExp(IRExpr e) -> collectCalleesExpr(e, out);
            case IRSet(String _, IRExpr v) -> collectCalleesExpr(v, out);
            default -> {}
        }
    }

    private static void collectCalleesExpr(IRExpr expr, Set<String> out) {
        switch (expr) {
            case IRBinOp(IRBinOp.OpType _, IRExpr l, IRExpr r) -> {
                collectCalleesExpr(l, out);
                collectCalleesExpr(r, out);
            }
            case IRMem(IRExpr inner, IRMem.MemType _) -> collectCalleesExpr(inner, out);
            case IRCall(IRExpr target, List<IRExpr> args) -> {
                // IRCall (expression-position call): treat as indirect — mark
                // the callee as suspicious so it won't be inlined.
                if (target instanceof IRName(String name)) {
                    out.add(name);
                } else {
                    out.add("__indirect__");
                }
                args.forEach(a -> collectCalleesExpr(a, out));
            }
            default -> {}
        }
    }

    /// Returns the set of function names that are directly or transitively
    /// self-recursive. Uses DFS with a worklist.
    private static Set<String> findRecursive(Map<String, Set<String>> graph) {
        Set<String> recursive = new HashSet<>();
        for (String name : graph.keySet()) {
            if (canReach(graph, name, name)) {
                recursive.add(name);
            }
        }
        return recursive;
    }

    private static boolean canReach(Map<String, Set<String>> graph, String from,
        String target) {
        Set<String> visited = new HashSet<>();
        Deque<String> stack = new ArrayDeque<>(
            graph.getOrDefault(from, Set.of()));
        while (!stack.isEmpty()) {
            String cur = stack.pop();
            if (cur.equals(target)) {
                return true;
            }
            if (!visited.add(cur)) {
                continue;
            }
            stack.addAll(graph.getOrDefault(cur, Set.of()));
        }
        return false;
    }

    /// Counts how many call sites (IRCallStmt with IRName target) each
    /// function has across the whole module.
    private static Map<String, Integer> countCallSites(Map<String, IRFuncDecl> funcs) {
        Map<String, Integer> counts = new HashMap<>();
        for (IRFuncDecl func : funcs.values()) {
            countCallSitesStmt(func.body(), counts);
        }
        return counts;
    }

    private static void countCallSitesStmt(IRStmt stmt, Map<String, Integer> counts) {
        switch (stmt) {
            case IRSeq(List<IRStmt> stmts) ->
                stmts.forEach(s -> countCallSitesStmt(s, counts));
            case IRCallStmt(IRExpr target, long _, List<IRExpr> _) -> {
                if (target instanceof IRName(String name)) {
                    counts.merge(name, 1, Integer::sum);
                }
            }
            default -> {}
        }
    }

    private static boolean isInlinable(IRFuncDecl func, Set<String> recursive,
        Map<String, Set<String>> calleeGraph, Map<String, Integer> siteCounts) {
        String name = func.name();
        if (name.equals(MAIN_NAME)) {
            return false;
        }
        if (recursive.contains(name)) {
            return false;
        }
        Set<String> callees = calleeGraph.getOrDefault(name, Set.of());
        // Functions with indirect calls (via function pointer) are unsafe to inline
        // because we can't track their effects.
        if (callees.contains("__indirect__")) {
            return false;
        }
        int nodes = countNodes(func.body());
        boolean isLeaf = callees.isEmpty();
        int singleCallerBudget = siteCounts.getOrDefault(name, 0) == 1
            ? BUDGET_SINGLE_CALLER : 0;
        int budget = isLeaf ? BUDGET_LEAF : BUDGET_GENERAL;
        return nodes <= budget || nodes <= singleCallerBudget;
    }

    // =========================================================================
    // IR node counting
    // =========================================================================

    private static int countNodes(IRStmt stmt) {
        int[] c = {0};
        countStmtHelper(stmt, c);
        return c[0];
    }

    private static void countStmtHelper(IRStmt stmt, int[] c) {
        c[0]++;
        switch (stmt) {
            case IRSeq(List<IRStmt> stmts) ->
                stmts.forEach(s -> countStmtHelper(s, c));
            case IRMove(IRExpr t, IRExpr s) -> {
                countExprHelper(t, c);
                countExprHelper(s, c);
            }
            case IRCallStmt(IRExpr t, long _, List<IRExpr> args) -> {
                countExprHelper(t, c);
                args.forEach(a -> countExprHelper(a, c));
            }
            case IRCJump(IRExpr cond, String _, String _) -> countExprHelper(cond, c);
            case IRReturn(List<IRExpr> rets) -> rets.forEach(r -> countExprHelper(r, c));
            case IRExp(IRExpr e) -> countExprHelper(e, c);
            case IRSet(String _, IRExpr v) -> countExprHelper(v, c);
            default -> {} // IRLabel, IRJump: one node, already counted above
        }
    }

    private static void countExprHelper(IRExpr expr, int[] c) {
        c[0]++;
        switch (expr) {
            case IRBinOp(IRBinOp.OpType _, IRExpr l, IRExpr r) -> {
                countExprHelper(l, c);
                countExprHelper(r, c);
            }
            case IRMem(IRExpr inner, IRMem.MemType _) -> countExprHelper(inner, c);
            case IRCall(IRExpr target, List<IRExpr> args) -> {
                countExprHelper(target, c);
                args.forEach(a -> countExprHelper(a, c));
            }
            default -> {}
        }
    }

    // =========================================================================
    // Inlining a single function
    // =========================================================================

    private static IRFuncDecl inlineInFunction(IRFuncDecl func,
        Map<String, IRFuncDecl> allFuncs, Set<String> eligible, int[] counter) {
        List<IRStmt> flat = flatten(func.body());
        List<IRStmt> result = new ArrayList<>(flat.size() * 2);
        boolean changed = false;

        for (IRStmt stmt : flat) {
            if (stmt instanceof IRCallStmt(
                IRExpr target, long nReturns, List<IRExpr> args)
                && target instanceof IRName(String calleeName)
                && eligible.contains(calleeName)) {

                IRFuncDecl callee = allFuncs.get(calleeName);
                String suffix = INLINE_PREFIX + counter[0]++;
                String postLabel = suffix + "_post";
                List<IRStmt> calleeFlat = flatten(callee.body());
                Set<String> calleeLabels = collectLabelNames(callee.body());

                // 1. Bind arguments to renamed _ARGi temps.
                for (int i = 0; i < args.size(); i++) {
                    result.add(new IRMove(
                        new IRTemp("_ARG" + (i + 1) + suffix),
                        args.get(i)));
                }
                // 2. Renamed callee body; IRReturn → moves + jump.
                result.addAll(renameBody(calleeFlat, suffix, calleeLabels, postLabel));
                // 3. Post-inline merge label.
                result.add(new IRLabel(postLabel));
                changed = true;
            } else {
                result.add(stmt);
            }
        }

        if (!changed) {
            return func;
        }
        IRNodeFactory_c factory = new IRNodeFactory_c();
        return factory.IRFuncDecl(func.name(), factory.IRSeq(result));
    }

    // =========================================================================
    // Body flattening
    // =========================================================================

    /// Recursively flattens nested [IRSeq]s to a single list of atomic
    /// statements. In canonical IR the body is a flat [IRSeq]; in practice
    /// there may be residual nesting.
    private static List<IRStmt> flatten(IRStmt stmt) {
        List<IRStmt> out = new ArrayList<>();
        flattenHelper(stmt, out);
        return out;
    }

    private static void flattenHelper(IRStmt stmt, List<IRStmt> out) {
        if (stmt instanceof IRSeq(List<IRStmt> stmts)) {
            for (IRStmt s : stmts) {
                flattenHelper(s, out);
            }
        } else {
            out.add(stmt);
        }
    }

    // =========================================================================
    // Label collection
    // =========================================================================

    /// Collects all label names *defined* (via [IRLabel]) in [stmt]. Used to
    /// distinguish callee-internal jump targets from external function names
    /// when renaming [IRName] occurrences.
    private static Set<String> collectLabelNames(IRStmt stmt) {
        Set<String> labels = new HashSet<>();
        collectLabelNamesHelper(stmt, labels);
        return labels;
    }

    private static void collectLabelNamesHelper(IRStmt stmt, Set<String> out) {
        switch (stmt) {
            case IRSeq(List<IRStmt> stmts) ->
                stmts.forEach(s -> collectLabelNamesHelper(s, out));
            case IRLabel(String name) -> out.add(name);
            default -> {}
        }
    }

    // =========================================================================
    // Renaming
    // =========================================================================

    /// Applies the per-call-site [suffix] to all [IRTemp] and callee-internal
    /// label [IRName] references in the body. [IRReturn] statements are
    /// rewritten to moves + jump; all other statement types are recursively
    /// renamed.
    private static List<IRStmt> renameBody(List<IRStmt> body, String suffix,
        Set<String> calleeLabels, String postLabel) {
        List<IRStmt> result = new ArrayList<>(body.size() + 4);
        for (IRStmt stmt : body) {
            if (stmt instanceof IRReturn(List<IRExpr> rets)) {
                // Rewrite: RETURN(v1,...,vn) → MOVE(_RVi, vi_renamed); JUMP(post)
                for (int i = 0; i < rets.size(); i++) {
                    result.add(new IRMove(
                        new IRTemp("_RV" + (i + 1)),
                        renameExpr(rets.get(i), suffix, calleeLabels)));
                }
                result.add(new IRJump(new IRName(postLabel)));
            } else {
                result.add(renameStmt(stmt, suffix, calleeLabels));
            }
        }
        return result;
    }

    private static IRStmt renameStmt(IRStmt stmt, String suffix,
        Set<String> calleeLabels) {
        return switch (stmt) {
            case IRLabel(String name) -> new IRLabel(name + suffix);
            case IRJump(IRExpr target) ->
                new IRJump(renameExpr(target, suffix, calleeLabels));
            case IRCJump(IRExpr cond, String trueLabel, String falseLabel) ->
                // falseLabel is null for fall-through CJUMPs; use Maybe to
                // avoid the silent Java null→"null" string-concatenation trap.
                new IRCJump(renameExpr(cond, suffix, calleeLabels),
                    trueLabel + suffix,
                    Maybe.from(falseLabel).then(l -> l + suffix).orElse(null));
            case IRMove(IRExpr target, IRExpr source) ->
                new IRMove(renameExpr(target, suffix, calleeLabels),
                    renameExpr(source, suffix, calleeLabels));
            case IRCallStmt(IRExpr target, long nReturns, List<IRExpr> args) ->
                new IRCallStmt(renameExpr(target, suffix, calleeLabels), nReturns,
                    args.stream()
                        .map(a -> renameExpr(a, suffix, calleeLabels))
                        .toList());
            case IRExp(IRExpr e) ->
                new IRExp(renameExpr(e, suffix, calleeLabels));
            case IRSet(String var, IRExpr value) ->
                // IRSet.var is a numeric return-slot index ("1", "2", …), not a
                // temp name — do NOT append the suffix or parseInt will fail.
                new IRSet(var, renameExpr(value, suffix, calleeLabels));
            // IRReturn is handled by renameBody before this method is called.
            // IRSeq is flattened away before this method is called.
            // IRPhi is SSA-only; not present pre-SSA.
            default -> stmt;
        };
    }

    /// Returns true if [name] is an ABI calling-convention return register
    /// (`_RV1`, `_RV2`, etc.). These are shared across the entire call frame
    /// and must NOT be renamed when inlining — every `CALL_STMT nRet=N`
    /// implicitly writes `_RVi` and subsequent reads must use the un-renamed
    /// name. Renaming them to `_RV1_inlN` would make the read miss the actual
    /// write from the call.
    private static boolean isReturnRegister(String name) {
        if (!name.startsWith("_RV")) return false;
        String rest = name.substring(3);
        return !rest.isEmpty() && rest.chars().allMatch(Character::isDigit);
    }

    private static IRExpr renameExpr(IRExpr expr, String suffix,
        Set<String> calleeLabels) {
        return switch (expr) {
            case IRTemp(String name) -> isReturnRegister(name) ? expr : new IRTemp(name + suffix);
            case IRName(String name) ->
                // Only rename names that are labels defined in the callee body.
                // External function names (used as CALL targets) must stay unchanged.
                calleeLabels.contains(name) ? new IRName(name + suffix) : expr;
            case IRBinOp(IRBinOp.OpType op, IRExpr l, IRExpr r) ->
                new IRBinOp(op,
                    renameExpr(l, suffix, calleeLabels),
                    renameExpr(r, suffix, calleeLabels));
            case IRMem(IRExpr inner, IRMem.MemType memType) ->
                new IRMem(renameExpr(inner, suffix, calleeLabels), memType);
            case IRCall(IRExpr target, List<IRExpr> args) ->
                new IRCall(renameExpr(target, suffix, calleeLabels),
                    args.stream()
                        .map(a -> renameExpr(a, suffix, calleeLabels))
                        .toList());
            // IRConst, IRUndef, IRGet: no sub-expressions to rename.
            default -> expr;
        };
    }
}
