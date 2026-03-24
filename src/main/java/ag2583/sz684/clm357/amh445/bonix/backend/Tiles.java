package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Pattern.Tile;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/// Tile catalogue for x86-64 instruction selection.
///
/// Each static method returns a [Pattern.Tile] that matches an IR tree shape
/// and emits abstract assembly. [all()] returns every tile; the tiler picks
/// the minimum-cost covering via bottom-up DP.
public final class Tiles {

    private Tiles() {}

    /// All tiles available for instruction selection.
    public static List<Tile> all() {
        return List.of(vfmadd132pd());
    }

    /// Matches `ADD(MUL(a, b), c)` and emits `vfmadd132pd`.
    ///
    /// The "132" form computes `dst = dst * src3 + src2`, so we map:
    /// - dst  (operand 1) ← result of hole 0 (a)
    /// - src2 (operand 2) ← result of hole 2 (c, the addend)
    /// - src3 (operand 3) ← result of hole 1 (b)
    ///
    /// Cost 1 vs cost 2 for separate `imul` + `add`.
    private static Tile vfmadd132pd() {
        return new Tile(
                "vfmadd132pd",
                new Pattern.MatchBinOp(
                        IRNode.OpType.ADD,
                        new Pattern.MatchBinOp(
                                IRNode.OpType.MUL,
                                new Pattern.Any(),   // hole 0: a
                                new Pattern.Any()    // hole 1: b
                        ),
                        new Pattern.Any()            // hole 2: c (addend)
                ),
                _node -> 1,
                (node, holes) -> {
                    var a = holes.get(0);
                    var b = holes.get(1);
                    var c = holes.get(2);

                    var dst = new Operand.Temp("_vfma");
                    var instrs = new ArrayList<Instruction>();

                    // dst ← a
                    instrs.add(new Instruction.Mov(dst, a));
                    // dst = dst * b + c
                    instrs.add(new Instruction.Op(
                            Instruction.OpCode.VFMADD132PD,
                            List.of(dst, c, b),
                            List.of(dst),
                            Stream.of(dst, c, b)
                                    .flatMap(op -> op.temps().stream())
                                    .toList()
                    ));

                    return new Pattern.TileResult(
                            List.copyOf(instrs),
                            Maybe.some(dst)
                    );
                }
        );
    }
}
