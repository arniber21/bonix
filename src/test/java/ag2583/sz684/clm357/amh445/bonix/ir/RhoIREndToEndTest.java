package ag2583.sz684.clm357.amh445.bonix.ir;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.PipelineResult;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/// End-to-end pipeline test for Rho (`.rh`) programs. Mirrors {@link IREndToEndTest}
/// but discovers `.rh` files under `src/test/resources/examples/rhotest/` and
/// compares simulator stdout against companion `.expected` files. Library
/// resolution uses the same `eth/tests/pa6` directory that hosts `io.eti` /
/// `conv.eti`.
public class RhoIREndToEndTest {

    private static final Path DIR = Path.of("src/test/resources/examples/rhotest");
    private static final Path LIB_DIR = Path.of("eth/tests/pa6");

    static Stream<Arguments> rhoEndToEndFiles() throws Exception {
        return Files.list(DIR)
            .filter(Files::isRegularFile)
            .filter(p -> p.getFileName().toString().endsWith(".rh"))
            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
            .map(p -> Arguments.of(p.getFileName().toString()));
    }

    @ParameterizedTest(name = "rho e2e: {0}")
    @MethodSource("rhoEndToEndFiles")
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void rhoEndToEnd(String fileName) throws Exception {
        String source = Files.readString(DIR.resolve(fileName));
        FileControllerImpl fc = new FileControllerImpl(
            Maybe.some(DIR), Maybe.some(LIB_DIR), Maybe.none());
        TypeChecker typeChecker = new TypeChecker(fc);

        PipelineResult result = new CompilerPipeline(typeChecker, fc, true).run(source);

        assertThat(result)
            .as("Pipeline should succeed for " + fileName)
            .isInstanceOf(PipelineResult.Success.class);

        String expectedFile = fileName.replace(".rh", ".expected");
        String expected = Files.readString(DIR.resolve(expectedFile));
        assertThat(((PipelineResult.Success) result).output()).isEqualTo(expected);
    }
}
