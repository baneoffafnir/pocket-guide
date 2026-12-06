package app.pocketguide.ui.kit;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** The app's icons, drawn as vectors on a 24×24 grid so they stay sharp at every size. */
public enum Glyph {
    BACK, HOME, DEX, GUIDE, MAP, BATTLE, TYPES, SETTINGS, SOUND, SEARCH, NEXT, PREV, STAR, BALL, CHECK, LOCK, PIN, CLOSE, ZOOM, BADGE, MUSIC, LANG, DOWNLOAD, BAG;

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
            case BACK: {   // a chunky arrow
                p.moveTo(3.5f, 12); p.lineTo(11, 4.5f); p.lineTo(11, 9); p.lineTo(19, 9);
                p.quadTo(20.5f, 9, 20.5f, 10.5f); p.lineTo(20.5f, 13.5f); p.quadTo(20.5f, 15, 19, 15);
                p.lineTo(11, 15); p.lineTo(11, 19.5f); p.close();
                f.setPathEffect(new android.graphics.CornerPathEffect(1.6f));
                c.drawPath(p, f);
                break;
            }
            case NEXT: p.moveTo(9, 5); p.lineTo(16, 12); p.lineTo(9, 19); c.drawPath(p, s); break;
            case PREV: p.moveTo(15, 5); p.lineTo(8, 12); p.lineTo(15, 19); c.drawPath(p, s); break;
            case HOME: {   // a Poké Ball in its own colors, outlined with the ink
                Paint red = new Paint(Paint.ANTI_ALIAS_FLAG);
                red.setColor(Ui.SHELL);
                c.drawArc(new RectF(3, 3, 21, 21), 180, 180, true, red);
                red.setColor(0xFFFFFFFF);
                c.drawArc(new RectF(3, 3, 21, 21), 0, 180, true, red);
                s.setStrokeWidth(2);
                c.drawCircle(12, 12, 9, s);
                c.drawLine(3, 12, 21, 12, s);
                c.drawCircle(12, 12, 3.4f, red);
                c.drawCircle(12, 12, 3.4f, s);
                c.drawCircle(12, 12, 1.3f, f);
                break;
            }
            case DEX: {   // the Pokédex: lens, lights and screen cut out of the body
                p.setFillType(Path.FillType.EVEN_ODD);
                p.addRoundRect(new RectF(3.5f, 2, 20.5f, 22), 3.2f, 3.2f, Path.Direction.CW);
                p.addCircle(8.6f, 7, 3, Path.Direction.CW);
                p.addCircle(14.2f, 5.6f, 1.1f, Path.Direction.CW);
                p.addCircle(17.4f, 5.6f, 1.1f, Path.Direction.CW);
                p.addRoundRect(new RectF(6.5f, 11.5f, 17.5f, 19), 1.6f, 1.6f, Path.Direction.CW);
                c.drawPath(p, f);
                c.drawCircle(8.6f, 7, 1.6f, f);
                c.drawRect(8.5f, 14.2f, 15.5f, 15.6f, f);
                c.drawRect(8.5f, 16.4f, 12.5f, 17.4f, f);
                break;
            }
            case BAG: {   // the bag: a strap, the body with its flap and buckle cut out
                s.setStrokeWidth(2.2f);
                Path strap = new Path();
                strap.moveTo(8.2f, 8); strap.cubicTo(8.2f, 2.6f, 15.8f, 2.6f, 15.8f, 8);
                c.drawPath(strap, s);
                p.setFillType(Path.FillType.EVEN_ODD);
                p.addRoundRect(new RectF(3, 7, 21, 21.5f), 4, 4, Path.Direction.CW);
                p.addRect(3, 12, 21, 13.3f, Path.Direction.CW);
                p.addRoundRect(new RectF(10, 10.6f, 14, 15), 1.2f, 1.2f, Path.Direction.CW);
                c.drawPath(p, f);
                c.drawRoundRect(new RectF(11.1f, 11.7f, 12.9f, 13.9f), 0.6f, 0.6f, f);
                break;
            }
            case GUIDE: {   // a book with a Poké Ball on the cover
                p.setFillType(Path.FillType.EVEN_ODD);
                p.addRoundRect(new RectF(4.5f, 2.5f, 19.5f, 21.5f), 2.4f, 2.4f, Path.Direction.CW);
                p.addCircle(12.6f, 11.4f, 4.6f, Path.Direction.CW);
                p.addRect(6.4f, 2.5f, 7.4f, 21.5f, Path.Direction.CW);
                c.drawPath(p, f);
                Path b = new Path();
                b.addArc(new RectF(9, 7.8f, 16.2f, 15), 180, 180); b.close();
                c.drawPath(b, f);
                s.setStrokeWidth(1.4f);
                c.drawCircle(12.6f, 11.4f, 3.6f, s);
                c.drawCircle(12.6f, 11.4f, 1.2f, f);
                break;
            }
            case MAP: {   // a folded map with a location pin cut out
                p.setFillType(Path.FillType.EVEN_ODD);
                p.moveTo(2.5f, 5.5f); p.lineTo(8.5f, 3.2f); p.lineTo(15.5f, 5.5f); p.lineTo(21.5f, 3.2f); p.lineTo(21.5f, 18.5f);
                p.lineTo(15.5f, 20.8f); p.lineTo(8.5f, 18.5f); p.lineTo(2.5f, 20.8f); p.close();
                Path pin = new Path();
                pin.moveTo(12, 18.6f); pin.cubicTo(8.2f, 14, 7.4f, 12.4f, 7.4f, 10.6f); pin.cubicTo(7.4f, 8, 9.4f, 6, 12, 6);
                pin.cubicTo(14.6f, 6, 16.6f, 8, 16.6f, 10.6f); pin.cubicTo(16.6f, 12.4f, 15.8f, 14, 12, 18.6f); pin.close();
                p.addPath(pin);
                c.drawPath(p, f);
                Path in = new Path();
                in.moveTo(12, 16.4f); in.cubicTo(9.6f, 13.4f, 8.9f, 12.2f, 8.9f, 10.7f); in.cubicTo(8.9f, 8.9f, 10.3f, 7.5f, 12, 7.5f);
                in.cubicTo(13.7f, 7.5f, 15.1f, 8.9f, 15.1f, 10.7f); in.cubicTo(15.1f, 12.2f, 14.4f, 13.4f, 12, 16.4f); in.close();
                in.addCircle(12, 10.7f, 1.4f, Path.Direction.CW);
                in.setFillType(Path.FillType.EVEN_ODD);
                c.drawPath(in, f);
                break;
            }
            case BATTLE: {   // a lightning bolt cut out of a starburst, like a super effective hit
                p.setFillType(Path.FillType.EVEN_ODD);
                for (int i = 0; i < 16; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 8;
                    float rr = i % 2 == 0 ? 10.5f : 7.6f;
                    float px = 12 + (float) Math.cos(a) * rr, py = 12 + (float) Math.sin(a) * rr;
                    if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
                }
                p.close();
                p.moveTo(13.4f, 4.6f); p.lineTo(7.6f, 13.2f); p.lineTo(11.4f, 13.2f); p.lineTo(10.2f, 19.4f); p.lineTo(16.4f, 10.4f);
                p.lineTo(12.6f, 10.4f); p.close();
                f.setPathEffect(new android.graphics.CornerPathEffect(0.8f));
                c.drawPath(p, f);
                break;
            }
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
