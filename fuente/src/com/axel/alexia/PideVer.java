package com.axel.alexia;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;

/** Solo pregunta con la ventana de Android si Alexia puede ver la pantalla. No tiene nada propio que mostrar. */
public final class PideVer extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) return;
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        try {
            // Se pide toda la pantalla: asi se puede cambiar de app sin volver a dar permiso.
            startActivityForResult(Build.VERSION.SDK_INT >= 34 ? m.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay()) : m.createScreenCaptureIntent(), 1);
        } catch (RuntimeException e) { finish(); }
    }
    @Override protected void onActivityResult(int c, int r, Intent d) {
        super.onActivityResult(c, r, d);
        if (r == RESULT_OK && d != null) startForegroundService(new Intent(this, Lente.class).putExtra("c", r).putExtra("d", d).putExtra("que", getIntent().getStringExtra("que")).putExtra("idioma", getIntent().getStringExtra("idioma")));
        else android.widget.Toast.makeText(this, "Sin ese permiso no puedo leer la pantalla", android.widget.Toast.LENGTH_LONG).show();
        finish();
        overridePendingTransition(0, 0);
    }
}
