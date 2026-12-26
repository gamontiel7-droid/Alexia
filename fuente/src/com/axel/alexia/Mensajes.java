package com.axel.alexia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

/** Recibe los WhatsApp que pasa el complemento. Viven solo en memoria: no se guardan ni salen a internet. */
public final class Mensajes extends BroadcastReceiver {
    static final class Uno { int id; String de = "", grupo = "", texto = "", app = ""; long hora; boolean visto; }
    private static final List<Uno> L = new ArrayList<Uno>();
    private static int cuenta = 0;

    @Override public void onReceive(Context c, Intent i) {
        Voz v = Voz.actual;
        if (v == null || v.pausada()) return;
        String d = i.getStringExtra("deposito");
        if (d != null) { if (d.matches("[0-9]{0,9}(\\.[0-9]{1,2})?")) v.deposito(d); return; }
        Uno u = new Uno();
        u.de = corto(i.getStringExtra("de"), 60); u.grupo = corto(i.getStringExtra("grupo"), 60); u.texto = corto(i.getStringExtra("texto"), 1500);
        u.app = "com.whatsapp.w4b".equals(i.getStringExtra("app")) ? "com.whatsapp.w4b" : "com.whatsapp";
        u.hora = System.currentTimeMillis();
        if (!u.de.isEmpty() && !u.texto.isEmpty()) sumar(u);
    }
    private static String corto(String s, int n) { return s == null ? "" : s.length() > n ? s.substring(0, n) : s; }
    static synchronized void sumar(Uno u) { u.id = ++cuenta; L.add(0, u); while (L.size() > 15) L.remove(L.size() - 1); }
    static synchronized List<Uno> todos() { return new ArrayList<Uno>(L); }
    static synchronized int nuevos() { int n = 0; for (Uno u : L) if (!u.visto) n++; return n; }
    static synchronized Uno buscar(int id) { for (Uno u : L) if (u.id == id) return u; return null; }
    /** El mas viejo sin leer; si ya se leyeron todos, el ultimo que llego. */
    static synchronized Uno pendiente() { for (int i = L.size() - 1; i >= 0; i--) if (!L.get(i).visto) return L.get(i); return L.isEmpty() ? null : L.get(0); }
    static synchronized void vistos() { for (Uno u : L) u.visto = true; }
    static synchronized void borrar() { L.clear(); }
}
