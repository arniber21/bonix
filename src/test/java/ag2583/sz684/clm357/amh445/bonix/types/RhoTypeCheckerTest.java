package ag2583.sz684.clm357.amh445.bonix.types;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Program;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedAssignment;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedComparisonOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFieldAccess;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFieldAccessTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedNullLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedRecordDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.exceptions.SemanticException;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.StringReader;
import java.nio.file.Path;
import java_cup.runtime.Symbol;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/// Comprehensive unit tests for the Rho extension of the type checker.
/// Drives the full parser+typechecker pipeline from source strings so the
/// tests exercise exactly what user-facing programs see: nominal records
/// (incl. recursive and mutually recursive), the `null` literal in
/// checking-mode contexts, and the new TypedAST nodes that result.
class RhoTypeCheckerTest {

    private static TypedProgram check(String source) throws Exception {
        Lexer lexer = new Lexer(new StringReader(source));
        Parser parser = new Parser(lexer);
        Symbol parsed = parser.parse();
        Program prog = (Program) parsed.value;
        TypeChecker tc = new TypeChecker(new FileControllerImpl(
            Maybe.some(Path.of("src/test/resources/examples/")),
            Maybe.some(Path.of("eth/tests/pa6")),
            Maybe.none()));
        return tc.check(prog);
    }

    private static <T extends TypedASTNode.TypedDefinition> T findDef(
        TypedProgram tp, Class<T> cls, String name) {
        return tp.definitions().stream()
            .filter(cls::isInstance)
            .map(cls::cast)
            .filter(d -> nameOf(d).equals(name))
            .findFirst()
            .orElseThrow(() -> new AssertionError("definition not found: " + name));
    }

    private static String nameOf(TypedASTNode.TypedDefinition d) {
        return switch (d) {
            case TypedASTNode.TypedFunctionDefinition f -> f.name();
            case TypedASTNode.TypedGlobalVariableDeclaration g -> g.name();
            case TypedRecordDefinition r -> r.name();
        };
    }

    @Nested
    class RecordDefinitionTests {

        @Test
        void emptyRecordTypeChecks() throws Exception {
            TypedProgram tp = check("""
                record Empty { }
                main(args: int[][]) { }
                """);
            TypedRecordDefinition trd = findDef(tp, TypedRecordDefinition.class, "Empty");
            assertThat(trd.fields()).isEmpty();
        }

        @Test
        void singleFieldRecord() throws Exception {
            TypedProgram tp = check("""
                record Box { v: int }
                main(args: int[][]) { }
                """);
            TypedRecordDefinition trd = findDef(tp, TypedRecordDefinition.class, "Box");
            assertThat(trd.fields()).hasSize(1);
            assertThat(trd.fields().getFirst().name()).isEqualTo("v");
            assertThat(trd.fields().getFirst().type()).isEqualTo(Type.IntegerType);
        }

        @Test
        void multiIdFieldExpands() throws Exception {
            TypedProgram tp = check("""
                record Triple { a, b, c: int }
                main(args: int[][]) { }
                """);
            TypedRecordDefinition trd = findDef(tp, TypedRecordDefinition.class, "Triple");
            assertThat(trd.fields()).hasSize(3);
            assertThat(trd.fields().stream().map(TypedASTNode.TypedFieldDeclaration::name))
                .containsExactly("a", "b", "c");
            assertThat(trd.fields()).allSatisfy(f ->
                assertThat(f.type()).isEqualTo(Type.IntegerType));
        }

        @Test
        void heterogeneousFields() throws Exception {
            TypedProgram tp = check("""
                record Mix { i: int; b: bool; arr: int[] }
                main(args: int[][]) { }
                """);
            TypedRecordDefinition trd = findDef(tp, TypedRecordDefinition.class, "Mix");
            assertThat(trd.fields()).hasSize(3);
            assertThat(trd.fields().get(0).type()).isEqualTo(Type.IntegerType);
            assertThat(trd.fields().get(1).type()).isEqualTo(Type.BooleanType);
            assertThat(trd.fields().get(2).type())
                .isEqualTo(new Type.ArrayType(Type.IntegerType));
        }

        @Test
        void selfRecursiveRecord() throws Exception {
            TypedProgram tp = check("""
                record Node {
                    value: int
                    next: Node
                }
                main(args: int[][]) { }
                """);
            TypedRecordDefinition trd = findDef(tp, TypedRecordDefinition.class, "Node");
            assertThat(trd.fields().get(1).type())
                .isEqualTo(new Type.RecordType("Node"));
        }

        @Test
        void mutuallyRecursiveRecords() throws Exception {
            TypedProgram tp = check("""
                record A { b: B }
                record B { a: A }
                main(args: int[][]) { }
                """);
            TypedRecordDefinition a = findDef(tp, TypedRecordDefinition.class, "A");
            TypedRecordDefinition b = findDef(tp, TypedRecordDefinition.class, "B");
            assertThat(a.fields().getFirst().type())
                .isEqualTo(new Type.RecordType("B"));
            assertThat(b.fields().getFirst().type())
                .isEqualTo(new Type.RecordType("A"));
        }

        @Test
        void duplicateRecordRejected() {
            assertThatThrownBy(() -> check("""
                record P { x: int }
                record P { y: int }
                main(args: int[][]) { }
                """))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("Duplicate record");
        }

        @Test
        void duplicateFieldRejected() {
            assertThatThrownBy(() -> check("""
                record Bad { x: int; x: bool }
                main(args: int[][]) { }
                """))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("Duplicate field");
        }

        @Test
        void unknownRecordTypeInFieldRejected() {
            assertThatThrownBy(() -> check("""
                record Bad { x: NonExistent }
                main(args: int[][]) { }
                """))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("Unknown record type");
        }

        @Test
        void recordSchemaConvenienceMethod() {
            TypedRecordDefinition trd = new TypedRecordDefinition("R", java.util.List.of(
                new TypedASTNode.TypedFieldDeclaration("a", Type.IntegerType, 0, 0),
                new TypedASTNode.TypedFieldDeclaration("b", Type.BooleanType, 0, 0)),
                0, 0);
            assertThat(trd.schema()).hasSize(2);
            assertThat(trd.schema().getFirst().getLeft()).isEqualTo("a");
            assertThat(trd.schema().getFirst().getRight()).isEqualTo(Type.IntegerType);
        }
    }

    @Nested
    class FieldAccessTests {

        @Test
        void readSimpleField() throws Exception {
            TypedProgram tp = check("""
                record P { x: int }
                getX(p: P): int { return p.x }
                main(args: int[][]) { }
                """);
            var getX = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "getX");
            TypedReturnStatement ret = (TypedReturnStatement) getX.body().statements().getFirst();
            TypedFieldAccess fa = (TypedFieldAccess) ret.values().getFirst();
            assertThat(fa.field()).isEqualTo("x");
            assertThat(fa.type()).isEqualTo(Type.IntegerType);
            assertThat(fa.object().type()).isEqualTo(new Type.RecordType("P"));
        }

        @Test
        void readDifferentFieldTypes() throws Exception {
            TypedProgram tp = check("""
                record Mix { i: int; b: bool }
                getI(m: Mix): int { return m.i }
                getB(m: Mix): bool { return m.b }
                main(args: int[][]) { }
                """);
            var getI = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "getI");
            var getB = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "getB");
            var iAccess = (TypedFieldAccess)
                ((TypedReturnStatement) getI.body().statements().getFirst()).values().getFirst();
            var bAccess = (TypedFieldAccess)
                ((TypedReturnStatement) getB.body().statements().getFirst()).values().getFirst();
            assertThat(iAccess.type()).isEqualTo(Type.IntegerType);
            assertThat(bAccess.type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void chainedFieldAccess() throws Exception {
            TypedProgram tp = check("""
                record Inner { v: int }
                record Outer { i: Inner }
                deep(o: Outer): int { return o.i.v }
                main(args: int[][]) { }
                """);
            var deep = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "deep");
            TypedReturnStatement ret = (TypedReturnStatement) deep.body().statements().getFirst();
            TypedFieldAccess outer = (TypedFieldAccess) ret.values().getFirst();
            assertThat(outer.field()).isEqualTo("v");
            assertThat(outer.type()).isEqualTo(Type.IntegerType);
            TypedFieldAccess inner = (TypedFieldAccess) outer.object();
            assertThat(inner.field()).isEqualTo("i");
            assertThat(inner.type()).isEqualTo(new Type.RecordType("Inner"));
        }

        @Test
        void unknownFieldRejected() {
            assertThatThrownBy(() -> check("""
                record P { x: int }
                bad(p: P): int { return p.z }
                main(args: int[][]) { }
                """))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("has no field z");
        }

        @Test
        void fieldOnNonRecordRejected() {
            assertThatThrownBy(() -> check("""
                main(args: int[][]) {
                    x: int = 5
                    y: int = x.foo
                }
                """))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("Field access requires a record");
        }
    }

    @Nested
    class FieldAssignmentTests {

        @Test
        void writeIntField() throws Exception {
            TypedProgram tp = check("""
                record P { x: int }
                setX(p: P, v: int) {
                    p.x = v
                }
                main(args: int[][]) { }
                """);
            var setX = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "setX");
            TypedAssignment ta = (TypedAssignment) setX.body().statements().getFirst();
            TypedFieldAccessTarget tgt = (TypedFieldAccessTarget) ta.targets().getFirst();
            assertThat(tgt.field()).isEqualTo("x");
            assertThat(tgt.type()).isEqualTo(Type.IntegerType);
            assertThat(tgt.object().type()).isEqualTo(new Type.RecordType("P"));
        }

        @Test
        void writeBoolField() throws Exception {
            TypedProgram tp = check("""
                record P { b: bool }
                flip(p: P, x: bool) {
                    p.b = x
                }
                main(args: int[][]) { }
                """);
            var flip = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "flip");
            TypedAssignment ta = (TypedAssignment) flip.body().statements().getFirst();
            TypedFieldAccessTarget tgt = (TypedFieldAccessTarget) ta.targets().getFirst();
            assertThat(tgt.type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void writeRecordFieldFromNull() throws Exception {
            TypedProgram tp = check("""
                record N { next: N }
                clear(n: N) {
                    n.next = null
                }
                main(args: int[][]) { }
                """);
            var clear = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "clear");
            TypedAssignment ta = (TypedAssignment) clear.body().statements().getFirst();
            assertThat(ta.values().getFirst()).isInstanceOf(TypedNullLiteral.class);
            assertThat(ta.values().getFirst().type())
                .isEqualTo(new Type.RecordType("N"));
        }

        @Test
        void wrongTypeOnFieldAssignmentRejected() {
            assertThatThrownBy(() -> check("""
                record P { x: int }
                bad(p: P) { p.x = true }
                main(args: int[][]) { }
                """))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("Type mismatch");
        }

        @Test
        void chainedFieldAssignment() throws Exception {
            TypedProgram tp = check("""
                record Inner { v: int }
                record Outer { i: Inner }
                setDeep(o: Outer, x: int) {
                    o.i.v = x
                }
                main(args: int[][]) { }
                """);
            var setDeep = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "setDeep");
            TypedAssignment ta = (TypedAssignment) setDeep.body().statements().getFirst();
            TypedFieldAccessTarget tgt = (TypedFieldAccessTarget) ta.targets().getFirst();
            assertThat(tgt.field()).isEqualTo("v");
            assertThat(tgt.type()).isEqualTo(Type.IntegerType);
            assertThat(tgt.object()).isInstanceOf(TypedFieldAccess.class);
        }
    }

    @Nested
    class NullLiteralTests {

        @Test
        void nullAsRecordInit() throws Exception {
            TypedProgram tp = check("""
                record P { x: int }
                main(args: int[][]) {
                    p: P = null
                }
                """);
            var main = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "main");
            TypedAssignment init = (TypedAssignment) main.body().statements().getFirst();
            TypedNullLiteral nl = (TypedNullLiteral) init.values().getFirst();
            assertThat(nl.type()).isEqualTo(new Type.RecordType("P"));
        }

        @Test
        void nullAsArrayInit() throws Exception {
            TypedProgram tp = check("""
                main(args: int[][]) {
                    a: int[] = null
                }
                """);
            var main = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "main");
            TypedAssignment init = (TypedAssignment) main.body().statements().getFirst();
            TypedNullLiteral nl = (TypedNullLiteral) init.values().getFirst();
            assertThat(nl.type()).isInstanceOf(Type.ArrayType.class);
            assertThat(((Type.ArrayType) nl.type()).baseType()).isEqualTo(Type.IntegerType);
        }

        @Test
        void nullAsMultiDimArrayInit() throws Exception {
            TypedProgram tp = check("""
                main(args: int[][]) {
                    a: int[][] = null
                }
                """);
            var main = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "main");
            TypedAssignment init = (TypedAssignment) main.body().statements().getFirst();
            TypedNullLiteral nl = (TypedNullLiteral) init.values().getFirst();
            Type.ArrayType outer = (Type.ArrayType) nl.type();
            assertThat(outer.baseType()).isInstanceOf(Type.ArrayType.class);
        }

        @Test
        void nullEqualityOnRecordType() throws Exception {
            TypedProgram tp = check("""
                record P { v: int }
                isNull(p: P): bool { return p == null }
                main(args: int[][]) { }
                """);
            var isNull = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "isNull");
            TypedReturnStatement ret = (TypedReturnStatement) isNull.body().statements().getFirst();
            TypedComparisonOperation cmp = (TypedComparisonOperation) ret.values().getFirst();
            assertThat(cmp.right()).isInstanceOf(TypedNullLiteral.class);
            assertThat(cmp.right().type()).isEqualTo(new Type.RecordType("P"));
        }

        @Test
        void nullInequalityOnArray() throws Exception {
            TypedProgram tp = check("""
                hasContent(a: int[]): bool { return a != null }
                main(args: int[][]) { }
                """);
            var has = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "hasContent");
            TypedReturnStatement ret = (TypedReturnStatement) has.body().statements().getFirst();
            TypedComparisonOperation cmp = (TypedComparisonOperation) ret.values().getFirst();
            assertThat(cmp.right()).isInstanceOf(TypedNullLiteral.class);
            assertThat(cmp.right().type()).isInstanceOf(Type.ArrayType.class);
        }

        @Test
        void nullIntoIntRejected() {
            assertThatThrownBy(() -> check("""
                main(args: int[][]) { x: int = null }
                """))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("null cannot have non-reference type");
        }

        @Test
        void nullIntoBoolRejected() {
            assertThatThrownBy(() -> check("""
                main(args: int[][]) { x: bool = null }
                """))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("null cannot have non-reference type");
        }

        @Test
        void bareNullInferenceRejected() {
            assertThatThrownBy(() -> check("""
                main(args: int[][]) { x = null }
                """))
                .isInstanceOf(SemanticException.class);
        }

        @Test
        void fieldAccessOnNullRejected() {
            assertThatThrownBy(() -> check("""
                main(args: int[][]) { x: int = null.foo }
                """))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("Cannot infer type for null");
        }

        @Test
        void nullEqIntRejected() {
            assertThatThrownBy(() -> check("""
                main(args: int[][]) { if (null == 5) { } }
                """))
                .isInstanceOf(SemanticException.class);
        }
    }

    @Nested
    class CrossRecordCompatibilityTests {

        @Test
        void recordParamMismatchRejected() {
            assertThatThrownBy(() -> check("""
                record A { x: int }
                record B { y: int }
                takesA(a: A): int { return a.x }
                bad(b: B): int { return takesA(b) }
                main(args: int[][]) { }
                """))
                .isInstanceOf(SemanticException.class);
        }

        @Test
        void recordAssignBetweenTypesRejected() {
            assertThatThrownBy(() -> check("""
                record A { x: int }
                record B { y: int }
                bad(a: A) { b: B = a }
                main(args: int[][]) { }
                """))
                .isInstanceOf(SemanticException.class);
        }

        @Test
        void sameTypeRecordPasses() throws Exception {
            TypedProgram tp = check("""
                record A { x: int }
                copy(a: A): A { return a }
                main(args: int[][]) { }
                """);
            var copy = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "copy");
            assertThat(copy.returnTypes()).containsExactly(new Type.RecordType("A"));
        }
    }

    @Nested
    class RecordAndArrayInteractionTests {

        @Test
        void arrayOfRecords() throws Exception {
            TypedProgram tp = check("""
                record Item { v: int }
                first(items: Item[]): int { return items[0].v }
                main(args: int[][]) { }
                """);
            var first = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "first");
            assertThat(first.parameters().getFirst().type())
                .isEqualTo(new Type.ArrayType(new Type.RecordType("Item")));
        }

        @Test
        void fieldOfRecordContainingArray() throws Exception {
            TypedProgram tp = check("""
                record Bag { items: int[] }
                size(b: Bag): int { return length(b.items) }
                main(args: int[][]) { }
                """);
            var size = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "size");
            assertThat(size.returnTypes()).containsExactly(Type.IntegerType);
        }

        @Test
        void recordContainingRecursiveArray() throws Exception {
            TypedProgram tp = check("""
                record Cell { weight: int }
                pick(grid: Cell[][], i: int, j: int): int {
                    return grid[i][j].weight
                }
                main(args: int[][]) { }
                """);
            var pick = findDef(tp, TypedASTNode.TypedFunctionDefinition.class, "pick");
            assertThat(pick.returnTypes()).containsExactly(Type.IntegerType);
        }
    }

    @Nested
    class TypedASTNodeContractTests {

        @Test
        void typedNullLiteralRecordsType() {
            TypedNullLiteral n = new TypedNullLiteral(new Type.RecordType("X"), 0, 0);
            assertThat(n.type()).isEqualTo(new Type.RecordType("X"));
            assertThat(n.line()).isZero();
            assertThat(n.column()).isZero();
        }

        @Test
        void typedFieldAccessCarriesObjectAndType() {
            var obj = new TypedASTNode.TypedVariableIdentifier("p", new Type.RecordType("P"), 0, 0);
            TypedFieldAccess fa = new TypedFieldAccess(obj, "x", Type.IntegerType, 0, 0);
            assertThat(fa.field()).isEqualTo("x");
            assertThat(fa.type()).isEqualTo(Type.IntegerType);
            assertThat(fa.object()).isSameAs(obj);
        }

        @Test
        void typedFieldAccessTargetCarriesObjectAndType() {
            var obj = new TypedASTNode.TypedVariableIdentifier("p", new Type.RecordType("P"), 0, 0);
            TypedFieldAccessTarget tgt = new TypedFieldAccessTarget(obj, "v", Type.BooleanType, 0, 0);
            assertThat(tgt.field()).isEqualTo("v");
            assertThat(tgt.type()).isEqualTo(Type.BooleanType);
        }

        @Test
        void recordTypeNominalEquality() {
            assertThat(new Type.RecordType("X")).isEqualTo(new Type.RecordType("X"));
            assertThat(new Type.RecordType("X")).isNotEqualTo(new Type.RecordType("Y"));
        }

        @Test
        void recordTypeHashCodeStable() {
            assertThat(new Type.RecordType("X").hashCode())
                .isEqualTo(new Type.RecordType("X").hashCode());
        }
    }

    @Nested
    class ResolveTypeTests {

        @Test
        void resolveRecordTypeAfterDefinition() throws Exception {
            TypedProgram tp = check("""
                record Foo { x: int }
                main(args: int[][]) { }
                """);
            assertThat(findDef(tp, TypedRecordDefinition.class, "Foo")).isNotNull();
        }

        @Test
        void resolveTypeUnknownRecordThrows() {
            TypeChecker tc = new TypeChecker();
            assertThatThrownBy(() -> tc.resolveType(new ASTNode.RecordType("Missing")))
                .isInstanceOf(SemanticException.class)
                .hasMessageContaining("Unknown record type");
        }
    }
}
