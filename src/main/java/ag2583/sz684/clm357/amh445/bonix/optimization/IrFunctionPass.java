package ag2583.sz684.clm357.amh445.bonix.optimization;

public interface IrFunctionPass {

    String name();

    PassResult<SsaFunction> run(SsaFunction function, AnalysisManager<SsaFunction> analyses);
}
