package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.DominatorTree;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/// Loop discovery scaffold for SSA IR.
public final class LoopInfo {

    public record NaturalLoop(String header, Set<String> latches, Set<String> body) {
        public NaturalLoop {
            latches = Set.copyOf(latches);
            body = Set.copyOf(body);
        }
    }

    private final List<NaturalLoop> naturalLoops;

    private LoopInfo(List<NaturalLoop> naturalLoops) {
        this.naturalLoops = List.copyOf(naturalLoops);
    }

    public static LoopInfo compute(SsaFunction function, DominatorTree dominators) {
        CFG cfg = function.cfg();
        List<NaturalLoop> loops = new ArrayList<>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            for (String succ : cfg.successors(block.label())) {
                if (dominators.dominates(succ, block.label())) {
                    loops.add(buildNaturalLoop(cfg, succ, block.label()));
                }
            }
        }
        return new LoopInfo(loops);
    }

    private static NaturalLoop buildNaturalLoop(CFG cfg, String header, String latch) {
        Set<String> body = new LinkedHashSet<>();
        Set<String> latches = new LinkedHashSet<>();
        body.add(header);
        body.add(latch);
        latches.add(latch);

        ArrayDeque<String> worklist = new ArrayDeque<>();
        worklist.add(latch);
        while (!worklist.isEmpty()) {
            String block = worklist.removeFirst();
            for (String pred : cfg.predecessors(block)) {
                if (body.add(pred) && !pred.equals(header)) {
                    worklist.addLast(pred);
                }
            }
        }

        return new NaturalLoop(header, latches, body);
    }

    public List<NaturalLoop> naturalLoops() {
        return naturalLoops;
    }
}
