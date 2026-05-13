package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import ag2583.sz684.clm357.amh445.bonix.ir.IRNode.*;
import ag2583.sz684.clm357.amh445.bonix.ir.SSAConstructor;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/// Shared lowered-IR semantics helpers for dataflow analyses.
public final class IRSemantics {

    private IRSemantics() {}

    public static Effects effects(IRStmt stmt) {
        return new Effects(
            SSAConstructor.defsOf(stmt),
            SSAConstructor.usesOf(stmt),
            generatedExpressions(stmt),
            tempCopy(stmt),
            writesMutableMemory(stmt),
            isUnknownCall(stmt)
        );
    }

    public static Set<ExpressionKey> generatedExpressions(IRStmt stmt) {
        var result = new LinkedHashSet<ExpressionKey>();
        switch (stmt) {
            case IRMove(var target, var source) -> {
                collectExpressions(source, result);
                if (!(target instanceof IRTemp)) {
                    collectExpressions(target, result);
                }
            }
            case IRExp(var expr) -> collectExpressions(expr, result);
            case IRCJump(var cond, _, _) -> collectExpressions(cond, result);
            case IRReturn(var rets) -> rets.forEach(ret -> collectExpressions(ret, result));
            case IRCallStmt(var target, _, var args) -> {
                collectExpressions(target, result);
                args.forEach(arg -> collectExpressions(arg, result));
            }
            case IRSet(_, var value) -> collectExpressions(value, result);
            case IRPhi _, IRLabel _, IRJump _, IRSeq _ -> {}
        }
        return Set.copyOf(result);
    }

    public static Maybe<CopyFact> tempCopy(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(IRTemp(var dest), IRTemp(var source)) when !dest.equals(source) ->
                Maybe.some(new CopyFact(dest, source));
            default -> Maybe.none();
        };
    }

    public static boolean writesMutableMemory(IRStmt stmt) {
        return switch (stmt) {
            case IRMove(IRMem(var expr, var memType), _) -> memType != MemType.IMMUTABLE && !isArrayLengthAddress(expr);
            default -> false;
        };
    }

    public static boolean isUnknownCall(IRStmt stmt) {
        return switch (stmt) {
            case IRCallStmt(IRName(var name), _, _) ->
                !name.equals("_eta_alloc")
                    && abiRecordConstructorName(name).isEmpty()
                    && !ag2583.sz684.clm357.amh445.bonix.optimization
                        .EffectSummaries.isPure(name);
            case IRCallStmt(_, _, _) -> true;
            default -> false;
        };
    }

    public static Maybe<AllocationSite> freshAllocation(IRStmt stmt, String functionName, StmtSite site) {
        Objects.requireNonNull(functionName);
        Objects.requireNonNull(site);
        return switch (stmt) {
            case IRCallStmt(IRName(var name), _, _) when name.equals("_eta_alloc") -> {
                AllocationKind kind = recordConstructorName(functionName)
                    .<AllocationKind>then(AllocationKind.Record::new)
                    .orElseGet(AllocationKind.Array::new);
                yield Maybe.some(new AllocationSite(functionName, site, kind));
            }
            case IRCallStmt(IRName(var name), _, _) ->
                abiRecordConstructorName(name).then(recordName ->
                    new AllocationSite(functionName, site, new AllocationKind.Record(recordName)));
            default -> Maybe.none();
        };
    }

    public static Maybe<String> recordConstructorName(String functionName) {
        return abiRecordConstructorName(functionName);
    }

    public static Maybe<String> abiRecordConstructorName(String functionName) {
        return parseAbiSignature(functionName).thenMaybe(sig ->
            parseSingleRecordReturn(sig.types())
                .onlyIf(recordName -> recordName.equals(sig.name())));
    }

    public static boolean containsESeq(IRExpr expr) {
        return switch (expr) {
            case IRESeq _ -> true;
            case IRMem(var inner, _) -> containsESeq(inner);
            case IRBinOp(_, var left, var right) -> containsESeq(left) || containsESeq(right);
            case IRCall(var target, var args) -> containsESeq(target) || args.stream().anyMatch(IRSemantics::containsESeq);
            default -> false;
        };
    }

    public static boolean isImmutableLoad(IRExpr expr) {
        return switch (expr) {
            case IRMem(var address, var memType) when memType == MemType.IMMUTABLE -> !containsESeq(address);
            case IRMem(var address, _) -> isArrayLengthAddress(address) && !containsESeq(address);
            default -> false;
        };
    }

    public static boolean isArrayLengthAddress(IRExpr expr) {
        return switch (expr) {
            case IRBinOp(var opType, var base, IRConst(long value)) ->
                opType == OpType.SUB && value == 8 && isPureOperand(base);
            default -> false;
        };
   }

   public static Maybe<ExpressionKey> expressionKey(IRExpr expr) {
        if (containsESeq(expr)) return Maybe.none();
        return switch (expr) {
            case IRBinOp _ when isPureScalarExpression(expr) ->
                Maybe.some(new ExpressionKey.Scalar(expr, tempsOf(expr)));
            case IRMem _ when isImmutableLoad(expr) ->
                Maybe.some(new ExpressionKey.ImmutableLoad(expr, tempsOf(expr)));
            default -> Maybe.none();
        };
    }

    public static boolean isPureScalarExpression(IRExpr expr) {
        return expr instanceof IRBinOp && isPureOperand(expr);
    }

    public static Set<String> tempsOf(IRExpr expr) {
        var temps = new LinkedHashSet<String>();
        collectTemps(expr, temps);
        return Set.copyOf(temps);
    }

    public static boolean killedBy(ExpressionKey key, Set<String> defs) {
        for (String temp : key.temps()) {
            if (defs.contains(temp)) return true;
        }
        return false;
    }

    private static boolean isPureOperand(IRExpr expr) {
        return switch (expr) {
            case IRConst _, IRTemp _, IRName _, IRGet _ -> true;
            case IRBinOp(_, var left, var right) -> isPureOperand(left) && isPureOperand(right);
            case IRMem _ -> isImmutableLoad(expr);
            case IRUndef _, IRCall _, IRESeq _ -> false;
        };
    }

    private static void collectTemps(IRExpr expr, Set<String> result) {
        switch (expr) {
            case IRTemp(var name) -> result.add(name);
            case IRGet(var shadow) -> result.add(shadow);
            case IRMem(var inner, _) -> collectTemps(inner, result);
            case IRBinOp(_, var left, var right) -> {
                collectTemps(left, result);
                collectTemps(right, result);
            }
            case IRCall(var target, var args) -> {
                collectTemps(target, result);
                args.forEach(arg -> collectTemps(arg, result));
            }
            case IRESeq(var stmt, var inner) -> {
                result.addAll(SSAConstructor.usesOf(stmt));
                collectTemps(inner, result);
            }
            case IRConst _, IRName _, IRUndef _ -> {}
        }
    }

    private static void collectExpressions(IRExpr expr, Set<ExpressionKey> result) {
        switch (expr) {
            case IRMem(var inner, _) -> {
                collectExpressions(inner, result);
                expressionKey(expr).thenDo(result::add);
            }
            case IRBinOp(_, var left, var right) -> {
                collectExpressions(left, result);
                collectExpressions(right, result);
                expressionKey(expr).thenDo(result::add);
            }
            case IRCall(var target, var args) -> {
                collectExpressions(target, result);
                args.forEach(arg -> collectExpressions(arg, result));
            }
            case IRESeq _, IRConst _, IRTemp _, IRName _, IRGet _, IRUndef _ -> {}
        }
    }

    private static Maybe<AbiSignature> parseAbiSignature(String functionName) {
        if (!functionName.startsWith("_I")) return Maybe.none();
        StringBuilder decodedName = new StringBuilder();
        for (int i = 2; i < functionName.length(); i++) {
            char c = functionName.charAt(i);
            if (c == '_') {
                if (i + 1 < functionName.length() && functionName.charAt(i + 1) == '_') {
                    decodedName.append('_');
                    i++;
                    continue;
                }
                return Maybe.some(new AbiSignature(decodedName.toString(), functionName.substring(i + 1)));
            }
            decodedName.append(c);
        }
        return Maybe.none();
    }

    private static Maybe<String> parseSingleRecordReturn(String encodedTypes) {
        if (encodedTypes.isEmpty() || encodedTypes.charAt(0) != 'r') return Maybe.none();
        int i = 1;
        while (i < encodedTypes.length() && Character.isDigit(encodedTypes.charAt(i))) i++;
        if (i == 1) return Maybe.none();
        int nameLength = Integer.parseInt(encodedTypes.substring(1, i));
        if (i + nameLength > encodedTypes.length()) return Maybe.none();
        return Maybe.some(encodedTypes.substring(i, i + nameLength));
    }

    private record AbiSignature(String name, String types) {}
}
