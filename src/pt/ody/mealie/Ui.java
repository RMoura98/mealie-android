package pt.ody.mealie;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;

/** Small shared pieces of the native screens (setup + Definições), in the site's Google style. */
final class Ui {
    static final int PRIMARY = Color.parseColor("#0B57D0");
    static final int TONAL = Color.parseColor("#C2E7FF");
    static final int ON_TONAL = Color.parseColor("#001D35");
    static final int ON_SURFACE = Color.parseColor("#1F1F1F");
    static final int ON_VARIANT = Color.parseColor("#444746");

    private Ui() {}

    static EditText serverField(Activity a) {
        EditText e = new EditText(a);
        e.setHint("Endereço do Mealie (ex.: mealie.exemplo.com)");
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        if (Mealie.base(a) != null) e.setText(Mealie.host(a));
        return e;
    }

    /** Validate + save the server, then open the sign-in hand-off page in the browser. */
    static void signIn(Activity a, EditText server) {
        String origin = Mealie.normaliseServer(server.getText().toString());
        if (origin == null) { server.setError("Endereço inválido"); return; }
        Mealie.setServer(a, origin);
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(origin + Mealie.LOGIN_PATH)));
        } catch (ActivityNotFoundException ignored) {}
    }

    static Button button(Activity a, String label, boolean filled) {
        float d = a.getResources().getDisplayMetrics().density;
        Button b = new Button(a);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(filled ? Color.WHITE : ON_TONAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(filled ? PRIMARY : TONAL);
        bg.setCornerRadius(24 * d);
        b.setBackground(bg);
        b.setPadding((int) (24 * d), 0, (int) (24 * d), 0);
        return b;
    }
}
