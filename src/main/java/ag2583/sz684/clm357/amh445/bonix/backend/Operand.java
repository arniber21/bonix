package ag2583.sz684.clm357.amh445.bonix.backend;

public sealed interface Operand permits Operand.Immediate, Operand.Register, Operand.MemoryLiteral, Operand.Label {

    record Register() implements Operand {

    }

    record Immediate() implements Operand {

    }

    record MemoryLiteral() implements Operand {

    }

    record Label() implements Operand {

    }


}
