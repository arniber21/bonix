package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.backend.Operand.X86Register;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRData;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/// Emits Intel-syntax x86-64 assembly text from allocated instruction lists.
///
/// Frame layout, per function:
///
/// ```
/// [rbp + 16+]    : caller's stack args
/// [rbp + 8]      : return address          (pushed by `call`)
/// [rbp + 0]      : saved rbp
/// [rbp - 8*i]    : saved CSR slot i        (one per used callee-saved)
/// [rbp - 8*(c+1) .. rbp - 8*c - frameSize] : spill slots
/// rsp            : bottom of frame
/// ```
///
/// `c = usedCalleeSaved.size()`. `totalFrame = frameSize + 8*c`, aligned
/// up to 16. The emitter shifts every negative rbp-relative displacement
/// in the body by `-8*c` so spill accesses skip past the saved-CSR area;
/// positive displacements (stack args) pass through untouched.
public final class AssemblyEmitter {

    /// Emit the full assembly file for a compilation unit.
    public String emit(IRCompUnit compUnit, Map<String, RegAlloc.AllocResult> allocatedFunctions) {
        var sb = new StringBuilder();
        sb.append(".intel_syntax noprefix\n");
        sb.append(".text\n");

        for (var entry : allocatedFunctions.entrySet()) {
            emitFunction(entry.getKey(), entry.getValue(), sb);
        }

        // Data section
        if (!compUnit.dataMap().isEmpty()) {
            sb.append(".data\n");
            for (var entry : compUnit.dataMap().entrySet()) {
                IRData data = entry.getValue();
                sb.append(".align 8\n");
                sb.append(data.name()).append(":\n");
                for (long val : data.data()) {
                    sb.append("    .quad ").append(val).append('\n');
                }
            }
        }

        return sb.toString();
    }

    private void emitFunction(String funcName, RegAlloc.AllocResult alloc,
                              StringBuilder sb) {
        sb.append(".globl ").append(funcName).append('\n');
        sb.append(funcName).append(":\n");

        List<X86Register> csrOrder = alloc.usedCalleeSaved().stream()
                .sorted(Comparator.comparing(X86Register::ordinal))
                .toList();
        int csrCount = csrOrder.size();
        int totalFrame = alignFrame16(alloc.frameSize() + 8 * csrCount);

        // Prologue.
        sb.append("    push rbp\n");
        sb.append("    mov rbp, rsp\n");
        if (totalFrame > 0) {
            sb.append("    sub rsp, ").append(totalFrame).append('\n');
        }
        // Save callee-saveds via mov-to-frame-slot (not push), so spill
        // offsets remain stable regardless of where the save happens.
        for (int k = 0; k < csrCount; k++) {
            sb.append("    mov qword ptr [rbp - ").append(8 * (k + 1))
              .append("], ").append(csrOrder.get(k).toAssembly()).append('\n');
        }

        // Body.
        for (Instruction insn : alloc.instructions()) {
            emitInstruction(insn, sb, csrCount, csrOrder);
        }
        sb.append('\n');
    }

    /// Round `bytes` up to a multiple of 16. Stack alignment requirement
    /// of the SysV ABI: rsp must be 16-aligned at every `call`.
    private static int alignFrame16(int bytes) {
        if (bytes % 16 == 0) return bytes;
        return ((bytes / 16) + 1) * 16;
    }

    private void emitInstruction(Instruction insn, StringBuilder sb,
                                 int csrCount, List<X86Register> csrOrder) {
        switch (insn) {
            case Instruction.Label lbl -> sb.append(lbl.name()).append(":\n");
            case Instruction.Directive dir -> sb.append(dir.text()).append('\n');
            case Instruction.ParCopy _ -> throw new IllegalStateException(
                    "ParCopy must be lowered by the register allocator before emission");
            case Instruction.Mov mov -> {
                sb.append("    mov ");
                appendOperand(mov.dst(), sb, csrCount);
                sb.append(", ");
                appendOperand(mov.src(), sb, csrCount);
                sb.append('\n');
            }
            case Instruction.Jump jmp -> {
                sb.append("    ").append(jmp.opcode().toAssembly()).append(' ');
                appendOperand(jmp.target(), sb, csrCount);
                sb.append('\n');
            }
            case Instruction.Op op -> {
                if (op.opcode() == OpCode.LEAVE) {
                    // Restore CSRs in reverse save order, then tear down
                    // the frame via `leave` (= mov rsp, rbp; pop rbp).
                    for (int k = csrOrder.size() - 1; k >= 0; k--) {
                        sb.append("    mov ")
                          .append(csrOrder.get(k).toAssembly())
                          .append(", qword ptr [rbp - ")
                          .append(8 * (k + 1)).append("]\n");
                    }
                    sb.append("    leave\n");
                    break;
                }
                // Special case: lea reg, label → lea reg, [rip + label]
                if (op.opcode() == OpCode.LEA && op.operands().size() == 2
                        && op.operands().get(1) instanceof Operand.Label lbl) {
                    sb.append("    lea ");
                    appendOperand(op.operands().get(0), sb, csrCount);
                    sb.append(", [rip + ").append(lbl.name()).append("]\n");
                    break;
                }
                sb.append("    ").append(op.opcode().toAssembly());
                var operands = op.operands();
                if (!operands.isEmpty()) {
                    sb.append(' ');
                    boolean useByte = SETCC_OPCODES.contains(op.opcode());
                    boolean isMOVZX = op.opcode() == OpCode.MOVZX;
                    for (int i = 0; i < operands.size(); i++) {
                        if (i > 0) sb.append(", ");
                        // setcc operand is byte; movzx second operand is byte
                        if (useByte || (isMOVZX && i == 1)) {
                            appendByteOperand(operands.get(i), sb, csrCount);
                        } else {
                            appendOperand(operands.get(i), sb, csrCount);
                        }
                    }
                }
                sb.append('\n');
            }
        }
    }

    private static final Set<OpCode> SETCC_OPCODES = Set.of(
        OpCode.SETE, OpCode.SETNE, OpCode.SETL, OpCode.SETLE,
        OpCode.SETG, OpCode.SETGE, OpCode.SETB, OpCode.SETBE,
        OpCode.SETA, OpCode.SETAE, OpCode.SETS, OpCode.SETNS
    );

    /// Emit a register operand as its byte-width variant (e.g. `al` instead of `rax`).
    private void appendByteOperand(Operand op, StringBuilder sb, int csrCount) {
        if (op instanceof Operand.Reg reg) {
            sb.append(reg.reg().toByteAssembly());
        } else {
            appendOperand(op, sb, csrCount);
        }
    }

    private void appendOperand(Operand op, StringBuilder sb, int csrCount) {
        switch (op) {
            case Operand.Reg reg -> sb.append(reg.reg().toAssembly());
            case Operand.Imm imm -> sb.append(imm.value());
            case Operand.Label lbl -> sb.append(lbl.name());
            case Operand.Temp t -> sb.append("<TEMP:").append(t.name()).append('>');
            case Operand.Mem mem -> {
                long disp = mem.displacement();
                // Spill slots live below the saved-CSR area: shift any
                // negative rbp-relative displacement past it. Positive
                // displacements (stack args at [rbp + 16] and up) and
                // non-rbp-relative addressing pass through unchanged.
                if (csrCount > 0 && isNegativeRbpRelative(mem)) {
                    disp -= 8L * csrCount;
                }
                sb.append("qword ptr [");
                boolean needsPlus = false;
                if (mem.base().isPresent()) {
                    appendOperand(mem.base().orElse(null), sb, csrCount);
                    needsPlus = true;
                }
                if (mem.index().isPresent()) {
                    if (needsPlus) sb.append(" + ");
                    appendOperand(mem.index().orElse(null), sb, csrCount);
                    if (mem.scale().value != 1) {
                        sb.append('*').append(mem.scale().value);
                    }
                    needsPlus = true;
                }
                if (disp != 0) {
                    if (needsPlus) {
                        if (disp > 0) {
                            sb.append(" + ").append(disp);
                        } else {
                            sb.append(" - ").append(-disp);
                        }
                    } else {
                        sb.append(disp);
                    }
                }
                sb.append(']');
            }
        }
    }

    private static boolean isNegativeRbpRelative(Operand.Mem mem) {
        if (mem.displacement() >= 0) return false;
        if (mem.index().isPresent()) return false;
        if (!mem.base().isPresent()) return false;
        Operand base = mem.base().orElse(null);
        return base instanceof Operand.Reg r && r.reg() == X86Register.RBP;
    }
}
