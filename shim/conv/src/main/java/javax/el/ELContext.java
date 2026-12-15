package javax.el;

/** Minimal ELContext stand-in for JUEL/EL compatibility paths. */
public class ELContext {
    public ELContext() {}
    public ELResolver getELResolver() { return null; }
    public FunctionMapper getFunctionMapper() { return null; }
    public VariableMapper getVariableMapper() { return null; }
    public boolean isPropertyResolved() { return false; }
    public void setPropertyResolved(boolean resolved) {}
}
