package com.axel.alexia;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Contactos y mensajes viajan cifrados entre el telefono y el estereo. */
public final class Cifra {
    public static KeyPair nueva() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        return g.generateKeyPair();
    }
    public static String publica(KeyPair k) { return hex(k.getPublic().getEncoded()); }
    public static byte[] comun(KeyPair mia, String otra, String llave) throws Exception {
        KeyAgreement a = KeyAgreement.getInstance("ECDH");
        a.init(mia.getPrivate());
        a.doPhase(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(bytes(otra))), true);
        MessageDigest m = MessageDigest.getInstance("SHA-256");
        m.update(a.generateSecret());
        m.update(llave.getBytes("UTF-8"));
        return m.digest();
    }
    public static String cerrar(byte[] k, String t) throws Exception {
        ByteArrayOutputStream z = new ByteArrayOutputStream();
        GZIPOutputStream g = new GZIPOutputStream(z);
        g.write(t.getBytes("UTF-8"));
        g.close();
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, iv));
        return hex(iv) + hex(c.doFinal(z.toByteArray()));
    }
    public static String abrir(byte[] k, String t) throws Exception {
        byte[] b = bytes(t);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, b, 0, 12));
        GZIPInputStream g = new GZIPInputStream(new ByteArrayInputStream(c.doFinal(b, 12, b.length - 12)));
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] x = new byte[4096];
        int n;
        while ((n = g.read(x)) > 0) { o.write(x, 0, n); if (o.size() > 2000000) throw new IOException("grande"); }
        return o.toString("UTF-8");
    }
    private static final char[] H = "0123456789abcdef".toCharArray();
    static String hex(byte[] b) {
        char[] c = new char[b.length * 2];
        for (int i = 0; i < b.length; i++) { c[i * 2] = H[b[i] >> 4 & 15]; c[i * 2 + 1] = H[b[i] & 15]; }
        return new String(c);
    }
    static byte[] bytes(String s) throws IOException {
        if (s.length() % 2 != 0 || !s.matches("[0-9a-f]*")) throw new IOException("hex");
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) (Character.digit(s.charAt(i * 2), 16) << 4 | Character.digit(s.charAt(i * 2 + 1), 16));
        return b;
    }
    private Cifra() { }
}
