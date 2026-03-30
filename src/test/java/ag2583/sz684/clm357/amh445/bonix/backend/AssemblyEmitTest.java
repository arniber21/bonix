package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.CompilerPipeline;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.IRCompUnit;
import ag2583.sz684.clm357.amh445.bonix.types.TypeChecker;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/// Compiles IR test programs through the full backend pipeline (tile → regalloc → emit)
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
        TypeChecker typeChecker = new TypeChecker(fc);

        // Only compile — don't execute (some programs like algo_enigma are too slow to interpret)
        IRCompUnit compUnit = new CompilerPipeline(typeChecker, fc, true).compile(source);

        // Tile → RegAlloc
        Tiler tiler = new TrivialTiler();
        Map<String, List<Instruction>> tiled = tiler.tile(compUnit);

        RegAlloc regAlloc = new SpillAllRegAlloc();
        Map<String, RegAlloc.AllocResult> allocated = new LinkedHashMap<>();
        for (var entry : tiled.entrySet()) {
            allocated.put(entry.getKey(), regAlloc.allocate(entry.getValue()));
        }

        Files.createDirectories(OUTPUT_DIR);
        String baseName = fileName.replace(".eta", "");

        // Emit Intel syntax
        String asm = new AssemblyEmitter().emit(compUnit, allocated);
        Files.writeString(OUTPUT_DIR.resolve(baseName + ".s"), asm);

        // Sanity checks
        assertThat(asm).contains(".intel_syntax noprefix");
        assertThat(asm).contains(".text");
        for (String funcName : tiled.keySet()) {
            assertThat(asm).contains(".globl " + funcName);
            assertThat(asm).contains(funcName + ":");
        }
        assertThat(asm).doesNotContain("<TEMP:");
    }
}
