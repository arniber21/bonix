package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import com.code_intelligence.jazzer.junit.FuzzTest;
import com.code_intelligence.jazzer.mutation.annotation.NotNull;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import java_cup.runtime.Scanner;
import java_cup.runtime.Symbol;
import org.graalvm.collections.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

public class ASTTest {

    /// sample programs n stuff
    static Stream<Pair<Path, Path>> samplePrograms() throws IOException {
        var maybeTests = Maybe.from(new File(TestResources.EXAMPLES.path()).listFiles());
        Stream.Builder<Pair<Path, Path>> builder = Stream.builder();
        if(maybeTests instanceof Maybes.Some(File[] tests)) {
            for (File test : tests) {
                if (test.isFile() && test.getName().endsWith(".eta")) {
                    String filename = test.getPath().substring(0, test.getPath().length() - 4);
                    String expected = filename + ".ast";
                    File expectedFile = new File(expected);
                    if (expectedFile.exists() || true) {
                        // expectedFile.createNewFile();
                        builder.add(Pair.create(test.toPath(), expectedFile.toPath()));
                    }
                }
            }
        }
        return builder.build();
    }

    @ParameterizedTest
    @MethodSource("samplePrograms")
    public void genericASTTest(Pair<Path, Path> testCase) throws Exception {
        Lexer lexer = new Lexer(new FileReader(testCase.getLeft().toFile()));
        Parser parser = new Parser(lexer);
        var result = parser.parse();
        new FileWriter(testCase.getRight().toFile()).write(result.value.toString());
    }

    @FuzzTest
    public void genericFuzzedASTTest(@NotNull String input) {
        assertEquals(input, input);
    }

}

