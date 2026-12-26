package com.axel.alexia;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Entiende "pon la alarma a las 7" o "recuérdame a las 5 recoger el paquete". No usa internet. */
public final class Cita {
    static final String ALARMA = "alarma", RECORDATORIO = "recordatorio", TIEMPO = "tiempo", BORRAR = "borrar", LISTA = "lista", APAGAR = "apagar", LUEGO = "luego";
    String tipo = "", texto = "", musica = "";
    long hora = 0;      // cuando toca, en milisegundos; 0 si falta
    int dias = 0;       // bit 0 domingo ... bit 6 sabado; 0 si es una sola vez
    int antes = -1;     // minutos de anticipacion pedidos
    boolean recordatorios; // borrar o listar recordatorios en vez de alarmas

    private static final String NUM = "(?:\\d{1,2}|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce|trece|catorce|quince|veinte|veinticinco|treinta|cuarenta|cuarenta y cinco|cincuenta|sesenta|un|media)";
    private static final String MOMENTO = "(?:(?:de|en|por) la (?:mañana|tarde|noche|madrugada)|del? (?:medio ?dia)|a ?\\.?m\\b\\.?|p ?\\.?m\\b\\.?)";
    private static final String[] DIA = {"domingos?", "lunes", "martes", "miercoles", "jueves", "viernes", "sabados?"};

    /** Mismas letras y mismo largo, sin acentos ni signos: asi se puede cortar el texto original en el mismo lugar. */
    static String plano(String s) {
        StringBuilder b = new StringBuilder();
        String con = "áéíóúüàèìòù", sin = "aeiouuaeiou", t = s.toLowerCase(Locale.ROOT);
        if (t.length() != s.length()) t = s;
        for (int i = 0; i < t.length(); i++) { char c = t.charAt(i); int k = con.indexOf(c); if (k >= 0) c = sin.charAt(k); b.append(Character.isLetterOrDigit(c) || c == ':' ? c : ' '); }
        return b.toString();
    }
    static int numero(String s) {
        s = s.trim();
        if (s.matches("\\d{1,3}")) return Integer.parseInt(s);
        String[] n = {"cero", "un", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce", "trece", "catorce", "quince"};
        if (s.equals("una")) return 1;
        for (int i = 0; i < n.length; i++) if (n[i].equals(s)) return i;
        if (s.equals("veinte")) return 20; if (s.equals("veinticinco")) return 25; if (s.equals("treinta") || s.equals("media")) return 30; if (s.equals("cuarenta")) return 40;
        if (s.equals("cuarenta y cinco")) return 45; if (s.equals("cincuenta")) return 50; if (s.equals("sesenta")) return 60;
        return -1;
    }

    // ---------- Texto que se va recortando ----------
    private static final class Resto {
        String o, p;
        Resto(String s) { o = s; p = plano(s); }
        Matcher saca(String r) { Matcher m = Pattern.compile(r).matcher(p); if (!m.find()) return null; o = o.substring(0, m.start()) + " " + o.substring(m.end()); p = p.substring(0, m.start()) + " " + p.substring(m.end()); return m; }
    }

    /** null si no tiene que ver con alarmas ni recordatorios. */
    static Cita de(String dicho, Calendar ahora, boolean sonando) {
        String t = Comandos.limpiar(dicho);
        Cita c = new Cita();
        if (sonando && t.matches("(ya )?(apaga|apagala|para|parala|quita|quitala|calla|callate|silencio|detente|desactiva|cancela|ya estoy despierto|ya desperte|ya me desperte|ya me levante|desperte|me levante|gracias|buenos dias|listo|ya)( ya)?( la| el)?( alarma| despertador| recordatorio)?( gracias| alexa| alexia)*")) { c.tipo = APAGAR; return c; }
        if (sonando && t.matches("(dame |dejame )?(.* )?(minutos? mas|minutitos? mas|un rato mas|tantito mas|ratito mas)|(pospon|posponer|posponla|aplaza|mas tarde|luego)( .*)?")) { c.tipo = LUEGO; return c; }
        if (t.matches("(que|cuales|cuantas|cuantos|dime|lee|leeme|muestra|muestrame|tengo|a que hora|hay|ver|abre).*\\b(alarmas?|recordatorios?|despertador)\\b.*") && !t.matches(".*\\b(pon|ponme|programa|crea|agrega)\\b.*")) { c.tipo = LISTA; c.recordatorios = t.contains("recordatorio"); return c; }
        if (t.matches("(que|cuales) (tengo|pendientes tengo)( pendiente| pendientes)?( hoy| para hoy| mañana)?")) { c.tipo = LISTA; c.recordatorios = true; return c; }
        boolean borra = t.matches("(cancela|cancelame|quita|quitame|borra|borrame|elimina|desactiva|apaga|olvida)\\b.*\\b(alarmas?|recordatorios?|despertador|temporizador|cronometro)\\b.*");
        boolean rec = t.matches("(?:(?:me )?(?:puedes|podrias|necesito que me|quiero que me) )?(recuerdame|recuerdes|recordar|recordarme|acuerdame|hazme acordar|me recuerdas|avisame|avises)\\b.*") || t.matches("(ponme|pon|crea|agrega|haz|hazme|programa|programame|agenda|agendame|guarda|anota|necesito|quiero|nuevo)?( un| el| otro)? ?recordatorio\\b.*") || t.matches("(agenda|agendame) .*");
        boolean ala = t.matches("(?:(?:me )?(?:puedes|podrias|necesito que me|quiero que me) )?(despiertame|despertarme|despiertes|levantame|levantes|me despiertas)\\b.*") || t.matches("(ponme|pon|crea|agrega|programa|programame|activa|activame|prende|haz|necesito|quiero|nueva)?( una| la| otra| mi| el| un)? ?(alarma|despertador)\\b.*");
        boolean tie = t.matches("(ponme|pon|crea|programa|activa|inicia|haz)?( un| el)? ?(temporizador|cronometro|timer)\\b.*") || t.matches("(cuenta|avisame en|toma el tiempo de) .*\\b(minutos?|segundos?|horas?)");
        if (!borra && !rec && !ala && !tie) return null;
        if (rec && t.matches("avisame (?!a las?\\b|en\\b|el\\b|mañana\\b|cuando sean\\b|\\d).*")) return null;
        c.tipo = borra ? BORRAR : tie ? TIEMPO : rec ? RECORDATORIO : ALARMA;
        c.recordatorios = t.contains("recordatorio");
        // Lo que se dijo, sin el nombre de la asistente ni el verbo.
        Resto r = new Resto(dicho.trim());
        r.saca("^ *(?:(?:oye|hey|ok|okay|a ver|bueno) *)*(?:alexa|alexia|alexis)? *");
        r.saca("\\b(?:por favor|porfavor|porfa|porfis)\\b");
        r.saca("^ *(?:(?:me )?(?:puedes|podrias|necesito que me|quiero que me) )? *(?:recuerdame|recuerdes|recordarme|recordar|acuerdame|hazme acordar|me recuerdas|avisame|avises|despiertame|despertarme|despiertes|levantame|levantes|me despiertas|agendame|agenda(?! ?\\w* recordatorio))\\b(?: de)?");
        r.saca("^ *(?:ponme|pon|crea|agrega|haz|hazme|programa|programame|agendame|agenda|guarda|anota|activa|activame|prende|inicia|necesito|quiero|nuevo|nueva|cancela|quita|borra|elimina|desactiva|apaga)?(?: una| la| las| otra| mi| mis| el| los| un| otro| todas las| todos los)? *(?:alarmas?|despertador|recordatorios?|temporizador|cronometro|timer)\\b(?: (?:para|de) que)?");
        Matcher m = r.saca("\\bcon (?:la |una )?(?:musica|canciones|cancion|rolas?)(?: (?:de|del))? (.+)$");
        if (m != null && !rec) c.musica = m.group(1).trim();
        m = r.saca("\\b(?:(?:y )?(?:avisame|recuerdame|dime|que me avises))? *(?:con )?(?:(media hora|una hora)|(" + NUM + ") (minutos?|horas?)) (?:antes|de anticipacion)\\b");
        if (m != null) c.antes = m.group(1) != null ? (m.group(1).startsWith("media") ? 30 : 60) : numero(m.group(2)) * (m.group(3).startsWith("hora") ? 60 : 1);
        c.cuando(r, (Calendar) ahora.clone());
        String x = r.o.replaceAll("\\s+", " ").trim();
        // Palabras sueltas que unian la hora con lo demas.
        for (int i = 0; i < 4; i++) x = x.replaceAll("(?iu)^(que|de|para|a|y|el|la|por|,|\\.|:|es|tengo que|debo|hay que)\\s+(?=\\S)", "").replaceAll("(?iu)\\s+(para|a|el|y|de|en|por|que)$", "").replaceAll("^[ ,.:;]+|[ ,.:;]+$", "");
        c.texto = rec ? x : "";
        return c;
    }

    private void cuando(Resto r, Calendar a) {
        long ya = a.getTimeInMillis();
        // En 20 minutos
        Matcher m = r.saca("\\b(?:en|dentro de|de|por)? *(?:(" + NUM + ") horas?(?: (?:y|con) (" + NUM + ")(?: minutos)?)?|(" + NUM + "|\\d{1,3}) (minutos?|segundos?|minutitos?)|(media) hora|una (hora) y media)(?! de la)(?!\\w)");
        if (m != null) {
            long s;
            if (m.group(6) != null) s = 5400;
            else if (m.group(5) != null) s = 1800;
            else if (m.group(1) != null) s = (m.group(1).equals("media") ? 1800 : numero(m.group(1)) * 3600L) + (m.group(2) == null ? 0 : numero(m.group(2)) * 60L);
            else s = numero(m.group(3)) * (m.group(4).startsWith("seg") ? 1L : 60L);
            if (s > 0) { hora = ya + s * 1000; if (tipo.equals(TIEMPO)) texto = ""; }
            return;
        }
        // Dias
        String D = "(?:domingos?|lunes|martes|miercoles|jueves|viernes|sabados?)";
        int suma = -1, dia = -1;
        if (r.saca("\\b(?:todos los dias|diario|diariamente|cada dia|a diario)\\b") != null) dias = 127;
        else if (r.saca("\\b(?:entre semana|dias habiles)\\b") != null) dias = 62;
        else if (r.saca("\\b(?:los |cada )?(?:fines|fin) de semana\\b") != null) dias = 65;
        else if ((m = r.saca("\\b(?:de |del )?(" + D + ") (?:a|al) (" + D + ")\\b")) != null) { int x = dia(m.group(1)), y = dia(m.group(2)); for (int i = x; ; i = (i + 1) % 7) { dias |= 1 << i; if (i == y) break; } }
        else if ((m = r.saca("\\b(?:todos los|cada|los) ((?:" + D + ")(?:(?: y| e|,)? *(?:los )?(?:" + D + "))*)\\b")) != null) { Matcher q = Pattern.compile(D).matcher(m.group(1)); while (q.find()) dias |= 1 << dia(q.group()); }
        else if (r.saca("\\bpasado mañana\\b") != null) suma = 2;
        else if ((m = r.saca("\\b(?:el |este |proximo )*(" + D + ")\\b(?: que viene| proximo)?")) != null) dia = dia(m.group(1));
        else if (r.saca("\\bhoy\\b") != null) suma = 0;
        // Hora
        int h = -1, mi = 0;
        String parte = "";
        String Y = "(?:(?: ?:|:| y| con)? ?(\\d{2}|media|cuarto|" + NUM + ")(?: minutos)?)?";
        if ((m = r.saca("\\b(?:a |al |para |para el )(?:medio ?dia|media ?noche)\\b|\\b(?:medio ?dia|media ?noche)\\b")) != null) { h = m.group().contains("noche") ? 0 : 12; parte = "fija"; }
        else if ((m = r.saca("\\b(?:a |para )?(?:las? )?(" + NUM + "|cuarto) para las? (" + NUM + ")\\b(?: horas)?(?: *(" + MOMENTO + "))?")) != null) {
            int q = m.group(1).equals("cuarto") ? 15 : numero(m.group(1)); h = numero(m.group(2)); if (q > 0 && h >= 0) { mi = 60 - q; h = h == 0 ? 23 : h == 1 ? 12 : h - 1; } parte = m.group(3) == null ? "" : m.group(3);
        } else if ((m = r.saca("\\b(?:a|para|de|desde|como a|cuando sean)? ?las? (" + NUM + ")(?!\\w)" + Y + "(?: horas| hrs| en punto)?(?: *(" + MOMENTO + "))?(?!\\w)")) != null || (m = r.saca("(?<!\\w)(\\d{1,2})(?::(\\d{2}))(?: horas| hrs)?(?: *(" + MOMENTO + "))?(?!\\w)")) != null
                || (m = r.saca("(?<!\\w)(\\d{1,2})()(?: *(" + MOMENTO + "))(?!\\w)")) != null) {
            h = numero(m.group(1));
            String y = m.group(2);
            if (y != null && !y.isEmpty()) mi = y.equals("media") ? 30 : y.equals("cuarto") ? 15 : numero(y);
            parte = m.group(3) == null ? "" : m.group(3);
        }
        // "mañana" se busca al final, para no confundirlo con "de la mañana".
        if (dias == 0 && suma < 0 && dia < 0 && r.saca("\\bmañana\\b") != null) suma = 1;
        if (h < 0 || h > 23 || mi < 0 || mi > 59) {
            m = r.saca("\\b(?:por|en|de) la (?:mañana|tarde|noche)\\b");
            return;
        }
        if (parte.isEmpty() && (m = r.saca("\\b(?:por|en|de) la (?:mañana|tarde|noche|madrugada)\\b")) != null) parte = m.group();
        boolean sabe = !parte.isEmpty() || h > 12 || h == 0;
        if (parte.matches(".*(tarde|p ?\\.?m.*)")) { if (h < 12) h += 12; }
        else if (parte.contains("noche") && !parte.equals("fija")) { if (h == 12) h = 0; else if (h < 12 && h >= 5) h += 12; }
        else if (parte.matches(".*(madrugada|a ?\\.?m.*|mañana)")) { if (h == 12) h = 0; }
        else if (parte.contains("dia") && h < 6) h += 12;
        boolean otroDia = suma > 0 || dia >= 0 || dias != 0;
        if (!sabe) {
            if (!tipo.equals(RECORDATORIO)) { if (h < 4) h += 12; else if (h == 12) h = 12; } // una alarma es para despertar: de 4 a 11 es de la mañana
            else if (otroDia) { if (h < 7) h += 12; }
            else { // un recordatorio sin mas señas es para la proxima vez que den esas horas, de dia
                int[] op = {h % 12, h % 12 + 12};
                long mejor = Long.MAX_VALUE;
                for (int o : op) for (int d = 0; d < 2; d++) { Calendar x = poner(a, o, mi, d); if (o >= 6 && x.getTimeInMillis() > ya && x.getTimeInMillis() < mejor) { mejor = x.getTimeInMillis(); h = o; } }
            }
        }
        if (dias != 0) { hora = siguiente(ya, h, mi, dias); return; }
        if (dia >= 0) { suma = (dia - (a.get(Calendar.DAY_OF_WEEK) - 1) + 7) % 7; if (suma == 0 && poner(a, h, mi, 0).getTimeInMillis() <= ya) suma = 7; }
        long x = poner(a, h, mi, Math.max(0, suma)).getTimeInMillis();
        if (x <= ya) x = poner(a, h, mi, Math.max(0, suma) + 1).getTimeInMillis();
        hora = x;
    }
    private static int dia(String s) { for (int i = 0; i < 7; i++) if (s.matches(DIA[i])) return i; return 0; }
    private static Calendar poner(Calendar a, int h, int m, int d) { Calendar x = (Calendar) a.clone(); x.add(Calendar.DAY_OF_YEAR, d); x.set(Calendar.HOUR_OF_DAY, h); x.set(Calendar.MINUTE, m); x.set(Calendar.SECOND, 0); x.set(Calendar.MILLISECOND, 0); return x; }
    /** La proxima vez que toca, contando los dias marcados. */
    static long siguiente(long ya, int h, int m, int dias) {
        Calendar a = Calendar.getInstance();
        a.setTimeInMillis(ya);
        for (int d = 0; d < 8; d++) { Calendar x = poner(a, h, m, d); if (x.getTimeInMillis() > ya && (dias == 0 || (dias >> (x.get(Calendar.DAY_OF_WEEK) - 1) & 1) == 1)) return x.getTimeInMillis(); }
        return poner(a, h, m, 1).getTimeInMillis();
    }

    // ---------- Decirlo ----------
    static String horaDicha(Calendar c) {
        int h = c.get(Calendar.HOUR_OF_DAY), m = c.get(Calendar.MINUTE), k = h % 12 == 0 ? 12 : h % 12;
        if (m == 0 && h == 12) return "las 12 del día";
        if (m == 0 && h == 0) return "las 12 de la noche";
        return (k == 1 ? "la 1" : "las " + k) + (m == 0 ? "" : m == 30 ? " y media" : m == 15 ? " y cuarto" : " con " + m) + (h < 5 ? " de la madrugada" : h < 12 ? " de la mañana" : h < 19 ? " de la tarde" : " de la noche");
    }
    static String diaDicho(long t, long ya, int dias) {
        if (dias == 127) return "todos los días";
        if (dias == 62) return "de lunes a viernes";
        if (dias == 65) return "los fines de semana";
        String[] n = {"domingo", "lunes", "martes", "miércoles", "jueves", "viernes", "sábado"};
        if (dias != 0) { StringBuilder s = new StringBuilder(); int k = 0, q = Integer.bitCount(dias); for (int i = 1; i <= 7; i++) if ((dias >> i % 7 & 1) == 1) { s.append(k == 0 ? "los " : ++k == q ? " y " : ", "); if (k == 0) k = 1; s.append(n[i % 7]).append(i % 7 == 0 || i % 7 == 6 ? "s" : ""); } return s.toString(); }
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        a.setTimeInMillis(ya); b.setTimeInMillis(t);
        long d = Math.round((poner(b, 12, 0, 0).getTimeInMillis() - poner(a, 12, 0, 0).getTimeInMillis()) / 86400000.0);
        return d == 0 ? "hoy" : d == 1 ? "mañana" : d < 7 ? "el " + n[b.get(Calendar.DAY_OF_WEEK) - 1] : "el " + b.get(Calendar.DAY_OF_MONTH) + "/" + (b.get(Calendar.MONTH) + 1);
    }
    static String faltan(long ms) { long m = Math.max(1, Math.round(ms / 60000.0)); if (m < 60) return m == 1 ? "un minuto" : m + " minutos"; long h = m / 60; m %= 60; return (h == 1 ? "una hora" : h + " horas") + (m == 0 ? "" : " y " + (m == 1 ? "un minuto" : m + " minutos")); }
    static String saludo(int h) { return h < 5 || h >= 19 ? "Buenas noches" : h < 12 ? "Buenos días" : "Buenas tardes"; }
}
