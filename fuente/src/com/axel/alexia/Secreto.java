package com.axel.alexia;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Guarda el codigo de las apps de Axel cifrado con una llave que no sale del telefono. */
final class Secreto {
    static final String FORMATO = "AXEL(-[A-Z0-9]{4}){4}";
    private static final String LLAVE = "alexia_codigo_apps", DATO = "codigo_apps";

    private static SecretKey llave(boolean crear) throws Exception {
        KeyStore k = KeyStore.getInstance("AndroidKeyStore");
        k.load(null);
        SecretKey s = (SecretKey) k.getKey(LLAVE, null);
        if (s != null || !crear) return s;
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(LLAVE, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
        return g.generateKey();
    }
    static boolean guardar(Context c, String codigo) {
        try {
            Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
            x.init(Cipher.ENCRYPT_MODE, llave(true));
            String d = Base64.encodeToString(x.getIV(), Base64.NO_WRAP) + ":" + Base64.encodeToString(x.doFinal(codigo.getBytes("UTF-8")), Base64.NO_WRAP);
            return Datos.p(c).edit().putString(DATO, d).putBoolean("codigo_usado", false).commit();
        } catch (Exception e) { return false; }
    }
    static String leer(Context c) {
        try {
            String[] d = Datos.p(c).getString(DATO, "").split(":");
            if (d.length != 2) return "";
            Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
            x.init(Cipher.DECRYPT_MODE, llave(false), new GCMParameterSpec(128, Base64.decode(d[0], Base64.NO_WRAP)));
            String s = new String(x.doFinal(Base64.decode(d[1], Base64.NO_WRAP)), "UTF-8");
            return s.matches(FORMATO) ? s : "";
        } catch (Exception e) { return ""; }
    }
    static boolean hay(Context c) { return !Datos.p(c).getString(DATO, "").isEmpty(); }
    static void borrar(Context c) { Datos.p(c).edit().remove(DATO).remove("codigo_usado").commit(); }
    private Secreto() { }
}
