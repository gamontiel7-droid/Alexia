package com.axel.alexia;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Encuentra a quien quiso decir Axel aunque el dictado escriba el nombre distinto. */
public final class Agenda {
    public static final class Contacto {
        public final String nombre, numero, tipo;
        public final int orden; // menor: numero preferido de esa persona
        public Contacto(String n, String u, String t, int o) { nombre = n; numero = u; tipo = t; orden = o; }
    }

    /** Letras que suenan igual se escriben igual: Socotel, Zokotel. */
    static String suena(String s) {
        return Comandos.limpiar(s).replace("qu", "k").replaceAll("c(?=[ei])", "s").replace("ch", "\u0001").replace("c", "k").replace("\u0001", "ch")
                .replace("q", "k").replace("z", "s").replace("v", "b").replace("ll", "y").replace("w", "u").replaceAll("g(?=[ei])", "j").replaceAll("(?<!c)h", "")
                .replaceAll("([a-zñ])\\1", "$1").trim();
    }
    static int distancia(String a, String b) {
        int[] p = new int[b.length() + 1];
        for (int j = 0; j < p.length; j++) p[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int d = p[0];
            p[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int t = p[j];
                p[j] = Math.min(Math.min(p[j], p[j - 1]) + 1, d + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                d = t;
            }
        }
        return p[b.length()];
    }
    private static float parecido(String a, String b) { int m = Math.max(a.length(), b.length()); return m == 0 ? 0 : 1f - distancia(a, b) / (float) m; }

    /** De 0 a 100. */
    static int puntos(String nombre, String dicho) {
        String n = suena(nombre), q = suena(dicho);
        if (n.isEmpty() || q.isEmpty()) return 0;
        if (n.equals(q)) return 100;
        String s = q.replaceAll("\\b(mi|a|al|el|la|de|del|los|las)\\b", " ").replaceAll("\\s+", " ").trim();
        if (!s.isEmpty()) q = s;
        if (n.equals(q)) return 99;
        if (n.replace(" ", "").equals(q.replace(" ", ""))) return 98;
        String[] nn = n.split(" "), qq = q.split(" ");
        int casi = 0, largo = 0;
        boolean todas = true;
        for (String x : qq) {
            float mejor = 0;
            for (String y : nn) mejor = Math.max(mejor, x.equals(y) ? 1 : x.length() >= 5 && y.length() >= 5 ? parecido(x, y) : 0);
            if (mejor < .75f) { todas = false; break; }
            if (mejor < 1) casi++;
            largo += x.length();
        }
        int r = 0;
        if (todas && largo >= 2) r = 92 - casi * 8;
        float p = parecido(n.replace(" ", ""), q.replace(" ", ""));
        if (p >= .7f) r = Math.max(r, Math.round(p * 90));
        return r;
    }

    /** Los que mejor quedan, un renglon por persona. seguro[0]: se puede marcar sin preguntar. */
    static List<Contacto> buscar(List<Contacto> todos, String dicho, boolean[] seguro) {
        final int[] p = new int[todos.size()];
        int alto = 0;
        for (int i = 0; i < p.length; i++) { p[i] = puntos(todos.get(i).nombre, dicho); alto = Math.max(alto, p[i]); }
        List<Contacto> r = new ArrayList<Contacto>();
        if (alto < 60) return r;
        int corte = alto >= 98 ? 98 : alto - 4;
        for (int i = 0; i < p.length; i++) {
            if (p[i] < corte) continue;
            Contacto c = todos.get(i);
            int ya = -1;
            for (int j = 0; j < r.size(); j++) if (Comandos.limpiar(r.get(j).nombre).equals(Comandos.limpiar(c.nombre))) ya = j;
            if (ya < 0) r.add(c); else if (c.orden < r.get(ya).orden) r.set(ya, c);
        }
        seguro[0] = r.size() == 1 && alto >= 80;
        return r;
    }

    static List<Contacto> ordenar(List<Contacto> l) {
        Collections.sort(l, new Comparator<Contacto>() { @Override public int compare(Contacto a, Contacto b) {
            int c = Comandos.limpiar(a.nombre).compareTo(Comandos.limpiar(b.nombre));
            return c != 0 ? c : a.orden - b.orden;
        } });
        return l;
    }

    static String digitos(String n) { return n.replaceAll("[^0-9+*#]", "").replaceAll("(?<=.)\\+", ""); }
    static boolean emergencia(String n) { return digitos(n).matches("911|066|060|112|065|068"); }

    /** Como lo pide WhatsApp: con 52 para Mexico y sin signos. Vacio si no parece telefono. */
    static String paraWhats(String n) {
        String d = digitos(n);
        boolean mas = d.startsWith("+");
        d = d.replaceAll("[^0-9]", "");
        if (d.startsWith("00")) { d = d.substring(2); mas = true; }
        if (!mas) {
            if (d.matches("(044|045)\\d{10}")) d = d.substring(3);
            if (d.matches("01\\d{10}")) d = d.substring(2);
            if (d.length() == 10) return "52" + d;
        }
        if (d.matches("521\\d{10}")) return "52" + d.substring(3);
        return d.length() >= 11 && d.length() <= 15 ? d : "";
    }
    /** Un numero inventado del mismo largo. Con el mismo PIN sale siempre igual, para que no se note. */
    static String revuelto(String numero, String nombre, String sello, String pin) {
        try {
            byte[] b = java.security.MessageDigest.getInstance("SHA-256").digest((sello + "|" + pin + "|" + nombre + "|" + numero).getBytes("UTF-8"));
            int n = Math.max(8, Math.min(13, numero.replaceAll("[^0-9]", "").length()));
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n; i++) s.append(i == 0 ? 2 + (b[i] & 255) % 8 : (b[i] & 255) % 10);
            return s.toString();
        } catch (Exception e) { return "5500000000"; }
    }
    /** 5512345678 se lee mejor 55 1234 5678. */
    static String bonito(String n) { return n.matches("[0-9]{10}") ? n.substring(0, 2) + " " + n.substring(2, 6) + " " + n.substring(6) : n; }
    private Agenda() { }
}
