package com.axel.alexia;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Oye la confirmacion de Productividad dentro de este mismo telefono. No se ve desde la red. */
final class Recibo {
    static final int PUERTO = 8789;
    interface Oyente { boolean confirmo(String id, String clave, String estado); /** El sonido de una nota; null si no es suya. */ byte[] audio(String id, String clave); /** Las categorias que tiene Productividad, si las manda. */ default void categorias(String datos) { } }
    private final ServerSocket ss;

    Recibo(final String origen, final Oyente o) throws IOException {
        ss = new ServerSocket(PUERTO, 8, InetAddress.getByName("127.0.0.1"));
        Thread t = new Thread(new Runnable() { @Override public void run() {
            while (!ss.isClosed()) {
                try {
                    Socket s = ss.accept();
                    try {
                        s.setSoTimeout(3000);
                        BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), "ISO-8859-1"));
                        String l = r.readLine(), x, de = "";
                        int n = 0;
                        while ((x = r.readLine()) != null && !x.isEmpty() && n++ < 60) if (x.toLowerCase().startsWith("origin:")) de = x.substring(7).trim();
                        if (l == null) continue;
                        int c = 404;
                        byte[] cuerpo = null;
                        if (de.equals(origen)) {
                            Matcher m = Pattern.compile("^POST /guardado\\?id=([0-9a-f]{32})&clave=([0-9a-f]{32})&estado=(guardado|repetido|error)(?:&cats=([A-Za-z0-9_-]{2,3800}))? .*").matcher(l);
                            Matcher au = Pattern.compile("^GET /audio\\?id=([0-9a-f]{32})&clave=([0-9a-f]{32}) .*").matcher(l);
                            if (l.startsWith("OPTIONS /guardado") || l.startsWith("OPTIONS /audio")) c = 204;
                            else if (au.matches()) { cuerpo = o.audio(au.group(1), au.group(2)); c = cuerpo == null ? 404 : 200; }
                            else if (m.matches()) { c = o.confirmo(m.group(1), m.group(2), m.group(3)) ? 200 : 403; if (c == 200 && m.group(4) != null) o.categorias(m.group(4)); }
                        }
                        s.getOutputStream().write(("HTTP/1.1 " + c + " X\r\n" + (de.equals(origen) ? "Access-Control-Allow-Origin: " + origen
                                + "\r\nAccess-Control-Allow-Methods: GET, POST\r\nAccess-Control-Allow-Private-Network: true\r\nAccess-Control-Allow-Local-Network: true\r\nVary: Origin\r\n" : "")
                                + (cuerpo == null ? "" : "Content-Type: audio/aac\r\nCache-Control: no-store\r\n") + "Content-Length: " + (cuerpo == null ? 0 : cuerpo.length) + "\r\nConnection: close\r\n\r\n").getBytes("ISO-8859-1"));
                        if (cuerpo != null) s.getOutputStream().write(cuerpo);
                        s.getOutputStream().flush();
                    } finally { s.close(); }
                } catch (IOException e) { /* sigue oyendo */ }
            }
        } }, "recibo");
        t.setDaemon(true);
        t.start();
    }
    void cerrar() { try { ss.close(); } catch (IOException e) { /* cerrado */ } }
}
