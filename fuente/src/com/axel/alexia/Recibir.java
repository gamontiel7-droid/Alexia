package com.axel.alexia;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Recibe una direccion compartida (Waze, Maps o un archivo de Bluetooth) y la abre o la manda al otro telefono. */
public final class Recibir extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final Intent i = getIntent();
        final Context app = getApplicationContext();
        final Handler h = new Handler(Looper.getMainLooper());
        Toast.makeText(this, "Leyendo la dirección…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() { @Override public void run() {
            String d = null, falla = null;
            try {
                d = Destino.waze(texto(i));
                if (d != null && d.startsWith("RESOLVER:")) d = resolver(d.substring(9));
            } catch (Exception e) { falla = "No pude leer la dirección"; }
            final String destino = d;
            String a = Datos.p(app).getString("mandar_a", "");
            final boolean mandar = destino != null && !a.isEmpty() && !Intent.ACTION_VIEW.equals(i.getAction());
            if (destino == null) { if (falla == null) falla = "No encontré una dirección ahí"; }
            else if (mandar) falla = Enlace.mandar(app, a, destino);
            final String f = falla;
            h.post(new Runnable() { @Override public void run() {
                if (f != null) Toast.makeText(app, f, Toast.LENGTH_LONG).show();
                else if (mandar) Toast.makeText(app, "Dirección enviada al otro teléfono", Toast.LENGTH_LONG).show();
                else try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(destino)).setPackage(Voz.WAZE)); }
                catch (RuntimeException e) { Toast.makeText(app, "No pude abrir Waze", Toast.LENGTH_LONG).show(); }
                finish();
            } });
        } }).start();
    }

    private String texto(Intent i) throws Exception {
        Uri u = i.getData();
        if (u != null && "geo".equals(u.getScheme())) return u.toString();
        CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (t != null && t.length() > 0) return t.toString();
        if (u == null) u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u == null || !"content".equals(u.getScheme()) || (getPackageName() + "").equals(u.getAuthority())) return null;
        InputStream in = getContentResolver().openInputStream(u);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] x = new byte[4096];
        int n;
        while ((n = in.read(x)) > 0 && b.size() < 60000) b.write(x, 0, n);
        in.close();
        return b.toString("UTF-8");
    }

    /** Sigue el enlace corto de Google Maps, sin salir de Google. */
    private static String resolver(String u) throws Exception {
        for (int k = 0; k < 5; k++) {
            URL x = new URL(u.replaceFirst("(?i)^http://", "https://"));
            if (!x.getHost().toLowerCase().matches("(.+\\.)?(goo\\.gl|google\\.com|google\\.com\\.mx)")) return null;
            HttpURLConnection c = (HttpURLConnection) x.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            String l = c.getHeaderField("Location");
            c.disconnect();
            if (l == null) return null;
            u = new URL(x, l).toString();
            String d = Destino.waze(u);
            if (d != null && !d.startsWith("RESOLVER:")) return d;
        }
        return null;
    }
}
