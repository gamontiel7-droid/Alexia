package com.axel.alexia;

import android.content.Context;
import android.net.DhcpInfo;
import android.net.wifi.WifiManager;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** En que telefonos hay Alexia y cual esta activa. Solo se pregunta mientras se ve la pantalla, aunque aqui este apagada. */
final class Vecinos {
    static final class Uno { String id = "", nombre = ""; boolean activa, estereo; }
    static volatile List<Uno> lista = new ArrayList<Uno>();
    private static volatile boolean buscando;
    private static volatile int vacias = 0;

    static void buscar(Context c) {
        if (buscando) return;
        buscando = true;
        final String mio = Datos.id(c);
        final Set<String> d = new LinkedHashSet<String>();
        try {
            WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            DhcpInfo i = w == null ? null : w.getDhcpInfo();
            if (i != null && i.gateway != 0) d.add((i.gateway & 255) + "." + (i.gateway >> 8 & 255) + "." + (i.gateway >> 16 & 255) + "." + (i.gateway >> 24 & 255)); // el que comparte su internet
        } catch (RuntimeException e) { /* con lo demas */ }
        new Thread(new Runnable() { @Override public void run() {
            try {
                List<Uno> r = preguntar(mio, d, Faro.PUERTO, Datos.PUERTO);
                // Un aviso perdido no borra al otro telefono: hasta la tercera vez.
                if (!r.isEmpty()) { lista = r; vacias = 0; } else if (++vacias >= 3) lista = r;
            } finally { buscando = false; }
        } }, "vecinos").start();
    }
    static List<Uno> preguntar(String mio, Set<String> d, int faro, int puerto) {
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            s.setBroadcast(true);
            s.setSoTimeout(250);
            byte[] q = "ALEXIA?".getBytes("UTF-8");
            List<InetAddress> a = new ArrayList<InetAddress>();
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp())
                for (InterfaceAddress x : n.getInterfaceAddresses()) if (x.getBroadcast() != null && x.getAddress().isSiteLocalAddress()) a.add(x.getBroadcast());
            for (String x : d) a.add(InetAddress.getByName(x));
            for (int v = 0; v < 2; v++) {
                for (InetAddress x : a) try { s.send(new DatagramPacket(q, q.length, new InetSocketAddress(x, faro))); } catch (Exception e) { /* esa red no deja */ }
                long fin = System.currentTimeMillis() + 600;
                while (System.currentTimeMillis() < fin) try {
                    byte[] b = new byte[300];
                    DatagramPacket p = new DatagramPacket(b, b.length);
                    s.receive(p);
                    if (new String(b, 0, p.getLength(), "UTF-8").startsWith("ALEXIA1|")) d.add(p.getAddress().getHostAddress());
                } catch (SocketTimeoutException e) { /* sigue */ }
            }
        } catch (Exception e) { /* solo las directas */ }
        finally { if (s != null) s.close(); }
        List<Uno> r = new ArrayList<Uno>();
        Set<String> ya = new LinkedHashSet<String>();
        for (String x : d) { Uno u = hola(x, puerto); if (u != null && !u.id.equals(mio) && ya.add(u.id)) r.add(u); }
        return r;
    }
    private static Uno hola(String d, int puerto) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(d, puerto), 1200);
            s.setSoTimeout(1500);
            s.getOutputStream().write(("GET /hola HTTP/1.1\r\nHost: " + d + "\r\nConnection: close\r\n\r\n").getBytes("ISO-8859-1"));
            InputStream in = s.getInputStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] x = new byte[1024];
            int n;
            while ((n = in.read(x)) > 0 && b.size() < 4000) b.write(x, 0, n);
            String t = b.toString("UTF-8");
            JSONObject j = new JSONObject(t.substring(t.indexOf("\r\n\r\n") + 4));
            Uno u = new Uno();
            u.id = j.getString("id");
            u.nombre = j.getString("nombre").replaceAll("[^\\p{L}\\p{N} ._-]", "").trim();
            if (u.nombre.length() > 30) u.nombre = u.nombre.substring(0, 30);
            u.activa = j.optBoolean("activa"); u.estereo = j.optBoolean("estereo");
            return u.id.matches("[0-9a-f]{8,32}") && !u.nombre.isEmpty() ? u : null;
        } catch (Exception e) { return null; }
        finally { try { s.close(); } catch (java.io.IOException e) { /* nada */ } }
    }

    /** Lo que dice el boton de arriba. mia: 0 apagada, 1 desactivada, 2 activa. antes: donde se supo que estaba. */
    static String donde(int mia, boolean conEstereo, List<Uno> l, String antes) {
        if (mia == 2) return "Activa aquí" + (conEstereo ? " y en el estéreo" : "");
        boolean visto = false;
        for (Uno u : l) { if (u.activa) return "Activa en " + u.nombre + (u.estereo ? " y estéreo" : ""); if (u.nombre.equals(antes)) visto = true; }
        if (!antes.isEmpty() && !visto) return "Activa en " + antes;
        return mia == 0 ? "Apagada: toca aquí" : "Desactivada: toca aquí";
    }
    private Vecinos() { }
}
