package ag2583.sz684.clm357.amh445.bonix.types;

import java.util.List;

/// Abstraction for a type τ
public sealed interface Type {

    // Ordinary types (τ)

    /// Booleans
    Type BooleanType = new BaseType("bool");
    /// Integers
    Type IntegerType = new BaseType("int");

    // Statement result types (R)
    /// Unit (statement completes normally)
    Type UNIT = new UnitType();
    /// Void (statement never completes)
    Type VOID = new VoidType();

    // Context entry types (σ)
    /// Strings as Integer[]
    ArrayType StringType = new ArrayType(IntegerType);

    record BaseType(String identifier) implements Type {

    }

    // Base Types

    record ArrayType(Type baseType) implements Type {

    }

    /// Type of statements that complete normally
    record UnitType() implements Type {

    }

    /// Type of statements that never pass control forward (e.g., return)
    record VoidType() implements Type {

    }

    /// Variable binding: var τ
    record VarType(Type type) implements Type {

    }

    // Alias Types

    /// Function/procedure type: fn (τ1,...,τn) -> (τ'1,...,τ'm) Procedures have an empty
    /// returnTypes list.
    record FnType(List<Type> paramTypes, List<Type> returnTypes) implements Type {

    }

    /// Return-type marker for ρ in Γ: ret T
    record RetType(List<Type> returnTypes) implements Type {

    }

}
