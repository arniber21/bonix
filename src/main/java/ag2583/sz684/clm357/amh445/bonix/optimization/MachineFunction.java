package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import java.util.List;

/// Thin machine-level wrapper used by the pipeline's pre/post register-allocation phases.
public record MachineFunction(String name, List<Instruction> instructions) {

    public MachineFunction {
        instructions = List.copyOf(instructions);
    }

    public MachineFunction withInstructions(List<Instruction> nextInstructions) {
        return new MachineFunction(name, nextInstructions);
    }
}
