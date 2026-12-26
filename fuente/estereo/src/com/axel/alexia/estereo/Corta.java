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
    private TextView hora, km;
    private int djAntes = -1, rxAntes = -1;

    Corta(Context c, final Enlazado e, FrameLayout f, int W, int H, Runnable completa, Runnable cerrar, Runnable lado) {
        this.c = c; this.e = e;
        u = medida(W, H, lado == null);
        orbe = new Orbe(c, true);
        boolean extra = lado == null; // dividida: con hora arriba del circulo y kilometros abajo
        float r = radio(W, H, extra), y0 = extra ? 122 * u : 62 * u, y1 = H - (extra ? 164 : 124) * u;
        orbe.lugar(W / 2f, (y0 + y1) / 2, r, u);
        orbe.setContentDescription("Hablar con Alexia");
        orbe.setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent m) {
            boolean si = orbe.toca(m.getX(), m.getY());
            if (m.getActionMasked() == MotionEvent.ACTION_UP && si) { e.aviso = ""; e.orden("hablar"); }
            return true;
        } });
        en(f, orbe, 0, 0, W, H);
        Button b = boton("Pantalla completa", completa);
        if (lado == null) { // dividida de verdad: solo estos tres
            float t = W - 36 * u;
            en(f, b, 10 * u, 8 * u, t * .48f, 48 * u);
            dj = boton("DJ", new Runnable() { @Override public void run() { e.aviso = ""; e.orden("dj"); } });
            en(f, dj, 18 * u + t * .48f, 8 * u, t * .22f, 48 * u);
            remix = boton("Remix", new Runnable() { @Override public void run() { e.aviso = ""; e.orden("remix"); } });
            en(f, remix, 26 * u + t * .7f, 8 * u, t * .3f, 48 * u);
            hora = numeros(46); en(f, hora, 0, 60 * u, W, 60 * u);
            km = numeros(25); en(f, km, 0, H - 160 * u, W, 38 * u);
            km.setOnClickListener(toque(new Runnable() { @Override public void run() { e.tocarKm(false); } }));
            km.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { e.tocarKm(true); return true; } });
        } else {
        en(f, b, 78 * u, 8 * u, W - 154 * u, 48 * u);
        Simbolo l = new Simbolo(c, Simbolo.LADO);
        l.setBackground(fondo(VIDRIO, u)); l.setContentDescription("Pasar al otro lado"); l.setOnClickListener(toque(lado));
        en(f, l, 10 * u, 8 * u, 60 * u, 48 * u);
        Simbolo x = new Simbolo(c, Simbolo.CERRAR);
        x.setAlpha(.7f); x.setContentDescription("Quitar"); x.setOnClickListener(toque(cerrar));
        en(f, x, W - 66 * u, 8 * u, 56 * u, 48 * u);
        }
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
    }
    private Button boton(String t, Runnable r) { Button b = new Button(c); b.setText(t); b.setAllCaps(false); b.setSingleLine(true); b.setTextColor(TEXTO); b.setTypeface(Typeface.DEFAULT_BOLD); b.setTextSize(TypedValue.COMPLEX_UNIT_PX, 18 * u); b.setBackground(fondo(VIDRIO, u)); b.setPadding(0, 0, 0, 0); b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0); b.setOnClickListener(toque(r)); return b; }
    /** Solo letras blancas, sin cuadro ni fondo. */
    private TextView numeros(int t) { TextView v = new TextView(c); v.setTextColor(0xFFFFFFFF); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, t * u); v.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL)); v.setGravity(Gravity.CENTER); v.setSingleLine(true); v.setIncludeFontPadding(false); v.setShadowLayer(6 * u, 0, u, 0x99000000); return v; }
    static float medida(int W, int H, boolean extra) { return Math.min(W / 430f, H / (extra ? 560f : 456f)); }
    /** Lo mas grande que quepa entre el boton de arriba y la cancion, sin tocar orillas. Crece y se achica con el ancho. */
    static float radio(int W, int H, boolean extra) { float u = medida(W, H, extra); return Math.min(W * .31f, (H - (extra ? 290 : 190) * u) / 2) / 1.24f; }

    void vuelta() {
        pausa.musica(e.sonando());
        if (hora != null) {
            String t = Principal.hora(java.util.Calendar.getInstance(), android.text.format.DateFormat.is24HourFormat(c)), k = e.kilometros();
            if (!t.contentEquals(hora.getText())) hora.setText(t);
            if (!k.contentEquals(km.getText())) km.setText(k);
        }
        if (dj != null && djAntes != (e.dj ? 1 : 0)) { djAntes = e.dj ? 1 : 0; dj.setBackground(fondo(e.dj ? 0xFF6C3BD1 : VIDRIO, u)); }
        if (remix != null && rxAntes != (e.remix ? 1 : 0)) { rxAntes = e.remix ? 1 : 0; remix.setBackground(fondo(e.remix ? 0xFF6C3BD1 : VIDRIO, u)); }
        orbe.modo(e.sinSenal ? Orbe.SIN_SENAL : e.modo);
        String t = !e.aviso.isEmpty() ? e.aviso : e.modo != 0 && !e.estado.isEmpty() ? e.estado : e.cancion;
        if (!t.contentEquals(letrero.getText())) letrero.setText(t);
    }
    static View.OnClickListener toque(final Runnable r) { return new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } }; }
    static RippleDrawable fondo(int c, float u) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(14 * u); g.setStroke(1, 0x33A0CDFF); return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null); }
    static void en(FrameLayout f, View v, float x, float y, float a, float b) { FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(Math.round(a), Math.round(b), Gravity.TOP | Gravity.LEFT); l.leftMargin = Math.round(x); l.topMargin = Math.round(y); f.addView(v, l); }
}
