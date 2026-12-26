package com.axel.alexia.estereo;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Encuentra telefonos con Alexia y habla con ellos por la red local. */
final class Red {
    static final class Telefono {
        String id, nombre, direccion;
        @Override public String toString() { return nombre + "@" + direccion; }
    }

    /** Pregunta a toda la red y directo a las direcciones probables (la del que da la zona WiFi y la ultima usada). */
    static Map<String, Telefono> buscar(List<InetAddress> avisos, List<String> directas, int espera, int puertoFaro) {
        Map<String, Telefono> r = new LinkedHashMap<String, Telefono>();
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            s.setBroadcast(true);
            byte[] q = "ALEXIA?".getBytes("UTF-8");
            long fin = System.currentTimeMillis() + espera, otra = 0;
            s.setSoTimeout(300);
            while (System.currentTimeMillis() < fin) {
                if (System.currentTimeMillis() > otra) {
                    for (InetAddress a : avisos) try { s.send(new DatagramPacket(q, q.length, new InetSocketAddress(a, puertoFaro))); } catch (Exception e) { /* esa red no deja */ }
                    otra = System.currentTimeMillis() + 700;
                }
                try {
                    byte[] b = new byte[300];
                    DatagramPacket p = new DatagramPacket(b, b.length);
                    s.receive(p);
                    String[] x = new String(p.getData(), 0, p.getLength(), "UTF-8").split("\\|", 4);
                    if (x.length == 4 && x[0].equals("ALEXIA1") && x[1].matches("[0-9a-f]{8,32}") && x[2].matches("\\d{2,5}")) poner(r, x[1], x[3], p.getAddress().getHostAddress() + ":" + x[2]);
                } catch (SocketTimeoutException e) { /* sigue */ }
            }
        } catch (Exception e) { /* se intenta directo */ }
        finally { if (s != null) s.close(); }
        for (String d : directas) {
            boolean ya = false;
            for (Telefono t : r.values()) if (t.direccion.equals(d)) ya = true;
            if (!ya) try {
                JSONObject j = new JSONObject(pedir("GET", d, "/hola", null).cuerpo);
                if (j.getString("id").matches("[0-9a-f]{8,32}")) poner(r, j.getString("id"), j.getString("nombre"), d);
            } catch (Exception e) { /* ahi no hay Alexia */ }
        }
        return r;
    }
    static void poner(Map<String, Telefono> r, String id, String nombre, String dir) {
        Telefono t = new Telefono();
        t.id = id; t.nombre = nombre.length() > 40 ? nombre.substring(0, 40) : nombre; t.direccion = dir;
        r.put(id, t);
    }

    static final class Resultado { int codigo; String cuerpo = ""; }

    static Resultado pedir(String metodo, String direccion, String ruta, String llave) throws Exception {
        if (Diente.es(direccion)) return Diente.pedir(metodo, direccion, ruta, llave);
        HttpURLConnection c = (HttpURLConnection) new URL("http://" + direccion + ruta).openConnection(Proxy.NO_PROXY);
        try {
            c.setRequestMethod(metodo);
            c.setConnectTimeout(2500);
            c.setReadTimeout(4000);
            c.setUseCaches(false);
            if (llave != null) c.setRequestProperty("X-Codigo", llave);
            if (metodo.equals("POST")) { c.setDoOutput(true); c.setFixedLengthStreamingMode(0); c.getOutputStream().close(); }
            Resultado r = new Resultado();
            r.codigo = c.getResponseCode();
            InputStream in = r.codigo < 400 ? c.getInputStream() : c.getErrorStream();
            if (in != null) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] x = new byte[4096];
                int n;
                while ((n = in.read(x)) > 0 && b.size() < 3000000) b.write(x, 0, n);
                in.close();
                r.cuerpo = b.toString("UTF-8");
            }
            return r;
        } finally { c.disconnect(); }
    }

    /** null: falta que lo permitan en el telefono; "": dijeron que no; otro: la llave de este estereo. */
    static String emparejar(String direccion, String solicitud, String nombre) throws Exception {
        Resultado r = pedir("POST", direccion, "/emparejar?id=" + solicitud + "&nombre=" + URLEncoder.encode(nombre, "UTF-8"), null);
        if (r.codigo == 200) return new JSONObject(r.cuerpo).getString("llave");
        if (r.codigo == 202) return null;
        return "";
    }
    /** Numero que debe salir igual en el telefono y en el estereo. */
    static String numero(String solicitud) { return String.valueOf(100 + (int) (Long.parseLong(solicitud.substring(0, 8), 16) % 900)); }
    private Red() { }
}
