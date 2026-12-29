package com.axel.alexia.estereo;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Pantalla del estereo: conectar con un boton y controles grandes. */
public final class Principal extends Activity {
    static volatile boolean visible;
    static volatile Principal esta;
    static volatile String pendiente = "", panel = "";
    private Llamadas abierto;
    private Traduce traduce;
    private Codigo codigo;
    private Simbolo pausa;
    private Button vivo;
    private android.widget.FrameLayout fondoCaja;
    private android.widget.SeekBar barra;
    private boolean moviendo;
    private int vvAntes = -1;
    private Button verde, rojo, sobre;
    static final int NORMAL = 0xFF14233F, TEXTO = 0xFFEEF4FF, SUAVE = 0xFFB6C5DE, AZUL = 0xFF19B6D9, OSCURO = 0xFF04202A;
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout raiz;
    private TextView arriba, abajo;
    private Button dj, remix;
    private Orbe orbe;
    private String vista = "";
    private Button actualizar;
    private int acAntes = -1, djAntes = -1, rxAntes = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setPadding(dp(10), dp(8), dp(10), dp(10));
        raiz.setBackgroundColor(0xFF0B1220);
        setContentView(raiz);
        raiz.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { @Override public void onLayoutChange(View v, int a, int b1, int c, int d, int a0, int b0, int c0, int d0) {
            if (visible && (c - a != c0 - a0 || d - b1 != d0 - b0)) { h.removeCallbacks(refresco); h.post(refresco); }
        } });
        // Velo de noche: oscurece todo el menu y deja pasar los toques.
        velo = new View(this);
        velo.setBackgroundColor(0xFF000000);
        velo.setAlpha(0);
        addContentView(velo, new android.view.ViewGroup.LayoutParams(-1, -1));
    }
    @Override protected void onResume() {
        resumida = true;
        super.onResume();
        // Android 10 pide este permiso para entrar a la red privada del telefono (y para medir la velocidad). Se pide una vez.
        if (Entrar.sirve(this) && !Entrar.permiso(this) && !Enlazado.p(this).getBoolean("pidio_lugar", false)) { Enlazado.p(this).edit().putBoolean("pidio_lugar", true).apply(); requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION}, 4); }
        try { Enlazado.encender(this); } catch (RuntimeException e) { /* se intenta en la vuelta */ }
    }
    // Con la pantalla dividida se sigue viendo aunque se este tocando la otra app.
    @Override protected void onStart() { super.onStart(); visible = true; esta = this; vista = ""; h.removeCallbacks(refresco); h.post(refresco); }
    @Override protected void onStop() { super.onStop(); if (traduce != null) { traduce.cerrar(); traduce = null; if (panel.equals("traductor")) panel = ""; } if (esta == this) { visible = false; esta = null; } h.removeCallbacks(refresco); }
    private Corta corta;
    int ancho() { return raiz.getWidth(); }
    int alto() { return raiz.getHeight(); }
    int[] lugar() { int[] l = new int[2]; raiz.getLocationOnScreen(l); return l; }
    private int divAntes = -1;
    // Dividida, Alexia se puede tocar sin quitarle lo activo a Waze.
    private boolean discreta, resumida, primera, insistir = true;
    private long activaDesde = 0, devuelta = 0;
    @Override protected void onPause() { super.onPause(); resumida = false; }
    @Override public void onTopResumedActivityChanged(boolean si) { super.onTopResumedActivityChanged(si); primera = si; }
    /** Cuanto esperar antes de regresarle el lugar al mapa. */
    static boolean toca(boolean activa, long lleva, long desdeUltima, boolean insistir) { return activa && insistir && lleva > 2500 && desdeUltima > 15000; }
    private void cederMapa(Enlazado e) {
        boolean d = corta != null && panel.isEmpty() && Mitad.dividida();
        if (d != discreta) {
            discreta = d;
            if (d) getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        }
        long t = android.os.SystemClock.elapsedRealtime();
        boolean activa = d && (Build.VERSION.SDK_INT >= 29 ? primera : resumida);
        if (!activa) { activaDesde = 0; return; }
        if (activaDesde == 0) activaDesde = t;
        // Si ya se lo regrese y Alexia sigue activa, este estereo deja activas a las dos: no se insiste.
        if (devuelta > 0 && t - devuelta > 9000 && t - devuelta < 15000 && activaDesde < devuelta) insistir = false;
        if (toca(true, t - activaDesde, devuelta == 0 ? Long.MAX_VALUE : t - devuelta, insistir) && e != null && e.activarMapa()) devuelta = t;
    }
    /** Dividida, el estereo siempre muestra su barra de la hora: hay que dejarle su lugar. */
    private void barraDeArriba() {
        int d = Mitad.dividida() ? 1 : 0;
        if (d == divAntes) return;
        divAntes = d;
        if (d == 1) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN); else getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
    }
    /** Cuanto de la orilla de arriba queda debajo de esa barra. */
    private int tapado() {
        int[] l = new int[2]; raiz.getLocationOnScreen(l);
        android.graphics.Rect r = new android.graphics.Rect(); raiz.getWindowVisibleDisplayFrame(r);
        int id = Mitad.dividida() ? getResources().getIdentifier("status_bar_height", "dimen", "android") : 0;
        return cuanto(l[1], r.top, id == 0 ? 0 : getResources().getDimensionPixelSize(id), raiz.getHeight());
    }
    static int cuanto(int y, int libre, int barra, int alto) { return Math.max(0, Math.min(alto / 5, Math.max(libre, barra) - y)); }
    /** Al mover la linea de en medio se vuelve a acomodar en seguida. */
    @Override public void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); raiz.requestLayout(); }
    private boolean angosta() { return Mitad.dividida() || raiz.getWidth() < raiz.getHeight() * 1.6f; }

    private View velo;
    private int nocheAntes = -1;
    static final String[] LUZ = {"Pantalla: automática", "Pantalla: de día", "Pantalla: de noche"};
    private void luz() {
        int n = Noche.ahora(Enlazado.p(this).getInt("luz", 0)) ? 1 : 0;
        if (n == nocheAntes) return;
        velo.animate().alpha(n == 1 ? Noche.VELO : 0).setDuration(nocheAntes < 0 ? 0 : 400);
        nocheAntes = n;
        WindowManager.LayoutParams l = getWindow().getAttributes();
        l.screenBrightness = n == 1 ? .4f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE; // si el estereo lo permite, baja tambien la luz
        getWindow().setAttributes(l);
    }

    private final Runnable refresco = new Runnable() { @Override public void run() {
        luz(); barraDeArriba();
        Enlazado e = Enlazado.actual;
        if (e != null) e.tamano(raiz.getWidth());
        String v = e == null ? "buscando" : e.fase == Enlazado.LISTO || e.fase == Enlazado.SOLO ? "listo" : e.fase == Enlazado.ELEGIR ? "elegir" + e.telefonos : e.fase == Enlazado.PERMISO ? "permiso" + e.numero : "buscando";
        if (v.equals("listo") && raiz.getWidth() == 0) { h.postDelayed(this, 50); return; }
        if (v.equals("listo")) v += raiz.getWidth() + "x" + raiz.getHeight() + Enlazado.puede(Principal.this) + Mando.permitido(Principal.this) + e.nombre + (e.fase == Enlazado.SOLO);
        if (v.startsWith("listo") && angosta()) v = "corta" + tapado() + v.substring(5);
        if (e != null && e.auxilio > 0 && e.fase == Enlazado.LISTO) panel = "codigo";
        if (e != null && e.fase == Enlazado.LISTO && e.auxilio == 0 && (!e.liga.isEmpty() || !e.pide.isEmpty())) { String z = e.pide.isEmpty() ? e.liga : "?" + e.pide; if (!z.equals(ligaQuitada)) { if (!panel.startsWith("ubica")) panelAntes = panel; panel = "ubica" + z; } }
        else ligaQuitada = "";
        if (panel.startsWith("ubica") && (e == null || e.liga.isEmpty() && e.pide.isEmpty())) { panel = panelAntes; panelAntes = ""; }
        final boolean mus = panel.startsWith("musica");
        if (!panel.isEmpty() && e != null && (e.fase == Enlazado.LISTO || mus && e.fase == Enlazado.SOLO) && raiz.getWidth() > 0) v = "panel" + panel + (panel.startsWith("ubica") ? raiz.getWidth() + "x" + raiz.getHeight() : mus ? "" + raiz.getWidth() : panel.equals("traductor") ? raiz.getWidth() + "x" + raiz.getHeight() + "-" + tapado() : "");
        if (traduce != null && !v.startsWith("paneltraductor")) { traduce.cerrar(); traduce = null; }
        else if (e != null && e.fase != Enlazado.LISTO && e.fase != Enlazado.BUSCANDO && !(mus && e.fase == Enlazado.SOLO)) panel = "";
        if (!v.equals(vista)) { vista = v; pintar(e, v.startsWith("listo") ? "listo" : v); }
        if (corta != null) { corta.vuelta(); if (!pendiente.isEmpty()) { String d = pendiente; pendiente = ""; e.navegar(d); } }
        cederMapa(e);
        if (abierto != null) abierto.vuelta();
        if (musica != null) musica.vuelta();
        if (traduce != null) traduce.vuelta();
        if (codigo != null && codigo.vuelta()) { codigo = null; panel = ""; vista = ""; }
        if (v.startsWith("listo")) {
            ver(fondoCaja, e.platica); abajo.setVisibility(e.platica ? View.INVISIBLE : View.VISIBLE);
            if (e.platica && !moviendo && barra.getProgress() != e.fondo) barra.setProgress(e.fondo);
            reloj.poner(horaSola(java.util.Calendar.getInstance(), android.text.format.DateFormat.is24HourFormat(Principal.this)));
            pausa.musica(e.sonando());
            int an = Orbe.traje().isEmpty() ? 2 : Orbe.animar ? 1 : 0;
            if (an != animaAntes) { animaAntes = an; anima.setText(an == 2 ? "Animar" : an == 1 ? "Animar: SÍ" : "Animar: NO"); anima.setBackground(fondo(an == 1 ? 0xE01B8A4B : VIDRIO)); }
            if (vvAntes != (e.platica ? 1 : 0)) { vvAntes = e.platica ? 1 : 0; vivo.setBackground(fondo(e.platica ? 0xFF6C3BD1 : VIDRIO)); vivo.setText(e.platica ? "En vivo" : "Platicar"); }
            if (cieloAntes != nocheAntes) { cieloAntes = nocheAntes; cielo.noche(nocheAntes == 1); }
            ver(verde, e.llamada == 1); ver(rojo, e.llamada != 0);
            ver(sobre, e.mensajes > 0);
            if (e.mensajes > 0) poner(sobre, "WhatsApp (" + e.mensajes + ")");
            poner(arriba, e.sinSenal ? "Perdí el teléfono. Reconectando…" : !e.aviso.isEmpty() ? e.aviso : !Enlazado.puede(Principal.this) ? "⚠ Falta un permiso. Toca el botón amarillo de abajo para que Waze abra solo y regrese tu pantalla tras la reversa." : e.fase == Enlazado.SOLO && e.modo == 0 ? linea() : e.modo == 0 && e.estado.startsWith("Di ") ? "" : e.estado);
            poner(abajo, e.libroModo ? "🎧 Modo audiolibro" : e.cancion.isEmpty() ? "" : "Suena: " + e.cancion);
            if (!Actualizador.aviso().isEmpty()) poner(arriba, Actualizador.aviso());
            orbe.modo(e.sinSenal ? Orbe.SIN_SENAL : e.modo);
            if (djAntes != (e.dj ? 1 : 0)) { djAntes = e.dj ? 1 : 0; dj.setBackground(fondo(e.dj ? 0xFF6C3BD1 : VIDRIO)); }
            if (punto != null) {
                Senal.medir(Solo.hayRed(Principal.this), android.os.SystemClock.elapsedRealtime());
                int fo = Senal.foco(e.enlazado(), Senal.estado); if (fo != puntoAntes) { puntoAntes = fo; ((GradientDrawable) punto.getBackground()).setColor(fo); punto.setContentDescription(Senal.dice(e.enlazado(), Senal.estado)); }
            }
            if (!pendiente.isEmpty()) { String d = pendiente; pendiente = ""; e.aviso = ""; e.navegar(d); }
        }
        if (vista.startsWith("elegir") && subtitulo != null) poner(subtitulo, !Actualizador.aviso().isEmpty() ? Actualizador.aviso() : !e.aviso.isEmpty() ? e.aviso : e.buscando ? "Buscando teléfonos con Alexia…" : e.telefonos.isEmpty() ? "No encontré teléfonos. Deben estar en la misma red WiFi, con Alexia encendida." : "Toca el que quieras usar");
        if (actualizar != null) { poner(actualizar, Actualizador.textoBoton(Principal.this)); int c = Actualizador.hay(Principal.this) ? 1 : 0; if (c != acAntes) { acAntes = c; if (vista.startsWith("listo")) actualizar.setVisibility(c == 1 ? View.VISIBLE : View.GONE); actualizar.setBackground(fondo(c == 1 ? 0xFFFFB703 : NORMAL)); actualizar.setTextColor(c == 1 ? OSCURO : SUAVE); } }
        h.postDelayed(this, 300);
    } };

    /** Sin telefono: que se puede hacer ahorita. */
    static String linea() { return Senal.estado == Senal.SIN ? "Sin internet · suena lo descargado" : Senal.estado == Senal.NO_SE ? "" : "En línea · toca Buscar o Géneros"; }
    private void poner(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

    private Button nuevoActualizar() { acAntes = -1; actualizar = boton("", NORMAL, SUAVE, 18, new Runnable() { @Override public void run() { Actualizador.todo(Principal.this); } }); return actualizar; }

    private void pintar(final Enlazado e, String v) {
        raiz.removeAllViews();
        abierto = null;
        traduce = null;
        codigo = null;
        musica = null;
        corta = null;
        actualizar = null;
        punto = null;
        subtitulo = null;
        raiz.setPadding(dp(10), dp(8), dp(10), dp(10));
        if (v.startsWith("panelubica")) { ubica(e); return; }
        if (v.equals("panelcodigo")) { codigo = new Codigo(this, e, raiz); return; }
        if (v.startsWith("paneltraductor")) { traduce = new Traduce(this, e, raiz, tapado()); return; }
        if (v.startsWith("panelmusica")) { musica = new Musica(this, e, raiz, tapado(), v.startsWith("panelmusicateclado")); return; }
        if (v.startsWith("panel")) { abierto = new Llamadas(this, e, raiz, v.equals("panelmensajes")); return; }
        if (v.startsWith("corta")) {
            raiz.setPadding(0, 0, 0, 0);
            android.widget.FrameLayout f = new android.widget.FrameLayout(this);
            int s = tapado();
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-1, -1); q.topMargin = s;
            raiz.addView(f, q);
            corta = new Corta(this, e, f, raiz.getWidth(), raiz.getHeight() - s, new Runnable() { @Override public void run() { e.agrandar(); } }, null, null);
            return;
        }
        if (v.equals("listo")) { djAntes = rxAntes = -1; controles(e); return; }
        if (v.startsWith("elegir")) { menu(e); return; }
        if (v.startsWith("permiso")) {
            raiz.addView(texto("En tu teléfono " + e.nombre + " toca Permitir", 28, TEXTO));
            TextView n = texto(e.numero, 72, 0xFFFFB703);
            n.setTypeface(Typeface.DEFAULT_BOLD);
            n.setGravity(Gravity.CENTER);
            raiz.addView(n, fila());
            raiz.addView(texto("Debe salir este mismo número. Solo se hace una vez.", 22, SUAVE));
            raiz.addView(boton("Cancelar", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.menuTelefonos(); } }), fila());
            return;
        }
        raiz.addView(texto("Buscando tu teléfono…", 32, TEXTO));
        raiz.addView(texto("Los dos deben estar en la misma red WiFi. Si no aparece, entro sola a este estéreo.", 22, SUAVE));
        if (e == null) return;
        raiz.addView(boton("Usar solo este estéreo", AZUL, OSCURO, 30, new Runnable() { @Override public void run() { e.usarSolo(true); } }), new LinearLayout.LayoutParams(-1, 0, 2));
        raiz.addView(boton("Ver opciones", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.menuTelefonos(); } }), fila());
    }

    /** Sale al tocar el nombre de arriba: telefonos a la izquierda y opciones a la derecha. */
    private String ligaQuitada = "", panelAntes = "";
    /** El codigo para que cualquier telefono mande a donde ir; y cuando llega, dos botones grandes. */
    private void ubica(final Enlazado e) {
        int W = raiz.getWidth(), H = raiz.getHeight();
        final String p = e.pide, g = e.liga;
        boolean alta = H > W;
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER); l.setOrientation(alta ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        raiz.addView(l, new LinearLayout.LayoutParams(-1, -1));
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER); b.setPadding(dp(10), 0, dp(10), 0);
        float u = Math.min(W / (alta ? 460f : 1024f), H / (alta ? 1024f : 456f));
        if (p.isEmpty() && !g.isEmpty()) {
            boolean[][] q = com.axel.alexia.Qr.de(g);
            int n = q.length, m = 4, lado = Math.min(alta ? W - dp(24) : W / 2, alta ? H / 2 : H - dp(20));
            android.graphics.Bitmap z = android.graphics.Bitmap.createBitmap(n + 2 * m, n + 2 * m, android.graphics.Bitmap.Config.ARGB_8888);
            z.eraseColor(0xFFFFFFFF);
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (q[y][x]) z.setPixel(x + m, y + m, 0xFF000000);
            android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(getResources(), z);
            d.setFilterBitmap(false); d.setAntiAlias(false);
            android.widget.ImageView i = new android.widget.ImageView(this);
            i.setImageDrawable(d); i.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            l.addView(i, new LinearLayout.LayoutParams(lado, lado));
        }
        l.addView(b, alta ? new LinearLayout.LayoutParams(-1, -2) : new LinearLayout.LayoutParams(0, -1, 1));
        TextView t = texto(p.isEmpty() ? "Escanea para mandarme a dónde ir" : "Te mandan esta dirección:", 0, TEXTO), s = texto(p.isEmpty() ? "No instala nada ni se vincula" : p, 0, p.isEmpty() ? SUAVE : TEXTO);
        px(t, 34 * u); px(s, (p.isEmpty() ? 24 : 32) * u); t.setGravity(Gravity.CENTER); s.setGravity(Gravity.CENTER); s.setMaxLines(4);
        b.addView(t); b.addView(s);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(-1, Math.round(96 * u));
        a.topMargin = Math.round(14 * u);
        if (p.isEmpty()) b.addView(boton("Cerrar", NORMAL, TEXTO, 24, new Runnable() { @Override public void run() { ligaQuitada = g; panel = ""; vista = ""; e.orden("buzonfin"); } }), a);
        else {
            b.addView(boton("Sí, llévame", AZUL, OSCURO, 28, new Runnable() { @Override public void run() { ligaQuitada = "?" + p; panel = ""; vista = ""; e.orden("dir_si"); } }), a);
            b.addView(boton("No", NORMAL, TEXTO, 26, new Runnable() { @Override public void run() { ligaQuitada = "?" + p; panel = ""; vista = ""; e.orden("dir_no"); } }), new LinearLayout.LayoutParams(a));
        }
    }
    private void menu(final Enlazado e) {
        subtitulo = texto("", 20, SUAVE);
        raiz.addView(texto("¿Con qué quieres usar a Alexia?", 28, TEXTO));
        raiz.addView(subtitulo);
        LinearLayout f = new LinearLayout(this), a = new LinearLayout(this), b = new LinearLayout(this);
        a.setOrientation(LinearLayout.VERTICAL); b.setOrientation(LinearLayout.VERTICAL);
        String siempre = Enlazado.p(this).getString("siempre", "");
        boolean solo = Enlazado.p(this).getBoolean("solo", false);
        a.addView(boton((solo ? "✔ " : "") + "Solo este estéreo", solo ? AZUL : NORMAL, solo ? OSCURO : TEXTO, 24, new Runnable() { @Override public void run() { e.usarSolo(true); } }), fila());
        List<Red.Telefono> l = e.telefonos;
        for (int i = 0; i < l.size() && i < 4; i++) {
            final Red.Telefono t = l.get(i);
            boolean ya = !solo && t.id.equals(siempre);
            a.addView(boton((ya ? "✔ " : "") + t.nombre, ya ? AZUL : NORMAL, ya ? OSCURO : TEXTO, 24, new Runnable() { @Override public void run() { e.aviso = ""; e.elegir(t); } }), fila());
        }
        // Panel de apps del estéreo: abrir/controlar lo de siempre desde un solo lugar.
        b.addView(texto("Abrir en el estéreo:", 18, SUAVE), fila());
        b.addView(boton("🎵 Música", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.abrir(Mapas.SPOTIFY, "música"); } }), fila());
        b.addView(boton("🗺 Waze", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.abrir(Mapas.WAZE, "Waze"); } }), fila());
        b.addView(boton("📊 Productividad", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.productividad(); } }), fila());
        b.addView(boton("📻 Radio", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.abrirRadio(); } }), fila());
        b.addView(boton("Buscar otra vez", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.menuTelefonos(); } }), fila());
        b.addView(nuevoActualizar(), fila());
        final Button[] lz = {null};
        lz[0] = boton(LUZ[Enlazado.p(this).getInt("luz", 0)], NORMAL, TEXTO, 20, new Runnable() { @Override public void run() {
            int k = (Enlazado.p(Principal.this).getInt("luz", 0) + 1) % 3;
            Enlazado.p(Principal.this).edit().putInt("luz", k).apply();
            lz[0].setText(LUZ[k]);
        } });
        b.addView(lz[0], fila());
        final boolean li = e.lineaLista();
        b.addView(boton(li ? "✔ Recuerda el tamaño" : "Recordar tamaño dividido", NORMAL, TEXTO, 18, new Runnable() { @Override public void run() {
            if (e.lineaLista()) { e.aviso = "Listo: usa el último tamaño que dejes"; return; }
            if (!e.lineaPuesta()) { Actualizador.linea(Principal.this); return; }
            try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); e.aviso = "Busca Alexia Línea y actívala"; } catch (RuntimeException x) { e.aviso = "Este estéreo no abrió Accesibilidad"; }
        } }), fila());
        b.addView(boton("Abrir WiFi", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { try { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); } catch (RuntimeException x) { e.aviso = "Este estéreo no abrió el WiFi"; } } }), fila());
        b.addView(boton("Regresar", NORMAL, TEXTO, 22, new Runnable() { @Override public void run() { e.regresar(); } }), fila());
        TextView dv = texto(Mitad.diagnostico(), 14, SUAVE); dv.setGravity(Gravity.CENTER); b.addView(dv);
        f.addView(a, new LinearLayout.LayoutParams(0, -1, 3)); f.addView(b, new LinearLayout.LayoutParams(0, -1, 2));
        raiz.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
    }
    private TextView subtitulo;
    private Musica musica;

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        super.onRequestPermissionsResult(c, p, r);
        Enlazado e = Enlazado.actual;
        if (c == 4 && e != null) { e.medir(); if (!e.conGps()) e.aviso = "Sin ese permiso no hay velocidad ni red privada"; return; }
        if (c != 3 || e == null) return;
        if (r.length > 0 && r[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) e.orden("hablar"); else e.aviso = "Sin el micrófono no puedo escucharte";
    }

    /** Aurora de fondo, circulo grande al centro, musica abajo y botones en la orilla derecha. Mismas medidas que estereo.html. */
    private void controles(final Enlazado e) {
        final int W = raiz.getWidth(), H = raiz.getHeight();
        raiz.setPadding(0, 0, 0, 0);
        android.widget.FrameLayout f = new android.widget.FrameLayout(this);
        raiz.addView(f, new LinearLayout.LayoutParams(-1, -1));
        float u = Math.min(W / 1024f, H / 456f);
        final float u0 = u; final android.widget.FrameLayout f0 = f;
        orbe = new Orbe(this, true);
        orbe.lugar(W / 2f, (H - 60 * u) / 2, Math.min((H - 72 * u) / 2, W * .19f) / 1.24f, u); // todo el alto libre entre la orilla y los botones
        orbe.setContentDescription("Hablar con Alexia");
        orbe.setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, android.view.MotionEvent m) {
            boolean si = orbe.toca(m.getX(), m.getY());
            if (m.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) { if (si) orbe.golpe(); return si; }
            if (m.getActionMasked() == android.view.MotionEvent.ACTION_UP && si) { e.aviso = ""; e.orden("hablar"); }
            return true;
        } });
        en(f, orbe, 0, 0, W, H);
        // Arriba a la izquierda: el telefono conectado. Tocarlo es cambiar de telefono.
        Button tel = boton(e.nombre.isEmpty() ? "Elegir teléfono" : e.nombre, VIDRIO, 0xFFDBE9FF, 0, new Runnable() { @Override public void run() { e.menuTelefonos(); } });
        px(tel, 20 * u); tel.setSingleLine(true); tel.setEllipsize(TextUtils.TruncateAt.END); tel.setPadding(Math.round(12 * u), 0, Math.round(12 * u), 0); en(f, tel, 10 * u, 8 * u, 168 * u, 48 * u);
        // Junto al telefono: sol es de dia, luna es de noche. Se queda como lo dejes.
        cielo = new Simbolo(this, Simbolo.SOL); cielo.setBackground(fondo(VIDRIO)); cieloAntes = -1;
        cielo.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Enlazado.p(Principal.this).edit().putInt("luz", nocheAntes == 1 ? 1 : 2).apply(); h.removeCallbacks(refresco); h.post(refresco); } });
        en(f, cielo, 184 * u, 8 * u, 58 * u, 48 * u);
        // Señal de internet: verde buena, amarillo lenta, rojo sin internet.
        punto = new View(this);
        GradientDrawable pg = new GradientDrawable();
        pg.setShape(GradientDrawable.OVAL); pg.setColor(Senal.color(Senal.estado)); pg.setStroke(Math.max(1, Math.round(2 * u)), 0x66FFFFFF);
        punto.setBackground(pg);
        puntoAntes = 0;
        punto.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { e.aviso = Senal.dice(e.enlazado(), Senal.estado); } });
        en(f, punto, 246 * u, 20 * u, 24 * u, 24 * u);
        arriba = texto("", 0, TEXTO); arriba.setTypeface(Typeface.DEFAULT_BOLD); arriba.setMaxLines(4); arriba.setEllipsize(TextUtils.TruncateAt.END); arriba.setShadowLayer(6 * u, 0, u, 0xFF000000); px(arriba, 25 * u);
        en(f, arriba, 8 * u, 62 * u, 285 * u, 122 * u);
        abajo = texto("", 0, SUAVE); abajo.setMaxLines(3); abajo.setEllipsize(TextUtils.TruncateAt.END); abajo.setShadowLayer(6 * u, 0, u, 0xFF000000); px(abajo, 21 * u);
        en(f, abajo, 8 * u, 284 * u, 285 * u, 88 * u);
        // Solo aparece cuando hay version nueva.
        Button ac = nuevoActualizar(); px(ac, 18 * u); ac.setPadding(0, 0, 0, 0); ac.setVisibility(View.GONE); en(f, ac, 76 * u, H - 60 * u, 118 * u, 52 * u); ac.setMaxLines(2); px(ac, 14 * u);
        if (!Enlazado.puede(this)) {
            Button per = boton("⚠ Falta permiso: tócame (para Waze y la reversa)", 0xFFFFB703, OSCURO, 0, new Runnable() { @Override public void run() {
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (RuntimeException x) { e.aviso = "Este estéreo no tiene esa opción"; }
            } });
            px(per, 17 * u); per.setMaxLines(2); en(f, per, 10 * u, H - 128 * u, 270 * u, 56 * u);
        } else if (!Mando.permitido(this)) {
            Button per = boton("Permitir que Alexia maneje Spotify", 0xFFFFB703, OSCURO, 0, new Runnable() { @Override public void run() {
                android.widget.Toast.makeText(Principal.this, "Activa “Alexia Estéreo” y regresa. No leo tus notificaciones.", android.widget.Toast.LENGTH_LONG).show();
                try { startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); } catch (RuntimeException x) { e.aviso = "Este estéreo no tiene esa opción"; }
            } });
            px(per, 17 * u); per.setMaxLines(2); en(f, per, 10 * u, H - 128 * u, 270 * u, 56 * u);
        }
        vivo = boton("Platicar", VIDRIO, TEXTO, 0, new Runnable() { @Override public void run() { e.aviso = ""; if (e.fase == Enlazado.LISTO) e.orden("platicar"); else e.aviso = "Para platicar, elige arriba tu teléfono"; } });
        px(vivo, 18 * u); vivo.setPadding(0, 0, 0, 0); en(f, vivo, 274 * u, 8 * u, 104 * u, 48 * u); vvAntes = -1;
        // Musica de fondo: solo se ve mientras se platica en vivo.
        fondoCaja = new android.widget.FrameLayout(this); fondoCaja.setBackground(fondo(VIDRIO)); fondoCaja.setClickable(true); fondoCaja.setVisibility(View.GONE);
        en(f, fondoCaja, 10 * u, 284 * u, 284 * u, 76 * u);
        TextView fl = texto("Música de fondo", 0, TEXTO); px(fl, 17 * u); fl.setGravity(Gravity.CENTER); en(fondoCaja, fl, 0, 4 * u, 284 * u, 26 * u);
        barra = new android.widget.SeekBar(this); barra.setMax(100);
        barra.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar b, int n, boolean si) { }
            @Override public void onStartTrackingTouch(android.widget.SeekBar b) { moviendo = true; }
            @Override public void onStopTrackingTouch(android.widget.SeekBar b) { moviendo = false; e.fondo(b.getProgress()); }
        });
        en(fondoCaja, barra, 6 * u, 30 * u, 272 * u, 42 * u);
        final boolean sin = e.fase == Enlazado.SOLO; // sin telefono, estos dos son para poner musica
        remix = sin ? orden(e, "Buscar", "remix", VIDRIO, TEXTO, 0) : null;
        dj = orden(e, sin ? "Géneros" : "DJ", "dj", VIDRIO, TEXTO, 0);
        Button prod = boton("Productividad", VIDRIO, TEXTO, 0, new Runnable() { @Override public void run() { e.aviso = ""; e.productividad(); } });
        Button lla = boton("Llamadas", VIDRIO, TEXTO, 0, new Runnable() { @Override public void run() {
            abrirPanel(e, "llamadas", false);
        } });
        Button tra = boton("Traductor", VIDRIO, TEXTO, 0, new Runnable() { @Override public void run() {
            abrirPanel(e, "traductor", false);
        } });
        // Animar: baila y actua, o solo toma nota y busca. Arriba del traductor.
        anima = boton("", VIDRIO, TEXTO, 0, new Runnable() { @Override public void run() { if (Orbe.traje().isEmpty()) { e.aviso = "El círculo no baila. Elige un personaje en tu teléfono, en Diseñar"; return; } e.animar(!Orbe.animar); e.aviso = Orbe.animar ? "Animación activada" : "Sin animación: solo toma nota y busca"; } });
        animaAntes = -1;
        java.util.List<Button> lb = new java.util.ArrayList<Button>(java.util.Arrays.asList(lla, remix, dj, aqui(e, "Maps", "maps"), aqui(e, "Waze", "waze"), aqui(e, "Spotify", "spotify"), prod, anima, tra));
        lb.removeAll(java.util.Collections.singleton(null)); // se reparten todo el alto los que haya
        Button[] c = lb.toArray(new Button[0]);
        float a = (H - 16 * u - (c.length - 1) * 5 * u) / c.length;
        for (int k = 0; k < c.length; k++) { px(c[k], (c[k] == prod ? 18 : 21) * u); c[k].setPadding(0, 0, 0, 0); c[k].setSingleLine(true); en(f, c[k], W - 136 * u, 8 * u + k * (a + 5 * u), 128 * u, a); }
        // Version instalada, muy chica, en la esquina.
        TextView ve = texto("v" + Actualizador.version(this), 0, SUAVE); px(ve, 12 * u); ve.setPadding(0, 0, 0, 0); ve.setIncludeFontPadding(false); ve.setGravity(Gravity.LEFT | Gravity.BOTTOM);
        en(f, ve, 5 * u, H - 17 * u, 70 * u, 15 * u);
        float[][][] s = {Simbolo.ANTERIOR, Simbolo.PAUSA, Simbolo.SIGUIENTE};
        String[] n = {"Anterior", "Pausa", "Siguiente"};
        for (int k = 0; k < 3; k++) en(f, k == 1 ? pausa = (Simbolo) simbolo(e, s[k], n[k], fondo(VIDRIO)) : simbolo(e, s[k], n[k], fondo(VIDRIO)), W / 2f - 160 * u + k * 112 * u, H - 60 * u, 96 * u, 52 * u);
        // Salir: chica y transparente; solo se ilumina al tocarla.
        GradientDrawable r = new GradientDrawable();
        r.setShape(GradientDrawable.OVAL); r.setColor(0xFFFFFFFF);
        View salir = simbolo(e, Simbolo.CERRAR, "Cancelar", new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), null, r));
        salir.setAlpha(.6f);
        final float lado = 46 * u;
        en(f, salir, dentro(Enlazado.p(this).getFloat("x_x", 14f / 1024), W, lado), dentro(Enlazado.p(this).getFloat("x_y", 402f / 456), H, lado), lado, lado);
        moverla(salir, W, H, lado);
        verde = boton("Contestar", 0xFF1B8A4B, TEXTO, 0, new Runnable() { @Override public void run() { privado(e, "contesta"); } });
        rojo = boton("Colgar", 0xFFB3261E, TEXTO, 0, new Runnable() { @Override public void run() { privado(e, "colgar"); } });
        sobre = boton("", 0xFF1B8A4B, TEXTO, 0, new Runnable() { @Override public void run() { panel = "mensajes"; } });
        Button[] t = {verde, rojo, sobre};
        for (Button x : t) { px(x, 20 * u); x.setPadding(0, 0, 0, 0); x.setVisibility(View.GONE); }
        px(sobre, 16 * u);
        en(f, verde, 10 * u, 192 * u, 140 * u, 80 * u); en(f, rojo, 158 * u, 192 * u, 140 * u, 80 * u); en(f, sobre, 202 * u, H - 60 * u, 142 * u, 52 * u);
        salir.bringToFront();
        // Reloj grande, puros numeros sin recuadro. Se arrastra; al tocarlo salen los botones de tamaño.
        reloj = new Numeros(this, "hora_grande", "00:00", 84 * u, 770f / 1024, 58f / 456, W, H, 50 * u, new Numeros.Toque() { @Override public void es(Numeros n) {
            e.aviso = new java.text.SimpleDateFormat("EEEE d 'de' MMMM", new java.util.Locale("es", "MX")).format(new java.util.Date());
            medirReloj(f0, W, H, u0);
        } });
        f.addView(reloj);
        barraReloj = null;
    }
    /** Mas chico, mas grande, como estaba. Se quita solo. */
    private void medirReloj(final android.widget.FrameLayout f, int W, int H, float u) {
        final Runnable quita = new Runnable() { @Override public void run() { if (barraReloj != null) { f.removeView(barraReloj); barraReloj = null; } } };
        if (barraReloj != null) { quita.run(); return; }
        final android.widget.FrameLayout b = new android.widget.FrameLayout(this);
        b.setClickable(true); b.setBackground(fondo(0xF20B1730));
        String[] t = {"\u2212", "+", "Como estaba", "Listo"};
        for (int k = 0; k < 4; k++) {
            final int q = k;
            Button x = boton(t[k], VIDRIO, TEXTO, 0, new Runnable() { @Override public void run() { h.removeCallbacks(quita); if (q == 3) { quita.run(); return; } if (q == 2) reloj.normal(); else reloj.cambiar(q == 0 ? .87f : 1.15f); h.postDelayed(quita, 10000); } });
            px(x, (k < 2 ? 40 : 19) * u); x.setPadding(0, 0, 0, 0); en(b, x, (10 + k * 132) * u, 8 * u, 124 * u, 60 * u);
        }
        android.widget.FrameLayout.LayoutParams l = (android.widget.FrameLayout.LayoutParams) reloj.getLayoutParams();
        en(f, b, W / 2f - 270 * u, l.topMargin + l.height / 2 < H / 2 ? H - 150 * u : 66 * u, 540 * u, 76 * u);
        barraReloj = b;
        reloj.bringToFront();
        h.postDelayed(quita, 10000);
    }
    private android.widget.FrameLayout barraReloj;
    /** Solo los numeros. */
    static String horaSola(java.util.Calendar c, boolean de24) { return hora(c, de24).replaceAll(" .*", ""); }
    /** Llamadas y traductor necesitan el telefono. menu: hay que traer al frente a Alexia. */
    static void abrirPanel(Enlazado e, String cual, boolean menu) {
        e.aviso = "";
        boolean ll = cual.equals("llamadas");
        if (e.fase != Enlazado.LISTO) e.aviso = ll ? "Las llamadas salen de tu teléfono. Elígelo en pantalla completa." : "El traductor oye con tu teléfono. Elígelo en pantalla completa.";
        else if (!e.puedePrivado()) e.aviso = "Actualiza Alexia en tu teléfono para usar " + (ll ? "llamadas" : "el traductor");
        else if (menu) e.hacer(cual); else panel = cual;
    }
    private Button anima;
    private int animaAntes = -1;
    private Numeros reloj;
    private Simbolo cielo;
    private int cieloAntes = -1;
    /** Como la tenga puesta el estereo: 18:05 o 6:05 pm. */
    static String hora(java.util.Calendar c, boolean de24) { int k = c.get(java.util.Calendar.HOUR_OF_DAY), m = c.get(java.util.Calendar.MINUTE); return (de24 ? k : k % 12 == 0 ? 12 : k % 12) + ":" + (m < 10 ? "0" : "") + m + (de24 ? "" : k < 12 ? " am" : " pm"); }
    private View punto;
    private int puntoAntes = -1;
    static final int VIDRIO = 0xBD16284E;
    /** Posicion guardada como parte de la pantalla; nunca queda fuera de la orilla. */
    static float dentro(float parte, float total, float lado) { return Math.max(0, Math.min(total - lado, parte * total)); }
    /** Se arrastra con el dedo y ahi se queda; un toque normal sigue siendo salir. */
    private void moverla(final View b, final int W, final int H, final float lado) {
        b.setOnTouchListener(new View.OnTouchListener() {
            float ax, ay; int ox, oy; boolean movio;
            @Override public boolean onTouch(View v, android.view.MotionEvent m) {
                android.widget.FrameLayout.LayoutParams l = (android.widget.FrameLayout.LayoutParams) v.getLayoutParams();
                int a = m.getActionMasked();
                if (a == android.view.MotionEvent.ACTION_DOWN) { ax = m.getRawX(); ay = m.getRawY(); ox = l.leftMargin; oy = l.topMargin; movio = false; v.setPressed(true); }
                else if (a == android.view.MotionEvent.ACTION_MOVE) {
                    float dx = m.getRawX() - ax, dy = m.getRawY() - ay;
                    if (!movio && Math.abs(dx) + Math.abs(dy) > lado * .4f) { movio = true; v.setPressed(false); }
                    if (movio) { l.leftMargin = Math.round(dentro((ox + dx) / W, W, lado)); l.topMargin = Math.round(dentro((oy + dy) / H, H, lado)); v.setLayoutParams(l); }
                } else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                    v.setPressed(false);
                    if (movio) Enlazado.p(Principal.this).edit().putFloat("x_x", l.leftMargin / (float) W).putFloat("x_y", l.topMargin / (float) H).apply();
                    else if (a == android.view.MotionEvent.ACTION_UP) v.performClick();
                }
                return true;
            }
        });
    }
    private static void ver(View v, boolean si) { int n = si ? View.VISIBLE : View.GONE; if (v != null && v.getVisibility() != n) v.setVisibility(n); }
    static void privado(Enlazado e, String a) { try { e.privado(new org.json.JSONObject().put("a", a), null); } catch (org.json.JSONException x) { /* no pasa */ } }
    @Override public void onBackPressed() { if (panel.equals("codigo")) return; if (!panel.isEmpty()) panel = ""; else moveTaskToBack(true); }
    private View simbolo(final Enlazado e, float[][] forma, final String nombre, android.graphics.drawable.Drawable fondo) {
        Simbolo v = new Simbolo(this, forma);
        v.setBackground(fondo);
        v.setContentDescription(nombre);
        v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { boolean quieta = e.modo == 0; e.aviso = ""; e.orden(nombre.toLowerCase(java.util.Locale.ROOT)); if (quieta && nombre.equals("Cancelar")) moveTaskToBack(true); } });
        return v;
    }

    private Button aqui(final Enlazado e, String t, final String z) { return boton(t, VIDRIO, TEXTO, 0, new Runnable() { @Override public void run() { e.aviso = ""; e.hacer(z); } }); }
    void px(TextView t, float s) { t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, s); }
    void en(android.widget.FrameLayout f, View v, float x, float y, float w, float h) {
        android.widget.FrameLayout.LayoutParams l = new android.widget.FrameLayout.LayoutParams(Math.round(w), Math.round(h), Gravity.TOP | Gravity.LEFT);
        l.leftMargin = Math.round(x); l.topMargin = Math.round(y);
        f.addView(v, l);
    }

    private Button orden(final Enlazado e, String t, final String o, int f, int c, int s) { return boton(t, f, c, s, new Runnable() { @Override public void run() { e.aviso = ""; e.orden(o); } }); }
    private LinearLayout.LayoutParams fila() { return fila(1); }
    private LinearLayout.LayoutParams fila(int peso) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, peso); p.setMargins(dp(5), dp(5), dp(5), dp(5)); return p; }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    TextView texto(String s, int t, int c) { TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(c); v.setPadding(dp(6), dp(2), dp(6), dp(2)); return v; }
    RippleDrawable fondo(int c) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(14)); if (c == VIDRIO) g.setStroke(1, 0x33A0CDFF); return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null); }
    Button boton(String t, int f, int c, int s, final Runnable r) {
        Button b = new Button(this);
        b.setText(t); b.setAllCaps(false); b.setTextSize(s); b.setTextColor(c); b.setTypeface(Typeface.DEFAULT_BOLD); b.setBackground(fondo(f));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setPadding(dp(12), 0, dp(12), 0);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        return b;
    }
}
