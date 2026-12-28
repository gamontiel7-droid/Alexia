package com.axel.alexia.estereo;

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
    private static volatile String mensaje = "";
    private static volatile long hora = 0;
    private static volatile boolean seguir;
    private static volatile boolean largo;
    private static void decir(String m) { largo = m.startsWith("No se instaló") || m.startsWith("Lista."); mensaje = m; hora = System.currentTimeMillis(); }
    /** Lo que se muestra en pantalla: se quita solo a los 15 segundos. */
    static String aviso() { return ocupado && !mensaje.isEmpty() || System.currentTimeMillis() - hora < (largo ? 180000 : 15000) ? mensaje : ""; }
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
    static String textoBoton(Context c) { return ocupado ? "Espera un momento…" : hay(c) ? "Actualizar a " + nombre : "Actualizar (tienes la " + version(c) + ")"; }
    static String novedades() { return cambios; }

    static void buscar(final Context c, final boolean avisar) {
        if (ocupado) return;
        ocupado = true;
        decir(avisar ? "Buscando…" : "");
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            try {
                JSONObject j = new JSONObject(datos("estereo.json"));
                String a = j.getString("archivo");
                if (!a.matches("[A-Za-z0-9._-]{1,60}\\.apk")) throw new IOException("archivo");
                nombre = j.getString("nombre");
                archivo = a;
                huella = j.getString("sha256");
                cambios = j.optString("cambios");
                nueva = j.getInt("codigo");
                Enlazado.p(app).edit().putLong("buscado", System.currentTimeMillis()).apply();
                decir(hay(app) ? "Hay una versión nueva" : avisar ? "Ya tienes la versión más nueva" : "");
            } catch (Exception e) { if (avisar) decir("No pude buscar. Revisa tu internet."); }
            ocupado = false;
            if (seguir) { seguir = false; if (hay(app)) H.post(new Runnable() { @Override public void run() { instalar(app); } }); }
        } }).start();
    }

    /** Un solo toque, aqui o en el telefono: busca y, si hay version nueva, la baja y pide instalarla. */
    static void todo(Context c) {
        if (ocupado) return;
        if (Build.VERSION.SDK_INT >= 26 && !c.getPackageManager().canRequestPackageInstalls()) {
            decir("Activa el permiso, regresa y toca Actualizar otra vez");
            try { c.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (RuntimeException e) { decir("Este estéreo no abrió ese permiso"); }
            return;
        }
        seguir = true;
        buscar(c, true);
    }

    /** El complemento chico que recuerda el tamaño de la pantalla dividida. */
    static void linea(final Context c) {
        if (ocupado) return;
        if (Build.VERSION.SDK_INT >= 26 && !c.getPackageManager().canRequestPackageInstalls()) { todo(c); return; }
        ocupado = true;
        decir("Descargando Alexia Línea…");
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            try {
                JSONObject j = new JSONObject(datos("linea.json"));
                ocupado = false;
                instalar(app, "com.axel.alexia.linea", "Linea.apk", j.getString("sha256"));
            } catch (Exception e) { ocupado = false; decir("No pude descargarla. Revisa tu internet e intenta otra vez."); }
        } }).start();
    }

    static void instalar(Context c) {
        if (ocupado || !hay(c)) return;
        // Segundo toque con la misma version: el instalador normal del estereo, que enseña si fallo y por que.
        otro = Enlazado.p(c).getInt("act_toque", 0) == nueva;
        Enlazado.p(c).edit().putInt("act_toque", nueva).apply();
        decir("Descargando la versión " + nombre + "…");
        instalar(c, c.getPackageName(), archivo, huella);
    }
    private static volatile boolean otro;
    private static boolean abrirNormal(Context c) {
        for (String a : new String[]{Intent.ACTION_INSTALL_PACKAGE, Intent.ACTION_VIEW}) try {
            c.startActivity(new Intent(a).setDataAndType(Paquete.LIGA, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (RuntimeException e) { /* se prueba la otra forma */ }
        return false;
    }
    private static void instalar(final Context c, final String paquete, final String archivo, final String huella) {
        ocupado = true;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            try {
                byte[] b = bajar(BASE + archivo, 30 << 20);
                StringBuilder s = new StringBuilder();
                for (byte x : MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x", x & 255));
                if (!s.toString().equalsIgnoreCase(huella)) { decir("La descarga no llegó completa. Intenta en 5 minutos."); ocupado = false; return; }
                final boolean mia = paquete.equals(app.getPackageName());
                if (mia) {
                    java.io.FileOutputStream g = new java.io.FileOutputStream(Paquete.archivo(app));
                    try { g.write(b); } finally { g.close(); }
                    if (otro) { ocupado = false; decir("Lista. Toca Instalar y espera a que termine."); H.post(new Runnable() { @Override public void run() { if (!abrirNormal(app)) decir("Este estéreo no abrió el instalador"); } }); return; }
                }
                PackageInstaller pi = app.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                p.setAppPackageName(paquete);
                p.setSize(b.length);
                if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                PackageInstaller.Session ses = pi.openSession(pi.createSession(p));
                try {
                    OutputStream o = ses.openWrite("alexia", 0, b.length);
                    o.write(b);
                    ses.fsync(o);
                    o.close();
                    int f = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    decir("Lista. Toca Instalar y espera un momento. Si no cambia la versión, toca Actualizar otra vez.");
                    ses.commit(PendingIntent.getBroadcast(app, 9, new Intent(app, Actualizador.class), f).getIntentSender());
                } finally { ses.close(); }
            } catch (Exception e) { decir("No pude descargarla. Revisa tu internet e intenta otra vez."); }
            ocupado = false;
        } }).start();
    }

    /** La pagina de descargas tarda hasta 5 minutos en enterarse de una version nueva; esta otra direccion lo sabe en seguida. */
    private static String datos(String cual) throws IOException {
        long t = System.currentTimeMillis(); // marca única cada vez: evita que GitHub devuelva una versión vieja en caché
        try { return new String(bajar("https://api.github.com/repos/gamontiel7-droid/Alexia/contents/" + cual + "?ref=main&t=" + t, 20000), "UTF-8"); }
        catch (IOException e) { return new String(bajar(BASE + cual + "?t=" + t, 20000), "UTF-8"); }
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
                catch (RuntimeException x) { decir("Android no abrió la instalación. Intenta otra vez."); }
            } });
        } else if (e == PackageInstaller.STATUS_FAILURE_ABORTED) decir("Cancelaste la actualización");
        else if (e == PackageInstaller.STATUS_SUCCESS && "com.axel.alexia.linea".equals(i.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME))) decir("Instalada. Toca otra vez “Recordar tamaño” para activarla.");
        else if (e != PackageInstaller.STATUS_SUCCESS) {
            String m = String.valueOf(i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            decir("No se instaló. Toca Actualizar otra vez. Detalle: " + e + " " + (m.length() > 80 ? m.substring(0, 80) : m));
        }
    }
}
