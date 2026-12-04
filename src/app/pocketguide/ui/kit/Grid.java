package app.pocketguide.ui.kit;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** The background of the Pokédex display: white, faintly tinted by the page's color, with a fine grid. */
public final class Grid extends Drawable {
    private final Paint bg = new Paint(), line = new Paint();
    private final int tint;
    private final float step;

    public Grid(int tint, float stepPx) {
        this.tint = tint;
        this.step = stepPx;
        line.setStrokeWidth(1);
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        bg.setShader(new LinearGradient(0, b.top, 0, b.bottom, Ui.mix(Ui.SCREEN2, tint, 0.09f), Ui.SCREEN, Shader.TileMode.CLAMP));
        c.drawRect(b, bg);
        line.setColor(Ui.alpha(Ui.mix(0xFF8090A0, tint, 0.4f), 0.07f));
        for (float x = b.left + step; x < b.right; x += step) c.drawLine(x, b.top, x, b.bottom, line);
        for (float y = b.top + step; y < b.bottom; y += step) c.drawLine(b.left, y, b.right, y, line);
    }

    @Override public void setAlpha(int a) {}

    @Override public void setColorFilter(ColorFilter f) {}

    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
