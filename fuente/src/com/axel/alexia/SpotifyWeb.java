package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Conexion oficial de Spotify: busca y le da play en este telefono. No usa clave secreta. */
class SpotifyWeb {
    interface Almacen { String leer(String k); void guardar(String k, String v); }
    static final class Falla extends IOException {
        final int codigo;
        final String detalle;
        Falla(int c, String m) { this(c, m, ""); }
        Falla(int c, String m, String d) { super(m); codigo = c; detalle = d; }
    }
    static final String CLIENTE = "143c9046292a4ea3a1b093b5bc2b5373"; // identificador publico de la app "Spoty Axel"; no es la clave secreta
    static final int PUERTO = 8888;
    static final String PERMISOS = "user-modify-playback-state user-read-playback-state user-read-currently-playing user-top-read playlist-modify-private";
    String cuentas = "https://accounts.spotify.com", api = "https://api.spotify.com/v1";
    private final Almacen a;
    private static final String GENEROS = "(cumbias?|salsa|bachatas?|merengue|reggaeton|regueton|rock|pop|banda|norteñas?|corridos?|corridos tumbados|rancheras?|mariachi|boleros?|baladas?|electronica|house|techno|trap|rap|hip hop|jazz|blues|metal|punk|ska|reggae|clasica|instrumental|sonidero|sonideras|huapangos?|vallenatos?|duranguense|grupera|disco|funk|soul|indie|lofi|relajante|romanticas?|fiesta|para bailar|para manejar|navideñas?|navidad|villancicos|ochentas?|noventas?|setentas?|[5-9]0s?|2000s?|exitos?|hits|playlist|lista|del momento|de moda|top 50)";
    private static final String RELLENO = "(de|del|la|las|el|los|en|y|con|puros?|puras?|musica|canciones|mejores|grandes|años?|español|ingles|mexican[oa]s?|mexico|viej[oa]s?|clasic[oa]s?|nuev[oa]s?|mas|sonad[oa]s?|escuchad[oa]s?|actual(es)?|momento|moda|para|tumbados|romanticas?)";

    SpotifyWeb(Almacen a) { this.a = a; }

    void sinFalla() { a.guardar("sp_falla", ""); }
    boolean conectado() { return !a.leer("sp_renovar").isEmpty(); }
    void desconectar() { for (String k : new String[]{"sp_renovar", "sp_acceso", "sp_vence", "sp_verif", "sp_estado", "sp_aparato"}) a.guardar(k, ""); }

    String direccionEntrar(int puerto) throws Exception {
        String v = azar(48), e = azar(16);
        String id = CLIENTE;
        a.guardar("sp_id", id);
        a.guardar("sp_regreso", "http://127.0.0.1:" + puerto + "/callback");
        a.guardar("sp_verif", v);
        a.guardar("sp_estado", e);
        String reto = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(v.getBytes("US-ASCII")));
        return cuentas + "/authorize?response_type=code&show_dialog=true&client_id=" + u(id) + "&scope=" + u(PERMISOS) + "&redirect_uri=" + u(a.leer("sp_regreso"))
                + "&state=" + e + "&code_challenge_method=S256&code_challenge=" + reto;
    }

    void terminarEntrada(String codigo, String estado) throws Exception {
        String bueno = a.leer("sp_estado");
        if (bueno.isEmpty() || !bueno.equals(estado) || codigo == null) throw new Falla(0, "La respuesta de Spotify no coincide. Intenta conectar otra vez.");
        a.guardar("sp_estado", "");
        pedirLlave("grant_type=authorization_code&code=" + u(codigo) + "&redirect_uri=" + u(a.leer("sp_regreso")) + "&client_id=" + u(a.leer("sp_id")) + "&code_verifier=" + a.leer("sp_verif"));
        a.guardar("sp_verif", "");
        a.guardar("sp_falla", "");
    }

    private void pedirLlave(String forma) throws Exception {
        JSONObject j = new JSONObject(firme("POST", cuentas + "/api/token", forma, null));
        a.guardar("sp_acceso", j.getString("access_token"));
        a.guardar("sp_vence", String.valueOf(System.currentTimeMillis() + j.optInt("expires_in", 3600) * 1000L - 60000));
        String r = j.optString("refresh_token");
        if (!r.isEmpty()) a.guardar("sp_renovar", r);
    }

    /** Da una llave vigente. "mala" es la que Spotify acaba de rechazar; si otra busqueda ya la cambio, no la renueva dos veces. */
    private synchronized String llave(String mala) throws Exception {
        String v = a.leer("sp_vence"), hoy = a.leer("sp_acceso");
        boolean vencida = hoy.isEmpty() || v.isEmpty() || System.currentTimeMillis() > Long.parseLong(v);
        if (vencida || hoy.equals(mala)) {
            try { pedirLlave("grant_type=refresh_token&refresh_token=" + u(a.leer("sp_renovar")) + "&client_id=" + u(a.leer("sp_id"))); }
            catch (Falla f) {
                // Solo se olvida la conexion si Spotify dice que ya no vale. Otras fallas se reintentan despues.
                if (f.detalle.contains("invalid_grant") && vencida) { a.guardar("sp_renovar", ""); throw new Falla(401, "La conexión con Spotify venció. Toca Conectar Spotify otra vez.", f.detalle); }
                throw f;
            }
        }
        return a.leer("sp_acceso");
    }

    int pausa = 500;
    /** Cuando Spotify contesta 500, 502, 503 o 504 es una falla suya de un momento: se le vuelve a pedir. Lo que no se debe repetir (siguiente cancion, crear lista) va una sola vez. */
    private String firme(String m, String url, String cuerpo, String k) throws Exception {
        for (int i = 0; ; i++) try { return llamar(m, url, cuerpo, k); }
        catch (Falla f) { if (f.codigo < 500 || i >= 3 || m.equals("POST") && !url.endsWith("/api/token")) throw f; Thread.sleep(pausa * (1 + 2 * i)); }
    }
    private String pedir(String m, String ruta, String cuerpo) throws Exception {
        String k = llave(null);
        try {
            try { return firme(m, api + ruta, cuerpo, k); }
            catch (Falla f) { if (f.codigo != 401 || f.detalle.toLowerCase(Locale.ROOT).contains("permission")) throw f; return firme(m, api + ruta, cuerpo, llave(k)); }
        } catch (Falla f) {
            a.guardar("sp_falla", f.codigo + " en " + m + " " + ruta.replaceAll("\\?.*", "") + (f.detalle.isEmpty() ? "" : ": " + f.detalle));
            throw f;
        }
    }

    /** Lo que se va a tocar: cuerpo para Spotify y nombre para decirlo. */
    static final class Eleccion { JSONObject cuerpo; String nombre; boolean duda;
        String primera() { JSONArray l = cuerpo.optJSONArray("uris"); return l == null ? cuerpo.optString("context_uri") : l.optString(0); }
        /** Lo que Spotify dice que suena, es lo que se pidio. */
        boolean es(String[] s) { if (s == null) return false; if (!cuerpo.has("uris")) return true; if (primera().endsWith(":" + s[0])) return true; String a = n(s[1]), b = n(nombre.replaceFirst(", de [^,]*$", "")); return !a.isEmpty() && (a.equals(b) || b.startsWith(a) || a.startsWith(b)); } final java.util.List<String[]> pistas = new java.util.ArrayList<String[]>(); }

    static String n(String s) { return Comandos.limpiar(s.replaceAll("(?i)\\s*[(\\[].*?[)\\]]", " ").replaceAll("(?i)\\s+-\\s+.*(remaster|version|versión|live|vivo|edit|mix|single).*$", "")); }

    /** Arma un bloque con varias canciones "Titulo - Artista". Las que no existan se saltan. */
    Eleccion bloque(java.util.List<String> cs, Gustos g) throws Exception {
        java.util.concurrent.ExecutorService ex = java.util.concurrent.Executors.newFixedThreadPool(4);
        java.util.List<java.util.concurrent.Future<JSONObject>> fs = new java.util.ArrayList<java.util.concurrent.Future<JSONObject>>();
        llave(null);
        for (final String c : cs) fs.add(ex.submit(new java.util.concurrent.Callable<JSONObject>() { @Override public JSONObject call() throws Exception {
            String[] p = c.split(" - ", 2);
            JSONArray l = lista(new JSONObject(pedir("GET", "/search?type=track&limit=5&q=" + u(c.replace(" - ", " ")), null)), "tracks");
            for (int i = 0; i < l.length(); i++) {
                JSONObject x = l.optJSONObject(i);
                if (x == null) continue;
                String nom = n(x.optString("name")), pn = n(p[0]), art = n(artista(x)), pa = p.length > 1 ? n(p[1]) : "";
                if ((nom.contains(pn) || pn.contains(nom)) && !nom.isEmpty() && (pa.isEmpty() || art.contains(pa) || pa.contains(art))) return x;
            }
            return null;
        } }));
        ex.shutdown();
        Eleccion e = new Eleccion();
        JSONArray us = new JSONArray();
        Set<String> ya = new HashSet<String>();
        Exception mala = null;
        for (java.util.concurrent.Future<JSONObject> f : fs) {
            try {
                JSONObject x = f.get();
                if (x == null || g != null && g.evita(artista(x)) || !ya.add(x.getString("uri"))) continue;
                us.put(x.getString("uri"));
                e.pistas.add(new String[]{x.getString("uri"), x.optString("name"), artista(x)});
                if (e.nombre == null) e.nombre = x.optString("name") + ", de " + artista(x);
            } catch (java.util.concurrent.ExecutionException z) { if (z.getCause() instanceof Exception) mala = (Exception) z.getCause(); }
        }
        if (us.length() == 0) { if (mala != null) throw mala; return null; }
        e.cuerpo = new JSONObject().put("uris", us);
        return e;
    }

    /** Canciones ya conocidas, revueltas, sin tener que buscarlas. */
    static Eleccion conocidas(java.util.List<String[]> l, int cuantas) throws Exception {
        java.util.List<String[]> r = new java.util.ArrayList<String[]>(l);
        java.util.Collections.shuffle(r);
        Eleccion e = new Eleccion();
        JSONArray us = new JSONArray();
        for (int i = 0; i < r.size() && i < cuantas; i++) { us.put(r.get(i)[0]); e.pistas.add(r.get(i)); }
        if (us.length() == 0) return null;
        e.nombre = r.get(0)[1] + ", de " + r.get(0)[2];
        e.cuerpo = new JSONObject().put("uris", us);
        return e;
    }

    /** Crea la lista en la cuenta de Axel (privada) o le suma canciones. Devuelve su clave. */
    String enCuenta(String id, String nombre, java.util.List<String[]> cs) throws Exception {
        if (id.isEmpty()) id = new JSONObject(pedir("POST", "/me/playlists", new JSONObject().put("name", nombre).put("public", false).put("description", "Hecha con Alexia").toString())).getString("id");
        for (int i = 0; i < cs.size(); i += 100) {
            JSONArray us = new JSONArray();
            for (int k = i; k < cs.size() && k < i + 100; k++) us.put(cs.get(k)[0]);
            pedir("POST", "/playlists/" + u(id) + "/items", new JSONObject().put("uris", us).toString());
        }
        return id;
    }

    void formar(Eleccion e, String aparato) throws Exception {
        JSONArray l = e.cuerpo.getJSONArray("uris");
        String d = aparato == null || aparato.isEmpty() ? "" : "&device_id=" + u(aparato); // sin device_id encola en el que está activo (más seguro)
        for (int i = 0; i < l.length(); i++) pedir("POST", "/me/player/queue?uri=" + u(l.getString(i)) + d, "");
    }

    /** "Cumbias viejitas", "rock en español": es un estilo, no una cancion. */
    static boolean estilo(String q) { return (" " + Comandos.limpiar(q) + " ").replaceAll("(?<= )" + GENEROS + "(?= )", "").replaceAll("(?<= )" + RELLENO + "(?= )", "").trim().isEmpty(); }
    Eleccion elegir(String que, boolean varias) throws Exception {
        String q = Comandos.limpiar(que);
        JSONObject r = new JSONObject(pedir("GET", "/search?type=track,artist,playlist&limit=10&q=" + u(consulta(q, que)), null));
        JSONArray artistas = lista(r, "artists"), pistas = lista(r, "tracks"), listas = lista(r, "playlists");
        Eleccion e = new Eleccion();
        boolean puroEstilo = estilo(q);
        for (int i = 0; i < artistas.length() && !puroEstilo; i++) {
            JSONObject x = artistas.optJSONObject(i);
            if (x != null && n(x.optString("name")).equals(q)) return contexto(e, x);
        }
        // Una coleccion (exitos, decadas, "para la fiesta", generos sueltos) va a una LISTA variada, aunque la frase sea larga; no a una sola cancion.
        boolean coleccion = varias || q.matches("(.* )?(exitos?|exitazos|hits|del momento|de moda|top 50|ochentas?|noventas?|setentas?|sesentas?|[5-9]0s?|2000s?|clasic[oa]s|clasicazos|del recuerdo|del ayer|viejit[oa]s|retro|variad[oa]s?|mezcla|playlist|lista|para (?:la )?(?:fiesta|antro|bailar|manejar|carretera|trabajar|gym|gimnasio))( .*)?");
        boolean genero = coleccion || q.matches("(.* )?" + GENEROS + "( .*)?") && q.split(" ").length <= 8;
        JSONObject mejor = null;
        int puntos = 0;
        long mejorComb = Long.MIN_VALUE;
        boolean pidioVersion = q.matches(".*(remix|en vivo|live|acustic[oa]?|unplugged|karaoke|cover|version|remaster|instrumental|sped|slowed|8d|mtv).*");
        for (int i = 0; i < pistas.length(); i++) {
            JSONObject x = pistas.optJSONObject(i);
            if (x == null) continue;
            String nom = n(x.optString("name")), art = n(artista(x)), titulo = Comandos.limpiar(x.optString("name"));
            int p = q.equals(nom + " de " + art) || q.equals(nom + " " + art) ? 6 : q.startsWith(nom) && !art.isEmpty() && q.endsWith(art) ? 5 : q.equals(nom) && !genero ? 3 : 0;
            if (p == 0) continue;
            // Entre las que coinciden, preferir la FAMOSA: más popularidad, y castigar versiones alternas (en vivo, remix, karaoke, cover, remaster…) salvo que se pidan.
            boolean alterna = !pidioVersion && titulo.matches(".*(remix|en vivo|live|acustic[oa]|unplugged|karaoke|cover|tributo|homenaje|remaster|remasterizad[oa]|instrumental|sped up|slowed|version de|8d|mtv).*");
            long comb = (long) p * 1000 + x.optInt("popularity", 0) - (alterna ? 500 : 0);
            if (comb > mejorComb) { mejorComb = comb; puntos = p; mejor = x; }
        }
        // Ninguna quedo igual: se busca la que mas se parece a lo que dijo, aunque falten acentos, letras o el orden.
        double parecido = puntos > 0 ? 1 : 0;
        if (puntos < 5 && !puroEstilo) {
            JSONArray todas = new JSONArray();
            java.util.regex.Matcher de = java.util.regex.Pattern.compile("(.+?) (?:de|con|por) (.+)").matcher(q);
            java.util.List<String> otras = new java.util.ArrayList<String>();
            while (de.matches()) { otras.add("track:" + de.group(1) + " artist:" + de.group(2)); break; }
            int corte = q.lastIndexOf(" de ");
            if (corte > 0 && !otras.isEmpty() && corte != q.indexOf(" de ")) otras.add("track:" + q.substring(0, corte) + " artist:" + q.substring(corte + 4));
            for (int i = 0; i < pistas.length(); i++) todas.put(pistas.opt(i));
            for (String x : otras) try { JSONArray l = lista(new JSONObject(pedir("GET", "/search?type=track&limit=10&q=" + u(x), null)), "tracks"); for (int i = 0; i < l.length(); i++) todas.put(l.opt(i)); } catch (Falla f) { /* queda lo primero que se encontro */ }
            double top = 0; JSONObject suya = null;
            for (int i = 0; i < todas.length(); i++) {
                JSONObject x = todas.optJSONObject(i);
                if (x == null) continue;
                double v = parecida(q, x.optString("name"), artista(x));
                if (v > top + .001) { top = v; suya = x; }
            }
            if (suya != null && (puntos == 0 && top >= .72 || puntos > 0 && top > 1.0)) { mejor = suya; puntos = 4; parecido = top; }
            else if (puntos == 0 && suya != null && !genero) { mejor = suya; parecido = top; }
        }
        if (puntos == 0 && genero) {
            // Entre las primeras listas que salen, una al azar: asi no sale siempre la misma y hay variedad cada vez.
            java.util.List<JSONObject> val = new java.util.ArrayList<JSONObject>();
            for (int i = 0; i < listas.length(); i++) { JSONObject x = listas.optJSONObject(i); if (x != null && !x.optString("uri").isEmpty()) val.add(x); }
            if (!val.isEmpty()) return contexto(e, val.get(new SecureRandom().nextInt(Math.min(5, val.size()))));
        }
        if (mejor == null) for (int i = 0; i < pistas.length() && mejor == null; i++) mejor = pistas.optJSONObject(i);
        if (mejor == null) return null;
        // Duda (y reconfirma con Gemini) si no hubo coincidencia exacta de título, o si fue una adivinada floja. Las exactas (5/6) y el título exacto (3) no dudan, para no tardar.
        e.duda = !genero && !puroEstilo && (puntos == 0 || (puntos == 4 && parecido < .9));
        // La cancion pedida primero y despues mas del mismo artista, para que no se quede en silencio.
        JSONArray us = new JSONArray();
        Set<String> ya = new HashSet<String>();
        us.put(mejor.getString("uri"));
        ya.add(mejor.getString("uri"));
        try {
            JSONArray mas = lista(new JSONObject(pedir("GET", "/search?type=track&limit=10&q=" + u("artist:\"" + artista(mejor) + "\""), null)), "tracks");
            for (int i = 0; i < mas.length(); i++) {
                JSONObject x = mas.optJSONObject(i);
                if (x != null && !n(x.optString("name")).equals(n(mejor.optString("name"))) && ya.add(x.optString("uri"))) us.put(x.optString("uri"));
            }
        } catch (Falla f) { /* se completa con lo que ya se encontro */ }
        for (int i = 0; i < pistas.length() && us.length() < 8; i++) {
            JSONObject x = pistas.optJSONObject(i);
            if (x != null && !n(x.optString("name")).equals(n(mejor.optString("name"))) && ya.add(x.optString("uri"))) us.put(x.optString("uri"));
        }
        e.cuerpo = new JSONObject().put("uris", us);
        e.nombre = mejor.optString("name") + ", de " + artista(mejor);
        return e;
    }

    /** Que tanto se parece una cancion a lo que pidio, de 0 a 1 y un poquito mas si es tal cual. Las versiones de karaoke o de homenaje quedan atras. */
    static double parecida(String pedido, String titulo, String artista) {
        String q = Comandos.limpiar(pedido), nom = n(titulo), art = n(artista), todo = Comandos.limpiar(titulo);
        if (nom.isEmpty()) return 0;
        String[] a = q.split(" "), b = nom.split(" "), c = art.split(" ");
        double hay = 0, son = 0, del = 0, sonB = 0;
        for (String x : a) { double p = x.matches(RELLENO) || x.length() < 3 ? .35 : 1; son += p; double m = 0; for (String y : b) m = Math.max(m, letras(x, y)); for (String y : c) m = Math.max(m, letras(x, y)); hay += p * m; }
        for (String y : b) { double p = y.matches(RELLENO) || y.length() < 3 ? .35 : 1; sonB += p; double m = 0; for (String x : a) m = Math.max(m, letras(x, y)); del += p * m; }
        double r = .6 * hay / son + .4 * del / sonB;
        if ((" " + q + " ").contains(" " + nom + " ")) r += .08;
        if (!art.isEmpty() && (" " + q + " ").contains(" " + art + " ")) r += .08;
        String[] versiones = {"karaoke", "instrumental", "tribute|tributo|homenaje|in the style of|al estilo de", "cover", "en vivo|live", "remix|mix", "sped up|slowed|nightcore|8d", "acustic[oa]|acoustic"};
        for (String v : versiones) if ((" " + todo + " " + art + " ").matches(".* (?:" + v + ") .*") && !(" " + q + " ").matches(".* (?:" + v + ") .*")) r -= v.startsWith("en vivo") || v.startsWith("remix") || v.startsWith("acus") ? .06 : .35;
        return Math.max(0, r);
    }
    /** Dos palabras: 1 iguales, menos si les cambian letras ("kerida" y "querida"), 0 si no tienen que ver. */
    private static double letras(String x, String y) {
        if (x.equals(y)) return 1;
        x = suena(x); y = suena(y);
        if (x.equals(y)) return .95;
        if (Math.min(x.length(), y.length()) < 4) return 0;
        int[] d = new int[y.length() + 1];
        for (int j = 0; j < d.length; j++) d[j] = j;
        for (int i = 1; i <= x.length(); i++) { int ant = d[0]; d[0] = i; for (int j = 1; j < d.length; j++) { int t = d[j]; d[j] = Math.min(Math.min(d[j] + 1, d[j - 1] + 1), ant + (x.charAt(i - 1) == y.charAt(j - 1) ? 0 : 1)); ant = t; } }
        double r = 1 - d[y.length()] / (double) Math.max(x.length(), y.length());
        return r >= .7 ? r * .95 : 0;
    }
    private static String suena(String s) { return s.replace("qu", "k").replace("ph", "f").replace("h", "").replace("v", "b").replace("z", "s").replaceAll("c(?=[ei])", "s").replace("c", "k").replace("ll", "y").replaceAll("(.)\\1", "$1"); }

    /** "Exitos del momento" se busca con el pais y el año actual para que salgan los de ahora. */
    static String consulta(String q, String que) {
        int y = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        if (q.matches(".*(del momento|de moda|actual(es)?|mas (sonad|escuchad)[oa]s|de ahorita|de hoy).*"))
            return q.replaceAll("\\b(del momento|de moda|actual(es)?|de ahorita|de hoy|playlist|lista|de|mas (sonad|escuchad)[oa]s)\\b", " ").replaceAll("\\s+", " ").trim().replaceAll("^$", "exitos") + " Mexico " + y;
        return q.matches("(una |la )?(playlist|lista) .+") ? q.replaceAll("^(una |la )?(playlist|lista)( de| con)? ", "") : que;
    }

    /** Artistas que mas escucha en Spotify, para empezar conociendo sus gustos. */
    java.util.List<String> favoritos() throws Exception {
        java.util.List<String> l = new java.util.ArrayList<String>();
        JSONArray x = new JSONObject(pedir("GET", "/me/top/artists?limit=10&time_range=medium_term", null)).optJSONArray("items");
        for (int i = 0; x != null && i < x.length(); i++) l.add(x.getJSONObject(i).optString("name"));
        return l;
    }

    /** Las que siguen en la fila: titulo y artista. */
    java.util.List<String[]> fila() throws Exception {
        java.util.List<String[]> r = new java.util.ArrayList<String[]>();
        String s = pedir("GET", "/me/player/queue", null);
        JSONArray l = s.trim().isEmpty() ? null : new JSONObject(s).optJSONArray("queue");
        for (int i = 0; l != null && i < l.length() && r.size() < 10; i++) { JSONObject x = l.optJSONObject(i); if (x != null && !x.optString("name").isEmpty() && x.optJSONArray("artists") != null) r.add(new String[]{x.optString("name"), artista(x)}); }
        return r;
    }

    void revolver(boolean si, String aparato) { try { pedir("PUT", "/me/player/shuffle?state=" + si + "&device_id=" + u(aparato), ""); } catch (Exception e) { /* suena en orden */ } }

    private static Eleccion contexto(Eleccion e, JSONObject x) throws Exception {
        e.cuerpo = new JSONObject().put("context_uri", x.getString("uri"));
        e.nombre = x.optString("name");
        return e;
    }
    private static JSONArray lista(JSONObject r, String k) {
        JSONObject o = r.optJSONObject(k);
        JSONArray l = o == null ? null : o.optJSONArray("items");
        return l == null ? new JSONArray() : l;
    }
    private static String artista(JSONObject t) {
        JSONArray l = t.optJSONArray("artists");
        JSONObject x = l == null ? null : l.optJSONObject(0);
        return x == null ? "" : x.optString("name");
    }

    volatile String vistos = "";

    /**
     * Busca este telefono entre los aparatos de Spotify. Si sonandoAqui es true, el que esta activo es este y se recuerda.
     * Devuelve null si no se puede saber cual es, para no poner musica en el aparato equivocado.
     */
    String aparato(String[] nombres, boolean sonandoAqui) throws Exception {
        JSONArray l = new JSONObject(pedir("GET", "/me/player/devices", null)).getJSONArray("devices");
        String guardado = a.leer("sp_aparato"), unico = null, activo = null, porNombre = null;
        int telefonos = 0, activos = 0;
        StringBuilder v = new StringBuilder();
        for (int i = 0; i < l.length(); i++) {
            JSONObject x = l.getJSONObject(i);
            String tipo = x.optString("type").toLowerCase(Locale.ROOT), id = x.isNull("id") ? "" : x.optString("id");
            v.append(v.length() == 0 ? "" : ", ").append(x.optString("name"));
            if (id.isEmpty() || x.optBoolean("is_restricted") || tipo.matches("tv|speaker|computer|avr|stb|audiodongle|gameconsole|castvideo|castaudio")) continue;
            if (x.optBoolean("is_active")) { activo = id; activos++; }
            if (id.equals(guardado) && !sonandoAqui) { vistos = v.toString(); return id; }
            String nom = Comandos.limpiar(x.optString("name"));
            for (String n : nombres) { String y = n == null ? "" : Comandos.limpiar(n); if (y.length() > 2 && y.equals(nom)) { porNombre = porNombre == null || porNombre.equals(id) ? id : ""; } }
            if (tipo.equals("smartphone") || tipo.equals("tablet")) { telefonos++; unico = id; }
        }
        vistos = v.toString();
        String r = sonandoAqui && activos == 1 ? activo : porNombre != null && !porNombre.isEmpty() ? porNombre : telefonos == 1 && !sonandoAqui ? unico : null;
        if (r != null) a.guardar("sp_aparato", r);
        return r;
    }

    /** Aparatos que Spotify ve ahora: nombre y si acepta ordenes. */
    java.util.List<String> aparatos() throws Exception {
        JSONArray l = new JSONObject(pedir("GET", "/me/player/devices", null)).getJSONArray("devices");
        java.util.List<String> r = new java.util.ArrayList<String>();
        for (int i = 0; i < l.length(); i++) { JSONObject x = l.getJSONObject(i); if (!x.isNull("id") && !x.optBoolean("is_restricted") && !x.optString("name").isEmpty()) r.add(x.optString("name")); }
        return r;
    }

    java.util.Map<String, String> mapa() throws Exception {
        JSONArray l = new JSONObject(pedir("GET", "/me/player/devices", null)).getJSONArray("devices");
        java.util.Map<String, String> r = new java.util.LinkedHashMap<String, String>();
        for (int i = 0; i < l.length(); i++) { JSONObject x = l.getJSONObject(i); if (!x.isNull("id") && !x.optBoolean("is_restricted")) r.put(x.optString("id"), x.optString("name")); }
        return r;
    }
    /** Pasa a otro aparato lo que venia sonando, en el mismo punto. */
    void pasar(String aparato) throws Exception { pedir("PUT", "/me/player", new JSONObject().put("device_ids", new JSONArray().put(aparato)).put("play", true).toString()); }
    String aparatoPorNombre(String nombre) throws Exception {
        JSONArray l = new JSONObject(pedir("GET", "/me/player/devices", null)).getJSONArray("devices");
        for (int i = 0; i < l.length(); i++) { JSONObject x = l.getJSONObject(i); if (!x.isNull("id") && !x.optBoolean("is_restricted") && x.optString("name").equals(nombre)) return x.optString("id"); }
        return null;
    }

    /** next, previous o pause en el aparato que este sonando. */
    void boton(String cual) throws Exception {
        if (cual.equals("cambiar")) { String s = pedir("GET", "/me/player", null); cual = !s.isEmpty() && new JSONObject(s).optBoolean("is_playing") ? "pause" : "play"; }
        pedir(cual.equals("pause") || cual.equals("play") ? "PUT" : "POST", "/me/player/" + cual, "");
    }

    void tocar(Eleccion e, String aparato) throws Exception {
        boolean lista = e.cuerpo.optString("context_uri").contains(":playlist:");
        revolver(lista, aparato); // si se queda en revuelto, Spotify empieza por cualquiera y no por la que se pidio
        if (e.cuerpo.has("uris")) e.cuerpo.put("offset", new JSONObject().put("position", 0));
        for (int i = 0; ; i++) {
            try { pedir("PUT", "/me/player/play?device_id=" + u(aparato), e.cuerpo.toString()); break; }
            catch (Falla f) { // Spotify a veces tarda en despertar: se intenta otra vez
                if (i >= 2 || f.codigo != 404) throw f;
                Thread.sleep(1500);
            }
        }
        if (!lista) revolver(false, aparato);
    }

    /** id, cancion y artista de lo que suena; null si nada. */
    /** Volumen del aparato que suena; -1 si no se sabe o no deja cambiarlo. */
    int volumen() throws Exception {
        String s = pedir("GET", "/me/player", null);
        JSONObject d = s.trim().isEmpty() ? null : new JSONObject(s).optJSONObject("device");
        return d == null || !d.optBoolean("supports_volume", true) || d.isNull("volume_percent") ? -1 : d.optInt("volume_percent", -1);
    }
    void volumen(int v) throws Exception { pedir("PUT", "/me/player/volume?volume_percent=" + Math.max(0, Math.min(100, v)), ""); }

    String[] suena() throws Exception {
        String s = pedir("GET", "/me/player/currently-playing", null);
        if (s.trim().isEmpty()) return null;
        JSONObject j = new JSONObject(s), t = j.optJSONObject("item");
        if (t == null || !j.optBoolean("is_playing")) return null;
        return new String[]{t.optString("id"), t.optString("name"), artista(t)};
    }

    private static String u(String s) throws Exception { return URLEncoder.encode(s, "UTF-8"); }
    private static String azar(int n) {
        byte[] b = new byte[n];
        new SecureRandom().nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String motivo(String s) {
        try {
            JSONObject j = new JSONObject(s), e = j.optJSONObject("error");
            String m = e != null ? e.optString("message") + " " + e.optString("reason") : j.optString("error") + " " + j.optString("error_description");
            m = m.trim();
            return m.length() > 140 ? m.substring(0, 140) : m;
        } catch (Exception e) { return ""; }
    }

    private static String llamar(String m, String url, String cuerpo, String llave) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod(m);
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            if (llave != null) c.setRequestProperty("Authorization", "Bearer " + llave);
            if (cuerpo != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", llave == null ? "application/x-www-form-urlencoded" : "application/json");
                c.getOutputStream().write(cuerpo.getBytes("UTF-8"));
            }
            int k = c.getResponseCode();
            InputStream in = k < 400 ? c.getInputStream() : c.getErrorStream();
            String s = "";
            if (in != null) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] x = new byte[8192];
                int n;
                while ((n = in.read(x)) > 0) b.write(x, 0, n);
                in.close();
                s = b.toString("UTF-8");
            }
            if (k >= 400) throw new Falla(k, k == 403 ? "Spotify no lo permitió. Revisa que la cuenta sea Premium y esté dada de alta en tu app de Spotify."
                    : k == 429 ? "Spotify pide esperar un momento" : "Spotify respondió " + k + ". Intenta otra vez.", motivo(s));
            return s;
        } finally { c.disconnect(); }
    }
}
