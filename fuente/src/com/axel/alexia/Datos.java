package com.axel.alexia;

import android.content.Context;
import android.content.SharedPreferences;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Ajustes guardados solo en este telefono. */
final class Datos {
    static final int PUERTO = 8787;
    static final String PRODUCTIVIDAD = "https://productividad-axelrod.pages.dev";
    static SharedPreferences p(Context c) { return c.getSharedPreferences("ajustes", Context.MODE_PRIVATE); }

    static String codigo(Context c) {
        String s = p(c).getString("codigo", "");
        if (s.length() != 6) {
            s = String.valueOf(100000 + new SecureRandom().nextInt(900000));
            p(c).edit().putString("codigo", s).apply();
        }
        return s;
    }

    static String azar() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 255));
        return s.toString();
    }
    /** Identificador de este telefono para el estereo; no sirve para entrar. */
    static String id(Context c) {
        String s = p(c).getString("id", "");
        if (s.length() != 16) { s = azar().substring(0, 16); p(c).edit().putString("id", s).apply(); }
        return s;
    }
    /** Clave que Productividad acepta una vez, para que nadie mas le meta datos con un enlace. */
    static String claveEnlace(Context c) {
        String s = p(c).getString("clave_enlace", "");
        if (s.length() != 32) { s = azar(); p(c).edit().putString("clave_enlace", s).apply(); }
        return s;
    }
    static String nombre(Context c) {
        String n = android.provider.Settings.Global.getString(c.getContentResolver(), "device_name");
        return n == null || n.isEmpty() ? android.os.Build.MODEL : n;
    }

    /** Direcciones de red local del telefono (WiFi o zona WiFi). */
    static List<String> direcciones() {
        List<String> r = new ArrayList<String>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String nom = n.getName().toLowerCase(Locale.ROOT);
                if (!n.isUp() || n.isLoopback() || nom.startsWith("rmnet") || nom.startsWith("ccmni") || nom.startsWith("tun") || nom.startsWith("pdp") || nom.startsWith("v4-")) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) r.add("http://" + a.getHostAddress() + ":" + PUERTO);
            }
        } catch (Exception e) { /* sin red */ }
        return r;
    }
}
