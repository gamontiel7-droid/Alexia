package com.axel.alexia;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Saca un destino de un texto compartido y arma el enlace de Waze. Solo acepta Waze, Google Maps, coordenadas o direcciones. */
final class Destino {
    private static final String NUM = "(-?\\d{1,3}\\.\\d{3,})";
    private static final Pattern LIGA = Pattern.compile("(?i)https?://[^\\s\"'<>]+");

    /** Enlace de Waze listo; "RESOLVER:url" si es un enlace corto de Maps; null si no hay destino. */
    static String waze(String texto) {
        if (texto == null) return null;
        String t = texto.replace("&amp;", "&").trim();
        if (t.length() > 60000) return null;
        Matcher m = Pattern.compile("(?i)geo:" + NUM + "," + NUM + "(?:\\?q=([^\\s\"'<>]+))?").matcher(t);
        if (m.find()) {
            if (m.group(3) != null) {
                Matcher c = Pattern.compile("^" + NUM + "," + NUM + ".*").matcher(dec(m.group(3)));
                return c.matches() ? punto(c.group(1), c.group(2)) : buscar(dec(m.group(3)));
            }
            return punto(m.group(1), m.group(2));
        }
        m = Pattern.compile("(?i)geo:0,0\\?q=([^\\s\"'<>]+)").matcher(t);
        if (m.find()) {
            Matcher c = Pattern.compile("^" + NUM + "," + NUM + ".*").matcher(dec(m.group(1)));
            return c.matches() ? punto(c.group(1), c.group(2)) : buscar(dec(m.group(1)));
        }
        m = LIGA.matcher(t);
        String corto = null;
        while (m.find()) {
            String u = m.group().replaceAll("[.,;)]+$", "");
            String h = u.replaceAll("(?i)^https?://([^/?#:]+).*", "$1").toLowerCase(Locale.ROOT);
            String ruta = u.replaceAll("(?i)^https?://[^/?#]+", "");
            if (u.matches("(?i)^https?://[^/?#]*[@:].*") && !u.matches("(?i)^https?://[^/?#@:]+[/?#].*")) continue;
            if (h.equals("waze.com") || h.equals("www.waze.com") || h.equals("ul.waze.com")) {
                Matcher c = Pattern.compile("[?&](?:ll|to)=(?:ll\\.)?" + NUM + "(?:,|%2C)" + NUM, Pattern.CASE_INSENSITIVE).matcher(ruta);
                if (c.find()) return punto(c.group(1), c.group(2));
                String r = ruta.replaceAll("#.*", "").replaceAll("([?&])navigate=[^&]*", "$1").replaceAll("[?&]+$", "").replace("?&", "?");
                if (r.isEmpty() || r.equals("/")) continue;
                return "https://" + h + r + (r.contains("?") ? "&" : "?") + "navigate=yes";
            }
            if (corto(h, ruta)) {
                // A veces el enlace largo viene adentro del corto.
                Matcher l = Pattern.compile("[?&]link=([^&]+)").matcher(ruta);
                String d = l.find() ? waze(dec(l.group(1))) : null;
                if (d != null && !d.startsWith("RESOLVER:")) return d;
                corto = u;
                continue;
            }
            if (h.equals("consent.google.com")) {
                Matcher l = Pattern.compile("[?&]continue=([^&]+)").matcher(ruta);
                String d = l.find() ? waze(dec(l.group(1))) : null;
                if (d != null) return d;
            }
            if (h.matches("(www\\.|maps\\.)?google\\.(com|com\\.mx)") && (h.startsWith("maps.") || ruta.startsWith("/maps"))) {
                String d = dec(ruta);
                Matcher c = Pattern.compile("!3d" + NUM + "!4d" + NUM).matcher(d);
                if (c.find()) return punto(c.group(1), c.group(2));
                c = Pattern.compile("[?&](?:q|query|daddr|destination|ll)=(?:loc:)?([^&]+)").matcher(ruta);
                if (c.find()) {
                    String v = dec(c.group(1));
                    Matcher k = Pattern.compile("^" + NUM + ", ?" + NUM + ".*").matcher(v);
                    return k.matches() ? punto(k.group(1), k.group(2)) : buscar(v);
                }
                c = Pattern.compile("/maps/(?:place|search)/([^/@?]+)").matcher(ruta);
                if (c.find()) return punteado(dec(c.group(1)));
                // Una ruta: el destino es el ultimo lugar antes de los datos.
                c = Pattern.compile("/maps/dir/([^?]*)").matcher(ruta);
                if (c.find()) {
                    String fin = "";
                    for (String x : c.group(1).split("/")) { if (x.startsWith("@") || x.startsWith("data=") || x.startsWith("am=")) break; if (!x.isEmpty()) fin = x; }
                    if (!fin.isEmpty() && !dec(fin).equals("''")) return punteado(dec(fin));
                }
                c = Pattern.compile("@" + NUM + "," + NUM).matcher(d);
                if (c.find()) return punto(c.group(1), c.group(2));
            }
        }
        if (corto != null) return "RESOLVER:" + corto;
        if (LIGA.matcher(t).find()) return null; // otro enlace: no se abre
        m = Pattern.compile("(?:^|\\s)" + NUM + ", ?" + NUM + "(?:\\s|$)").matcher(t);
        if (m.find()) return punto(m.group(1), m.group(2));
        String s = t.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
        return s.length() >= 5 && s.length() <= 200 ? buscar(s) : null;
    }

    static boolean corto(String h, String ruta) { return h.equals("maps.app.goo.gl") || h.equals("share.google") || h.equals("g.co") || h.equals("goo.gl") && ruta.startsWith("/maps"); }

    private static String punteado(String v) {
        Matcher k = Pattern.compile("^\\s*" + NUM + ",\\s*\\+?" + NUM + "\\s*$").matcher(v);
        return k.matches() ? punto(k.group(1), k.group(2)) : buscar(v);
    }

    /** Busca el lugar dentro de la pagina de Google Maps, cuando el enlace no lo dice. */
    static String enPagina(String html) {
        if (html == null) return null;
        String t = html.replace("\\u003d", "=").replace("\\u0026", "&").replace("\\/", "/").replace("&amp;", "&");
        Matcher m = Pattern.compile("!3d" + NUM + "!4d" + NUM).matcher(t);
        if (m.find()) return punto(m.group(1), m.group(2));
        m = Pattern.compile("https://(?:www\\.|maps\\.)?google\\.com(?:\\.mx)?/maps/(?:place|dir|search)/[^\\s\"'<>\\\\]+").matcher(t);
        while (m.find()) { String d = waze(m.group()); if (d != null && !d.startsWith("RESOLVER:")) return d; }
        m = Pattern.compile("staticmap\\?center=" + NUM + "(?:%2C|,)" + NUM).matcher(t);
        return m.find() ? punto(m.group(1), m.group(2)) : null;
    }

    /** Ultimo recurso: el nombre del lugar que Maps escribe junto al enlace. */
    static String porNombre(String texto, String asunto) {
        for (String s : new String[]{texto, asunto}) {
            if (s == null) continue;
            String n = LIGA.matcher(s).replaceAll(" ").replaceAll("(?i)(mira|echa un vistazo a|consulta|ve|ubicaci[oó]n compartida|ubicaci[oó]n marcada|c[oó]mo llegar a|ruta (?:a|hacia)|desde .* hasta|google maps|para (?:ver|obtener) .*tr[aá]fico.*)\\s*:?", " ").replaceAll("\\s+", " ").replaceAll("^[\\s,.:·-]+|[\\s,.:·-]+$", "");
            if (n.length() >= 5 && n.length() <= 200) return buscar(n);
        }
        return null;
    }

    private static String punto(String a, String b) {
        double x = Double.parseDouble(a), y = Double.parseDouble(b);
        return Math.abs(x) > 90 || Math.abs(y) > 180 ? null : "https://waze.com/ul?ll=" + a + "," + b + "&navigate=yes";
    }
    private static String buscar(String s) {
        s = s.trim();
        if (s.isEmpty() || s.length() > 300) return null;
        try { return "https://waze.com/ul?q=" + URLEncoder.encode(s, "UTF-8").replace("+", "%20") + "&navigate=yes"; } catch (Exception e) { return null; }
    }
    private static String dec(String s) { try { return URLDecoder.decode(s, "UTF-8"); } catch (Exception e) { return s; } }
    private Destino() { }
}
