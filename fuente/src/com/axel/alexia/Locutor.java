package com.axel.alexia;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Las frases del DJ y el corte del audio: se piden varias juntas y aqui se separan por sus silencios. */
final class Locutor {
    private static final String[] CON_CANCION = {
        "¡Súbele, súbele! Que lo que llega es {a}, con {c}.", "Y seguimos prendidos, familia. Esto es {c}, de {a}.", "Ojo con la que viene, que esta no falla. {a} y {c}.", "Para que no se te caiga el ánimo: {c}, con {a}.",
        "De la cabina para tus bocinas, {a} con {c}.", "Esta la pidió tu buen gusto. Suena {c}, de {a}.", "Agárrate del volante, porque llegó {a}. ¡{c}!", "Una joyita para el camino: {c}, de {a}.",
        "¿Te la sabes? Claro que te la sabes. {a}, {c}.", "Y sin que nadie se despegue, aquí está {a} con {c}.", "Bájale al estrés y súbele al volumen: {c}, con {a}.", "Esta va con dedicatoria para ti. {a} y su {c}.",
        "Si esta no te mueve, revísate el pulso. {c}, de {a}.", "¡Qué rolón! Directo desde la cabina, {a}, con {c}.", "Mezcla fina, compás parejo, y suena {c}, de {a}.", "Se siente, se goza, se canta. Esto es {a}: {c}."};
    private static final String[] SUELTAS = {
        "¡Y esto apenas comienza! No le cambies.", "Aquí la música manda, y tú nada más disfruta.", "Desde la cabina, puro ritmo para tu camino.", "¡Eso! Que se oiga hasta la última bocina.", "Relájate, respira, y deja que la música haga lo suyo.",
        "Si vas cantando, vas bien. ¡Con sentimiento!", "Buen camino, buena música y mejor compañía.", "¡Arriba ese ánimo! Que la que sigue también está buena.", "Tu DJ de confianza, sin comerciales y sin pausas.", "Y seguimos, seguimos, seguimos, porque aquí no se apaga nada.",
        "Un saludo para todos los que van trabajando. ¡Ánimo, que ya casi!", "¿Se siente el ritmo? ¡Claro que se siente!", "Manos al volante, oídos a la música.", "Esta cabina no descansa, y el buen gusto tampoco.", "Que no pare la fiesta, aunque vayamos despacito.",
        "Puro sabor, puro sentimiento, pura buena vibra.", "Déjate llevar, que de la música me encargo yo.", "¡Venga ese coro! Nadie te está oyendo. Bueno, yo sí.",
        "¿Se te antoja una en especial? Pídela, que esta cabina complace.", "Aquí se aceptan peticiones. Tú di cuál, y yo la pongo.", "¿Qué quieres oír después? Tú mandas, yo mezclo."};
    /** Lo que alguien le pide al DJ: {que, "ya" o "luego"}. null: no es una cancion o artista en concreto; eso lo arma el DJ a su gusto. */
    static String[] peticion(String dicho) {
        String t = Comandos.limpiar(dicho);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^((?:(?:oye|dj|diyei|una peticion|te pido|me|puedes|podrias|quiero que|a ver|y|ahora|despues|luego|al rato|enseguida|porfa|por favor|ahi|ya) )*)"
            + "(?:pon|pones|poner|ponernos|pongas|ponme|ponte|ponnos|toca|tocas|tocar|tocame|tocanos|echa|echame|echate|aventate|avientate|suelta|sueltame|sueltate|complaceme con|reproduce|reproduceme|quiero (?:oir|escuchar)|dedicame|dedica|forma)"
            + " ((?:(?:en la fila|a la fila|en la lista|despues|luego|al rato|ahora|por favor|porfa) )*)(.+?)((?: (?:en la fila|a la fila|despues|luego|al rato|despues de esta|al terminar esta|cuando acabe(?: esta)?|para la que sigue|por favor|porfa|dj))*)$").matcher(t);
        if (!m.matches()) return null;
        String q = m.group(3).replaceAll("^(?:(?:la|una|otra|esa) )?(?:cancion|rola|rolita|tema|pieza) (?:(?:de|del|que se llama|llamada|que dice) )?", "").replaceAll("^(?:la|una|esa) (?:de|que dice|que se llama) (?=.)", "").replaceAll("^(?:a|al) (?=.)", "").replaceAll(" (?:en|de) spotify$", "").trim();
        if (q.length() < 2 || Trato.idea(q) || SpotifyWeb.estilo(q) || q.matches("(?:algo|otra|otras|otro|mas|musica|canciones|rolas|puras?|puros?|lo que|la que|las que|esa|esta|eso|play|pausa|bloque|mis|unas?|unos?|variado|de todo)\\b.*") || q.matches(".*\\b(?:volumen|alarma|temporizador|recordatorio|mapa|ruta|waze|traductor|gasto|ingreso|tarea|nota|pesos|modo|animacion)\\b.*")) return null;
        return new String[]{q, (m.group(1) + " " + m.group(2) + " " + m.group(4)).matches(".*\\b(?:fila|despues|luego|al rato|cuando acabe|al terminar|para la que sigue)\\b.*") ? "luego" : "ya"};
    }
    private static final String[] VA = {"¡Va la petición!", "¡Petición aceptada!", "¡Uf, qué buen gusto! Ahí te va.", "¡Esa me la sé! Va.", "Lo que tú pidas, en esta cabina se cumple.", "¡Complaciendo peticiones!"};
    static String va() { return VA[R.nextInt(VA.length)]; }
    static final int CUANTAS = SUELTAS.length;
    private static final Random R = new Random();
    private static final List<Integer> usadas = new ArrayList<Integer>();

    static synchronized String presenta(String cancion, String artista) {
        int k; do k = R.nextInt(CON_CANCION.length); while (usadas.contains(k));
        usadas.add(k); if (usadas.size() > 9) usadas.remove(0);
        return CON_CANCION[k].replace("{c}", corto(cancion)).replace("{a}", corto(artista));
    }
    static String suelta(int k) { return SUELTAS[Math.abs(k) % SUELTAS.length]; }
    /** "Querida - Remasterizado 2018 (feat. X)" se dice "Querida". */
    static String corto(String s) { String r = s.replaceAll("\\s*[(\\[].*?[)\\]]", "").replaceAll("\\s+-\\s+.*$", "").replace("\"", "").trim(); return r.isEmpty() ? s : r; }
    /** Con que nombre se guarda el audio de una cancion. */
    static String clave(String cancion, String artista) { return Integer.toHexString((Comandos.limpiar(corto(cancion)) + "|" + Comandos.limpiar(artista)).hashCode()); }

    static String pide(List<String> frases, boolean hombre) {
        StringBuilder s = new StringBuilder("Interpreta como " + (hombre ? "un locutor y DJ" : "una locutora y DJ") + " de radio de la Ciudad de México: voz cálida, sonriente, con energía y ritmo, muy natural, como si hablara encima de la canción. Nada leído ni robótico. "
            + "Lee solo estas frases, en orden, y deja un silencio de dos segundos completos entre una y otra:\n");
        for (String f : frases) s.append("\n").append(f).append("\n");
        return s.toString();
    }

    /** Parte el audio en tantas frases, por sus silencios mas largos. null: no se pudo separar con seguridad. */
    static List<short[]> separar(short[] a, int hz, int cuantas) {
        int paso = hz / 50, n = a.length / paso;
        if (n < 10) return null;
        double[] f = new double[n]; double max = 0;
        for (int i = 0; i < n; i++) { double s = 0; for (int j = 0; j < paso; j++) { double v = a[i * paso + j]; s += v * v; } f[i] = Math.sqrt(s / paso); max = Math.max(max, f[i]); }
        double lim = Math.max(60, max * .035);
        int ini = 0, fin = n - 1;
        while (ini < n && f[ini] < lim) ini++;
        while (fin > ini && f[fin] < lim) fin--;
        if (fin - ini < 20) return null;
        List<int[]> h = new ArrayList<int[]>(); // huecos: {largo, desde}
        for (int i = ini; i <= fin; ) { if (f[i] >= lim) { i++; continue; } int d = i; while (i <= fin && f[i] < lim) i++; h.add(new int[]{i - d, d}); }
        java.util.Collections.sort(h, new java.util.Comparator<int[]>() { @Override public int compare(int[] x, int[] y) { return y[0] - x[0]; } });
        if (h.size() < cuantas - 1) return null;
        List<int[]> c = new ArrayList<int[]>(h.subList(0, cuantas - 1));
        for (int[] x : c) if (x[0] < 28) return null; // menos de medio segundo no separa frases
        if (cuantas > 1 && h.size() >= cuantas && c.get(cuantas - 2)[0] < h.get(cuantas - 1)[0] * 1.2) return null; // no se distingue cual silencio separa
        java.util.Collections.sort(c, new java.util.Comparator<int[]>() { @Override public int compare(int[] x, int[] y) { return x[1] - y[1]; } });
        List<short[]> r = new ArrayList<short[]>();
        int de = ini;
        for (int i = 0; i < cuantas; i++) {
            int hasta = i < cuantas - 1 ? c.get(i)[1] : fin + 1;
            if (hasta - de < 40 || hasta - de > 50 * 14) return null; // de 0.8 a 14 segundos
            r.add(fuerte(Arrays.copyOfRange(a, Math.max(0, de - 3) * paso, Math.min(a.length, (hasta + 6) * paso))));
            if (i < cuantas - 1) de = c.get(i)[1] + c.get(i)[0];
        }
        return r;
    }
    /** Que se oiga bien encima de la cancion. */
    static short[] fuerte(short[] x) {
        int p = 1; for (short v : x) p = Math.max(p, Math.abs((int) v));
        double g = Math.min(6, 26000.0 / p) * 1.5;
        short[] r = new short[x.length];
        for (int i = 0; i < x.length; i++) r[i] = (short) Math.round(31000 * Math.tanh(x[i] * g / 31000)); // redondea los picos en vez de cortarlos
        return r;
    }
    static byte[] wav(short[] s, int hz) {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + s.length * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{'R', 'I', 'F', 'F'}).putInt(36 + s.length * 2).put(new byte[]{'W', 'A', 'V', 'E', 'f', 'm', 't', ' '}).putInt(16).putShort((short) 1).putShort((short) 1).putInt(hz).putInt(hz * 2).putShort((short) 2).putShort((short) 16).put(new byte[]{'d', 'a', 't', 'a'}).putInt(s.length * 2);
        for (short v : s) b.putShort(v);
        return b.array();
    }
    /** De lo que manda el servicio (con o sin encabezado) a sonido. */
    static short[] sonido(byte[] b) {
        int de = 0;
        if (b.length > 44 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F') { de = 44; for (int i = 12; i < Math.min(b.length - 8, 4000); i++) if (b[i] == 'd' && b[i + 1] == 'a' && b[i + 2] == 't' && b[i + 3] == 'a') { de = i + 8; break; } }
        short[] r = new short[(b.length - de) / 2];
        for (int i = 0; i < r.length; i++) r[i] = (short) (b[de + i * 2] & 255 | b[de + i * 2 + 1] << 8);
        return r;
    }
    private Locutor() { }
}
