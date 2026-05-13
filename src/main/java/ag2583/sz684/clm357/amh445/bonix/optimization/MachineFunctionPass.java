package ag2583.sz684.clm357.amh445.bonix.optimization;

public interface MachineFunctionPass {

    String name();

    PassResult<MachineFunction> run(
        MachineFunction function,
        AnalysisManager<MachineFunction> analyses
    );
}
