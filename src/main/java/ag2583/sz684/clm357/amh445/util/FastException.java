package ag2583.sz684.clm357.amh445.util;

/**
 * Exceptions that extend this class will be logged differently to regular exceptions. Specifically, the stack trace of
 * the {@link cms.www.util.ExceptionReporter#report} call will be logged, rather than the exception's stack trace. This
 * allows a {@code FastException} to be a singleton class.
 */
public abstract class FastException extends Exception {
    protected FastException() {}

    protected abstract FastException create();

    public FastException withStackTrace() {
        FastException e = create();
        return (FastException) e.customFillInStackTrace();
    }

    /**
     * There is no meaningful stack trace for this exception because it is supposed to always be handled.
     */
    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }

    public synchronized Throwable customFillInStackTrace() {
        return super.fillInStackTrace();
    }
}
