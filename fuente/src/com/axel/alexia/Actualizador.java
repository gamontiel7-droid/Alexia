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
    // Nada se puede quedar pegado: cada trabajo tiene numero, y si no avanza en 40 segundos se suelta.
    private static volatile int trabajo = 0, van = -1;
    private static volatile long avance = 0;
    private static int empezar() { ocupado = true; van = -1; avance = System.currentTimeMillis(); return ++trabajo; }
    private static void acabar(int t) { if (t == trabajo) { ocupado = false; van = -1; } }
    private static void sigue(int t) throws IOException { if (t != trabajo) throw new IOException("cancelada"); avance = System.currentTimeMillis(); }
    static boolean pegado(boolean ocupado, long avance, long ya) { return ocupado && ya - avance > 40000; }
    private static boolean libre() { if (pegado(ocupado, avance, System.currentTimeMillis())) { trabajo++; ocupado = false; van = -1; mensaje = "El internet se cortó. Toca otra vez, o usa “Generar enlace para instalar”."; } return !ocupado; }
    static boolean bajando() { return ocupado && van >= 0; }
    static void cancelar() { trabajo++; ocupado = false; van = -1; mensaje = "Descarga detenida"; }
    private static final Handler H = new Handler(Looper.getMainLooper());

    static int actual(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return 0; }
    }
    static String version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }
    static boolean hay(Context c) { return nueva > actual(c); }
    static String textoBoton(Context c) { return !libre() ? van >= 0 ? "Descargando " + van + "%  ·  tocar para detener" : "Buscando…" : hay(c) ? "Actualizar a la versión " + nombre : "Buscar actualización"; }
    static String novedades() { return cambios; }

    static void buscar(final Context c, final boolean avisar) {
        if (!libre()) return;
        final int t = empezar();
        if (avisar) mensaje = "Buscando…";
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            try {
                leer(); juntar(actual(app));
                Datos.p(app).edit().putLong("buscado", System.currentTimeMillis()).apply();
                if (!hay(app)) { Paquete.archivo(app).delete(); revisado = ""; }
                mensaje = hay(app) ? "Hay una versión nueva" : avisar ? "Ya tienes la versión más nueva" : "";
            } catch (Throwable e) { if (avisar && t == trabajo) mensaje = "No pude buscar. Revisa tu internet."; }
            acabar(t);
        } }).start();
    }

    private static volatile org.json.JSONArray historia;
    /** Cada version trae completas a las anteriores: aqui se juntan las novedades de todas las que se salto. */
    private static void juntar(int tiene) { cambios = Novedades.juntas(historia, tiene, cambios); }
    static final class Novedades { static String juntas(org.json.JSONArray l, int tiene, String sola) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; l != null && i < l.length() && i < 12; i++) { JSONObject x = l.optJSONObject(i); if (x != null && x.optInt("codigo") > tiene) s.append(s.length() == 0 ? "" : "\n").append("• ").append(x.optString("nombre")).append(": ").append(x.optString("cambios")); }
        return s.length() == 0 ? sola : s.toString();
    } }
    private static void leer() throws Exception {
        JSONObject j = new JSONObject(datos("version.json"));
        String a = j.getString("archivo");
        if (!a.matches("[A-Za-z0-9._-]{1,60}\\.apk")) throw new IOException("archivo");
        nombre = j.getString("nombre");
        archivo = a;
        huella = j.getString("sha256");
        cambios = j.optString("cambios");
        historia = j.optJSONArray("historia");
        nueva = j.getInt("codigo");
    }

    /** Al abrir a Alexia, si hay version nueva y no esta ocupada, se actualiza y se vuelve a abrir. Una sola vez por version, por si algo falla. */
    static void sola(Context c) {
        if (enCamino()) return;
        if (Build.VERSION.SDK_INT < 31 || !libre() || !hay(c) || !Datos.p(c).getBoolean("act_sola", true) || Datos.p(c).getInt("act_probada", 0) >= nueva && (Datos.p(c).getInt("act_fallas", 0) != 1 || System.currentTimeMillis() - Datos.p(c).getLong("act_abrir", 0) < 90000) || !c.getPackageManager().canRequestPackageInstalls()) return;
        boolean segunda = Datos.p(c).getInt("act_probada", 0) >= nueva;
        Datos.p(c).edit().putInt("act_probada", nueva).putInt("act_fallas", segunda ? 2 : 0).putLong("act_abrir", System.currentTimeMillis()).commit();
        android.widget.Toast.makeText(c, "Me actualizo a la versión " + nombre + ". Regreso en unos segundos.", android.widget.Toast.LENGTH_LONG).show();
        instalar(c, !segunda); // si callada no pudo, la segunda vez pregunta como siempre
    }

    /** Ya se le dio a Android para instalar: mientras contesta no se empieza otra, porque cancelaria esta. */
    private static volatile long mandada = 0;
    private static boolean enCamino() { return mandada > 0 && System.currentTimeMillis() - mandada < 90000; }
    /** El primer toque instala como siempre; si no quedo, el segundo usa el instalador normal del telefono, que si dice que paso. */
    static void instalar(Context c) {
        if (System.currentTimeMillis() - Datos.p(c).getLong("buscado", 0) < 300000 && enlaceListo(c) && Datos.p(c).getInt("act_toque", 0) == nueva) { mensaje = "Lo intento con el instalador del teléfono. Toca Instalar."; abrirEnlace(c); return; }
        Datos.p(c).edit().putInt("act_toque", nueva).apply();
        instalar(c, false, false);
    }
    static void instalar(Context c, boolean callada) { instalar(c, callada, false); }
    /** Otro camino: baja el archivo, lo revisa y deja un enlace que abre el instalador del telefono, sin navegador. */
    static void enlace(Context c) { instalar(c, false, true); }
    private static volatile String revisado = "";
    static boolean enlaceListo(Context c) { return hay(c) && !revisado.isEmpty() && revisado.equals(huella) && Paquete.archivo(c).exists(); }
    static void abrirEnlace(Context c) {
        for (String a : new String[]{Intent.ACTION_INSTALL_PACKAGE, Intent.ACTION_VIEW}) try {
            c.startActivity(new Intent(a).setDataAndType(Paquete.LIGA, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        } catch (RuntimeException e) { /* se prueba la otra forma */ }
        mensaje = "Tu teléfono no abrió el instalador. Toca “Actualizar”.";
    }
    private static void fallo(Context c) { if (Datos.p(c).getInt("act_probada", 0) >= nueva && Datos.p(c).getInt("act_fallas", 0) == 0) Datos.p(c).edit().putInt("act_fallas", 1).commit(); }
    private static void instalar(final Context c, final boolean callada, final boolean soloEnlace) {
        if (!libre() || !hay(c)) return;
        final int t = empezar();
        van = 0;
        mensaje = "Descargando la versión " + nombre + "…";
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            java.io.File f0 = Paquete.archivo(app);
            try {
                leer(); // por si salio otra mas nueva desde que se busco
                sigue(t);
                bajar(archivo, f0, t);
                if (!huellaDe(f0).equalsIgnoreCase(huella)) { f0.delete(); mensaje = "La descarga no llegó completa. Toca otra vez."; fallo(app); acabar(t); return; }
                sigue(t);
                revisado = huella;
                if (soloEnlace) { mensaje = "Lista. Toca el enlace amarillo para instalar."; acabar(t); return; }
                mensaje = "Descargada. Instalando…";
                PackageInstaller pi = app.getPackageManager().getPackageInstaller();
                for (PackageInstaller.SessionInfo v : pi.getMySessions()) try { pi.abandonSession(v.getSessionId()); } catch (RuntimeException e) { /* ya no estaba */ } // intentos viejos que se quedaron a medias
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                p.setAppPackageName(app.getPackageName());
                p.setSize(f0.length());
                if (callada && Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                PackageInstaller.Session ses = pi.openSession(pi.createSession(p));
                try {
                    OutputStream o = ses.openWrite("alexia", 0, f0.length());
                    InputStream in = new java.io.FileInputStream(f0);
                    try { byte[] x = new byte[65536]; int n; while ((n = in.read(x)) > 0) o.write(x, 0, n); } finally { in.close(); }
                    ses.fsync(o);
                    o.close();
                    int f = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    mensaje = "Lista. Toca Instalar cuando Android te pregunte y espera un momento. Si no cambia la versión, toca Actualizar otra vez.";
                    mandada = System.currentTimeMillis();
                    ses.commit(PendingIntent.getBroadcast(app, 9, new Intent(app, Actualizador.class), f).getIntentSender());
                } finally { ses.close(); }
            } catch (Throwable e) {
                if (t != trabajo) return; // la detuvo el, o ya se solto
                long libre = app.getFilesDir().getUsableSpace() >> 20;
                fallo(app);
                mensaje = e instanceof java.net.UnknownHostException || e instanceof java.net.SocketException || e instanceof java.net.SocketTimeoutException ? "El internet falló a media descarga. Toca otra vez: sigue donde se quedó." : libre < 200 ? "Le queda poco espacio a este teléfono (" + libre + " MB). Borra algo e intenta otra vez." : "No pude instalarla. Mándale foto a Claude: " + e.getClass().getSimpleName() + " " + (e.getMessage() == null ? "" : e.getMessage().length() > 90 ? e.getMessage().substring(0, 90) : e.getMessage());
            }
            acabar(t);
        } }).start();
    }

    /** La pagina de descargas tarda hasta 5 minutos en enterarse de una version nueva; esta otra direccion lo sabe en seguida. */
    private static String datos(String cual) throws IOException {
        long t = System.currentTimeMillis(); // marca única cada vez: evita que GitHub devuelva una versión vieja en caché
        try { return new String(bajar("https://api.github.com/repos/gamontiel7-droid/Alexia/contents/" + cual + "?ref=main&t=" + t, 20000), "UTF-8"); }
        catch (IOException e) { return new String(bajar(BASE + cual + "?t=" + t, 20000), "UTF-8"); }
    }
    /** Baja a un archivo; si se corta, sigue desde donde iba. */
    private static void bajar(String archivo, java.io.File f, int t) throws Exception {
        java.io.File de = new java.io.File(f.getPath() + ".de");
        String antes = "";
        if (de.exists()) try { java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(de)); antes = String.valueOf(r.readLine()); r.close(); } catch (IOException e) { antes = ""; }
        if (!antes.equals(huella)) { f.delete(); java.io.FileWriter w = new java.io.FileWriter(de); w.write(huella); w.close(); }
        IOException mal = null;
        for (int v = 1; v <= 6; v++) {
            sigue(t);
            long hay = f.exists() ? f.length() : 0;
            HttpURLConnection c = (HttpURLConnection) new URL(BASE + (v > 4 ? "Alexia.apk" : archivo)).openConnection();
            try {
                c.setConnectTimeout(12000); c.setReadTimeout(15000); c.setUseCaches(false);
                c.setRequestProperty("Accept-Encoding", "identity");
                if (hay > 0) c.setRequestProperty("Range", "bytes=" + hay + "-");
                int cod = c.getResponseCode();
                if (cod == 416) { if (huellaDe(f).equalsIgnoreCase(huella)) return; f.delete(); continue; }
                if (cod != 200 && cod != 206) throw new IOException("codigo " + cod);
                if (cod == 200) hay = 0; // no sabe seguir: desde el principio
                long largo = c.getContentLength() < 0 ? -1 : hay + c.getContentLength(), l = hay;
                java.io.FileOutputStream o = new java.io.FileOutputStream(f, cod == 206);
                InputStream in = c.getInputStream();
                try { byte[] x = new byte[32768]; int n; while ((n = in.read(x)) > 0) { sigue(t); o.write(x, 0, n); l += n; if (l > 60 << 20) throw new IOException("grande"); if (largo > 0) van = (int) Math.min(99, l * 100 / largo); } } finally { o.close(); in.close(); }
                if (largo < 0 || l >= largo) return;
            } catch (IOException e) { mal = e; if (t != trabajo) throw e; }
            finally { c.disconnect(); }
            Thread.sleep(1500);
        }
        throw mal == null ? new IOException("no termino") : mal;
    }
    private static String huellaDe(java.io.File f) throws Exception {
        MessageDigest m = MessageDigest.getInstance("SHA-256");
        InputStream in = new java.io.FileInputStream(f);
        try { byte[] x = new byte[65536]; int n; while ((n = in.read(x)) > 0) m.update(x, 0, n); } finally { in.close(); }
        StringBuilder s = new StringBuilder();
        for (byte x : m.digest()) s.append(String.format("%02x", x & 255));
        return s.toString();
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
            mandada = 0;
            fallo(c.getApplicationContext());
            String m = String.valueOf(i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            mensaje = (e == PackageInstaller.STATUS_FAILURE_ABORTED ? "Se canceló la instalación" : "No se instaló") + ". Toca Actualizar otra vez, o el enlace amarillo.\nDetalle: " + e + " " + (m.length() > 120 ? m.substring(0, 120) : m);
            if (e != PackageInstaller.STATUS_FAILURE_ABORTED && Pantalla.visible && enlaceListo(c)) H.post(new Runnable() { @Override public void run() { abrirEnlace(c.getApplicationContext()); } }); // por el otro camino
        }
    }
}
