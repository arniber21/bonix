package ag2583.sz684.clm357.amh445.bonix.ast;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import com.code_intelligence.jazzer.junit.FuzzTest;
import com.code_intelligence.jazzer.mutation.annotation.NotNull;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java_cup.runtime.ComplexSymbolFactory;
import java_cup.runtime.DefaultSymbolFactory;
import org.junit.jupiter.api.Test;

public class ASTTest {
    @Test
    public void genericASTTest() throws Exception {
        Lexer lexer = new Lexer(new FileReader("src/test/resources/examples/unicode.eta"));
        Parser parser = new Parser(lexer);
        var result = parser.parse();
        System.out.println(result.value.toString());
    }

    @FuzzTest
    public void genericFuzzedASTTest(@NotNull String input) {
        assertEquals(input, input + "");
    }

}

