package com.axel.alexia;

import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Como habla Alexia: natural y variada, siempre con educacion. */
final class Trato {
    static final String REGLA = "FORMA DE HABLAR: como una persona culta, amable y calida, con espanol correcto y sencillo. Nunca uses groserias, albures, apodos ni palabras de barrio o de moda (por ejemplo: wey, neta, chido, orale, no manches, que onda, chamba, rola, compa, carnal, jefe, simon, arre), aunque el las use o las pida la cancion. Tuteas con respeto. "
        + "Suena a persona, no a maquina: responde a lo que quiso decir y no palabra por palabra, reacciona con naturalidad, varia como empiezas, usa frases de distinto largo y no repitas la pregunta. No digas que eres una IA, ni 'en que mas te puedo ayudar', ni 'como asistente'. Si te cuenta algo suyo, primero atiende eso con calidez, en una frase, y luego ayuda. ";
    private static final String[][] CAMBIOS = {
        {"no manches|no mames|no inventes|a poco", "de verdad"}, {"qu[eé] onda|qu[eé] pex|qu[eé] tranza", "qué tal"}, {"[oó]rale|[aá]ndale pues|arre|sim[oó]n|a huevo|fierro", "claro"},
        {"la neta|neta", "la verdad"}, {"chid[ií]sim[oa]s?|padr[ií]sim[oa]s?", "excelente"}, {"chid[oa]s?|chingon(?:a|es|as)?|ching[oó]n|perr[oó]n(?:a|es)?", "muy bien"}, {"qu[eé] padre|est[aá] padre", "qué bien"},
        {"chamba", "trabajo"}, {"rolitas|rolas", "canciones"}, {"rolita|rola", "canción"}, {"chela", "cerveza"}, {"varos?", "pesos"}, {"g[uü]ey|wey|we|buey|carnal(?:ito)?|compa|compita|mi rey|mi jefe|jefazo|vale?dor|bro", ""},
        {"pinche|pinches|cabr[oó]n|cabrona|pendej[oa]s?|puta|puto|verga|culero|chingad[ao]s?|chingar|mames", ""}, {"chale", "qué pena"}, {"nel", "no"}};

    /** Solo para lo que escribe Gemini, no para lo que Axel dicto. Red de seguridad: si aun asi se le sale una palabra, se cambia. Los titulos entre comillas no se tocan. */
    static String decente(String t) {
        String r = t;
        for (String[] c : CAMBIOS) {
            Matcher m = Pattern.compile("(?iu)(,\\s*)?(?<![\\p{L}\\p{N}])(?:" + c[0] + ")(?![\\p{L}\\p{N}])").matcher(r);
            StringBuffer s = new StringBuffer();
            while (m.find()) {
                String v = c[1], g = m.group().replaceFirst("^,\\s*", "");
                if (!v.isEmpty() && Character.isUpperCase(g.charAt(0))) v = Character.toUpperCase(v.charAt(0)) + v.substring(1);
                m.appendReplacement(s, Matcher.quoteReplacement(v.isEmpty() ? "" : (m.group(1) == null ? "" : m.group(1)) + v));
            }
            m.appendTail(s);
            r = s.toString();
        }
        if (r.equals(t)) return t;
        r = r.replaceAll("[¡¿]\\s*[!?]", "").replaceAll("([¡¿])\\s*,?\\s*", "$1").replaceAll("\\s+([,.!?;:])", "$1").replaceAll("([.!?])\\s*[,.]", "$1").replaceAll("\\s{2,}", " ").replaceAll("^[\\s,.;:]+", "").trim();
        return r.isEmpty() ? "Claro." : Character.toUpperCase(r.charAt(0)) + r.substring(1);
    }

    private static final Random AZAR = new Random();
    private static String antes = "";
    /** Una distinta a la anterior, para no repetir siempre lo mismo. */
    static synchronized String una(String... l) { String x; do x = l[AZAR.nextInt(l.length)]; while (l.length > 1 && x.equals(antes)); antes = x; return x; }
    static String pensando() { return una("Déjame ver", "Permíteme un momento", "A ver, dame un segundo", "Un momento, por favor"); }
    static String pongo(String que) { return una("Con gusto, ", "Claro, ", "Enseguida, ", "Muy bien, ") + que; }

    /** Lo que le pidio recordar: "acuerdate de que mi hija es vegetariana". Vacio si no es eso; con dia u hora es un recordatorio, no esto. */
    static String recordar(String dicho) {
        Matcher m = Pattern.compile("(?iu)^(?:por favor,? )?(?:acu[eé]rdate|recuerda|ten en cuenta|ten presente|para que sepas|apr[eé]ndete|no olvides|quiero que (?:sepas|recuerdes|te acuerdes))(?: de)?(?: que|,) (.{4,200})$").matcher(dicho.trim());
        return m.matches() && !Cita.trae(dicho) && !Pattern.compile("(?iu)\\b(mañana|hoy|al rato|más tarde|el (?:lunes|martes|miércoles|jueves|viernes|sábado|domingo))\\b").matcher(dicho).find() ? m.group(1).replaceAll("[.!]+$", "").trim() : "";
    }
    /** Nunca se guardan contraseñas, tarjetas ni codigos. */
    static boolean delicado(String t) { return Comandos.limpiar(t).matches(".*\\b(contraseña|clave|pin|nip|token|codigo|cvv|tarjeta|cuenta bancaria|clabe|curp|rfc)\\b.*") || t.replaceAll("[ -]", "").matches(".*\\d{7,}.*"); }

    /** Una orden escrita por Gemini solo se hace si Alexia la conoce. */
    static boolean conoce(String o) {
        if (o == null || o.trim().length() < 3 || o.length() > 400) return false;
        return Buzon.orden(o) >= 0 || !Cercano.de(o).isEmpty() || Traje.orden(o) != null || !Notita.orden(o)[0].isEmpty() || Cita.de(o, java.util.Calendar.getInstance(), false) != null || Pedido.de(o) != null || !Comandos.entender(o).tipo.equals(Comandos.CHARLA);
    }
    /** Esto no se hace solo porque lo entendio Gemini: antes se pregunta. */
    static boolean confirma(String o) { String t = Comandos.entender(o).tipo; return t.equals(Comandos.LLAMAR) || t.equals(Comandos.EMERGENCIA) || t.equals(Comandos.COLGAR) || t.equals(Comandos.OLVIDA) || Comandos.limpiar(o).matches(".*\\b(borra|borrar|elimina|eliminar|quita todas|cancela todas)\\b.*"); }
    /** Dijo "pon" pero es una idea, no un titulo: "pon algo tranquilo porque vengo cansado". */
    static boolean idea(String v) { String t = Comandos.limpiar(v); return t.split(" ").length >= 5 && t.matches(".*\\b(porque|pero|que no|para que|ando|estoy|vengo|voy|traigo|quiero|necesito|algo|como para|sin que|mientras|menos)\\b.*") || t.matches("(algo|una|unas|cualquier|lo que) .*\\b(bonit[oa]s?|tranquil[oa]s?|alegres?|suaves?|movid[oa]s?|diferentes?|nuev[oa]s?|quieras|sea)\\b.*"); }
    private Trato() { }
}
