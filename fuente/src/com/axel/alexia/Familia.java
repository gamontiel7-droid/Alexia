package com.axel.alexia;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** Los telefonos de la familia. Al servidor solo van: nombre, correo, version, cuando se abrio y los mensajes que se escriben a proposito. */
final class Familia {
    static final String CASA = "https://alexia-familia.gamontiel7.workers.dev";
    static final String NUEVO = "nuevo", DUENO = "dueno", FAMILIAR = "familia";
    static String rol(Context c) { return Datos.p(c).getString("fam_rol", DUENO); }
    static boolean familiar(Context c) { return rol(c).equals(FAMILIAR); }
    /** La primera vez: el telefono que ya traia a Alexia es del dueño; una instalacion nueva se registra. */
    static void empezar(Context c) {
        SharedPreferences p = Datos.p(c);
        if (!p.contains("fam_rol")) {
            boolean vieja = p.getAll().size() > 3;
            try { android.content.pm.PackageInfo i = c.getPackageManager().getPackageInfo(c.getPackageName(), 0); vieja |= i.lastUpdateTime - i.firstInstallTime > 60000; } catch (Exception e) { /* se decide con lo guardado */ }
            p.edit().putString("fam_rol", vieja ? DUENO : NUEVO).commit();
        }
        Yo.nombre = p.getString("yo_nombre", rol(c).equals(DUENO) ? "Axel" : "").trim();
        if (Yo.nombre.isEmpty()) Yo.nombre = "amigo";
    }
    static void llamarme(Context c, String n) { Datos.p(c).edit().putString("yo_nombre", n).apply(); Yo.nombre = n; }

    static List<String> funciones(Context c) { return lista(Datos.p(c).getString("fam_fun", "")); }
    static List<String> lista(String s) { List<String> l = new ArrayList<String>(); if (s.isEmpty()) return Funciones.BASE; try { JSONArray a = new JSONArray(s); for (int i = 0; i < a.length(); i++) l.add(a.getString(i)); } catch (JSONException e) { return Funciones.BASE; } return l; }
    static boolean enPausa(Context c) { return familiar(c) && !Datos.p(c).getBoolean("fam_activo", true); }
    /** Un familiar recién registrado espera a que el dueño lo apruebe; hasta entonces no tiene funciones. */
    static boolean aprobado(Context c) { return !familiar(c) || Datos.p(c).getBoolean("fam_aprobado", true); }
    static boolean pendiente(Context c) { return familiar(c) && !Datos.p(c).getBoolean("fam_aprobado", true); }
    static boolean tiene(Context c, String f) { return f.isEmpty() || !familiar(c) || aprobado(c) && Datos.p(c).getBoolean("fam_activo", true) && funciones(c).contains(f); }

    // ---------- Permiso para abrir cada app ----------
    /** El dueño ya las usa asi; a los demas se les pregunta la primera vez, app por app. */
    static boolean deja(Context c, String paquete) { return paquete == null || paquete.equals(c.getPackageName()) || !familiar(c) || Datos.p(c).getBoolean("abre_" + paquete, false); }
    static void dejar(Context c, String paquete, boolean si) { Datos.p(c).edit().putBoolean("abre_" + paquete, si).apply(); }

    // ---------- Servidor ----------
    static final class Falla extends Exception { final int codigo; Falla(int c, String m) { super(m); codigo = c; } }
    static JSONObject pedir(String metodo, String ruta, String llave, JSONObject cuerpo) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(CASA + ruta).openConnection();
        try {
            c.setRequestMethod(metodo); c.setConnectTimeout(9000); c.setReadTimeout(12000); c.setUseCaches(false);
            if (llave != null && !llave.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + llave);
            if (metodo.equals("POST")) { c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json; charset=utf-8"); c.getOutputStream().write((cuerpo == null ? "{}" : cuerpo.toString()).getBytes("UTF-8")); }
            int k = c.getResponseCode(); InputStream in = k < 400 ? c.getInputStream() : c.getErrorStream(); ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[8192]; int n;
            while (in != null && (n = in.read(x)) > 0 && b.size() < 600000) b.write(x, 0, n);
            JSONObject j; try { j = new JSONObject(b.toString("UTF-8")); } catch (JSONException e) { j = new JSONObject(); }
            if (k >= 400) throw new Falla(k, j.optString("error", "El servidor contestó " + k));
            return j;
        } catch (java.net.UnknownHostException e) { throw new Falla(0, "No hay internet"); } catch (java.net.SocketTimeoutException e) { throw new Falla(0, "El internet está muy lento. Intenta otra vez."); }
        finally { c.disconnect(); }
    }
    static void alta(Context c, String codigo, String nombre, String correo) throws Exception {
        JSONObject j = pedir("POST", "/alta", null, new JSONObject().put("codigo", codigo).put("nombre", nombre).put("correo", correo).put("version", Actualizador.version(c)));
        Datos.p(c).edit().putString("fam_rol", FAMILIAR).putString("fam_llave", j.getString("llave")).putString("fam_nombre", j.optString("nombre")).putString("fam_correo", j.optString("correo")).putString("fam_fun", j.getJSONArray("funciones").toString()).putBoolean("fam_activo", true).putBoolean("fam_aprobado", j.optBoolean("aprobado", true))
            .putBoolean("flotante", false).putBoolean("estereo", false).putBoolean("anotar", false).putBoolean("recibir", false).commit();
        llamarme(c, j.optString("nombre").split(" ")[0]);
    }
    static void soyDueno(Context c, String codigo) throws Exception { JSONObject j = pedir("POST", "/dueno", null, new JSONObject().put("codigo", codigo).put("nombre", Datos.nombre(c))); SharedPreferences.Editor e = Datos.p(c).edit().putString("panel_llave", j.getString("llave")).putString("fam_rol", DUENO); e.commit(); if (Yo.nombre.equals("amigo")) llamarme(c, "Axel"); }
    /** Trae lo que le activaron. Verdadero: cambio algo. Fuera del hilo principal. */
    static boolean traer(Context c) {
        if (!familiar(c)) return false;
        SharedPreferences p = Datos.p(c);
        try {
            JSONObject j = pedir("GET", "/mio?v=" + Actualizador.version(c), p.getString("fam_llave", ""), null);
            String f = j.getJSONArray("funciones").toString(); boolean a = j.optBoolean("activo", true), ap = j.optBoolean("aprobado", true);
            boolean cambio = !f.equals(p.getString("fam_fun", "")) && a || a != p.getBoolean("fam_activo", true) || ap != p.getBoolean("fam_aprobado", true);
            SharedPreferences.Editor e = p.edit().putBoolean("fam_activo", a).putBoolean("fam_aprobado", ap).putInt("fam_nuevos", j.optInt("nuevos")).putLong("fam_visto", System.currentTimeMillis());
            if (a) e.putString("fam_fun", f).putBoolean("estereo", f.contains("\"estereo\"")).putBoolean("recibir", f.contains("\"ubicacion\""));
            if (!f.contains("\"productividad\"")) e.putBoolean("anotar", false);
            e.commit();
            return cambio;
        } catch (Falla e) { if (e.codigo == 401) p.edit().putString("fam_rol", NUEVO).remove("fam_llave").commit(); return false; }
        catch (Exception e) { return false; }
    }
    /** Le escribe al que lo invito. */
    static void escribir(Context c, String t) throws Exception { pedir("POST", "/mensajes", Datos.p(c).getString("fam_llave", ""), new JSONObject().put("texto", t)); }
    /** El dueño revisa su panel: guarda mensajes nuevos y quién espera aprobación. Devuelve la firma (ids) de los pendientes, "" si no hay o no se pudo. Fuera del hilo principal. */
    static String revisarPanel(Context c) {
        String k = Datos.p(c).getString("panel_llave", ""); if (k.isEmpty()) return "";
        try {
            JSONArray l = pedir("GET", "/panel/lista", k, null).getJSONArray("personas");
            int n = 0, pend = 0; StringBuilder msg = new StringBuilder(), sig = new StringBuilder(), pde = new StringBuilder();
            for (int i = 0; i < l.length(); i++) {
                JSONObject o = l.getJSONObject(i);
                int x = o.optInt("nuevos"); n += x; if (x > 0) msg.append(msg.length() == 0 ? "" : ", ").append(o.optString("nombre"));
                if (!o.optBoolean("aprobado", true)) { pend++; sig.append(o.optString("id")).append(","); pde.append(pde.length() == 0 ? "" : ", ").append(o.optString("nombre")); }
            }
            Datos.p(c).edit().putInt("panel_nuevos", n).putString("panel_de", msg.toString()).putInt("panel_pend", pend).putString("panel_pend_de", pde.toString()).apply();
            return sig.toString();
        } catch (Exception e) { return ""; }
    }
    /** Cuantos mensajes nuevos hay de la familia; -1 si no se pudo. */
    static int nuevos(Context c) {
        String k = Datos.p(c).getString("panel_llave", ""); if (k.isEmpty()) return -1;
        try { JSONArray l = pedir("GET", "/panel/lista", k, null).getJSONArray("personas"); int n = 0; StringBuilder s = new StringBuilder(); for (int i = 0; i < l.length(); i++) { int x = l.getJSONObject(i).optInt("nuevos"); n += x; if (x > 0) s.append(s.length() == 0 ? "" : ", ").append(l.getJSONObject(i).optString("nombre")); } Datos.p(c).edit().putInt("panel_nuevos", n).putString("panel_de", s.toString()).apply(); return n; } catch (Exception e) { return -1; }
    }
    private Familia() { }
}
