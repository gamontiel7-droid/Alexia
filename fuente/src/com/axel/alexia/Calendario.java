package com.axel.alexia;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Calendario propio, con los recordatorios de cada dia, y las listas de tareas, compras y cuentas. Todo se queda en este telefono. */
public final class Calendario extends Piezas {
    private LinearLayout l; private final Calendar mes = Calendar.getInstance(), dia = Calendar.getInstance();
    static final String[] MESES = {"Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"};
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this); s.setBackgroundColor(FONDO); l = columna(); l.setPadding(dp(14), dp(14), dp(14), dp(30)); s.addView(l);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(s); mes.set(Calendar.DAY_OF_MONTH, 1);
    }
    @Override protected void onResume() { super.onResume(); pintar(); }
    /** Lo que cae ese dia: los de una vez y los que se repiten. */
    static List<Despertador.Aviso> del(List<Despertador.Aviso> t, Calendar d) {
        List<Despertador.Aviso> r = new ArrayList<Despertador.Aviso>(); Calendar c = Calendar.getInstance();
        for (Despertador.Aviso a : t) { c.setTimeInMillis(a.hora); boolean mismo = c.get(Calendar.YEAR) == d.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == d.get(Calendar.DAY_OF_YEAR); if (mismo || a.activo && a.dias != 0 && (a.dias >> (d.get(Calendar.DAY_OF_WEEK) - 1) & 1) == 1 && d.getTimeInMillis() >= c.getTimeInMillis() - 86400000L) r.add(a); }
        return r;
    }
    private void pintar() {
        l.removeAllViews(); final List<Despertador.Aviso> todos = Despertador.todos(this);
        LinearLayout f = new LinearLayout(this); f.setGravity(Gravity.CENTER_VERTICAL);
        f.addView(boton("‹", new Runnable() { @Override public void run() { mes.add(Calendar.MONTH, -1); pintar(); } }), new LinearLayout.LayoutParams(dp(60), -2));
        TextView t = texto(MESES[mes.get(Calendar.MONTH)] + " " + mes.get(Calendar.YEAR), 24, TEXTO); t.setGravity(Gravity.CENTER); f.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        f.addView(boton("›", new Runnable() { @Override public void run() { mes.add(Calendar.MONTH, 1); pintar(); } }), new LinearLayout.LayoutParams(dp(60), -2)); l.addView(f);
        LinearLayout sem = new LinearLayout(this); for (String x : new String[]{"L", "M", "M", "J", "V", "S", "D"}) { TextView v = texto(x, 15, SUAVE); v.setGravity(Gravity.CENTER); sem.addView(v, new LinearLayout.LayoutParams(0, -2, 1)); } l.addView(sem);
        Calendar c = (Calendar) mes.clone(); c.set(Calendar.HOUR_OF_DAY, 12); int hueco = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7, n = c.getActualMaximum(Calendar.DAY_OF_MONTH); Calendar hoy = Calendar.getInstance();
        for (int i = 0; i < hueco + n; i += 7) {
            LinearLayout q = new LinearLayout(this);
            for (int k = 0; k < 7; k++) {
                final int d = i + k - hueco + 1; LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(50), 1); p.setMargins(dp(2), dp(2), dp(2), dp(2));
                if (d < 1 || d > n) { q.addView(new View(this), p); continue; }
                c.set(Calendar.DAY_OF_MONTH, d); boolean hay = !del(todos, c).isEmpty(), es = igual(c, dia), ho = igual(c, hoy);
                TextView v = texto(d + (hay ? "\n●" : ""), 16, ho ? AMBAR : TEXTO); v.setGravity(Gravity.CENTER); v.setLineSpacing(0, .75f); v.setPadding(0, 0, 0, 0);
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setCornerRadius(dp(12)); g.setColor(es ? 0xFF1F5FA8 : TARJETA); v.setBackground(g);
                v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { dia.setTimeInMillis(mes.getTimeInMillis()); dia.set(Calendar.DAY_OF_MONTH, d); pintar(); } }); q.addView(v, p);
            }
            l.addView(q);
        }
        dia.set(Calendar.HOUR_OF_DAY, 12);
        LinearLayout h = tarjeta(l, dia.get(Calendar.DAY_OF_MONTH) + " de " + MESES[dia.get(Calendar.MONTH)].toLowerCase(Locale.ROOT) + (igual(dia, hoy) ? " (hoy)" : ""));
        List<Despertador.Aviso> de = del(todos, dia); if (de.isEmpty()) h.addView(texto("Nada anotado.", 17, SUAVE));
        for (final Despertador.Aviso a : de) { Calendar z = Calendar.getInstance(); z.setTimeInMillis(a.hora); LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.addView(texto((a.alarma() ? "⏰ " : "📌 ") + android.text.format.DateFormat.getTimeFormat(this).format(z.getTime()) + "  " + a.texto + (a.dias != 0 ? "  (se repite)" : ""), 18, TEXTO), new LinearLayout.LayoutParams(0, -2, 1)); Button x = boton("Quitar", new Runnable() { @Override public void run() { Despertador.quitar(Calendario.this, a.id); pintar(); } }); x.setTextSize(15); r.addView(x); h.addView(r); }
        h.addView(boton("＋ Agregar a este día", new Runnable() { @Override public void run() { agregar(); } }), alto());
        List<Pendientes.Uno> p = Pendientes.todos(this);
        lista("Tareas", "tarea", p); lista("Compras", "compra", p);
        LinearLayout q = tarjeta(l, "Cuentas del mes"); q.addView(texto(Pendientes.di(p, "cuentas", System.currentTimeMillis()), 17, TEXTO)); int m = 0;
        for (final Pendientes.Uno u : p) if (Pendientes.dinero(u) && m++ < 12) { LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.addView(texto((u.tipo.equals("gasto") ? "− " : "+ ") + Pendientes.pesos(u.monto) + (u.texto.isEmpty() ? "" : ", " + u.texto) + (u.pago.isEmpty() ? "" : ", " + u.pago) + "\n" + Apunte.fecha(u.hora), 16, u.tipo.equals("gasto") ? 0xFFFFB3A7 : 0xFFA7F3C0), new LinearLayout.LayoutParams(0, -2, 1)); Button x = boton("Quitar", new Runnable() { @Override public void run() { quitar(u.id); } }); x.setTextSize(15); r.addView(x); q.addView(r); }
        q.addView(texto("Di: “guarda 50 pesos en gasolina” o “anota ingreso de 300”.", 15, SUAVE));
        l.addView(boton("Alarmas y recordatorios", new Runnable() { @Override public void run() { ir(new Intent(Calendario.this, Citas.class)); } }), alto());
        l.addView(boton("Mis notas", new Runnable() { @Override public void run() { ir(new Intent(Calendario.this, Notas.class)); } }), alto());
    }
    private static boolean igual(Calendar a, Calendar b) { return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR); }
    private void quitar(String id) { List<Pendientes.Uno> p = Pendientes.todos(this); for (int i = p.size() - 1; i >= 0; i--) if (p.get(i).id.equals(id)) p.remove(i); Pendientes.guardar(this, p); pintar(); }
    private void lista(String t, final String tipo, List<Pendientes.Uno> p) {
        LinearLayout h = tarjeta(l, t); boolean hechas = false;
        for (final Pendientes.Uno u : p) if (u.tipo.equals(tipo)) { hechas |= u.hecho; CheckBox c = new CheckBox(this); c.setText(u.texto); c.setTextSize(18); c.setTextColor(u.hecho ? SUAVE : TEXTO); if (u.hecho) c.setPaintFlags(c.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG); c.setChecked(u.hecho); c.setMinHeight(dp(48)); c.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { @Override public void onCheckedChanged(CompoundButton b, boolean v) { List<Pendientes.Uno> q = Pendientes.todos(Calendario.this); for (Pendientes.Uno x : q) if (x.id.equals(u.id)) x.hecho = v; Pendientes.guardar(Calendario.this, q); pintar(); } }); h.addView(c); }
        final EditText e = campo(tipo.equals("compra") ? "Agregar producto" : "Agregar tarea"); h.addView(e);
        LinearLayout f = new LinearLayout(this);
        f.addView(boton("Agregar", new Runnable() { @Override public void run() { String x = e.getText().toString().trim(); if (x.isEmpty()) return; if (tipo.equals("compra")) for (String y : Anotar.productos(x)) Pendientes.agregar(Calendario.this, tipo, y, 0, ""); else Pendientes.agregar(Calendario.this, tipo, x, 0, ""); pintar(); } }), new LinearLayout.LayoutParams(0, -2, 1));
        if (hechas) f.addView(boton("Limpiar hechas", new Runnable() { @Override public void run() { List<Pendientes.Uno> q = Pendientes.todos(Calendario.this); for (int i = q.size() - 1; i >= 0; i--) if (q.get(i).hecho && q.get(i).tipo.equals(tipo)) q.remove(i); Pendientes.guardar(Calendario.this, q); pintar(); } }), new LinearLayout.LayoutParams(0, -2, 1));
        h.addView(f, alto());
    }
    private void agregar() {
        final EditText e = campo("¿Qué anoto?"); e.setTextColor(0xFF111111);
        new AlertDialog.Builder(this).setTitle("Nuevo").setView(e).setNegativeButton("Cancelar", null).setPositiveButton("Elegir hora", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) {
            final String x = e.getText().toString().trim(); if (x.isEmpty()) { aviso("Escribe qué anoto"); return; }
            new TimePickerDialog(Calendario.this, new TimePickerDialog.OnTimeSetListener() { @Override public void onTimeSet(TimePicker p, int hh, int mm) {
                Calendar c = (Calendar) dia.clone(); c.set(Calendar.HOUR_OF_DAY, hh); c.set(Calendar.MINUTE, mm); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
                if (c.getTimeInMillis() < System.currentTimeMillis()) { aviso("Esa hora ya pasó"); return; }
                Despertador.Aviso a = new Despertador.Aviso(); a.tipo = Cita.RECORDATORIO; a.texto = x; a.musica = ""; a.hora = c.getTimeInMillis(); a.antes = a.hora - System.currentTimeMillis() > 11 * 60000L ? 10 : 0; Despertador.poner(Calendario.this, a); aviso("Anotado. Te aviso" + (a.antes > 0 ? " 10 minutos antes." : ".")); pintar();
            } }, 9, 0, android.text.format.DateFormat.is24HourFormat(Calendario.this)).show();
        } }).show();
    }
}
