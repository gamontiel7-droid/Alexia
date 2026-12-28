package com.axel.alexia;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recibe los SMS de emergencia de otra Alexia: saca quién, cuándo y dónde, y guarda el rastro para irlo mapeando. */
final class Sos {
    static final class Ping { String quien = "", numero = "", hora = ""; double la, lo; boolean coords, es; long cuando; }

    /** Lee un SMS. es=false si no es un aviso de emergencia de Alexia. */
    static Ping leer(String cuerpo, String numero, long cuando) {
        Ping p = new Ping(); p.numero = numero == null ? "" : numero; p.cuando = cuando;
        if (cuerpo == null) return p;
        String c = cuerpo.replace('\n', ' ');
        if (!Pattern.compile("\\bEMERGENCIA\\b").matcher(c).find()) return p;
        Matcher mm = Pattern.compile("maps\\.google\\.com/\\?q=(-?\\d{1,2}\\.\\d+),(-?\\d{1,3}\\.\\d+)").matcher(c);
        if (mm.find()) { try { p.la = Double.parseDouble(mm.group(1)); p.lo = Double.parseDouble(mm.group(2)); p.coords = true; } catch (NumberFormatException e) { /* sin coords */ } }
        // Para que sea de Alexia y no un texto cualquiera que diga "emergencia": lleva coordenadas, o las frases del aviso.
        if (!p.coords && !c.contains("Necesito ayuda") && !c.contains("Sigue la EMERGENCIA")) return p;
        Matcher q = Pattern.compile("EMERGENCIA de ([^.]+?)\\.").matcher(c); if (q.find()) p.quien = q.group(1).trim();
        Matcher h = Pattern.compile("\\((\\d{1,2}:\\d{2})\\)").matcher(c); if (h.find()) p.hora = h.group(1);
        p.es = true; return p;
    }

    // ---------- El rastro guardado (para el mapeo) ----------
    static List<Ping> rastro(Context c) {
        List<Ping> l = new ArrayList<Ping>();
        try { JSONArray a = new JSONArray(Datos.p(c).getString("sos_rastro", "[]"));
            for (int i = 0; i < a.length(); i++) { JSONObject j = a.getJSONObject(i); Ping p = new Ping(); p.quien = j.optString("q"); p.numero = j.optString("n"); p.hora = j.optString("h"); p.la = j.optDouble("la"); p.lo = j.optDouble("lo"); p.coords = j.optBoolean("c"); p.cuando = j.optLong("t"); p.es = true; l.add(p); } } catch (Exception e) { /* vacio */ }
        return l;
    }
    static void guardar(Context c, Ping p) {
        List<Ping> l = rastro(c);
        // Si es viejo (más de 2 horas desde el último), empieza un rastro nuevo.
        if (!l.isEmpty() && p.cuando - l.get(l.size() - 1).cuando > 2 * 3600000L && !l.get(l.size() - 1).numero.equals(p.numero)) l.clear();
        l.add(p);
        while (l.size() > 60) l.remove(0);
        JSONArray a = new JSONArray();
        try { for (Ping x : l) a.put(new JSONObject().put("q", x.quien).put("n", x.numero).put("h", x.hora).put("la", x.la).put("lo", x.lo).put("c", x.coords).put("t", x.cuando)); } catch (Exception e) { return; }
        Datos.p(c).edit().putString("sos_rastro", a.toString()).apply();
    }
    static void limpiar(Context c) { Datos.p(c).edit().remove("sos_rastro").apply(); }
    /** El último con coordenadas, para abrir el mapa. */
    static Ping ultimoConLugar(List<Ping> l) { for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).coords) return l.get(i); return null; }
    private Sos() { }
}
