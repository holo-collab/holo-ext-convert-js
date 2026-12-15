package android.content;

public class Intent {
    private android.net.Uri data;
    private String action;
    private ComponentName component;
    private int flags;

    public Intent() {}
    public Intent addFlags(int flags) { this.flags |= flags; return this; }
    public Intent putExtra(String k, String v) { return this; }
    public Intent putExtra(String k, long v) { return this; }
    public Intent setAction(String a) { action = a; return this; }
    public Intent setComponent(ComponentName component) { this.component = component; return this; }
    public ComponentName getComponent() { return component; }
    public android.net.Uri getData() { return data; }
}
