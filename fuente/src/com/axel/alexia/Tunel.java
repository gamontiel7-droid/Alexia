package com.axel.alexia;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** La segunda linea entre el telefono y el estereo: las mismas ordenes, con la misma llave, pero por Bluetooth. */
public final class Tunel {
    public static final String CLAVE = "TUNEL";
    /** Lee una peticion completa; el estereo nunca manda nada despues de los encabezados. */
    public static byte[] peticion(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int k, fin = 0;
        while (fin < 4 && (k = in.read()) >= 0) {
            b.write(k);
            fin = k == (fin % 2 == 0 ? '\r' : '\n') ? fin + 1 : k == '\r' ? 1 : 0;
            if (b.size() > 8000) throw new IOException("largo");
        }
        if (fin < 4) throw new IOException("cortada");
        return b.toByteArray();
    }
    public static void copiar(InputStream in, OutputStream o) throws IOException { byte[] x = new byte[4096]; int n; while ((n = in.read(x)) > 0) o.write(x, 0, n); o.flush(); }
    public static byte[] armar(String metodo, String ruta, String llave) throws IOException {
        if ((metodo + ruta + llave).matches("(?s).*[\r\n ].*")) throw new IOException("ruta");
        return (CLAVE + "\n" + metodo + " " + ruta + " HTTP/1.1\r\n" + (llave == null ? "" : "X-Codigo: " + llave + "\r\n") + "\r\n").getBytes("ISO-8859-1");
    }
    /** {codigo, cuerpo}. Se guia por el largo, porque por Bluetooth no llega aviso de que se acabo. */
    public static Object[] respuesta(InputStream in) throws IOException {
        String[] l = new String(peticion(in), "ISO-8859-1").split("\r\n");
        int codigo, largo = 0;
        try {
            codigo = Integer.parseInt(l[0].split(" ")[1]);
            for (String x : l) if (x.toLowerCase(java.util.Locale.ROOT).startsWith("content-length:")) largo = Integer.parseInt(x.substring(15).trim());
        } catch (RuntimeException e) { throw new IOException("respuesta"); }
        if (largo < 0 || largo > 3000000) throw new IOException("largo");
        byte[] b = new byte[largo];
        for (int n = 0; n < largo; ) { int k = in.read(b, n, largo - n); if (k < 0) throw new IOException("cortada"); n += k; }
        return new Object[]{codigo, b};
    }
    private Tunel() { }
}
