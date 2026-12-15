package android.os;
import java.util.Locale;
public class LocaleList {
    private static final LocaleList DEFAULT = new LocaleList();
    public static LocaleList getDefault() { return DEFAULT; }
    public int size() { return 1; }
    public Locale get(int i) { return Locale.US; }
}
