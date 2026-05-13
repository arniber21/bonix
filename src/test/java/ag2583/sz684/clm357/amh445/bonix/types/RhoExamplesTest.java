package ag2583.sz684.clm357.amh445.bonix.types;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/// End-to-end pipeline test for positive Rho example programs.
/// Discovers every `.rh` file under `src/test/resources/examples/rho/`
/// and verifies it parses + typechecks cleanly, producing a typed AST.
class RhoExamplesTest {

    private static final Path RHO_DIR = TestResources.EXAMPLES.asPath().resolve("rho");
    private static final Path LIB_DIR = Path.of("eth/tests/pa6");

    static Stream<Arguments> rhoExampleFiles() throws Exception {
        return Files.list(RHO_DIR)
            .filter(Files::isRegularFile)
            .filter(path -> path.getFileName().toString().endsWith(".rh"))
            .sorted(Comparator.comparing(path -> path.getFileName().toString()))
            .map(path -> Arguments.of(path.getFileName().toString()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rhoExampleFiles")
    void rhoExampleParsesAndTypeChecks(String fileName) {
        assertThatCode(() -> parseAndTypeCheck(fileName)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rhoExampleFiles")
    void rhoExampleProducesTypedAst(String fileName) throws Exception {
        TypedASTNode.TypedProgram tp = parseAndTypeCheck(fileName);
        assertThat(tp).isNotNull();
        assertThat(tp.definitions()).isNotEmpty();
    }

    @Test
    void atLeastOneRhoExample() throws Exception {
        long count = rhoExampleFiles().count();
        assertThat(count)
            .as("Should have positive Rho fixtures under examples/rho/")
            .isPositive();
    }

    private TypedASTNode.TypedProgram parseAndTypeCheck(String fileName) throws Exception {
        Path sourcePath = RHO_DIR.resolve(fileName);
        String source = Files.readString(sourcePath);

        Lexer lexer = new Lexer(new StringReader(source));
        Parser parser = new Parser(lexer);
        Symbol parsed = parser.parse();
        ASTNode.Program program = (ASTNode.Program) parsed.value;

        TypeChecker typeChecker = new TypeChecker(
            new FileControllerImpl(Maybe.some(RHO_DIR), Maybe.some(LIB_DIR), Maybe.none()));
        return typeChecker.check(program);
    }
}
