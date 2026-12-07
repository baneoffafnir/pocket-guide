package app.pocketguide.ui.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/**
 * A gym badge as a small emblem of its own, drawn as vectors on a 24×24 grid: a cut stone, a drop, a sun, a flower,
 * a heart, a ring, a flame and a leaf for the eight Kanto gyms (n 1 to 8); a wing, a ladybird, a dome, a cloud, a
 * fist, a gem, a snowflake and a dragon's crest for the eight Johto gyms (n 9 to 16). Earned badges are filled in their colour with a
 * darker rim and a sheen; badges still to win are the same shape, pale in their colour.
 */
public final class BadgeView extends View {
    private final int n, color;
    private final boolean have;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path(), detail = new Path();
    private float built = -1;

    public BadgeView(Context c, int n, int color, boolean have) {
        super(c);
        this.n = n;
        this.color = color;
        this.have = have;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(), getHeight() - getPaddingTop() - getPaddingBottom());
        if (s <= 0) return;
        if (built != s) build(s);
        c.save();
        c.translate(getPaddingLeft() + (getWidth() - getPaddingLeft() - getPaddingRight() - s) / 2f,
            getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom() - s) / 2f);
        float u = s / 24f;
        if (have) {
            fill.setShader(new LinearGradient(0, 0, s, s, Ui.lighter(color, 0.45f), Ui.darker(color, 0.08f), Shader.TileMode.CLAMP));
            c.drawPath(path, fill);
            fill.setShader(null);
            line.setStrokeWidth(1.6f * u);
            line.setColor(Ui.darker(color, 0.5f));
            c.drawPath(path, line);
            line.setStrokeWidth(1.3f * u);
            line.setColor(Ui.alpha(Ui.darker(color, 0.55f), 0.8f));
            c.drawPath(detail, line);
            fill.setColor(0x8CFFFFFF);   // a small sheen at the top left
            c.drawCircle(8.2f * u, 7.6f * u, 1.5f * u, fill);
        } else {
            fill.setShader(null);   // still to win: the same emblem, pale in its colour
            fill.setColor(Ui.alpha(Ui.lighter(color, 0.6f), 0.55f));
            c.drawPath(path, fill);
            line.setStrokeWidth(1.5f * u);
            line.setColor(Ui.alpha(Ui.darker(color, 0.15f), 0.55f));
            c.drawPath(path, line);
            line.setStrokeWidth(1.2f * u);
            line.setColor(Ui.alpha(Ui.darker(color, 0.15f), 0.4f));
            c.drawPath(detail, line);
        }
        c.restore();
    }

    /** The outline (path) and inner lines (detail) of badge n, scaled to s pixels. */
    private void build(float s) {
        built = s;
        path.reset();
        detail.reset();
        switch ((n - 1) % 16) {
            case 0: {   // a cut stone: an octagon with facets
                poly(path, 12, 12, 9.5f, 8, Math.PI / 8);
                poly(detail, 12, 12, 4.6f, 8, Math.PI / 8);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI / 8 + i * Math.PI / 4;
                    detail.moveTo(12 + (float) Math.cos(a) * 4.6f, 12 + (float) Math.sin(a) * 4.6f);
                    detail.lineTo(12 + (float) Math.cos(a) * 9.5f, 12 + (float) Math.sin(a) * 9.5f);
                }
                break;
            }
            case 1:   // a drop
                path.moveTo(12, 2.5f);
                path.cubicTo(15.5f, 7.5f, 19, 11, 19, 14.5f);
                path.cubicTo(19, 18.6f, 15.9f, 21.5f, 12, 21.5f);
                path.cubicTo(8.1f, 21.5f, 5, 18.6f, 5, 14.5f);
                path.cubicTo(5, 11, 8.5f, 7.5f, 12, 2.5f);
                path.close();
                detail.moveTo(8.6f, 15); detail.quadTo(9, 18, 12, 18.4f);
                break;
            case 2: {   // a sun: a disc with eight points
                star(path, 12, 12, 10, 6.4f, 8);
                detail.addCircle(12, 12, 3.6f, Path.Direction.CW);
                break;
            }
            case 3: {   // a flower: five petals around a centre, one outline
                Path petal = new Path();
                for (int i = 0; i < 5; i++) {
                    double a = -Math.PI / 2 + i * 2 * Math.PI / 5;
                    petal.reset();
                    petal.addCircle(12 + (float) Math.cos(a) * 5.4f, 12 + (float) Math.sin(a) * 5.4f, 4.3f, Path.Direction.CW);
                    if (i == 0) path.set(petal); else path.op(petal, Path.Op.UNION);
                }
                detail.addCircle(12, 12, 2.6f, Path.Direction.CW);
                break;
            }
            case 4:   // a heart
                path.moveTo(12, 20.5f);
                path.cubicTo(5.5f, 15.5f, 2.5f, 12.2f, 2.5f, 8.4f);
                path.cubicTo(2.5f, 5.4f, 4.8f, 3.5f, 7.4f, 3.5f);
                path.cubicTo(9.4f, 3.5f, 11, 4.7f, 12, 6.6f);
                path.cubicTo(13, 4.7f, 14.6f, 3.5f, 16.6f, 3.5f);
                path.cubicTo(19.2f, 3.5f, 21.5f, 5.4f, 21.5f, 8.4f);
                path.cubicTo(21.5f, 12.2f, 18.5f, 15.5f, 12, 20.5f);
                path.close();
                break;
            case 5:   // a ring: two discs, one inside the other
                path.addCircle(12, 12, 9.5f, Path.Direction.CW);
                detail.addCircle(12, 12, 5.8f, Path.Direction.CW);
                detail.addCircle(12, 12, 2.2f, Path.Direction.CW);
                break;
            case 6:   // a flame
                path.moveTo(12, 2);
                path.cubicTo(13, 6, 18.5f, 8.5f, 18.5f, 14.5f);
                path.cubicTo(18.5f, 18.6f, 15.6f, 21.8f, 12, 21.8f);
                path.cubicTo(8.4f, 21.8f, 5.5f, 18.6f, 5.5f, 14.8f);
                path.cubicTo(5.5f, 11.5f, 7.6f, 9.6f, 8.6f, 7.5f);
                path.cubicTo(9.4f, 9.4f, 10, 10.6f, 11, 11.2f);
                path.cubicTo(11.3f, 8, 10.8f, 5, 12, 2);
                path.close();
                detail.moveTo(12, 19.2f); detail.cubicTo(9.6f, 19.2f, 8.8f, 16.8f, 10.2f, 14.6f);
                detail.cubicTo(11, 15.6f, 12, 15.8f, 12.6f, 13.6f); detail.cubicTo(14.4f, 15.2f, 14.6f, 19.2f, 12, 19.2f);
                break;
            case 8:   // a wing: three feathers fanning out
                path.moveTo(3.5f, 19.5f);
                path.cubicTo(4, 10, 10, 4, 20.5f, 3.5f);
                path.cubicTo(19.5f, 7.5f, 17.5f, 9.5f, 15, 10.5f);
                path.cubicTo(16.5f, 11.5f, 16, 13.5f, 13, 14.8f);
                path.cubicTo(13.8f, 16.5f, 12, 18.5f, 3.5f, 19.5f);
                path.close();
                detail.moveTo(6, 17); detail.quadTo(10, 10, 17, 6.5f);
                break;
            case 9: {   // a ladybird: a round shell split down the middle with spots
                path.addCircle(12, 13, 8.5f, Path.Direction.CW);
                detail.moveTo(12, 4.5f); detail.lineTo(12, 21.5f);
                detail.addCircle(8.3f, 11, 1.5f, Path.Direction.CW);
                detail.addCircle(15.7f, 11, 1.5f, Path.Direction.CW);
                detail.addCircle(8.6f, 16.4f, 1.3f, Path.Direction.CW);
                detail.addCircle(15.4f, 16.4f, 1.3f, Path.Direction.CW);
                break;
            }
            case 10:   // a dome on a base
                path.moveTo(3, 17.5f);
                path.cubicTo(3, 9, 7.5f, 5, 12, 5);
                path.cubicTo(16.5f, 5, 21, 9, 21, 17.5f);
                path.lineTo(21, 20); path.lineTo(3, 20);
                path.close();
                detail.moveTo(3.5f, 17.5f); detail.lineTo(20.5f, 17.5f);
                detail.moveTo(8, 9.5f); detail.quadTo(9.5f, 8, 12, 7.6f);
                break;
            case 11:   // a cloud of fog
                path.moveTo(5.5f, 18.5f);
                path.cubicTo(2.5f, 18.5f, 2, 13.8f, 5.2f, 13.2f);
                path.cubicTo(5, 9.2f, 9.6f, 7.4f, 11.6f, 10.2f);
                path.cubicTo(13, 5.5f, 19.8f, 6.4f, 19, 11.6f);
                path.cubicTo(22.5f, 12.2f, 22.2f, 18.5f, 18.5f, 18.5f);
                path.close();
                detail.moveTo(7, 15.5f); detail.quadTo(10, 14, 13, 15.5f); detail.quadTo(16, 17, 18, 15.5f);
                break;
            case 12:   // a fist: knuckles on a rounded block
                path.moveTo(5, 9.5f);
                path.cubicTo(5, 6.5f, 8.5f, 6, 9.2f, 7.8f);
                path.cubicTo(10, 5.6f, 13.4f, 5.6f, 14, 7.8f);
                path.cubicTo(14.8f, 5.8f, 18.6f, 6.2f, 18.6f, 9.2f);
                path.cubicTo(20.5f, 9.6f, 20.5f, 13, 19, 15);
                path.lineTo(17, 20.5f); path.lineTo(8, 20.5f);
                path.cubicTo(5.8f, 18, 5, 14, 5, 9.5f);
                path.close();
                detail.moveTo(9.2f, 8); detail.lineTo(9.2f, 11.5f);
                detail.moveTo(14, 8); detail.lineTo(14, 11.5f);
                detail.moveTo(6.5f, 13); detail.quadTo(11, 12, 15.5f, 13.5f);
                break;
            case 13: {   // a gem: a cut hexagon
                poly(path, 12, 12, 9.8f, 6, -Math.PI / 2);
                poly(detail, 12, 12, 5, 6, -Math.PI / 2);
                for (int i = 0; i < 6; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 3;
                    detail.moveTo(12 + (float) Math.cos(a) * 5, 12 + (float) Math.sin(a) * 5);
                    detail.lineTo(12 + (float) Math.cos(a) * 9.8f, 12 + (float) Math.sin(a) * 9.8f);
                }
                break;
            }
            case 14: {   // a snowflake on an ice disc
                poly(path, 12, 12, 10, 6, 0);
                for (int i = 0; i < 3; i++) {
                    double a = i * Math.PI / 3;
                    float dx = (float) Math.cos(a) * 6.5f, dy = (float) Math.sin(a) * 6.5f;
                    detail.moveTo(12 - dx, 12 - dy); detail.lineTo(12 + dx, 12 + dy);
                }
                detail.addCircle(12, 12, 1.6f, Path.Direction.CW);
                break;
            }
            case 15:   // a dragon's crest: a spread chevron with a crown point
                path.moveTo(12, 3);
                path.lineTo(15, 9); path.lineTo(21.5f, 6.5f);
                path.lineTo(18.5f, 15); path.lineTo(12, 21);
                path.lineTo(5.5f, 15); path.lineTo(2.5f, 6.5f);
                path.lineTo(9, 9);
                path.close();
                detail.moveTo(7.5f, 12.5f); detail.lineTo(12, 16.5f); detail.lineTo(16.5f, 12.5f);
                break;
            default:   // a leaf with its vein
                path.moveTo(4, 20);
                path.cubicTo(3.5f, 10, 9, 3.5f, 20.5f, 3.5f);
                path.cubicTo(20.5f, 14, 14.5f, 20.5f, 4, 20);
                path.close();
                detail.moveTo(4.5f, 19.5f); detail.quadTo(11, 12, 17, 7);
                detail.moveTo(9.8f, 13.6f); detail.lineTo(9.6f, 9.6f);
                detail.moveTo(12.8f, 10.8f); detail.lineTo(15.8f, 11.2f);
        }
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(s / 24f, s / 24f);
        path.transform(m);
        detail.transform(m);
    }

    private static void poly(Path p, float cx, float cy, float r, int k, double start) {
        for (int i = 0; i < k; i++) {
            double a = start + i * 2 * Math.PI / k;
            float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
    }

    private static void star(Path p, float cx, float cy, float outer, float inner, int points) {
        for (int i = 0; i < points * 2; i++) {
            double a = -Math.PI / 2 + i * Math.PI / points;
            float r = i % 2 == 0 ? outer : inner;
            float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
    }
}
