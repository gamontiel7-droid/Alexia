package com.axel.alexia;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Un solo telefono activo a la vez: gana el ultimo donde se toco "Usar aqui". Se avisan por la red local y por Bluetooth. */
final class Turno {
    static final int NADA = 0, PAUSAR = 1, RESPONDER = 2;
    /** Lo que dice otro telefono: su id, desde cuando esta activo y como se llama. */
    static final class Aviso { String id = "", nombre = ""; long desde; }

    /** Lleva un enlace de adorno para que las versiones viejas no lo confundan con una direccion. */
    static String texto(String id, long desde, String nombre) { return "ALEXIA!|" + id + "|" + desde + "|" + nombre.replaceAll("[|\\r\\n]", " ") + "|https://alexia.invalid/"; }

    static Aviso leer(String t) {
        String[] p = t == null ? new String[0] : t.trim().split("\\|");
        if (p.length < 4 || !p[0].equals("ALEXIA!") || !p[1].matches("[0-9a-f]{8,32}") || !p[2].matches("\\d{1,15}")) return null;
        Aviso a = new Aviso();
        a.id = p[1]; a.desde = Long.parseLong(p[2]);
        a.nombre = p[3].replaceAll("[^\\p{L}\\p{N} ._-]", "").trim();
        if (a.nombre.length() > 30) a.nombre = a.nombre.substring(0, 30);
        if (a.nombre.isEmpty()) a.nombre = "otro teléfono";
        return a;
    }

    /** Que hace este telefono al oir a otro. Si empatan, decide el id, para que nunca se pausen los dos. */
    static int decidir(boolean activo, String miId, long miDesde, Aviso a) {
        if (a.id.equals(miId) || !activo) return NADA;
        boolean ganaOtro = a.desde > miDesde || a.desde == miDesde && a.id.compareTo(miId) > 0;
        return ganaOtro ? PAUSAR : RESPONDER;
    }

    /** Lo grita en la red local. Se ignoran las redes que no dejan. */
    static void gritar(String t, int puerto) {
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            s.setBroadcast(true);
            byte[] b = t.getBytes("UTF-8");
            List<InetAddress> l = new ArrayList<InetAddress>();
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && !n.isLoopback())
                for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getBroadcast() != null && a.getAddress().isSiteLocalAddress()) l.add(a.getBroadcast());
            for (InetAddress a : l) try { s.send(new DatagramPacket(b, b.length, new InetSocketAddress(a, puerto))); } catch (Exception e) { /* esa red no deja */ }
        } catch (Exception e) { /* sin red: queda el Bluetooth */ }
        finally { if (s != null) s.close(); }
    }
    private Turno() { }
}
