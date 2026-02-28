import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import java.io.InputStreamReader;

class TestIt {

    static void main(String[] argv) throws java.io.IOException {
        Lexer lex = new Lexer(new InputStreamReader(System.in));
        while (true) {
            try {
                var t = lex.nextToken();
                if (t == null) {
                    break;
                }
                System.out.println("token: " + t);
            } catch (Error e) {
                System.out.println("lexical error at line " + lex.line() +
                    ", column " + lex.column());
                break;
            }
        }
    }
}
