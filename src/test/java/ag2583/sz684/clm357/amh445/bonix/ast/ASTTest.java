package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import java_cup.runtime.Symbol;
import java_cup.runtime.SymbolFactory;
import org.graalvm.collections.Pair;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

public class ASTTest {

    /// Collects .eta and .eti sample programs, paired with their .ast golden
    /// files.
    static Stream<Pair<Path, Path>> samplePrograms() throws IOException {
        var maybeTests = Maybe.from(
            new File(TestResources.EXAMPLES.path()).listFiles());
        Stream.Builder<Pair<Path, Path>> builder = Stream.builder();
        if (maybeTests instanceof Maybes.Some(File[] tests)) {
            for (File test : tests) {
                if (test.isFile()
                    && (test.getName().endsWith(".eta") || test.getName()
                    .endsWith(".eti"))) {
                    String expected = test.getPath() + ".ast";
                    File expectedFile = new File(expected);
                    builder.add(
                        Pair.create(test.toPath(), expectedFile.toPath()));
                }
            }
        }
        return builder.build();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samplePrograms")
    public void genericASTTest(Pair<Path, Path> testCase) throws Exception {
        Lexer lexer = new Lexer(new FileReader(testCase.getLeft().toFile()));
        Parser parser = new Parser(lexer);
        Symbol result = null;
        String actual;
        try {
            result = parser.parse();
            actual = result.value.toString();
        } catch (Exception e) {
            actual = e.getMessage();
        }

        File goldenFile = testCase.getRight().toFile();
        if (goldenFile.exists()) {
            String expected = TestResources.readNormalized(testCase.getRight());
            assertEquals(expected, actual);
        } else {
            try (var writer = new BufferedWriter(new FileWriter(goldenFile))) {
                writer.write(actual);
            }
        }

        // Write .json sibling for interactive AST viewing
        if (result != null && result.value instanceof ASTNode astNode) {
            Path jsonPath = Path.of(
                testCase.getRight().toString().replace(".ast", ".json"));
            Files.writeString(jsonPath, astNode.toJson());
        }
    }

}
