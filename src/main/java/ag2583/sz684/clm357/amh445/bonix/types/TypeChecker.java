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
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FieldAccess;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FieldAccessTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FieldDeclaration;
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
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.NullLiteral;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Parameter;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ProcedureCall;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.RecordDefinition;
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
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFieldAccess;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFieldAccessTarget;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.TypedFieldDeclaration;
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
import ag2583.sz684.clm357.amh445.bonix.exceptions.InterfaceMismatchException;
import ag2583.sz684.clm357.amh445.bonix.exceptions.SemanticErrorList;
import ag2583.sz684.clm357.amh445.bonix.exceptions.SemanticException;
import ag2583.sz684.clm357.amh445.bonix.lexer.Lexer;
import ag2583.sz684.clm357.amh445.bonix.parser.Parser;
import ag2583.sz684.clm357.amh445.util.FileController;
import ag2583.sz684.clm357.amh445.util.FileControllerImpl;
import ag2583.sz684.clm357.amh445.util.Result;
import ag2583.sz684.clm357.amh445.util.Results;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;
import java.io.StringReader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java_cup.runtime.Symbol;
import org.graalvm.collections.Pair;

/// Bidirectional type checker for the Eta/Rho language. Each `case` in [#infer]
/// transcribes a synthesis rule (Γ ⊢ e ⇒ τ) from `docs/typesystem.typ` and each
/// case in [#check] transcribes a checking rule (Γ ⊢ e ⇐ τ). Errors are
/// accumulated through [Result] / [Results]; the public surface unwraps the
/// first error so that test expectations (which expect a single
/// [SemanticException]) continue to hold.
public class TypeChecker {

    private static final String RETURN_KEY = "__return__";
    private final FileController fileController;
    private final TypingContext ctx;
    private String selfModuleName = null;

    public TypeChecker() {
        this(new FileControllerImpl(), TypingContext::create);
    }

    public TypeChecker(FileController fileController) {
        this(fileController, TypingContext::create);
    }

    public TypeChecker(FileController fileController, Supplier<TypingContext> contextFactory) {
        this.fileController = fileController;
        this.ctx = contextFactory.get();
    }

    public TypingContext getContext() {
        return ctx;
    }

    public void setSelfModuleName(String name) {
        this.selfModuleName = name;
    }

    public String getSelfModuleName() {
        return selfModuleName;
    }

    /// Returns all record field schemas known after type-checking, including those
    /// loaded from imported .ri interfaces. Used by IRGenerator to resolve cross-module
    /// field accesses (e.g. p.x where Point is defined in an imported module).
    public Map<String, List<TypedFieldDeclaration>> getImportedRecordSchemas() {
        Map<String, List<TypedFieldDeclaration>> result = new java.util.HashMap<>();
        for (Map.Entry<String, List<org.graalvm.collections.Pair<String, Type>>> e
                : ctx.getAllRecords().entrySet()) {
            List<TypedFieldDeclaration> fields = e.getValue().stream()
                .<TypedFieldDeclaration>map(p -> new TypedFieldDeclaration(p.getLeft(), p.getRight(), 0, 0))
                .toList();
            result.put(e.getKey(), fields);
        }
        return result;
    }

    // Public, exception-throwing API (preserved for callers / tests).
    public TypedProgram check(ASTNode.Program program) throws SemanticException {
        return checkProgram(program).orElseThrow(SemanticErrorList::first);
    }

    public TypedExpression checkExpr(Expression e, TypedProgram p) throws SemanticException {
        return infer(e, p).orElseThrow(SemanticErrorList::first);
    }

    public TypedExpression checkExpr(Expression e, Type expected, TypedProgram p)
        throws SemanticException {
        return check(e, expected, p).orElseThrow(SemanticErrorList::first);
    }

    public TypedStatement checkStmt(Statement s, TypedProgram p) throws SemanticException {
        return checkStatement(s, p).orElseThrow(SemanticErrorList::first);
    }

    public Type resolveType(ASTNode.Type t, TypedProgram p) throws SemanticException {
        return resolveTypeR(t).orElseThrow(SemanticErrorList::first);
    }

    public Type resolveType(ASTNode.Type t) throws SemanticException {
        return resolveType(t, emptyProgram());
    }

    public void collectTopLevel(Definition def, TypedProgram program) throws SemanticException {
        collectTopLevelR(def, program).orElseThrow(SemanticErrorList::first);
    }

    public void collectTopLevel(Definition def) throws SemanticException {
        collectTopLevel(def, emptyProgram());
    }

    // Top-level: three sub-passes (records → signatures → bodies).
    Result<TypedProgram, SemanticErrorList> checkProgram(ASTNode.Program program) {
        return resolveImportsIntoContextR(
                program.useStatements().stream().map(UseStatement::moduleName).toList())
            .thenResult(_ -> checkProgramAfterImports(program));
    }

    private Result<TypedProgram, SemanticErrorList> checkProgramAfterImports(
        ASTNode.Program program) {
        List<Definition> definitions = new ArrayList<>();
        for (ASTNode astNode : program.defsAndDecls()) {
            if (astNode instanceof Definition d) {
                definitions.add(d);
            } else if (!(astNode instanceof Statement)) {
                return err("Unknown type of node", program);
            }
        }

        // Pass 1a: register record names (placeholder schemas) so recursive
        // record types resolve cleanly during pass 1b.
        Result<Void, SemanticErrorList> namesPass = registerRecordNames(definitions);
        if (namesPass instanceof Result.Err<Void, SemanticErrorList>(SemanticErrorList e)) {
            return Result.err(e);
        }

        // Pass 1b: resolve and install full record schemas.
        Result<List<TypedRecordDefinition>, SemanticErrorList> schemasPass =
            resolveRecordSchemas(definitions);
        if (schemasPass instanceof Result.Err<List<TypedRecordDefinition>, SemanticErrorList>(
            SemanticErrorList e
        )) {
            return Result.err(e);
        }

        // Pass 1c: function signatures + global variables.
        Result<Void, SemanticErrorList> dups = checkNoDuplicateFunctionNames(definitions);
        if (dups instanceof Result.Err<Void, SemanticErrorList>(SemanticErrorList e)) {
            return Result.err(e);
        }

        TypedProgram typedProgram = new TypedProgram(List.of());
        Result<Void, SemanticErrorList> sigs = collectSignatures(definitions, typedProgram);
        if (sigs instanceof Result.Err<Void, SemanticErrorList>(SemanticErrorList e)) {
            return Result.err(e);
        }

        // Pass 2: check bodies and statements in source order, accumulating errors.
        List<TypedRecordDefinition> typedRecords =
            ((Result.Ok<List<TypedRecordDefinition>, SemanticErrorList>) schemasPass).value();
        return checkBodies(program, typedProgram, typedRecords);
    }

    private Result<Void, SemanticErrorList> registerRecordNames(List<Definition> definitions) {
        Set<String> seen = new HashSet<>();
        List<SemanticException> errs = new ArrayList<>();
        for (Definition d : definitions) {
            if (d instanceof RecordDefinition rd) {
                if (seen.contains(rd.name()) || ctx.isRecordDefined(rd.name())) {
                    errs.add(error("Duplicate record definition: " + rd.name(), rd));
                    continue;
                }
                seen.add(rd.name());
                ctx.defineRecord(rd.name(), List.of());
            }
        }
        return errs.isEmpty() ? Result.ok(null)
            : Result.err(new SemanticErrorList(errs));
    }

    private Result<List<TypedRecordDefinition>, SemanticErrorList> resolveRecordSchemas(
        List<Definition> definitions) {
        List<Result<TypedRecordDefinition, SemanticErrorList>> results = new ArrayList<>();
        for (Definition d : definitions) {
            if (d instanceof RecordDefinition rd) {
                results.add(resolveRecordSchema(rd));
            }
        }
        return Results.sequence(results);
    }

    private Result<TypedRecordDefinition, SemanticErrorList> resolveRecordSchema(
        RecordDefinition rd) {
        // Duplicate field detection.
        Set<String> fieldNames = new HashSet<>();
        List<SemanticException> dupErrs = new ArrayList<>();
        for (FieldDeclaration fd : rd.fields()) {
            if (!fieldNames.add(fd.name())) {
                dupErrs.add(error("Duplicate field " + fd.name() + " in record " + rd.name(),
                    fd));
            }
        }

        Result<List<TypedFieldDeclaration>, SemanticErrorList> fieldsR = Results.traverse(
            rd.fields(), fd -> resolveTypeR(fd.type()).then(t ->
                new TypedFieldDeclaration(fd.name(), t, fd.line(), fd.column())));

        if (!dupErrs.isEmpty()) {
            SemanticErrorList dupList = new SemanticErrorList(dupErrs);
            if (fieldsR instanceof Result.Err<List<TypedFieldDeclaration>, SemanticErrorList>(
                SemanticErrorList errs
            )) {
                return Result.err(dupList.combine(errs));
            }
            return Result.err(dupList);
        }

        return fieldsR.thenResult(typedFields -> {
            ctx.defineRecord(rd.name(), typedFields.stream()
                .map(tf -> Pair.create(tf.name(), tf.type()))
                .toList());
            List<Type> paramTypes = typedFields.stream()
                .map(TypedFieldDeclaration::type)
                .toList();
            Type.FnType ctorType = new Type.FnType(paramTypes,
                List.of(new Type.RecordType(rd.name())));
            return bindOrVerifyFunctionR(rd.name(), ctorType, rd.line(), rd.column())
                .then(_ -> new TypedRecordDefinition(rd.name(), typedFields,
                    rd.line(), rd.column()));
        });
    }

    private Result<Void, SemanticErrorList> bindOrVerifyFunctionR(
        String name, Type.FnType fnType, int line, int col) {
        if (ctx.lookup(name) instanceof Maybes.Some<Type>(Type existing)) {
            if (!(existing instanceof Type.FnType)) {
                return err("Duplicate definition: " + name, line, col);
            }
            if (!existing.equals(fnType)) {
                return err("Mismatched signatures for " + name, line, col);
            }
            return Result.ok(null);
        }
        ctx.bind(name, fnType);
        return Result.ok(null);
    }

    private Result<Void, SemanticErrorList> checkNoDuplicateFunctionNames(
        List<Definition> definitions) {
        Set<String> names = new HashSet<>();
        List<SemanticException> errs = new ArrayList<>();
        for (Definition def : definitions) {
            if (def instanceof FunctionDefinition fn) {
                if (!names.add(fn.name())) {
                    errs.add(error("Duplicate function name: " + fn.name(), fn));
                }
            }
        }
        return errs.isEmpty() ? Result.ok(null) : Result.err(new SemanticErrorList(errs));
    }

    private Result<Void, SemanticErrorList> collectSignatures(
        List<Definition> definitions, TypedProgram program) {
        List<Result<Void, SemanticErrorList>> results = new ArrayList<>();
        for (Definition def : definitions) {
            results.add(collectTopLevelR(def, program));
        }
        return Results.sequence(results).then(_ -> null);
    }

    Result<Void, SemanticErrorList> collectTopLevelR(Definition def, TypedProgram program) {
        return switch (def) {
            case FunctionDefinition(
                String name, List<Parameter> params, List<ASTNode.Type> rets,
                Block _, boolean _, int _, int _
            ) -> {
                Result<List<Type>, SemanticErrorList> paramsR =
                    Results.traverse(params, p -> resolveTypeR(p.type()));
                Result<List<Type>, SemanticErrorList> retsR =
                    Results.traverse(rets, this::resolveTypeR);
                yield Results.combine(paramsR, retsR).thenResult(pair ->
                    bindOrVerifyFunctionR(name,
                        new Type.FnType(pair.getLeft(), pair.getRight()),
                        def.line(), def.column()));
            }
            case GlobalVariableDeclaration(
                String name, ASTNode.Type type, var _, int _, int _
            ) -> {
                if (ctx.isDefined(name)) {
                    yield err("Duplicate definition: " + name, def);
                }
                yield resolveTypeR(type).then(t -> {
                    ctx.bind(name, new Type.VarType(t));
                    return null;
                });
            }
            case RecordDefinition _ -> Result.ok(null);  // handled in passes 1a/1b
        };
    }

    private Result<TypedProgram, SemanticErrorList> checkBodies(
        ASTNode.Program program, TypedProgram typedProgram,
        List<TypedRecordDefinition> typedRecords) {
        List<Result<List<TypedASTNode>, SemanticErrorList>> nodeResults = new ArrayList<>();
        for (ASTNode node : program.defsAndDecls()) {
            if (node instanceof RecordDefinition) {
                continue;  // already produced
            }
            if (node instanceof Definition def) {
                nodeResults.add(checkDefinitionR(def, typedProgram).then(td -> List.of(td)));
            } else if (node instanceof Statement s) {
                nodeResults.add(checkStatement(s, typedProgram).then(this::expandTopLevel));
            }
        }
        return Results.sequence(nodeResults).then(grouped -> {
            List<TypedASTNode> all = new ArrayList<>();
            for (TypedRecordDefinition trd : typedRecords) {
                all.add(trd);
            }
            for (List<TypedASTNode> group : grouped) {
                all.addAll(group);
            }
            List<String> imports = program.useStatements().stream()
                .map(UseStatement::moduleName).toList();
            return new TypedProgram(all, typedProgram.literals(), imports,
                program.line(), program.column());
        });
    }

    /// Top-level statements are global variable declarations. Convert
    /// statement-shaped typed nodes into [TypedGlobalVariableDeclaration]s.
    private List<TypedASTNode> expandTopLevel(TypedStatement typed) {
        List<TypedASTNode> out = new ArrayList<>();
        switch (typed) {
            case TypedAssignment(
                List<TypedAssignmentTarget> targets, List<TypedExpression> values,
                Type _rt, int _l, int _c
            ) -> {
                for (int i = 0; i < targets.size(); i++) {
                    if (targets.get(i) instanceof TypedDeclarationTarget(
                        String name, Type type, int tl, int tc
                    )) {
                        Maybe<TypedExpression> init = i < values.size()
                            ? Maybe.from(values.get(i)) : Maybe.none();
                        out.add(new TypedGlobalVariableDeclaration(name, type, init, tl, tc));
                    }
                }
            }
            case TypedVariableDeclaration(
                List<TypedVariableDeclarator> decls, var _init, Type _rt, int _l, int _c
            ) -> {
                for (var decl : decls) {
                    out.add(new TypedGlobalVariableDeclaration(
                        decl.name(), decl.type(), Maybe.none(),
                        decl.line(), decl.column()));
                }
            }
            default -> out.add(typed);
        }
        return out;
    }

    Result<TypedDefinition, SemanticErrorList> checkDefinitionR(
        Definition def, TypedProgram program) {
        return switch (def) {
            case FunctionDefinition(
                String name, List<Parameter> params, List<ASTNode.Type> rets,
                Block body, boolean isProcedure, int line, int column
            ) -> {
                ctx.enterScope();
                Result<List<TypedParameter>, SemanticErrorList> paramsR =
                    bindParameters(params);
                Result<List<Type>, SemanticErrorList> retsR =
                    Results.traverse(rets, this::resolveTypeR);
                Result<TypedDefinition, SemanticErrorList> result =
                    Results.combine(paramsR, retsR).thenResult(pair -> {
                        ctx.bind(RETURN_KEY, new Type.RetType(pair.getRight()));
                        return checkStatement(body, program).thenResult(typedBody -> {
                            if (!isProcedure
                                && !(typedBody.resultType() instanceof Type.VoidType)) {
                                return Result.<TypedDefinition, SemanticErrorList>err(
                                    SemanticErrorList.single(error(
                                        "Function " + name
                                            + " does not return on all paths", def)));
                            }
                            return Result.<TypedDefinition, SemanticErrorList>ok(
                                new TypedFunctionDefinition(name, pair.getLeft(),
                                    pair.getRight(), (TypedBlock) typedBody, isProcedure,
                                    line, column));
                        });
                    });
                ctx.leaveScope();
                yield result;
            }
            case GlobalVariableDeclaration(
                String name, ASTNode.Type type, Maybe<Expression> init, int line, int column
            ) when init instanceof Maybes.Some<Expression>(Expression initExpr) -> {
                if (hasSizedDimension(type)) {
                    yield err("Cannot initialize a sized array variable", line, column);
                }
                yield resolveTypeR(type).thenResult(expected -> {
                    if (!isAllowedGlobalInitializer(expected, initExpr)) {
                        return Result.<TypedDefinition, SemanticErrorList>err(
                            SemanticErrorList.single(error(
                                "Global initializer must be a literal compatible with "
                                    + expected, initExpr)));
                    }
                    return check(initExpr, expected, program).then(typedInit ->
                        (TypedDefinition) new TypedGlobalVariableDeclaration(
                            name, expected, Maybe.from(typedInit), line, column));
                });
            }
            case GlobalVariableDeclaration(
                String name, ASTNode.Type type, var _init, int line, int column
            ) -> resolveTypeR(type).then(t ->
                new TypedGlobalVariableDeclaration(name, t, Maybe.none(), line, column));
            case RecordDefinition rd -> {
                // Already typed in pass 1b; produce a fresh TypedRecordDefinition for any
                // out-of-pipeline callers (currently unused).
                yield resolveRecordSchema(rd).then(td -> (TypedDefinition) td);
            }
        };
    }

    private Result<List<TypedParameter>, SemanticErrorList> bindParameters(
        List<Parameter> params) {
        List<Result<TypedParameter, SemanticErrorList>> results = new ArrayList<>();
        for (Parameter p : params) {
            if (ctx.isDefined(p.name())) {
                results.add(err("Duplicate parameter: " + p.name(), p));
                continue;
            }
            results.add(resolveTypeR(p.type()).then(t -> {
                ctx.bind(p.name(), new Type.VarType(t));
                return new TypedParameter(p.name(), t, p.line(), p.column());
            }));
        }
        return Results.sequence(results);
    }

    // Synthesis: Γ ⊢ e ⇒ τ.
    Result<TypedExpression, SemanticErrorList> infer(Expression e, TypedProgram program) {
        return switch (e) {
            // Lit-Int / Lit-Char / Lit-True / Lit-False / Lit-Str
            case IntLiteral(Long v, int line, int col) ->
                Result.ok(new TypedIntLiteral(v, Type.IntegerType, line, col));
            case CharLiteral(int v, int line, int col) ->
                Result.ok(new TypedCharLiteral(v, Type.IntegerType, line, col));
            case BoolLiteral(boolean v, int line, int col) ->
                Result.ok(new TypedBoolLiteral(v, Type.BooleanType, line, col));
            case StringLiteral(String v, int line, int col) ->
                Result.ok(
                    new TypedStringLiteral(v, Type.StringType, line, col, program));

            // Lit-Null is only typeable in checking mode (Γ ⊢ null ⇐ τ).
            case NullLiteral(int line, int col) ->
                err("Cannot infer type for null; use it where the expected type is "
                    + "known (record, array, or assignment context)", line, col);

            // Var:  Γ(x) = var τ ⊢ x ⇒ τ
            case VariableIdentifier(String name, int line, int col) -> {
                if (ctx.lookup(name) instanceof Maybes.Some<Type>(Type sigma)) {
                    if (sigma instanceof Type.VarType(Type inner)) {
                        yield Result.ok(new TypedVariableIdentifier(name, inner, line, col));
                    }
                    yield err("Expected variable, got " + sigma + " for " + name, e);
                }
                yield err("Undeclared identifier: " + name, line, col);
            }

            // Arith-Bin: Γ ⊢ e₁ ⇒ int  Γ ⊢ e₂ ⇒ int  ⊢  e₁ ⊕ e₂ ⇒ int
            // Arr-Concat is a checking-mode special case (handled in [#check]);
            // when we're in synthesis mode and one operand has an array type, we
            // synthesize the array element type from that side.
            case ArithmeticBinaryOperation(
                Expression l, ArithmeticBinaryOperationType op, Expression r,
                int line, int col
            ) -> {
                if (op == ArithmeticBinaryOperationType.PLUS) {
                    yield infer(l, program).thenResult(tl ->
                        check(r, tl.type(), program).thenResult(tr -> {
                            if (tl.type() instanceof Type.ArrayType
                                && tl.type().equals(tr.type())) {
                                return Result.<TypedExpression, SemanticErrorList>ok(
                                    new TypedArithmeticBinaryOperation(
                                        tl, op, tr, tl.type(), line, col));
                            }
                            if (tl.type() instanceof Type.ArrayType
                                || tr.type() instanceof Type.ArrayType) {
                                return Result.<TypedExpression, SemanticErrorList>err(
                                    SemanticErrorList.single(error(
                                        "Array concatenation type mismatch: "
                                            + tl.type() + " vs " + tr.type(), tl)));
                            }
                            return requireType(Type.IntegerType, tl).thenResult(_ ->
                                requireType(Type.IntegerType, tr).then(_ ->
                                    new TypedArithmeticBinaryOperation(
                                        tl, op, tr, Type.IntegerType, line, col)));
                        }));
                } else {
                    yield Results.combine(
                            check(l, Type.IntegerType, program),
                            check(r, Type.IntegerType, program))
                        .then(pair -> new TypedArithmeticBinaryOperation(
                            pair.getLeft(), op, pair.getRight(),
                            Type.IntegerType, line, col));
                }
            }

            // Arith-Neg:  Γ ⊢ e ⇒ int  ⊢  -e ⇒ int
            case ArithmeticUnaryOperation(
                ArithmeticUnaryOperationType op, Expression operand, int line, int col
            ) -> check(operand, Type.IntegerType, program).then(t ->
                new TypedArithmeticUnaryOperation(op, t, Type.IntegerType, line, col));

            // Bool-Bin:  Γ ⊢ e₁ ⇒ bool  Γ ⊢ e₂ ⇒ bool  ⊢  e₁ ∧ e₂ ⇒ bool
            case BooleanBinaryOperation(
                Expression l, BooleanBinaryOperationType op, Expression r,
                int line, int col
            ) -> Results.combine(
                    check(l, Type.BooleanType, program),
                    check(r, Type.BooleanType, program))
                .then(pair -> new TypedBooleanBinaryOperation(
                    pair.getLeft(), op, pair.getRight(), Type.BooleanType, line, col));

            // Bool-Not:  Γ ⊢ e ⇒ bool  ⊢  !e ⇒ bool
            case BooleanUnaryOperation(
                BooleanUnaryOperationType op, Expression operand, int line, int col
            ) -> check(operand, Type.BooleanType, program).then(t ->
                new TypedBooleanUnaryOperation(op, t, Type.BooleanType, line, col));

            // Cmp-Int / Cmp-Ref
            case ComparisonOperation(
                Expression l, ComparisonOperationType op, Expression r, int line, int col
            ) -> inferCmp(l, op, r, line, col, program);

            // Length:  Γ ⊢ e ⇒ τ[]  ⊢  length(e) ⇒ int
            case LengthExpression(Expression arr, int line, int col) ->
                infer(arr, program).thenResult(t -> {
                    if (t.type() instanceof Type.ArrayType) {
                        return Result.<TypedExpression, SemanticErrorList>ok(
                            new TypedLengthExpression(t, Type.IntegerType, line, col));
                    }
                    return Result.<TypedExpression, SemanticErrorList>err(
                        SemanticErrorList.single(error(
                            "length() requires array type, got " + t.type(), t)));
                });

            // Arr-Lit (synthesis):  e_i ⇒ τ for all i  ⊢  {e₁,…} ⇒ τ[]
            // Empty literal {} synthesizes int[] for back-compat (checking mode
            // gives the precise element type when context is known).
            case ArrayLiteral(List<Expression> elements, int line, int col) ->
                inferArrayLiteral(elements, line, col, program);

            // Arr-Index:  Γ ⊢ e ⇒ τ[]   Γ ⊢ i ⇒ int  ⊢  e[i] ⇒ τ
            case ArrayAccess(Expression arr, Expression idx, int line, int col) ->
                inferArrayAccess(arr, idx, line, col, program);

            // Fn-Call:  Γ(f) = fn (τ₁,…) -> τ'   args ⇐ τᵢ  ⊢  f(args) ⇒ τ'
            case FunctionCall(String name, List<Expression> args, int line, int col) ->
                inferFunctionCall(name, args, line, col, program);

            // Rec-Field:  Γ ⊢ e ⇒ rec C   (f, τ) ∈ schema(C)  ⊢  e.f ⇒ τ
            case FieldAccess(Expression obj, String field, int line, int col) ->
                infer(obj, program).thenResult(to -> fieldType(to, field, line, col)
                    .then(fty -> new TypedFieldAccess(to, field, fty, line, col)));
        };
    }

    private Result<TypedExpression, SemanticErrorList> inferCmp(
        Expression l, ComparisonOperationType op, Expression r, int line, int col,
        TypedProgram program) {
        if (op == ComparisonOperationType.EQUAL || op == ComparisonOperationType.NOT_EQUAL) {
            return infer(l, program).thenResult(tl ->
                check(r, tl.type(), program).thenResult(tr -> {
                    if (!isOrdinaryType(tl.type())) {
                        return Result.<TypedExpression, SemanticErrorList>err(
                            SemanticErrorList.single(error(
                                "Cannot compare non-ordinary types with " + op, tl)));
                    }
                    if (!tl.type().equals(tr.type())) {
                        return Result.<TypedExpression, SemanticErrorList>err(
                            SemanticErrorList.single(error(
                                "Equality comparison type mismatch: " + tl.type()
                                    + " vs " + tr.type(), tl)));
                    }
                    return Result.<TypedExpression, SemanticErrorList>ok(
                        new TypedComparisonOperation(tl, op, tr, Type.BooleanType,
                            line, col));
                }));
        }
        return Results.combine(
                check(l, Type.IntegerType, program),
                check(r, Type.IntegerType, program))
            .then(pair -> new TypedComparisonOperation(
                pair.getLeft(), op, pair.getRight(), Type.BooleanType, line, col));
    }

    private Result<TypedExpression, SemanticErrorList> inferArrayLiteral(
        List<Expression> elements, int line, int col, TypedProgram program) {
        if (elements.isEmpty()) {
            return Result.ok(new TypedArrayLiteral(List.of(),
                new Type.ArrayType(Type.IntegerType, Maybe.none()), line, col, program));
        }
        return infer(elements.getFirst(), program).thenResult(first ->
            Results.traverse(elements.subList(1, elements.size()),
                    elem -> check(elem, first.type(), program))
                .then(rest -> {
                    List<TypedExpression> all = new ArrayList<>(elements.size());
                    all.add(first);
                    all.addAll(rest);
                    return new TypedArrayLiteral(all,
                        new Type.ArrayType(first.type(), Maybe.none()), line, col, program);
                }));
    }

    private Result<TypedExpression, SemanticErrorList> inferArrayAccess(
        Expression arr, Expression idx, int line, int col, TypedProgram program) {
        return Results.combine(infer(arr, program), check(idx, Type.IntegerType, program))
            .thenResult(pair -> {
                TypedExpression tarr = pair.getLeft();
                TypedExpression tidx = pair.getRight();
                if (tarr.type() instanceof Type.ArrayType(Type baseType, Maybe<TypedExpression> _)) {
                    return Result.<TypedExpression, SemanticErrorList>ok(
                        new TypedArrayAccess(tarr, tidx, baseType, line, col));
                }
                return Result.<TypedExpression, SemanticErrorList>err(
                    SemanticErrorList.single(error(
                        "Array access requires array type, got " + tarr.type(), tarr)));
            });
    }

    private Result<TypedExpression, SemanticErrorList> inferFunctionCall(
        String name, List<Expression> args, int line, int col, TypedProgram program) {
        return lookupOrErr(name, line, col).thenResult(sigma -> {
            if (!(sigma instanceof Type.FnType(List<Type> paramTypes, List<Type> retTypes))) {
                return Result.<TypedExpression, SemanticErrorList>err(
                    SemanticErrorList.single(error(name + " is not a function", line, col)));
            }
            if (retTypes.size() != 1) {
                return Result.<TypedExpression, SemanticErrorList>err(
                    SemanticErrorList.single(error(
                        "Function " + name + " used in expression context must return "
                            + "exactly one value, returns " + retTypes.size(), line, col)));
            }
            return checkArguments(name, paramTypes, args, line, col, program)
                .then(typedArgs -> new TypedFunctionCall(name, typedArgs,
                    retTypes.getFirst(), line, col));
        });
    }

    private Result<Type, SemanticErrorList> fieldType(TypedExpression obj, String field,
        int line, int col) {
        if (!(obj.type() instanceof Type.RecordType(String name))) {
            return Result.err(SemanticErrorList.single(error(
                "Field access requires a record type, got " + obj.type(), obj)));
        }
        Maybe<List<Pair<String, Type>>> maybeFields = ctx.recordFields(name);
        if (!(maybeFields instanceof Maybes.Some<List<Pair<String, Type>>>(
            List<Pair<String, Type>> fields
        ))) {
            return Result.err(SemanticErrorList.single(
                error("Unknown record type: " + name, line, col)));
        }
        for (Pair<String, Type> f : fields) {
            if (f.getLeft().equals(field)) {
                return Result.ok(f.getRight());
            }
        }
        return Result.err(SemanticErrorList.single(
            error("Record " + name + " has no field " + field, line, col)));
    }


    // Checking: Γ ⊢ e ⇐ τ. Specializes synthesis for polymorphic literals.
    Result<TypedExpression, SemanticErrorList> check(Expression e, Type expected,
        TypedProgram program) {
        return switch (e) {
            // Lit-Null:  τ ∈ {τ[], rec C}  ⊢  null ⇐ τ
            case NullLiteral(int line, int col) -> {
                if (expected instanceof Type.ArrayType
                    || expected instanceof Type.RecordType) {
                    yield Result.ok(new TypedNullLiteral(expected, line, col));
                }
                yield err("null cannot have non-reference type " + expected, line, col);
            }

            // Arr-Lit (checking mode): propagate element type into each element.
            case ArrayLiteral(List<Expression> elements, int line, int col)
                when expected instanceof Type.ArrayType(Type elemType, var _) ->
                Results.traverse(elements, elem -> check(elem, elemType, program))
                    .then(typedElements -> new TypedArrayLiteral(
                        typedElements, expected, line, col, program));

            // Arr-Index (checking mode): if e[i] ⇐ τ, then e ⇐ τ[].
            case ArrayAccess(Expression arr, Expression idx, int line, int col) ->
                Results.combine(
                        check(arr, new Type.ArrayType(expected, Maybe.none()), program),
                        check(idx, Type.IntegerType, program))
                    .thenResult(pair -> {
                        TypedExpression tarr = pair.getLeft();
                        if (tarr.type() instanceof Type.ArrayType(Type baseType, var _)) {
                            return Result.<TypedExpression, SemanticErrorList>ok(
                                new TypedArrayAccess(tarr, pair.getRight(), baseType,
                                    line, col));
                        }
                        return Result.<TypedExpression, SemanticErrorList>err(
                            SemanticErrorList.single(error(
                                "Array access requires array type, got "
                                    + tarr.type(), tarr)));
                    });

            // Arr-Concat (checking mode): both sides take the expected array type.
            case ArithmeticBinaryOperation(
                Expression l, ArithmeticBinaryOperationType op, Expression r,
                int line, int col
            ) when op == ArithmeticBinaryOperationType.PLUS
                && expected instanceof Type.ArrayType ->
                Results.combine(
                        check(l, expected, program),
                        check(r, expected, program))
                    .then(pair -> new TypedArithmeticBinaryOperation(
                        pair.getLeft(), op, pair.getRight(), expected, line, col));

            // Default: synthesize, then assert equality.
            default -> infer(e, program).thenResult(t ->
                t.type().equals(expected)
                    ? Result.<TypedExpression, SemanticErrorList>ok(t)
                    : Result.<TypedExpression, SemanticErrorList>err(SemanticErrorList.single(
                        error("Type mismatch: expected " + expected
                            + " but got " + t.type(), t))));
        };
    }

    // Statements: Γ ⊢ s ⇒ R.
    Result<TypedStatement, SemanticErrorList> checkStatement(
        Statement stmt, TypedProgram program) {
        return switch (stmt) {
            // Empty / Seq:  R = lub of last component, none-of-prefix is void.
            case Block(List<Statement> stmts, int line, int col) ->
                checkBlock(stmts, line, col, program);

            // If:  Γ ⊢ e ⇐ bool   Γ ⊢ s ⇒ _   ⊢  if e s ⇒ unit
            case IfStatement(Expression cond, Statement body, int line, int col) ->
                Results.combine(
                        check(cond, Type.BooleanType, program),
                        checkStatement(body, program))
                    .then(p -> new TypedIfStatement(p.getLeft(), p.getRight(),
                        Type.UNIT, line, col));

            // IfElse:  R = lub(R₁, R₂)
            case IfElseStatement(
                Expression cond, Statement ifBody, Statement elseBody, int line, int col
            ) -> Results.combine(
                    check(cond, Type.BooleanType, program),
                    Results.combine(
                        checkStatement(ifBody, program),
                        checkStatement(elseBody, program)))
                .then(pair -> {
                    var bodies = pair.getRight();
                    Type r = TypingContext.lub(
                        bodies.getLeft().resultType(),
                        bodies.getRight().resultType());
                    return new TypedIfElseStatement(
                        pair.getLeft(), bodies.getLeft(), bodies.getRight(),
                        r, pair.getLeft().line(), pair.getLeft().column());
                });

            // While: result is unit
            case WhileStatement(Expression cond, Statement body, int line, int col) ->
                Results.combine(
                        check(cond, Type.BooleanType, program),
                        checkStatement(body, program))
                    .then(pair -> new TypedWhileStatement(pair.getLeft(), pair.getRight(),
                        Type.UNIT, pair.getLeft().line(), pair.getLeft().column()));

            // Return: result is void
            case ReturnStatement(List<Expression> values, int line, int col) ->
                checkReturn(values, line, col, program);

            // Pr-Call: result is unit
            case ProcedureCall(String name, List<Expression> args, int line, int col) ->
                checkProcedureCall(name, args, line, col, program);

            // Assignment: result is unit. Eliminates ctx.copy() by deferring binds.
            case Assignment(
                List<AssignmentTarget> targets, List<Expression> values, int line, int col
            ) -> checkAssignment(targets, values, line, col, program);

            // VarDecl / VarInit: result is unit.
            case VariableDeclaration(
                List<VariableDeclarator> declarators, var initializer, int line, int col
            ) -> checkVarDecl(declarators, initializer, line, col, program);

            // Break: result is void.
            case BreakStatement(int line, int col) ->
                Result.ok(new TypedBreakStatement(Type.VOID, line, col));
        };
    }

    private Result<TypedStatement, SemanticErrorList> checkBlock(
        List<Statement> stmts, int line, int col, TypedProgram program) {
        if (stmts.isEmpty()) {
            return Result.ok(new TypedBlock(List.of(), Type.UNIT, line, col));
        }
        ctx.enterScope();
        List<TypedStatement> typed = new ArrayList<>();
        Maybe<SemanticErrorList> errs = Maybe.none();
        Type lastResult = Type.UNIT;
        for (int i = 0; i < stmts.size(); i++) {
            Result<TypedStatement, SemanticErrorList> r = checkStatement(stmts.get(i), program);
            if (r instanceof Result.Ok<TypedStatement, SemanticErrorList>(TypedStatement ts)) {
                typed.add(ts);
                if (i == stmts.size() - 1) {
                    lastResult = ts.resultType();
                } else if (ts.resultType() instanceof Type.VoidType) {
                    SemanticErrorList unreachable = SemanticErrorList.single(error(
                        "Unreachable code after statement that never returns", ts));
                    errs = Maybe.some(errs.then(prev -> prev.combine(unreachable))
                        .orElse(unreachable));
                }
            } else {
                SemanticErrorList e =
                    ((Result.Err<TypedStatement, SemanticErrorList>) r).error();
                errs = Maybe.some(errs.then(prev -> prev.combine(e)).orElse(e));
            }
        }
        ctx.leaveScope();
        if (errs instanceof Maybes.Some<SemanticErrorList>(SemanticErrorList accumulated)) {
            return Result.err(accumulated);
        }
        return Result.ok(new TypedBlock(typed, lastResult, line, col));
    }

    private Result<TypedStatement, SemanticErrorList> checkReturn(
        List<Expression> values, int line, int col, TypedProgram program) {
        return lookupOrErr(RETURN_KEY, line, col).thenResult(retMarker -> {
            if (!(retMarker instanceof Type.RetType(List<Type> expectedTypes))) {
                return Result.<TypedStatement, SemanticErrorList>err(
                    SemanticErrorList.single(error("Return outside of function",
                        line, col)));
            }
            if (values.size() != expectedTypes.size()) {
                return Result.<TypedStatement, SemanticErrorList>err(
                    SemanticErrorList.single(error(
                        "Return arity mismatch: expected " + expectedTypes.size()
                            + " values, got " + values.size(), line, col)));
            }
            List<Result<TypedExpression, SemanticErrorList>> typedValues = new ArrayList<>();
            for (int i = 0; i < values.size(); i++) {
                typedValues.add(check(values.get(i), expectedTypes.get(i), program)
                    .mapErr(TypeChecker::asReturnTypeMismatch));
            }
            return Results.sequence(typedValues).then(typed ->
                (TypedStatement) new TypedReturnStatement(typed, Type.VOID, line, col));
        });
    }

    /// Rewrites generic "Type mismatch" error messages into "Return type mismatch"
    /// so that callers see a domain-specific phrasing for return-statement failures.
    private static SemanticErrorList asReturnTypeMismatch(SemanticErrorList errs) {
        List<SemanticException> remapped = new ArrayList<>(errs.errors().size());
        for (SemanticException ex : errs.errors()) {
            String msg = ex.getMessage();
            if (msg.startsWith("Type mismatch")) {
                msg = "Return type mismatch" + msg.substring("Type mismatch".length());
                remapped.add(new SemanticException(msg, ex.getLine(), ex.getCol()));
            } else {
                remapped.add(ex);
            }
        }
        return new SemanticErrorList(remapped);
    }

    private Result<TypedStatement, SemanticErrorList> checkProcedureCall(
        String name, List<Expression> args, int line, int col, TypedProgram program) {
        return lookupOrErr(name, line, col).thenResult(sigma -> {
            if (!(sigma instanceof Type.FnType(List<Type> paramTypes, List<Type> retTypes))) {
                return Result.<TypedStatement, SemanticErrorList>err(
                    SemanticErrorList.single(error(
                        name + " is not a function/procedure", line, col)));
            }
            if (!retTypes.isEmpty()) {
                return Result.<TypedStatement, SemanticErrorList>err(
                    SemanticErrorList.single(error(
                        name + " is a function, not a procedure (returns values)",
                        line, col)));
            }
            return checkArguments(name, paramTypes, args, line, col, program)
                .then(typedArgs -> (TypedStatement) new TypedProcedureCall(
                    name, typedArgs, Type.UNIT, line, col));
        });
    }

    // Assignment (no ctx.copy()): resolve targets → check values → bind decls.
    private Result<TypedStatement, SemanticErrorList> checkAssignment(
        List<AssignmentTarget> targets, List<Expression> values,
        int line, int col, TypedProgram program) {
        // Special case: single fn-call RHS (m-targets : 1-value) for multi-return.
        if (values.size() == 1 && values.getFirst() instanceof FunctionCall fc) {
            return checkAssignFromCall(targets, fc, program);
        }
        if (targets.size() != values.size()) {
            return err("Assignment arity mismatch: " + targets.size()
                + " targets but " + values.size() + " values",
                values.isEmpty() ? targets.getFirst() : values.getFirst());
        }
        // Top-level global initializers must be literals compatible with the type.
        for (int i = 0; i < targets.size(); i++) {
            if (targets.get(i) instanceof DeclarationTarget(
                String _, ASTNode.Type declType, boolean global, int dl, int dc
            ) && global) {
                Result<Type, SemanticErrorList> resolved = resolveTypeR(declType);
                if (resolved instanceof Result.Ok<Type, SemanticErrorList>(Type expected)) {
                    Expression initExpr = values.get(i);
                    if (!isAllowedGlobalInitializer(expected, initExpr)) {
                        return Result.err(SemanticErrorList.single(error(
                            "Global initializer must be a literal compatible with "
                                + expected, initExpr)));
                    }
                }
            }
        }
        return checkAssignParallel(targets, values, program);
    }

    /// Multi-return form: `t1, ..., tn = f(...)`.
    private Result<TypedStatement, SemanticErrorList> checkAssignFromCall(
        List<AssignmentTarget> targets, FunctionCall fc, TypedProgram program) {
        return lookupOrErr(fc.name(), fc.line(), fc.column()).thenResult(sigma -> {
            if (!(sigma instanceof Type.FnType(List<Type> paramTypes, List<Type> retTypes))) {
                return Result.<TypedStatement, SemanticErrorList>err(
                    SemanticErrorList.single(error(fc.name() + " is not a function", fc)));
            }
            if (targets.size() != retTypes.size() && !(targets.size() == 1
                && retTypes.size() == 1)) {
                if (retTypes.size() != targets.size()) {
                    return Result.<TypedStatement, SemanticErrorList>err(
                        SemanticErrorList.single(error(
                            "Multi-assign arity mismatch: " + targets.size()
                                + " targets but function returns " + retTypes.size(),
                            fc)));
                }
            }
            // Reject globals on multi-return form.
            for (AssignmentTarget t : targets) {
                if (t instanceof DeclarationTarget(
                    String _, ASTNode.Type _, boolean global, int _, int _
                ) && global) {
                    return Result.<TypedStatement, SemanticErrorList>err(
                        SemanticErrorList.single(error(
                            "Global initializers may not be function calls", fc)));
                }
            }
            // Resolve targets without binding declared names (no copy needed since
            // the RHS is already a single function call independent of these names).
            return resolveTargets(targets, Maybe.some(retTypes), program).thenResult(targetInfo ->
                checkArguments(fc.name(), paramTypes, fc.arguments(),
                    fc.line(), fc.column(), program).then(typedArgs -> {
                    bindAllDeclarations(targetInfo);
                    if (targetInfo.size() == 1 && targetInfo.getFirst().target
                        instanceof TypedUnderscoreTarget) {
                        // Single-target form: `_ = f()` carries the actual return
                        // type on its underscore (matches the legacy shape).
                        return (TypedStatement) new TypedAssignment(
                            List.of(new TypedUnderscoreTarget(retTypes.getFirst(),
                                targets.getFirst().line(), targets.getFirst().column())),
                            List.of(new TypedFunctionCall(fc.name(), typedArgs,
                                retTypes.getFirst(), fc.line(), fc.column())),
                            Type.UNIT, targets.getFirst().line(),
                            targets.getFirst().column());
                    }
                    Type rtype = retTypes.size() == 1 ? retTypes.getFirst() : Type.UNIT;
                    return (TypedStatement) new TypedAssignment(
                        targetInfo.stream().map(ti -> ti.target).toList(),
                        List.of(new TypedFunctionCall(fc.name(), typedArgs, rtype,
                            fc.line(), fc.column())),
                        Type.UNIT, targets.getFirst().line(),
                        targets.getFirst().column());
                }));
        });
    }

    /// Parallel form: `t1, ..., tn = e1, ..., en`. Same rule structure for n=1
    /// and n>1; this is what removes the need for `ctx.copy()`.
    private Result<TypedStatement, SemanticErrorList> checkAssignParallel(
        List<AssignmentTarget> targets, List<Expression> values, TypedProgram program) {
        // Phase 1: resolve target types without binding declared names.
        Result<List<TargetInfo>, SemanticErrorList> targetsR =
            resolveTargets(targets, Maybe.none(), program);
        // Phase 2 + 3 happen inside the bind below.
        return targetsR.thenResult(targetInfos -> {
            // Phase 2: check each value under the original Γ.
            List<Result<TypedExpression, SemanticErrorList>> valR = new ArrayList<>();
            for (int i = 0; i < values.size(); i++) {
                TargetInfo ti = targetInfos.get(i);
                if (ti.target instanceof TypedUnderscoreTarget(Type _t, int l, int c)) {
                    valR.add(infer(values.get(i), program));
                } else {
                    valR.add(check(values.get(i), ti.target.type(), program));
                }
            }
            return Results.sequence(valR).thenResult(typedValues -> {
                // Re-stamp underscore targets with the synthesized RHS type and
                // verify type-equal targets where the user hasn't asked for `_`.
                List<TypedAssignmentTarget> finalTargets = new ArrayList<>();
                List<SemanticException> mismatchErrs = new ArrayList<>();
                for (int i = 0; i < targetInfos.size(); i++) {
                    TargetInfo ti = targetInfos.get(i);
                    TypedExpression v = typedValues.get(i);
                    if (ti.target instanceof TypedUnderscoreTarget(
                        Type _t, int l, int c
                    )) {
                        finalTargets.add(new TypedUnderscoreTarget(v.type(), l, c));
                    } else {
                        if (!ti.target.type().equals(v.type())) {
                            mismatchErrs.add(error(
                                "Assignment type mismatch at position " + i
                                    + ": expected " + ti.target.type()
                                    + " but got " + v.type(), v));
                        }
                        finalTargets.add(ti.target);
                    }
                }
                if (!mismatchErrs.isEmpty()) {
                    return Result.<TypedStatement, SemanticErrorList>err(
                        new SemanticErrorList(mismatchErrs));
                }
                // Phase 3: bind declared names now.
                bindAllDeclarations(targetInfos);
                return Result.<TypedStatement, SemanticErrorList>ok(
                    new TypedAssignment(finalTargets, typedValues, Type.UNIT,
                        finalTargets.getFirst().line(),
                        finalTargets.getFirst().column()));
            });
        });
    }

    /// Result of phase 1: a resolved typed target plus, for declarations, the
    /// info needed to bind it later. Non-declaration targets carry `Maybe.none()`.
    private record TargetInfo(TypedAssignmentTarget target, Maybe<String> declName) {
    }

    private Result<List<TargetInfo>, SemanticErrorList> resolveTargets(
        List<AssignmentTarget> targets, Maybe<List<Type>> expectedFromCall,
        TypedProgram program) {
        Set<String> declaredHere = new HashSet<>();
        List<Result<TargetInfo, SemanticErrorList>> results = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            AssignmentTarget target = targets.get(i);
            int idx = i;
            Maybe<Type> expected = expectedFromCall.thenMaybe(list ->
                idx < list.size() ? Maybe.some(list.get(idx)) : Maybe.none());
            results.add(resolveTarget(target, expected, declaredHere, program));
        }
        return Results.sequence(results);
    }

    private Result<TargetInfo, SemanticErrorList> resolveTarget(
        AssignmentTarget target, Maybe<Type> expectedTypeFromCall,
        Set<String> declaredHere, TypedProgram program) {
        return switch (target) {
            case IdentifierTarget(String name, int line, int col) ->
                lookupOrErr(name, line, col).thenResult(sigma -> {
                    if (sigma instanceof Type.VarType(Type inner)) {
                        if (expectedTypeFromCall instanceof Maybes.Some<Type>(Type expected)
                            && !inner.equals(expected)) {
                            return Result.<TargetInfo, SemanticErrorList>err(
                                SemanticErrorList.single(error(
                                    "Multi-assign type mismatch for " + name
                                        + ": expected " + expected + " but variable is "
                                        + inner, target)));
                        }
                        return Result.<TargetInfo, SemanticErrorList>ok(new TargetInfo(
                            new TypedIdentifierTarget(name, inner, line, col),
                            Maybe.none()));
                    }
                    return Result.<TargetInfo, SemanticErrorList>err(SemanticErrorList.single(
                        error("Cannot assign to non-variable " + name, target)));
                });
            case ArrayAccessTarget(Expression arr, Expression idx, int line, int col) ->
                Results.combine(infer(arr, program), check(idx, Type.IntegerType, program))
                    .thenResult(pair -> {
                        if (pair.getLeft().type() instanceof Type.ArrayType(
                            Type baseType, var _
                        )) {
                            if (expectedTypeFromCall instanceof Maybes.Some<Type>(
                                Type expected
                            ) && !baseType.equals(expected)) {
                                return Result.<TargetInfo, SemanticErrorList>err(
                                    SemanticErrorList.single(error(
                                        "Multi-assign type mismatch: expected "
                                            + expected + " but array element type is "
                                            + baseType, pair.getLeft())));
                            }
                            return Result.<TargetInfo, SemanticErrorList>ok(new TargetInfo(
                                new TypedArrayAccessTarget(pair.getLeft(),
                                    pair.getRight(), baseType, line, col), Maybe.none()));
                        }
                        return Result.<TargetInfo, SemanticErrorList>err(
                            SemanticErrorList.single(error(
                                "Array access target requires array type, got "
                                    + pair.getLeft().type(), pair.getLeft())));
                    });
            case FieldAccessTarget(Expression obj, String field, int line, int col) ->
                infer(obj, program).thenResult(to ->
                    fieldType(to, field, line, col).thenResult(fty -> {
                        if (expectedTypeFromCall instanceof Maybes.Some<Type>(Type expected)
                            && !fty.equals(expected)) {
                            return Result.<TargetInfo, SemanticErrorList>err(
                                SemanticErrorList.single(error(
                                    "Multi-assign type mismatch for field " + field
                                        + ": expected " + expected + " but field is "
                                        + fty, obj)));
                        }
                        return Result.<TargetInfo, SemanticErrorList>ok(new TargetInfo(
                            new TypedFieldAccessTarget(to, field, fty, line, col),
                            Maybe.none()));
                    }));
            case UnderscoreTarget(int line, int col) ->
                Result.ok(new TargetInfo(new TypedUnderscoreTarget(Type.UNIT, line, col),
                    Maybe.none()));
            case DeclarationTarget(
                String name, ASTNode.Type type, boolean global, int line, int col
            ) -> {
                if (ctx.isDefined(name) || !declaredHere.add(name)) {
                    yield err("Duplicate variable: " + name, target);
                }
                if (hasSizedDimension(type)) {
                    yield err("Cannot initialize a sized array variable", target);
                }
                yield resolveTypeR(type).thenResult(resolved -> {
                    if (global && resolved instanceof Type.ArrayType) {
                        return Result.<TargetInfo, SemanticErrorList>err(
                            SemanticErrorList.single(error(
                                "Global variable declared with initializer may "
                                    + "not have array type", target)));
                    }
                    if (expectedTypeFromCall instanceof Maybes.Some<Type>(Type expected)
                        && !resolved.equals(expected)) {
                        return Result.<TargetInfo, SemanticErrorList>err(
                            SemanticErrorList.single(error(
                                "Multi-assign type mismatch for " + name
                                    + ": expected " + expected + " but declared as "
                                    + resolved, target)));
                    }
                    return Result.<TargetInfo, SemanticErrorList>ok(new TargetInfo(
                        new TypedDeclarationTarget(name, resolved, line, col),
                        Maybe.some(name)));
                });
            }
        };
    }

    private void bindAllDeclarations(List<TargetInfo> targetInfos) {
        for (TargetInfo ti : targetInfos) {
            if (ti.declName.isPresent() && ti.target instanceof TypedDeclarationTarget(
                String name, Type type, int _, int _
            )) {
                ctx.bind(name, new Type.VarType(type));
            }
        }
    }

    // Variable declaration: `τ x [, τ y, ...] [= initializer]`.
    private Result<TypedStatement, SemanticErrorList> checkVarDecl(
        List<VariableDeclarator> declarators, Maybe<Expression> initializer,
        int line, int col, TypedProgram program) {
        if (declarators.size() == 1
            && initializer instanceof Maybes.Some<Expression>(Expression init)) {
            VariableDeclarator decl = declarators.getFirst();
            if (hasSizedDimension(decl.type())) {
                return err("Cannot initialize a sized array variable", decl);
            }
            if (ctx.isDefined(decl.name())) {
                return err("Duplicate variable: " + decl.name(), decl);
            }
            return resolveTypeR(decl.type()).thenResult(declType ->
                check(init, declType, program).then(typedInit -> {
                    ctx.bind(decl.name(), new Type.VarType(declType));
                    return (TypedStatement) new TypedVariableDeclaration(
                        List.of(new TypedVariableDeclarator(decl.name(), declType,
                            decl.line(), decl.column())),
                        Maybe.some(typedInit), Type.UNIT,
                        decl.line(), decl.column());
                }));
        }
        // Multiple decls (with or without function-call initializer).
        return checkMultiDecl(declarators, initializer, line, col, program);
    }

    private Result<TypedStatement, SemanticErrorList> checkMultiDecl(
        List<VariableDeclarator> declarators, Maybe<Expression> initializer,
        int line, int col, TypedProgram program) {
        // Resolve all declarator types (and check fixed-size dimensions). Don't
        // bind names yet — the initializer expression is type-checked first.
        List<Result<TypedVariableDeclarator, SemanticErrorList>> declResults =
            new ArrayList<>();
        for (VariableDeclarator decl : declarators) {
            if (ctx.isDefined(decl.name())) {
                declResults.add(err("Duplicate variable: " + decl.name(), decl));
                continue;
            }
            declResults.add(resolveTypeR(decl.type()).thenResult(t -> {
                Result<Void, SemanticErrorList> dimCheck = checkArrayDimensions(
                    decl.type(), program);
                return dimCheck.then(_ -> new TypedVariableDeclarator(
                    decl.name(), t, decl.line(), decl.column()));
            }));
        }
        return Results.sequence(declResults).thenResult(typedDeclarators -> {
            if (initializer instanceof Maybes.Some<Expression>(Expression init)) {
                if (!(init instanceof FunctionCall fc)) {
                    return Result.<TypedStatement, SemanticErrorList>err(
                        SemanticErrorList.single(error(
                            "Multiple variable declaration requires function call "
                                + "initializer", declarators.getFirst())));
                }
                return lookupOrErr(fc.name(), fc.line(), fc.column()).thenResult(sigma -> {
                    if (!(sigma instanceof Type.FnType(
                        List<Type> paramTypes, List<Type> retTypes
                    ))) {
                        return Result.<TypedStatement, SemanticErrorList>err(
                            SemanticErrorList.single(error(fc.name() + " is not a function",
                                fc)));
                    }
                    if (retTypes.size() != declarators.size()) {
                        return Result.<TypedStatement, SemanticErrorList>err(
                            SemanticErrorList.single(error(
                                "Declaration init arity mismatch: " + declarators.size()
                                    + " variables but function returns " + retTypes.size(),
                                fc)));
                    }
                    List<SemanticException> typeErrs = new ArrayList<>();
                    for (int i = 0; i < declarators.size(); i++) {
                        VariableDeclarator decl = declarators.get(i);
                        if (hasSizedDimension(decl.type())) {
                            typeErrs.add(error(
                                "Cannot initialize a sized array variable", decl));
                            continue;
                        }
                        Type expected = typedDeclarators.get(i).type();
                        if (!expected.equals(retTypes.get(i))) {
                            typeErrs.add(error(
                                "Declaration init type mismatch for " + decl.name()
                                    + ": expected " + expected + " but got "
                                    + retTypes.get(i), decl));
                        }
                    }
                    if (!typeErrs.isEmpty()) {
                        return Result.<TypedStatement, SemanticErrorList>err(
                            new SemanticErrorList(typeErrs));
                    }
                    return checkArguments(fc.name(), paramTypes, fc.arguments(),
                        fc.line(), fc.column(), program).then(typedArgs -> {
                        for (TypedVariableDeclarator td : typedDeclarators) {
                            ctx.bind(td.name(), new Type.VarType(td.type()));
                        }
                        return (TypedStatement) new TypedVariableDeclaration(
                            typedDeclarators,
                            Maybe.some(new TypedFunctionCall(fc.name(), typedArgs,
                                Type.UNIT, fc.line(), fc.column())),
                            Type.UNIT, declarators.getFirst().line(),
                            declarators.getFirst().column());
                    });
                });
            }
            for (TypedVariableDeclarator td : typedDeclarators) {
                ctx.bind(td.name(), new Type.VarType(td.type()));
            }
            return Result.<TypedStatement, SemanticErrorList>ok(
                new TypedVariableDeclaration(typedDeclarators, Maybe.none(), Type.UNIT,
                    declarators.getFirst().line(), declarators.getFirst().column()));
        });
    }

    // Type resolution: ASTNode.Type → semantic Type.
    Result<Type, SemanticErrorList> resolveTypeR(ASTNode.Type astType) {
        return switch (astType) {
            case IntType _ -> Result.ok(Type.IntegerType);
            case BoolType _ -> Result.ok(Type.BooleanType);
            case ArrayType(ASTNode.Type base, Maybe<Expression> size, int _, int _) ->
                resolveTypeR(base).thenResult(b -> {
                    Result<Maybe<TypedExpression>, SemanticErrorList> sizeR =
                        size instanceof Maybes.Some<Expression>(Expression sz)
                            ? infer(sz, emptyProgram()).then(Maybe::from)
                            : Result.ok(Maybe.none());
                    return sizeR.then(s -> (Type) new Type.ArrayType(b, s));
                });
            case ASTNode.RecordType(String name, int line, int col) -> {
                if (!ctx.isRecordDefined(name)) {
                    yield err("Unknown record type: " + name, line, col);
                }
                yield Result.ok((Type) new Type.RecordType(name));
            }
        };
    }

    private Result<Void, SemanticErrorList> checkArrayDimensions(
        ASTNode.Type astType, TypedProgram program) {
        if (astType instanceof ArrayType(
            ASTNode.Type base, Maybe<Expression> size, int _, int _
        )) {
            Result<Void, SemanticErrorList> baseR = checkArrayDimensions(base, program);
            if (size instanceof Maybes.Some<Expression>(Expression sz)) {
                return Results.combine(baseR, check(sz, Type.IntegerType, program))
                    .then(_ -> null);
            }
            return baseR;
        }
        return Result.ok(null);
    }

    // Imports.
    Result<Void, SemanticErrorList> resolveImportsIntoContextR(List<String> imports) {
        Set<String> visited = new HashSet<>();
        Set<String> visiting = new HashSet<>();
        return Results.traverse(imports,
            m -> resolveSingleImportR(m, visited, visiting)).then(_ -> null);
    }

    private Result<Void, SemanticErrorList> resolveSingleImportR(String moduleName,
        Set<String> visited, Set<String> visiting) {
        if (moduleName.equals(selfModuleName)) {
            return Result.ok(null);
        }
        if (visited.contains(moduleName) || visiting.contains(moduleName)) {
            return Result.ok(null);
        }
        visiting.add(moduleName);
        return getDefinitionsFromInterfaceFileR(moduleName).thenResult(info ->
            Results.traverse(info.imports(),
                    m -> resolveSingleImportR(m, visited, visiting))
                .thenResult(_ -> registerInterfaceRecords(info))
                .thenResult(_ -> checkNoDuplicateFunctionNamesInInterfaceR(info))
                .thenResult(_ -> bindInterfaceSignatures(info))
                .then(_ -> {
                    visiting.remove(moduleName);
                    visited.add(moduleName);
                    return null;
                }));
    }

    private Result<Void, SemanticErrorList> registerInterfaceRecords(InterfaceInfo info) {
        for (RecordDefinition rd : info.records()) {
            if (!ctx.isRecordDefined(rd.name())) {
                ctx.defineRecord(rd.name(), List.of());
            }
        }
        return Results.traverse(info.records(), rd ->
            Results.traverse(rd.fields(),
                    fd -> resolveTypeR(fd.type()).then(t -> Pair.create(fd.name(), t)))
                .thenResult(fields -> {
                    ctx.defineRecord(rd.name(), fields);
                    List<Type> paramTypes = fields.stream().map(Pair::getRight).toList();
                    return bindOrVerifyFunctionR(rd.name(),
                        new Type.FnType(paramTypes,
                            List.of(new Type.RecordType(rd.name()))),
                        rd.line(), rd.column());
                })).then(_ -> null);
    }

    private Result<Void, SemanticErrorList> bindInterfaceSignatures(InterfaceInfo info) {
        return Results.traverse(info.signatures(), signature -> {
            Result<List<Type>, SemanticErrorList> paramsR =
                Results.traverse(signature.parameters(), p -> resolveTypeR(p.type()));
            Result<List<Type>, SemanticErrorList> retsR =
                Results.traverse(signature.returnTypes(), this::resolveTypeR);
            return Results.combine(paramsR, retsR).thenResult(pair ->
                bindOrVerifyFunctionR(signature.name(),
                    new Type.FnType(pair.getLeft(), pair.getRight()),
                    signature.line(), signature.column()));
        }).then(_ -> null);
    }

    Result<InterfaceInfo, SemanticErrorList> getDefinitionsFromInterfaceFileR(
        String moduleName) {
        Maybe<Path> interfacePath = fileController.resolveInterfaceFile(moduleName);
        if (!interfacePath.isPresent()) {
            Maybe<Path> rhPath = fileController.resolveRhoSourceModuleFile(moduleName);
            if (rhPath.isPresent()) {
                return generateInterfaceFromSourceR(rhPath.orElse(null));
            }
            return err("Could not find interface file: " + moduleName + ".eti", 0, 0);
        }
        return parseInterfaceFromPathR(interfacePath.orElse(null));
    }

    private Result<InterfaceInfo, SemanticErrorList> generateInterfaceFromSourceR(Path path) {
        Maybe<String> fileContents = fileController.readString(path);
        if (!fileContents.isPresent()) {
            return err("Could not read source file: " + path, 0, 0);
        }
        Symbol parsed;
        try {
            Lexer lexer = new Lexer(new StringReader(fileContents.orElse("")));
            Parser parser = new Parser(lexer);
            parsed = parser.parse();
        } catch (Exception e) {
            return err("Failed to parse source file " + path + ": " + e.getMessage(), 0, 0);
        }
        if (parsed.value instanceof Interface(
            List<MethodSignature> sigs, List<RecordDefinition> recs, int _, int _
        )) {
            return Result.ok(new InterfaceInfo(List.of(), sigs, recs));
        }
        if (parsed.value instanceof ASTNode.Program(
            List<UseStatement> uses, List<ASTNode> defs, int _, int _
        )) {
            List<String> imports = uses.stream().map(UseStatement::moduleName).toList();
            List<MethodSignature> sigs = new ArrayList<>();
            List<RecordDefinition> recs = new ArrayList<>();
            for (ASTNode node : defs) {
                if (node instanceof FunctionDefinition fd) {
                    sigs.add(new MethodSignature(
                        fd.name(), fd.parameters(), fd.returnTypes(),
                        fd.line(), fd.column()));
                } else if (node instanceof RecordDefinition rd) {
                    recs.add(rd);
                }
            }
            return Result.ok(new InterfaceInfo(imports, sigs, recs));
        }
        return err("Unexpected source file shape for " + path, 0, 0);
    }

    private Result<InterfaceInfo, SemanticErrorList> parseInterfaceFromPathR(Path path) {
        Maybe<String> fileContents = fileController.readString(path);
        if (!fileContents.isPresent()) {
            return err("Could not read interface file: " + path, 0, 0);
        }
        Symbol parsed;
        try {
            Lexer lexer = new Lexer(new StringReader(fileContents.orElse("")));
            Parser parser = new Parser(lexer);
            parsed = parser.parse();
        } catch (Exception e) {
            return err("Failed to parse interface file " + path + ": " + e.getMessage(), 0, 0);
        }
        if (parsed.value instanceof Interface(
            List<MethodSignature> signatures, List<RecordDefinition> records,
            int _, int _
        )) {
            return Result.ok(new InterfaceInfo(List.of(), signatures, records));
        }
        if (parsed.value instanceof ASTNode.Program(
            List<UseStatement> uses, List<ASTNode> defs, int _, int _
        )) {
            if (!defs.isEmpty()) {
                return err("Interface file " + path + " contains definitions",
                    defs.getFirst().line(), defs.getFirst().column());
            }
            List<String> imports = uses.stream().map(UseStatement::moduleName).toList();
            return Result.ok(new InterfaceInfo(imports, List.of(), List.of()));
        }
        return err("Unexpected interface AST shape for " + path, 0, 0);
    }

    /**
     * Validates that the supplied {@code rh} typed program is consistent with this module's
     * {@code .ri} interface file (if one exists). No-ops when no {@code .ri} file is found.
     *
     * @throws InterfaceMismatchException if a function signature or record prefix does not match
     * @throws SemanticException          if a type in the {@code .ri} cannot be resolved
     */
    public void validateAgainstRhoInterface(String moduleName, TypedProgram rh)
            throws InterfaceMismatchException, SemanticException {
        Maybe<Path> riPath = fileController.resolveRhoInterfaceFile(moduleName);
        if (!riPath.isPresent()) {
            return;
        }

        InterfaceInfo ri = parseInterfaceFromPathR(riPath.orElse(null))
            .orElseThrow(SemanticErrorList::first);

        Map<String, TypedASTNode.TypedFunctionDefinition> rhFuncs = new java.util.HashMap<>();
        Map<String, TypedASTNode.TypedRecordDefinition> rhRecs = new java.util.HashMap<>();
        TypedProgram dummy = new TypedProgram(List.of());
        for (var def : rh.definitions()) {
            if (def instanceof TypedASTNode.TypedFunctionDefinition fd) {
                rhFuncs.put(fd.name(), fd);
            } else if (def instanceof TypedASTNode.TypedRecordDefinition rd) {
                rhRecs.put(rd.name(), rd);
            }
        }

        for (MethodSignature sig : ri.signatures()) {
            TypedASTNode.TypedFunctionDefinition rhFunc = rhFuncs.get(sig.name());
            if (rhFunc == null) {
                throw new InterfaceMismatchException(moduleName,
                    "function '" + sig.name() + "' declared in .ri but missing from .rh");
            }
            List<Type> riParams = new ArrayList<>();
            for (var p : sig.parameters()) {
                riParams.add(resolveType(p.type(), dummy));
            }
            List<Type> riReturns = new ArrayList<>();
            for (ASTNode.Type t : sig.returnTypes()) {
                riReturns.add(resolveType(t, dummy));
            }
            List<Type> rhParams = rhFunc.parameters().stream()
                .map(TypedASTNode.TypedParameter::type).toList();
            if (!riParams.equals(rhParams) || !riReturns.equals(rhFunc.returnTypes())) {
                throw new InterfaceMismatchException(moduleName,
                    "function '" + sig.name() + "' has a different signature in .ri vs .rh");
            }
        }

        for (RecordDefinition riRec : ri.records()) {
            TypedASTNode.TypedRecordDefinition rhRec = rhRecs.get(riRec.name());
            if (rhRec == null) {
                throw new InterfaceMismatchException(moduleName,
                    "record '" + riRec.name() + "' declared in .ri but missing from .rh");
            }
            List<FieldDeclaration> riFields = riRec.fields();
            var rhFields = rhRec.fields();
            if (riFields.size() > rhFields.size()) {
                throw new InterfaceMismatchException(moduleName,
                    "record '" + riRec.name() + "' has more fields in .ri than in .rh");
            }
            for (int i = 0; i < riFields.size(); i++) {
                FieldDeclaration riField = riFields.get(i);
                var rhField = rhFields.get(i);
                Type riType = resolveType(riField.type(), dummy);
                if (!riField.name().equals(rhField.name()) || !riType.equals(rhField.type())) {
                    throw new InterfaceMismatchException(moduleName,
                        "record '" + riRec.name() + "' field " + i
                            + " differs between .ri and .rh");
                }
            }
        }
    }

    /**
     * Returns a map from record name to the number of interface-visible fields, for
     * records where the .ri exposes strictly fewer fields than the .rh implementation.
     * Used by the IR linker to emit bridge constructors.
     */
    public Map<String, Integer> getInterfacePrefixRecords(String moduleName, TypedProgram rh) {
        Maybe<Path> riPath = fileController.resolveRhoInterfaceFile(moduleName);
        if (!riPath.isPresent()) {
            return Map.of();
        }
        Result<InterfaceInfo, SemanticErrorList> riResult =
            parseInterfaceFromPathR(riPath.orElse(null));
        if (!(riResult instanceof Result.Ok<InterfaceInfo, SemanticErrorList>(InterfaceInfo ri))) {
            return Map.of();
        }
        Map<String, TypedASTNode.TypedRecordDefinition> rhRecs = new java.util.HashMap<>();
        for (var def : rh.definitions()) {
            if (def instanceof TypedASTNode.TypedRecordDefinition rd) {
                rhRecs.put(rd.name(), rd);
            }
        }
        Map<String, Integer> result = new java.util.HashMap<>();
        for (RecordDefinition riRec : ri.records()) {
            TypedASTNode.TypedRecordDefinition rhRec = rhRecs.get(riRec.name());
            if (rhRec != null && riRec.fields().size() < rhRec.fields().size()) {
                result.put(riRec.name(), riRec.fields().size());
            }
        }
        return result;
    }

    private Result<Void, SemanticErrorList> checkNoDuplicateFunctionNamesInInterfaceR(
        InterfaceInfo info) {
        Set<String> names = new HashSet<>();
        List<SemanticException> errs = new ArrayList<>();
        for (MethodSignature ms : info.signatures()) {
            if (!names.add(ms.name())) {
                errs.add(error("Duplicate function name + " + ms.name(),
                    ms.line(), ms.column()));
            }
        }
        return errs.isEmpty() ? Result.ok(null)
            : Result.err(new SemanticErrorList(errs));
    }

    // Small helpers.
    private Result<Type, SemanticErrorList> lookupOrErr(String name, int line, int col) {
        if (ctx.lookup(name) instanceof Maybes.Some<Type>(Type sigma)) {
            return Result.ok(sigma);
        }
        return err("Undeclared identifier: " + name, line, col);
    }

    private Result<TypedExpression, SemanticErrorList> requireType(
        Type expected, TypedExpression actual) {
        if (actual.type().equals(expected)) {
            return Result.ok(actual);
        }
        return Result.err(SemanticErrorList.single(error(
            "Type mismatch: expected " + expected + " but got " + actual.type(),
            actual)));
    }

    private Result<List<TypedExpression>, SemanticErrorList> checkArguments(
        String name, List<Type> paramTypes, List<Expression> args,
        int line, int col, TypedProgram program) {
        if (args.size() != paramTypes.size()) {
            return Result.err(SemanticErrorList.single(error(
                "Argument count mismatch for " + name + ": expected "
                    + paramTypes.size() + " but got " + args.size(), line, col)));
        }
        List<Result<TypedExpression, SemanticErrorList>> results = new ArrayList<>();
        for (int i = 0; i < args.size(); i++) {
            results.add(check(args.get(i), paramTypes.get(i), program));
        }
        return Results.sequence(results);
    }

    private boolean isOrdinaryType(Type t) {
        return t.equals(Type.IntegerType) || t.equals(Type.BooleanType)
            || t instanceof Type.ArrayType || t instanceof Type.RecordType;
    }

    private boolean hasSizedDimension(ASTNode.Type type) {
        return switch (type) {
            case IntType _, BoolType _, ASTNode.RecordType _ -> false;
            case ArrayType(ASTNode.Type base, Maybe<Expression> size, int _, int _) ->
                size instanceof Maybes.Some || hasSizedDimension(base);
        };
    }

    private boolean isAllowedGlobalInitializer(Type expectedType, Expression expression) {
        return switch (expectedType) {
            case Type.BaseType(String identifier) when "int".equals(identifier) ->
                expression instanceof IntLiteral
                || (expression instanceof ASTNode.ArithmeticUnaryOperation(
                        ASTNode.ArithmeticUnaryOperationType op, Expression operand, int _, int _)
                    && op == ASTNode.ArithmeticUnaryOperationType.MINUS
                    && operand instanceof IntLiteral);
            case Type.BaseType(String identifier) when "bool".equals(identifier) ->
                expression instanceof BoolLiteral;
            case Type.RecordType _ -> expression instanceof NullLiteral;
            case Type.ArrayType _ -> false;
            default -> false;
        };
    }

    private static TypedProgram emptyProgram() {
        return new TypedProgram(List.of());
    }

    private static SemanticException error(String msg, int line, int col) {
        return new SemanticException(msg, line, col);
    }

    private static SemanticException error(String msg, ASTNode node) {
        return new SemanticException(msg, node.line(), node.column());
    }

    private static SemanticException error(String msg, TypedASTNode node) {
        return new SemanticException(msg, node.line(), node.column());
    }

    private static <T> Result<T, SemanticErrorList> err(String msg, int line, int col) {
        return Result.err(SemanticErrorList.single(error(msg, line, col)));
    }

    private static <T> Result<T, SemanticErrorList> err(String msg, ASTNode node) {
        return Result.err(SemanticErrorList.single(error(msg, node)));
    }

    private record InterfaceInfo(List<String> imports,
                                 List<MethodSignature> signatures,
                                 List<RecordDefinition> records) {
    }
}
