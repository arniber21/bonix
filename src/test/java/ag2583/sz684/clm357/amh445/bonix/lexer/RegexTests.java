package ag2583.sz684.clm357.amh445.bonix.lexer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RegexTests {
    /// Tests for regex expression used to match against identifiers in Eta.
    /// The Regex is generated from the following specification:
    ///
    /// "Identifiers, including variable names, start with any letter and may continue with any sequence of letters,
    /// numbers, the underscore character (_), or single-quote characters"
    @Test
    public void testIdentifierRegex() {
        String identifierRegex = "[a-zA-Z][a-zA-Z0-9_’]*";

        // Positive tests
        boolean allLowercase = "gaysex".matches(identifierRegex);
        boolean allowsNumbersAndUnderscoreAndPrime = "gaysex123_prime’".matches(identifierRegex);
        boolean allowsAllNumbersAfterFirstChar = "g2753".matches(identifierRegex);
        boolean allowsUppercase = "LESBIANSEX_IS_COOL".matches(identifierRegex);
        boolean uppercaseLowercaseNumbersUnderscoreTogether = "gAYSEX_and_lesbiansex_is_c00l".matches(identifierRegex);

        assertTrue(allLowercase);
        assertTrue(allowsNumbersAndUnderscoreAndPrime);
        assertTrue(allowsAllNumbersAfterFirstChar);
        assertTrue(allowsUppercase);
        assertTrue(uppercaseLowercaseNumbersUnderscoreTogether);

        // Negative tests
        boolean startingWithUnderscore = "_gaysex".matches(identifierRegex);
        boolean specialCharacters = "g@y$ex".matches(identifierRegex);
        boolean startsWithNumbers = "12lesbian_sex".matches(identifierRegex);

        assertFalse(startingWithUnderscore);
        assertFalse(specialCharacters);
        assertFalse(startsWithNumbers);
    }
}
