package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.Stage;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.StageListener;
import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline.StageResult;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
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

/// Compiles IR test programs through CompilerPipeline codegen
/// and writes Intel-syntax `.s` files to build/asm-output/ for manual inspection or assembly.
public class AssemblyEmitTest {

    private static final Path DIR = Path.of("src/test/resources/examples/irtest");
    private static final Path LIB_DIR = DIR;
    private static final Path OUTPUT_DIR = Path.of("build/asm-output");

    private static final List<String> IGNORED = List.of("pow.eta");

    static Stream<Arguments> testFiles() throws Exception {
        return Files.list(DIR)
            .filter(Files::isRegularFile)
            .filter(p -> p.getFileName().toString().endsWith(".eta"))
            .filter(p -> !IGNORED.contains(p.getFileName().toString()))
            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
            .map(p -> Arguments.of(p.getFileName().toString()));
    }

    @ParameterizedTest(name = "asm: {0}")
    @MethodSource("testFiles")
    @Timeout(value = 180, unit = TimeUnit.SECONDS)
    void emitAssembly(String fileName) throws Exception {
        String source = Files.readString(DIR.resolve(fileName));
        FileControllerImpl fc = new FileControllerImpl(
            Maybe.some(DIR), Maybe.some(LIB_DIR), Maybe.none());
        IRCompUnit compUnit = new CompilerPipeline(new TypeChecker(fc), fc, true).compile(source);
        String asm = switch (new CompilerPipeline(new TypeChecker(fc), fc, true)
            .compileStaged(source, Stage.CODEGEN, StageListener.NOOP)) {
            case StageResult.Success<String> s -> s.value();
            case StageResult.Failed<String> f -> throw f.error();
            case StageResult.Skipped<String> _ ->
                throw new IllegalStateException("unreachable: CODEGEN == CODEGEN");
        };

        Files.createDirectories(OUTPUT_DIR);
        String baseName = fileName.replace(".eta", "");

        Files.writeString(OUTPUT_DIR.resolve(baseName + ".s"), asm);

        // Sanity checks
        assertThat(asm).contains(".intel_syntax noprefix");
        assertThat(asm).contains(".text");
        for (String funcName : compUnit.functions().keySet()) {
            assertThat(asm).contains(".globl " + funcName);
            assertThat(asm).contains(funcName + ":");
        }
        assertThat(asm).doesNotContain("<TEMP:");
    }
}
