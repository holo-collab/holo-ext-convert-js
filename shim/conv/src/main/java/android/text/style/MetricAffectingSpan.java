package android.text.style;

import android.text.TextPaint;

/** Metric-affecting span base stand-in for custom typeface spans. */
public abstract class MetricAffectingSpan {
    public void updateMeasureState(TextPaint p) {}
    public void updateDrawState(TextPaint tp) {}
}
