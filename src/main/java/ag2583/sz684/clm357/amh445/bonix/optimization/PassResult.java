package ag2583.sz684.clm357.amh445.bonix.optimization;

/// Result of a single optimization pass application.
public record PassResult<T>(T result, boolean changed, PreservedAnalyses preservedAnalyses) {

    public static <T> PassResult<T> unchanged(T result) {
        return new PassResult<>(result, false, PreservedAnalyses.all());
    }

    public static <T> PassResult<T> changed(T result) {
        return new PassResult<>(result, true, PreservedAnalyses.none());
    }

    public static <T> PassResult<T> changed(T result, PreservedAnalyses preservedAnalyses) {
        return new PassResult<>(result, true, preservedAnalyses);
    }
}
