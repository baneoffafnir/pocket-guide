package app.pocketguide.ui.kit;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;
import app.pocketguide.data.Data;
import java.util.Locale;

/** A type badge in the type's color, with a dark rim like the type labels in the games. */
public final class TypeTag {
    private TypeTag() {}

    public static TextView of(Context c, String type, boolean small) {
        Data d = Data.get();
        int col = d.typeColor(type);
        TextView t = Ui.text(c, d.typeName(type).toUpperCase(Locale.ROOT), small ? 10 : 12, 0xFFFFFFFF, Ui.CONDENSED);
        t.setLetterSpacing(0.08f);
        t.setGravity(Gravity.CENTER);
        int p = Ui.dp(c, small ? 7 : 11);
        t.setPadding(p, Ui.dp(c, small ? 3 : 5), p, Ui.dp(c, small ? 4 : 6));
        GradientDrawable g = Ui.gradient(Ui.lighter(col, 0.15f), Ui.darker(col, 0.15f), GradientDrawable.Orientation.TOP_BOTTOM, Ui.dp(c, 6));
        g.setStroke(Ui.dp(c, 1.5f), Ui.darker(col, 0.5f));
        t.setBackground(g);
        t.setShadowLayer(Ui.dp(c, 1.5f), 0, Ui.dp(c, 1), 0x99000000);
        return t;
    }
}
