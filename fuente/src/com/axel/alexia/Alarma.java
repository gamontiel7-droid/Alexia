package com.axel.alexia;

import java.security.SecureRandom;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Reglas del sistema de emergencia, sin nada de Android para poder probarlas. Hora: la del reloj, para seguir igual si la app se reinicia. */
public final class Alarma {
    public static final int NADA = 0, PIDE = 1, ACTIVA = 2; // estados
    public static final int IGUAL = 0, APAGA = 1, INICIA = 2, DETIENE = 3; // lo que hay que hacer
    public static final long PLAZO = 20000;
    /** Minutos desde el inicio en que se manda la ubicacion. */
    static final int[] ENVIOS = {0, 2, 5, 10, 20, 30, 45, 60};
    public int estado = NADA, paso = 0;
    public long limite = 0, inicio = 0;
    public boolean pantalla; // se esta pidiendo el codigo

    public void pedir(long ahora) {
        if (pantalla) return;
        pantalla = true;
        limite = ahora + PLAZO;
        if (estado == NADA) estado = PIDE;
    }
    public int codigo(boolean bueno, long ahora) {
        if (!pantalla) return IGUAL;
        pantalla = false;
        if (estado == ACTIVA) return IGUAL; // ya activa, ni el codigo bueno la apaga desde aqui: solo en Seguridad
        if (bueno) { estado = NADA; return APAGA; }
        return iniciar(ahora);
    }
    /** Se llama seguido: revisa si se acabo el tiempo. */
    public int tiempo(long ahora) {
        if (!pantalla || ahora < limite && limite - ahora <= PLAZO) return IGUAL;
        pantalla = false;
        return estado == PIDE ? iniciar(ahora) : IGUAL;
    }
    private int iniciar(long ahora) { estado = ACTIVA; inicio = ahora; paso = 0; return INICIA; }
    /** Desde Seguridad, ya con huella y codigo. */
    public int detener() { if (estado != ACTIVA) return IGUAL; estado = NADA; pantalla = false; return DETIENE; }
    /** Verdadero una vez por cada SMS que toca. Al terminar los SMS sigue activa: el mapa en vivo no para hasta apagarla. */
    public boolean toca(long ahora) {
        if (estado != ACTIVA || paso >= ENVIOS.length) return false;
        if (ahora < inicio + ENVIOS[paso] * 60000L) return false;
        while (paso < ENVIOS.length && ahora >= inicio + ENVIOS[paso] * 60000L) paso++;
        return true;
    }

    public String guardar() { return estado + "," + paso + "," + limite + "," + inicio + "," + (pantalla ? 1 : 0); }
    public static Alarma leer(String s) {
        Alarma a = new Alarma();
        String[] x = s.split(",");
        if (x.length == 5) try { a.estado = Integer.parseInt(x[0]); a.paso = Integer.parseInt(x[1]); a.limite = Long.parseLong(x[2]); a.inicio = Long.parseLong(x[3]); a.pantalla = x[4].equals("1"); } catch (NumberFormatException e) { return new Alarma(); }
        return a;
    }

    /** La frase puede llegar con una letra distinta por el dictado, pero no con otras palabras. */
    public static boolean esFrase(String dicho, String frase) {
        String a = Agenda.suena(dicho), b = Agenda.suena(frase);
        if (b.replace(" ", "").length() < 5) return false;
        if (a.equals(b)) return true;
        int n = Math.max(a.length(), b.length());
        return a.split(" ").length == b.split(" ").length && Agenda.distancia(a, b) <= n / 9;
    }
    public static String sellar(String codigo) throws Exception {
        byte[] s = new byte[16];
        new SecureRandom().nextBytes(s);
        return Cifra.hex(s) + ":" + huella(codigo, s);
    }
    public static boolean bueno(String codigo, String sello) {
        try { String[] x = sello.split(":"); return x.length == 2 && java.security.MessageDigest.isEqual(huella(codigo, Cifra.bytes(x[0])).getBytes(), x[1].getBytes()); } catch (Exception e) { return false; }
    }
    private static String huella(String c, byte[] sal) throws Exception { return Cifra.hex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(c.toCharArray(), sal, 20000, 256)).getEncoded()); }

    /** Sin acentos para que cada aviso quepa en menos mensajes. */
    static String aviso(String quien, String lugar, boolean primero, String hora) {
        String q = quien.isEmpty() ? "" : " de " + quien;
        return (primero ? "EMERGENCIA" + q + ". Necesito ayuda. Llama al 911 y dales mi ubicacion" : "Sigue la EMERGENCIA" + q + ". Ubicacion") + " (" + hora + "): " + (lugar.isEmpty() ? "todavia sin senal de GPS" : lugar);
    }
    static String mapa(double la, double lo) { return String.format(java.util.Locale.US, "https://maps.google.com/?q=%.5f,%.5f", la, lo); }
}
