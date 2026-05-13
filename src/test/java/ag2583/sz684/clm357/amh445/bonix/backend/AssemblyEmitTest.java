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

import org.junit.jupiter.api.Test;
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
    private static final String SINGLE_FUNCTION_LABEL_FIXTURE = "cov2_10_nested_array_access.eta";
    private static final String MULTI_FUNCTION_LABEL_FIXTURE = "valid_anagram.eta";

    private static final List<String> IGNORED = List.of("pow.eta");

    static Stream<Arguments> testFiles() throws Exception {
        return Files.list(DIR)
            .filter(Files::isRegularFile)
            .filter(p -> p.getFileName().toString().endsWith(".eta"))
            .filter(p -> !IGNORED.contains(p.getFileName().toString()))
            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
            .map(p -> Arguments.of(p.getFileName().toString()));
    }

    private record EmittedAssembly(IRCompUnit compUnit, String asm) {}

    private CompilerPipeline newPipeline(FileControllerImpl fc) {
        return new CompilerPipeline(new TypeChecker(fc), fc, true);
    }

    private IRCompUnit compileCompUnit(String source, FileControllerImpl fc) {
        return newPipeline(fc).compile(source);
    }

    private String compileAssembly(String source, FileControllerImpl fc) {
        return switch (newPipeline(fc).compileStaged(source, Stage.CODEGEN, StageListener.NOOP)) {
            case StageResult.Success<String> s -> s.value();
            case StageResult.Failed<String> f -> throw f.error();
            case StageResult.Skipped<String> _ ->
                throw new IllegalStateException("unreachable: CODEGEN == CODEGEN");
        };
    }

    private EmittedAssembly emitAssemblyFor(String fileName) throws Exception {
        String source = Files.readString(DIR.resolve(fileName));
        FileControllerImpl fc = new FileControllerImpl(
            Maybe.some(DIR), Maybe.some(LIB_DIR), Maybe.none());
        IRCompUnit compUnit = compileCompUnit(source, fc);
        String asm = compileAssembly(source, fc);

        Files.createDirectories(OUTPUT_DIR);
        String baseName = fileName.replace(".eta", "");
        Files.writeString(OUTPUT_DIR.resolve(baseName + ".s"), asm);
        return new EmittedAssembly(compUnit, asm);
    }

    private void assertAssemblySanity(IRCompUnit compUnit, String asm) {
        assertThat(asm).contains(".intel_syntax noprefix");
        assertThat(asm).contains(".text");
        for (String funcName : compUnit.functions().keySet()) {
            assertThat(asm).contains(".globl " + funcName);
            assertThat(asm).contains(funcName + ":");
        }
        assertThat(asm).doesNotContain("<TEMP:");
    }

    private List<String> definedLabels(String asm) {
        return asm.lines()
            .map(String::strip)
            .filter(line -> line.endsWith(":"))
            .map(line -> line.substring(0, line.length() - 1))
            .toList();
    }

    private void assertUniqueDefinedLabels(String asm) {
        List<String> labels = definedLabels(asm);
        assertThat(labels).doesNotHaveDuplicates();
    }

    @ParameterizedTest(name = "asm: {0}")
    @MethodSource("testFiles")
    @Timeout(value = 180, unit = TimeUnit.SECONDS)
    void emitAssembly(String fileName) throws Exception {
        EmittedAssembly emitted = emitAssemblyFor(fileName);
        assertAssemblySanity(emitted.compUnit(), emitted.asm());
    }

    @Test
    @Timeout(value = 180, unit = TimeUnit.SECONDS)
    void nestedArrayAccessAssemblyHasUniqueLabels() throws Exception {
        EmittedAssembly emitted = emitAssemblyFor(SINGLE_FUNCTION_LABEL_FIXTURE);

        assertAssemblySanity(emitted.compUnit(), emitted.asm());
        assertThat(emitted.asm()).doesNotContain("_entry:");
        assertUniqueDefinedLabels(emitted.asm());
    }

    @Test
    @Timeout(value = 180, unit = TimeUnit.SECONDS)
    void multiFunctionAssemblyUsesFunctionScopedSyntheticLabels() throws Exception {
        EmittedAssembly emitted = emitAssemblyFor(MULTI_FUNCTION_LABEL_FIXTURE);

        assertAssemblySanity(emitted.compUnit(), emitted.asm());
        assertUniqueDefinedLabels(emitted.asm());

        List<String> syntheticLabels = definedLabels(emitted.asm()).stream()
            .filter(label -> label.contains("_cfg_bb"))
            .toList();
        assertThat(syntheticLabels).isNotEmpty();
        assertThat(syntheticLabels).allMatch(label -> label.matches(".+_cfg_bb\\d+"));
        assertThat(syntheticLabels).noneMatch(label -> label.matches("_cfg_bb\\d+"));
    }
}
