package com.axel.alexia;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Hablarle a Alexia por escrito. Aqui nunca contesta con voz: solo letras. */
final class Escribir extends LinearLayout {
    private static final int TEXTO = 0xFFEEF4FF, SUAVE = 0xFFB6C5DE;
    private final Pantalla p;
    private final LinearLayout globos;
    private final ScrollView rollo;
    private final EditText campo;
    private int vista = -1;

    Escribir(Pantalla p) {
        super(p);
        this.p = p;
        setOrientation(VERTICAL);
        setBackgroundColor(0xFF0B1220);
        setClickable(true);
        setPadding(dp(12), dp(8), dp(12), dp(10));
        LinearLayout a = new LinearLayout(p);
        a.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = letra("Escríbele a Alexia", 22, TEXTO);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        a.addView(t, new LayoutParams(0, dp(52), 1));
        Simbolo x = new Simbolo(p, Simbolo.CERRAR);
        x.setAlpha(.7f); x.setContentDescription("Cerrar");
        x.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { Escribir.this.p.escribir(false); } });
        a.addView(x, new LayoutParams(dp(48), dp(48)));
        addView(a);
        rollo = new ScrollView(p);
        rollo.setFillViewport(true);
        globos = new LinearLayout(p);
        globos.setOrientation(VERTICAL);
        globos.setGravity(Gravity.BOTTOM);
        rollo.addView(globos);
        addView(rollo, new LayoutParams(-1, 0, 1));
        LinearLayout b = new LinearLayout(p);
        b.setGravity(Gravity.CENTER_VERTICAL);
        campo = new EditText(p);
        campo.setHint("Escribe aquí"); campo.setHintTextColor(0xFF8FA1C0); campo.setTextColor(TEXTO); campo.setTextSize(19);
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        campo.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        campo.setBackground(caja(0xFF14233F)); campo.setPadding(dp(16), dp(10), dp(16), dp(10));
        campo.setOnEditorActionListener(new TextView.OnEditorActionListener() { @Override public boolean onEditorAction(TextView v, int k, KeyEvent e) { if (k == EditorInfo.IME_ACTION_SEND || e != null && e.getKeyCode() == KeyEvent.KEYCODE_ENTER && e.getAction() == KeyEvent.ACTION_DOWN) { mandar(); return true; } return false; } });
        b.addView(campo, new LayoutParams(0, dp(56), 1));
        Simbolo m = new Simbolo(p, Simbolo.PLAY);
        m.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), caja(0xFF1F5FA8), null)); m.setContentDescription("Mandar");
        m.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { mandar(); } });
        LayoutParams l = new LayoutParams(dp(60), dp(56)); l.leftMargin = dp(8);
        b.addView(m, l);
        LayoutParams lb = new LayoutParams(-1, -2); lb.topMargin = dp(8);
        addView(b, lb);
    }

    void abrir() {
        campo.requestFocus();
        postDelayed(new Runnable() { @Override public void run() { InputMethodManager i = teclado(); if (i != null) i.showSoftInput(campo, 0); } }, 200);
    }
    void cerrar() { InputMethodManager i = teclado(); if (i != null) i.hideSoftInputFromWindow(getWindowToken(), 0); campo.clearFocus(); }
    private InputMethodManager teclado() { return (InputMethodManager) p.getSystemService(Context.INPUT_METHOD_SERVICE); }

    private void mandar() {
        String s = campo.getText().toString().trim();
        if (s.isEmpty()) return;
        Voz v = Voz.actual;
        if (v == null || v.fingida) { p.avisar("Primero enciende a Alexia con el círculo"); return; }
        campo.setText("");
        v.escribir(s);
    }

    void vuelta(Voz v) {
        int n = v == null ? 0 : v.charlaVez * 4 + (v.modoOrbe() == 2 && v.mudo ? 1 : 0);
        if (n == vista) return;
        vista = n;
        globos.removeAllViews();
        List<String[]> l = v == null ? new java.util.ArrayList<String[]>() : v.charla();
        if (l.isEmpty()) {
            TextView t = letra(v == null ? "Alexia está apagada." : "Te contesto solo con letras, sin voz.\n\nPrueba: pon cumbias, anota 200 de gasolina, llévame al Zócalo, o pregúntame lo que quieras.", 18, SUAVE);
            t.setGravity(Gravity.CENTER);
            globos.addView(t, new LayoutParams(-1, -2));
        }
        for (String[] x : l) globo(x[1], x[0].equals("yo"));
        if (n % 4 == 1) globo("…", false);
        rollo.post(new Runnable() { @Override public void run() { rollo.fullScroll(FOCUS_DOWN); campo.requestFocus(); } });
    }
    private void globo(String s, boolean mio) {
        TextView t = letra(s, 19, TEXTO);
        t.setBackground(caja(mio ? 0xFF1F5FA8 : 0xFF1B2A47));
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        t.setMaxWidth(Math.round(getResources().getDisplayMetrics().widthPixels * .8f));
        t.setTextIsSelectable(true);
        LayoutParams l = new LayoutParams(-2, -2);
        l.gravity = mio ? Gravity.RIGHT : Gravity.LEFT;
        l.topMargin = dp(8);
        globos.addView(t, l);
    }
    private TextView letra(String s, int t, int c) { TextView v = new TextView(p); v.setText(s); v.setTextSize(t); v.setTextColor(c); return v; }
    private GradientDrawable caja(int c) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(18)); return g; }
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
}
