package com.axel.alexia;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** Busca la version nueva en el GitHub de Axel, revisa que el archivo este completo y pide instalarla. */
public final class Actualizador extends BroadcastReceiver {
    static final String BASE = "https://raw.githubusercontent.com/gamontiel7-droid/Alexia/main/";
    static volatile String mensaje = "";
    static volatile int nueva = 0;
    private static volatile String nombre = "", archivo = "", huella = "", cambios = "";
    private static volatile boolean ocupado;
    private static final Handler H = new Handler(Looper.getMainLooper());

    static int actual(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return 0; }
    }
    static String version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }
    static boolean hay(Context c) { return nueva > actual(c); }
    static String textoBoton(Context c) { return ocupado ? "Espera un momento…" : hay(c) ? "Actualizar a la versión " + nombre : "Buscar actualización"; }
    static String novedades() { return cambios; }

    static void buscar(final Context c, final boolean avisar) {
        if (ocupado) return;
        ocupado = true;
        if (avisar) mensaje = "Buscando…";
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            try {
                leer();
                Datos.p(app).edit().putLong("buscado", System.currentTimeMillis()).apply();
                mensaje = hay(app) ? "Hay una versión nueva" : avisar ? "Ya tienes la versión más nueva" : "";
            } catch (Exception e) { if (avisar) mensaje = "No pude buscar. Revisa tu internet."; }
            ocupado = false;
        } }).start();
    }

    private static void leer() throws Exception {
        JSONObject j = new JSONObject(datos("version.json"));
        String a = j.getString("archivo");
        if (!a.matches("[A-Za-z0-9._-]{1,60}\\.apk")) throw new IOException("archivo");
        nombre = j.getString("nombre");
        archivo = a;
        huella = j.getString("sha256");
        cambios = j.optString("cambios");
        nueva = j.getInt("codigo");
    }

    /** Al abrir a Alexia, si hay version nueva y no esta ocupada, se actualiza y se vuelve a abrir. Una sola vez por version, por si algo falla. */
    static void sola(Context c) {
        if (Build.VERSION.SDK_INT < 31 || ocupado || !hay(c) || !Datos.p(c).getBoolean("act_sola", true) || Datos.p(c).getInt("act_probada", 0) >= nueva && (Datos.p(c).getInt("act_fallas", 0) != 1 || System.currentTimeMillis() - Datos.p(c).getLong("act_abrir", 0) < 90000) || !c.getPackageManager().canRequestPackageInstalls()) return;
        boolean segunda = Datos.p(c).getInt("act_probada", 0) >= nueva;
        Datos.p(c).edit().putInt("act_probada", nueva).putInt("act_fallas", segunda ? 2 : 0).putLong("act_abrir", System.currentTimeMillis()).commit();
        android.widget.Toast.makeText(c, "Me actualizo a la versión " + nombre + ". Regreso en unos segundos.", android.widget.Toast.LENGTH_LONG).show();
        instalar(c, !segunda); // si callada no pudo, la segunda vez pregunta como siempre
    }

    static void instalar(Context c) { instalar(c, false); }
    private static void fallo(Context c) { if (Datos.p(c).getInt("act_probada", 0) >= nueva && Datos.p(c).getInt("act_fallas", 0) == 0) Datos.p(c).edit().putInt("act_fallas", 1).commit(); }
    /** Por si Android de este telefono no deja: el archivo directo, para bajarlo con Chrome. */
    static String liga() { return BASE + (archivo.isEmpty() ? "Alexia.apk" : archivo); }
    static void instalar(final Context c, final boolean callada) {
        if (ocupado || !hay(c)) return;
        ocupado = true;
        mensaje = "Descargando la versión " + nombre + "…";
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            try {
                leer(); // por si salio otra mas nueva desde que se busco
                byte[] b = null;
                for (int v = 1; b == null; v++) try { b = bajar(BASE + (v == 3 ? "Alexia.apk" : archivo), 30 << 20); } catch (IOException e) { if (v == 3) throw e; Thread.sleep(2000); }
                StringBuilder s = new StringBuilder();
                for (byte x : MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x", x & 255));
                if (!s.toString().equalsIgnoreCase(huella)) { mensaje = "La descarga no llegó completa. Intenta en 5 minutos."; fallo(app); ocupado = false; return; }
                PackageInstaller pi = app.getPackageManager().getPackageInstaller();
                for (PackageInstaller.SessionInfo v : pi.getMySessions()) try { pi.abandonSession(v.getSessionId()); } catch (RuntimeException e) { /* ya no estaba */ } // intentos viejos que se quedaron a medias
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                p.setAppPackageName(app.getPackageName());
                p.setSize(b.length);
                if (callada && Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                PackageInstaller.Session ses = pi.openSession(pi.createSession(p));
                try {
                    OutputStream o = ses.openWrite("alexia", 0, b.length);
                    o.write(b);
                    ses.fsync(o);
                    o.close();
                    int f = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    mensaje = "Lista. Toca Instalar cuando Android te pregunte.";
                    ses.commit(PendingIntent.getBroadcast(app, 9, new Intent(app, Actualizador.class), f).getIntentSender());
                } finally { ses.close(); }
            } catch (Exception e) {
                long libre = app.getFilesDir().getUsableSpace() >> 20;
                fallo(app);
                mensaje = libre < 200 ? "Le queda poco espacio a este teléfono (" + libre + " MB). Borra algo e intenta otra vez." : "No pude instalarla. Mándale foto a Claude: " + e.getClass().getSimpleName() + " " + (e.getMessage() == null ? "" : e.getMessage().length() > 90 ? e.getMessage().substring(0, 90) : e.getMessage());
            }
            ocupado = false;
        } }).start();
    }

    /** La pagina de descargas tarda hasta 5 minutos en enterarse de una version nueva; esta otra direccion lo sabe en seguida. */
    private static String datos(String cual) throws IOException {
        try { return new String(bajar("https://api.github.com/repos/gamontiel7-droid/Alexia/contents/" + cual + "?ref=main", 20000), "UTF-8"); }
        catch (IOException e) { return new String(bajar(BASE + cual + "?t=" + System.currentTimeMillis() / 60000, 20000), "UTF-8"); }
    }
    private static byte[] bajar(String u, int max) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setConnectTimeout(10000);
            c.setReadTimeout(30000);
            c.setUseCaches(false);
            if (u.startsWith("https://api.")) c.setRequestProperty("Accept", "application/vnd.github.raw+json");
            if (c.getResponseCode() != 200) throw new IOException("codigo " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] x = new byte[16384];
            int n;
            while ((n = in.read(x)) > 0) { b.write(x, 0, n); if (b.size() > max) throw new IOException("grande"); }
            return b.toByteArray();
        } finally { c.disconnect(); }
    }

    @Override public void onReceive(final Context c, Intent i) {
        int e = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (e == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            final Intent q = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (q == null) return;
            H.post(new Runnable() { @Override public void run() {
                try { c.getApplicationContext().startActivity(q.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
                catch (RuntimeException x) { mensaje = "Android no abrió la instalación. Intenta otra vez."; }
            } });
        } else if (e != PackageInstaller.STATUS_SUCCESS) {
            fallo(c.getApplicationContext());
            String m = String.valueOf(i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            mensaje = (e == PackageInstaller.STATUS_FAILURE_ABORTED ? "Se canceló la instalación" : "No se instaló") + ". Toca Actualizar otra vez, o “Descargar con Chrome”.\nDetalle: " + e + " " + (m.length() > 120 ? m.substring(0, 120) : m);
        }
    }
}
