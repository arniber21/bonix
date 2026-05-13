package ag2583.sz684.clm357.amh445.bonix.ir.dataflow;

import java.util.Objects;

/// A temp-to-temp copy fact `dest = source`.
public record CopyFact(String dest, String source) {
    public CopyFact {
        dest = Objects.requireNonNull(dest);
        source = Objects.requireNonNull(source);
    }

    public boolean mentions(String temp) {
        return dest.equals(temp) || source.equals(temp);
    }
}
