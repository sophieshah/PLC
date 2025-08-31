package plc.project.evaluator;

import plc.project.parser.Ast;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public final class Evaluator implements Ast.Visitor<RuntimeValue, EvaluateException> {

    private Scope scope;

    public Evaluator(Scope scope) {
        this.scope = scope;
    }

    //manually defining the log function from the environment to make sure it is added to the scope
    private void defineLogFunction() {
        RuntimeValue.Function logFunc = new RuntimeValue.Function("log", args -> {
            if (args.size() > 0) {
                System.out.println(args.get(0).toString());
            }
            return new RuntimeValue.Primitive(null);
        });
        scope.define("log", logFunc);
    }

    //new return exception for when return is called inside/outside a function
    public class ReturnException extends RuntimeException {
        final RuntimeValue value;
        public ReturnException(RuntimeValue returnValue) {
            super(null, null, false, false);
            this.value = returnValue;
        }
    }

    @Override
    public RuntimeValue visit(Ast.Source ast) throws EvaluateException {
        System.out.println("Visiting source: " + ast.toString());
        RuntimeValue value = new RuntimeValue.Primitive(null);
        try {
            for (var stmt : ast.statements()) {
                value = visit(stmt);
            }
        } catch (ReturnException e) {
            throw new EvaluateException("RETURN called outside of function");
            //return e.value;
        }

        //TODO: Handle the possibility of RETURN being called outside of a function.
        return value;
    }

    @Override
    public RuntimeValue visit(Ast.Stmt.Let ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Stmt.Let: " + ast.toString());
        Optional<RuntimeValue> name = scope.get(ast.name(), true);
        if (!name.isPresent()) {
            RuntimeValue value = ast.value().isPresent() ? visit(ast.value().get()) : new RuntimeValue.Primitive(null);
            scope.define(ast.name(), value);
            return value;
        } else {
            throw new EvaluateException("Variable '" + ast.name() + "' has already been defined");
        }
    }

    @Override
    public RuntimeValue visit(Ast.Stmt.Def ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Stmt.Def: " + ast.toString());
        Set<String> params = new HashSet<>();
        for(String param : ast.parameters()) {
            if (!params.add(param)) {
                throw new EvaluateException("Duplicate parameter name '" + param + "' in function '" + ast.name() + "'");
            }
        }

        if(scope.get(ast.name(), true).isPresent()) {
            throw new EvaluateException("Definition '" + ast.name() + "' has already been defined");
        }

        var func = new RuntimeValue.Function(ast.name(), arguments -> {
            Scope temp = scope;
            scope = new Scope(temp);

            try{
                for(int i=0; i<ast.parameters().size(); i++) {
                    scope.define(ast.parameters().get(i), arguments.get(i));
                }
                RuntimeValue result = new RuntimeValue.Primitive(null);
                for(Ast.Stmt stmt : ast.body()){
                    visit(stmt);
                }
                return result;
            } catch (ReturnException e) {
                return e.value;
            }
            finally {
                scope = temp;
            }
        });
        scope.define(func.name(), func);
        return func;
    }

    @Override
    public RuntimeValue visit(Ast.Stmt.If ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Stmt.If: " + ast.toString());
        RuntimeValue condition = visit(ast.condition());
        if(!(condition instanceof RuntimeValue.Primitive primitive) || !(primitive.value() instanceof Boolean)) {
            throw new EvaluateException("Not a boolean expression");
        }
        Scope temp = scope;
        scope = new Scope(temp);

        RuntimeValue result = new RuntimeValue.Primitive(null);
        boolean conditionBool = requireType(condition, Boolean.class);

        try{
            if(conditionBool){
                for(var stmt : ast.thenBody()){
                    result = visit(stmt);
                }
            }
            else{
                for(var stmt : ast.elseBody()){
                    result = visit(stmt);
                }
            }
        }catch (EvaluateException e) {
            throw e;
        }
        scope = temp;
        return result;
    }

    @Override
    public RuntimeValue visit(Ast.Stmt.For ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Stmt.For: " + ast.toString());
        RuntimeValue expression = visit(ast.expression());
        if(!(expression instanceof RuntimeValue.Primitive)) {
            throw new EvaluateException("Not a primitive expression: "+expression);
        }
        RuntimeValue.Primitive primitiveExpression = (RuntimeValue.Primitive) expression;

        Object value = primitiveExpression.value();
        if (!(value instanceof Iterable<?> iterable)) {
            throw new EvaluateException("Expression is not an iterable: "+expression);
        }

        for(Object item : iterable) {
            if(!(item instanceof RuntimeValue runtimeValue)) {
                throw new EvaluateException("Expression is not runtime value: "+expression);
            }

            Scope temp = scope;
            scope = new Scope(temp);

            try{
                scope.define(ast.name(), runtimeValue);
                for(Ast.Stmt stmt : ast.body()){
                    visit(stmt);
                }
            }
            catch (EvaluateException e) {
                throw e;
            }
            finally {
                scope = temp;
            }
        }
        return new RuntimeValue.Primitive(null);
    }

    @Override
    public RuntimeValue visit(Ast.Stmt.Return ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Stmt.Return: " + ast.toString());
        RuntimeValue value = ast.value().isPresent() ? visit(ast.value().get()) : new RuntimeValue.Primitive(null);
        throw new ReturnException(value);

    }

    @Override
    public RuntimeValue visit(Ast.Stmt.Expression ast) throws EvaluateException {
        System.out.println("Visiting Stmt.Expression: " + ast.toString());
        return visit(ast.expression());
    }

    @Override
    public RuntimeValue visit(Ast.Stmt.Assignment ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Stmt.Assignment: " + ast.toString());
        RuntimeValue expression = visit(ast.expression());
        if(ast.expression() instanceof Ast.Expr.Variable var){
            Optional<RuntimeValue> existingVar = scope.get(var.name(), false);
            if(!existingVar.isPresent()){
                throw new EvaluateException("Variable '" + var.name() + "' is not defined");
            }
            RuntimeValue value = visit(ast.value());
            scope.set(var.name(), value);
            return value;
        }
        else if(ast.expression() instanceof Ast.Expr.Property property){
            RuntimeValue prop = visit(property.receiver());
            if (prop instanceof RuntimeValue.ObjectValue obj) {
                RuntimeValue value = visit(ast.value());
                Scope temp = obj.scope();

                if(temp.get(property.name(), false).isPresent()){
                    temp.set(property.name(), value);
                }
                else{
                    temp.define(property.name(), value);
                }
                //scope = temp;
                return value;
            } else {
                throw new EvaluateException("Invalid receiver for property assignment.");
            }
        }
        throw new EvaluateException("Expression '" + ast.expression() + "' not property or variable");
    }

    @Override
    public RuntimeValue visit(Ast.Expr.Literal ast) throws EvaluateException {
        System.out.println("Visiting Expr.Literal: " + ast.toString());
        return new RuntimeValue.Primitive(ast.value());
    }

    @Override
    public RuntimeValue visit(Ast.Expr.Group ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Expr.Group: " + ast.toString());
        return visit(ast.expression());
    }

    @Override
    public RuntimeValue visit(Ast.Expr.Binary ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Expr.Binary: " + ast.toString());
        RuntimeValue left = visit(ast.left());
        RuntimeValue right = visit(ast.right());

        if (ast.operator().equals("AND")) {
            boolean leftVal = requireType(left, Boolean.class);
            boolean rightVal = requireType(right, Boolean.class);
            return new RuntimeValue.Primitive(leftVal && rightVal);

        }
        else if (ast.operator().equals("OR")) {
            boolean leftVal = requireType(left, Boolean.class);
            boolean rightVal = requireType(right, Boolean.class);
            if (leftVal || rightVal) {
                return new RuntimeValue.Primitive(true);
            }
            return new RuntimeValue.Primitive(false);
        }

        if(left instanceof RuntimeValue.Primitive(Object leftValue) && right instanceof RuntimeValue.Primitive(Object rightValue)){
            if (ast.operator().equals("+")) {
                if (leftValue instanceof String || rightValue instanceof String) {
                    String leftVal = requireType(left, String.class);
                    String rightVal = requireType(right, String.class);
                    return new RuntimeValue.Primitive(leftVal + rightVal);
                } else if (leftValue instanceof BigDecimal && rightValue instanceof BigDecimal) {
                    BigDecimal leftVal = requireType(left, BigDecimal.class);
                    BigDecimal rightVal = requireType(right, BigDecimal.class);
                    return new RuntimeValue.Primitive(leftVal.add(rightVal));
                } else if (leftValue instanceof BigInteger && rightValue instanceof BigInteger) {
                    BigInteger leftVal = requireType(left, BigInteger.class);
                    BigInteger rightVal = requireType(right, BigInteger.class);
                    return new RuntimeValue.Primitive(leftVal.add(rightVal));
                } else {
                    throw new EvaluateException("Invalid types for + operator.");
                }
            }
            else if (ast.operator().equals("-")) {
                if (leftValue instanceof BigDecimal && rightValue instanceof BigDecimal) {
                    BigDecimal leftVal = requireType(left, BigDecimal.class);
                    BigDecimal rightVal = requireType(right, BigDecimal.class);
                    return new RuntimeValue.Primitive(leftVal.subtract(rightVal));
                } else if (leftValue instanceof BigInteger && rightValue instanceof BigInteger) {
                    BigInteger leftVal = requireType(left, BigInteger.class);
                    BigInteger rightVal = requireType(right, BigInteger.class);
                    return new RuntimeValue.Primitive(leftVal.subtract(rightVal));
                } else {
                    throw new EvaluateException("Invalid types for - operator.");
                }
            }
            else if (ast.operator().equals("*")) {
                if (leftValue instanceof BigDecimal && rightValue instanceof BigDecimal) {
                    BigDecimal leftVal = requireType(left, BigDecimal.class);
                    BigDecimal rightVal = requireType(right, BigDecimal.class);
                    return new RuntimeValue.Primitive(leftVal.multiply(rightVal));
                } else if (leftValue instanceof BigInteger && rightValue instanceof BigInteger) {
                    BigInteger leftVal = requireType(left, BigInteger.class);
                    BigInteger rightVal = requireType(right, BigInteger.class);
                    return new RuntimeValue.Primitive(leftVal.multiply(rightVal));
                } else {
                    throw new EvaluateException("Invalid types for * operator.");
                }
            }
            else if (ast.operator().equals("/")) {
                if (leftValue instanceof BigDecimal && rightValue instanceof BigDecimal) {
                    BigDecimal leftVal = requireType(left, BigDecimal.class);
                    BigDecimal rightVal = requireType(right, BigDecimal.class);
                    if (rightVal.equals(BigDecimal.ZERO)) {
                        throw new EvaluateException("Division by zero.");
                    }
                    return new RuntimeValue.Primitive(leftVal.divide(rightVal, RoundingMode.HALF_EVEN));
                } else if (leftValue instanceof BigInteger && rightValue instanceof BigInteger) {
                    BigInteger leftVal = requireType(left, BigInteger.class);
                    BigInteger rightVal = requireType(right, BigInteger.class);
                    if (rightVal.equals(BigInteger.ZERO)) {
                        throw new EvaluateException("Division by zero.");
                    }
                    return new RuntimeValue.Primitive(leftVal.divide(rightVal));
                } else {
                    throw new EvaluateException("Invalid types for / operator.");
                }
            }
            else if (ast.operator().equals("==")) {
                Object leftVal = requireType(left, Object.class);
                Object rightVal = requireType(right, Object.class);
                if (leftVal.getClass().equals(rightVal.getClass())) {
                    return new RuntimeValue.Primitive(leftVal.equals(rightVal));
                } else {
                    throw new EvaluateException("Invalid types for == operator.");
                }
            }
            else if (ast.operator().equals("!=")) {
                Object leftVal = requireType(left, Object.class);
                Object rightVal = requireType(right, Object.class);
                if (leftVal.getClass().equals(rightVal.getClass())) {
                    return new RuntimeValue.Primitive(!leftVal.equals(rightVal));
                } else {
                    throw new EvaluateException("Invalid types for != operator.");
                }
            }
            else if (ast.operator().equals("<") || ast.operator().equals(">") || ast.operator().equals("<=") || ast.operator().equals(">=")) {
                Comparable leftVal = requireType(left, Comparable.class);
                Comparable rightVal = requireType(right, Comparable.class);
                if (leftVal.getClass().equals(rightVal.getClass())) {
                    int compare = leftVal.compareTo(rightVal);
                    boolean result = false;
                    switch (ast.operator()) {
                        case "<": result = compare < 0; break;
                        case "<=": result = compare <= 0; break;
                        case ">": result = compare > 0; break;
                        case ">=": result = compare >= 0; break;
                    }
                    return new RuntimeValue.Primitive(result);
                } else {
                    throw new EvaluateException("Invalid types for comparison operator.");
                }
            }
        }
        throw new UnsupportedOperationException("Unsupported operator: " + ast.operator());
    }

    @Override
    public RuntimeValue visit(Ast.Expr.Variable ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Expr.Variable: " + ast.toString());
        var value = scope.get(ast.name(), false).orElseThrow(() -> new EvaluateException("Undefined variable: " + ast.name()));
        return value;
    }

    @Override
    public RuntimeValue visit(Ast.Expr.Property ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Expr.Property: " + ast.toString());
        RuntimeValue reciever = visit(ast.receiver());

        if(!(reciever instanceof RuntimeValue.ObjectValue object)){
            throw new EvaluateException("Incorrect property type.");
        }
        var value = object.scope().get(ast.name(), false).orElseThrow(() -> new EvaluateException("Undefined property: " + ast.name()));

        return value;
    }

    @Override
    public RuntimeValue visit(Ast.Expr.Function ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Expr.Function: " + ast.toString());
        RuntimeValue func = scope.get(ast.name(), false).orElseThrow(() -> new EvaluateException("Function '" + ast.name() + "' not defined in object."));

        if(func instanceof RuntimeValue.Function function){
            ArrayList<RuntimeValue> evaluatedArgs = new ArrayList<>();
            for(Ast.Expr args : ast.arguments()){
                evaluatedArgs.add(visit(args));
            }
            return function.definition().invoke(evaluatedArgs);
        }
        throw new EvaluateException("Unsupported function: " + ast.name());
    }

    @Override
    public RuntimeValue visit(Ast.Expr.Method ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Expr.Method: " + ast.toString());
        RuntimeValue reciever = visit(ast.receiver());
        if (!(reciever instanceof RuntimeValue.ObjectValue object)) {
            throw new EvaluateException("Incorrect object type.");
        }
        Optional<RuntimeValue> method = object.scope().get(ast.name(), true);
        if (!method.isPresent() || !(method.get() instanceof RuntimeValue.Function function)) {
            throw new EvaluateException("Method '" + ast.name() + "' is not defined in the object/it isn't a function");
        }
        RuntimeValue.Function.Definition definition = function.definition();
        ArrayList<RuntimeValue> evaluatedArgs = new ArrayList<>();
        for (Ast.Expr args : ast.arguments()) {
            evaluatedArgs.add(visit(args));
        }

        evaluatedArgs.add(0, reciever);
        RuntimeValue result =  definition.invoke(evaluatedArgs);
        return result;
    }

    @Override
    public RuntimeValue visit(Ast.Expr.ObjectExpr ast) throws EvaluateException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("Visiting Expr.ObjectExpr: " + ast.toString());
        var name = ast.name();
        Scope child = new Scope(scope);
        for(int i=0; i<ast.fields().size(); i++){
            var field = ast.fields().get(i);

            if(child.get(field.name(), true).isPresent()){
                throw new EvaluateException("Duplicate field: " + field.name());
            }
            RuntimeValue value = new RuntimeValue.Primitive(null);
            if(field.value().isPresent()){
                value = visit(field.value().get());
            }
            child.define(field.name(), value);
        }

        for(int i=0; i<ast.methods().size(); i++){
            var method = ast.methods().get(i);
            Set<String> params = new HashSet<>();
            for(String param : method.parameters()) {
                if (!params.add(param)) {
                    throw new EvaluateException("Duplicate parameter name '" + param + "' in function '" + ast.name() + "'");
                }
            }

            RuntimeValue.Function function = new RuntimeValue.Function(method.name(), arguments -> {
                Scope parent = scope;
                scope = new Scope(child);

                try{
                    scope.define("this", arguments.get(0));
                    for(int j=0; j<method.parameters().size(); j++){
                        scope.define(method.parameters().get(j), arguments.get(j+1));
                    }
                    for(Ast.Stmt stmt : method.body()){
                        visit(stmt);
                    }
                    return new RuntimeValue.Primitive(null);
                } catch (ReturnException e) {
                    return e.value;
                }
                finally {
                    scope = parent;
                }
            });
            child.define(method.name(), function);
        }
       return new RuntimeValue.ObjectValue(name, child);
    }

    /**
     * Helper function for extracting RuntimeValues of specific types. If the
     * type is subclass of {@link RuntimeValue} the check applies to the value
     * itself, otherwise the value is expected to be a {@link RuntimeValue.Primitive}
     * and the check applies to the primitive value.
     */
    private static <T> T requireType(RuntimeValue value, Class<T> type) throws EvaluateException {
        //To be discussed in lecture 3/5.
        if (RuntimeValue.class.isAssignableFrom(type)) {
            if (!type.isInstance(value)) {
                throw new EvaluateException("Expected value to be of type " + type + ", received " + value.getClass() + ".");
            }
            return (T) value;
        } else {
            var primitive = requireType(value, RuntimeValue.Primitive.class);
            if (!type.isInstance(primitive.value())) {
                var received = primitive.value() != null ? primitive.value().getClass() : null;
                throw new EvaluateException("Expected value to be of type " + type + ", received " + received + ".");
            }
            return (T) primitive.value();
        }
    }

}
