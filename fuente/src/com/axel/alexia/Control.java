package com.axel.alexia;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Pagina de botones para el estereo. Solo red local, con codigo, y solo ordenes fijas. */
public final class Control {
    public interface Dueno {
        String codigo();
        /** Llaves de los estereos que Axel ya permitio. */
        boolean llaveValida(String c);
        String hola();
        /** null: esperando permiso; "": no; otro: llave nueva. */
        String emparejar(String id, String nombre);
        String estadoJson();
        boolean orden(String o);
        /** Lo que cuenta la app del estereo de si misma: si ahi suena musica y como se llama. */
        default void estereo(boolean suena, boolean fallo, String nombres) { }
        /** Pregunta y respuesta cifradas (contactos y mensajes). null: no se puede. */
        default String privado(String k, String d, String llave) throws Exception { return null; }
    }
    private final Dueno dueno;
    private final byte[] pagina;
    private ServerSocket ss;
    private final ExecutorService hilos = Executors.newFixedThreadPool(6);
    private volatile boolean vivo;
    private int fallos = 0;
    private long bloqueadoHasta = 0;

    public Control(Dueno d, byte[] pagina) { dueno = d; this.pagina = pagina; }

    public void iniciar(int puerto) throws IOException {
        ss = new ServerSocket();
        ss.setReuseAddress(true);
        ss.bind(new InetSocketAddress(puerto), 16);
        vivo = true;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                while (vivo) {
                    final Socket s;
                    try { s = ss.accept(); } catch (IOException e) { break; }
                    try {
                        hilos.execute(new Runnable() { @Override public void run() { atender(s); } });
                    } catch (RuntimeException e) { cerrar(s); }
                }
            }
        }, "control");
        t.setDaemon(true);
        t.start();
    }

    public void detener() {
        vivo = false;
        try { if (ss != null) ss.close(); } catch (IOException e) { /* ya cerrado */ }
        hilos.shutdownNow();
    }

    private static void cerrar(Socket s) { try { s.close(); } catch (IOException e) { /* nada */ } }

    private synchronized int revisar(String c) {
        long ahora = System.currentTimeMillis();
        if (ahora < bloqueadoHasta) return 429;
        String bueno = dueno.codigo();
        if (c != null && c.length() == 32 && dueno.llaveValida(c)) return 200;
        if (c != null && bueno != null && bueno.length() > 0
                && MessageDigest.isEqual(c.getBytes(), bueno.getBytes())) { fallos = 0; return 200; }
        if (c == null || c.isEmpty()) return 401;
        if (++fallos >= 5) { fallos = 0; bloqueadoHasta = ahora + 60000; return 429; }
        return 401;
    }

    private void atender(Socket s) {
        try {
            s.setSoTimeout(5000);
            InetAddress a = s.getInetAddress();
            if (!(a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress())) return;
            InputStream in = s.getInputStream();
            String linea = leer(in);
            if (linea == null) return;
            Map<String, String> cab = new HashMap<String, String>();
            for (int i = 0; ; i++) {
                String l = leer(in);
                if (l == null || i > 60) return;
                if (l.isEmpty()) break;
                int p = l.indexOf(':');
                if (p > 0) cab.put(l.substring(0, p).trim().toLowerCase(java.util.Locale.ROOT), l.substring(p + 1).trim());
            }
            String[] p = linea.split(" ");
            if (p.length < 2) return;
            OutputStream out = s.getOutputStream();
            String ruta = p[1], q = "";
            int i = ruta.indexOf('?');
            if (i >= 0) { q = ruta.substring(i + 1); ruta = ruta.substring(0, i); }
            if (p[0].equals("GET") && ruta.equals("/")) { responder(out, 200, "text/html; charset=utf-8", pagina); return; }
            if (p[0].equals("GET") && ruta.equals("/hola")) { responder(out, 200, "application/json; charset=utf-8", dueno.hola().getBytes("UTF-8")); return; }
            if (p[0].equals("POST") && ruta.equals("/emparejar")) {
                String id = "", nom = "Estéreo";
                for (String x : q.split("&")) {
                    if (x.startsWith("id=")) id = x.substring(3);
                    if (x.startsWith("nombre=")) nom = URLDecoder.decode(x.substring(7), "UTF-8").replaceAll("[^\\p{L}\\p{N} ._-]", "");
                }
                String k = id.matches("[0-9a-f]{32}") ? dueno.emparejar(id, nom.length() > 30 ? nom.substring(0, 30) : nom) : "";
                if (k == null) responder(out, 202, "application/json", "{}".getBytes());
                else if (k.isEmpty()) responder(out, 403, "application/json", "{}".getBytes());
                else responder(out, 200, "application/json", ("{\"llave\":\"" + k + "\"}").getBytes());
                return;
            }
            if (!ruta.equals("/estado") && !ruta.equals("/orden") && !ruta.equals("/privado")) { responder(out, 404, "text/plain", "no".getBytes()); return; }
            int r = revisar(cab.get("x-codigo"));
            if (r != 200) { responder(out, r, "application/json", "{}".getBytes()); return; }
            if (ruta.equals("/privado")) {
                String k = "", d = "";
                for (String x : q.split("&")) { if (x.startsWith("k=")) k = x.substring(2); if (x.startsWith("d=")) d = x.substring(2); }
                String z = null;
                try { if (p[0].equals("POST")) z = dueno.privado(k, d, cab.get("x-codigo")); } catch (Exception e) { /* no era de un estereo permitido, o llego dañado */ }
                responder(out, z == null ? 400 : 200, "application/json", (z == null ? "{}" : "{\"d\":\"" + z + "\"}").getBytes());
                return;
            }
            if (ruta.equals("/orden")) {
                if (!p[0].equals("POST")) { responder(out, 405, "text/plain", "no".getBytes()); return; }
                String o = q.startsWith("o=") ? URLDecoder.decode(q.substring(2), "UTF-8") : "";
                if (!dueno.orden(o)) { responder(out, 400, "application/json", "{}".getBytes()); return; }
            }
            if (ruta.equals("/estado") && q.startsWith("app=2&w=1")) {
                String n = "";
                for (String x : q.split("&")) if (x.startsWith("n=")) n = URLDecoder.decode(x.substring(2), "UTF-8");
                dueno.estereo(q.contains("&s=1"), q.contains("&f=1"), n);
            }
            if (ruta.equals("/estado") && (q.equals("app=2") || q.startsWith("app=2&"))) dueno.orden("app"); // la app nueva del estereo abre cosas sola
            responder(out, 200, "application/json; charset=utf-8", dueno.estadoJson().getBytes("UTF-8"));
        } catch (Exception e) { /* conexion cortada: no pasa nada */ } finally { cerrar(s); }
    }

    private static void responder(OutputStream o, int c, String tipo, byte[] b) throws IOException {
        o.write(("HTTP/1.1 " + c + (c == 200 ? " OK" : " Error") + "\r\nContent-Type: " + tipo + "\r\nContent-Length: " + b.length
                + "\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nConnection: close\r\n\r\n").getBytes("ISO-8859-1"));
        o.write(b);
        o.flush();
    }

    private static String leer(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        while (true) {
            int c = in.read();
            if (c < 0) return b.size() == 0 ? null : b.toString("ISO-8859-1");
            if (c == '\n') return b.toString("ISO-8859-1");
            if (c != '\r') b.write(c);
            if (b.size() > 4096) throw new IOException("largo");
        }
    }
}
