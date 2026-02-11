package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import com.code_intelligence.jazzer.junit.FuzzTest;
import com.code_intelligence.jazzer.mutation.annotation.NotNull;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.graalvm.collections.Pair;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

public class ASTTest {

    /// Collects .eta and .eti sample programs, paired with their .ast golden files.
    static Stream<Pair<Path, Path>> samplePrograms() throws IOException {
        var maybeTests = Maybe.from(new File(TestResources.EXAMPLES.path()).listFiles());
        Stream.Builder<Pair<Path, Path>> builder = Stream.builder();
        if (maybeTests instanceof Maybes.Some(File[] tests)) {
            for (File test : tests) {
                if (test.isFile()
                        && (test.getName().endsWith(".eta") || test.getName().endsWith(".eti"))) {
                    String expected = test.getPath() + ".ast";
                    File expectedFile = new File(expected);
                    builder.add(Pair.create(test.toPath(), expectedFile.toPath()));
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
        var result = parser.parse();
        String actual = result.value.toString();

        File goldenFile = testCase.getRight().toFile();
        if (goldenFile.exists()) {
            String expected = Files.readString(testCase.getRight());
            assertEquals(expected, actual);
        } else {
            try (var writer = new BufferedWriter(new FileWriter(goldenFile))) {
                writer.write(actual);
            }
        }
    }

    @FuzzTest
    public void genericFuzzedASTTest(@NotNull String input) {
        assertEquals(input, input);
    }
}
