package pt.ody.mealie;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * Mealie full-screen. Signed in with the stored API token (as the site's login cookie).
 * Without a token it shows a one-screen setup that opens the hand-off page in Chrome.
 */
public class MainActivity extends Activity {
    static final String EXTRA_RECIPE_ID = "recipe_id";
    private static final int FILE_REQ = 7;

    private FrameLayout root;
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#F8FAFD"));
        // targetSdk 35 is edge-to-edge: keep the page clear of the status and navigation bars.
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        handle(getIntent(), state);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent, null);
    }

    private void handle(Intent intent, Bundle state) {
        Uri data = intent.getData();
        if (data != null && "odymealie".equals(data.getScheme()) && "auth".equals(data.getHost())) {
            String server = Mealie.normaliseServer(data.getQueryParameter("server"));
            if (server != null) Mealie.setServer(this, server);
            String t = data.getQueryParameter("token");
            if (t != null && !t.isEmpty() && Mealie.base(this) != null) Mealie.setToken(this, t);
        }
        if (Mealie.token(this) == null || Mealie.base(this) == null) { showSetup(); return; }
        Mealie.applyCookie(this);
        if (web == null) showWeb(state);
        String recipeId = intent.getStringExtra(EXTRA_RECIPE_ID);
        if (recipeId != null) openRecipe(recipeId);
        else if (state == null && (data != null || web.getUrl() == null)) web.loadUrl(Mealie.base(this) + "/g/" + Mealie.GROUP);
    }

    /** The recipe's slug can change after import (it's renamed into Portuguese), so look it up by id. */
    private void openRecipe(String id) {
        new Thread(() -> {
            String url = Mealie.base(this) + "/g/" + Mealie.GROUP;
            try {
                JSONObject r = new JSONObject(Mealie.call(this, "GET", "/api/recipes/" + id, null, 20000));
                url = Mealie.base(this) + "/g/" + Mealie.GROUP + "/r/" + r.getString("slug");
            } catch (Exception ignored) {}
            final String u = url;
            runOnUiThread(() -> web.loadUrl(u));
        }).start();
    }

    private void showWeb(Bundle state) {
        root.removeAllViews();
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        // Recipe videos: the page starts the player after a tap on its poster, inside an iframe,
        // which WebView treats as no gesture; and TikTok's player needs its own (third-party) cookies.
        s.setMediaPlaybackRequiresUserGesture(false);
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        s.setUserAgentString(s.getUserAgentString() + " MealieAndroid/1.2");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (u.getHost() != null && u.getHost().equals(Mealie.host(MainActivity.this))) {
                    // Signing out on the site doesn't sign out the app: re-apply the token.
                    if (u.getPath() != null && u.getPath().startsWith("/login")) {
                        Mealie.applyCookie(MainActivity.this);
                        view.loadUrl(Mealie.base(MainActivity.this) + "/g/" + Mealie.GROUP);
                        return true;
                    }
                    return false;
                }
                // TikTok, the original recipe site, YouTube…: open outside the app.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (ActivityNotFoundException ignored) {}
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            private View fullscreen;
            private CustomViewCallback fullscreenDone;

            // Full-screen video (the player's ⛶ button): WebView only supports it if the app shows the view.
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (fullscreen != null) { callback.onCustomViewHidden(); return; }
                fullscreen = view;
                fullscreenDone = callback;
                view.setBackgroundColor(Color.BLACK);
                ((ViewGroup) getWindow().getDecorView()).addView(view,
                        new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                web.setVisibility(View.GONE);
            }

            @Override
            public void onHideCustomView() {
                if (fullscreen == null) return;
                ((ViewGroup) getWindow().getDecorView()).removeView(fullscreen);
                fullscreen = null;
                web.setVisibility(View.VISIBLE);
                if (fullscreenDone != null) fullscreenDone.onCustomViewHidden();
                fullscreenDone = null;
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                try {
                    startActivityForResult(p.createIntent(), FILE_REQ);
                } catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (state != null) web.restoreState(state);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == FILE_REQ && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCallback = null;
            return;
        }
        super.onActivityResult(req, res, data);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (web != null) web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    /** First run: logo, one line of explanation, one button that opens Chrome. */
    private void showSetup() {
        root.removeAllViews();
        web = null;
        float d = getResources().getDisplayMetrics().density;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding((int) (32 * d), 0, (int) (32 * d), 0);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_logo_fg);
        col.addView(logo, new LinearLayout.LayoutParams((int) (112 * d), (int) (112 * d)));

        TextView title = new TextView(this);
        title.setText("Mealie");
        title.setTextSize(28);
        title.setTextColor(Color.parseColor("#1F1F1F"));
        title.setGravity(Gravity.CENTER);
        col.addView(title);

        TextView text = new TextView(this);
        text.setText("Liga a app à tua conta uma vez: escreve o endereço do teu Mealie, abre-se o Chrome, entras com o Google e voltas aqui.");
        text.setTextSize(16);
        text.setTextColor(Color.parseColor("#444746"));
        text.setGravity(Gravity.CENTER);
        text.setLineSpacing(0, 1.2f);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.topMargin = (int) (12 * d);
        tl.bottomMargin = (int) (28 * d);
        col.addView(text, tl);

        final android.widget.EditText server = Ui.serverField(this);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.bottomMargin = (int) (20 * d);
        col.addView(server, sl);

        Button b = new Button(this);
        b.setText("Entrar com Google");
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(Color.WHITE);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#0B57D0"));
        bg.setCornerRadius(24 * d);
        b.setBackground(bg);
        b.setPadding((int) (28 * d), 0, (int) (28 * d), 0);
        b.setOnClickListener(v -> Ui.signIn(this, server));
        col.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (int) (48 * d)));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(col, lp);
        col.setVisibility(View.VISIBLE);
    }
}
