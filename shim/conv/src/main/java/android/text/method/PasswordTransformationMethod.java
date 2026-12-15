package android.text.method;

/** Minimal PasswordTransformationMethod stand-in. */
public class PasswordTransformationMethod implements TransformationMethod {
    private static final PasswordTransformationMethod INSTANCE = new PasswordTransformationMethod();

    public static PasswordTransformationMethod getInstance() { return INSTANCE; }
}
