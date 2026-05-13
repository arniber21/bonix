package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/// Reorders basic blocks to produce canonical IR: CJump false targets fall through,
/// redundant jumps are removed, and explicit jumps are added where needed.
public final class BasicBlockOrderer {

    private final IRNodeFactory f = new IRNodeFactory_c();
    private int bbCounter = 0;

    private record BasicBlock(
        String label,
        List<IRStmt> body,
        Maybe<IRStmt> terminal,
        Maybe<String> fallThroughLabel
    ) {}

    /// Reorders each function body in the compilation unit to produce canonical IR.
    public IRCompUnit reorder(IRCompUnit compUnit) {
        Map<String, IRFuncDecl> reordered = compUnit.functions().values().stream()
            .map(func -> {
                List<IRStmt> stmts = func.body() instanceof IRSeq(var s) ? s : List.of(func.body());
                return f.IRFuncDecl(func.name(), f.IRSeq(reorderFunction(stmts, func.name())));
            })
            .collect(Collectors.toMap(IRFuncDecl::name, fd -> fd,
                (_, b) -> b, LinkedHashMap::new));
        return new IRCompUnit(compUnit.name(), reordered, compUnit.ctors(), compUnit.dataMap());
    }

    /// Runs all three phases: form blocks → generate traces → reassemble.
    private List<IRStmt> reorderFunction(List<IRStmt> stmts, String funcName) {
        return reassemble(generateTraces(formBasicBlocks(stmts, funcName)));
    }

    /// Splits a flat statement list into basic blocks. A new block starts at every
    /// IRLabel or after every terminal (jump/cjump/return). Blocks without a leading
    /// label get a generated `_bbN` label. Fall-through labels are computed from
    /// the original ordering.
    private List<BasicBlock> formBasicBlocks(List<IRStmt> stmts, String funcName) {
        List<BasicBlock> raw = new ArrayList<>();
        List<IRStmt> cur = new ArrayList<>();

        for (IRStmt stmt : stmts) {
            switch (stmt) {
                case IRLabel _ -> {
                    if (!cur.isEmpty()) {
                        raw.add(buildBlock(cur, Maybe.none(), funcName));
                        cur = new ArrayList<>();
                    }
                    cur.add(stmt);
                }
                case IRJump _, IRCJump _, IRReturn _ -> {
                    raw.add(buildBlock(cur, Maybe.some(stmt), funcName));
                    cur = new ArrayList<>();
                }
                default -> cur.add(stmt);
            }
        }
        if (!cur.isEmpty()) raw.add(buildBlock(cur, Maybe.none(), funcName));

        return IntStream.range(0, raw.size())
            .mapToObj(i -> {
                BasicBlock b = raw.get(i);
                Maybe<String> ft = computeFallThrough(b, raw, i);
                return new BasicBlock(b.label, b.body, b.terminal, ft);
            })
            .toList();
    }

    /// Returns the label of the block that originally followed `block` in the flat list,
    /// or none if the block has an explicit exit (jump/return) or is last.
    private Maybe<String> computeFallThrough(BasicBlock block, List<BasicBlock> raw, int i) {
        if (i + 1 >= raw.size()) return Maybe.none();
        boolean hasExplicitExit = block.terminal
            .onlyIf(t -> t instanceof IRReturn || t instanceof IRJump)
            .isPresent();
        return hasExplicitExit ? Maybe.none() : Maybe.some(raw.get(i + 1).label);
    }

    /// Constructs a BasicBlock from accumulated body stmts, prepending a generated
    /// label if the body doesn't already start with one.
    private BasicBlock buildBlock(List<IRStmt> body, Maybe<IRStmt> terminal, String funcName) {
        String label = (!body.isEmpty() && body.getFirst() instanceof IRLabel(String name))
            ? name
            : "_bb_" + funcName + "_" + bbCounter++;
        if (body.isEmpty() || !(body.getFirst() instanceof IRLabel))
            body.addFirst(f.IRLabel(label));
        return new BasicBlock(label, body, terminal, Maybe.none());
    }

    /// Greedily builds traces by iterating blocks in order and following successor
    /// edges. Each unvisited block starts a new trace that extends as far as possible.
    private List<BasicBlock> generateTraces(List<BasicBlock> blocks) {
        Map<String, BasicBlock> blockMap = blocks.stream()
            .collect(Collectors.toMap(b -> b.label, b -> b,
                (_, b) -> b, LinkedHashMap::new));

        Set<String> visited = new LinkedHashSet<>();
        List<BasicBlock> result = new ArrayList<>();

        for (BasicBlock block : blocks) {
            if (visited.contains(block.label)) continue;
            Maybe<BasicBlock> current = Maybe.some(block);
            while (current instanceof Maybes.Some(var cur) && !visited.contains(cur.label)) {
                visited.add(cur.label);
                result.add(cur);
                current = pickSuccessor(cur, blockMap, visited);
            }
        }
        return result;
    }

    /// Pick the next unvisited successor. Prefers CJump false branch for canonical fall-through.
    private Maybe<BasicBlock> pickSuccessor(BasicBlock block, Map<String, BasicBlock> blockMap,
                                             Set<String> visited) {
        return block.terminal
            .thenMaybe(terminal -> switch (terminal) {
                case IRCJump cj -> lookupUnvisited(blockMap, visited,
                        cj.hasFalseLabel() ? cj.falseLabel() : cj.trueLabel())
                    .orElseMaybe(() -> lookupUnvisited(blockMap, visited, cj.trueLabel()));
                case IRJump(IRName(var name)) -> lookupUnvisited(blockMap, visited, name);
                default -> Maybe.none();
            })
            .orElseMaybe(() -> block.fallThroughLabel
                .thenMaybe(ft -> lookupUnvisited(blockMap, visited, ft)));
    }

    /// Looks up a block by label, returning it only if not yet visited.
    private Maybe<BasicBlock> lookupUnvisited(Map<String, BasicBlock> blockMap,
                                               Set<String> visited, String label) {
        return Maybe.from(blockMap.get(label))
            .onlyIf(b -> !visited.contains(b.label));
    }

    /// Flattens reordered blocks back into a statement list, emitting canonical
    /// CJumps and inserting/removing jumps as needed.
    private List<IRStmt> reassemble(List<BasicBlock> blocks) {
        return IntStream.range(0, blocks.size())
            .mapToObj(i -> {
                BasicBlock block = blocks.get(i);
                Maybe<String> nextLabel = (i + 1 < blocks.size())
                    ? Maybe.some(blocks.get(i + 1).label) : Maybe.none();
                List<IRStmt> stmts = new ArrayList<>(block.body);
                emitTerminal(stmts, block, nextLabel);
                return stmts;
            })
            .flatMap(List::stream)
            .toList();
    }

    /// Emits the terminal for a block. If no terminal, adds an explicit jump when
    /// the original fall-through target isn't the next block in the reordered sequence.
    private void emitTerminal(List<IRStmt> out, BasicBlock block, Maybe<String> nextLabel) {
        block.terminal.thenElse(
            terminal -> {
                switch (terminal) {
                    case IRCJump cj -> emitCJump(out, cj, nextLabel);
                    case IRJump jump -> emitJump(out, jump, nextLabel);
                    default -> out.add(terminal);
                }
            },
            () -> block.fallThroughLabel
                .onlyIf(ft -> !nextLabel.contains(ft))
                .thenDo(ft -> out.add(f.IRJump(f.IRName(ft))))
        );
    }

    /// Emits a canonical CJump (no false label). If the false branch follows, just drop it.
    /// If the true branch follows, negate the condition and swap. Otherwise, add a JUMP(false).
    private void emitCJump(List<IRStmt> out, IRCJump cj, Maybe<String> nextLabel) {
        boolean falseFollows = cj.hasFalseLabel() && nextLabel.contains(cj.falseLabel());
        boolean trueFollows = nextLabel.contains(cj.trueLabel());

        if (falseFollows) {
            out.add(f.IRCJump(cj.cond(), cj.trueLabel()));
        } else if (trueFollows && cj.hasFalseLabel()) {
            out.add(f.IRCJump(f.IRBinOp(OpType.XOR, cj.cond(), f.IRConst(1)), cj.falseLabel()));
        } else {
            out.add(f.IRCJump(cj.cond(), cj.trueLabel()));
            if (cj.hasFalseLabel()) out.add(f.IRJump(f.IRName(cj.falseLabel())));
        }
    }

    /// Emits a jump, unless it's redundant (target is the immediately following label).
    private void emitJump(List<IRStmt> out, IRJump jump, Maybe<String> nextLabel) {
        boolean redundant = jump.target() instanceof IRName(var name) && nextLabel.contains(name);
        if (!redundant) out.add(jump);
    }
}
