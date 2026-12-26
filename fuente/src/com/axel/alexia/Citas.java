package com.axel.alexia;

import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;

import java.util.Calendar;
import java.util.List;

/** Alarmas y recordatorios: verlos, apagarlos, borrarlos o ponerlos a mano. */
public final class Citas extends Piezas {
    private LinearLayout lista, permisos;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(FONDO);
        final LinearLayout l = columna();
        l.setPadding(dp(16), dp(16), dp(16), dp(24));
        s.addView(l);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(s);
        TextView t = texto("Alarmas y recordatorios", 26, TEXTO); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); l.addView(t);
        l.addView(texto("Di: “Alexa, pon la alarma a las 7”, “despiértame de lunes a viernes a las 6”, o “recuérdame a las 5 pasar por el paquete”.", 16, SUAVE));
        permisos = columna(); l.addView(permisos);
        lista = columna(); l.addView(lista);
        l.addView(boton("＋ Alarma", new Runnable() { @Override public void run() { hora(null); } }), alto());
        l.addView(boton("＋ Recordatorio", new Runnable() { @Override public void run() { nuevo(); } }), alto());
        LinearLayout m = tarjeta(l, "Música para despertar");
        m.addView(texto("Empieza con una melodía suave, te saluda y luego pone tu música de Spotify. Sin internet, Spotify sigue con lo último que oíste si lo tienes descargado. Si no puede, se queda la melodía.", 16, SUAVE));
        m.addView(interruptor("Usar Spotify", "des_spotify", true));
        final EditText q = campo("Por ejemplo: cumbias alegres");
        q.setText(Datos.p(this).getString("des_musica", ""));
        m.addView(q);
        m.addView(boton("Guardar esa música", new Runnable() { @Override public void run() { Datos.p(Citas.this).edit().putString("des_musica", q.getText().toString().trim()).apply(); aviso("Guardado"); } }), alto());
        m.addView(boton("Probar la alarma ahora", new Runnable() { @Override public void run() { startForegroundService(new Intent(Citas.this, Despertar.class).setAction("suena").putExtra("tipo", Cita.ALARMA).putExtra("texto", "").putExtra("musica", "").putExtra("hora", System.currentTimeMillis()).putExtra("fase", Despertador.YA)); } }), alto());
    }
    @Override protected void onResume() { super.onResume(); pintar(); }

    private void pintar() {
        permisos.removeAllViews();
        if (!Despertador.exacta(this)) permisos.addView(boton("Falta: permitir alarmas a la hora exacta", new Runnable() { @Override public void run() { ir(new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM", Uri.parse("package:" + getPackageName()))); } }), alto());
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (!nm.areNotificationsEnabled()) permisos.addView(boton("Falta: permitir notificaciones", new Runnable() { @Override public void run() { ir(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())); } }), alto());
        if (Build.VERSION.SDK_INT >= 34 && !nm.canUseFullScreenIntent()) permisos.addView(boton("Falta: mostrar la alarma con el teléfono bloqueado", new Runnable() { @Override public void run() { ir(new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", Uri.parse("package:" + getPackageName()))); } }), alto());
        lista.removeAllViews();
        List<Despertador.Aviso> l = Despertador.todos(this);
        if (l.isEmpty()) { TextView v = texto("Todavía no tienes ninguna.", 18, SUAVE); v.setGravity(Gravity.CENTER); lista.addView(v, alto()); }
        long ya = System.currentTimeMillis();
        for (final Despertador.Aviso a : l) {
            Calendar c = Calendar.getInstance(); c.setTimeInMillis(a.hora);
            LinearLayout t = tarjeta(lista, (a.alarma() ? "⏰ " : "📌 ") + android.text.format.DateFormat.getTimeFormat(this).format(c.getTime()));
            t.addView(texto((a.activo || a.dias != 0 ? Cita.diaDicho(a.hora, ya, a.dias) : "apagada") + (a.texto.isEmpty() ? "" : " · " + a.texto) + (a.antes > 0 ? " · te avisa " + a.antes + " minutos antes" : "") + (a.musica.isEmpty() ? "" : " · música: " + a.musica), 17, SUAVE));
            LinearLayout f = new LinearLayout(this); f.setGravity(Gravity.CENTER_VERTICAL);
            Switch s = new Switch(this); s.setText("Activa "); s.setTextColor(TEXTO); s.setTextSize(17); s.setChecked(a.activo);
            s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                a.activo = v;
                long y = System.currentTimeMillis();
                if (v && a.hora <= y) { Calendar k = Calendar.getInstance(); k.setTimeInMillis(a.hora); a.hora = Cita.siguiente(y, k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE), a.dias); }
                Despertador.poner(Citas.this, a); pintar();
            } });
            f.addView(s, new LinearLayout.LayoutParams(0, dp(56), 1));
            f.addView(boton("Borrar", new Runnable() { @Override public void run() { Despertador.quitar(Citas.this, a.id); pintar(); } }), new LinearLayout.LayoutParams(dp(120), -2));
            t.addView(f);
        }
    }
    /** r null: alarma nueva. */
    private void hora(final Despertador.Aviso r) {
        Calendar c = Calendar.getInstance();
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() { @Override public void onTimeSet(TimePicker p, final int h, final int m) {
            final String[] n = {"Una sola vez", "Todos los días", "De lunes a viernes", "Sábado y domingo"};
            final int[] d = {0, 127, 62, 65};
            new AlertDialog.Builder(Citas.this).setTitle("¿Qué días?").setItems(n, new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface x, int k) {
                Despertador.Aviso a = r == null ? new Despertador.Aviso() : r;
                if (r == null) { a.tipo = Cita.ALARMA; a.texto = ""; } else a.antes = 10;
                a.musica = ""; a.dias = d[k]; a.hora = Cita.siguiente(System.currentTimeMillis(), h, m, d[k]);
                if (a.dias == 0 && a.hora - a.antes * 60000L < System.currentTimeMillis() + 60000) a.antes = 0;
                Despertador.poner(Citas.this, a);
                aviso("Falta " + Cita.faltan(a.hora - System.currentTimeMillis()));
                pintar();
            } }).show();
        } }, r == null ? 7 : c.get(Calendar.HOUR_OF_DAY), 0, android.text.format.DateFormat.is24HourFormat(this)).show();
    }
    private void nuevo() {
        final EditText q = campo("¿Qué te recuerdo?");
        q.setTextColor(0xFF111111);
        LinearLayout l = columna(); l.setPadding(dp(20), dp(8), dp(20), 0); l.addView(q);
        new AlertDialog.Builder(this).setTitle("Recordatorio").setView(l).setNegativeButton("Cancelar", null).setPositiveButton("Elegir hora", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int k) {
            String t = q.getText().toString().trim();
            if (t.isEmpty()) { aviso("Escribe qué te recuerdo"); return; }
            Despertador.Aviso a = new Despertador.Aviso(); a.tipo = Cita.RECORDATORIO; a.texto = t; hora(a);
        } }).show();
    }
}
