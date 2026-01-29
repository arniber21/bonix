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
        QUOTE,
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
Identifier = {Letter}({Digit}|{Letter}|_)*
Integer = "0"|"-"?[1-9]{Digit}*

%%

{Whitespace}  { /* ignore */ }
"if"          { return new Token(TokenType.IF); }
{Identifier}  { return new Token(TokenType.ID, yytext()); }
{Integer}     { return new Token(TokenType.INT,
				 Integer.parseInt(yytext())); }\
"."           { return new Token(TokenType.DOT); }
