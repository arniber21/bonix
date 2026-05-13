package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Constructs SSA form from lowered canonical IR using the Cytron et al. algorithm:
/// 1. Compute def-sites for each variable
/// 2. Insert φ-functions at iterated dominance frontiers
/// 3. Rename variables by walking the dominator tree
///
/// Operates on a [CFG] + [DominatorTree] and produces a new CFG where every
/// variable has exactly one definition and merge points have φ-functions.
///
/// Variable naming: original `_t0` becomes `_t0_v0`, `_t0_v1`, etc.
public final class SSAConstructor {

    private final IRNodeFactory f = new IRNodeFactory_c();
    private final Map<String, Integer> versionCounters = new HashMap<>();

    /// Pending φ-source contributions, keyed succLabel → phiIdx → predLabel → sourceVersion.
    /// Populated lazily as predecessors are renamed, applied during [flattenBlocks].
    /// This indirection is needed because a CFG predecessor may be renamed BEFORE its
    /// successor in dom-tree preorder (forward edges into a later-visited merge), so the
    /// successor's φ statements don't exist yet at the point we want to record the source.
    private final Map<String, Map<Integer, Map<String, String>>> pendingPhiSources = new LinkedHashMap<>();

    private int nextVersion(String base) {
        int v = versionCounters.getOrDefault(base, 0);
        versionCounters.put(base, v + 1);
        return v;
    }

    private String versioned(String base, int version) {
        return base + "_v" + version;
    }

    /// Construct SSA form for a single function's CFG.
    public CFG construct(CFG cfg, DominatorTree dom, String syntheticLabelPrefix) {
        versionCounters.clear();
        pendingPhiSources.clear();

        Map<String, Set<String>> defSites = computeDefSites(cfg);
        Map<String, List<String>> phiVars = insertPhis(cfg, dom, defSites);

        Map<String, List<Integer>> stacks = new HashMap<>();
        for (String var : defSites.keySet()) {
            stacks.put(var, new ArrayList<>());
        }

        Map<String, CFG.BasicBlock> newBlocks = new LinkedHashMap<>();
        renameBlock(cfg.entry().label(), cfg, dom, phiVars, stacks, newBlocks);

        List<CFG.BasicBlock> orderedBlocks = new ArrayList<>();
        for (CFG.BasicBlock b : cfg.blocks()) {
            if (newBlocks.get(b.label()) instanceof CFG.BasicBlock nb) {
                orderedBlocks.add(nb);
            }
        }

        return CFG.build(flattenBlocks(orderedBlocks), syntheticLabelPrefix);
    }

    /// Compute which variables are defined in which blocks.
    private Map<String, Set<String>> computeDefSites(CFG cfg) {
        Map<String, Set<String>> defSites = new LinkedHashMap<>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            for (IRStmt stmt : block.allStmts()) {
                for (String def : defsOf(stmt)) {
                    defSites.computeIfAbsent(def, _ -> new LinkedHashSet<>()).add(block.label());
                }
            }
        }
        return defSites;
    }

    /// For each variable, compute its iterated dominance frontier and record
    /// which variables need φ-functions at which blocks.
    private Map<String, List<String>> insertPhis(CFG cfg, DominatorTree dom,
                                                  Map<String, Set<String>> defSites) {
        Map<String, List<String>> phiVars = new LinkedHashMap<>();
        for (CFG.BasicBlock b : cfg.blocks()) phiVars.put(b.label(), new ArrayList<>());

        for (var entry : defSites.entrySet()) {
            String var = entry.getKey();
            for (String block : dom.iteratedDomFrontier(entry.getValue())) {
                phiVars.get(block).add(var);
            }
        }

        return phiVars;
    }

    /// Rename variables by walking the dominator tree in preorder.
    private void renameBlock(String blockLabel, CFG cfg, DominatorTree dom,
                             Map<String, List<String>> phiVars,
                             Map<String, List<Integer>> stacks,
                             Map<String, CFG.BasicBlock> newBlocks) {
        CFG.BasicBlock block = cfg.labelToBlock().get(blockLabel);
        if (block == null) return;

        Map<String, Integer> pushCounts = new HashMap<>();

        // Create φ-functions (sources filled in later via updatePhiSources)
        List<String> phiVarsHere = phiVars.getOrDefault(blockLabel, List.of());
        List<IRPhi> phis = new ArrayList<>();
        for (String var : phiVarsHere) {
            int v = nextVersion(var);
            pushStack(stacks, var, v, pushCounts);
            phis.add(new IRPhi(versioned(var, v), new LinkedHashMap<>()));
        }

        // Rename body statements
        List<IRStmt> newBody = new ArrayList<>();
        for (IRStmt stmt : block.body()) {
            newBody.add(renameStmt(stmt, stacks, pushCounts));
        }

        // Rename terminal
        Maybe<IRStmt> newTerminal = block.terminal().then(t -> renameStmt(t, stacks, pushCounts));

        // Prepend φ-nodes to body
        List<IRStmt> fullBody = new ArrayList<>(phis);
        fullBody.addAll(newBody);

        newBlocks.put(blockLabel, new CFG.BasicBlock(blockLabel, fullBody, newTerminal));

        // Record φ-source contributions for every CFG successor. Safe to do even when
        // the successor's block hasn't been renamed yet — sources are stored by
        // (succLabel, phiIdx, predLabel) and merged into the phi during flattenBlocks.
        // Must happen NOW (after renaming the body, before recursing) so that `stacks`
        // reflects this block's exit state rather than a child's intermediate state.
        for (String succLabel : cfg.successors(blockLabel)) {
            recordPhiSources(succLabel, phiVars.getOrDefault(succLabel, List.of()), blockLabel, stacks);
        }

        // Recurse into dominator tree children
        for (String child : dom.children(blockLabel)) {
            renameBlock(child, cfg, dom, phiVars, stacks, newBlocks);
        }

        // Pop version stacks
        for (var e : pushCounts.entrySet()) {
            List<Integer> stack = stacks.get(e.getKey());
            for (int i = 0; i < e.getValue(); i++) {
                stack.remove(stack.size() - 1);
            }
        }
    }

    /// Record this predecessor's contribution to every φ in the successor.
    /// Indexed by phi position (matching the order variables were placed in phiVars)
    /// rather than by reading the successor block, since the successor may not yet
    /// be renamed when this is called.
    private void recordPhiSources(String succLabel, List<String> phiVarNames,
                                   String predLabel, Map<String, List<Integer>> stacks) {
        if (phiVarNames.isEmpty()) return;
        Map<Integer, Map<String, String>> perPhi = pendingPhiSources.computeIfAbsent(
            succLabel, _ -> new LinkedHashMap<>());
        for (int phiIdx = 0; phiIdx < phiVarNames.size(); phiIdx++) {
            String origVar = phiVarNames.get(phiIdx);
            List<Integer> stack = stacks.getOrDefault(origVar, List.of());
            if (stack.isEmpty()) continue;
            String srcName = versioned(origVar, stack.getLast());
            perPhi.computeIfAbsent(phiIdx, _ -> new LinkedHashMap<>())
                  .put(predLabel, srcName);
        }
    }

    /// Flatten blocks back to a statement list, merging pending φ-source contributions
    /// into each φ statement (position i corresponds to the i-th IRPhi in the body).
    private List<IRStmt> flattenBlocks(List<CFG.BasicBlock> blocks) {
        var stmts = new ArrayList<IRStmt>();
        IRNodeFactory factory = new IRNodeFactory_c();
        for (CFG.BasicBlock b : blocks) {
            stmts.add(factory.IRLabel(b.label()));
            Map<Integer, Map<String, String>> updates =
                pendingPhiSources.getOrDefault(b.label(), Map.of());
            int phiIdx = 0;
            for (IRStmt stmt : b.body()) {
                if (stmt instanceof IRPhi phi) {
                    Map<String, String> pending = updates.get(phiIdx);
                    if (pending != null && !pending.isEmpty()) {
                        Map<String, String> merged = new LinkedHashMap<>(phi.sources());
                        merged.putAll(pending);
                        stmts.add(new IRPhi(phi.dest(), merged));
                    } else {
                        stmts.add(phi);
                    }
                    phiIdx++;
                } else {
                    stmts.add(stmt);
                }
            }
            b.terminal().thenDo(stmts::add);
        }
        return stmts;
    }

    private void pushStack(Map<String, List<Integer>> stacks, String var, int version,
                           Map<String, Integer> pushCounts) {
        stacks.computeIfAbsent(var, _ -> new ArrayList<>()).add(version);
        pushCounts.merge(var, 1, Integer::sum);
    }

    /// Rename uses and defs in a statement.
    private IRStmt renameStmt(IRStmt stmt, Map<String, List<Integer>> stacks,
                              Map<String, Integer> pushCounts) {
        return switch (stmt) {
            case IRMove(IRTemp(var dest), var src) -> {
                IRExpr newSrc = renameExpr(src, stacks);
                int v = nextVersion(dest);
                pushStack(stacks, dest, v, pushCounts);
                yield f.IRMove(f.IRTemp(versioned(dest, v)), newSrc);
            }
            case IRMove(var target, var src) -> {
                IRExpr newTarget = renameExpr(target, stacks);
                IRExpr newSrc = renameExpr(src, stacks);
                yield f.IRMove(newTarget, newSrc);
            }
            case IRCJump(var cond, var trueL, var falseL) ->
                f.IRCJump(renameExpr(cond, stacks), trueL, falseL);
            case IRReturn(var rets) ->
                f.IRReturn(rets.stream().map(r -> renameExpr(r, stacks)).toList());
            case IRCallStmt(var target, var nRet, var args) -> {
                IRExpr newTarget = renameExpr(target, stacks);
                List<IRExpr> newArgs = args.stream().map(a -> renameExpr(a, stacks)).toList();
                // After the call, push fresh SSA versions for every _RVi that
                // the call defines implicitly via the ABI calling convention.
                // This prevents SCCP from propagating a pre-call constant
                // (e.g., from an inlined return) through the call boundary.
                for (int i = 1; i <= (int) nRet; i++) {
                    int v = nextVersion("_RV" + i);
                    pushStack(stacks, "_RV" + i, v, pushCounts);
                }
                yield f.IRCallStmt(newTarget, nRet, newArgs);
            }
            case IRExp(var expr) -> f.IRExp(renameExpr(expr, stacks));
            case IRSet(var shadowVar, var value) -> f.IRSet(shadowVar, renameExpr(value, stacks));
            case IRLabel _, IRJump _, IRPhi _ -> stmt;
            case IRSeq _ -> throw new IllegalStateException("IRSeq in lowered IR");
        };
    }

    /// Rename temp uses in an expression.
    private IRExpr renameExpr(IRExpr expr, Map<String, List<Integer>> stacks) {
        return switch (expr) {
            case IRTemp(var name) -> {
                List<Integer> stack = stacks.getOrDefault(name, List.of());
                yield stack.isEmpty() ? expr : f.IRTemp(versioned(name, stack.get(stack.size() - 1)));
            }
            case IRBinOp(var op, var left, var right) ->
                f.IRBinOp(op, renameExpr(left, stacks), renameExpr(right, stacks));
            case IRMem(var e, var mt) -> new IRMem(renameExpr(e, stacks), mt);
            case IRCall(var target, var args) ->
                f.IRCall(renameExpr(target, stacks),
                    args.stream().map(a -> renameExpr(a, stacks)).toList());
            case IRESeq _ -> throw new IllegalStateException("IRESeq in lowered IR");
            case IRGet(var shadowVar) -> f.IRGet(shadowVar);
            case IRConst _, IRName _, IRUndef _ -> expr;
        };
    }

    /// Variable names defined by a statement.
    public static Set<String> defsOf(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(IRTemp(var name), _) -> Set.of(name);
            case IRPhi phi -> Set.of(phi.dest());
            case IRSet(var shadowVar, _) -> Set.of(shadowVar);
            // A call with nRet=N implicitly defines _RV1..._RVN via the ABI
            // calling convention. Without this, SSA cannot version _RV1 across
            // a call boundary — which is harmless when no MOVE ever writes _RV1
            // in caller code, but breaks after inlining (where the inlined
            // return emits MOVE(_RV1, val) that SCCP then constant-propagates
            // past the next call's implicit _RV1 write).
            case IRCallStmt(_, long nRet, _) -> {
                if (nRet <= 0) yield Set.of();
                Set<String> defs = new LinkedHashSet<>();
                for (int i = 1; i <= (int) nRet; i++) {
                    defs.add("_RV" + i);
                }
                yield Set.copyOf(defs);
            }
            default -> Set.of();
        };
    }

    /// Variable names used by a statement.
    public static Set<String> usesOf(IRStmt stmt) {
        var result = new LinkedHashSet<String>();
        switch (stmt) {
            case IRMove(var target, var src) -> {
                collectUses(src, result);
                if (!(target instanceof IRTemp)) collectUses(target, result);
            }
            case IRCJump(var cond, _, _) -> collectUses(cond, result);
            case IRReturn(var rets) -> rets.forEach(r -> collectUses(r, result));
            case IRCallStmt(var target, _, var args) -> {
                collectUses(target, result);
                args.forEach(a -> collectUses(a, result));
            }
            case IRExp(var expr) -> collectUses(expr, result);
            case IRSet(_, var value) -> collectUses(value, result);
            case IRPhi phi -> result.addAll(phi.sources().values());
            default -> {}
        }
        return result;
    }

    private static void collectUses(IRExpr expr, Set<String> result) {
        switch (expr) {
            case IRTemp(var name) -> result.add(name);
            case IRBinOp(_, var left, var right) -> { collectUses(left, result); collectUses(right, result); }
            case IRMem(var e, _) -> collectUses(e, result);
            case IRCall(var target, var args) -> { collectUses(target, result); args.forEach(a -> collectUses(a, result)); }
            case IRESeq(_, var e) -> collectUses(e, result);
            case IRGet(var shadowVar) -> result.add(shadowVar);
            case IRConst _, IRName _, IRUndef _ -> {}
        }
    }
}
