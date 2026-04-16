package ag2583.sz684.clm357.amh445.bonix.types;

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
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ReturnStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Statement;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.StringLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.UnderscoreTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.UseStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.VariableDeclaration;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.VariableDeclarator;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.VariableIdentifier;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.WhileStatement;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArithmeticBinaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArithmeticUnaryOperation;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayAccess;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayAccessTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedArrayLiteral;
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
import ag2583.sz684.clm357.amh445.bonix.exceptions.SemanticException;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.FileController;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.io.StringReader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java_cup.runtime.Symbol;

/// Type checker implementing the inference rules from the Eta type system spec
public class TypeChecker {

    private static final String RETURN_KEY = "__return__";
    private final FileController fileController;
    private TypingContext ctx;

    public TypeChecker() {
        this(new FileControllerImpl());
    }

    public TypeChecker(FileController fileController) {
        this.fileController = fileController;
        this.ctx = TypingContext.create();
    }

    public TypingContext getContext() {
        return ctx;
    }

    /// Check an entire program
    public TypedProgram check(ASTNode.Program program) throws SemanticException {
        resolveImportsIntoContext(program.useStatements().stream().map(UseStatement::moduleName).toList());

        List<Definition> definitions = new ArrayList<>();

        for (ASTNode astNode : program.defsAndDecls()) {
            if (astNode instanceof Definition d) {
                definitions.add(d);
            } else if (!(astNode instanceof Statement)) {
                throw new SemanticException("Unknown type of node", program.line(), program.column());
            }
        }

        checkNoDuplicateFunctionNamesInProgram(definitions);
        TypedProgram typedProgram = new TypedProgram(List.of());
        // Pass 1: collect signatures
        for (Definition def : definitions) {
            collectTopLevel(def, typedProgram);
        }

        // Pass 2: check bodies and statements in source order
        List<TypedASTNode> defsAndStmts = new ArrayList<>();
        for (ASTNode node : program.defsAndDecls()) {
            if (node instanceof Definition def) {
                defsAndStmts.add(checkDefinition(def, typedProgram));
            } else if (node instanceof Statement s) {
                TypedStatement typed = checkStmt(s, typedProgram);
                // Top-level declarations are global variables. Convert to
                // TypedGlobalVariableDeclaration with the static init (if any).
                if (typed instanceof TypedAssignment(
                    var targets, var values, var rt, int aLine, int aCol
                )) {
                    for (int i = 0; i < targets.size(); i++) {
                        if (targets.get(i) instanceof TypedDeclarationTarget(
                            String name, Type type, int tl, int tc
                        )) {
                            Maybe<TypedExpression> init = i < values.size() ? Maybe.from(values.get(i)) : Maybe.none();
                            defsAndStmts.add(new TypedGlobalVariableDeclaration(name, type, init, tl, tc));
                        }
                    }
                } else if (typed instanceof TypedVariableDeclaration(
                    var decls, var init, var rt, int dLine, int dCol
                )) {
                    for (var decl : decls) {
                        defsAndStmts.add(new TypedGlobalVariableDeclaration(decl.name(), decl.type(), Maybe.none(), decl.line(), decl.column()));
                    }
                } else {
                    defsAndStmts.add(typed);
                }
            }
        }

        List<String> importedModules = program.useStatements().stream().map(UseStatement::moduleName).toList();
        return new TypedProgram(defsAndStmts, typedProgram.literals(), importedModules, program.line(), program.column());
    }

    /// Bind each top-level definition to the typing context
    void collectTopLevel(Definition def, TypedProgram program) throws SemanticException {
        switch (def) {
            case FunctionDefinition(
                String name, List<Parameter> params, List<ASTNode.Type> rets, Block _, boolean _, int line, int column
            ) -> {
                List<Type> paramTypes = params.stream().map(p -> resolveType(p.type(), program)).toList();
                List<Type> retTypes = rets.stream().map(ret -> resolveType(ret, program)).toList();
                bindOrVerifyFunction(name, new Type.FnType(paramTypes, retTypes), def.line(), def.column());
            }
            case GlobalVariableDeclaration(
                String name, ASTNode.Type type, var _, int line, int column
            ) -> {
                if (ctx.isDefined(name)) {
                    throw semanticError("Duplicate definition: " + name, def);
                }
                ctx.bind(name, new Type.VarType(resolveType(type, program)));
            }
        }
    }

    void collectTopLevel(Definition def) throws SemanticException {
        collectTopLevel(def, new TypedProgram(List.of()));
    }

    /// Validate body of a definition and produce a typed definition node.
    TypedDefinition checkDefinition(Definition def, TypedProgram program) throws SemanticException {
        return switch (def) {
            case FunctionDefinition(
                String name, List<Parameter> params, List<ASTNode.Type> rets, Block body, boolean isProcedure, int line, int column
            ) -> {
                ctx.enterScope();
                List<TypedParameter> typedParams = new ArrayList<>();
                for (Parameter param : params) {
                    if (ctx.isDefined(param.name())) {
                        throw semanticError("Duplicate parameter: " + param.name(), param);
                    }
                    Type paramType = resolveType(param.type(), program);
                    ctx.bind(param.name(), new Type.VarType(paramType));
                    typedParams.add(new TypedParameter(param.name(), paramType, param.line(), param.column()));
                }
                List<Type> retTypes = rets.stream().map(ret -> resolveType(ret, program)).toList();
                ctx.bind(RETURN_KEY, new Type.RetType(retTypes));
                TypedStatement typedBody = checkStmt(body, program);
                if (!isProcedure && !(typedBody.resultType() instanceof Type.VoidType)) {
                    throw semanticError("Function " + name + " does not return on all paths", def);
                }
                ctx.leaveScope();
                yield new TypedFunctionDefinition(name, typedParams, retTypes, (TypedBlock) typedBody, isProcedure, def.line(), def.column());
            }
            case GlobalVariableDeclaration(
                String _name, ASTNode.Type type, Maybe<Expression> init, int line, int column
            ) when init instanceof Maybes.Some<Expression>(Expression initExpr) -> {
                if (hasSizedDimension(type)) {
                    throw semanticError("Cannot initialize a sized array variable", line, column);
                }
                Type expected = resolveType(type, program);
                if (!isAllowedGlobalInitializer(expected, initExpr)) {
                    throw semanticError("Global initializer must be a literal compatible with " + expected, initExpr);
                }
                TypedExpression typedInit = checkExpr(initExpr, expected, program);
                if (!expected.equals(typedInit.type())) {
                    throw semanticError("Global variable initializer type mismatch: expected " + expected + " but got " + typedInit.type(), typedInit);
                }
                yield new TypedGlobalVariableDeclaration(_name, expected, Maybe.from(typedInit), line, column);
            }
            case GlobalVariableDeclaration(
                String name, ASTNode.Type type, var _, int line, int column
            ) -> new TypedGlobalVariableDeclaration(name, resolveType(type, program), Maybe.none(), line, column);
        };
    }

    /// Infers the type of the expression and returns a typed expression node.
    TypedExpression checkExpr(Expression expr, TypedProgram program) throws SemanticException {
        return switch (expr) {
            // Literals
            case IntLiteral(Long value, int line, int column) -> new TypedIntLiteral(value, Type.IntegerType, line, column);
            case CharLiteral(int value, int line, int column) -> new TypedCharLiteral(value, Type.IntegerType, line, column);
            case BoolLiteral(boolean value, int line, int column) -> new TypedBoolLiteral(value, Type.BooleanType, line, column);
            case StringLiteral(String value, int line, int column) -> new TypedStringLiteral(value, Type.StringType, line, column, program);

            // Variable lookup
            case VariableIdentifier(String name, int line, int column) -> {
                Type sigma = lookupOrThrow(name, line, column);
                if (sigma instanceof Type.VarType(Type inner)) {
                    yield new TypedVariableIdentifier(name, inner, line, column);
                }
                throw semanticError("Expected variable, got " + sigma + " for " + name, expr);
            }

            // Arithmetic binary operations
            case ArithmeticBinaryOperation(
                Expression left, ArithmeticBinaryOperationType op, Expression right, int line, int column
            ) -> {
                TypedExpression tl = checkExpr(left, program);
                TypedExpression tr = checkExpr(right, tl.type(), program);
                if (op == ArithmeticBinaryOperationType.PLUS) {
                    if (tl.type() instanceof Type.ArrayType || tr.type() instanceof Type.ArrayType) {
                        if (!tl.type().equals(tr.type())) {
                            // Left may have been ambiguous; re-check with right's type
                            tl = checkExpr(left, tr.type(), program);
                        }
                        if (!tl.type().equals(tr.type())) {
                            throw semanticError("Array concatenation type mismatch: " + tl.type() + " vs " + tr.type(), tl);
                        }
                        yield new TypedArithmeticBinaryOperation(tl, op, tr, tl.type(), line, column);
                    }
                }
                expectType(Type.IntegerType, "left operand of " + op, tl);
                expectType(Type.IntegerType, "right operand of " + op, tr);
                yield new TypedArithmeticBinaryOperation(tl, op, tr, Type.IntegerType, line, column);
            }

            // Arithmetic unary (negation)
            case ArithmeticUnaryOperation(
                ArithmeticUnaryOperationType op, Expression operand, int line, int column
            ) -> {
                TypedExpression t = checkExpr(operand, program);
                expectType(Type.IntegerType, "operand of unary -", t);
                yield new TypedArithmeticUnaryOperation(op, t, Type.IntegerType, line, column);
            }

            // Comparison operations
            case ComparisonOperation(
                Expression left, ComparisonOperationType op, Expression right, int line, int column
            ) -> {
                TypedExpression tl = checkExpr(left, program);
                TypedExpression tr = checkExpr(right, tl.type(), program);
                if (op == ComparisonOperationType.EQUAL || op == ComparisonOperationType.NOT_EQUAL) {
                    if (!tl.type().equals(tr.type())) {
                        // Left may have been ambiguous; re-check with right's type
                        tl = checkExpr(left, tr.type(), program);
                    }
                    if (!tl.type().equals(tr.type())) {
                        throw semanticError("Equality comparison type mismatch: " + tl.type() + " vs " + tr.type(), tl);
                    }
                    if (!isOrdinaryType(tl.type())) {
                        throw semanticError("Cannot compare non-ordinary types with " + op, tl);
                    }
                } else {
                    expectType(Type.IntegerType, "left operand of " + op, tl);
                    expectType(Type.IntegerType, "right operand of " + op, tr);
                }
                yield new TypedComparisonOperation(tl, op, tr, Type.BooleanType, line, column);
            }

            // Boolean binary operations
            case BooleanBinaryOperation(
                Expression left, BooleanBinaryOperationType op, Expression right, int line, int column
            ) -> {
                TypedExpression tl = checkExpr(left, program);
                TypedExpression tr = checkExpr(right, program);
                expectType(Type.BooleanType, "left operand of boolean op", tl);
                expectType(Type.BooleanType, "right operand of boolean op", tr);
                yield new TypedBooleanBinaryOperation(tl, op, tr, Type.BooleanType, line, column);
            }

            // Boolean unary (!)
            case BooleanUnaryOperation(
                BooleanUnaryOperationType op, Expression operand, int line, int column
            ) -> {
                TypedExpression t = checkExpr(operand, program);
                expectType(Type.BooleanType, "operand of !", t);
                yield new TypedBooleanUnaryOperation(op, t, Type.BooleanType, line, column);
            }

            // Length
            case LengthExpression(Expression array, int line, int column) -> {
                TypedExpression t = checkExpr(array, program);
                if (!(t.type() instanceof Type.ArrayType)) {
                    throw semanticError("length() requires array type, got " + t.type(), t);
                }
                yield new TypedLengthExpression(t, Type.IntegerType, line, column);
            }

            // Array literal
            case ArrayLiteral(List<Expression> elements, int line, int column) -> {
                if (elements.isEmpty()) {
                    yield new TypedArrayLiteral(List.of(), new Type.ArrayType(Type.IntegerType, Maybe.none()), line, column, program);
                }
                List<TypedExpression> typedElements = new ArrayList<>();
                TypedExpression first = checkExpr(elements.getFirst(), program);
                typedElements.add(first);
                Type elemType = first.type();
                for (int i = 1; i < elements.size(); i++) {
                    TypedExpression te = checkExpr(elements.get(i), elemType, program);
                    if (!te.type().equals(elemType)) {
                        throw semanticError("Array literal element type mismatch at index " + i + ": expected " + elemType + " but got " + te.type(), te);
                    }
                    typedElements.add(te);
                }
                yield new TypedArrayLiteral(typedElements, new Type.ArrayType(elemType, Maybe.none()), line, column, program);
            }

            // Array access
            case ArrayAccess(Expression array, Expression index, int line, int column) -> {
                TypedExpression tarr = checkExpr(array, program);
                TypedExpression tidx = checkExpr(index, program);
                if (!(tarr.type() instanceof Type.ArrayType(
                    Type baseType, Maybe<TypedExpression> _
                ))) {
                    throw semanticError("Array access requires array type, got " + tarr.type(), tarr);
                }
                expectType(Type.IntegerType, "array index", tidx);
                yield new TypedArrayAccess(tarr, tidx, baseType, line, column);
            }

            // Function call
            case FunctionCall(String name, List<Expression> arguments, int line, int column) -> {
                Type sigma = lookupOrThrow(name, line, column);
                if (!(sigma instanceof Type.FnType(
                    List<Type> paramTypes, List<Type> retTypes
                ))) {
                    throw semanticError(name + " is not a function", expr);
                }
                List<TypedExpression> typedArgs = checkArguments(name, paramTypes, arguments, line, column, program);
                if (retTypes.size() != 1) {
                    throw semanticError("Function " + name + " used in expression context must return exactly one value, returns " + retTypes.size(), expr);
                }
                yield new TypedFunctionCall(name, typedArgs, retTypes.getFirst(), line, column);
            }
        };
    }

    /// Like checkExpr but uses expected type as context for empty array literals.
    TypedExpression checkExpr(Expression expr, Type expected, TypedProgram program) throws SemanticException {
        if (expr instanceof ArrayLiteral(List<Expression> elements, int line, int column) && expected instanceof Type.ArrayType(Type elemType, Maybe<TypedExpression> _)) {
            if (elements.isEmpty()) {
                return new TypedArrayLiteral(List.of(), expected, line, column, program);
            }
            // Propagate element type context into each element
            List<TypedExpression> typedElements = new ArrayList<>();
            for (Expression elem : elements) {
                TypedExpression te = checkExpr(elem, elemType, program);
                if (!te.type().equals(elemType)) {
                    throw semanticError("Array literal element type mismatch: expected " + elemType + " but got " + te.type(), te);
                }
                typedElements.add(te);
            }
            return new TypedArrayLiteral(typedElements, expected, line, column, program);
        }
        // Propagate context into array access: if {}[i] is expected to have type T,
        // then {} should have type T[], so we can resolve the empty literal correctly.
        if (expr instanceof ArrayAccess(Expression array, Expression index, int line, int column)) {
            TypedExpression tarr = checkExpr(array, new Type.ArrayType(expected, Maybe.none()), program);
            TypedExpression tidx = checkExpr(index, program);
            if (!(tarr.type() instanceof Type.ArrayType(Type baseType, Maybe<TypedExpression> _))) {
                throw semanticError("Array access requires array type, got " + tarr.type(), tarr);
            }
            expectType(Type.IntegerType, "array index", tidx);
            return new TypedArrayAccess(tarr, tidx, baseType, line, column);
        }
        // Propagate context into both sides of array concatenation
        if (expr instanceof ArithmeticBinaryOperation(
            Expression left, ArithmeticBinaryOperationType op, Expression right, int line, int column
        ) && op == ArithmeticBinaryOperationType.PLUS && expected instanceof Type.ArrayType) {
            TypedExpression tl = checkExpr(left, expected, program);
            TypedExpression tr = checkExpr(right, expected, program);
            if (tl.type() instanceof Type.ArrayType && tl.type().equals(tr.type())) {
                return new TypedArithmeticBinaryOperation(tl, op, tr, tl.type(), tl.line(), tl.column());
            }
        }
        return checkExpr(expr, program);
    }


    /// Check that a statement returns unit or void, producing a typed statement node.
    TypedStatement checkStmt(Statement stmt, TypedProgram program) throws SemanticException {
        return switch (stmt) {
            // Block / sequence
            case Block(List<Statement> statements, int line, int column) -> {
                if (statements.isEmpty()) {
                    yield new TypedBlock(List.of(), Type.UNIT, line, column);
                }
                ctx.enterScope();
                List<TypedStatement> typedStmts = new ArrayList<>();
                Type result = Type.UNIT;
                for (int i = 0; i < statements.size(); i++) {
                    TypedStatement ts = checkStmt(statements.get(i), program);
                    typedStmts.add(ts);
                    if (i < statements.size() - 1) {
                        if (ts.resultType() instanceof Type.VoidType) {
                            throw semanticError("Unreachable code after statement that never returns", ts);
                        }
                    } else {
                        result = ts.resultType();
                    }
                }
                ctx.leaveScope();
                yield new TypedBlock(typedStmts, result, line, column);
            }

            // If (no else) is always unit
            case IfStatement(Expression condition, Statement body, int line, int column) -> {
                TypedExpression tcond = checkExpr(condition, program);
                expectType(Type.BooleanType, "if condition", tcond);
                TypedStatement tbody = checkStmt(body, program);
                yield new TypedIfStatement(tcond, tbody, Type.UNIT, line, column);
            }

            // If-else is lub(R1, R2)
            case IfElseStatement(
                Expression condition, Statement ifBody, Statement elseBody, int line, int column
            ) -> {
                TypedExpression tcond = checkExpr(condition, program);
                expectType(Type.BooleanType, "if condition", tcond);
                TypedStatement tif = checkStmt(ifBody, program);
                TypedStatement telse = checkStmt(elseBody, program);
                Type result = TypingContext.lub(tif.resultType(), telse.resultType());
                yield new TypedIfElseStatement(tcond, tif, telse, result, tcond.line(), tcond.column());
            }

            // While is always unit
            case WhileStatement(Expression condition, Statement body, int line, int column) -> {
                TypedExpression tcond = checkExpr(condition, program);
                expectType(Type.BooleanType, "while condition", tcond);
                TypedStatement tbody = checkStmt(body, program);
                yield new TypedWhileStatement(tcond, tbody, Type.UNIT, tcond.line(), tcond.column());
            }

            // Return
            case ReturnStatement(List<Expression> values, int line, int column) -> {
                Type retMarker = lookupOrThrow(RETURN_KEY, line, column);//TODO is this the correct location?
                if (!(retMarker instanceof Type.RetType(List<Type> expectedTypes))) {
                    throw semanticError("Return outside of function", stmt);
                }
                if (values.size() != expectedTypes.size()) {
                    throw semanticError("Return arity mismatch: expected " + expectedTypes.size() + " values, got " + values.size(), stmt);
                }
                List<TypedExpression> typedValues = new ArrayList<>();
                for (int i = 0; i < values.size(); i++) {
                    TypedExpression tv = checkExpr(values.get(i), expectedTypes.get(i), program);
                    if (!tv.type().equals(expectedTypes.get(i))) {
                        throw semanticError("Return type mismatch at position " + i + ": expected " + expectedTypes.get(i) + " but got " + tv.type(), tv);
                    }
                    typedValues.add(tv);
                }
                yield new TypedReturnStatement(typedValues, Type.VOID, line, column);
            }

            // Procedure call
            case ProcedureCall(String name, List<Expression> arguments, int line, int column) -> {
                Type sigma = lookupOrThrow(name, line, column);
                if (!(sigma instanceof Type.FnType(
                    List<Type> paramTypes, List<Type> retTypes
                ))) {
                    throw semanticError(name + " is not a function/procedure", stmt);
                }
                if (!retTypes.isEmpty()) {
                    throw semanticError(name + " is a function, not a procedure (returns values)", stmt);
                }
                List<TypedExpression> typedArgs = checkArguments(name, paramTypes, arguments, line, column, program);
                yield new TypedProcedureCall(name, typedArgs, Type.UNIT, line, column);
            }

            // Assignment
            case Assignment(
                List<AssignmentTarget> targets, List<Expression> values, int line, int column
            ) -> checkAssignment(targets, values, program);

            // Variable declaration
            case VariableDeclaration(
                List<VariableDeclarator> declarators, var initializer, int line, int column
            ) -> checkVarDecl(declarators, initializer, program);

            // Break
            case BreakStatement(int line, int column) -> new TypedBreakStatement(Type.UNIT, line, column);
        };
    }

    /// Handle assignment statements.
    private TypedStatement checkAssignment(List<AssignmentTarget> targets, List<Expression> values, TypedProgram program) throws SemanticException {
        if (targets.size() == 1 && values.size() == 1) {
            Expression rhs = values.getFirst();
            AssignmentTarget target = targets.getFirst();
            if (target instanceof DeclarationTarget(
                String _name, ASTNode.Type declType, boolean global, int _line, int _column
            ) && global) {
                Type expected = resolveType(declType, program);
                if (!isAllowedGlobalInitializer(expected, rhs)) {
                    throw semanticError("Global initializer must be a literal compatible with " + expected, rhs);
                }
            }
            if (rhs instanceof FunctionCall(
                String name, List<Expression> arguments, int line, int column
            )) {
                Type sigma = lookupOrThrow(name, line, column);
                if (sigma instanceof Type.FnType(
                    List<Type> paramTypes, List<Type> retTypes
                )) {
                    List<TypedExpression> typedArgs = checkArguments(name, paramTypes, arguments, line, column, program);
                    if (retTypes.size() == 1) {
                        if (target instanceof UnderscoreTarget) {
                            return new TypedAssignment(List.of(new TypedUnderscoreTarget(retTypes.getFirst(), target.line(), target.column())), List.of(new TypedFunctionCall(name, typedArgs, retTypes.getFirst(), line, column)), Type.UNIT, target.line(), target.column());
                        }
                        TypedAssignmentTarget tt = checkAssignTarget(target, program);
                        if (!tt.type().equals(retTypes.getFirst())) {
                            throw semanticError("Assignment type mismatch: expected " + tt.type() + " but got " + retTypes.getFirst(), tt);
                        }
                        return new TypedAssignment(List.of(tt), List.of(new TypedFunctionCall(name, typedArgs, retTypes.getFirst(), line, column)), Type.UNIT, tt.line(), tt.column());
                    }
                    throw semanticError("Cannot assign " + retTypes.size() + " return values to 1 target", rhs);
                }
                throw semanticError(name + " is not a function", rhs);
            }
            if (target instanceof UnderscoreTarget) {
                TypedExpression trhs = checkExpr(rhs, program);
                return new TypedAssignment(List.of(new TypedUnderscoreTarget(trhs.type(), target.line(), target.column())), List.of(trhs), Type.UNIT, target.line(), target.column());
            }
            TypingContext ctxOriginal = ctx.copy();
            TypedAssignmentTarget tt = checkAssignTarget(target, program);
            TypingContext ctxPrime = ctx.copy();
            this.ctx = ctxOriginal;
            TypedExpression trhs = checkExpr(rhs, tt.type(), program);
            if (!tt.type().equals(trhs.type())) {
                throw semanticError("Assignment type mismatch: expected " + tt.type() + " but got " + trhs.type(), trhs);
            }
            this.ctx = ctxPrime;
            return new TypedAssignment(List.of(tt), List.of(trhs), Type.UNIT, tt.line(), tt.column());
        }
        // Multiple targets with function call RHS
        if (values.size() == 1 && values.getFirst() instanceof FunctionCall(
            String name, List<Expression> arguments, int line, int column
        )) {
            for (AssignmentTarget target : targets) {
                if (target instanceof DeclarationTarget(
                    String _n, ASTNode.Type _t, boolean global, int _l, int _c
                ) && global) {
                    throw semanticError("Global initializers may not be function calls", values.getFirst());
                }
            }
            Type sigma = lookupOrThrow(name, line, column);
            if (!(sigma instanceof Type.FnType(
                List<Type> paramTypes, List<Type> retTypes
            ))) {
                throw semanticError(name + " is not a function", values.getFirst());
            }
            List<TypedExpression> typedArgs = checkArguments(name, paramTypes, arguments, line, column, program);
            if (retTypes.size() != targets.size()) {
                throw semanticError("Multi-assign arity mismatch: " + targets.size() + " targets but function returns " + retTypes.size() + " values", values.getFirst());
            }
            List<TypedAssignmentTarget> typedTargets = new ArrayList<>();
            for (int i = 0; i < targets.size(); i++) {
                AssignmentTarget target = targets.get(i);
                if (target instanceof UnderscoreTarget) {
                    typedTargets.add(new TypedUnderscoreTarget(retTypes.get(i), target.line(), target.column()));
                    continue;
                }
                TypedAssignmentTarget tt = checkAssignTarget(target, program);
                if (!tt.type().equals(retTypes.get(i))) {
                    throw semanticError("Multi-assign type mismatch at position " + i + ": expected " + tt.type() + " but got " + retTypes.get(i), tt);
                }
                typedTargets.add(tt);
            }
            return new TypedAssignment(typedTargets, List.of(new TypedFunctionCall(name, typedArgs, Type.UNIT, line, column)), Type.UNIT, targets.getFirst().line(), targets.getFirst().column());
        }
        // Multiple targets, multiple values
        if (targets.size() != values.size()) {
            throw semanticError("Assignment arity mismatch: " + targets.size() + " targets but " + values.size() + " values", values.getFirst());
        }
        boolean hasDecl = targets.stream().anyMatch(t -> t instanceof DeclarationTarget);
        List<TypedAssignmentTarget> typedTargets = new ArrayList<>();
        List<TypedExpression> typedValues = new ArrayList<>();
        if (hasDecl) {
            // Two-pass: resolve all target types and check all values BEFORE binding any
            // declared names, so that initializers cannot reference co-declared variables.
            Type[] expectedTypes = new Type[targets.size()];
            TypedAssignmentTarget[] typedTargetArr = new TypedAssignmentTarget[targets.size()];

            // Pass 1: resolve types; bind nothing for DeclarationTargets yet.
            Set<String> declaredInThisStmt = new HashSet<>();
            for (int i = 0; i < targets.size(); i++) {
                AssignmentTarget target = targets.get(i);
                if (target instanceof UnderscoreTarget) {
                    // type filled in during pass 2
                } else if (target instanceof DeclarationTarget(
                    String declName, ASTNode.Type declType, boolean global, int tl, int tc
                )) {
                    if (global) {
                        Type expected = resolveType(declType, program);
                        if (!isAllowedGlobalInitializer(expected, values.get(i))) {
                            throw semanticError("Global initializer must be a literal compatible with " + expected, values.get(i));
                        }
                    }
                    if (ctx.isDefined(declName) || !declaredInThisStmt.add(declName)) {
                        throw semanticError("Duplicate variable: " + declName, target);
                    }
                    Type resolved = resolveType(declType, program);
                    expectedTypes[i] = resolved;
                    typedTargetArr[i] = new TypedDeclarationTarget(declName, resolved, tl, tc);
                } else {
                    TypedAssignmentTarget tt = checkAssignTarget(target, program);
                    expectedTypes[i] = tt.type();
                    typedTargetArr[i] = tt;
                }
            }

            // Pass 2: check all value expressions (no co-declared names in scope yet).
            for (int i = 0; i < values.size(); i++) {
                Expression valueExpr = values.get(i);
                AssignmentTarget target = targets.get(i);
                if (target instanceof UnderscoreTarget ut) {
                    TypedExpression trhs = checkExpr(valueExpr, program);
                    typedTargetArr[i] = new TypedUnderscoreTarget(trhs.type(), ut.line(), ut.column());
                    typedValues.add(trhs);
                } else {
                    TypedExpression trhs = checkExpr(valueExpr, expectedTypes[i], program);
                    if (!expectedTypes[i].equals(trhs.type())) {
                        throw semanticError("Assignment type mismatch at position " + i + ": expected " + expectedTypes[i] + " but got " + trhs.type(), trhs);
                    }
                    typedValues.add(trhs);
                }
            }

            // Pass 3: now bind all declaration targets.
            for (int i = 0; i < targets.size(); i++) {
                if (targets.get(i) instanceof DeclarationTarget(String declName, var _, var _, var _, var _)) {
                    ctx.bind(declName, new Type.VarType(expectedTypes[i]));
                }
            }

            typedTargets.addAll(java.util.Arrays.asList(typedTargetArr));
        } else {
            for (int i = 0; i < targets.size(); i++) {
                AssignmentTarget target = targets.get(i);
                Expression valueExpr = values.get(i);
                if (target instanceof UnderscoreTarget) {
                    TypedExpression trhs = checkExpr(valueExpr, program);
                    typedValues.add(trhs);
                    typedTargets.add(new TypedUnderscoreTarget(trhs.type(), target.line(), target.column()));
                    continue;
                }
                TypedAssignmentTarget tt = checkAssignTarget(target, program);
                TypedExpression trhs = checkExpr(valueExpr, tt.type(), program);
                if (!tt.type().equals(trhs.type())) {
                    throw semanticError("Assignment type mismatch at position " + i + ": expected " + tt.type() + " but got " + trhs.type(), trhs);
                }
                typedTargets.add(tt);
                typedValues.add(trhs);
            }
        }
        return new TypedAssignment(typedTargets, typedValues, Type.UNIT, typedTargets.getFirst().line(), typedTargets.getFirst().column());
    }

    /// Handle variable declaration statements.
    private TypedStatement checkVarDecl(List<VariableDeclarator> declarators, Maybe<Expression> initializer, TypedProgram program) throws SemanticException {
        if (declarators.size() == 1 && initializer instanceof Maybes.Some<Expression>(
            Expression init
        )) {
            VariableDeclarator decl = declarators.getFirst();
            if (hasSizedDimension(decl.type())) {
                throw semanticError("Cannot initialize a sized array variable", decl);
            }
            Type declType = resolveType(decl.type(), program);
            if (ctx.isDefined(decl.name())) {
                throw semanticError("Duplicate variable: " + decl.name(), decl);
            }
            TypedExpression typedInit = checkExpr(init, declType, program);
            if (!declType.equals(typedInit.type())) {
                throw semanticError("Variable initializer type mismatch for " + decl.name() + ": expected " + declType + " but got " + typedInit.type(), typedInit);
            }
            ctx.bind(decl.name(), new Type.VarType(declType));
            return new TypedVariableDeclaration(List.of(new TypedVariableDeclarator(decl.name(), declType, declarators.getFirst().line(), declarators.getFirst().column())), Maybe.some(typedInit), Type.UNIT, declarators.getFirst().line(), declarators.getFirst().column());
        }
        // Multiple declarations (no init, or multi-decl)
        List<TypedVariableDeclarator> typedDeclarators = new ArrayList<>();
        for (VariableDeclarator decl : declarators) {
            if (ctx.isDefined(decl.name())) {
                throw semanticError("Duplicate variable: " + decl.name(), decl);
            }
            Type declType = resolveType(decl.type(), program);
            checkArrayDimensions(decl.type(), program);
            ctx.bind(decl.name(), new Type.VarType(declType));
            typedDeclarators.add(new TypedVariableDeclarator(decl.name(), declType, decl.line(), decl.column()));
        }
        // If there's an initializer with multiple declarators, it must be a function call
        if (initializer instanceof Maybes.Some<Expression>(Expression init)) {
            if (init instanceof FunctionCall(
                String name, List<Expression> arguments, int line, int column
            )) {
                Type sigma = lookupOrThrow(name, line, column);
                if (!(sigma instanceof Type.FnType(
                    List<Type> paramTypes, List<Type> retTypes
                ))) {
                    throw semanticError(name + " is not a function", init);
                }
                List<TypedExpression> typedArgs = checkArguments(name, paramTypes, arguments, line, column, program);
                if (retTypes.size() != declarators.size()) {
                    throw semanticError("Declaration init arity mismatch: " + declarators.size() + " variables but function returns " + retTypes.size(), init);
                }
                for (int i = 0; i < declarators.size(); i++) {
                    VariableDeclarator decl = declarators.get(i);
                    if (hasSizedDimension(decl.type())) {
                        throw semanticError("Cannot initialize a sized array variable", decl);
                    }
                    Type expected = resolveType(decl.type(), program);
                    if (!expected.equals(retTypes.get(i))) {
                        throw semanticError("Declaration init type mismatch for " + decl.name() + ": expected " + expected + " but got " + retTypes.get(i), decl);
                    }
                }
                return new TypedVariableDeclaration(typedDeclarators, Maybe.some(new TypedFunctionCall(name, typedArgs, Type.UNIT, line, column)), Type.UNIT, declarators.getFirst().line(), declarators.getFirst().column());
            } else {
                throw semanticError("Multiple variable declaration requires function call initializer", declarators.getFirst());
            }
        }
        return new TypedVariableDeclaration(typedDeclarators, Maybe.none(), Type.UNIT, declarators.getFirst().line(), declarators.getFirst().column());
    }

    /// Check an assignment target and return a typed target node.
    TypedAssignmentTarget checkAssignTarget(AssignmentTarget target, TypedProgram program) throws SemanticException {
        return switch (target) {
            case IdentifierTarget(String name, int line, int column) -> {
                Type sigma = lookupOrThrow(name, line, column);
                if (sigma instanceof Type.VarType(Type inner)) {
                    yield new TypedIdentifierTarget(name, inner, line, column);
                }
                throw semanticError("Cannot assign to non-variable " + name, target);
            }
            case ArrayAccessTarget(Expression array, Expression index, int line, int column) -> {
                TypedExpression tarr = checkExpr(array, program);
                TypedExpression tidx = checkExpr(index, program);
                if (!(tarr.type() instanceof Type.ArrayType(
                    Type baseType, Maybe<TypedExpression> _
                ))) {
                    throw semanticError("Array access target requires array type, got " + tarr.type(), tarr);
                }
                expectType(Type.IntegerType, "array index", tidx);
                yield new TypedArrayAccessTarget(tarr, tidx, baseType, line, column);
            }
            case UnderscoreTarget(int line, int column) -> new TypedUnderscoreTarget(Type.UNIT, line, column);
            case DeclarationTarget(
                String name, ASTNode.Type type, boolean global, int line, int column
            ) -> {
                if (ctx.isDefined(name)) {
                    throw semanticError("Duplicate variable: " + name, target);
                }
                if (hasSizedDimension(type)) {
                    throw semanticError("Cannot initialize a sized array variable", target);
                }
                Type resolved = resolveType(type, program);
                if (global && resolved instanceof Type.ArrayType) {
                    throw semanticError("Global variable declared with initializer may not have array type", target);
                }
                ctx.bind(name, new Type.VarType(resolved));
                yield new TypedDeclarationTarget(name, resolved, line, column);
            }
        };
    }

    /// Convert syntactic ASTNode.Type to semantic types.Type.
    public Type resolveType(ASTNode.Type astType, TypedProgram program) throws SemanticException {
        return switch (astType) {
            case IntType(int line, int column) -> Type.IntegerType;
            case BoolType(int line, int column) -> Type.BooleanType;
            case ArrayType(ASTNode.Type base, Maybe<Expression> size, int line, int column) -> new Type.ArrayType(resolveType(base, program), size.then(sz -> checkExpr(sz, program)));
        };
    }

    public Type resolveType(ASTNode.Type astType) throws SemanticException {
        return resolveType(astType, new TypedProgram(List.of()));
    }

    /// Check array dimension expressions are all int.
    private void checkArrayDimensions(ASTNode.Type astType, TypedProgram program) throws SemanticException {
        if (astType instanceof ArrayType(
            ASTNode.Type base, Maybe<Expression> size, int line, int column
        ) && size instanceof Maybes.Some(Expression dimExpression)) {
            TypedExpression dimTyped = checkExpr(dimExpression, program);
            expectType(Type.IntegerType, "array dimension", dimTyped);
            checkArrayDimensions(base, program);
        }
    }

    /// Resolve imports
    void resolveImportsIntoContext(List<String> imports) throws SemanticException {
        Set<String> visited = new HashSet<>();
        Set<String> visiting = new HashSet<>();
        for (String moduleName : imports) {
            resolveSingleImport(moduleName, visited, visiting);
        }
    }

    private void resolveSingleImport(String moduleName, Set<String> visited, Set<String> visiting) throws SemanticException {
        if (visited.contains(moduleName)) {
            return;
        }
        if (visiting.contains(moduleName)) {
            // Cyclic uses are legal as long as signatures are consistent; prevent infinite recursion.
            return;
        }

        visiting.add(moduleName);
        InterfaceInfo interfaceInfo = getDefinitionsFromInterfaceFile(moduleName);

        for (String nestedImport : interfaceInfo.imports()) {
            resolveSingleImport(nestedImport, visited, visiting);
        }

        checkNoDuplicateFunctionNamesInInterface(interfaceInfo);

        for (MethodSignature signature : interfaceInfo.signatures()) {
            TypedProgram program = new TypedProgram(List.of());
            List<Type> paramTypes = signature.parameters().stream().map(parameter -> resolveType(parameter.type(), program)).toList();
            List<Type> returnTypes = signature.returnTypes().stream().map(ret -> resolveType(ret, program)).toList();
            bindOrVerifyFunction(signature.name(), new Type.FnType(paramTypes, returnTypes), signature.line(), signature.column());
        }

        visiting.remove(moduleName);
        visited.add(moduleName);
    }

    InterfaceInfo getDefinitionsFromInterfaceFile(String moduleName) throws SemanticException {
        Maybe<Path> interfacePath = fileController.resolveInterfaceFile(moduleName);
        if (!interfacePath.isPresent()) {
            throw semanticError("Could not find interface file: " + moduleName + ".eti");
        }

        Path etiPath = interfacePath.orElse(Path.of(moduleName + ".eti"));
        Maybe<String> fileContents = fileController.readString(etiPath);
        if (!fileContents.isPresent()) {
            throw semanticError("Could not read interface file: " + etiPath);
        }

        String source = fileContents.orElse("");
        Symbol parsed;
        try {
            Lexer lexer = new Lexer(new StringReader(source));
            Parser parser = new Parser(lexer);
            parsed = parser.parse();
        } catch (Exception e) {
            throw semanticError("Failed to parse interface file " + etiPath + ": " + e.getMessage());
        }

        if (parsed.value instanceof Interface(
            List<MethodSignature> signatures, int line, int column
        )) {
            return new InterfaceInfo(List.of(), signatures);
        }
        if (parsed.value instanceof ASTNode.Program(
            List<UseStatement> uses, List<ASTNode> defs, int line, int column
        )) {
            if (!defs.isEmpty()) {
                throw semanticError("Interface file " + etiPath + " contains definitions", defs.getFirst());
            }
            // Current grammar classifies `.eti` files with `use` statements as Program and drops
            // signatures. Nested uses can still be resolved from the parsed use list.
            List<String> imports = uses.stream().map(UseStatement::moduleName).toList();
            return new InterfaceInfo(imports, List.of());
        }
        throw semanticError("Unexpected interface AST shape for " + etiPath);
    }

    private void bindOrVerifyFunction(String name, Type.FnType fnType, int line, int column) throws SemanticException {
        if (ctx.lookup(name) instanceof Maybes.Some<Type>(Type existing)) {
            if (!(existing instanceof Type.FnType)) {
                throw semanticError("Duplicate definition: " + name, line, column);
            }
            if (!existing.equals(fnType)) {
                throw semanticError("Mismatched signatures for " + name, line, column);
            }
            return;
        }
        ctx.bind(name, fnType);
    }

    /// Look up a name in Gamma, throwing if not found.
    private Type lookupOrThrow(String name, int line, int column) throws SemanticException {
        if (ctx.lookup(name) instanceof Maybes.Some<Type>(Type sigma)) {
            return sigma;
        }
        throw semanticError("Undeclared identifier: " + name, line, column);
    }

    /// Assert that actual == expected, throwing if not.
    private void expectType(Type expected, String context, TypedExpression node) throws SemanticException {
        Type actual = node.type();
        if (!actual.equals(expected)) {
            throw semanticError("Type error in " + context + ": expected " + expected + " but got " + actual, node);
        }
    }

    /// Check whether a type is an ordinary type (int, bool, or array of ordinary).
    private boolean isOrdinaryType(Type type) {
        return type.equals(Type.IntegerType) || type.equals(Type.BooleanType) || type instanceof Type.ArrayType;
    }

    /// Check that arguments match the parameter types of a function.
    private List<TypedExpression> checkArguments(String name, List<Type> paramTypes, List<Expression> arguments, int line, int column, TypedProgram program) throws SemanticException {
        if (arguments.size() != paramTypes.size()) {
            throw semanticError("Argument count mismatch for " + name + ": expected " + paramTypes.size() + " but got " + arguments.size(), line, column);
        }
        List<TypedExpression> typedArgs = new ArrayList<>();
        for (int i = 0; i < arguments.size(); i++) {
            TypedExpression ta = checkExpr(arguments.get(i), paramTypes.get(i), program);
            if (!ta.type().equals(paramTypes.get(i))) {
                throw semanticError("Argument type mismatch for " + name + " at position " + i + ": expected " + paramTypes.get(i) + " but got " + ta.type(), ta);
            }
            typedArgs.add(ta);
        }
        return typedArgs;
    }

    private void checkNoDuplicateFunctionNamesInInterface(InterfaceInfo interfaceInfo) throws SemanticException {
        Set<String> names = new HashSet<>();
        for (MethodSignature ms : interfaceInfo.signatures()) {
            if (names.contains(ms.name())) {
                throw semanticError("Duplicate function name + " + ms.name(), ms);
            }
            names.add(ms.name());
        }
    }

    private void checkNoDuplicateFunctionNamesInProgram(List<Definition> definitions) throws SemanticException {
        Set<String> names = new HashSet<>();
        for (Definition def : definitions) {
            if (def instanceof FunctionDefinition(
                String name, var _, var _, var _, var _, int line, int column
            )) {
                if (names.contains(name)) {
                    throw semanticError("Duplicate function name: " + name, def);
                }
                names.add(name);
            }
        }
    }

    private boolean hasSizedDimension(ASTNode.Type type) {
        return switch (type) {
            case ASTNode.IntType _, ASTNode.BoolType _ -> false;
            case ASTNode.ArrayType(ASTNode.Type base, Maybe<Expression> size, int _, int _) -> size instanceof Maybes.Some || hasSizedDimension(base);
        };
    }

    private boolean isAllowedGlobalInitializer(Type expectedType, Expression expression) {
        return switch (expectedType) {
            case Type.BaseType(String identifier) when "int".equals(identifier) -> expression instanceof IntLiteral;
            case Type.BaseType(String identifier) when "bool".equals(identifier) -> expression instanceof BoolLiteral;
            case Type.ArrayType _ -> false;
            default -> false;
        };
    }

    private SemanticException semanticError(String message, int line, int column) {
        return new SemanticException(message, line, column);
    }

    private SemanticException semanticError(String message) {
        return semanticError(message, 0, 0);
    }

    private SemanticException semanticError(String message, ASTNode node) {
        return semanticError(message, node.line(), node.column());
    }

    private SemanticException semanticError(String message, TypedASTNode node) {
        return semanticError(message, node.line(), node.column());
    }

    private record InterfaceInfo(List<String> imports, List<MethodSignature> signatures) {

    }
}
