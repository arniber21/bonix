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
        LPAREN,
        RPAREN,
        LBRACE,
        RBRACE,
        LBRACKET,
        RBRACKET,
        INT,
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
        FSLASH,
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
        NEWLINE,
        BSLASH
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
%}

Whitespace = [ \t\f\r\n]
Letter = [a-zA-Z]
Digit = [0-9]
Identifier = {Letter}({Digit}|{Letter}|_|')*
Integer = "0"|"-"?[1-9]{Digit}*
//Character =
//String =
//
//MISSING CHARACTER, STRING, COMMENT

%%

{Whitespace}  { /* ignore */ }
"if"          { return new Token(TokenType.IF); }
"int"          { return new Token(TokenType.INT); }
"bool"          { return new Token(TokenType.BOOL); }
"use"          { return new Token(TokenType.USE); }
"while"          { return new Token(TokenType.WHILE); }
"else"          { return new Token(TokenType.ELSE); }
"return"          { return new Token(TokenType.RETURN); }
"length"          { return new Token(TokenType.LENGTH); }
"true"          { return new Token(TokenType.TRUE); }
"false"          { return new Token(TokenType.FALSE); }
{Identifier}  { return new Token(TokenType.ID, yytext()); }
{Integer}     { return new Token(TokenType.INT,
             Integer.parseInt(yytext())); }
:          { return new Token(TokenType.COLON); }
;          { return new Token(TokenType.SEMICOLON); }
,          { return new Token(TokenType.COMMA); }
\+          { return new Token(TokenType.PLUS); }
-          { return new Token(TokenType.MINUS); }
\*>>      { return new Token(TokenType.HIGH_MULTIPLICATION); }
\*          { return new Token(TokenType.TIMES); }
\/          { return new Token(TokenType.FSLASH); }
%             { return new Token(TokenType.MOD); }
\!=      { return new Token(TokenType.NE); }
\!      { return new Token(TokenType.NOT); }
==      { return new Token(TokenType.DOUBLE_EQUALS); }
=          { return new Token(TokenType.EQUALS); }
>=          { return new Token(TokenType.GEQ); }
>          { return new Token(TokenType.GT); }
\<=          { return new Token(TokenType.LEQ); }
\<          { return new Token(TokenType.LT); }
&          { return new Token(TokenType.AND); }
\|          { return new Token(TokenType.OR); }
\n          { return new Token(TokenType.NEWLINE); }
\\          { return new Token(TokenType.BSLASH); }
\[ { return new Token(TokenType.LBRACKET); }
 ] { return new Token(TokenType.RBRACKET); }
\( { return new Token(TokenType.LPAREN); }
\) { return new Token(TokenType.RPAREN); }
\{ { return new Token(TokenType.LBRACE); }
\} { return new Token(TokenType.RBRACE); }
