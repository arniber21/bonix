package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.dataflow.IRSemantics;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Bottom-up call-graph fixed-point that classifies each function in the
/// module as `PURE` or `UNKNOWN` (writes mutable memory, makes an
/// external call, or transitively calls something that does).
///
/// The result is published in [EffectSummaries] so that downstream
/// per-function optimization passes can treat calls to known-pure
/// functions as side-effect-free — letting LICM hoist them out of loops,
/// GVN/CSE coalesce repeated invocations, DSE keep stores alive across
/// them, etc. Calls to functions defined outside the module (libraries,
/// runtime helpers other than the small known set) remain `UNKNOWN`.
///
/// Algorithm: start every function as `PURE`; downgrade to `UNKNOWN`
/// whenever a body statement writes mutable memory, calls a function
/// already known to be `UNKNOWN`, or calls outside the module. Iterate
/// until no further downgrades — bounded by `# functions` rounds.
public final class FunctionEffectsPass implements IrModulePass {

    /// Runtime helpers we statically know are pure-enough for our purposes.
    /// `_eta_alloc` allocates; while it touches memory, that memory is
    /// fresh and not aliased with anything pre-existing, so we treat it as
    /// pure for CSE/LICM (matching `IRSemantics.isUnknownCall`'s allowlist).
    private static final Set<String> KNOWN_RUNTIME_PURE = Set.of(
        "_eta_alloc"
    );

    @Override
    public String name() {
        return "function-effect-summaries";
    }

    @Override
    public PassResult<IRCompUnit> run(IRCompUnit module,
        AnalysisManager<IRCompUnit> analyses) {
        Map<String, EffectSummaries.Tier> summaries = compute(module);
        EffectSummaries.set(summaries);
        // This pass never rewrites the module; it only publishes analysis.
        return PassResult.unchanged(module);
    }

    private static Map<String, EffectSummaries.Tier> compute(
        IRCompUnit module) {
        Map<String, IRFuncDecl> funcs = module.functions();

        // Per-function: writes-memory directly? plus the set of out-edges.
        Map<String, Boolean> writesMem = new HashMap<>();
        Map<String, Set<String>> callees = new HashMap<>();
        for (var entry : funcs.entrySet()) {
            CalleeScan scan = new CalleeScan();
            scanStmt(entry.getValue().body(), scan);
            writesMem.put(entry.getKey(), scan.writes);
            callees.put(entry.getKey(), scan.calls);
        }

        // Initialize all in-module functions as PURE; downgrade iteratively.
        Map<String, EffectSummaries.Tier> tier = new LinkedHashMap<>();
        for (String name : funcs.keySet()) {
            tier.put(name, EffectSummaries.Tier.PURE);
        }

        boolean changed = true;
        while (changed) {
            changed = false;
            for (String name : funcs.keySet()) {
                if (tier.get(name) == EffectSummaries.Tier.UNKNOWN) continue;
                if (writesMem.getOrDefault(name, false)) {
                    tier.put(name, EffectSummaries.Tier.UNKNOWN);
                    changed = true;
                    continue;
                }
                for (String callee : callees.getOrDefault(name, Set.of())) {
                    if (KNOWN_RUNTIME_PURE.contains(callee)) continue;
                    if (IRSemantics.abiRecordConstructorName(callee).isPresent()) {
                        // Record constructors only allocate; safe.
                        continue;
                    }
                    if (!funcs.containsKey(callee)) {
                        // External — assume worst.
                        tier.put(name, EffectSummaries.Tier.UNKNOWN);
                        changed = true;
                        break;
                    }
                    if (tier.get(callee) == EffectSummaries.Tier.UNKNOWN) {
                        tier.put(name, EffectSummaries.Tier.UNKNOWN);
                        changed = true;
                        break;
                    }
                }
            }
        }
        return tier;
    }

    private static final class CalleeScan {

        boolean writes = false;
        Set<String> calls = new HashSet<>();
    }

    private static void scanStmt(IRStmt stmt, CalleeScan scan) {
        switch (stmt) {
            case IRSeq(List<IRStmt> stmts) -> {
                for (IRStmt s : stmts) scanStmt(s, scan);
            }
            case IRMove(IRMem(IRExpr addr, var memType), IRExpr src) -> {
                if (IRSemantics.writesMutableMemory(stmt)) {
                    scan.writes = true;
                }
                scanExpr(addr, scan);
                scanExpr(src, scan);
            }
            case IRMove(IRExpr target, IRExpr src) -> {
                scanExpr(target, scan);
                scanExpr(src, scan);
            }
            case IRCallStmt(IRExpr target, long _, List<IRExpr> args) -> {
                if (target instanceof IRName(String calleeName)) {
                    scan.calls.add(calleeName);
                } else {
                    // Indirect call — assume unknown (we can't summarize it).
                    scan.calls.add("__unknown_indirect__");
                }
                scanExpr(target, scan);
                for (IRExpr a : args) scanExpr(a, scan);
            }
            case IRCJump(IRExpr cond, _, _) -> scanExpr(cond, scan);
            case IRReturn(List<IRExpr> rets) -> {
                for (IRExpr r : rets) scanExpr(r, scan);
            }
            case IRExp(IRExpr e) -> scanExpr(e, scan);
            case IRSet(_, IRExpr v) -> scanExpr(v, scan);
            default -> {
                // IRLabel, IRJump, IRPhi: no side effects of interest.
            }
        }
    }

    private static void scanExpr(IRExpr expr, CalleeScan scan) {
        switch (expr) {
            case IRBinOp(_, IRExpr l, IRExpr r) -> {
                scanExpr(l, scan);
                scanExpr(r, scan);
            }
            case IRMem(IRExpr inner, var _) -> scanExpr(inner, scan);
            case IRCall(IRExpr target, List<IRExpr> args) -> {
                if (target instanceof IRName(String calleeName)) {
                    scan.calls.add(calleeName);
                } else {
                    scan.calls.add("__unknown_indirect__");
                }
                scanExpr(target, scan);
                for (IRExpr a : args) scanExpr(a, scan);
            }
            default -> {
                // Constants, temps, names, get, undef: no side effects.
            }
        }
    }
}
