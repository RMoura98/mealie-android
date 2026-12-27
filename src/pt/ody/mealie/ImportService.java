package pt.ody.mealie;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Imports shared links in the background, one at a time: "A importar receita…" while it runs
 * (TikTok imports take ~30 s: download, transcription, Claude), then "Receita importada" with
 * the recipe's name; tapping it opens the recipe. mealie-chef then translates it on the server.
 */
public class ImportService extends Service {
    static final String EXTRA_URL = "url";
    private static final String CH_PROGRESS = "import_progress";
    private static final String CH_DONE = "import_done";
    private static final int FG_ID = 1;
    private static final AtomicInteger NEXT_ID = new AtomicInteger(100);

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicInteger pending = new AtomicInteger();
    private NotificationManager nm;

    @Override
    public void onCreate() {
        super.onCreate();
        nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH_PROGRESS, "A importar", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(CH_DONE, "Receitas importadas", NotificationManager.IMPORTANCE_DEFAULT));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(FG_ID, progress(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        final String url = intent == null ? null : intent.getStringExtra(EXTRA_URL);
        if (url == null) { maybeStop(); return START_NOT_STICKY; }
        pending.incrementAndGet();
        worker.execute(() -> {
            try {
                importUrl(url);
            } finally {
                pending.decrementAndGet();
                maybeStop();
            }
        });
        return START_NOT_STICKY;
    }

    private void importUrl(String url) {
        try {
            JSONObject body = new JSONObject().put("url", url).put("includeTags", true);
            String slug = new JSONObject("{\"s\":" + Mealie.call(this, "POST", "/api/recipes/create/url", body, 300000) + "}").getString("s");
            JSONObject r = new JSONObject(Mealie.call(this, "GET", "/api/recipes/" + slug, null, 20000));
            done("Receita importada", r.optString("name", slug), r.optString("id", null));
        } catch (SecurityException e) {
            done("Não foi possível importar", e.getMessage() + ". Abre a app para voltar a ligar.", null);
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.toString() : e.getMessage();
            if (msg.length() > 160) msg = msg.substring(0, 160) + "…";
            done("Não foi possível importar", msg, null);
        }
    }

    private Notification progress() {
        return new Notification.Builder(this, CH_PROGRESS)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("A importar receita…")
                .setContentText("Pode demorar meio minuto para vídeos.")
                .setProgress(0, 0, true)
                .setOngoing(true)
                .build();
    }

    private void done(String title, String text, String recipeId) {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (recipeId != null) open.putExtra(MainActivity.EXTRA_RECIPE_ID, recipeId);
        int id = NEXT_ID.incrementAndGet();
        PendingIntent pi = PendingIntent.getActivity(this, id, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(id, new Notification.Builder(this, CH_DONE)
                .setSmallIcon(recipeId != null ? android.R.drawable.stat_sys_download_done : android.R.drawable.stat_notify_error)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build());
    }

    private void maybeStop() {
        if (pending.get() <= 0) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }
}
