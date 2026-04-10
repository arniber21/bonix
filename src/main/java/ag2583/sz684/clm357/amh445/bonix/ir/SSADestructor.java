package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/// Converts SSA-form IR back to normal (non-SSA) IR by:
/// 1. Replacing each φ-function with parallel copies at the end of predecessor blocks
/// 2. Sequentializing parallel copies (breaking cycles with fresh temps)
/// 3. Removing φ-function statements
///
/// After destruction, the IR is ready for tiling and register allocation.
public final class SSADestructor {

    private final IRNodeFactory f = new IRNodeFactory_c();
    private int freshCounter = 0;

    private String freshTemp() {
        return "_ssa_tmp" + (freshCounter++);
    }

    /// Destruct SSA form: replace φ-nodes with moves in predecessor blocks.
    /// Returns a flat list of IR statements.
    public List<IRStmt> destruct(CFG cfg) {
        // Collect φ-functions per block
        Map<String, List<PhiInfo>> phisByBlock = new LinkedHashMap<>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            List<PhiInfo> phis = new ArrayList<>();
            for (IRStmt stmt : block.body()) {
                if (stmt instanceof IRPhi phi) {
                    phis.add(new PhiInfo(phi.dest(), phi.sources()));
                }
            }
            if (!phis.isEmpty()) {
                phisByBlock.put(block.label(), phis);
            }
        }

        // Build edge copies: predLabel → succLabel → list of parallel copies
        Map<String, Map<String, List<Copy>>> edgeCopies = new LinkedHashMap<>();
        for (var entry : phisByBlock.entrySet()) {
            String succLabel = entry.getKey();
            for (PhiInfo phi : entry.getValue()) {
                for (var srcEntry : phi.sources.entrySet()) {
                    edgeCopies
                        .computeIfAbsent(srcEntry.getKey(), _ -> new LinkedHashMap<>())
                        .computeIfAbsent(succLabel, _ -> new ArrayList<>())
                        .add(new Copy(phi.dest, srcEntry.getValue()));
                }
            }
        }

        // Rebuild statement list with φ-nodes replaced by sequentialized copies
        var result = new ArrayList<IRStmt>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            result.add(f.IRLabel(block.label()));

            for (IRStmt stmt : block.body()) {
                if (!(stmt instanceof IRPhi)) {
                    result.add(stmt);
                }
            }

            // Insert sequentialized parallel copies before the terminal
            Map<String, List<Copy>> copies = edgeCopies.getOrDefault(block.label(), Map.of());
            for (List<Copy> edgeCopyList : copies.values()) {
                result.addAll(sequentializeCopies(edgeCopyList));
            }

            block.terminal().thenDo(result::add);
        }

        return List.copyOf(result);
    }

    /// Sequentialize parallel copies, breaking cycles with fresh temps.
    ///
    /// Given a parallel copy set `{(d1, s1), (d2, s2), ...}`, produces a
    /// sequential list of moves with the same semantics.
    private List<IRStmt> sequentializeCopies(List<Copy> copies) {
        if (copies.isEmpty()) return List.of();
        if (copies.size() == 1) {
            Copy c = copies.get(0);
            if (c.dest.equals(c.src)) return List.of();
            return List.of(f.IRMove(f.IRTemp(c.dest), f.IRTemp(c.src)));
        }

        Map<String, String> destToSrc = new LinkedHashMap<>();
        for (Copy c : copies) destToSrc.put(c.dest, c.src);

        var result = new ArrayList<IRStmt>();
        var emitted = new LinkedHashSet<String>();

        // Emit non-cycle copies in topological order
        boolean progress = true;
        while (progress) {
            progress = false;
            for (Copy c : copies) {
                if (emitted.contains(c.dest)) continue;
                if (c.dest.equals(c.src)) { emitted.add(c.dest); progress = true; continue; }
                // Safe to emit if no un-emitted copy reads from c.dest
                boolean safe = copies.stream()
                    .noneMatch(other -> !other.dest.equals(c.dest) && other.src.equals(c.dest) && !emitted.contains(other.dest));
                if (safe) {
                    result.add(f.IRMove(f.IRTemp(c.dest), f.IRTemp(c.src)));
                    emitted.add(c.dest);
                    progress = true;
                }
            }
        }

        // Remaining copies form cycles — break each with a fresh temp
        for (Copy c : copies) {
            if (emitted.contains(c.dest)) continue;

            String tmp = freshTemp();
            result.add(f.IRMove(f.IRTemp(tmp), f.IRTemp(c.src)));
            result.add(f.IRMove(f.IRTemp(c.dest), f.IRTemp(c.src)));
            emitted.add(c.dest);

            // Walk the cycle
            String cursor = c.src;
            while (!emitted.contains(cursor) && destToSrc.containsKey(cursor)) {
                String cursorSrc = destToSrc.get(cursor);
                if (cursorSrc.equals(c.src)) {
                    result.add(f.IRMove(f.IRTemp(cursor), f.IRTemp(tmp)));
                } else {
                    result.add(f.IRMove(f.IRTemp(cursor), f.IRTemp(cursorSrc)));
                }
                emitted.add(cursor);
                cursor = cursorSrc;
            }
        }

        return List.copyOf(result);
    }

    private record PhiInfo(String dest, Map<String, String> sources) {}
    private record Copy(String dest, String src) {}
}
