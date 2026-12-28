package com.axel.alexia;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;
import android.os.Build;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** WiFi gratis de emergencia: cuando se queda sin internet, se engancha solo a las redes ABIERTAS (sin contraseña) que haya cerca.
 *  Nunca entra a una red con candado ni descifra contraseñas: solo usa las que están abiertas para todos. */
final class Gratis {
    /** Una red sin candado: está abierta para quien sea. Las que traen WEP, WPA, PSK, EAP o SAE tienen contraseña y se dejan en paz. */
    static boolean abierta(String capacidades) {
        String c = capacidades == null ? "" : capacidades.toUpperCase(Locale.ROOT);
        if (c.contains("WEP") || c.contains("WPA") || c.contains("PSK") || c.contains("EAP") || c.contains("SAE")) return false;
        // OWE es "abierta pero cifrada": también sirve y no pide contraseña.
        return true;
    }
    static final class Red { final String ssid; final int nivel; Red(String s, int n) { ssid = s; nivel = n; } }
    /** De las abiertas que se ven, las de mejor señal, sin repetir ni vacías, hasta 'max'. */
    static List<String> mejores(List<Red> vistas, int max) {
        Collections.sort(vistas, new Comparator<Red>() { @Override public int compare(Red a, Red b) { return b.nivel - a.nivel; } });
        List<String> r = new ArrayList<String>();
        for (Red x : vistas) { if (x.ssid == null) continue; String s = x.ssid.trim().replaceAll("^\"|\"$", ""); if (s.isEmpty() || s.equals("<unknown ssid>") || r.contains(s)) continue; r.add(s); if (r.size() >= max) break; }
        return r;
    }

    static boolean activo(Context c) { return Datos.p(c).getBoolean("wifi_gratis", false); }
    static String estado(Context c) { return Datos.p(c).getString("gratis_estado", ""); }
    /** Si ahorita hay internet de verdad (datos o cualquier WiFi ya conectado y navegando). */
    static boolean hayInternet(Context c) {
        try { android.net.ConnectivityManager m = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE); android.net.NetworkCapabilities k = m.getNetworkCapabilities(m.getActiveNetwork()); return k != null && k.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED); } catch (RuntimeException e) { return true; }
    }
    /** El SSID de la red WiFi en la que estás, si es abierta (para pasársela al estéreo). Vacío si no es abierta o no hay. */
    static String ssidAbiertoActual(Context c) {
        try {
            WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (w == null || !w.isWifiEnabled()) return "";
            android.net.wifi.WifiInfo i = w.getConnectionInfo(); if (i == null || i.getSSID() == null) return "";
            String s = i.getSSID().replaceAll("^\"|\"$", ""); if (s.isEmpty() || s.equals("<unknown ssid>")) return "";
            for (ScanResult r : w.getScanResults()) if (s.equals(r.SSID) && abierta(r.capabilities)) return s;
            return "";
        } catch (RuntimeException e) { return ""; }
    }
    /** Conectado a un WiFi que pide aceptar o registrarse (portal) antes de dar internet. */
    static boolean portal(Context c) {
        try { android.net.ConnectivityManager m = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkCapabilities k = m.getNetworkCapabilities(m.getActiveNetwork());
            return k != null && k.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) && !k.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) && k.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        } catch (RuntimeException e) { return false; }
    }
    /** El telefono ya esta en una de las redes gratis que sugerimos. */
    static boolean enGratis(Context c) {
        try { WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE); android.net.wifi.WifiInfo i = w.getConnectionInfo(); if (i == null) return false; String s = i.getSSID(); if (s == null) return false; s = s.replaceAll("^\"|\"$", ""); return ("\n" + Datos.p(c).getString("gratis_sug", "") + "\n").contains("\n" + s + "\n"); } catch (RuntimeException e) { return false; }
    }

    /** Corre cada tanto. Si está prendido y no hay internet, le sugiere a Android las redes abiertas cercanas para que se conecte solo.
     *  Todo el proceso es interno: no abre pantallas ni habla. Solo deja un estado para la pantalla de Datos y WiFi. */
    static void revisar(Context c) {
        SharedPreferences p = Datos.p(c);
        if (Build.VERSION.SDK_INT < 29 || !p.getBoolean("wifi_gratis", false)) { limpiar(c); return; }
        WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (w == null || !w.isWifiEnabled()) { fija(p, "Prende el WiFi para que pueda buscar redes gratis."); return; }
        if (hayInternet(c)) { p.edit().putBoolean("gratis_portal", false).apply(); fija(p, enGratis(c) ? "Conectado a WiFi gratis. No metas datos importantes aquí." : "Tienes internet. Vigilando por si se cae."); return; }
        if (portal(c)) { p.edit().putBoolean("gratis_portal", true).apply(); fija(p, "Hay WiFi gratis, pero esta red pide que te registres o aceptes. Ábrela para entrar; no meto tus datos."); return; }
        p.edit().putBoolean("gratis_portal", false).apply();
        try { w.startScan(); } catch (RuntimeException e) { /* Android limita los escaneos; se usa el último */ }
        List<Red> abiertas = new ArrayList<Red>();
        try { for (ScanResult s : w.getScanResults()) if (abierta(s.capabilities)) abiertas.add(new Red(s.SSID, s.level)); } catch (RuntimeException e) { fija(p, "Para buscar WiFi necesito que el GPS esté encendido."); return; }
        List<String> top = mejores(abiertas, 5);
        if (top.isEmpty()) { fija(p, "Sin datos. Buscando WiFi gratis cerca…"); return; }
        List<WifiNetworkSuggestion> nueva = new ArrayList<WifiNetworkSuggestion>();
        for (String s : top) nueva.add(new WifiNetworkSuggestion.Builder().setSsid(s).build());
        try { w.removeNetworkSuggestions(viejas(p)); w.addNetworkSuggestions(nueva); } catch (RuntimeException e) { /* Android no lo permitió */ }
        StringBuilder g = new StringBuilder(); for (String s : top) g.append(g.length() == 0 ? "" : "\n").append(s);
        p.edit().putString("gratis_sug", g.toString()).putString("gratis_estado", "Sin datos. Intentando conectar a WiFi gratis cercano…").apply();
    }
    private static void fija(SharedPreferences p, String s) { if (!s.equals(p.getString("gratis_estado", ""))) p.edit().putString("gratis_estado", s).apply(); }
    private static List<WifiNetworkSuggestion> viejas(SharedPreferences p) {
        List<WifiNetworkSuggestion> l = new ArrayList<WifiNetworkSuggestion>(); String s = p.getString("gratis_sug", "");
        if (!s.isEmpty()) for (String x : s.split("\n")) if (!x.trim().isEmpty()) l.add(new WifiNetworkSuggestion.Builder().setSsid(x).build());
        return l;
    }
    /** Al apagarlo: le quita a Android las redes gratis que le habíamos sugerido. */
    static void limpiar(Context c) {
        SharedPreferences p = Datos.p(c); if (!p.contains("gratis_sug") && !p.contains("gratis_estado")) return;
        if (Build.VERSION.SDK_INT >= 29) try { WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE); if (w != null) w.removeNetworkSuggestions(viejas(p)); } catch (RuntimeException e) { /* nada que quitar */ }
        p.edit().remove("gratis_sug").remove("gratis_estado").remove("gratis_portal").apply();
    }
    private Gratis() { }
}
