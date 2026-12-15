package javax.el;

/** Minimal ValueExpression stand-in. */
public class ValueExpression {
    private final Object value;

    public ValueExpression() { this.value = null; }
    public ValueExpression(Object value) { this.value = value; }

    public Object getValue(ELContext context) { return value; }
}
