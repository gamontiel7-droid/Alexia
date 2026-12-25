package com.axel.alexia.estereo;

import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

/** Pide el codigo de emergencia. Va cifrado al telefono, que es quien lo revisa. Al final siempre dice lo mismo. */
final class Codigo {
    static final String FIN = "Sistema de emergencia desactivado";
    private final Enlazado e;
    private final TextView arriba, puntos;
    private final FrameLayout teclas;
    private String n = "";
    private long fin = 0;

    Codigo(final Principal p, Enlazado e, LinearLayout raiz) {
        this.e = e;
        int W = raiz.getWidth(), H = raiz.getHeight();
        float u = Math.min(W / 1024f, H / 456f);
        raiz.setPadding(0, 0, 0, 0);
        FrameLayout f = new FrameLayout(p);
        raiz.addView(f, new LinearLayout.LayoutParams(-1, -1));
        arriba = p.texto("", 0, 0xFFEEF4FF); p.px(arriba, 32 * u); arriba.setGravity(Gravity.CENTER); arriba.setTypeface(Typeface.DEFAULT_BOLD);
        puntos = p.texto("", 0, 0xFFEEF4FF); p.px(puntos, 44 * u); puntos.setGravity(Gravity.CENTER);
        teclas = new FrameLayout(p);
        p.en(f, teclas, 0, 0, W, H);
        p.en(f, arriba, 20 * u, 100 * u, W / 2f - 40 * u, 130 * u);
        p.en(f, puntos, 20 * u, 230 * u, W / 2f - 40 * u, 80 * u);
        String[] k = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "Borrar", "0", "Aceptar"};
        float a = (W / 2f - 46 * u) / 3, b = (H - 48 * u) / 4;
        for (int i = 0; i < 12; i++) {
            final String t = k[i];
            Button q = p.boton(t, t.equals("Aceptar") ? 0xFF1B8A4B : Principal.NORMAL, 0xFFEEF4FF, 0, new Runnable() { @Override public void run() { tecla(t); } });
            p.px(q, (t.length() > 1 ? 24 : 38) * u); q.setPadding(0, 0, 0, 0);
            p.en(teclas, q, W / 2f + 10 * u + i % 3 * (a + 10 * u), 9 * u + i / 3 * (b + 10 * u), a, b);
        }
    }
    private void tecla(String t) {
        if (fin > 0) return;
        if (t.equals("Borrar")) { if (!n.isEmpty()) n = n.substring(0, n.length() - 1); }
        else if (t.equals("Aceptar")) {
            if (n.isEmpty()) return;
            try { e.privado(new JSONObject().put("a", "codigo").put("n", n), null); } catch (JSONException x) { return; }
            n = "";
            acabar();
        }
        else if (n.length() < 12) n += t;
        puntos.setText(n.replaceAll(".", "\u25cf "));
    }
    private void acabar() { fin = SystemClock.elapsedRealtime(); teclas.setVisibility(View.GONE); arriba.setText(FIN); puntos.setText(""); }
    /** Verdadero: ya se puede quitar. */
    boolean vuelta() {
        if (fin > 0) return SystemClock.elapsedRealtime() - fin > 2600 && e.auxilio == 0 || SystemClock.elapsedRealtime() - fin > 6000;
        if (e.auxilio == 0) acabar(); else { String s = "Ingresa tu c\u00f3digo: " + (e.auxilio - 1); if (!s.contentEquals(arriba.getText())) arriba.setText(s); }
        return false;
    }
}
