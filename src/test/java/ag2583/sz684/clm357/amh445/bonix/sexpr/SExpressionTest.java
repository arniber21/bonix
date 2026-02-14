package ag2583.sz684.clm357.amh445.bonix.sexpr;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;

import java.io.FileReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;

import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.CodeWriterSExpPrinter;
import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.SExpPrinter;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

public class SExpressionTest {

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "ack.eta", "arrays.eta", "binsearch.eta", "enigma.eta", "error_invalid_plus.eta",
            "error_question_mark.eta", "fibonacci.eta", "foo_bar.eta",
            "hello.eta", "kmp.eta", "error_kmp_test.eta",
            "kmp.eti", "mkmatrix.eti", "no_han_solo.eta", "primes.eta", "simple.eta",
            "simple2.eta", "simple_program.eta", "unicode.eta"
    })
    public void sExpressionMatchesExpected(String fileName) throws Exception {
        String actual;
        try {
            ASTNode ast = parse(fileName);
            actual = toSExpression(ast);
        } catch (Exception e) {
            actual = e.getMessage();
        }
        String expected = readExpected(fileName);

        assertThat(normalize(actual))
                .as("S-expression for %s", fileName)
                .isEqualTo(normalize(expected));
    }

    private String toSExpression(ASTNode ast) {
        StringWriter sw = new StringWriter();
        SExpPrinter printer = new CodeWriterSExpPrinter(new PrintWriter(sw));
        ASTNode.printSExp(printer, ast);
        printer.close();
        return sw.toString();
    }

    private ASTNode parse(String fileName) throws Exception {
        Path source = TestResources.EXAMPLES.resolve(fileName);
        Lexer lexer = new Lexer(new FileReader(source.toFile()));
        Parser parser = new Parser(lexer);
        var result = parser.parse();
        return (ASTNode) result.value;
    }

    private String readExpected(String fileName) throws Exception {
        Path expected = TestResources.EXAMPLES.resolve(fileName + ".parsedsol");
        return TestResources.readNormalized(expected);
    }

    /// Normalizes whitespace so that formatting differences don't cause false failures.
    private String normalize(String s) {
        return s.strip().replaceAll("\\s+", "");
    }
}
