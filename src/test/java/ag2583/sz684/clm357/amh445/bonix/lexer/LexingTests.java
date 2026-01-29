package ag2583.sz684.clm357.amh445.bonix.lexer;

import org.junit.jupiter.api.Test;

import java.io.FileReader;
import java.io.IOException;

public class LexingTests {
    @Test
    public void test() throws IOException {
        Lexer lexer = new Lexer(new FileReader("src/test/resources/examples/hello.eta"));
        while (true) {
            System.out.println(lexer.nextToken());
        }
    }
}
