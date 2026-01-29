%%

%public
%class lexer
%type Token
%function nextToken
%line
%column

%unicode
%pack

%{
    enum TokenType {
        ID,
        STRING_LITERAL,
        CHARACTER_LITERAL,
        LPAREN,
        RPAREN,
        LBRACE,
        RBRACE,
        LBRACKET,
        RBRACKET,
        INT,
        INT_VALUE,
        BOOL,
        USE,
        WHILE,
        IF,
        ELSE,
        RETURN,
        LENGTH,
        TRUE,
        FALSE,
        COLON,
        EQUALS,
        SEMICOLON,
        COMMA,
        PLUS,
        MINUS,
        TIMES,
        SLASH,
        MOD,
        HIGH_MULTIPLICATION,
        NOT,
        DOUBLE_EQUALS,
        NE,
        LT,
        LEQ,
        GT,
        GEQ,
        AND,
        OR,
    }
    class Token {
        TokenType type;
        Object attribute;
        Token(TokenType tt) {
            type = tt; attribute = null;
        }
        Token(TokenType tt, Object attr) {
            type = tt; attribute = attr;
        }
        public String toString() {
            return "" + type + "(" + attribute + ")";
        }
    }
    public int lineNumber() { return yyline + 1; }
    public int column() { return yycolumn + 1; }

    StringBuffer string = new StringBuffer();
    char ch = "\0";
    boolean characterExists = false;

    public void setChr(char ch) {
        if (characterExists)
            throw new Error("Invalid Character Constant");
        chr = Maybe.some(ch);
        characterExists = true;
    }

%}

Whitespace = [ \t\f\r\n]
Letter = [a-zA-Z]
Digit = [0-9]
Identifier = {Letter}({Digit}|{Letter}|_|’)*
Integer = "0"|[1-9]{Digit}*
LineTerminator = \r|\n|\r\n
InputCharacter = [^\r\n]
EndOfLineComment = "//" {InputCharacter}* {LineTerminator}?

%state STRING
%state CHARACTER
%%

/* keywords */
<YYINITIAL>    "if"          { return new Token(TokenType.IF); }
<YYINITIAL>    "int"          { return new Token(TokenType.INT); }
<YYINITIAL>    "bool"          { return new Token(TokenType.BOOL); }
<YYINITIAL>    "use"          { return new Token(TokenType.USE); }
<YYINITIAL>    "while"          { return new Token(TokenType.WHILE); }
<YYINITIAL>    "else"          { return new Token(TokenType.ELSE); }
<YYINITIAL>    "return"          { return new Token(TokenType.RETURN); }
<YYINITIAL>    "length"          { return new Token(TokenType.LENGTH); }
<YYINITIAL>    "true"          { return new Token(TokenType.TRUE); }
<YYINITIAL>    "false"          { return new Token(TokenType.FALSE); }

<YYINITIAL> {
    /* identifiers */
    {Identifier}  { return new Token(TokenType.ID, yytext()); }

    /* literals */
    {Integer}     { return new Token(TokenType.INT_VALUE,
                     Integer.parseInt(yytext())); }
    \"      { string.setLength(0); yybegin(STRING); }
    \'      { string.setLength(0); yybegin(CHARACTER);}

    /* operators */
    \!      { return new Token(TokenType.NOT); }
    \*>>      { return new Token(TokenType.HIGH_MULTIPLICATION); }
    \*          { return new Token(TokenType.TIMES); }
    \/          { return new Token(TokenType.SLASH); }
    %             { return new Token(TokenType.MOD); }
    \+          { return new Token(TokenType.PLUS); }
    -          { return new Token(TokenType.MINUS); }
    =          { return new Token(TokenType.EQUALS); }
    >=          { return new Token(TokenType.GEQ); }
    >          { return new Token(TokenType.GT); }
    \<=          { return new Token(TokenType.LEQ); }
    \<          { return new Token(TokenType.LT); }
    ==      { return new Token(TokenType.DOUBLE_EQUALS); }
    \!=      { return new Token(TokenType.NE); }
    &          { return new Token(TokenType.AND); }
    \|          { return new Token(TokenType.OR); }
    :          { return new Token(TokenType.COLON); }
    ;          { return new Token(TokenType.SEMICOLON); }
    ,          { return new Token(TokenType.COMMA); }
    \[ { return new Token(TokenType.LBRACKET); }
     ] { return new Token(TokenType.RBRACKET); }
    \( { return new Token(TokenType.LPAREN); }
    \) { return new Token(TokenType.RPAREN); }
    \{ { return new Token(TokenType.LBRACE); }
    \} { return new Token(TokenType.RBRACE); }

    /* comments and whitespace */
    {EndOfLineComment} { /* ignore */ }
    {Whitespace}  { /* ignore */ }
}

<STRING> {
      \"                             { yybegin(YYINITIAL);
                                       return new Token(TokenType.STRING_LITERAL,
                                       string.toString()); }
      [^\f\t\n\r\"\\]+                   { string.append( yytext() ); }
      \\f                            { string.append('\f'); }
      \\t                            { string.append('\t'); }
      \\n                            { throw new Error("Illegal character <"+yytext()+">"); }
      \\r                            { string.append('\r'); }
      \\\"                           { string.append('\"'); }
      \\                             { string.append('\\'); }
}

<CHARACTER> {
    \'                    { yybegin(YYINITIAL);
                            if (characterExists)
                                Character tmp = ch;
                                ch = "\0";
                                characterExists = false;
                                return new Token(TokenType.CHARACTER_LITERAL,
                                tmp);
                            throw new Error("Invalid Character Constant");
      }
    [^\f\t\n\r\"\\]                { setChr(yycharat(0)); }
    \\f                            { setChr('\f'); }
    \\t                            { setChr('\t'); }
    \\n                            { throw new Error("Illegal character <"+yytext()+">"); }
    \\r                            { setChr('\r'); }
    \\\'                           { setChr('\''); }
    \\                             { setChr('\\'); }
}

/* error fallback */
[^]                              { throw new Error("Illegal character <"+
                                                    yytext()+">"); }
