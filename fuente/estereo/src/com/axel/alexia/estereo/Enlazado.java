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

/** Mantiene la conexion con el telefono y abre en Waze las direcciones que lleguen, aunque se este viendo otra app. */
public final class Enlazado extends Service {
    static final int BUSCANDO = 0, ELEGIR = 1, PERMISO = 2, LISTO = 3, NADA = 4;
    static volatile Enlazado actual;
    volatile int fase = BUSCANDO;
    volatile String estado = "", cancion = "", texto = "", numero = "", nombre = "", aviso = "";
    volatile boolean oyendo, dj, remix, sinSenal;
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
        if (actual == null) { actual = this; conectar(p(this).getString("siempre", "")); }
        return START_STICKY;
    }
    @Override public void onDestroy() { vuelta++; actual = null; ordenes.shutdownNow(); super.onDestroy(); }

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
        Red.Telefono t = l.get(preferido);
        if (t == null && l.size() == 1) t = telefonos.get(0);
        if (t == null) { fase = ELEGIR; return; }
        usar(mia, t);
    }

    /** Sin telefono a la vista: vuelve a buscar solo cada rato. */
    private void esperar(int mia, String preferido) {
        try { Thread.sleep(8000); } catch (InterruptedException e) { return; }
        if (mia == vuelta) trabajar(mia, preferido);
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
                Red.Resultado r = Red.pedir("GET", direccion, "/estado", llave);
                if (mia != vuelta) return;
                if (r.codigo == 401) { if (++rechazos >= 2) { llave = ""; p(this).edit().remove("llave_" + t.id).apply(); } continue; }
                if (r.codigo != 200) throw new java.io.IOException("codigo");
                rechazos = 0; cortes = 0; sinSenal = false; fase = LISTO;
                p(this).edit().putString("siempre", t.id).putString("ultima", direccion).apply();
                leer(new JSONObject(r.cuerpo));
                Thread.sleep(Principal.visible ? 1200 : 2500);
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
        final String d = j.optString("destino");
        if (d.isEmpty()) { abierto = ""; return; }
        if (d.equals(abierto) || !d.matches("https://(www\\.|ul\\.)?waze\\.com/.*")) return;
        abierto = d;
        h.post(new Runnable() { @Override public void run() { abrirWaze(d); } });
        orden("visto");
    }

    private void abrirWaze(String d) {
        if (Build.VERSION.SDK_INT >= 29 && !Principal.visible && !Settings.canDrawOverlays(this)) { aviso = "Llegó una dirección. Falta el permiso para abrir Waze sola."; Principal.pendiente = d; return; }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(d)).setPackage("com.waze").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { aviso = "No pude abrir Waze. Revisa que esté instalado en el estéreo."; }
    }
    void waze(String d) { abrirWaze(d); }
    void soloWaze() {
        Intent i = getPackageManager().getLaunchIntentForPackage("com.waze");
        if (i == null) aviso = "Waze no está instalado en el estéreo"; else startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    void orden(final String o) {
        final String d = direccion, k = llave;
        if (k.isEmpty()) return;
        try { ordenes.execute(new Runnable() { @Override public void run() {
            try { Red.Resultado r = Red.pedir("POST", d, "/orden?o=" + o, k); if (r.codigo == 200) { JSONObject j = new JSONObject(r.cuerpo); estado = j.optString("estado"); oyendo = j.optBoolean("oyendo"); dj = j.optBoolean("dj"); remix = j.optBoolean("remix"); } }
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
        return r;
    }
}
