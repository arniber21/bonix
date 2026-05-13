package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Control-flow graph over a function's abstract assembly. Each block is a
/// maximal run of straight-line instructions ending at a label, jump, or the
/// end of the list.
///
/// Edge construction:
/// - A non-jump fall-through to the next instruction (which must be a label)
///   creates a successor edge.
/// - A jump's [Instruction.Jump#possibleTargets] enumerates labels jumped to.
/// - `call` instructions (`OpCode.CALL`) are treated as fall-through: they
///   return to the next instruction. Caller-saved interference at calls is
///   added separately by the interference-graph builder.
/// - `ret` instructions terminate the function and have no successors.
public final class AsmCFG {

    /// A basic block in the assembly CFG. Stored by label.
    public record Block(String label, int startIdx, int endIdxExclusive) {}

    private final List<Instruction> instructions;
    private final List<Block> blocks;
    private final Map<String, Block> labelToBlock;
    private final Map<String, Set<String>> successors;
    private final Map<String, Set<String>> predecessors;
    private final String entryLabel;

    private AsmCFG(List<Instruction> instructions, List<Block> blocks,
                   Map<String, Block> labelToBlock,
                   Map<String, Set<String>> successors,
                   Map<String, Set<String>> predecessors,
                   String entryLabel) {
        this.instructions = instructions;
        this.blocks = blocks;
        this.labelToBlock = labelToBlock;
        this.successors = successors;
        this.predecessors = predecessors;
        this.entryLabel = entryLabel;
    }

    public List<Instruction> instructions() { return instructions; }
    public List<Block> blocks() { return blocks; }
    public Block block(String label) { return labelToBlock.get(label); }
    public Set<String> successors(String label) {
        return successors.getOrDefault(label, Set.of());
    }
    public Set<String> predecessors(String label) {
        return predecessors.getOrDefault(label, Set.of());
    }
    public String entryLabel() { return entryLabel; }

    /// Build a CFG from a flat instruction list. Labels start new blocks; a
    /// synthetic entry label `__entry` is created if the list does not begin
    /// with a [Instruction.Label].
    public static AsmCFG build(List<Instruction> instructions) {
        List<Block> blocks = new ArrayList<>();
        Map<String, Block> labelToBlock = new LinkedHashMap<>();

        String entry;
        if (!instructions.isEmpty() && instructions.get(0) instanceof Instruction.Label l) {
            entry = l.name();
        } else {
            entry = "__entry";
        }

        // Pass 1: split into blocks
        int i = 0;
        int n = instructions.size();
        // If first insn is not a label, the entry block starts at index 0
        if (!(n > 0 && instructions.get(0) instanceof Instruction.Label)) {
            int end = nextBoundary(instructions, 0);
            Block b = new Block(entry, 0, end);
            blocks.add(b);
            labelToBlock.put(entry, b);
            i = end;
        }
        while (i < n) {
            // i should be at a label
            if (!(instructions.get(i) instanceof Instruction.Label lbl)) {
                // Unreachable straight-line code after terminator: synthesize a label.
                String synth = "__bb" + i;
                int end = nextBoundary(instructions, i);
                Block b = new Block(synth, i, end);
                blocks.add(b);
                labelToBlock.put(synth, b);
                i = end;
                continue;
            }
            int end = nextBoundary(instructions, i);
            Block b = new Block(lbl.name(), i, end);
            blocks.add(b);
            labelToBlock.put(lbl.name(), b);
            i = end;
        }

        // Pass 2: build edges
        Map<String, Set<String>> succs = new LinkedHashMap<>();
        Map<String, Set<String>> preds = new LinkedHashMap<>();
        for (Block b : blocks) {
            succs.put(b.label, new LinkedHashSet<>());
            preds.put(b.label, new LinkedHashSet<>());
        }

        for (int b = 0; b < blocks.size(); b++) {
            Block block = blocks.get(b);
            if (block.startIdx == block.endIdxExclusive) continue;
            Instruction last = instructions.get(block.endIdxExclusive - 1);

            switch (last) {
                case Instruction.Jump j -> {
                    if (j.opcode() == Instruction.OpCode.RET) {
                        // No successors.
                    } else if (j.opcode() == Instruction.OpCode.CALL) {
                        // Calls fall through to the next block.
                        addFallThrough(blocks, b, succs, preds);
                    } else if (j.opcode() == Instruction.OpCode.JMP) {
                        for (String t : j.possibleTargets()) {
                            link(succs, preds, block.label, t);
                        }
                    } else {
                        // Conditional jump: explicit targets + fall-through.
                        for (String t : j.possibleTargets()) {
                            link(succs, preds, block.label, t);
                        }
                        addFallThrough(blocks, b, succs, preds);
                    }
                }
                default -> addFallThrough(blocks, b, succs, preds);
            }
        }

        return new AsmCFG(instructions, List.copyOf(blocks),
                Map.copyOf(labelToBlock), succs, preds, entry);
    }

    /// Find the index after the next block terminator starting at `from`. A
    /// terminator is a [Instruction.Jump] (any opcode). The block also ends
    /// when the next instruction is a [Instruction.Label] (entering a new
    /// block).
    private static int nextBoundary(List<Instruction> insns, int from) {
        for (int i = from; i < insns.size(); i++) {
            if (insns.get(i) instanceof Instruction.Jump) return i + 1;
            if (i > from && insns.get(i) instanceof Instruction.Label) return i;
        }
        return insns.size();
    }

    private static void addFallThrough(List<Block> blocks, int b,
            Map<String, Set<String>> succs, Map<String, Set<String>> preds) {
        if (b + 1 < blocks.size()) {
            link(succs, preds, blocks.get(b).label, blocks.get(b + 1).label);
        }
    }

    private static void link(Map<String, Set<String>> succs,
                             Map<String, Set<String>> preds,
                             String from, String to) {
        succs.computeIfAbsent(from, k -> new LinkedHashSet<>()).add(to);
        preds.computeIfAbsent(to, k -> new LinkedHashSet<>()).add(from);
    }
}
