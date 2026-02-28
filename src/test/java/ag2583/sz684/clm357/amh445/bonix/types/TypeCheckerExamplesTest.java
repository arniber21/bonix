package ag2583.sz684.clm357.amh445.bonix.types;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import java.util.stream.Stream;
import java_cup.runtime.Symbol;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TypeCheckerExamplesTest {

    private static final Path EXAMPLES_DIR = TestResources.EXAMPLES.asPath();
    private static final Path LIB_DIR = Path.of("eth/tests/pa6");
    private static final Set<String> SHOULD_FAIL_TYPECHECK = Set.of(
        "error_invalid_plus.eta",
        "error_kmp_test.eta",
        "error_question_mark.eta",
        "hello_global_decl.eta",
        "arrays.eta", // this one and the next both have unparseInt() without importing conv
        "comma_array.eta",
        "error_no_def.eta",
        "err_arr_bracket.eta",
        "err_global_arr.eta"
    );

    static Stream<Arguments> etaExampleFiles() throws Exception {
        return Files.list(EXAMPLES_DIR)
            .filter(Files::isRegularFile)
            .filter(path -> path.getFileName().toString().endsWith(".eta"))
            .sorted(Comparator.comparing(path -> path.getFileName().toString()))
            .map(path -> {
                String fileName = path.getFileName().toString();
                boolean shouldTypeCheck = !SHOULD_FAIL_TYPECHECK.contains(fileName);
                return Arguments.of(fileName, shouldTypeCheck);
            });
    }

    @ParameterizedTest(name = "{0} -> shouldTypeCheck={1}")
    @MethodSource("etaExampleFiles")
    void typeCheckerBehaviorOnExamples(String fileName, boolean shouldTypeCheck) {
        if (shouldTypeCheck) {
            assertThatCode(() -> parseAndTypeCheck(fileName)).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> parseAndTypeCheck(fileName)).isInstanceOf(Exception.class);
        }
    }

    private void parseAndTypeCheck(String fileName) throws Exception {
        Path sourcePath = EXAMPLES_DIR.resolve(fileName);
        String source = Files.readString(sourcePath);

        Lexer lexer = new Lexer(new StringReader(source));
        Parser parser = new Parser(lexer);
        Symbol parsed = parser.parse();
        ASTNode.Program program = (ASTNode.Program) parsed.value;

        TypeChecker typeChecker = new TypeChecker(
            new FileControllerImpl(Maybe.some(EXAMPLES_DIR), Maybe.some(LIB_DIR), Maybe.none()));
        typeChecker.check(program);
    }
}
