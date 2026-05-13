package ag2583.sz684.clm357.amh445.bonix.ir;

import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.ArrayType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.BoolType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Expression;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.FunctionDefinition;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.IntType;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.MethodSignature;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Parameter;
import ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.Type;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode;
import ag2583.sz684.clm357.amh445.bonix.ast.TypedASTNode.*;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class IRUtility {

//    /** Collect all string literals from a typed program. */
//    public static Set<String> getStringLiterals(TypedProgram program) {
//        Set<String> s = new HashSet<>();
//        for (TypedDefinition def : program.definitions()) {
//            collectStringsFromDefinition(def, s);
//        }
//        return s;
//    }
//
//    private static void collectStringsFromDefinition(TypedDefinition def, Set<String> s) {
//        switch (def) {
//            case TypedFunctionDefinition(
//                String _, List<TypedParameter> _, List<?> _, TypedBlock body,
//                boolean _, int _, int _
//            ) -> collectStringsFromStatement(body, s);
//            case TypedGlobalVariableDeclaration(
//                String _, ag2583.sz684.clm357.amh445.bonix.types.Type _,
//                Maybe<TypedExpression> init, int _, int _
//            ) -> init.thenDo(e -> collectStringsFromExpression(e, s));
//        }
//    }
//
//    private static void collectStringsFromStatement(TypedStatement stmt, Set<String> s) {
//        switch (stmt) {
//            case TypedBlock(List<TypedStatement> stmts, var _, int _, int _) -> {
//                for (TypedStatement st : stmts) collectStringsFromStatement(st, s);
//            }
//            case TypedVariableDeclaration(
//                List<?> _, Maybe<TypedExpression> init, var _, int _, int _
//            ) -> init.thenDo(e -> collectStringsFromExpression(e, s));
//            case TypedAssignment(
//                List<TypedAssignmentTarget> targets, List<TypedExpression> values,
//                var _, int _, int _
//            ) -> {
//                for (TypedAssignmentTarget t : targets) collectStringsFromTarget(t, s);
//                for (TypedExpression v : values) collectStringsFromExpression(v, s);
//            }
//            case TypedIfStatement(
//                TypedExpression cond, TypedStatement body, var _, int _, int _
//            ) -> {
//                collectStringsFromExpression(cond, s);
//                collectStringsFromStatement(body, s);
//            }
//            case TypedIfElseStatement(
//                TypedExpression cond, TypedStatement ifBody, TypedStatement elseBody,
//                var _, int _, int _
//            ) -> {
//                collectStringsFromExpression(cond, s);
//                collectStringsFromStatement(ifBody, s);
//                collectStringsFromStatement(elseBody, s);
//            }
//            case TypedWhileStatement(
//                TypedExpression cond, TypedStatement body, var _, int _, int _
//            ) -> {
//                collectStringsFromExpression(cond, s);
//                collectStringsFromStatement(body, s);
//            }
//            case TypedReturnStatement(List<TypedExpression> values, var _, int _, int _) -> {
//                for (TypedExpression v : values) collectStringsFromExpression(v, s);
//            }
//            case TypedProcedureCall(String _, List<TypedExpression> args, var _, int _, int _) -> {
//                for (TypedExpression a : args) collectStringsFromExpression(a, s);
//            }
//            case TypedBreakStatement _ -> {}
//        }
//    }
//
//    private static void collectStringsFromExpression(TypedExpression expr, Set<String> s) {
//        switch (expr) {
//            case TypedStringLiteral(String value, var _, int _, int _) -> s.add(value);
//            case TypedArrayLiteral(List<TypedExpression> elements, var _, int _, int _) -> {
//                for (TypedExpression e : elements) collectStringsFromExpression(e, s);
//            }
//            case TypedArithmeticBinaryOperation(
//                TypedExpression left, var _, TypedExpression right, var _, int _, int _
//            ) -> {
//                collectStringsFromExpression(left, s);
//                collectStringsFromExpression(right, s);
//            }
//            case TypedBooleanBinaryOperation(
//                TypedExpression left, var _, TypedExpression right, var _, int _, int _
//            ) -> {
//                collectStringsFromExpression(left, s);
//                collectStringsFromExpression(right, s);
//            }
//            case TypedComparisonOperation(
//                TypedExpression left, var _, TypedExpression right, var _, int _, int _
//            ) -> {
//                collectStringsFromExpression(left, s);
//                collectStringsFromExpression(right, s);
//            }
//            case TypedArithmeticUnaryOperation(var _, TypedExpression operand, var _, int _, int _) ->
//                collectStringsFromExpression(operand, s);
//            case TypedBooleanUnaryOperation(var _, TypedExpression operand, var _, int _, int _) ->
//                collectStringsFromExpression(operand, s);
//            case TypedFunctionCall(String _, List<TypedExpression> args, var _, int _, int _) -> {
//                for (TypedExpression a : args) collectStringsFromExpression(a, s);
//            }
//            case TypedLengthExpression(TypedExpression array, var _, int _, int _) ->
//                collectStringsFromExpression(array, s);
//            case TypedArrayAccess(
//                TypedExpression array, TypedExpression index, var _, int _, int _
//            ) -> {
//                collectStringsFromExpression(array, s);
//                collectStringsFromExpression(index, s);
//            }
//            case TypedIntLiteral _, TypedBoolLiteral _, TypedCharLiteral _,
//                 TypedVariableIdentifier _ -> {}
//        }
//    }
//
//    private static void collectStringsFromTarget(TypedAssignmentTarget target, Set<String> s) {
//        switch (target) {
//            case TypedArrayAccessTarget(
//                TypedExpression array, TypedExpression index, var _, int _, int _
//            ) -> {
//                collectStringsFromExpression(array, s);
//                collectStringsFromExpression(index, s);
//            }
//            case TypedIdentifierTarget _, TypedUnderscoreTarget _, TypedDeclarationTarget _ -> {}
//        }
//    }

    public static String renameGlobalToABI(String name) {
        return "_V" + name;
    }

    // --- Typed overloads for ABI name mangling ---

    public static String renameFunctionToABI(String name,
        ag2583.sz684.clm357.amh445.bonix.types.Type.FnType fnType) {
        StringBuilder sb = new StringBuilder("_I");
        sb.append(name.replaceAll("_", "__")).append("_");
        List<ag2583.sz684.clm357.amh445.bonix.types.Type> retTypes = fnType.returnTypes();
        if (retTypes.isEmpty()) {
            sb.append("p");
        } else if (retTypes.size() == 1) {
            sb.append(renameTypedType(retTypes.getFirst()));
        } else {
            sb.append("t").append(retTypes.size());
            for (ag2583.sz684.clm357.amh445.bonix.types.Type t : retTypes) {
                sb.append(renameTypedType(t));
            }
        }
        for (ag2583.sz684.clm357.amh445.bonix.types.Type t : fnType.paramTypes()) {
            sb.append(renameTypedType(t));
        }
        return sb.toString();
    }

    public static String renameFunctionToABI(FunctionDefinition def) {
        StringBuilder sb = new StringBuilder();
        renameFunctionToABIGivenInfo(sb, def.name(), def.returnTypes(), def.parameters());
        return sb.toString();
    }

    public static String renameFunctionToABI(MethodSignature sig) {
        StringBuilder sb = new StringBuilder();
        renameFunctionToABIGivenInfo(sb, sig.name(), sig.returnTypes(), sig.parameters());
        return sb.toString();
    }

    public static String renameFunctionToABI(TypedFunctionDefinition def) {
        StringBuilder sb = new StringBuilder();
        sb.append("_I");
        sb.append(def.name().replaceAll("_", "__"));
        sb.append("_");
        List<ag2583.sz684.clm357.amh445.bonix.types.Type> types = def.returnTypes();
        if (types.isEmpty()) {
            sb.append("p");
        } else if (types.size() == 1) {
            sb.append(renameTypedType(types.getFirst()));
        } else {
            sb.append("t");
            sb.append(types.size());
            for (ag2583.sz684.clm357.amh445.bonix.types.Type type : types) {
                sb.append(renameTypedType(type));
            }
        }
        for (TypedParameter parameter : def.parameters()) {
            sb.append(renameTypedType(parameter.type()));
        }
        return sb.toString();
    }

    private static void renameFunctionToABIGivenInfo(StringBuilder sb, String name,
        List<Type> types,
        List<Parameter> parameters) {
        sb.append("_I");
        sb.append(name.replaceAll("_", "__"));
        sb.append("_");
        if (types.isEmpty()) {
            sb.append("p");
        } else if (types.size() == 1) {
            sb.append(renameTypeInFunction(types.getFirst()));
        } else {
            sb.append("t");
            sb.append(types.size());
            for (Type type : types) {
                sb.append(renameTypeInFunction(type));
            }
        }

        for (Parameter parameter : parameters) {
            sb.append(renameTypeInFunction(parameter.type()));
        }
    }

    private static String renameTypeInFunction(Type type) {
        return switch (type) {
            case IntType(int _, int _) -> "i";
            case BoolType(int _, int _) -> "b";
            case ArrayType(
                Type baseType,
                Maybe<Expression> _,
                int _, int _
            ) -> "a" + renameTypeInFunction(baseType);
            case ag2583.sz684.clm357.amh445.bonix.ast.ASTNode.RecordType(
                String name, int _, int _
            ) -> "r" + name.length() + name;
        };
    }

    /**
     * Rename a bonix.types.Type for ABI encoding.
     */
    private static String renameTypedType(ag2583.sz684.clm357.amh445.bonix.types.Type type) {
        return switch (type) {
            case ag2583.sz684.clm357.amh445.bonix.types.Type.BaseType(String id) -> switch (id) {
                case "int" -> "i";
                case "bool" -> "b";
                default -> throw new RuntimeException("Unknown base type: " + id);
            };
            case ag2583.sz684.clm357.amh445.bonix.types.Type.ArrayType(
                ag2583.sz684.clm357.amh445.bonix.types.Type baseType,
                Maybe<?> _
            ) -> "a" + renameTypedType(baseType);
            case ag2583.sz684.clm357.amh445.bonix.types.Type.RecordType(String name) ->
                "r" + name.length() + name;
            default -> throw new RuntimeException("Cannot encode type in ABI: " + type);
        };
    }
}
