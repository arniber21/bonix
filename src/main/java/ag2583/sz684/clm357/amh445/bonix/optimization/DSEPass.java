package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRESeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRGet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRUndef;
import ag2583.sz684.clm357.amh445.bonix.ir.dataflow.IRSemantics;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Trivial intra-block Dead Store Elimination.
///
/// Pattern: within a single basic block, two stores to the same memory
/// address with no intervening read of (or write through) any aliasing
/// memory and no intervening unknown call. Drops the earlier store.
///
/// Conservative kill rules — drops the recorded "last store" entry when:
/// - any intervening statement reads memory (IRMem on RHS or in expressions),
/// - any intervening statement is a call (could read or write memory), or
/// - any intervening statement defines a temp used by the recorded address
///   expression (the address might no longer point to the same location).
///
/// Cross-block DSE and aliasing-aware DSE (driven by `PointsToAnalysis`)
/// are deferred to a richer follow-up pass.
public final class DSEPass implements IrFunctionPass {

    @Override
    public String name() {
        return "dse";
    }

    @Override
    public PassResult<SsaFunction> run(SsaFunction function,
        AnalysisManager<SsaFunction> analyses) {
        analyses.getOrCompute(IrAnalyses.CFG);

        List<CFG.BasicBlock> rewritten = new ArrayList<>(
            function.cfg().blocks().size());
        boolean anyChange = false;

        for (CFG.BasicBlock block : function.cfg().blocks()) {
            DseRound r = eliminateInBlock(block);
            rewritten.add(r.block());
            anyChange |= r.changed();
        }

        if (!anyChange) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(function.rebuild(rewritten).canonicalize(),
            PreservedAnalyses.none());
    }

    private record DseRound(CFG.BasicBlock block, boolean changed) {

    }

    private static DseRound eliminateInBlock(CFG.BasicBlock block) {
        List<IRStmt> all = block.allStmts();
        // Map from canonical address-expression → index of pending store.
        // LinkedHashMap so iteration order is deterministic.
        Map<IRExpr, Integer> pending = new LinkedHashMap<>();
        Set<Integer> toDrop = new HashSet<>();

        for (int i = 0; i < all.size(); i++) {
            IRStmt s = all.get(i);

            // Rule 1: a store invalidates pending entries that share its
            // address (the new store kills the old, even before this is
            // checked) and entries whose addresses might be aliased — for
            // safety we treat unknown writes as killing all pending stores.
            if (s instanceof IRMove(IRMem(IRExpr addr, var memType), IRExpr v)) {
                if (pending.containsKey(addr)) {
                    toDrop.add(pending.get(addr));
                }
                // Conservative: any other store could alias; clear the rest.
                pending.clear();
                pending.put(addr, i);
                continue;
            }

            // Rule 2: a read of memory invalidates all pending stores.
            if (containsMemRead(s)) {
                pending.clear();
                continue;
            }

            // Rule 3: a call may read/write any memory.
            if (s instanceof IRCallStmt || IRSemantics.effects(s).unknownCall()) {
                pending.clear();
                continue;
            }

            // Rule 4: a def of a temp used by any pending address invalidates
            // that pending entry (its address may no longer mean the same).
            Set<String> defs = ag2583.sz684.clm357.amh445.bonix.ir.SSAConstructor
                .defsOf(s);
            if (!defs.isEmpty()) {
                pending.entrySet().removeIf(e ->
                    addressUsesAnyOf(e.getKey(), defs));
            }
        }

        if (toDrop.isEmpty()) {
            return new DseRound(block, false);
        }

        List<IRStmt> kept = new ArrayList<>(all.size() - toDrop.size());
        for (int i = 0; i < all.size(); i++) {
            if (!toDrop.contains(i)) {
                kept.add(all.get(i));
            }
        }
        return new DseRound(splitBodyAndTerminal(block.label(), kept), true);
    }

    private static boolean containsMemRead(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(IRTemp _, IRExpr src) -> exprContainsMemRead(src);
            case IRMove(IRMem(IRExpr addr, var _), IRExpr src) ->
                // The address expression of the store can itself contain a load.
                exprContainsMemRead(addr) || exprContainsMemRead(src);
            case IRMove(IRExpr target, IRExpr src) ->
                exprContainsMemRead(target) || exprContainsMemRead(src);
            default -> {
                // Other statements may have expression children with reads;
                // pessimistically scan via Effects.
                yield IRSemantics.effects(stmt).unknownCall();
            }
        };
    }

    private static boolean exprContainsMemRead(IRExpr expr) {
        return switch (expr) {
            case IRMem _ -> true;
            case IRBinOp(_, IRExpr l, IRExpr r) ->
                exprContainsMemRead(l) || exprContainsMemRead(r);
            case IRCall _ -> true; // pessimistic
            case IRConst _, IRTemp _, IRName _, IRGet _, IRUndef _ -> false;
            case IRESeq _ -> true; // pessimistic
        };
    }

    private static boolean addressUsesAnyOf(IRExpr addr, Set<String> defs) {
        return switch (addr) {
            case IRTemp(String n) -> defs.contains(n);
            case IRBinOp(_, IRExpr l, IRExpr r) ->
                addressUsesAnyOf(l, defs) || addressUsesAnyOf(r, defs);
            case IRMem(IRExpr inner, var _) -> addressUsesAnyOf(inner, defs);
            case IRConst _, IRName _, IRGet _, IRUndef _ -> false;
            default -> true; // pessimistic for IRCall/IRESeq
        };
    }

    private static CFG.BasicBlock splitBodyAndTerminal(String label,
        List<IRStmt> all) {
        if (all.isEmpty()) {
            return new CFG.BasicBlock(label, List.of(), Maybe.none());
        }
        IRStmt last = all.get(all.size() - 1);
        if (last instanceof ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump
            || last instanceof ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump
            || last instanceof ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn) {
            return new CFG.BasicBlock(label,
                all.subList(0, all.size() - 1), Maybe.some(last));
        }
        return new CFG.BasicBlock(label, all, Maybe.none());
    }
}
