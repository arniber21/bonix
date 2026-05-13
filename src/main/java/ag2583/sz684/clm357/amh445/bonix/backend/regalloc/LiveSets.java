package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.bonix.backend.Operand;

import java.util.List;
import java.util.Set;

/// Per-instruction live-temp sets produced by [AsmLiveness].
/// `liveIn[i]`  = temps live entering instruction at index `i`.
/// `liveOut[i]` = temps live leaving instruction at index `i`.
public record LiveSets(List<Set<Operand.Temp>> liveIn, List<Set<Operand.Temp>> liveOut) {

    public LiveSets {
        if (liveIn.size() != liveOut.size()) {
            throw new IllegalArgumentException(
                    "liveIn/liveOut size mismatch: " + liveIn.size() + " vs " + liveOut.size());
        }
        liveIn = List.copyOf(liveIn);
        liveOut = List.copyOf(liveOut);
    }

    public int size() { return liveIn.size(); }
    public Set<Operand.Temp> in(int i) { return liveIn.get(i); }
    public Set<Operand.Temp> out(int i) { return liveOut.get(i); }
}
