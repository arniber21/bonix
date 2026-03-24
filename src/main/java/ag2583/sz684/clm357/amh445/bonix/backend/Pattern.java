package ag2583.sz684.clm357.amh445.bonix.backend;

public sealed interface Pattern {
    public record NodePattern() implements Pattern {}
    public record RegisterPattern() implements Pattern {}
    public record ImmediatePattern() implements Pattern {}
}
