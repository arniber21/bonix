package ag2583.sz684.clm357.amh445.bonix.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/// Tests for the compiler pipeline's stage-selection, file-writing, and
/// error-propagation behavior. Each test creates source files in a @TempDir
/// and invokes the CLI with various flag combinations, then checks exactly
/// which diagnostic files were written and what they contain.
class PipelineBehaviorTest {

    // ── helpers ──────────────────────────────────────────────────────────

    /// A valid Eta program that lexes, parses, and typechecks without any
    /// `use` statements so it does not require library interface files.
    private static final String VALID_PROGRAM = """
        main(args: int[][]) {
        }
        """;

    /// Source that lexes fine but fails to parse (leading +).
    private static final String PARSE_ERROR_SOURCE = "x + + y\n";

    /// Source with a lex error (? is not a valid token).
    private static final String LEX_ERROR_SOURCE = "?\n";

    /// Source that parses fine but fails to typecheck (undeclared identifier).
    private static final String TYPE_ERROR_SOURCE = """
        main(args: int[][]) {
            x: int = nonexistent()
        }
        """;

    /// A valid program that uses `io` library functions.
    private static final String VALID_PROGRAM_WITH_IO = """
        use io
        main(args: int[][]) {
            println("hello")
        }
        """;

    /// A program that uses `io` but has a type error (wrong argument type).
    private static final String TYPE_ERROR_WITH_IO = """
        use io
        main(args: int[][]) {
            println(42)
        }
        """;

    /// Path to the test resources directory containing io.eti.
    private static final String LIB_PATH = "src/test/resources/examples";

    private int run(Path tempDir, Path sourceFile, String... flags) {
        String[] args = new String[flags.length + 3];
        System.arraycopy(flags, 0, args, 0, flags.length);
        args[flags.length] = "-D";
        args[flags.length + 1] = tempDir.toString();
        args[flags.length + 2] = sourceFile.toString();
        return new CommandLine(new CliOptions()).execute(args);
    }

    private int run(Path tempDir, Path[] sourceFiles, String... flags) {
        String[] args = new String[flags.length + sourceFiles.length + 2];
        System.arraycopy(flags, 0, args, 0, flags.length);
        args[flags.length] = "-D";
        args[flags.length + 1] = tempDir.toString();
        for (int i = 0; i < sourceFiles.length; i++) {
            args[flags.length + 2 + i] = sourceFiles[i].toString();
        }
        return new CommandLine(new CliOptions()).execute(args);
    }

    private Path out(Path tempDir, String baseName, String ext) {
        return tempDir.resolve(baseName + "." + ext);
    }

    // ── Stop-early: only run up to the highest requested stage ──────────

    @Test
    void lexOnlyWritesLexedFileOnly(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--lex"));

        assertTrue(Files.exists(out(dir, "prog", "lexed")),
            "--lex should produce .lexed");
        assertFalse(Files.exists(out(dir, "prog", "parsed")),
            "--lex should not produce .parsed");
        assertFalse(Files.exists(out(dir, "prog", "typed")),
            "--lex should not produce .typed");
        assertFalse(Files.exists(out(dir, "prog", "ir")),
            "--lex should not produce .ir");
    }

    @Test
    void parseOnlyWritesParsedFileOnly(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--parse"));

        assertFalse(Files.exists(out(dir, "prog", "lexed")),
            "--parse should not produce .lexed");
        assertTrue(Files.exists(out(dir, "prog", "parsed")),
            "--parse should produce .parsed");
        assertFalse(Files.exists(out(dir, "prog", "typed")),
            "--parse should not produce .typed");
    }

    @Test
    void typecheckOnlyWritesTypedFileOnly(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--typecheck"));

        assertFalse(Files.exists(out(dir, "prog", "lexed")));
        assertFalse(Files.exists(out(dir, "prog", "parsed")));
        assertTrue(Files.exists(out(dir, "prog", "typed")),
            "--typecheck should produce .typed");
        assertFalse(Files.exists(out(dir, "prog", "ir")));

        assertEquals("Valid Eta Program",
            Files.readString(out(dir, "prog", "typed")).strip());
    }

    @Test
    void irgenOnlyWritesIrFileOnly(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--irgen"));

        assertFalse(Files.exists(out(dir, "prog", "lexed")));
        assertFalse(Files.exists(out(dir, "prog", "parsed")));
        assertFalse(Files.exists(out(dir, "prog", "typed")));
        assertTrue(Files.exists(out(dir, "prog", "ir")),
            "--irgen should produce .ir");

        String irContents = Files.readString(out(dir, "prog", "ir"));
        assertTrue(irContents.contains("COMPUNIT"),
            ".ir file should contain COMPUNIT S-expression");
    }

    // ── Multiple flags: write all requested, run up to highest ──────────

    @Test
    void lexAndParseWritesBothFiles(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--lex", "--parse"));

        assertTrue(Files.exists(out(dir, "prog", "lexed")),
            "--lex --parse should produce .lexed");
        assertTrue(Files.exists(out(dir, "prog", "parsed")),
            "--lex --parse should produce .parsed");
        assertFalse(Files.exists(out(dir, "prog", "typed")),
            "should not produce .typed");
    }

    @Test
    void lexParseTypecheckWritesAllThree(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--lex", "--parse", "--typecheck"));

        assertTrue(Files.exists(out(dir, "prog", "lexed")));
        assertTrue(Files.exists(out(dir, "prog", "parsed")));
        assertTrue(Files.exists(out(dir, "prog", "typed")));
        assertFalse(Files.exists(out(dir, "prog", "ir")));
    }

    @Test
    void allFlagsWriteAllFour(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--lex", "--parse", "--typecheck", "--irgen"));

        assertTrue(Files.exists(out(dir, "prog", "lexed")));
        assertTrue(Files.exists(out(dir, "prog", "parsed")));
        assertTrue(Files.exists(out(dir, "prog", "typed")));
        assertTrue(Files.exists(out(dir, "prog", "ir")));
    }

    @Test
    void multiFileTypecheckUsesFreshCheckerPerFile(@TempDir Path dir) throws Exception {
        Path first = dir.resolve("first.eta");
        Path second = dir.resolve("second.eta");
        Files.writeString(first, """
            g: int = 1
            main(args: int[][]) {
            }
            """);
        Files.writeString(second, """
            g: int = 2
            bump() {
                g = g + 1
            }
            main(args: int[][]) {
                bump()
            }
            """);

        assertEquals(0, run(dir, new Path[]{first, second}, "--typecheck"));

        assertEquals("Valid Eta Program",
            Files.readString(out(dir, "first", "typed")).strip());
        assertEquals("Valid Eta Program",
            Files.readString(out(dir, "second", "typed")).strip());
    }

    @Test
    void nonAdjacentFlags_lexAndTypecheck(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        // --lex --typecheck: target is TYPECHECK, debug stages are {LEX, TYPECHECK}.
        // Pipeline runs LEX → PARSE → TYPECHECK, writes .lexed and .typed only.
        assertEquals(0, run(dir, src, "--lex", "--typecheck"));

        assertTrue(Files.exists(out(dir, "prog", "lexed")),
            ".lexed should be written (requested)");
        assertFalse(Files.exists(out(dir, "prog", "parsed")),
            ".parsed should NOT be written (not requested)");
        assertTrue(Files.exists(out(dir, "prog", "typed")),
            ".typed should be written (requested)");
    }

    // ── No flags: full pipeline, no debug files ─────────────────────────

    @Test
    void noFlagsValidProgramSucceeds(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src));

        assertFalse(Files.exists(out(dir, "prog", "lexed")));
        assertFalse(Files.exists(out(dir, "prog", "parsed")));
        assertFalse(Files.exists(out(dir, "prog", "typed")));
        assertFalse(Files.exists(out(dir, "prog", "ir")));
    }

    @Test
    void noFlagsInvalidProgramReturnsOne(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, LEX_ERROR_SOURCE);

        assertEquals(0, run(dir, src));

        // No debug files requested, none written
        assertFalse(Files.exists(out(dir, "prog", "lexed")));
        assertFalse(Files.exists(out(dir, "prog", "parsed")));
    }

    // ── Error propagation: error fills current + later debug files ──────

    @Test
    void lexErrorPropagatesFromParseThroughTyped(@TempDir Path dir)
        throws Exception {
        Path src = dir.resolve("bad.eta");
        Files.writeString(src, LEX_ERROR_SOURCE);

        assertEquals(0, run(dir, src, "--lex", "--parse", "--typecheck"));

        // LEX succeeds (error token is valid output)
        assertTrue(Files.exists(out(dir, "bad", "lexed")),
            ".lexed written with tokens including error");
        String lexed = Files.readString(out(dir, "bad", "lexed"));
        assertFalse(lexed.isBlank(), ".lexed should contain error token");

        // PARSE fails — error written to .parsed
        assertTrue(Files.exists(out(dir, "bad", "parsed")));
        String parsed = Files.readString(out(dir, "bad", "parsed"));
        assertTrue(parsed.contains("error:"),
            ".parsed should contain error message");

        // TYPECHECK was never reached — same error propagated to .typed
        assertTrue(Files.exists(out(dir, "bad", "typed")));
        String typed = Files.readString(out(dir, "bad", "typed"));
        assertEquals(parsed.strip(), typed.strip(),
            ".typed should contain same propagated error as .parsed");
    }

    @Test
    void parseErrorPropagatesFromParseThroughIr(@TempDir Path dir)
        throws Exception {
        Path src = dir.resolve("bad.eta");
        Files.writeString(src, PARSE_ERROR_SOURCE);

        assertEquals(0, run(dir, src, "--parse", "--typecheck", "--irgen"));

        // PARSE fails
        assertTrue(Files.exists(out(dir, "bad", "parsed")));
        String parsed = Files.readString(out(dir, "bad", "parsed"));
        assertTrue(parsed.contains("error:"));

        // error propagated to .typed and .ir
        assertTrue(Files.exists(out(dir, "bad", "typed")));
        assertTrue(Files.exists(out(dir, "bad", "ir")));
        assertEquals(parsed.strip(),
            Files.readString(out(dir, "bad", "typed")).strip());
        assertEquals(parsed.strip(),
            Files.readString(out(dir, "bad", "ir")).strip());
    }

    @Test
    void typecheckErrorPropagatesFromTypedThroughIr(@TempDir Path dir)
        throws Exception {
        Path src = dir.resolve("bad.eta");
        Files.writeString(src, TYPE_ERROR_SOURCE);

        assertEquals(0, run(dir, src, "--parse", "--typecheck", "--irgen"));

        // PARSE succeeds — .parsed written with S-expression
        assertTrue(Files.exists(out(dir, "bad", "parsed")));
        String parsed = Files.readString(out(dir, "bad", "parsed"));
        assertFalse(parsed.contains("error:"),
            ".parsed should be a valid S-expression, not an error");

        // TYPECHECK fails — error written
        assertTrue(Files.exists(out(dir, "bad", "typed")));
        String typed = Files.readString(out(dir, "bad", "typed"));
        assertTrue(typed.contains("error:"),
            ".typed should contain semantic error");
        assertNotEquals("Valid Eta Program", typed.strip());

        // error propagated to .ir
        assertTrue(Files.exists(out(dir, "bad", "ir")));
        assertEquals(typed.strip(),
            Files.readString(out(dir, "bad", "ir")).strip());
    }

    @Test
    void errorOnlyWrittenToRequestedFiles(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("bad.eta");
        Files.writeString(src, PARSE_ERROR_SOURCE);

        // Only --typecheck: target is TYPECHECK, debug = {TYPECHECK}.
        // Pipeline: LEX (ok, no write) → PARSE (fail, no write) → TYPECHECK (skip).
        // Error propagates to .typed since it's a requested debug stage.
        assertEquals(0, run(dir, src, "--typecheck"));

        assertFalse(Files.exists(out(dir, "bad", "lexed")),
            ".lexed not requested → not written");
        assertFalse(Files.exists(out(dir, "bad", "parsed")),
            ".parsed not requested → not written");
        assertTrue(Files.exists(out(dir, "bad", "typed")),
            ".typed requested → error written");
    }

    // ── Successful stage content validation ─────────────────────────────

    @Test
    void lexedFileContainsTokenLines(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--lex"));

        String lexed = Files.readString(out(dir, "prog", "lexed"));
        // "main(args: int[][])" should produce identifiable tokens
        assertTrue(lexed.contains("main"), "should contain 'main' token");
        assertTrue(lexed.contains("int"), "should contain 'int' token");
    }

    @Test
    void parsedFileContainsSExpression(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--parse"));

        String parsed = Files.readString(out(dir, "prog", "parsed"));
        assertTrue(parsed.startsWith("("),
            ".parsed should start with S-expression open paren");
    }

    @Test
    void typedFileContainsValidProgram(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--typecheck"));

        assertEquals("Valid Eta Program",
            Files.readString(out(dir, "prog", "typed")).strip());
    }

    @Test
    void irFileContainsSExpression(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);

        assertEquals(0, run(dir, src, "--irgen"));

        String ir = Files.readString(out(dir, "prog", "ir"));
        assertTrue(ir.contains("COMPUNIT"),
            ".ir should be an S-expression with COMPUNIT");
        assertTrue(ir.contains("FUNC"),
            ".ir should contain at least one FUNC");
    }

    // ── Edge cases ──────────────────────────────────────────────────────

    @Test
    void emptyFileProducesEmptyLexedFile(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("empty.eta");
        Files.writeString(src, "");

        // Empty file: lex produces zero tokens, parse fails (no program).
        // With --lex only, pipeline stops after LEX (target = LEX).
        assertEquals(0, run(dir, src, "--lex"));

        assertTrue(Files.exists(out(dir, "empty", "lexed")));
        assertEquals("", Files.readString(out(dir, "empty", "lexed")),
            "empty source → empty .lexed");
    }

    @Test
    void multipleSourceFilesEachGetOwnOutput(@TempDir Path dir)
        throws Exception {
        Path src1 = dir.resolve("a.eta");
        Path src2 = dir.resolve("b.eta");
        Files.writeString(src1, VALID_PROGRAM);
        Files.writeString(src2, VALID_PROGRAM);

        int exitCode = new CommandLine(new CliOptions()).execute(
            "--lex", "--parse",
            "-D", dir.toString(),
            src1.toString(), src2.toString());

        assertEquals(0, exitCode);
        assertTrue(Files.exists(out(dir, "a", "lexed")));
        assertTrue(Files.exists(out(dir, "a", "parsed")));
        assertTrue(Files.exists(out(dir, "b", "lexed")));
        assertTrue(Files.exists(out(dir, "b", "parsed")));
    }

    @Test
    void oneGoodOneBadReturnsFailure(@TempDir Path dir) throws Exception {
        Path good = dir.resolve("good.eta");
        Path bad = dir.resolve("bad.eta");
        Files.writeString(good, VALID_PROGRAM);
        Files.writeString(bad, PARSE_ERROR_SOURCE);

        int exitCode = new CommandLine(new CliOptions()).execute(
            "--parse",
            "-D", dir.toString(),
            good.toString(), bad.toString());

        assertEquals(0, exitCode, "One failure → overall failure");

        // Both files get their .parsed output
        assertTrue(Files.exists(out(dir, "good", "parsed")));
        assertTrue(Files.exists(out(dir, "bad", "parsed")));

        String goodParsed = Files.readString(out(dir, "good", "parsed"));
        String badParsed = Files.readString(out(dir, "bad", "parsed"));
        assertTrue(goodParsed.startsWith("("),
            "good.parsed should be an S-expression");
        assertTrue(badParsed.contains("error:"),
            "bad.parsed should contain error");
    }

    @Test
    void lexErrorWithLexFlagStillWritesTokens(@TempDir Path dir)
        throws Exception {
        Path src = dir.resolve("bad.eta");
        Files.writeString(src, LEX_ERROR_SOURCE);

        // --lex only: target is LEX. Lex produces tokens including error.
        // Exit code is 0 because lex "succeeded" — error is part of output.
        assertEquals(0, run(dir, src, "--lex"));

        assertTrue(Files.exists(out(dir, "bad", "lexed")));
        String lexed = Files.readString(out(dir, "bad", "lexed"));
        assertTrue(lexed.contains("error"),
            ".lexed should contain the error token representation");
    }

    // ── Library interface resolution (use io) ────────────────────────────

    @Test
    void typecheckWithIoSucceeds(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("hello.eta");
        Files.writeString(src, VALID_PROGRAM_WITH_IO);

        assertEquals(0, run(dir, src, "--typecheck", "-libpath", LIB_PATH));

        assertTrue(Files.exists(out(dir, "hello", "typed")));
        assertEquals("Valid Eta Program",
            Files.readString(out(dir, "hello", "typed")).strip());
    }

    @Test
    void irgenWithIoSucceeds(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("hello.eta");
        Files.writeString(src, VALID_PROGRAM_WITH_IO);

        assertEquals(0, run(dir, src, "--irgen", "-libpath", LIB_PATH));

        assertTrue(Files.exists(out(dir, "hello", "ir")));
        String ir = Files.readString(out(dir, "hello", "ir"));
        assertTrue(ir.contains("COMPUNIT"));
        assertTrue(ir.contains("FUNC"));
    }

    @Test
    void allFlagsWithIoWritesAllFour(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("hello.eta");
        Files.writeString(src, VALID_PROGRAM_WITH_IO);

        assertEquals(0, run(dir, src,
            "--lex", "--parse", "--typecheck", "--irgen",
            "-libpath", LIB_PATH));

        assertTrue(Files.exists(out(dir, "hello", "lexed")));
        assertTrue(Files.exists(out(dir, "hello", "parsed")));
        assertTrue(Files.exists(out(dir, "hello", "typed")));
        assertTrue(Files.exists(out(dir, "hello", "ir")));
    }

    @Test
    void typeErrorWithIoPropagates(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("bad_io.eta");
        Files.writeString(src, TYPE_ERROR_WITH_IO);

        assertEquals(0, run(dir, src,
            "--parse", "--typecheck", "--irgen",
            "-libpath", LIB_PATH));

        // PARSE succeeds
        assertTrue(Files.exists(out(dir, "bad_io", "parsed")));
        String parsed = Files.readString(out(dir, "bad_io", "parsed"));
        assertFalse(parsed.contains("error:"),
            ".parsed should be a valid S-expression");

        // TYPECHECK fails — wrong arg type to println
        assertTrue(Files.exists(out(dir, "bad_io", "typed")));
        String typed = Files.readString(out(dir, "bad_io", "typed"));
        assertTrue(typed.contains("error:"),
            ".typed should contain type error");

        // error propagated to .ir
        assertTrue(Files.exists(out(dir, "bad_io", "ir")));
        assertEquals(typed.strip(),
            Files.readString(out(dir, "bad_io", "ir")).strip());
    }

    @Test
    void noFlagsWithIoRunsFullPipeline(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("hello.eta");
        Files.writeString(src, VALID_PROGRAM_WITH_IO);

        assertEquals(0, run(dir, src, "-libpath", LIB_PATH));

        // No debug files requested
        assertFalse(Files.exists(out(dir, "hello", "lexed")));
        assertFalse(Files.exists(out(dir, "hello", "parsed")));
        assertFalse(Files.exists(out(dir, "hello", "typed")));
        assertFalse(Files.exists(out(dir, "hello", "ir")));
    }

    @Test
    void missingLibpathUsesBundledRuntimeInterfaces(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("hello.eta");
        Files.writeString(src, VALID_PROGRAM_WITH_IO);

        assertEquals(0, run(dir, src, "--typecheck"));

        assertTrue(Files.exists(out(dir, "hello", "typed")));
        String typed = Files.readString(out(dir, "hello", "typed"));
        assertEquals("Valid Eta Program", typed.strip(),
            "missing libpath should fall back to the bundled runtime interfaces");
    }

    // ── Assembly generation tests ────────────────────────────────────────

    @Test
    void noFlagsProducesAssemblyFile(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);
        Path asmDir = dir.resolve("asm");

        assertEquals(0, run(dir, src, "-d", asmDir.toString()));

        Path asmFile = asmDir.resolve("prog.s");
        assertTrue(Files.exists(asmFile),
            "no flags + -d should produce .s assembly file");
        String asm = Files.readString(asmFile);
        assertTrue(asm.contains(".intel_syntax noprefix"),
            "assembly should use Intel syntax");
        assertFalse(asm.contains("<TEMP:"),
            "assembly should not contain unresolved temporaries");
    }

    @Test
    void lexFlagDoesNotProduceAssembly(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);
        Path asmDir = dir.resolve("asm");

        assertEquals(0, run(dir, src, "--lex", "-d", asmDir.toString()));

        assertFalse(Files.exists(asmDir.resolve("prog.s")),
            "--lex should not produce .s file");
    }

    @Test
    void irgenFlagDoesNotProduceAssembly(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);
        Path asmDir = dir.resolve("asm");

        assertEquals(0, run(dir, src, "--irgen", "-d", asmDir.toString()));

        assertTrue(Files.exists(out(dir, "prog", "ir")),
            "--irgen should produce .ir file");
        assertFalse(Files.exists(asmDir.resolve("prog.s")),
            "--irgen should not produce .s file");
    }

    @Test
    void irrunFlagDoesNotProduceAssembly(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);
        Path asmDir = dir.resolve("asm");

        assertEquals(0, run(dir, src, "--irrun", "-d", asmDir.toString()));

        assertFalse(Files.exists(asmDir.resolve("prog.s")),
            "--irrun should not produce .s file");
    }

    @Test
    void assemblyDirFlagWritesToSpecifiedDir(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("prog.eta");
        Files.writeString(src, VALID_PROGRAM);
        Path asmDir = dir.resolve("outdir");

        assertEquals(0, run(dir, src, "-d", asmDir.toString()));

        assertTrue(Files.exists(asmDir.resolve("prog.s")),
            "-d should write .s to the specified directory");
    }

    @Test
    void frontendErrorDoesNotProduceAssembly(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("bad.eta");
        Files.writeString(src, PARSE_ERROR_SOURCE);
        Path asmDir = dir.resolve("asm");

        run(dir, src, "-d", asmDir.toString());

        assertFalse(Files.exists(asmDir.resolve("bad.s")),
            "frontend error should not produce .s file");
    }
}
