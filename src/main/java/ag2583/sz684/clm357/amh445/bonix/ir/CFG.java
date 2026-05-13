package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/// Control flow graph for a single function's lowered IR.
///
/// Each node is a [BasicBlock] with a label, body statements, and an
/// optional terminal (jump/cjump/return). Predecessor and successor maps
/// are bidirectional. The entry block is the first block in the list.
public final class CFG {

    private static final String SYNTHETIC_BLOCK_PREFIX = "_cfg_bb";

    private final List<BasicBlock> blocks;
    private final Map<String, BasicBlock> labelToBlock;
    private final Map<String, Set<String>> successors;
    private final Map<String, Set<String>> predecessors;
    private final BasicBlock entry;

    /// A basic block: a label, body of non-terminal statements, and an
    /// optional terminal statement (jump, cjump, or return).
    public record BasicBlock(String label, List<IRStmt> body, Maybe<IRStmt> terminal) {
        public BasicBlock {
            body = List.copyOf(body);
        }

        /// All statements in order: body followed by terminal (if present).
        public List<IRStmt> allStmts() {
            if (terminal instanceof Maybes.Some<IRStmt>(var t)) {
                var all = new ArrayList<IRStmt>(body.size() + 1);
                all.addAll(body);
                all.add(t);
                return List.copyOf(all);
            }
            return body;
        }

        /// Render this block as a single Graphviz node definition.
        ///
        /// The node is keyed by the block's label, drawn as a left-justified
        /// box whose first line is the label and remaining lines are the
        /// block's statements (body followed by the terminal, if any).
        public String toDot() {
            var sb = new StringBuilder();
            sb.append('"').append(escapeDotString(label)).append('"');
            sb.append(" [shape=box, fontname=\"monospace\", label=\"");
            sb.append(escapeDotString(label)).append(":\\l");
            for (IRStmt s : body) sb.append(escapeDotString(oneLineSExp(s))).append("\\l");
            if (terminal instanceof Maybes.Some<IRStmt>(var t)) {
                sb.append(escapeDotString(oneLineSExp(t))).append("\\l");
            }
            sb.append("\"];");
            return sb.toString();
        }

        private static String oneLineSExp(IRStmt s) {
            return s.toSExp().replaceAll("\\s+", " ").trim();
        }
    }

    private CFG(List<BasicBlock> blocks, Map<String, BasicBlock> labelToBlock,
                Map<String, Set<String>> successors, Map<String, Set<String>> predecessors,
                BasicBlock entry) {
        this.blocks = List.copyOf(blocks);
        this.labelToBlock = Map.copyOf(labelToBlock);
        this.successors = successors;
        this.predecessors = predecessors;
        this.entry = entry;
    }

    public List<BasicBlock> blocks() { return blocks; }
    public Map<String, BasicBlock> labelToBlock() { return labelToBlock; }
    public Set<String> successors(String label) { return successors.getOrDefault(label, Set.of()); }
    public Set<String> predecessors(String label) { return predecessors.getOrDefault(label, Set.of()); }
    public BasicBlock entry() { return entry; }

    /// Build a CFG from a flat list of IR statements (as produced by the
    /// basic block orderer). The list should start with labels.
    public static CFG build(List<IRStmt> stmts) {
        return build(stmts, SYNTHETIC_BLOCK_PREFIX);
    }

    /// Build a CFG from a flat list of IR statements, using `syntheticLabelPrefix`
    /// for unlabeled blocks reconstructed from the flat stream.
    public static CFG build(List<IRStmt> stmts, String syntheticLabelPrefix) {
        List<BasicBlock> blocks = splitIntoBlocks(stmts, syntheticLabelPrefix);
        Map<String, BasicBlock> labelToBlock = new LinkedHashMap<>();
        for (BasicBlock b : blocks) labelToBlock.put(b.label, b);

        Map<String, Set<String>> succs = new LinkedHashMap<>();
        Map<String, Set<String>> preds = new LinkedHashMap<>();
        for (BasicBlock b : blocks) {
            succs.put(b.label, new LinkedHashSet<>());
            preds.put(b.label, new LinkedHashSet<>());
        }

        for (int i = 0; i < blocks.size(); i++) {
            BasicBlock b = blocks.get(i);
            Maybe<String> nextLabel = (i + 1 < blocks.size())
                ? Maybe.some(blocks.get(i + 1).label) : Maybe.none();

            b.terminal.thenElse(
                terminal -> {
                    switch (terminal) {
                        case IRJump(IRName(var target)) -> addEdge(succs, preds, b.label, target);
                        case IRCJump cj -> {
                            addEdge(succs, preds, b.label, cj.trueLabel());
                            if (cj.hasFalseLabel()) {
                                addEdge(succs, preds, b.label, cj.falseLabel());
                            } else {
                                nextLabel.thenDo(nl -> addEdge(succs, preds, b.label, nl));
                            }
                        }
                        case IRReturn _ -> {}
                        default -> nextLabel.thenDo(nl -> addEdge(succs, preds, b.label, nl));
                    }
                },
                () -> nextLabel.thenDo(nl -> addEdge(succs, preds, b.label, nl))
            );
        }

        return new CFG(blocks, labelToBlock, succs, preds, blocks.get(0));
    }

    /// Flatten the CFG back into a list of IR statements, preserving block order.
    public List<IRStmt> flatten() {
        var stmts = new ArrayList<IRStmt>();
        IRNodeFactory f = new IRNodeFactory_c();
        for (BasicBlock b : blocks) {
            stmts.add(f.IRLabel(b.label));
            stmts.addAll(b.body);
            b.terminal.thenDo(stmts::add);
        }
        return List.copyOf(stmts);
    }

    /// Returns block labels in reverse postorder (useful for iterative dataflow).
    public List<String> reversePostOrder() {
        var visited = new LinkedHashSet<String>();
        var postOrder = new ArrayList<String>();
        dfsPostOrder(entry.label, visited, postOrder);
        var rpo = new ArrayList<String>(postOrder.size());
        for (int i = postOrder.size() - 1; i >= 0; i--) rpo.add(postOrder.get(i));
        return List.copyOf(rpo);
    }

    private void dfsPostOrder(String label, Set<String> visited, List<String> postOrder) {
        if (!visited.add(label)) return;
        for (String succ : successors(label)) {
            dfsPostOrder(succ, visited, postOrder);
        }
        postOrder.add(label);
    }

    private static void addEdge(Map<String, Set<String>> succs, Map<String, Set<String>> preds,
                                String from, String to) {
        succs.computeIfAbsent(from, _ -> new LinkedHashSet<>()).add(to);
        preds.computeIfAbsent(to, _ -> new LinkedHashSet<>()).add(from);
    }

    /// Split a flat statement list into basic blocks. A new block starts at
    /// every [IRLabel]; jump/cjump/return terminates a block.
    private static List<BasicBlock> splitIntoBlocks(List<IRStmt> stmts,
                                                    String syntheticLabelPrefix) {
        String prefix = Objects.requireNonNull(syntheticLabelPrefix);
        List<BasicBlock> blocks = new ArrayList<>();
        Maybe<String> currentLabel = Maybe.none();
        List<IRStmt> body = new ArrayList<>();
        int syntheticLabelCounter = 0;

        for (IRStmt stmt : stmts) {
            if (stmt instanceof IRLabel(String name)) {
                if (currentLabel instanceof Maybes.Some<String>(var cl)) {
                    blocks.add(new BasicBlock(cl, List.copyOf(body), Maybe.none()));
                }
                body = new ArrayList<>();
                currentLabel = Maybe.some(name);
            } else if (isTerminal(stmt)) {
                String label = currentLabel instanceof Maybes.Some<String>(var cl)
                    ? cl
                    : nextSyntheticLabel(prefix, syntheticLabelCounter++);
                blocks.add(new BasicBlock(label, List.copyOf(body), Maybe.some(stmt)));
                body = new ArrayList<>();
                currentLabel = Maybe.none();
            } else {
                if (!currentLabel.isPresent()) {
                    currentLabel = Maybe.some(nextSyntheticLabel(prefix, syntheticLabelCounter++));
                }
                body.add(stmt);
            }
        }
        if (currentLabel instanceof Maybes.Some<String>(var cl) && !body.isEmpty()) {
            blocks.add(new BasicBlock(cl, body, Maybe.none()));
        }

        return blocks;
    }

    private static boolean isTerminal(IRStmt stmt) {
        return stmt instanceof IRJump || stmt instanceof IRCJump || stmt instanceof IRReturn;
    }

    private static String nextSyntheticLabel(String prefix, int counter) {
        return prefix + counter;
    }

    /// Render this CFG as a Graphviz `digraph`.
    ///
    /// Each basic block becomes a node (see [BasicBlock#toDot]); each
    /// successor relation becomes a directed edge. Block insertion order
    /// is preserved so the entry block is emitted first.
    public String toDot() {
        var sb = new StringBuilder();
        sb.append("digraph CFG {\n");
        sb.append("  node [shape=box, fontname=\"monospace\"];\n");
        for (BasicBlock b : blocks) {
            sb.append("  ").append(b.toDot()).append('\n');
        }
        for (BasicBlock b : blocks) {
            for (String succ : successors(b.label())) {
                sb.append("  \"").append(escapeDotString(b.label()))
                  .append("\" -> \"").append(escapeDotString(succ)).append("\";\n");
            }
        }
        sb.append("}\n");
        return sb.toString();
    }

    /// Escape characters that would break a Graphviz quoted string.
    private static String escapeDotString(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
