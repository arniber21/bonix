package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Normalizes every natural loop to have a unique preheader — a block
/// outside the loop body whose only successor is the loop header. Other
/// loop passes (LICM today; potentially loop-rotation, unrolling, etc.
/// later) require this canonical form to fire.
///
/// Runs **after SSA destruct** (post-loop phase placement-eligible, but
/// also fine in the loop phase before LICM since the loop phase runs
/// after the SSA phase). At this point the IR has no `IRPhi` nodes — they
/// were lowered to moves by `SSADestructor` — so we don't have to merge
/// phi sources when re-routing predecessors. We only need to:
///
/// 1. Identify each natural loop's existing non-latch predecessors of the
///    header.
/// 2. If there is exactly one and its terminal is `IRJump(IRName(header))`,
///    we already have a clean preheader; skip.
/// 3. Otherwise, synthesize a fresh block whose terminal is
///    `IRJump(IRName(header))` and rewrite every non-latch predecessor's
///    terminal so any reference to the header label points at the new
///    preheader instead.
///
/// Outer loops are processed first — synthesizing an inner loop's
/// preheader inserts a block inside the outer loop's body, which is fine
/// (the outer loop's structure is unchanged), but processing the outer
/// loop first avoids reasoning about freshly-inserted preheader blocks as
/// "predecessors of the inner header from outside the inner loop."
public final class LoopSimplifyPass implements IrFunctionPass {

    @Override
    public String name() {
        return "loop-simplify";
    }

    @Override
    public PassResult<SsaFunction> run(SsaFunction function,
        AnalysisManager<SsaFunction> analyses) {
        LoopInfo info = analyses.getOrCompute(IrAnalyses.LOOP_INFO);
        if (info.naturalLoops().isEmpty()) {
            return PassResult.unchanged(function);
        }

        // Outermost loops first: largest body sizes.
        List<LoopInfo.NaturalLoop> ordered = new ArrayList<>(
            info.naturalLoops());
        ordered.sort((a, b) -> Integer.compare(
            b.body().size(), a.body().size()));

        SsaFunction current = function;
        boolean anyChange = false;
        int counter = 0;

        for (LoopInfo.NaturalLoop loop : ordered) {
            CFG cfg = current.cfg();
            String header = loop.header();
            CFG.BasicBlock headerBlock = cfg.labelToBlock().get(header);
            if (headerBlock == null) continue;

            Set<String> outsidePreds = new LinkedHashSet<>();
            for (String pred : cfg.predecessors(header)) {
                if (!loop.body().contains(pred)) {
                    outsidePreds.add(pred);
                }
            }
            if (outsidePreds.isEmpty()) {
                // Loop is unreachable from outside (e.g., entry-block
                // header with no other entry). Nothing to do.
                continue;
            }
            if (outsidePreds.size() == 1) {
                String pred = outsidePreds.iterator().next();
                CFG.BasicBlock predBlock = cfg.labelToBlock().get(pred);
                if (predBlock != null
                    && predBlock.terminal()
                        instanceof Maybes.Some<IRStmt>(IRStmt term)
                    && term instanceof IRJump(IRName(String tgt))
                    && tgt.equals(header)) {
                    // Clean preheader already exists — skip.
                    continue;
                }
            }

            // Synthesize a preheader.
            String prefix = current.syntheticLabelPrefix();
            String preheaderLabel = prefix + "_ph_" + counter++;
            CFG.BasicBlock preheader = new CFG.BasicBlock(preheaderLabel,
                List.of(),
                Maybe.some(new IRJump(new IRName(header))));

            // Rewrite each outside predecessor's terminal so any reference
            // to `header` points to `preheaderLabel`.
            Map<String, CFG.BasicBlock> rewrittenByLabel =
                new LinkedHashMap<>();
            for (String pred : outsidePreds) {
                CFG.BasicBlock predBlock = cfg.labelToBlock().get(pred);
                if (predBlock == null) continue;
                rewrittenByLabel.put(pred,
                    redirectTerminal(predBlock, header, preheaderLabel));
            }

            // Build the new block list: existing blocks (with rewritten
            // predecessors substituted in place) + preheader inserted just
            // before the header.
            List<CFG.BasicBlock> newBlocks = new ArrayList<>(
                cfg.blocks().size() + 1);
            for (CFG.BasicBlock b : cfg.blocks()) {
                if (b.label().equals(header)) {
                    newBlocks.add(preheader);
                }
                CFG.BasicBlock subst = rewrittenByLabel.get(b.label());
                newBlocks.add(subst != null ? subst : b);
            }
            current = current.rebuild(newBlocks);
            anyChange = true;
        }

        if (!anyChange) {
            return PassResult.unchanged(function);
        }
        return PassResult.changed(current.canonicalize(),
            PreservedAnalyses.none());
    }

    private static CFG.BasicBlock redirectTerminal(CFG.BasicBlock block,
        String fromLabel, String toLabel) {
        Maybe<IRStmt> term = block.terminal();
        if (!(term instanceof Maybes.Some<IRStmt>(IRStmt t))) {
            return block;
        }
        IRStmt newTerm = switch (t) {
            case IRJump(IRName(String n)) when n.equals(fromLabel) ->
                new IRJump(new IRName(toLabel));
            case IRCJump(IRExpr cond, String tl, String fl) -> {
                String newTl = tl != null && tl.equals(fromLabel)
                    ? toLabel : tl;
                String newFl = fl != null && fl.equals(fromLabel)
                    ? toLabel : fl;
                yield (newTl.equals(tl)
                    && (newFl == null ? fl == null : newFl.equals(fl)))
                    ? t
                    : new IRCJump(cond, newTl, newFl);
            }
            default -> t;
        };
        if (newTerm == t) return block;
        return new CFG.BasicBlock(block.label(), block.body(),
            Maybe.some(newTerm));
    }
}
