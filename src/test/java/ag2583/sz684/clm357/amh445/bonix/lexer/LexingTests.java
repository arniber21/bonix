package ag2583.sz684.clm357.amh445.bonix.lexer;

import ag2583.sz684.clm357.amh445.bonix.cli.CliOptions;
import org.graalvm.collections.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import picocli.CommandLine;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class LexingTests {
    static final String RESOURCES = "src/test/resources/";

    /// List of sample programs with expected outputs
    static Stream<Pair<Path, Path>> samplePrograms() {
        return Stream.of(
                Pair.create(Paths.get(RESOURCES + "examples/hello.eta"), Paths.get(RESOURCES + "examples/hello.expected")),
                Pair.create(Paths.get(RESOURCES + "examples/arrays.eta"), Paths.get(RESOURCES + "examples/arrays.expected")),
                Pair.create(Paths.get(RESOURCES + "examples/fibonacci.eta"), Paths.get(RESOURCES + "examples/fibonacci.expected")),
                Pair.create(Paths.get(RESOURCES + "examples/unicode.eta"), Paths.get(RESOURCES + "examples/unicode.expected"))
        );
    }

    @ParameterizedTest
    @MethodSource("samplePrograms")
    public void testLexerOnSamplePrograms(Pair<Path, Path> testCase) throws IOException {
        Lexer lexer = new Lexer(new FileReader(testCase.getLeft().toFile()));
        BufferedReader reader = new BufferedReader(new FileReader(testCase.getRight().toFile()));

        while (true) {
            var token = lexer.nextToken();
            String expectedToken = reader.readLine();
            if (token == null) break;
            // Trim trailing spaces to avoid sensitivity to whitespace differences
            assertEquals(token.toString().stripTrailing(), expectedToken.stripTrailing());
        }
    }

    @ParameterizedTest
    @MethodSource("samplePrograms")
    public void testLexerViaCLI(Pair<Path, Path> testCase) throws IOException {
        Path tempDir = Path.of(System.getProperty("java.io.tmpdir"), "bonix-test-" + System.currentTimeMillis());
        try {
            java.nio.file.Files.createDirectories(tempDir);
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
            Path outputFile = tempDir.resolve(baseName + ".lexed");

            // Verify output file was created
            assertTrue(Files.exists(outputFile));

            // Compare output with expected
            try (BufferedReader actualReader = new BufferedReader(new FileReader(outputFile.toFile()));
                 BufferedReader expectedReader = new BufferedReader(new FileReader(testCase.getRight().toFile()))) {

                String expectedLine;
                int lineNumber = 1;
                while ((expectedLine = expectedReader.readLine()) != null) {
                    String actualLine = actualReader.readLine();
                    // Trim trailing spaces to avoid sensitivity to whitespace differences
                    assertEquals(expectedLine.stripTrailing(), actualLine.stripTrailing(), "Mismatch at line " + lineNumber);
                    lineNumber++;
                }

                assertNull(actualReader.readLine(), "Output file has extra lines");
            }
        } finally {
            // Cleanup temp directory
            if (java.nio.file.Files.exists(tempDir)) {
                java.nio.file.Files.walk(tempDir)
                        .sorted(java.util.Comparator.reverseOrder())
                        .forEach(path -> {
                            try {
                                java.nio.file.Files.delete(path);
                            } catch (IOException e) {
                                // Ignore cleanup errors
                            }
                        });
            }
        }
    }
}
