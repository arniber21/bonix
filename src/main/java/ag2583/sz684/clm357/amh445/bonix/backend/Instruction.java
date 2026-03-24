package ag2583.sz684.clm357.amh445.bonix.backend;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Jump;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Label;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Move;
import ag2583.sz684.clm357.amh445.bonix.backend.Instruction.Operation;

public sealed interface Instruction permits Jump, Label, Move, Operation {
    public record Operation() implements Instruction {}
    public record Move() implements Instruction {}
    public record Label() implements Instruction {}
    public record Jump() implements Instruction {}
}
