package com.axel.alexia;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/** Botones, tarjetas y letras que comparten las pantallas de ajustes. */
abstract class Piezas extends Activity {
    static final int FONDO = 0xFF0B1220, TARJETA = 0xFF162138, TEXTO = 0xFFEEF4FF, SUAVE = 0xFFB6C5DE, AZUL = 0xFF19B6D9, AMBAR = 0xFFFFB703;
    // ---------- Piezas ----------
    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    LinearLayout columna() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    TextView texto(String s, int t, int c) { TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(c); v.setPadding(0, dp(4), 0, dp(4)); return v; }
    LinearLayout.LayoutParams alto() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(10);
        return p;
    }
    LinearLayout tarjeta(LinearLayout l, String t) {
        LinearLayout c = columna();
        GradientDrawable g = new GradientDrawable();
        g.setColor(TARJETA);
        g.setCornerRadius(dp(18));
        c.setBackground(g);
        c.setPadding(dp(18), dp(14), dp(18), dp(18));
        TextView v = texto(t, 20, TEXTO);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        c.addView(v);
        LinearLayout.LayoutParams p = alto();
        p.topMargin = dp(18);
        l.addView(c, p);
        return c;
    }
    Button boton(String t, final Runnable r) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setTextColor(TEXTO);
        b.setMinHeight(dp(56));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF2A3B5C);
        g.setCornerRadius(dp(14));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null));
        if (r != null) b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        return b;
    }
    EditText campo(String s) {
        EditText e = new EditText(this);
        e.setHint(s);
        e.setHintTextColor(0xFF8FA1C0);
        e.setTextColor(TEXTO);
        e.setTextSize(18);
        e.setSingleLine(true);
        e.setMinHeight(dp(52));
        e.setBackgroundTintList(ColorStateList.valueOf(AZUL));
        return e;
    }
    Switch interruptor(String t, final String clave, boolean def) {
        Switch s = new Switch(this);
        s.setText(t);
        s.setTextSize(17);
        s.setTextColor(TEXTO);
        s.setMinHeight(dp(52));
        s.setChecked(Datos.p(this).getBoolean(clave, def));
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { @Override public void onCheckedChanged(CompoundButton b, boolean v) {
            Datos.p(Piezas.this).edit().putBoolean(clave, v).apply();
        } });
        return s;
    }
    void aviso(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    void ir(Intent i) { try { startActivity(i); } catch (RuntimeException e) { aviso("Tu teléfono no abrió esa pantalla"); } }
    Button gira(final String clave, final String[] n) {
        final Button b = boton("", null);
        b.setText(n[Math.min(n.length - 1, Datos.p(this).getInt(clave, 0))]);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            int k = (Datos.p(Piezas.this).getInt(clave, 0) + 1) % n.length;
            Datos.p(Piezas.this).edit().putInt(clave, k).apply();
            b.setText(n[k]);
        } });
        return b;
    }
    boolean tiene(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    volatile Thread grabador;
    private final Handler hp = new Handler(Looper.getMainLooper());
    void decirEn(final TextView t, final String s) { hp.post(new Runnable() { @Override public void run() { t.setText(s); } }); }

    /** Graba 5 veces la palabra; detecta sola cuando empiezas y cuando terminas. */
    List<short[]> grabar5(String n, TextView t, Thread yo, boolean frase) throws Exception {
        List<short[]> l = new java.util.ArrayList<short[]>();
        Thread.sleep(700);
        int min = android.media.AudioRecord.getMinBufferSize(16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT);
        android.media.AudioRecord r = new android.media.AudioRecord(android.media.MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 32000));
        try {
            if (r.getState() != android.media.AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("El micrófono está ocupado. Intenta otra vez.");
            r.startRecording();
            Escucha e = frase ? Escucha.frase() : new Escucha();
            short[] b = new short[320];
            long fin = System.currentTimeMillis() + 90000;
            decirEn(t, "Di: “" + n + "”\n1 de 5");
            while (l.size() < 5) {
                if (grabador != yo) return l;
                if (System.currentTimeMillis() > fin) throw new IllegalStateException("No te escuché bien. Intenta otra vez, más cerca del teléfono.");
                int k = 0;
                while (k < b.length) { int q = r.read(b, k, b.length - k); if (q <= 0) throw new java.io.IOException("microfono"); k += q; }
                short[] p = e.oir(b);
                if (p == null) continue;
                p = frase ? Nombre.recortarFrase(p) : Nombre.recortar(p);
                if (p == null) { decirEn(t, (frase ? "Dila completa y de corrido.\n" : "Esa no salió clara.\n") + "Di solo: “" + n + "”\n" + (l.size() + 1) + " de 5"); continue; }
                l.add(p);
                if (l.size() < 5) decirEn(t, "✔ Bien. Otra vez:\n“" + n + "”\n" + (l.size() + 1) + " de 5");
            }
        } finally { try { r.stop(); } catch (RuntimeException e) { /* no empezo */ } r.release(); }
        return l;
    }

}
