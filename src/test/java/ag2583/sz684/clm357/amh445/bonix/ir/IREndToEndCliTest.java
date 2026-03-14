package ag2583.sz684.clm357.amh445.bonix.ir;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.cli.CliOptions;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import picocli.CommandLine;

/// End-to-end tests that exercise the full compiler pipeline through the CLI,
/// invoking {@code --irrun} and comparing captured stdout against {@code .expected} files.
/// This mirrors {@link IREndToEndTest} but goes through the CLI entry point
/// to verify that error handling, output formatting, and argument parsing
/// all work together correctly.
public class IREndToEndCliTest {

    private static final Path DIR = Path.of("src/test/resources/examples/irtest");
    private static final Path NEGATIVE_DIR = Path.of("src/test/resources/examples/irtest/negative");
    private static final Path LIB_DIR = DIR;

    private static final List<String> ignoredTests = List.of("algo_enigma.eta","pow.eta");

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

    @ParameterizedTest(name = "cli e2e: {0}")
    @MethodSource("e2eTestFiles")
    @Timeout(value = 180, unit = TimeUnit.SECONDS)
    void e2eCliTest(String fileName, @TempDir Path tempDir) throws Exception {
        String expected = Files.readString(
            DIR.resolve(fileName.replace(".eta", ".expected")));

        CliOutput result = runCli(DIR, fileName, tempDir);

        assertThat(result.exitCode)
            .as("CLI should exit 0 for " + fileName)
            .isEqualTo(0);
        assertThat(result.stdout).isEqualTo(expected);
    }

    @ParameterizedTest(name = "cli negative: {0}")
    @MethodSource("expectedFailureE2eTestFiles")
    void expectedFailureCliTest(String fileName, @TempDir Path tempDir) throws Exception {
        CliOutput result = runCli(NEGATIVE_DIR, fileName, tempDir);

        // The program should produce some error output (either to stdout
        // or stderr) and not crash with an unhandled exception.
        String allOutput = result.stdout + result.stderr;
        assertThat(allOutput)
            .as("CLI should produce an error message for " + fileName)
            .isNotBlank();
        System.out.println(fileName + ": " + allOutput.strip());
    }

    private record CliOutput(int exitCode, String stdout, String stderr) {}

    private CliOutput runCli(Path sourceDir, String fileName, Path tempDir) {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream outBaos = new ByteArrayOutputStream();
        ByteArrayOutputStream errBaos = new ByteArrayOutputStream();

        int exitCode;
        try {
            System.setOut(new PrintStream(outBaos));
            System.setErr(new PrintStream(errBaos));

            exitCode = new CommandLine(new CliOptions()).execute(
                "--irrun",
                "-sourcepath", sourceDir.toString(),
                "-libpath", LIB_DIR.toString(),
                "-D", tempDir.toString(),
                fileName);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        return new CliOutput(exitCode, outBaos.toString(), errBaos.toString());
    }
}
