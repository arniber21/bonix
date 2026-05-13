package ag2583.sz684.clm357.amh445.bonix.types;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.exceptions.InterfaceMismatchException;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import java_cup.runtime.Symbol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/// Validates that {@link TypeChecker#validateAgainstRhoInterface} correctly detects
/// every class of ri/rh mismatch, and does NOT throw for valid prefix relationships.
class RhoInterfaceMismatchTest {

    private static final Path NEG_DIR =
        Path.of("src/test/resources/examples/rho_negative_interface");
    private static final Path POS_DIR =
        Path.of("src/test/resources/examples/rhotest_modules");

    // ── Negative: each .ri file pairs with a mismatched .rh ──────────────────

    static Stream<Arguments> mismatchModules() throws Exception {
        return Files.list(NEG_DIR)
            .filter(Files::isRegularFile)
            .filter(p -> p.getFileName().toString().endsWith(".ri"))
            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
            .map(p -> Arguments.of(p.getFileName().toString().replace(".ri", "")));
    }

    @ParameterizedTest(name = "mismatch: {0}")
    @MethodSource("mismatchModules")
    void validateThrowsInterfaceMismatch(String modName) throws Exception {
        FileControllerImpl fc = new FileControllerImpl(
            Maybe.some(NEG_DIR), Maybe.none(), Maybe.none());
        TypeChecker checker = new TypeChecker(fc);
        TypedProgram typed = typeCheckModule(NEG_DIR, modName, checker);

        assertThatThrownBy(() -> checker.validateAgainstRhoInterface(modName, typed))
            .isInstanceOf(InterfaceMismatchException.class);
    }

    // ── Positive: valid ri/rh relationships must not throw ───────────────────

    @Test
    void hiddenFunctionDoesNotThrow() throws Exception {
        // calclib.ri only exposes compute(); helper() is private in calclib.rh
        assertValidInterface(POS_DIR, "calclib");
    }

    @Test
    void recordPrefixDoesNotThrow() throws Exception {
        // shapes.ri exposes Point{x,y}; shapes.rh has Point{x,y,label}
        assertValidInterface(POS_DIR, "shapes");
    }

    @Test
    void matchingInterfaceDoesNotThrow() throws Exception {
        // adder.ri and adder.rh agree exactly
        assertValidInterface(POS_DIR, "adder");
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private void assertValidInterface(Path dir, String modName) throws Exception {
        FileControllerImpl fc = new FileControllerImpl(
            Maybe.some(dir), Maybe.none(), Maybe.none());
        TypeChecker checker = new TypeChecker(fc);
        TypedProgram typed = typeCheckModule(dir, modName, checker);

        assertThatCode(() -> checker.validateAgainstRhoInterface(modName, typed))
            .doesNotThrowAnyException();
    }

    private TypedProgram typeCheckModule(Path dir, String modName, TypeChecker checker)
            throws Exception {
        String source = Files.readString(dir.resolve(modName + ".rh"));
        Lexer lexer = new Lexer(new StringReader(source));
        Parser parser = new Parser(lexer);
        Object parsed = parser.parse().value;
        ASTNode.Program prog = switch (parsed) {
            case ASTNode.Program p -> p;
            case ASTNode.Interface iface -> new ASTNode.Program(
                java.util.List.of(),
                iface.recordDefinitions().stream().map(r -> (ASTNode) r).toList());
            default -> throw new IllegalStateException(
                "Unexpected parse result for module '" + modName + "': " + parsed);
        };
        return checker.check(prog);
    }
}
