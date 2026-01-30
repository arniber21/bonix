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
        boolean allLowercase = "example".matches(identifierRegex);
        boolean allowsNumbersAndUnderscoreAndPrime = "example123_prime’".matches(identifierRegex);
        boolean allowsAllNumbersAfterFirstChar = "x2753".matches(identifierRegex);
        boolean allowsUppercase = "EXAMPLE_NAME".matches(identifierRegex);
        boolean uppercaseLowercaseNumbersUnderscoreTogether = "eXample_Name_2024".matches(identifierRegex);

        assertTrue(allLowercase);
        assertTrue(allowsNumbersAndUnderscoreAndPrime);
        assertTrue(allowsAllNumbersAfterFirstChar);
        assertTrue(allowsUppercase);
        assertTrue(uppercaseLowercaseNumbersUnderscoreTogether);

        // Negative tests
        boolean startingWithUnderscore = "_example".matches(identifierRegex);
        boolean specialCharacters = "ex@mpl$".matches(identifierRegex);
        boolean startsWithNumbers = "12example_name".matches(identifierRegex);

        assertFalse(startingWithUnderscore);
        assertFalse(specialCharacters);
        assertFalse(startsWithNumbers);
    }

    @Test
    public void testIntegerRegex() {
        String integerRegex = "0|[1-9][0-9]*";

        // Positive tests
        assertTrue("0".matches(integerRegex));
        assertTrue("7".matches(integerRegex));
        assertTrue("42".matches(integerRegex));
        assertTrue("9001".matches(integerRegex));

        // Negative tests
        assertFalse("00".matches(integerRegex));
        assertFalse("01".matches(integerRegex));
        assertFalse("-1".matches(integerRegex));
        assertFalse("1_000".matches(integerRegex));
    }

    @Test
    public void testLineTerminatorRegex() {
        String lineTerminatorRegex = "\\r\\n|\\r|\\n";

        assertTrue("\r".matches(lineTerminatorRegex));
        assertTrue("\n".matches(lineTerminatorRegex));
        assertTrue("\r\n".matches(lineTerminatorRegex));

        assertFalse("".matches(lineTerminatorRegex));
        assertFalse("\n\r".matches(lineTerminatorRegex));
    }

    @Test
    public void testEndOfLineCommentRegex() {
        String endOfLineCommentRegex = "//[^\\r\\n]*(\\r\\n|\\r|\\n)?";

        assertTrue("//comment".matches(endOfLineCommentRegex));
        assertTrue("//comment with spaces".matches(endOfLineCommentRegex));
        assertTrue("//comment\twith\twhitespace".matches(endOfLineCommentRegex));
        assertTrue("//".matches(endOfLineCommentRegex));
        assertTrue("//comment\n".matches(endOfLineCommentRegex));
        assertTrue("//comment\r\n".matches(endOfLineCommentRegex));

        assertFalse("/ /comment".matches(endOfLineCommentRegex));
        assertFalse("///\nextra".matches(endOfLineCommentRegex));
        assertFalse("//comment\nmore".matches(endOfLineCommentRegex));
    }

    @Test
    public void testStringContentChunkRegex() {
        String stringContentChunkRegex = "[^\\f\\t\\n\\r\\\"\\\\]+";

        assertTrue("hello".matches(stringContentChunkRegex));
        assertTrue("spaces are ok".matches(stringContentChunkRegex));
        assertTrue("punctuation,!?.;".matches(stringContentChunkRegex));

        assertFalse("line\nbreak".matches(stringContentChunkRegex));
        assertFalse("tab\tbreak".matches(stringContentChunkRegex));
        assertFalse("quote\"break".matches(stringContentChunkRegex));
        assertFalse("backslash\\break".matches(stringContentChunkRegex));
    }

    @Test
    public void testStringEscapeRegex() {
        String stringEscapeRegex = "\\\\f|\\\\t|\\\\r|\\\\\"|\\\\\\\\";

        assertTrue("\\f".matches(stringEscapeRegex));
        assertTrue("\\t".matches(stringEscapeRegex));
        assertTrue("\\r".matches(stringEscapeRegex));
        assertTrue("\\\"".matches(stringEscapeRegex));
        assertTrue("\\\\".matches(stringEscapeRegex));

        assertFalse("\\n".matches(stringEscapeRegex));
        assertFalse("\\'".matches(stringEscapeRegex));
        assertFalse("\\a".matches(stringEscapeRegex));
    }

    @Test
    public void testCharacterLiteralContentRegex() {
        String characterLiteralContentRegex = "[^\\f\\t\\n\\r\\\"\\\\]";
        String characterEscapeRegex = "\\\\f|\\\\t|\\\\r|\\\\'|\\\\\\\\";

        assertTrue("a".matches(characterLiteralContentRegex));
        assertTrue("Z".matches(characterLiteralContentRegex));
        assertTrue("7".matches(characterLiteralContentRegex));

        assertFalse("\n".matches(characterLiteralContentRegex));
        assertFalse("\t".matches(characterLiteralContentRegex));
        assertFalse("\"".matches(characterLiteralContentRegex));
        assertFalse("\\".matches(characterLiteralContentRegex));

        assertTrue("\\f".matches(characterEscapeRegex));
        assertTrue("\\t".matches(characterEscapeRegex));
        assertTrue("\\r".matches(characterEscapeRegex));
        assertTrue("\\'".matches(characterEscapeRegex));
        assertTrue("\\\\".matches(characterEscapeRegex));

        assertFalse("\\n".matches(characterEscapeRegex));
        assertFalse("\\\"".matches(characterEscapeRegex));
    }
}
