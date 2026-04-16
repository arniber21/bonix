package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRData;

import java.util.Map;
import java.util.Set;

/// Emits Intel-syntax x86-64 assembly text from allocated instruction lists.
public final class AssemblyEmitter {

    /// Emit the full assembly file for a compilation unit.
    public String emit(IRCompUnit compUnit, Map<String, RegAlloc.AllocResult> allocatedFunctions) {
        var sb = new StringBuilder();
        sb.append(".intel_syntax noprefix\n");
        sb.append(".text\n");

        for (var entry : allocatedFunctions.entrySet()) {
            String funcName = entry.getKey();
            RegAlloc.AllocResult alloc = entry.getValue();

            sb.append(".globl ").append(funcName).append('\n');
            sb.append(funcName).append(":\n");

            // Prologue
            sb.append("    push rbp\n");
            sb.append("    mov rbp, rsp\n");
            if (alloc.frameSize() > 0) {
                sb.append("    sub rsp, ").append(alloc.frameSize()).append('\n');
            }

            // Body
            for (Instruction insn : alloc.instructions()) {
                emitInstruction(insn, sb);
            }
            sb.append('\n');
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

    private void emitInstruction(Instruction insn, StringBuilder sb) {
        switch (insn) {
            case Instruction.Label lbl -> sb.append(lbl.name()).append(":\n");
            case Instruction.Directive dir -> sb.append(dir.text()).append('\n');
            case Instruction.Mov mov -> {
                sb.append("    mov ");
                appendOperand(mov.dst(), sb);
                sb.append(", ");
                appendOperand(mov.src(), sb);
                sb.append('\n');
            }
            case Instruction.Jump jmp -> {
                sb.append("    ").append(jmp.opcode().toAssembly()).append(' ');
                appendOperand(jmp.target(), sb);
                sb.append('\n');
            }
            case Instruction.Op op -> {
                // Special case: lea reg, label → lea reg, [rip + label]
                if (op.opcode() == OpCode.LEA && op.operands().size() == 2
                        && op.operands().get(1) instanceof Operand.Label lbl) {
                    sb.append("    lea ");
                    appendOperand(op.operands().get(0), sb);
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
                            appendByteOperand(operands.get(i), sb);
                        } else {
                            appendOperand(operands.get(i), sb);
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
    private void appendByteOperand(Operand op, StringBuilder sb) {
        if (op instanceof Operand.Reg reg) {
            sb.append(reg.reg().toByteAssembly());
        } else {
            appendOperand(op, sb);
        }
    }

    private void appendOperand(Operand op, StringBuilder sb) {
        switch (op) {
            case Operand.Reg reg -> sb.append(reg.reg().toAssembly());
            case Operand.Imm imm -> sb.append(imm.value());
            case Operand.Label lbl -> sb.append(lbl.name());
            case Operand.Temp t -> sb.append("<TEMP:").append(t.name()).append('>');
            case Operand.Mem mem -> {
                sb.append("qword ptr [");
                boolean needsPlus = false;
                if (mem.base().isPresent()) {
                    appendOperand(mem.base().orElse(null), sb);
                    needsPlus = true;
                }
                if (mem.index().isPresent()) {
                    if (needsPlus) sb.append(" + ");
                    appendOperand(mem.index().orElse(null), sb);
                    if (mem.scale().value != 1) {
                        sb.append('*').append(mem.scale().value);
                    }
                    needsPlus = true;
                }
                if (mem.displacement() != 0) {
                    if (needsPlus) {
                        if (mem.displacement() > 0) {
                            sb.append(" + ").append(mem.displacement());
                        } else {
                            sb.append(" - ").append(-mem.displacement());
                        }
                    } else {
                        sb.append(mem.displacement());
                    }
                }
                sb.append(']');
            }
        }
    }
}
