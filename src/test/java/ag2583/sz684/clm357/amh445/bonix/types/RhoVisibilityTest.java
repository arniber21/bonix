package ag2583.sz684.clm357.amh445.bonix.types;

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

/// Verifies that a caller cannot access functions hidden by a module's .ri interface.
/// Each .rh file in rho_negative_visibility/ that has an EXPECTED: directive must
/// fail type-checking with that substring.
class RhoVisibilityTest {

    private static final Path VISIBILITY_DIR =
        Path.of("src/test/resources/examples/rho_negative_visibility");

    private static final Pattern EXPECTED_DIRECTIVE =
        Pattern.compile("^\\s*//\\s*EXPECTED:\\s*(.*?)\\s*$");

    static Stream<Arguments> visibilityFiles() throws Exception {
        return Files.list(VISIBILITY_DIR)
            .filter(Files::isRegularFile)
            .filter(p -> p.getFileName().toString().endsWith(".rh"))
            .filter(p -> p.getFileName().toString().startsWith("caller"))
            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
            .map(p -> Arguments.of(p.getFileName().toString()));
    }

    @ParameterizedTest(name = "visibility: {0}")
    @MethodSource("visibilityFiles")
    void callerShouldFailTypeChecking(String fileName) throws Exception {
        Path sourcePath = VISIBILITY_DIR.resolve(fileName);
        String source = Files.readString(sourcePath);
        Maybe<String> expected = readExpectedSubstring(sourcePath);

        var assertion = assertThatThrownBy(() -> {
            Lexer lexer = new Lexer(new StringReader(source));
            Parser parser = new Parser(lexer);
            Symbol parsed = parser.parse();
            ASTNode.Program program = (ASTNode.Program) parsed.value;
            TypeChecker typeChecker = new TypeChecker(
                new FileControllerImpl(
                    Maybe.some(VISIBILITY_DIR), Maybe.some(VISIBILITY_DIR), Maybe.none()));
            typeChecker.check(program);
        }).isInstanceOf(EtaFrontendException.class);

        if (expected instanceof ag2583.sz684.clm357.amh445.util.maybe.Maybes.Some<String>(
            String substring
        )) {
            assertion.hasMessageContaining(substring);
        }
    }

    private Maybe<String> readExpectedSubstring(Path path) throws Exception {
        try (Stream<String> lines = Files.lines(path)) {
            return lines.findFirst()
                .map(line -> {
                    Matcher m = EXPECTED_DIRECTIVE.matcher(line);
                    return m.matches() ? Maybe.some(m.group(1)) : Maybe.<String>none();
                })
                .orElse(Maybe.none());
        }
    }
}
