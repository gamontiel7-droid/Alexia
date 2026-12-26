package com.axel.alexia;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Una nota: su texto con la hora de cada parte, y su audio si fue grabada. Vive en este telefono. */
final class Apunte {
    String id = "", titulo = "", texto = "", error = "";
    long hora = 0;
    int seg = 0, veces = 0;
    boolean audio, mandada, decidida; // decidida: ya se dijo si lo encontrado va a Productividad
    JSONArray acciones = new JSONArray();
    /** Lo que mas aguanta un envio a Productividad. */
    static final int TRAMO = 3600;

    static File dir(Context c) { File d = new File(c.getFilesDir(), "notas"); d.mkdirs(); return d; }
    static File sonido(Context c, String id) { return new File(dir(c), id + ".aac"); }
    static boolean valido(String id) { return id != null && id.matches("[0-9a-f]{32}"); }
    synchronized void guardar(File dir) {
        try {
            byte[] b = new JSONObject().put("id", id).put("titulo", titulo).put("texto", texto).put("error", error).put("hora", hora).put("seg", seg).put("veces", veces).put("audio", audio).put("mandada", mandada).put("decidida", decidida).put("acciones", acciones).toString().getBytes("UTF-8");
            File t = new File(dir, id + ".tmp");
            FileOutputStream o = new FileOutputStream(t);
            try { o.write(b); } finally { o.close(); }
            t.renameTo(new File(dir, id + ".json"));
        } catch (JSONException e) { /* no pasa */ } catch (IOException e) { /* sin espacio */ }
    }
    static Apunte leer(File dir, String id) {
        if (!valido(id)) return null;
        try {
            JSONObject j = new JSONObject(new String(Libro.todo(new FileInputStream(new File(dir, id + ".json")), 4 << 20), "UTF-8"));
            Apunte a = new Apunte();
            a.id = id; a.titulo = j.optString("titulo"); a.texto = j.optString("texto"); a.error = j.optString("error"); a.hora = j.optLong("hora"); a.seg = j.optInt("seg"); a.veces = j.optInt("veces"); a.audio = j.optBoolean("audio"); a.mandada = j.optBoolean("mandada"); a.decidida = j.optBoolean("decidida");
            if (j.optJSONArray("acciones") != null) a.acciones = j.optJSONArray("acciones");
            return a;
        } catch (Exception e) { return null; }
    }
    static List<Apunte> todos(File dir) {
        List<Apunte> l = new ArrayList<Apunte>();
        String[] f = dir.list();
        if (f != null) for (String x : f) if (x.endsWith(".json")) { Apunte a = leer(dir, x.substring(0, x.length() - 5)); if (a != null) l.add(a); }
        Collections.sort(l, new Comparator<Apunte>() { @Override public int compare(Apunte a, Apunte b) { return Long.compare(b.hora, a.hora); } });
        return l;
    }
    static void borrar(Context c, String id) { if (valido(id)) { new File(dir(c), id + ".json").delete(); sonido(c, id).delete(); } }

    /** "sáb 26 dic 2026, 10:48 am" */
    static String fecha(long t) {
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(t);
        String[] D = {"dom", "lun", "mar", "mié", "jue", "vie", "sáb"}, M = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};
        return D[k.get(Calendar.DAY_OF_WEEK) - 1] + " " + k.get(Calendar.DAY_OF_MONTH) + " " + M[k.get(Calendar.MONTH)] + " " + k.get(Calendar.YEAR) + ", " + reloj(t);
    }
    static String reloj(long t) { Calendar k = Calendar.getInstance(); k.setTimeInMillis(t); int h = k.get(Calendar.HOUR_OF_DAY); return String.format(Locale.US, "%d:%02d %s", h % 12 == 0 ? 12 : h % 12, k.get(Calendar.MINUTE), h < 12 ? "am" : "pm"); }
    static String duracion(int s) { return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.US, "%d:%02d", s / 60, s % 60); }

    /** Arma el texto con la hora real en que se dijo cada parte. */
    static String conHoras(JSONArray s, long inicio, int seg) {
        StringBuilder b = new StringBuilder();
        int antes = 0;
        for (int i = 0; s != null && i < s.length(); i++) {
            JSONObject x = s.optJSONObject(i);
            if (x == null) continue;
            String t = x.optString("texto").trim();
            if (t.isEmpty()) continue;
            int q = segundos(x.optString("inicio"));
            if (q < antes || seg > 0 && q > seg) q = antes; // si la marca no cuadra, sigue de la anterior
            antes = q;
            b.append(b.length() == 0 ? "" : "\n").append('[').append(reloj(inicio + q * 1000L)).append("] ").append(t);
        }
        return b.toString();
    }
    static int segundos(String m) {
        String[] p = m.trim().split(":");
        try { int r = 0; for (String x : p) r = r * 60 + (int) Double.parseDouble(x); return Math.max(0, r); } catch (NumberFormatException e) { return 0; }
    }
    /** El texto completo de la nota para Productividad, en tramos que caben. */
    List<String> tramos() {
        String t = (audio ? "🎙 " : "") + (titulo.isEmpty() ? "" : titulo + "\n") + (audio ? fecha(hora) + " · " + duracion(seg) + "\n" : "") + texto;
        List<String> l = new ArrayList<String>();
        while (t.length() > TRAMO) { int c = t.lastIndexOf('\n', TRAMO); if (c < TRAMO / 2) c = t.lastIndexOf(' ', TRAMO); if (c < TRAMO / 2) c = TRAMO; l.add(t.substring(0, c).trim()); t = t.substring(c).trim(); }
        l.add(t);
        if (l.size() > 1) for (int i = 0; i < l.size(); i++) l.set(i, "(" + (i + 1) + " de " + l.size() + ") " + l.get(i));
        return l;
    }
}
