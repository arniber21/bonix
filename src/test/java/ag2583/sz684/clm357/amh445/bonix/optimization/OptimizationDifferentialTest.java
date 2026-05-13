package ag2583.sz684.clm357.amh445.bonix.optimization;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.PipelineResult;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.ir.visit.CheckCanonicalIRVisitor;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class OptimizationDifferentialTest {

    private static final Path DIR = Path.of("src/test/resources/examples/irtest");
    private static final Path NEGATIVE_DIR = DIR.resolve("negative");
    private static final List<String> IGNORED = List.of("algo_enigma.eta", "pow.eta");

    static Stream<Arguments> positiveFiles() throws Exception {
        return Files.list(DIR)
            .filter(Files::isRegularFile)
            .filter(path -> path.getFileName().toString().endsWith(".eta"))
            .filter(path -> !IGNORED.contains(path.getFileName().toString()))
            .sorted(Comparator.comparing(path -> path.getFileName().toString()))
            .map(path -> Arguments.of(path.getFileName().toString()));
    }

    static Stream<Arguments> negativeFiles() throws Exception {
        return Files.list(NEGATIVE_DIR)
            .filter(Files::isRegularFile)
            .filter(path -> path.getFileName().toString().endsWith(".eta"))
            .filter(path -> !IGNORED.contains(path.getFileName().toString()))
            .sorted(Comparator.comparing(path -> path.getFileName().toString()))
            .map(path -> Arguments.of(path.getFileName().toString()));
    }

    @ParameterizedTest(name = "positive differential: {0}")
    @MethodSource("positiveFiles")
    @Timeout(value = 240, unit = TimeUnit.SECONDS)
    void optimizedAndUnoptimizedPipelinesAgreeOnPositiveCorpus(String fileName) throws Exception {
        String source = Files.readString(DIR.resolve(fileName));
        FileControllerImpl fileController = new FileControllerImpl(
            Maybe.some(DIR),
            Maybe.some(DIR),
            Maybe.none()
        );

        PipelineResult baseline = newPipeline(fileController, false).run(source);
        PipelineResult optimized = newPipeline(fileController, true).run(source);

        assertThat(baseline)
            .as("Unoptimized pipeline should succeed for %s", fileName)
            .isInstanceOf(PipelineResult.Success.class);
        assertThat(optimized)
            .as("Optimized pipeline should succeed for %s", fileName)
            .isInstanceOf(PipelineResult.Success.class);

        PipelineResult.Success baselineSuccess = (PipelineResult.Success) baseline;
        PipelineResult.Success optimizedSuccess = (PipelineResult.Success) optimized;
        assertCanonical(optimizedSuccess.compUnit());
        assertThat(optimizedSuccess.output()).isEqualTo(baselineSuccess.output());
    }

    @ParameterizedTest(name = "negative differential: {0}")
    @MethodSource("negativeFiles")
    @Timeout(value = 240, unit = TimeUnit.SECONDS)
    void optimizedAndUnoptimizedPipelinesStayInSameOutcomeClass(String fileName) throws Exception {
        String source = Files.readString(NEGATIVE_DIR.resolve(fileName));
        FileControllerImpl fileController = new FileControllerImpl(
            Maybe.some(NEGATIVE_DIR),
            Maybe.some(DIR),
            Maybe.none()
        );

        PipelineResult baseline = newPipeline(fileController, false).run(source);
        PipelineResult optimized = newPipeline(fileController, true).run(source);

        assertThat(classify(optimized)).isEqualTo(classify(baseline));
    }

    private CompilerPipeline newPipeline(FileControllerImpl fileController, boolean optimize) {
        return new CompilerPipeline(new TypeChecker(fileController), fileController, optimize);
    }

    private OutcomeClass classify(PipelineResult result) {
        return switch (result) {
            case PipelineResult.Success _ -> OutcomeClass.SUCCESS;
            case PipelineResult.CompileError _ -> OutcomeClass.COMPILE_ERROR;
            case PipelineResult.RuntimeError _ -> OutcomeClass.RUNTIME_ERROR;
        };
    }

    private void assertCanonical(IRCompUnit compUnit) {
        CheckCanonicalIRVisitor checker = new CheckCanonicalIRVisitor();
        assertThat(checker.visit(compUnit))
            .as("Optimized IR should stay canonical; offender: %s", checker.noncanonical())
            .isTrue();
    }

    private enum OutcomeClass {
        SUCCESS,
        COMPILE_ERROR,
        RUNTIME_ERROR
    }
}
