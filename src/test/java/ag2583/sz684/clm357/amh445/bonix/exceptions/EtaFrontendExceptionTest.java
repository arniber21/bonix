package ag2583.sz684.clm357.amh445.bonix.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class EtaFrontendExceptionTest {

    @Nested
    class ConsoleMessageFormat {

        @Test
        void lexicalErrorFormat() {
            var e = new LexingException("Illegal character ?", 1, 1);
            assertThat(e.toConsoleMessage("test.eta"))
                .isEqualTo("Lexical error beginning at test.eta:1:1: Illegal character ?");
        }

        @Test
        void syntaxErrorFormat() {
            var e = new ParsingException("Unexpected token +", 1, 1);
            assertThat(e.toConsoleMessage("test.eta"))
                .isEqualTo("Syntax error beginning at test.eta:1:1: Unexpected token +");
        }

        @Test
        void semanticErrorFormat() {
            var e = new SemanticException("Cannot assign int to bool", 2, 12);
            assertThat(e.toConsoleMessage("test.eta"))
                .isEqualTo("Semantic error beginning at test.eta:2:12: Cannot assign int to bool");
        }
    }

    @Nested
    class FileMessageFormat {

        @Test
        void lexicalErrorFileFormat() {
            var e = new LexingException("Illegal character ?", 1, 1);
            assertThat(e.toFileMessage())
                .isEqualTo("1:1 error:Illegal character ?");
        }

        @Test
        void syntaxErrorFileFormat() {
            var e = new ParsingException("Unexpected token +", 1, 1);
            assertThat(e.toFileMessage())
                .isEqualTo("1:1 error:Unexpected token +");
        }

        @Test
        void semanticErrorFileFormat() {
            var e = new SemanticException("Cannot assign int to bool", 2, 12);
            assertThat(e.toFileMessage())
                .isEqualTo("2:12 error:Cannot assign int to bool");
        }
    }

    @Nested
    class ExceptionHierarchy {

        @Test
        void allSubtypesAreRuntimeExceptions() {
            assertThat(new LexingException("x", 1, 1)).isInstanceOf(RuntimeException.class);
            assertThat(new ParsingException("x", 1, 1)).isInstanceOf(RuntimeException.class);
            assertThat(new SemanticException("x", 1, 1)).isInstanceOf(RuntimeException.class);
        }

        @Test
        void allSubtypesAreEtaFrontendExceptions() {
            assertThat(new LexingException("x", 1, 1)).isInstanceOf(EtaFrontendException.class);
            assertThat(new ParsingException("x", 1, 1)).isInstanceOf(EtaFrontendException.class);
            assertThat(new SemanticException("x", 1, 1)).isInstanceOf(EtaFrontendException.class);
        }

        @Test
        void getMessageReturnsDescription() {
            var e = new SemanticException("Missing return", 1, 13);
            assertThat(e.getMessage()).isEqualTo("Missing return");
        }

        @Test
        void getLineAndColWork() {
            var e = new ParsingException("test", 5, 10);
            assertThat(e.getLine()).isEqualTo(5);
            assertThat(e.getCol()).isEqualTo(10);
        }
    }
}
