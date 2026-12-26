package com.axel.alexia;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lo escrito llega distinto a lo dictado: con el nombre al principio, abreviaturas, renglones y horas pegadas. Aqui se empareja para que haga lo mismo que por voz. */
final class Escrito {
    // Un nombre asi se confundiria con una orden: no se quita.
    private static final String ORDENES = "musica|radio|casa|mapa|mapas|waze|spotify|pon|abre|busca|donde|que|nota|alarma|llama|manda|video|foto|camara|si|no";

    /** Quita el nombre que tenga puesto ahorita, al principio o al final. Vale para voz y para letra. */
    static String sinNombre(String texto, String llamado) {
        String n = Comandos.limpiar("x " + (llamado == null ? "" : llamado)).replaceFirst("^x ?", ""), t = texto.trim();
        String uno = n.isEmpty() || n.matches(ORDENES) || n.matches("alexa|alexia") ? "alex(?:i?a)" : letras(n);
        String r = t.replaceFirst("(?iu)^(?:(?:oye|hey|ey|hola|ok|okay)[ ,]+)?" + uno + "(?![\\p{L}\\p{N}])[\\s,.:;!¡?¿-]*", "").replaceFirst("(?iu)[\\s,]+" + uno + "\\s*([?!.]*)$", "$1").trim();
        return r.isEmpty() ? t : r;
    }
    private static String letras(String n) {
        StringBuilder s = new StringBuilder();
        for (char c : n.toCharArray()) { int k = "aeiou".indexOf(c); s.append(c == ' ' ? "\\s+" : k >= 0 ? "[" + c + "áéíóú".charAt(k) + (c == 'u' ? "ü" : "") + "]" : Pattern.quote(String.valueOf(c))); }
        return s.toString();
    }

    /** exacto: es un mensaje o una nota; sus palabras no se tocan. */
    static String emparejar(String texto, String llamado, boolean exacto) {
        String t = sinNombre(texto.trim(), llamado);
        if (exacto) return t;
        t = t.replaceAll("\\s*[\\r\\n]+\\s*", ", ").replaceAll("(?iu)(comprar?|compras|lista|tarea|gastos?|ingresos?)\\s*:,?", "$1").replaceAll(",(\\s*,)+", ",");
        t = t.replaceAll("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{FE0F}\\x{200D}]", "").trim();
        String[][] c = {
            {"(?:x|xfa|por) ?(?:fa|favor|fis)|xfa|pls|plis|please|pf", "por favor"}, {"xq|xk|pq|porq", "por qué"}, {"q|ke|qe", "que"}, {"x", "por"},
            {"tmb|tb|tbn|tmbn", "también"}, {"dnd|dond", "donde"}, {"cm", "como"}, {"wsp|wasap|guasap|guats|whats|wats|whatsap|wapp|wpp", "whatsapp"}, {"msj|msg|mjs|mnsj", "mensaje"},
            {"manana|mñn|mñna|mnn", "mañana"}, {"ud", "usted"}, {"tel|tlf|telf", "teléfono"}, {"efe", "efe"}, {"grax|grcs|grs", "gracias"}, {"rola", "rola"}, {"nva", "nueva"}, {"dir", "dirección"}, {"ubi", "ubicación"}, {"cancion", "canción"}};
        for (String[] x : c) t = t.replaceAll("(?iu)(?<![\\p{L}\\p{N}@./])(?:" + x[0] + ")(?![\\p{L}\\p{N}@/])", x[1]);
        t = t.replaceAll("(?iu)(\\d)\\s*(?:hrs?|h)\\b\\.?", "$1 horas").replaceAll("(?iu)(\\d)\\s*mins?\\b\\.?", "$1 minutos").replaceAll("(?iu)(\\d)\\s*segs?\\b\\.?", "$1 segundos");
        // "a las 7 horas" es una hora del dia; "en 7 horas" es cuanto falta.
        t = t.replaceAll("(?iu)\\b(las? \\d{1,2}(?::\\d{2})?) horas\\b", "$1");
        t = t.replaceAll("(?iu)(\\d)(am|pm)\\b", "$1 $2");
        // "alarma 7 am" escrito a la carrera es "alarma a las 7 am".
        Matcher m = Pattern.compile("(?iu)^((?:pon(?:me)? |nueva )?(?:una |la )?(?:alarma|despertador|recordatorio|recu[eé]rdame|despi[eé]rtame)(?: (?:para )?(?:hoy|mañana))?(?: para)?) (\\d{1,2}(?::\\d{2})?(?: (?:am|pm|de la .*))?(?:$|[ ,].*))").matcher(t);
        if (m.matches() && !m.group(2).matches("(?iu)\\d+ (?:minutos|horas|segundos|de (?!la ).*).*")) t = m.group(1) + " a las " + m.group(2);
        t = t.replaceFirst("(?iu)^(gasto|ingreso)s? (?:de )?(?=\\$? ?\\d)", "anota $1 de ");
        return t.replaceAll("\\s+", " ").trim();
    }
    private Escrito() { }
}
