package plc.project.parser;

import plc.project.lexer.Token;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.google.common.base.Preconditions.checkState;

/**
 * This style of parser is called <em>recursive descent</em>. Each rule in our
 * grammar has dedicated function, and references to other rules correspond to
 * calling that function. Recursive rules are therefore supported by actual
 * recursive calls, while operator precedence is encoded via the grammar.
 *
 * <p>The parser has a similar architecture to the lexer, just with
 * {@link Token}s instead of characters. As before, {@link TokenStream#peek} and
 * {@link TokenStream#match} help with traversing the token stream. Instead of
 * emitting tokens, you will instead need to extract the literal value via
 * {@link TokenStream#get} to be added to the relevant AST.
 */
public final class Parser {

    private final TokenStream tokens;

    public Parser(List<Token> tokens) {
        this.tokens = new TokenStream(tokens);
    }

    public Ast.Source parseSource() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        List<Ast.Stmt> statements = new ArrayList<>();
        while(tokens.has(0) && !tokens.peek(";")){
            statements.add(parseStmt());
        }
        return new Ast.Source(statements);
    }

    public Ast.Stmt parseStmt() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if(tokens.peek("LET")){
            return parseLetStmt();
        }
        else if(tokens.peek("DEF")){
            return parseDefStmt();
        }
        else if(tokens.peek("IF")){
            return parseIfStmt();
        }
        else if(tokens.peek("FOR")){
            return parseForStmt();
        }
        else if(tokens.peek("RETURN")){
            return parseReturnStmt();
        }
        return parseExpressionOrAssignmentStmt();
    }

    private Ast.Stmt.Let parseLetStmt() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if(!tokens.match("LET")) {
            throw new ParseException("No LET statement" + tokens.toString());
        }

        if (!tokens.match(Token.Type.IDENTIFIER)) {
            throw new ParseException("Expected identifier after LET" + tokens.toString());
        }

        String name = tokens.get(-1).literal();

        String type = null;
        if (tokens.match(":")) {
            if (!tokens.match(Token.Type.IDENTIFIER)) {
                throw new ParseException("Expected type identifier after :' " + tokens.toString());
            }
            type = tokens.get(-1).literal();
        }

        Ast.Expr expression = null;
        if(tokens.match("=")){
            System.out.println("equal sign");
            expression = parseExpr();
        }

        if (!tokens.match(";")) {
            throw new ParseException("Expected ;" + tokens.toString());
        }

        return new Ast.Stmt.Let(name, Optional.ofNullable(type), Optional.ofNullable(expression));
    }

    private Ast.Stmt.Def parseDefStmt() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if(!tokens.match("DEF")){
            throw new ParseException("No DEF statement" + tokens.toString());
        }

        if (!tokens.match(Token.Type.IDENTIFIER)) {
            throw new ParseException("Expected identifier after DEF" + tokens.toString());
        }

        String name = tokens.get(-1).literal();
        System.out.println(name);

        if (!tokens.match("(")) {
            throw new ParseException("Expected ( after function name" + tokens.toString());
        }

        List<String> parameters = new ArrayList<>();
        List<Optional<String>> parameterTypes = new ArrayList<>();
        while (tokens.match(Token.Type.IDENTIFIER)) {
            parameters.add(tokens.get(-1).literal());
            if (tokens.match(":")) {
                if (!tokens.match(Token.Type.IDENTIFIER)) {
                    throw new ParseException("Expected type identifier after :' " + tokens.toString());
                }
                parameterTypes.add(Optional.of(tokens.get(-1).literal()));
            }
            else{
                parameterTypes.add(Optional.empty());
            }
            if (!tokens.match(",")) {
                break;
            }
        }

        if (!tokens.match(")")) {
            throw new ParseException("Expected ) after parameters" + tokens.toString());
        }

        Optional<String> returnType = Optional.empty();
        if (tokens.match(":")) {
            if (!tokens.match(Token.Type.IDENTIFIER)) {
                throw new ParseException("Expected return type identifier after :' " + tokens.toString());
            }
            returnType = Optional.of(tokens.get(-1).literal());
        }

        if (!tokens.match("DO")) {
            throw new ParseException("Expected DO after function definition" + tokens.toString());
        }

        List<Ast.Stmt> commands = new ArrayList<>();
        while (!tokens.peek("END")) {
            commands.add(parseStmt());
        }

        if (!tokens.match("END")) {
            throw new ParseException("Expected END at end of function definition" + tokens.toString());
        }

        return new Ast.Stmt.Def(name, parameters, parameterTypes, returnType, commands);
    }

    private Ast.Stmt.If parseIfStmt() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if(!tokens.match("IF")){
            throw new ParseException("No IF statement" + tokens.toString());
        }

        Ast.Expr ifExpression = parseExpr();

        if(!tokens.match("DO")){
            throw new ParseException("Expected DO statement after expression" + tokens.toString());
        }

        List<Ast.Stmt> commands = new ArrayList<>();
        while (!tokens.peek("END") && !tokens.peek("ELSE")) {
            commands.add(parseStmt());
        }

        List<Ast.Stmt> elseCommands = new ArrayList<>();
        if(tokens.match("ELSE")){
            while (!tokens.peek("END")) {
                elseCommands.add(parseStmt());
            }
        }

        if (!tokens.match("END")) {
            throw new ParseException("Expected END at end of if statement" + tokens.toString());
        }

        return new Ast.Stmt.If(ifExpression, commands, elseCommands);
    }

    private Ast.Stmt.For parseForStmt() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if(!tokens.match("FOR")){
            throw new ParseException("No FOR statement" + tokens.toString());
        }

        if (!tokens.match(Token.Type.IDENTIFIER)) {
            throw new ParseException("Expected identifier after FOR" + tokens.toString());
        }
        String name = tokens.get(-1).literal();

        if(!tokens.match("IN")){
            throw new ParseException("No IN statement" + tokens.toString());
        }

        Ast.Expr forExpression = parseExpr();

        if (!tokens.match("DO")) {
            throw new ParseException("Expected DO after for loop definition" + tokens.toString());
        }

        List<Ast.Stmt> commands = new ArrayList<>();
        while (!tokens.peek("END")) {
            commands.add(parseStmt());
        }

        if (!tokens.match("END")) {
            throw new ParseException("Expected END at end of for loop" + tokens.toString());
        }

        return new Ast.Stmt.For(name, forExpression, commands);
    }

    private Ast.Stmt.Return parseReturnStmt() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if(!tokens.match("RETURN")){
            throw new ParseException("No RETURN statement" + tokens.toString());
        }

        Ast.Expr returnExpression = null;
        if(!tokens.peek(";")){
            returnExpression = parseExpr();
        }

        if (!tokens.match(";")) {
            throw new ParseException("Expected ;" + tokens.toString());
        }

        return new Ast.Stmt.Return(Optional.ofNullable(returnExpression));
    }

    private Ast.Stmt parseExpressionOrAssignmentStmt() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        boolean assignment = false;

        Ast.Expr expression = parseExpr();

        Ast.Expr assignmentExpression = null;
        if(tokens.match("=")){
            assignment = true;
            assignmentExpression = parseExpr();
        }

        if(!tokens.match(";")){
            throw new ParseException("Expected ;" + tokens.toString());
        }

        if(assignment){
            return new Ast.Stmt.Assignment(expression, assignmentExpression);
        }
        return new Ast.Stmt.Expression(expression);
    }

    public Ast.Expr parseExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");

        if(tokens.peek("(")){
            System.out.println("going to group");
            return parseGroupExpr();
        }
        else {
            System.out.println("going to logical");
            return parseLogicalExpr();
        }
    }

    private Ast.Expr parseLogicalExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        System.out.println("going to comparison");
        Ast.Expr left = parseComparisonExpr();
        while (tokens.match("AND") || tokens.match("OR")) {
            String operator = tokens.get(-1).literal();
            System.out.println("going to comparison");
            Ast.Expr right = parseComparisonExpr();
            left = new Ast.Expr.Binary(operator, left, right);
        }
        return left;
    }

    private Ast.Expr parseComparisonExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        System.out.println("going to additive");
        Ast.Expr left = parseAdditiveExpr();
        while (tokens.match("<") || tokens.match("<=") || tokens.match(">") || tokens.match(">=") ||
                tokens.match("==") || tokens.match("!=")) {
            String operator = tokens.get(-1).literal();
            System.out.println("going to additive");
            Ast.Expr right = parseAdditiveExpr();
            left = new Ast.Expr.Binary(operator, left, right);
        }
        return left;
    }

    private Ast.Expr parseAdditiveExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        System.out.println("going to multiplicative");
        Ast.Expr left = parseMultiplicativeExpr();
        while (tokens.match("+") || tokens.match("-")) {
            String operator = tokens.get(-1).literal();
            System.out.println("going to multiplicative");
            Ast.Expr right = parseMultiplicativeExpr();
            left = new Ast.Expr.Binary(operator, left, right);
        }
        return left;
    }

    private Ast.Expr parseMultiplicativeExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        System.out.println("going to secondary");
        Ast.Expr left = parseSecondaryExpr();
        while (tokens.match("*") || tokens.match("/")) {
            String operator = tokens.get(-1).literal();
            System.out.println("going to secondary");
            Ast.Expr right = parseSecondaryExpr();
            left = new Ast.Expr.Binary(operator, left, right);
        }
        return left;
    }

    private Ast.Expr parseSecondaryExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        System.out.println("going to primary");
        Ast.Expr expr = parsePrimaryExpr();
        while (tokens.match(".")) {
            if (!tokens.match(Token.Type.IDENTIFIER)) {
                throw new ParseException("No identifier after" + tokens.toString());
            }
            String name = tokens.get(-1).literal();

            List<Ast.Expr> arguments = new ArrayList<>();
            if (tokens.match("(")) {
                if (!tokens.match(")")) {
                    arguments.add(parseExpr());
                    while (tokens.match(",")) {
                        arguments.add(parseExpr());
                    }
                    if (!tokens.match(")")) {
                        throw new ParseException("Expetced ')'" + tokens.toString());
                    }
                }
                expr = new Ast.Expr.Method(expr, name, arguments);
            }
            else{
                expr = new Ast.Expr.Property(expr, name);
            }
        }
        return expr;
    }

    private Ast.Expr parsePrimaryExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if (tokens.peek("NIL")) {
            System.out.println("going to literal");
            return parseLiteralExpr();
        }
        else if (tokens.peek("TRUE")) {
            System.out.println("going to literal");
            return parseLiteralExpr();
        }
        else if (tokens.peek("FALSE")) {
            System.out.println("going to literal");
            return parseLiteralExpr();
        }
        else if (tokens.peek(Token.Type.INTEGER)) {
            System.out.println("going to literal");
            return parseLiteralExpr();
        }
        else if (tokens.peek(Token.Type.DECIMAL)) {
            System.out.println("going to literal");
            return parseLiteralExpr();
        }
        else if (tokens.peek(Token.Type.CHARACTER)) {
            System.out.println("going to literal");
            return parseLiteralExpr();
        }
        else if (tokens.peek(Token.Type.STRING)) {
            System.out.println("going to literal");
            return parseLiteralExpr();
        } else if (tokens.peek("(")) {
            System.out.println("going to group");
            return parseGroupExpr();
        } else if (tokens.peek("OBJECT")) {
            System.out.println("going to object");
            return parseObjectExpr();
        } else {
            System.out.println("going to variableOrFunction");
            return parseVariableOrFunctionExpr();
        }
    }

    private Ast.Expr.Literal parseLiteralExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if (tokens.match("NIL")) {
            return new Ast.Expr.Literal(null);
        } else if (tokens.match("TRUE")) {
            return new Ast.Expr.Literal(true);
        } else if(tokens.match("FALSE")){
            return new Ast.Expr.Literal(false);
        }
        else if (tokens.match(Token.Type.INTEGER)) {
            return new Ast.Expr.Literal(new BigDecimal(tokens.get(-1).literal()).toBigIntegerExact());
        } else if (tokens.match(Token.Type.DECIMAL)) {
            return new Ast.Expr.Literal(new BigDecimal(tokens.get(-1).literal()));
        } else if (tokens.match(Token.Type.CHARACTER)) {
            String s = tokens.get(-1).literal();
            char c = s.charAt(1);
            if(s.contains("\\")){
                if(s.equals("\\n")){
                    c = '\n';
                }
                else if(s.equals("\\t")){
                    c = '\t';
                }
                else if(s.equals("\\b")){
                    c = '\b';
                }
                else if(s.equals("\\r")){
                    c = '\r';
                }
                else if(s.equals("\\f")){
                    c = '\f';
                }
                else if(s.equals("\\'")){
                    c = '\'';
                }
                else if(s.equals("\\\"")){
                    c = '\"';
                }
                else if(s.equals("\\\\")){
                    c = '\\';
                }
                else{
                    throw new ParseException("Invalid literal" + tokens.toString());
                }
            }
            return new Ast.Expr.Literal(c);
        } else if (tokens.match(Token.Type.STRING)) {
            String s = tokens.get(-1).literal();
            s = s.substring(1, s.length() - 1);
            if(s.contains("\\")){
                if(s.contains("\\n")){
                    s = s.replace("\\n","\n");
                }
                else if(s.contains("\\t")){
                    s = s.replace("\\t","\t");
                }
                else if(s.contains("\\b")){
                    s = s.replace("\\b","\b");
                }
                else if(s.contains("\\r")){
                    s = s.replace("\\r","\r");
                }
                else if(s.contains("\\f")){
                    s = s.replace("\\f","\f");
                }
                else if(s.contains("\\'")){
                    s = s.replace("\\'","'");
                }
                else if(s.contains("\\\"")){
                    s = s.replace("\\\"","\"");
                }
                else if(s.contains("\\\\")){
                    s = s.replace("\\\\","\\");
                }
                else{
                    throw new ParseException("Invalid literal" + tokens.toString());
                }
            }
            return new Ast.Expr.Literal(s);
        } else {
            throw new ParseException("Invalid literal" + tokens.toString());
        }
    }

    private Ast.Expr.Group parseGroupExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        tokens.match("(");

        Ast.Expr expression = parseExpr();

        if (!tokens.match(")")) {
            throw new ParseException("no ')' after expression" + tokens.toString());
        }
        return new Ast.Expr.Group(expression);
    }

    private Ast.Expr.ObjectExpr parseObjectExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if(!tokens.match("OBJECT")){
            throw new ParseException("no OBJECT statement" + tokens.toString());
        }

        String name = null;
        if (tokens.peek(Token.Type.IDENTIFIER) && !tokens.peek("DO")) {
            tokens.match(Token.Type.IDENTIFIER);
            name = tokens.get(-1).literal();
            System.out.println(name);
        }

        if (!tokens.match("DO")) {
            throw new ParseException("need 'DO' statement" + tokens.toString());
        }

        List<Ast.Stmt.Let> letStatements = new ArrayList<>();
        List<Ast.Stmt.Def> defStatements = new ArrayList<>();
        while (tokens.has(0) && !tokens.peek("END")) {
            if (tokens.peek("LET")) {
                letStatements.add(parseLetStmt());
            } else if (tokens.peek("DEF")) {
                defStatements.add(parseDefStmt());
            } else {
                throw new ParseException("Unexpected token in object expression" + tokens.toString());
            }
        }

        if(!tokens.match("END")){
            throw new ParseException("no END of object statement" + tokens.toString());
        }

        return new Ast.Expr.ObjectExpr(Optional.ofNullable(name), letStatements, defStatements);
    }

    private Ast.Expr parseVariableOrFunctionExpr() throws ParseException {
        //throw new UnsupportedOperationException("TODO");
        if (!tokens.match(Token.Type.IDENTIFIER)) {
            throw new ParseException("Expected identifier"+ tokens.toString());
        }
        String name = tokens.get(-1).literal();

        if (tokens.match("(")) {
            List<Ast.Expr> arguments = new ArrayList<>();
            if (!tokens.match(")")) {
                arguments.add(parseExpr());
                while(tokens.match(",")){
                    arguments.add(parseExpr());
                }
                if (!tokens.match(")")) {
                    throw new ParseException("Expected ')'"+ tokens.toString());
                }
            }
            return new Ast.Expr.Function(name, arguments);
        } else {
            return new Ast.Expr.Variable(name);
        }
    }

    private static final class TokenStream {

        private final List<Token> tokens;
        private int index = 0;

        private TokenStream(List<Token> tokens) {
            this.tokens = tokens;
        }

        /**
         * Returns true if there is a token at (index + offset).
         */
        public boolean has(int offset) {
            return index + offset < tokens.size();
        }

        /**
         * Returns the token at (index + offset).
         */
        public Token get(int offset) {
            checkState(has(offset));
            return tokens.get(index + offset);
        }

        /**
         * Returns true if the next characters match their corresponding
         * pattern. Each pattern is either a {@link Token.Type}, matching tokens
         * of that type, or a {@link String}, matching tokens with that literal.
         * In effect, {@code new Token(Token.Type.IDENTIFIER, "literal")} is
         * matched by both {@code peek(Token.Type.IDENTIFIER)} and
         * {@code peek("literal")}.
         */
        public boolean peek(Object... patterns) {
            if (!has(patterns.length - 1)) {
                return false;
            }
            for (int offset = 0; offset < patterns.length; offset++) {
                var token = tokens.get(index + offset);
                var pattern = patterns[offset];
                checkState(pattern instanceof Token.Type || pattern instanceof String, pattern);
                if (!token.type().equals(pattern) && !token.literal().equals(pattern)) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Equivalent to peek, but also advances the token stream.
         */
        public boolean match(Object... patterns) {
            var peek = peek(patterns);
            if (peek) {
                index += patterns.length;
            }
            return peek;
        }

    }

}
