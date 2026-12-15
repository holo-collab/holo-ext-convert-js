package android.app;
public class Activity extends android.content.ContextWrapper {
    public Activity() {}
    protected void onCreate(android.os.Bundle b) {}
    public void finish() {}
    public boolean isDestroyed() { return false; }
    public boolean isFinishing() { return false; }
    public void startActivity(android.content.Intent i) {}
    public android.content.Intent getIntent() { return new android.content.Intent(); }
    public Application getApplication() { return Application.instance; }
    public void runOnUiThread(Runnable action) { if (action != null) action.run(); }
    @Override public android.content.SharedPreferences getSharedPreferences(String name, int mode) { return Application.instance.getSharedPreferences(name, mode); }
}
