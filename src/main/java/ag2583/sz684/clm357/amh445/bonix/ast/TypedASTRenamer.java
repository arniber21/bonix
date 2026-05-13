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
import ag2583.sz684.clm357.amh445.bonix.ir.IRUtility;
import ag2583.sz684.clm357.amh445.bonix.types.Type;
import ag2583.sz684.clm357.amh445.bonix.types.TypingContext;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TypedASTRenamer {

    private TypedASTRenamer() {
    }

    /// Gives every variable a globally unique name (x → x$0, x$1, ...) so that
    /// shadowed variables don't collide when lowered to flat IR temps.
    public static TypedProgram alphaRename(TypedProgram program) {
        int[] counter = {0};
        Deque<Map<String, String>> env = new ArrayDeque<>();

        // Bind globals in outermost scope
        env.push(new HashMap<>());
        for (TypedDefinition def : program.definitions()) {
            if (def instanceof TypedGlobalVariableDeclaration g) {
                String renamed = g.name() + "$" + counter[0]++;
                env.peek().put(g.name(), renamed);
            }
        }

        List<TypedASTNode> renamed = program.defsAndStmts().stream()
            .map(node -> node instanceof TypedDefinition def
                ? alphaRenameDef(def, program, env, counter)
                : alphaRenameStmt((TypedStatement) node, program, env, counter))
            .toList();

        env.pop();
        return new TypedProgram(renamed, program.literals(), program.importedModules(),
            program.line(), program.column());
    }

    private static String alphaFresh(String name,
        Deque<Map<String, String>> env, int[] counter) {
        String renamed = name + "$" + counter[0]++;
        env.peek().put(name, renamed);
        return renamed;
    }

    private static String alphaLookup(String name,
        Deque<Map<String, String>> env) {
        for (Map<String, String> scope : env) {
            String r = scope.get(name);
            if (r != null) {
                return r;
            }
        }
        throw new RuntimeException("Alpha-rename: unbound variable " + name);
    }

    private static Type alphaRenameType(Type type, TypedProgram program,
        Deque<Map<String, String>> env, int[] counter) {
        if (type instanceof Type.ArrayType(Type baseType, var size)) {
            Type renamedBase = alphaRenameType(baseType, program, env, counter);
            var renamedSize = size.then(s -> alphaRenameExpr(s, program, env, counter));
            return new Type.ArrayType(renamedBase, renamedSize);
        }
        return type;
    }

    private static TypedDefinition alphaRenameDef(TypedDefinition def, TypedProgram program,
        Deque<Map<String, String>> env, int[] counter) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes,
                TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> {
                env.push(new HashMap<>());
                List<TypedParameter> renamedParams = params.stream()
                    .map(p -> new TypedParameter(
                        alphaFresh(p.name(), env, counter), p.type(), p.line(),
                        p.column()))
                    .toList();
                TypedBlock renamedBody = (TypedBlock) alphaRenameStmt(body,
                    program, env, counter);
                env.pop();
                yield new TypedFunctionDefinition(
                    name, renamedParams, retTypes, renamedBody, isProcedure,
                    line, column);
            }
            case TypedGlobalVariableDeclaration(
                String name, Type type, var init, int line, int column
            ) -> new TypedGlobalVariableDeclaration(
                alphaLookup(name, env), type,
                init.then(e -> alphaRenameExpr(e, program, env, counter)), line, column);
            case TypedRecordDefinition _ -> def;
        };
    }

    private static TypedStatement alphaRenameStmt(TypedStatement stmt, TypedProgram program,
        Deque<Map<String, String>> env, int[] counter) {
        return switch (stmt) {
            case TypedBlock(
                List<TypedStatement> stmts, Type resultType, int line,
                int column
            ) -> {
                env.push(new HashMap<>());
                List<TypedStatement> renamedStmts = stmts.stream()
                    .map(s -> alphaRenameStmt(s, program, env, counter)).toList();
                env.pop();
                yield new TypedBlock(renamedStmts, resultType, line, column);
            }
            case TypedVariableDeclaration(
                List<TypedVariableDeclarator> decls, var init, Type resultType,
                int line, int column
            ) -> {
                List<TypedVariableDeclarator> renamedDecls = decls.stream()
                    .map(d -> new TypedVariableDeclarator(
                        alphaFresh(d.name(), env, counter),
                        alphaRenameType(d.type(), program, env, counter),
                        d.line(), d.column()))
                    .toList();
                yield new TypedVariableDeclaration(renamedDecls,
                    init.then(e -> alphaRenameExpr(e, program, env, counter)),
                    resultType, line, column);
            }
            case TypedAssignment(
                List<TypedAssignmentTarget> targets,
                List<TypedExpression> values, Type resultType,
                int line, int column
            ) -> new TypedAssignment(
                targets.stream()
                    .map(t -> alphaRenameTarget(t, program, env, counter))
                    .toList(),
                values.stream()
                    .map(v -> alphaRenameExpr(v, program, env, counter))
                    .toList(),
                resultType, line, column);
            case TypedIfStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> new TypedIfStatement(
                alphaRenameExpr(cond, program, env, counter),
                alphaRenameStmt(body, program, env, counter), resultType, line,
                column);
            case TypedIfElseStatement(
                TypedExpression cond, TypedStatement ifBody,
                TypedStatement elseBody,
                Type resultType, int line, int column
            ) -> new TypedIfElseStatement(
                alphaRenameExpr(cond, program, env, counter),
                alphaRenameStmt(ifBody, program, env, counter),
                alphaRenameStmt(elseBody, program, env, counter),
                resultType, line, column);
            case TypedWhileStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> new TypedWhileStatement(
                alphaRenameExpr(cond, program, env, counter),
                alphaRenameStmt(body, program, env, counter), resultType, line,
                column);
            case TypedReturnStatement(
                List<TypedExpression> values, Type resultType, int line,
                int column
            ) -> new TypedReturnStatement(
                values.stream()
                    .map(v -> alphaRenameExpr(v, program, env, counter))
                    .toList(),
                resultType, line, column);
            case TypedProcedureCall(
                String name, List<TypedExpression> args, Type resultType,
                int line, int column
            ) -> new TypedProcedureCall(name,
                args.stream()
                    .map(a -> alphaRenameExpr(a, program, env, counter))
                    .toList(),
                resultType, line, column);
            case TypedBreakStatement _ -> stmt;
        };
    }

    private static TypedExpression alphaRenameExpr(TypedExpression expr, TypedProgram program,
        Deque<Map<String, String>> env, int[] counter) {
        return switch (expr) {
            case TypedVariableIdentifier(
                String name, Type type, int line, int column
            ) -> new TypedVariableIdentifier(alphaLookup(name, env), type, line,
                column);
            case TypedFunctionCall(
                String name, List<TypedExpression> args, Type type, int line,
                int column
            ) -> new TypedFunctionCall(name,
                args.stream()
                    .map(a -> alphaRenameExpr(a, program, env, counter))
                    .toList(),
                type, line, column);
            case TypedArrayAccess(
                TypedExpression array, TypedExpression index, Type type,
                int line, int column
            ) -> new TypedArrayAccess(
                alphaRenameExpr(array, program, env, counter),
                alphaRenameExpr(index, program, env, counter), type, line,
                column);
            case TypedLengthExpression(
                TypedExpression array, Type type, int line, int column
            ) -> new TypedLengthExpression(
                alphaRenameExpr(array, program, env, counter), type, line,
                column);
            case TypedArithmeticBinaryOperation(
                TypedExpression left, ArithmeticBinaryOperationType op,
                TypedExpression right,
                Type type, int line, int column
            ) -> new TypedArithmeticBinaryOperation(
                alphaRenameExpr(left, program, env, counter), op,
                alphaRenameExpr(right, program, env, counter), type, line,
                column);
            case TypedBooleanBinaryOperation(
                TypedExpression left, BooleanBinaryOperationType op,
                TypedExpression right,
                Type type, int line, int column
            ) -> new TypedBooleanBinaryOperation(
                alphaRenameExpr(left, program, env, counter), op,
                alphaRenameExpr(right, program, env, counter), type, line,
                column);
            case TypedComparisonOperation(
                TypedExpression left, ComparisonOperationType op,
                TypedExpression right, Type type,
                int line, int column
            ) -> new TypedComparisonOperation(
                alphaRenameExpr(left, program, env, counter), op,
                alphaRenameExpr(right, program, env, counter), type, line,
                column);
            case TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType op, TypedExpression operand,
                Type type, int line,
                int column
            ) -> new TypedArithmeticUnaryOperation(op,
                alphaRenameExpr(operand, program, env, counter), type, line, column);
            case TypedBooleanUnaryOperation(
                BooleanUnaryOperationType op, TypedExpression operand,
                Type type, int line,
                int column
            ) -> new TypedBooleanUnaryOperation(op,
                alphaRenameExpr(operand, program, env, counter), type, line, column);
            case TypedArrayLiteral(
                List<TypedExpression> elements, Type type, String id, int line,
                int column
            ) -> new TypedArrayLiteral(
                elements.stream()
                    .map(e -> alphaRenameExpr(e, program, env, counter))
                    .toList(),
                type, line, column, program);
            case TypedFieldAccess(
                TypedExpression object, String field, Type type, int line,
                int column
            ) -> new TypedFieldAccess(
                alphaRenameExpr(object, program, env, counter), field, type,
                line, column);
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _,
                 TypedStringLiteral _, TypedNullLiteral _ -> expr;
        };
    }

    private static TypedAssignmentTarget alphaRenameTarget(
        TypedAssignmentTarget target, TypedProgram program,
        Deque<Map<String, String>> env, int[] counter) {
        return switch (target) {
            case TypedIdentifierTarget(
                String name, Type type, int line, int column
            ) -> new TypedIdentifierTarget(alphaLookup(name, env), type, line,
                column);
            case TypedDeclarationTarget(
                String name, Type type, int line, int column
            ) -> new TypedDeclarationTarget(alphaFresh(name, env, counter), type,
                line, column);
            case TypedArrayAccessTarget(
                TypedExpression array, TypedExpression index, Type type,
                int line, int column
            ) -> new TypedArrayAccessTarget(
                alphaRenameExpr(array, program, env, counter),
                alphaRenameExpr(index, program, env, counter), type, line,
                column);
            case TypedFieldAccessTarget(
                TypedExpression object, String field, Type type, int line,
                int column
            ) -> new TypedFieldAccessTarget(
                alphaRenameExpr(object, program, env, counter), field, type,
                line, column);
            case TypedUnderscoreTarget _ -> target;
        };
    }

    /// Renames function names to ABI-mangled names and prefixes global variable
    /// names with "_<moduleName>_" to prevent clashes when multiple modules are
    /// merged. Uses TypingContext to resolve imported function signatures.
    ///
    /// Overload for callers that do not need module-namespaced globals. Uses ""
    /// as the module name, producing prefix "__", which is not a valid Eta
    /// identifier so it cannot collide with any real module.
    public static TypedProgram abiRename(TypedProgram program, TypingContext ctx) {
        return abiRename(program, ctx, "");
    }

    public static TypedProgram abiRename(TypedProgram program, TypingContext ctx,
        String moduleName) {
        Map<String, String> fnMap = new HashMap<>();
        Set<String> globalNames = new HashSet<>();

        // Pre-populate function map from definitions
        for (TypedDefinition def : program.definitions()) {
            if (def instanceof TypedFunctionDefinition fd) {
                fnMap.put(fd.name(), IRUtility.renameFunctionToABI(fd));
            } else if (def instanceof TypedGlobalVariableDeclaration g) {
                globalNames.add(g.name());
            }
        }

        // Build global rename map:
        //   main file (moduleName="")  → _g$0
        //   imported module            → _moduleName_g$0
        Map<String, String> globalMap = new HashMap<>();
        for (String gn : globalNames) {
            globalMap.put(gn, moduleName.isEmpty() ? IRUtility.renameGlobalToABI(gn) : "_" + moduleName + "_" + gn);
        }

        List<TypedASTNode> renamed = program.defsAndStmts().stream()
            .map(node -> node instanceof TypedDefinition def
                ? abiRenameDef(def, fnMap, globalMap, ctx)
                : abiRenameStmt((TypedStatement) node, fnMap, globalMap, ctx))
            .toList();

        return new TypedProgram(renamed, program.literals(), program.importedModules(),
            program.line(), program.column());
    }

    private static String abiLookupFn(String name, Map<String, String> fnMap,
        TypingContext ctx) {
        String abi = fnMap.get(name);
        if (abi != null) {
            return abi;
        }
        // Imported function — look up from typing context
        ctx.lookup(name).thenDo(sigma -> {
            if (sigma instanceof Type.FnType fnType) {
                fnMap.put(name, IRUtility.renameFunctionToABI(name, fnType));
            }
        });
        abi = fnMap.get(name);
        if (abi != null) {
            return abi;
        }
        throw new RuntimeException("ABI rename: unknown function " + name);
    }

    private static TypedDefinition abiRenameDef(TypedDefinition def,
        Map<String, String> fnMap, Map<String, String> globalMap,
        TypingContext ctx) {
        return switch (def) {
            case TypedFunctionDefinition(
                String name, List<TypedParameter> params, List<Type> retTypes,
                TypedBlock body,
                boolean isProcedure, int line, int column
            ) -> new TypedFunctionDefinition(
                abiLookupFn(name, fnMap, ctx), params, retTypes,
                (TypedBlock) abiRenameStmt(body, fnMap, globalMap, ctx),
                isProcedure, line, column);
            case TypedGlobalVariableDeclaration(
                String name, Type type, var init, int line, int column
            ) -> new TypedGlobalVariableDeclaration(
                globalMap.getOrDefault(name, name), type,
                init.then(e -> abiRenameExpr(e, fnMap, globalMap, ctx)), line,
                column);
            case TypedRecordDefinition _ -> def;
        };
    }

    private static TypedStatement abiRenameStmt(TypedStatement stmt,
        Map<String, String> fnMap, Map<String, String> globalMap,
        TypingContext ctx) {
        return switch (stmt) {
            case TypedBlock(
                List<TypedStatement> stmts, Type resultType, int line,
                int column
            ) -> new TypedBlock(stmts.stream()
                .map(s -> abiRenameStmt(s, fnMap, globalMap, ctx)).toList(),
                resultType, line, column);
            case TypedVariableDeclaration(
                List<TypedVariableDeclarator> decls, var init, Type resultType,
                int line, int column
            ) -> new TypedVariableDeclaration(
                decls.stream()
                    .map(d -> new TypedVariableDeclarator(
                        d.name(),
                        abiRenameType(d.type(), fnMap, globalMap, ctx),
                        d.line(), d.column()))
                    .toList(),
                init.then(e -> abiRenameExpr(e, fnMap, globalMap, ctx)),
                resultType, line, column);
            case TypedAssignment(
                List<TypedAssignmentTarget> targets,
                List<TypedExpression> values, Type resultType,
                int line, int column
            ) -> new TypedAssignment(
                targets.stream()
                    .map(t -> abiRenameTarget(t, fnMap, globalMap, ctx))
                    .toList(),
                values.stream()
                    .map(v -> abiRenameExpr(v, fnMap, globalMap, ctx)).toList(),
                resultType, line, column);
            case TypedIfStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> new TypedIfStatement(abiRenameExpr(cond, fnMap, globalMap, ctx),
                abiRenameStmt(body, fnMap, globalMap, ctx), resultType,
                line, column);
            case TypedIfElseStatement(
                TypedExpression cond, TypedStatement ifBody,
                TypedStatement elseBody,
                Type resultType, int line, int column
            ) -> new TypedIfElseStatement(
                abiRenameExpr(cond, fnMap, globalMap, ctx),
                abiRenameStmt(ifBody, fnMap, globalMap, ctx),
                abiRenameStmt(elseBody, fnMap, globalMap, ctx), resultType,
                line, column);
            case TypedWhileStatement(
                TypedExpression cond, TypedStatement body, Type resultType,
                int line, int column
            ) -> new TypedWhileStatement(
                abiRenameExpr(cond, fnMap, globalMap, ctx),
                abiRenameStmt(body, fnMap, globalMap, ctx), resultType, line,
                column);
            case TypedReturnStatement(
                List<TypedExpression> values, Type resultType, int line,
                int column
            ) -> new TypedReturnStatement(
                values.stream()
                    .map(v -> abiRenameExpr(v, fnMap, globalMap, ctx)).toList(),
                resultType, line, column);
            case TypedProcedureCall(
                String name, List<TypedExpression> args, Type resultType,
                int line, int column
            ) -> new TypedProcedureCall(abiLookupFn(name, fnMap, ctx),
                args.stream().map(a -> abiRenameExpr(a, fnMap, globalMap, ctx))
                    .toList(),
                resultType, line, column);
            case TypedBreakStatement _ -> stmt;
        };
    }

    private static Type abiRenameType(Type type, Map<String, String> fnMap,
        Map<String, String> globalMap, TypingContext ctx) {
        if (type instanceof Type.ArrayType(Type baseType, var size)) {
            Type renamedBase = abiRenameType(baseType, fnMap, globalMap, ctx);
            var renamedSize = size.then(s -> abiRenameExpr(s, fnMap, globalMap, ctx));
            return new Type.ArrayType(renamedBase, renamedSize);
        }
        return type;
    }

    private static TypedExpression abiRenameExpr(TypedExpression expr,
        Map<String, String> fnMap, Map<String, String> globalMap,
        TypingContext ctx) {
        return switch (expr) {
            case TypedVariableIdentifier(
                String name, Type type, int line, int column
            ) -> new TypedVariableIdentifier(globalMap.getOrDefault(name, name),
                type, line, column);
            case TypedFunctionCall(
                String name, List<TypedExpression> args, Type type, int line,
                int column
            ) -> new TypedFunctionCall(abiLookupFn(name, fnMap, ctx),
                args.stream().map(a -> abiRenameExpr(a, fnMap, globalMap, ctx))
                    .toList(),
                type, line, column);
            case TypedArrayAccess(
                TypedExpression array, TypedExpression index, Type type,
                int line, int column
            ) -> new TypedArrayAccess(
                abiRenameExpr(array, fnMap, globalMap, ctx),
                abiRenameExpr(index, fnMap, globalMap, ctx), type, line,
                column);
            case TypedLengthExpression(
                TypedExpression array, Type type, int line, int column
            ) -> new TypedLengthExpression(
                abiRenameExpr(array, fnMap, globalMap, ctx), type,
                line, column);
            case TypedArithmeticBinaryOperation(
                TypedExpression left, ArithmeticBinaryOperationType op,
                TypedExpression right,
                Type type, int line, int column
            ) -> new TypedArithmeticBinaryOperation(
                abiRenameExpr(left, fnMap, globalMap, ctx), op,
                abiRenameExpr(right, fnMap, globalMap, ctx), type, line,
                column);
            case TypedBooleanBinaryOperation(
                TypedExpression left, BooleanBinaryOperationType op,
                TypedExpression right,
                Type type, int line, int column
            ) -> new TypedBooleanBinaryOperation(
                abiRenameExpr(left, fnMap, globalMap, ctx), op,
                abiRenameExpr(right, fnMap, globalMap, ctx), type, line,
                column);
            case TypedComparisonOperation(
                TypedExpression left, ComparisonOperationType op,
                TypedExpression right, Type type,
                int line, int column
            ) -> new TypedComparisonOperation(
                abiRenameExpr(left, fnMap, globalMap, ctx), op,
                abiRenameExpr(right, fnMap, globalMap, ctx), type, line,
                column);
            case TypedArithmeticUnaryOperation(
                ArithmeticUnaryOperationType op, TypedExpression operand,
                Type type, int line,
                int column
            ) -> new TypedArithmeticUnaryOperation(op,
                abiRenameExpr(operand, fnMap, globalMap, ctx), type, line,
                column);
            case TypedBooleanUnaryOperation(
                BooleanUnaryOperationType op, TypedExpression operand,
                Type type, int line,
                int column
            ) -> new TypedBooleanUnaryOperation(op,
                abiRenameExpr(operand, fnMap, globalMap, ctx), type, line,
                column);
            case TypedArrayLiteral(
                List<TypedExpression> elements, Type type, String id, int line,
                int column
            ) -> new TypedArrayLiteral(
                elements.stream()
                    .map(e -> abiRenameExpr(e, fnMap, globalMap, ctx)).toList(),
                type, id, line, column);
            case TypedFieldAccess(
                TypedExpression object, String field, Type type, int line,
                int column
            ) -> new TypedFieldAccess(
                abiRenameExpr(object, fnMap, globalMap, ctx), field, type,
                line, column);
            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _,
                 TypedStringLiteral _, TypedNullLiteral _ -> expr;
        };
    }

    private static TypedAssignmentTarget abiRenameTarget(
        TypedAssignmentTarget target,
        Map<String, String> fnMap, Map<String, String> globalMap,
        TypingContext ctx) {
        return switch (target) {
            case TypedIdentifierTarget(
                String name, Type type, int line, int column
            ) -> new TypedIdentifierTarget(globalMap.getOrDefault(name, name),
                type, line, column);
            case TypedDeclarationTarget _ -> target;
            case TypedArrayAccessTarget(
                TypedExpression array, TypedExpression index, Type type,
                int line, int column
            ) -> new TypedArrayAccessTarget(
                abiRenameExpr(array, fnMap, globalMap, ctx),
                abiRenameExpr(index, fnMap, globalMap, ctx), type, line,
                column);
            case TypedFieldAccessTarget(
                TypedExpression object, String field, Type type, int line,
                int column
            ) -> new TypedFieldAccessTarget(
                abiRenameExpr(object, fnMap, globalMap, ctx), field, type,
                line, column);
            case TypedUnderscoreTarget _ -> target;
        };
    }
}
