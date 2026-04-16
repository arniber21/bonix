package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.ArrayList;
import java.util.List;

/// An x86-64 operand. [Temp]s are abstract registers before allocation;
/// [Reg]s are physical registers after coloring.
public sealed interface Operand permits
        Operand.Temp, Operand.Reg, Operand.Imm, Operand.Mem, Operand.Label {

    /// All abstract temporaries referenced by this operand.
    List<Temp> temps();

    /// Abstract temporary, colored to a physical register by the allocator.
    record Temp(String name) implements Operand {
        @Override
        public List<Temp> temps() { return List.of(this); }
    }

    /// Physical x86-64 register.
    record Reg(X86Register reg) implements Operand {
        @Override
        public List<Temp> temps() { return List.of(); }
    }

    /// Immediate (constant) value.
    record Imm(long value) implements Operand {
        @Override
        public List<Temp> temps() { return List.of(); }
    }

    /// x86-64 memory operand: `[base + index*scale + displacement]`.
    record Mem(Maybe<Operand> base, Maybe<Operand> index, Scale scale, long displacement) implements Operand {
        public Mem(Operand base, long displacement) {
            this(Maybe.some(base), Maybe.none(), Scale.X1, displacement);
        }

        public Mem(Operand base) {
            this(Maybe.some(base), Maybe.none(), Scale.X1, 0);
        }

        @Override
        public List<Temp> temps() {
            var result = new ArrayList<Temp>();
            base.thenDo(b -> result.addAll(b.temps()));
            index.thenDo(i -> result.addAll(i.temps()));
            return List.copyOf(result);
        }
    }

    /// Label reference (for jumps, calls, lea).
    record Label(String name) implements Operand {
        @Override
        public List<Temp> temps() { return List.of(); }
    }

    enum X86Register {
        RAX, RBX, RCX, RDX, RSI, RDI, RBP, RSP,
        R8, R9, R10, R11, R12, R13, R14, R15;

        /// System V AMD64 ABI argument registers, in order.
        public static final List<X86Register> ARG_REGS =
                List.of(RDI, RSI, RDX, RCX, R8, R9);

        /// Caller-saved (volatile) registers.
        public static final List<X86Register> CALLER_SAVED =
                List.of(RAX, RCX, RDX, RSI, RDI, R8, R9, R10, R11);

        /// Callee-saved (non-volatile) registers.
        public static final List<X86Register> CALLEE_SAVED =
                List.of(RBX, R12, R13, R14, R15);

        /// All GP regs except RSP and RBP.
        public static final List<X86Register> ALLOCATABLE =
                List.of(RAX, RBX, RCX, RDX, RSI, RDI, R8, R9, R10, R11, R12, R13, R14, R15);

        public static final X86Register RET_REG = RAX;
        public static final X86Register RET_REG2 = RDX;

        /// Intel syntax name, e.g. `rax`.
        public String toAssembly() {
            return name().toLowerCase();
        }

        /// Low byte register name, e.g. `al`, `r10b`. Used for setcc/movzx.
        public String toByteAssembly() {
            return switch (this) {
                case RAX -> "al";
                case RBX -> "bl";
                case RCX -> "cl";
                case RDX -> "dl";
                case RSI -> "sil";
                case RDI -> "dil";
                case RBP -> "bpl";
                case RSP -> "spl";
                case R8 -> "r8b";
                case R9 -> "r9b";
                case R10 -> "r10b";
                case R11 -> "r11b";
                case R12 -> "r12b";
                case R13 -> "r13b";
                case R14 -> "r14b";
                case R15 -> "r15b";
            };
        }
    }

    /// Scale factor for indexed addressing: `[base + index*scale + disp]`.
    enum Scale {
        X1(1), X2(2), X4(4), X8(8);

        public final int value;

        Scale(int value) { this.value = value; }

        public static Scale fromInt(int v) {
            return switch (v) {
                case 1 -> X1;
                case 2 -> X2;
                case 4 -> X4;
                case 8 -> X8;
                default -> throw new IllegalArgumentException("Invalid scale: " + v);
            };
        }
    }
}
