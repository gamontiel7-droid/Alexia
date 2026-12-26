package com.axel.alexia.estereo;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Letras blancas sin fondo que se arrastran con el dedo. Un toque saca los botones para cambiarles el tamaño. */
final class Numeros extends TextView {
    static final float MENOR = .6f, MAYOR = 3.5f;
    interface Toque { void es(Numeros n); }
    final String k, muestra;
    private final SharedPreferences d;
    private final float base, px, py;
    private final int W, H;
    private final float minimo;
    private float ax, ay, ox, oy;
    private boolean movio, tocando;

    /** k: con que nombre se guarda. muestra: el texto mas ancho, para que el tamaño no brinque al cambiar el numero. base: tamaño normal en pixeles. px, py: centro normal, como parte de la pantalla. */
    Numeros(Context c, String k, String muestra, float base, float px, float py, int W, int H, float minimo, final Toque toque) {
        super(c);
        this.k = k; this.muestra = muestra; this.base = base; this.px = px; this.py = py; this.W = W; this.H = H; this.minimo = minimo;
        d = Enlazado.p(c);
        setTextColor(0xFFFFFFFF); setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL)); setGravity(Gravity.CENTER); setSingleLine(true); setIncludeFontPadding(false); setPadding(0, 0, 0, 0);
        setLayoutParams(new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.LEFT));
        setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { toque.es(Numeros.this); } });
        setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent m) { return arrastrar(m); } });
    }
    /** Lo que mide sin salirse de lo ancho. ancho1: lo que ocupa el texto por cada pixel de tamaño. */
    static float medida(float base, float veces, float ancho1, int W, int H) { return Math.max(8, Math.min(Math.min(base * veces, W * .96f / Math.max(.1f, ancho1)), H * .5f)); }
    /** Centro que deja todo el letrero dentro. */
    static float centro(float parte, float total, float lado) { return Math.max(lado / 2, Math.min(total - lado / 2, parte * total)); }
    float veces() { return d.getFloat(k + "_t", 1); }

    void poner(String t) { if (!t.contentEquals(getText())) { setText(chica(t)); if (!tocando) acomodar(); } }
    /** "km/h" va mas chico que el numero. */
    private static CharSequence chica(String t) { int i = t.indexOf(" km/h"); if (i < 0) return t; android.text.SpannableString s = new android.text.SpannableString(t); s.setSpan(new android.text.style.RelativeSizeSpan(CHICA), i, t.length(), 0); return s; }
    private static final float CHICA = .45f;
    private float ancho(String t) { int i = t.indexOf(" km/h"); return i < 0 ? getPaint().measureText(t) : getPaint().measureText(t, 0, i) + getPaint().measureText(t, i, t.length()) * CHICA; }
    void acomodar() {
        String t = getText().toString();
        if (t.isEmpty()) return;
        getPaint().setTextSize(100);
        float uno = Math.max(ancho(t), ancho(muestra)) / 100, s = medida(base, veces(), uno, W, H);
        setTextSize(TypedValue.COMPLEX_UNIT_PX, s);
        setShadowLayer(Math.max(2, s * .13f), 0, 1, 0x99000000);
        FrameLayout.LayoutParams l = (FrameLayout.LayoutParams) getLayoutParams();
        l.width = Math.round(Math.min(W, Math.max(minimo, uno * s + s * .35f)));
        l.height = Math.round(Math.max(minimo, s * 1.2f));
        l.leftMargin = Math.round(centro(d.getFloat(k + "_x", px), W, l.width) - l.width / 2f);
        l.topMargin = Math.round(centro(d.getFloat(k + "_y", py), H, l.height) - l.height / 2f);
        setLayoutParams(l);
    }
    void cambiar(float por) {
        // Si ya topo con lo ancho, se parte de lo que se ve y no de lo guardado.
        float v = Math.min(veces(), getTextSize() / base);
        if (por < 1) v = Math.max(MENOR, v * por); else v = Math.min(MAYOR, v * por);
        d.edit().putFloat(k + "_t", v).apply();
        acomodar();
    }
    void normal() { d.edit().remove(k + "_t").remove(k + "_x").remove(k + "_y").apply(); acomodar(); }

    private boolean arrastrar(MotionEvent m) {
        FrameLayout.LayoutParams l = (FrameLayout.LayoutParams) getLayoutParams();
        int a = m.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { ax = m.getRawX(); ay = m.getRawY(); ox = l.leftMargin; oy = l.topMargin; movio = false; tocando = true; }
        else if (a == MotionEvent.ACTION_MOVE) {
            float x = m.getRawX() - ax, y = m.getRawY() - ay;
            if (Math.abs(x) + Math.abs(y) > minimo * .3f) movio = true;
            if (movio) { l.leftMargin = Math.round(Math.max(0, Math.min(W - l.width, ox + x))); l.topMargin = Math.round(Math.max(0, Math.min(H - l.height, oy + y))); setLayoutParams(l); }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            if (movio) d.edit().putFloat(k + "_x", (l.leftMargin + l.width / 2f) / W).putFloat(k + "_y", (l.topMargin + l.height / 2f) / H).apply();
            else if (a == MotionEvent.ACTION_UP) performClick();
            tocando = false;
            acomodar();
        }
        return true;
    }
}
