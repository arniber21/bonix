package ag2583.sz684.clm357.amh445.bonix.lexer;

import org.graalvm.collections.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class LexingTests {

    static final String RESOURCES = "src/test/resources/";

    /// List of sample programs with expected outputs
    static Stream<Pair<Path, Path>> samplePrograms() {
        return Stream.of(
                Pair.create(Paths.get(RESOURCES + "examples/hello.eta"),  Paths.get(RESOURCES + "examples/hello.expected")),
                Pair.create(Paths.get(RESOURCES + "examples/arrays.eta"),  Paths.get(RESOURCES + "examples/arrays.expected")),
                Pair.create(Paths.get(RESOURCES + "examples/fibonacci.eta"),  Paths.get(RESOURCES + "examples/fibonacci.expected")),
                Pair.create(Paths.get(RESOURCES + "examples/unicode.eta"),  Paths.get(RESOURCES + "examples/unicode.expected"))
        );
    }

    @ParameterizedTest
    @MethodSource("samplePrograms")
    public void testLexerOnSamplePrograms(Pair<Path, Path> testCase) throws IOException {
        Lexer lexer = new Lexer(new FileReader(testCase.getLeft().toFile()));
        BufferedReader reader = new BufferedReader(new FileReader(testCase.getRight().toFile()));

        while (true) {
            var token = lexer.nextToken();
            String expectedToken = reader.readLine();
            if(token == null) break;
            assertEquals(token.toString(), expectedToken);
        }
    }
}
