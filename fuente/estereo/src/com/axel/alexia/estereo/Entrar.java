package com.axel.alexia.estereo;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.wifi.p2p.WifiP2pConfig;
import android.net.wifi.p2p.WifiP2pManager;
import android.os.Build;
import android.os.Looper;

import org.json.JSONObject;

/** Entra solo a la red privada que hace el telefono. La clave ya la tiene guardada: no pregunta nada. */
final class Entrar {
    static final String CASA = "192.168.49.1:8787"; // el telefono siempre es este numero en su propia red
    private final Context c;
    private WifiP2pManager m;
    private WifiP2pManager.Channel canal;
    private long otra = 0;
    private int malas = 0;
    Entrar(Context c) { this.c = c; }

    static boolean sirve(Context c) { return Build.VERSION.SDK_INT >= 29 && c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT); }
    static boolean permiso(Context c) { return Build.VERSION.SDK_INT < 23 || c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED; }
    static boolean buenos(String red, String clave) { return red.matches("DIRECT-[A-Za-z0-9]{2}[A-Za-z0-9-]{0,22}") && clave.matches("[0-9a-f]{24}"); }
    /** Cada cuanto se intenta: seguido al principio, y si no hay nadie, cada 2 minutos. */
    static long espera(int malas) { return malas < 6 ? 15000 : malas < 15 ? 40000 : 120000; }

    /** Se llama desde un hilo aparte: tarda hasta 14 segundos. Regresa al telefono, o null. */
    @SuppressLint({"MissingPermission", "NewApi"}) Red.Telefono unir(String id) {
        long ahora = android.os.SystemClock.elapsedRealtime();
        SharedPreferences p = Enlazado.p(c);
        String red = p.getString("rp_red_" + id, ""), clave = p.getString("rp_clave_" + id, "");
        Red.Telefono t = quien(id);
        if (t != null) return t; // ya estaba adentro
        if (ahora < otra || !buenos(red, clave) || !sirve(c) || !permiso(c)) return null;
        otra = ahora + espera(++malas);
        try {
            if (m == null) { m = (WifiP2pManager) c.getSystemService(Context.WIFI_P2P_SERVICE); canal = m.initialize(c, Looper.getMainLooper(), null); }
            if (canal == null) return null;
            final boolean[] no = {false};
            m.connect(canal, new WifiP2pConfig.Builder().setNetworkName(red).setPassphrase(clave).build(), new WifiP2pManager.ActionListener() { @Override public void onSuccess() { } @Override public void onFailure(int r) { no[0] = true; } });
            for (int i = 0; i < 12 && !no[0]; i++) { Thread.sleep(700); t = quien(id); if (t != null) { malas = 0; otra = 0; return t; } }
            m.cancelConnect(canal, null);
        } catch (InterruptedException e) { return null; }
        catch (RuntimeException e) { /* este estereo no puede */ }
        return null;
    }
    private Red.Telefono quien(String id) {
        try {
            boolean hay = false; // solo se pregunta si de verdad hay una red de esas
            for (java.net.NetworkInterface n : java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())) for (java.net.InetAddress a : java.util.Collections.list(n.getInetAddresses())) if (String.valueOf(a.getHostAddress()).startsWith("192.168.49.")) hay = true;
            if (!hay) return null;
            JSONObject j = new JSONObject(Red.pedir("GET", CASA, "/hola", null).cuerpo);
            if (!j.getString("id").equals(id)) return null;
            Red.Telefono t = new Red.Telefono();
            t.id = id; t.nombre = j.getString("nombre"); t.direccion = CASA;
            return t;
        } catch (Exception e) { return null; }
    }
    void salir() { if (m != null && canal != null) try { m.removeGroup(canal, null); } catch (RuntimeException e) { /* no estaba */ } }
}
