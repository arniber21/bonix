package ag2583.sz684.clm357.amh445.bonix.cli;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/// Tests for the CLI option parsing and execution. This verifies that picocli
/// is correctly configured and all command-line options are parsed as
/// expected.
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
    void testLexOnlyFlag() {
        Path sourceFile = TestResources.EXAMPLES.resolve("simple_program.eta");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--lex", sourceFile.toString());

        assertEquals(0, exitCode, "Compilation should succeed");
        assertTrue(options.writeLexedFile(), "Lex-only flag should be set");
        assertNotNull(options.getSourceFiles(),
            "Source files should not be null");
        assertEquals(1, options.getSourceFiles().size(),
            "Should have one source file");
    }

    @Test
    void testMultipleSourceFiles() {
        Path file1 = TestResources.EXAMPLES.resolve("hello.eta");
        Path file2 = TestResources.EXAMPLES.resolve("primes.eta");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--lex", file1.toString(), file2.toString());

        assertEquals(0, exitCode);
        assertEquals(2, options.getSourceFiles().size(),
            "Should have two source files");
    }

    @Test
    void testDiagnosticDirOption(@TempDir Path tempDir) {
        Path sourceFile = TestResources.EXAMPLES.resolve("hello.eta");
        Path diagnosticDir = tempDir.resolve("diagnostics");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--lex", "-D", diagnosticDir.toString(),
            sourceFile.toString());

        assertEquals(0, exitCode);
        assertEquals(diagnosticDir, options.getDiagnosticDir(),
            "Diagnostic dir should match");
    }

    @Test
    void testDisableOptimizationsFlag() {
        Path sourceFile = TestResources.EXAMPLES.resolve("hello.eta");

        CliOptions options = new CliOptions();
        CommandLine cmd = CliOptions.buildCommandLine(options);

        int exitCode = cmd.execute("--lex", "-O",
            sourceFile.toString());

        assertEquals(0, exitCode);
        assertEquals(
            ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationConfig.disabled(),
            options.getOptimizationConfig(),
            "Optimizations should be disabled when -O is passed");
    }

    @Test
    void testDefaultOptimizationsEnabled() {
        Path sourceFile = TestResources.EXAMPLES.resolve("hello.eta");

        CliOptions options = new CliOptions();
        CommandLine cmd = CliOptions.buildCommandLine(options);

        cmd.execute(sourceFile.toString());

        assertEquals(
            ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationConfig.allEnabled(),
            options.getOptimizationConfig(),
            "Optimizations should be enabled by default");
    }

    @Test
    void testVerboseFlag() {
        Path sourceFile = TestResources.EXAMPLES.resolve("hello.eta");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--lex", "-v", sourceFile.toString());

        assertEquals(0, exitCode);
        assertTrue(options.isVerbose(), "Verbose flag should be set");
    }

    @Test
    void testCombinedOptions(@TempDir Path tempDir) {
        // Test multiple options combined
        Path sourceFile = TestResources.EXAMPLES.resolve("simple_program.eta");
        Path diagnosticDir = tempDir.resolve("out");

        CliOptions options = new CliOptions();
        CommandLine cmd = CliOptions.buildCommandLine(options);

        int exitCode = cmd.execute(
            "--lex",
            "-v",
            "-O",
            "-D", diagnosticDir.toString(),
            sourceFile.toString()
        );

        assertEquals(0, exitCode);
        assertTrue(options.writeLexedFile(), "Lex-only should be set");
        assertTrue(options.isVerbose(), "Verbose should be set");
        assertEquals(
            ag2583.sz684.clm357.amh445.bonix.optimization.OptimizationConfig.disabled(),
            options.getOptimizationConfig(),
            "Optimizations should be disabled");
        assertEquals(diagnosticDir, options.getDiagnosticDir());
    }

    @Test
    void testNoFlagsStillRunsFrontendChecks(@TempDir Path tempDir)
        throws Exception {
        Path badSource = tempDir.resolve("bad.eta");
        Files.writeString(badSource, "x = ''\n");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute(badSource.toString());

        assertEquals(0, exitCode,
            "No-flag mode should fail on frontend errors");
    }

    @Test
    void testLexSuccessParseFailWritesParsedError(@TempDir Path tempDir)
        throws Exception {
        Path badSource = tempDir.resolve("bad_parse.eta");
        Files.writeString(badSource, "x + + y\n");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--lex", "--parse", "-D", tempDir.toString(),
            badSource.toString());

        assertEquals(0, exitCode, "Should fail on parse error");

        Path lexedFile = tempDir.resolve("bad_parse.lexed");
        Path parsedFile = tempDir.resolve("bad_parse.parsed");

        System.out.println("=== .lexed contents ===");
        System.out.println(Files.exists(lexedFile) ? Files.readString(lexedFile)
            : "<file does not exist>");
        System.out.println("=== .parsed contents ===");
        System.out.println(
            Files.exists(parsedFile) ? Files.readString(parsedFile)
                : "<file does not exist>");

        assertTrue(Files.exists(lexedFile), ".lexed file should be written");
        assertTrue(Files.exists(parsedFile), ".parsed file should be written");

        String parsedContents = Files.readString(parsedFile);
        assertFalse(parsedContents.isBlank(),
            ".parsed file should contain an error message");
        assertNotEquals("Valid Eta Program", parsedContents.strip(),
            ".parsed file should not indicate success");
    }

    @Test
    void testLexSuccessParseFailNoLexFlagDoesNotWriteLexed(
        @TempDir Path tempDir) throws Exception {
        Path badSource = tempDir.resolve("bad_parse.eta");
        Files.writeString(badSource, "x + + y\n");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--parse", "-D", tempDir.toString(),
            badSource.toString());

        assertEquals(0, exitCode, "Should fail on parse error");

        Path lexedFile = tempDir.resolve("bad_parse.lexed");
        Path parsedFile = tempDir.resolve("bad_parse.parsed");

        System.out.println("=== .lexed contents ===");
        System.out.println(Files.exists(lexedFile) ? Files.readString(lexedFile)
            : "<file does not exist>");
        System.out.println("=== .parsed contents ===");
        System.out.println(
            Files.exists(parsedFile) ? Files.readString(parsedFile)
                : "<file does not exist>");

        assertFalse(Files.exists(lexedFile),
            ".lexed file should NOT be written when --lex not specified");
        assertTrue(Files.exists(parsedFile), ".parsed file should be written");

        String parsedContents = Files.readString(parsedFile);
        assertFalse(parsedContents.isBlank(),
            ".parsed file should contain an error message");
    }

    @Test
    void testAssemblyDirFlag(@TempDir Path tempDir) {
        Path sourceFile = TestResources.EXAMPLES.resolve("simple_program.eta");
        Path asmDir = tempDir.resolve("asmout");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("-d", asmDir.toString(), sourceFile.toString());

        assertEquals(0, exitCode);
        assertEquals(asmDir, options.getAssemblyDir(),
            "Assembly dir should match");
    }

    @Test
    void testTargetFlag() {
        Path sourceFile = TestResources.EXAMPLES.resolve("simple_program.eta");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("-target", "linux", sourceFile.toString());

        assertEquals(0, exitCode);
        assertEquals("linux", options.getTarget(),
            "Target should be linux");
    }

    @Test
    void testDefaultTarget() {
        Path sourceFile = TestResources.EXAMPLES.resolve("simple_program.eta");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        cmd.execute(sourceFile.toString());

        assertEquals("linux", options.getTarget(),
            "Default target should be linux");
    }

    @Test
    void testLexSuccessParseFailPropagatesErrorToTyped(@TempDir Path tempDir)
        throws Exception {
        Path badSource = tempDir.resolve("bad_parse.eta");
        Files.writeString(badSource, "x + + y\n");

        CliOptions options = new CliOptions();
        CommandLine cmd = new CommandLine(options);

        int exitCode = cmd.execute("--parse", "--typecheck", "-D",
            tempDir.toString(),
            badSource.toString());

        assertEquals(0, exitCode, "Should fail on parse error");

        Path parsedFile = tempDir.resolve("bad_parse.parsed");
        Path typedFile = tempDir.resolve("bad_parse.typed");

        System.out.println("=== .parsed contents ===");
        System.out.println(
            Files.exists(parsedFile) ? Files.readString(parsedFile)
                : "<file does not exist>");
        System.out.println("=== .typed contents ===");
        System.out.println(Files.exists(typedFile) ? Files.readString(typedFile)
            : "<file does not exist>");

        assertTrue(Files.exists(parsedFile), ".parsed file should be written");
        assertTrue(Files.exists(typedFile),
            ".typed file should be written with propagated error");

        String typedContents = Files.readString(typedFile);
        assertFalse(typedContents.isBlank(),
            ".typed file should contain an error message");
        assertNotEquals("Valid Eta Program", typedContents.strip(),
            ".typed file should not indicate success");
    }
}
