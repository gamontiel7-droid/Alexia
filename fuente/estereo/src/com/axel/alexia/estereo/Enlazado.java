package com.axel.alexia.estereo;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.DhcpInfo;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;

import org.json.JSONObject;

import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Mantiene la conexion con el telefono y abre aqui los mapas y apps que pidas, aunque se este viendo otra app. */
public final class Enlazado extends Service {
    static final int BUSCANDO = 0, ELEGIR = 1, PERMISO = 2, LISTO = 3, NADA = 4;
    static volatile Enlazado actual;
    volatile int fase = BUSCANDO;
    volatile String estado = "", cancion = "", texto = "", numero = "", nombre = "", aviso = "";
    volatile boolean oyendo, dj, remix, sinSenal, musicaAqui;
    volatile int modo = 0;
    private long hazn = 0;
    volatile List<Red.Telefono> telefonos = new ArrayList<Red.Telefono>();
    private volatile String direccion = "", llave = "", id = "";
    private volatile int vuelta = 0;
    private String abierto = "";
    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService ordenes = Executors.newSingleThreadExecutor();

    static SharedPreferences p(Context c) { return c.getSharedPreferences("estereo", MODE_PRIVATE); }
    static void encender(Context c) {
        Intent i = new Intent(c, Enlazado.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int n) {
        startForeground(1, nota());
        if (actual == null) { actual = this; conectar(p(this).getString("siempre", "")); h.post(cuidar); }
        return START_STICKY;
    }
    @Override public void onDestroy() { vuelta++; actual = null; h.removeCallbacksAndMessages(null); bolita(false); ordenes.shutdownNow(); super.onDestroy(); }

    private Notification nota() {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("activa", "Conexión con el teléfono", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "activa");
        } else b = new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_nota).setContentTitle("Alexia Estéreo").setContentText("Conectada con tu teléfono").setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Principal.class), Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0)).build();
    }

    /** Busca telefonos. Con un preferido, se conecta directo a ese; vacio, muestra los que haya. */
    void conectar(final String preferido) {
        final int mia = ++vuelta;
        fase = BUSCANDO;
        sinSenal = false;
        new Thread(new Runnable() { @Override public void run() { trabajar(mia, preferido); } }, "enlace").start();
    }

    private void trabajar(int mia, String preferido) {
        Map<String, Red.Telefono> l = new LinkedHashMap<String, Red.Telefono>();
        for (int i = 0; i < 4 && l.isEmpty() && mia == vuelta; i++) l = Red.buscar(avisos(), directas(), 1800, 8788);
        if (mia != vuelta) return;
        telefonos = new ArrayList<Red.Telefono>(l.values());
        if (l.isEmpty()) { fase = NADA; esperar(mia, preferido); return; }
        Red.Telefono t = preferido.equals("?") ? null : elActivo(l, preferido);
        if (t == null) t = l.get(preferido);
        if (t == null && l.size() == 1 && !preferido.equals("?")) t = telefonos.get(0);
        if (t == null) { fase = ELEGIR; return; }
        usar(mia, t);
    }

    /** Sin telefono a la vista: vuelve a buscar solo cada rato. */
    private void esperar(int mia, String preferido) {
        try { Thread.sleep(8000); } catch (InterruptedException e) { return; }
        if (mia == vuelta) trabajar(mia, preferido);
    }

    private long otroIntento = 0;
    /** De los telefonos ya permitidos, el que tiene a Alexia activa; si hay varios, el preferido. null: ninguno. */
    private Red.Telefono elActivo(Map<String, Red.Telefono> l, String preferido) {
        Red.Telefono r = null;
        for (Red.Telefono t : l.values()) {
            String k = p(this).getString("llave_" + t.id, "");
            if (k.isEmpty() || r != null && !t.id.equals(preferido)) continue;
            try {
                Red.Resultado x = Red.pedir("GET", t.direccion, "/estado", k);
                if (x.codigo == 200 && new JSONObject(x.cuerpo).optBoolean("activa", true)) r = t;
            } catch (Exception e) { /* ese no contesta */ }
        }
        return r;
    }

    void elegir(final Red.Telefono t) {
        final int mia = ++vuelta;
        new Thread(new Runnable() { @Override public void run() { usar(mia, t); } }, "enlace").start();
    }

    private void usar(int mia, Red.Telefono t) {
        nombre = t.nombre; direccion = t.direccion; id = t.id;
        llave = p(this).getString("llave_" + t.id, "");
        int rechazos = 0, cortes = 0;
        while (mia == vuelta) {
            try {
                if (llave.isEmpty()) { if (!pedirPermiso(mia, t)) return; }
                Red.Resultado r = Red.pedir("GET", direccion, "/estado?app=2", llave);
                if (mia != vuelta) return;
                if (r.codigo == 401) { if (++rechazos >= 2) { llave = ""; p(this).edit().remove("llave_" + t.id).apply(); } continue; }
                if (r.codigo != 200) throw new java.io.IOException("codigo");
                rechazos = 0; cortes = 0; sinSenal = false; fase = LISTO;
                p(this).edit().putString("siempre", t.id).putString("ultima", direccion).apply();
                JSONObject j = new JSONObject(r.cuerpo);
                leer(j);
                p(this).edit().putString("dir_" + t.id, direccion).apply();
                // Este telefono quedo en pausa: el estereo se pasa solo al que este activo.
                if (!j.optBoolean("activa", true) && android.os.SystemClock.elapsedRealtime() > otroIntento) {
                    otroIntento = android.os.SystemClock.elapsedRealtime() + 3000;
                    Red.Telefono x = elActivo(Red.buscar(avisos(), directas(), 900, 8788), "");
                    if (mia != vuelta) return;
                    if (x != null && !x.id.equals(t.id)) { t = x; nombre = t.nombre; direccion = t.direccion; id = t.id; llave = p(this).getString("llave_" + t.id, ""); hazn = 0; abierto = ""; continue; }
                }
                Thread.sleep(oyendo || modo != 0 ? 600 : 1000);
            } catch (InterruptedException e) { return; }
            catch (Exception e) {
                sinSenal = true;
                if (++cortes >= 4) { if (mia == vuelta) { fase = BUSCANDO; trabajar(mia, t.id); } return; }
                try { Thread.sleep(1500); } catch (InterruptedException x) { return; }
            }
        }
    }

    private boolean pedirPermiso(int mia, Red.Telefono t) throws Exception {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 255));
        numero = Red.numero(s.toString());
        fase = PERMISO;
        for (int i = 0; i < 90 && mia == vuelta; i++) {
            String k = Red.emparejar(t.direccion, s.toString(), "Estéreo");
            if (k != null) {
                if (!k.matches("[0-9a-f]{32}")) { aviso = "El teléfono no dio permiso"; break; }
                llave = k;
                p(this).edit().putString("llave_" + t.id, k).apply();
                return true;
            }
            Thread.sleep(1200);
        }
        if (mia == vuelta) fase = ELEGIR;
        return false;
    }

    private void leer(JSONObject j) {
        estado = j.optString("estado"); cancion = j.optString("cancion"); texto = j.optString("texto");
        oyendo = j.optBoolean("oyendo"); dj = j.optBoolean("dj"); remix = j.optBoolean("remix");
        modo = j.optInt("modo", oyendo ? 1 : 0);
        musicaAqui = j.optBoolean("musica_aqui");
        // "haz" trae un numero: cada orden se cumple una sola vez.
        final String z = j.optString("haz");
        long n = j.optLong("hazn", 0);
        if (n != 0 && n != hazn) { hazn = n; if (!z.isEmpty()) h.post(new Runnable() { @Override public void run() { hacer(z); } }); }
        final String d = j.optString("destino");
        if (d.isEmpty()) { abierto = ""; return; }
        if (d.equals(abierto) || Mapas.leer(d) == null) return;
        abierto = d;
        h.post(new Runnable() { @Override public void run() { navegar(d); } });
        orden("visto");
    }

    /** Solo estas cosas puede pedir el telefono. */
    void hacer(String z) {
        if (z.equals("waze")) abrir(Mapas.WAZE, "Waze");
        else if (z.equals("maps")) abrir(Mapas.MAPS, "Google Maps");
        else if (z.equals("spotify")) abrir(Mapas.SPOTIFY, "Spotify");
        else if (z.equals("menu")) menu();
        else if (z.equals("actualiza")) { menu(); h.postDelayed(new Runnable() { @Override public void run() { Actualizador.todo(Principal.visible && Principal.esta != null ? Principal.esta : Enlazado.this); } }, 1500); }
        else if (z.equals("sube") || z.equals("baja")) volumen(z.equals("sube"));
    }

    static boolean puede(Context c) { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c); }

    private boolean lanzar(Intent i) {
        if (Build.VERSION.SDK_INT >= 29 && !Principal.visible && !puede(this)) { aviso = "Toca “Dar permiso” para que los mapas se abran solos"; return false; }
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        return true;
    }

    void navegar(String d) {
        String[] a = Mapas.leer(d);
        if (a == null) return;
        if (Build.VERSION.SDK_INT >= 29 && !Principal.visible && !puede(this)) { aviso = "Llegó una dirección. Toca “Dar permiso” para que se abra sola."; Principal.pendiente = d; return; }
        String[][] l = {a, Mapas.otra(a)};
        for (String[] x : l) if (x != null && getPackageManager().getLaunchIntentForPackage(x[0]) != null)
            try { lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse(x[1])).setPackage(x[0])); return; } catch (RuntimeException e) { /* se prueba con la otra */ }
        aviso = "No pude abrir el mapa. Revisa que Waze o Google Maps estén instalados en el estéreo.";
    }

    void abrir(String paquete, String nombre) {
        Intent i = getPackageManager().getLaunchIntentForPackage(paquete);
        if (i == null) { aviso = nombre + " no está instalado en el estéreo"; return; }
        try { lanzar(i); } catch (RuntimeException e) { aviso = "No pude abrir " + nombre; }
    }

    void menu() { try { lanzar(new Intent(this, Principal.class)); } catch (RuntimeException e) { /* sigue la otra app */ } }

    void volumen(boolean sube) {
        android.media.AudioManager m = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
        try { m.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, sube ? android.media.AudioManager.ADJUST_RAISE : android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI); } catch (RuntimeException e) { /* el estereo no lo deja */ }
    }

    // ---------- Circulo flotante sobre Waze y las demas apps ----------
    private Orbe bolita;
    private long otraBusqueda = 0;

    /** Con el menu tapado por otra app queda un circulo chico: un toque regresa al menu, dejarlo apretado es hablar. */
    void bolita(boolean si) {
        final android.view.WindowManager w = (android.view.WindowManager) getSystemService(WINDOW_SERVICE);
        if (!si || !puede(this)) {
            if (bolita != null) { try { w.removeView(bolita); } catch (RuntimeException e) { /* ya no estaba */ } bolita = null; }
            return;
        }
        if (bolita != null) return;
        final android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        final int lado = Math.round(Math.min(m.widthPixels, m.heightPixels) * .2f);
        final android.view.WindowManager.LayoutParams l = new android.view.WindowManager.LayoutParams(lado, lado,
                Build.VERSION.SDK_INT >= 26 ? android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : android.view.WindowManager.LayoutParams.TYPE_PHONE,
                android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, android.graphics.PixelFormat.TRANSLUCENT);
        l.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
        l.x = p(this).getInt("bolita_x", 0);
        l.y = p(this).getInt("bolita_y", Math.round(m.heightPixels * .4f));
        final Orbe o = new Orbe(this, false);
        o.setContentDescription("Regresar a Alexia");
        o.setOnTouchListener(new android.view.View.OnTouchListener() {
            float ax, ay; int ox, oy; boolean movio, largo;
            final Runnable hablar = new Runnable() { @Override public void run() { largo = true; orden("hablar"); o.modo(Orbe.OYENDO); } };
            @Override public boolean onTouch(android.view.View v, android.view.MotionEvent e) {
                int a = e.getActionMasked();
                if (a == android.view.MotionEvent.ACTION_DOWN) { ax = e.getRawX(); ay = e.getRawY(); ox = l.x; oy = l.y; movio = false; largo = false; h.postDelayed(hablar, 600); }
                else if (a == android.view.MotionEvent.ACTION_MOVE) {
                    float dx = e.getRawX() - ax, dy = e.getRawY() - ay;
                    if (!movio && !largo && Math.abs(dx) + Math.abs(dy) > lado * .25f) { movio = true; h.removeCallbacks(hablar); }
                    if (movio) {
                        l.x = Math.max(0, Math.min(m.widthPixels - lado, ox + Math.round(dx)));
                        l.y = Math.max(0, Math.min(m.heightPixels - lado, oy + Math.round(dy)));
                        try { w.updateViewLayout(o, l); } catch (RuntimeException x) { /* se quito */ }
                    }
                } else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                    h.removeCallbacks(hablar);
                    if (movio) p(Enlazado.this).edit().putInt("bolita_x", l.x).putInt("bolita_y", l.y).apply();
                    else if (!largo && a == android.view.MotionEvent.ACTION_UP) menu();
                }
                return true;
            }
        });
        try { w.addView(o, l); bolita = o; } catch (RuntimeException e) { /* sin permiso */ }
    }
    private final Runnable cuidar = new Runnable() { @Override public void run() {
        if (android.os.SystemClock.elapsedRealtime() > otraBusqueda) { otraBusqueda = android.os.SystemClock.elapsedRealtime() + (Actualizador.nueva == 0 ? 60000 : 3 * 3600000L); Actualizador.buscar(Enlazado.this, false); }
        bolita(!Principal.visible);
        if (bolita != null) bolita.modo(sinSenal || fase != LISTO ? Orbe.SIN_SENAL : modo);
        h.postDelayed(this, 700);
    } };

    void orden(final String o) {
        final String d = direccion, k = llave;
        if (k.isEmpty()) return;
        try { ordenes.execute(new Runnable() { @Override public void run() {
            try { Red.Resultado r = Red.pedir("POST", d, "/orden?o=" + o, k); if (r.codigo == 200) { JSONObject j = new JSONObject(r.cuerpo); estado = j.optString("estado"); oyendo = j.optBoolean("oyendo"); dj = j.optBoolean("dj"); remix = j.optBoolean("remix"); modo = j.optInt("modo", oyendo ? 1 : 0); } }
            catch (Exception e) { sinSenal = true; }
        } }); } catch (RuntimeException e) { /* cerrando */ }
    }

    private List<InetAddress> avisos() {
        List<InetAddress> r = new ArrayList<InetAddress>();
        try {
            r.add(InetAddress.getByName("255.255.255.255"));
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && !n.isLoopback())
                for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getBroadcast() != null) r.add(a.getBroadcast());
        } catch (Exception e) { /* con lo que haya */ }
        return r;
    }
    private List<String> directas() {
        List<String> r = new ArrayList<String>();
        WifiManager w = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        DhcpInfo d = w == null ? null : w.getDhcpInfo();
        if (d != null && d.gateway != 0) r.add((d.gateway & 255) + "." + (d.gateway >> 8 & 255) + "." + (d.gateway >> 16 & 255) + "." + (d.gateway >> 24 & 255) + ":8787");
        String u = p(this).getString("ultima", "");
        if (!u.isEmpty() && !r.contains(u)) r.add(u);
        for (Map.Entry<String, ?> x : p(this).getAll().entrySet()) if (x.getKey().startsWith("dir_") && !r.contains(String.valueOf(x.getValue())) && r.size() < 5) r.add(String.valueOf(x.getValue()));
        return r;
    }
}
