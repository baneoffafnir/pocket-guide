package app.pocketguide.ui.kit;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * The background of the Pokédex display: white, faintly tinted by the page's color, with a fine grid. It is redrawn
 * with every scrolled frame, so it is two rectangles: a cached gradient and the grid as one repeating tile.
 */
public final class Grid extends Drawable {
    private final Paint bg = new Paint(), grid = new Paint();
    private final int tint;
    private final float step;

    public Grid(int tint, float stepPx) {
        this.tint = tint;
        this.step = stepPx;
        int s = Math.max(2, Math.round(stepPx));
        Bitmap tile = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        int col = Ui.alpha(Ui.mix(0xFF8090A0, tint, 0.4f), 0.07f);
        for (int i = 0; i < s; i++) {
            tile.setPixel(s - 1, i, col);
            tile.setPixel(i, s - 1, col);
        }
        grid.setShader(new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    }

    @Override protected void onBoundsChange(Rect b) {
        bg.setShader(new LinearGradient(0, b.top, 0, b.bottom, Ui.mix(Ui.SCREEN2, tint, 0.09f), Ui.SCREEN, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        c.drawRect(b, bg);
        c.save();
        c.translate(b.left, b.top);
        c.drawRect(0, 0, b.width(), b.height(), grid);
        c.restore();
    }

    @Override public void setAlpha(int a) {}

    @Override public void setColorFilter(ColorFilter f) {}

    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
