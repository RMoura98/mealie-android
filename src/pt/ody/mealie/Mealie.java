package pt.ody.mealie;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.CookieManager;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Shared bits: the server (entered once on first launch, or sent back by the sign-in hand-off
 * page; never built in), the stored API token, and a tiny HTTP client.
 */
final class Mealie {
    static final String LOGIN_PATH = "/theme/app-login.html";
    static final String GROUP = "home";

    private Mealie() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("mealie", Context.MODE_PRIVATE);
    }

    /** "https://host", or null before setup. */
    static String base(Context c) {
        return prefs(c).getString("server", null);
    }

    static String host(Context c) {
        String b = base(c);
        return b == null ? null : android.net.Uri.parse(b).getHost();
    }

    /** Accepts "mealie.example.com", "https://mealie.example.com/…"; returns the https origin or null. */
    static String normaliseServer(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (s.isEmpty()) return null;
        if (!s.contains("://")) s = "https://" + s;
        android.net.Uri u = android.net.Uri.parse(s);
        if (u.getHost() == null || !"https".equals(u.getScheme())) return null;
        return "https://" + u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "");
    }

    static void setServer(Context c, String origin) {
        prefs(c).edit().putString("server", origin).apply();
    }

    static String token(Context c) {
        return prefs(c).getString("token", null);
    }

    static void setToken(Context c, String token) {
        prefs(c).edit().putString("token", token).apply();
        applyCookie(c);
    }

    /** The site accepts the API token as its normal login cookie, so the WebView is signed in. */
    static void applyCookie(Context c) {
        String token = token(c), base = base(c);
        if (token == null || base == null) return;
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setCookie(base, "mealie.access_token=" + token
                + "; Path=/; Secure; SameSite=Lax; Max-Age=31536000");
        cm.flush();
    }

    /** Minimal JSON-over-HTTPS call with the token. Returns the body; throws on non-2xx. */
    static String call(Context c, String method, String path, JSONObject body, int timeoutMs) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(base(c) + path).openConnection();
        con.setRequestMethod(method);
        con.setConnectTimeout(20000);
        con.setReadTimeout(timeoutMs);
        con.setRequestProperty("Authorization", "Bearer " + token(c));
        con.setRequestProperty("Accept", "application/json");
        con.setRequestProperty("User-Agent", "MealieAndroid/1.2 (pt.ody.mealie)");
        if (body != null) {
            con.setDoOutput(true);
            con.setRequestProperty("Content-Type", "application/json");
            OutputStream os = con.getOutputStream();
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            os.close();
        }
        int code = con.getResponseCode();
        InputStream is = code >= 400 ? con.getErrorStream() : con.getInputStream();
        String text = read(is);
        con.disconnect();
        if (code == 401 || code == 403) throw new SecurityException("A app perdeu a ligação à conta (HTTP " + code + ")");
        if (code >= 400) throw new Exception("HTTP " + code + ": " + text);
        return text;
    }

    static String read(InputStream is) throws Exception {
        if (is == null) return "";
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        return new String(bo.toByteArray(), StandardCharsets.UTF_8);
    }

    /** First http(s) URL in shared text ("Olha esta receita! https://vm.tiktok.com/…"). */
    static String firstUrl(String text) {
        if (text == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("https?://\\S+").matcher(text);
        if (!m.find()) return null;
        return m.group().replaceAll("[)\\]}>,.;!?\"']+$", "");
    }
}
