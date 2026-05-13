package ag2583.sz684.clm357.amh445.bonix.sexpr;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.CodeWriterSExpPrinter;
import ag2583.sz684.clm357.amh445.util.edu.cornell.cs.cs4120.util.SExpPrinter;

import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;

import java_cup.runtime.Symbol;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/// S-expression printing tests for Rho-specific AST shapes
/// (record definitions, null literal, field access / assignment).
public class RhoSExpTest {

    /// Returns the normalized (whitespace-stripped) S-expression. The raw
    /// output from `CodeWriterSExpPrinter` retains whitespace and newlines
    /// reflecting logical structure; we only strip for comparison.
    private static String sexpr(String source) throws Exception {
        return normalize(rawSexpr(source));
    }

    private static String rawSexpr(String source) throws Exception {
        Lexer lexer = new Lexer(new StringReader(source));
        Parser parser = new Parser(lexer);
        Symbol parsed = parser.parse();
        ASTNode ast = (ASTNode) parsed.value;

        StringWriter sw = new StringWriter();
        SExpPrinter printer = new CodeWriterSExpPrinter(new PrintWriter(sw));
        ASTNode.printSExp(printer, ast);
        printer.close();
        return sw.toString();
    }

    private static String normalize(String s) {
        return s.replaceAll("\\s+", "");
    }

    @Nested
    @DisplayName("Generated output formatting")
    class FormattingSExp {

        @Test
        void rawOutputHasWhitespace() throws Exception {
            String raw = rawSexpr("""
                record P { x: int }
                main(args: int[][]) { }
                """);
            assertThat(raw).contains(" ");
        }

        @Test
        void rawOutputHasNewlinesForMultiDefnProgram() throws Exception {
            String raw = rawSexpr("""
                record A { x: int; y: int; z: int }
                record B { p: A; q: A; r: A; s: A }
                first(b: B) : A { return b.p }
                second(b: B) : A { return b.q }
                third(b: B) : A { return b.r }
                main(args: int[][]) { }
                """);
            assertThat(raw)
                .as("OptimalCodeWriter should break long programs across lines")
                .contains("\n");
        }
    }

    @Nested
    @DisplayName("Record definitions")
    class RecordDefinitionSExp {

        @Test
        void emptyRecord() throws Exception {
            String s = sexpr("""
                record Empty {}
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(recordEmpty())");
        }

        @Test
        void singleFieldRecord() throws Exception {
            String s = sexpr("""
                record Box { val: int }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(recordBox((valint)))");
        }

        @Test
        void multipleFieldsRecord() throws Exception {
            String s = sexpr("""
                record Pair { x: int; y: bool }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(recordPair((xint)(ybool)))");
        }

        @Test
        void multiIdFieldRecord() throws Exception {
            String s = sexpr("""
                record Triple { a, b, c: int }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(aint)");
            assertThat(s).contains("(bint)");
            assertThat(s).contains("(cint)");
        }

        @Test
        void recursiveRecord() throws Exception {
            String s = sexpr("""
                record Node { value: int; next: Node }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(recordNode((valueint)(nextNode)))");
        }
    }

    @Nested
    @DisplayName("Null literal")
    class NullSExp {

        @Test
        void nullInRecordVarInit() throws Exception {
            String s = sexpr("""
                record P { x: int }
                f() {
                    p: P = null
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("null");
        }

        @Test
        void nullInArrayVarInit() throws Exception {
            String s = sexpr("""
                f() {
                    a: int[] = null
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("null");
        }

        @Test
        void nullEqualityComparison() throws Exception {
            String s = sexpr("""
                record P { x: int }
                f(p: P) : bool {
                    return p == null
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("null");
            assertThat(s).contains("(==pnull)");
        }
    }

    @Nested
    @DisplayName("Field access (read)")
    class FieldAccessSExp {

        @Test
        void simpleFieldRead() throws Exception {
            String s = sexpr("""
                record P { x: int }
                getX(p: P) : int {
                    return p.x
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(.px)");
        }

        @Test
        void chainedFieldRead() throws Exception {
            String s = sexpr("""
                record Inner { v: int }
                record Outer { inner: Inner }
                getV(o: Outer) : int {
                    return o.inner.v
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(.(.oinner)v)");
        }

        @Test
        void fieldOnArrayElement() throws Exception {
            String s = sexpr("""
                record Item { id: int }
                pick(items: Item[]) : int {
                    return items[0].id
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("id");
            assertThat(s).contains("[]");
        }
    }

    @Nested
    @DisplayName("Field assignment (lvalue)")
    class FieldAssignmentSExp {

        @Test
        void simpleFieldWrite() throws Exception {
            String s = sexpr("""
                record P { x: int }
                setX(p: P, v: int) {
                    p.x = v
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(.px)");
        }

        @Test
        void chainedFieldWrite() throws Exception {
            String s = sexpr("""
                record Inner { v: int }
                record Outer { inner: Inner }
                setV(o: Outer, v: int) {
                    o.inner.v = v
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(.(.oinner)v)");
        }

        @Test
        void writeNullToFieldOfRecordType() throws Exception {
            String s = sexpr("""
                record N { next: N }
                clear(n: N) {
                    n.next = null
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(.nnext)");
            assertThat(s).contains("null");
        }
    }

    @Nested
    @DisplayName("Record types in signatures")
    class RecordTypeSExp {

        @Test
        void recordTypeAsParam() throws Exception {
            String s = sexpr("""
                record P { x: int }
                grab(p: P) : int {
                    return p.x
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("(pP)");
        }

        @Test
        void recordTypeAsReturn() throws Exception {
            String s = sexpr("""
                record P { x: int }
                make() : P {
                    p: P = null
                    return p
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("P");
        }

        @Test
        void recordTypeArrayParam() throws Exception {
            String s = sexpr("""
                record I { id: int }
                count(items: I[]) : int {
                    return length(items)
                }
                main(args: int[][]) { }
                """);
            assertThat(s).contains("[]");
            assertThat(s).contains("I");
        }
    }
}
