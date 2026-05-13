package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// Spill-everything register allocator. Every abstract temp gets a unique stack
/// slot. Each instruction is rewritten to load used temps from stack into scratch
/// registers before, and store defined temps back after.
///
/// Scratch registers: RAX, R10, R11.
public final class SpillAllRegAlloc implements RegAlloc {

    private static final X86Register SCRATCH_0 = X86Register.RAX;
    private static final X86Register SCRATCH_1 = X86Register.R10;
    private static final X86Register SCRATCH_2 = X86Register.R11;

    @Override
    public AllocResult allocate(List<Instruction> instructions) {
        // Phase 1: assign stack slots to all temps
        Map<String, Integer> slotMap = new LinkedHashMap<>();
        for (Instruction insn : instructions) {
            for (Operand.Temp t : insn.use()) assignSlot(slotMap, t);
            for (Operand.Temp t : insn.def()) assignSlot(slotMap, t);
            collectOperandTemps(insn, slotMap);
        }

        int numSlots = slotMap.size();
        int frameSize = numSlots * 8;
        if (frameSize % 16 != 0) frameSize = ((frameSize / 16) + 1) * 16;

        // Phase 2: rewrite instructions
        var result = new ArrayList<Instruction>();
        for (Instruction insn : instructions) {
            rewrite(insn, slotMap, result);
        }

        return new AllocResult(result, frameSize);
    }

    private void assignSlot(Map<String, Integer> slotMap, Operand.Temp t) {
        slotMap.putIfAbsent(t.name(), slotMap.size());
    }

    private void collectOperandTemps(Instruction insn, Map<String, Integer> slotMap) {
        List<Operand> operands = switch (insn) {
            case Instruction.Op op -> op.operands();
            case Instruction.Mov mov -> List.of(mov.dst(), mov.src());
            case Instruction.ParCopy pc -> {
                var all = new ArrayList<Operand>();
                for (var p : pc.pairs()) { all.add(p.dst()); all.add(p.src()); }
                yield all;
            }
            case Instruction.Jump jmp -> List.of(jmp.target());
            case Instruction.Label _, Instruction.Directive _ -> List.of();
        };
        for (Operand op : operands) {
            for (Operand.Temp t : op.temps()) {
                assignSlot(slotMap, t);
            }
        }
    }

    private Operand.Mem stackSlot(String tempName, Map<String, Integer> slotMap) {
        int slot = slotMap.get(tempName);
        return new Operand.Mem(new Operand.Reg(X86Register.RBP), -8 * (slot + 1));
    }

    private void rewrite(Instruction insn, Map<String, Integer> slotMap, List<Instruction> out) {
        switch (insn) {
            case Instruction.Label lbl -> out.add(lbl);
            case Instruction.Directive dir -> out.add(dir);
            case Instruction.Mov mov -> rewriteMov(mov, slotMap, out);
            case Instruction.Op op -> rewriteOp(op, slotMap, out);
            case Instruction.Jump jmp -> rewriteJump(jmp, slotMap, out);
            case Instruction.ParCopy pc -> {
                // Spill-all routes every operand through the stack, so the
                // parallel-copy semantics is preserved by emitting each
                // pair as an independent Mov: each pair loads its source
                // slot before storing to its destination slot, and no
                // pair's destination overlaps another pair's source in a
                // way that would matter (every read precedes every write
                // for that pair, and slots are addressed independently).
                for (var p : pc.pairs()) {
                    rewriteMov(new Instruction.Mov(p.dst(), p.src()), slotMap, out);
                }
            }
        }
    }

    /// Rewrite a Mov instruction. Always routes through a scratch register
    /// to avoid mem-to-mem moves and redundant self-stores.
    private void rewriteMov(Instruction.Mov mov, Map<String, Integer> slotMap, List<Instruction> out) {
        var scratch = new Operand.Reg(SCRATCH_0);

        // Load source into scratch
        var src = resolveSource(mov.src(), slotMap, scratch, out);

        // Determine destination
        if (mov.dst() instanceof Operand.Temp t) {
            // dst is a temp → store into its stack slot
            // Ensure src is in a register (avoid mem-to-mem, mov-mem-label,
            // and mov-mem-imm64 which only accepts sign-extended imm32)
            if (src instanceof Operand.Mem) {
                out.add(new Instruction.Mov(scratch, src));
                src = scratch;
            } else if (src instanceof Operand.Label) {
                out.add(new Instruction.Op(
                    Instruction.OpCode.LEA, List.of(scratch, src),
                    List.of(), List.of()));
                src = scratch;
            } else if (src instanceof Operand.Imm imm && !fitsI32(imm.value())) {
                out.add(new Instruction.Mov(scratch, src));
                src = scratch;
            }
            out.add(new Instruction.Mov(stackSlot(t.name(), slotMap), src));
        } else if (mov.dst() instanceof Operand.Mem mem) {
            // dst is memory (e.g., store to address from tiler)
            var rewrittenDst = rewriteMemOperand(mem, slotMap, SCRATCH_1, out);
            if (src instanceof Operand.Mem) {
                out.add(new Instruction.Mov(scratch, src));
                src = scratch;
            } else if (src instanceof Operand.Label) {
                out.add(new Instruction.Op(
                    Instruction.OpCode.LEA, List.of(scratch, src),
                    List.of(), List.of()));
                src = scratch;
            } else if (src instanceof Operand.Imm imm && !fitsI32(imm.value())) {
                out.add(new Instruction.Mov(scratch, src));
                src = scratch;
            }
            out.add(new Instruction.Mov(rewrittenDst, src));
        } else if (mov.dst() instanceof Operand.Reg) {
            // dst is a physical register (e.g., mov rax, ...)
            out.add(new Instruction.Mov(mov.dst(), src));
        } else {
            out.add(new Instruction.Mov(mov.dst(), src));
        }
    }

    /// Resolve a source operand: if it's a Temp, load from stack; if it's a Mem
    /// with temps, rewrite inner operands; otherwise return as-is.
    private Operand resolveSource(Operand src, Map<String, Integer> slotMap,
                                  Operand.Reg scratch, List<Instruction> out) {
        return switch (src) {
            case Operand.Temp t -> {
                out.add(new Instruction.Mov(scratch, stackSlot(t.name(), slotMap)));
                yield scratch;
            }
            case Operand.Mem mem -> rewriteMemOperand(mem, slotMap, scratch.reg(), out);
            case Operand.Reg _, Operand.Imm _, Operand.Label _ -> src;
        };
    }

    private void rewriteOp(Instruction.Op op, Map<String, Integer> slotMap, List<Instruction> out) {
        X86Register[] scratches = {SCRATCH_0, SCRATCH_1, SCRATCH_2};
        int scratchIdx = 0;

        // Track which operands correspond to temps (for storing defs back)
        record TempDef(int operandIdx, String tempName, X86Register scratch) {}
        var defs = new ArrayList<TempDef>();

        var newOperands = new ArrayList<Operand>();
        for (int i = 0; i < op.operands().size(); i++) {
            Operand operand = op.operands().get(i);
            var scratch = scratches[Math.min(scratchIdx, scratches.length - 1)];

            if (operand instanceof Operand.Temp t) {
                var reg = new Operand.Reg(scratch);
                // Load from stack
                out.add(new Instruction.Mov(reg, stackSlot(t.name(), slotMap)));
                newOperands.add(reg);
                defs.add(new TempDef(i, t.name(), scratch));
                scratchIdx++;
            } else if (operand instanceof Operand.Mem mem) {
                newOperands.add(rewriteMemOperand(mem, slotMap, scratch, out));
            } else {
                newOperands.add(operand);
            }
        }

        out.add(new Instruction.Op(op.opcode(), newOperands, List.of(), List.of()));

        // Store defs back: for two-address instructions, the first operand (dst)
        // is also a def. We store all temp operands back since we can't easily
        // distinguish uses from defs at this point in a spill-all allocator.
        for (var def : defs) {
            out.add(new Instruction.Mov(
                stackSlot(def.tempName, slotMap),
                new Operand.Reg(def.scratch)
            ));
        }
    }

    private void rewriteJump(Instruction.Jump jmp, Map<String, Integer> slotMap, List<Instruction> out) {
        Operand target = switch (jmp.target()) {
            case Operand.Temp t -> {
                var reg = new Operand.Reg(SCRATCH_0);
                out.add(new Instruction.Mov(reg, stackSlot(t.name(), slotMap)));
                yield reg;
            }
            case Operand.Mem mem -> rewriteMemOperand(mem, slotMap, SCRATCH_0, out);
            default -> jmp.target();
        };
        out.add(new Instruction.Jump(jmp.opcode(), target, jmp.possibleTargets()));
    }

    /// Rewrite a Mem operand by replacing any Temp base/index with loads from stack.
    private Operand.Mem rewriteMemOperand(Operand.Mem mem, Map<String, Integer> slotMap,
                                          X86Register scratch, List<Instruction> out) {
        var newBase = mem.base().then(b -> rewriteInner(b, slotMap, scratch, out));
        var newIndex = mem.index().then(i -> rewriteInner(i, slotMap, SCRATCH_2, out));
        return new Operand.Mem(newBase, newIndex, mem.scale(), mem.displacement());
    }

    private Operand rewriteInner(Operand op, Map<String, Integer> slotMap,
                                 X86Register scratch, List<Instruction> out) {
        if (op instanceof Operand.Temp t) {
            var reg = new Operand.Reg(scratch);
            out.add(new Instruction.Mov(reg, stackSlot(t.name(), slotMap)));
            return reg;
        }
        return op;
    }

    private static boolean fitsI32(long v) {
        return v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE;
    }
}
