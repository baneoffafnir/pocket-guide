package app.pocketguide.ui.kit;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** The app's icons, drawn as vectors on a 24×24 grid so they stay sharp at every size. */
public enum Glyph {
    BACK, HOME, DEX, GUIDE, MAP, BATTLE, TYPES, SETTINGS, SOUND, SEARCH, NEXT, PREV, STAR, BALL, CHECK, LOCK, PIN, CLOSE, ZOOM, BADGE, MUSIC, LANG, DOWNLOAD;

    public void draw(Canvas c, float x, float y, float size, int color) {
        Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
        s.setColor(color);
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeCap(Paint.Cap.ROUND);
        s.setStrokeJoin(Paint.Join.ROUND);
        s.setStrokeWidth(2.4f);
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setColor(color);
        c.save();
        c.translate(x, y);
        c.scale(size / 24f, size / 24f);
        Path p = new Path();
        switch (this) {
            case BACK: p.moveTo(15, 5); p.lineTo(8, 12); p.lineTo(15, 19); c.drawPath(p, s); break;
            case NEXT: p.moveTo(9, 5); p.lineTo(16, 12); p.lineTo(9, 19); c.drawPath(p, s); break;
            case PREV: p.moveTo(15, 5); p.lineTo(8, 12); p.lineTo(15, 19); c.drawPath(p, s); break;
            case HOME:
                p.moveTo(3.5f, 11); p.lineTo(12, 4); p.lineTo(20.5f, 11); c.drawPath(p, s);
                c.drawRoundRect(new RectF(6, 10.5f, 18, 20), 1.5f, 1.5f, s);
                c.drawRect(10.5f, 14.5f, 13.5f, 20, f);
                break;
            case DEX:
                c.drawRoundRect(new RectF(4, 3, 20, 21), 3, 3, s);
                c.drawCircle(8.5f, 7.5f, 2, f);
                c.drawRoundRect(new RectF(7, 11, 17, 17.5f), 1.5f, 1.5f, s);
                c.drawCircle(13, 7.5f, 0.9f, f); c.drawCircle(16, 7.5f, 0.9f, f);
                break;
            case GUIDE:
                p.moveTo(12, 6); p.cubicTo(9, 4, 6, 4, 3.5f, 5); p.lineTo(3.5f, 19); p.cubicTo(6, 18, 9, 18, 12, 20);
                p.cubicTo(15, 18, 18, 18, 20.5f, 19); p.lineTo(20.5f, 5); p.cubicTo(18, 4, 15, 4, 12, 6); p.lineTo(12, 20);
                c.drawPath(p, s);
                break;
            case MAP:
                p.moveTo(3.5f, 6); p.lineTo(9, 4); p.lineTo(15, 6); p.lineTo(20.5f, 4); p.lineTo(20.5f, 18); p.lineTo(15, 20);
                p.lineTo(9, 18); p.lineTo(3.5f, 20); p.close(); c.drawPath(p, s);
                c.drawLine(9, 4, 9, 18, s); c.drawLine(15, 6, 15, 20, s);
                break;
            case BATTLE:
                c.drawLine(5, 5, 17, 17, s); c.drawLine(19, 5, 7, 17, s);
                c.drawLine(14, 20, 20, 14, s); c.drawLine(4, 14, 10, 20, s);
                break;
            case TYPES:
                for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) c.drawRoundRect(new RectF(4 + i * 6, 4 + j * 6, 8.5f + i * 6, 8.5f + j * 6), 1, 1, (i + j) % 2 == 0 ? f : s);
                break;
            case SETTINGS: {
                c.drawCircle(12, 12, 3, s);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    c.drawLine(12 + (float) Math.cos(a) * 6.2f, 12 + (float) Math.sin(a) * 6.2f, 12 + (float) Math.cos(a) * 8.8f, 12 + (float) Math.sin(a) * 8.8f, s);
                }
                c.drawCircle(12, 12, 6.2f, s);
                break;
            }
            case SOUND:
                p.moveTo(4, 9.5f); p.lineTo(8, 9.5f); p.lineTo(13, 5); p.lineTo(13, 19); p.lineTo(8, 14.5f); p.lineTo(4, 14.5f); p.close(); c.drawPath(p, s);
                c.drawArc(new RectF(12, 8, 18, 16), -60, 120, false, s);
                c.drawArc(new RectF(11, 5, 21, 19), -60, 120, false, s);
                break;
            case MUSIC:
                c.drawLine(9, 17, 9, 5, s); c.drawLine(9, 5, 19, 3.5f, s); c.drawLine(19, 3.5f, 19, 15, s);
                c.drawCircle(6.5f, 17.5f, 2.6f, f); c.drawCircle(16.5f, 15.5f, 2.6f, f);
                break;
            case SEARCH: c.drawCircle(10.5f, 10.5f, 6, s); c.drawLine(15, 15, 20, 20, s); break;
            case STAR: {
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5;
                    float rr = i % 2 == 0 ? 9.5f : 4f;
                    float px = 12 + (float) Math.cos(a) * rr, py = 12.5f + (float) Math.sin(a) * rr;
                    if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
                }
                p.close(); c.drawPath(p, f);
                break;
            }
            case BALL:
                c.drawCircle(12, 12, 8.5f, s); c.drawLine(3.5f, 12, 8.8f, 12, s); c.drawLine(15.2f, 12, 20.5f, 12, s);
                c.drawCircle(12, 12, 3, s);
                break;
            case CHECK: p.moveTo(5, 12.5f); p.lineTo(10, 17.5f); p.lineTo(19, 7); c.drawPath(p, s); break;
            case LOCK:
                c.drawRoundRect(new RectF(5.5f, 10.5f, 18.5f, 20), 2, 2, s);
                c.drawArc(new RectF(8, 4, 16, 14), 180, 180, false, s);
                c.drawLine(8, 9, 8, 10.5f, s); c.drawLine(16, 9, 16, 10.5f, s);
                break;
            case PIN:
                p.moveTo(12, 21); p.cubicTo(6, 14, 5, 11.5f, 5, 9.5f); p.cubicTo(5, 5.5f, 8, 3, 12, 3); p.cubicTo(16, 3, 19, 5.5f, 19, 9.5f);
                p.cubicTo(19, 11.5f, 18, 14, 12, 21); c.drawPath(p, s); c.drawCircle(12, 9.5f, 2.4f, f);
                break;
            case CLOSE: c.drawLine(6, 6, 18, 18, s); c.drawLine(18, 6, 6, 18, s); break;
            case ZOOM:
                c.drawCircle(10.5f, 10.5f, 6, s); c.drawLine(15, 15, 20, 20, s);
                c.drawLine(8, 10.5f, 13, 10.5f, s); c.drawLine(10.5f, 8, 10.5f, 13, s);
                break;
            case BADGE: {
                for (int i = 0; i < 8; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 4;
                    float rr = i % 2 == 0 ? 9f : 6f;
                    float px = 12 + (float) Math.cos(a) * rr, py = 12 + (float) Math.sin(a) * rr;
                    if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
                }
                p.close(); c.drawPath(p, s); c.drawCircle(12, 12, 2.5f, f);
                break;
            }
            case DOWNLOAD:
                c.drawLine(12, 3.5f, 12, 14.5f, s);
                p.moveTo(7.5f, 10.5f); p.lineTo(12, 15); p.lineTo(16.5f, 10.5f); c.drawPath(p, s);
                p.reset(); p.moveTo(4, 15.5f); p.lineTo(4, 20); p.lineTo(20, 20); p.lineTo(20, 15.5f); c.drawPath(p, s);
                break;
            case LANG:
                c.drawCircle(12, 12, 8.5f, s);
                c.drawOval(new RectF(8, 3.5f, 16, 20.5f), s);
                c.drawLine(3.5f, 12, 20.5f, 12, s);
                break;
            default:
        }
        c.restore();
    }
}
