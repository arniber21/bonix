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

/// End-to-end tests for multi-module Rho programs. Only files with a companion
/// {@code .expected} file are treated as entry points; module helper files
/// (e.g. {@code adder.rh}) sit in the same directory and are resolved by the
/// {@link FileControllerImpl} but are not run directly.
public class RhoModuleLinkingTest {

    private static final Path DIR = Path.of("src/test/resources/examples/rhotest_modules");
    private static final Path LIB_DIR = Path.of("eth/tests/pa6");

    static Stream<Arguments> moduleLinkingFiles() throws Exception {
        return Files.list(DIR)
            .filter(Files::isRegularFile)
            .filter(p -> p.getFileName().toString().endsWith(".rh"))
            .filter(p -> Files.exists(
                p.resolveSibling(p.getFileName().toString().replace(".rh", ".expected"))))
            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
            .map(p -> Arguments.of(p.getFileName().toString()));
    }

    @ParameterizedTest(name = "module linking: {0}")
    @MethodSource("moduleLinkingFiles")
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void moduleLinkingEndToEnd(String fileName) throws Exception {
        String source = Files.readString(DIR.resolve(fileName));
        FileControllerImpl fc = new FileControllerImpl(
            Maybe.some(DIR), Maybe.some(LIB_DIR), Maybe.none());
        TypeChecker typeChecker = new TypeChecker(fc);

        PipelineResult result = new CompilerPipeline(typeChecker, fc, false).run(source);

        assertThat(result)
            .as("Pipeline should succeed for " + fileName)
            .isInstanceOf(PipelineResult.Success.class);

        String expected = Files.readString(
            DIR.resolve(fileName.replace(".rh", ".expected")));
        assertThat(((PipelineResult.Success) result).output()).isEqualTo(expected);
    }
}
