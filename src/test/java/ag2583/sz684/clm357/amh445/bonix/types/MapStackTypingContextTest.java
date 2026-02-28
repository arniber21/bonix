package ag2583.sz684.clm357.amh445.bonix.types;

/// Runs the full [TypingContextTest] suite against [MapStackTypingContext].
class MapStackTypingContextTest extends TypingContextTest {
    @Override
    TypingContext createContext() {
        return new MapStackTypingContext();
    }
}
