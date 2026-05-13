package ag2583.sz684.clm357.amh445.bonix.ast;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ComparisonOperationType;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.List;
import org.graalvm.collections.Pair;

public sealed interface TypedASTNode {

    int line();

    int column();

    sealed interface TypedDefinition extends TypedASTNode permits
        TypedFunctionDefinition,
        TypedGlobalVariableDeclaration,
        TypedRecordDefinition {

    }

    sealed interface TypedStatement extends TypedASTNode permits TypedBlock,
        TypedVariableDeclaration, TypedAssignment, TypedIfStatement,
        TypedIfElseStatement,
        TypedWhileStatement, TypedReturnStatement, TypedBreakStatement,
        TypedProcedureCall {

        Type resultType();
    }

    sealed interface TypedExpression extends TypedASTNode permits
        TypedIntLiteral, TypedBoolLiteral,
        TypedCharLiteral, TypedStringLiteral, TypedArrayLiteral,
        TypedArithmeticBinaryOperation,
        TypedBooleanBinaryOperation, TypedComparisonOperation,
        TypedArithmeticUnaryOperation,
        TypedBooleanUnaryOperation, TypedFunctionCall, TypedLengthExpression,
        TypedVariableIdentifier, TypedArrayAccess,
        TypedNullLiteral, TypedFieldAccess {

        Type type();
    }

    sealed interface TypedAssignmentTarget extends TypedASTNode permits
        TypedIdentifierTarget,
        TypedArrayAccessTarget, TypedUnderscoreTarget, TypedDeclarationTarget,
        TypedFieldAccessTarget {

        Type type();
    }

    record TypedProgram(List<TypedASTNode> defsAndStmts,
                        LiteralRegistry literals,
                        List<String> importedModules,
                        int line, int column) implements
        TypedASTNode {

        public TypedProgram(List<TypedDefinition> definitions) {
            this(definitions.stream().map(d -> (TypedASTNode) d).toList(),
                new LiteralRegistry(), List.of(), 0, 0);
        }

        /** Convenience constructor for passes that preserve imports unchanged. */
        public TypedProgram(List<TypedASTNode> defsAndStmts, LiteralRegistry literals,
                            int line, int column) {
            this(defsAndStmts, literals, List.of(), line, column);
        }

        public List<TypedDefinition> definitions() {
            return defsAndStmts.stream()
                .filter(n -> n instanceof TypedDefinition)
                .map(n -> (TypedDefinition) n)
                .toList();
        }

        public List<TypedStatement> statements() {
            return defsAndStmts.stream()
                .filter(n -> n instanceof TypedStatement)
                .map(n -> (TypedStatement) n)
                .toList();
        }
    }

    record TypedFunctionDefinition(String name, List<TypedParameter> parameters,
                                   List<Type> returnTypes, TypedBlock body,
                                   boolean isProcedure,
                                   int line, int column) implements
        TypedDefinition {

        TypedFunctionDefinition(String name, List<TypedParameter> parameters,
            List<Type> returnTypes, TypedBlock body, boolean isProcedure) {
            this(name, parameters, returnTypes, body, isProcedure, 0, 0);
        }
    }

    record TypedGlobalVariableDeclaration(String name, Type type,
                                          Maybe<TypedExpression> initializer,
                                          int line,
                                          int column) implements
        TypedDefinition {

        TypedGlobalVariableDeclaration(String name, Type type,
            Maybe<TypedExpression> initializer) {
            this(name, type, initializer, 0, 0);
        }
    }

    record TypedBlock(List<TypedStatement> statements, Type resultType,
                      int line,
                      int column) implements TypedStatement {

        TypedBlock(List<TypedStatement> statements, Type resultType) {
            this(statements, resultType, 0, 0);
        }
    }

    record TypedVariableDeclaration(List<TypedVariableDeclarator> declarators,
                                    Maybe<TypedExpression> initializer,
                                    Type resultType, int line,
                                    int column) implements TypedStatement {

        TypedVariableDeclaration(List<TypedVariableDeclarator> declarators,
            Maybe<TypedExpression> initializer, Type resultType) {
            this(declarators, initializer, resultType, 0, 0);
        }
    }

    record TypedAssignment(List<TypedAssignmentTarget> targets,
                           List<TypedExpression> values,
                           Type resultType, int line, int column) implements
        TypedStatement {

        TypedAssignment(List<TypedAssignmentTarget> targets,
            List<TypedExpression> values,
            Type resultType) {
            this(targets, values, resultType, 0, 0);
        }
    }

    record TypedIfStatement(TypedExpression condition, TypedStatement body,
                            Type resultType,
                            int line, int column) implements TypedStatement {

        TypedIfStatement(TypedExpression condition, TypedStatement body,
            Type resultType) {
            this(condition, body, resultType, 0, 0);
        }
    }

    record TypedIfElseStatement(TypedExpression condition,
                                TypedStatement ifBody,
                                TypedStatement elseBody, Type resultType,
                                int line,
                                int column) implements TypedStatement {

        TypedIfElseStatement(TypedExpression condition, TypedStatement ifBody,
            TypedStatement elseBody, Type resultType) {
            this(condition, ifBody, elseBody, resultType, 0, 0);
        }
    }

    record TypedWhileStatement(TypedExpression condition, TypedStatement body,
                               Type resultType,
                               int line, int column) implements TypedStatement {

        TypedWhileStatement(TypedExpression condition, TypedStatement body,
            Type resultType) {
            this(condition, body, resultType, 0, 0);
        }
    }

    record TypedReturnStatement(List<TypedExpression> values, Type resultType,
                                int line,
                                int column) implements TypedStatement {

        TypedReturnStatement(List<TypedExpression> values, Type resultType) {
            this(values, resultType, 0, 0);
        }
    }

    record TypedBreakStatement(Type resultType, int line, int column) implements
        TypedStatement {

        TypedBreakStatement(Type resultType) {
            this(resultType, 0, 0);
        }
    }

    record TypedProcedureCall(String name, List<TypedExpression> arguments,
                              Type resultType,
                              int line, int column) implements TypedStatement {

        TypedProcedureCall(String name, List<TypedExpression> arguments,
            Type resultType) {
            this(name, arguments, resultType, 0, 0);
        }
    }

    record TypedIntLiteral(long value, Type type, int line,
                           int column) implements TypedExpression {

        TypedIntLiteral(long value, Type type) {
            this(value, type, 0, 0);
        }
    }

    record TypedBoolLiteral(boolean value, Type type, int line,
                            int column) implements
        TypedExpression {

        TypedBoolLiteral(boolean value, Type type) {
            this(value, type, 0, 0);
        }
    }

    record TypedCharLiteral(int value, Type type, int line,
                            int column) implements TypedExpression {

        TypedCharLiteral(int value, Type type) {
            this(value, type, 0, 0);
        }
    }

    record TypedStringLiteral(String value, Type type, String id, int line,
                              int column) implements
        TypedExpression {

        public TypedStringLiteral(String value, Type type, int line, int column,
            TypedProgram program) {
            this(value, type, program.literals().registerString(value), line,
                column);
            program.literals().updateExpression(id(), this);
        }
    }

    record TypedArrayLiteral(List<TypedExpression> elements, Type type,
                             String id, int line,
                             int column) implements TypedExpression {

        public TypedArrayLiteral(List<TypedExpression> elements, Type type,
            int line,
            int column, TypedProgram program) {
            this(elements, type, program.literals().registerArray(elements),
                line, column);
            if (TypedASTOptimizer.isStaticData(this)) {
                program.literals().updateExpression(id(), this);
            }
        }
    }

    record TypedArithmeticBinaryOperation(TypedExpression left,
                                          ArithmeticBinaryOperationType op,
                                          TypedExpression right, Type type,
                                          int line,
                                          int column) implements
        TypedExpression {

        TypedArithmeticBinaryOperation(TypedExpression left,
            ArithmeticBinaryOperationType op,
            TypedExpression right, Type type) {
            this(left, op, right, type, 0, 0);
        }
    }

    record TypedBooleanBinaryOperation(TypedExpression left,
                                       BooleanBinaryOperationType op,
                                       TypedExpression right, Type type,
                                       int line,
                                       int column) implements TypedExpression {

        TypedBooleanBinaryOperation(TypedExpression left,
            BooleanBinaryOperationType op,
            TypedExpression right, Type type) {
            this(left, op, right, type, 0, 0);
        }
    }

    record TypedComparisonOperation(TypedExpression left,
                                    ComparisonOperationType op,
                                    TypedExpression right, Type type, int line,
                                    int column) implements TypedExpression {

        TypedComparisonOperation(TypedExpression left,
            ComparisonOperationType op,
            TypedExpression right, Type type) {
            this(left, op, right, type, 0, 0);
        }
    }

    record TypedArithmeticUnaryOperation(ArithmeticUnaryOperationType op,
                                         TypedExpression operand,
                                         Type type, int line,
                                         int column) implements
        TypedExpression {

        TypedArithmeticUnaryOperation(ArithmeticUnaryOperationType op,
            TypedExpression operand,
            Type type) {
            this(op, operand, type, 0, 0);
        }
    }

    record TypedBooleanUnaryOperation(BooleanUnaryOperationType op,
                                      TypedExpression operand,
                                      Type type, int line,
                                      int column) implements TypedExpression {

        TypedBooleanUnaryOperation(BooleanUnaryOperationType op,
            TypedExpression operand,
            Type type) {
            this(op, operand, type, 0, 0);
        }
    }

    record TypedFunctionCall(String name, List<TypedExpression> arguments,
                             Type type, int line,
                             int column) implements TypedExpression {

        TypedFunctionCall(String name, List<TypedExpression> arguments,
            Type type) {
            this(name, arguments, type, 0, 0);
        }
    }

    record TypedLengthExpression(TypedExpression array, Type type, int line,
                                 int column) implements
        TypedExpression {

        TypedLengthExpression(TypedExpression array, Type type) {
            this(array, type, 0, 0);
        }
    }

    record TypedVariableIdentifier(String name, Type type, int line,
                                   int column) implements
        TypedExpression {

        TypedVariableIdentifier(String name, Type type) {
            this(name, type, 0, 0);
        }
    }

    record TypedArrayAccess(TypedExpression array, TypedExpression index,
                            Type type, int line,
                            int column) implements TypedExpression {

        TypedArrayAccess(TypedExpression array, TypedExpression index,
            Type type) {
            this(array, index, type, 0, 0);
        }
    }

    record TypedIdentifierTarget(String name, Type type, int line,
                                 int column) implements
        TypedAssignmentTarget {

        TypedIdentifierTarget(String name, Type type) {
            this(name, type, 0, 0);
        }
    }

    record TypedArrayAccessTarget(TypedExpression array, TypedExpression index,
                                  Type type, int line,
                                  int column) implements TypedAssignmentTarget {

    }

    record TypedUnderscoreTarget(Type type, int line, int column) implements
        TypedAssignmentTarget {

    }

    record TypedDeclarationTarget(String name, Type type, int line,
                                  int column) implements
        TypedAssignmentTarget {

    }

    record TypedParameter(String name, Type type, int line,
                          int column) implements TypedASTNode {

    }

    record TypedVariableDeclarator(String name, Type type, int line,
                                   int column) implements
        TypedASTNode {

    }

    /// Rho: typed `null`. Type is supplied by checking-mode context.
    record TypedNullLiteral(Type type, int line, int column) implements
        TypedExpression {

        TypedNullLiteral(Type type) {
            this(type, 0, 0);
        }
    }

    /// Rho: typed field access `e.f`.
    record TypedFieldAccess(TypedExpression object, String field, Type type,
                            int line, int column) implements TypedExpression {

        TypedFieldAccess(TypedExpression object, String field, Type type) {
            this(object, field, type, 0, 0);
        }
    }

    /// Rho: typed field access lvalue.
    record TypedFieldAccessTarget(TypedExpression object, String field,
                                  Type type, int line,
                                  int column) implements TypedAssignmentTarget {

        TypedFieldAccessTarget(TypedExpression object, String field, Type type) {
            this(object, field, type, 0, 0);
        }
    }

    record TypedFieldDeclaration(String name, Type type, int line,
                                 int column) implements TypedASTNode {

        TypedFieldDeclaration(String name, Type type) {
            this(name, type, 0, 0);
        }
    }

    /// Rho: schema declaration `record C { f1: τ1, ..., fn: τn }`.
    record TypedRecordDefinition(String name, List<TypedFieldDeclaration> fields,
                                 int line, int column) implements
        TypedDefinition {

        TypedRecordDefinition(String name, List<TypedFieldDeclaration> fields) {
            this(name, fields, 0, 0);
        }

        public List<Pair<String, Type>> schema() {
            return fields.stream()
                .map(fd -> Pair.create(fd.name(), fd.type()))
                .toList();
        }
    }
}
