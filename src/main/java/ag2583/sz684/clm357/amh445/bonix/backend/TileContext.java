package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.OpCode;

import java.util.ArrayList;
import java.util.List;

/// Shared state for tile emitters: temp generation and operand helpers.
/// Tile factory methods in [Tiles] close over a TileContext instance.
public final class TileContext {

    private int tempCounter = 0;

    /// Resets the temp counter (called at the start of each function).
    public void reset() { tempCounter = 0; }

    /// Allocates a fresh abstract temporary.
    public Operand.Temp freshTemp() {
        return new Operand.Temp("__tile_t" + tempCounter++);
    }

    /// If the operand is an immediate or label, moves it into a fresh temp.
    public Operand ensureNonImmediate(Operand op, List<Instruction> instrs) {
        if (op instanceof Operand.Imm) {
            var t = freshTemp();
            instrs.add(new Instruction.Mov(t, op));
            return t;
        }
        if (op instanceof Operand.Label) {
            var t = freshTemp();
            instrs.add(new Instruction.Op(
                OpCode.LEA, List.of(t, op),
                List.of(t), List.of()
            ));
            return t;
        }
        return op;
    }

    /// Ensures the operand is a temp (not imm, not mem, not label).
    public Operand.Temp ensureTemp(Operand op, List<Instruction> instrs) {
        if (op instanceof Operand.Temp t) return t;
        var t = freshTemp();
        instrs.add(new Instruction.Mov(t, op));
        return t;
    }

    /// Collect all Temp operands from a set of operands.
    public static List<Operand.Temp> collectTemps(Operand... ops) {
        var result = new ArrayList<Operand.Temp>();
        for (var op : ops) result.addAll(op.temps());
        return List.copyOf(result);
    }
}
