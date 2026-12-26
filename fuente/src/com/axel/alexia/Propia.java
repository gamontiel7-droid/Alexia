package com.axel.alexia;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.wifi.p2p.WifiP2pConfig;
import android.net.wifi.p2p.WifiP2pManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Looper;

/** Red privada que hace este telefono para el estereo cuando se quedan sin WiFi en comun. Con clave propia; no usa internet ni Bluetooth. */
final class Propia {
    private final Context c;
    private WifiP2pManager m;
    private WifiP2pManager.Channel canal;
    private boolean arriba, pidiendo;
    private long visto = 0, otra = 0;
    Propia(Context c) { this.c = c; }

    static String permisoQue() { return Build.VERSION.SDK_INT >= 33 ? "android.permission.NEARBY_WIFI_DEVICES" : Manifest.permission.ACCESS_FINE_LOCATION; }
    static boolean sirve(Context c) { return Build.VERSION.SDK_INT >= 29 && c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT); }
    static boolean permiso(Context c) { return c.checkSelfPermission(permisoQue()) == PackageManager.PERMISSION_GRANTED; }

    /** {nombre, clave}. Se hacen una vez; el estereo las recibe cifradas la primera vez que se conectan. */
    static synchronized String[] datos(Context c) {
        SharedPreferences p = Datos.p(c);
        String k = p.getString("rp_clave", "");
        if (k.length() != 24) {
            byte[] b = new byte[12];
            new java.security.SecureRandom().nextBytes(b);
            StringBuilder s = new StringBuilder();
            for (byte x : b) s.append(String.format("%02x", x & 255));
            k = s.toString();
            p.edit().putString("rp_clave", k).commit();
        }
        return new String[]{"DIRECT-ax-Alexia" + Datos.id(c).substring(0, 4), k};
    }
    /** conectado: ya se hablan. hace: cuanto hace que se vio al estereo; carga: enchufado, como en el auto. */
    static boolean conviene(boolean conectado, long hace, boolean carga) { return !conectado && hace > 7000 && (carga || hace < 15 * 60000L); }
    static boolean sobra(boolean conectado, long hace, boolean carga) { return !conectado && hace > 15 * 60000L && !carga; }

    @SuppressLint("MissingPermission") void vuelta(boolean quiere, boolean conectado, long ahora) {
        if (conectado) visto = ahora;
        if (!quiere || !sirve(c) || !permiso(c) || !Datos.p(c).getBoolean("rp_dada", false)) { if (arriba) bajar(); return; }
        if (visto == 0) visto = Math.max(1, ahora - 8000);
        long hace = ahora - visto;
        if (arriba) { if (sobra(conectado, hace, carga())) bajar(); return; }
        if (pidiendo || ahora < otra || !conviene(conectado, hace, carga())) return;
        otra = ahora + 45000;
        try {
            if (m == null) { m = (WifiP2pManager) c.getSystemService(Context.WIFI_P2P_SERVICE); canal = m.initialize(c, Looper.getMainLooper(), null); }
            if (canal == null) return;
            pidiendo = true;
            // Si quedo una de antes, primero se quita.
            m.removeGroup(canal, new WifiP2pManager.ActionListener() { @Override public void onSuccess() { crear(); } @Override public void onFailure(int r) { crear(); } });
        } catch (RuntimeException e) { pidiendo = false; }
    }
    @SuppressLint({"MissingPermission", "NewApi"}) private void crear() {
        String[] d = datos(c);
        try {
            m.createGroup(canal, new WifiP2pConfig.Builder().setNetworkName(d[0]).setPassphrase(d[1]).build(), new WifiP2pManager.ActionListener() {
                @Override public void onSuccess() { pidiendo = false; arriba = true; }
                @Override public void onFailure(int r) { pidiendo = false; } // zona WiFi prendida o radio ocupado: se intenta despues
            });
        } catch (RuntimeException e) { pidiendo = false; }
    }
    void bajar() { arriba = false; if (m != null && canal != null) try { m.removeGroup(canal, null); } catch (RuntimeException e) { /* ya no estaba */ } }
    private boolean carga() { Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); return i != null && i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0; }
}
