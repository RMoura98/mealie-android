package pt.ody.mealie;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Definições: the server address, re-linking the account (new token), signing out.
 * Reached by long-pressing the app icon (static shortcut) or App info → ⚙
 * (APPLICATION_PREFERENCES), since the app's own screen is the website.
 */
public class SettingsActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        float d = getResources().getDisplayMetrics().density;
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#F8FAFD"));
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(b.left, b.top, b.right, b.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * d);
        col.setPadding(pad, pad, pad, pad);
        scroll.addView(col);
        setContentView(scroll);

        col.addView(text("Definições", 28, Ui.ON_SURFACE, 0, (int) (24 * d)));

        col.addView(text("Servidor", 14, Ui.ON_VARIANT, 0, (int) (4 * d)));
        final EditText server = Ui.serverField(this);
        col.addView(server, matchWrap());
        Button save = Ui.button(this, "Guardar endereço", false);
        save.setOnClickListener(v -> {
            String origin = Mealie.normaliseServer(server.getText().toString());
            if (origin == null) { server.setError("Endereço inválido"); return; }
            boolean changed = !origin.equals(Mealie.base(this));
            Mealie.setServer(this, origin);
            if (changed) signOut(false);   // a token belongs to one server
            Toast.makeText(this, changed ? "Endereço guardado. Liga a conta outra vez." : "Endereço guardado.", Toast.LENGTH_SHORT).show();
        });
        col.addView(save, buttonParams(d, 12));

        col.addView(text("Conta", 14, Ui.ON_VARIANT, (int) (32 * d), (int) (4 * d)));
        col.addView(text(Mealie.token(this) != null ? "A app está ligada à tua conta." : "A app ainda não está ligada a uma conta.",
                16, Ui.ON_SURFACE, 0, 0));
        Button relink = Ui.button(this, "Voltar a ligar a conta", true);
        relink.setOnClickListener(v -> Ui.signIn(this, server));
        col.addView(relink, buttonParams(d, 12));
        Button out = Ui.button(this, "Terminar sessão", false);
        out.setOnClickListener(v -> {
            signOut(true);
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        });
        col.addView(out, buttonParams(d, 12));

        String version = "";
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
        col.addView(text("Mealie para Android " + version, 12, Ui.ON_VARIANT, (int) (40 * d), 0));
    }

    private void signOut(boolean toast) {
        Mealie.prefs(this).edit().remove("token").apply();
        CookieManager.getInstance().removeAllCookies(null);
        CookieManager.getInstance().flush();
        if (toast) Toast.makeText(this, "Sessão terminada.", Toast.LENGTH_SHORT).show();
    }

    private TextView text(String s, int sp, int color, int top, int bottom) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = top;
        lp.bottomMargin = bottom;
        t.setLayoutParams(lp);
        t.setGravity(Gravity.START);
        return t;
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static LinearLayout.LayoutParams buttonParams(float d, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (int) (48 * d));
        lp.topMargin = (int) (topDp * d);
        return lp;
    }
}
