package ag2583.sz684.clm357.amh445.bonix.lexer;
import java_cup.runtime.*;
import ag2583.sz684.clm357.amh445.bonix.parser.*;

%%

%public
%class Lexer
%type Symbol
%function nextToken
%implements java_cup.runtime.Scanner
%line
%column

%unicode
%pack

%{
    private Symbol symbol(int type, Token value) {
        return new Symbol(type, line(), column(), value);
    }

    public Symbol next_token() throws java.io.IOException {
        return nextToken();
    }

    public sealed interface Token {
        public int line();
        public int column();
        String tokenName();

        default String location() {
            return line() + ":" + column();
        }

        /// Helper method to format location and token name
        /// @return formatted string "line:column tokenname"
        default String locationNameAsString() {
            return location() + " " + tokenName();
        }

        record KeywordUse(int line, int column) implements Token {
            public String tokenName() { return "use"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordIf(int line, int column) implements Token {
            public String tokenName() { return "if"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordInt(int line, int column) implements Token {
            public String tokenName() { return "int"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordBool(int line, int column) implements Token {
            public String tokenName() { return "bool"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordWhile(int line, int column) implements Token {
            public String tokenName() { return "while"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordElse(int line, int column) implements Token {
            public String tokenName() { return "else"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordReturn(int line, int column) implements Token {
            public String tokenName() { return "return"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordLength(int line, int column) implements Token {
            public String tokenName() { return "length"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordTrue(int line, int column) implements Token {
            public String tokenName() { return "true"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordFalse(int line, int column) implements Token {
            public String tokenName() { return "false"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record Identifier(int line, int column, String name) implements Token {
            public String tokenName() { return name; }
            @Override
            public String toString() { return location() + " id " + tokenName(); }
        }

        record StringLiteral(int line, int column, String value) implements Token {
            public String tokenName() { return "string"; }
            @Override
            public String toString() {
                return locationNameAsString() + " " + escapeString(value);
            }

            /// Escapes special characters in strings for display purposes.
            /// This ensures that newlines, tabs, etc. appear as \n, \t rather than actual characters.
            private static String escapeString(String s) {
                StringBuilder sb = new StringBuilder();
                for (int cp : s.codePoints().toArray()) {
                    sb.append(switch (cp) {
                        case '\n' -> "\\n";
                        case '\t' -> "\\t";
                        case '\r' -> "\\r";
                        case '\f' -> "\\f";
                        case '\\' -> "\\\\";
                        case '\'' -> "'";
                        case '\"' -> "\\\"";
                        default -> cp < 256 ? String.valueOf((char) cp) 
                                    : String.format("\\x{%x}", cp);
                    });
                }
                return sb.toString();
            }
        }

        record CharacterLiteral(int line, int column, int value) implements Token {
            public String tokenName() { return "character"; }
            @Override
            public String toString() {
                return locationNameAsString() + " " + escapeChar(value);
            }

            private static String escapeChar(int cp) {
                return switch (cp) {
                   case '\n' -> "\\n";
                   case '\t' -> "\\t";
                   case '\r' -> "\\r";
                   case '\f' -> "\\f";
                   case '\\' -> "\\\\";
                   case '\'' -> "\\'";
                   case '"' -> "\"";
                   default -> cp < 256 ? String.valueOf((char) cp) 
                               : String.format("\\x{%x}", cp);
               };
            }
        }

        record IntegerLiteral(int line, int column, Long value) implements Token {
            public String tokenName() { return "integer"; }
            @Override
            public String toString() { return locationNameAsString() + " " + Long.toUnsignedString(value); }
        }

        record OpPlus(int line, int column) implements Token {
            public String tokenName() { return "+"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpMinus(int line, int column) implements Token {
            public String tokenName() { return "-"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpTimes(int line, int column) implements Token {
            public String tokenName() { return "*"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpSlash(int line, int column) implements Token {
            public String tokenName() { return "/"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpMod(int line, int column) implements Token {
            public String tokenName() { return "%"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpHighMult(int line, int column) implements Token {
            public String tokenName() { return "*>>"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpNot(int line, int column) implements Token {
            public String tokenName() { return "!"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpEquals(int line, int column) implements Token {
            public String tokenName() { return "="; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpDoubleEquals(int line, int column) implements Token {
            public String tokenName() { return "=="; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpNotEquals(int line, int column) implements Token {
            public String tokenName() { return "!="; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpLessThan(int line, int column) implements Token {
            public String tokenName() { return "<"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpLessEquals(int line, int column) implements Token {
            public String tokenName() { return "<="; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpGreaterThan(int line, int column) implements Token {
            public String tokenName() { return ">"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpGreaterEquals(int line, int column) implements Token {
            public String tokenName() { return ">="; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpAnd(int line, int column) implements Token {
            public String tokenName() { return "&"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record OpOr(int line, int column) implements Token {
            public String tokenName() { return "|"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record LeftParen(int line, int column) implements Token {
            public String tokenName() { return "("; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record RightParen(int line, int column) implements Token {
            public String tokenName() { return ")"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record LeftBrace(int line, int column) implements Token {
            public String tokenName() { return "{"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record RightBrace(int line, int column) implements Token {
            public String tokenName() { return "}"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record LeftBracket(int line, int column) implements Token {
            public String tokenName() { return "["; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record RightBracket(int line, int column) implements Token {
            public String tokenName() { return "]"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record Colon(int line, int column) implements Token {
            public String tokenName() { return ":"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record Semicolon(int line, int column) implements Token {
            public String tokenName() { return ";"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record Comma(int line, int column) implements Token {
            public String tokenName() { return ","; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record Underscore(int line, int column) implements Token {
            public String tokenName() { return "_"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordRecord(int line, int column) implements Token {
            public String tokenName() { return "record"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordNull(int line, int column) implements Token {
            public String tokenName() { return "null"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record KeywordBreak(int line, int column) implements Token {
            public String tokenName() { return "break"; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record Dot(int line, int column) implements Token {
            public String tokenName() { return "."; }
            @Override
            public String toString() { return locationNameAsString(); }
        }

        record LexError(int line, int column, String message) implements Token {
            public String tokenName() { return "error"; }

            @Override
            public String toString() {
                return line() + ":" + column() + " error:" + message;
            }
        }
    }

    public int line() { return yyline + 1; }
    public int column() { return yycolumn + 1; }

    final int MAX_UNICODE = Integer.parseInt("10FFFF", 16);

    StringBuffer string = new StringBuffer();
    int stringStartLine;
    int stringStartCol;

    int ch = '\0';
    boolean characterExists = false;
    boolean tooManyCharacters = false;
    int charStartLine;
    int charStartCol;

    public void setChr(int ch) {
        if (characterExists) {
            tooManyCharacters = true;
            return;
        }
        this.ch = ch;
        characterExists = true;
    }

    public int getAndResetChr() {
        characterExists = false;
        return ch;
    }
%}

Whitespace = [ \t\f\r\n]
Letter = [a-zA-Z]
Digit = [0-9]
Identifier = {Letter}({Digit}|{Letter}|_|\')*
Integer = "0"|[1-9]{Digit}*
LineTerminator = \r|\n|\r\n
InputCharacter = [^\r\n]
EndOfLineComment = "//" {InputCharacter}* {LineTerminator}?

%state STRING
%state CHARACTER
%state ERROR
%%

<YYINITIAL> {
    /* keywords */
    "if"             { return symbol(Symbols.IF, new Token.KeywordIf(line(), column())); }
    "int"            { return symbol(Symbols.INT, new Token.KeywordInt(line(), column())); }
    "bool"           { return symbol(Symbols.BOOL, new Token.KeywordBool(line(), column())); }
    "use"            { return symbol(Symbols.USE, new Token.KeywordUse(line(), column())); }
    "while"          { return symbol(Symbols.WHILE, new Token.KeywordWhile(line(), column())); }
    "else"           { return symbol(Symbols.ELSE, new Token.KeywordElse(line(), column())); }
    "return"         { return symbol(Symbols.RETURN, new Token.KeywordReturn(line(), column())); }
    "length"         { return symbol(Symbols.LENGTH, new Token.KeywordLength(line(), column())); }
    "true"           { return symbol(Symbols.TRUE, new Token.KeywordTrue(line(), column())); }
    "false"          { return symbol(Symbols.FALSE, new Token.KeywordFalse(line(), column())); }
    "record"         { return symbol(Symbols.RECORD, new Token.KeywordRecord(line(), column())); }
    "null"           { return symbol(Symbols.NULL, new Token.KeywordNull(line(), column())); }
    "break"          { return symbol(Symbols.BREAK, new Token.KeywordBreak(line(), column())); }
    "_"              { return symbol(Symbols.UNDERSCORE, new Token.Underscore(line(), column())); }
    
    /* identifiers */
    {Identifier}    { return symbol(Symbols.IDENTIFIER, new Token.Identifier(line(), column(), yytext())); }

    /* literals */
    {Integer}       {
                        try {
                            return symbol(Symbols.INTEGER_LITERAL, new Token.IntegerLiteral(line(), column(),
                                     Long.parseUnsignedLong(yytext())));
                        } catch (NumberFormatException e) {
                            yybegin(ERROR);
                            return symbol(Symbols.error, new Token.LexError(line(), column(),
                            "Invalid integer literal"));
                        }
                    }
    \"              { string.setLength(0); 
                      stringStartLine = line();
                      stringStartCol = column(); 
                      yybegin(STRING);}
    \'              { charStartLine = line(); 
                      charStartCol = column(); 
                      yybegin(CHARACTER);}

    /* operators */
    \!              { return symbol(Symbols.NOT, new Token.OpNot(line(), column())); }
    \*>>            { return symbol(Symbols.HIGH_MULT, new Token.OpHighMult(line(), column())); }
    \*              { return symbol(Symbols.TIMES, new Token.OpTimes(line(), column())); }
    \/              { return symbol(Symbols.DIVIDE, new Token.OpSlash(line(), column())); }
    %               { return symbol(Symbols.MODULO, new Token.OpMod(line(), column())); }
    \+              { return symbol(Symbols.PLUS, new Token.OpPlus(line(), column())); }
    -               { return symbol(Symbols.MINUS, new Token.OpMinus(line(), column())); }
    =               { return symbol(Symbols.GETS, new Token.OpEquals(line(), column())); }
    >=              { return symbol(Symbols.GEQ, new Token.OpGreaterEquals(line(), column())); }
    >               { return symbol(Symbols.GT, new Token.OpGreaterThan(line(), column())); }
    \<=             { return symbol(Symbols.LEQ, new Token.OpLessEquals(line(), column())); }
    \<              { return symbol(Symbols.LT, new Token.OpLessThan(line(), column())); }
    ==              { return symbol(Symbols.EQUAL, new Token.OpDoubleEquals(line(), column())); }
    \!=             { return symbol(Symbols.NOT_EQUAL, new Token.OpNotEquals(line(), column())); }
    &               { return symbol(Symbols.AND, new Token.OpAnd(line(), column())); }
    \|              { return symbol(Symbols.OR, new Token.OpOr(line(), column())); }
    \.              { return symbol(Symbols.DOT, new Token.Dot(line(), column())); }
    :               { return symbol(Symbols.COLON, new Token.Colon(line(), column())); }
    ;               { return symbol(Symbols.SEMICOLON, new Token.Semicolon(line(), column())); }
    ,               { return symbol(Symbols.COMMA, new Token.Comma(line(), column())); }
    \[              { return symbol(Symbols.OPEN_BRACKET, new Token.LeftBracket(line(), column())); }
     ]              { return symbol(Symbols.CLOSE_BRACKET, new Token.RightBracket(line(), column())); }
    \(              { return symbol(Symbols.OPEN_PAREN, new Token.LeftParen(line(), column())); }
    \)              { return symbol(Symbols.CLOSE_PAREN, new Token.RightParen(line(), column())); }
    \{              { return symbol(Symbols.OPEN_BRACE, new Token.LeftBrace(line(), column())); }
    \}              { return symbol(Symbols.CLOSE_BRACE, new Token.RightBrace(line(), column())); }

    /* comments and whitespace */
    {EndOfLineComment}  { /* ignore */ }
    {Whitespace}        { /* ignore */ }
}

<STRING> {
  {LineTerminator}                  {   yybegin(ERROR);
                                        return symbol(Symbols.error, new Token.LexError(stringStartLine,
                                        stringStartCol,
                                        "multiline string disallowed")); }
  <<EOF>>                           {   yybegin(ERROR);
                                        return symbol(Symbols.error, new Token.LexError(stringStartLine,
                                        stringStartCol,
                                        "EOF found while parsing string")); }
  \"                                {   yybegin(YYINITIAL);
                                        return symbol(Symbols.STRING_LITERAL, new Token.StringLiteral(stringStartLine,
                                        stringStartCol,
                                        string.toString())); }
  \\x\{([0-9a-fA-F]{1, 6})\}               {
                                        // Extract hex digits using regex
                                        java.util.regex.Pattern p = 
                                                java.util.regex.Pattern.compile(
                                                "\\\\x\\{([0-9a-fA-F]{1,6})\\}");
                                        java.util.regex.Matcher m = p.matcher(yytext());
                                        if (m.matches()) {
                                           String hex = m.group(1);
                                           int codePoint = Integer.parseInt(hex, 16);
                                           if (codePoint > MAX_UNICODE) {
                                               yybegin(ERROR);
                                               return symbol(Symbols.error, new Token.LexError(
                                                       stringStartLine,
                                                       stringStartCol,
                                               "Invalid escape sequence"));
                                           }
                                           string.appendCodePoint(codePoint);
                                        }
                                    }
      \\x                            { yybegin(ERROR);
                                       return symbol(Symbols.error, new Token.LexError(stringStartLine,
                                       stringStartCol,
                                       "Invalid escape sequence")); }
      \\f                            { string.append('\f'); }
      \\t                            { string.append('\t'); }
      \\n                            { string.append('\n'); }
      \\r                            { string.append('\r'); }
      \\\"                           { string.append('\"'); }
      \\\\                           { string.append('\\'); }
      [^\f\t\n\r\"\\]+               { string.append( yytext() ); }
}

<CHARACTER> {
    {LineTerminator}                {   yybegin(ERROR);
                                        return symbol(Symbols.error, new Token.LexError(charStartLine,
                                        charStartCol,
                                        "multiline character disallowed")); }
    <<EOF>>                         {   yybegin(ERROR);
                                        return symbol(Symbols.error, new Token.LexError(charStartLine,
                                        charStartCol,
                                        "EOF found while parsing character")); }
    \'                              {
                                        if (tooManyCharacters) {
                                            tooManyCharacters = false;
                                            characterExists = false;
                                            yybegin(ERROR);
                                            return symbol(Symbols.error, new Token.LexError(charStartLine,
                                            charStartCol,
                                            "Invalid character literal"));
                                        }
                                        if (!characterExists) {
                                            yybegin(ERROR);
                                            return symbol(Symbols.error, new Token.LexError(charStartLine,
                                            charStartCol,
                                            "empty character literal"));
                                        }
                                        yybegin(YYINITIAL);
                                        return symbol(Symbols.CHARACTER_LITERAL, new Token.CharacterLiteral(charStartLine,
                                        charStartCol,
                                        getAndResetChr()));
                                    }
    \\x\{([0-9a-fA-F]{1, 6})\}       {
                                        // Extract hex digits using regex
                                        java.util.regex.Pattern p = 
                                                java.util.regex.Pattern.compile(
                                                "\\\\x\\{([0-9a-fA-F]{1,6})\\}");
                                        java.util.regex.Matcher m = p.matcher(yytext());
                                        if (m.matches()) {
                                           String hex = m.group(1);
                                           try {
                                               int codePoint = Integer.parseInt(hex, 16);           
                                               if (codePoint > MAX_UNICODE) {
                                                  yybegin(ERROR);
                                                  return symbol(Symbols.error, new Token.LexError(
                                                          charStartLine,
                                                          charStartCol,
                                                          "Invalid escape sequence"));
                                              }
                                              setChr((char) codePoint);
                                           } catch (NumberFormatException e) {
                                               return symbol(Symbols.error, new Token.LexError(
                                                       charStartLine,
                                                       charStartCol,
                                                       "Invalid escape sequence"));
                                           }
                                        }
                                     }
    \\x                              { yybegin(ERROR);
                                       return symbol(Symbols.error, new Token.LexError(charStartLine,
                                       charStartCol,
                                       "Invalid escape sequence")); }
    \\f                              { setChr('\f'); }
    \\t                              { setChr('\t'); }
    \\n                              { setChr('\n'); }
    \\r                              { setChr('\r'); }
    \\\'                             { setChr('\''); }
    \\\\                             { setChr('\\'); }
    [^\f\t\n\r\"\\]                  { setChr(yycharat(0)); }
}

<ERROR> {
[^]                                 { /* ignore */}
}

/* error fallback */
[^]                                 {   yybegin(ERROR);
                                        return symbol(Symbols.error, new Token.LexError(line(), column(),
                                       "Illegal character " + yytext())); }
