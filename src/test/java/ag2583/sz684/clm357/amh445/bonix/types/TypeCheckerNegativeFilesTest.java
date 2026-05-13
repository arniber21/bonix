package ag2583.sz684.clm357.amh445.bonix.types;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.exceptions.EtaFrontendException;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java_cup.runtime.Symbol;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TypeCheckerNegativeFilesTest {

    private static final Path NEGATIVE_DIR = Path.of("src/test/resources/examples/negative_typecheck");
    private static final Path LIB_DIR = Path.of("eth/tests/pa6");

    /// Optional first-line directive: `// EXPECTED: <substring>`. When present,
    /// the thrown exception's message must contain the substring — guards
    /// against tests passing for the *wrong* reason (e.g. unrelated parse
    /// errors or imported-file failures masking the real bug).
    private static final Pattern EXPECTED_DIRECTIVE =
        Pattern.compile("^\\s*//\\s*EXPECTED:\\s*(.*?)\\s*$");

    static Stream<Arguments> negativeFiles() throws Exception {
        return Files.list(NEGATIVE_DIR)
            .filter(Files::isRegularFile)
            .filter(path -> {
                String n = path.getFileName().toString();
                return n.endsWith(".eta") || n.endsWith(".rh");
            })
            .sorted(Comparator.comparing(path -> path.getFileName().toString()))
            .map(path -> Arguments.of(path.getFileName().toString()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("negativeFiles")
    void negativeFixturesShouldFailTypeChecking(String fileName) throws Exception {
        Maybe<String> expected = readExpectedSubstring(fileName);
        var assertion = assertThatThrownBy(() -> parseAndTypeCheck(fileName))
            .isInstanceOf(EtaFrontendException.class);

        if (expected instanceof ag2583.sz684.clm357.amh445.util.maybe.Maybes.Some<String>(
            String substring
        )) {
            assertion.hasMessageContaining(substring);
        }
    }

    private Maybe<String> readExpectedSubstring(String fileName) throws Exception {
        Path sourcePath = NEGATIVE_DIR.resolve(fileName);
        try (Stream<String> lines = Files.lines(sourcePath)) {
            return lines.findFirst()
                .map(line -> {
                    Matcher m = EXPECTED_DIRECTIVE.matcher(line);
                    return m.matches() ? Maybe.some(m.group(1)) : Maybe.<String>none();
                })
                .orElse(Maybe.none());
        }
    }

    private void parseAndTypeCheck(String fileName) throws Exception {
        Path sourcePath = NEGATIVE_DIR.resolve(fileName);
        String source = Files.readString(sourcePath);

        Lexer lexer = new Lexer(new StringReader(source));
        Parser parser = new Parser(lexer);
        Symbol parsed = parser.parse();
        ASTNode.Program program = (ASTNode.Program) parsed.value;

        TypeChecker typeChecker = new TypeChecker(
            new FileControllerImpl(Maybe.some(NEGATIVE_DIR), Maybe.some(LIB_DIR), Maybe.none()));
        typeChecker.check(program);
    }

    /// Sanity test: every negative fixture MUST declare an `EXPECTED:` directive
    /// going forward. New Rho fixtures (53+) are required to have one.
    @org.junit.jupiter.api.Test
    void rhoNegativeFixturesAllDeclareExpected() throws Exception {
        var missing = Files.list(NEGATIVE_DIR)
            .filter(Files::isRegularFile)
            .filter(p -> {
                String n = p.getFileName().toString();
                // Rho-specific negative fixtures use .rh and are required to
                // declare an EXPECTED: directive.
                return n.endsWith(".rh");
            })
            .filter(p -> {
                try (Stream<String> lines = Files.lines(p)) {
                    return lines.findFirst()
                        .map(l -> !EXPECTED_DIRECTIVE.matcher(l).matches())
                        .orElse(true);
                } catch (Exception e) {
                    return true;
                }
            })
            .map(p -> p.getFileName().toString())
            .sorted()
            .toList();

        assertThat(missing)
            .as("Rho negative fixtures missing EXPECTED: directive")
            .isEmpty();
    }
}
