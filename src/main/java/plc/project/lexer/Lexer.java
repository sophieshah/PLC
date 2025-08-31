package plc.project.lexer;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * The lexer works through a combination of {@link #lex()}, which repeatedly
 * calls {@link #lexToken()} and skips over whitespace/comments, and
 * {@link #lexToken()}, which determines the type of the next token and
 * delegates to the corresponding lex method.
 *
 * <p>Additionally, {@link CharStream} manages the lexer state and contains
 * {@link CharStream#peek} and {@link CharStream#match}. These are helpful
 * utilities for working with character state and building tokens.
 */
public final class Lexer {

    private final CharStream chars;

    public Lexer(String input) {
        chars = new CharStream(input);
    }

    public List<Token> lex() throws LexException {
       // throw new UnsupportedOperationException("TODO");
        List<Token> tokens = new ArrayList<Token>();
        boolean comment = false;
        while(chars.has(0)){
            if(chars.match("\\s")){
                chars.emit();
                continue;
            }
            if(chars.peek("/","/")){
                System.out.println("going to comment");
                lexComment();
                continue;
            }

            Token token = lexToken();
            if(token == null){
                System.out.println("token is null");
                //throw new LexException("Unexpected character: " + chars.peek());
            }
            else{
                System.out.println("token: " + token);
                tokens.add(token);
            }

        }
        return tokens;
    }

    private void lexComment() {
        //throw new UnsupportedOperationException("TODO");

        chars.match("/","/");
        while(chars.has(0)&& !chars.match("\n")){
            chars.match(".");
            //System.out.println(chars.emit());
        }
        System.out.println(chars.emit());
        System.out.println("done with comment");

    }

    private Token lexToken() throws LexException {
        //throw new UnsupportedOperationException("TODO");
        if(chars.peek("'")){
            System.out.println("going to character");
            return lexCharacter();
        }
        else if(chars.peek("\"")){
            System.out.println("going to string");
            return lexString();
        }
        else if(chars.peek("[0-9+-]")){
            System.out.println("going to number");
            boolean operatorAfter = false;
            return lexNumber();
        }
        else if(chars.peek("[A-Za-z0-9_\\-]")){
            System.out.println("going to identifier");
            return lexIdentifier();
        }
        else if(chars.peek("[+\\-*/^%&|!<>=\\(\\)\\.;$#@,\\[\\]{}:;?]")){
            System.out.println("going to operator");
            return lexOperator();
        }
        else {
            throw new LexException("Unexpected character: " + chars.peek());
        }
    }

    private Token lexIdentifier() {
        //throw new UnsupportedOperationException("TODO");
        while(chars.peek("[A-Za-z0-9_\\-]")){
            chars.match("[A-Za-z0-9_\\-]");
        }
        return new Token(Token.Type.IDENTIFIER, chars.emit());
    }

    private Token lexNumber() {
        String output;
        if(chars.peek("[+-]", "[0-9]")){
            chars.match("[+-]");
        }
        else if(chars.peek("[+-]")){
            return lexOperator();
        }


        while(chars.peek("[0-9]")){
            chars.match("[0-9]");
        }

        output = chars.emit();

        if(chars.peek("\\.", "[0-9]")) {
            chars.match("\\.");
            while (chars.peek("[0-9]")) {
                chars.match("[0-9]");
            }
            output += chars.emit();
            if(chars.peek("e", "[0-9]")) {
                chars.match("e");
                while (chars.peek("[0-9]")) {
                    chars.match("[0-9]");
                }
                output += chars.emit();
            }
            return new Token(Token.Type.DECIMAL, output);
        }
        if(chars.peek("e", "[0-9]")) {
            chars.match("e");
            while (chars.peek("[0-9]")) {
                chars.match("[0-9]");
            }
            output += chars.emit();
            return new Token(Token.Type.INTEGER, output);
        }

        if(chars.peek("[+-]")){
            //System.out.println("going to operator");
        }
        return new Token(Token.Type.INTEGER, output);
        //throw new UnsupportedOperationException("TODO");
    }

    private Token lexCharacter() throws LexException {
        chars.match("'");
        if(chars.peek("\\\\")){
            System.out.println("char escape");
            lexEscape();
        }
        else if (chars.peek(".", "[^']")) {
            throw new LexException("too many characters: " + chars.peek());
        }
        else{
            System.out.println("only one character");
            chars.match(".");
        }
        if(!chars.match("'")){
            throw new LexException("incorrect character ending: " + chars.peek());
        }
        return new Token(Token.Type.CHARACTER, chars.emit());
    }


    private Token lexString() throws LexException {
        //throw new UnsupportedOperationException("TODO");
        StringBuilder output = new StringBuilder();
        chars.match("\"");
        while(chars.has(0) && !chars.peek("\"")){
            if(chars.peek("\\\\")){
                lexEscape();
                output.append(chars.emit());
            }
            chars.match(".");
            output.append(chars.emit());
            System.out.println(output);
        }
        if(!chars.match("\"")){
            throw new LexException("Invalid String: " + chars.peek());
        }
        else{
            output.append(chars.emit());
        }
        return new Token(Token.Type.STRING, output.toString());
    }

    private void lexEscape() throws LexException{
        chars.match("\\\\");
        if(!chars.match("[bfnrt]")){
           throw new LexException("incorrect escape " + chars.peek());
        }
        else{
            chars.match("[bfnrt]");
            System.out.println("escape character");
        }
    }

    public Token lexOperator() {
        //throw new UnsupportedOperationException("TODO");
        if(chars.peek("/","/")){
            System.out.println("going to comment");
            lexComment();
            return null;
        }
        if(chars.peek("[=<>]", "[=<>]")){
            chars.match("[=<>]", "[=<>]");
        }
        else if(chars.peek("[&]", "[&]")){
            chars.match("[&]", "[&]");
        }
        else if(chars.peek("[|]", "[|]")){
            chars.match("[|]", "[|]");
        }
        else{
            chars.match("[+\\-*/^%&|=<>!\\(\\)\\.;$#@,\\[\\]{}:;?]");
        }
        return new Token(Token.Type.OPERATOR, chars.emit());

    }

    /**
     * A helper class for maintaining the state of the character stream (input)
     * and methods for building up token literals.
     */
    private static final class CharStream {

        private final String input;
        private int index = 0;
        private int length = 0;

        public CharStream(String input) {
            this.input = input;
        }

        public boolean has(int offset) {
            return index + offset < input.length();
        }

        /**
         * Returns true if the next characters match their corresponding
         * pattern. Each pattern is a regex matching only ONE character!
         */
        public boolean peek(String... patterns) {
            if (!has(patterns.length - 1)) {
                return false;
            }
            for (int offset = 0; offset < patterns.length; offset++) {
                var character = input.charAt(index + offset);
                if (!String.valueOf(character).matches(patterns[offset])) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Equivalent to peek, but also advances the character stream.
         */
        public boolean match(String... patterns) {
            var peek = peek(patterns);
            if (peek) {
                index += patterns.length;
                length += patterns.length;
            }
            return peek;
        }

        /**
         * Returns the literal built by all characters matched since the last
         * call to emit(); also resetting the length for subsequent tokens.
         */
        public String emit() {
            var literal = input.substring(index - length, index);
            length = 0;
            return literal;
        }

    }

}
