package com.axel.alexia;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/** La pantalla del telefono: el mismo circulo y fondo del estereo, con lo minimo a la vista. */
final class Inicio extends FrameLayout {
    private static final int VIDRIO = 0xBD16284E, TEXTO = 0xFFEEF4FF, SUAVE = 0xFFB6C5DE, MORADO = 0xFF6C3BD1, AMBAR = 0xFFFFB703;
    /** Teclado: las teclas van al reves para que queden vacias. */
    private static final float[][] TECLADO = {{3, 11, 45, 11, 45, 38, 3, 38}, {8, 16, 8, 21, 13, 21, 13, 16}, {17, 16, 17, 21, 22, 21, 22, 16}, {26, 16, 26, 21, 31, 21, 31, 16}, {35, 16, 35, 21, 40, 21, 40, 16},
            {8, 24, 8, 29, 13, 29, 13, 24}, {17, 24, 17, 29, 22, 29, 22, 24}, {26, 24, 26, 29, 31, 29, 31, 24}, {35, 24, 35, 29, 40, 29, 40, 24}, {14, 32, 14, 35, 34, 35, 34, 32}};
    /** Camara con el lente vacio, y dos globos de dialogo. */
    private static final float[][] LUPA = lupa();
    /** Un aro y su mango. */
    private static final float[][] NOTA = nota();
    private static float[][] nota() {
        int n = 20; float[] cab = new float[(n + 1) * 2];
        for (int i = 0; i <= n; i++) { double a = Math.PI * 2 * i / n; cab[i * 2] = (float) (15 + 8 * Math.cos(a)); cab[i * 2 + 1] = (float) (35 + 6 * Math.sin(a)); }
        return new float[][]{cab, {23, 35, 23, 9, 39, 14, 39, 22, 23, 17}}; // cabeza de la nota + plica y banderín
    }
    private static float[][] lupa() {
        int n = 28; float[] r = new float[(n + 1) * 4];
        for (int i = 0; i <= n; i++) { double a = Math.PI * 2 * i / n; r[i * 2] = (float) (20 + 15 * Math.cos(a)); r[i * 2 + 1] = (float) (20 + 15 * Math.sin(a)); r[(n + 1 + i) * 2] = (float) (20 + 10 * Math.cos(-a)); r[(n + 1 + i) * 2 + 1] = (float) (20 + 10 * Math.sin(-a)); }
        return new float[][]{r, {28, 32, 32, 28, 45, 41, 41, 45}};
    }
    static final float[][] CAMARA = camara(), TRADUCTOR = {{3, 6, 29, 6, 29, 25, 16, 25, 9, 32, 9, 25, 3, 25}, {8, 11, 8, 14, 24, 14, 24, 11}, {8, 17, 8, 20, 19, 20, 19, 17}, {33, 16, 45, 16, 45, 35, 39, 35, 39, 42, 32, 35, 19, 35, 19, 29, 33, 29}};
    private static float[][] camara() {
        float[] l = new float[48], d = new float[40];
        for (int i = 0; i < 24; i++) { double g = -i * Math.PI / 12; l[i * 2] = 24 + 9 * (float) Math.cos(g); l[i * 2 + 1] = 26 + 9 * (float) Math.sin(g); }
        for (int i = 0; i < 20; i++) { double g = i * Math.PI / 10; d[i * 2] = 24 + 5 * (float) Math.cos(g); d[i * 2 + 1] = 26 + 5 * (float) Math.sin(g); }
        return new float[][]{{4, 13, 14, 13, 18, 7, 30, 7, 34, 13, 44, 13, 44, 40, 4, 40}, l, d};
    }
    private final Pantalla p;
    private int W, H;
    private float u;
    private Orbe orbe;
    private TextView estado, cancion;
    private Button quien, donde, suena, vivo, dj;
    private Simbolo engrane, pausa;
    private FrameLayout cajon;
    private FrameLayout fondoCaja;
    private android.widget.SeekBar barra;
    private boolean moviendo;
    private View velo;
    private String antes = "";
    private float noche = 0;

    Inicio(Pantalla p) { super(p); this.p = p; }

    @Override protected void onSizeChanged(int w, int h, int a, int b) { super.onSizeChanged(w, h, a, b); if (w > 0 && h > 0 && (w != W || h != H)) { W = w; H = h; post(new Runnable() { @Override public void run() { armar(); } }); } }

    private void armar() {
        removeAllViews();
        antes = "";
        u = Math.min(W / 400f, H / 700f);
        final float mx = W / 2f, y0 = arriba();
        orbe = new Orbe(p, true);
        // Abajo del circulo siempre quedan 160 para lo que dice y la cancion.
        float r = Math.min(W / 2f - 12 * u, (H - abajo() - 74 * u - y0 - 70 * u - 170 * u) / 2) / 1.24f, cy = y0 + 70 * u + Math.max(r * 1.24f + 4 * u, (H - abajo() - 74 * u - y0 - 70 * u - 66 * u) * .42f);
        orbe.lugar(mx, cy, r, u);
        orbe.setContentDescription("Hablar con Alexia");
        orbe.setOnTouchListener(new OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent m) {
            boolean si = orbe.toca(m.getX(), m.getY());
            if (m.getActionMasked() == MotionEvent.ACTION_DOWN && si) { orbe.golpe(); apretar(true); return true; }
            if (m.getActionMasked() == MotionEvent.ACTION_CANCEL) apretar(false);
            if (m.getActionMasked() == MotionEvent.ACTION_DOWN) { if (!si && cajon.getVisibility() == VISIBLE) cajon.setVisibility(GONE); return si; }
            if (m.getActionMasked() == MotionEvent.ACTION_UP) { long q = apretar(false); if (si && q < 900) p.tocarCirculo(); }
            return true;
        } });
        en(this, orbe, 0, 0, W, H);
        quien = boton("", 16, new Runnable() { @Override public void run() { Voz v = Voz.actual; if (v == null || v.fingida || v.pausada()) p.tocarCirculo();
            else { v.desactivar(); android.widget.Toast.makeText(p, Datos.p(p).getBoolean("aux_si", false) ? "Desactivada aquí. Mientras, no oye tu frase de emergencia." : "Desactivada en este teléfono", android.widget.Toast.LENGTH_LONG).show(); }
        } });
        quien.setOnTouchListener(new OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent m) { int a = m.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) apretar(true); else if (a == MotionEvent.ACTION_CANCEL) apretar(false); else if (a == MotionEvent.ACTION_UP && apretar(false) >= 900) { v.setPressed(false); return true; } return false; } });
        quien.setMaxLines(3);
        if (android.os.Build.VERSION.SDK_INT >= 26) quien.setAutoSizeTextTypeUniformWithConfiguration(Math.round(10 * u), Math.max(Math.round(16 * u), Math.round(10 * u) + 1), 1, TypedValue.COMPLEX_UNIT_PX);
        en(this, quien, 12 * u, y0 + 10 * u, W - 24 * u - 196 * u, 50 * u);
        donde = boton("", 25, new Runnable() { @Override public void run() { cajon.setVisibility(cajon.getVisibility() == VISIBLE ? GONE : VISIBLE); } });
        donde.setSingleLine(true); en(this, donde, W - 200 * u, y0 + 10 * u, 130 * u, 50 * u);
        engrane = new Simbolo(p, rueda()); engrane.setBackground(fondo(VIDRIO)); engrane.setContentDescription("Ajustes"); engrane.setOnClickListener(toque(new Runnable() { @Override public void run() { p.verAjustes(true); } }));
        en(this, engrane, W - 62 * u, y0 + 10 * u, 50 * u, 50 * u);
        Simbolo te = new Simbolo(p, TECLADO); te.setBackground(fondo(VIDRIO)); te.setContentDescription("Escribirle a Alexia"); movible(te, "te", (W - 62 * u) / W, (y0 + 68 * u) / H, 50 * u, toque(new Runnable() { @Override public void run() { cajon.setVisibility(GONE); p.escribir(true); } }));
        // En las esquinas que deja libres el circulo: camara arriba y traductor abajo.
        Simbolo ca = new Simbolo(p, CAMARA); ca.setBackground(fondo(VIDRIO)); ca.setContentDescription("Cámara"); movible(ca, "ca", 12 * u / W, (y0 + 68 * u) / H, 50 * u, toque(new Runnable() { @Override public void run() { Camara.pedido = Camara.NADA; p.ir(new Intent(p, Camara.class)); } }));
        Simbolo tr = new Simbolo(p, TRADUCTOR); tr.setBackground(fondo(VIDRIO)); tr.setContentDescription("Traductor"); movible(tr, "tr", 12 * u / W, (cy + r * 1.24f - 50 * u) / H, 50 * u, toque(new Runnable() { @Override public void run() { Traductor.empezar = android.os.SystemClock.elapsedRealtime(); p.ir(new Intent(p, Traductor.class)); } }));
        Simbolo lu = new Simbolo(p, LUPA); lu.setBackground(fondo(VIDRIO)); lu.setContentDescription("Buscar"); movible(lu, "lu", (W - 62 * u) / W, (cy + r * 1.24f - 50 * u) / H, 50 * u, toque(new Runnable() { @Override public void run() { p.ir(new Intent(p, Buscador.class)); } }));
        // Buscar música por sonido: tararear, silbar, con la letra o acercando la canción que suena. Toca para escuchar; toca otra vez para detener.
        Simbolo nt = new Simbolo(p, NOTA); nt.setBackground(fondo(VIDRIO)); nt.setContentDescription("Buscar canción por sonido"); movible(nt, "nt", (W - 62 * u) / W, (cy + r * 1.24f - 114 * u) / H, 50 * u, toque(new Runnable() { @Override public void run() { Voz v = Voz.actual; if (v == null || v.fingida) p.aviso("Primero toca el círculo para encender a Alexia"); else v.buscarPorSonido(); } }));
        // Animar: baila y actua, o se queda tranquilo y solo toma nota y busca. Sale nada mas con un personaje puesto.
        anima = boton("", 13, null);
        anima.setMaxLines(2); anima.setPadding(0, 0, 0, 0); animaAntes = -1;
        movible(anima, "an", 12 * u / W, (cy + r * 1.24f - 114 * u) / H, 58 * u, toque(new Runnable() { @Override public void run() { Disenar.animar(p, !Orbe.animar); p.aviso(Orbe.animar ? "Animación activada" : "Sin animación: solo toma nota y busca"); vuelta(Voz.actual, false); } }));
        marca = new View(p); GradientDrawable mg = new GradientDrawable(); mg.setShape(GradientDrawable.OVAL); mg.setColor(AMBAR); marca.setBackground(mg); marca.setVisibility(GONE);
        en(this, marca, W - 20 * u, y0 + 8 * u, 13 * u, 13 * u);
        float bajo = H - abajo();
        estado = letra(22, TEXTO); estado.setTypeface(Typeface.DEFAULT_BOLD); estado.setMaxLines(4);
        if (android.os.Build.VERSION.SDK_INT >= 26) estado.setAutoSizeTextTypeUniformWithConfiguration(Math.round(13 * u), Math.max(Math.round(23 * u), Math.round(13 * u) + 1), 1, TypedValue.COMPLEX_UNIT_PX);
        float ty = cy + r * 1.24f + 10 * u, fila = bajo - 74 * u;
        en(this, estado, 16 * u, ty, W - 32 * u, Math.max(40 * u, fila - 70 * u - ty));
        cancion = letra(18, TEXTO); cancion.setMaxLines(2);
        en(this, cancion, 16 * u, fila - 66 * u, W - 32 * u, 58 * u);
        // Solo durante "en vivo": la musica de fondo, en el lugar de la cancion.
        fondoCaja = new FrameLayout(p); fondoCaja.setBackground(fondo(VIDRIO)); fondoCaja.setClickable(true); fondoCaja.setVisibility(GONE);
        en(this, fondoCaja, 14 * u, fila - 62 * u, W - 28 * u, 52 * u);
        TextView fl = letra(15, TEXTO); fl.setText("Música\nde fondo"); en(fondoCaja, fl, 8 * u, 0, 84 * u, 52 * u);
        barra = new android.widget.SeekBar(p); barra.setMax(100); barra.setContentDescription("Volumen de la música de fondo");
        barra.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar b, int n, boolean si) { }
            @Override public void onStartTrackingTouch(android.widget.SeekBar b) { moviendo = true; }
            @Override public void onStopTrackingTouch(android.widget.SeekBar b) { moviendo = false; p.orden("fondo" + b.getProgress()); }
        });
        en(fondoCaja, barra, 94 * u, 0, W - 28 * u - 100 * u, 52 * u);
        float[][][] s = {Simbolo.ANTERIOR, Simbolo.PAUSA, Simbolo.SIGUIENTE};
        String[] n = {"Anterior", "Pausa", "Siguiente"}, o = {"anterior", "pausa", "siguiente"};
        float an = 110 * u, x0 = mx - (3 * an + 2 * 12 * u) / 2;
        for (int i = 0; i < 3; i++) { final String q = o[i]; Simbolo z = new Simbolo(p, s[i]); z.setBackground(fondo(VIDRIO)); z.setContentDescription(n[i]); if (i == 1) pausa = z; z.setOnClickListener(toque(new Runnable() { @Override public void run() { p.orden(q); } })); en(this, z, x0 + i * (an + 12 * u), fila, an, 58 * u); }
        // Version instalada, muy chica, hasta abajo.
        TextView ve = letra(11, 0xFFB6C5DE); ve.setText("v" + Actualizador.version(p)); ve.setSingleLine(true); ve.setIncludeFontPadding(false);
        en(this, ve, 0, bajo - 15 * u, W, 14 * u);
        version = ve;
        // El foco: azul conectado al estéreo (todo ok), verde con internet y en línea, rojo sin internet.
        punto = new View(p); GradientDrawable pg = new GradientDrawable(); pg.setShape(GradientDrawable.OVAL); pg.setColor(0xFF7C8AA5); pg.setStroke(Math.max(1, Math.round(2 * u)), 0x99FFFFFF); punto.setBackground(pg); puntoAntes = 0;
        punto.setOnClickListener(toque(new Runnable() { @Override public void run() { Voz v = Voz.actual; p.aviso(v == null ? "Alexia está apagada" : "Conexión: " + v.focoDice()); } }));
        en(this, punto, 4 * u, y0 + 2 * u, 22 * u, 22 * u);
        // Se despliega hacia abajo al tocar la hora.
        cajon = new FrameLayout(p);
        cajon.setClickable(true);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xF20B1730); g.setCornerRadius(20 * u); g.setStroke(1, 0x33A0CDFF); cajon.setBackground(g);
        float cw = 372 * u, b = (cw - 32 * u) / 2;
        en(this, cajon, W - 12 * u - cw, y0 + 66 * u, cw, 516 * u);
        vivo = boton("Platicar en vivo", 19, new Runnable() { @Override public void run() { cajon.setVisibility(GONE); p.orden("platicar"); } });
        en(cajon, vivo, 12 * u, 12 * u, cw - 24 * u, 54 * u);
        dj = de("DJ", "dj");
        Button[] l = {dj, boton("Audiolibros", 18, new Runnable() { @Override public void run() { cajon.setVisibility(GONE); p.ir(new Intent(p, Libros.class)); } }), boton("Llamadas", 18, new Runnable() { @Override public void run() { p.ir(new Intent(Intent.ACTION_DIAL)); } }), boton("WhatsApp", 18, new Runnable() { @Override public void run() { p.abrirApp("com.whatsapp", "WhatsApp"); } }),
                boton("Spotify", 18, new Runnable() { @Override public void run() { p.abrirApp(Voz.SPOTIFY, "Spotify"); } }), de("Waze", "waze"), de("Maps", "maps"), de("Productividad", "productividad")};
        for (int i = 0; i < 8; i++) if (l[i] != null) en(cajon, l[i], 12 * u + i % 2 * (b + 8 * u), 74 * u + i / 2 * 62 * u, b, 54 * u);
        suena = boton("", 17, new Runnable() { @Override public void run() { cajon.setVisibility(GONE); Voz v = Voz.actual; if (v == null) return;
            if (v.musicaEstereo()) { v.sonarAqui(); p.aviso("Ahora la música suena aquí, en el teléfono."); }
            else { v.sonarEnEstereo(); p.aviso("Ahora la música va al estéreo."); }
            vuelta(v, false);
        } });
        en(cajon, suena, 12 * u, 74 * u + 4 * 62 * u, cw - 24 * u, 54 * u);
        en(cajon, boton("Diseñar mi asistente", 18, new Runnable() { @Override public void run() { cajon.setVisibility(GONE); p.ir(new Intent(p, Disenar.class)); } }), 12 * u, 74 * u + 5 * 62 * u, cw - 24 * u, 54 * u);
        en(cajon, toggle("reunion", "Reunión"), 12 * u, 74 * u + 6 * 62 * u, b, 54 * u);
        en(cajon, toggle("enfila", "En fila"), 12 * u + b + 8 * u, 74 * u + 6 * 62 * u, b, 54 * u);
        cajon.setVisibility(GONE);
        velo = new View(p); velo.setBackgroundColor(0xFF000000); velo.setAlpha(noche); en(this, velo, 0, 0, W, H);
        salir();
        vuelta(Voz.actual, false);
    }
    private View marca, punto;
    private Button anima;
    private int animaAntes = -1;
    private TextView version;
    private int puntoAntes = 0;
    /** Engrane de 8 dientes; el hoyo va al reves para que quede vacio. */
    static float[][] rueda() {
        float[] f = new float[64], o = new float[48];
        for (int i = 0; i < 32; i++) { double g = (i / 4 * 4 + new double[]{-.95, -.62, .62, .95}[i % 4]) * Math.PI / 16 + (i % 4 == 0 || i % 4 == 3 ? (i % 4 == 0 ? -.05 : .05) : 0); float r = i % 4 == 0 || i % 4 == 3 ? 15.5f : 21; f[i * 2] = 24 + r * (float) Math.cos(g); f[i * 2 + 1] = 24 + r * (float) Math.sin(g); }
        for (int i = 0; i < 24; i++) { double g = -i * Math.PI / 12; o[i * 2] = 24 + 7.5f * (float) Math.cos(g); o[i * 2 + 1] = 24 + 7.5f * (float) Math.sin(g); }
        return new float[][]{f, o};
    }
    private float arriba() { return android.os.Build.VERSION.SDK_INT >= 23 && getRootWindowInsets() != null ? getRootWindowInsets().getSystemWindowInsetTop() : 0; }
    private float abajo() { return android.os.Build.VERSION.SDK_INT >= 23 && getRootWindowInsets() != null ? getRootWindowInsets().getSystemWindowInsetBottom() : 0; }

    /** X transparente que se acomoda con el dedo. */
    private void salir() {
        Simbolo x = new Simbolo(p, Simbolo.CERRAR);
        x.setAlpha(.6f); x.setContentDescription("Cancelar o salir");
        movible(x, "x", .86f, .56f, 46 * u, toque(new Runnable() { @Override public void run() { if (Voz.actual != null && Voz.actual.ocupada()) Voz.actual.cancelar(); else p.moveTaskToBack(true); } }));
    }
    static final String[] MOVIBLES = {"te", "ca", "tr", "lu", "an", "x"};
    /** Vuelve a dibujar todo, por si se regresaron los botones a su lugar. */
    void rearmar() { if (W > 0) armar(); }
    /** Se arrastra con el dedo y ahi se queda; un toque normal hace lo suyo. */
    private void movible(View x, final String k, float px, float py, final float lado, OnClickListener toca) {
        final SharedPreferences d = Datos.p(p);
        en(this, x, dentro(d.getFloat(k + "_x", px), W, lado), dentro(d.getFloat(k + "_y", py), H, lado), lado, lado);
        x.setOnClickListener(toca);
        x.setOnTouchListener(new OnTouchListener() {
            float ax, ay; int ox, oy; boolean movio;
            @Override public boolean onTouch(View v, MotionEvent m) {
                LayoutParams l = (LayoutParams) v.getLayoutParams();
                int a = m.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) { ax = m.getRawX(); ay = m.getRawY(); ox = l.leftMargin; oy = l.topMargin; movio = false; v.setPressed(true); }
                else if (a == MotionEvent.ACTION_MOVE) {
                    float dx = m.getRawX() - ax, dy = m.getRawY() - ay;
                    if (Math.abs(dx) + Math.abs(dy) > lado * .4f && !movio) { movio = true; v.setPressed(false); }
                    if (movio) { l.leftMargin = Math.round(dentro((ox + dx) / W, W, lado)); l.topMargin = Math.round(dentro((oy + dy) / H, H, lado)); v.setLayoutParams(l); }
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    v.setPressed(false);
                    if (movio) d.edit().putFloat(k + "_x", l.leftMargin / (float) W).putFloat(k + "_y", l.topMargin / (float) H).apply();
                    else if (a == MotionEvent.ACTION_UP) v.performClick();
                }
                return true;
            }
        });
    }
    // Dejarlo apretado 5 segundos apaga a Alexia; soltarlo antes no hace nada.
    private long desde = 0;
    private long apretar(boolean si) {
        long q = desde == 0 ? 99999 : android.os.SystemClock.uptimeMillis() - desde;
        removeCallbacks(cuenta);
        desde = si ? android.os.SystemClock.uptimeMillis() : 0;
        if (si) postDelayed(cuenta, 900);
        return q;
    }
    private final Runnable cuenta = new Runnable() { @Override public void run() {
        if (desde == 0 || Voz.actual == null || Voz.actual.fingida) return;
        long falta = 5000 - (android.os.SystemClock.uptimeMillis() - desde);
        if (falta <= 0) { desde = 0; p.apagar(); return; }
        poner(estado, "Sigue apretando para apagar: " + (falta + 999) / 1000);
        postDelayed(this, 100);
    } };
    static float dentro(float parte, float total, float lado) { return Math.max(0, Math.min(total - lado, parte * total)); }

    boolean cerrarMenu() { if (cajon == null || cajon.getVisibility() != VISIBLE) return false; cajon.setVisibility(GONE); return true; }

    void vuelta(Voz v, boolean falta) {
        if (estado == null) return;
        boolean apagada = v == null || v.fingida, enPausa = v != null && v.pausada();
        Orbe.baile = apagada || enPausa ? "" : v.baile();
        orbe.modo(apagada || enPausa ? Orbe.SIN_SENAL : v.modoOrbe());
        int an = Orbe.traje().isEmpty() ? 2 : Orbe.animar ? 1 : 0;
        if (an != animaAntes) { animaAntes = an; anima.setVisibility(an == 2 ? GONE : VISIBLE); anima.setText(an == 1 ? "Animar\nSÍ" : "Animar\nNO"); anima.setBackground(fondo(an == 1 ? 0xE01B8A4B : VIDRIO)); }
        String lugar = Vecinos.donde(apagada ? 0 : enPausa ? 1 : 2, Voz.hayEstereo(), Vecinos.lista, enPausa ? v.antes() : "");
        poner(quien, Datos.nombre(p) + "\n" + lugar);
        boolean otra = lugar.startsWith("Activa en ");
        // La hora, como la tenga puesta el telefono. Tocarla abre el menu.
        java.util.Calendar c = java.util.Calendar.getInstance();
        boolean de24 = android.text.format.DateFormat.is24HourFormat(p);
        poner(donde, android.text.format.DateFormat.format(de24 ? "HH:mm" : "h:mm", c) + (de24 ? "" : c.get(java.util.Calendar.AM_PM) == 0 ? " am" : " pm"));
        donde.setContentDescription(donde.getText() + ". Abrir el menú");
        if (Voz.hayEstereo()) { suena.setVisibility(VISIBLE); poner(suena, v != null && v.musicaEstereo() ? "📱 Reproducir aquí (ahora: estéreo)" : "🔊 Reproducir en el estéreo"); }
        else { suena.setVisibility(GONE); }
        String t = apagada || enPausa ? (otra ? lugar + ". Toca para usarla aquí" : apagada ? "Toca para encender" : "Toca para activar") : v.estadoTexto();
        if (desde == 0 || android.os.SystemClock.uptimeMillis() - desde < 900) poner(estado, !apagada && !enPausa && v.modoOrbe() == 0 && t.startsWith("Di ") ? "" : t);
        ponerCancion(v == null || enPausa ? "" : v.pista(), v == null ? "" : v.artista());
        boolean vi = v != null && v.enVivo();
        if (fondoCaja.getVisibility() == VISIBLE != vi) { fondoCaja.setVisibility(vi ? VISIBLE : GONE); cancion.setVisibility(vi ? INVISIBLE : VISIBLE); }
        if (vi && !moviendo && barra.getProgress() != v.fondo()) barra.setProgress(v.fondo());
        pausa.musica(v != null && v.sonando());
        int fo = v == null ? 0xFF7C8AA5 : v.foco();
        if (fo != puntoAntes) { puntoAntes = fo; ((GradientDrawable) punto.getBackground()).setColor(fo); String fd = v == null ? "apagada" : v.focoDice(); punto.setContentDescription("Conexión: " + fd); version.setText("v" + Actualizador.version(p) + "  ·  " + fd); }
        boolean ac = Actualizador.hay(p);
        String clave = (v != null && v.enVivo()) + "" + (v != null && v.enDj()) + (v != null && v.enRemix()) + falta + ac;
        if (!clave.equals(antes)) {
            antes = clave;
            vivo.setBackground(fondo(v != null && v.enVivo() ? MORADO : 0xFF1F5FA8)); vivo.setText(v != null && v.enVivo() ? "En vivo: tocar para terminar" : "Platicar en vivo");
            dj.setBackground(fondo(v != null && v.enDj() ? MORADO : VIDRIO));
            marca.setVisibility(ac || falta ? VISIBLE : GONE); engrane.setContentDescription(ac ? "Ajustes: hay versión nueva" : falta ? "Ajustes: falta un permiso" : "Ajustes");
        }
        int modo = Datos.p(p).getInt("luz", 0);
        float n = Noche.ahora(modo) ? .5f : 0;
        if (n != noche) { noche = n; velo.animate().alpha(n).setDuration(1200); }
    }

    private String cAntes = "";
    /** Nombre en grande y artista abajo, justo arriba de los botones. */
    private void ponerCancion(String n, String a) {
        String k = n + "\n" + a;
        if (k.equals(cAntes) && cancion.length() > 0 == !n.isEmpty()) return;
        cAntes = k;
        if (n.isEmpty()) { cancion.setText(""); return; }
        // Cada uno en un solo renglon, para que el artista siempre se vea.
        CharSequence n1 = TextUtils.ellipsize(n, cancion.getPaint(), W - 60 * u, TextUtils.TruncateAt.END), a1 = TextUtils.ellipsize(a, cancion.getPaint(), W - 60 * u, TextUtils.TruncateAt.END);
        android.text.SpannableString s = new android.text.SpannableString(n1 + "\n" + a1);
        s.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, n1.length(), 0);
        s.setSpan(new android.text.style.ForegroundColorSpan(SUAVE), n1.length(), s.length(), 0);
        s.setSpan(new android.text.style.RelativeSizeSpan(.9f), n1.length(), s.length(), 0);
        cancion.setText(s);
    }
    private Button de(String t, final String o) { return boton(t, 18, new Runnable() { @Override public void run() { p.orden(o); } }); }
    /** Botón que prende/apaga un modo guardado (reunión, en fila) y muestra su estado. */
    private Button toggle(final String clave, final String nom) {
        final Button[] b = new Button[1];
        b[0] = boton(nom + (Datos.p(p).getBoolean(clave, false) ? ": sí" : ": no"), 18, new Runnable() { @Override public void run() {
            boolean nv = !Datos.p(p).getBoolean(clave, false);
            Datos.p(p).edit().putBoolean(clave, nv).apply();
            b[0].setText(nom + (nv ? ": sí" : ": no"));
            p.aviso(nv ? nom + " activado" : nom + " apagado");
        } });
        return b[0];
    }
    private OnClickListener toque(final Runnable r) { return new OnClickListener() { @Override public void onClick(View v) { r.run(); } }; }
    private static void poner(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
    private Drawable fondo(int c) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(16 * u); g.setStroke(1, 0x33A0CDFF); return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null); }
    private TextView letra(float t, int c) { TextView v = new TextView(p); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, t * u); v.setTextColor(c); v.setGravity(Gravity.CENTER); v.setEllipsize(TextUtils.TruncateAt.END); v.setShadowLayer(6 * u, 0, u, 0xFF000000); return v; }
    private Button boton(String t, float s, Runnable r) {
        Button b = new Button(p);
        b.setText(t); b.setAllCaps(false); b.setTextSize(TypedValue.COMPLEX_UNIT_PX, s * u); b.setTextColor(TEXTO); b.setTypeface(Typeface.DEFAULT_BOLD); b.setBackground(fondo(VIDRIO));
        b.setPadding(Math.round(6 * u), 0, Math.round(6 * u), 0); b.setMinHeight(0); b.setMinimumHeight(0); b.setEllipsize(TextUtils.TruncateAt.END);
        b.setOnClickListener(toque(r));
        return b;
    }
    private static void en(FrameLayout f, View v, float x, float y, float w, float h) { LayoutParams l = new LayoutParams(Math.round(w), Math.round(h), Gravity.TOP | Gravity.LEFT); l.leftMargin = Math.round(x); l.topMargin = Math.round(y); f.addView(v, l); }
}
