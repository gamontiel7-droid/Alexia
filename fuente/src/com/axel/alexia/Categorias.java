package com.axel.alexia;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Las subcategorias de Productividad: cuales hay, y a cual se refiere lo que dijo Axel. */
final class Categorias {
    static final String INGRESO = "Efe, Lt, Le, Ue, Ut, It", GASTO = "Gasolina, Refacciones, Tienda, Comida, Personal, Hijos, Mantenimiento";
    private final SpotifyWeb.Almacen a;
    Categorias(SpotifyWeb.Almacen a) { this.a = a; }

    /** "Ue = uber efectivo; uber cash, Lt": nombre y otras formas de decirlo. */
    static Map<String, List<String>> leer(String s) {
        Map<String, List<String>> r = new LinkedHashMap<String, List<String>>();
        for (String x : s.split("[,\\n]")) {
            String[] p = x.split("=", 2);
            String n = p[0].replaceAll("\\s+", " ").trim();
            if (n.isEmpty() || n.length() > 30 || r.size() >= 40) continue;
            List<String> l = new ArrayList<String>();
            if (p.length > 1) for (String y : p[1].split("[;/]")) if (!Comandos.limpiar(y).isEmpty()) l.add(Comandos.limpiar(y));
            boolean ya = false;
            for (String k : r.keySet()) if (Comandos.limpiar(k).equals(Comandos.limpiar(n))) { r.get(k).addAll(l); ya = true; }
            if (!ya) r.put(n, l);
        }
        return r;
    }
    static String escribir(Map<String, List<String>> m) {
        StringBuilder s = new StringBuilder();
        for (Map.Entry<String, List<String>> x : m.entrySet()) { s.append(s.length() == 0 ? "" : ", ").append(x.getKey()); for (int i = 0; i < x.getValue().size(); i++) s.append(i == 0 ? " = " : "; ").append(x.getValue().get(i)); }
        return s.toString();
    }
    private static String llave(String tipo) { return tipo.equals("ingreso") ? "cats_in" : "cats_out"; }
    String texto(String tipo) { String s = a.leer(llave(tipo)); return s.isEmpty() ? tipo.equals("ingreso") ? INGRESO : GASTO : s; }
    void guardar(String tipo, String s) { a.guardar(llave(tipo), escribir(leer(s))); }
    Map<String, List<String>> de(String tipo) { return leer(texto(tipo)); }
    String nombres(String tipo) { return Gustos.unir(new ArrayList<String>(de(tipo).keySet())); }
    void agregar(String tipo, String n) { guardar(tipo, texto(tipo) + ", " + bonito(n)); }
    boolean quitar(String tipo, String n) { Map<String, List<String>> m = de(tipo); String k = igual(m, n); if (k == null || m.size() < 2) return false; m.remove(k); a.guardar(llave(tipo), escribir(m)); return true; }
    /** "Cuando diga uber efectivo, es Ue". */
    boolean apodo(String tipo, String dice, String cat) { Map<String, List<String>> m = de(tipo); String k = igual(m, cat); if (k == null) return false; m.get(k).add(Comandos.limpiar(dice)); a.guardar(llave(tipo), escribir(m)); return true; }
    /** Las que manda Productividad: manda ella, pero se respetan los apodos que ya habia. */
    void recibir(String tipo, List<String> l) {
        if (l.isEmpty()) return;
        Map<String, List<String>> viejas = de(tipo), r = new LinkedHashMap<String, List<String>>();
        for (String n : l) { n = n.replaceAll("[,=;/\\n]", " ").trim(); if (n.isEmpty() || n.length() > 30) continue; String k = igual(viejas, n); r.put(n, k == null ? new ArrayList<String>() : viejas.get(k)); }
        if (!r.isEmpty()) a.guardar(llave(tipo), escribir(r));
    }
    static String bonito(String n) { n = n.replaceAll("[,=;/\\n]", " ").replaceAll("\\s+", " ").trim(); if (n.length() > 30) n = n.substring(0, 30).trim(); return n.isEmpty() ? n : n.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + n.substring(1); }

    // ---------- Entender cual dijo ----------
    private static final String[] LETRAS = {"a:a", "be:b", "ce:c", "de:d", "e:e", "efe:f", "ge:g", "hache:h", "i:i", "jota:j", "ka:k", "ele:l", "eme:m", "ene:n", "o:o", "pe:p", "cu:q", "erre:r", "ere:r", "ese:s", "te:t", "u:u", "uve:v", "ve:v", "equis:x", "ye:y", "zeta:z"};
    /** "ele te", "l t" y "lt" son lo mismo; "efe" y "f" tambien. */
    static String corto(String s) {
        StringBuilder r = new StringBuilder();
        for (String p : Comandos.limpiar(s).split(" ")) { String x = p; for (String l : LETRAS) if (l.substring(0, l.indexOf(':')).equals(p)) x = l.substring(l.indexOf(':') + 1); r.append(x); }
        String x = r.toString();
        return x.equals("hue") || x.equals("we") || x.equals("wey") || x.equals("uv") ? "ue" : x.equals("eat") || x.equals("id") ? "it" : x.equals("hut") ? "ut" : x;
    }
    private static boolean chica(String n) { return Comandos.limpiar(n).replace(" ", "").length() <= 3; }
    private static String raiz(String s) { StringBuilder r = new StringBuilder(); for (String p : s.split(" ")) r.append(r.length() == 0 ? "" : " ").append(p.length() > 3 ? p.replaceAll("(es|s)$", "") : p); return r.toString(); }
    static String igual(Map<String, List<String>> m, String n) {
        String l = Comandos.limpiar(n);
        if (l.isEmpty()) return null;
        for (String k : m.keySet()) if (Comandos.limpiar(k).equals(l)) return k;
        for (Map.Entry<String, List<String>> x : m.entrySet()) if (x.getValue().contains(l)) return x.getKey();
        for (String k : m.keySet()) if (chica(k) ? corto(k).equals(corto(l)) : raiz(Comandos.limpiar(k)).equals(raiz(l))) return k;
        return null;
    }
    /** {categoria, lo demas que dijo} o null. Las de dos letras solo cuentan si van solas o al final, para no confundirlas con palabras. */
    static String[] buscar(Map<String, List<String>> m, String dicho) {
        String t = Comandos.limpiar(dicho).replaceAll("\\b(?:en|de|a|para|con)? ?(?:la |mi )?(?:sub ?)?categoria(?: de)?\\b", " ").replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return null;
        String k = igual(m, t);
        if (k != null) return new String[]{k, ""};
        String[] p = t.split(" ");
        for (int n = Math.min(4, p.length); n >= 1; n--) for (int i = p.length - n; i >= 0; i--) {
            StringBuilder s = new StringBuilder();
            for (int j = i; j < i + n; j++) s.append(j == i ? "" : " ").append(p[j]);
            k = igual(m, s.toString());
            if (k == null) continue;
            boolean apodo = m.get(k).contains(s.toString());
            if (chica(k) && !apodo && i + n != p.length) continue;
            if (chica(k) && !apodo && n == 1 && s.length() == 1 && p.length > 1 && !(i > 0 && p[i - 1].matches("en|de|a|la|el"))) continue;
            StringBuilder o = new StringBuilder();
            for (int j = 0; j < p.length; j++) if (j < i || j >= i + n) o.append(o.length() == 0 ? "" : " ").append(p[j]);
            String d; String x = o.toString();
            do { d = x; x = x.replaceAll("^(?:de|en|por|para|a|que|del|la|el|y|con) |(?:^| )(?:de|en|por|para|a|que|del|la|el|y|con)$", "").trim(); } while (!d.equals(x));
            return new String[]{k, x};
        }
        return null;
    }

    // ---------- Ordenes ----------
    /** {que, categoria, tipo o ""}: agregar, borrar, cuales, apodo. null si no es de esto. */
    static String[] orden(String dicho) {
        String t = Comandos.limpiar(dicho), C = "(?:sub ?)?categorias?";
        String tipo = t.matches(".*\\bingresos?\\b.*") ? "ingreso" : t.matches(".*\\bgastos?\\b.*") ? "gasto" : "";
        String s = t.replaceAll(" (?:en|a|de|para|como)(?: los| el| mis)? (?:ingresos?|gastos?)\\b", "").replaceAll("^(ingresos?|gastos?) ", "");
        if (t.matches("(?:dime |cuales son )?(?:que |cuales |cuales son |las |mis )*" + C + "(?: tengo| hay)?(?: (?:en|de|para) (?:los |mis )?(?:ingresos?|gastos?))?(?: tengo| hay)?")) return new String[]{"cuales", "", tipo};
        Matcher m = Pattern.compile("(?:agrega|agregame|crea|creame|pon|ponme|nueva|anade|mete|haz)(?: una| la| otra)?(?: nueva)? " + C + "(?: nueva)?(?: que se llame| llamada)?(?: de)? (.+)").matcher(s);
        if (m.matches()) return new String[]{"agregar", m.group(1), tipo};
        m = Pattern.compile("(?:borra|quita|elimina)(?: la)? " + C + " (.+)").matcher(s);
        if (m.matches()) return new String[]{"borrar", m.group(1), tipo};
        m = Pattern.compile("cuando (?:te )?diga (.+?) (?:es|significa|ponlo en|va en|guardalo en|es en)(?: la)?(?: " + C + ")? (.+)").matcher(s);
        if (m.matches()) return new String[]{"apodo", m.group(1) + "|" + m.group(2), tipo};
        return null;
    }
}
