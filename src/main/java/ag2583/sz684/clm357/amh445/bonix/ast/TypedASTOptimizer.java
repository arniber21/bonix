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
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFunctionDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedGlobalVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIdentifierTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIfElseStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIfStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedIntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedLengthExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedParameter;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProcedureCall;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedProgram;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedStringLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedUnderscoreTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableDeclarator;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedVariableIdentifier;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedWhileStatement;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import java.util.List;
import java.util.stream.Stream;

public final class TypedASTOptimizer {

    private TypedASTOptimizer() {
    }

    public static TypedProgram runAllOptimizationPasses(TypedProgram node) {
        return eliminateUnreachableCode(
            simplifyControlFlow(foldConstants(node)));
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
                 TypedArrayAccess _ -> false;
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
            case TypedFunctionCall _, TypedArrayAccess _ -> false;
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
}
