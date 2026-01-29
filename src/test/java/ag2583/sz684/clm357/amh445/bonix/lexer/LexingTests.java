package ag2583.sz684.clm357.amh445.bonix.lexer;

import org.junit.jupiter.api.Test;

import java.io.FileNotFoundException;
import java.io.FileReader;

public class LexingTests {
    @Test
    public void test() throws FileNotFoundException {
        Lexer lexer = new Lexer(new FileReader("resources/examples/hello.eta"));

    }
}
