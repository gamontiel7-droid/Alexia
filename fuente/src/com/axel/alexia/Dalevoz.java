package com.axel.alexia;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Pide a Dalevoz sus voces y sus audios. Dalevoz hace la voz; Alexia solo la elige y la reproduce. */
final class Dalevoz {
    static final String CASA = "https://dalevoz.gamontiel7.workers.dev";
    private static final int TOPE = 4 << 20, MAX_ARCHIVOS = 150;

    /** Una voz de Dalevoz. sexo: "F", "M" o "". */
    static final class Una {
        String id = "", nombre = "", lugar = "", sexo = "";
        boolean mia, creada;
        String etiqueta() { return nombre + (sexo.equals("F") ? " · mujer" : sexo.equals("M") ? " · hombre" : ""); }
    }

    static final class Falla extends Exception { Falla(String m) { super(m); } }

    private final File carpeta;
    private final String ficha, casa;

    Dalevoz(File carpeta, String ficha) { this(carpeta, ficha, CASA); }
    Dalevoz(File carpeta, String ficha, String casa) { this.carpeta = carpeta; this.ficha = ficha; this.casa = casa; }

    /** Saca la clave del codigo que da Dalevoz. Solo acepta codigos de la Dalevoz de Axel. */
    static String clave(String codigo) throws Falla {
        String c = codigo == null ? "" : codigo.replaceAll("\\s", "");
        if (!c.startsWith("MM1.")) throw new Falla("Ese no es un código de Dalevoz");
        try {
            JSONObject j = new JSONObject(new String(java.util.Base64.getUrlDecoder().decode(c.substring(4)), StandardCharsets.UTF_8));
            if (!j.optString("url").equals(CASA + "/api")) throw new Falla("Ese código no es de tu Dalevoz");
            String t = j.optString("token");
            if (!t.matches("[0-9A-Za-z_-]{20,120}")) throw new Falla("El código está incompleto. Cópialo otra vez.");
            return t;
        } catch (Falla e) { throw e; }
        catch (Exception e) { throw new Falla("El código está incompleto. Cópialo otra vez."); }
    }

    /** Lo que trae un enlace de voz (…/paquete/…): el tono es para ponerlo encima de la voz mas parecida. */
    static final class Receta {
        String nombre = "", tipo = "", idioma = "";
        boolean hombre;
        int tono, ritmo = 100, graves, medios, agudos;
        /** La voz de la nube que mas se le parece por pais y sexo. */
        String parecida() {
            String l = idioma;
            if (l.equals("es-CO") && !hombre) return "aura:celeste";
            if (l.equals("es-ES")) return hombre ? "aura:alvaro" : "aura:diana";
            if (l.startsWith("es-") && !l.equals("es-MX")) return hombre ? "aura:javier" : "aura:selena";
            return hombre ? "aura:sirio" : "aura:estrella";
        }
    }

    /** El codigo del enlace, o null si el texto no trae un enlace de voz de Dalevoz. */
    static String paquete(String texto) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("https://dalevoz\\.gamontiel7\\.workers\\.dev/paquete/([0-9a-f]{20})(?![0-9a-f])").matcher(texto == null ? "" : texto);
        return m.find() ? m.group(1) : null;
    }

    static List<Receta> recetas(String codigo, String casa) throws Falla {
        Dalevoz d = new Dalevoz(null, "", casa);
        List<Receta> r = new ArrayList<Receta>();
        try {
            JSONArray l = new JSONObject(new String(d.bajar(casa + "/paquete/" + codigo + ".json", null, 10000), StandardCharsets.UTF_8)).getJSONArray("voces");
            for (int i = 0; i < l.length(); i++) {
                JSONObject o = l.getJSONObject(i), j = o.optJSONObject("ajustes");
                Receta x = new Receta();
                x.nombre = o.optString("nombre"); x.tipo = o.optString("tipo"); x.idioma = o.optString("idioma");
                String b = o.optString("base1");
                x.hombre = b.length() > 1 && b.charAt(1) == 'm';
                if (j != null) {
                    x.tono = entre(j.optDouble("tono", 0), -5, 5); x.ritmo = entre(j.optDouble("ritmo", 100), 70, 140);
                    x.graves = entre(j.optDouble("graves", 0), -10, 10); x.medios = entre(j.optDouble("medios", 0), -10, 10); x.agudos = entre(j.optDouble("agudos", 0), -10, 10);
                }
                if (!x.nombre.isEmpty()) r.add(x);
            }
        } catch (org.json.JSONException e) { throw new Falla("Dalevoz contestó algo que no entendí"); }
        catch (Falla e) { throw e.getMessage().contains("404") ? new Falla("Ese enlace ya no está activo en Dalevoz") : e; }
        if (r.isEmpty()) throw new Falla("Ese enlace no trae voces");
        return r;
    }
    private static int entre(double v, int a, int b) { return Double.isNaN(v) ? Math.max(a, Math.min(b, 0)) : (int) Math.max(a, Math.min(b, Math.round(v))); }

    /** Voces en español: primero las guardadas por el usuario y luego el catalogo. */
    List<Una> voces() throws Falla {
        JSONObject j = pedir("/nube/voces", null, 8000);
        List<Una> r = new ArrayList<Una>();
        Map<String, Una> cat = new HashMap<String, Una>();
        JSONArray c = j.optJSONArray("catalogo");
        List<Una> otras = new ArrayList<Una>();
        for (int i = 0; c != null && i < c.length(); i++) {
            JSONObject o = c.optJSONObject(i);
            if (o == null) continue;
            Una u = new Una();
            u.id = o.optString("id"); u.nombre = o.optString("nombre"); u.lugar = o.optString("loc"); u.sexo = o.optString("g");
            cat.put(u.id, u);
            if (u.lugar.startsWith("es")) otras.add(u);
        }
        JSONArray v = j.optJSONArray("voces");
        for (int i = 0; v != null && i < v.length(); i++) {
            JSONObject o = v.optJSONObject(i);
            if (o == null) continue;
            Una u = new Una(), b = cat.get(o.optString("voz"));
            u.id = o.optString("id"); u.nombre = o.optString("nombre"); u.mia = true;
            u.creada = o.optString("tipo").equals("creada");
            if (u.creada) { String a = o.optString("base1"); u.sexo = a.length() > 1 && a.charAt(1) == 'm' ? "M" : "F"; u.lugar = o.optString("idioma"); }
            else if (b != null) { u.sexo = b.sexo; u.lugar = b.lugar; }
            r.add(u);
        }
        r.addAll(otras);
        return r;
    }

    static boolean sinSaldo(String mensaje) { return mensaje != null && mensaje.contains("voces gratis de hoy"); }
    /** El tope gratis de Cloudflare se renueva a las 0:00 UTC, las 6 de la tarde en Mexico. */
    static long renueva(long ahora) { return (ahora / 86400000L + 1) * 86400000L; }

    /** "es-MX" se lee "México". */
    static String lugar(String loc) {
        if (loc.equals("es-419")) return "Latinoamérica";
        int k = loc.lastIndexOf('-');
        if (k < 0) return "Español";
        String p = new Locale("es", loc.substring(k + 1)).getDisplayCountry(new Locale("es", "MX"));
        return p.isEmpty() ? loc : p;
    }

    private File archivo(String texto, String voz) {
        try {
            byte[] b = MessageDigest.getInstance("SHA-256").digest((voz + "\n" + texto).getBytes(StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 16; i++) s.append(String.format(Locale.US, "%02x", b[i]));
            return new File(carpeta, s + ".mp3");
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    /** El audio, si esta frase ya se habia pedido con esta voz. */
    File guardado(String texto, String voz) {
        File f = archivo(texto, voz);
        if (!f.isFile() || f.length() == 0) return null;
        f.setLastModified(System.currentTimeMillis());
        return f;
    }

    File audio(String texto, String voz, boolean mia) throws Falla {
        File f = guardado(texto, voz);
        if (f != null) return f;
        try {
            JSONObject d = new JSONObject().put("texto", texto).put(mia ? "id" : "voz", voz);
            String u = pedir("/nube/hablar", d.toString(), 15000).optString("audio_url");
            if (!u.startsWith(casa + "/nube/audio/")) throw new Falla("Dalevoz no mandó el audio");
            byte[] b = bajar(u, null, 10000);
            if (b.length < 200) throw new Falla("El audio llegó vacío");
            carpeta.mkdirs();
            f = archivo(texto, voz);
            File t = new File(carpeta, f.getName() + "." + Thread.currentThread().getId());
            FileOutputStream o = new FileOutputStream(t);
            try { o.write(b); } finally { o.close(); }
            if (!t.renameTo(f)) throw new IOException("guardar");
            limpiar();
            return f;
        } catch (Falla e) { throw e; }
        catch (Exception e) { throw new Falla("No pude guardar el audio de Dalevoz"); }
    }

    /** Deja solo las frases mas usadas, para que la app no crezca. */
    private synchronized void limpiar() {
        File[] l = carpeta.listFiles();
        if (l == null || l.length <= MAX_ARCHIVOS) return;
        Arrays.sort(l, new Comparator<File>() { @Override public int compare(File a, File b) { return Long.compare(a.lastModified(), b.lastModified()); } });
        for (int i = 0; i < l.length - MAX_ARCHIVOS; i++) l[i].delete();
    }

    private JSONObject pedir(String ruta, String cuerpo, int espera) throws Falla {
        JSONObject j;
        try { j = new JSONObject(new String(bajar(casa + ruta, cuerpo == null ? "" : cuerpo, espera), StandardCharsets.UTF_8)); }
        catch (org.json.JSONException e) { throw new Falla("Dalevoz contestó algo que no entendí"); }
        if (j.optString("estado").equals("error")) throw new Falla(j.optString("mensaje", "Dalevoz no pudo"));
        return j;
    }

    /** cuerpo null: archivo publico, sin clave. cuerpo vacio: consulta con clave. */
    private byte[] bajar(String dir, String cuerpo, int espera) throws Falla {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(dir).openConnection();
            c.setInstanceFollowRedirects(false); // la clave nunca sale a otra direccion
            c.setConnectTimeout(5000);
            c.setReadTimeout(espera);
            if (cuerpo != null) c.setRequestProperty("Authorization", "Bearer " + ficha);
            if (cuerpo != null && !cuerpo.isEmpty()) {
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                c.getOutputStream().write(cuerpo.getBytes(StandardCharsets.UTF_8));
            }
            int k = c.getResponseCode();
            if (k == 401) throw new Falla("Dalevoz ya no reconoce la clave. Conéctala otra vez.");
            if (k != 200) throw new Falla("Dalevoz no contestó bien (" + k + ")");
            InputStream i = c.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = i.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > TOPE) throw new Falla("El audio es demasiado grande"); }
            return o.toByteArray();
        } catch (IOException e) { throw new Falla("No hay conexión con Dalevoz"); }
        finally { if (c != null) c.disconnect(); }
    }
}
