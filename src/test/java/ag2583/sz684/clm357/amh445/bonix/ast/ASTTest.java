package ag2583.sz684.clm357.amh445.bonix.ast;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.cli.CliOptions;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import java_cup.runtime.Symbol;
import org.graalvm.collections.Pair;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import picocli.CommandLine;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertNull;

public class ASTTest {

    private Path tempDir;

    /// Collects .eta and .eti sample programs, paired with their .ast golden
    /// files.
    static Stream<Pair<Path, Path>> samplePrograms() throws IOException {
        var maybeTests = Maybe.from(
            new File(TestResources.EXAMPLES.path()).listFiles());
        Stream.Builder<Pair<Path, Path>> builder = Stream.builder();
        if (maybeTests instanceof Maybes.Some(File[] tests)) {
            for (File test : tests) {
                if (test.isFile()
                    && (test.getName().endsWith(".eta") || test.getName()
                    .endsWith(".eti"))) {
                    String expected = test.getPath() + ".ast";
                    File expectedFile = new File(expected);
                    builder.add(
                        Pair.create(test.toPath(), expectedFile.toPath()));
                }
            }
        }
        return builder.build();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samplePrograms")
    public void genericASTTest(Pair<Path, Path> testCase) throws Exception {
        Lexer lexer = new Lexer(new FileReader(testCase.getLeft().toFile()));
        Parser parser = new Parser(lexer);
        Symbol result = null;
        String actual;
        try {
            result = parser.parse();
            actual = result.value.toString();
        } catch (Exception e) {
            actual = e.getMessage();
        }

        File goldenFile = testCase.getRight().toFile();
        if (goldenFile.exists()) {
            String expected = TestResources.readNormalized(testCase.getRight());
            assertEquals(expected, actual);
        } else {
            fail("Golden file does not exist: " + goldenFile.getAbsolutePath());
        }

        // Write .json sibling for interactive AST viewing
        if (result != null && result.value instanceof ASTNode astNode) {
            Path jsonPath = Path.of(
                testCase.getRight().toString().replace(".ast", ".json"));
            Files.writeString(jsonPath, astNode.toJson());
        }
    }

    @ParameterizedTest
    @MethodSource("samplePrograms")
    public void testParserViaCli(Pair<Path, Path> testCase) throws IOException {
        tempDir = Path.of(System.getProperty("java.io.tmpdir"),
            "bonix-test-" + System.currentTimeMillis());
        Files.createDirectories(tempDir);

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute(
            "--parse",
            "-D", tempDir.toString(),
            testCase.getLeft().toString()
        );

        // Verify CLI succeeded
        assertEquals(0, exitCode, "CLI should return success exit code");
        String sourceFileName = testCase.getLeft().getFileName().toString();
        String baseName = sourceFileName.substring(0, sourceFileName.lastIndexOf('.'));
        Path outputFile = expectedDiagnosticPath(tempDir, testCase.getLeft(), baseName + ".parsed");

        // Verify output file was created
        assertTrue(Files.exists(outputFile), "Parse output file not created");

        // Compare output with expected
        Path groundTruth = Path.of(testCase.getRight().toString().replace(".ast", ".parsedsol"));
        assertTrue(groundTruth.toFile().exists(), "No pre-parsed ground truth found");
        String expected = TestResources.readIgnoreWhitespace(groundTruth);
        String actual = TestResources.readIgnoreWhitespace(outputFile);
        assertEquals(expected, actual);
    }

    private static Path expectedDiagnosticPath(Path diagnosticDir, Path sourcePath,
        String fileName) {
        Path parent = sourcePath.getParent();
        if (parent == null) {
            return diagnosticDir.resolve(fileName);
        }
        if (parent.isAbsolute()) {
            Path root = parent.getRoot();
            parent = root == null ? parent : root.relativize(parent);
        }
        return diagnosticDir.resolve(parent).resolve(fileName);
    }

}
