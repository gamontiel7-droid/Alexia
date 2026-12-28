package com.axel.alexia;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Lo primero que ve un familiar: se registra, y despues deja a su asistente a su gusto. Tambien es "Mis datos" en los ajustes. */
public final class Registro extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout l;
    private boolean ocupado;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this); s.setBackgroundColor(FONDO); s.setFillViewport(true);
        l = columna(); l.setPadding(dp(20), dp(24), dp(20), dp(30)); s.addView(l);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(s);
        pintar();
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); pintar(); }
    private String codigo() { android.net.Uri u = getIntent() == null ? null : getIntent().getData(); String c = u == null || !u.isHierarchical() ? null : u.getQueryParameter("c"); return c != null && c.matches("[A-Z0-9]{10}") ? c : ""; }
    private void pintar() {
        l.removeAllViews();
        String r = Familia.rol(this);
        if (r.equals(Familia.DUENO)) { if (!codigo().isEmpty()) aviso("Este teléfono ya es tuyo. La invitación es para otro teléfono."); finish(); return; }
        if (r.equals(Familia.NUEVO)) alta(); else if (Familia.pendiente(this)) espera(); else gusto();
    }
    @Override protected void onResume() { super.onResume(); if (Familia.pendiente(this)) { h.removeCallbacks(revisarEspera); h.postDelayed(revisarEspera, 3000); } }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(revisarEspera); }
    private final Runnable revisarEspera = new Runnable() { @Override public void run() {
        if (isDestroyed() || !Familia.pendiente(Registro.this)) return;
        new Thread(new Runnable() { @Override public void run() { Familia.traer(Registro.this); h.post(new Runnable() { @Override public void run() { if (isDestroyed()) return; if (!Familia.pendiente(Registro.this)) pintar(); else h.postDelayed(revisarEspera, 10000); } }); } }, "familia").start();
    } };
    /** Ya se registró pero el dueño todavía no lo aprueba. */
    private void espera() {
        h.removeCallbacks(revisarEspera);
        grande("Casi listo, " + Yo.nombre);
        l.addView(texto("Tu registro ya se envió. Ahora falta que quien te invitó lo apruebe. En cuanto te apruebe, Alexia se activa sola en este teléfono.", 18, SUAVE));
        LinearLayout t = tarjeta(l, "Tu registro");
        t.addView(texto(Datos.p(this).getString("fam_nombre", "") + "\n" + Datos.p(this).getString("fam_correo", ""), 17, TEXTO));
        l.addView(boton("Ya me aprobaron, revisar", new Runnable() { @Override public void run() { aviso("Reviso…"); h.removeCallbacks(revisarEspera); h.post(revisarEspera); } }), alto());
        Button z = boton("Borrar mi registro", new Runnable() { @Override public void run() { new AlertDialog.Builder(Registro.this).setTitle("¿Borrar tu registro?").setMessage("Se borra tu nombre y tu correo del servidor. Para usar Alexia necesitarás otra invitación.").setNegativeButton("No", null).setPositiveButton("Borrar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface x, int w) { hacer(new Hace() { @Override public void es() throws Exception { Familia.pedir("POST", "/borrarme", Datos.p(Registro.this).getString("fam_llave", ""), null); Datos.p(Registro.this).edit().putString("fam_rol", Familia.NUEVO).remove("fam_llave").remove("fam_nombre").remove("fam_correo").remove("fam_aprobado").commit(); } }); } }).show(); } }); z.setTextSize(15); z.setAlpha(.7f); l.addView(z, alto());
        h.postDelayed(revisarEspera, 8000);
    }
    private TextView grande(String t) { TextView v = texto(t, 28, TEXTO); v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); l.addView(v); return v; }

    private void alta() {
        grande("Hola, soy Alexia");
        l.addView(texto("Tu asistente de voz. Regístrate para empezar.", 18, SUAVE));
        final EditText n = campo("Tu nombre"), co = campo("Tu correo"), c = campo("Código de tu invitación");
        n.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS); co.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS); c.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS); c.setText(codigo());
        l.addView(n, alto()); l.addView(co, alto()); l.addView(c, alto());
        l.addView(texto("Quien te invitó verá tu nombre, tu correo, qué funciones tienes activas, cuándo abriste la app por última vez y los mensajes que le escribas aquí. No ve tus pláticas, ubicación, contactos, fotos, notas ni música.", 16, SUAVE));
        l.addView(boton("Aceptar y registrarme", new Runnable() { @Override public void run() {
            final String a = n.getText().toString().trim(), b = co.getText().toString().trim(), d = c.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);
            if (a.length() < 2) { aviso("Escribe tu nombre"); return; }
            if (!b.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}")) { aviso("Revisa tu correo"); return; }
            if (!d.matches("[A-Z0-9]{10}")) { aviso("El código tiene 10 letras y números. Viene en tu invitación."); return; }
            hacer(new Hace() { @Override public void es() throws Exception { Familia.alta(Registro.this, d, a, b); } });
        } }), alto());
        Button y = boton("Esta app es mía: tengo código de dueño", new Runnable() { @Override public void run() {
            final EditText e = campo("Código de dueño"); e.setTextColor(0xFF111111); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            new AlertDialog.Builder(Registro.this).setTitle("Código de dueño").setView(e).setNegativeButton("Cancelar", null).setPositiveButton("Entrar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface x, int w) { final String k = e.getText().toString().trim(); hacer(new Hace() { @Override public void es() throws Exception { Familia.soyDueno(Registro.this, k); } }); } }).show();
        } }); y.setTextSize(15); y.setAlpha(.7f); l.addView(y, alto());
    }
    private interface Hace { void es() throws Exception; }
    private void hacer(final Hace q) {
        if (ocupado) return; ocupado = true; aviso("Un momento…");
        new Thread(new Runnable() { @Override public void run() {
            String m = null; try { q.es(); } catch (Exception e) { m = e instanceof Familia.Falla ? e.getMessage() : "No se pudo. Intenta otra vez."; }
            final String z = m; h.post(new Runnable() { @Override public void run() { ocupado = false; if (isDestroyed()) return; if (z != null) { aviso(z); return; } if (Familia.rol(Registro.this).equals(Familia.DUENO)) { startActivity(new Intent(Registro.this, Pantalla.class)); finish(); } else pintar(); } });
        } }, "familia").start();
    }

    /** Todo es opcional y se puede cambiar cuando quiera. */
    private void gusto() {
        grande("Hola, " + Yo.nombre);
        l.addView(texto("Déjame a tu gusto. Todo es opcional y lo puedes cambiar después en Ajustes, Mis datos.", 18, SUAVE));
        LinearLayout a = tarjeta(l, "Cómo te digo");
        a.addView(texto("Te digo “" + Yo.nombre + "”.", 17, TEXTO));
        a.addView(boton("Cambiar cómo me dice", new Runnable() { @Override public void run() { pregunta("¿Cómo quieres que te diga?", Yo.nombre, new Dicho() { @Override public void es(String t) { Familia.llamarme(Registro.this, t); pintar(); } }); } }), alto());
        LinearLayout b = tarjeta(l, "Tu asistente");
        b.addView(texto("Contesta cuando dices “" + Datos.llamado(this) + "”.", 17, TEXTO));
        b.addView(boton("Cambiar el nombre con el que la llamo", new Runnable() { @Override public void run() { pregunta("¿Qué nombre le pones? Luego lo dices 5 veces para que lo aprenda.", "", new Dicho() { @Override public void es(String t) { if (t.length() < 3) { aviso("Usa 3 letras o más"); return; } Pantalla.porNombrar = t; ir(new Intent(Registro.this, Pantalla.class)); } }); } }), alto());
        if (Familia.tiene(this, "avatar")) b.addView(boton("Elegir su personaje", new Runnable() { @Override public void run() { ir(new Intent(Registro.this, Disenar.class)); } }), alto());
        b.addView(interruptor("Botón flotante encima de otras apps", "flotante", false));
        if (Familia.tiene(this, "musica")) {
            LinearLayout m = tarjeta(l, "Tu música");
            m.addView(texto("Ahora: " + MusicaApp.nombre(this) + ". Con Spotify Premium la manejo completa. Con las demás busco la canción y uso pausa y siguiente.", 17, TEXTO));
            m.addView(boton("Elegir mi app de música", new Runnable() { @Override public void run() { musica(); } }), alto());
        }
        LinearLayout c = tarjeta(l, "Qué apps puedo abrir");
        c.addView(texto("Solo abro las que tú permitas. Si pides otra, te pregunto primero.", 17, SUAVE));
        String[][] ap = {{Voz.SPOTIFY, "Spotify"}, {Voz.WAZE, "Waze"}, {Mapas.MAPS, "Google Maps"}, {Voz.YOUTUBE, "YouTube"}, {"com.whatsapp", "WhatsApp"}};
        for (final String[] x : ap) if (MusicaApp.hay(this, x[0])) c.addView(interruptor("Abrir " + x[1], "abre_" + x[0], false));
        if (Familia.tiene(this, "buscar")) {
            LinearLayout g = tarjeta(l, "Chat inteligente");
            boolean ya = !Datos.p(this).getString("gemini", "").isEmpty();
            g.addView(texto(ya ? "Ya tienes tu llave guardada. Alexia puede platicar y contestarte dudas." : "Para que Alexia conteste preguntas y platique contigo (no solo música y mapas), necesita una llave gratis de Google, que es tuya. Se saca en un minuto y no piden tarjeta.", 17, TEXTO));
            g.addView(texto("1) Toca “Conseguir mi llave”.\n2) Entra con tu correo de Google.\n3) Toca “Crear clave” (Create API key) y cópiala.\n4) Regresa aquí, pégala abajo y toca Guardar.", 16, SUAVE));
            final EditText gk = campo(ya ? "Llave guardada. Pega otra para cambiarla" : "Pega aquí tu llave de Gemini");
            gk.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD); g.addView(gk);
            g.addView(boton("Conseguir mi llave", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://aistudio.google.com/apikey"))); } }), alto());
            g.addView(boton("Guardar llave", new Runnable() { @Override public void run() { String x = gk.getText().toString().trim(); if (x.length() < 20) { aviso("Esa no parece la llave. Cópiala completa."); return; } Datos.p(Registro.this).edit().putString("gemini", x).apply(); gk.setText(""); aviso("Listo, ya puede platicar contigo"); pintar(); } }), alto());
        }
        LinearLayout d = tarjeta(l, "Pedir algo");
        d.addView(texto("¿Qué te gustaría que hiciera? Dilo o escríbelo y le llega a quien te invitó.", 17, SUAVE));
        d.addView(boton("Escribir o dictar", new Runnable() { @Override public void run() { ir(new Intent(Registro.this, Pedir.class)); } }), alto());
        LinearLayout t = tarjeta(l, "Mi registro");
        t.addView(texto(Datos.p(this).getString("fam_nombre", "") + "\n" + Datos.p(this).getString("fam_correo", ""), 17, TEXTO));
        t.addView(boton("Corregir mi correo", new Runnable() { @Override public void run() { pregunta("Tu correo", Datos.p(Registro.this).getString("fam_correo", ""), new Dicho() { @Override public void es(final String q) { hacer(new Hace() { @Override public void es() throws Exception { org.json.JSONObject j = Familia.pedir("POST", "/mio", Datos.p(Registro.this).getString("fam_llave", ""), new org.json.JSONObject().put("correo", q)); Datos.p(Registro.this).edit().putString("fam_correo", j.optString("correo")).commit(); } }); } }); } }), alto());
        t.addView(boton("Borrar mi registro", new Runnable() { @Override public void run() { new AlertDialog.Builder(Registro.this).setTitle("¿Borrar tu registro?").setMessage("Se borran tu nombre, tu correo y tus mensajes del servidor. Para volver a usar Alexia necesitarás otra invitación.").setNegativeButton("No", null).setPositiveButton("Borrar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface x, int w) { hacer(new Hace() { @Override public void es() throws Exception { Familia.pedir("POST", "/borrarme", Datos.p(Registro.this).getString("fam_llave", ""), null); Datos.p(Registro.this).edit().putString("fam_rol", Familia.NUEVO).remove("fam_llave").remove("fam_nombre").remove("fam_correo").commit(); } }); } }).show(); } }), alto());
        Button z = boton("Empezar", new Runnable() { @Override public void run() { startActivity(new Intent(Registro.this, Pantalla.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); finish(); } }); z.setTextSize(22); l.addView(z, alto());
    }
    private interface Dicho { void es(String t); }
    private void pregunta(String t, String v, final Dicho d) {
        final EditText e = campo(""); e.setTextColor(0xFF111111); e.setText(v);
        new AlertDialog.Builder(this).setTitle(t).setView(e).setNegativeButton("Cancelar", null).setPositiveButton("Guardar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface x, int w) { String s = e.getText().toString().trim(); if (!s.isEmpty()) d.es(s); } }).show();
    }
    private void musica() { elegirMusica(this, new Runnable() { @Override public void run() { pintar(); } }); }
    /** Las conocidas, diciendo cuales faltan por descargar, y cualquier otra que ya tenga. */
    static void elegirMusica(final Piezas p, final Runnable listo) {
        final String[] n = new String[MusicaApp.TODAS.length + 1];
        for (int i = 0; i < MusicaApp.TODAS.length; i++) n[i] = MusicaApp.TODAS[i][1] + (MusicaApp.hay(p, MusicaApp.TODAS[i][0]) ? "" : "  ·  descargar");
        n[n.length - 1] = "Otra que ya tengo…";
        new AlertDialog.Builder(p).setTitle("¿Con cuál oyes música?").setItems(n, new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int k) {
            if (k < MusicaApp.TODAS.length) { usar(p, MusicaApp.TODAS[k][0], MusicaApp.TODAS[k][1], listo); return; }
            final android.content.pm.PackageManager m = p.getPackageManager(); final java.util.List<android.content.pm.ResolveInfo> l = m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
            java.util.Collections.sort(l, new java.util.Comparator<android.content.pm.ResolveInfo>() { @Override public int compare(android.content.pm.ResolveInfo a, android.content.pm.ResolveInfo b) { return String.valueOf(a.loadLabel(m)).compareToIgnoreCase(String.valueOf(b.loadLabel(m))); } });
            String[] q = new String[l.size()]; for (int i = 0; i < q.length; i++) q[i] = String.valueOf(l.get(i).loadLabel(m));
            final String[] z = q; new AlertDialog.Builder(p).setTitle("Elige tu app de música").setItems(q, new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface e, int w) { usar(p, l.get(w).activityInfo.packageName, z[w], listo); } }).show();
        } }).show();
    }
    private static void usar(Piezas p, String paquete, String nombre, Runnable listo) {
        Datos.p(p).edit().putString("musica_app", paquete).putString("musica_app_nombre", nombre).apply(); Familia.dejar(p, paquete, true);
        if (!MusicaApp.hay(p, paquete)) { p.aviso("Descárgala, entra a tu cuenta y regresa"); p.ir(MusicaApp.tienda(paquete)); } else p.aviso("Listo: " + nombre);
        listo.run();
    }
}
