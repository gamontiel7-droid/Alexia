package com.axel.alexia.estereo;

import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import com.axel.alexia.Comandos;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Contactos con teclado, o los WhatsApp que llegaron. Los datos se piden al telefono y no se guardan aqui. */
final class Llamadas {
    private static final int TEXTO = 0xFFEEF4FF, SUAVE = 0xFFB6C5DE, VERDE = 0xFF1B8A4B, ROJO = 0xFFB3261E;
    private final Principal p;
    private final Enlazado e;
    private final boolean mensajes;
    private final float u, W, H;
    private final FrameLayout f;
    private final List<String[]> todos = new ArrayList<String[]>(), ver = new ArrayList<String[]>(); // {nombre, tipo, lugar, letras en numeros}
    private String numero = "";
    private String[] elegido;
    private TextView pantalla, vacio, grande, titulo;
    private Button llamar, b1, b2, b3, b4;
    private BaseAdapter lista;
    private int llamadaAntes = -1, abierto = -1;
    private boolean pidiendo, escribiendo;
    private long pedida = 0;
    private JSONArray cartas = new JSONArray();

    Llamadas(Principal p, Enlazado e, LinearLayout raiz, boolean mensajes) {
        this.p = p; this.e = e; this.mensajes = mensajes;
        W = raiz.getWidth(); H = raiz.getHeight();
        u = Math.min(W / 1024f, H / 456f);
        raiz.setPadding(0, 0, 0, 0);
        f = new FrameLayout(p);
        raiz.addView(f, new LinearLayout.LayoutParams(-1, -1));
        poner(boton("Regresar", Principal.NORMAL, 20, new Runnable() { @Override public void run() { Principal.panel = ""; } }), 10, 8, 150, 50);
        if (mensajes) cartas(); else if (e.pin) pedirPin(); else teclado();
    }

    private float ancho() { return W / u; }
    private float alto() { return H / u; }
    private void poner(View v, float x, float y, float w, float h) { p.en(f, v, x * u, y * u, w * u, h * u); }
    private Button boton(String t, int c, float s, Runnable r) { Button b = p.boton(t, c, TEXTO, 0, r); p.px(b, s * u); b.setPadding(0, 0, 0, 0); return b; }
    private TextView letra(String t, float s, int c) { TextView v = p.texto(t, 0, c); p.px(v, s * u); return v; }

    // ---------- PIN ----------

    private String pin = "";
    private boolean esperaPin;
    /** Lo revisa el telefono. Aqui nunca se dice si estuvo bien o mal. */
    private void pedirPin() {
        esperaPin = true;
        final TextView t = letra("Ingresa tu PIN", 32, TEXTO), puntos = letra("", 44, TEXTO);
        t.setTypeface(Typeface.DEFAULT_BOLD); t.setGravity(Gravity.CENTER); puntos.setGravity(Gravity.CENTER);
        float m = ancho() / 2;
        poner(t, 20, 110, m - 40, 60); poner(puntos, 20, 180, m - 40, 80);
        poner(boton("911", ROJO, 26, new Runnable() { @Override public void run() { mandar("marcar", "n", "911"); t.setText("Toca el botón verde en tu teléfono"); } }), 10, alto() - 86, 150, 76);
        String[] k = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "Borrar", "0", "Aceptar"};
        float a = (m - 40) / 3, b = (alto() - 46) / 4;
        final String[] n = {""};
        for (int i = 0; i < 12; i++) {
            final String d = k[i];
            poner(boton(d, d.equals("Aceptar") ? VERDE : Principal.NORMAL, d.length() > 1 ? 24 : 38, new Runnable() { @Override public void run() {
                if (d.equals("Borrar")) { if (!n[0].isEmpty()) n[0] = n[0].substring(0, n[0].length() - 1); }
                else if (d.equals("Aceptar")) { if (n[0].isEmpty()) return; pin = n[0]; esperaPin = false; f.removeViews(1, f.getChildCount() - 1); teclado(); return; }
                else if (n[0].length() < 8) n[0] += d;
                puntos.setText(n[0].replaceAll(".", "\u25cf "));
            } }), m + 10 + i % 3 * (a + 10), 8 + i / 3 * (b + 10), a, b);
        }
    }

    // ---------- Telefono ----------

    static String enNumeros(String nombre) {
        StringBuilder s = new StringBuilder();
        for (char c : Comandos.limpiar(nombre).toCharArray()) s.append(c == ' ' ? ' ' : c >= '0' && c <= '9' ? c : c == '\u00f1' ? '6' : c >= 'a' && c <= 'z' ? "22233344455566677778889999".charAt(c - 'a') : ' ');
        return s.toString();
    }
    static boolean queda(String enNumeros, String n) { return n.isEmpty() || (" " + enNumeros).contains(" " + n) || enNumeros.replace(" ", "").startsWith(n); }

    private void teclado() {
        float x = ancho() - 434;
        titulo = letra("Tus contactos", 22, TEXTO); titulo.setTypeface(Typeface.DEFAULT_BOLD); titulo.setGravity(Gravity.CENTER_VERTICAL);
        poner(titulo, 172, 8, x - 182, 50);
        ListView l = lista(ver, false);
        poner(l, 10, 66, x - 20, alto() - 76);
        vacio = letra("Cargando\u2026", 20, SUAVE); vacio.setGravity(Gravity.CENTER);
        poner(vacio, 20, 150, x - 40, 130);
        pantalla = letra("", 30, TEXTO); pantalla.setTypeface(Typeface.DEFAULT_BOLD); pantalla.setGravity(Gravity.CENTER); pantalla.setSingleLine(true); pantalla.setEllipsize(TextUtils.TruncateAt.START); pantalla.setBackground(p.fondo(0xFF0F1B33));
        poner(pantalla, x, 8, 330, 52);
        Button bo = boton("Borrar", Principal.NORMAL, 18, new Runnable() { @Override public void run() { if (elegido != null) { elegido = null; numero = ""; } else if (!numero.isEmpty()) numero = numero.substring(0, numero.length() - 1); pintarNumero(); } });
        bo.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { elegido = null; numero = ""; pintarNumero(); return true; } });
        poner(bo, x + 338, 8, 86, 52);
        String[] n = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"}, s = {"", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ", "", "+", ""};
        float a = (alto() - 68 - 92 - 24) / 4;
        for (int i = 0; i < 12; i++) {
            final String d = n[i];
            Button b = boton("", Principal.NORMAL, 28, new Runnable() { @Override public void run() { elegido = null; if (numero.length() < 20) numero += d; pintarNumero(); } });
            android.text.SpannableString t = new android.text.SpannableString(d + (s[i].isEmpty() ? "" : "  " + s[i]));
            if (t.length() > 1) { t.setSpan(new android.text.style.RelativeSizeSpan(.5f), 1, t.length(), 0); t.setSpan(new android.text.style.ForegroundColorSpan(SUAVE), 1, t.length(), 0); }
            b.setText(t);
            if (d.equals("0")) b.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { elegido = null; if (numero.isEmpty()) numero = "+"; pintarNumero(); return true; } });
            poner(b, x + i % 3 * 144, 68 + i / 3 * (a + 8), 136, a);
        }
        llamar = boton("Llamar", VERDE, 28, new Runnable() { @Override public void run() { llamar(); } });
        poner(llamar, x, alto() - 86, 280, 76);
        poner(boton("911", ROJO, 26, new Runnable() { @Override public void run() { mandar("marcar", "n", "911"); titulo.setText("Toca el bot\u00f3n verde en tu tel\u00e9fono"); } }), x + 288, alto() - 86, 136, 76);
        pedirAgenda();
    }

    private void llamar() {
        if (e.llamada == 1) Principal.privado(e, "contesta");
        else if (e.llamada == 2) Principal.privado(e, "colgar");
        else if (elegido != null) try { e.privado(new JSONObject().put("a", "llamar").put("i", Integer.parseInt(elegido[2])).put("n", elegido[0]).put("pin", pin), null); } catch (JSONException x) { /* no pasa */ }
        else if (numero.length() >= 3) mandar("marcar", "n", numero);
        else titulo.setText("Elige un contacto o marca un n\u00famero");
    }
    private void mandar(String a, String k, Object v) { try { e.privado(new JSONObject().put("a", a).put(k, v).put("pin", pin), null); } catch (JSONException x) { /* no pasa */ } }

    private void pintarNumero() {
        pantalla.setText(elegido != null ? elegido[0] : numero);
        String n = elegido != null ? "" : numero;
        if (elegido == null) {
            ver.clear();
            for (String[] c : todos) if (queda(c[3], n)) ver.add(c);
            vacio.setVisibility(ver.isEmpty() ? View.VISIBLE : View.GONE);
            if (ver.isEmpty()) vacio.setText("Ning\u00fan contacto con esas letras");
        }
        lista.notifyDataSetChanged();
    }

    private void pedirAgenda() {
        pedida = SystemClock.elapsedRealtime();
        try { e.privado(new JSONObject().put("a", "agenda").put("pin", pin), new Enlazado.Respuesta() { @Override public void llego(JSONObject j) {
            if (j == null) { vacio.setText("No pude traer tus contactos.\nSigo intentando."); return; }
            if (j.optBoolean("pin")) { if (!esperaPin) { f.removeViews(1, f.getChildCount() - 1); pedirPin(); } return; }
            JSONArray l = j.optJSONArray("l");
            todos.clear();
            for (int i = 0; l != null && i < l.length(); i++) { JSONArray c = l.optJSONArray(i); todos.add(new String[]{c.optString(0), c.optString(2, c.optString(1)), String.valueOf(i), enNumeros(c.optString(0))}); }
            pintarNumero();
            if (todos.isEmpty()) vacio.setText(j.optBoolean("permiso") ? "Tu tel\u00e9fono no tiene contactos" : "En tu tel\u00e9fono abre Alexia y toca\n\u201cPermitir llamadas y contactos\u201d");
        } }); } catch (JSONException x) { /* no pasa */ }
    }

    // ---------- WhatsApp ----------

    private void cartas() {
        titulo = letra("WhatsApp", 22, TEXTO); titulo.setTypeface(Typeface.DEFAULT_BOLD); titulo.setGravity(Gravity.CENTER_VERTICAL);
        poner(titulo, 172, 8, 220, 50);
        float x = 400, w = ancho() - x - 10;
        poner(lista(ver, true), 10, 66, x - 20, alto() - 76);
        vacio = letra("Cargando\u2026", 20, SUAVE); vacio.setGravity(Gravity.CENTER);
        poner(vacio, 20, 150, x - 40, 200);
        grande = letra("", 28, TEXTO);
        ScrollView s = new ScrollView(p); s.setBackground(p.fondo(0xFF0F1B33)); s.setPadding(Math.round(14 * u), Math.round(8 * u), Math.round(14 * u), Math.round(8 * u)); s.addView(grande);
        poner(s, x, 8, w, alto() - 100);
        float a = (w - 24) / 4;
        b1 = boton("", VERDE, 21, new Runnable() { @Override public void run() { if (escribiendo) Principal.privado(e, "listo"); else if (abierto >= 0) mandar("contestar", "id", abierto); pronto(); } });
        b2 = boton("", Principal.NORMAL, 21, new Runnable() { @Override public void run() { if (escribiendo) Principal.privado(e, "agregar"); else if (abierto >= 0) mandar("leer", "id", abierto); pronto(); } });
        b3 = boton("", Principal.NORMAL, 21, new Runnable() { @Override public void run() { if (escribiendo) Principal.privado(e, "cambiar"); else { Principal.privado(e, "borrar"); abierto = -1; } pronto(); } });
        b4 = boton("Cancelar", ROJO, 21, new Runnable() { @Override public void run() { if (escribiendo) Principal.privado(e, "cancelar"); else e.orden("cancelar"); pronto(); } });
        Button[] b = {b1, b2, b3, b4};
        for (int i = 0; i < 4; i++) poner(b[i], x + i * (a + 8), alto() - 82, a, 72);
        pintarCarta("", "", false);
        pedirCartas();
    }
    private void pronto() { pedida = 0; }
    private void pintarCarta(String para, String t, boolean dictar) {
        poner(b1, escribiendo ? "Listo" : "Contestar"); poner(b2, escribiendo ? "Agregar" : "Leer"); poner(b3, escribiendo ? "Cambiar" : "Borrar todos");
        if (escribiendo) { poner(grande, "Para " + para + ":\n" + (t.isEmpty() ? dictar ? "Dime el mensaje\u2026" : "" : t)); return; }
        for (int i = 0; i < cartas.length(); i++) { JSONObject c = cartas.optJSONObject(i); if (c.optInt("id") == abierto) { poner(grande, c.optString("de") + ":\n" + c.optString("texto")); return; } }
        poner(grande, cartas.length() == 0 ? "" : "Toca un mensaje");
    }
    private static void poner(TextView v, String s) { if (!s.contentEquals(v.getText())) v.setText(s); }

    private void pedirCartas() {
        if (pidiendo) return;
        pidiendo = true;
        pedida = SystemClock.elapsedRealtime();
        try { e.privado(new JSONObject().put("a", "mensajes"), new Enlazado.Respuesta() { @Override public void llego(JSONObject j) {
            pidiendo = false;
            if (j == null) { if (cartas.length() == 0) vacio.setText("No pude traer los mensajes.\nSigo intentando."); return; }
            JSONArray l = j.optJSONArray("l");
            if (l != null && !l.toString().equals(cartas.toString())) {
                cartas = l;
                ver.clear();
                for (int i = 0; i < l.length(); i++) { JSONObject c = l.optJSONObject(i); ver.add(new String[]{c.optString("de"), c.optString("texto").replace('\n', ' '), c.optString("id"), ""}); }
                lista.notifyDataSetChanged();
                if (l.length() > 0 && abierto < 0) abierto = l.optJSONObject(0).optInt("id");
            }
            vacio.setVisibility(ver.isEmpty() ? View.VISIBLE : View.GONE);
            poner(vacio, j.optBoolean("complemento") ? "No hay mensajes nuevos" : "Para verlos, instala en tu tel\u00e9fono\nAlexia Mensajes");
            escribiendo = j.has("para");
            String t = j.optString("escrito"), dice = j.optString("dice");
            if (escribiendo && j.optInt("fase") == 0 && !dice.isEmpty()) t = (t + " " + dice).trim();
            pintarCarta(j.optString("para"), t, true);
        } }); } catch (JSONException x) { pidiendo = false; }
    }

    // ---------- Los dos ----------

    private ListView lista(final List<String[]> datos, final boolean dos) {
        ListView l = new ListView(p);
        l.setDivider(null); l.setDividerHeight(Math.round(6 * u)); l.setCacheColorHint(0);
        lista = new BaseAdapter() {
            @Override public int getCount() { return datos.size(); }
            @Override public Object getItem(int i) { return datos.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup g) {
                TextView t = (TextView) v;
                if (t == null) { t = letra("", 22, TEXTO); t.setMaxLines(dos ? 2 : 1); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER_VERTICAL); t.setPadding(Math.round(14 * u), 0, Math.round(10 * u), 0); t.setHeight(Math.round((dos ? 74 : 62) * u)); }
                String[] c = datos.get(i);
                boolean ya = dos ? c[2].equals(String.valueOf(abierto)) : c == elegido;
                android.text.SpannableString s = new android.text.SpannableString(c[0] + (dos ? "\n" : "   ") + c[1]);
                s.setSpan(new android.text.style.ForegroundColorSpan(SUAVE), c[0].length(), s.length(), 0);
                s.setSpan(new android.text.style.RelativeSizeSpan(.75f), c[0].length(), s.length(), 0);
                t.setText(s);
                if (t.getTag() == null || (Boolean) t.getTag() != ya) { t.setTag(ya); android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable(); d.setColor(ya ? 0xFF1F5FA8 : Principal.NORMAL); d.setCornerRadius(12 * u); t.setBackground(d); }
                return t;
            }
        };
        l.setAdapter(lista);
        l.setOnItemClickListener(new AdapterView.OnItemClickListener() { @Override public void onItemClick(AdapterView<?> a, View v, int i, long id) {
            if (i >= datos.size()) return;
            if (dos) { abierto = Integer.parseInt(datos.get(i)[2]); lista.notifyDataSetChanged(); if (!escribiendo) pintarCarta("", "", false); }
            else { elegido = datos.get(i); titulo.setText("Toca Llamar"); pintarNumero(); }
        } });
        return l;
    }

    /** La llama la pantalla 3 veces por segundo mientras esto esta abierto. */
    void vuelta() {
        long ahora = SystemClock.elapsedRealtime();
        if (mensajes) { if (ahora - pedida > (escribiendo ? 900 : 2500)) pedirCartas(); return; }
        if (esperaPin) return;
        if (todos.isEmpty() && ahora - pedida > 6000) pedirAgenda();
        if (e.llamada != llamadaAntes) { llamadaAntes = e.llamada; llamar.setText(e.llamada == 1 ? "Contestar" : e.llamada == 2 ? "Colgar" : "Llamar"); llamar.setBackground(p.fondo(e.llamada == 2 ? ROJO : VERDE)); if (e.llamada == 2) titulo.setText("En llamada"); else titulo.setText("Tus contactos"); }
    }
}
