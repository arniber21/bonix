package ag2583.sz684.clm357.amh445.bonix.fuzz;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticUnaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArrayAccess;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArrayAccessTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArrayLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArrayType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Assignment;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.AssignmentTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Block;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BoolLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BoolType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanUnaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BreakStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.CharLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ComparisonOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ComparisonOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.DeclarationTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Definition;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Expression;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FunctionCall;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FunctionDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.GlobalVariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.IdentifierTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.IfElseStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.IfStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.IntLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.IntType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Interface;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.LengthExpression;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.MethodSignature;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Parameter;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ProcedureCall;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Program;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.RecordDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Statement;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.StringLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Type;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.UnderscoreTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.UseStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.VariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.VariableDeclarator;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.VariableIdentifier;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.WhileStatement;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import com.code_intelligence.jazzer.junit.FuzzTest;
import com.code_intelligence.jazzer.mutation.annotation.NotNull;
import java.io.StringReader;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

public class ParserFuzzTest {

    // ── Strategy 1: Crash-Free Fuzzing with AST Invariant Checking ──

    @FuzzTest
    void parserNeverCrashes(@NotNull String input) {
        parseAndCheck(input);
    }

    // ── Strategy 2: Grammar-Guided Generation (jqwik) ──

    @Property(tries = 500)
    void generatedProgramsNeverCrash(@ForAll("etaPrograms") String program) {
        parseAndCheck(program);
    }

    @Property(tries = 500)
    void generatedInterfacesNeverCrash(@ForAll("etiInterfaces") String iface) {
        parseAndCheck(iface);
    }

    // ── Strategy 3: Mutational Fuzzing on Known-Good Programs ──

    @FuzzTest
    void mutatedProgramsNeverCrash(@NotNull byte[] mutations) {
        String[] bases = {"hello.eta", "kmp.eta", "simple_program.eta"};
        for (String base : bases) {
            try {
                String source = Files.readString(TestResources.EXAMPLES.resolve(base));
                String mutated = applyMutations(source, mutations);
                parseAndCheck(mutated);
            } catch (java.io.IOException e) {
                // test resource not found — skip
            }
        }
    }

    // ── Strategy 4: Semantic Fuzzing (AST-Level Mutation) ──

    @FuzzTest
    void semanticMutationNeverCrashes(@NotNull byte[] mutationSeed) {
        String[] bases = {"arrays.eta", "ack.eta", "kmp.eta"};
        for (String base : bases) {
            try {
                String source = Files.readString(TestResources.EXAMPLES.resolve(base));
                Lexer lexer = new Lexer(new StringReader(source));
                Parser parser = new Parser(lexer);
                var result = parser.parse();
                if (result.value != null) {
                    ASTNode original = (ASTNode) result.value;
                    Random rng = new Random(Arrays.hashCode(mutationSeed));
                    ASTNode mutated = mutateAST(original, rng, 3);
                    checkInvariants(mutated);
                    mutated.toString();
                }
            } catch (Exception e) {
                classifyException(e);
            } catch (StackOverflowError e) {
                // deeply nested mutation can blow the stack — not a bug
            }
        }
    }

    private ASTNode mutateAST(ASTNode node, Random rng, int depth) {
        // Early termination: 20% chance to stop recursing, or depth exhausted
        if (depth <= 0 || rng.nextInt(5) == 0) {
            return node;
        }

        // 50% chance of mutation at each node
        boolean shouldMutate = rng.nextBoolean();

        return switch (node) {
            case Program(
                List<UseStatement> uses, List<ASTNode> defsAndDecls, int line, int column
            ) -> {
                List<ASTNode> mutatedDefs = defsAndDecls.stream()
                    .map(n -> {
                        if (n instanceof Definition d) {
                            return mutateAST(d, rng, depth - 1);
                        }
                        return n;
                    }).toList();
                yield new Program(uses, mutatedDefs);
            }
            case Interface(
                List<MethodSignature> sigs, List<RecordDefinition> records, int line,
                int column
            ) -> {
                List<MethodSignature> mutatedSigs = sigs.stream()
                    .map(s -> (MethodSignature) mutateAST(s, rng, depth - 1)).toList();
                yield new Interface(mutatedSigs, records);
            }
            case UseStatement us -> us;
            case MethodSignature(
                String name, List<Parameter> params, List<Type> rets, int line, int column
            ) -> {
                if (shouldMutate) {
                    yield new MethodSignature(name + "_m", params, rets);
                }
                yield new MethodSignature(name, params, rets);
            }
            case FunctionDefinition(
                String name, List<Parameter> params, List<Type> rets, Block body,
                boolean isProcedure
                , int line, int column
            ) -> {
                Block mutatedBody = (Block) mutateAST(body, rng, depth - 1);
                if (shouldMutate) {
                    yield new FunctionDefinition(name + "_m", params, rets, mutatedBody,
                        isProcedure);
                }
                yield new FunctionDefinition(name, params, rets, mutatedBody, isProcedure);
            }
            case GlobalVariableDeclaration(
                String name, Type type, var init, int line, int column
            ) -> {
                Type mutatedType = (Type) mutateAST(type, rng, depth - 1);
                yield new GlobalVariableDeclaration(name, mutatedType, init);
            }
            case Block(List<Statement> stmts, int line, int column) -> {
                List<Statement> mutatedStmts = new ArrayList<>(
                    stmts.stream().map(s -> (Statement) mutateAST(s, rng, depth - 1)).toList());
                if (shouldMutate && mutatedStmts.size() >= 2) {
                    int op = rng.nextInt(3);
                    switch (op) {
                        case 0 -> { // duplicate a statement
                            int idx = rng.nextInt(mutatedStmts.size());
                            mutatedStmts.add(idx, mutatedStmts.get(idx));
                        }
                        case 1 -> // remove a statement
                            mutatedStmts.remove(rng.nextInt(mutatedStmts.size()));
                        case 2 -> // reorder statements
                            Collections.shuffle(mutatedStmts, rng);
                    }
                }
                yield new Block(List.copyOf(mutatedStmts));
            }
            case VariableDeclaration(
                List<VariableDeclarator> decls, var init, int line, int column
            ) -> {
                List<VariableDeclarator> mutatedDecls = decls.stream()
                    .map(d -> (VariableDeclarator) mutateAST(d, rng, depth - 1)).toList();
                yield new VariableDeclaration(mutatedDecls, init);
            }
            case Assignment(
                List<AssignmentTarget> targets, List<Expression> vals, int line, int column
            ) -> {
                List<AssignmentTarget> mutatedTargets = targets.stream()
                    .map(t -> (AssignmentTarget) mutateAST(t, rng, depth - 1)).toList();
                List<Expression> mutatedVals = vals.stream()
                    .map(v -> (Expression) mutateAST(v, rng, depth - 1)).toList();
                yield new Assignment(mutatedTargets, mutatedVals);
            }
            case IfStatement(Expression cond, Statement body, int line, int column) -> {
                Expression mutatedCond = (Expression) mutateAST(cond, rng, depth - 1);
                Statement mutatedBody = (Statement) mutateAST(body, rng, depth - 1);
                if (shouldMutate) {
                    // Convert to IfElseStatement with empty else block
                    yield new IfElseStatement(mutatedCond, mutatedBody, new Block(List.of()));
                }
                yield new IfStatement(mutatedCond, mutatedBody);
            }
            case IfElseStatement(
                Expression cond, Statement ifBody, Statement elseBody, int line, int column
            ) -> {
                Expression mutatedCond = (Expression) mutateAST(cond, rng, depth - 1);
                Statement mutatedIf = (Statement) mutateAST(ifBody, rng, depth - 1);
                Statement mutatedElse = (Statement) mutateAST(elseBody, rng, depth - 1);
                if (shouldMutate) {
                    // Swap if/else branches
                    yield new IfElseStatement(mutatedCond, mutatedElse, mutatedIf);
                }
                yield new IfElseStatement(mutatedCond, mutatedIf, mutatedElse);
            }
            case WhileStatement(Expression cond, Statement body, int line, int column) -> {
                Expression mutatedCond = (Expression) mutateAST(cond, rng, depth - 1);
                Statement mutatedBody = (Statement) mutateAST(body, rng, depth - 1);
                yield new WhileStatement(mutatedCond, mutatedBody);
            }
            case ReturnStatement(List<Expression> vals, int line, int column) -> {
                List<Expression> mutatedVals = vals.stream()
                    .map(v -> (Expression) mutateAST(v, rng, depth - 1)).toList();
                if (shouldMutate && !mutatedVals.isEmpty()) {
                    int op = rng.nextInt(2);
                    if (op == 0) {
                        // Drop one return expression
                        List<Expression> reduced = new ArrayList<>(mutatedVals);
                        reduced.remove(rng.nextInt(reduced.size()));
                        yield new ReturnStatement(List.copyOf(reduced));
                    } else {
                        // Duplicate a return expression
                        List<Expression> expanded = new ArrayList<>(mutatedVals);
                        expanded.add(mutatedVals.get(rng.nextInt(mutatedVals.size())));
                        yield new ReturnStatement(List.copyOf(expanded));
                    }
                }
                yield new ReturnStatement(mutatedVals);
            }
            case BreakStatement bs -> bs;
            case ProcedureCall(String name, List<Expression> args, int line, int column) -> {
                List<Expression> mutatedArgs = args.stream()
                    .map(a -> (Expression) mutateAST(a, rng, depth - 1)).toList();
                yield new ProcedureCall(name, mutatedArgs);
            }
            case IdentifierTarget(String name, int line1, int column1) -> {
                if (shouldMutate) {
                    yield new IdentifierTarget(name + "_m");
                }
                yield node;
            }
            case ArrayAccessTarget(Expression arr, Expression idx, int line, int column) -> {
                Expression mutatedArr = (Expression) mutateAST(arr, rng, depth - 1);
                Expression mutatedIdx = (Expression) mutateAST(idx, rng, depth - 1);
                yield new ArrayAccessTarget(mutatedArr, mutatedIdx);
            }
            case UnderscoreTarget ut -> ut;
            case DeclarationTarget(String name, Type type, boolean _, int line, int column) -> {
                Type mutatedType = (Type) mutateAST(type, rng, depth - 1);
                yield new DeclarationTarget(name, mutatedType);
            }
            case IntLiteral(Long val, int line, int column) -> {
                if (shouldMutate) {
                    yield new IntLiteral(val + rng.nextInt(11) - 5);
                }
                yield node;
            }
            case BoolLiteral(boolean val, int line, int column) -> {
                if (shouldMutate) {
                    yield new BoolLiteral(!val);
                }
                yield node;
            }
            case CharLiteral cl -> cl;
            case StringLiteral(String val, int line, int column) -> {
                if (shouldMutate) {
                    char c = (char) ('a' + rng.nextInt(26));
                    yield new StringLiteral(val + c);
                }
                yield node;
            }
            case ArrayLiteral(List<Expression> elems, int line, int column) -> {
                List<Expression> mutatedElems = elems.stream()
                    .map(e -> (Expression) mutateAST(e, rng, depth - 1)).toList();
                yield new ArrayLiteral(mutatedElems);
            }
            case ArithmeticBinaryOperation(
                Expression left, ArithmeticBinaryOperationType op, Expression right
                , int line, int column
            ) -> {
                Expression ml = (Expression) mutateAST(left, rng, depth - 1);
                Expression mr = (Expression) mutateAST(right, rng, depth - 1);
                if (shouldMutate) {
                    int mutation = rng.nextInt(3);
                    if (mutation == 0) {
                        // swap operator
                        ArithmeticBinaryOperationType[] ops = ArithmeticBinaryOperationType.values();
                        ArithmeticBinaryOperationType newOp = ops[rng.nextInt(ops.length)];
                        yield new ArithmeticBinaryOperation(ml, newOp, mr);
                    } else if (mutation == 1) {
                        // swap operands
                        yield new ArithmeticBinaryOperation(mr, op, ml);
                    } else {
                        // replace with literal
                        yield new IntLiteral((long) rng.nextInt(100));
                    }
                }
                yield new ArithmeticBinaryOperation(ml, op, mr);
            }
            case BooleanBinaryOperation(
                Expression left, BooleanBinaryOperationType op, Expression right
                , int line, int column
            ) -> {
                Expression ml = (Expression) mutateAST(left, rng, depth - 1);
                Expression mr = (Expression) mutateAST(right, rng, depth - 1);
                if (shouldMutate) {
                    // Swap & <-> |
                    BooleanBinaryOperationType newOp =
                        op == BooleanBinaryOperationType.AND ? BooleanBinaryOperationType.OR
                            : BooleanBinaryOperationType.AND;
                    yield new BooleanBinaryOperation(ml, newOp, mr);
                }
                yield new BooleanBinaryOperation(ml, op, mr);
            }
            case ComparisonOperation(
                Expression left, ComparisonOperationType op, Expression right
                , int line, int column
            ) -> {
                Expression ml = (Expression) mutateAST(left, rng, depth - 1);
                Expression mr = (Expression) mutateAST(right, rng, depth - 1);
                if (shouldMutate) {
                    // Flip comparisons
                    ComparisonOperationType newOp = switch (op) {
                        case LESS_THAN -> ComparisonOperationType.GREATER_THAN;
                        case GREATER_THAN -> ComparisonOperationType.LESS_THAN;
                        case LESS_THAN_OR_EQUAL -> ComparisonOperationType.GREATER_THAN_OR_EQUAL;
                        case GREATER_THAN_OR_EQUAL -> ComparisonOperationType.LESS_THAN_OR_EQUAL;
                        case EQUAL -> ComparisonOperationType.NOT_EQUAL;
                        case NOT_EQUAL -> ComparisonOperationType.EQUAL;
                    };
                    yield new ComparisonOperation(ml, newOp, mr);
                }
                yield new ComparisonOperation(ml, op, mr);
            }
            case ArithmeticUnaryOperation(
                ArithmeticUnaryOperationType op, Expression operand
                , int line, int column
            ) -> {
                Expression mo = (Expression) mutateAST(operand, rng, depth - 1);
                if (shouldMutate) {
                    // Remove unary -- yield operand directly
                    yield mo;
                }
                yield new ArithmeticUnaryOperation(op, mo);
            }
            case BooleanUnaryOperation(
                BooleanUnaryOperationType op, Expression operand
                , int line, int column
            ) -> {
                Expression mo = (Expression) mutateAST(operand, rng, depth - 1);
                if (shouldMutate) {
                    // Remove negation -- yield operand directly
                    yield mo;
                }
                yield new BooleanUnaryOperation(op, mo);
            }
            case FunctionCall(String name, List<Expression> args, int line1, int column1) -> {
                List<Expression> mutatedArgs = args.stream()
                    .map(a -> (Expression) mutateAST(a, rng, depth - 1)).toList();
                yield new FunctionCall(name, mutatedArgs);
            }
            case LengthExpression(Expression arr, int line, int column) -> {
                Expression mutatedArr = (Expression) mutateAST(arr, rng, depth - 1);
                yield new LengthExpression(mutatedArr);
            }
            case VariableIdentifier(String name, int line1, int column1) -> {
                if (shouldMutate) {
                    yield new VariableIdentifier(name + "_m");
                }
                yield node;
            }
            case ArrayAccess(Expression arr, Expression idx, int line, int column) -> {
                Expression mutatedArr = (Expression) mutateAST(arr, rng, depth - 1);
                Expression mutatedIdx = (Expression) mutateAST(idx, rng, depth - 1);
                yield new ArrayAccess(mutatedArr, mutatedIdx);
            }
            case Parameter(String name, Type type, int line, int column) -> {
                Type mutatedType = (Type) mutateAST(type, rng, depth - 1);
                yield new Parameter(name, mutatedType);
            }
            case VariableDeclarator(String name, Type type, boolean _, int line, int column) -> {
                Type mutatedType = (Type) mutateAST(type, rng, depth - 1);
                yield new VariableDeclarator(name, mutatedType);
            }
            case IntType _ -> {
                if (shouldMutate) {
                    yield new BoolType();
                }
                yield node;
            }
            case BoolType _ -> {
                if (shouldMutate) {
                    yield new IntType();
                }
                yield node;
            }
            case ArrayType(Type base, var size, int line, int column) -> {
                Type mutatedBase = (Type) mutateAST(base, rng, depth - 1);
                if (shouldMutate) {
                    int op = rng.nextInt(2);
                    if (op == 0) {
                        // Add an array dimension
                        yield new ArrayType(new ArrayType(mutatedBase, size), Maybe.none());
                    } else {
                        // Remove array dimension (unwrap to base)
                        yield mutatedBase;
                    }
                }
                yield new ArrayType(mutatedBase, size);
            }
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.RecordType _ -> node;
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.RecordDefinition _ -> node;
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FieldDeclaration _ -> node;
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.NullLiteral _ -> node;
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FieldAccess _ -> node;
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FieldAccessTarget _ -> node;
        };
    }

    // ── Core parse + invariant check logic ──

    private void parseAndCheck(String input) {
        try {
            Lexer lexer = new Lexer(new StringReader(input));
            Parser parser = new Parser(lexer);
            var result = parser.parse();
            if (result.value != null) {
                checkInvariants((ASTNode) result.value);
                // toString() must not throw
                result.value.toString();
            }
        } catch (Exception e) {
            classifyException(e);
        } catch (StackOverflowError e) {
            // deeply nested input can blow the stack — that's a known limitation, not a bug
        }
    }

    /// Rethrows exceptions that indicate real parser bugs. Expected failures (parse errors, illegal
    /// state from bad input) are swallowed.
    private void classifyException(Exception e) {
        switch (e) {
            case NullPointerException npe -> throw npe;
            case ClassCastException cce -> throw cce;
            case ArrayIndexOutOfBoundsException aioobe -> throw aioobe;
            case StringIndexOutOfBoundsException sioobe -> throw sioobe;
            case NegativeArraySizeException nase -> throw nase;
            default -> {
                // IllegalStateException, CUP parse errors, etc. are expected
            }
        }
    }

    // ── AST Invariant Checking ──

    private void checkInvariants(ASTNode node) {
        switch (node) {
            case Program(List<UseStatement> uses, List<ASTNode> defs, int line, int column) -> {
                assertNotNull(uses, "Program.useStatements must not be null");
                assertNotNull(defs, "Program.definitions must not be null");
                uses.forEach(this::checkInvariants);
                defs.forEach(this::checkInvariants);
            }
            case Interface(
                List<MethodSignature> sigs, List<RecordDefinition> records, int line1,
                int column1
            ) -> {
                assertNotNull(sigs, "Interface.methodSignatures must not be null");
                assertNotNull(records, "Interface.records must not be null");
                sigs.forEach(this::checkInvariants);
                records.forEach(this::checkInvariants);
            }
            case UseStatement(String name, int line, int column) -> {
                assertNotNull(name, "UseStatement.moduleName must not be null");
            }
            case MethodSignature(
                String name, List<Parameter> params, List<Type> rets, int line, int column
            ) -> {
                assertNotNull(name, "MethodSignature.name must not be null");
                assertNotNull(params, "MethodSignature.parameters must not be null");
                assertNotNull(rets, "MethodSignature.returnTypes must not be null");
                params.forEach(this::checkInvariants);
                rets.forEach(this::checkInvariants);
            }
            case FunctionDefinition(
                String name, List<Parameter> params, List<Type> rets, Block body,
                boolean _isProcedure
                , int line, int column
            ) -> {
                assertNotNull(name, "FunctionDefinition.name must not be null");
                assertNotNull(params, "FunctionDefinition.parameters must not be null");
                assertNotNull(rets, "FunctionDefinition.returnTypes must not be null");
                assertNotNull(body, "FunctionDefinition.body must not be null");
                params.forEach(this::checkInvariants);
                rets.forEach(this::checkInvariants);
                checkInvariants(body);
            }
            case GlobalVariableDeclaration(
                String name, Type type, var init, int line, int column
            ) -> {
                assertNotNull(name, "GlobalVariableDeclaration.name must not be null");
                assertNotNull(type, "GlobalVariableDeclaration.type must not be null");
                assertNotNull(init, "GlobalVariableDeclaration.initializer must not be null");
                checkInvariants(type);
                init.thenDo(this::checkInvariants);
            }
            case Block(List<Statement> stmts, int line, int column) -> {
                assertNotNull(stmts, "Block.statements must not be null");
                stmts.forEach(this::checkInvariants);
            }
            case VariableDeclaration(
                List<VariableDeclarator> decls, var init, int line1, int column1
            ) -> {
                assertNotNull(decls, "VariableDeclaration.declarators must not be null");
                assertNotNull(init, "VariableDeclaration.initializer must not be null");
                decls.forEach(this::checkInvariants);
                init.thenDo(this::checkInvariants);
            }
            case Assignment(
                List<AssignmentTarget> targets, List<Expression> vals, int line, int column
            ) -> {
                assertNotNull(targets, "Assignment.targets must not be null");
                assertNotNull(vals, "Assignment.value must not be null");
                targets.forEach(this::checkInvariants);
                vals.forEach(this::checkInvariants);
            }
            case IfStatement(Expression cond, Statement body, int line, int column) -> {
                assertNotNull(cond, "IfStatement.condition must not be null");
                assertNotNull(body, "IfStatement.body must not be null");
                checkInvariants(cond);
                checkInvariants(body);
            }
            case IfElseStatement(
                Expression cond, Statement ifBody, Statement elseBody, int line, int column
            ) -> {
                assertNotNull(cond, "IfElseStatement.condition must not be null");
                assertNotNull(ifBody, "IfElseStatement.ifBody must not be null");
                assertNotNull(elseBody, "IfElseStatement.elseBody must not be null");
                checkInvariants(cond);
                checkInvariants(ifBody);
                checkInvariants(elseBody);
            }
            case WhileStatement(Expression cond, Statement body, int line, int column) -> {
                assertNotNull(cond, "WhileStatement.condition must not be null");
                assertNotNull(body, "WhileStatement.body must not be null");
                checkInvariants(cond);
                checkInvariants(body);
            }
            case ReturnStatement(List<Expression> vals, int line, int column) -> {
                assertNotNull(vals, "ReturnStatement.values must not be null");
                vals.forEach(this::checkInvariants);
            }
            case BreakStatement(int line2, int column2) -> {
            }
            case ProcedureCall(String name, List<Expression> args, int line, int column) -> {
                assertNotNull(name, "ProcedureCall.name must not be null");
                assertNotNull(args, "ProcedureCall.arguments must not be null");
                args.forEach(this::checkInvariants);
            }
            case IdentifierTarget(String name, int line, int column) -> {
                assertNotNull(name, "IdentifierTarget.name must not be null");
            }
            case ArrayAccessTarget(Expression arr, Expression idx, int line, int column) -> {
                assertNotNull(arr, "ArrayAccessTarget.array must not be null");
                assertNotNull(idx, "ArrayAccessTarget.index must not be null");
                checkInvariants(arr);
                checkInvariants(idx);
            }
            case UnderscoreTarget(int line, int column) -> {
            }
            case DeclarationTarget(String name, Type type, boolean _, int line, int column) -> {
                assertNotNull(name, "DeclarationTarget.name must not be null");
                assertNotNull(type, "DeclarationTarget.type must not be null");
                checkInvariants(type);
            }
            case IntLiteral(Long val, int line, int column) -> {
                assertNotNull(val, "IntLiteral.value must not be null");
            }
            case BoolLiteral _b -> {
            }
            case CharLiteral _c -> {
            }
            case StringLiteral(String val, int line, int column) -> {
                assertNotNull(val, "StringLiteral.value must not be null");
            }
            case ArrayLiteral(List<Expression> elems, int line, int column) -> {
                assertNotNull(elems, "ArrayLiteral.elements must not be null");
                elems.forEach(this::checkInvariants);
            }
            case ArithmeticBinaryOperation(
                Expression l, var _op, Expression r, int line1, int column1
            ) -> {
                assertNotNull(l, "ArithmeticBinaryOperation.left must not be null");
                assertNotNull(r, "ArithmeticBinaryOperation.right must not be null");
                checkInvariants(l);
                checkInvariants(r);
            }
            case BooleanBinaryOperation(
                Expression l, var _op, Expression r, int line, int column
            ) -> {
                assertNotNull(l, "BooleanBinaryOperation.left must not be null");
                assertNotNull(r, "BooleanBinaryOperation.right must not be null");
                checkInvariants(l);
                checkInvariants(r);
            }
            case ComparisonOperation(Expression l, var _, Expression r, int line, int column) -> {
                assertNotNull(l, "ComparisonOperation.left must not be null");
                assertNotNull(r, "ComparisonOperation.right must not be null");
                checkInvariants(l);
                checkInvariants(r);
            }
            case ArithmeticUnaryOperation(var _, Expression operand, int line, int column) -> {
                assertNotNull(operand, "ArithmeticUnaryOperation.operand must not be null");
                checkInvariants(operand);
            }
            case BooleanUnaryOperation(var _, Expression operand, int line, int column) -> {
                assertNotNull(operand, "BooleanUnaryOperation.operand must not be null");
                checkInvariants(operand);
            }
            case FunctionCall(String name, List<Expression> args, int line, int column) -> {
                assertNotNull(name, "FunctionCall.name must not be null");
                assertNotNull(args, "FunctionCall.arguments must not be null");
                args.forEach(this::checkInvariants);
            }
            case LengthExpression(Expression arr, int line2, int column2) -> {
                assertNotNull(arr, "LengthExpression.array must not be null");
                checkInvariants(arr);
            }
            case VariableIdentifier(String name, int line1, int column1) -> {
                assertNotNull(name, "VariableIdentifier.name must not be null");
            }
            case ArrayAccess(Expression arr, Expression idx, int line, int column) -> {
                assertNotNull(arr, "ArrayAccess.array must not be null");
                assertNotNull(idx, "ArrayAccess.index must not be null");
                checkInvariants(arr);
                checkInvariants(idx);
            }
            case Parameter(String name, Type type, int line, int column) -> {
                assertNotNull(name, "Parameter.name must not be null");
                assertNotNull(type, "Parameter.type must not be null");
                checkInvariants(type);
            }
            case VariableDeclarator(String name, Type type, boolean _, int line, int column) -> {
                assertNotNull(name, "VariableDeclarator.name must not be null");
                assertNotNull(type, "VariableDeclarator.type must not be null");
                checkInvariants(type);
            }
            case IntType(int line, int column) -> {
            }
            case BoolType(int line, int column) -> {
            }
            case ArrayType(Type base, var size, int line, int column) -> {
                assertNotNull(base, "ArrayType.baseType must not be null");
                assertNotNull(size, "ArrayType.size must not be null");
                checkInvariants(base);
                size.thenDo(this::checkInvariants);
            }
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.RecordType _ -> {
            }
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.RecordDefinition _ -> {
            }
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FieldDeclaration _ -> {
            }
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.NullLiteral _ -> {
            }
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FieldAccess _ -> {
            }
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FieldAccessTarget _ -> {
            }
        }
    }

    // ── Grammar-Guided Generators (jqwik) ──

    @Provide
    Arbitrary<String> etaPrograms() {
        return Combinators.combine(useStatements(), functionDefs().list().ofMinSize(1).ofMaxSize(4))
            .as((uses, fns) -> uses + "\n" + String.join("\n\n", fns));
    }

    @Provide
    Arbitrary<String> etiInterfaces() {
        return methodSigs().list().ofMinSize(1).ofMaxSize(5)
            .map(sigs -> String.join("\n\n", sigs) + "\n");
    }

    private Arbitrary<String> useStatements() {
        return identifiers().list().ofMinSize(0).ofMaxSize(3).map(ids -> {
            if (ids.isEmpty()) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (String id : ids) {
                sb.append("use ").append(id).append("\n");
            }
            return sb.toString();
        });
    }

    private Arbitrary<String> identifiers() {
        return Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(8)
            .map(s -> {
                // Avoid language keywords
                return switch (s) {
                    case "use", "if", "else", "while", "return", "length", "true", "false", "int",
                         "bool", "break" -> s + "_id";
                    default -> s;
                };
            });
    }

    private Arbitrary<String> types() {
        Arbitrary<String> baseType = Arbitraries.of("int", "bool");
        Arbitrary<String> arrayType = baseType.map(t -> t + "[]");
        Arbitrary<String> arrayArrayType = baseType.map(t -> t + "[][]");
        return Arbitraries.oneOf(baseType, arrayType, arrayArrayType);
    }

    private Arbitrary<String> paramList() {
        Arbitrary<String> singleParam = Combinators.combine(identifiers(), types())
            .as((name, type) -> name + ":" + type);
        return singleParam.list().ofMinSize(0).ofMaxSize(4)
            .map(params -> String.join(", ", params));
    }

    private Arbitrary<String> returnTypes() {
        return types().list().ofMinSize(0).ofMaxSize(2).map(rets -> {
            if (rets.isEmpty()) {
                return "";
            }
            return " : " + String.join(", ", rets);
        });
    }

    private Arbitrary<String> functionDefs() {
        return Combinators.combine(identifiers(), paramList(), returnTypes(), block(2))
            .as((name, params, rets, body) -> name + "(" + params + ")" + rets + " " + body);
    }

    private Arbitrary<String> methodSigs() {
        return Combinators.combine(identifiers(), paramList(), returnTypes())
            .as((name, params, rets) -> name + "(" + params + ")" + rets);
    }

    private Arbitrary<String> block(int depth) {
        return statements(depth).list().ofMinSize(0).ofMaxSize(4)
            .map(stmts -> "{\n" + String.join("\n", stmts) + "\n}");
    }

    private Arbitrary<String> statements(int depth) {
        if (depth <= 0) {
            return Arbitraries.oneOf(returnStatement(0), varDecl(), assignmentStmt(),
                procedureCallStmt(0));
        }
        return Arbitraries.oneOf(returnStatement(depth), varDecl(), assignmentStmt(),
            procedureCallStmt(depth), ifStatement(depth - 1), whileStatement(depth - 1));
    }

    private Arbitrary<String> varDecl() {
        return Combinators.combine(identifiers(), types()).as((name, type) -> name + ":" + type);
    }

    private Arbitrary<String> assignmentStmt() {
        return Combinators.combine(identifiers(), expressions(1))
            .as((name, expr) -> name + " = " + expr);
    }

    private Arbitrary<String> ifStatement(int depth) {
        return Combinators.combine(expressions(1), block(depth))
            .as((cond, body) -> "if (" + cond + ") " + body);
    }

    private Arbitrary<String> whileStatement(int depth) {
        return Combinators.combine(expressions(1), block(depth))
            .as((cond, body) -> "while (" + cond + ") " + body);
    }

    private Arbitrary<String> returnStatement(int depth) {
        return expressions(depth).list().ofMinSize(0).ofMaxSize(2)
            .map(exprs -> "return " + String.join(", ", exprs));
    }

    private Arbitrary<String> procedureCallStmt(int depth) {
        return Combinators.combine(identifiers(),
                expressions(depth).list().ofMinSize(0).ofMaxSize(3))
            .as((name, args) -> name + "(" + String.join(", ", args) + ")");
    }

    private Arbitrary<String> expressions(int depth) {
        Arbitrary<String> intLit = Arbitraries.integers().between(0, 10000).map(String::valueOf);
        Arbitrary<String> boolLit = Arbitraries.of("true", "false");
        Arbitrary<String> charLit = Arbitraries.of("'a'", "'b'", "'z'", "'0'", "'\\n'");
        Arbitrary<String> strLit = Arbitraries.strings().withCharRange('a', 'z')
            .withCharRange('0', '9').withChars(' ').ofMinLength(0).ofMaxLength(10)
            .map(s -> "\"" + s + "\"");
        Arbitrary<String> ident = identifiers();

        if (depth <= 0) {
            return Arbitraries.oneOf(intLit, boolLit, charLit, strLit, ident);
        }

        Arbitrary<String> binaryExpr = Combinators.combine(
                Arbitraries.lazy(() -> expressions(depth - 1)),
                Arbitraries.of("+", "-", "*", "/", "%", "*>>", "<", "<=", ">", ">=", "==", "!=", "&",
                    "|"), Arbitraries.lazy(() -> expressions(depth - 1)))
            .as((l, op, r) -> "(" + l + " " + op + " " + r + ")");

        Arbitrary<String> unaryExpr = Combinators.combine(Arbitraries.of("-", "!"),
            Arbitraries.lazy(() -> expressions(depth - 1))).as((op, e) -> op + e);

        Arbitrary<String> funcCall = Combinators.combine(identifiers(),
                Arbitraries.lazy(() -> expressions(depth - 1)).list().ofMinSize(0).ofMaxSize(3))
            .as((name, args) -> name + "(" + String.join(", ", args) + ")");

        Arbitrary<String> arrayAccess = Combinators.combine(identifiers(),
                Arbitraries.lazy(() -> expressions(depth - 1)))
            .as((name, idx) -> name + "[" + idx + "]");

        Arbitrary<String> lengthExpr = identifiers().map(name -> "length(" + name + ")");

        Arbitrary<String> arrayLit = Arbitraries.lazy(() -> expressions(depth - 1)).list()
            .ofMinSize(0).ofMaxSize(4).map(elems -> "{" + String.join(", ", elems) + "}");

        return Arbitraries.oneOf(intLit, boolLit, charLit, strLit, ident, binaryExpr, unaryExpr,
            funcCall, arrayAccess, lengthExpr, arrayLit);
    }

    // ── Mutational Fuzzing Helpers ──

    private String applyMutations(String source, byte[] mutations) {
        if (mutations.length == 0) {
            return source;
        }
        StringBuilder sb = new StringBuilder(source);

        // Use mutation bytes to drive the mutations
        int idx = 0;
        int numMutations = 1 + (Byte.toUnsignedInt(mutations[idx++ % mutations.length]) % 5);

        for (int m = 0; m < numMutations && !sb.isEmpty(); m++) {
            if (idx >= mutations.length) {
                break;
            }
            int op = Byte.toUnsignedInt(mutations[idx++ % mutations.length]) % 6;
            switch (op) {
                case 0 -> { // character deletion
                    if (sb.length() > 0) {
                        int pos =
                            Byte.toUnsignedInt(mutations[idx++ % mutations.length]) % sb.length();
                        sb.deleteCharAt(pos);
                    }
                }
                case 1 -> { // character insertion
                    int pos =
                        Byte.toUnsignedInt(mutations[idx++ % mutations.length]) % (sb.length() + 1);
                    char ch = (char) Byte.toUnsignedInt(mutations[idx++ % mutations.length]);
                    sb.insert(pos, ch);
                }
                case 2 -> { // character substitution
                    if (sb.length() > 0) {
                        int pos =
                            Byte.toUnsignedInt(mutations[idx++ % mutations.length]) % sb.length();
                        char ch = (char) Byte.toUnsignedInt(mutations[idx++ % mutations.length]);
                        sb.setCharAt(pos, ch);
                    }
                }
                case 3 -> { // line duplication
                    String[] lines = sb.toString().split("\n", -1);
                    if (lines.length > 0) {
                        int lineIdx =
                            Byte.toUnsignedInt(mutations[idx++ % mutations.length]) % lines.length;
                        String lineToRepeat = lines[lineIdx];
                        // Insert duplicated line after the original
                        StringBuilder result = new StringBuilder();
                        for (int i = 0; i < lines.length; i++) {
                            result.append(lines[i]);
                            if (i == lineIdx) {
                                result.append("\n").append(lineToRepeat);
                            }
                            if (i < lines.length - 1) {
                                result.append("\n");
                            }
                        }
                        sb = result;
                    }
                }
                case 4 -> { // line deletion
                    String[] lines = sb.toString().split("\n", -1);
                    if (lines.length > 1) {
                        int lineIdx =
                            Byte.toUnsignedInt(mutations[idx++ % mutations.length]) % lines.length;
                        StringBuilder result = new StringBuilder();
                        boolean first = true;
                        for (int i = 0; i < lines.length; i++) {
                            if (i != lineIdx) {
                                if (!first) {
                                    result.append("\n");
                                }
                                result.append(lines[i]);
                                first = false;
                            }
                        }
                        sb = result;
                    }
                }
                case 5 -> { // token swap
                    String text = sb.toString();
                    String[] tokens = text.split("\\s+");
                    if (tokens.length >= 2) {
                        int a =
                            Byte.toUnsignedInt(mutations[idx++ % mutations.length]) % tokens.length;
                        int b =
                            Byte.toUnsignedInt(mutations[idx++ % mutations.length]) % tokens.length;
                        if (a != b) {
                            String temp = tokens[a];
                            tokens[a] = tokens[b];
                            tokens[b] = temp;
                            sb = new StringBuilder(String.join(" ", tokens));
                        }
                    }
                }
                default -> {
                }
            }
        }
        return sb.toString();
    }
}
