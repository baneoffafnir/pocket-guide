package app.pocketguide.ui.kit;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

/** Lays its children out in rows, wrapping like words in a sentence. */
public final class Flow extends LinearLayout {
    private final int gap;

    public Flow(Context c, int gapPx) {
        super(c);
        gap = gapPx;
    }

    @Override protected void onMeasure(int ws, int hs) {
        int max = MeasureSpec.getSize(ws) - getPaddingLeft() - getPaddingRight();
        int x = 0, y = 0, line = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            if (c.getVisibility() == GONE) continue;
            c.measure(MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED);
            if (x > 0 && x + c.getMeasuredWidth() > max) { x = 0; y += line + gap; line = 0; }
            x += c.getMeasuredWidth() + gap;
            line = Math.max(line, c.getMeasuredHeight());
        }
        setMeasuredDimension(MeasureSpec.getSize(ws), y + line + getPaddingTop() + getPaddingBottom());
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int max = r - l - getPaddingLeft() - getPaddingRight();
        int x = 0, y = 0, line = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            if (c.getVisibility() == GONE) continue;
            if (x > 0 && x + c.getMeasuredWidth() > max) { x = 0; y += line + gap; line = 0; }
            c.layout(getPaddingLeft() + x, getPaddingTop() + y, getPaddingLeft() + x + c.getMeasuredWidth(), getPaddingTop() + y + c.getMeasuredHeight());
            x += c.getMeasuredWidth() + gap;
            line = Math.max(line, c.getMeasuredHeight());
        }
    }
}
