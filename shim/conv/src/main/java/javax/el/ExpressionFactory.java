package javax.el;

/** Minimal ExpressionFactory stand-in. */
public class ExpressionFactory {
    public static ExpressionFactory newInstance() { return new ExpressionFactory(); }

    public ValueExpression createValueExpression(Object instance, Class<?> expectedType) {
        return new ValueExpression(instance);
    }

    public ValueExpression createValueExpression(ELContext context, String expression, Class<?> expectedType) {
        return new ValueExpression(null);
    }
}
