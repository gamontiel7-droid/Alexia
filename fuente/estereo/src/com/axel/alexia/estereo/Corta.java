package com.axel.alexia.estereo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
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

/** Alexia en media pantalla: circulo, lo que suena y los tres botones de musica. La usan la division de verdad y la que va encima. */
final class Corta {
    static final int VIDRIO = 0xE016284E, TEXTO = 0xFFEEF4FF;
    private final Context c;
    private final Enlazado e;
    private final float u;
    private final Orbe orbe;
    private final Simbolo pausa;
    private final TextView letrero;
    private Button dj, remix;
    private Numeros hora, km;
    private Button vivo;
    private int vivoAntes = -1;
    private GradientDrawable redondo(boolean si) { GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(si ? 0xFF6C3BD1 : VIDRIO); g.setStroke(Math.max(1, Math.round(1.5f * u)), si ? 0xFFD9C8FF : 0x66A0CDFF); return g; }
    private boolean numeros;
    private final FrameLayout f;
    private final int W, H;
    private FrameLayout barra;
    private long barraHasta = 0;
    private final Button grande;
    /** Esta encima de Waze porque la division no salio: el boton grande sirve para volver a intentarla. */
    void dividir() { grande.setText("Dividir pantalla"); }
    private int djAntes = -1, rxAntes = -1;

    Corta(Context c, final Enlazado e, FrameLayout f, int W, int H, Runnable completa, Runnable cerrar, Runnable lado) {
        this.c = c; this.e = e; this.f = f; this.W = W; this.H = H;
        u = medida(W, H, lado == null);
        orbe = new Orbe(c, true);
        orbe.paso = 85;
        boolean extra = lado == null; // dividida: con hora arriba del circulo y velocidad abajo
        float r = radio(W, H, extra), y0 = extra ? 122 * u : 62 * u, y1 = H - (extra ? 164 : 124) * u;
        orbe.lugar(W / 2f, (y0 + y1) / 2, r, u);
        orbe.setContentDescription("Hablar con Alexia");
        orbe.setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent m) {
            boolean si = orbe.toca(m.getX(), m.getY());
            if (m.getActionMasked() == MotionEvent.ACTION_DOWN && si) orbe.golpe();
            if (m.getActionMasked() == MotionEvent.ACTION_UP && si) { e.aviso = ""; e.orden("hablar"); }
            return true;
        } });
        en(f, orbe, 0, 0, W, H);
        final Button b = boton("Pantalla completa", completa);
        grande = b;
        if (lado == null) { // dividida de verdad: solo estos tres
            float t = W - 36 * u;
            // Arriba, cual se queda con toda la pantalla: Alexia o el mapa.
            b.setText("Alexia completa"); b.setTextSize(TypedValue.COMPLEX_UNIT_PX, 15 * u); b.setPadding(0, 0, 0, 0);
            en(f, b, 10 * u, 8 * u, t * .32f, 48 * u);
            Button wz = boton(e.nombreUltima() + " completo", new Runnable() { @Override public void run() { e.soloMapa(); } });
            wz.setTextSize(TypedValue.COMPLEX_UNIT_PX, 15 * u); wz.setPadding(0, 0, 0, 0); wz.setBackground(fondo(0xE01673A8, u));
            en(f, wz, 16 * u + t * .32f, 8 * u, t * .32f, 48 * u);
            Button mu = boton("Música", new Runnable() { @Override public void run() { e.aviso = ""; e.orden("musica"); } });
            mu.setTextSize(TypedValue.COMPLEX_UNIT_PX, 15 * u); mu.setBackground(fondo(0xE01B8A4B, u));
            en(f, mu, 22 * u + t * .64f, 8 * u, t * .175f, 48 * u);
            Button me = boton("Menú", new Runnable() { @Override public void run() { menu(false); } });
            me.setTextSize(TypedValue.COMPLEX_UNIT_PX, 15 * u); me.setBackground(fondo(0xE06C3BD1, u));
            en(f, me, 28 * u + t * .815f, 8 * u, t * .175f, 48 * u);
            // Platica en vivo: circulo chico a la izquierda, morado mientras esta prendida.
            vivo = boton("En\nvivo", new Runnable() { @Override public void run() { e.aviso = ""; if (e.fase == Enlazado.LISTO) e.orden("platicar"); else e.aviso = "Para platicar, elige tu teléfono en pantalla completa"; } });
            vivo.setSingleLine(false); vivo.setMaxLines(2); vivo.setTextSize(TypedValue.COMPLEX_UNIT_PX, 15 * u); vivo.setIncludeFontPadding(false); vivo.setContentDescription("Platicar en vivo");
            en(f, vivo, 10 * u, 64 * u, 58 * u, 58 * u);
            Numeros.Toque toque = new Numeros.Toque() { @Override public void es(Numeros n) { if (n == km && !e.conGps()) e.permisoGps(); else medir(n); } };
            hora = new Numeros(c, "hora", "00:00", 62 * u, .5f, 90 * u / H, W, H, 50 * u, toque);
            km = new Numeros(c, "km", "188 km/h", 44 * u, .5f, 1 - 142 * u / H, W, H, 46 * u, toque);
            numeros = true;
        } else {
        en(f, b, 78 * u, 8 * u, W - 154 * u, 48 * u);
        Simbolo l = new Simbolo(c, Simbolo.LADO);
        l.setBackground(fondo(VIDRIO, u)); l.setContentDescription("Pasar al otro lado"); l.setOnClickListener(toque(lado));
        en(f, l, 10 * u, 8 * u, 60 * u, 48 * u);
        Simbolo x = new Simbolo(c, Simbolo.CERRAR);
        x.setAlpha(.7f); x.setContentDescription("Quitar"); x.setOnClickListener(toque(cerrar));
        en(f, x, W - 66 * u, 8 * u, 56 * u, 48 * u);
        Button me = boton("Menú", new Runnable() { @Override public void run() { menu(true); } });
        me.setBackground(fondo(0xE06C3BD1, u));
        en(f, me, 10 * u, 62 * u, 84 * u, 44 * u);
        }
        // El foco sale igual dividida o encima del mapa.
        punto = new View(c);
        GradientDrawable pg = new GradientDrawable(); pg.setShape(GradientDrawable.OVAL); pg.setColor(Senal.foco(e.enlazado(), Senal.estado)); pg.setStroke(Math.max(1, Math.round(2 * u)), 0x66FFFFFF); punto.setBackground(pg);
        punto.setOnClickListener(toque(new Runnable() { @Override public void run() { e.aviso = Senal.dice(e.enlazado(), Senal.estado); } }));
        en(f, punto, W - 34 * u, 68 * u, 22 * u, 22 * u);
        letrero = new TextView(c);
        letrero.setTextColor(TEXTO); letrero.setTextSize(TypedValue.COMPLEX_UNIT_PX, 19 * u); letrero.setGravity(Gravity.CENTER); letrero.setMaxLines(2); letrero.setEllipsize(TextUtils.TruncateAt.END); letrero.setShadowLayer(6 * u, 0, u, 0xFF000000);
        en(f, letrero, 10 * u, H - 122 * u, W - 20 * u, 54 * u);
        float[][][] s = {Simbolo.ANTERIOR, Simbolo.PAUSA, Simbolo.SIGUIENTE};
        String[] o = {"anterior", "pausa", "siguiente"};
        float a = (W - 40 * u) / 3;
        Simbolo p = null;
        for (int i = 0; i < 3; i++) {
            final String q = o[i];
            Simbolo z = new Simbolo(c, s[i]);
            z.setBackground(fondo(VIDRIO, u)); z.setContentDescription(q);
            if (i == 1) p = z;
            z.setOnClickListener(toque(new Runnable() { @Override public void run() { e.aviso = ""; e.orden(q); } }));
            en(f, z, 10 * u + i * (a + 10 * u), H - 62 * u, a, 54 * u);
        }
        pausa = p;
        if (numeros) { f.addView(hora); f.addView(km); } // hasta arriba, para poder agarrarlos donde esten
    }
    private FrameLayout cajon;
    private void cerrarMenu() { if (cajon != null) { f.removeView(cajon); cajon = null; dj = remix = null; } }
    /** Los mismos botones que en pantalla completa, en grande. encima: no esta dividida de verdad, sino sobre el mapa. */
    private void menu(final boolean encima) {
        if (cajon != null) { cerrarMenu(); return; }
        quitarBarra();
        cajon = new FrameLayout(c);
        cajon.setClickable(true);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xF80B1730); g.setCornerRadius(18 * u); g.setStroke(1, 0x66A0CDFF); cajon.setBackground(g);
        final boolean sin = e.fase == Enlazado.SOLO;
        String[][] z = {{"Llamadas", "llamadas"}, {"Música", "musica"}, {sin ? "Buscar" : "Remix", "remix"}, {sin ? "Géneros" : "DJ", "dj"}, {"Maps", "maps"}, {"Waze", "waze"}, {"Spotify", "spotify"}, {"Productividad", "productividad"}, {"Traductor", "traductor"}, {Orbe.traje().isEmpty() ? "Pantalla completa" : Orbe.animar ? "Animar: SÍ" : "Animar: NO", Orbe.traje().isEmpty() ? "menu" : "animar"}, {"Cerrar menú", ""}};
        float w = W - 20 * u, al = H - 72 * u, bw = (w - 30 * u) / 2, bh = (al - 70 * u) / 6;
        for (int i = 0; i < z.length; i++) {
            final String q = z[i][1];
            Button b = boton(z[i][0], new Runnable() { @Override public void run() {
                cerrarMenu();
                if (q.isEmpty()) return;
                e.aviso = "";
                if (q.equals("llamadas") || q.equals("traductor")) Principal.abrirPanel(e, q, encima);
                else if (q.equals("animar")) { e.animar(!Orbe.animar); e.aviso = Orbe.animar ? "Animación activada" : "Sin animación: solo toma nota y busca"; }
                else if (q.equals("menu")) grande.performClick();
                else if (q.equals("productividad")) e.productividad();
                else if (q.equals("maps") || q.equals("waze") || q.equals("spotify")) e.hacer(q);
                else e.orden(q);
            } });
            b.setTextSize(TypedValue.COMPLEX_UNIT_PX, 22 * u);
            if (q.equals("musica") || q.equals("animar") && Orbe.animar) b.setBackground(fondo(0xE01B8A4B, u));
            if (q.equals("dj")) { dj = b; djAntes = -1; } else if (q.equals("remix")) { remix = b; rxAntes = -1; }
            en(cajon, b, 10 * u + i % 2 * (bw + 10 * u), 10 * u + i / 2 * (bh + 10 * u), i == 10 ? w - 20 * u : bw, bh);
        }
        en(f, cajon, 10 * u, 62 * u, w, al);
    }

    /** Botones para el tamaño. Se quitan solos. */
    private void medir(final Numeros n) {
        quitarBarra();
        barra = new FrameLayout(c);
        barra.setClickable(true);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xF20B1730); g.setCornerRadius(18 * u); g.setStroke(1, 0x66A0CDFF); barra.setBackground(g);
        boolean esKm = n == km;
        float w = W - 20 * u, b = (w - 40 * u) / 3;
        TextView t = new TextView(c); t.setText(esKm ? "Velocidad: arrástrala para moverla" : "Reloj: arrástralo para moverlo"); t.setTextColor(TEXTO); t.setTextSize(TypedValue.COMPLEX_UNIT_PX, 17 * u); t.setGravity(Gravity.CENTER); t.setSingleLine(true);
        en(barra, t, 0, 4 * u, w, 30 * u);
        en(barra, tecla("\u2212", 40, n, .87f), 10 * u, 38 * u, (w - 30 * u) / 2, 62 * u);
        en(barra, tecla("+", 40, n, 1.15f), 20 * u + (w - 30 * u) / 2, 38 * u, (w - 30 * u) / 2, 62 * u);
        en(barra, boton("Como estaba", new Runnable() { @Override public void run() { n.normal(); espera(); } }), 10 * u, 108 * u, b, 46 * u);
        en(barra, boton(esKm ? "Reloj" : "Velocidad", new Runnable() { @Override public void run() { medir(n == km ? hora : km); } }), 20 * u + b, 108 * u, b, 46 * u);
        en(barra, boton("Listo", new Runnable() { @Override public void run() { quitarBarra(); } }), w - 10 * u - b, 108 * u, b, 46 * u);
        // Del lado contrario, para ver como va quedando.
        FrameLayout.LayoutParams l = (FrameLayout.LayoutParams) n.getLayoutParams();
        boolean arriba = l.topMargin + l.height / 2 < H / 2;
        en(f, barra, 10 * u, arriba ? H - 230 * u : 64 * u, w, 162 * u);
        n.bringToFront();
        espera();
    }
    private Button tecla(String t, int s, final Numeros n, final float por) { Button b = boton(t, new Runnable() { @Override public void run() { n.cambiar(por); espera(); } }); b.setTextSize(TypedValue.COMPLEX_UNIT_PX, s * u); return b; }
    private void espera() { barraHasta = android.os.SystemClock.elapsedRealtime() + 12000; }
    private void quitarBarra() { if (barra != null) { f.removeView(barra); barra = null; } }
    private Button boton(String t, Runnable r) { Button b = new Button(c); b.setText(t); b.setAllCaps(false); b.setSingleLine(true); b.setTextColor(TEXTO); b.setTypeface(Typeface.DEFAULT_BOLD); b.setTextSize(TypedValue.COMPLEX_UNIT_PX, 18 * u); b.setBackground(fondo(VIDRIO, u)); b.setPadding(0, 0, 0, 0); b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0); b.setOnClickListener(toque(r)); return b; }
    static float medida(int W, int H, boolean extra) { return Math.min(W / 430f, H / (extra ? 560f : 456f)); }
    /** Lo mas grande que quepa entre el boton de arriba y la cancion, sin tocar orillas. Crece y se achica con el ancho. */
    static float radio(int W, int H, boolean extra) { float u = medida(W, H, extra); return Math.min(W * .31f, (H - (extra ? 290 : 190) * u) / 2) / 1.24f; }

    private View punto;
    private int puntoAntes = 0;
    void vuelta() {
        if (punto != null) {
            Senal.medir(Solo.hayRed(c), android.os.SystemClock.elapsedRealtime());
            int fo = Senal.foco(e.enlazado(), Senal.estado); if (fo != puntoAntes) { puntoAntes = fo; ((GradientDrawable) punto.getBackground()).setColor(fo); punto.setContentDescription(Senal.dice(e.enlazado(), Senal.estado)); }
        }
        pausa.musica(e.sonando());
        if (hora != null) {
            String t = Principal.hora(java.util.Calendar.getInstance(), android.text.format.DateFormat.is24HourFormat(c)), k = e.velocidad();
            hora.poner(t); km.poner(k);
            // La primera vez salen solos los botones, para que se sepa que ahi estan.
            if (!Enlazado.p(c).getBoolean("medidas_vistas", false)) { Enlazado.p(c).edit().putBoolean("medidas_vistas", true).apply(); medir(hora); barraHasta += 18000; }
            if (barra != null && android.os.SystemClock.elapsedRealtime() > barraHasta) quitarBarra();
        }
        if (vivo != null && vivoAntes != (e.platica ? 1 : 0)) { vivoAntes = e.platica ? 1 : 0; vivo.setBackground(redondo(e.platica)); }
        if (dj != null && djAntes != (e.dj ? 1 : 0)) { djAntes = e.dj ? 1 : 0; dj.setBackground(fondo(e.dj ? 0xFF6C3BD1 : VIDRIO, u)); }
        if (remix != null && rxAntes != (e.remix ? 1 : 0)) { rxAntes = e.remix ? 1 : 0; remix.setBackground(fondo(e.remix ? 0xFF6C3BD1 : VIDRIO, u)); }
        orbe.modo(e.sinSenal ? Orbe.SIN_SENAL : e.modo);
        String t = !e.aviso.isEmpty() ? e.aviso : e.modo != 0 && !e.estado.isEmpty() ? e.estado : e.cancion.isEmpty() && e.fase == Enlazado.SOLO ? Principal.linea() : e.cancion;
        if (!t.contentEquals(letrero.getText())) letrero.setText(t);
    }
    static View.OnClickListener toque(final Runnable r) { return new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } }; }
    static RippleDrawable fondo(int c, float u) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(14 * u); g.setStroke(1, 0x33A0CDFF); return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null); }
    static void en(FrameLayout f, View v, float x, float y, float a, float b) { FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(Math.round(a), Math.round(b), Gravity.TOP | Gravity.LEFT); l.leftMargin = Math.round(x); l.topMargin = Math.round(y); f.addView(v, l); }
}
