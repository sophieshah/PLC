package plc.project.analyzer;

import plc.project.evaluator.EvaluateException;
import plc.project.evaluator.RuntimeValue;
import plc.project.parser.Ast;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.*;
import java.util.stream.Collectors;

public final class Analyzer implements Ast.Visitor<Ir, AnalyzeException> {

    private Scope scope;

    public Analyzer(Scope scope) {
        this.scope = scope;
    }

    @Override
    public Ir.Source visit(Ast.Source ast) throws AnalyzeException {
        var statements = new ArrayList<Ir.Stmt>();
        for (var statement : ast.statements()) {
            statements.add(visit(statement));
        }
        return new Ir.Source(statements);
    }

    private Ir.Stmt visit(Ast.Stmt ast) throws AnalyzeException {
        return (Ir.Stmt) visit((Ast) ast); //helper to cast visit(Ast.Stmt) to Ir.Stmt
    }

    @Override
    public Ir.Stmt.Let visit(Ast.Stmt.Let ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Stmt.Let: " + ast);
        if(scope.get(ast.name(),true).isPresent()){
            throw new AnalyzeException("Variable: " + ast.name() + " is already declared");
        }

        Optional<Type> type = Optional.empty();
        if(ast.type().isPresent()){
            if(!(Environment.TYPES.containsKey(ast.type().get()))) {
                throw new AnalyzeException("Variable: " + ast.type().get() + " is not defined");
            }
            type = Optional.of(Environment.TYPES.get(ast.type().get()));
        }
        Optional<Ir.Expr> value = ast.value().isPresent()
                ? Optional.of(visit(ast.value().get()))
                : Optional.empty();
        var varType = type.or(() -> value.map(expr -> expr.type())).orElse(Type.ANY);
        if(value.isPresent()){
            requireSubtype(value.get().type(), varType);
        }
        scope.define(ast.name(), varType);
        return new Ir.Stmt.Let(ast.name(), varType, value);
    }

    @Override
    public Ir.Stmt.Def visit(Ast.Stmt.Def ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Stmt.Def: " + ast);
        if(scope.get(ast.name(),false).isPresent()){
            throw new AnalyzeException("Function: " + ast.name() + " is already declared");
        }
        List<Ir.Stmt.Def.Parameter> params = new ArrayList<>();
        List<Type> paramTypes = new ArrayList<>();
        for(int i=0; i<ast.parameters().size(); i++){
            Optional<String> pType = ast.parameterTypes().get(i);
            var type = Environment.TYPES.getOrDefault(pType.get(), Type.ANY);
            if(pType.isPresent() && type==null){
                throw new AnalyzeException("Parameter type is not defined");
            }
            var name = ast.parameters().get(i);
            params.add(new Ir.Stmt.Def.Parameter(name, type));
            paramTypes.add(type);
        }
        Type returnType = Type.ANY;
        if(ast.returnType().isPresent()){
            if(!(Environment.TYPES.containsKey(ast.returnType().get()))) {
                throw new AnalyzeException("Return type: " + ast.returnType().get() + " is not defined");
            }
            else{
                returnType = Environment.TYPES.get(ast.returnType().get());
            }
        }
        Type.Function funcType = new Type.Function(paramTypes, returnType);
        scope.define(ast.name(), funcType);

        Scope child = scope;
        scope = new Scope(child);
        for(int i=0; i<ast.parameters().size(); i++){
            scope.define(ast.parameters().get(i), paramTypes.get(i));
        }
        scope.define("$RETURNS", returnType);

        List<Ir.Stmt> bodyList = new ArrayList<>();
        for(var stmt : ast.body()) {
            bodyList.add(visit(stmt));
        }
        scope = child;
        return new Ir.Stmt.Def(ast.name(), params, returnType, bodyList);
    }

    @Override
    public Ir.Stmt.If visit(Ast.Stmt.If ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Stmt.If: " + ast);
        Ir.Expr condition = visit(ast.condition());
        requireSubtype(condition.type(), Type.BOOLEAN);

        Scope thenScope = scope;
        scope = new Scope(thenScope);
        List<Ir.Stmt> thenBodyList = new ArrayList<>();
        for(var stmt : ast.thenBody()){
            thenBodyList.add(visit(stmt));
        }
        scope = thenScope;

        Scope elseScope = scope;
        scope = new Scope(elseScope);
        List<Ir.Stmt> elseBodyList = new ArrayList<>();
        for(var stmt : ast.elseBody()){
            elseBodyList.add(visit(stmt));
        }
        scope = elseScope;
        return new Ir.Stmt.If(condition, thenBodyList, elseBodyList);
    }

    @Override
    public Ir.Stmt.For visit(Ast.Stmt.For ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Stmt.For: " + ast);
        Ir.Expr expression = visit(ast.expression());
        requireSubtype(expression.type(), Type.ITERABLE);

        Scope child = scope;
        scope = new Scope(child);
        scope.define(ast.name(), Type.INTEGER);

        List<Ir.Stmt> bodyList = new ArrayList<>();
        for(var stmt : ast.body()){
            bodyList.add(visit(stmt));
        }
        scope = child;
        return new Ir.Stmt.For(ast.name(), Type.INTEGER, expression, bodyList);
    }

    @Override
    public Ir.Stmt.Return visit(Ast.Stmt.Return ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Stmt.Return: " + ast);
        var returnType = scope.get("$RETURNS", false).orElseThrow(()-> new AnalyzeException("Returning outside of function"));
        Optional<Ir.Expr> value = ast.value().isPresent()
                ? Optional.of(visit(ast.value().get()))
                : Optional.empty();
        Type type;
        if(value.isPresent()){
            type = value.get().type();
        }
        else{
            type = Type.NIL;
        }
        requireSubtype(type, returnType);
        return new Ir.Stmt.Return(value);
    }

    @Override
    public Ir.Stmt.Expression visit(Ast.Stmt.Expression ast) throws AnalyzeException {
        System.out.println("In Stmt.Expression: " + ast);
        var expression = visit(ast.expression());
        return new Ir.Stmt.Expression(expression);
    }

    @Override
    public Ir.Stmt.Assignment visit(Ast.Stmt.Assignment ast) throws AnalyzeException {
//        throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Stmt.Assignment: " + ast);
        var value = visit(ast.value());
        if(ast.expression() instanceof Ast.Expr.Variable var){
            var ir = visit(var);
            requireSubtype(value.type(), ir.type());
            return new Ir.Stmt.Assignment.Variable(ir, value);
        }
        if(ast.expression() instanceof Ast.Expr.Property property){
            Ir.Expr.Property reciever = visit(property);
            if(!(reciever.type() instanceof Type.Object object)){
                throw new AnalyzeException("Incorrect property type.");
            }
            Type valueType = object.scope().get(property.name(), false).orElseThrow(() -> new AnalyzeException("Undefined property: " + reciever.name()));
            requireSubtype(value.type(), valueType);
            return new Ir.Stmt.Assignment.Property(reciever, value);
        }
        throw new AnalyzeException("Undefined expression");
    }

    private Ir.Expr visit(Ast.Expr ast) throws AnalyzeException {
        return (Ir.Expr) visit((Ast) ast); //helper to cast visit(Ast.Expr) to Ir.Expr
    }

    @Override
    public Ir.Expr.Literal visit(Ast.Expr.Literal ast) throws AnalyzeException {
        var type = switch (ast.value()) {
            case null -> Type.NIL;
            case Boolean _ -> Type.BOOLEAN;
            case BigInteger _ -> Type.INTEGER;
            case BigDecimal _ -> Type.DECIMAL;
            case String _ -> Type.STRING;
            //If the AST value isn't one of the above types, the Parser is
            //returning an incorrect AST - this is an implementation issue,
            //hence throw AssertionError rather than AnalyzeException.
            default -> throw new AssertionError(ast.value().getClass());
        };
        return new Ir.Expr.Literal(ast.value(), type);
    }

    @Override
    public Ir.Expr.Group visit(Ast.Expr.Group ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Expr.Group: " + ast);
        Ir.Expr expression = visit(ast.expression());
        return new Ir.Expr.Group(expression);
    }

    @Override
    public Ir.Expr.Binary visit(Ast.Expr.Binary ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Expr.Binary: " + ast);
        Ir.Expr left = visit(ast.left());
        Ir.Expr right = visit(ast.right());

        if(ast.operator().equals("+")){
            if(left.type().equals(Type.STRING) || right.type().equals(Type.STRING)){
                return new Ir.Expr.Binary(ast.operator(), left, right, Type.STRING);
            }
            else if(left.type().equals(Type.INTEGER) || left.type().equals(Type.DECIMAL)){
                if(right.type().equals(left.type())){
                    return new Ir.Expr.Binary(ast.operator(), left, right, left.type());
                }
            }
        }
        else if(ast.operator().equals("-") || ast.operator().equals("*") || ast.operator().equals("/")){
            if(left.type().equals(Type.INTEGER) && right.type().equals(Type.INTEGER)){
                return new Ir.Expr.Binary(ast.operator(), left, right, Type.INTEGER);
            }
            else if(left.type().equals(Type.DECIMAL) && right.type().equals(Type.DECIMAL)){
                return new Ir.Expr.Binary(ast.operator(), left, right, Type.DECIMAL);
            }
            throw new AnalyzeException("Expected operator INTEGER or DECIMAL not: " + ast.operator());
        }
        else if(ast.operator().equals("<") || ast.operator().equals("<=") || ast.operator().equals(">") || ast.operator().equals(">=")){
            requireSubtype(left.type(), Type.COMPARABLE);
            if(right.type().equals(left.type())){
                return new Ir.Expr.Binary(ast.operator(), left, right, Type.BOOLEAN);
            }
            throw new AnalyzeException("Expected operator COMPARABLE not: " + ast.operator());
        }
        else if(ast.operator().equals("==") || ast.operator().equals("!=")){
            requireSubtype(left.type(), Type.EQUATABLE);
            requireSubtype(right.type(), Type.EQUATABLE);
            return new Ir.Expr.Binary(ast.operator(), left, right, Type.BOOLEAN);
        }
        else if(ast.operator().equals("AND") || ast.operator().equals("OR")){
            requireSubtype(left.type(), Type.BOOLEAN);
            requireSubtype(right.type(), Type.BOOLEAN);
            return new Ir.Expr.Binary(ast.operator(), left, right, Type.BOOLEAN);
        }
        throw new AnalyzeException("Unsupported operator: " + ast.operator());
    }

    @Override
    public Ir.Expr.Variable visit(Ast.Expr.Variable ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Expr.Variable: " + ast);
        var type = scope.get(ast.name(),false).orElseThrow(()-> new AnalyzeException("Undefined variable: " + ast.name()));
        return new Ir.Expr.Variable(ast.name(), type);
    }

    @Override
    public Ir.Expr.Property visit(Ast.Expr.Property ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Expr.Property: " + ast);
        Ir.Expr reciever = visit(ast.receiver());
        if(!(reciever.type() instanceof Type.Object)){
            throw new AnalyzeException("Expected receiver type Object: " + reciever.type());
        }
        var type = ((Type.Object) reciever.type()).scope().get(ast.name(),false).orElseThrow(()-> new AnalyzeException("Undefined method: " + ast.name()));


        return new Ir.Expr.Property(reciever, ast.name(), type);
    }

    @Override
    public Ir.Expr.Function visit(Ast.Expr.Function ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Expr.Function: " + ast);
        var type = scope.get(ast.name(),false).orElseThrow(()-> new AnalyzeException("Undefined function: " + ast.name()));
        if(!(type instanceof Type.Function)){
            throw new AnalyzeException("Expected function type: " + type);
        }
        List<Ir.Expr> args = new ArrayList<>();
        List<Type> paramTypes = ((Type.Function)type).parameters();
        if(ast.arguments().size() != paramTypes.size()){
            throw new AnalyzeException("Expected parameter count to match argument count: " + ast.name());
        }
        for(int i = 0; i < ast.arguments().size(); i++){
            Ir.Expr arg = visit(ast.arguments().get(i));
            requireSubtype(arg.type(), paramTypes.get(i));
            args.add(arg);
        }
        var returnType = ((Type.Function) type).returns();

        return new Ir.Expr.Function(ast.name(), args, returnType);
    }

    @Override
    public Ir.Expr.Method visit(Ast.Expr.Method ast) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        System.out.println("In Expr.Method: " + ast);
        Ir.Expr reciever = visit(ast.receiver());
        if(!(reciever.type() instanceof Type.Object)){
            throw new AnalyzeException("Expected receiver type Object: " + reciever.type());
        }
        var type = ((Type.Object) reciever.type()).scope().get(ast.name(),false).orElseThrow(()-> new AnalyzeException("Undefined method: " + ast.name()));
//        var type = scope.get(ast.name(),false).orElseThrow(()-> new AnalyzeException("Undefined method: " + ast.name()));
        if(!(type instanceof Type.Function)){
            throw new AnalyzeException("Expected type Function: " + reciever.type());
        }

        List<Ir.Expr> args = new ArrayList<>();
        List<Type> paramTypes = ((Type.Function)type).parameters();
        if(ast.arguments().size() != paramTypes.size()){
            throw new AnalyzeException("Expected parameter count to match argument count: " + ast.name());
        }
        for(int i = 0; i < ast.arguments().size(); i++){
            Ir.Expr arg = visit(ast.arguments().get(i));
            requireSubtype(arg.type(), paramTypes.get(i));
            args.add(arg);
        }
        var returnType = ((Type.Function) type).returns();
        return new Ir.Expr.Method(reciever, ast.name(), args, returnType);
    }

    @Override
    public Ir.Expr.ObjectExpr visit(Ast.Expr.ObjectExpr ast) throws AnalyzeException {
        System.out.println("In Expr.ObjectExpr: " + ast);
        //throw new UnsupportedOperationException("TODO"); //TODO
        if(!Environment.TYPES.containsKey(ast.name())){
            throw new AnalyzeException("Incorrect type: " + ast.name());
        }
        var objScope = new Scope(null);
        var prevScope = scope;
        scope = objScope;

        List<Ir.Stmt.Let> fields = new ArrayList<>();
        Map<String, Type> fieldTypes = new HashMap<>();
        for(Ast.Stmt.Let field : ast.fields()){
            if(objScope.get(field.name(), false).isPresent()){
                throw new AnalyzeException("Duplicate field: " + field.name());
            }
            Ir.Stmt.Let temp = visit(field);
            fieldTypes.put(field.name(), temp.type());
            fields.add(temp);
        }
        Type.Object objType = new Type.Object(objScope);

        List<Ir.Stmt.Def> defs = new ArrayList<>();
        for(Ast.Stmt.Def method : ast.methods()){
            if (objScope.get(method.name(), false).isPresent()) {
                throw new AnalyzeException("Duplicate method name: " + method.name());
            }
            var defScope = new Scope(objScope);
            defScope.define("this", objType);
            Type returnType = Environment.TYPES.getOrDefault(method.returnType(), Type.ANY);
            Ir.Stmt.Def temp = visit(method);
            defScope.define("$RETURNS", returnType);
            defs.add(temp);
        }
        scope = prevScope;
        return new Ir.Expr.ObjectExpr(ast.name(), fields, defs, objType);
    }

    public static void requireSubtype(Type type, Type other) throws AnalyzeException {
        //throw new UnsupportedOperationException("TODO"); //TODO
        if(other.equals(Type.ANY)){
            return;
        }
        if(type.equals(other)){
            return;
        }
        if(other.equals(Type.EQUATABLE)){
            if(type.equals(Type.NIL) || type.equals(Type.COMPARABLE) || type.equals(Type.BOOLEAN) || type.equals(Type.INTEGER) || type.equals(Type.DECIMAL) || type.equals(Type.STRING) || type.equals(Type.ITERABLE)) {
                return;
            }
        }
        if(other.equals(Type.COMPARABLE)){
            if(type.equals(Type.BOOLEAN) || type.equals(Type.INTEGER) || type.equals(Type.DECIMAL) || type.equals(Type.STRING)) {
                return;
            }
        }
        throw new AnalyzeException("Subtype of " + type.toString() + " is not subtype of " + other.toString());
    }

}
