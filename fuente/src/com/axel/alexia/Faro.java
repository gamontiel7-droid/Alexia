package com.axel.alexia;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;

/** Contesta cuando el estereo pregunta por telefonos con Alexia en la misma red. Solo dice su nombre. Tambien oye a los otros telefonos. */
final class Faro {
    static final int PUERTO = 8788;
    interface Oyente { void aviso(Turno.Aviso a); }
    private volatile DatagramSocket s;
    private volatile boolean vivo = true;

    Faro(final String id, final String nombre, final int puertoControl, final Oyente oyente) {
        Thread t = new Thread(new Runnable() { @Override public void run() {
            while (vivo) {
                try {
                    DatagramSocket x = new DatagramSocket(null);
                    s = x;
                    x.setReuseAddress(true);
                    x.bind(new InetSocketAddress(PUERTO));
                    byte[] b = new byte[400], r = ("ALEXIA1|" + id + "|" + puertoControl + "|" + nombre.replace('|', ' ')).getBytes("UTF-8");
                    while (vivo) {
                        DatagramPacket p = new DatagramPacket(b, b.length);
                        x.receive(p);
                        InetAddress a = p.getAddress();
                        if (!(a.isSiteLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress())) continue;
                        String m = new String(p.getData(), 0, p.getLength(), "UTF-8");
                        Turno.Aviso t = m.startsWith("ALEXIA!") ? Turno.leer(m) : null;
                        if (t != null && !t.id.equals(id) && oyente != null) oyente.aviso(t);
                        if (m.equals("ALEXIA?")) x.send(new DatagramPacket(r, r.length, p.getSocketAddress()));
                    }
                } catch (Exception e) {
                    if (s != null) s.close();
                    try { Thread.sleep(vivo ? 4000 : 0); } catch (InterruptedException i) { return; }
                }
            }
        } }, "faro");
        t.setDaemon(true);
        t.start();
    }
    void apagar() { vivo = false; if (s != null) s.close(); }
}
