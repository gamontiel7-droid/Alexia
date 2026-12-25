package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/** Recuerda la musica que le gusta a Axel. Se guarda solo en este telefono. */
final class Gustos {
    private final SpotifyWeb.Almacen a;
    private JSONObject j;

    Gustos(SpotifyWeb.Almacen a) {
        this.a = a;
        try { j = new JSONObject(a.leer("gustos")); } catch (Exception e) { j = new JSONObject(); }
    }

    /** Suma o resta a un artista o estilo. */
    synchronized void anotar(String que, int puntos) {
        String k = que == null ? "" : que.trim();
        if (k.isEmpty() || k.length() > 80) return;
        try {
            String clave = k;
            for (Iterator<String> i = j.keys(); i.hasNext(); ) { String x = i.next(); if (Comandos.limpiar(x).equals(Comandos.limpiar(k))) clave = x; }
            int v = Math.max(-10, Math.min(30, j.optInt(clave) + puntos));
            if (v == 0) j.remove(clave); else j.put(clave, v);
            while (j.length() > 80) { // olvida lo menos importante
                String menor = null;
                for (Iterator<String> i = j.keys(); i.hasNext(); ) { String x = i.next(); if (!x.equals(clave) && (menor == null || Math.abs(j.optInt(x)) < Math.abs(j.optInt(menor)))) menor = x; }
                j.remove(menor);
            }
            a.guardar("gustos", j.toString());
        } catch (Exception e) { /* no se guarda esta vez */ }
    }

    synchronized List<String> favoritos() { return lista(true); }
    synchronized List<String> no() { return lista(false); }
    synchronized boolean evita(String artista) {
        for (String s : lista(false)) if (Comandos.limpiar(s).equals(Comandos.limpiar(artista))) return true;
        return false;
    }

    private List<String> lista(final boolean si) {
        List<String> l = new ArrayList<String>();
        for (Iterator<String> i = j.keys(); i.hasNext(); ) { String x = i.next(); int v = j.optInt(x); if (si ? v > 0 : v <= -3) l.add(x); }
        Collections.sort(l, new Comparator<String>() { @Override public int compare(String x, String y) { return Integer.compare(Math.abs(j.optInt(y)), Math.abs(j.optInt(x))); } });
        return l.size() > 12 ? new ArrayList<String>(l.subList(0, 12)) : l;
    }

    String resumen() {
        List<String> s = favoritos(), n = no();
        return (s.isEmpty() ? "" : "Le gusta: " + unir(s) + ". ") + (n.isEmpty() ? "" : "NO poner: " + unir(n) + ".");
    }
    static String unir(List<String> l) { StringBuilder b = new StringBuilder(); for (String s : l) b.append(b.length() == 0 ? "" : ", ").append(s); return b.toString(); }
    synchronized void olvidar() { j = new JSONObject(); a.guardar("gustos", ""); }
}
