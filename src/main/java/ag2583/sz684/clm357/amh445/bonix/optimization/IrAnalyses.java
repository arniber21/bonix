package ag2583.sz684.clm357.amh445.bonix.optimization;

import ag2583.sz684.clm357.amh445.bonix.backend.Instruction;
import ag2583.sz684.clm357.amh445.bonix.ir.CFG;
import ag2583.sz684.clm357.amh445.bonix.ir.DominatorTree;
import java.util.List;
import java.util.Map;

/// Central registry for analysis keys shared by optimization passes.
public final class IrAnalyses {

    public static final AnalysisManager.AnalysisKey<SsaFunction, CFG> CFG =
        new AnalysisManager.AnalysisKey<>("cfg", SsaFunction::cfg);

    public static final AnalysisManager.AnalysisKey<SsaFunction, DominatorTree> DOMINATORS =
        new AnalysisManager.AnalysisKey<>("dominators", function -> DominatorTree.compute(function.cfg()));

    public static final AnalysisManager.AnalysisKey<SsaFunction, LoopInfo> LOOP_INFO =
        new AnalysisManager.AnalysisKey<>(
            "loop-info",
            function -> LoopInfo.compute(function, DominatorTree.compute(function.cfg()))
        );

    public static final AnalysisManager.AnalysisKey<SsaFunction, ValueFacts> VALUE_FACTS =
        new AnalysisManager.AnalysisKey<>("value-facts", function -> ValueFacts.empty());

    public static final AnalysisManager.AnalysisKey<SsaFunction, PointsToFacts> POINTS_TO =
        new AnalysisManager.AnalysisKey<>("points-to", function -> PointsToFacts.empty());

    public static final AnalysisManager.AnalysisKey<MachineFunction, MachineLiveness> MACHINE_LIVENESS =
        new AnalysisManager.AnalysisKey<>("machine-liveness", MachineLiveness::from);

    private IrAnalyses() {}

    public record ValueFacts(Map<StmtSite, Object> knownValues) {
        public static ValueFacts empty() {
            return new ValueFacts(Map.of());
        }
    }

    public record PointsToFacts(Map<StmtSite, Object> aliases) {
        public static PointsToFacts empty() {
            return new PointsToFacts(Map.of());
        }
    }

    public record MachineLiveness(List<Instruction> instructions) {
        public static MachineLiveness from(MachineFunction function) {
            return new MachineLiveness(function.instructions());
        }
    }
}
