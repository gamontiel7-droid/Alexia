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
    private static final float[][] MENOS = {{8, 20, 40, 20, 40, 28, 8, 28}}, MAS = {{8, 20, 40, 20, 40, 28, 8, 28}, {20, 8, 28, 8, 28, 40, 20, 40}};
    private final Pantalla p;
    private int W, H;
    private float u;
    private Orbe orbe;
    private TextView estado, cancion;
    private Button quien, donde, menu, ajustes, dj, remix;
    private FrameLayout cajon;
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
        float r = Math.min(W / 2f - 12 * u, H * .25f) / 1.24f, cy = y0 + 70 * u + r * 1.24f + 10 * u;
        orbe.lugar(mx, cy, r, u);
        orbe.setContentDescription("Hablar con Alexia");
        orbe.setOnTouchListener(new OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent m) {
            boolean si = orbe.toca(m.getX(), m.getY());
            if (m.getActionMasked() == MotionEvent.ACTION_DOWN) { if (!si && cajon.getVisibility() == VISIBLE) cajon.setVisibility(GONE); return si; }
            if (m.getActionMasked() == MotionEvent.ACTION_UP && si) p.tocarCirculo();
            return true;
        } });
        en(this, orbe, 0, 0, W, H);
        quien = boton("", 16, new Runnable() { @Override public void run() { Voz v = Voz.actual; if (v == null || v.pausada()) p.tocarCirculo(); } });
        quien.setMaxLines(2); en(this, quien, 12 * u, y0 + 10 * u, W - 24 * u - 146 * u, 50 * u);
        donde = boton("", 15, new Runnable() { @Override public void run() { p.elegirMusica(); } });
        donde.setMaxLines(2); en(this, donde, W - 148 * u, y0 + 10 * u, 136 * u, 50 * u);
        float bajo = H - abajo();
        estado = letra(22, TEXTO); estado.setTypeface(Typeface.DEFAULT_BOLD); estado.setMaxLines(3);
        float ty = cy + r * 1.24f + 10 * u, fila = bajo - 196 * u;
        en(this, estado, 16 * u, ty, W - 32 * u, Math.max(40 * u, (fila - ty) * .6f));
        cancion = letra(16, SUAVE); cancion.setMaxLines(2);
        en(this, cancion, 16 * u, ty + (fila - ty) * .6f, W - 32 * u, Math.max(20 * u, (fila - ty) * .38f));
        float[][][] s = {MENOS, Simbolo.ANTERIOR, Simbolo.PAUSA, Simbolo.SIGUIENTE, MAS};
        String[] n = {"Bajar volumen", "Anterior", "Pausa", "Siguiente", "Subir volumen"}, o = {"baja", "anterior", "pausa", "siguiente", "sube"};
        float an = 68 * u, x0 = mx - (5 * an + 4 * 8 * u) / 2;
        for (int i = 0; i < 5; i++) { final String q = o[i]; Simbolo z = new Simbolo(p, s[i]); z.setBackground(fondo(VIDRIO)); z.setContentDescription(n[i]); z.setOnClickListener(toque(new Runnable() { @Override public void run() { p.orden(q); } })); en(this, z, x0 + i * (an + 8 * u), fila, an, 58 * u); }
        menu = boton("Menú", 18, new Runnable() { @Override public void run() { cajon.setVisibility(cajon.getVisibility() == VISIBLE ? GONE : VISIBLE); } });
        en(this, menu, x0, bajo - 128 * u, 5 * an + 32 * u, 52 * u);
        ajustes = boton("Ajustes", 18, new Runnable() { @Override public void run() { p.verAjustes(true); } });
        en(this, ajustes, x0, bajo - 66 * u, 5 * an + 32 * u, 52 * u);
        // Pestaña con lo demas: tapa los botones de abajo solo mientras esta abierta.
        cajon = new FrameLayout(p);
        cajon.setClickable(true);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xF20B1730); g.setCornerRadius(20 * u); g.setStroke(1, 0x33A0CDFF); cajon.setBackground(g);
        float cw = 5 * an + 32 * u, b = (cw - 32 * u) / 2;
        en(this, cajon, x0, bajo - 128 * u - 276 * u, cw, 268 * u);
        dj = de("DJ", "dj"); remix = de("Remix", "remix");
        Button[] l = {dj, remix, boton("Llamadas", 18, new Runnable() { @Override public void run() { p.ir(new Intent(Intent.ACTION_DIAL)); } }), boton("WhatsApp", 18, new Runnable() { @Override public void run() { p.abrirApp("com.whatsapp", "WhatsApp"); } }),
                boton("Spotify", 18, new Runnable() { @Override public void run() { p.abrirApp(Voz.SPOTIFY, "Spotify"); } }), de("Waze", "waze"), de("Maps", "maps"), de("Productividad", "productividad")};
        for (int i = 0; i < 8; i++) en(cajon, l[i], 12 * u + i % 2 * (b + 8 * u), 12 * u + i / 2 * 62 * u, b, 54 * u);
        cajon.setVisibility(GONE);
        velo = new View(p); velo.setBackgroundColor(0xFF000000); velo.setAlpha(noche); en(this, velo, 0, 0, W, H);
        salir();
        vuelta(Voz.actual, false);
    }
    private float arriba() { return android.os.Build.VERSION.SDK_INT >= 23 && getRootWindowInsets() != null ? getRootWindowInsets().getSystemWindowInsetTop() : 0; }
    private float abajo() { return android.os.Build.VERSION.SDK_INT >= 23 && getRootWindowInsets() != null ? getRootWindowInsets().getSystemWindowInsetBottom() : 0; }

    /** X transparente que se acomoda con el dedo. */
    private void salir() {
        final SharedPreferences d = Datos.p(p);
        final float lado = 46 * u;
        Simbolo x = new Simbolo(p, Simbolo.CERRAR);
        x.setAlpha(.6f); x.setContentDescription("Cancelar o salir");
        en(this, x, dentro(d.getFloat("x_x", .86f), W, lado), dentro(d.getFloat("x_y", .56f), H, lado), lado, lado);
        x.setOnTouchListener(new OnTouchListener() {
            float ax, ay; int ox, oy; boolean movio;
            @Override public boolean onTouch(View v, MotionEvent m) {
                LayoutParams l = (LayoutParams) v.getLayoutParams();
                int a = m.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) { ax = m.getRawX(); ay = m.getRawY(); ox = l.leftMargin; oy = l.topMargin; movio = false; }
                else if (a == MotionEvent.ACTION_MOVE) {
                    float dx = m.getRawX() - ax, dy = m.getRawY() - ay;
                    if (Math.abs(dx) + Math.abs(dy) > lado * .4f) movio = true;
                    if (movio) { l.leftMargin = Math.round(dentro((ox + dx) / W, W, lado)); l.topMargin = Math.round(dentro((oy + dy) / H, H, lado)); v.setLayoutParams(l); }
                } else if (a == MotionEvent.ACTION_UP) {
                    if (movio) d.edit().putFloat("x_x", l.leftMargin / (float) W).putFloat("x_y", l.topMargin / (float) H).apply();
                    else if (Voz.actual != null && Voz.actual.ocupada()) Voz.actual.cancelar();
                    else p.moveTaskToBack(true);
                }
                return true;
            }
        });
    }
    static float dentro(float parte, float total, float lado) { return Math.max(0, Math.min(total - lado, parte * total)); }

    boolean cerrarMenu() { if (cajon == null || cajon.getVisibility() != VISIBLE) return false; cajon.setVisibility(GONE); return true; }

    void vuelta(Voz v, boolean falta) {
        if (estado == null) return;
        boolean apagada = v == null, pausa = v != null && v.pausada();
        orbe.modo(apagada || pausa ? Orbe.SIN_SENAL : v.modoOrbe());
        poner(quien, Datos.nombre(p) + "\n" + (apagada ? "Apagada: toca para encender" : pausa ? "Activa en " + v.pausadaPor : "Activa aquí"));
        poner(donde, "Suena en\n" + (v != null && v.musicaEstereo() ? "el estéreo" : "el teléfono"));
        String t = apagada ? "Toca para encender" : pausa ? "Toca para usarla aquí" : v.estadoTexto();
        poner(estado, !apagada && !pausa && v.modoOrbe() == 0 && t.startsWith("Di ") ? "" : t);
        poner(cancion, v == null || v.cancion().isEmpty() ? "" : "Suena: " + v.cancion());
        boolean ac = Actualizador.hay(p);
        String clave = (v != null && v.enDj()) + "" + (v != null && v.enRemix()) + falta + ac;
        if (!clave.equals(antes)) {
            antes = clave;
            dj.setBackground(fondo(v != null && v.enDj() ? MORADO : VIDRIO)); remix.setBackground(fondo(v != null && v.enRemix() ? MORADO : VIDRIO));
            ajustes.setText(ac ? "Ajustes: hay versión nueva" : falta ? "Ajustes: falta un permiso" : "Ajustes"); ajustes.setTextColor(ac || falta ? AMBAR : TEXTO);
        }
        int modo = Datos.p(p).getInt("luz", 0);
        float n = Noche.ahora(modo) ? .5f : 0;
        if (n != noche) { noche = n; velo.animate().alpha(n).setDuration(1200); }
    }

    private Button de(String t, final String o) { return boton(t, 18, new Runnable() { @Override public void run() { p.orden(o); } }); }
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
