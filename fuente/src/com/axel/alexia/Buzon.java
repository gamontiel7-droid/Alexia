package com.axel.alexia;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Recibe una direccion de cualquier telefono, sin app y sin vincularse. El servidor solo ve texto cifrado y lo borra al entregarlo. */
final class Buzon {
    static final String CASA = "https://alexia-ir.gamontiel7.workers.dev";
    static final long DURA = 10 * 60000L;
    final String id, llave, leer;
    long vence;
    Buzon(String id, String llave, String leer) { this.id = id; this.llave = llave; this.leer = leer; }
    static Buzon nuevo() { return new Buzon(azar(12), azar(16), azar(16)); }
    /** La llave va despues del #: el navegador no se la manda al servidor. */
    String liga() { return CASA + "/#" + id + llave; }

    /** Verdadero si ya puede recibir. */
    boolean abrir() { try { return pedir("POST", "/abrir")[0].equals("200"); } catch (Exception e) { return false; } }
    void cerrar() { try { pedir("DELETE", ""); } catch (Exception e) { /* se borra solo */ } }
    /** null: sin novedad o sin internet; "": ya vencio; otro: lo que mandaron, sin cifrar. */
    String recoger() {
        try {
            String[] r = pedir("GET", "");
            if (r[0].equals("410") || r[0].equals("404")) return "";
            String d = r[0].equals("200") ? new JSONObject(r[1]).optString("d") : "";
            return d.isEmpty() ? null : descifrar(d);
        } catch (Exception e) { return null; }
    }
    String descifrar(String t) throws Exception {
        byte[] b = Base64.getUrlDecoder().decode(t);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(Base64.getUrlDecoder().decode(llave), "AES"), new GCMParameterSpec(128, b, 0, 12));
        return new String(c.doFinal(Arrays.copyOfRange(b, 12, b.length)), "UTF-8");
    }
    private String[] pedir(String metodo, String que) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(CASA + "/r/" + id + que).openConnection();
        try {
            c.setRequestMethod(metodo);
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            c.setUseCaches(false);
            c.setRequestProperty("X-Llave", leer);
            if (metodo.equals("POST")) { c.setDoOutput(true); c.setFixedLengthStreamingMode(0); c.getOutputStream().close(); }
            int k = c.getResponseCode();
            InputStream in = k < 400 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] x = new byte[2048];
            int n;
            while (in != null && o.size() < 8000 && (n = in.read(x)) > 0) o.write(x, 0, n);
            return new String[]{String.valueOf(k), o.toString("UTF-8")};
        } finally { c.disconnect(); }
    }
    private static String azar(int n) { byte[] b = new byte[n]; new SecureRandom().nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }

    /** Lo recibido, en {enlace de mapa, lugar en letras}. El enlace puede empezar con "RESOLVER:". null si no trae un lugar.
     *  Es texto de un desconocido: solo se saca de ahi un punto, una direccion o un enlace de Maps o Waze. */
    static String[] destino(String s) {
        try {
            JSONObject j = new JSONObject(s);
            if (j.has("la")) {
                double la = j.getDouble("la"), lo = j.getDouble("lo");
                if (!(Math.abs(la) <= 90 && Math.abs(lo) <= 180) || la == 0 && lo == 0) return null;
                return new String[]{Mapas.enlace(false, "destino", new double[]{la, lo}), ""};
            }
            String t = j.optString("d").replaceAll("\\s+", " ").trim();
            if (t.length() < 4 || t.length() > 400) return null;
            if (t.replaceAll("(?i)https?://", "").contains(":/")) return null; // intent:// y parecidos: no se abren
            String d = Destino.waze(t);
            if (d != null) return new String[]{d, ""};
            if (t.matches("(?i).*(https?://|www\\.|[a-z]+://).*")) return null; // otro enlace: no se abre
            t = t.replaceAll("[^\\p{L}\\p{N} .,#°/-]", " ").replaceAll("\\s+", " ").trim();
            if (t.length() > 160) t = t.substring(0, 160);
            return t.length() < 4 ? null : new String[]{Mapas.enlace(false, t, null), t};
        } catch (Exception e) { return null; }
    }

    /** 1 abrir el codigo, 0 cerrarlo, -1 no es esto. */
    static int orden(String dicho) {
        String t = Comandos.limpiar(dicho), que = "(?:una |la |otra |su |mi )?(?:ubicacion|direccion|destino)", qr = "(?:el |mi |un |tu )?(?:codigo(?: qr| cu ?erre| para recibir)?|qr)(?: (?:de|para|con) (?:recibir |la |las |una |mi )*(?:ubicacion|ubicaciones|direccion|direcciones|destino))?";
        if (t.matches("(?:quita|cierra|apaga|esconde|oculta) " + qr + "|(?:ya no|deja de|no) (?:recibas|recibir|quiero recibir) (?:mas )?(?:ubicaciones|direcciones|" + que + ")")) return 0;
        if (t.matches("(?:(?:quiero|necesito|puedes|voy a|vamos a|hay que|deja) )?(?:recibe|recibeme|recibir|pide|pideme|pedir) " + que + "(?: (?:de|del|a) .{2,40}| nueva| por (?:codigo|qr))?")) return 1;
        if (t.matches("(?:muestra|muestrame|ensena|enseña|enseñame|ensename|saca|pon|ponme|abre|dame|genera|haz|crea|quiero|mostrar) " + qr)) return 1;
        if (t.matches("(?:me|nos) (?:van a|quieren|va a|quiere) (?:mandar|pasar|compartir|enviar) " + que + "|(?:que )?(?:me|nos) (?:manden|mande|pasen|pase|compartan|comparta) " + que)) return 1;
        return -1;
    }
}
