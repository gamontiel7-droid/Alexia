package com.axel.alexia;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Agua y caminar: tu meta de vasos y de pasos, con lo que llevas hoy. Alexia te va preguntando y registrando. */
public final class Agua extends Piezas {
    private TextView aguaTxt, pasosTxt;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this); s.setBackgroundColor(FONDO); LinearLayout l = columna(); l.setPadding(dp(16), dp(16), dp(16), dp(30)); s.addView(l);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(s);
        TextView t = texto("Agua y caminar", 27, TEXTO); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); l.addView(t);

        LinearLayout a = tarjeta(l, "Mi agua de hoy");
        aguaTxt = texto("", 22, TEXTO); a.addView(aguaTxt);
        LinearLayout fa = new LinearLayout(this);
        fa.addView(boton("− vaso", new Runnable() { @Override public void run() { Bienestar.tomar(Agua.this, -1); ver(); } }), new LinearLayout.LayoutParams(0, -2, 1));
        fa.addView(boton("＋ Me tomé un vaso", new Runnable() { @Override public void run() { Bienestar.tomar(Agua.this, 1); ver(); festejo(Bienestar.metaAgua(Agua.this)); } }), new LinearLayout.LayoutParams(0, -2, 2));
        a.addView(fa, alto());
        final EditText mv = campo("Vasos al día, por ejemplo: 8"), ml = campo("Mililitros por vaso, por ejemplo: 250");
        mv.setInputType(InputType.TYPE_CLASS_NUMBER); ml.setInputType(InputType.TYPE_CLASS_NUMBER);
        mv.setText(String.valueOf(Bienestar.metaVasos(this))); ml.setText(String.valueOf(Bienestar.mlVaso(this)));
        a.addView(texto("Mi meta de vasos", 15, SUAVE)); a.addView(mv); a.addView(texto("Cuánto cabe en mi vaso (ml)", 15, SUAVE)); a.addView(ml);
        a.addView(boton("Guardar mi meta de agua", new Runnable() { @Override public void run() { try { int v = Integer.parseInt(mv.getText().toString().trim()), m = Integer.parseInt(ml.getText().toString().trim()); if (v < 1 || v > 30 || m < 50 || m > 2000) throw new NumberFormatException(); Datos.p(Agua.this).edit().putInt("bien_meta_vasos", v).putInt("bien_ml_vaso", m).apply(); aviso("Guardado"); ver(); } catch (NumberFormatException e) { aviso("Revisa los números"); } } }), alto());

        LinearLayout pa = tarjeta(l, "Mis pasos de hoy");
        pasosTxt = texto("", 22, TEXTO); pa.addView(pasosTxt);
        final EditText mp = campo("Pasos al día, por ejemplo: 6000"); mp.setInputType(InputType.TYPE_CLASS_NUMBER); mp.setText(String.valueOf(Bienestar.metaPasos(this)));
        pa.addView(texto("Mi meta de pasos", 15, SUAVE)); pa.addView(mp);
        pa.addView(boton("Guardar mi meta de pasos", new Runnable() { @Override public void run() { try { int v = Integer.parseInt(mp.getText().toString().trim()); if (v < 0 || v > 60000) throw new NumberFormatException(); Datos.p(Agua.this).edit().putInt("bien_meta_pasos", v).apply(); aviso("Guardado"); ver(); } catch (NumberFormatException e) { aviso("Revisa el número"); } } }), alto());
        if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED)
            pa.addView(boton("Permitir contar mis pasos", new Runnable() { @Override public void run() { requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, 31); } }), alto());

        LinearLayout r = tarjeta(l, "Recordatorios");
        r.addView(texto("Alexia te pregunta cada rato si ya tomaste agua o te invita a moverte, hasta que llegues a tu meta del día.", 16, SUAVE));
        r.addView(interruptor("Recordarme tomar agua", "bien_rec_agua", false));
        r.addView(interruptor("Recordarme caminar o moverme", "bien_rec_caminar", false));
        final EditText cada = campo("Cada cuántos minutos, por ejemplo: 60"); cada.setInputType(InputType.TYPE_CLASS_NUMBER); cada.setText(String.valueOf(Bienestar.cadaMin(this)));
        r.addView(texto("Cada cuántos minutos", 15, SUAVE)); r.addView(cada);
        r.addView(boton("Guardar", new Runnable() { @Override public void run() { try { int v = Integer.parseInt(cada.getText().toString().trim()); if (v < 20 || v > 600) throw new NumberFormatException(); Datos.p(Agua.this).edit().putInt("bien_cada", v).apply(); aviso("Guardado"); } catch (NumberFormatException e) { aviso("Pon entre 20 y 600"); } } }), alto());
        l.addView(texto("También por voz: “ya tomé agua”, “¿cuánta agua llevo?”, “¿cuántos pasos llevo?”.", 15, SUAVE));
    }
    private void festejo(boolean meta) { if (meta) { aviso("¡Meta cumplida! 💧"); if (Voz.actual != null) Voz.actual.leer("¡Felicidades! Ya llegaste a tu meta de agua de hoy."); } }
    private void ver() { aguaTxt.setText(Bienestar.diceAgua(this)); aguaTxt.setTextColor(Bienestar.metaAgua(this) ? 0xFF54D98C : TEXTO); pasosTxt.setText(Bienestar.dicePasos(this)); pasosTxt.setTextColor(Bienestar.metaCaminar(this) ? 0xFF54D98C : TEXTO); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { super.onRequestPermissionsResult(c, p, r); if (Voz.actual != null) Voz.actual.cuidarPasos(); recreate(); }
    @Override protected void onResume() { super.onResume(); ver(); }
}
