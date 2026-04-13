package ag2583.sz684.clm357.amh445.bonix.ir;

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
import java.util.stream.Stream;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

public class IREndToEndTest {

    private static final Path DIR = Path.of("src/test/resources/examples/irtest");
    private static final Path NEGATIVE_DIR = Path.of("src/test/resources/examples/irtest/negative");
    private static final Path LIB_DIR = DIR;

    private static final List<String> ignoredTests = List.of("algo_enigma.eta", "pow.eta");

    static Stream<Arguments> e2eTestFiles() throws Exception {
        return Files.list(DIR)
            .filter(Files::isRegularFile)
            .filter(p -> p.getFileName().toString().endsWith(".eta"))
            .filter(p -> !ignoredTests.contains(p.getFileName().toString()))
            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
            .map(p -> Arguments.of(p.getFileName().toString()));
    }

    static Stream<Arguments> expectedFailureE2eTestFiles() throws Exception {
        return Files.list(NEGATIVE_DIR)
            .filter(Files::isRegularFile)
            .filter(p -> p.getFileName().toString().endsWith(".eta"))
            .filter(p -> !ignoredTests.contains(p.getFileName().toString()))
            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
            .map(p -> Arguments.of(p.getFileName().toString()));
    }

    @ParameterizedTest(name = "e2e: {0}")
    @MethodSource("e2eTestFiles")
    @Timeout(value = 180, unit = TimeUnit.SECONDS)
    void e2eSimulatorTest(String fileName) throws Exception {
        if(fileName.contains("side_effect.eta")) {
            System.out.println("breakpoint");
        }
        String source = Files.readString(DIR.resolve(fileName));
        FileControllerImpl fc = new FileControllerImpl(
            Maybe.some(DIR), Maybe.some(LIB_DIR), Maybe.none());
        TypeChecker typeChecker = new TypeChecker(fc);

        PipelineResult result = new CompilerPipeline(typeChecker, fc, true).run(source);

        assertThat(result).as("Pipeline should succeed for " + fileName)
            .isInstanceOf(PipelineResult.Success.class);

        PipelineResult.Success success = (PipelineResult.Success) result;
        assertCanonical(success.compUnit());
        if(!success.compUnit().ctors().isEmpty()) {
            System.out.println(success.compUnit().ctors());
        }

        String expectedFile = fileName.replace(".eta", ".expected");
        String expected = Files.readString(DIR.resolve(expectedFile));
        assertThat(success.output()).isEqualTo(expected);
    }

    @ParameterizedTest
    @MethodSource("expectedFailureE2eTestFiles")
    void expectedFailureE2eSimulatorTest(String fileName) throws Exception {
        String source = Files.readString(NEGATIVE_DIR.resolve(fileName));
        FileControllerImpl fc = new FileControllerImpl(
            Maybe.some(NEGATIVE_DIR), Maybe.some(LIB_DIR), Maybe.none());
        TypeChecker typeChecker = new TypeChecker(fc);

        PipelineResult result = new CompilerPipeline(typeChecker, fc, true).run(source);

        // These tests are expected to fail at compile time or runtime.
        // Verify that the pipeline reports an error gracefully.
        assertThat(result).as("Pipeline should report an error for " + fileName)
            .isNotInstanceOf(PipelineResult.Success.class);

        String errorMessage = switch (result) {
            case PipelineResult.CompileError error -> error.message();
            case PipelineResult.RuntimeError error -> error.errorMessage();
            case PipelineResult.Success _ ->
                throw new AssertionError("unreachable");
        };
        assertThat(errorMessage)
            .as("Error message should be informative for " + fileName)
            .isNotBlank();
    }

    private void assertCanonical(IRCompUnit compUnit) {
        CheckCanonicalIRVisitor checker = new CheckCanonicalIRVisitor();
        boolean canonical = checker.visit(compUnit);
        assertThat(canonical)
            .as("IR should be canonical; offender: " + checker.noncanonical())
            .isTrue();
    }
}
