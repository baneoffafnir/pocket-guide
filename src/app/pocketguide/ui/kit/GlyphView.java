package app.pocketguide.ui.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** Shows one {@link Glyph}. */
public final class GlyphView extends View {
    private Glyph glyph;
    private int color;

    public GlyphView(Context c, Glyph g, int color) {
        super(c);
        glyph = g;
        this.color = color;
    }

    public void set(Glyph g, int color) {
        glyph = g;
        this.color = color;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight());
        glyph.draw(c, (getWidth() - s) / 2, (getHeight() - s) / 2, s, color);
    }
}
