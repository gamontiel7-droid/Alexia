package com.axel.alexia;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Una liga de ubicacion en vivo. Todo sale cifrado: solo lo abre quien tiene la liga completa. */
public final class Vivo {
    static final String CASA = "https://alexia-mapa.gamontiel7.workers.dev";
    final String id, llave, escribir;
    private final String casa;

    Vivo(String id, String llave, String escribir, String casa) { this.id = id; this.llave = llave; this.escribir = escribir; this.casa = casa; }
    static Vivo nueva(String casa) { return new Vivo(azar(12), azar(16), azar(16), casa); }
    static Vivo leer(String s) { String[] x = s.split("\\|"); return x.length == 3 && x[0].length() == 16 ? new Vivo(x[0], x[1], x[2], CASA) : null; }
    String guardar() { return id + "|" + llave + "|" + escribir; }
    /** La llave va despues del #: el navegador no se la manda al servidor. */
    String liga() { return casa + "/#" + id + llave; }

    /** 0: sin red, se intenta luego. Otro: respuesta del servidor. */
    int ubicacion(double la, double lo, float p, float v, long t, int bateria) {
        String j = String.format(java.util.Locale.US, "{\"la\":%.6f,\"lo\":%.6f,\"p\":%.0f,\"v\":%.1f,\"t\":%d,\"b\":%d}", la, lo, p, v, t, bateria);
        try { return mandar("u", texto(cifrar(j.getBytes("UTF-8"))).getBytes("US-ASCII")); } catch (Exception e) { return 0; }
    }
    int foto(byte[] jpeg) { try { return mandar("f", cifrar(jpeg)); } catch (Exception e) { return 0; } }
    int fin() { try { return mandar("fin", new byte[0]); } catch (Exception e) { return 0; } }

    private int mandar(String k, byte[] b) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(casa + "/s/" + id + "/" + k).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(8000); c.setReadTimeout(15000);
            c.setDoOutput(true);
            c.setRequestProperty("X-Llave", escribir);
            c.setRequestProperty("Content-Type", "application/octet-stream");
            c.setFixedLengthStreamingMode(b.length);
            c.getOutputStream().write(b);
            c.getOutputStream().close();
            return c.getResponseCode();
        } finally { c.disconnect(); }
    }
    private byte[] cifrar(byte[] t) throws Exception {
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(java.util.Base64.getUrlDecoder().decode(llave), "AES"), new GCMParameterSpec(128, iv));
        byte[] x = c.doFinal(t), r = new byte[12 + x.length];
        System.arraycopy(iv, 0, r, 0, 12); System.arraycopy(x, 0, r, 12, x.length);
        return r;
    }
    private static String texto(byte[] b) { return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    private static String azar(int n) { byte[] b = new byte[n]; new SecureRandom().nextBytes(b); return texto(b); }
}
