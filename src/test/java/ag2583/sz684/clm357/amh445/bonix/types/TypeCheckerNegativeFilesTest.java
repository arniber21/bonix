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
import java.util.stream.Stream;
import java_cup.runtime.Symbol;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TypeCheckerNegativeFilesTest {

    private static final Path NEGATIVE_DIR = Path.of("src/test/resources/examples/negative_typecheck");
    private static final Path LIB_DIR = Path.of("eth/tests/pa6");

    static Stream<Arguments> negativeFiles() throws Exception {
        return Files.list(NEGATIVE_DIR)
            .filter(Files::isRegularFile)
            .filter(path -> path.getFileName().toString().endsWith(".eta"))
            .sorted(Comparator.comparing(path -> path.getFileName().toString()))
            .map(path -> Arguments.of(path.getFileName().toString()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("negativeFiles")
    void negativeFixturesShouldFailTypeChecking(String fileName) {
        assertThatThrownBy(() -> parseAndTypeCheck(fileName))
            .isInstanceOf(EtaFrontendException.class);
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
}
