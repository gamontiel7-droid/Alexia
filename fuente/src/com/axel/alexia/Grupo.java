package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Los telefonos de Axel unidos por un codigo. El servidor solo ve texto cifrado: ni nombres ni ubicaciones. */
public final class Grupo {
    private static final String LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sin las que se confunden: I, O, 0 y 1
    static final class Equipo { String id = "", nombre = "", llamado = "", liga = ""; long visto, hora; double la, lo; float precision; int bateria = -1; boolean robado, hayLugar, suena; }
    private final String casa, id, escribir;
    private final byte[] llave;

    static String nuevoCodigo() {
        SecureRandom r = new SecureRandom();
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 12; i++) { if (i > 0 && i % 4 == 0) s.append('-'); s.append(LETRAS.charAt(r.nextInt(LETRAS.length()))); }
        return s.toString();
    }
    /** Acepta minusculas, espacios y guiones de mas. Vacio si no es un codigo. */
    static String limpiar(String c) {
        String s = c.toUpperCase(java.util.Locale.ROOT).replace('0', 'O').replace('1', 'I').replaceAll("[^A-Z2-9]", "");
        if (s.length() != 12) return "";
        for (char x : s.toCharArray()) if (LETRAS.indexOf(x) < 0) return "";
        return s.substring(0, 4) + "-" + s.substring(4, 8) + "-" + s.substring(8);
    }

    Grupo(String codigo, String casa) throws Exception {
        this.casa = casa;
        byte[] k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(codigo.toCharArray(), "alexia-encontrar-1".getBytes("UTF-8"), 60000, 44 * 8)).getEncoded();
        llave = Arrays.copyOfRange(k, 0, 16);
        id = texto(Arrays.copyOfRange(k, 16, 28));
        escribir = texto(Arrays.copyOfRange(k, 28, 44));
    }
    private static String texto(byte[] b) { return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    /** para: el telefono al que pertenece; asi nadie puede cambiar un mensaje de lugar. */
    String cerrar(JSONObject j, String para) throws Exception {
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(llave, "AES"), new GCMParameterSpec(128, iv));
        c.updateAAD(para.getBytes("UTF-8"));
        byte[] x = c.doFinal(j.toString().getBytes("UTF-8")), r = Arrays.copyOf(iv, 12 + x.length);
        System.arraycopy(x, 0, r, 12, x.length);
        return texto(r);
    }
    JSONObject abrir(String t, String para) throws Exception {
        byte[] b = Base64.getUrlDecoder().decode(t);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(llave, "AES"), new GCMParameterSpec(128, b, 0, 12));
        c.updateAAD(para.getBytes("UTF-8"));
        return new JSONObject(new String(c.doFinal(b, 12, b.length - 12), "UTF-8"));
    }

    /** Dice como esta (null: sin novedad) y regresa lo que le mandaron: {numero, orden cifrada}. */
    String[] reportar(String equipo, JSONObject estado) throws Exception {
        JSONObject j = new JSONObject(pedir("POST", "/" + equipo, estado == null ? "" : cerrar(estado, equipo)));
        return new String[]{String.valueOf(j.optLong("n")), j.optString("o")};
    }
    void mandar(String equipo, String accion, String de, String mensaje, long ahora) throws Exception { pedir("POST", "/" + equipo + "/orden", cerrar(new JSONObject().put("a", accion).put("t", ahora).put("de", de).put("m", mensaje), equipo + "/orden")); }
    JSONObject orden(String o, String equipo) throws Exception { return abrir(o, equipo + "/orden"); }
    void quitar(String equipo) throws Exception { pedir("DELETE", "/" + equipo, null); }
    List<Equipo> lista() throws Exception {
        List<Equipo> r = new ArrayList<Equipo>();
        JSONObject t = new JSONObject(pedir("GET", "", null));
        JSONArray l = t.getJSONArray("equipos");
        long resta = System.currentTimeMillis() - t.getLong("ahora");
        for (int i = 0; i < l.length(); i++) {
            JSONObject x = l.getJSONObject(i);
            Equipo e = new Equipo();
            e.id = x.getString("d"); e.visto = x.getLong("visto") + resta;
            try {
                JSONObject s = abrir(x.getString("e"), e.id);
                e.nombre = s.optString("nombre"); e.llamado = s.optString("ll"); e.liga = s.optString("liga"); e.bateria = s.optInt("b", -1); e.robado = s.optBoolean("robado"); e.suena = s.optBoolean("suena");
                if (s.has("la")) { e.hayLugar = true; e.la = s.getDouble("la"); e.lo = s.getDouble("lo"); e.precision = (float) s.optDouble("p", 0); e.hora = s.optLong("lt"); }
            } catch (Exception z) { /* se lista sin datos */ }
            if (e.nombre.isEmpty()) e.nombre = "Teléfono";
            r.add(e);
        }
        return r;
    }
    static final class Falla extends java.io.IOException { final int codigo; Falla(int c) { super("codigo " + c); codigo = c; } }
    private String pedir(String m, String ruta, String cuerpo) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(casa + "/g/" + id + ruta).openConnection();
        try {
            c.setRequestMethod(m);
            c.setConnectTimeout(8000); c.setReadTimeout(12000);
            c.setRequestProperty("X-Llave", escribir);
            if (cuerpo != null) { byte[] b = cuerpo.getBytes("US-ASCII"); c.setDoOutput(true); c.setRequestProperty("Content-Type", "text/plain"); c.setFixedLengthStreamingMode(b.length); c.getOutputStream().write(b); c.getOutputStream().close(); }
            int k = c.getResponseCode();
            if (k != 200) throw new Falla(k);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] x = new byte[4096];
            int n;
            while ((n = in.read(x)) > 0 && b.size() < 100000) b.write(x, 0, n);
            return b.toString("UTF-8");
        } finally { c.disconnect(); }
    }
}
