package ag2583.sz684.clm357.amh445.bonix.backend;

import java.util.ArrayList;
import java.util.List;

/// Abstract assembly instruction for x86-64 (Intel syntax).
///
/// Each variant exposes [#use()] and [#def()] for liveness analysis.
/// - [Op]: general ALU ops with explicit def/use
/// - [Mov]: moves, candidates for register coalescing
/// - [Label]: pseudo-instruction, no machine code
/// - [Jump]: control flow with CFG edge info
/// - [Directive]: assembler directives (`.globl`, `.quad`, etc.)
public sealed interface Instruction permits Instruction.Op, Instruction.Mov, Instruction.Label, Instruction.Jump, Instruction.Directive {

    /// Temps read by this instruction.
    List<Operand.Temp> use();

    /// Temps written by this instruction.
    List<Operand.Temp> def();

    enum OpCode {
        // Data movement
        MOV, XCHG, LEA, PUSH, POP, // Zero-extend byte to qword (used after setcc)
        MOVZX,

        // Arithmetic
        ADD, SUB, IMUL, IDIV, NEG, INC, DEC, // Sign-extend RAX into RDX:RAX for idiv
        CQO,

        // Bitwise
        AND, OR, XOR, SHL, SHR, SAR,

        // Comparison
        CMP, TEST,

        // Setcc
        SETE, SETNE, SETL, SETLE, SETG, SETGE, SETB, SETBE, SETA, SETAE, SETS, SETNS,

        // Jumps
        JMP, JE, JNE, JL, JLE, JG, JGE, JB, JBE, JA, JAE, JS, JNS,

        // Function call / return
        CALL, RET, ENTER, LEAVE,

        // AVX fused multiply-add
        VFMADD132PD,

        NOP;

        /// Intel syntax mnemonic.
        public String toAssembly() {
            return name().toLowerCase();
        }
    }

    /// General operation. Caller supplies explicit def/use because x86 has two-address instructions and implicit operands (e.g. idiv). Operands are in Intel order: `op dst, src`.
    record Op(OpCode opcode, List<Operand> operands, List<Operand.Temp> defs, List<Operand.Temp> uses) implements Instruction {

        public Op {
            operands = List.copyOf(operands);
            defs = List.copyOf(defs);
            uses = List.copyOf(uses);
        }

        @Override
        public List<Operand.Temp> use() {
            return uses;
        }

        @Override
        public List<Operand.Temp> def() {
            return defs;
        }
    }

    /// Move instruction (`mov dst, src`). Separated from [Op] so the register allocator can coalesce: if src and dst get the same color, the move is eliminated.
    record Mov(Operand dst, Operand src) implements Instruction {

        @Override
        public List<Operand.Temp> use() {
            var result = new ArrayList<Operand.Temp>();
            result.addAll(src.temps());
            // If dst is memory, address temps are *used* for the address calc
            if (dst instanceof Operand.Mem mem) {
                result.addAll(mem.temps());
            }
            return List.copyOf(result);
        }

        @Override
        public List<Operand.Temp> def() {
            if (dst instanceof Operand.Temp t) {
                return List.of(t);
            }
            return List.of();
        }
    }

    /// Label pseudo-instruction — just a target address, no machine code.
    record Label(String name) implements Instruction {

        @Override
        public List<Operand.Temp> use() {
            return List.of();
        }

        @Override
        public List<Operand.Temp> def() {
            return List.of();
        }
    }

    /// Jump/branch instruction. `possibleTargets` lists every label this instruction could transfer to (for CFG construction in liveness). Empty for `call` (returns to next insn) and `ret` (function exit).
    record Jump(OpCode opcode, Operand target, List<String> possibleTargets) implements Instruction {

        public Jump {
            possibleTargets = List.copyOf(possibleTargets);
        }

        /// Unconditional jump to a label.
        public Jump(String label) {
            this(OpCode.JMP, new Operand.Label(label), List.of(label));
        }

        @Override
        public List<Operand.Temp> use() {
            return target.temps();
        }

        @Override
        public List<Operand.Temp> def() {
            return List.of();
        }
    }

    /// Assembler directive (not a real instruction).
    record Directive(String text) implements Instruction {

        @Override
        public List<Operand.Temp> use() {
            return List.of();
        }

        @Override
        public List<Operand.Temp> def() {
            return List.of();
        }
    }
}
