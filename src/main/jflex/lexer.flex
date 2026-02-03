package ag2583.sz684.clm357.amh445.bonix.lexer;

%%

%public
%class Lexer
%type Token
%function nextToken
%line
%column

%unicode
%pack

%{
    public sealed interface Token {
        public int line();
        public int column();
        String tokenName();

        /// Helper method to format location and token name
        /// @return formatted string "line:column tokenname"
        default String locationNameAsString() {
            return line() + ":" + column() + " " + tokenName();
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
            public String tokenName() { return "id"; }
            @Override
            public String toString() { return locationNameAsString() + " " + name; }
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
                    System.out.println(String.format("\\x{%x}", cp));
                    sb.append(switch (cp) {
                        case '\n' -> "\\n";
                        case '\t' -> "\\t";
                        case '\r' -> "\\r";
                        case '\f' -> "\\f";
                        case '\\' -> "\\";
                        case '\'' -> "'";
                        case '\"' -> "\"";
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
                   case '\\' -> "\\";
                   case '\'' -> "'";
                   case '\"' -> "\"";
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
    "if"             { return new Token.KeywordIf(line(), column()); }
    "int"            { return new Token.KeywordInt(line(), column()); }
    "bool"           { return new Token.KeywordBool(line(), column()); }
    "use"            { return new Token.KeywordUse(line(), column()); }
    "while"          { return new Token.KeywordWhile(line(), column()); }
    "else"           { return new Token.KeywordElse(line(), column()); }
    "return"         { return new Token.KeywordReturn(line(), column()); }
    "length"         { return new Token.KeywordLength(line(), column()); }
    "true"           { return new Token.KeywordTrue(line(), column()); }
    "false"          { return new Token.KeywordFalse(line(), column()); }
    "_"              { return new Token.Underscore(line(), column()); }
    
    /* identifiers */
    {Identifier}    { return new Token.Identifier(line(), column(), yytext()); }

    /* literals */
    {Integer}       { 
                        try {
                            return new Token.IntegerLiteral(line(), column(),
                                     Long.parseUnsignedLong(yytext()));
                        } catch (NumberFormatException e) {
                            yybegin(ERROR);
                            return new Token.LexError(line(), column(), 
                            "Invalid integer literal");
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
    \!              { return new Token.OpNot(line(), column()); }
    \*>>            { return new Token.OpHighMult(line(), column()); }
    \*              { return new Token.OpTimes(line(), column()); }
    \/              { return new Token.OpSlash(line(), column()); }
    %               { return new Token.OpMod(line(), column()); }
    \+              { return new Token.OpPlus(line(), column()); }
    -               { return new Token.OpMinus(line(), column()); }
    =               { return new Token.OpEquals(line(), column()); }
    >=              { return new Token.OpGreaterEquals(line(), column()); }
    >               { return new Token.OpGreaterThan(line(), column()); }
    \<=             { return new Token.OpLessEquals(line(), column()); }
    \<              { return new Token.OpLessThan(line(), column()); }
    ==              { return new Token.OpDoubleEquals(line(), column()); }
    \!=             { return new Token.OpNotEquals(line(), column()); }
    &               { return new Token.OpAnd(line(), column()); }
    \|              { return new Token.OpOr(line(), column()); }
    :               { return new Token.Colon(line(), column()); }
    ;               { return new Token.Semicolon(line(), column()); }
    ,               { return new Token.Comma(line(), column()); }
    \[              { return new Token.LeftBracket(line(), column()); }
     ]              { return new Token.RightBracket(line(), column()); }
    \(              { return new Token.LeftParen(line(), column()); }
    \)              { return new Token.RightParen(line(), column()); }
    \{              { return new Token.LeftBrace(line(), column()); }
    \}              { return new Token.RightBrace(line(), column()); }

    /* comments and whitespace */
    {EndOfLineComment}  { /* ignore */ }
    {Whitespace}        { /* ignore */ }
}

<STRING> {
  \n                                {   yybegin(ERROR);
                                        return new Token.LexError(stringStartLine, 
                                        stringStartCol, 
                                        "multiline string disallowed"); }
  <<EOF>>                           {   yybegin(ERROR);
                                        return new Token.LexError(stringStartLine, 
                                        stringStartCol, 
                                        "EOF found while parsing string"); }
  \"                                {   yybegin(YYINITIAL);
                                        return new Token.StringLiteral(stringStartLine, 
                                        stringStartCol,
                                        string.toString()); }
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
                                               return new Token.LexError(
                                                       stringStartLine, 
                                                       stringStartCol, 
                                               "Invalid escape sequence");
                                           }
                                           string.appendCodePoint(codePoint);
                                        }
                                    }
      \\x                            { yybegin(ERROR);
                                       return new Token.LexError(stringStartLine, 
                                       stringStartCol, 
                                       "Invalid escape sequence"); }
      \\f                            { string.append('\f'); }
      \\t                            { string.append('\t'); }
      \\n                            { string.append('\n'); }
      \\r                            { string.append('\r'); }
      \\\"                           { string.append('\"'); }
      \\\\                           { string.append('\\'); }
      [^\f\t\n\r\"\\]+               { string.append( yytext() ); }
}

<CHARACTER> {
    \n                              {   yybegin(ERROR);
                                        return new Token.LexError(charStartLine, 
                                        charStartCol, 
                                        "multiline character disallowed"); }
    <<EOF>>                         {   yybegin(ERROR);
                                        return new Token.LexError(charStartLine, 
                                        charStartCol, 
                                        "EOF found while parsing character"); }
    \'                              {
                                        if (tooManyCharacters) {
                                            tooManyCharacters = false;
                                            characterExists = false;
                                            yybegin(ERROR);
                                            return new Token.LexError(charStartLine, 
                                            charStartCol, 
                                            "Invalid character literal");
                                        }
                                        if (!characterExists) {
                                            yybegin(ERROR);
                                            return new Token.LexError(charStartLine, 
                                            charStartCol, 
                                            "empty character literal");
                                        }
                                        yybegin(YYINITIAL);
                                        return new Token.CharacterLiteral(charStartLine, 
                                        charStartCol,
                                        getAndResetChr());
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
                                                  return new Token.LexError(
                                                          charStartLine, 
                                                          charStartCol, 
                                                          "Invalid escape sequence");
                                              }
                                              setChr((char) codePoint);
                                           } catch (NumberFormatException e) {
                                               return new Token.LexError(
                                                       charStartLine, 
                                                       charStartCol, 
                                                       "Invalid escape sequence");
                                           }
                                        }
                                     }
    \\x                              { yybegin(ERROR);
                                       return new Token.LexError(charStartLine, 
                                       charStartCol, 
                                       "Invalid escape sequence"); }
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
                                        return new Token.LexError(line(), column(),
                                       "Illegal character " + yytext()); }
