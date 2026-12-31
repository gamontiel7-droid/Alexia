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
    // Nombres grabados por el usuario: uno por archivo. Sin elegir ninguno, responde a "Alexa" y "Alexia".
    static String llamado(Context c) { String n = p(c).getString("llamado", ""); return n.isEmpty() ? "Alexa" : n; }
    static java.io.File archivoNombre(Context c, String n) {
        return new java.io.File(new java.io.File(c.getFilesDir(), "nombres"), android.util.Base64.encodeToString(n.getBytes(java.nio.charset.StandardCharsets.UTF_8), android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING));
    }
    static java.util.List<String> nombres(Context c) {
        java.util.List<String> r = new java.util.ArrayList<String>();
        String[] l = new java.io.File(c.getFilesDir(), "nombres").list();
        if (l != null) for (String s : l) try { r.add(new String(android.util.Base64.decode(s, android.util.Base64.URL_SAFE), java.nio.charset.StandardCharsets.UTF_8)); } catch (RuntimeException e) { /* otro archivo */ }
        java.util.Collections.sort(r);
        return r;
    }
    static void guardarNombre(Context c, String n, float[] m) throws java.io.IOException {
        java.io.File f = archivoNombre(c, n);
        f.getParentFile().mkdirs();
        java.io.DataOutputStream o = new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream(f)));
        try { for (float x : m) o.writeFloat(x); } finally { o.close(); }
    }
    // Como suena cada nombre, en numeros: con esto se le puede enseñar mas sin empezar de nuevo. No es audio.
    private static java.io.File archivoRasgos(Context c, String n) { return new java.io.File(new java.io.File(c.getFilesDir(), "rasgos"), archivoNombre(c, n).getName()); }
    static void borrarNombre(Context c, String n) { archivoNombre(c, n).delete(); archivoRasgos(c, n).delete(); }
    static List<float[]> rasgos(Context c, String n) {
        List<float[]> r = new ArrayList<float[]>();
        try {
            java.io.DataInputStream d = new java.io.DataInputStream(new java.io.BufferedInputStream(new java.io.FileInputStream(archivoRasgos(c, n)), 1 << 16));
            try { int k = d.readInt(); for (int i = 0; i < k; i++) { float[] f = new float[1536]; for (int j = 0; j < 1536; j++) f[j] = d.readFloat(); r.add(f); } } finally { d.close(); }
        } catch (java.io.IOException e) { r.clear(); }
        return r;
    }
    static void guardarRasgos(Context c, String n, List<float[]> l) throws java.io.IOException {
        java.io.File f = archivoRasgos(c, n);
        f.getParentFile().mkdirs();
        java.io.DataOutputStream o = new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream(f), 1 << 16));
        try { o.writeInt(l.size()); for (float[] x : l) for (float y : x) o.writeFloat(y); } finally { o.close(); }
    }
    /** null: usa el nombre de fabrica. */
    static float[] modelo(Context c) {
        String n = p(c).getString("llamado", "");
        if (n.isEmpty()) return null;
        float[] m = new float[1537];
        try {
            java.io.DataInputStream d = new java.io.DataInputStream(new java.io.BufferedInputStream(new java.io.FileInputStream(archivoNombre(c, n))));
            try { for (int i = 0; i < m.length; i++) m[i] = d.readFloat(); } finally { d.close(); }
            return m;
        } catch (java.io.IOException e) { return null; } // un fallo de lectura NO debe borrar tu nombre: se usa el modelo de fábrica esta vez y se conserva el nombre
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
