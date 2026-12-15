package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.widget.Button;

/** Minimal AlertDialog + Builder stand-in for interactive extension prompt shims. */
public class AlertDialog extends Dialog {
    private DialogInterface.OnDismissListener dismissListener;
    private DialogInterface.OnCancelListener cancelListener;

    public AlertDialog(Context context) {
        super(context);
    }

    public AlertDialog(Context context, int themeResId) {
        super(context, themeResId);
    }

    public Button getButton(int whichButton) {
        return new Button();
    }

    @Override
    public void setOnDismissListener(DialogInterface.OnDismissListener listener) {
        this.dismissListener = listener;
        super.setOnDismissListener(listener);
    }

    @Override
    public void setOnCancelListener(DialogInterface.OnCancelListener listener) {
        this.cancelListener = listener;
        super.setOnCancelListener(listener);
    }

    @Override
    public void dismiss() {
        super.dismiss();
        if (dismissListener != null) dismissListener.onDismiss(this);
    }

    public static class Builder {
        private final Context context;
        private DialogInterface.OnDismissListener dismissListener;
        private DialogInterface.OnCancelListener cancelListener;

        public Builder(Context context) {
            this.context = context;
        }

        public Context getContext() { return context; }
        public Builder setTitle(CharSequence title) { return this; }
        public Builder setTitle(int titleId) { return this; }
        public Builder setMessage(CharSequence message) { return this; }
        public Builder setMessage(int messageId) { return this; }
        public Builder setView(View view) { return this; }
        public Builder setPositiveButton(int textId, DialogInterface.OnClickListener listener) { return this; }
        public Builder setPositiveButton(CharSequence text, DialogInterface.OnClickListener listener) { return this; }
        public Builder setNegativeButton(int textId, DialogInterface.OnClickListener listener) { return this; }
        public Builder setNegativeButton(CharSequence text, DialogInterface.OnClickListener listener) { return this; }
        public Builder setNeutralButton(int textId, DialogInterface.OnClickListener listener) { return this; }
        public Builder setNeutralButton(CharSequence text, DialogInterface.OnClickListener listener) { return this; }
        public Builder setOnDismissListener(DialogInterface.OnDismissListener listener) { this.dismissListener = listener; return this; }
        public Builder setOnCancelListener(DialogInterface.OnCancelListener listener) { this.cancelListener = listener; return this; }
        public Builder setCancelable(boolean cancelable) { return this; }

        public AlertDialog create() {
            AlertDialog d = new AlertDialog(context);
            if (dismissListener != null) d.setOnDismissListener(dismissListener);
            if (cancelListener != null) d.setOnCancelListener(cancelListener);
            return d;
        }

        public AlertDialog show() {
            AlertDialog d = create();
            d.show();
            return d;
        }
    }
}
