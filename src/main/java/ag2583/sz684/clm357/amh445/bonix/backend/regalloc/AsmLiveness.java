package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Live-variable analysis on abstract assembly. Backward, may-analysis:
///
/// ```
/// liveOut[i] = ⋃ liveIn[j]   for each successor j of instruction i
/// liveIn[i]  = use(i) ∪ (liveOut[i] \ def(i))
/// ```
///
/// Operates over an [AsmCFG]. Uses the worklist algorithm at block
/// granularity, then expands to per-instruction sets in a single backward
/// pass through each block.
///
/// Only abstract temps ([Operand.Temp]) appear in live sets — physical
/// registers ([Operand.Reg]) do not, by design. Pre-coloring and
/// caller-saved interference at call sites are handled later in
/// [InterferenceGraph], not here.
public final class AsmLiveness {

    /// Run liveness on an instruction list. Builds the CFG internally.
    public static LiveSets analyze(List<Instruction> instructions) {
        return analyze(AsmCFG.build(instructions));
    }

    public static LiveSets analyze(AsmCFG cfg) {
        List<Instruction> insns = cfg.instructions();
        int n = insns.size();

        // Per-block boundary live sets.
        Map<String, Set<Operand.Temp>> blockIn = new LinkedHashMap<>();
        Map<String, Set<Operand.Temp>> blockOut = new LinkedHashMap<>();
        for (var b : cfg.blocks()) {
            blockIn.put(b.label(), Set.of());
            blockOut.put(b.label(), Set.of());
        }

        // Worklist initialized with all blocks in reverse order (favorable
        // for backward analyses).
        Deque<String> worklist = new ArrayDeque<>();
        Set<String> inWorklist = new LinkedHashSet<>();
        for (int i = cfg.blocks().size() - 1; i >= 0; i--) {
            String l = cfg.blocks().get(i).label();
            worklist.add(l);
            inWorklist.add(l);
        }

        while (!worklist.isEmpty()) {
            String label = worklist.poll();
            inWorklist.remove(label);
            var block = cfg.block(label);

            // out[B] = union of in[succ] for each successor.
            Set<Operand.Temp> out = new LinkedHashSet<>();
            for (String s : cfg.successors(label)) {
                out.addAll(blockIn.get(s));
            }

            // in[B] = transfer over block stmts in reverse.
            Set<Operand.Temp> in = transferBlock(insns, block, out);

            blockOut.put(label, Set.copyOf(out));
            if (!in.equals(blockIn.get(label))) {
                blockIn.put(label, Set.copyOf(in));
                for (String p : cfg.predecessors(label)) {
                    if (inWorklist.add(p)) worklist.add(p);
                }
            }
        }

        // Per-instruction expansion.
        var liveIn = new ArrayList<Set<Operand.Temp>>(n);
        var liveOut = new ArrayList<Set<Operand.Temp>>(n);
        for (int i = 0; i < n; i++) { liveIn.add(Set.of()); liveOut.add(Set.of()); }

        for (var block : cfg.blocks()) {
            // Walk backward through the block; seed with blockOut.
            Set<Operand.Temp> cur = new LinkedHashSet<>(blockOut.get(block.label()));
            for (int i = block.endIdxExclusive() - 1; i >= block.startIdx(); i--) {
                liveOut.set(i, Set.copyOf(cur));
                Instruction insn = insns.get(i);
                Set<Operand.Temp> next = new LinkedHashSet<>(cur);
                for (var d : insn.def()) next.remove(d);
                next.addAll(insn.use());
                liveIn.set(i, Set.copyOf(next));
                cur = next;
            }
        }

        return new LiveSets(liveIn, liveOut);
    }

    private static Set<Operand.Temp> transferBlock(List<Instruction> insns,
                                                   AsmCFG.Block block,
                                                   Set<Operand.Temp> out) {
        Set<Operand.Temp> cur = new LinkedHashSet<>(out);
        for (int i = block.endIdxExclusive() - 1; i >= block.startIdx(); i--) {
            Instruction insn = insns.get(i);
            for (var d : insn.def()) cur.remove(d);
            cur.addAll(insn.use());
        }
        return cur;
    }
}
