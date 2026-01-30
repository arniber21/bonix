package ag2583.sz684.clm357.amh445.bonix.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/// Tests for the CLI option parsing and execution.
/// This verifies that picocli is correctly configured and all command-line options are parsed as expected.
class CliOptionsTest {
    @Test
    void testHelpOption() {
        // Test that --help works and returns exit code 0
        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--help");

        // picocli returns 0 for help
        assertEquals(0, exitCode, "Help should return exit code 0");
    }

    @Test
    void testVersionOption() {
        // Test that --version works
        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--version");

        assertEquals(0, exitCode, "Version should return exit code 0");
    }

    @Test
    void testLexOnlyFlag(@TempDir Path tempDir) throws IOException {
        // Create a dummy source file
        Path sourceFile = tempDir.resolve("test.eta");
        Files.writeString(sourceFile, "use io\nmain() { println(\"test\") }");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--lex", sourceFile.toString());

        assertEquals(0, exitCode, "Compilation should succeed");
        assertTrue(options.isLexOnly(), "Lex-only flag should be set");
        assertNotNull(options.getSourceFiles(), "Source files should not be null");
        assertEquals(1, options.getSourceFiles().size(), "Should have one source file");
    }

    @Test
    void testMultipleSourceFiles(@TempDir Path tempDir) throws IOException {
        Path file1 = tempDir.resolve("test1.eta");
        Path file2 = tempDir.resolve("test2.eta");
        Files.writeString(file1, "use io\n");
        Files.writeString(file2, "use io\n");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute(file1.toString(), file2.toString());

        assertEquals(0, exitCode);
        assertEquals(2, options.getSourceFiles().size(), "Should have two source files");
    }

    @Test
    void testDiagnosticDirOption(@TempDir Path tempDir) throws IOException {
        Path sourceFile = tempDir.resolve("test.eta");
        Files.writeString(sourceFile, "use io\n");
        Path diagnosticDir = tempDir.resolve("diagnostics");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("-D", diagnosticDir.toString(), sourceFile.toString());

        assertEquals(0, exitCode);
        assertEquals(diagnosticDir, options.getDiagnosticDir(), "Diagnostic dir should match");
    }

    @Test
    void testOptimizationLevels(@TempDir Path tempDir) throws IOException {
        Path sourceFile = tempDir.resolve("test.eta");
        Files.writeString(sourceFile, "use io\n");

        // Test each optimization level
        for (int level = 0; level <= 3; level++) {
            CliOptions options = new CliOptions();
            CommandLine cmd = new CommandLine(options);

            int exitCode = cmd.execute("-O", String.valueOf(level), sourceFile.toString());

            assertEquals(0, exitCode);
            assertEquals(level, options.getOptimizationLevel(),
                "Optimization level should be " + level);
        }
    }

    @Test
    void testDefaultOptimizationLevel(@TempDir Path tempDir) throws IOException {
        Path sourceFile = tempDir.resolve("test.eta");
        Files.writeString(sourceFile, "use io\n");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        cmd.execute(sourceFile.toString());

        assertEquals(0, options.getOptimizationLevel(),
            "Default optimization level should be 0");
    }

    @Test
    void testVerboseFlag(@TempDir Path tempDir) throws IOException {
        Path sourceFile = tempDir.resolve("test.eta");
        Files.writeString(sourceFile, "use io\n");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("-v", sourceFile.toString());

        assertEquals(0, exitCode);
        assertTrue(options.isVerbose(), "Verbose flag should be set");
    }

    @Test
    void testCombinedOptions(@TempDir Path tempDir) throws IOException {
        // Test multiple options combined
        Path sourceFile = tempDir.resolve("test.eta");
        Files.writeString(sourceFile, "use io\nmain() { println(\"test\") }");
        Path diagnosticDir = tempDir.resolve("out");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute(
            "--lex",
            "-v",
            "-O", "2",
            "-D", diagnosticDir.toString(),
            sourceFile.toString()
        );

        assertEquals(0, exitCode);
        assertTrue(options.isLexOnly(), "Lex-only should be set");
        assertTrue(options.isVerbose(), "Verbose should be set");
        assertEquals(2, options.getOptimizationLevel(), "Optimization should be 2");
        assertEquals(diagnosticDir, options.getDiagnosticDir());
    }
}
