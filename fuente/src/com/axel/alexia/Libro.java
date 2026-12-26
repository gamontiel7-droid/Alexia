package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Un audiolibro: capitulos con texto que lee Alexia, o con audio. Todo se guarda en este telefono. */
final class Libro {
    static final String HECHO = "hecho", CLASICO = "clasico", ARCHIVO = "archivo";
    static final class Capitulo { String titulo = "", texto = "", puntos = "", audio = ""; boolean listo() { return !texto.isEmpty() || !audio.isEmpty(); } }
    String id = "", tipo = "", titulo = "", autor = "", base = "";
    int cap = 0;
    long pos = 0, visto = 0; // en texto, pedazo; en audio, milisegundos
    final List<Capitulo> caps = new ArrayList<Capitulo>();

    synchronized void guardar(File dir) throws IOException {
        try {
            JSONArray c = new JSONArray();
            for (Capitulo x : caps) c.put(new JSONObject().put("t", x.titulo).put("x", x.texto).put("p", x.puntos).put("a", x.audio));
            byte[] b = new JSONObject().put("id", id).put("tipo", tipo).put("titulo", titulo).put("autor", autor).put("base", base).put("cap", cap).put("pos", pos).put("visto", visto).put("caps", c).toString().getBytes("UTF-8");
            dir.mkdirs();
            File t = new File(dir, id + ".tmp");
            FileOutputStream o = new FileOutputStream(t);
            try { o.write(b); } finally { o.close(); }
            if (!t.renameTo(new File(dir, id + ".json"))) throw new IOException("guardar");
        } catch (JSONException e) { throw new IOException(e.getMessage()); }
    }
    static Libro leer(File f) {
        try {
            JSONObject j = new JSONObject(new String(todo(new FileInputStream(f), 40 << 20), "UTF-8"));
            Libro l = new Libro();
            l.id = j.getString("id"); l.tipo = j.getString("tipo"); l.titulo = j.optString("titulo"); l.autor = j.optString("autor"); l.base = j.optString("base"); l.cap = j.optInt("cap"); l.pos = j.optLong("pos"); l.visto = j.optLong("visto");
            JSONArray c = j.getJSONArray("caps");
            for (int i = 0; i < c.length(); i++) { JSONObject x = c.getJSONObject(i); Capitulo k = new Capitulo(); k.titulo = x.optString("t"); k.texto = x.optString("x"); k.puntos = x.optString("p"); k.audio = x.optString("a"); l.caps.add(k); }
            l.cap = Math.max(0, Math.min(l.cap, l.caps.size() - 1));
            return l.caps.isEmpty() ? null : l;
        } catch (Exception e) { return null; }
    }
    static List<Libro> todos(File dir) {
        List<Libro> l = new ArrayList<Libro>();
        File[] f = dir.listFiles();
        if (f != null) for (File x : f) if (x.getName().endsWith(".json")) { Libro y = leer(x); if (y != null) l.add(y); }
        Collections.sort(l, new Comparator<Libro>() { @Override public int compare(Libro a, Libro b) { return Long.compare(b.visto, a.visto); } });
        return l;
    }
    static byte[] todo(InputStream in, int max) throws IOException {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] x = new byte[16384];
            int n;
            while ((n = in.read(x)) > 0) { b.write(x, 0, n); if (b.size() > max) throw new IOException("grande"); }
            return b.toByteArray();
        } finally { in.close(); }
    }

    /** Parte el texto en pedazos cortos sin cortar frases, para poder pausar y regresar. */
    static List<String> pedazos(String t) {
        List<String> r = new ArrayList<String>();
        StringBuilder b = new StringBuilder();
        for (String f : t.replaceAll("[*#_`]+", "").replaceAll("\\s+", " ").trim().split("(?<=[.!?…])\\s+")) {
            while (f.length() > 380) { int c = f.lastIndexOf(' ', 360); if (c < 60) c = 360; if (b.length() > 0) { r.add(b.toString().trim()); b.setLength(0); } r.add(f.substring(0, c).trim()); f = f.substring(c).trim(); }
            if (b.length() > 0 && b.length() + f.length() > 260) { r.add(b.toString().trim()); b.setLength(0); }
            b.append(f).append(' ');
        }
        if (b.toString().trim().length() > 0) r.add(b.toString().trim());
        return r;
    }

    // ---------- Libros de texto que Axel ya tenga: .txt o .epub sin candado ----------
    static Libro deTexto(String nombre, byte[] b) throws IOException {
        Libro l = new Libro();
        l.tipo = ARCHIVO;
        l.titulo = nombre.replaceAll("(?i)\\.(txt|epub)$", "").replace('_', ' ').trim();
        if (b.length > 4 && b[0] == 'P' && b[1] == 'K') epub(l, b);
        else {
            String t = new String(b, "UTF-8");
            if (t.indexOf('\uFFFD') >= 0) t = new String(b, "ISO-8859-1");
            partir(l, "", t);
        }
        if (l.caps.isEmpty()) throw new IOException("sin texto");
        return l;
    }
    private static void partir(Libro l, String titulo, String t) {
        t = t.trim();
        for (int i = 0, n = 1; i < t.length(); n++) { // tramos de unos 15 minutos
            int f = Math.min(t.length(), i + 12000);
            if (f < t.length()) { int c = t.lastIndexOf(". ", f); if (c > i + 4000) f = c + 1; }
            Capitulo c = new Capitulo();
            c.titulo = titulo.isEmpty() ? "Parte " + (l.caps.size() + 1) : n == 1 ? titulo : titulo + ", parte " + n;
            c.texto = t.substring(i, f).trim();
            if (!c.texto.isEmpty()) l.caps.add(c);
            i = f;
        }
    }
    private static void epub(Libro l, byte[] b) throws IOException {
        Map<String, String> m = new HashMap<String, String>();
        ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(b));
        int total = 0;
        for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
            if (!e.getName().matches("(?i).*\\.(x?html?|opf|xml)")) continue;
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] x = new byte[8192];
            int n;
            while ((n = z.read(x)) > 0) { o.write(x, 0, n); total += n; if (total > 60 << 20) throw new IOException("grande"); }
            m.put(e.getName(), o.toString("UTF-8"));
        }
        if (m.containsKey("META-INF/encryption.xml") && m.get("META-INF/encryption.xml").contains("EncryptedData")) throw new IOException("candado");
        String opf = null, donde = "";
        for (Map.Entry<String, String> e : m.entrySet()) if (e.getKey().toLowerCase().endsWith(".opf")) { opf = e.getValue(); donde = e.getKey().contains("/") ? e.getKey().substring(0, e.getKey().lastIndexOf('/') + 1) : ""; }
        if (opf == null) throw new IOException("epub");
        Matcher t = Pattern.compile("(?s)<dc:title[^>]*>(.*?)</dc:title>").matcher(opf);
        if (t.find()) l.titulo = limpio(t.group(1));
        t = Pattern.compile("(?s)<dc:creator[^>]*>(.*?)</dc:creator>").matcher(opf);
        if (t.find()) l.autor = limpio(t.group(1));
        Map<String, String> items = new HashMap<String, String>();
        Matcher i = Pattern.compile("(?s)<item\\s[^>]*>").matcher(opf);
        while (i.find()) items.put(atributo(i.group(), "id"), atributo(i.group(), "href"));
        i = Pattern.compile("(?s)<itemref\\s[^>]*>").matcher(opf);
        while (i.find()) {
            String h = items.get(atributo(i.group(), "idref"));
            if (h == null) continue;
            try { h = java.net.URLDecoder.decode(h, "UTF-8"); } catch (Exception e) { /* tal cual */ }
            String p = m.get(donde + h);
            if (p == null) continue;
            Matcher q = Pattern.compile("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>").matcher(p);
            String nom = q.find() ? limpio(q.group(1)) : "", cuerpo = limpio(p.replaceAll("(?is)<head.*?</head>|<script.*?</script>|<style.*?</style>", " "));
            if (cuerpo.length() > 200) partir(l, nom.length() > 90 ? "" : nom, cuerpo);
        }
    }
    private static String atributo(String e, String a) { Matcher m = Pattern.compile("\\b" + a + "\\s*=\\s*[\"']([^\"']*)[\"']").matcher(e); return m.find() ? m.group(1) : ""; }
    static String limpio(String h) {
        String t = h.replaceAll("(?i)</(p|h[1-6]|div|li)>|<br[^>]*>", " \n ").replaceAll("(?s)<[^>]+>", "");
        Matcher m = Pattern.compile("&#(x?)([0-9a-fA-F]+);").matcher(t);
        StringBuffer b = new StringBuffer();
        while (m.find()) { int c; try { c = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16); } catch (NumberFormatException e) { c = 32; } m.appendReplacement(b, Matcher.quoteReplacement(Character.isValidCodePoint(c) ? new String(Character.toChars(c)) : " ")); }
        m.appendTail(b);
        String[][] n = {{"&nbsp;", " "}, {"&aacute;", "á"}, {"&eacute;", "é"}, {"&iacute;", "í"}, {"&oacute;", "ó"}, {"&uacute;", "ú"}, {"&ntilde;", "ñ"}, {"&quot;", "\""}, {"&lt;", "<"}, {"&gt;", ">"}, {"&amp;", "&"}};
        t = b.toString();
        for (String[] x : n) t = t.replace(x[0], x[1]);
        return t.replaceAll("\\s+", " ").trim();
    }
}
