package pt.ody.mealie;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** "Mealie" in the share menu: hand the link to ImportService and close straight away. */
public class ShareActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent in = getIntent();
        String text = in.getStringExtra(Intent.EXTRA_TEXT);
        String url = Mealie.firstUrl(text);
        if (url == null) {
            Toast.makeText(this, "Não encontrei um link para importar.", Toast.LENGTH_LONG).show();
        } else if (Mealie.token(this) == null) {
            Toast.makeText(this, "Liga primeiro a app à tua conta.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, MainActivity.class));
        } else {
            Intent svc = new Intent(this, ImportService.class).putExtra(ImportService.EXTRA_URL, url);
            startForegroundService(svc);
            Toast.makeText(this, "A importar receita…", Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
