package com.axel.alexia;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.telecom.TelecomManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.KeyPair;
import java.util.ArrayList;
import java.util.List;

/** Llamadas normales del telefono y WhatsApp dictado. Todo sale de una orden de Axel; nada se marca ni se envia solo. */
final class Telefono {
    private final Voz v;
    private final AudioManager audio;
    private static final int NADA = 0, CUAL = 1, CONFIRMA = 2, CONTESTO = 3;
    private int espera = NADA;
    private long esperaHora = 0, redactaHora = 0;
    private List<Agenda.Contacto> opciones;
    private boolean paraMensaje;
    private String cuerpo = "";
    private Mensajes.Uno leido;
    volatile Redaccion redaccion;
    private volatile long reservado = 0;
    private KeyPair llaves;
    private String publica = "";

    Telefono(Voz v, AudioManager a) {
        this.v = v; audio = a;
        try { llaves = Cifra.nueva(); publica = Cifra.publica(llaves); } catch (Exception e) { /* sin lista en el estereo */ }
    }

    static boolean tiene(Context c, String p) { return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    static boolean listo(Context c) { return tiene(c, Manifest.permission.CALL_PHONE) && tiene(c, Manifest.permission.READ_CONTACTS); }
    /** 0 nada, 1 entra una llamada, 2 en llamada. */
    int llamada() { int m = audio.getMode(); return m == AudioManager.MODE_RINGTONE ? 1 : m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION ? 2 : 0; }
    String publica() { return publica; }
    /** Mientras se lee o dicta un mensaje, su texto no viaja en el estado sin cifrar. */
    boolean privado() { return SystemClock.elapsedRealtime() < reservado || redaccion != null; }
    private void reservar() { reservado = SystemClock.elapsedRealtime() + 40000; }

    // ---------- Ordenes de voz ----------

    /** Verdadero: ya se atendio. */
    boolean oye(String dicho, Comandos.Orden o) {
        long ahora = SystemClock.elapsedRealtime();
        String t = Comandos.limpiar(dicho);
        int e = ahora - esperaHora < (v.mudo ? 180000 : 45000) ? espera : NADA;
        espera = NADA;
        boolean cancela = o.tipo.equals(Comandos.CANCELAR);
        if (e != NADA && cancela) { v.decir("Cancelado", null, false); return true; }
        if (e == CUAL) {
            Agenda.Contacto c = elegida(t);
            if (c != null) { con(c); return true; }
        }
        if (e == CONFIRMA || e == CONTESTO) {
            if (e == CONTESTO && !Comandos.cuerpo(dicho).isEmpty()) { contestar(leido, Comandos.cuerpo(dicho)); return true; }
            int r = t.matches("(si )?(contestale|contesta|respondele|llamale|llama|marca|marcale|escribele)") ? 1 : Permiso.respuesta(dicho);
            if (r == 0) { v.decir("Está bien.", null, false); return true; }
            if (r == 1) { if (e == CONFIRMA) con(opciones.get(0)); else contestar(leido, ""); return true; }
        }
        Redaccion d = redaccion;
        if (d != null && ahora - redactaHora > (d.fase == Redaccion.DICTAR && !v.mudo ? 60000 : 180000)) { redaccion = d = null; }
        if (d != null) {
            String r = d.oye(dicho);
            if (r != null) { redactaHora = ahora; seguir(r); return true; }
        }
        if (o.tipo.equals(Comandos.EMERGENCIA)) emergencia();
        else if (o.tipo.equals(Comandos.COLGAR)) colgar();
        else if (o.tipo.equals(Comandos.CONTESTAR)) contestarLlamada();
        else if (o.tipo.equals(Comandos.LLAMADAS)) { if (Voz.hayApp()) { v.hazEnEstereo("llamadas"); v.decir("Abro tus contactos", null, false); } else v.decir("¿A quién llamo? Dime: Alexa, llama a, y el nombre.", null, true); }
        else if (o.tipo.equals(Comandos.LLAMAR)) {
            if (o.valor.matches("[0-9]+")) marcar(o.valor, deletrear(o.valor)); else buscar(o.valor, false);
        }
        else if (o.tipo.equals(Comandos.LEER)) { Mensajes.Uno u = Mensajes.pendiente(); if (u == null) v.decir(hayComplemento() ? "No tienes mensajes nuevos." : "Para leer WhatsApp falta instalar Alexia Mensajes. Está en mis ajustes.", null, false); else leer(u); }
        else if (o.tipo.equals(Comandos.RESPONDER)) { Mensajes.Uno u = leido != null ? leido : Mensajes.pendiente(); if (u == null) v.decir("No tengo a quién contestarle. Dime: manda un WhatsApp a, y el nombre.", null, false); else contestar(u, Comandos.cuerpo(dicho)); }
        else if (o.tipo.equals(Comandos.MENSAJE)) {
            cuerpo = Comandos.cuerpo(dicho);
            if (o.valor.isEmpty()) v.decir("Dime a quién: manda un WhatsApp a, y el nombre.", null, true); else buscar(o.valor, true);
        }
        else return false;
        return true;
    }

    private static String deletrear(String n) { return n.replaceAll("(?<=\\d)(?=(\\d\\d)+$)", " "); }

    private Agenda.Contacto elegida(String t) {
        int n = t.matches("(el |la )?(primer[oa]?|uno|1)") ? 0 : t.matches("(el |la )?(segund[oa]|dos|2)") ? 1 : t.matches("(el |la )?(tercer[oa]?|tres|3)") ? 2 : -1;
        if (n >= 0) return n < opciones.size() ? opciones.get(n) : null;
        List<Agenda.Contacto> l = Agenda.buscar(opciones, t, new boolean[1]);
        return l.size() == 1 ? l.get(0) : null;
    }

    private void buscar(final String nombre, boolean mensaje) {
        if (!tiene(v, Manifest.permission.READ_CONTACTS)) { v.decir("Me falta el permiso de contactos. Ábreme en el teléfono y tócalo.", null, false); return; }
        paraMensaje = mensaje;
        boolean[] seguro = {false};
        List<Agenda.Contacto> l = Agenda.buscar(contactos(), nombre, seguro);
        if (l.isEmpty()) { v.decir("No encontré a " + nombre + " en tus contactos.", null, false); return; }
        if (seguro[0]) { con(l.get(0)); return; }
        opciones = new ArrayList<Agenda.Contacto>(l.subList(0, Math.min(3, l.size())));
        esperaHora = SystemClock.elapsedRealtime();
        if (l.size() == 1) { espera = CONFIRMA; v.decir("¿" + (mensaje ? "Le escribo" : "Llamo") + " a " + l.get(0).nombre + "? Di sí o no.", null, true); return; }
        espera = CUAL;
        StringBuilder s = new StringBuilder("¿A cuál? ");
        for (int i = 0; i < opciones.size(); i++) s.append(i == 0 ? "" : i == opciones.size() - 1 ? ", o " : ", ").append(opciones.get(i).nombre);
        v.decir(s + ".", null, true);
    }
    private void con(Agenda.Contacto c) { if (paraMensaje) redactar(new Redaccion(c.nombre, c.numero, ""), cuerpo); else marcar(c.numero, c.nombre); }

    // ---------- Llamadas ----------

    void marcar(final String numero, String nombre) {
        final String n = Agenda.digitos(numero);
        if (n.isEmpty()) return;
        if (Agenda.emergencia(n)) { emergencia(); return; }
        if (!tiene(v, Manifest.permission.CALL_PHONE)) { v.decir("Me falta el permiso de llamadas. Ábreme en el teléfono y tócalo.", null, false); return; }
        if (llamada() != 0) { v.decir("Ya hay una llamada.", null, false); return; }
        v.decir("Llamando a " + nombre, new Runnable() { @Override public void run() {
            try {
                Bundle b = new Bundle();
                // El altavoz es la forma de que el microfono activo sea el del telefono y no el del estereo.
                b.putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, Datos.p(v).getInt("llamada_por", 0) == 0);
                ((TelecomManager) v.getSystemService(Context.TELECOM_SERVICE)).placeCall(Uri.fromParts("tel", n, null), b);
            } catch (RuntimeException e) { v.decir("Tu teléfono no dejó hacer la llamada.", null, false); }
        } }, false);
    }

    /** Android no deja que una app marque emergencias: se abre el marcador con el 911 puesto y Axel toca el boton verde. */
    void emergencia() {
        boolean si = v.lanzar(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:911")), "el teléfono");
        v.decir(si ? "Ya puse el 911 en tu teléfono. Toca el botón verde para llamar." : "No pude abrir el teléfono. Marca tú al 911.", null, false);
    }

    void colgar() {
        if (Build.VERSION.SDK_INT < 28 || !tiene(v, Manifest.permission.ANSWER_PHONE_CALLS)) { v.decir("Me falta el permiso para colgar. Ábreme en el teléfono.", null, false); return; }
        try { ((TelecomManager) v.getSystemService(Context.TELECOM_SERVICE)).endCall(); } catch (RuntimeException e) { /* no habia */ }
        v.callado();
    }
    void contestarLlamada() {
        if (!tiene(v, Manifest.permission.ANSWER_PHONE_CALLS)) { v.decir("Me falta el permiso para contestar. Ábreme en el teléfono.", null, false); return; }
        v.callado();
        try { ((TelecomManager) v.getSystemService(Context.TELECOM_SERVICE)).acceptRingingCall(); } catch (RuntimeException e) { /* ya no sonaba */ }
        // Las que entran no aceptan pedir altavoz de antemano: se intenta ya contestada.
        if (Datos.p(v).getInt("llamada_por", 0) == 0) v.luego(new Runnable() { @Override public void run() { if (llamada() == 2) try { audio.setSpeakerphoneOn(true); } catch (RuntimeException e) { /* se queda como estaba */ } } }, 1500);
    }

    private List<Agenda.Contacto> guardados;
    private long guardadosHora = -600000;
    synchronized List<Agenda.Contacto> contactos() {
        if (guardados != null && SystemClock.elapsedRealtime() - guardadosHora < 300000) return guardados;
        List<Agenda.Contacto> l = new ArrayList<Agenda.Contacto>();
        java.util.Set<String> ya = new java.util.HashSet<String>();
        if (!tiene(v, Manifest.permission.READ_CONTACTS)) return l;
        Cursor c = null;
        try {
            c = v.getContentResolver().query(Phone.CONTENT_URI, new String[]{Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE, Phone.IS_SUPER_PRIMARY, Phone.LABEL}, null, null, null);
            while (c != null && c.moveToNext() && l.size() < 5000) {
                String n = c.getString(0), u = c.getString(1);
                if (n == null || u == null || n.trim().isEmpty()) continue;
                String d = Agenda.digitos(u), fin = d.length() > 10 ? d.substring(d.length() - 10) : d;
                if (d.isEmpty() || !ya.add(n + "|" + fin)) continue;
                int t = c.getInt(2);
                l.add(new Agenda.Contacto(n.trim(), d, String.valueOf(Phone.getTypeLabel(v.getResources(), t, c.getString(4))), c.getInt(3) != 0 ? 0 : t == Phone.TYPE_MOBILE ? 1 : t == Phone.TYPE_MAIN ? 2 : 3));
            }
        } catch (RuntimeException e) { /* lo que se haya podido */ }
        finally { if (c != null) c.close(); }
        guardados = Agenda.ordenar(l);
        guardadosHora = SystemClock.elapsedRealtime();
        return guardados;
    }

    // ---------- WhatsApp ----------

    boolean hayComplemento() { try { v.getPackageManager().getPackageInfo("com.axel.alexia.mensajes", 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; } }

    void leer(Mensajes.Uno u) {
        u.visto = true;
        leido = u;
        reservar();
        espera = CONTESTO;
        esperaHora = SystemClock.elapsedRealtime() + u.texto.length() * 70L;
        if (Voz.hayApp()) v.hazEnEstereo("mensajes");
        v.decir((u.grupo.isEmpty() ? "Mensaje de " + u.de : "En " + u.grupo + ", " + u.de) + ": " + u.texto + ". ¿Le contestas?", null, true);
    }
    void contestar(Mensajes.Uno u, String texto) {
        u.visto = true;
        leido = u;
        String n = "";
        if (u.grupo.isEmpty()) {
            for (Agenda.Contacto c : contactos()) if (c.nombre.equals(u.de)) { n = c.numero; if (c.orden <= 1) break; }
            if (n.isEmpty() && u.de.matches("[+0-9 ()\\-\\u00a0\\u202a\\u202c]{8,}")) n = u.de;
        }
        redactar(new Redaccion(u.grupo.isEmpty() ? u.de : u.grupo, n, u.app), texto);
    }
    private void redactar(Redaccion d, String texto) {
        redaccion = d;
        redactaHora = SystemClock.elapsedRealtime();
        reservar();
        if (Voz.hayApp()) v.hazEnEstereo("mensajes");
        if (texto.isEmpty()) v.decir("Dime el mensaje para " + d.para + ".", null, true);
        else { d.sumar(texto); v.decir(d.leer(), null, true); }
    }
    private void seguir(String r) {
        reservar();
        if (r.equals(Redaccion.CANCELADO)) { redaccion = null; v.decir("Mensaje cancelado", null, false); }
        else if (r.equals(Redaccion.LISTO)) dejarEscrito();
        else v.decir(r, null, true);
    }
    /** Abre el chat con el texto puesto. Enviar lo toca Axel. */
    private void dejarEscrito() {
        Redaccion d = redaccion;
        redaccion = null;
        if (d == null || d.texto.isEmpty()) return;
        String app = d.app;
        if (app.isEmpty()) app = v.getPackageManager().getLaunchIntentForPackage("com.whatsapp") != null ? "com.whatsapp" : "com.whatsapp.w4b";
        String n = Agenda.paraWhats(d.numero);
        final Intent i = n.isEmpty() ? new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, d.texto)
                : new Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=" + n + "&text=" + Uri.encode(d.texto)));
        i.setPackage(app);
        v.decir(n.isEmpty() ? "Elige el chat de " + d.para + " en tu teléfono y toca enviar." : "Quedó escrito en tu teléfono. Toca enviar.", new Runnable() { @Override public void run() { v.lanzar(i, "WhatsApp"); } }, false);
    }

    // ---------- Lo que pide el estereo, cifrado ----------

    String atender(String k, String d, String llave) throws Exception {
        if (llaves == null) return null;
        byte[] c = Cifra.comun(llaves, k, llave);
        final JSONObject j = new JSONObject(Cifra.abrir(c, d));
        final String a = j.optString("a");
        JSONObject r = new JSONObject();
        if (a.equals("codigo")) {
            final String c1 = j.optString("n");
            v.luego(new Runnable() { @Override public void run() { v.aux.codigo(c1); } }, 0);
        } else if (a.equals("agenda")) {
            JSONArray l = new JSONArray();
            String sello = sello(), pin = j.optString("pin");
            if (!sello.isEmpty() && pin.isEmpty()) return Cifra.cerrar(c, r.put("pin", true).toString());
            boolean bien = pasa(pin);
            List<Agenda.Contacto> z = contactos();
            for (int i = 0; i < z.size(); i++) {
                Agenda.Contacto x = z.get(i);
                JSONArray y = new JSONArray().put(x.nombre).put(x.tipo);
                if (!sello.isEmpty()) y.put(Agenda.bonito(bien ? x.numero : Agenda.revuelto(x.numero, x.nombre, sello, pin)));
                l.put(y);
            }
            r.put("l", l).put("v", guardadosHora).put("permiso", listo(v));
        } else if (a.equals("red")) {
            String[] x = Propia.datos(v);
            r.put("red", x[0]).put("clave", x[1]);
            Datos.p(v).edit().putBoolean("rp_dada", true).apply();
        } else if (a.equals("voz")) r = v.pedazoVoz(j.optLong("id"), j.optInt("p"));
        else if (a.equals("traductor")) r = Interprete.de(v).paraEstereo(j);
        else if (a.equals("mensajes")) {
            JSONArray l = new JSONArray();
            for (Mensajes.Uno u : Mensajes.todos()) l.put(new JSONObject().put("id", u.id).put("de", u.grupo.isEmpty() ? u.de : u.grupo + ": " + u.de).put("texto", u.texto).put("hora", u.hora));
            Redaccion x = redaccion;
            if (x != null) r.put("para", x.para).put("escrito", x.texto).put("fase", x.fase);
            r.put("l", l).put("complemento", hayComplemento()).put("dice", v.dichoAhora());
            Mensajes.vistos();
        } else v.luego(new Runnable() { @Override public void run() { tocar(a, j); } }, 0);
        return Cifra.cerrar(c, r.toString());
    }
    String sello() { return Datos.p(v).getString("pin_llamadas", ""); }
    private boolean pasa(String pin) { String s = sello(); return s.isEmpty() || Alarma.bueno(pin, s); }
    private void tocar(String a, JSONObject j) {
        // Con PIN equivocado los numeros son inventados: no se le marca a nadie. Al 911 siempre se puede.
        if ((a.equals("llamar") || a.equals("marcar") && !Agenda.emergencia(j.optString("n"))) && !pasa(j.optString("pin"))) { v.decir("No se pudo hacer la llamada.", null, false); return; }
        if (v.pausada()) v.usarAqui();
        espera = NADA;
        if (a.equals("llamar")) {
            List<Agenda.Contacto> z = contactos();
            int i = j.optInt("i", -1);
            // La lista cambio desde que se mostro: no se adivina a quien.
            if (i < 0 || i >= z.size() || !z.get(i).nombre.equals(j.optString("n"))) { v.decir("Tus contactos cambiaron. Abre la lista otra vez.", null, false); return; }
            marcar(z.get(i).numero, z.get(i).nombre);
        } else if (a.equals("marcar")) { String n = j.optString("n"); marcar(n, deletrear(Agenda.digitos(n))); }
        else if (a.equals("colgar")) colgar();
        else if (a.equals("contesta")) contestarLlamada();
        else if (a.equals("leer") || a.equals("contestar")) { Mensajes.Uno u = Mensajes.buscar(j.optInt("id")); if (u != null) { if (a.equals("leer")) leer(u); else contestar(u, ""); } }
        else if (a.equals("borrar")) { Mensajes.borrar(); leido = null; }
        else if (redaccion != null) {
            if (a.equals("listo") && !redaccion.texto.isEmpty()) seguir(Redaccion.LISTO);
            else if (a.equals("cancelar")) seguir(Redaccion.CANCELADO);
            else if (a.equals("cambiar")) { redaccion.texto = ""; redaccion.fase = Redaccion.DICTAR; redactaHora = SystemClock.elapsedRealtime(); seguir("Dime el mensaje de nuevo."); }
            else if (a.equals("agregar")) { redaccion.fase = Redaccion.DICTAR; redactaHora = SystemClock.elapsedRealtime(); seguir("¿Qué le agrego?"); }
        }
    }
}
