package com.axel.alexia;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;

import org.json.JSONObject;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Mantiene a este telefono localizable por los otros telefonos de Axel y cumple lo que le manden: sonar, o marcarse como robado. */
final class Buscar {
    private final Voz v;
    private final Handler h;
    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private volatile Grupo grupo;
    private volatile boolean ocupado, cerrado;
    private String dicho = "";
    private long dichoHora = 0, muestra = 0;

    Buscar(Voz v, Handler h) {
        this.v = v; this.h = h;
        if (robado()) v.aux.robo(true);
        h.postDelayed(vuelta, 4000);
    }
    void cerrar() { cerrado = true; h.removeCallbacks(vuelta); hilo.shutdownNow(); }
    private SharedPreferences p() { return Datos.p(v); }
    boolean robado() { return p().getBoolean("robado", false); }
    /** Cambio el codigo en la pantalla. */
    void recargar() { grupo = null; dicho = ""; ya(); }
    void ya() { h.removeCallbacks(vuelta); h.post(vuelta); }

    private final Runnable vuelta = new Runnable() { @Override public void run() {
        if (cerrado) return;
        h.removeCallbacks(this);
        final String c = p().getString("gr_codigo", "");
        if (c.isEmpty()) { h.postDelayed(this, 60000); return; }
        ubicar();
        if (!ocupado) {
            ocupado = true;
            final JSONObject e = estado(v, v.sonar.activo, robado() ? v.aux.liga() : "");
            final String k = clave(e);
            final long ahora = System.currentTimeMillis();
            final boolean nuevo = !k.equals(dicho) || ahora - dichoHora > 30 * 60000L;
            try { hilo.execute(new Runnable() { @Override public void run() {
                try {
                    if (grupo == null) grupo = new Grupo(c, Vivo.CASA);
                    final Grupo g = grupo;
                    final String[] r = g.reportar(Datos.id(v), nuevo ? e : null);
                    final long n = Long.parseLong(r[0]);
                    final JSONObject o = r[1].isEmpty() || n == p().getLong("gr_n", 0) ? null : g.orden(r[1], Datos.id(v));
                    h.post(new Runnable() { @Override public void run() {
                        if (cerrado) return;
                        if (nuevo) { dicho = k; dichoHora = ahora; }
                        if (o != null) { p().edit().putLong("gr_n", n).commit(); cumplir(o); }
                    } });
                } catch (Exception x) { /* sin internet: a la siguiente */ }
                ocupado = false;
            } }); } catch (RuntimeException x) { ocupado = false; }
        }
        h.postDelayed(this, v.sonar.activo || robado() ? 20000 : conDatos() ? 60000 : 30000);
    } };
    /** Con datos moviles pregunta menos seguido para cuidar la pila. */
    private boolean conDatos() { try { return ((ConnectivityManager) v.getSystemService(Context.CONNECTIVITY_SERVICE)).isActiveNetworkMetered(); } catch (RuntimeException e) { return true; } }

    private static String clave(JSONObject e) { return e.optString("nombre") + e.optBoolean("robado") + e.optBoolean("suena") + e.optString("liga") + e.optLong("lt") + "b" + (e.optInt("b") <= 5 ? 0 : e.optInt("b") <= 15 ? 1 : 2); }
    static JSONObject estado(Context c, boolean suena, String liga) {
        SharedPreferences p = Datos.p(c);
        JSONObject j = new JSONObject();
        try {
            j.put("nombre", Datos.nombre(c)).put("b", ((BatteryManager) c.getSystemService(Context.BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)).put("robado", p.getBoolean("robado", false)).put("suena", suena).put("liga", liga);
            String[] l = p.getString("ult_lugar", "").split(",");
            if (l.length == 4) j.put("la", Double.parseDouble(l[0])).put("lo", Double.parseDouble(l[1])).put("p", Double.parseDouble(l[2])).put("lt", Long.parseLong(l[3]));
        } catch (Exception e) { /* va lo que haya */ }
        return j;
    }

    private void cumplir(JSONObject o) {
        String a = o.optString("a");
        long t = o.optLong("t");
        if (a.equals("suena")) { if (Math.abs(System.currentTimeMillis() - t) < 15 * 60000L) v.sonar.empezar(); } // si estuvo sin internet, no suena horas despues
        else if (a.equals("calla")) v.sonar.callar();
        else if (t > p().getLong("gr_t", 0) && (a.equals("robado") || a.equals("normal"))) {
            p().edit().putLong("gr_t", t).commit();
            robado(a.equals("robado"), o.optString("m"));
        }
        ya();
    }
    /** Robado: mapa en vivo y fotos para los otros telefonos, y un aviso en su pantalla. */
    void robado(boolean si, String mensaje) {
        p().edit().putBoolean("robado", si).putString("gr_mensaje", mensaje.length() > 120 ? mensaje.substring(0, 120) : mensaje).commit();
        v.aux.robo(si);
        if (si) v.lanzar(new Intent(v, Hallame.class).putExtra("modo", Hallame.PERDIDO), "Alexia"); else v.sonar.callar();
        v.avisarPerdido(si);
        ya();
    }

    // ---------- Ultima ubicacion: una cada 15 minutos, casi siempre por la red para no gastar pila ----------
    private void ubicar() {
        if (!Telefono.tiene(v, Manifest.permission.ACCESS_FINE_LOCATION)) return;
        long ahora = System.currentTimeMillis();
        if (Math.abs(ahora - muestra) < (robado() ? 60000 : 15 * 60000L)) return;
        muestra = ahora;
        LocationManager m = (LocationManager) v.getSystemService(Context.LOCATION_SERVICE);
        for (String x : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) try { guardar(m.getLastKnownLocation(x)); } catch (RuntimeException e) { /* ese no esta */ }
        try { m.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, oyente, h.getLooper()); } catch (RuntimeException e) { /* queda la ultima */ }
    }
    private final LocationListener oyente = new LocationListener() {
        @Override public void onLocationChanged(Location l) { guardar(l); }
        @Override public void onStatusChanged(String s, int i, Bundle b) { }
        @Override public void onProviderEnabled(String s) { }
        @Override public void onProviderDisabled(String s) { }
    };
    private void guardar(Location l) {
        if (l == null) return;
        String[] a = p().getString("ult_lugar", "").split(",");
        if (a.length == 4) try { if (l.getTime() <= Long.parseLong(a[3])) return; } catch (NumberFormatException e) { /* se reemplaza */ }
        p().edit().putString("ult_lugar", String.format(java.util.Locale.US, "%.6f,%.6f,%.0f,%d", l.getLatitude(), l.getLongitude(), l.getAccuracy(), l.getTime())).apply();
    }

    // ---------- Por voz: "haz sonar mi otro telefono" ----------
    void otro(final String nombre) {
        final String c = p().getString("gr_codigo", "");
        if (c.isEmpty()) { v.decir("Primero une tus teléfonos en Ajustes, Encontrar mis teléfonos.", null, false); return; }
        try { hilo.execute(new Runnable() { @Override public void run() {
            String r;
            try {
                if (grupo == null) grupo = new Grupo(c, Vivo.CASA);
                List<Grupo.Equipo> l = grupo.lista();
                Grupo.Equipo uno = null;
                int hay = 0;
                for (Grupo.Equipo e : l) if (!e.id.equals(Datos.id(v))) { hay++; if (!nombre.isEmpty() && Agenda.puntos(e.nombre, nombre) >= 60) uno = e; }
                StringBuilder s = new StringBuilder();
                for (Grupo.Equipo e : l) if (!e.id.equals(Datos.id(v)) && (uno == null || e == uno)) { grupo.mandar(e.id, "suena", Datos.nombre(v), "", System.currentTimeMillis()); s.append(s.length() > 0 ? " y " : "").append(e.nombre); }
                r = hay == 0 ? "No hay otro teléfono unido. Ponle el código en Ajustes." : "Ya le avisé a " + s + ". Si tiene internet, suena en menos de un minuto.";
            } catch (Exception e) { r = "No pude avisarle. Revisa tu internet."; }
            final String q = r;
            h.post(new Runnable() { @Override public void run() { if (!cerrado) v.decir(q, null, false); } });
        } }); } catch (RuntimeException e) { /* cerrando */ }
    }
}
