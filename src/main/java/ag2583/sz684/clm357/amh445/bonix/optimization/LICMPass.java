package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRESeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRGet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRUndef;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.OpType;
import ag2583.sz684.clm357.amh445.bonix.ir.SSAConstructor;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/// Loop-Invariant Code Motion. Hoists pure, non-trapping, loop-invariant
/// computations out of natural loops into a unique preheader.
///
/// Algorithm (weak version):
/// 1. Process innermost loops first (smaller body = more nested).
/// 2. Require a unique preheader — a single outside predecessor of the
///    header whose terminal is an unconditional jump to the header. Skip
///    loops without one (the planned `loop-simplify` would normalize).
/// 3. Identify hoistable statements iteratively to fixed point: a temp
///    move whose RHS is pure and non-trapping (no DIV/MOD, no calls, no
///    memory read of mutable memory) and whose every operand temp is
///    either defined outside the loop or by another hoistable statement.
/// 4. Move them, in their original relative order, into the preheader's
///    body (before its terminal jump).
public final class LICMPass implements IrFunctionPass {

    @Override
    public String name() {
        return "licm";
    }

    @Override
    public PassResult<SsaFunction> run(SsaFunction function,
        AnalysisManager<SsaFunction> analyses) {
        LoopInfo info = analyses.getOrCompute(IrAnalyses.LOOP_INFO);
        if (info.naturalLoops().isEmpty()) {
            return PassResult.unchanged(function);
        }

        SsaFunction current = function;
        boolean anyChange = false;

        // Innermost loops first: smaller body sizes processed before larger.
        List<LoopInfo.NaturalLoop> ordered = new ArrayList<>(
            info.naturalLoops());
        ordered.sort((a, b) -> Integer.compare(a.body().size(),
            b.body().size()));

        for (LoopInfo.NaturalLoop loop : ordered) {
            Maybe<String> preheader = findPreheader(current.cfg(), loop);
            if (!(preheader instanceof Maybes.Some<String>(String pre))) {
                continue;
            }
            List<HoistEntry> hoistable = identifyHoistable(current, loop);
            if (hoistable.isEmpty()) {
                continue;
            }
            current = hoist(current, pre, loop, hoistable);
            anyChange = true;
        }

        if (!anyChange) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(current.canonicalize(),
            PreservedAnalyses.none());
    }

    private record HoistEntry(String blockLabel, int stmtIndex, IRStmt stmt) {

    }

    private static Maybe<String> findPreheader(CFG cfg,
        LoopInfo.NaturalLoop loop) {
        Set<String> outsidePreds = new LinkedHashSet<>();
        for (String pred : cfg.predecessors(loop.header())) {
            if (!loop.body().contains(pred)) {
                outsidePreds.add(pred);
            }
        }
        if (outsidePreds.size() != 1) {
            return Maybe.none();
        }
        String candidate = outsidePreds.iterator().next();
        CFG.BasicBlock predBlock = cfg.labelToBlock().get(candidate);
        if (predBlock == null) {
            return Maybe.none();
        }
        // Pred must end in an unconditional jump targeting the header.
        if (!(predBlock.terminal()
            instanceof Maybes.Some<IRStmt>(IRStmt term))) {
            return Maybe.none();
        }
        if (!(term instanceof IRJump(IRName(String tgt))
            && tgt.equals(loop.header()))) {
            return Maybe.none();
        }
        return Maybe.some(candidate);
    }

    private static List<HoistEntry> identifyHoistable(SsaFunction function,
        LoopInfo.NaturalLoop loop) {
        // Collect all temp defs inside the loop.
        Set<String> defsInLoop = new HashSet<>();
        for (String label : loop.body()) {
            CFG.BasicBlock b = function.cfg().labelToBlock().get(label);
            if (b == null) continue;
            for (IRStmt s : b.allStmts()) {
                defsInLoop.addAll(SSAConstructor.defsOf(s));
            }
        }

        List<HoistEntry> candidates = new ArrayList<>();
        Set<String> hoistableDefs = new HashSet<>();

        // Initial pass: collect candidates that depend on no in-loop defs.
        // Iterate to fixpoint as new hoistable defs unlock more candidates.
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String label : loop.body()) {
                CFG.BasicBlock b = function.cfg().labelToBlock().get(label);
                if (b == null) continue;
                List<IRStmt> all = b.allStmts();
                for (int i = 0; i < all.size(); i++) {
                    IRStmt s = all.get(i);
                    if (alreadyChosen(candidates, label, i)) continue;
                    if (!isHoistableShape(s)) continue;
                    Set<String> uses = SSAConstructor.usesOf(s);
                    boolean allOperandsExternal = true;
                    for (String u : uses) {
                        if (defsInLoop.contains(u)
                            && !hoistableDefs.contains(u)) {
                            allOperandsExternal = false;
                            break;
                        }
                    }
                    if (!allOperandsExternal) continue;
                    candidates.add(new HoistEntry(label, i, s));
                    hoistableDefs.addAll(SSAConstructor.defsOf(s));
                    changed = true;
                }
            }
        }
        return candidates;
    }

    private static boolean alreadyChosen(List<HoistEntry> chosen,
        String label, int idx) {
        for (HoistEntry e : chosen) {
            if (e.blockLabel().equals(label) && e.stmtIndex() == idx) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHoistableShape(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(IRTemp _, IRExpr src) -> isPureAndNonTrapping(src);
            default -> false;
        };
    }

    private static boolean isPureAndNonTrapping(IRExpr expr) {
        return switch (expr) {
            case IRConst _, IRTemp _, IRName _, IRGet _, IRUndef _ -> true;
            case IRMem _, IRCall _ -> false;
            case IRBinOp(OpType op, IRExpr l, IRExpr r) -> switch (op) {
                case DIV, MOD -> false;
                default -> isPureAndNonTrapping(l) && isPureAndNonTrapping(r);
            };
            case IRESeq _ -> false;
        };
    }

    private static SsaFunction hoist(SsaFunction function,
        String preheaderLabel, LoopInfo.NaturalLoop loop,
        List<HoistEntry> entries) {
        // Build set for fast lookup by (label, idx).
        Set<String> entryKeys = new HashSet<>();
        for (HoistEntry e : entries) {
            entryKeys.add(e.blockLabel() + ":" + e.stmtIndex());
        }

        // Hoisted statements in their original program order — preserve
        // relative order (same block order, then same index).
        List<IRStmt> hoisted = new ArrayList<>();
        for (CFG.BasicBlock b : function.cfg().blocks()) {
            if (!loop.body().contains(b.label())) continue;
            List<IRStmt> all = b.allStmts();
            for (int i = 0; i < all.size(); i++) {
                if (entryKeys.contains(b.label() + ":" + i)) {
                    hoisted.add(all.get(i));
                }
            }
        }

        // Rewrite blocks: strip hoisted stmts from loop blocks; append
        // hoisted (before terminal) to the preheader.
        List<CFG.BasicBlock> rewritten = new ArrayList<>(
            function.cfg().blocks().size());
        for (CFG.BasicBlock b : function.cfg().blocks()) {
            if (b.label().equals(preheaderLabel)) {
                List<IRStmt> newBody = new ArrayList<>(b.body());
                newBody.addAll(hoisted);
                rewritten.add(new CFG.BasicBlock(b.label(), newBody,
                    b.terminal()));
                continue;
            }
            if (loop.body().contains(b.label())) {
                List<IRStmt> all = b.allStmts();
                List<IRStmt> kept = new ArrayList<>(all.size());
                for (int i = 0; i < all.size(); i++) {
                    if (!entryKeys.contains(b.label() + ":" + i)) {
                        kept.add(all.get(i));
                    }
                }
                rewritten.add(splitBodyAndTerminal(b.label(), kept));
                continue;
            }
            rewritten.add(b);
        }

        return function.rebuild(rewritten);
    }

    private static CFG.BasicBlock splitBodyAndTerminal(String label,
        List<IRStmt> all) {
        if (all.isEmpty()) {
            return new CFG.BasicBlock(label, List.of(), Maybe.none());
        }
        IRStmt last = all.get(all.size() - 1);
        if (isTerminal(last)) {
            return new CFG.BasicBlock(label,
                all.subList(0, all.size() - 1), Maybe.some(last));
        }
        return new CFG.BasicBlock(label, all, Maybe.none());
    }

    private static boolean isTerminal(IRStmt s) {
        return s instanceof ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump
            || s instanceof ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump
            || s instanceof ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
    }
}
