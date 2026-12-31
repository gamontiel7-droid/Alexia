package com.axel.alexia;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/** Diseñar al asistente platicando: se le dice la idea, lo va cambiando y pregunta que ajustar. */
public final class Disenar extends Piezas {
    static volatile Disenar actual;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Orbe orbe;
    private TextView dice;
    private EditText campo;
    private LinearLayout filaMios;
    private String traje = "";
    private final List<String> antes = new ArrayList<String>();
    private String platica = "";
    private boolean pensando;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout l = columna();
        l.setBackgroundColor(FONDO);
        l.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(dp(14), i.getSystemWindowInsetTop() + dp(4), dp(14), i.getSystemWindowInsetBottom() + dp(8)); return i; } });
        setContentView(l);
        orbe = new Orbe(this, true);
        orbe.siempre = true;
        orbe.setContentDescription("Así se ve tu asistente");
        android.widget.FrameLayout marco = new android.widget.FrameLayout(this);
        marco.addView(orbe, new android.widget.FrameLayout.LayoutParams(-1, -1));
        Button im = boton("Crea uno", new Runnable() { @Override public void run() { elegirImagen(); } });
        im.setTextSize(16); im.setMinWidth(0); im.setMinimumWidth(0); im.setPadding(dp(14), 0, dp(14), 0); im.setContentDescription("Crear desde una foto, un dibujo o por voz");
        marco.addView(im, new android.widget.FrameLayout.LayoutParams(-2, dp(50), Gravity.TOP | Gravity.RIGHT));
        l.addView(marco, new LinearLayout.LayoutParams(-1, 0, 1.15f));
        ScrollView s = new ScrollView(this);
        LinearLayout c = columna();
        s.addView(c);
        l.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout tres = new LinearLayout(this);
        tabSerio = boton("Serio", new Runnable() { @Override public void run() { categoria("serio"); } });
        tabCari = boton("Caricatura", new Runnable() { @Override public void run() { categoria("caricatura"); } });
        tres.addView(tabSerio, peso());
        tres.addView(tabCari, peso());
        c.addView(tres, alto());
        dice = texto("Elige uno, o crea el tuyo diciendo cómo lo quieres. Lo voy cambiando con cada indicación. Cuando te guste, di: “ese”.", 18, TEXTO);
        dice.setGravity(Gravity.CENTER);
        c.addView(dice);
        LinearLayout bs = new LinearLayout(this);
        String[][] m = {{"Baila cumbia", "cumbia"}, {"Salsa", "salsa"}, {"Reggaetón", "reggaeton"}, {"Pop", "pop"}, {"Balada", "balada"}, {"Rock", "rock"}, {"Banda", "banda"}, {"Bachata", "bachata"}, {"Electrónica", "electronica"}, {"Hip hop", "hiphop"}, {"Jazz", "jazz"}, {"Escucha", "1"}, {"Busca", "2"}, {"Habla", "3"}, {"Duerme", "4"}, {"DJ", "dj"}, {"Traduce", "traduce"}, {"Maneja", "maneja"}, {"Quieto", ""}};
        for (final String[] x : m) bs.addView(chico(x[0], new Runnable() { @Override public void run() { boolean n = x[1].matches("\\d"); orbe.modo(n ? Integer.parseInt(x[1]) : 0); orbe.bailaMuestra = n ? "" : x[1]; } }));
        c.addView(rueda(bs), alto());
        filaMios = new LinearLayout(this);
        c.addView(rueda(filaMios), alto());
        LinearLayout f = new LinearLayout(this);
        f.addView(boton("Ponerlo", new Runnable() { @Override public void run() { poner(); } }), peso());
        f.addView(boton("Deshacer", new Runnable() { @Override public void run() { deshacer(); } }), peso());
        c.addView(f, alto());
        comic = boton("", new Runnable() { @Override public void run() { if (traje.isEmpty()) { aviso("Elige primero un personaje"); return; } cambiar(Traje.estilo(traje, !Traje.caricatura(traje)), true); dice.setText(Traje.caricatura(traje) ? "Estilo caricatura: tinta y rayones hechos a mano." : "Estilo suave."); } });
        c.addView(comic, alto());
        c.addView(boton("Cambiarle el nombre", new Runnable() { @Override public void run() { nombrar(); } }), alto());
        LinearLayout e = new LinearLayout(this);
        e.setGravity(Gravity.CENTER_VERTICAL);
        campo = campo("Escribe tu idea");
        campo.setImeOptions(EditorInfo.IME_ACTION_SEND);
        campo.setOnEditorActionListener(new TextView.OnEditorActionListener() { @Override public boolean onEditorAction(TextView v, int a, KeyEvent k) { enviar(); return true; } });
        e.addView(campo, new LinearLayout.LayoutParams(0, -2, 1));
        e.addView(chico("Enviar", new Runnable() { @Override public void run() { enviar(); } }));
        e.addView(chico("Hablar", new Runnable() { @Override public void run() { if (Voz.actual == null || Voz.actual.fingida) aviso("Primero enciende a Alexia"); else Voz.actual.activar(); } }));
        l.addView(e, alto());
        String t = de(this);
        cambiar(t, false);
        boolean ser = t.isEmpty();
        for (String x : Traje.SERIOS) if (x.equals(t)) ser = true;
        categoria(ser ? "serio" : "caricatura");
    }
    private Button comic, tabSerio, tabCari;
    private String categoria = "caricatura"; // "serio" o "caricatura"
    private void categoria(String cat) {
        categoria = cat;
        boolean serio = cat.equals("serio");
        if (tabSerio != null) tabSerio.setAlpha(serio ? 1f : 0.45f);
        if (tabCari != null) tabCari.setAlpha(serio ? 0.45f : 1f);
        if (dice != null) dice.setText(serio ? "Personajes serios y de oficina. Elige uno, o toca “Crea uno”." : "Personajes tipo caricatura. Elige uno, o toca “Crea uno”.");
        pintarMios();
    }
    private void retrato() {
        try { startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(android.content.Intent.CATEGORY_OPENABLE), 61); }
        catch (RuntimeException e) { aviso("Tu teléfono no abrió las imágenes"); }
    }
    private void crearPorVoz() {
        boolean serio = categoria.equals("serio");
        cambiar(serio ? Traje.BASE_SERIO : Traje.BASE, true);
        platica = "";
        contesta(serio ? "Vamos a crear tu avatar serio. ¿Cómo te lo imaginas? Dime la forma, los colores, si lleva traje o lentes." : "Vamos a crearlo. ¿Cómo te lo imaginas?", Voz.actual != null && !Voz.actual.fingida, true);
    }

    // ---------- Desde una foto o un dibujo ----------
    /** Lo que deja la pantalla de dibujar: una imagen para convertir, o el personaje ya hecho. */
    static byte[] imagen; static boolean esDibujo; static String hecho = "";
    private void elegirImagen() {
        if (pensando) { aviso("Espera a que termine este"); return; }
        new android.app.AlertDialog.Builder(this).setTitle("Crea uno").setItems(new String[]{"Elegir de la galería", "Tomar una foto", "Dibujarlo", "Crea tu avatar por voz"}, new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int k) {
            if (k == 3) { crearPorVoz(); return; }
            if (k == 2) { startActivity(new android.content.Intent(Disenar.this, Dibujar.class)); return; }
            if (k == 0) try { startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(android.content.Intent.CATEGORY_OPENABLE), 51); } catch (RuntimeException e) { aviso("Tu teléfono no abrió las imágenes"); }
            else if (checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 52);
            else tomarFoto();
        } }).show();
    }
    private void tomarFoto() {
        android.content.Intent i = new android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT, Paquete.FOTO).addFlags(android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION | android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(android.content.ClipData.newRawUri("", Paquete.FOTO));
        try { Paquete.foto(this).delete(); startActivityForResult(i, 53); } catch (RuntimeException e) { aviso("Tu teléfono no abrió la cámara"); }
    }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { super.onRequestPermissionsResult(c, p, r); if (c == 52) { if (r.length > 0 && r[0] == 0) tomarFoto(); else aviso("Sin ese permiso no puedo tomar la foto. Puedes elegirla de la galería."); } }
    @Override protected void onActivityResult(int c, int r, android.content.Intent d) {
        super.onActivityResult(c, r, d);
        if (r == RESULT_OK && c == 61) { // retrato: la imagen se usa tal cual, no se vectoriza
            final android.net.Uri ur = d == null ? null : d.getData();
            if (ur == null) return;
            dice.setText("Guardando el retrato…");
            new Thread(new Runnable() { @Override public void run() {
                boolean ok = false;
                try { byte[] j = leer(ur); java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(getFilesDir(), "retrato.jpg")); try { o.write(j); } finally { o.close(); } ok = true; } catch (Throwable e) { /* se avisa */ }
                final boolean k = ok;
                h.post(new Runnable() { @Override public void run() { if (isDestroyed()) return; if (!k) { dice.setText("No pude usar esa imagen. Prueba con otra."); return; } Muneco.retratoImg = null; cambiar(Traje.RETRATO, true); dice.setText("Listo, ese retrato. Si te gusta, toca Ponerlo."); } });
            } }, "retrato").start();
            return;
        }
        if (r != RESULT_OK || c != 51 && c != 53) return;
        final android.net.Uri u = c == 53 ? Paquete.FOTO : d == null ? null : d.getData();
        if (u == null) return;
        dice.setText("Leyendo la imagen…");
        new Thread(new Runnable() { @Override public void run() {
            byte[] j = null;
            try { j = leer(u); } catch (Exception e) { /* se avisa */ } catch (OutOfMemoryError e) { /* se avisa */ }
            if (u.equals(Paquete.FOTO)) Paquete.foto(Disenar.this).delete(); // la foto no se queda guardada
            final byte[] z = j;
            h.post(new Runnable() { @Override public void run() { if (isDestroyed()) return; if (z == null) { dice.setText("No pude leer esa imagen. Prueba con otra."); return; } convertir(z, false); } });
        } }, "imagen").start();
    }
    private byte[] leer(android.net.Uri u) throws Exception {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options(); o.inJustDecodeBounds = true;
        java.io.InputStream a = getContentResolver().openInputStream(u); try { android.graphics.BitmapFactory.decodeStream(a, null, o); } finally { a.close(); }
        o.inJustDecodeBounds = false; o.inSampleSize = 1; while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 1600) o.inSampleSize *= 2;
        android.graphics.Bitmap b; a = getContentResolver().openInputStream(u); try { b = android.graphics.BitmapFactory.decodeStream(a, null, o); } finally { a.close(); }
        if (b == null) throw new java.io.IOException("imagen");
        int g = 0; a = getContentResolver().openInputStream(u); try { int k = new android.media.ExifInterface(a).getAttributeInt("Orientation", 1); g = k == 6 ? 90 : k == 3 ? 180 : k == 8 ? 270 : 0; } catch (Exception e) { /* sin giro */ } finally { a.close(); }
        if (g != 0) { android.graphics.Matrix m = new android.graphics.Matrix(); m.postRotate(g); b = android.graphics.Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); }
        return jpeg(b);
    }
    static byte[] jpeg(android.graphics.Bitmap b) {
        float k = Math.min(1, 900f / Math.max(b.getWidth(), b.getHeight()));
        if (k < 1) b = android.graphics.Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, o); return o.toByteArray();
    }
    private void convertir(final byte[] j, boolean dibujo) {
        final boolean serio = categoria.equals("serio");
        final String llave = Datos.p(this).getString("gemini", ""), pide = Traje.pideImagen(dibujo, serio), de = traje;
        if (llave.length() < 11) { dice.setText("Para leer la imagen, guarda tu llave de Gemini en los ajustes." + (dibujo ? " Mientras, puedes usar tu dibujo tal cual." : "")); return; }
        if (!Voz.conRed(this)) { dice.setText("Para leer la imagen necesito internet." + (dibujo ? " Mientras, puedes usar tu dibujo tal cual." : "")); return; }
        pensando = true; platica = "";
        dice.setText(serio ? "Estoy creando tu personaje serio. Tarda unos segundos…" : "Estoy haciendo la caricatura. Tarda unos segundos…");
        orbe.modo(2);
        new Thread(new Runnable() { @Override public void run() {
            final String[] r = Gemini.suelto(llave, pide, "image/jpeg", j, true, 45000), x = Traje.respuesta(r[0]);
            h.post(new Runnable() { @Override public void run() {
                pensando = false; orbe.modo(0);
                if (isDestroyed()) return;
                if (x[1].isEmpty() || !traje.equals(de)) { dice.setText(x[1].isEmpty() ? r[1].isEmpty() ? "No pude sacar un personaje de esa imagen. Prueba con otra donde se vea bien la cara." : r[1] : "Listo, pero ya habías cambiado de personaje. Vuelve a elegir la imagen."); return; }
                cambiar(serio ? x[1] : Traje.estilo(x[1], true), true);
                platica = " Salió de una imagen. Tú: " + x[0];
                contesta(x[0].isEmpty() ? "¿Nos quedamos con ese, o qué le cambio?" : Trato.decente(x[0]), false, true);
            } });
        } }, "imagen").start();
    }
    private LinearLayout.LayoutParams peso() { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.rightMargin = dp(6); return p; }
    private Button chico(String t, Runnable r) { Button b = boton(t, r); b.setTextSize(16); b.setMinWidth(0); b.setMinimumWidth(0); b.setPadding(dp(14), 0, dp(14), 0); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(52)); p.rightMargin = dp(8); b.setLayoutParams(p); return b; }
    private HorizontalScrollView rueda(LinearLayout x) { HorizontalScrollView v = new HorizontalScrollView(this); v.setHorizontalScrollBarEnabled(false); v.addView(x); return v; }

    // ---------- Guardar ----------
    /** El que se usa; Gomi si nunca se ha elegido; vacio si prefiere el circulo. */
    static String de(android.content.Context c) { return Datos.p(c).getString("traje", Traje.GOMI); }
    static void usar(android.content.Context c, String t) { if (!t.isEmpty()) Datos.p(c).edit().putString("traje_ultimo", t).apply(); Datos.p(c).edit().putString("traje", t).apply(); Orbe.ponerTraje(t); }
    static void animar(android.content.Context c, boolean si) { Datos.p(c).edit().putBoolean("animar", si).apply(); Orbe.animar = si; }
    static String ultimo(android.content.Context c) { return Datos.p(c).getString("traje_ultimo", Traje.GOMI); }
    private List<String> mios() { List<String> l = new ArrayList<String>(); try { JSONArray a = new JSONArray(Datos.p(this).getString("trajes", "[]")); for (int i = 0; i < a.length(); i++) l.add(a.getString(i)); } catch (Exception e) { /* ninguno */ } return l; }
    private void guardar(List<String> l) { JSONArray a = new JSONArray(); for (String x : l) a.put(x); Datos.p(this).edit().putString("trajes", a.toString()).apply(); }
    private void pintarMios() {
        filaMios.removeAllViews();
        boolean serio = categoria.equals("serio");
        if (serio) {
            filaMios.addView(chico("Círculo", new Runnable() { @Override public void run() { cambiar("", true); dice.setText("El círculo que respira. Si te gusta, toca Ponerlo."); } }));
            filaMios.addView(chico("📷 Retrato", new Runnable() { @Override public void run() { retrato(); } }));
        }
        final List<String> l = mios();
        for (final String x : l) { Button b = chico("★ " + Traje.nombreDe(x), new Runnable() { @Override public void run() { cambiar(x, true); } });
            b.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { new android.app.AlertDialog.Builder(Disenar.this).setTitle("¿Borrar a " + Traje.nombreDe(x) + "?").setPositiveButton("Borrar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { List<String> k = mios(); k.remove(x); guardar(k); pintarMios(); } }).setNegativeButton("No", null).show(); return true; } }); filaMios.addView(b); }
        for (final String x : (serio ? Traje.SERIOS : Traje.CARICATURAS)) filaMios.addView(chico(Traje.nombreDe(x), new Runnable() { @Override public void run() { cambiar(x, true); } }));
    }
    private void nombrar() {
        if (traje.isEmpty()) { aviso("El círculo no lleva nombre. Elige o crea un personaje."); return; }
        final EditText n = campo("Nombre"); n.setText(Traje.nombreDe(traje)); n.setSelectAllOnFocus(true);
        new android.app.AlertDialog.Builder(this).setTitle("¿Cómo se llama?").setView(n).setPositiveButton("Guardar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { bautizar(n.getText().toString()); } }).setNegativeButton("Cancelar", null).show();
    }
    private void bautizar(String s) {
        final String x = s.replaceAll("[^\\p{L}\\p{N} ]", "").replaceAll("\\s+", " ").trim();
        try { cambiar(Traje.limpio(new org.json.JSONObject(traje).put("nombre", x).toString()), true); } catch (org.json.JSONException e) { return; }
        final String n = Traje.nombreDe(traje);
        poner();
        if (!n.equalsIgnoreCase(x) || x.length() < 3) { dice.setText("Le puse “" + n + "”."); return; }
        new android.app.AlertDialog.Builder(this).setTitle("Se llama " + n).setMessage("¿Quieres que también te conteste cuando digas “" + n + "”? Hay que decirlo 5 veces para que aprenda tu voz. Mientras, sigue contestando a “" + Datos.llamado(this) + "”.")
            .setPositiveButton("Sí, grabarlo", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { Pantalla.porNombrar = n; startActivity(new android.content.Intent(Disenar.this, Pantalla.class).addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); finish(); } }).setNegativeButton("Ahora no", null).show();
    }
    private void cambiar(String t, boolean apunta) { if (apunta) { antes.add(traje); if (antes.size() > 20) antes.remove(0); } traje = t; orbe.muestra = t; if (comic != null) comic.setText(Traje.caricatura(t) ? "Estilo caricatura: SÍ" : "Estilo caricatura: NO"); }
    private void deshacer() { if (antes.isEmpty()) { aviso("No hay nada que deshacer"); return; } cambiar(antes.remove(antes.size() - 1), false); }
    private void poner() {
        usar(this, traje);
        if (traje.isEmpty()) { aviso("Listo. Quedó el círculo, aquí y en el estéreo."); return; }
        boolean cajon = false; for (String x : Traje.CAJON) if (x.equals(traje)) cajon = true;
        if (!cajon) { List<String> l = mios(); l.remove(traje); String n = Traje.nombreDe(traje); if (!n.equals("Mi personaje")) for (int i = l.size() - 1; i >= 0; i--) if (Traje.nombreDe(l.get(i)).equals(n)) l.remove(i); l.add(0, traje); while (l.size() > 12) l.remove(l.size() - 1); guardar(l); pintarMios(); }
        aviso("Listo. Ya es tu asistente aquí y en el estéreo.");
    }

    // ---------- Platicar el diseño ----------
    private void enviar() { String t = campo.getText().toString().trim(); if (t.isEmpty()) return; campo.setText(""); oir(t, false); }
    /** Lo dicho en voz alta o escrito mientras se ve esta pantalla. */
    void oir(final String t, final boolean hablado) {
        String k = Comandos.limpiar(t);
        if (k.matches("(?:si )?(?:ponlo|ponla|guardalo|dejalo asi|asi esta bien|asi dejalo|ya quedo|me gusta asi|(?:ese|esa|este|esta|asi)(?: mero| merito| si)?(?: me gusta| nos lo quedamos| me lo quedo| nos quedamos con ese)?|nos lo quedamos|me lo quedo|(?:me quedo|nos quedamos) con (?:ese|este|esa|esta)|guarda ese|listo|perfecto)(?: asi| por favor| porfa)?")) { poner(); contesta("Listo, ya quedó como tu asistente.", hablado, false); return; }
        if (k.matches("(?:deshaz|deshacer|regresalo|regresa|como estaba|quita eso|no me gusto|no me gusta)(?: como estaba| eso| lo ultimo)?")) { deshacer(); contesta("Lo regresé como estaba. ¿Qué le cambiamos?", hablado, true); return; }
        java.util.regex.Matcher no = java.util.regex.Pattern.compile("(?iu)^(?:que se llame|se llama|se va a llamar|ll[aá]malo|ll[aá]mala|ponle (?:de nombre|el nombre de|el nombre)|su nombre es)\\s+(.{2,18})$").matcher(t.trim());
        if (no.matches() && !traje.isEmpty()) { bautizar(no.group(1)); if (hablado && Voz.actual != null) Voz.actual.callado(); return; }
        String[] o = Traje.orden(t);
        if (o != null && o[0].equals("baila")) { orbe.modo(0); orbe.bailaMuestra = o[1].isEmpty() ? "salsa" : o[1]; contesta("Mira cómo baila.", hablado, false); return; }
        if (pensando) return;
        final String llave = Datos.p(this).getString("gemini", ""), de = traje, pide = Traje.pide(traje.isEmpty() ? Traje.BASE : Traje.sinTrazos(traje), platica, t);
        if (llave.length() < 11 || !Voz.conRed(this)) { sencillo(t, hablado); return; }
        pensando = true;
        dice.setText("Lo estoy diseñando…");
        orbe.modo(2);
        new Thread(new Runnable() { @Override public void run() {
            final String[] r = Gemini.suelto(llave, pide, "", null, true, 20000), x = Traje.respuesta(r[0]);
            h.post(new Runnable() { @Override public void run() {
                pensando = false;
                orbe.modo(0);
                if (isDestroyed()) return;
                if (x[1].isEmpty()) { sencillo(t, hablado); return; }
                if (traje.equals(de)) { String nu = Traje.conTrazos(x[1], de); if (nu.isEmpty()) { sencillo(t, hablado); return; } cambiar(nu, true); }
                platica = (platica + " " + Yo.nombre + ": " + t + ". Tú: " + x[0]); if (platica.length() > 1400) platica = platica.substring(platica.length() - 1400);
                contesta(x[0].isEmpty() ? "¿Así te gusta, o le cambio algo?" : Trato.decente(x[0]), hablado, true);
            } });
        } }, "disena").start();
    }
    private void sencillo(String t, boolean hablado) {
        String n = Traje.ajuste(traje.isEmpty() ? Traje.BASE : traje, t);
        if (!n.isEmpty()) { cambiar(n, true); contesta("Listo. ¿Le cambio algo más, o nos quedamos con ese?", hablado, true); }
        else contesta(Traje.deOtros(t) ? "Ese personaje ya tiene dueño. Descríbeme cómo lo imaginas y te hago uno original con esa energía." : "No pude hacer ese cambio ahorita. Prueba algo como: ponle un sombrero rojo.", hablado, true);
    }
    private long pregunto = 0;
    boolean espera() { return pregunto > 0 && android.os.SystemClock.elapsedRealtime() - pregunto < 45000; }
    private void contesta(String s, boolean hablado, boolean espera) { pregunto = espera && hablado ? android.os.SystemClock.elapsedRealtime() : 0; dice.setText(s); if (hablado && Voz.actual != null) Voz.actual.decir(s, null, espera); }

    private final Runnable vida = new Runnable() { @Override public void run() {
        Voz v = Voz.actual;
        if (v != null && !pensando && v.modoOrbe() != 0) { orbe.modo(v.modoOrbe()); yaHablo = true; } else if (yaHablo && !pensando) { yaHablo = false; orbe.modo(0); }
        h.postDelayed(this, 300);
    } };
    private boolean yaHablo;
    @Override protected void onResume() { super.onResume(); actual = this; h.post(vida);
        if (!hecho.isEmpty()) { String s = Traje.limpio(hecho); hecho = ""; if (!s.isEmpty()) { cambiar(s, true); platica = ""; dice.setText("Tu dibujo ya cobró vida. Pruébalo con los bailes. Si te gusta, toca Ponerlo."); } }
        if (imagen != null) { byte[] j = imagen; imagen = null; convertir(j, esDibujo); } }
    @Override protected void onPause() { super.onPause(); if (actual == this) actual = null; h.removeCallbacks(vida); }
}
