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
    boolean yaPaso;     // dijo "hoy", pero esa hora ya paso
    boolean recordatorios; // borrar o listar recordatorios en vez de alarmas

    private static final String[] N = new String[60];
    static {
        String[] u = {"cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce", "trece", "catorce", "quince", "dieciseis", "diecisiete", "dieciocho", "diecinueve", "veinte", "veintiuno", "veintidos", "veintitres", "veinticuatro", "veinticinco", "veintiseis", "veintisiete", "veintiocho", "veintinueve"}, d = {"treinta", "cuarenta", "cincuenta"};
        for (int k = 0; k < 60; k++) N[k] = k < 30 ? u[k] : d[k / 10 - 3] + (k % 10 == 0 ? "" : " y " + u[k % 10]);
    }
    /** Los numeros de uno a otro, en letras; los largos primero para que no se corten. */
    private static String letras(int a, int b) { StringBuilder r = new StringBuilder(); for (int k = b; k >= a; k--) r.append(r.length() == 0 ? "" : "|").append(N[k]); return r.toString(); }
    private static final String HORA = "(?:\\d{1,2}|una|" + letras(0, 23) + ")", MIN = "(?:\\d{1,2}|" + letras(0, 59) + ")", NUM = "(?:\\d{1,3}|sesenta|" + letras(0, 59) + "|una|un|media)";
    private static final String MOMENTO = "(?:(?:de|en|por) la (?:mañana|tarde|noche|madrugada)|del? (?:medio ?dia)|[ap]m\\b)";
    // Los minutos: "y media", "con 20", "30", "cuarenta y cinco". Sin "y" ni "con" deben ser de dos cifras, para no confundirlos con otra cosa.
    private static final String MINUTOS = "(?: *: *(\\d{2})| +(?:y|con) +(media|cuarto|" + MIN + ")(?: minutos)?| +(\\d{2}|" + letras(10, 59) + "|cero " + "(?:" + letras(1, 9) + "))(?: minutos)?(?! +(?:de (?!la )|pesos|litros|minutos|horas)))?";
    private static final String RELOJ = "\\b(?:(?:a|para|de|desde|como a|cuando sean)? ?las? )(" + HORA + ")(?!\\w)(?: +(?:horas|hrs))?" + MINUTOS + "(?: +(?:horas|hrs|en punto))*(?: *(" + MOMENTO + "))?(?: +(?:y|con) +(" + MIN + ") minutos)?(?!\\w)";
    private static final String MES = "(?:enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|octubre|noviembre|diciembre)";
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
        s = s.trim().replaceFirst("^cero (?=\\S)", "");
        if (s.matches("\\d{1,3}")) return Integer.parseInt(s);
        if (s.equals("un") || s.equals("una")) return 1;
        if (s.equals("media")) return 30;
        if (s.equals("sesenta")) return 60;
        for (int i = 0; i < 60; i++) if (N[i].equals(s)) return i;
        return -1;
    }
    /** Google escribe "5:30 p. m."; aqui queda "5:30 pm". */
    static String derecho(String s) { return s.replaceAll("(?iu)(?<=[\\d\\s])([ap])\\s*\\.\\s*m\\b\\s*\\.?", " $1m ").replaceAll("(?iu)(?<=\\d)\\s*([ap])\\s?m\\b", " $1m").replaceAll("(?iu)(?<=\\d)\\.(?=\\d{2}\\b)", ":").replaceAll("(?iu)(?<=\\blas )(\\d{1,2})([0-5]\\d)(?![\\d:])", "$1:$2").replaceAll("\\s+", " ").trim(); }
    /** Trae una hora de reloj o "en tantos minutos". */
    static boolean trae(String s) { String p = plano(derecho(s)); return Pattern.compile(RELOJ).matcher(p).find() || p.matches(".*\\b(?:en|dentro de) " + NUM + " (?:minutos?|horas?).*") || p.matches(".*\\bmedio ?dia\\b.*"); }

    // ---------- Texto que se va recortando ----------
    private static final class Resto {
        String o, p;
        Resto(String s) { o = s; p = plano(s); }
        Matcher saca(String r) { Matcher m = Pattern.compile(r).matcher(p); if (!m.find()) return null; o = o.substring(0, m.start()) + " " + o.substring(m.end()); p = p.substring(0, m.start()) + " " + p.substring(m.end()); return m; }
    }

    /** null si no tiene que ver con alarmas ni recordatorios. */
    static Cita de(String dicho, Calendar ahora, boolean sonando) {
        dicho = derecho(dicho);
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
        // "Pon la cancion X hoy a las 6 de la tarde": es una alarma que toca esa cancion.
        boolean cita = !borra && !rec && !ala && !tie && (t.matches("(?:cuando|a la hora que|en cuanto) (?:suene|toque|sea la hora de) (?:la |mi )?alarma\\b.*") || t.matches("(?:pon|ponme|toca|tocame|reproduce|reproduceme|quiero que (?:me )?(?:pongas|suene|toques|reproduzcas)|que (?:me )?(?:suene|pongas))\\b.*") && plano(dicho).matches(".*(?:\\ba|\\bpara) +(?=las? )(?:" + RELOJ + ").*") && t.matches(".*(?:\\b[ap]m\\b|\\bde la (?:mañana|tarde|noche|madrugada)\\b|\\bhoy\\b|(?<!la )\\bmañana\\b).*"));
        if (cita) ala = true;
        if (!borra && !rec && !ala && !tie) return null;
        if (rec && t.matches("avisame (?!a las?\\b|en\\b|el\\b|mañana\\b|cuando sean\\b|\\d).*")) return null;
        c.tipo = borra ? BORRAR : tie ? TIEMPO : rec ? RECORDATORIO : ALARMA;
        c.recordatorios = t.contains("recordatorio");
        // Lo que se dijo, sin el nombre de la asistente ni el verbo.
        Resto r = new Resto(dicho.trim());
        r.saca("^ *(?:(?:oye|hey|ok|okay|a ver|bueno) *)*(?:alexa|alexia|alexis)? *");
        r.saca("\\b(?:por favor|porfavor|porfa|porfis)\\b");
        r.saca("^ *(?:(?:me )?(?:puedes|podrias|necesito que me|quiero que me) )? *(?:recuerdame|recuerdes|recordarme|recordar|acuerdame|hazme acordar|me recuerdas|avisame|avises|despiertame|despertarme|despiertes|levantame|levantes|me despiertas|agendame|agenda(?! ?\\w* recordatorio))\\b(?: de\\b)?");
        r.saca("^ *(?:ponme|pon|crea|agrega|haz|hazme|programa|programame|agendame|agenda|guarda|anota|activa|activame|prende|inicia|necesito|quiero|nuevo|nueva|cancela|quita|borra|elimina|desactiva|apaga)?(?: una| la| las| otra| mi| mis| el| los| un| otro| todas las| todos los)? *(?:alarmas?|despertador|recordatorios?|temporizador|cronometro|timer)\\b(?: (?:para|de) que)?");
        r.saca("^ *(?:cuando|a la hora que|en cuanto) (?:suene|toque|sea la hora de) (?:la |mi )?alarma\\b");
        if (!borra && !tie) c.cancion(r, rec);
        Matcher m;
        m = r.saca("\\b(?:(?:y )?(?:avisame|recuerdame|dime|que me avises))? *(?:con )?(?:(media hora|una hora)|(" + NUM + ") (minutos?|horas?)) (?:antes|de anticipacion)\\b");
        if (m != null) c.antes = m.group(1) != null ? (m.group(1).startsWith("media") ? 30 : 60) : numero(m.group(2)) * (m.group(3).startsWith("hora") ? 60 : 1);
        c.cuando(r, (Calendar) ahora.clone());
        String x = r.o.replaceAll("\\s+", " ").trim();
        // Palabras sueltas que unian la hora con lo demas.
        for (int i = 0; i < 4; i++) x = x.replaceAll("(?iu)^(que diga|diga|que|de|para|a|y|el|la|por|,|\\.|:|es|tengo que|debo|hay que)\\s+(?=\\S)", "").replaceAll("(?iu)\\s+(para|a|el|y|de|en|por|que)$", "").replaceAll("^[ ,.:;]+|[ ,.:;]+$", "");
        c.texto = rec ? x : "";
        return c;
    }

    private static final String COSA = "(?:cancion(?:es)?|musica|rolas?|tema|playlist|lista)", FECHA = "(?:(?:para )?(?:hoy|pasado mañana|(?<!la )mañana)\\b|(?:para |todos )?(?:el|los) (?:domingos?|lunes|martes|miercoles|jueves|viernes|sabados?|dia \\d|dias|\\d{1,2} de " + MES + ")|todos los dias|entre semana|de (?:lunes|martes) a )";
    /** Separa la cancion de lo demas: "con la cancion X a las 7", "a las 7 y que suene X". */
    private void cancion(Resto r, boolean rec) {
        String con = "(?:con|usando|y|que|para que|, *)", verbo = "(?:suene|suena|toque|toques|toca|tocame|ponga|pongas|pon|ponme|ponla|reproduce|reproduceme|reproduzca|reproduzcas|despiertes con|despiertame con|escuche|se escuche|se reproduzca)";
        String spot = "(?:(?:abre|abreme|abras|abra|usa|entra a|entres a) (?:el |a )?spotify(?: (?:y|con|para|que))* *)";
        String quien = "(?:(?:la |una |el |un |las |mi |esta |esa )?" + COSA + "(?: (?:llamada|que se llama|que dice|que es))?(?: (?:de|del))?)";
        // En un recordatorio debe decir cancion, musica o Spotify; si no, "hablar con Juan" se tomaria por cancion.
        String regla = rec ? "\\b(?:" + con + " *)*(?:me )?(?:" + spot + "(?:(?:que )?(?:me )?" + verbo + " )?" + quien + "?|(?:con|(?:me )?" + verbo + ") " + quien + ") +(.+)$"
                : "\\b(?:" + con + " *)*(?:me )?(?:" + spot + "(?:(?:que )?(?:me )?" + verbo + " )?" + quien + "?|" + verbo + "(?: " + quien + ")?|(?:con|usando)(?: " + quien + ")?(?! +" + NUM + " minutos)) +(.+)$";
        Matcher m = Pattern.compile(regla).matcher(r.p);
        if (!m.find()) return;
        String x = r.o.substring(m.start(1), m.end(1)), px = r.p.substring(m.start(1), m.end(1)), antes = r.o.substring(0, m.start());
        if (px.trim().matches("(?:" + MIN + "|media|cuarto)(?: minutos)?(?: " + MOMENTO + ")?")) return; // "las 7 con 30": son los minutos
        // Si la hora o el dia quedaron despues del nombre de la cancion, se regresan a su lugar.
        int k = px.length();
        Matcher q = Pattern.compile("(?:\\b" + FECHA + " *)*(?:" + RELOJ + ")").matcher(px);
        if (!Pattern.compile(RELOJ).matcher(plano(antes)).find() && q.find()) k = q.start();
        else { q = Pattern.compile("\\b" + FECHA + "[^,]{0,25}$").matcher(px); if (!Pattern.compile("\\b" + FECHA).matcher(plano(antes)).find() && q.find() && q.start() > 0) k = q.start(); }
        String resto = x.substring(k);
        x = x.substring(0, k);
        for (int i = 0; i < 3; i++) x = x.trim().replaceAll("(?iu)\\s*(?:(?:para )?cuando (?:suene|toque|despierte|me despierte|sea la hora).*|(?:en|de|desde) spotify|por favor|a esa hora|para|,)$", "").replaceAll("^[ ,.:;“\"]+|[ ,.:;”\"]+$", "");
        if (x.isEmpty()) return;
        musica = x;
        r.o = antes + " " + resto; r.p = plano(r.o);
    }

    private void cuando(Resto r, Calendar a) {
        long ya = a.getTimeInMillis();
        // En 20 minutos. Si dijo una hora de reloj, "con 10 minutos" es parte de esa hora.
        boolean reloj = !tipo.equals(TIEMPO) && Pattern.compile(RELOJ).matcher(r.p).find() && !r.p.matches(".*\\b(?:en|dentro de) (?:" + NUM + " (?:horas?|minutos?)|media hora).*");
        Matcher m = reloj ? null : r.saca("\\b(?:(?:en|dentro de|de|por) +" + (tipo.equals(TIEMPO) ? ")?" : ")") + "(?:(" + NUM + ") horas?(?: (?:y|con) (" + NUM + ")(?: minutos)?)?|(" + NUM + ") (minutos?|segundos?|minutitos?)|(media) hora|una (hora) y media)(?! de la)(?!\\w)");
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
        boolean hoy = false;
        String parte = "";
        Calendar fecha = null;
        // "El 29 de diciembre", "el dia 30"
        if ((m = r.saca("\\b(?:para )?(?:el )?(?:dia )?(\\d{1,2}|primero|" + letras(1, 31) + ") de (" + MES + ")(?: del? (20\\d{2}))?\\b")) != null || (m = r.saca("\\b(?:para )?(?:el )?dia (\\d{1,2}|primero|" + letras(1, 31) + ")()()\\b(?! de)")) != null) {
            int d = m.group(1).equals("primero") ? 1 : numero(m.group(1));
            String[] me = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};
            int mes = -1;
            for (int i = 0; m.group(2) != null && i < 12; i++) if (m.group(2).startsWith(me[i]) || i == 8 && m.group(2).startsWith("set")) mes = i;
            if (d >= 1 && d <= 31) {
                fecha = poner(a, 0, 0, 0);
                for (int i = 0; i < 24 && (fecha.get(Calendar.DAY_OF_MONTH) != d || mes >= 0 && fecha.get(Calendar.MONTH) != mes || poner(a, 0, 0, 0).after(fecha)) ; ) { fecha.add(Calendar.DAY_OF_YEAR, 1); if (fecha.getTimeInMillis() - ya > 370L * 86400000) { fecha = null; break; } }
                if (fecha != null) { suma = (int) Math.round((fecha.getTimeInMillis() - poner(a, 0, 0, 0).getTimeInMillis()) / 86400000.0); r.saca("\\b(?:el |este |proximo )*" + "(?:domingo|lunes|martes|miercoles|jueves|viernes|sabado)\\b"); }
            }
        }
        if (suma >= 0) { /* ya se sabe el dia */ }
        else if (r.saca("\\b(?:para )?(?:el dia de )?hoy\\b(?: mismo)?") != null) { suma = 0; hoy = true; }
        else if ((m = r.saca("\\besta (mañana|tarde|noche|madrugada)\\b")) != null) { suma = 0; hoy = true; parte = "de la " + m.group(1); }
        else if (r.saca("\\bpasado mañana\\b") != null) suma = 2;
        else if (r.saca("(?<!la )\\bmañana\\b(?: mismo)?") != null) suma = 1;
        if (suma >= 0) r.saca("^? *\\b(?:el |que es |es )*(?:domingo|lunes|martes|miercoles|jueves|viernes|sabado)\\b"); // "hoy sabado": manda el "hoy"
        else        if (r.saca("\\b(?:todos los dias|diario|diariamente|cada dia|a diario)\\b") != null) dias = 127;
        else if (r.saca("\\b(?:entre semana|dias habiles)\\b") != null) dias = 62;
        else if (r.saca("\\b(?:los |cada )?(?:fines|fin) de semana\\b") != null) dias = 65;
        else if ((m = r.saca("\\b(?:de |del )?(" + D + ") (?:a|al) (" + D + ")\\b")) != null) { int x = dia(m.group(1)), y = dia(m.group(2)); for (int i = x; ; i = (i + 1) % 7) { dias |= 1 << i; if (i == y) break; } }
        else if ((m = r.saca("\\b(?:todos los|cada|los) ((?:" + D + ")(?:(?: y| e|,)? *(?:los )?(?:" + D + "))*)\\b")) != null) { Matcher q = Pattern.compile(D).matcher(m.group(1)); while (q.find()) dias |= 1 << dia(q.group()); }
        else if ((m = r.saca("\\b(?:el |este |proximo )*(" + D + ")\\b(?: que viene| proximo)?")) != null) dia = dia(m.group(1));
        // Hora
        int h = -1, mi = 0;
        if ((m = r.saca("\\b(?:a |al |para |para el )(?:medio ?dia|media ?noche)\\b|\\b(?:medio ?dia|media ?noche)\\b")) != null) { h = m.group().contains("noche") ? 0 : 12; parte = "fija"; }
        else if ((m = r.saca("\\b(?:a |para )?(?:las? )?(" + MIN + "|cuarto)(?: minutos)? para las? (" + HORA + ")\\b(?: horas)?(?: *(" + MOMENTO + "))?")) != null) {
            int q = m.group(1).equals("cuarto") ? 15 : numero(m.group(1)); h = numero(m.group(2)); if (q > 0 && h >= 0) { mi = 60 - q; h = h == 0 ? 23 : h == 1 ? 12 : h - 1; } if (m.group(3) != null) parte = m.group(3);
        } else if ((m = r.saca(RELOJ)) != null || (m = r.saca("(?<!\\w)(\\d{1,2}|" + letras(1, 12) + "|una)(?!\\w)" + MINUTOS + "(?: +(?:horas|hrs))?(?: *(" + MOMENTO + "))()(?!\\w)")) != null || (m = r.saca("(?<!\\w)(\\d{1,2}):(\\d{2})()()()()(?!\\w)")) != null) {
            h = numero(m.group(1));
            String y = "";
            for (int g : new int[]{2, 3, 4, 6}) if (y.isEmpty() && m.group(g) != null) y = m.group(g);
            if (!y.isEmpty()) mi = y.equals("media") ? 30 : y.equals("cuarto") ? 15 : numero(y);
            if (m.group(5) != null && !m.group(5).isEmpty()) parte = m.group(5);
        }
        if (h < 0 || h > 23 || mi < 0 || mi > 59) {
            m = r.saca("\\b(?:por|en|de) la (?:mañana|tarde|noche)\\b");
            return;
        }
        if (parte.isEmpty() && (m = r.saca("\\b(?:por|en|de) la (?:mañana|tarde|noche|madrugada)\\b")) != null) parte = m.group();
        boolean sabe = !parte.isEmpty() || h > 12 || h == 0;
        if (parte.matches(".*(tarde|pm.*)")) { if (h < 12) h += 12; }
        else if (parte.contains("noche") && !parte.equals("fija")) { if (h == 12) h = 0; else if (h < 12 && h >= 5) h += 12; }
        else if (parte.matches(".*(madrugada|am.*|mañana)")) { if (h == 12) h = 0; }
        else if (parte.contains("dia") && h < 6) h += 12;
        if (hoy && !sabe) { // dijo "hoy": es la siguiente vez que den esas horas, hoy mismo
            for (int o : new int[]{h % 12, h % 12 + 12}) if (poner(a, o, mi, 0).getTimeInMillis() > ya) { h = o; sabe = true; break; }
        }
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
        if (x <= ya) { x = poner(a, h, mi, Math.max(0, suma) + 1).getTimeInMillis(); yaPaso = hoy; }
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

    // ---------- Cuando no se le entendio: lo que saco Gemini ----------
    static String pide(String dicho, Calendar a) {
        return "Hoy es " + new java.text.SimpleDateFormat("EEEE yyyy-MM-dd HH:mm", new Locale("es")).format(a.getTime()) + ". Una persona en México le dijo a su asistente: \"" + dicho.replace('"', ' ') + "\". Contesta SOLO un JSON {\"tipo\":\"alarma\"|\"recordatorio\"|\"nada\",\"fecha\":\"yyyy-MM-dd HH:mm\" o \"\" si no dijo hora,\"dias\":[números de 0 domingo a 6 sábado, solo si se repite],\"texto\":\"qué recordar\",\"musica\":\"canción, artista o género que quiere oír\"}. Si no dijo mañana o tarde, elige la próxima vez que den esas horas. No inventes nada que no haya dicho.";
    }
    static Cita deJson(String s, long ya) {
        try {
            org.json.JSONObject j = new org.json.JSONObject(s.substring(s.indexOf('{'), s.lastIndexOf('}') + 1));
            Cita c = new Cita();
            c.tipo = j.optString("tipo");
            if (!c.tipo.equals(ALARMA) && !c.tipo.equals(RECORDATORIO)) return null;
            c.texto = c.tipo.equals(RECORDATORIO) ? j.optString("texto").trim() : "";
            c.musica = j.optString("musica").trim();
            org.json.JSONArray d = j.optJSONArray("dias");
            for (int i = 0; d != null && i < d.length(); i++) if (d.optInt(i, -1) >= 0 && d.optInt(i) < 7) c.dias |= 1 << d.optInt(i);
            if (!j.optString("fecha").isEmpty()) c.hora = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(j.optString("fecha")).getTime();
            if (c.hora != 0 && (c.hora <= ya - 60000 || c.hora > ya + 400L * 86400000)) return null;
            return c;
        } catch (Exception e) { return null; }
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
