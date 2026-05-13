package ag2583.sz684.clm357.amh445.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileControllerImplTest {

    @Test
    void createOutputPathWithDiagnosticDirPreservesRelativeSubpath(@TempDir Path tempDir) {
        FileControllerImpl fileController = new FileControllerImpl(
            Maybe.none(),
            Maybe.none(),
            Maybe.some(tempDir));

        Path output = fileController.createOutputPath(Path.of("a/r/se.eta"), "lexed");
        assertEquals(tempDir.resolve("a/r/se.lexed"), output);
    }

    @Test
    void createOutputPathWithoutDiagnosticDirUsesSourceSubpath() {
        FileControllerImpl fileController = new FileControllerImpl();
        Path output = fileController.createOutputPath(Path.of("a/r/se.eta"), "typed");
        assertEquals(Path.of("a/r/se.typed"), output);
    }

    @Test
    void defaultInterfaceRootsIncludeBundledRuntime() {
        FileControllerImpl fileController = new FileControllerImpl();
        assertTrue(fileController.resolveInterfaceFile("io").isPresent());
    }
}
