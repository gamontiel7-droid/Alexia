package com.axel.alexia;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** Las canciones que Alexia va juntando por momento, y las listas que pide Axel. Guarda nombres y claves de Spotify, no musica. */
final class Listas {
    static final int TOPE = 120;
    private final Context c;
    Listas(Context c) { this.c = c; }

    private JSONObject todo() { try { return new JSONObject(Datos.p(c).getString("listas", "{}")); } catch (JSONException e) { return new JSONObject(); } }
    private void guardar(JSONObject j) { Datos.p(c).edit().putString("listas", j.toString()).commit(); }
    private static String llave(JSONObject t, String nombre) {
        String n = Comandos.limpiar(nombre);
        String parecida = null;
        for (Iterator<String> i = t.keys(); i.hasNext(); ) { String k = i.next(), x = Comandos.limpiar(k); if (x.equals(n)) return k; if (n.length() > 3 && (x.contains(n) || n.contains(x) && x.length() > 3)) parecida = k; }
        return parecida;
    }
    synchronized List<String> nombres() { List<String> l = new ArrayList<String>(); for (Iterator<String> i = todo().keys(); i.hasNext(); ) l.add(i.next()); Collections.sort(l); return l; }
    synchronized String existe(String nombre) { return llave(todo(), nombre); }
    synchronized int cuantas(String nombre) { return canciones(nombre).size(); }
    /** Cada una: {uri, titulo, artista}. */
    synchronized List<String[]> canciones(String nombre) {
        List<String[]> l = new ArrayList<String[]>();
        JSONObject t = todo();
        String k = llave(t, nombre);
        JSONArray a = k == null ? null : t.optJSONObject(k).optJSONArray("c");
        for (int i = 0; a != null && i < a.length(); i++) { JSONArray x = a.optJSONArray(i); if (x != null) l.add(new String[]{x.optString(0), x.optString(1), x.optString(2)}); }
        return l;
    }
    /** Suma sin repetir; dice cuantas eran nuevas. sola: la va juntando Alexia. */
    synchronized int sumar(String nombre, List<String[]> cs, boolean sola) {
        try {
            JSONObject t = todo();
            String k = llave(t, nombre);
            if (k == null) { k = nombre.trim(); t.put(k, new JSONObject().put("sola", sola).put("c", new JSONArray())); }
            JSONArray a = t.getJSONObject(k).getJSONArray("c"), no = t.getJSONObject(k).optJSONArray("no");
            int n = 0;
            for (String[] x : cs) {
                boolean ya = no != null && no.toString().contains("\"" + x[0].replace("/", "\\/") + "\"");
                for (int i = 0; i < a.length() && !ya; i++) ya = a.getJSONArray(i).optString(0).equals(x[0]) || Comandos.limpiar(a.getJSONArray(i).optString(1) + a.getJSONArray(i).optString(2)).equals(Comandos.limpiar(x[1] + x[2]));
                if (!ya) { a.put(new JSONArray().put(x[0]).put(x[1]).put(x[2])); n++; }
            }
            while (a.length() > TOPE) a.remove(0);
            guardar(t);
            return n;
        } catch (JSONException e) { return 0; }
    }
    /** La quita de todas las listas donde este y no la vuelve a meter sola. */
    synchronized int quitar(String uri, String titulo) {
        int n = 0;
        try {
            JSONObject t = todo();
            for (Iterator<String> i = t.keys(); i.hasNext(); ) {
                JSONObject l = t.getJSONObject(i.next());
                JSONArray a = l.getJSONArray("c");
                for (int k = a.length() - 1; k >= 0; k--) if (a.getJSONArray(k).optString(0).equals(uri) || Comandos.limpiar(a.getJSONArray(k).optString(1)).equals(Comandos.limpiar(titulo))) {
                    JSONArray no = l.optJSONArray("no"); if (no == null) l.put("no", no = new JSONArray());
                    no.put(a.getJSONArray(k).optString(0)); a.remove(k); n++;
                }
            }
            if (n > 0) guardar(t);
        } catch (JSONException e) { /* queda como estaba */ }
        return n;
    }
    synchronized void borrar(String nombre) { JSONObject t = todo(); String k = llave(t, nombre); if (k != null) { t.remove(k); guardar(t); } }
    synchronized String enSpotify(String nombre) { JSONObject t = todo(); String k = llave(t, nombre); return k == null ? "" : t.optJSONObject(k).optString("id"); }
    synchronized void enSpotify(String nombre, String id) { try { JSONObject t = todo(); String k = llave(t, nombre); if (k != null) { t.getJSONObject(k).put("id", id); guardar(t); } } catch (JSONException e) { /* se crea otra vez */ } }
}
