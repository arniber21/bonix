package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

class TileContextTest {

    private TileContext ctx;

    @BeforeEach
    void setUp() { ctx = new TileContext(); }

    @Test
    void freshTempIncrementsCounter() {
        assertThat(ctx.freshTemp()).isEqualTo(new Operand.Temp("__tile_t0"));
        assertThat(ctx.freshTemp()).isEqualTo(new Operand.Temp("__tile_t1"));
        assertThat(ctx.freshTemp()).isEqualTo(new Operand.Temp("__tile_t2"));
    }

    @Test
    void resetResetsCounter() {
        ctx.freshTemp();
        ctx.reset();
        assertThat(ctx.freshTemp()).isEqualTo(new Operand.Temp("__tile_t0"));
    }

    @Test
    void ensureNonImmediatePassesTempThrough() {
        var t = new Operand.Temp("x");
        var instrs = new ArrayList<Instruction>();
        var result = ctx.ensureNonImmediate(t, instrs);
        assertThat(result).isEqualTo(t);
        assertThat(instrs).isEmpty();
    }

    @Test
    void ensureNonImmediateMaterializesImm() {
        var instrs = new ArrayList<Instruction>();
        var result = ctx.ensureNonImmediate(new Operand.Imm(42), instrs);
        assertThat(result).isInstanceOf(Operand.Temp.class);
        assertThat(instrs).hasSize(1);
        assertThat(instrs.get(0)).isInstanceOf(Instruction.Mov.class);
    }

    @Test
    void ensureNonImmediateMaterializesLabel() {
        var instrs = new ArrayList<Instruction>();
        var result = ctx.ensureNonImmediate(new Operand.Label("_data"), instrs);
        assertThat(result).isInstanceOf(Operand.Temp.class);
        assertThat(instrs).hasSize(1);
        assertThat(instrs.get(0)).isInstanceOf(Instruction.Op.class);
        assertThat(((Instruction.Op) instrs.get(0)).opcode()).isEqualTo(Instruction.OpCode.LEA);
    }

    @Test
    void ensureTempPassesTempThrough() {
        var t = new Operand.Temp("y");
        var instrs = new ArrayList<Instruction>();
        var result = ctx.ensureTemp(t, instrs);
        assertThat(result).isEqualTo(t);
        assertThat(instrs).isEmpty();
    }

    @Test
    void ensureTempMaterializesImm() {
        var instrs = new ArrayList<Instruction>();
        var result = ctx.ensureTemp(new Operand.Imm(99), instrs);
        assertThat(result).isInstanceOf(Operand.Temp.class);
        assertThat(instrs).hasSize(1);
        assertThat(instrs.get(0)).isInstanceOf(Instruction.Mov.class);
    }

    @Test
    void ensureTempMaterializesMem() {
        var mem = new Operand.Mem(new Operand.Reg(Operand.X86Register.RBP), -8);
        var instrs = new ArrayList<Instruction>();
        var result = ctx.ensureTemp(mem, instrs);
        assertThat(result).isInstanceOf(Operand.Temp.class);
        assertThat(instrs).hasSize(1);
    }

    @Test
    void collectTempsFromMixed() {
        var temps = TileContext.collectTemps(
                new Operand.Temp("a"),
                new Operand.Reg(Operand.X86Register.RAX),
                new Operand.Imm(5),
                new Operand.Temp("b"));
        assertThat(temps).containsExactly(
                new Operand.Temp("a"), new Operand.Temp("b"));
    }
}
