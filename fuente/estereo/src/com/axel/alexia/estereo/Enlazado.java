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
    static final int BUSCANDO = 0, ELEGIR = 1, PERMISO = 2, LISTO = 3, SOLO = 5;
    static volatile Enlazado actual;
    volatile int fase = BUSCANDO;
    volatile String estado = "", cancion = "", texto = "", numero = "", nombre = "", aviso = "";
    volatile boolean oyendo, dj, remix, sinSenal, musicaAqui;
    private volatile boolean suenaAlla, sonaba;
    volatile boolean platica;
    volatile int fondo = 20;
    private long fondoHasta = 0;
    void fondo(int n) { fondo = n; fondoHasta = android.os.SystemClock.elapsedRealtime() + 2500; orden("fondo" + n); }
    /** Aqui mismo se le pregunta al audio del estereo; si suena en el telefono, lo dice el telefono. */
    boolean sonando() { if (fase == LISTO && !musicaAqui) return suenaAlla; if (modo == 0) sonaba = ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).isMusicActive(); return sonaba; }
    volatile int modo = 0, llamada = 0, mensajes = 0, auxilio = 0;
    private volatile String publica = "";
    volatile boolean buscando;
    private Solo solo;
    Sonido sonido;
    volatile boolean porWifi;
    private volatile boolean telWifi; // el telefono ya sabe mandar el sonido por WiFi
    private String misNombres;
    /** Como puede llamarse este estereo en Spotify, para que el telefono lo reconozca. */
    private String cuento() {
        if (!telWifi || Diente.es(direccion)) return ""; // por Bluetooth no cabe la voz
        if (misNombres == null) {
            StringBuilder n = new StringBuilder();
            String[] l = {null, null, Build.MODEL, Build.MANUFACTURER + " " + Build.MODEL, Build.BRAND + " " + Build.MODEL, Build.DEVICE};
            try { l[0] = Settings.Global.getString(getContentResolver(), "device_name"); } catch (RuntimeException e) { /* no lo tiene */ }
            try { l[1] = Settings.Secure.getString(getContentResolver(), "bluetooth_name"); } catch (RuntimeException e) { /* no lo deja ver */ }
            for (String x : l) if (x != null && !x.trim().isEmpty() && ("|" + n + "|").indexOf("|" + x.trim() + "|") < 0) n.append(n.length() == 0 ? "" : "|").append(x.trim().replace("|", " "));
            try { misNombres = java.net.URLEncoder.encode(n.length() > 290 ? n.substring(0, 290) : n.toString(), "UTF-8"); } catch (java.io.UnsupportedEncodingException e) { misNombres = ""; }
        }
        return "&w=1&s=" + (((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).isMusicActive() ? 1 : 0) + "&f=" + (solo != null && solo.fallo ? 1 : 0) + "&n=" + misNombres;
    }
    private Mitad mitad;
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

    // El estereo va enchufado al coche: mantenemos el WiFi a tope y el CPU despierto para que NUNCA se caiga la conexion con el telefono ni se corte la voz.
    private android.net.wifi.WifiManager.WifiLock wifiFuerte;
    private android.net.wifi.WifiManager.MulticastLock multi;
    private android.os.PowerManager.WakeLock cpu;
    private void agarrarCandados() {
        try {
            android.net.wifi.WifiManager w = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (w != null) {
                wifiFuerte = w.createWifiLock(Build.VERSION.SDK_INT >= 29 ? android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF : 3, "alexia:estereo");
                wifiFuerte.setReferenceCounted(false); wifiFuerte.acquire();
                multi = w.createMulticastLock("alexia"); multi.setReferenceCounted(false); multi.acquire();
            }
        } catch (RuntimeException e) { /* algunos equipos no lo permiten */ }
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) { cpu = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "alexia:estereo"); cpu.setReferenceCounted(false); cpu.acquire(); }
        } catch (RuntimeException e) { /* sin wakelock */ }
    }
    private void soltarCandados() {
        try { if (wifiFuerte != null && wifiFuerte.isHeld()) wifiFuerte.release(); } catch (RuntimeException e) { }
        try { if (multi != null && multi.isHeld()) multi.release(); } catch (RuntimeException e) { }
        try { if (cpu != null && cpu.isHeld()) cpu.release(); } catch (RuntimeException e) { }
        wifiFuerte = null; multi = null; cpu = null;
    }

    @Override public int onStartCommand(Intent i, int f, int n) {
        Orbe.ponerTraje(p(this).getString("traje", ""));
        Orbe.animar = p(this).getBoolean("animar", true);
        startForeground(1, nota());
        if (actual == null) { actual = this; agarrarCandados(); solo = new Solo(this, h); sonido = new Sonido(this, h); entrar = new Entrar(this); mitad = new Mitad(this, h); regresar(); h.post(cuidar); }
        return START_STICKY;
    }

    // ---------- Velocidad ----------
    private volatile float rapidez = -1;
    private long rapidezHora = 0, pideVel = 0;
    private boolean midiendo;
    private final android.location.LocationListener gps = new android.location.LocationListener() {
        @Override public void onLocationChanged(android.location.Location l) { if (l.hasSpeed()) { rapidez = l.getSpeed(); rapidezHora = android.os.SystemClock.elapsedRealtime(); } }
        @Override public void onStatusChanged(String p, int s, android.os.Bundle b) { }
        @Override public void onProviderEnabled(String p) { }
        @Override public void onProviderDisabled(String p) { }
    };
    boolean conGps() { return Build.VERSION.SDK_INT < 23 || checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED; }
    /** El GPS solo se usa mientras se ve la velocidad. No se guarda ni se manda nada. */
    void medir() {
        if (midiendo || !conGps()) return;
        try { ((android.location.LocationManager) getSystemService(LOCATION_SERVICE)).requestLocationUpdates(android.location.LocationManager.GPS_PROVIDER, 1000, 0, gps, Looper.getMainLooper()); midiendo = true; } catch (RuntimeException e) { /* sin GPS */ }
    }
    private void soltarGps() { if (!midiendo) return; midiendo = false; rapidez = -1; try { ((android.location.LocationManager) getSystemService(LOCATION_SERVICE)).removeUpdates(gps); } catch (RuntimeException e) { /* no estaba */ } }
    String velocidad() {
        if (!conGps()) return "Velocidad: tocar";
        long t = android.os.SystemClock.elapsedRealtime();
        pideVel = t;
        medir();
        return kmh(rapidez, t - rapidezHora);
    }
    /** metros por segundo a texto. Sin dato reciente no se inventa: sale una raya. */
    static String kmh(float v, long hace) { return v < 0 || hace > 4000 ? "– km/h" : (v < .8f ? 0 : Math.round(v * 3.6f)) + " km/h"; }
    void permisoGps() { Principal q = Principal.esta; if (q != null) q.requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION}, 4); }

    // ---------- Tamaño de la pantalla dividida ----------
    /** El complemento Alexia Linea mueve la linea de en medio con un "dedo", porque Android no deja que una app la mueva. */
    boolean lineaPuesta() { try { getPackageManager().getPackageInfo("com.axel.alexia.linea", 0); return true; } catch (android.content.pm.PackageManager.NameNotFoundException x) { return false; } }
    boolean lineaLista() { String s = Settings.Secure.getString(getContentResolver(), "enabled_accessibility_services"); return lineaPuesta() && s != null && s.contains("com.axel.alexia.linea/"); }
    void moverLinea(int x1, int x2, int y) { sendBroadcast(new Intent().setClassName("com.axel.alexia.linea", "com.axel.alexia.linea.Orden").putExtra("x1", x1).putExtra("x2", x2).putExtra("y", y)); }

    @Override public void onDestroy() { soltarGps(); vuelta++; actual = null; if (mitad != null) mitad.todo(); h.removeCallbacksAndMessages(null); bolita(false); if (entrar != null) entrar.salir(); if (sonido != null) sonido.soltar(); if (solo != null) solo.cerrar(); soltarCandados(); ordenes.shutdownNow(); super.onDestroy(); }

    private Notification nota() {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("activa", "Conexión con el teléfono", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "activa");
        } else b = new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_nota).setContentTitle("Alexia Estéreo").setContentText("Lista para usarse").setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Principal.class), Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0)).build();
    }

    /** Vuelve a lo ultimo que se eligio: el telefono de siempre o solo este estereo. */
    void regresar() { if (p(this).getBoolean("solo", false)) usarSolo(true); else conectar(p(this).getString("siempre", "")); }

    /** elegido: el usuario lo pidio y ya no se buscan telefonos (gasta menos). Si no, entra solo mientras aparece uno. */
    void usarSolo(boolean elegido) {
        if (elegido) { vuelta++; p(this).edit().putBoolean("solo", true).apply(); }
        if (fase == SOLO) return;
        nombre = "Este estéreo"; llave = ""; cancion = ""; estado = ""; oyendo = false; dj = false; remix = false; modo = 0; sinSenal = false; musicaAqui = true; porWifi = false; telWifi = false; llamada = 0; mensajes = 0; auxilio = 0; platica = false; publica = "";
        fase = SOLO;
    }

    /** Menu de telefonos: sale al instante y se va llenando mientras busca. */
    void menuTelefonos() {
        final int mia = ++vuelta;
        aviso = "";
        buscando = true;
        fase = ELEGIR;
        new Thread(new Runnable() { @Override public void run() {
            Map<String, Red.Telefono> l = new LinkedHashMap<String, Red.Telefono>();
            for (int i = 0; i < 3 && mia == vuelta; i++) {
                l.putAll(Red.buscar(avisos(), directas(), 1800, 8788));
                if (mia == vuelta) telefonos = new ArrayList<Red.Telefono>(l.values());
            }
            if (mia == vuelta) buscando = false;
        } }, "enlace").start();
    }

    /** Busca telefonos. Con un preferido, se conecta directo a ese; vacio, al que este activo o muestra los que haya. */
    void conectar(final String preferido) {
        final int mia = ++vuelta;
        p(this).edit().putBoolean("solo", false).apply();
        fase = BUSCANDO;
        sinSenal = false;
        new Thread(new Runnable() { @Override public void run() { trabajar(mia, preferido); } }, "enlace").start();
    }

    private int vacias = 0;
    private Entrar entrar;
    private volatile boolean rpPedida;
    /** La primera vez que se hablan, el telefono le pasa cifrada la clave de su red privada. */
    private void pedirRed(final String quien, boolean tiene) {
        if (!tiene || rpPedida || publica.isEmpty()) return;
        rpPedida = true;
        try { privado(new JSONObject().put("a", "red"), new Respuesta() { @Override public void llego(JSONObject j) {
            if (j == null || !Entrar.buenos(j.optString("red"), j.optString("clave"))) { h.postDelayed(new Runnable() { @Override public void run() { rpPedida = false; } }, 60000); return; }
            p(Enlazado.this).edit().putString("rp_red_" + quien, j.optString("red")).putString("rp_clave_" + quien, j.optString("clave")).apply();
        } }); } catch (org.json.JSONException e) { /* no pasa */ }
    }
    /** Las otras lineas cuando no hay WiFi en comun: primero la red privada del telefono; al ultimo, Bluetooth. */
    private Red.Telefono otraLinea(String id) {
        if (id.isEmpty()) return null;
        Red.Telefono t = entrar.unir(id);
        if (t != null || ++btCuenta % 4 != 0) return t;
        return Diente.buscar().get(id);
    }
    private int btCuenta = 0, turnoRed = 0;
    private void trabajar(int mia, String preferido) {
        while (mia == vuelta && !intentar(mia, preferido))
            try { Thread.sleep(++vacias < 20 ? 5000 : 15000); } catch (InterruptedException e) { return; } // al principio busca seguido
    }

    /** Falso: no hubo telefono; el estereo sigue solo y se vuelve a buscar al rato sin interrumpir. */
    private boolean intentar(int mia, String preferido) {
        Map<String, Red.Telefono> l = new LinkedHashMap<String, Red.Telefono>();
        boolean fondo = fase == SOLO;
        for (int i = 0; i < (fondo ? 1 : 3) && l.isEmpty() && mia == vuelta; i++) l = Red.buscar(avisos(), directas(), 1800, 8788);
        if (mia != vuelta) return true;
        if (l.isEmpty()) { // con el de siempre primero, y luego los demas que ya tienen permiso
            java.util.List<String> ids = new ArrayList<String>();
            String sp = p(this).getString("siempre", "");
            if (!sp.isEmpty() && !p(this).getString("llave_" + sp, "").isEmpty()) ids.add(sp);
            for (String k : p(this).getAll().keySet()) if (k.startsWith("rp_red_") && !ids.contains(k.substring(7)) && !p(this).getString("llave_" + k.substring(7), "").isEmpty()) ids.add(k.substring(7));
            if (!ids.isEmpty()) { Red.Telefono x = otraLinea(ids.get(turnoRed++ % ids.size())); if (x != null) l.put(x.id, x); }
        }
        if (mia != vuelta) return true;
        telefonos = new ArrayList<Red.Telefono>(l.values());
        if (l.isEmpty()) { usarSolo(false); return false; }
        Red.Telefono t = elActivo(l, preferido);
        if (mia != vuelta) return true;
        if (t == null && fondo) return false;
        if (t == null) t = l.get(preferido);
        if (t == null && l.size() == 1) t = telefonos.get(0);
        if (t == null) { fase = ELEGIR; return true; }
        usar(mia, t);
        return true;
    }

    private long otroIntento = 0, otroWifi = 0;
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
        fase = BUSCANDO;
        p(this).edit().putBoolean("solo", false).apply();
        new Thread(new Runnable() { @Override public void run() { usar(mia, t); } }, "enlace").start();
    }

    private void usar(int mia, Red.Telefono t) {
        nombre = t.nombre; direccion = t.direccion; id = t.id; rpPedida = false;
        llave = p(this).getString("llave_" + t.id, "");
        int rechazos = 0, cortes = 0;
        while (mia == vuelta) {
            try {
                if (llave.isEmpty()) { if (!pedirPermiso(mia, t)) return; }
                Red.Resultado r = Red.pedir("GET", direccion, "/estado?app=2" + cuento(), llave);
                if (mia != vuelta) return;
                if (r.codigo == 401) { if (++rechazos >= 2) { llave = ""; p(this).edit().remove("llave_" + t.id).apply(); } continue; }
                if (r.codigo != 200) throw new java.io.IOException("codigo");
                rechazos = 0; cortes = 0; sinSenal = false;
                if (fase == SOLO) { cancion = ""; aviso = ""; }
                fase = LISTO; vacias = 0;
                final boolean bt = Diente.es(direccion);
                p(this).edit().putString("siempre", t.id).apply();
                if (!bt && !direccion.equals(Entrar.CASA)) p(this).edit().putString("ultima", direccion).apply();
                JSONObject j = new JSONObject(r.cuerpo);
                leer(j);
                pedirRed(t.id, j.optInt("rp") == 1);
                if (direccion.equals(Entrar.CASA)) { /* esa no se guarda: solo existe mientras el telefono hace su red */ }
                else if (!bt) p(this).edit().putString("dir_" + t.id, direccion).apply();
                else if (android.os.SystemClock.elapsedRealtime() > otroWifi) { // en cuanto vuelva la red, se regresa a ella
                    otroWifi = android.os.SystemClock.elapsedRealtime() + 12000;
                    Red.Telefono w = Red.buscar(avisos(), directas(), 900, 8788).get(t.id);
                    if (mia != vuelta) return;
                    if (w != null) { t = w; direccion = w.direccion; continue; }
                }
                // Este telefono quedo en pausa: el estereo se pasa solo al que este activo.
                if (!j.optBoolean("activa", true) && android.os.SystemClock.elapsedRealtime() > otroIntento) {
                    otroIntento = android.os.SystemClock.elapsedRealtime() + 3000;
                    Red.Telefono x = elActivo(Red.buscar(avisos(), directas(), 900, 8788), "");
                    if (mia != vuelta) return;
                    if (x != null && !x.id.equals(t.id)) { t = x; nombre = t.nombre; direccion = t.direccion; id = t.id; llave = p(this).getString("llave_" + t.id, ""); hazn = 0; abierto = ""; continue; }
                }
                Thread.sleep(bt ? modo != 0 ? 700 : 2000 : porWifi && modo > 1 ? 250 : oyendo || modo != 0 || auxilio > 0 ? 500 : 1000);
            } catch (InterruptedException e) { return; }
            catch (Exception e) {
                sinSenal = true;
                if (cortes >= 1 && !Diente.es(direccion)) { // no espera a perderlo todo: prueba la otra linea
                    Red.Telefono b = direccion.equals(Entrar.CASA) ? null : otraLinea(t.id);
                    if (mia != vuelta) return;
                    if (b != null) { t = b; direccion = b.direccion; cortes = 0; otroWifi = android.os.SystemClock.elapsedRealtime() + 12000; continue; }
                }
                if (++cortes >= 4) { if (mia == vuelta) { usarSolo(false); final String se = "Se fue tu teléfono. Sigo aquí sola y lo busco."; aviso = se; h.postDelayed(new Runnable() { @Override public void run() { if (aviso.equals(se)) aviso = ""; } }, 8000); trabajar(mia, t.id); } return; }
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

    /** El codigo para recibir una direccion, y la que llego y espera respuesta. */
    volatile String liga = "", pide = "", baileTel = "";
    volatile boolean libroModo; // el telefono esta en modo audiolibro: los controles mandan en el libro, no en la musica
    /** Que baila el personaje. Sin telefono, segun la musica del estereo. */
    /** Con el coche andando y sin musica, el muñeco va manejando. */
    private boolean andando() { return rapidez > 2.5f && android.os.SystemClock.elapsedRealtime() - rapidezHora < 8000; }
    String baile() {
        boolean reciente = android.os.SystemClock.elapsedRealtime() - rapidezHora < 8000;
        boolean conduce = rapidez > 11.1f && reciente; // mas de 40 km/h: ya va conduciendo, manda sobre el baile
        boolean rapido = rapidez > 22.2f && reciente;  // mas de 80 km/h: susto
        if (fase == LISTO) { if (conduce) return rapido ? "panico" : "maneja"; return baileTel; } // conducir manda; si no, lo que diga el telefono (musica, audiolibro)
        if (conduce) return rapido ? "panico" : "maneja";
        if (!sonando()) return ""; String r = Ritmo.de("", cancion, ""); return r.isEmpty() ? "pop" : r;
    }
    private void leer(JSONObject j) {
        estado = j.optString("estado"); cancion = j.optString("cancion"); texto = j.optString("texto");
        oyendo = j.optBoolean("oyendo"); dj = j.optBoolean("dj"); remix = j.optBoolean("remix");
        modo = j.optInt("modo", oyendo ? 1 : 0);
        telWifi = j.optInt("wifi") == 1;
        porWifi = j.optBoolean("porwifi");
        final long vz = j.optLong("voz");
        final int mo = modo; final boolean pl = j.optBoolean("platica") || j.optBoolean("bajito"), pw = porWifi;
        h.post(new Runnable() { @Override public void run() { if (sonido != null && fase == LISTO) sonido.fijar(pw, mo, pl, vz); } });
        String tr = j.optString("traje", "?");
        if (!tr.equals("?") && !tr.equals(Orbe.traje()) && tr.length() < 14000) { Orbe.ponerTraje(tr); p(this).edit().putString("traje", tr).apply(); }
        baileTel = j.optString("baile");
        liga = j.optString("liga"); pide = j.optString("pide");
        if (!liga.startsWith("https://alexia-ir.") || liga.length() > 120) liga = "";
        musicaAqui = j.optBoolean("musica_aqui"); suenaAlla = j.optBoolean("suena", true);
        libroModo = j.optBoolean("libro_modo");
        int ax = auxilio;
        auxilio = j.optInt("auxilio");
        if (ax == 0 && auxilio > 0) h.post(new Runnable() { @Override public void run() { menu(); } });
        platica = j.optBoolean("platica"); if (android.os.SystemClock.elapsedRealtime() > fondoHasta) fondo = j.optInt("fondo", 20);
        pin = j.optBoolean("pin"); llamada = j.optInt("llamada"); mensajes = j.optInt("mensajes"); publica = j.optString("pub");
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
    /** Suelta lo que tenga callado al estereo y le sube si estaba en cero o casi. */
    void destraba() {
        if (sonido != null) sonido.soltarFoco();
        android.media.AudioManager m = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
        int k = android.media.AudioManager.STREAM_MUSIC;
        try {
            if (Build.VERSION.SDK_INT >= 23) m.adjustStreamVolume(k, android.media.AudioManager.ADJUST_UNMUTE, 0);
            int max = m.getStreamMaxVolume(k);
            if (m.getStreamVolume(k) * 6 < max) m.setStreamVolume(k, Math.round(max * .4f), android.media.AudioManager.FLAG_SHOW_UI);
            aviso = "Volumen del estéreo: " + m.getStreamVolume(k) + " de " + max;
        } catch (RuntimeException e) { aviso = "Este estéreo no me deja mover su volumen"; }
    }
    /** En cero no se va a oir aunque Spotify toque. */
    private boolean enCero() { try { return ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).getStreamVolume(android.media.AudioManager.STREAM_MUSIC) == 0; } catch (RuntimeException e) { return false; } }
    void animar(boolean si) { p(this).edit().putBoolean("animar", si).apply(); Orbe.animar = si; }
    void hacer(String z) {
        if (z.equals("destraba")) { destraba(); return; }
        if (z.startsWith("animar")) { animar(z.endsWith("1")); return; }
        if (z.equals("waze")) abrir(Mapas.WAZE, "Waze");
        else if (z.equals("maps")) abrir(Mapas.MAPS, "Google Maps");
        else if (z.equals("spotify")) abrir(Mapas.SPOTIFY, "Spotify");
        else if (z.startsWith("m:")) solo.orden(z.substring(2));
        else if (z.startsWith("d:")) solo.orden("sinred:" + z.substring(2));
        else if (z.startsWith("p:") && z.length() > 2) solo.orden("poner:" + z.substring(2));
        else if (z.equals("menu")) { Principal.panel = ""; menu(); }
        else if (z.equals("llamadas") || z.equals("mensajes") || z.equals("traductor")) { if (fase == LISTO) { Principal.panel = z; menu(); } }
        else if (z.equals("actualiza")) { menu(); h.postDelayed(new Runnable() { @Override public void run() { Actualizador.todo(Principal.visible && Principal.esta != null ? Principal.esta : Enlazado.this); } }, 1500); }
        else if (z.equals("sube") || z.equals("baja")) volumen(z.equals("sube"));
        else if (z.startsWith("wifi:")) unirseRed(z.substring(5));
    }
    /** Se une a la misma red ABIERTA del telefono, para no quedarse sin internet. Solo redes sin contrasena. */
    private void unirseRed(String ssid) {
        if (Build.VERSION.SDK_INT < 29 || ssid.isEmpty() || ssid.equals(p(this).getString("wifi_sig", ""))) return;
        try {
            WifiManager w = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (w == null) return;
            android.net.wifi.WifiInfo i = w.getConnectionInfo();
            String ahora = i == null || i.getSSID() == null ? "" : i.getSSID().replaceAll("^\"|\"$", "");
            p(this).edit().putString("wifi_sig", ssid).apply();
            if (ahora.equals(ssid)) return; // ya esta en esa
            java.util.List<android.net.wifi.WifiNetworkSuggestion> l = new java.util.ArrayList<android.net.wifi.WifiNetworkSuggestion>();
            l.add(new android.net.wifi.WifiNetworkSuggestion.Builder().setSsid(ssid).build());
            w.removeNetworkSuggestions(l); w.addNetworkSuggestions(l);
        } catch (RuntimeException e) { /* Android no lo permitio */ }
    }

    static boolean puede(Context c) { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c); }

    /** La ultima app que se abrio desde aqui; si no se sabe, Waze. */
    volatile String ultima = Mapas.WAZE;
    /** Con la pantalla dividida, pone esa app en la otra mitad. */
    void alLado(String paquete) {
        Intent i = getPackageManager().getLaunchIntentForPackage(paquete);
        if (i == null) i = getPackageManager().getLaunchIntentForPackage(Mapas.MAPS);
        if (i != null) try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)); } catch (RuntimeException e) { /* queda la que estaba */ }
    }
    /** Le regresa a Waze el lugar activo: si no lo tiene, Android 10 lo pausa y el mapa se queda congelado. */
    boolean activarMapa() {
        if (!ultima.equals(Mapas.WAZE) && !ultima.equals(Mapas.MAPS)) return false;
        Intent i = getPackageManager().getLaunchIntentForPackage(ultima);
        if (i == null) return false;
        android.os.Bundle b = android.app.ActivityOptions.makeBasic().toBundle();
        if (Build.VERSION.SDK_INT >= 28) b.putInt("android.activity.windowingMode", 4); else b.putInt("android.activity.launchStackId", 1);
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), b); return true; } catch (RuntimeException x) { return false; }
    }
    void tamano(int ancho) { mitad.vista(); mitad.tamano(ancho); }
    void agrandar() { mitad.agrandar(); }
    /** El mapa se queda con toda la pantalla; Alexia sigue en el circulo flotante. */
    void soloMapa() { bolaQuitada = false; mitad.cerrarTodo(); }
    String nombreUltima() { return ultima.equals(Mapas.MAPS) ? "Maps" : ultima.equals(Mapas.SPOTIFY) ? "Spotify" : "Waze"; }
    /** El telefono y el estereo se estan hablando. */
    boolean enlazado() { return fase == LISTO && !sinSenal; }
    volatile boolean pin; // el telefono pide PIN para ver las llamadas

    boolean lanzar(Intent i) {
        if (Build.VERSION.SDK_INT >= 29 && !Principal.visible && !puede(this)) { aviso = "Toca “Dar permiso” para que los mapas se abran solos"; return false; }
        if (i.getPackage() != null || i.getComponent() != null) { String q = i.getPackage() != null ? i.getPackage() : i.getComponent().getPackageName(); if (q.equals(Mapas.WAZE) || q.equals(Mapas.MAPS) || q.equals(Mapas.SPOTIFY)) ultima = q; }
        boolean yo = i.getComponent() != null && i.getComponent().getPackageName().equals(getPackageName());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!Mitad.dividida() || yo) { startActivity(i); return true; }
        // Siempre en la mitad de Waze. "Al lado" no sirve: es al lado de la ultima que se toco, y podia caer sobre Alexia.
        android.os.Bundle b = android.app.ActivityOptions.makeBasic().toBundle();
        if (Build.VERSION.SDK_INT >= 28) b.putInt("android.activity.windowingMode", 4); else b.putInt("android.activity.launchStackId", 1);
        try { startActivity(i, b); } catch (SecurityException x) { startActivity(i); }
        h.removeCallbacks(destapar);
        h.postDelayed(destapar, 4000);
        return true;
    }

    /** Si aun asi el mapa cayo sobre Alexia, ella regresa a su mitad. */
    private final Runnable destapar = new Runnable() { @Override public void run() { if (!Principal.visible && mitad.siguePartida()) menu(); } };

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
    /** Abre la primera app de radio que haya en el estéreo. Si no hay ninguna conocida, avisa. */
    void abrirRadio() {
        for (String p : new String[]{"tunein.player", "radiotime.player", "com.clearchannel.iheartradio.controller", "com.radio.fmradio", "com.appmind.radios.mx", "com.streema.simpleradio", "com.audioaddict.app", "com.jrtstudio.AnotherMusicPlayer"}) {
            Intent i = getPackageManager().getLaunchIntentForPackage(p);
            if (i != null) { try { lanzar(i); return; } catch (RuntimeException e) { /* se prueba la siguiente */ } }
        }
        aviso = "No encontré una app de radio en el estéreo. Dime cuál usas y la agrego.";
    }

    void menu() { try { lanzar(new Intent(this, Principal.class)); } catch (RuntimeException e) { /* sigue la otra app */ } }

    void volumen(boolean sube) {
        android.media.AudioManager m = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
        try { m.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, sube ? android.media.AudioManager.ADJUST_RAISE : android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI); } catch (RuntimeException e) { /* el estereo no lo deja */ }
    }

    // ---------- Circulo flotante sobre Waze y las demas apps ----------
    private Orbe bolita;
    private Quitar equis;
    private boolean bolaQuitada; // hasta que se vuelva a abrir el menu
    private long otraBusqueda = 0;

    /** Con el menu tapado por otra app queda un circulo chico: un toque regresa al menu, dejarlo apretado es hablar. */
    void bolita(boolean si) {
        final android.view.WindowManager w = (android.view.WindowManager) getSystemService(WINDOW_SERVICE);
        if (!si || !puede(this)) {
            if (equis != null) equis.ocultar();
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
        if (equis == null) equis = new Quitar(this, w);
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
                    if (!movio && !largo && Math.abs(dx) + Math.abs(dy) > lado * .25f) { movio = true; h.removeCallbacks(hablar); equis.mostrar(); }
                    if (movio) {
                        l.x = Math.max(0, Math.min(m.widthPixels - lado, ox + Math.round(dx)));
                        l.y = Math.max(0, Math.min(m.heightPixels - lado, oy + Math.round(dy)));
                        equis.encima(e.getRawX(), e.getRawY());
                        try { w.updateViewLayout(o, l); } catch (RuntimeException x) { /* se quito */ }
                    }
                } else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                    h.removeCallbacks(hablar);
                    boolean fuera = movio && a == android.view.MotionEvent.ACTION_UP && equis.encima(e.getRawX(), e.getRawY());
                    equis.ocultar();
                    if (fuera) { bolaQuitada = true; bolita(false); }
                    else if (movio) p(Enlazado.this).edit().putInt("bolita_x", l.x).putInt("bolita_y", l.y).apply();
                    else if (!largo && a == android.view.MotionEvent.ACTION_UP) mitad.preguntar();
                }
                return true;
            }
        });
        try { w.addView(o, l); bolita = o; } catch (RuntimeException e) { /* sin permiso */ }
    }
    private final Runnable cuidar = new Runnable() { @Override public void run() {
        if (android.os.SystemClock.elapsedRealtime() > otraBusqueda) { otraBusqueda = android.os.SystemClock.elapsedRealtime() + (Actualizador.nueva == 0 ? 60000 : 3 * 3600000L); Actualizador.buscar(Enlazado.this, false); }
        if (Principal.visible) bolaQuitada = false;
        if (fase != LISTO && sonido != null) sonido.soltar(); else if (sinSenal && sonido != null) sonido.soltarFoco();
        if (midiendo && android.os.SystemClock.elapsedRealtime() - pideVel > 10000) soltarGps();
        bolita(!Principal.visible && !mitad.abierta() && !bolaQuitada);
        if (bolita != null) { float al = Noche.ahora(p(Enlazado.this).getInt("luz", 0)) ? .8f : 1; if (bolita.getAlpha() != al) bolita.setAlpha(al); }
        Orbe.baile = baile();
        if (bolita != null) bolita.modo(sinSenal || fase != LISTO && fase != SOLO ? Orbe.SIN_SENAL : modo);
        h.postDelayed(this, 700);
    } };

    /** Busca la app de Productividad instalada en el estereo y la abre; si no la encuentra, abre la pagina. */
    private String appProductividad() {
        try {
            android.content.pm.PackageManager pm = getPackageManager();
            for (android.content.pm.ApplicationInfo ai : pm.getInstalledApplications(0)) {
                if (ai.packageName.equals(getPackageName()) || pm.getLaunchIntentForPackage(ai.packageName) == null) continue;
                String et = String.valueOf(pm.getApplicationLabel(ai)).toLowerCase(java.util.Locale.ROOT), pa = ai.packageName.toLowerCase(java.util.Locale.ROOT);
                if (et.contains("productividad") || pa.contains("productividad") || pa.contains("axelrod") || pa.contains("daleviral")) return ai.packageName;
            }
        } catch (RuntimeException e) { /* sin lista: se abre la pagina */ }
        return "";
    }
    void productividad() {
        String paq = appProductividad();
        if (!paq.isEmpty()) { Intent i = getPackageManager().getLaunchIntentForPackage(paq); if (i != null) { lanzar(i); return; } }
        try { lanzar(new Intent(Intent.ACTION_VIEW, Uri.parse("https://productividad-axelrod.pages.dev"))); } catch (RuntimeException x) { aviso = "No pude abrir Productividad"; }
    }

    interface Respuesta { void llego(JSONObject j); }
    boolean puedePrivado() { return fase == LISTO && !sinSenal && !publica.isEmpty(); }
    /** Contactos, llamadas y mensajes: van y vienen cifrados. r puede ser null; recibe null si no se pudo. */
    void privado(final JSONObject j, final Respuesta r) {
        final String d = direccion, k = llave, p = publica;
        try { ordenes.execute(new Runnable() { @Override public void run() {
            JSONObject x = null;
            try {
                if (p.isEmpty()) throw new java.io.IOException("version vieja");
                java.security.KeyPair m = com.axel.alexia.Cifra.nueva();
                byte[] c = com.axel.alexia.Cifra.comun(m, p, k);
                Red.Resultado z = Red.pedir("POST", d, "/privado?k=" + com.axel.alexia.Cifra.publica(m) + "&d=" + com.axel.alexia.Cifra.cerrar(c, j.toString()), k);
                if (z.codigo == 200) x = new JSONObject(com.axel.alexia.Cifra.abrir(c, new JSONObject(z.cuerpo).getString("d")));
            } catch (Exception e) { /* x queda en null */ }
            final JSONObject y = x;
            if (r != null) h.post(new Runnable() { @Override public void run() { r.llego(y); } });
        } }); } catch (RuntimeException e) { /* cerrando */ }
    }

    /** Se hace en este estereo aunque no haya telefono. */
    void aqui(final String o) { h.post(new Runnable() { @Override public void run() { solo.orden(o); } }); }
    static boolean deMusica(String o) { return o.equals("pausa") || o.equals("anterior") || o.equals("siguiente"); }
    void orden(final String o) {
        if (o.equals("pausa") && !sonando() && enCero()) destraba();
        if (!libroModo && (sinSenal || porWifi && musicaAqui && fase == LISTO) && deMusica(o)) { aqui(o); return; } // el telefono no contesta: los botones no se quedan muertos
        // En modo audiolibro, los controles van al telefono (ahi vive el libro), aunque la musica suene en el estereo.
        if (sinSenal && o.equals("musica")) { aqui("seguir"); return; }
        if (fase == SOLO) { h.post(new Runnable() { @Override public void run() { solo.orden(o); } }); return; }
        final String d = direccion, k = llave;
        if (k.isEmpty()) return;
        try { ordenes.execute(new Runnable() { @Override public void run() {
            try { Red.Resultado r = Red.pedir("POST", d, "/orden?o=" + o, k); if (r.codigo == 200) { JSONObject j = new JSONObject(r.cuerpo); estado = j.optString("estado"); oyendo = j.optBoolean("oyendo"); dj = j.optBoolean("dj"); remix = j.optBoolean("remix"); modo = j.optInt("modo", oyendo ? 1 : 0); } }
            catch (Exception e) { sinSenal = true; if (o.equals("musica")) aqui("seguir"); }
        } }); } catch (RuntimeException e) { /* cerrando */ }
    }

    /** Un aviso corto al telefono, sin esperar respuesta. */
    void alTelefono(final String o) {
        final String d = direccion, k = llave;
        try { ordenes.execute(new Runnable() { @Override public void run() { for (int i = 0; i < 3; i++) try { if (Red.pedir("POST", d, "/orden?o=" + o, k).codigo > 0) return; } catch (Exception e) { /* otra vez */ } } }); } catch (RuntimeException e) { /* cerrando */ }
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
