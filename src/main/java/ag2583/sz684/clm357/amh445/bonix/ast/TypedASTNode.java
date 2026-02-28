package ag2583.sz684.clm357.amh445.bonix.ast;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ComparisonOperationType;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.util.List;
import java.util.stream.Stream;

public sealed interface TypedASTNode {

    static TypedProgram runAllOptimizationPasses(TypedProgram node) {
        return eliminateUnreachableCode(simplifyControlFlow(foldConstants(node)));
    }

    static boolean isConstant(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _, TypedStringLiteral _ ->
                true;
            case TypedArithmeticBinaryOperation(
                TypedExpression left, ArithmeticBinaryOperationType _, TypedExpression right,
                Type _, int _, int _
            ) -> isConstant(left) && isConstant(right);
            case TypedBooleanBinaryOperation(
                TypedExpression left, BooleanBinaryOperationType _, TypedExpression right, Type _,
                int _, int _
            ) -> isConstant(left) && isConstant(right);
            case TypedComparisonOperation(
                TypedExpression left, ComparisonOperationType _, TypedExpression right, Type _,
                int _, int _
            ) -> isConstant(left) && isConstant(right);
            case TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType _, TypedExpression operand, Type _, int _, int _
            ) -> isConstant(operand);
            case TypedBooleanUnaryOperation(
                BooleanUnaryOperationType _, TypedExpression operand, Type _, int _, int _
            ) -> isConstant(operand);
            case TypedArrayLiteral(List<TypedExpression> elements, Type _, int _, int _) ->
                elements.stream().allMatch(TypedASTNode::isConstant);
            case TypedFunctionCall _, TypedLengthExpression _, TypedVariableIdentifier _,
                 TypedArrayAccess _ -> false;
        };
    }

    static TypedProgram foldConstants(TypedProgram program) {
        List<TypedDefinition> folded = program.definitions().stream()
            .map(TypedASTNode::foldDefinition).toList();
        return new TypedProgram(folded, program.line(), program.column());
    }

    private static TypedDefinition foldDefinition(TypedDefinition def) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes, TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> new TypedFunctionDefinition(name, params, retTypes,
                (TypedBlock) foldStatement(body), isProcedure, line, column);
            case TypedGlobalVariableDeclaration(
                String name, Type type, var init, int line, int column
            ) -> new TypedGlobalVariableDeclaration(name, type,
                init.then(TypedASTNode::foldExpression), line, column);
        };
    }

    static TypedStatement foldStatement(TypedStatement stmt) {
        return switch (stmt) {
            case TypedBlock(List<TypedStatement> stmts, Type resultType, int line, int column) ->
                new TypedBlock(stmts.stream().map(TypedASTNode::foldStatement).toList(), resultType,
                    line, column);
            case TypedVariableDeclaration(
                List<TypedVariableDeclarator> decls, var init, Type resultType, int line, int column
            ) -> new TypedVariableDeclaration(decls, init.then(TypedASTNode::foldExpression),
                resultType, line, column);
            case TypedAssignment(
                List<TypedAssignmentTarget> targets, List<TypedExpression> values, Type resultType,
                int line, int column
            ) -> new TypedAssignment(targets.stream().map(TypedASTNode::foldTarget).toList(),
                values.stream().map(TypedASTNode::foldExpression).toList(), resultType, line,
                column);
            case TypedIfStatement(
                TypedExpression cond, TypedStatement body, Type resultType, int line, int column
            ) -> new TypedIfStatement(foldExpression(cond), foldStatement(body), resultType, line,
                column);
            case TypedIfElseStatement(
                TypedExpression cond, TypedStatement ifBody, TypedStatement elseBody,
                Type resultType, int line, int column
            ) -> new TypedIfElseStatement(foldExpression(cond), foldStatement(ifBody),
                foldStatement(elseBody), resultType, line, column);
            case TypedWhileStatement(
                TypedExpression cond, TypedStatement body, Type resultType, int line, int column
            ) ->
                new TypedWhileStatement(foldExpression(cond), foldStatement(body), resultType, line,
                    column);
            case TypedReturnStatement(
                List<TypedExpression> values, Type resultType, int line, int column
            ) ->
                new TypedReturnStatement(values.stream().map(TypedASTNode::foldExpression).toList(),
                    resultType, line, column);
            case TypedProcedureCall(
                String name, List<TypedExpression> args, Type resultType, int line, int column
            ) -> new TypedProcedureCall(name,
                args.stream().map(TypedASTNode::foldExpression).toList(), resultType, line, column);
            case TypedBreakStatement _ -> stmt;
        };
    }

    private static TypedAssignmentTarget foldTarget(TypedAssignmentTarget target) {
        return switch (target) {
            case TypedArrayAccessTarget(
                TypedExpression array, TypedExpression index, Type type, int line, int column
            ) ->
                new TypedArrayAccessTarget(foldExpression(array), foldExpression(index), type, line,
                    column);
            case TypedIdentifierTarget _, TypedUnderscoreTarget _, TypedDeclarationTarget _ ->
                target;
        };
    }

    static TypedExpression foldExpression(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _, TypedStringLiteral _ ->
                expr;

            case TypedArithmeticBinaryOperation(
                TypedExpression left, ArithmeticBinaryOperationType op, TypedExpression right,
                Type type, int line, int column
            ) -> {
                TypedExpression fl = foldExpression(left);
                TypedExpression fr = foldExpression(right);

                if (fl instanceof TypedArrayLiteral(
                    List<TypedExpression> leftExprs, Type prime, int _, int _
                ) && fr instanceof TypedArrayLiteral(
                    List<TypedExpression> rightExprs, Type _, int _, int _
                )) {
                    yield new TypedArrayLiteral(
                        Stream.concat(leftExprs.stream(), rightExprs.stream()).toList(), prime,
                        line, column);
                }

                long lv = asLong(fl);
                long rv = asLong(fr);
                // Full constant fold
                if (lv != Long.MIN_VALUE || isIntLike(fl)) {
                    if (rv != Long.MIN_VALUE || isIntLike(fr)) {
                        yield foldArithmetic(fl, op, fr, lv, rv, type, line, column);
                    }
                }
                // Algebraic identities
                yield simplifyArithmetic(fl, op, fr, lv, rv, type, line, column);
            }
            case TypedBooleanBinaryOperation(
                TypedExpression left, BooleanBinaryOperationType op, TypedExpression right,
                Type type, int line, int column
            ) -> {
                TypedExpression fl = foldExpression(left);
                TypedExpression fr = foldExpression(right);
                // Full constant fold
                if (fl instanceof TypedBoolLiteral(boolean lv, Type _, int _, int _)
                    && fr instanceof TypedBoolLiteral(boolean rv, Type _, int _, int _)) {
                    boolean result = switch (op) {
                        case AND -> lv && rv;
                        case OR -> lv || rv;
                    };
                    yield new TypedBoolLiteral(result, type, line, column);
                }
                // Short-circuit identities (left literal)
                if (fl instanceof TypedBoolLiteral(boolean lv, Type _, int _, int _)) {
                    yield switch (op) {
                        case AND -> lv ? fr : new TypedBoolLiteral(false, type, line, column);
                        case OR -> lv ? new TypedBoolLiteral(true, type, line, column) : fr;
                    };
                }
                // Right-side identities (only when left is side-effect-free)
                if (fr instanceof TypedBoolLiteral(boolean rv, Type _, int _, int _)
                    && isSideEffectFree(fl)) {
                    switch (op) {
                        case AND -> {
                            if (rv) {
                                yield fl;
                            }
                        }
                        case OR -> {
                            if (!rv) {
                                yield fl;
                            }
                        }
                    }
                }
                yield new TypedBooleanBinaryOperation(fl, op, fr, type, line, column);
            }

            case TypedComparisonOperation(
                TypedExpression left, ComparisonOperationType op, TypedExpression right, Type type,
                int line, int column
            ) -> {
                TypedExpression fl = foldExpression(left);
                TypedExpression fr = foldExpression(right);
                if (fl instanceof TypedBoolLiteral(boolean lv, Type _, int _, int _)
                    && fr instanceof TypedBoolLiteral(boolean rv, Type _, int _, int _)) {
                    if (op == ComparisonOperationType.EQUAL) {
                        yield new TypedBoolLiteral(lv == rv, type, line, column);
                    }
                    if (op == ComparisonOperationType.NOT_EQUAL) {
                        yield new TypedBoolLiteral(lv != rv, type, line, column);
                    }
                }
                long lv = asLong(fl);
                long rv = asLong(fr);
                if ((lv != Long.MIN_VALUE || isIntLike(fl)) && (rv != Long.MIN_VALUE || isIntLike(
                    fr))) {
                    boolean result = switch (op) {
                        case LESS_THAN -> lv < rv;
                        case LESS_THAN_OR_EQUAL -> lv <= rv;
                        case GREATER_THAN -> lv > rv;
                        case GREATER_THAN_OR_EQUAL -> lv >= rv;
                        case EQUAL -> lv == rv;
                        case NOT_EQUAL -> lv != rv;
                    };
                    yield new TypedBoolLiteral(result, type, line, column);
                }
                yield new TypedComparisonOperation(fl, op, fr, type, line, column);
            }

            case TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType op, TypedExpression operand, Type type, int line,
                int column
            ) -> {
                TypedExpression fo = foldExpression(operand);
                // Constant fold
                if (fo instanceof TypedIntLiteral(long v, Type _, int _, int _)) {
                    yield switch (op) {
                        case MINUS -> new TypedIntLiteral(-v, type, line, column);
                    };
                }
                if (fo instanceof TypedCharLiteral(int v, Type _, int _, int _)) {
                    yield switch (op) {
                        case MINUS -> new TypedIntLiteral(-(long) v, type, line, column);
                    };
                }
                // Double negation: -(-x) → x
                if (op == ArithmeticUnaryOperationType.MINUS
                    && fo instanceof TypedArithmeticUnaryOperation(
                    ArithmeticUnaryOperationType innerOp, TypedExpression inner, Type _, int _,
                    int _
                ) && innerOp == ArithmeticUnaryOperationType.MINUS) {
                    yield inner;
                }
                yield new TypedArithmeticUnaryOperation(op, fo, type, line, column);
            }

            case TypedBooleanUnaryOperation(
                BooleanUnaryOperationType op, TypedExpression operand, Type type, int line,
                int column
            ) -> {
                TypedExpression fo = foldExpression(operand);
                // Constant fold: !true → false, !false → true
                if (fo instanceof TypedBoolLiteral(boolean v, Type _, int _, int _)) {
                    yield switch (op) {
                        case NOT -> new TypedBoolLiteral(!v, type, line, column);
                    };
                }
                // Double negation: !!x → x
                if (op == BooleanUnaryOperationType.NOT && fo instanceof TypedBooleanUnaryOperation(
                    BooleanUnaryOperationType innerOp, TypedExpression inner, Type _, int _, int _
                ) && innerOp == BooleanUnaryOperationType.NOT) {
                    yield inner;
                }
                // Negation of comparison: !(a < b) → a >= b
                if (op == BooleanUnaryOperationType.NOT && fo instanceof TypedComparisonOperation(
                    TypedExpression cl, ComparisonOperationType cOp, TypedExpression cr, Type cType,
                    int _, int _
                )) {
                    yield new TypedComparisonOperation(cl, negateComparison(cOp), cr, cType, line,
                        column);
                }
                yield new TypedBooleanUnaryOperation(op, fo, type, line, column);
            }

            case TypedArrayLiteral(
                List<TypedExpression> elements, Type type, int line, int column
            ) -> new TypedArrayLiteral(elements.stream().map(TypedASTNode::foldExpression).toList(),
                type, line, column);

            case TypedFunctionCall(
                String name, List<TypedExpression> args, Type type, int line, int column
            ) -> new TypedFunctionCall(name,
                args.stream().map(TypedASTNode::foldExpression).toList(), type, line, column);

            case TypedLengthExpression(TypedExpression array, Type type, int line, int column) ->
                new TypedLengthExpression(foldExpression(array), type, line, column);

            case TypedVariableIdentifier _ -> expr;

            case TypedArrayAccess(
                TypedExpression array, TypedExpression index, Type type, int line, int column
            ) -> new TypedArrayAccess(foldExpression(array), foldExpression(index), type, line,
                column);
        };
    }

    private static TypedExpression foldArithmetic(TypedExpression fl,
        ArithmeticBinaryOperationType op, TypedExpression fr, long lv, long rv, Type type, int line,
        int column) {
        return switch (op) {
            case PLUS -> new TypedIntLiteral(lv + rv, type, line, column);
            case MINUS -> new TypedIntLiteral(lv - rv, type, line, column);
            case TIMES -> new TypedIntLiteral(lv * rv, type, line, column);
            case DIVIDE -> {
                if (rv == 0) {
                    yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line, column);
                }
                yield new TypedIntLiteral(lv / rv, type, line, column);
            }
            case MODULO -> {
                if (rv == 0) {
                    yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line, column);
                }
                yield new TypedIntLiteral(lv % rv, type, line, column);
            }
            case HIGH_MULT -> new TypedIntLiteral(Math.multiplyHigh(lv, rv), type, line, column);
        };
    }

    private static TypedExpression simplifyArithmetic(TypedExpression fl,
        ArithmeticBinaryOperationType op, TypedExpression fr, long lv, long rv, Type type, int line,
        int column) {
        boolean leftIsInt = isIntLike(fl);
        boolean rightIsInt = isIntLike(fr);
        return switch (op) {
            case PLUS -> {
                // x + 0 -> x
                if (rightIsInt && rv == 0) {
                    yield fl;
                }
                // 0 + x -> x
                if (leftIsInt && lv == 0) {
                    yield fr;
                }
                yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line, column);
            }
            case MINUS -> {
                // x - 0 → x
                if (rightIsInt && rv == 0) {
                    yield fl;
                }
                yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line, column);
            }
            case TIMES -> {
                // x * 1 → x
                if (rightIsInt && rv == 1) {
                    yield fl;
                }
                // 1 * x → x
                if (leftIsInt && lv == 1) {
                    yield fr;
                }
                // x * 0 → 0 (only if x is side-effect-free)
                if (rightIsInt && rv == 0 && isSideEffectFree(fl)) {
                    yield new TypedIntLiteral(0, type, line, column);
                }
                // 0 * x → 0 (only if x is side-effect-free)
                if (leftIsInt && lv == 0 && isSideEffectFree(fr)) {
                    yield new TypedIntLiteral(0, type, line, column);
                }
                // x * 2 → x + x (x86: add is 1 cycle vs imul 3 cycles)
                if (rightIsInt && rv == 2) {
                    yield new TypedArithmeticBinaryOperation(fl, ArithmeticBinaryOperationType.PLUS,
                        fl, type, line, column);
                }
                // 2 * x → x + x
                if (leftIsInt && lv == 2) {
                    yield new TypedArithmeticBinaryOperation(fr, ArithmeticBinaryOperationType.PLUS,
                        fr, type, line, column);
                }
                yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line, column);
            }
            case DIVIDE -> {
                // x / 1 → x
                if (rightIsInt && rv == 1) {
                    yield fl;
                }
                yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line, column);
            }
            case MODULO, HIGH_MULT ->
                new TypedArithmeticBinaryOperation(fl, op, fr, type, line, column);
        };
    }

    private static boolean isIntLike(TypedExpression expr) {
        return expr instanceof TypedIntLiteral || expr instanceof TypedCharLiteral;
    }

    private static long asLong(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral(long v, Type _, int _, int _) -> v;
            case TypedCharLiteral(int v, Type _, int _, int _) -> (long) v;
            default -> Long.MIN_VALUE;
        };
    }

    static boolean isSideEffectFree(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _, TypedStringLiteral _,
                 TypedVariableIdentifier _ -> true;
            case TypedArithmeticBinaryOperation(
                TypedExpression left, ArithmeticBinaryOperationType _, TypedExpression right,
                Type _, int _, int _
            ) -> isSideEffectFree(left) && isSideEffectFree(right);
            case TypedBooleanBinaryOperation(
                TypedExpression left, BooleanBinaryOperationType _, TypedExpression right, Type _,
                int _, int _
            ) -> isSideEffectFree(left) && isSideEffectFree(right);
            case TypedComparisonOperation(
                TypedExpression left, ComparisonOperationType _, TypedExpression right, Type _,
                int _, int _
            ) -> isSideEffectFree(left) && isSideEffectFree(right);
            case TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType _, TypedExpression operand, Type _, int _, int _
            ) -> isSideEffectFree(operand);
            case TypedBooleanUnaryOperation(
                BooleanUnaryOperationType _, TypedExpression operand, Type _, int _, int _
            ) -> isSideEffectFree(operand);
            case TypedArrayLiteral(List<TypedExpression> elements, Type _, int _, int _) ->
                elements.stream().allMatch(TypedASTNode::isSideEffectFree);
            case TypedLengthExpression(TypedExpression array, Type _, int _, int _) ->
                isSideEffectFree(array);
            case TypedFunctionCall _, TypedArrayAccess _ -> false;
        };
    }

    private static ComparisonOperationType negateComparison(ComparisonOperationType op) {
        return switch (op) {
            case LESS_THAN -> ComparisonOperationType.GREATER_THAN_OR_EQUAL;
            case LESS_THAN_OR_EQUAL -> ComparisonOperationType.GREATER_THAN;
            case GREATER_THAN -> ComparisonOperationType.LESS_THAN_OR_EQUAL;
            case GREATER_THAN_OR_EQUAL -> ComparisonOperationType.LESS_THAN;
            case EQUAL -> ComparisonOperationType.NOT_EQUAL;
            case NOT_EQUAL -> ComparisonOperationType.EQUAL;
        };
    }

    static TypedProgram eliminateUnreachableCode(TypedProgram program) {
        List<TypedDefinition> defs = program.definitions().stream()
            .map(TypedASTNode::eliminateUnreachableDef).toList();
        return new TypedProgram(defs, program.line(), program.column());
    }

    private static TypedDefinition eliminateUnreachableDef(TypedDefinition def) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes, TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> new TypedFunctionDefinition(name, params, retTypes,
                (TypedBlock) eliminateUnreachableStmt(body), isProcedure, line, column);
            case TypedGlobalVariableDeclaration _ -> def;
        };
    }

    private static TypedStatement eliminateUnreachableStmt(TypedStatement stmt) {
        return switch (stmt) {
            case TypedBlock(List<TypedStatement> stmts, Type resultType, int line, int column) -> {
                List<TypedStatement> cleaned = new java.util.ArrayList<>();
                for (TypedStatement s : stmts) {
                    TypedStatement cs = eliminateUnreachableStmt(s);
                    cleaned.add(cs);
                    if (cs.resultType() instanceof Type.VoidType) {
                        break; // everything after is unreachable
                    }
                }
                Type newResultType = cleaned.isEmpty() ? Type.UNIT : cleaned.getLast().resultType();
                yield new TypedBlock(cleaned, newResultType, line, column);
            }
            case TypedIfStatement(
                TypedExpression cond, TypedStatement body, Type resultType, int line, int column
            ) -> new TypedIfStatement(cond, eliminateUnreachableStmt(body), resultType, line,
                column);
            case TypedIfElseStatement(
                TypedExpression cond, TypedStatement ifBody, TypedStatement elseBody,
                Type resultType, int line, int column
            ) -> {
                TypedStatement cIf = eliminateUnreachableStmt(ifBody);
                TypedStatement cElse = eliminateUnreachableStmt(elseBody);
                yield new TypedIfElseStatement(cond, cIf, cElse, resultType, line, column);
            }
            case TypedWhileStatement(
                TypedExpression cond, TypedStatement body, Type resultType, int line, int column
            ) -> new TypedWhileStatement(cond, eliminateUnreachableStmt(body), resultType, line,
                column);
            case TypedVariableDeclaration _, TypedAssignment _, TypedReturnStatement _,
                 TypedBreakStatement _, TypedProcedureCall _ -> stmt;
        };
    }

    static TypedProgram simplifyControlFlow(TypedProgram program) {
        List<TypedDefinition> defs = program.definitions().stream()
            .map(TypedASTNode::simplifyControlFlowDef).toList();
        return new TypedProgram(defs, program.line(), program.column());
    }

    private static TypedDefinition simplifyControlFlowDef(TypedDefinition def) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes, TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> new TypedFunctionDefinition(name, params, retTypes,
                (TypedBlock) simplifyControlFlowStmt(body), isProcedure, line, column);
            case TypedGlobalVariableDeclaration _ -> def;
        };
    }

    private static TypedStatement simplifyControlFlowStmt(TypedStatement stmt) {
        return switch (stmt) {
            case TypedBlock(List<TypedStatement> stmts, Type resultType, int line, int column) ->
                new TypedBlock(stmts.stream().map(TypedASTNode::simplifyControlFlowStmt).toList(),
                    resultType, line, column);
            case TypedIfStatement(
                TypedExpression cond, TypedStatement body, Type resultType, int line, int column
            ) -> {
                if (cond instanceof TypedBoolLiteral(boolean v, Type _, int _, int _)) {
                    if (v) {
                        // if (true) body → body
                        yield simplifyControlFlowStmt(body);
                    } else {
                        // if (false) body → empty block
                        yield new TypedBlock(List.of(), Type.UNIT, line, column);
                    }
                }
                yield new TypedIfStatement(cond, simplifyControlFlowStmt(body), resultType, line,
                    column);
            }
            case TypedIfElseStatement(
                TypedExpression cond, TypedStatement ifBody, TypedStatement elseBody,
                Type resultType, int line, int column
            ) -> {
                if (cond instanceof TypedBoolLiteral(boolean v, Type _, int _, int _)) {
                    if (v) {
                        // if (true) A else B → A
                        yield simplifyControlFlowStmt(ifBody);
                    } else {
                        // if (false) A else B → B
                        yield simplifyControlFlowStmt(elseBody);
                    }
                }
                yield new TypedIfElseStatement(cond, simplifyControlFlowStmt(ifBody),
                    simplifyControlFlowStmt(elseBody), resultType, line, column);
            }
            case TypedWhileStatement(
                TypedExpression cond, TypedStatement body, Type resultType, int line, int column
            ) -> {
                if (cond instanceof TypedBoolLiteral(boolean v, Type _, int _, int _) && !v) {
                    // while (false) body → empty block
                    yield new TypedBlock(List.of(), Type.UNIT, line, column);
                }
                yield new TypedWhileStatement(cond, simplifyControlFlowStmt(body), resultType, line,
                    column);
            }
            case TypedVariableDeclaration _, TypedAssignment _, TypedReturnStatement _,
                 TypedBreakStatement _, TypedProcedureCall _ -> stmt;
        };
    }

    int line();

    int column();

    sealed interface TypedDefinition extends TypedASTNode permits TypedFunctionDefinition,
        TypedGlobalVariableDeclaration {

    }

    sealed interface TypedStatement extends TypedASTNode permits TypedBlock,
        TypedVariableDeclaration, TypedAssignment, TypedIfStatement, TypedIfElseStatement,
        TypedWhileStatement, TypedReturnStatement, TypedBreakStatement, TypedProcedureCall {

        Type resultType();
    }

    sealed interface TypedExpression extends TypedASTNode permits TypedIntLiteral, TypedBoolLiteral,
        TypedCharLiteral, TypedStringLiteral, TypedArrayLiteral, TypedArithmeticBinaryOperation,
        TypedBooleanBinaryOperation, TypedComparisonOperation, TypedArithmeticUnaryOperation,
        TypedBooleanUnaryOperation, TypedFunctionCall, TypedLengthExpression,
        TypedVariableIdentifier, TypedArrayAccess {

        Type type();
    }

    sealed interface TypedAssignmentTarget extends TypedASTNode permits TypedIdentifierTarget,
        TypedArrayAccessTarget, TypedUnderscoreTarget, TypedDeclarationTarget {

        Type type();
    }

    record TypedProgram(List<TypedDefinition> definitions, int line, int column) implements
        TypedASTNode {

        TypedProgram(List<TypedDefinition> definitions) {
            this(definitions, 0, 0);
        }
    }

    record TypedFunctionDefinition(String name, List<TypedParameter> parameters,
                                   List<Type> returnTypes, TypedBlock body, boolean isProcedure,
                                   int line, int column) implements TypedDefinition {

        TypedFunctionDefinition(String name, List<TypedParameter> parameters,
            List<Type> returnTypes, TypedBlock body, boolean isProcedure) {
            this(name, parameters, returnTypes, body, isProcedure, 0, 0);
        }
    }

    record TypedGlobalVariableDeclaration(String name, Type type,
                                          Maybe<TypedExpression> initializer, int line,
                                          int column) implements TypedDefinition {

        TypedGlobalVariableDeclaration(String name, Type type, Maybe<TypedExpression> initializer) {
            this(name, type, initializer, 0, 0);
        }
    }

    record TypedBlock(List<TypedStatement> statements, Type resultType, int line,
                      int column) implements TypedStatement {

        TypedBlock(List<TypedStatement> statements, Type resultType) {
            this(statements, resultType, 0, 0);
        }
    }

    record TypedVariableDeclaration(List<TypedVariableDeclarator> declarators,
                                    Maybe<TypedExpression> initializer, Type resultType, int line,
                                    int column) implements TypedStatement {

        TypedVariableDeclaration(List<TypedVariableDeclarator> declarators,
            Maybe<TypedExpression> initializer, Type resultType) {
            this(declarators, initializer, resultType, 0, 0);
        }
    }

    record TypedAssignment(List<TypedAssignmentTarget> targets, List<TypedExpression> values,
                           Type resultType, int line, int column) implements TypedStatement {

        TypedAssignment(List<TypedAssignmentTarget> targets, List<TypedExpression> values,
            Type resultType) {
            this(targets, values, resultType, 0, 0);
        }
    }

    record TypedIfStatement(TypedExpression condition, TypedStatement body, Type resultType,
                            int line, int column) implements TypedStatement {

        TypedIfStatement(TypedExpression condition, TypedStatement body, Type resultType) {
            this(condition, body, resultType, 0, 0);
        }
    }

    record TypedIfElseStatement(TypedExpression condition, TypedStatement ifBody,
                                TypedStatement elseBody, Type resultType, int line,
                                int column) implements TypedStatement {

        TypedIfElseStatement(TypedExpression condition, TypedStatement ifBody,
            TypedStatement elseBody, Type resultType) {
            this(condition, ifBody, elseBody, resultType, 0, 0);
        }
    }

    record TypedWhileStatement(TypedExpression condition, TypedStatement body, Type resultType,
                               int line, int column) implements TypedStatement {

        TypedWhileStatement(TypedExpression condition, TypedStatement body, Type resultType) {
            this(condition, body, resultType, 0, 0);
        }
    }

    record TypedReturnStatement(List<TypedExpression> values, Type resultType, int line,
                                int column) implements TypedStatement {

        TypedReturnStatement(List<TypedExpression> values, Type resultType) {
            this(values, resultType, 0, 0);
        }
    }

    record TypedBreakStatement(Type resultType, int line, int column) implements TypedStatement {

        TypedBreakStatement(Type resultType) {
            this(resultType, 0, 0);
        }
    }

    record TypedProcedureCall(String name, List<TypedExpression> arguments, Type resultType,
                              int line, int column) implements TypedStatement {

        TypedProcedureCall(String name, List<TypedExpression> arguments, Type resultType) {
            this(name, arguments, resultType, 0, 0);
        }
    }

    record TypedIntLiteral(long value, Type type, int line, int column) implements TypedExpression {

        TypedIntLiteral(long value, Type type) {
            this(value, type, 0, 0);
        }
    }

    record TypedBoolLiteral(boolean value, Type type, int line, int column) implements
        TypedExpression {

        TypedBoolLiteral(boolean value, Type type) {
            this(value, type, 0, 0);
        }
    }

    record TypedCharLiteral(int value, Type type, int line, int column) implements TypedExpression {

        TypedCharLiteral(int value, Type type) {
            this(value, type, 0, 0);
        }
    }

    record TypedStringLiteral(String value, Type type, int line, int column) implements
        TypedExpression {

        TypedStringLiteral(String value, Type type) {
            this(value, type, 0, 0);
        }
    }

    record TypedArrayLiteral(List<TypedExpression> elements, Type type, int line,
                             int column) implements TypedExpression {

        TypedArrayLiteral(List<TypedExpression> elements, Type type) {
            this(elements, type, 0, 0);
        }
    }

    record TypedArithmeticBinaryOperation(TypedExpression left, ArithmeticBinaryOperationType op,
                                          TypedExpression right, Type type, int line,
                                          int column) implements TypedExpression {

        TypedArithmeticBinaryOperation(TypedExpression left, ArithmeticBinaryOperationType op,
            TypedExpression right, Type type) {
            this(left, op, right, type, 0, 0);
        }
    }

    record TypedBooleanBinaryOperation(TypedExpression left, BooleanBinaryOperationType op,
                                       TypedExpression right, Type type, int line,
                                       int column) implements TypedExpression {

        TypedBooleanBinaryOperation(TypedExpression left, BooleanBinaryOperationType op,
            TypedExpression right, Type type) {
            this(left, op, right, type, 0, 0);
        }
    }

    record TypedComparisonOperation(TypedExpression left, ComparisonOperationType op,
                                    TypedExpression right, Type type, int line,
                                    int column) implements TypedExpression {

        TypedComparisonOperation(TypedExpression left, ComparisonOperationType op,
            TypedExpression right, Type type) {
            this(left, op, right, type, 0, 0);
        }
    }

    record TypedArithmeticUnaryOperation(ArithmeticUnaryOperationType op, TypedExpression operand,
                                         Type type, int line, int column) implements
        TypedExpression {

        TypedArithmeticUnaryOperation(ArithmeticUnaryOperationType op, TypedExpression operand,
            Type type) {
            this(op, operand, type, 0, 0);
        }
    }

    record TypedBooleanUnaryOperation(BooleanUnaryOperationType op, TypedExpression operand,
                                      Type type, int line, int column) implements TypedExpression {

        TypedBooleanUnaryOperation(BooleanUnaryOperationType op, TypedExpression operand,
            Type type) {
            this(op, operand, type, 0, 0);
        }
    }

    record TypedFunctionCall(String name, List<TypedExpression> arguments, Type type, int line,
                             int column) implements TypedExpression {

        TypedFunctionCall(String name, List<TypedExpression> arguments, Type type) {
            this(name, arguments, type, 0, 0);
        }
    }

    record TypedLengthExpression(TypedExpression array, Type type, int line, int column) implements
        TypedExpression {

        TypedLengthExpression(TypedExpression array, Type type) {
            this(array, type, 0, 0);
        }
    }

    record TypedVariableIdentifier(String name, Type type, int line, int column) implements
        TypedExpression {

        TypedVariableIdentifier(String name, Type type) {
            this(name, type, 0, 0);
        }
    }

    record TypedArrayAccess(TypedExpression array, TypedExpression index, Type type, int line,
                            int column) implements TypedExpression {

        TypedArrayAccess(TypedExpression array, TypedExpression index, Type type) {
            this(array, index, type, 0, 0);
        }
    }

    record TypedIdentifierTarget(String name, Type type, int line, int column) implements
        TypedAssignmentTarget {

        TypedIdentifierTarget(String name, Type type) {
            this(name, type, 0, 0);
        }
    }

    record TypedArrayAccessTarget(TypedExpression array, TypedExpression index, Type type, int line,
                                  int column) implements TypedAssignmentTarget {

    }

    record TypedUnderscoreTarget(Type type, int line, int column) implements TypedAssignmentTarget {

    }

    record TypedDeclarationTarget(String name, Type type, int line, int column) implements
        TypedAssignmentTarget {

    }

    record TypedParameter(String name, Type type, int line, int column) implements TypedASTNode {

    }

    record TypedVariableDeclarator(String name, Type type, int line, int column) implements
        TypedASTNode {

    }
}
