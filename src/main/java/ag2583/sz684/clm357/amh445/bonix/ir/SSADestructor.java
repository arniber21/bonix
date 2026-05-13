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

        return result.stream().map(this::deVersionStmt).toList();
    }

    /// Sequentialize parallel copies, breaking cycles with fresh temps.
    ///
    /// Given a parallel copy set `{(d1, s1), (d2, s2), ...}`, produces a
    /// sequential list of moves with the same semantics.
    private List<IRStmt> sequentializeCopies(List<Copy> copies) {
        var pending = new ArrayList<Copy>();
        for (Copy copy : copies) {
            if (!copy.dest.equals(copy.src)) {
                pending.add(copy);
            }
        }
        if (pending.isEmpty()) return List.of();

        var result = new ArrayList<IRStmt>();

        while (!pending.isEmpty()) {
            boolean progress = false;
            for (int i = 0; i < pending.size(); i++) {
                Copy copy = pending.get(i);
                boolean safe = pending.stream().noneMatch(other -> other.src.equals(copy.dest));
                if (safe) {
                    result.add(f.IRMove(f.IRTemp(copy.dest), f.IRTemp(copy.src)));
                    pending.remove(i);
                    progress = true;
                    break;
                }
            }
            if (progress) continue;

            Copy cycleStart = pending.getFirst();
            String tmp = freshTemp();
            result.add(f.IRMove(f.IRTemp(tmp), f.IRTemp(cycleStart.dest)));
            for (int i = 0; i < pending.size(); i++) {
                Copy copy = pending.get(i);
                if (copy.src.equals(cycleStart.dest)) {
                    pending.set(i, new Copy(copy.dest, tmp));
                }
            }
        }

        return List.copyOf(result);
    }

    private IRStmt deVersionStmt(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(var target, var source) -> f.IRMove(deVersionExpr(target), deVersionExpr(source));
            case IRCJump(var cond, var trueLabel, var falseLabel) ->
                f.IRCJump(deVersionExpr(cond), trueLabel, falseLabel);
            case IRJump(var target) -> f.IRJump(deVersionExpr(target));
            case IRReturn(var rets) -> f.IRReturn(rets.stream().map(this::deVersionExpr).toList());
            case IRCallStmt(var target, var nReturns, var args) ->
                f.IRCallStmt(deVersionExpr(target), nReturns, args.stream().map(this::deVersionExpr).toList());
            case IRExp(var expr) -> f.IRExp(deVersionExpr(expr));
            case IRSet(var shadowVar, var value) -> f.IRSet(shadowVar, deVersionExpr(value));
            case IRLabel _, IRPhi _ -> stmt;
            case IRSeq _ -> throw new IllegalStateException("IRSeq in lowered IR");
        };
    }

    private IRExpr deVersionExpr(IRExpr expr) {
        return switch (expr) {
            case IRTemp(var name) -> f.IRTemp(stripVersion(name));
            case IRBinOp(var op, var left, var right) ->
                f.IRBinOp(op, deVersionExpr(left), deVersionExpr(right));
            case IRMem(var inner, var memType) -> new IRMem(deVersionExpr(inner), memType);
            case IRCall(var target, var args) ->
                f.IRCall(deVersionExpr(target), args.stream().map(this::deVersionExpr).toList());
            case IRESeq _ -> throw new IllegalStateException("IRESeq in lowered IR");
            case IRGet(var shadowVar) -> f.IRGet(shadowVar);
            case IRConst _, IRName _, IRUndef _ -> expr;
        };
    }

    private String stripVersion(String name) {
        int marker = name.lastIndexOf("_v");
        if (marker < 0 || marker + 2 >= name.length()) return name;
        for (int i = marker + 2; i < name.length(); i++) {
            if (!Character.isDigit(name.charAt(i))) {
                return name;
            }
        }
        return name.substring(0, marker);
    }

    private record PhiInfo(String dest, Map<String, String> sources) {}
    private record Copy(String dest, String src) {}
}
