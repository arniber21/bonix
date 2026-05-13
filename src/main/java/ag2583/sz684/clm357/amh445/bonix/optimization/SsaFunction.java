package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRBinOp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCall;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCallStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRConst;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRESeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRExpr;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRFuncDecl;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRGet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRJump;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRLabel;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMem;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRMove;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRName;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRPhi;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRReturn;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSeq;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRSet;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRStmt;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRTemp;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRUndef;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNodeFactory_c;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/// Immutable SSA-function wrapper with block/statement lookup and rewrite helpers.
public final class SsaFunction {

    private final String name;
    private final String syntheticLabelPrefix;
    private final CFG cfg;

    public SsaFunction(String name, String syntheticLabelPrefix, CFG cfg) {
        this.name = name;
        this.syntheticLabelPrefix = syntheticLabelPrefix;
        this.cfg = cfg;
    }

    public static SsaFunction fromFunction(IRFuncDecl function, String syntheticLabelPrefix) {
        List<IRStmt> stmts = function.body() instanceof IRSeq(var seq)
            ? seq
            : List.of(function.body());
        return new SsaFunction(function.name(), syntheticLabelPrefix, CFG.build(stmts, syntheticLabelPrefix));
    }

    public String name() {
        return name;
    }

    public String syntheticLabelPrefix() {
        return syntheticLabelPrefix;
    }

    public CFG cfg() {
        return cfg;
    }

    public Optional<CFG.BasicBlock> block(String label) {
        return Optional.ofNullable(cfg.labelToBlock().get(label));
    }

    public Optional<IRStmt> statement(StmtSite site) {
        CFG.BasicBlock block = cfg.labelToBlock().get(site.blockLabel());
        if (block == null) {
            return Optional.empty();
        }
        List<IRStmt> stmts = block.allStmts();
        if (site.stmtIndex() < 0 || site.stmtIndex() >= stmts.size()) {
            return Optional.empty();
        }
        return Optional.of(stmts.get(site.stmtIndex()));
    }

    public List<StmtSite> statementSites() {
        List<StmtSite> sites = new ArrayList<>();
        for (CFG.BasicBlock block : cfg.blocks()) {
            List<IRStmt> stmts = block.allStmts();
            for (int i = 0; i < stmts.size(); i++) {
                sites.add(new StmtSite(block.label(), i));
            }
        }
        return List.copyOf(sites);
    }

    public List<IRPhi> phis(String label) {
        CFG.BasicBlock block = cfg.labelToBlock().get(label);
        if (block == null) {
            return List.of();
        }
        return block.body().stream()
            .takeWhile(IRPhi.class::isInstance)
            .map(IRPhi.class::cast)
            .toList();
    }

    public SsaFunction replaceStatement(StmtSite site, List<IRStmt> replacement) {
        return rewriteStatement(site, replacement, RewriteMode.REPLACE);
    }

    public SsaFunction insertBefore(StmtSite site, List<IRStmt> inserted) {
        return rewriteStatement(site, inserted, RewriteMode.INSERT_BEFORE);
    }

    public SsaFunction insertAfter(StmtSite site, List<IRStmt> inserted) {
        return rewriteStatement(site, inserted, RewriteMode.INSERT_AFTER);
    }

    public SsaFunction deleteStatement(StmtSite site) {
        return rewriteStatement(site, List.of(), RewriteMode.DELETE);
    }

    public SsaFunction canonicalize() {
        return rebuild(cfg.blocks());
    }

    public IRFuncDecl toFunction(IRNodeFactory factory) {
        return factory.IRFuncDecl(name, factory.IRSeq(cfg.flatten()));
    }

    public SsaFunction rebuild(List<CFG.BasicBlock> blocks) {
        return new SsaFunction(name, syntheticLabelPrefix, CFG.build(flattenBlocks(blocks), syntheticLabelPrefix));
    }

    public Set<String> defsOf(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(IRTemp(var temp), _) -> Set.of(temp);
            case IRPhi(var dest, _) -> Set.of(dest);
            // Mirror SSAConstructor: a call with nRet=N implicitly defines _RV1..._RVN.
            case IRCallStmt(_, long nRet, _) -> {
                if (nRet <= 0) yield Set.of();
                Set<String> defs = new java.util.LinkedHashSet<>();
                for (int i = 1; i <= (int) nRet; i++) defs.add("_RV" + i);
                yield Set.copyOf(defs);
            }
            default -> Set.of();
        };
    }

    public Set<String> usesOf(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(var target, var source) -> union(usesOf(target), usesOf(source));
            case IRCJump(var cond, _, _) -> usesOf(cond);
            case IRReturn(var rets) -> rets.stream().map(this::usesOf).collect(
                LinkedHashSet::new, Set::addAll, Set::addAll);
            case IRCallStmt(var target, _, var args) -> {
                Set<String> uses = new LinkedHashSet<>(usesOf(target));
                args.forEach(arg -> uses.addAll(usesOf(arg)));
                yield Set.copyOf(uses);
            }
            case IRExp(var expr) -> usesOf(expr);
            case IRSet(_, var value) -> usesOf(value);
            case IRPhi(_, var sources) -> Set.copyOf(sources.values());
            default -> Set.of();
        };
    }

    public Set<String> usesOf(IRExpr expr) {
        return switch (expr) {
            case IRTemp(var name) -> Set.of(name);
            case IRBinOp(_, var left, var right) -> union(usesOf(left), usesOf(right));
            case IRMem(var inner, _) -> usesOf(inner);
            case IRCall(var target, var args) -> {
                Set<String> uses = new LinkedHashSet<>(usesOf(target));
                args.forEach(arg -> uses.addAll(usesOf(arg)));
                yield Set.copyOf(uses);
            }
            case IRConst _, IRName _, IRGet _, IRUndef _ -> Set.of();
            case IRESeq _ -> throw new IllegalStateException("IRESeq should not appear in lowered SSA IR");
        };
    }

    private SsaFunction rewriteStatement(StmtSite site, List<IRStmt> rewrite, RewriteMode mode) {
        List<CFG.BasicBlock> rewritten = new ArrayList<>(cfg.blocks().size());
        boolean updated = false;
        for (CFG.BasicBlock block : cfg.blocks()) {
            if (!block.label().equals(site.blockLabel())) {
                rewritten.add(block);
                continue;
            }
            rewritten.add(rewriteBlock(block, site.stmtIndex(), rewrite, mode));
            updated = true;
        }
        if (!updated) {
            throw new IllegalArgumentException("Unknown block label: " + site.blockLabel());
        }
        return rebuild(rewritten);
    }

    private CFG.BasicBlock rewriteBlock(
        CFG.BasicBlock block,
        int stmtIndex,
        List<IRStmt> rewrite,
        RewriteMode mode
    ) {
        List<IRStmt> allStmts = new ArrayList<>(block.allStmts());
        if (stmtIndex < 0 || stmtIndex >= allStmts.size()) {
            throw new IllegalArgumentException("Invalid stmt index " + stmtIndex + " for block " + block.label());
        }

        boolean targetIsTerminal = stmtIndex == allStmts.size() - 1 && isTerminal(allStmts.getLast());
        if (mode == RewriteMode.INSERT_AFTER && targetIsTerminal && !rewrite.isEmpty()) {
            throw new IllegalArgumentException("Cannot insert statements after a terminal");
        }

        int insertionIndex = switch (mode) {
            case INSERT_BEFORE, REPLACE, DELETE -> stmtIndex;
            case INSERT_AFTER -> stmtIndex + 1;
        };

        if (mode == RewriteMode.REPLACE || mode == RewriteMode.DELETE) {
            allStmts.remove(stmtIndex);
        }
        allStmts.addAll(insertionIndex, rewrite);
        return blockFromStatements(block.label(), allStmts);
    }

    private CFG.BasicBlock blockFromStatements(String label, List<IRStmt> stmts) {
        Maybe<IRStmt> terminal = Maybe.none();
        List<IRStmt> body = new ArrayList<>(stmts);
        if (!body.isEmpty() && isTerminal(body.getLast())) {
            terminal = Maybe.some(body.removeLast());
        }
        return new CFG.BasicBlock(label, normalizeBody(body), terminal);
    }

    private List<IRStmt> normalizeBody(List<IRStmt> body) {
        List<IRStmt> phis = new ArrayList<>();
        List<IRStmt> rest = new ArrayList<>();
        for (IRStmt stmt : body) {
            if (isTerminal(stmt)) {
                throw new IllegalArgumentException("Terminal statements must remain at block end");
            }
            if (stmt instanceof IRPhi) {
                phis.add(stmt);
            } else {
                rest.add(stmt);
            }
        }
        List<IRStmt> normalized = new ArrayList<>(phis.size() + rest.size());
        normalized.addAll(phis);
        normalized.addAll(rest);
        return List.copyOf(normalized);
    }

    private List<IRStmt> flattenBlocks(List<CFG.BasicBlock> blocks) {
        IRNodeFactory factory = new IRNodeFactory_c();
        List<IRStmt> stmts = new ArrayList<>();
        for (CFG.BasicBlock block : blocks) {
            stmts.add(factory.IRLabel(block.label()));
            stmts.addAll(normalizeBody(block.body()));
            block.terminal().thenDo(stmts::add);
        }
        return List.copyOf(stmts);
    }

    private static boolean isTerminal(IRStmt stmt) {
        return stmt instanceof IRJump || stmt instanceof IRCJump || stmt instanceof IRReturn;
    }

    private static Set<String> union(Set<String> left, Set<String> right) {
        Set<String> result = new LinkedHashSet<>(left);
        result.addAll(right);
        return Set.copyOf(result);
    }

    private enum RewriteMode {
        REPLACE,
        INSERT_BEFORE,
        INSERT_AFTER,
        DELETE
    }
}
