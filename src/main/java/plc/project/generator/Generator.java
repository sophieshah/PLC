package plc.project.generator;

import plc.project.analyzer.Ir;
import plc.project.analyzer.Type;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Optional;

public class Generator implements Ir.Visitor<StringBuilder, RuntimeException> {

    private final StringBuilder builder = new StringBuilder();
    private int indent = 0;

    private void newline(int indent) {
        builder.append("\n");
        builder.append("    ".repeat(indent));
    }

    @Override
    public StringBuilder visit(Ir.Source ir) {
        builder.append(Environment.imports()).append("\n\n");
        builder.append("public final class Main {").append("\n\n");
        builder.append(Environment.definitions()).append("\n");
        //Java doesn't allow for nested functions, but we will pretend it does.
        //To support simple programs involving functions, we will "hoist" any
        //variable/function declaration at the start of the program to allow
        //these functions to be used as valid Java.
        indent = 1;
        boolean main = false;
        for (var statement : ir.statements()) {
            newline(indent);
            if (!main) {
                if (statement instanceof Ir.Stmt.Let || statement instanceof Ir.Stmt.Def) {
                    builder.append("static ");
                } else {
                    builder.append("public static void main(String[] args) {");
                    main = true;
                    indent = 2;
                    newline(indent);
                }
            }
            visit(statement);
        }
        if (main) {
            builder.append("\n").append("    }");
        }
        indent = 0;
        builder.append("\n\n").append("}");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Stmt.Let ir) {
        System.out.println("In Generator Ir.Stmt.Let: " + ir);
        //throw new UnsupportedOperationException("TODO"); //TODO
        Type type = ir.type();
        String name = ir.name();
        Optional<Ir.Expr> value = ir.value();
//        System.out.println("type: "+ type.jvmName() + " name: ," + name);
        if(type instanceof Type.Object){
            builder.append("var ").append(name);
        }
        else{
            builder.append(type.jvmName()).append(" ").append(name);
        }
        if(value.isPresent()){
            builder.append(" = ");
            visit(value.get());
        }
        builder.append(";");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Stmt.Def ir) {
        System.out.println("In Ir.Stmt.Def: " + ir);
        //throw new UnsupportedOperationException("TODO"); //TODO
        String retType = ir.returns().jvmName();
        String name = ir.name();
        builder.append(retType).append(" ").append(name).append("(");
        for(int i = 0; i < ir.parameters().size(); i++){
            Type paramType = ir.parameters().get(i).type();
            String paramName = ir.parameters().get(i).name();
            if(i == ir.parameters().size() - 1){
                builder.append(paramType.jvmName()).append(" ").append(paramName);
            }
            else{
                builder.append(paramType.jvmName()).append(" ").append(paramName).append(", ");
            }
        }
        builder.append(") {");
        if(ir.body().size() > 0){
            newline(++indent);
            for(int i=0; i<ir.body().size();i++){
                if(ir.body().size() > 0){
                    visit(ir.body().get(i));
                    if(i != ir.body().size() - 1){
                        newline(indent);
                    }
                }
            }
            if (indent > 0) {
                newline(--indent);
            }
        }
        else{
            newline(indent);
        }

        builder.append("}");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Stmt.If ir) {
        System.out.println("In Ir.Stmt.If: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        builder.append("if (");
        visit(ir.condition());
        builder.append(") {");
        if(ir.thenBody().size() > 0){
            newline(++indent);
            for(int i=0; i<ir.thenBody().size(); i++){
                if(i != ir.thenBody().size() - 1){
                    newline(indent);
                }
                visit(ir.thenBody().get(i));
            }
            newline(--indent);
            builder.append("}");
            if(!ir.elseBody().isEmpty()){
                builder.append(" else {");
                newline(++indent);
                for(int i=0; i<ir.elseBody().size(); i++){
                    if(i != ir.elseBody().size() - 1){
                        newline(indent);
                    }
                    visit(ir.elseBody().get(i));
                }
                newline(--indent);

                builder.append("}");
            }
        }
        else{
            builder.append("\n");
            builder.append("}");
        }
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Stmt.For ir) {
        System.out.println("In Ir.Stmt.For: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        builder.append("for (");
        String name = ir.name();
        String type = ir.type().jvmName();
        builder.append(type).append(" ").append(name);
        builder.append(" : ");
        visit(ir.expression());
        builder.append(") {");
        if(ir.body().size() > 0){
            newline(++indent);
            for(int i=0; i<ir.body().size(); i++){
                visit(ir.body().get(i));
                if(i != ir.body().size() - 1){
                    newline(indent);
                }
            }
            newline(--indent);
        }
        else{
            builder.append("\n");
        }

        builder.append("}");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Stmt.Return ir) {
        System.out.println("In Ir.Stmt.Return: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        if(!ir.value().isPresent()){
            builder.append("return null;");
        }
        else{
            builder.append("return ");
            visit(ir.value().get());
            builder.append(";");
        }
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Stmt.Expression ir) {
        System.out.println("In Ir.Stmt.Expression: " + ir);
        visit(ir.expression());
        builder.append(";");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Stmt.Assignment.Variable ir) {
        System.out.println("In Ir.Stmt.Assignment.Variable: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        visit(ir.variable());
        builder.append(" = ");
        visit(ir.value());
        builder.append(";");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Stmt.Assignment.Property ir) {
        System.out.println("In Ir.Stmt.Assignment.Property: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        visit(ir.property());
        builder.append(" = ");
        visit(ir.value());
        builder.append(";");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Expr.Literal ir) {
        var literal = switch (ir.value()) {
            case null -> "null";
            case Boolean b -> b.toString();
            case BigInteger i -> "new BigInteger(\"" + i + "\")";
            case BigDecimal d -> "new BigDecimal(\"" + d + "\")";
            case String s -> "\"" + s + "\""; //TODO: Escape characters?
            //If the IR value isn't one of the above types, the Parser/Analyzer
            //is returning an incorrect IR - this is an implementation issue,
            //hence throw AssertionError rather than a "standard" exception.
            default -> throw new AssertionError(ir.value().getClass());
        };
        builder.append(literal);
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Expr.Group ir) {
        System.out.println("In Ir.Expr.Group: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        builder.append("(");
        visit(ir.expression());
        builder.append(")");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Expr.Binary ir) {
        System.out.println("In Ir.Expr.Binary: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        String operator = ir.operator();
        Type type = ir.type();
//        System.out.println("operator: " + operator + ", left: " + left + ", right: " + right + ", type: " + type);

        if (operator.equals("+")) {
            if (type.equals(Type.STRING)) {
                visit(ir.left());
                builder.append(" + ");
                visit(ir.right());
            }
            else {
                builder.append("(");
                visit(ir.left());
                builder.append(").add(");
                visit(ir.right());
                builder.append(")");
            }
        }
        else if(operator.equals("-")){
            builder.append("(");
            visit(ir.left());
            builder.append(").subtract(");
            visit(ir.right());
            builder.append(")");
        }
        else if(operator.equals("*")){
            builder.append("(");
            visit(ir.left());
            builder.append(").multiply(");
            visit(ir.right());
            builder.append(")");
        }
        else if(operator.equals("/")){
            if(type.equals(Type.INTEGER)){
                builder.append("(");
                visit(ir.left());
                builder.append(" / ");
                visit(ir.right());
                builder.append(")");
            }
            else if (type.equals(Type.DECIMAL)){
                builder.append("(");
                visit(ir.left());
                builder.append(")");
                builder.append(".divide").append("(");
                visit(ir.right());
                builder.append(", RoundingMode.HALF_EVEN");
                builder.append(")");
            }
        }
        else if(operator.equals("<") || operator.equals(">") || operator.equals("<=") || operator.equals(">=")){
            builder.append("(");
            visit(ir.left());
            builder.append(")");
            builder.append(".compareTo").append("(");
            visit(ir.right());
            builder.append(")").append(" ").append(operator).append(" 0");
        }
        else if(operator.equals("==")){
            builder.append("Objects.equals");
            builder.append("(");
            visit(ir.left());
            builder.append(", ");
            visit(ir.right());
            builder.append(")");
        }
        else if(operator.equals("!=")){
            builder.append("!Objects.equals");
            builder.append("(");
            visit(ir.left());
            builder.append(", ");
            visit(ir.right());
            builder.append(")");
        }
        else if(operator.equals("AND")){
            if (ir.left() instanceof Ir.Expr.Binary && ((Ir.Expr.Binary) ir.left()).operator().equals("OR")) {
                builder.append("(");
                visit(ir.left());
                builder.append(")");
            } else {
                visit(ir.left());
            }
            builder.append(" && ");
            visit(ir.right());
        }
        else if(operator.equals("OR")){
            visit(ir.left());
            builder.append(" || ");
            visit(ir.right());
        }
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Expr.Variable ir) {
        System.out.println("In Ir.Expr.Varable: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        builder.append(ir.name());
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Expr.Property ir) {
        System.out.println("In Ir.Expr.Property: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        visit(ir.receiver());
        builder.append(".").append(ir.name());
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Expr.Function ir) {
        System.out.println("In Ir.Expr.Function: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        builder.append(ir.name()).append("(");
        if(ir.arguments().size() > 0){
            for(int i = 0; i < ir.arguments().size(); i++){
                if(i == ir.arguments().size() - 1){
                    visit(ir.arguments().get(i));
                }
                else{
                    visit(ir.arguments().get(i));
                    builder.append(", ");
                }
            }
        }
        builder.append(")");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Expr.Method ir) {
        System.out.println("In Ir.Expr.Method: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        visit(ir.receiver());
        builder.append(".").append(ir.name()).append("(");
        if(ir.arguments().size() > 0){
            for(int i = 0; i < ir.arguments().size(); i++){
                if(i == ir.arguments().size() - 1){
                    visit(ir.arguments().get(i));
                }
                else{
                    visit(ir.arguments().get(i));
                    builder.append(", ");
                }
            }
        }
        builder.append(")");
        return builder;
    }

    @Override
    public StringBuilder visit(Ir.Expr.ObjectExpr ir) {
        System.out.println("In Ir.Expr.ObjectExpr: " + ir);
//        throw new UnsupportedOperationException("TODO"); //TODO
        builder.append("new Object() {");
        if(ir.fields().size() > 0 || ir.methods().size() > 0){
            newline(++indent);
            for(int i=0; i<ir.fields().size(); i++){
                visit(ir.fields().get(i));
            }
            for(int i=0; i<ir.methods().size(); i++){
                visit(ir.methods().get(i));
            }
            newline(--indent);
        }
        else{
            builder.append("\n");
        }
        builder.append("}");
        return builder;
    }

}
