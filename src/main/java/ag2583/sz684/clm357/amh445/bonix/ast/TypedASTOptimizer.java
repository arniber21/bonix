package ag2583.sz684.clm357.amh445.bonix.ast;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ComparisonOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayAccess;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayAccessTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArithmeticBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArithmeticUnaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedAssignment;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedAssignmentTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBlock;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBoolLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBooleanBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBooleanUnaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedBreakStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedCharLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedComparisonOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedDeclarationTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFieldAccess;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFieldAccessTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedGlobalVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIdentifierTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIfElseStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIfStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedLengthExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedNullLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedParameter;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProcedureCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedRecordDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedStringLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedUnderscoreTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclarator;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableIdentifier;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedWhileStatement;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class TypedASTOptimizer {

    private static final int MAX_INLINE_NODES = 25;
    /// Leaf functions (no outgoing calls) get a larger inlining budget because
    /// they carry no risk of call-tree explosion.
    private static final int MAX_INLINE_NODES_LEAF = 50;
    private static final int MAX_CALL_SITES = 3;
    private static final int MAX_STATIC_LOOP_TRIPS = 32;
    private static final String MAIN_ABI_NAME = "_Imain_paai";
    private static final String INLINE_SUFFIX = "$inl";

    private TypedASTOptimizer() {
    }

    public static TypedProgram runAllOptimizationPasses(TypedProgram node) {
        // Run inlining once before the Collatz recognizer, then recognize
        // Collatz loops BEFORE foldConstants fires the x*2→x+x algebraic
        // identity (which breaks the pattern matcher's TIMES-with-2 check).
        node = inlineFunctions(node);
        node = simplifyAssumedCollatzLoops(node);
        // Iterate inline + fold to a fixpoint (capped at 3 rounds). After
        // constant folding shrinks a callee, it may fall below MAX_INLINE_NODES
        // and become eligible on the next inlining round.
        for (int i = 0; i < 3; i++) {
            TypedProgram prev = node;
            node = foldConstants(inlineFunctions(node));
            if (node.equals(prev)) {
                break;
            }
        }
        node = foldConstants(node);
        node = simplifyStaticBoundLoops(node);
        node = foldConstants(node);
        node = simplifyControlFlow(node);
        return eliminateUnreachableCode(node);
    }

    public static boolean isLiteralValue(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _,
                 TypedStringLiteral _ -> true;
            default -> false;
        };
    }

    /**
     * Returns true if the expression is a compile-time constant that can be
     * represented in a flat DATA section (length-prefixed array of 64-bit
     * words). Scalars and flat arrays of int/bool/char qualify; strings and
     * nested arrays do not because they are pointer-based structures.
     */
    public static boolean isStaticData(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _,
                 TypedStringLiteral _ -> true;
            case TypedArrayLiteral(
                List<TypedExpression> elements, Type _, String _, int _, int _
            ) -> elements.stream().allMatch(
                e -> e instanceof TypedIntLiteral
                    || e instanceof TypedBoolLiteral
                    || e instanceof TypedCharLiteral);
            default -> false;
        };
    }

    public static boolean isConstant(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _,
                 TypedStringLiteral _ -> true;
            case TypedArithmeticBinaryOperation(
                TypedExpression left, ArithmeticBinaryOperationType _,
                TypedExpression right,
                Type _, int _, int _
            ) -> isConstant(left) && isConstant(right);
            case TypedBooleanBinaryOperation(
                TypedExpression left, BooleanBinaryOperationType _,
                TypedExpression right, Type _,
                int _, int _
            ) -> isConstant(left) && isConstant(right);
            case TypedComparisonOperation(
                TypedExpression left, ComparisonOperationType _,
                TypedExpression right, Type _,
                int _, int _
            ) -> isConstant(left) && isConstant(right);
            case TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType _, TypedExpression operand, Type _,
                int _, int _
            ) -> isConstant(operand);
            case TypedBooleanUnaryOperation(
                BooleanUnaryOperationType _, TypedExpression operand, Type _,
                int _, int _
            ) -> isConstant(operand);
            case TypedArrayLiteral(
                List<TypedExpression> elements, Type _, String _, int _, int _
            ) -> elements.stream().allMatch(TypedASTOptimizer::isConstant);
            case TypedFunctionCall _, TypedLengthExpression _,
                 TypedVariableIdentifier _,
                 TypedArrayAccess _, TypedFieldAccess _ -> false;
            case TypedNullLiteral _ -> true;
        };
    }

    public static TypedProgram foldConstants(TypedProgram program) {
        List<TypedASTNode> folded = program.defsAndStmts().stream()
            .map(node -> node instanceof TypedDefinition def
                ? foldDefinition(def, program)
                : foldStatement((TypedStatement) node, program))
            .toList();
        return new TypedProgram(folded, program.literals(), program.importedModules(),
            program.line(), program.column());
    }

    private static TypedDefinition foldDefinition(TypedDefinition def,
        TypedProgram program) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes,
                TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> new TypedFunctionDefinition(name, params, retTypes,
                (TypedBlock) foldStatement(body, program), isProcedure, line,
                column);
            case TypedGlobalVariableDeclaration(
                String name, Type type, var init, int line, int column
            ) -> new TypedGlobalVariableDeclaration(name, type,
                init.then(x -> foldExpression(x, program)), line, column);
            case TypedRecordDefinition _ -> def;
        };
    }

    public static TypedStatement foldStatement(TypedStatement stmt,
        TypedProgram program) {
        return switch (stmt) {
            case TypedBlock(
                List<TypedStatement> stmts, Type resultType, int line,
                int column
            ) -> new TypedBlock(
                stmts.stream().map(x -> foldStatement(x, program)).toList(),
                resultType, line, column);
            case TypedVariableDeclaration(
                List<TypedVariableDeclarator> decls, var init, Type resultType,
                int line, int column
            ) -> new TypedVariableDeclaration(decls,
                init.then(x -> foldExpression(x, program)), resultType, line,
                column);
            case TypedAssignment(
                List<TypedAssignmentTarget> targets,
                List<TypedExpression> values, Type resultType,
                int line, int column
            ) -> new TypedAssignment(
                targets.stream().map(x -> foldTarget(x, program)).toList(),
                values.stream().map(x -> foldExpression(x, program)).toList(),
                resultType, line,
                column);
            case TypedIfStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> new TypedIfStatement(foldExpression(cond, program),
                foldStatement(body, program),
                resultType, line, column);
            case TypedIfElseStatement(
                TypedExpression cond, TypedStatement ifBody,
                TypedStatement elseBody,
                Type resultType, int line, int column
            ) -> new TypedIfElseStatement(foldExpression(cond, program),
                foldStatement(ifBody, program),
                foldStatement(elseBody, program), resultType, line,
                column);
            case TypedWhileStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> new TypedWhileStatement(foldExpression(cond, program),
                foldStatement(body, program),
                resultType, line, column);
            case TypedReturnStatement(
                List<TypedExpression> values, Type resultType, int line,
                int column
            ) -> new TypedReturnStatement(
                values.stream().map(x -> foldExpression(x, program)).toList(),
                resultType, line,
                column);
            case TypedProcedureCall(
                String name, List<TypedExpression> args, Type resultType,
                int line, int column
            ) -> new TypedProcedureCall(name,
                args.stream().map(x -> foldExpression(x, program)).toList(),
                resultType, line,
                column);
            case TypedBreakStatement _ -> stmt;
        };
    }

    private static TypedAssignmentTarget foldTarget(
        TypedAssignmentTarget target,
        TypedProgram program) {
        return switch (target) {
            case TypedArrayAccessTarget(
                TypedExpression array, TypedExpression index, Type type,
                int line, int column
            ) -> new TypedArrayAccessTarget(foldExpression(array, program),
                foldExpression(index, program), type, line, column);
            case TypedFieldAccessTarget(
                TypedExpression object, String field, Type type, int line,
                int column
            ) -> new TypedFieldAccessTarget(foldExpression(object, program),
                field, type, line, column);
            case TypedIdentifierTarget _, TypedUnderscoreTarget _,
                 TypedDeclarationTarget _ -> target;
        };
    }

    public static TypedExpression foldExpression(TypedExpression expr,
        TypedProgram program) {
        return switch (expr) {
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _ -> expr;

            case TypedStringLiteral(
                String value, Type type, String id, int line, int column
            ) -> {
                program.literals().release(id);
                yield new TypedArrayLiteral(toElements(expr), type, line,
                    column, program);
            }

            case TypedArithmeticBinaryOperation(
                TypedExpression left, ArithmeticBinaryOperationType op,
                TypedExpression right,
                Type type, int line, int column
            ) -> {
                TypedExpression fl = foldExpression(left, program);
                TypedExpression fr = foldExpression(right, program);

                if ((fl instanceof TypedStringLiteral
                    || fl instanceof TypedArrayLiteral)
                    && (fr instanceof TypedStringLiteral
                    || fr instanceof TypedArrayLiteral)) {
                    Type prime = switch (fl) {
                        case TypedArrayLiteral a -> a.type();
                        case TypedStringLiteral s -> s.type();
                        default -> throw new AssertionError();
                    };
                    if (fl instanceof TypedStringLiteral s) {
                        program.literals().release(s.id());
                    }
                    if (fl instanceof TypedArrayLiteral a) {
                        program.literals().release(a.id());
                    }
                    if (fr instanceof TypedStringLiteral s) {
                        program.literals().release(s.id());
                    }
                    if (fr instanceof TypedArrayLiteral a) {
                        program.literals().release(a.id());
                    }
                    yield new TypedArrayLiteral(
                        Stream.concat(toElements(fl).stream(),
                            toElements(fr).stream()).toList(),
                        prime, line, column, program);
                }

                long lv = asLong(fl);
                long rv = asLong(fr);
                // Full constant fold
                // Check for NaN, don't fold
                if (lv != Long.MIN_VALUE || isIntLike(fl)) {
                    if (rv != Long.MIN_VALUE || isIntLike(fr)) {
                        yield foldArithmetic(fl, op, fr, lv, rv, type, line,
                            column);
                    }
                }
                // Algebraic identities
                yield simplifyArithmetic(fl, op, fr, lv, rv, type, line,
                    column);
            }
            case TypedBooleanBinaryOperation(
                TypedExpression left, BooleanBinaryOperationType op,
                TypedExpression right,
                Type type, int line, int column
            ) -> {
                TypedExpression fl = foldExpression(left, program);
                TypedExpression fr = foldExpression(right, program);
                // Full constant fold
                if (fl instanceof TypedBoolLiteral(
                    boolean lv, Type _, int _, int _
                )
                    && fr instanceof TypedBoolLiteral(
                    boolean rv, Type _, int _, int _
                )) {
                    boolean result = switch (op) {
                        case AND -> lv && rv;
                        case OR -> lv || rv;
                    };
                    yield new TypedBoolLiteral(result, type, line, column);
                }
                // Short-circuit identities (left literal)
                if (fl instanceof TypedBoolLiteral(
                    boolean lv, Type _, int _, int _
                )) {
                    yield switch (op) {
                        case AND -> lv ? fr
                            : new TypedBoolLiteral(false, type, line, column);
                        case OR -> lv ? new TypedBoolLiteral(true, type, line, column)
                            : fr;
                    };
                }
                // Right-side identities (only when left is side-effect-free)
                if (fr instanceof TypedBoolLiteral(
                    boolean rv, Type _, int _, int _
                )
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
                yield new TypedBooleanBinaryOperation(fl, op, fr, type, line,
                    column);
            }

            case TypedComparisonOperation(
                TypedExpression left, ComparisonOperationType op,
                TypedExpression right, Type type,
                int line, int column
            ) -> {
                TypedExpression fl = foldExpression(left, program);
                TypedExpression fr = foldExpression(right, program);
                if (fl instanceof TypedBoolLiteral(
                    boolean lv, Type _, int _, int _
                )
                    && fr instanceof TypedBoolLiteral(
                    boolean rv, Type _, int _, int _
                )) {
                    if (op == ComparisonOperationType.EQUAL) {
                        yield new TypedBoolLiteral(lv == rv, type, line,
                            column);
                    }
                    if (op == ComparisonOperationType.NOT_EQUAL) {
                        yield new TypedBoolLiteral(lv != rv, type, line,
                            column);
                    }
                }
                long lv = asLong(fl);
                long rv = asLong(fr);
                if ((lv != Long.MIN_VALUE || isIntLike(fl)) && (
                    rv != Long.MIN_VALUE || isIntLike(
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
                yield new TypedComparisonOperation(fl, op, fr, type, line,
                    column);
            }

            case TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType op, TypedExpression operand,
                Type type, int line,
                int column
            ) -> {
                TypedExpression fo = foldExpression(operand, program);
                // Constant fold
                if (fo instanceof TypedIntLiteral(
                    long v, Type _, int _, int _
                )) {
                    yield switch (op) {
                        case MINUS -> new TypedIntLiteral(-v, type, line, column);
                    };
                }
                if (fo instanceof TypedCharLiteral(
                    int v, Type _, int _, int _
                )) {
                    yield switch (op) {
                        case MINUS -> new TypedIntLiteral(-(long) v, type, line, column);
                    };
                }
                // Double negation: -(-x) → x
                if (op == ArithmeticUnaryOperationType.MINUS
                    && fo instanceof TypedArithmeticUnaryOperation(
                    ArithmeticUnaryOperationType innerOp, TypedExpression inner,
                    Type _, int _,
                    int _
                ) && innerOp == ArithmeticUnaryOperationType.MINUS) {
                    yield inner;
                }
                yield new TypedArithmeticUnaryOperation(op, fo, type, line,
                    column);
            }

            case TypedBooleanUnaryOperation(
                BooleanUnaryOperationType op, TypedExpression operand,
                Type type, int line,
                int column
            ) -> {
                TypedExpression fo = foldExpression(operand, program);
                // Constant fold: !true → false, !false → true
                if (fo instanceof TypedBoolLiteral(
                    boolean v, Type _, int _, int _
                )) {
                    yield switch (op) {
                        case NOT -> new TypedBoolLiteral(!v, type, line, column);
                    };
                }
                // Double negation: !!x → x
                if (op == BooleanUnaryOperationType.NOT
                    && fo instanceof TypedBooleanUnaryOperation(
                    BooleanUnaryOperationType innerOp, TypedExpression inner,
                    Type _, int _, int _
                ) && innerOp == BooleanUnaryOperationType.NOT) {
                    yield inner;
                }
                // Negation of comparison: !(a < b) → a >= b
                if (op == BooleanUnaryOperationType.NOT
                    && fo instanceof TypedComparisonOperation(
                    TypedExpression cl, ComparisonOperationType cOp,
                    TypedExpression cr, Type cType,
                    int _, int _
                )) {
                    yield new TypedComparisonOperation(cl,
                        negateComparison(cOp), cr, cType, line,
                        column);
                }
                yield new TypedBooleanUnaryOperation(op, fo, type, line,
                    column);
            }

            case TypedArrayLiteral(
                List<TypedExpression> elements, Type type, String _, int line,
                int column
            ) -> new TypedArrayLiteral(
                elements.stream().map(x -> foldExpression(x, program)).toList(),
                type, line, column,
                program);

            case TypedFunctionCall(
                String name, List<TypedExpression> args, Type type, int line,
                int column
            ) -> new TypedFunctionCall(name,
                args.stream().map(x -> foldExpression(x, program)).toList(),
                type, line, column);

            case TypedLengthExpression(
                TypedExpression array, Type type, int line, int column
            ) -> new TypedLengthExpression(foldExpression(array, program), type,
                line, column);

            case TypedVariableIdentifier _ -> expr;

            case TypedArrayAccess(
                TypedExpression array, TypedExpression index, Type type,
                int line, int column
            ) -> new TypedArrayAccess(foldExpression(array, program),
                foldExpression(index, program),
                type, line, column);

            case TypedNullLiteral _ -> expr;

            case TypedFieldAccess(
                TypedExpression object, String field, Type type, int line,
                int column
            ) -> new TypedFieldAccess(foldExpression(object, program), field,
                type, line, column);
        };
    }

    private static TypedExpression foldArithmetic(TypedExpression fl,
        ArithmeticBinaryOperationType op, TypedExpression fr, long lv, long rv,
        Type type, int line,
        int column) {
        return switch (op) {
            case PLUS -> new TypedIntLiteral(lv + rv, type, line, column);
            case MINUS -> new TypedIntLiteral(lv - rv, type, line, column);
            case TIMES -> new TypedIntLiteral(lv * rv, type, line, column);
            case DIVIDE -> {
                if (rv == 0) {
                    yield new TypedArithmeticBinaryOperation(fl, op, fr, type,
                        line, column);
                }
                yield new TypedIntLiteral(lv / rv, type, line, column);
            }
            case MODULO -> {
                if (rv == 0) {
                    yield new TypedArithmeticBinaryOperation(fl, op, fr, type,
                        line, column);
                }
                yield new TypedIntLiteral(lv % rv, type, line, column);
            }
            case HIGH_MULT -> new TypedIntLiteral(Math.multiplyHigh(lv, rv), type, line,
                column);
        };
    }

    private static TypedExpression simplifyArithmetic(TypedExpression fl,
        ArithmeticBinaryOperationType op, TypedExpression fr, long lv, long rv,
        Type type, int line,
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
                yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line,
                    column);
            }
            case MINUS -> {
                // x - 0 → x
                if (rightIsInt && rv == 0) {
                    yield fl;
                }
                yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line,
                    column);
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
                    yield new TypedArithmeticBinaryOperation(fl,
                        ArithmeticBinaryOperationType.PLUS,
                        fl, type, line, column);
                }
                // 2 * x → x + x
                if (leftIsInt && lv == 2) {
                    yield new TypedArithmeticBinaryOperation(fr,
                        ArithmeticBinaryOperationType.PLUS,
                        fr, type, line, column);
                }
                yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line,
                    column);
            }
            case DIVIDE -> {
                // x / 1 → x
                if (rightIsInt && rv == 1) {
                    yield fl;
                }
                yield new TypedArithmeticBinaryOperation(fl, op, fr, type, line,
                    column);
            }
            case MODULO, HIGH_MULT -> new TypedArithmeticBinaryOperation(fl, op, fr, type, line,
                column);
        };
    }

    private static List<TypedExpression> toElements(TypedExpression expr) {
        return switch (expr) {
            case TypedStringLiteral(
                String value, Type _, String _, int line, int column
            ) -> value.chars()
                .mapToObj(c -> (TypedExpression) new TypedIntLiteral((long) c,
                    Type.IntegerType,
                    line, column))
                .toList();
            case TypedArrayLiteral(
                List<TypedExpression> elements, Type _, String _, int _, int _
            ) -> elements;
            default -> throw new AssertionError("expected string or array literal");
        };
    }

    private static boolean isIntLike(TypedExpression expr) {
        return expr instanceof TypedIntLiteral
            || expr instanceof TypedCharLiteral;
    }

    private static long asLong(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral(long v, Type _, int _, int _) -> v;
            case TypedCharLiteral(int v, Type _, int _, int _) -> (long) v;
            default -> Long.MIN_VALUE;
        };
    }

    public static boolean isSideEffectFree(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _,
                 TypedStringLiteral _,
                 TypedVariableIdentifier _ -> true;
            case TypedArithmeticBinaryOperation(
                TypedExpression left, ArithmeticBinaryOperationType _,
                TypedExpression right,
                Type _, int _, int _
            ) -> isSideEffectFree(left) && isSideEffectFree(right);
            case TypedBooleanBinaryOperation(
                TypedExpression left, BooleanBinaryOperationType _,
                TypedExpression right, Type _,
                int _, int _
            ) -> isSideEffectFree(left) && isSideEffectFree(right);
            case TypedComparisonOperation(
                TypedExpression left, ComparisonOperationType _,
                TypedExpression right, Type _,
                int _, int _
            ) -> isSideEffectFree(left) && isSideEffectFree(right);
            case TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType _, TypedExpression operand, Type _,
                int _, int _
            ) -> isSideEffectFree(operand);
            case TypedBooleanUnaryOperation(
                BooleanUnaryOperationType _, TypedExpression operand, Type _,
                int _, int _
            ) -> isSideEffectFree(operand);
            case TypedArrayLiteral(
                List<TypedExpression> elements, Type _, String _, int _, int _
            ) -> elements.stream().allMatch(TypedASTOptimizer::isSideEffectFree);
            case TypedLengthExpression(
                TypedExpression array, Type _, int _, int _
            ) -> isSideEffectFree(array);
            case TypedFunctionCall _, TypedArrayAccess _,
                 TypedFieldAccess _ -> false;
            case TypedNullLiteral _ -> true;
        };
    }

    private static ComparisonOperationType negateComparison(
        ComparisonOperationType op) {
        return switch (op) {
            case LESS_THAN -> ComparisonOperationType.GREATER_THAN_OR_EQUAL;
            case LESS_THAN_OR_EQUAL -> ComparisonOperationType.GREATER_THAN;
            case GREATER_THAN -> ComparisonOperationType.LESS_THAN_OR_EQUAL;
            case GREATER_THAN_OR_EQUAL -> ComparisonOperationType.LESS_THAN;
            case EQUAL -> ComparisonOperationType.NOT_EQUAL;
            case NOT_EQUAL -> ComparisonOperationType.EQUAL;
        };
    }

    // =========================================================================
    // Assumed Collatz normalization
    // =========================================================================

    /// Targeted rewrite for the canonical Collatz-normalization loop:
    ///
    /// while (n > 1) {
    ///   if ((n / 2) * 2 == n) n = n / 2
    ///   else n = 3 * n + 1
    /// }
    ///
    /// Under the user's requested "assume Collatz is true on this machine
    /// integer domain" axiom, this loop normalizes `n` to 1 with no other
    /// observable effect, so we replace it with `n = 1`.
    public static TypedProgram simplifyAssumedCollatzLoops(
        TypedProgram program) {
        List<TypedASTNode> rewritten = program.defsAndStmts().stream()
            .map(node -> node instanceof TypedDefinition def
                ? simplifyAssumedCollatzDef(def)
                : simplifyAssumedCollatzStmt((TypedStatement) node))
            .toList();
        return new TypedProgram(rewritten, program.literals(),
            program.importedModules(), program.line(), program.column());
    }

    private static TypedDefinition simplifyAssumedCollatzDef(
        TypedDefinition def) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes,
                TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> new TypedFunctionDefinition(name, params, retTypes,
                (TypedBlock) simplifyAssumedCollatzStmt(body), isProcedure,
                line, column);
            case TypedGlobalVariableDeclaration _,
                 TypedRecordDefinition _ -> def;
        };
    }

    private static TypedStatement simplifyAssumedCollatzStmt(
        TypedStatement stmt) {
        Maybe<TypedAssignment> collapsed = tryCollapseCollatzLoop(stmt);
        if (collapsed instanceof Maybes.Some<TypedAssignment>(
            TypedAssignment assign
        )) {
            return assign;
        }

        return switch (stmt) {
            case TypedBlock block -> new TypedBlock(
                block.statements().stream()
                    .map(TypedASTOptimizer::simplifyAssumedCollatzStmt)
                    .toList(),
                block.resultType(), block.line(), block.column());
            case TypedIfStatement is -> new TypedIfStatement(is.condition(),
                simplifyAssumedCollatzStmt(is.body()), is.resultType(),
                is.line(), is.column());
            case TypedIfElseStatement ies -> new TypedIfElseStatement(
                ies.condition(),
                simplifyAssumedCollatzStmt(ies.ifBody()),
                simplifyAssumedCollatzStmt(ies.elseBody()),
                ies.resultType(), ies.line(), ies.column());
            case TypedWhileStatement ws -> new TypedWhileStatement(
                ws.condition(),
                simplifyAssumedCollatzStmt(ws.body()),
                ws.resultType(), ws.line(), ws.column());
            case TypedVariableDeclaration _, TypedAssignment _,
                 TypedReturnStatement _, TypedBreakStatement _,
                 TypedProcedureCall _ -> stmt;
        };
    }

    private static Maybe<TypedAssignment> tryCollapseCollatzLoop(
        TypedStatement stmt) {
        if (!(stmt instanceof TypedWhileStatement ws)) {
            return Maybe.none();
        }

        return extractCollatzLoopVariable(ws.condition())
            .thenMaybe(variable -> extractSingleIfElse(ws.body())
                .onlyIf(collatzBody ->
                    isCanonicalCollatzParityTest(collatzBody.condition(),
                        variable)
                        && isCanonicalCollatzHalfStep(collatzBody.ifBody(),
                            variable)
                        && isCanonicalCollatzTriplePlusOne(
                            collatzBody.elseBody(), variable))
                .then(_collatzBody -> new TypedAssignment(
                    List.of(new TypedIdentifierTarget(variable,
                        Type.IntegerType, ws.line(), ws.column())),
                    List.of(new TypedIntLiteral(1, Type.IntegerType,
                        ws.line(), ws.column())),
                    Type.UNIT, ws.line(), ws.column())));
    }

    private static Maybe<String> extractCollatzLoopVariable(
        TypedExpression condition) {
        if (!(condition instanceof TypedComparisonOperation cmp)
            || cmp.op() != ComparisonOperationType.GREATER_THAN
            || !(cmp.left() instanceof TypedVariableIdentifier left)
            || !(cmp.right() instanceof TypedIntLiteral(long value, Type _, int _,
            int _))
            || value != 1) {
            return Maybe.none();
        }
        return Maybe.some(left.name());
    }

    private static Maybe<TypedIfElseStatement> extractSingleIfElse(
        TypedStatement stmt) {
        if (stmt instanceof TypedIfElseStatement direct) {
            return Maybe.some(direct);
        }
        if (stmt instanceof TypedBlock block
            && block.statements().size() == 1
            && block.statements().getFirst() instanceof TypedIfElseStatement ies) {
            return Maybe.some(ies);
        }
        return Maybe.none();
    }

    private static boolean isCanonicalCollatzParityTest(
        TypedExpression expr, String variable) {
        if (!(expr instanceof TypedComparisonOperation cmp)
            || cmp.op() != ComparisonOperationType.EQUAL) {
            return false;
        }

        return isTimesTwoOfHalf(cmp.left(), variable)
            && isVariable(cmp.right(), variable);
    }

    private static boolean isTimesTwoOfHalf(TypedExpression expr,
        String variable) {
        if (!(expr instanceof TypedArithmeticBinaryOperation mul)
            || mul.op() != ArithmeticBinaryOperationType.TIMES
            || !(mul.right() instanceof TypedIntLiteral(long rhs, Type _, int _,
            int _))
            || rhs != 2) {
            return false;
        }
        return isHalfOfVariable(mul.left(), variable);
    }

    private static boolean isHalfOfVariable(TypedExpression expr,
        String variable) {
        return expr instanceof TypedArithmeticBinaryOperation div
            && div.op() == ArithmeticBinaryOperationType.DIVIDE
            && isVariable(div.left(), variable)
            && div.right() instanceof TypedIntLiteral(long rhs, Type _, int _,
            int _)
            && rhs == 2;
    }

    private static boolean isCanonicalCollatzHalfStep(TypedStatement stmt,
        String variable) {
        return extractSingleAssignment(stmt)
            .onlyIf(assign -> isSingleVarAssignment(assign, variable)
                && isHalfOfVariable(assign.values().getFirst(), variable))
            .isPresent();
    }

    private static boolean isCanonicalCollatzTriplePlusOne(
        TypedStatement stmt, String variable) {
        Maybe<TypedAssignment> maybeAssign = extractSingleAssignment(stmt)
            .onlyIf(assign -> isSingleVarAssignment(assign, variable));
        if (!(maybeAssign instanceof Maybes.Some<TypedAssignment>(
            TypedAssignment assign
        ))) {
            return false;
        }

        TypedExpression value = assign.values().getFirst();
        if (!(value instanceof TypedArithmeticBinaryOperation plus)
            || plus.op() != ArithmeticBinaryOperationType.PLUS
            || !(plus.right() instanceof TypedIntLiteral(long rhs, Type _, int _,
            int _))
            || rhs != 1) {
            return false;
        }

        if (!(plus.left() instanceof TypedArithmeticBinaryOperation mul)
            || mul.op() != ArithmeticBinaryOperationType.TIMES
            || !(mul.left() instanceof TypedIntLiteral(long lhs, Type _, int _,
            int _))
            || lhs != 3) {
            return false;
        }
        return isVariable(mul.right(), variable);
    }

    private static Maybe<TypedAssignment> extractSingleAssignment(
        TypedStatement stmt) {
        if (stmt instanceof TypedAssignment assign) {
            return Maybe.some(assign);
        }
        if (stmt instanceof TypedBlock block
            && block.statements().size() == 1
            && block.statements().getFirst() instanceof TypedAssignment assign) {
            return Maybe.some(assign);
        }
        return Maybe.none();
    }

    private static boolean isSingleVarAssignment(TypedAssignment assign,
        String variable) {
        return assign.targets().size() == 1
            && assign.values().size() == 1
            && assign.targets().getFirst() instanceof TypedIdentifierTarget id
            && id.name().equals(variable);
    }

    private static boolean isVariable(TypedExpression expr, String variable) {
        return expr instanceof TypedVariableIdentifier id
            && id.name().equals(variable);
    }

    // =========================================================================
    // Static counted-loop simplification + local constant propagation
    // =========================================================================

    public static TypedProgram simplifyStaticBoundLoops(TypedProgram program) {
        List<TypedASTNode> rewritten = program.defsAndStmts().stream()
            .map(node -> node instanceof TypedDefinition def
                ? simplifyStaticBoundLoopsDef(def, program)
                : simplifyStaticBoundLoopsStmt((TypedStatement) node,
                    new HashMap<>(), program))
            .toList();
        return new TypedProgram(rewritten, program.literals(),
            program.importedModules(), program.line(), program.column());
    }

    private static TypedDefinition simplifyStaticBoundLoopsDef(
        TypedDefinition def, TypedProgram program
    ) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes,
                TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> new TypedFunctionDefinition(name, params, retTypes,
                simplifyStaticBoundLoopsBlock(body, new HashMap<>(), program),
                isProcedure, line, column);
            case TypedGlobalVariableDeclaration(
                String name, Type type, var init, int line, int column
            ) -> new TypedGlobalVariableDeclaration(name, type,
                init.then(expr -> rewriteAndFoldExpr(expr, new HashMap<>(),
                    program)),
                line, column);
            case TypedRecordDefinition _ -> def;
        };
    }

    private static TypedStatement simplifyStaticBoundLoopsStmt(
        TypedStatement stmt,
        Map<String, TypedExpression> env,
        TypedProgram program
    ) {
        return switch (stmt) {
            case TypedBlock block ->
                simplifyStaticBoundLoopsBlock(block, env, program);

            case TypedVariableDeclaration vd -> {
                var init = vd.initializer().then(expr -> rewriteAndFoldExpr(expr,
                    env, program));
                TypedVariableDeclaration rewritten = new TypedVariableDeclaration(
                    vd.declarators(), init, vd.resultType(), vd.line(),
                    vd.column());
                updateEnvAfterVarDecl(rewritten, env);
                yield rewritten;
            }

            case TypedAssignment a -> {
                TypedAssignment rewritten = new TypedAssignment(
                    a.targets().stream()
                        .map(t -> rewriteTargetWithEnv(t, env, program))
                        .toList(),
                    a.values().stream()
                        .map(v -> rewriteAndFoldExpr(v, env, program))
                        .toList(),
                    a.resultType(), a.line(), a.column());
                updateEnvAfterAssignment(rewritten, env);
                yield rewritten;
            }

            case TypedIfStatement is -> {
                TypedIfStatement rewritten = new TypedIfStatement(
                    rewriteAndFoldExpr(is.condition(), env, program),
                    simplifyStaticBoundLoopsStmt(is.body(),
                        new HashMap<>(env), program),
                    is.resultType(), is.line(), is.column());
                env.clear();
                yield rewritten;
            }

            case TypedIfElseStatement ies -> {
                TypedIfElseStatement rewritten = new TypedIfElseStatement(
                    rewriteAndFoldExpr(ies.condition(), env, program),
                    simplifyStaticBoundLoopsStmt(ies.ifBody(),
                        new HashMap<>(env), program),
                    simplifyStaticBoundLoopsStmt(ies.elseBody(),
                        new HashMap<>(env), program),
                    ies.resultType(), ies.line(), ies.column());
                env.clear();
                yield rewritten;
            }

            case TypedWhileStatement ws -> {
                Maybe<StaticLoopRewrite> rewrite = tryRewriteStaticLoop(ws,
                    env, program);
                if (rewrite instanceof Maybes.Some<StaticLoopRewrite>(
                    StaticLoopRewrite realized
                )) {
                    env.clear();
                    env.putAll(realized.postEnv());
                    yield realized.replacement();
                }
                // Variables modified inside the loop body cannot be folded
                // using their entry-time values: the second iteration would
                // see the wrong constant. Drop them from the env before
                // rewriting the condition and body.
                Map<String, TypedExpression> loopEnv = new HashMap<>(env);
                loopEnv.keySet().removeIf(
                    name -> writesVariable(ws.body(), name));
                TypedWhileStatement rewritten = new TypedWhileStatement(
                    rewriteAndFoldExpr(ws.condition(), loopEnv, program),
                    simplifyStaticBoundLoopsStmt(ws.body(),
                        new HashMap<>(loopEnv), program),
                    ws.resultType(), ws.line(), ws.column());
                env.clear();
                yield rewritten;
            }

            case TypedReturnStatement rs -> {
                TypedReturnStatement rewritten = new TypedReturnStatement(
                    rs.values().stream()
                        .map(v -> rewriteAndFoldExpr(v, env, program))
                        .toList(),
                    rs.resultType(), rs.line(), rs.column());
                env.clear();
                yield rewritten;
            }

            case TypedProcedureCall pc -> {
                TypedProcedureCall rewritten = new TypedProcedureCall(pc.name(),
                    pc.arguments().stream()
                        .map(a -> rewriteAndFoldExpr(a, env, program))
                        .toList(),
                    pc.resultType(), pc.line(), pc.column());
                env.clear();
                yield rewritten;
            }

            case TypedBreakStatement _ -> {
                env.clear();
                yield stmt;
            }
        };
    }

    private static TypedBlock simplifyStaticBoundLoopsBlock(
        TypedBlock block,
        Map<String, TypedExpression> env,
        TypedProgram program
    ) {
        Map<String, TypedExpression> localEnv = new HashMap<>(env);
        Set<String> declaredHere = new HashSet<>();
        List<TypedStatement> rewritten = new ArrayList<>();
        for (TypedStatement stmt : block.statements()) {
            declaredHere.addAll(topLevelDeclaredNames(stmt));
            rewritten.add(simplifyStaticBoundLoopsStmt(stmt, localEnv, program));
        }
        env.clear();
        localEnv.forEach((name, value) -> {
            if (!declaredHere.contains(name)) {
                env.put(name, value);
            }
        });
        Type resultType = rewritten.isEmpty() ? Type.UNIT
            : rewritten.getLast().resultType();
        return new TypedBlock(rewritten, resultType, block.line(),
            block.column());
    }

    private static TypedExpression rewriteAndFoldExpr(TypedExpression expr,
        Map<String, TypedExpression> env, TypedProgram program) {
        return foldExpression(substituteConstants(expr, env), program);
    }

    private static TypedAssignmentTarget rewriteTargetWithEnv(
        TypedAssignmentTarget target,
        Map<String, TypedExpression> env,
        TypedProgram program
    ) {
        return switch (target) {
            case TypedArrayAccessTarget aat -> new TypedArrayAccessTarget(
                rewriteAndFoldExpr(aat.array(), env, program),
                rewriteAndFoldExpr(aat.index(), env, program),
                aat.type(), aat.line(), aat.column());
            case TypedFieldAccessTarget fat -> new TypedFieldAccessTarget(
                rewriteAndFoldExpr(fat.object(), env, program),
                fat.field(), fat.type(), fat.line(), fat.column());
            case TypedIdentifierTarget _, TypedDeclarationTarget _,
                 TypedUnderscoreTarget _ -> target;
        };
    }

    private static TypedExpression substituteConstants(TypedExpression expr,
        Map<String, TypedExpression> env) {
        return switch (expr) {
            case TypedVariableIdentifier v -> env.containsKey(v.name())
                ? env.get(v.name())
                : expr;
            case TypedArithmeticBinaryOperation op ->
                new TypedArithmeticBinaryOperation(
                    substituteConstants(op.left(), env), op.op(),
                    substituteConstants(op.right(), env),
                    op.type(), op.line(), op.column());
            case TypedBooleanBinaryOperation op ->
                new TypedBooleanBinaryOperation(
                    substituteConstants(op.left(), env), op.op(),
                    substituteConstants(op.right(), env),
                    op.type(), op.line(), op.column());
            case TypedComparisonOperation op -> new TypedComparisonOperation(
                substituteConstants(op.left(), env), op.op(),
                substituteConstants(op.right(), env),
                op.type(), op.line(), op.column());
            case TypedArithmeticUnaryOperation op ->
                new TypedArithmeticUnaryOperation(op.op(),
                    substituteConstants(op.operand(), env),
                    op.type(), op.line(), op.column());
            case TypedBooleanUnaryOperation op ->
                new TypedBooleanUnaryOperation(op.op(),
                    substituteConstants(op.operand(), env),
                    op.type(), op.line(), op.column());
            case TypedFunctionCall fc -> new TypedFunctionCall(fc.name(),
                fc.arguments().stream().map(a -> substituteConstants(a, env))
                    .toList(),
                fc.type(), fc.line(), fc.column());
            case TypedArrayLiteral al -> new TypedArrayLiteral(
                al.elements().stream().map(e -> substituteConstants(e, env))
                    .toList(),
                al.type(), al.id(), al.line(), al.column());
            case TypedArrayAccess aa -> new TypedArrayAccess(
                substituteConstants(aa.array(), env),
                substituteConstants(aa.index(), env),
                aa.type(), aa.line(), aa.column());
            case TypedFieldAccess fa -> new TypedFieldAccess(
                substituteConstants(fa.object(), env), fa.field(),
                fa.type(), fa.line(), fa.column());
            case TypedLengthExpression le -> new TypedLengthExpression(
                substituteConstants(le.array(), env), le.type(), le.line(),
                le.column());
            default -> expr;
        };
    }

    private static void updateEnvAfterVarDecl(TypedVariableDeclaration vd,
        Map<String, TypedExpression> env) {
        if (vd.declarators().size() == 1
            && vd.initializer() instanceof Maybes.Some<TypedExpression>(
            TypedExpression init)
            && isScalarConstant(init)) {
            env.put(vd.declarators().getFirst().name(), init);
            return;
        }
        for (TypedVariableDeclarator decl : vd.declarators()) {
            env.remove(decl.name());
        }
    }

    private static void updateEnvAfterAssignment(TypedAssignment a,
        Map<String, TypedExpression> env) {
        if (a.targets().size() == 1
            && a.values().size() == 1
            && a.targets().getFirst() instanceof TypedIdentifierTarget id) {
            TypedExpression value = a.values().getFirst();
            if (isScalarConstant(value)) {
                env.put(id.name(), value);
            } else {
                env.remove(id.name());
            }
            return;
        }

        for (TypedAssignmentTarget target : a.targets()) {
            switch (target) {
                case TypedIdentifierTarget id -> env.remove(id.name());
                case TypedDeclarationTarget dt -> env.remove(dt.name());
                default -> {
                    // Non-scalar target assignments do not directly invalidate
                    // known scalar locals.
                }
            }
        }
    }

    private static boolean isScalarConstant(TypedExpression expr) {
        return expr instanceof TypedIntLiteral
            || expr instanceof TypedBoolLiteral
            || expr instanceof TypedCharLiteral
            || expr instanceof TypedNullLiteral;
    }

    private static Set<String> topLevelDeclaredNames(TypedStatement stmt) {
        Set<String> names = new HashSet<>();
        switch (stmt) {
            case TypedVariableDeclaration vd -> vd.declarators().forEach(
                d -> names.add(d.name()));
            case TypedAssignment a -> a.targets().forEach(t -> {
                if (t instanceof TypedDeclarationTarget dt) {
                    names.add(dt.name());
                }
            });
            default -> {
                // Only top-level declarations in the current block matter for
                // scope projection.
            }
        }
        return names;
    }

    private static Maybe<StaticLoopRewrite> tryRewriteStaticLoop(
        TypedWhileStatement ws,
        Map<String, TypedExpression> env,
        TypedProgram program
    ) {
        return extractCountedLoop(ws.condition(), ws.body(), env, program)
            .thenMaybe(loop -> simulateTripCount(loop.start(), loop.bound(),
                loop.comparison(), loop.step())
                .thenMaybe(tripCount -> buildStaticLoopRewrite(ws, env, program,
                    loop, tripCount)));
    }

    private static Maybe<StaticLoopRewrite> buildStaticLoopRewrite(
        TypedWhileStatement ws,
        Map<String, TypedExpression> env,
        TypedProgram program,
        CountedLoop loop,
        long tripCount
    ) {
        Map<String, TypedExpression> postEnv = new HashMap<>(env);
        Maybe<Long> finalValue = safeMultiply(loop.step(), tripCount)
            .thenMaybe(delta -> safeAdd(loop.start(), delta));
        if (!finalValue.isPresent()) {
            return Maybe.none();
        }

        if (tripCount == 0) {
            postEnv.put(loop.variable(), new TypedIntLiteral(loop.start(),
                Type.IntegerType, ws.line(), ws.column()));
            return Maybe.some(new StaticLoopRewrite(
                new TypedBlock(List.of(), Type.UNIT, ws.line(), ws.column()),
                postEnv));
        }

        if (loop.prefixStatements().isEmpty()) {
            if (!(finalValue instanceof Maybes.Some<Long>(Long value))) {
                return Maybe.none();
            }
            TypedAssignment summarized = new TypedAssignment(
                List.of(new TypedIdentifierTarget(loop.variable(),
                    Type.IntegerType, ws.line(), ws.column())),
                List.of(new TypedIntLiteral(value, Type.IntegerType,
                    ws.line(), ws.column())),
                Type.UNIT, ws.line(), ws.column());
            postEnv.put(loop.variable(), summarized.values().getFirst());
            return Maybe.some(new StaticLoopRewrite(summarized, postEnv));
        }

        Map<String, TypedExpression> iterEnv = new HashMap<>(env);
        List<TypedStatement> iterations = new ArrayList<>();
        for (long i = 0; i < tripCount; i++) {
            TypedStatement iterBody = simplifyStaticBoundLoopsStmt(ws.body(),
                iterEnv, program);
            iterations.add(asIterationBlock(iterBody));
        }
        postEnv.clear();
        postEnv.putAll(iterEnv);
        return Maybe.some(new StaticLoopRewrite(
            new TypedBlock(iterations, Type.UNIT, ws.line(), ws.column()),
            postEnv));
    }

    private static TypedStatement asIterationBlock(TypedStatement stmt) {
        if (stmt instanceof TypedBlock) {
            return stmt;
        }
        return new TypedBlock(List.of(stmt), stmt.resultType(), stmt.line(),
            stmt.column());
    }

    private static Maybe<CountedLoop> extractCountedLoop(
        TypedExpression condition,
        TypedStatement body, Map<String, TypedExpression> env,
        TypedProgram program) {
        return extractLoopCondition(condition, env, program)
            .thenMaybe(loopCondition -> {
                Map<String, TypedExpression> bodyEnv = new HashMap<>(env);
                bodyEnv.remove(loopCondition.variable());
                TypedStatement normalizedBody = simplifyStaticBoundLoopsStmt(
                    body, bodyEnv, program);
                return extractInductionUpdate(normalizedBody,
                    loopCondition.variable())
                    .then(update -> new CountedLoop(loopCondition.variable(),
                        loopCondition.start(), loopCondition.bound(),
                        loopCondition.comparison(), update.step(),
                        update.prefixStatements(), normalizedBody));
            });
    }

    private static Maybe<LoopCondition> extractLoopCondition(
        TypedExpression condition,
        Map<String, TypedExpression> env, TypedProgram program) {
        if (!(condition instanceof TypedComparisonOperation cmp)) {
            return Maybe.none();
        }

        if (cmp.left() instanceof TypedVariableIdentifier leftVar
            && env.get(leftVar.name()) instanceof TypedIntLiteral(
            long start, Type _, int _, int _)) {
            Map<String, TypedExpression> boundEnv = new HashMap<>(env);
            boundEnv.remove(leftVar.name());
            return maybeIntLiteral(rewriteAndFoldExpr(cmp.right(), boundEnv,
                program))
                .then(bound -> new LoopCondition(leftVar.name(), start, bound,
                    cmp.op()));
        }

        if (cmp.right() instanceof TypedVariableIdentifier rightVar
            && env.get(rightVar.name()) instanceof TypedIntLiteral(
            long start, Type _, int _, int _)) {
            Map<String, TypedExpression> boundEnv = new HashMap<>(env);
            boundEnv.remove(rightVar.name());
            return maybeIntLiteral(rewriteAndFoldExpr(cmp.left(), boundEnv,
                program))
                .then(bound -> new LoopCondition(rightVar.name(), start, bound,
                    swapComparison(cmp.op())));
        }

        return Maybe.none();
    }

    private static ComparisonOperationType swapComparison(
        ComparisonOperationType op) {
        return switch (op) {
            case LESS_THAN -> ComparisonOperationType.GREATER_THAN;
            case LESS_THAN_OR_EQUAL ->
                ComparisonOperationType.GREATER_THAN_OR_EQUAL;
            case GREATER_THAN -> ComparisonOperationType.LESS_THAN;
            case GREATER_THAN_OR_EQUAL ->
                ComparisonOperationType.LESS_THAN_OR_EQUAL;
            case EQUAL, NOT_EQUAL -> op;
        };
    }

    private static Maybe<InductionUpdate> extractInductionUpdate(
        TypedStatement body,
        String variable) {
        List<TypedStatement> stmts = body instanceof TypedBlock block
            ? block.statements()
            : List.of(body);
        if (stmts.isEmpty()) {
            return Maybe.none();
        }

        TypedStatement last = stmts.getLast();
        if (!(last instanceof TypedAssignment a)
            || a.targets().size() != 1
            || a.values().size() != 1
            || !(a.targets().getFirst() instanceof TypedIdentifierTarget id)
            || !id.name().equals(variable)) {
            return Maybe.none();
        }

        for (int i = 0; i < stmts.size() - 1; i++) {
            TypedStatement stmt = stmts.get(i);
            if (containsBreakOrReturn(stmt) || writesVariable(stmt, variable)) {
                return Maybe.none();
            }
        }

        return extractStep(a.values().getFirst(), variable)
            .onlyIf(step -> step != 0)
            .then(step -> new InductionUpdate(step,
                List.copyOf(stmts.subList(0, stmts.size() - 1))));
    }

    private static Maybe<Long> extractStep(TypedExpression expr,
        String variable) {
        if (!(expr instanceof TypedArithmeticBinaryOperation op)) {
            return Maybe.none();
        }
        if (op.left() instanceof TypedVariableIdentifier leftVar
            && leftVar.name().equals(variable)
            && op.right() instanceof TypedIntLiteral(long amount, Type _, int _,
            int _)) {
            return switch (op.op()) {
                case PLUS -> Maybe.some(amount);
                case MINUS -> Maybe.some(-amount);
                default -> Maybe.none();
            };
        }
        if (op.op() == ArithmeticBinaryOperationType.PLUS
            && op.left() instanceof TypedIntLiteral(long amount, Type _, int _,
            int _)
            && op.right() instanceof TypedVariableIdentifier rightVar
            && rightVar.name().equals(variable)) {
            return Maybe.some(amount);
        }
        return Maybe.none();
    }

    private static boolean containsBreakOrReturn(TypedStatement stmt) {
        return switch (stmt) {
            case TypedBreakStatement _, TypedReturnStatement _ -> true;
            case TypedBlock block -> block.statements().stream()
                .anyMatch(TypedASTOptimizer::containsBreakOrReturn);
            case TypedIfStatement is -> containsBreakOrReturn(is.body());
            case TypedIfElseStatement ies -> containsBreakOrReturn(ies.ifBody())
                || containsBreakOrReturn(ies.elseBody());
            case TypedWhileStatement ws -> containsBreakOrReturn(ws.body());
            default -> false;
        };
    }

    private static boolean writesVariable(TypedStatement stmt, String variable) {
        return switch (stmt) {
            case TypedVariableDeclaration vd -> vd.declarators().stream()
                .anyMatch(d -> d.name().equals(variable));
            case TypedAssignment a -> a.targets().stream().anyMatch(target ->
                switch (target) {
                    case TypedIdentifierTarget id -> id.name().equals(variable);
                    case TypedDeclarationTarget dt -> dt.name().equals(variable);
                    default -> false;
                });
            case TypedBlock block -> block.statements().stream()
                .anyMatch(s -> writesVariable(s, variable));
            case TypedIfStatement is -> writesVariable(is.body(), variable);
            case TypedIfElseStatement ies ->
                writesVariable(ies.ifBody(), variable)
                    || writesVariable(ies.elseBody(), variable);
            case TypedWhileStatement ws -> writesVariable(ws.body(), variable);
            default -> false;
        };
    }

    private static Maybe<Long> simulateTripCount(long start, long bound,
        ComparisonOperationType comparison, long step) {
        long current = start;
        long trips = 0;
        while (compareLoopValue(current, bound, comparison)) {
            if (trips >= MAX_STATIC_LOOP_TRIPS) {
                return Maybe.none();
            }
            Maybe<Long> next = safeAdd(current, step);
            if (!(next instanceof Maybes.Some<Long>(Long nextValue))) {
                return Maybe.none();
            }
            current = nextValue;
            trips++;
        }
        return Maybe.some(trips);
    }

    private static boolean compareLoopValue(long current, long bound,
        ComparisonOperationType comparison) {
        return switch (comparison) {
            case LESS_THAN -> current < bound;
            case LESS_THAN_OR_EQUAL -> current <= bound;
            case GREATER_THAN -> current > bound;
            case GREATER_THAN_OR_EQUAL -> current >= bound;
            case EQUAL -> current == bound;
            case NOT_EQUAL -> current != bound;
        };
    }

    private static Maybe<Long> maybeIntLiteral(TypedExpression expr) {
        return expr instanceof TypedIntLiteral(long value, Type _, int _, int _)
            ? Maybe.some(value)
            : Maybe.none();
    }

    private static Maybe<Long> safeAdd(long left, long right) {
        long result = left + right;
        return ((left ^ result) & (right ^ result)) < 0
            ? Maybe.none()
            : Maybe.some(result);
    }

    private static Maybe<Long> safeMultiply(long left, long right) {
        if (left == 0 || right == 0) {
            return Maybe.some(0L);
        }
        if ((left == Long.MIN_VALUE && right == -1)
            || (right == Long.MIN_VALUE && left == -1)) {
            return Maybe.none();
        }
        long result = left * right;
        return result / right != left
            ? Maybe.none()
            : Maybe.some(result);
    }

    private record LoopCondition(String variable, long start, long bound,
                                 ComparisonOperationType comparison) {}

    private record InductionUpdate(long step,
                                   List<TypedStatement> prefixStatements) {}

    private record CountedLoop(String variable, long start, long bound,
                               ComparisonOperationType comparison, long step,
                               List<TypedStatement> prefixStatements,
                               TypedStatement normalizedBody) {}

    private record StaticLoopRewrite(TypedStatement replacement,
                                     Map<String, TypedExpression> postEnv) {}

    public static TypedProgram eliminateUnreachableCode(TypedProgram program) {
        List<TypedASTNode> defs = program.defsAndStmts().stream()
            .map(node -> node instanceof TypedDefinition def
                ? eliminateUnreachableDef(def)
                : eliminateUnreachableStmt((TypedStatement) node))
            .toList();
        return new TypedProgram(defs, program.literals(), program.importedModules(),
            program.line(), program.column());
    }

    private static TypedDefinition eliminateUnreachableDef(
        TypedDefinition def) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes,
                TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> new TypedFunctionDefinition(name, params, retTypes,
                (TypedBlock) eliminateUnreachableStmt(body), isProcedure, line,
                column);
            case TypedGlobalVariableDeclaration _ -> def;
            case TypedRecordDefinition _ -> def;
        };
    }

    private static TypedStatement eliminateUnreachableStmt(
        TypedStatement stmt) {
        return switch (stmt) {
            case TypedBlock(
                List<TypedStatement> stmts, Type resultType, int line,
                int column
            ) -> {
                List<TypedStatement> cleaned = new java.util.ArrayList<>();
                for (TypedStatement s : stmts) {
                    TypedStatement cs = eliminateUnreachableStmt(s);
                    cleaned.add(cs);
                    if (cs.resultType() instanceof Type.VoidType) {
                        break; // everything after is unreachable
                    }
                }
                Type newResultType = cleaned.isEmpty() ? Type.UNIT
                    : cleaned.getLast().resultType();
                yield new TypedBlock(cleaned, newResultType, line, column);
            }
            case TypedIfStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> new TypedIfStatement(cond, eliminateUnreachableStmt(body),
                resultType, line,
                column);
            case TypedIfElseStatement(
                TypedExpression cond, TypedStatement ifBody,
                TypedStatement elseBody,
                Type resultType, int line, int column
            ) -> {
                TypedStatement cIf = eliminateUnreachableStmt(ifBody);
                TypedStatement cElse = eliminateUnreachableStmt(elseBody);
                yield new TypedIfElseStatement(cond, cIf, cElse, resultType,
                    line, column);
            }
            case TypedWhileStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> new TypedWhileStatement(cond, eliminateUnreachableStmt(body),
                resultType, line,
                column);
            case TypedVariableDeclaration _, TypedAssignment _,
                 TypedReturnStatement _,
                 TypedBreakStatement _, TypedProcedureCall _ -> stmt;
        };
    }

    public static TypedProgram simplifyControlFlow(TypedProgram program) {
        List<TypedASTNode> defs = program.defsAndStmts().stream()
            .map(node -> node instanceof TypedDefinition def
                ? simplifyControlFlowDef(def)
                : simplifyControlFlowStmt((TypedStatement) node))
            .toList();
        return new TypedProgram(defs, program.literals(), program.importedModules(),
            program.line(), program.column());
    }

    private static TypedDefinition simplifyControlFlowDef(TypedDefinition def) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes,
                TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> new TypedFunctionDefinition(name, params, retTypes,
                (TypedBlock) simplifyControlFlowStmt(body), isProcedure, line,
                column);
            case TypedGlobalVariableDeclaration _ -> def;
            case TypedRecordDefinition _ -> def;
        };
    }

    private static TypedStatement simplifyControlFlowStmt(TypedStatement stmt) {
        return switch (stmt) {
            case TypedBlock(
                List<TypedStatement> stmts, Type resultType, int line,
                int column
            ) -> new TypedBlock(
                stmts.stream().map(TypedASTOptimizer::simplifyControlFlowStmt)
                    .toList(),
                resultType, line, column);
            case TypedIfStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> {
                if (cond instanceof TypedBoolLiteral(
                    boolean v, Type _, int _, int _
                )) {
                    if (v) {
                        // if (true) body → body
                        yield simplifyControlFlowStmt(body);
                    } else {
                        // if (false) body → empty block
                        yield new TypedBlock(List.of(), Type.UNIT, line,
                            column);
                    }
                }
                yield new TypedIfStatement(cond, simplifyControlFlowStmt(body),
                    resultType, line,
                    column);
            }
            case TypedIfElseStatement(
                TypedExpression cond, TypedStatement ifBody,
                TypedStatement elseBody,
                Type resultType, int line, int column
            ) -> {
                if (cond instanceof TypedBoolLiteral(
                    boolean v, Type _, int _, int _
                )) {
                    if (v) {
                        // if (true) A else B → A
                        yield simplifyControlFlowStmt(ifBody);
                    } else {
                        // if (false) A else B → B
                        yield simplifyControlFlowStmt(elseBody);
                    }
                }
                yield new TypedIfElseStatement(cond,
                    simplifyControlFlowStmt(ifBody),
                    simplifyControlFlowStmt(elseBody), resultType, line,
                    column);
            }
            case TypedWhileStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> {
                if (cond instanceof TypedBoolLiteral(
                    boolean v, Type _, int _, int _
                ) && !v) {
                    // while (false) body → empty block
                    yield new TypedBlock(List.of(), Type.UNIT, line, column);
                }
                yield new TypedWhileStatement(cond,
                    simplifyControlFlowStmt(body), resultType, line,
                    column);
            }
            case TypedVariableDeclaration _, TypedAssignment _,
                 TypedReturnStatement _,
                 TypedBreakStatement _, TypedProcedureCall _ -> stmt;
        };
    }

    // =========================================================================
    // Weak function inliner
    // =========================================================================

    /// Conservatively inlines small, infrequently-called, non-recursive
    /// function and procedure calls. Only rewrites a few simple call-site
    /// shapes (procedure calls, single-target assignments, single-declarator
    /// var-decls, tail-position returns); other call sites are left alone for
    /// the IR-level inliner to pick up.
    public static TypedProgram inlineFunctions(TypedProgram program) {
        Map<String, TypedFunctionDefinition> defs = indexFunctionDefs(program);
        Set<String> recursive = findRecursive(defs);
        Map<String, Integer> counts = countCallSites(program);

        Set<String> eligible = new HashSet<>();
        for (var entry : defs.entrySet()) {
            if (isInlinable(entry.getValue(), recursive, counts)) {
                eligible.add(entry.getKey());
            }
        }

        InlineCtx ctx = new InlineCtx(defs, eligible, new int[]{0});

        List<TypedASTNode> rewritten = program.defsAndStmts().stream()
            .map(n -> n instanceof TypedDefinition d
                ? (TypedASTNode) inlineDef(d, ctx)
                : (TypedASTNode) inlineStmt((TypedStatement) n, ctx))
            .toList();
        return new TypedProgram(rewritten, program.literals(),
            program.importedModules(), program.line(), program.column());
    }

    private record InlineCtx(
        Map<String, TypedFunctionDefinition> defs,
        Set<String> eligible,
        int[] counter
    ) {

    }

    private static Map<String, TypedFunctionDefinition> indexFunctionDefs(
        TypedProgram program) {
        Map<String, TypedFunctionDefinition> out = new HashMap<>();
        for (TypedDefinition d : program.definitions()) {
            if (d instanceof TypedFunctionDefinition f) {
                out.put(f.name(), f);
            }
        }
        return out;
    }

    private static Set<String> findRecursive(
        Map<String, TypedFunctionDefinition> defs) {
        Map<String, Set<String>> graph = new HashMap<>();
        for (var e : defs.entrySet()) {
            Set<String> callees = new HashSet<>();
            collectCallees(e.getValue().body(), callees);
            // Only edges to known functions are interesting for cycles.
            callees.retainAll(defs.keySet());
            graph.put(e.getKey(), callees);
        }
        Set<String> recursive = new HashSet<>();
        for (String name : defs.keySet()) {
            if (canReach(graph, name, name)) {
                recursive.add(name);
            }
        }
        return recursive;
    }

    private static boolean canReach(Map<String, Set<String>> graph,
        String from, String target) {
        Set<String> visited = new HashSet<>();
        Deque<String> stack = new ArrayDeque<>(
            graph.getOrDefault(from, Set.of()));
        while (!stack.isEmpty()) {
            String cur = stack.pop();
            if (cur.equals(target)) {
                return true;
            }
            if (!visited.add(cur)) {
                continue;
            }
            stack.addAll(graph.getOrDefault(cur, Set.of()));
        }
        return false;
    }

    private static void collectCallees(TypedASTNode node, Set<String> out) {
        switch (node) {
            case TypedFunctionCall fc -> {
                out.add(fc.name());
                for (var a : fc.arguments()) {
                    collectCallees(a, out);
                }
            }
            case TypedProcedureCall pc -> {
                out.add(pc.name());
                for (var a : pc.arguments()) {
                    collectCallees(a, out);
                }
            }
            case TypedBlock b -> {
                for (var s : b.statements()) {
                    collectCallees(s, out);
                }
            }
            case TypedIfStatement is -> {
                collectCallees(is.condition(), out);
                collectCallees(is.body(), out);
            }
            case TypedIfElseStatement ies -> {
                collectCallees(ies.condition(), out);
                collectCallees(ies.ifBody(), out);
                collectCallees(ies.elseBody(), out);
            }
            case TypedWhileStatement ws -> {
                collectCallees(ws.condition(), out);
                collectCallees(ws.body(), out);
            }
            case TypedReturnStatement rs -> {
                for (var v : rs.values()) {
                    collectCallees(v, out);
                }
            }
            case TypedAssignment a -> {
                for (var t : a.targets()) {
                    collectCallees(t, out);
                }
                for (var v : a.values()) {
                    collectCallees(v, out);
                }
            }
            case TypedVariableDeclaration vd -> {
                vd.initializer().thenDo(e -> collectCallees(e, out));
            }
            case TypedArithmeticBinaryOperation op -> {
                collectCallees(op.left(), out);
                collectCallees(op.right(), out);
            }
            case TypedBooleanBinaryOperation op -> {
                collectCallees(op.left(), out);
                collectCallees(op.right(), out);
            }
            case TypedComparisonOperation op -> {
                collectCallees(op.left(), out);
                collectCallees(op.right(), out);
            }
            case TypedArithmeticUnaryOperation op ->
                collectCallees(op.operand(), out);
            case TypedBooleanUnaryOperation op ->
                collectCallees(op.operand(), out);
            case TypedArrayLiteral al -> {
                for (var e : al.elements()) {
                    collectCallees(e, out);
                }
            }
            case TypedArrayAccess aa -> {
                collectCallees(aa.array(), out);
                collectCallees(aa.index(), out);
            }
            case TypedArrayAccessTarget aat -> {
                collectCallees(aat.array(), out);
                collectCallees(aat.index(), out);
            }
            case TypedFieldAccess fa -> collectCallees(fa.object(), out);
            case TypedFieldAccessTarget fat -> collectCallees(fat.object(), out);
            case TypedLengthExpression le -> collectCallees(le.array(), out);
            default -> {
                // Literals, variable refs, breaks, etc. — no calls inside.
            }
        }
    }

    private static Map<String, Integer> countCallSites(TypedProgram program) {
        Map<String, Integer> counts = new HashMap<>();
        for (var n : program.defsAndStmts()) {
            tallyCallSites(n, counts);
        }
        return counts;
    }

    private static void tallyCallSites(TypedASTNode node,
        Map<String, Integer> counts) {
        if (node instanceof TypedFunctionCall fc) {
            counts.merge(fc.name(), 1, Integer::sum);
        }
        if (node instanceof TypedProcedureCall pc) {
            counts.merge(pc.name(), 1, Integer::sum);
        }
        switch (node) {
            case TypedFunctionDefinition fd -> tallyCallSites(fd.body(), counts);
            case TypedGlobalVariableDeclaration g ->
                g.initializer().thenDo(e -> tallyCallSites(e, counts));
            case TypedBlock b -> {
                for (var s : b.statements()) {
                    tallyCallSites(s, counts);
                }
            }
            case TypedIfStatement is -> {
                tallyCallSites(is.condition(), counts);
                tallyCallSites(is.body(), counts);
            }
            case TypedIfElseStatement ies -> {
                tallyCallSites(ies.condition(), counts);
                tallyCallSites(ies.ifBody(), counts);
                tallyCallSites(ies.elseBody(), counts);
            }
            case TypedWhileStatement ws -> {
                tallyCallSites(ws.condition(), counts);
                tallyCallSites(ws.body(), counts);
            }
            case TypedReturnStatement rs -> {
                for (var v : rs.values()) {
                    tallyCallSites(v, counts);
                }
            }
            case TypedAssignment a -> {
                for (var t : a.targets()) {
                    tallyCallSites(t, counts);
                }
                for (var v : a.values()) {
                    tallyCallSites(v, counts);
                }
            }
            case TypedVariableDeclaration vd ->
                vd.initializer().thenDo(e -> tallyCallSites(e, counts));
            case TypedProcedureCall pc -> {
                for (var a : pc.arguments()) {
                    tallyCallSites(a, counts);
                }
            }
            case TypedFunctionCall fc -> {
                for (var a : fc.arguments()) {
                    tallyCallSites(a, counts);
                }
            }
            case TypedArithmeticBinaryOperation op -> {
                tallyCallSites(op.left(), counts);
                tallyCallSites(op.right(), counts);
            }
            case TypedBooleanBinaryOperation op -> {
                tallyCallSites(op.left(), counts);
                tallyCallSites(op.right(), counts);
            }
            case TypedComparisonOperation op -> {
                tallyCallSites(op.left(), counts);
                tallyCallSites(op.right(), counts);
            }
            case TypedArithmeticUnaryOperation op ->
                tallyCallSites(op.operand(), counts);
            case TypedBooleanUnaryOperation op ->
                tallyCallSites(op.operand(), counts);
            case TypedArrayLiteral al -> {
                for (var e : al.elements()) {
                    tallyCallSites(e, counts);
                }
            }
            case TypedArrayAccess aa -> {
                tallyCallSites(aa.array(), counts);
                tallyCallSites(aa.index(), counts);
            }
            case TypedArrayAccessTarget aat -> {
                tallyCallSites(aat.array(), counts);
                tallyCallSites(aat.index(), counts);
            }
            case TypedFieldAccess fa -> tallyCallSites(fa.object(), counts);
            case TypedFieldAccessTarget fat -> tallyCallSites(fat.object(), counts);
            case TypedLengthExpression le -> tallyCallSites(le.array(), counts);
            default -> {
                // Leaves: literals, variable refs, breaks, records, params.
            }
        }
    }

    private static boolean isInlinable(TypedFunctionDefinition def,
        Set<String> recursive, Map<String, Integer> counts) {
        if (def.name().equals(MAIN_ABI_NAME)) {
            return false;
        }
        if (recursive.contains(def.name())) {
            return false;
        }
        if (counts.getOrDefault(def.name(), 0) > MAX_CALL_SITES) {
            return false;
        }
        // C3: leaf functions (no outgoing calls) get a larger node budget.
        int budget = isLeafFunction(def) ? MAX_INLINE_NODES_LEAF : MAX_INLINE_NODES;
        if (countNodes(def.body()) > budget) {
            return false;
        }
        if (def.isProcedure()) {
            return !hasReturnAnywhere(def.body());
        }
        // C2: multi-return functions are now eligible; the call-site handlers
        // in inlineStmt decide per-shape whether to actually expand them.
        return hasOnlyTrailingReturn(def.body());
    }

    /// Returns true when [def]'s body makes no function or procedure calls.
    /// Leaf functions carry no risk of call-tree explosion when inlined, so
    /// they qualify for the larger [MAX_INLINE_NODES_LEAF] budget.
    private static boolean isLeafFunction(TypedFunctionDefinition def) {
        Set<String> callees = new HashSet<>();
        collectCallees(def.body(), callees);
        return callees.isEmpty();
    }

    private static int countNodes(TypedASTNode node) {
        int[] c = {0};
        countNodesHelper(node, c);
        return c[0];
    }

    private static void countNodesHelper(TypedASTNode node, int[] c) {
        c[0]++;
        switch (node) {
            case TypedBlock b -> {
                for (var s : b.statements()) {
                    countNodesHelper(s, c);
                }
            }
            case TypedIfStatement is -> {
                countNodesHelper(is.condition(), c);
                countNodesHelper(is.body(), c);
            }
            case TypedIfElseStatement ies -> {
                countNodesHelper(ies.condition(), c);
                countNodesHelper(ies.ifBody(), c);
                countNodesHelper(ies.elseBody(), c);
            }
            case TypedWhileStatement ws -> {
                countNodesHelper(ws.condition(), c);
                countNodesHelper(ws.body(), c);
            }
            case TypedReturnStatement rs -> {
                for (var v : rs.values()) {
                    countNodesHelper(v, c);
                }
            }
            case TypedAssignment a -> {
                for (var t : a.targets()) {
                    countNodesHelper(t, c);
                }
                for (var v : a.values()) {
                    countNodesHelper(v, c);
                }
            }
            case TypedVariableDeclaration vd -> {
                for (var d : vd.declarators()) {
                    countNodesHelper(d, c);
                }
                vd.initializer().thenDo(e -> countNodesHelper(e, c));
            }
            case TypedProcedureCall pc -> {
                for (var a : pc.arguments()) {
                    countNodesHelper(a, c);
                }
            }
            case TypedFunctionCall fc -> {
                for (var a : fc.arguments()) {
                    countNodesHelper(a, c);
                }
            }
            case TypedArithmeticBinaryOperation op -> {
                countNodesHelper(op.left(), c);
                countNodesHelper(op.right(), c);
            }
            case TypedBooleanBinaryOperation op -> {
                countNodesHelper(op.left(), c);
                countNodesHelper(op.right(), c);
            }
            case TypedComparisonOperation op -> {
                countNodesHelper(op.left(), c);
                countNodesHelper(op.right(), c);
            }
            case TypedArithmeticUnaryOperation op ->
                countNodesHelper(op.operand(), c);
            case TypedBooleanUnaryOperation op ->
                countNodesHelper(op.operand(), c);
            case TypedArrayLiteral al -> {
                for (var e : al.elements()) {
                    countNodesHelper(e, c);
                }
            }
            case TypedArrayAccess aa -> {
                countNodesHelper(aa.array(), c);
                countNodesHelper(aa.index(), c);
            }
            case TypedArrayAccessTarget aat -> {
                countNodesHelper(aat.array(), c);
                countNodesHelper(aat.index(), c);
            }
            case TypedFieldAccess fa -> countNodesHelper(fa.object(), c);
            case TypedFieldAccessTarget fat -> countNodesHelper(fat.object(), c);
            case TypedLengthExpression le -> countNodesHelper(le.array(), c);
            default -> {
                // Leaves contribute the +1 above.
            }
        }
    }

    private static boolean hasReturnAnywhere(TypedStatement stmt) {
        return switch (stmt) {
            case TypedReturnStatement _ -> true;
            case TypedBlock b -> b.statements().stream()
                .anyMatch(TypedASTOptimizer::hasReturnAnywhere);
            case TypedIfStatement is -> hasReturnAnywhere(is.body());
            case TypedIfElseStatement ies ->
                hasReturnAnywhere(ies.ifBody()) || hasReturnAnywhere(
                    ies.elseBody());
            case TypedWhileStatement ws -> hasReturnAnywhere(ws.body());
            default -> false;
        };
    }

    private static boolean hasOnlyTrailingReturn(TypedBlock body) {
        if (body.statements().isEmpty()) {
            return false;
        }
        int lastIdx = body.statements().size() - 1;
        if (!(body.statements().get(lastIdx) instanceof TypedReturnStatement)) {
            return false;
        }
        for (int i = 0; i < lastIdx; i++) {
            if (hasReturnAnywhere(body.statements().get(i))) {
                return false;
            }
        }
        return true;
    }

    private static TypedDefinition inlineDef(TypedDefinition def,
        InlineCtx ctx) {
        return switch (def) {
            case TypedFunctionDefinition fd -> new TypedFunctionDefinition(
                fd.name(), fd.parameters(), fd.returnTypes(),
                (TypedBlock) inlineStmt(fd.body(), ctx),
                fd.isProcedure(), fd.line(), fd.column());
            case TypedGlobalVariableDeclaration g ->
                new TypedGlobalVariableDeclaration(g.name(), g.type(),
                    g.initializer().then(e -> inlineExpr(e, ctx)),
                    g.line(), g.column());
            case TypedRecordDefinition _ -> def;
        };
    }

    private static TypedStatement inlineStmt(TypedStatement stmt,
        InlineCtx ctx) {
        return switch (stmt) {
            case TypedProcedureCall pc -> {
                if (ctx.eligible().contains(pc.name())) {
                    TypedFunctionDefinition callee = ctx.defs().get(pc.name());
                    yield instantiateBody(callee,
                        pc.arguments().stream()
                            .map(a -> inlineExpr(a, ctx)).toList(),
                        ctx, Maybe.none(), Maybe.none(), false,
                        pc.line(), pc.column());
                }
                yield new TypedProcedureCall(pc.name(),
                    pc.arguments().stream().map(a -> inlineExpr(a, ctx))
                        .toList(),
                    pc.resultType(), pc.line(), pc.column());
            }
            case TypedAssignment a -> {
                // All inlinable assignment shapes require the RHS to be a
                // single function call to an eligible callee.
                if (a.values().size() == 1
                    && a.values().get(0) instanceof TypedFunctionCall fc
                    && ctx.eligible().contains(fc.name())) {
                    TypedFunctionDefinition callee = ctx.defs().get(fc.name());
                    List<TypedExpression> inlinedArgs =
                        fc.arguments().stream()
                            .map(x -> inlineExpr(x, ctx)).toList();

                    // Single-target single-return: existing path.
                    if (a.targets().size() == 1
                        && a.targets().get(0) instanceof TypedIdentifierTarget
                        && callee.returnTypes().size() == 1) {
                        yield instantiateBody(callee, inlinedArgs, ctx,
                            Maybe.some(a.targets().get(0)), Maybe.none(),
                            false, a.line(), a.column());
                    }

                    // C2: multi-target multi-return path. Only fire when every
                    // target is a simple identifier or underscore (no side
                    // effects in target evaluation, safe to reorder).
                    if (callee.returnTypes().size() > 1
                        && callee.returnTypes().size() == a.targets().size()
                        && a.targets().stream().allMatch(
                            t -> t instanceof TypedIdentifierTarget
                                || t instanceof TypedUnderscoreTarget)) {
                        yield instantiateBodyMultiReturn(callee, inlinedArgs,
                            ctx, a.targets(), a.line(), a.column());
                    }
                }
                yield new TypedAssignment(
                    a.targets().stream().map(t -> inlineTarget(t, ctx))
                        .toList(),
                    a.values().stream().map(v -> inlineExpr(v, ctx)).toList(),
                    a.resultType(), a.line(), a.column());
            }
            case TypedVariableDeclaration vd -> {
                // Var-decl-shape inlining is intentionally NOT supported: the
                // inlined body would have to declare the new variable inside
                // a fresh block, hiding it from subsequent caller statements.
                yield new TypedVariableDeclaration(vd.declarators(),
                    vd.initializer().then(e -> inlineExpr(e, ctx)),
                    vd.resultType(), vd.line(), vd.column());
            }
            case TypedReturnStatement rs -> {
                if (rs.values().size() == 1
                    && rs.values().get(0) instanceof TypedFunctionCall fc
                    && ctx.eligible().contains(fc.name())) {
                    TypedFunctionDefinition callee = ctx.defs().get(fc.name());
                    if (callee.returnTypes().size() == 1) {
                        yield instantiateBody(callee,
                            fc.arguments().stream()
                                .map(x -> inlineExpr(x, ctx)).toList(),
                            ctx, Maybe.none(), Maybe.none(), true,
                            rs.line(), rs.column());
                    }
                }
                yield new TypedReturnStatement(
                    rs.values().stream().map(v -> inlineExpr(v, ctx)).toList(),
                    rs.resultType(), rs.line(), rs.column());
            }
            case TypedBlock b -> new TypedBlock(
                b.statements().stream().map(s -> inlineStmt(s, ctx)).toList(),
                b.resultType(), b.line(), b.column());
            case TypedIfStatement is -> new TypedIfStatement(
                inlineExpr(is.condition(), ctx),
                inlineStmt(is.body(), ctx),
                is.resultType(), is.line(), is.column());
            case TypedIfElseStatement ies -> new TypedIfElseStatement(
                inlineExpr(ies.condition(), ctx),
                inlineStmt(ies.ifBody(), ctx),
                inlineStmt(ies.elseBody(), ctx),
                ies.resultType(), ies.line(), ies.column());
            case TypedWhileStatement ws -> new TypedWhileStatement(
                inlineExpr(ws.condition(), ctx),
                inlineStmt(ws.body(), ctx),
                ws.resultType(), ws.line(), ws.column());
            case TypedBreakStatement _ -> stmt;
        };
    }

    private static TypedAssignmentTarget inlineTarget(
        TypedAssignmentTarget t, InlineCtx ctx) {
        return switch (t) {
            case TypedArrayAccessTarget aat -> new TypedArrayAccessTarget(
                inlineExpr(aat.array(), ctx), inlineExpr(aat.index(), ctx),
                aat.type(), aat.line(), aat.column());
            case TypedFieldAccessTarget fat -> new TypedFieldAccessTarget(
                inlineExpr(fat.object(), ctx), fat.field(), fat.type(),
                fat.line(), fat.column());
            case TypedIdentifierTarget _, TypedUnderscoreTarget _,
                 TypedDeclarationTarget _ -> t;
        };
    }

    private static TypedExpression inlineExpr(TypedExpression expr,
        InlineCtx ctx) {
        return switch (expr) {
            case TypedFunctionCall fc -> new TypedFunctionCall(fc.name(),
                fc.arguments().stream().map(a -> inlineExpr(a, ctx)).toList(),
                fc.type(), fc.line(), fc.column());
            case TypedArithmeticBinaryOperation op ->
                new TypedArithmeticBinaryOperation(
                    inlineExpr(op.left(), ctx), op.op(),
                    inlineExpr(op.right(), ctx),
                    op.type(), op.line(), op.column());
            case TypedBooleanBinaryOperation op ->
                new TypedBooleanBinaryOperation(
                    inlineExpr(op.left(), ctx), op.op(),
                    inlineExpr(op.right(), ctx),
                    op.type(), op.line(), op.column());
            case TypedComparisonOperation op -> new TypedComparisonOperation(
                inlineExpr(op.left(), ctx), op.op(),
                inlineExpr(op.right(), ctx),
                op.type(), op.line(), op.column());
            case TypedArithmeticUnaryOperation op ->
                new TypedArithmeticUnaryOperation(op.op(),
                    inlineExpr(op.operand(), ctx),
                    op.type(), op.line(), op.column());
            case TypedBooleanUnaryOperation op ->
                new TypedBooleanUnaryOperation(op.op(),
                    inlineExpr(op.operand(), ctx),
                    op.type(), op.line(), op.column());
            case TypedArrayLiteral al -> new TypedArrayLiteral(
                al.elements().stream().map(e -> inlineExpr(e, ctx)).toList(),
                al.type(), al.id(), al.line(), al.column());
            case TypedArrayAccess aa -> new TypedArrayAccess(
                inlineExpr(aa.array(), ctx), inlineExpr(aa.index(), ctx),
                aa.type(), aa.line(), aa.column());
            case TypedFieldAccess fa -> new TypedFieldAccess(
                inlineExpr(fa.object(), ctx), fa.field(), fa.type(),
                fa.line(), fa.column());
            case TypedLengthExpression le -> new TypedLengthExpression(
                inlineExpr(le.array(), ctx), le.type(), le.line(), le.column());
            default -> expr;
        };
    }

    /// Builds a TypedBlock representing the inlined body of [callee] at one
    /// call site. [args] are the (already-inlined) caller-side argument
    /// expressions, evaluated in order via fresh per-parameter VarDecls. One of
    /// the three finalizer modes is chosen by passing [assignTarget],
    /// [declTarget], or setting [isTailReturn].
    private static TypedBlock instantiateBody(
        TypedFunctionDefinition callee,
        List<TypedExpression> args,
        InlineCtx ctx,
        Maybe<TypedAssignmentTarget> assignTarget,
        Maybe<TypedVariableDeclarator> declTarget,
        boolean isTailReturn,
        int line, int column) {

        int instId = ctx.counter()[0]++;
        String suffix = INLINE_SUFFIX + instId;

        Map<String, String> rename = new HashMap<>();
        for (TypedParameter p : callee.parameters()) {
            rename.put(p.name(), p.name() + suffix);
        }
        collectAndFreshenDeclarators(callee.body(), suffix, rename);

        List<TypedStatement> result = new ArrayList<>();

        // Param-binding declarations (evaluation order matches the call's).
        for (int i = 0; i < callee.parameters().size(); i++) {
            TypedParameter p = callee.parameters().get(i);
            TypedExpression argExpr = args.get(i);
            var decl = new TypedVariableDeclarator(rename.get(p.name()),
                p.type(), p.line(), p.column());
            result.add(new TypedVariableDeclaration(List.of(decl),
                Maybe.some(argExpr), Type.UNIT, p.line(), p.column()));
        }

        // Body statements with the trailing return rewritten as the finalizer.
        List<TypedStatement> bodyStmts = callee.body().statements();
        for (int i = 0; i < bodyStmts.size(); i++) {
            TypedStatement s = bodyStmts.get(i);
            boolean isLast = (i == bodyStmts.size() - 1);
            if (isLast && !callee.isProcedure()
                && s instanceof TypedReturnStatement r
                && r.values().size() == 1) {
                TypedExpression retExpr = renameExpr(r.values().get(0),
                    rename);
                if (isTailReturn) {
                    result.add(new TypedReturnStatement(List.of(retExpr),
                        Type.VOID, r.line(), r.column()));
                } else if (assignTarget instanceof Maybes.Some<TypedAssignmentTarget>(
                    TypedAssignmentTarget at)) {
                    result.add(new TypedAssignment(List.of(at),
                        List.of(retExpr), Type.UNIT, r.line(), r.column()));
                } else if (declTarget instanceof Maybes.Some<TypedVariableDeclarator>(
                    TypedVariableDeclarator dt)) {
                    result.add(new TypedVariableDeclaration(List.of(dt),
                        Maybe.some(retExpr), Type.UNIT, r.line(), r.column()));
                }
            } else {
                result.add(renameStmt(s, rename));
            }
        }

        Type blockResult = isTailReturn ? Type.VOID : Type.UNIT;
        return new TypedBlock(result, blockResult, line, column);
    }

    /// C2: Inlines a multi-return [callee] at a multi-target assignment call
    /// site. [assignTargets] are the LHS targets (all must be simple
    /// identifiers or wildcards — no side-effecting target expressions). The
    /// trailing `return v1, v2, ...` in [callee] is rewritten as a parallel
    /// assignment `t1, t2, ... = v1_renamed, v2_renamed, ...`.
    private static TypedBlock instantiateBodyMultiReturn(
        TypedFunctionDefinition callee,
        List<TypedExpression> args,
        InlineCtx ctx,
        List<TypedAssignmentTarget> assignTargets,
        int line, int column) {

        int instId = ctx.counter()[0]++;
        String suffix = INLINE_SUFFIX + instId;

        Map<String, String> rename = new HashMap<>();
        for (TypedParameter p : callee.parameters()) {
            rename.put(p.name(), p.name() + suffix);
        }
        collectAndFreshenDeclarators(callee.body(), suffix, rename);

        List<TypedStatement> result = new ArrayList<>();

        // Param-binding declarations — same discipline as instantiateBody.
        for (int i = 0; i < callee.parameters().size(); i++) {
            TypedParameter p = callee.parameters().get(i);
            var decl = new TypedVariableDeclarator(rename.get(p.name()),
                p.type(), p.line(), p.column());
            result.add(new TypedVariableDeclaration(List.of(decl),
                Maybe.some(args.get(i)), Type.UNIT, p.line(), p.column()));
        }

        // Body statements: trailing multi-return → parallel assignment.
        List<TypedStatement> bodyStmts = callee.body().statements();
        for (int i = 0; i < bodyStmts.size(); i++) {
            TypedStatement s = bodyStmts.get(i);
            boolean isLast = (i == bodyStmts.size() - 1);
            if (isLast && s instanceof TypedReturnStatement r
                && r.values().size() == assignTargets.size()) {
                List<TypedExpression> retExprs = r.values().stream()
                    .map(v -> renameExpr(v, rename))
                    .toList();
                result.add(new TypedAssignment(assignTargets, retExprs,
                    Type.UNIT, r.line(), r.column()));
            } else {
                result.add(renameStmt(s, rename));
            }
        }

        return new TypedBlock(result, Type.UNIT, line, column);
    }

    private static void collectAndFreshenDeclarators(TypedASTNode node,
        String suffix, Map<String, String> rename) {
        switch (node) {
            case TypedVariableDeclaration vd -> {
                for (var d : vd.declarators()) {
                    rename.put(d.name(), d.name() + suffix);
                }
                vd.initializer().thenDo(
                    e -> collectAndFreshenDeclarators(e, suffix, rename));
            }
            case TypedAssignment a -> {
                for (var t : a.targets()) {
                    if (t instanceof TypedDeclarationTarget dt) {
                        rename.put(dt.name(), dt.name() + suffix);
                    }
                }
            }
            case TypedBlock b -> {
                for (var s : b.statements()) {
                    collectAndFreshenDeclarators(s, suffix, rename);
                }
            }
            case TypedIfStatement is ->
                collectAndFreshenDeclarators(is.body(), suffix, rename);
            case TypedIfElseStatement ies -> {
                collectAndFreshenDeclarators(ies.ifBody(), suffix, rename);
                collectAndFreshenDeclarators(ies.elseBody(), suffix, rename);
            }
            case TypedWhileStatement ws ->
                collectAndFreshenDeclarators(ws.body(), suffix, rename);
            default -> {
                // Other statements / expressions don't introduce declarators.
            }
        }
    }

    private static TypedStatement renameStmt(TypedStatement stmt,
        Map<String, String> rename) {
        return switch (stmt) {
            case TypedBlock b -> new TypedBlock(
                b.statements().stream().map(s -> renameStmt(s, rename))
                    .toList(),
                b.resultType(), b.line(), b.column());
            case TypedVariableDeclaration vd -> new TypedVariableDeclaration(
                vd.declarators().stream()
                    .map(d -> new TypedVariableDeclarator(
                        rename.getOrDefault(d.name(), d.name()),
                        d.type(), d.line(), d.column()))
                    .toList(),
                vd.initializer().then(e -> renameExpr(e, rename)),
                vd.resultType(), vd.line(), vd.column());
            case TypedAssignment a -> new TypedAssignment(
                a.targets().stream().map(t -> renameTarget(t, rename))
                    .toList(),
                a.values().stream().map(v -> renameExpr(v, rename)).toList(),
                a.resultType(), a.line(), a.column());
            case TypedIfStatement is -> new TypedIfStatement(
                renameExpr(is.condition(), rename),
                renameStmt(is.body(), rename),
                is.resultType(), is.line(), is.column());
            case TypedIfElseStatement ies -> new TypedIfElseStatement(
                renameExpr(ies.condition(), rename),
                renameStmt(ies.ifBody(), rename),
                renameStmt(ies.elseBody(), rename),
                ies.resultType(), ies.line(), ies.column());
            case TypedWhileStatement ws -> new TypedWhileStatement(
                renameExpr(ws.condition(), rename),
                renameStmt(ws.body(), rename),
                ws.resultType(), ws.line(), ws.column());
            case TypedReturnStatement rs -> new TypedReturnStatement(
                rs.values().stream().map(v -> renameExpr(v, rename)).toList(),
                rs.resultType(), rs.line(), rs.column());
            case TypedProcedureCall pc -> new TypedProcedureCall(pc.name(),
                pc.arguments().stream().map(a -> renameExpr(a, rename))
                    .toList(),
                pc.resultType(), pc.line(), pc.column());
            case TypedBreakStatement _ -> stmt;
        };
    }

    private static TypedAssignmentTarget renameTarget(
        TypedAssignmentTarget t, Map<String, String> rename) {
        return switch (t) {
            case TypedIdentifierTarget id -> new TypedIdentifierTarget(
                rename.getOrDefault(id.name(), id.name()),
                id.type(), id.line(), id.column());
            case TypedDeclarationTarget dt -> new TypedDeclarationTarget(
                rename.getOrDefault(dt.name(), dt.name()),
                dt.type(), dt.line(), dt.column());
            case TypedArrayAccessTarget aat -> new TypedArrayAccessTarget(
                renameExpr(aat.array(), rename),
                renameExpr(aat.index(), rename),
                aat.type(), aat.line(), aat.column());
            case TypedFieldAccessTarget fat -> new TypedFieldAccessTarget(
                renameExpr(fat.object(), rename), fat.field(), fat.type(),
                fat.line(), fat.column());
            case TypedUnderscoreTarget _ -> t;
        };
    }

    private static TypedExpression renameExpr(TypedExpression expr,
        Map<String, String> rename) {
        return switch (expr) {
            case TypedVariableIdentifier v -> new TypedVariableIdentifier(
                rename.getOrDefault(v.name(), v.name()),
                v.type(), v.line(), v.column());
            case TypedFunctionCall fc -> new TypedFunctionCall(fc.name(),
                fc.arguments().stream().map(a -> renameExpr(a, rename))
                    .toList(),
                fc.type(), fc.line(), fc.column());
            case TypedArithmeticBinaryOperation op ->
                new TypedArithmeticBinaryOperation(
                    renameExpr(op.left(), rename), op.op(),
                    renameExpr(op.right(), rename),
                    op.type(), op.line(), op.column());
            case TypedBooleanBinaryOperation op ->
                new TypedBooleanBinaryOperation(
                    renameExpr(op.left(), rename), op.op(),
                    renameExpr(op.right(), rename),
                    op.type(), op.line(), op.column());
            case TypedComparisonOperation op -> new TypedComparisonOperation(
                renameExpr(op.left(), rename), op.op(),
                renameExpr(op.right(), rename),
                op.type(), op.line(), op.column());
            case TypedArithmeticUnaryOperation op ->
                new TypedArithmeticUnaryOperation(op.op(),
                    renameExpr(op.operand(), rename),
                    op.type(), op.line(), op.column());
            case TypedBooleanUnaryOperation op ->
                new TypedBooleanUnaryOperation(op.op(),
                    renameExpr(op.operand(), rename),
                    op.type(), op.line(), op.column());
            case TypedArrayLiteral al -> new TypedArrayLiteral(
                al.elements().stream().map(e -> renameExpr(e, rename))
                    .toList(),
                al.type(), al.id(), al.line(), al.column());
            case TypedArrayAccess aa -> new TypedArrayAccess(
                renameExpr(aa.array(), rename),
                renameExpr(aa.index(), rename),
                aa.type(), aa.line(), aa.column());
            case TypedFieldAccess fa -> new TypedFieldAccess(
                renameExpr(fa.object(), rename), fa.field(), fa.type(),
                fa.line(), fa.column());
            case TypedLengthExpression le -> new TypedLengthExpression(
                renameExpr(le.array(), rename), le.type(), le.line(),
                le.column());
            default -> expr;
        };
    }
}
