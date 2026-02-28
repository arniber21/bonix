package ag2583.sz684.clm357.amh445.bonix.lexer;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.cli.CliOptions;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import org.graalvm.collections.Pair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import picocli.CommandLine;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class LexingTests {
    private Path tempDir;

    /**
     * Returns a stream of pairs of paths. The left of the pair is the input file, and the right is the expected output.
     *
     * @return Stream of pairs (PathToInputFile, PathToExpectedOutput)
     */
    static Stream<Pair<Path, Path>> samplePrograms() {
        var maybeTests = Maybe.from(new File(TestResources.LEXER_EXAMPLES.path()).listFiles());
        Stream.Builder<Pair<Path, Path>> builder = Stream.builder();
        if(maybeTests instanceof Maybes.Some(File[] tests)) {
            for (File test : tests) {
                if (test.isFile() && test.getName().endsWith(".eta")) {
                    String filename = test.getPath().substring(0, test.getPath().length() - 4);
                    String expected = filename + ".lexedsol";
                    File expectedFile = new File(expected);
                    if (expectedFile.exists()) {
                        builder.add(Pair.create(test.toPath(), expectedFile.toPath()));
                    }
                }
            }
        }

        return builder.build();
    }

    @ParameterizedTest
    @MethodSource("samplePrograms")
    public void testLexerOnSamplePrograms(Pair<Path, Path> testCase) throws IOException {
        Lexer lexer = new Lexer(new FileReader(testCase.getLeft().toFile()));
        BufferedReader reader = new BufferedReader(new FileReader(testCase.getRight().toFile()));
        while (true) {
            var token = lexer.nextToken();
            if (token == null) break;

            String actualLine = token.value.toString();
            String expectedLine = reader.readLine();
            
            assertEquals(expectedLine, actualLine);
        }

        assertNull(reader.readLine(), "Output file has extra lines");
    }

    @ParameterizedTest
    @MethodSource("samplePrograms")
    public void testLexerViaCLI(Pair<Path, Path> testCase) throws IOException {
        tempDir = Path.of(System.getProperty("java.io.tmpdir"), "bonix-test-" + System.currentTimeMillis());
        Files.createDirectories(tempDir);

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute(
                "--lex",
                "-D", tempDir.toString(),
                testCase.getLeft().toString()
        );

        // Verify CLI succeeded
        assertEquals(0, exitCode, "CLI should return success exit code");
        String sourceFileName = testCase.getLeft().getFileName().toString();
        String baseName = sourceFileName.substring(0, sourceFileName.lastIndexOf('.'));
        Path outputFile = expectedDiagnosticPath(tempDir, testCase.getLeft(), baseName + ".lexed");

        // Verify output file was created
        assertTrue(Files.exists(outputFile));

        // Compare output with expected
        try (BufferedReader actualReader = new BufferedReader(new FileReader(outputFile.toFile()));
             BufferedReader expectedReader = new BufferedReader(new FileReader(testCase.getRight().toFile()))) {

            String expectedLine;
            int lineNumber = 1;
            while ((expectedLine = expectedReader.readLine()) != null) {
                String actualLine = actualReader.readLine();
                assertEquals(expectedLine, actualLine, "Mismatch at line " + lineNumber);
                lineNumber++;
            }

            assertNull(actualReader.readLine(), "Output file has extra lines");
        }
    }

    @AfterEach
    void cleanupTempDir() throws IOException {
        if (tempDir != null && Files.exists(tempDir)) {
            Files.walk(tempDir)
                    .sorted(java.util.Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (IOException e) {
                            // Ignore cleanup errors
                        }
                    });
        }
    }

    private static Path expectedDiagnosticPath(Path diagnosticDir, Path sourcePath, String fileName) {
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
