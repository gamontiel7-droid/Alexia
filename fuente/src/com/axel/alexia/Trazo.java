package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Un trazo del dibujo hecho a mano. Se guarda ligero: solo los puntos que hacen falta. */
final class Trazo {
    final int color; final float grueso; final boolean lleno; final List<float[]> p = new ArrayList<float[]>();
    Trazo(int color, float grueso, boolean lleno) { this.color = color; this.grueso = grueso; this.lleno = lleno; }
    void punto(float x, float y) { if (p.isEmpty() || Math.hypot(p.get(p.size() - 1)[0] - x, p.get(p.size() - 1)[1] - y) > 1.5) p.add(new float[]{x, y}); }
    /** Con el borrador se quita el trazo que se toque. */
    boolean toca(float x, float y, float cerca) {
        for (int i = 0; i < p.size(); i++) { float[] a = p.get(Math.max(0, i - 1)), b = p.get(i); if (lejos(x, y, a, b) < cerca + grueso / 2) return true; }
        return false;
    }
    private static double lejos(float x, float y, float[] a, float[] b) {
        double dx = b[0] - a[0], dy = b[1] - a[1], l = dx * dx + dy * dy, k = l == 0 ? 0 : Math.max(0, Math.min(1, ((x - a[0]) * dx + (y - a[1]) * dy) / l));
        return Math.hypot(x - a[0] - k * dx, y - a[1] - k * dy);
    }
    /** Quita los puntos que casi no cambian la forma. */
    static List<float[]> simple(List<float[]> l, double e) {
        if (l.size() < 3) return new ArrayList<float[]>(l);
        int m = 0; double max = 0;
        for (int i = 1; i < l.size() - 1; i++) { double d = lejos(l.get(i)[0], l.get(i)[1], l.get(0), l.get(l.size() - 1)); if (d > max) { max = d; m = i; } }
        List<float[]> r = new ArrayList<float[]>();
        if (max <= e) { r.add(l.get(0)); r.add(l.get(l.size() - 1)); return r; }
        r.addAll(simple(new ArrayList<float[]>(l.subList(0, m + 1)), e)); r.remove(r.size() - 1);
        r.addAll(simple(new ArrayList<float[]>(l.subList(m, l.size())), e));
        return r;
    }
    /** El personaje con ese dibujo por cuerpo, acomodado al tamaño de los demas. Vacio si no hay nada dibujado. */
    static String personaje(List<Trazo> l, boolean conCara, String nombre) {
        float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f; int fuerte = 0xFF3A86FF; double mucho = 0;
        for (Trazo t : l) {
            float a = 1e9f, b = 1e9f, c = -1e9f, d = -1e9f;
            for (float[] q : t.p) { a = Math.min(a, q[0]); b = Math.min(b, q[1]); c = Math.max(c, q[0]); d = Math.max(d, q[1]); }
            x0 = Math.min(x0, a); y0 = Math.min(y0, b); x1 = Math.max(x1, c); y1 = Math.max(y1, d);
            double area = t.lleno ? (c - a) * (d - b) : (c - a + d - b) * t.grueso; int k = t.color & 0xFFFFFF;
            if (area > mucho && k != 0xFFFFFF && k != 0x14101F) { mucho = area; fuerte = t.color; }
        }
        if (l.isEmpty() || x1 - x0 < 8 && y1 - y0 < 8) return "";
        float s = Math.min(116 / Math.max(1, x1 - x0), 126 / Math.max(1, y1 - y0)), mx = (x0 + x1) / 2;
        for (double e = 1; e < 9; e *= 1.6) try {
            JSONArray z = new JSONArray(); int n = 0;
            for (int i = Math.max(0, l.size() - 90); i < l.size(); i++) {
                Trazo t = l.get(i); JSONArray q = new JSONArray();
                for (float[] v : simple(t.p, e / s)) { q.put(Math.round((v[0] - mx) * s)).put(Math.round((v[1] - y1) * s + 60)); n++; }
                if (q.length() > 0) z.put(new JSONObject().put("c", String.format("#%06X", t.color & 0xFFFFFF)).put("g", Math.max(2, Math.min(24, Math.round(t.grueso * s)))).put("r", t.lleno ? 1 : 0).put("p", q));
            }
            if (n > 620) continue; // muy pesado: con menos puntos
            return new JSONObject().put("nombre", nombre).put("forma", "dibujo").put("c1", String.format("#%06X", fuerte & 0xFFFFFF)).put("c2", "#FF6FB1").put("c3", "#FFC93C").put("con_cara", conCara).put("trazos", z).toString();
        } catch (JSONException e2) { return ""; }
        return "";
    }
}
