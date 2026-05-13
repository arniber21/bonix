package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;

public interface IrModulePass {

    String name();

    PassResult<IRCompUnit> run(IRCompUnit module, AnalysisManager<IRCompUnit> analyses);
}
