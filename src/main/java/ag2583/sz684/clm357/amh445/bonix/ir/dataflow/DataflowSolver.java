package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.CFG.BasicBlock;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Worklist-based iterative dataflow solver. Runs any [DataflowAnalysis] on a
/// [CFG] (typically in SSA form) to fixpoint.
///
/// ### Algorithm
/// 1. Initialize all blocks to `top()`, entry/exit to `boundary()`
/// 2. Seed worklist in RPO (forward) or reverse RPO (backward)
/// 3. For each block: meet over predecessors/successors, apply block transfer,
///    re-enqueue neighbors if the result changed
/// 4. Repeat until fixpoint
public final class DataflowSolver {

    /// Per-block in/out lattice values after reaching fixpoint.
    public record AnalysisResult<L>(Map<String, L> blockIn, Map<String, L> blockOut) {
        public L in(String blockLabel) { return blockIn.get(blockLabel); }
        public L out(String blockLabel) { return blockOut.get(blockLabel); }
    }

    /// Run the analysis to fixpoint on the given CFG.
    public static <L> AnalysisResult<L> solve(CFG cfg, DataflowAnalysis<L> analysis) {
        List<String> rpo = cfg.reversePostOrder();

        Map<String, L> blockIn = new LinkedHashMap<>();
        Map<String, L> blockOut = new LinkedHashMap<>();
        for (String label : rpo) {
            blockIn.put(label, analysis.top());
            blockOut.put(label, analysis.top());
        }

        // Seed boundary values
        if (analysis.direction() == DataflowAnalysis.Direction.FORWARD) {
            blockIn.put(cfg.entry().label(), analysis.boundary());
        } else {
            for (String label : rpo) {
                if (cfg.successors(label).isEmpty()) {
                    blockOut.put(label, analysis.boundary());
                }
            }
        }

        // Build worklist in appropriate order
        Deque<String> worklist = new ArrayDeque<>();
        if (analysis.direction() == DataflowAnalysis.Direction.FORWARD) {
            worklist.addAll(rpo);
        } else {
            for (int i = rpo.size() - 1; i >= 0; i--) worklist.add(rpo.get(i));
        }
        var inWorklist = new LinkedHashSet<>(worklist);

        while (!worklist.isEmpty()) {
            String label = worklist.poll();
            inWorklist.remove(label);

            Maybe<BasicBlock> maybeBlock = Maybe.from(cfg.labelToBlock().get(label));
            if (!(maybeBlock instanceof Maybes.Some<BasicBlock>(var block))) continue;

            if (analysis.direction() == DataflowAnalysis.Direction.FORWARD) {
                L newIn = meetOverSet(cfg.predecessors(label), blockOut, analysis);
                if (label.equals(cfg.entry().label())) {
                    newIn = analysis.meet(newIn, analysis.boundary());
                }
                blockIn.put(label, newIn);

                L newOut = transferBlock(block, newIn, analysis);
                if (!newOut.equals(blockOut.get(label))) {
                    blockOut.put(label, newOut);
                    for (String succ : cfg.successors(label)) {
                        if (inWorklist.add(succ)) worklist.add(succ);
                    }
                }
            } else {
                L newOut = meetOverSet(cfg.successors(label), blockIn, analysis);
                if (cfg.successors(label).isEmpty()) {
                    newOut = analysis.meet(newOut, analysis.boundary());
                }
                blockOut.put(label, newOut);

                L newIn = transferBlockBackward(block, newOut, analysis);
                if (!newIn.equals(blockIn.get(label))) {
                    blockIn.put(label, newIn);
                    for (String pred : cfg.predecessors(label)) {
                        if (inWorklist.add(pred)) worklist.add(pred);
                    }
                }
            }
        }

        return new AnalysisResult<>(blockIn, blockOut);
    }

    /// Meet lattice values from a set of neighbor blocks.
    private static <L> L meetOverSet(Set<String> labels, Map<String, L> values,
                                      DataflowAnalysis<L> analysis) {
        L result = analysis.top();
        boolean first = true;
        for (String label : labels) {
            if (Maybe.from(values.get(label)) instanceof Maybes.Some<L>(var val)) {
                result = first ? val : analysis.meet(result, val);
                first = false;
            }
        }
        return result;
    }

    /// Apply statement transfer functions in forward order.
    private static <L> L transferBlock(BasicBlock block, L input, DataflowAnalysis<L> analysis) {
        L current = input;
        for (IRStmt stmt : block.allStmts()) {
            current = analysis.transfer(stmt, current);
        }
        return current;
    }

    /// Apply statement transfer functions in reverse order (backward analysis).
    private static <L> L transferBlockBackward(BasicBlock block, L input, DataflowAnalysis<L> analysis) {
        L current = input;
        List<IRStmt> stmts = block.allStmts();
        for (int i = stmts.size() - 1; i >= 0; i--) {
            current = analysis.transfer(stmts.get(i), current);
        }
        return current;
    }
}
