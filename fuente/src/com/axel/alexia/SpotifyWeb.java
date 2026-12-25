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
        Falla(int c, String m) { super(m); codigo = c; }
    }
    static final String REGRESO = "alexia-axel://spotify";
    static final String PERMISOS = "user-modify-playback-state user-read-playback-state";
    String cuentas = "https://accounts.spotify.com", api = "https://api.spotify.com/v1";
    private final Almacen a;
    private static final String GENEROS = "(cumbias?|salsa|bachatas?|merengue|reggaeton|regueton|rock|pop|banda|norteñas?|corridos?|corridos tumbados|rancheras?|mariachi|boleros?|baladas?|electronica|house|techno|trap|rap|hip hop|jazz|blues|metal|punk|ska|reggae|clasica|instrumental|sonidero|sonideras|huapangos?|vallenatos?|duranguense|grupera|disco|funk|soul|indie|lofi|relajante|romanticas?|fiesta|para bailar|para manejar|navideñas?|navidad|villancicos|ochentas?|noventas?|80s|90s|2000s?)";

    SpotifyWeb(Almacen a) { this.a = a; }

    boolean conectado() { return !a.leer("sp_renovar").isEmpty(); }
    void desconectar() { for (String k : new String[]{"sp_renovar", "sp_acceso", "sp_vence", "sp_verif", "sp_estado"}) a.guardar(k, ""); }

    String direccionEntrar(String id) throws Exception {
        String v = azar(48), e = azar(16);
        a.guardar("sp_id", id);
        a.guardar("sp_verif", v);
        a.guardar("sp_estado", e);
        String reto = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(v.getBytes("US-ASCII")));
        return cuentas + "/authorize?response_type=code&client_id=" + u(id) + "&scope=" + u(PERMISOS) + "&redirect_uri=" + u(REGRESO)
                + "&state=" + e + "&code_challenge_method=S256&code_challenge=" + reto;
    }

    void terminarEntrada(String codigo, String estado) throws Exception {
        String bueno = a.leer("sp_estado");
        if (bueno.isEmpty() || !bueno.equals(estado) || codigo == null) throw new Falla(0, "La respuesta de Spotify no coincide. Intenta conectar otra vez.");
        a.guardar("sp_estado", "");
        pedirLlave("grant_type=authorization_code&code=" + u(codigo) + "&redirect_uri=" + u(REGRESO) + "&client_id=" + u(a.leer("sp_id")) + "&code_verifier=" + a.leer("sp_verif"));
        a.guardar("sp_verif", "");
    }

    private void pedirLlave(String forma) throws Exception {
        JSONObject j = new JSONObject(llamar("POST", cuentas + "/api/token", forma, null));
        a.guardar("sp_acceso", j.getString("access_token"));
        a.guardar("sp_vence", String.valueOf(System.currentTimeMillis() + j.optInt("expires_in", 3600) * 1000L - 60000));
        String r = j.optString("refresh_token");
        if (!r.isEmpty()) a.guardar("sp_renovar", r);
    }

    private synchronized String llave(boolean forzar) throws Exception {
        String v = a.leer("sp_vence");
        if (forzar || v.isEmpty() || System.currentTimeMillis() > Long.parseLong(v)) {
            try { pedirLlave("grant_type=refresh_token&refresh_token=" + u(a.leer("sp_renovar")) + "&client_id=" + u(a.leer("sp_id"))); }
            catch (Falla f) {
                if (f.codigo == 400 || f.codigo == 401) { a.guardar("sp_renovar", ""); throw new Falla(401, "Hay que conectar Spotify otra vez en Alexia"); }
                throw f;
            }
        }
        return a.leer("sp_acceso");
    }

    private String pedir(String m, String ruta, String cuerpo) throws Exception {
        try { return llamar(m, api + ruta, cuerpo, llave(false)); }
        catch (Falla f) { if (f.codigo != 401) throw f; return llamar(m, api + ruta, cuerpo, llave(true)); }
    }

    /** Lo que se va a tocar: cuerpo para Spotify y nombre para decirlo. */
    static final class Eleccion { JSONObject cuerpo; String nombre; }

    static String n(String s) { return Comandos.limpiar(s.replaceAll("(?i)\\s*[(\\[].*?[)\\]]", " ").replaceAll("(?i)\\s+-\\s+.*(remaster|version|versión|live|vivo|edit|mix|single).*$", "")); }

    /** Arma un bloque con varias canciones "Titulo - Artista". Las que no existan se saltan. */
    Eleccion bloque(java.util.List<String> cs) throws Exception {
        java.util.concurrent.ExecutorService ex = java.util.concurrent.Executors.newFixedThreadPool(4);
        java.util.List<java.util.concurrent.Future<JSONObject>> fs = new java.util.ArrayList<java.util.concurrent.Future<JSONObject>>();
        llave(false);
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
                if (x == null || !ya.add(x.getString("uri"))) continue;
                us.put(x.getString("uri"));
                if (e.nombre == null) e.nombre = x.optString("name") + ", de " + artista(x);
            } catch (java.util.concurrent.ExecutionException z) { if (z.getCause() instanceof Exception) mala = (Exception) z.getCause(); }
        }
        if (us.length() == 0) { if (mala != null) throw mala; return null; }
        e.cuerpo = new JSONObject().put("uris", us);
        return e;
    }

    void formar(Eleccion e, String aparato) throws Exception {
        JSONArray l = e.cuerpo.getJSONArray("uris");
        for (int i = 0; i < l.length(); i++) pedir("POST", "/me/player/queue?uri=" + u(l.getString(i)) + "&device_id=" + u(aparato), "");
    }

    Eleccion elegir(String que, boolean varias) throws Exception {
        String q = Comandos.limpiar(que);
        JSONObject r = new JSONObject(pedir("GET", "/search?type=track,artist,playlist&limit=10&q=" + u(que), null));
        JSONArray artistas = lista(r, "artists"), pistas = lista(r, "tracks"), listas = lista(r, "playlists");
        Eleccion e = new Eleccion();
        for (int i = 0; i < artistas.length(); i++) {
            JSONObject x = artistas.optJSONObject(i);
            if (x != null && n(x.optString("name")).equals(q)) return contexto(e, x);
        }
        boolean genero = q.matches("(.* )?" + GENEROS + "( .*)?") && q.split(" ").length <= 5 || varias;
        JSONObject mejor = null;
        int puntos = 0;
        for (int i = 0; i < pistas.length(); i++) {
            JSONObject x = pistas.optJSONObject(i);
            if (x == null) continue;
            String nom = n(x.optString("name")), art = n(artista(x));
            int p = q.equals(nom + " de " + art) || q.equals(nom + " " + art) ? 6 : q.startsWith(nom) && !art.isEmpty() && q.endsWith(art) ? 5 : q.equals(nom) && !genero ? 3 : 0;
            if (p > puntos) { puntos = p; mejor = x; }
        }
        if (puntos == 0 && genero) for (int i = 0; i < listas.length(); i++) {
            JSONObject x = listas.optJSONObject(i);
            if (x != null && !x.optString("uri").isEmpty()) return contexto(e, x);
        }
        if (mejor == null) for (int i = 0; i < pistas.length() && mejor == null; i++) mejor = pistas.optJSONObject(i);
        if (mejor == null) return null;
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
        } catch (Falla f) { /* con la primera basta */ }
        e.cuerpo = new JSONObject().put("uris", us);
        e.nombre = mejor.optString("name") + ", de " + artista(mejor);
        return e;
    }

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

    /** Busca este telefono entre los aparatos de Spotify. Nunca elige una bocina o tele. */
    String aparato(String nombre, String modelo) throws Exception {
        JSONArray l = new JSONObject(pedir("GET", "/me/player/devices", null)).getJSONArray("devices");
        String unico = null;
        int telefonos = 0;
        for (int i = 0; i < l.length(); i++) {
            JSONObject x = l.getJSONObject(i);
            if (x.isNull("id") || !"smartphone".equals(x.optString("type").toLowerCase(Locale.ROOT))) continue;
            String nom = x.optString("name");
            if (nom.equalsIgnoreCase(nombre) || nom.equalsIgnoreCase(modelo)) return x.getString("id");
            telefonos++;
            unico = x.getString("id");
        }
        return telefonos == 1 ? unico : null;
    }

    void tocar(Eleccion e, String aparato) throws Exception { pedir("PUT", "/me/player/play?device_id=" + u(aparato), e.cuerpo.toString()); }

    /** id, cancion y artista de lo que suena; null si nada. */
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
                    : k == 429 ? "Spotify pide esperar un momento" : "Spotify respondió " + k);
            return s;
        } finally { c.disconnect(); }
    }
}
