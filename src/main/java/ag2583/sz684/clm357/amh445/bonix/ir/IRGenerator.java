package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArithmeticUnaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BooleanBinaryOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ComparisonOperationType;
import ag2583.sz684.clm357.amh445.bonix.ast.LiteralRegistry;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.*;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTOptimizer;
import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.util.maybe.Maybes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class IRGenerator {

    private int tempCtr = 0;
    private int labelCtr = 0;
    private final Set<String> globals;
    private final String moduleName;
    private LiteralRegistry literals;
    private final Map<String, List<TypedFieldDeclaration>> recordSchemas;

    private String freshTemp() {
        return "_t" + tempCtr++;
    }

    private String freshLabel() {
        return (moduleName.isEmpty() ? "_l" : "_l_" + moduleName + "_") + labelCtr++;
    }

    /**
     * Prefixes a literal label with the module name to avoid cross-module collisions.
     */
    private String literalLabel(String id) {
        return moduleName.isEmpty() ? id : moduleName + "_" + id;
    }

    public IRGenerator() {
        this("", new HashSet<>());
    }

    public IRGenerator(String moduleName) {
        this(moduleName, new HashSet<>());
    }

    private IRGenerator(String moduleName, Set<String> globals) {
        this.moduleName = moduleName;
        this.globals = globals;
        this.recordSchemas = new HashMap<>();
    }

    /// Seed the schema map with record definitions from imported modules so that
    /// cross-module field accesses (e.g. p.x where Point is defined in an imported
    /// module) can resolve field indices. Schemas from the current file (added during
    /// generate()) take precedence over these extras.
    public void addExtraRecordSchemas(Map<String, List<TypedFieldDeclaration>> extra) {
        extra.forEach(recordSchemas::putIfAbsent);
    }

    public IRCompUnit generate(TypedProgram program) {
        this.literals = program.literals();
        IRCompUnitBuilder builder = new IRCompUnitBuilder("_bonix");

        // Collect global variable names
        for (TypedDefinition def : program.definitions()) {
            if (def instanceof TypedGlobalVariableDeclaration g) {
                globals.add(g.name());
            }
        }

        // Build record schema map for field index lookups
        for (TypedDefinition def : program.definitions()) {
            if (def instanceof TypedRecordDefinition(
                String name, List<TypedFieldDeclaration> fields, int _, int _
            )) {
                recordSchemas.put(name, fields);
            }
        }

        // Emit IRData for global variables, using the initializer from the
        // declaration if present, otherwise defaulting to 0.
        for (TypedDefinition def : program.definitions()) {
            if (def instanceof TypedGlobalVariableDeclaration g) {
                long[] data = g.initializer().isPresent()
                    ? literalToData(g.initializer().iterator().next())
                    : new long[]{0};
                builder.addData(new IRData(g.name(), data));
            }
        }

        // Emit IRData for string and array literals.
        LiteralRegistry literals = program.literals();
        for (Map.Entry<String, TypedExpression> entry : literals.getAllLiterals().entrySet()) {
            builder.addData(
                new IRData(literalLabel(entry.getKey()), literalToData(entry.getValue())));
        }

        // Generate global initializer function if any globals have initializers.
        List<IRStmt> initStmts = new ArrayList<>();
        for (TypedDefinition def : program.definitions()) {
            if (def instanceof TypedGlobalVariableDeclaration g
                && g.initializer().isPresent()) {
                TypedExpression initExpr = g.initializer().iterator().next();
                initStmts.add(new IRMove(
                    new IRMem(new IRName(g.name())),
                    translateExpr(initExpr)));
            }
        }
        if (!initStmts.isEmpty()) {
            String initName = "_I_init_"
                + (moduleName.isEmpty() ? "" : moduleName + "_") + builder.name();
            initStmts.add(new IRReturn());
            builder.addFunc(new IRFuncDecl(initName,
                new IRSeq(initStmts)));
            builder.addCtor(initName);
        }

        // Emit synthetic constructor for each record definition.
        for (TypedDefinition def : program.definitions()) {
            if (def instanceof TypedRecordDefinition rd) {
                builder.addFunc(translateRecordConstructor(rd));
            }
        }

        // Translate each function definition.
        for (TypedDefinition def : program.definitions()) {
            if (def instanceof TypedFunctionDefinition fd) {
                builder.addFunc(translateFunc(fd));
            }
        }

        return builder.build();
    }

    private long[] literalToData(TypedExpression expr) {
        return switch (expr) {
            case TypedStringLiteral(String value, var _, String _, int _, int _) -> {
                long[] data = new long[value.length() + 1];
                data[0] = value.length();
                for (int i = 0; i < value.length(); i++) {
                    data[i + 1] = value.charAt(i);
                }
                yield data;
            }
            case TypedArrayLiteral(
                List<TypedExpression> elements, var _, String _, int _, int _
            ) -> {
                long[] data = new long[elements.size() + 1];
                data[0] = elements.size();
                for (int i = 0; i < elements.size(); i++) {
                    data[i + 1] = constValue(elements.get(i));
                }
                yield data;
            }
            case TypedIntLiteral(long v, var _, int _, int _) -> new long[]{v};
            case TypedBoolLiteral(boolean v, var _, int _, int _) -> new long[]{v ? 1 : 0};
            default -> throw new RuntimeException("Unexpected literal type: " + expr);
        };
    }

    private long constValue(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral(long v, var _, int _, int _) -> v;
            case TypedBoolLiteral(boolean v, var _, int _, int _) -> v ? 1 : 0;
            case TypedCharLiteral(int v, var _, int _, int _) -> v;
            case TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType op, TypedExpression operand, var _, int _, int _
            ) when op == ArithmeticUnaryOperationType.MINUS -> -constValue(operand);
            default -> throw new RuntimeException("Non-constant in literal data: " + expr);
        };
    }

    private IRFuncDecl translateFunc(TypedFunctionDefinition def) {
        List<IRStmt> stmts = new ArrayList<>();

        // Move arguments from _ARGi to parameter temps
        for (int i = 0; i < def.parameters().size(); i++) {
            stmts.add(new IRMove(
                new IRTemp(def.parameters().get(i).name()),
                new IRTemp("_ARG" + (i + 1))));
        }

        // Translate body
        stmts.add(translateStmt(def.body(), null));

        return new IRFuncDecl(def.name(), new IRSeq(stmts));
    }

    private IRStmt translateStmt(TypedStatement stmt, String breakLabel) {
        return switch (stmt) {
            case TypedBlock(List<TypedStatement> stmts, var _, int _, int _) ->
                new IRSeq(stmts.stream()
                    .map(s -> translateStmt(s, breakLabel)).toList());

            case TypedVariableDeclaration(
                List<TypedVariableDeclarator> decls, var init, var _, int _, int _
            ) -> {
                final IRStmt[] result = {new IRSeq(List.of())};
                init.thenDo(initExpr -> {
                    if (decls.size() == 1) {
                        result[0] = new IRMove(new IRTemp(decls.getFirst().name()),
                            translateExpr(initExpr));
                        return;
                    }
                    // Multi-declaration from a function call
                    if (initExpr instanceof TypedFunctionCall(
                        String name, List<TypedExpression> args, var _2, int _3, int _4
                    )) {
                        result[0] = translateMultiAssign(
                            decls.stream()
                                .map(d -> (TypedAssignmentTarget)
                                    new TypedDeclarationTarget(d.name(), d.type(),
                                        d.line(), d.column()))
                                .toList(),
                            name, args);
                        return;
                    }
                    result[0] = new IRMove(new IRTemp(decls.getFirst().name()),
                        translateExpr(initExpr));
                });
                // Handle declarations without initializers. Per Rho §3.1:
                // - int / bool default to 0 / false (encoded as 0)
                // - record and array reference types default to null (CONST 0)
                // - sized arrays (e.g. `a:int[5]`) are allocated, since their
                //   size is part of the declaration
                if (init instanceof Maybes.None<?>) {
                    List<IRStmt> allocStmts = new ArrayList<>();
                    for (TypedVariableDeclarator decl : decls) {
                        if (decl.type() instanceof Type.ArrayType(
                            Type _,
                            Maybes.Some<?> _sz
                        )) {
                            allocStmts.add(new IRMove(
                                new IRTemp(decl.name()),
                                allocSizedArray(decl.type())));
                        } else if (decl.type().equals(Type.IntegerType)
                            || decl.type().equals(Type.BooleanType)) {
                            allocStmts.add(new IRMove(
                                new IRTemp(decl.name()),
                                new IRConst(0)));
                        } else if (decl.type() instanceof Type.ArrayType
                            || decl.type() instanceof Type.RecordType) {
                            // Reference types (unsized arrays, records) default
                            // to null, which is encoded as the integer 0 per
                            // Rho §3.1 ("null must be implemented as a pointer
                            // to memory location 0").
                            allocStmts.add(new IRMove(
                                new IRTemp(decl.name()),
                                new IRConst(0)));
                        }
                    }
                    if (!allocStmts.isEmpty()) {
                        result[0] = new IRSeq(allocStmts);
                    }
                }
                yield result[0];
            }

            case TypedAssignment(
                List<TypedAssignmentTarget> targets, List<TypedExpression> values, var _,
                int _, int _
            ) -> {
                if (targets.size() == 1 && values.size() == 1) {
                    TypedAssignmentTarget target = targets.getFirst();
                    if (target instanceof TypedUnderscoreTarget) {
                        yield new IRExp(translateExpr(values.getFirst()));
                    }
                    yield new IRMove(translateTarget(target), translateExpr(values.getFirst()));
                }
                // Multi-return assignment: targets = f(args)
                if (values.size() == 1
                    && values.getFirst() instanceof TypedFunctionCall(
                    String name, List<TypedExpression> args, var _, int _, int _
                )) {
                    yield translateMultiAssign(targets, name, args);
                }
                // 1. Pre-compute all LHS target addresses (locks array indices to current values)
                // 2. Evaluate all RHS into temporaries (captures values before any assignment)
                // 3. Assign in order
                List<IRStmt> assigns = new ArrayList<>();
                List<IRExpr> lhsExprs = new ArrayList<>();
                for (TypedAssignmentTarget t : targets) {
                    lhsExprs.add(
                        t instanceof TypedUnderscoreTarget ? null : lockTarget(t, assigns));
                }
                List<String> temps = new ArrayList<>();
                for (TypedExpression v : values) {
                    String t = freshTemp();
                    temps.add(t);
                    assigns.add(new IRMove(new IRTemp(t), translateExpr(v)));
                }
                for (int i = 0; i < targets.size(); i++) {
                    if (lhsExprs.get(i) != null) {
                        assigns.add(new IRMove(lhsExprs.get(i), new IRTemp(temps.get(i))));
                    }
                }
                yield new IRSeq(assigns);
            }

            case TypedIfStatement(
                TypedExpression cond, TypedStatement body, var _, int _, int _
            ) -> {
                String lt = freshLabel();
                String lf = freshLabel();
                yield new IRSeq(
                    new IRCJump(translateExpr(cond), lt, lf),
                    new IRLabel(lt),
                    translateStmt(body, breakLabel),
                    new IRLabel(lf));
            }

            case TypedIfElseStatement(
                TypedExpression cond, TypedStatement ifBody, TypedStatement elseBody,
                var _, int _, int _
            ) -> {
                String lt = freshLabel();
                String lf = freshLabel();
                String le = freshLabel();
                yield new IRSeq(
                    new IRCJump(translateExpr(cond), lt, lf),
                    new IRLabel(lt),
                    translateStmt(ifBody, breakLabel),
                    new IRJump(new IRName(le)),
                    new IRLabel(lf),
                    translateStmt(elseBody, breakLabel),
                    new IRLabel(le));
            }

            case TypedWhileStatement(
                TypedExpression cond, TypedStatement body, var _, int _, int _
            ) -> {
                String lh = freshLabel();
                String lb = freshLabel();
                String le = freshLabel();
                yield new IRSeq(
                    new IRLabel(lh),
                    new IRCJump(translateExpr(cond), lb, le),
                    new IRLabel(lb),
                    translateStmt(body, le),
                    new IRJump(new IRName(lh)),
                    new IRLabel(le));
            }

            case TypedReturnStatement(List<TypedExpression> values, var _, int _, int _) ->
                new IRReturn(values.stream().map(this::translateExpr).toList());

            case TypedBreakStatement _ -> {
                if (breakLabel == null) {
                    throw new RuntimeException("Break outside of loop");
                }
                yield new IRJump(new IRName(breakLabel));
            }

            case TypedProcedureCall(
                String name, List<TypedExpression> args, var _, int _, int _
            ) -> new IRCallStmt(new IRName(name), 0,
                args.stream().map(this::translateExpr).toList());
        };
    }

    private IRStmt translateMultiAssign(List<TypedAssignmentTarget> targets,
        String fnName, List<TypedExpression> args) {
        List<IRStmt> stmts = new ArrayList<>();
        // Call the function
        long nReturns = targets.size();
        stmts.add(new IRCallStmt(new IRName(fnName), nReturns,
            args.stream().map(this::translateExpr).toList()));
        // Move return values to targets
        int rvIndex = 1;
        for (TypedAssignmentTarget target : targets) {
            if (!(target instanceof TypedUnderscoreTarget)) {
                stmts.add(new IRMove(translateTarget(target),
                    new IRTemp("_RV" + rvIndex)));
            }
            rvIndex++;
        }
        return new IRSeq(stmts);
    }

    private IRExpr translateExpr(TypedExpression expr) {
        return switch (expr) {
            case TypedIntLiteral(long v, var _, int _, int _) -> new IRConst(v);

            case TypedBoolLiteral(boolean v, var _, int _, int _) -> new IRConst(v ? 1 : 0);

            case TypedCharLiteral(int v, var _, int _, int _) -> new IRConst(v);

            case TypedStringLiteral(String _, var _, String id, int _, int _) ->
                new IRBinOp(OpType.ADD, new IRName(literalLabel(id)), new IRConst(8));

            case TypedArrayLiteral(
                List<TypedExpression> elements, var _, String id, int _, int _
            ) -> {
                if (literals.containsId(id)
                    && elements.stream().allMatch(TypedASTOptimizer::isStaticData)) {
                    // All elements are scalar constants and data is registered
                    yield new IRBinOp(OpType.ADD, new IRName(literalLabel(id)), new IRConst(8));
                }
                // Runtime allocation for non-constant or unregistered arrays
                yield translateDynamicArray(elements);
            }

            case TypedVariableIdentifier(String name, var _, int _, int _) ->
                globals.contains(name) ? new IRMem(new IRName(name)) : new IRTemp(name);

            case TypedArrayAccess(
                TypedExpression array, TypedExpression index, var _, int _, int _
            ) -> translateBoundsCheckedAccess(translateExpr(array), translateExpr(index));

            case TypedArithmeticBinaryOperation(
                TypedExpression left, var op, TypedExpression right, var type, int _, int _
            ) -> {
                if (op == ArithmeticBinaryOperationType.PLUS
                    && type instanceof Type.ArrayType) {
                    yield translateArrayConcat(left, right);
                }
                yield new IRBinOp(translateArithOp(op), translateExpr(left), translateExpr(right));
            }

            case TypedComparisonOperation(
                TypedExpression left, var op, TypedExpression right, var _, int _, int _
            ) -> new IRBinOp(translateCmpOp(op), translateExpr(left), translateExpr(right));

            case TypedArithmeticUnaryOperation(
                var _, TypedExpression operand, var _2, int _, int _
            ) -> new IRBinOp(OpType.SUB, new IRConst(0), translateExpr(operand));

            case TypedBooleanUnaryOperation(var _, TypedExpression operand, var _2, int _, int _) ->
                new IRBinOp(OpType.XOR, translateExpr(operand), new IRConst(1));

            case TypedBooleanBinaryOperation(
                TypedExpression left, BooleanBinaryOperationType op, TypedExpression right,
                var _, int _, int _
            ) -> translateShortCircuit(left, op, right);

            case TypedFunctionCall(
                String name, List<TypedExpression> args, var _, int _, int _
            ) -> {
                String t = freshTemp();
                yield new IRESeq(
                    new IRSeq(
                        new IRCallStmt(new IRName(name), 1,
                            args.stream().map(this::translateExpr).toList()),
                        new IRMove(new IRTemp(t), new IRTemp("_RV1"))),
                    new IRTemp(t));
            }

            case TypedLengthExpression(TypedExpression array, var _, int _, int _) ->
                new IRMem(new IRBinOp(OpType.SUB, translateExpr(array), new IRConst(8)));

            case TypedNullLiteral _ -> new IRConst(0);

            case TypedFieldAccess(TypedExpression obj, String field, var _, int _, int _) -> {
                int idx = fieldIndex(((Type.RecordType) obj.type()).name(), field);
                String tObj = freshTemp();
                String lOk = freshLabel();
                String lNull = freshLabel();
                yield new IRESeq(
                    new IRSeq(
                        new IRMove(new IRTemp(tObj), translateExpr(obj)),
                        new IRCJump(
                            new IRBinOp(OpType.NEQ, new IRTemp(tObj), new IRConst(0)), lOk, lNull),
                        new IRLabel(lNull),
                        new IRCallStmt(new IRName("_eta_out_of_bounds"), 0, List.of()),
                        new IRLabel(lOk)),
                    new IRMem(
                        new IRBinOp(OpType.ADD, new IRTemp(tObj), new IRConst((long) idx * 8))));
            }
        };
    }

    /**
     * Pre-computes the LHS address for a target, emitting any side-effectful computations (index
     * evaluation, bounds checks) into stmts immediately. For simple variable targets there is
     * nothing to pre-compute; for array accesses the address is locked into a fresh temp so that
     * later assignments to other targets cannot shift the index.
     */
    private IRExpr lockTarget(TypedAssignmentTarget target, List<IRStmt> stmts) {
        if (target instanceof TypedArrayAccessTarget(
            TypedExpression array, TypedExpression index, var _, int _, int _
        )) {
            String tArr = freshTemp();
            String tIdx = freshTemp();
            String tAddr = freshTemp();
            String lNotNull = freshLabel();
            String lOk = freshLabel();
            String lOob = freshLabel();
            stmts.add(new IRMove(new IRTemp(tArr), translateExpr(array)));
            stmts.add(new IRMove(new IRTemp(tIdx), translateExpr(index)));
            stmts.add(new IRCJump(
                new IRBinOp(OpType.NEQ, new IRTemp(tArr), new IRConst(0)), lNotNull, lOob));
            stmts.add(new IRLabel(lNotNull));
            stmts.add(new IRCJump(
                new IRBinOp(OpType.ULT, new IRTemp(tIdx),
                    new IRMem(new IRBinOp(OpType.SUB, new IRTemp(tArr), new IRConst(8)))),
                lOk, lOob));
            stmts.add(new IRLabel(lOob));
            stmts.add(new IRCallStmt(new IRName("_eta_out_of_bounds"), 0, List.of()));
            stmts.add(new IRLabel(lOk));
            stmts.add(new IRMove(new IRTemp(tAddr),
                new IRBinOp(OpType.ADD, new IRTemp(tArr),
                    new IRBinOp(OpType.MUL, new IRTemp(tIdx), new IRConst(8)))));
            return new IRMem(new IRTemp(tAddr));
        }
        if (target instanceof TypedFieldAccessTarget(
            TypedExpression obj, String field, var _, int _, int _
        )) {
            int idx = fieldIndex(((Type.RecordType) obj.type()).name(), field);
            String tObj = freshTemp();
            String lOk = freshLabel();
            String lNull = freshLabel();
            stmts.add(new IRMove(new IRTemp(tObj), translateExpr(obj)));
            stmts.add(new IRCJump(
                new IRBinOp(OpType.NEQ, new IRTemp(tObj), new IRConst(0)), lOk, lNull));
            stmts.add(new IRLabel(lNull));
            stmts.add(new IRCallStmt(new IRName("_eta_out_of_bounds"), 0, List.of()));
            stmts.add(new IRLabel(lOk));
            return new IRMem(
                new IRBinOp(OpType.ADD, new IRTemp(tObj), new IRConst((long) idx * 8)));
        }
        return translateTarget(target);
    }

    private IRExpr translateTarget(TypedAssignmentTarget target) {
        return switch (target) {
            case TypedIdentifierTarget(String name, var _, int _, int _) ->
                globals.contains(name) ? new IRMem(new IRName(name)) : new IRTemp(name);
            case TypedDeclarationTarget(String name, var _, int _, int _) -> new IRTemp(name);
            case TypedArrayAccessTarget(
                TypedExpression array, TypedExpression index, var _, int _, int _
            ) -> translateBoundsCheckedAccess(translateExpr(array), translateExpr(index));
            case TypedUnderscoreTarget _ ->
                throw new RuntimeException("Cannot translate underscore target");
            case TypedFieldAccessTarget(TypedExpression obj, String field, var _, int _, int _) -> {
                int idx = fieldIndex(((Type.RecordType) obj.type()).name(), field);
                String tObj = freshTemp();
                String lOk = freshLabel();
                String lNull = freshLabel();
                yield new IRESeq(
                    new IRSeq(
                        new IRMove(new IRTemp(tObj), translateExpr(obj)),
                        new IRCJump(
                            new IRBinOp(OpType.NEQ, new IRTemp(tObj), new IRConst(0)), lOk, lNull),
                        new IRLabel(lNull),
                        new IRCallStmt(new IRName("_eta_out_of_bounds"), 0, List.of()),
                        new IRLabel(lOk)),
                    new IRMem(
                        new IRBinOp(OpType.ADD, new IRTemp(tObj), new IRConst((long) idx * 8))));
            }
        };
    }

    private IRExpr translateBoundsCheckedAccess(IRExpr arrExpr, IRExpr idxExpr) {
        String tArr = freshTemp();
        String tIdx = freshTemp();
        String lNotNull = freshLabel();
        String lOk = freshLabel();
        String lOob = freshLabel();

        return new IRESeq(
            new IRSeq(
                new IRMove(new IRTemp(tArr), arrExpr),
                new IRMove(new IRTemp(tIdx), idxExpr),
                new IRCJump(
                    new IRBinOp(OpType.NEQ, new IRTemp(tArr), new IRConst(0)), lNotNull, lOob),
                new IRLabel(lNotNull),
                new IRCJump(
                    new IRBinOp(OpType.ULT, new IRTemp(tIdx),
                        new IRMem(new IRBinOp(OpType.SUB, new IRTemp(tArr), new IRConst(8)))),
                    lOk, lOob),
                new IRLabel(lOob),
                new IRCallStmt(new IRName("_eta_out_of_bounds"), 0, List.of()),
                new IRLabel(lOk)),
            new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tArr),
                new IRBinOp(OpType.MUL, new IRTemp(tIdx), new IRConst(8)))));
    }

    private IRExpr translateDynamicArray(List<TypedExpression> elements) {
        String tBase = freshTemp();
        String tPtr = freshTemp();
        int n = elements.size();

        List<IRStmt> stmts = new ArrayList<>();
        // Allocate (n+1)*8 bytes
        stmts.add(new IRCallStmt(new IRName("_eta_alloc"), 1,
            List.of(new IRConst((long) (n + 1) * 8))));
        stmts.add(new IRMove(new IRTemp(tBase), new IRTemp("_RV1")));
        // Store length
        stmts.add(new IRMove(new IRMem(new IRTemp(tBase)), new IRConst(n)));
        // Pointer past length header
        stmts.add(new IRMove(new IRTemp(tPtr),
            new IRBinOp(OpType.ADD, new IRTemp(tBase), new IRConst(8))));
        // Store each element
        for (int i = 0; i < n; i++) {
            stmts.add(new IRMove(
                new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tPtr), new IRConst((long) i * 8))),
                translateExpr(elements.get(i))));
        }

        return new IRESeq(new IRSeq(stmts), new IRTemp(tPtr));
    }

    private IRExpr allocArray(IRExpr sizeExpr) {
        String tSize = freshTemp();
        String tBase = freshTemp();
        String tPtr = freshTemp();

        List<IRStmt> stmts = new ArrayList<>();
        stmts.add(new IRMove(new IRTemp(tSize), sizeExpr));
        stmts.add(new IRCallStmt(new IRName("_eta_alloc"), 1,
            List.of(new IRBinOp(OpType.MUL,
                new IRBinOp(OpType.ADD, new IRTemp(tSize), new IRConst(1)),
                new IRConst(8)))));
        stmts.add(new IRMove(new IRTemp(tBase), new IRTemp("_RV1")));
        stmts.add(new IRMove(new IRMem(new IRTemp(tBase)), new IRTemp(tSize)));
        stmts.add(new IRMove(new IRTemp(tPtr),
            new IRBinOp(OpType.ADD, new IRTemp(tBase), new IRConst(8))));

        return new IRESeq(new IRSeq(stmts), new IRTemp(tPtr));
    }

    private IRExpr allocSizedArray(Type type) {
        // Collect all sized dimension expressions in order (outermost first)
        List<TypedExpression> sizeExprs = new ArrayList<>();
        Type cur = type;
        while (cur instanceof Type.ArrayType(Type base, var sz)) {
            if (sz instanceof Maybes.Some<TypedExpression>(var sizeExpr)) {
                sizeExprs.add(sizeExpr);
                cur = base;
            } else {
                break;
            }
        }

        if (sizeExprs.isEmpty()) {
            return new IRConst(0);
        }

        // Evaluate ALL size expressions exactly once, before any allocation loop
        List<IRStmt> allStmts = new ArrayList<>();
        List<String> sizeTemps = new ArrayList<>();
        for (TypedExpression expr : sizeExprs) {
            String t = freshTemp();
            allStmts.add(new IRMove(new IRTemp(t), translateExpr(expr)));
            sizeTemps.add(t);
        }

        // Build nested allocation loops using the pre-computed size temps
        String tResult = buildNestedAlloc(sizeTemps, 0, allStmts);

        return new IRESeq(new IRSeq(allStmts), new IRTemp(tResult));
    }

    /// Appends IR statements for allocating a nested array at `level` to `stmts`.
    /// All dimension sizes are already in `sizeTemps` (pre-evaluated).
    /// Returns the temp holding the newly allocated array.
    private String buildNestedAlloc(List<String> sizeTemps, int level, List<IRStmt> stmts) {
        String tSize = sizeTemps.get(level);
        String tArr = freshTemp();
        stmts.add(new IRMove(new IRTemp(tArr), allocArray(new IRTemp(tSize))));

        String tI = freshTemp();
        String lHead = freshLabel();
        String lBody = freshLabel();
        String lEnd = freshLabel();

        stmts.add(new IRMove(new IRTemp(tI), new IRConst(0)));
        stmts.add(new IRLabel(lHead));
        stmts.add(new IRCJump(
            new IRBinOp(OpType.LT, new IRTemp(tI), new IRTemp(tSize)),
            lBody, lEnd));
        stmts.add(new IRLabel(lBody));

        if (level + 1 < sizeTemps.size()) {
            // Inner dimension: allocate sub-array and store its pointer here.
            String tInner = buildNestedAlloc(sizeTemps, level + 1, stmts);
            stmts.add(new IRMove(
                new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tArr),
                    new IRBinOp(OpType.MUL, new IRTemp(tI), new IRConst(8)))),
                new IRTemp(tInner)));
        } else {
            // Final dimension: zero each slot so record arrays default to null
            // and primitive arrays default to 0. _eta_alloc is permitted to
            // return uninitialized memory, so initializing here matters.
            stmts.add(new IRMove(
                new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tArr),
                    new IRBinOp(OpType.MUL, new IRTemp(tI), new IRConst(8)))),
                new IRConst(0)));
        }

        stmts.add(new IRMove(new IRTemp(tI),
            new IRBinOp(OpType.ADD, new IRTemp(tI), new IRConst(1))));
        stmts.add(new IRJump(new IRName(lHead)));
        stmts.add(new IRLabel(lEnd));

        return tArr;
    }

    private IRExpr translateArrayConcat(TypedExpression left, TypedExpression right) {
        String tL = freshTemp();
        String tR = freshTemp();
        String tLenL = freshTemp();
        String tLenR = freshTemp();
        String tNewLen = freshTemp();
        String tAllocSize = freshTemp();
        String tBase = freshTemp();
        String tResult = freshTemp();
        String tI = freshTemp();
        String tJ = freshTemp();

        String lCopyL = freshLabel();
        String lBodyL = freshLabel();
        String lEndL = freshLabel();
        String lCopyR = freshLabel();
        String lBodyR = freshLabel();
        String lEndR = freshLabel();

        List<IRStmt> stmts = new ArrayList<>();

        // Evaluate operands
        stmts.add(new IRMove(new IRTemp(tL), translateExpr(left)));
        stmts.add(new IRMove(new IRTemp(tR), translateExpr(right)));

        // Get lengths from header (at arr - 8)
        stmts.add(new IRMove(new IRTemp(tLenL),
            new IRMem(new IRBinOp(OpType.SUB, new IRTemp(tL), new IRConst(8)))));
        stmts.add(new IRMove(new IRTemp(tLenR),
            new IRMem(new IRBinOp(OpType.SUB, new IRTemp(tR), new IRConst(8)))));

        // Total length
        stmts.add(new IRMove(new IRTemp(tNewLen),
            new IRBinOp(OpType.ADD, new IRTemp(tLenL), new IRTemp(tLenR))));

        // Allocate (newLen + 1) * 8 bytes
        stmts.add(new IRMove(new IRTemp(tAllocSize),
            new IRBinOp(OpType.MUL,
                new IRBinOp(OpType.ADD, new IRTemp(tNewLen), new IRConst(1)),
                new IRConst(8))));
        stmts.add(new IRCallStmt(new IRName("_eta_alloc"), 1,
            List.of(new IRTemp(tAllocSize))));
        stmts.add(new IRMove(new IRTemp(tBase), new IRTemp("_RV1")));

        // Store length at base
        stmts.add(new IRMove(new IRMem(new IRTemp(tBase)), new IRTemp(tNewLen)));

        // Result pointer (past length header)
        stmts.add(new IRMove(new IRTemp(tResult),
            new IRBinOp(OpType.ADD, new IRTemp(tBase), new IRConst(8))));

        // Copy left array: for i = 0; i < lenL; i++
        stmts.add(new IRMove(new IRTemp(tI), new IRConst(0)));
        stmts.add(new IRLabel(lCopyL));
        stmts.add(new IRCJump(
            new IRBinOp(OpType.LT, new IRTemp(tI), new IRTemp(tLenL)),
            lBodyL, lEndL));
        stmts.add(new IRLabel(lBodyL));
        stmts.add(new IRMove(
            new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tResult),
                new IRBinOp(OpType.MUL, new IRTemp(tI), new IRConst(8)))),
            new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tL),
                new IRBinOp(OpType.MUL, new IRTemp(tI), new IRConst(8))))));
        stmts.add(new IRMove(new IRTemp(tI),
            new IRBinOp(OpType.ADD, new IRTemp(tI), new IRConst(1))));
        stmts.add(new IRJump(new IRName(lCopyL)));
        stmts.add(new IRLabel(lEndL));

        // Copy right array: for j = 0; j < lenR; j++
        stmts.add(new IRMove(new IRTemp(tJ), new IRConst(0)));
        stmts.add(new IRLabel(lCopyR));
        stmts.add(new IRCJump(
            new IRBinOp(OpType.LT, new IRTemp(tJ), new IRTemp(tLenR)),
            lBodyR, lEndR));
        stmts.add(new IRLabel(lBodyR));
        stmts.add(new IRMove(
            new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tResult),
                new IRBinOp(OpType.MUL,
                    new IRBinOp(OpType.ADD, new IRTemp(tLenL), new IRTemp(tJ)),
                    new IRConst(8)))),
            new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tR),
                new IRBinOp(OpType.MUL, new IRTemp(tJ), new IRConst(8))))));
        stmts.add(new IRMove(new IRTemp(tJ),
            new IRBinOp(OpType.ADD, new IRTemp(tJ), new IRConst(1))));
        stmts.add(new IRJump(new IRName(lCopyR)));
        stmts.add(new IRLabel(lEndR));

        return new IRESeq(new IRSeq(stmts), new IRTemp(tResult));
    }

    private IRExpr translateShortCircuit(TypedExpression left, BooleanBinaryOperationType op,
        TypedExpression right) {
        String t = freshTemp();
        String lTrue = freshLabel();
        String lFalse = freshLabel();
        String lRhs = freshLabel();
        String lEnd = freshLabel();

        if (op == BooleanBinaryOperationType.AND) {
            return new IRESeq(
                new IRSeq(
                    new IRCJump(translateExpr(left), lRhs, lFalse),
                    new IRLabel(lRhs),
                    new IRCJump(translateExpr(right), lTrue, lFalse),
                    new IRLabel(lTrue),
                    new IRMove(new IRTemp(t), new IRConst(1)),
                    new IRJump(new IRName(lEnd)),
                    new IRLabel(lFalse),
                    new IRMove(new IRTemp(t), new IRConst(0)),
                    new IRLabel(lEnd)),
                new IRTemp(t));
        } else {
            // OR
            return new IRESeq(
                new IRSeq(
                    new IRCJump(translateExpr(left), lTrue, lRhs),
                    new IRLabel(lRhs),
                    new IRCJump(translateExpr(right), lTrue, lFalse),
                    new IRLabel(lTrue),
                    new IRMove(new IRTemp(t), new IRConst(1)),
                    new IRJump(new IRName(lEnd)),
                    new IRLabel(lFalse),
                    new IRMove(new IRTemp(t), new IRConst(0)),
                    new IRLabel(lEnd)),
                new IRTemp(t));
        }
    }

    private static OpType translateArithOp(ArithmeticBinaryOperationType op) {
        return switch (op) {
            case PLUS -> OpType.ADD;
            case MINUS -> OpType.SUB;
            case TIMES -> OpType.MUL;
            case DIVIDE -> OpType.DIV;
            case MODULO -> OpType.MOD;
            case HIGH_MULT -> OpType.HMUL;
        };
    }

    private static OpType translateCmpOp(ComparisonOperationType op) {
        return switch (op) {
            case LESS_THAN -> OpType.LT;
            case LESS_THAN_OR_EQUAL -> OpType.LEQ;
            case GREATER_THAN -> OpType.GT;
            case GREATER_THAN_OR_EQUAL -> OpType.GEQ;
            case EQUAL -> OpType.EQ;
            case NOT_EQUAL -> OpType.NEQ;
        };
    }

    private int fieldIndex(String recordName, String field) {
        List<TypedFieldDeclaration> fields = recordSchemas.get(recordName);
        for (int i = 0; i < fields.size(); i++) {
            if (fields.get(i).name().equals(field)) {
                return i;
            }
        }
        throw new RuntimeException("Unknown field " + field + " on record " + recordName);
    }

    /**
     * Generates a bridge constructor for a record whose .ri interface exposes only
     * a prefix of the fields defined in .rh. External callers (via the interface)
     * pass only the {@code riFieldCount} visible args; hidden fields are zeroed.
     */
    IRFuncDecl generateBridgeConstructor(String recordName, int riFieldCount) {
        List<TypedFieldDeclaration> allFields = recordSchemas.get(recordName);
        int n = allFields.size();
        List<IRStmt> stmts = new ArrayList<>();
        for (int i = 0; i < riFieldCount; i++) {
            stmts.add(new IRMove(
                new IRTemp("_brf" + i),
                new IRTemp("_ARG" + (i + 1))));
        }
        String tBase = freshTemp();
        stmts.add(new IRCallStmt(new IRName("_eta_alloc"), 1,
            List.of(new IRConst((long) n * 8))));
        stmts.add(new IRMove(new IRTemp(tBase), new IRTemp("_RV1")));
        for (int i = 0; i < riFieldCount; i++) {
            stmts.add(new IRMove(
                new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tBase), new IRConst((long) i * 8))),
                new IRTemp("_brf" + i)));
        }
        for (int i = riFieldCount; i < n; i++) {
            stmts.add(new IRMove(
                new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tBase), new IRConst((long) i * 8))),
                new IRConst(0)));
        }
        stmts.add(new IRReturn(List.of(new IRTemp(tBase))));
        List<Type> riParamTypes = allFields.subList(0, riFieldCount).stream()
            .map(TypedFieldDeclaration::type).toList();
        Type.FnType fnType = new Type.FnType(riParamTypes, List.of(new Type.RecordType(recordName)));
        return new IRFuncDecl(IRUtility.renameFunctionToABI(recordName, fnType), new IRSeq(stmts));
    }

    private IRFuncDecl translateRecordConstructor(TypedRecordDefinition def) {
        int n = def.fields().size();
        List<IRStmt> stmts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            stmts.add(new IRMove(
                new IRTemp(def.fields().get(i).name()),
                new IRTemp("_ARG" + (i + 1))));
        }
        String tBase = freshTemp();
        stmts.add(new IRCallStmt(new IRName("_eta_alloc"), 1,
            List.of(new IRConst((long) n * 8))));
        stmts.add(new IRMove(new IRTemp(tBase), new IRTemp("_RV1")));
        for (int i = 0; i < n; i++) {
            stmts.add(new IRMove(
                new IRMem(new IRBinOp(OpType.ADD, new IRTemp(tBase), new IRConst((long) i * 8))),
                new IRTemp(def.fields().get(i).name())));
        }
        stmts.add(new IRReturn(List.of(new IRTemp(tBase))));
        Type.FnType fnType = new Type.FnType(
            def.fields().stream().map(TypedFieldDeclaration::type).toList(),
            List.of(new Type.RecordType(def.name())));
        return new IRFuncDecl(IRUtility.renameFunctionToABI(def.name(), fnType), new IRSeq(stmts));
    }
}
