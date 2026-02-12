package ag2583.sz684.clm357.amh445.bonix.lexer;

import java_cup.runtime.Scanner;
import java_cup.runtime.Symbol;
import java.util.Iterator;
import java.util.List;

// Code in this file (excluding documentation) written by Gemini Pro.

// TODO: AI disclosure for this in dd

/**
 * Adapter that creates a CUP {@link Scanner} from a list of pre-existing CUP
 * {@link Symbol}s.
 * <p>
 * Enables separation of the lexing phase from the parsing phase by storing
 * lexed tokens in a format a CUP parser can use later.
 */
public class BufferedScanner implements Scanner {

    private final Iterator<Symbol> iterator;

    /**
     * Returns a new {@code BufferedScanner} that draws symbols from the
     * provided list.
     *
     * @param tokens A list of {@link Symbol}s. Cannot be null.
     */
    public BufferedScanner(List<Symbol> tokens) {
        this.iterator = tokens.iterator();
    }

    /**
     * @return The next {@link Symbol} in the list, or EOF (Symbol with ID 0) if
     * the list is empty.
     */
    @Override
    public Symbol next_token() {
        if (iterator.hasNext()) {
            return iterator.next();
        }
        // If we run out of tokens, return EOF (sym.EOF is usually 0)
        // You might need to check your sym.java for the exact EOF constant
        return new Symbol(0);
    }
}
