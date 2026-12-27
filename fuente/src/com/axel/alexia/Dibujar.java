package com.axel.alexia;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/** Para dibujar al personaje con el dedo: colores, pinceles, relleno, borrador y deshacer. */
public final class Dibujar extends Piezas {
    private static final int[] COLORES = {0xFF14101F, 0xFFFFFFFF, 0xFFE5383B, 0xFFFF8A3D, 0xFFFFD23F, 0xFF2FA866, 0xFF38C6E1, 0xFF3A86FF, 0xFF8A4BE0, 0xFFFF6FB1, 0xFF8A5A33, 0xFFF2C9A8, 0xFFC98E66, 0xFF6B4128};
    private int color = COLORES[0], modo = 0; // 0 pincel, 1 relleno, 2 borrador
    private float grueso = 10;
    private Hoja hoja;
    private final List<Button> modos = new ArrayList<Button>(), gruesos = new ArrayList<Button>();
    private final List<View> tintes = new ArrayList<View>();

    private final class Hoja extends View {
        final List<Trazo> l = new ArrayList<Trazo>(); private Trazo t; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path c = new Path();
        Hoja(Context x) { super(x); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); setBackgroundColor(0xFFF7F4EC); }
        @Override public boolean onTouchEvent(MotionEvent m) {
            float x = m.getX(), y = m.getY(), d = getResources().getDisplayMetrics().density; int a = m.getActionMasked();
            if (modo == 2) { if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).toca(x, y, 10 * d)) { l.remove(i); invalidate(); break; } return true; }
            if (a == MotionEvent.ACTION_DOWN) { t = new Trazo(color, grueso * d, modo == 1); l.add(t); t.punto(x, y); }
            else if (a == MotionEvent.ACTION_MOVE && t != null) { for (int i = 0; i < m.getHistorySize(); i++) t.punto(m.getHistoricalX(i), m.getHistoricalY(i)); t.punto(x, y); }
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { if (t != null && t.lleno && t.p.size() < 4) l.remove(t); t = null; }
            invalidate();
            return true;
        }
        @Override protected void onDraw(Canvas g) {
            for (Trazo q : l) {
                if (q.p.isEmpty()) continue;
                c.rewind(); c.moveTo(q.p.get(0)[0], q.p.get(0)[1]);
                if (q.p.size() == 1) c.lineTo(q.p.get(0)[0] + .1f, q.p.get(0)[1]);
                for (int i = 1; i < q.p.size(); i++) c.lineTo(q.p.get(i)[0], q.p.get(i)[1]);
                p.setColor(q.color); p.setStrokeWidth(q.lleno ? 3 : q.grueso); p.setStyle(q.lleno && q != t ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
                if (q.lleno && q != t) c.close();
                g.drawPath(c, p);
            }
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = columna(); l.setBackgroundColor(FONDO);
        l.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(dp(10), i.getSystemWindowInsetTop() + dp(6), dp(10), i.getSystemWindowInsetBottom() + dp(8)); return i; } });
        setContentView(l);
        LinearLayout a = new LinearLayout(this); a.setGravity(Gravity.CENTER_VERTICAL);
        a.addView(chico("Cancelar", new Runnable() { @Override public void run() { finish(); } }));
        a.addView(texto("Dibuja a tu asistente", 19, TEXTO), new LinearLayout.LayoutParams(0, -2, 1));
        a.addView(chico("Listo", new Runnable() { @Override public void run() { listo(); } }));
        l.addView(a);
        hoja = new Hoja(this);
        LinearLayout.LayoutParams h = new LinearLayout.LayoutParams(-1, 0, 1); h.topMargin = dp(6); l.addView(hoja, h);
        LinearLayout cs = new LinearLayout(this);
        for (final int q : COLORES) { final View v = new View(this); v.setTag(q); v.setContentDescription("Color"); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(46), dp(46)); p.rightMargin = dp(8); v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { color = q; if (modo == 2) modo = 0; pintar(); } }); tintes.add(v); cs.addView(v, p); }
        HorizontalScrollView r = new HorizontalScrollView(this); r.setHorizontalScrollBarEnabled(false); r.addView(cs); l.addView(r, alto());
        LinearLayout f = new LinearLayout(this);
        String[] m = {"Pincel", "Relleno", "Borrador"};
        for (int i = 0; i < 3; i++) { final int k = i; Button x = boton(m[i], new Runnable() { @Override public void run() { modo = k; if (k == 1) aviso("Encierra una figura y se rellena"); else if (k == 2) aviso("Toca el trazo que quieras quitar"); pintar(); } }); x.setTextSize(16); x.setPadding(0, 0, 0, 0); modos.add(x); f.addView(x, peso()); }
        l.addView(f, alto());
        LinearLayout g = new LinearLayout(this);
        final float[] an = {4, 10, 20}; String[] nn = {"Fino", "Medio", "Grueso"};
        for (int i = 0; i < 3; i++) { final float w = an[i]; Button x = boton(nn[i], new Runnable() { @Override public void run() { grueso = w; pintar(); } }); x.setTag(w); x.setTextSize(16); x.setPadding(0, 0, 0, 0); gruesos.add(x); g.addView(x, peso()); }
        Button d = boton("Deshacer", new Runnable() { @Override public void run() { if (!hoja.l.isEmpty()) { hoja.l.remove(hoja.l.size() - 1); hoja.invalidate(); } } }); d.setTextSize(16); d.setPadding(0, 0, 0, 0); g.addView(d, peso());
        l.addView(g, alto());
        pintar();
    }
    private LinearLayout.LayoutParams peso() { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.rightMargin = dp(6); return p; }
    private Button chico(String t, Runnable r) { Button b = boton(t, r); b.setTextSize(16); b.setMinWidth(0); b.setMinimumWidth(0); b.setPadding(dp(14), 0, dp(14), 0); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(50)); p.rightMargin = dp(8); b.setLayoutParams(p); return b; }
    private void pintar() {
        for (View v : tintes) { int c = (Integer) v.getTag(); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(c); g.setStroke(dp(c == color ? 4 : 1), c == color ? 0xFFFFC93C : 0x88FFFFFF); v.setBackground(g); }
        for (int i = 0; i < modos.size(); i++) modos.get(i).setAlpha(i == modo ? 1 : .5f);
        for (Button x : gruesos) x.setAlpha((Float) x.getTag() == grueso ? 1 : .5f);
    }
    private void listo() {
        if (hoja.l.isEmpty()) { aviso("Todavía no dibujas nada"); return; }
        new AlertDialog.Builder(this).setTitle("¿Qué hago con tu dibujo?").setItems(new String[]{"Convertirlo en caricatura parecida", "Usar mi dibujo tal cual", "Seguir dibujando"}, new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int k) {
            if (k == 0) {
                Bitmap b = Bitmap.createBitmap(hoja.getWidth(), hoja.getHeight(), Bitmap.Config.ARGB_8888); hoja.draw(new Canvas(b));
                Disenar.imagen = Disenar.jpeg(b); Disenar.esDibujo = true; finish();
            } else if (k == 1) new AlertDialog.Builder(Dibujar.this).setTitle("¿Tu dibujo ya trae cara?").setPositiveButton("Sí, ya trae", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface e, int w) { usar(true); } }).setNegativeButton("No, ponle ojos y boca", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface e, int w) { usar(false); } }).show();
        } }).show();
    }
    private void usar(boolean cara) {
        String s = Trazo.personaje(hoja.l, cara, "Mi dibujo");
        if (s.isEmpty()) { aviso("Dibújalo un poco más grande"); return; }
        Disenar.hecho = s; finish();
    }
    @Override public void onBackPressed() { if (hoja.l.isEmpty()) super.onBackPressed(); else new AlertDialog.Builder(this).setTitle("¿Salir sin guardar el dibujo?").setPositiveButton("Salir", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { finish(); } }).setNegativeButton("Seguir", null).show(); }
}
