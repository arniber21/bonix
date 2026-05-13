package ag2583.sz684.clm357.amh445.bonix.backend.regalloc;

import ag2583.sz684.clm357.amh445.util.FastException;

/// Error type for register-allocation failures. Used as the `E` type in
/// `Result<AllocResult, RegAllocError>` returned from
/// [GraphColoringRegAlloc#tryAllocate].
///
/// Extends [FastException] so construction is cheap (no stack-trace fill)
/// — appropriate for an error type that is part of the type signature
/// rather than thrown for control flow.
public final class RegAllocError extends FastException {

    private final String message;

    public RegAllocError(String message) { this.message = message; }

    @Override
    public String getMessage() { return message; }

    @Override
    protected FastException create() { return new RegAllocError(message); }

    public static RegAllocError of(String fmt, Object... args) {
        return new RegAllocError(String.format(fmt, args));
    }
}
