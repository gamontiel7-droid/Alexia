package com.axel.alexia;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Collections;

/** Datos y WiFi: cuanto se ha gastado, el plan, y las redes conocidas a las que Android se conecta solo. */
public final class Redes extends Piezas {
    private TextView uso, redes, gratisTxt;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this); s.setBackgroundColor(FONDO); LinearLayout l = columna(); l.setPadding(dp(16), dp(16), dp(16), dp(30)); s.addView(l);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(s); final SharedPreferences p = Datos.p(this);
        TextView t = texto("Datos y WiFi", 27, TEXTO); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); l.addView(t);
        // WiFi gratis: cuando se queda sin datos, Alexia se engancha sola a las redes abiertas de por ahi.
        LinearLayout gr = tarjeta(l, "WiFi gratis de emergencia");
        if (Build.VERSION.SDK_INT < 29) gr.addView(texto("Tu teléfono necesita Android 10 o más nuevo para esta función.", 16, SUAVE));
        else {
            gr.addView(texto("Para cuando te quedes sin datos y sin señal, por ejemplo en un pueblo o de viaje. Si lo prendes, cuando no haya internet, Alexia se conecta sola al WiFi abierto (gratis, sin contraseña) que haya cerca, callada, y se pone en verde cuando lo logra.", 16, SUAVE));
            gr.addView(interruptor("Buscar WiFi gratis cuando me quede sin internet", "wifi_gratis", false));
            gratisTxt = texto("", 18, TEXTO); gr.addView(gratisTxt);
            gr.addView(texto("Nunca entro a redes con contraseña ajena. En un WiFi gratis cualquiera puede espiar: ahí no abras tu banco ni metas contraseñas; úsalo solo para lo urgente, como buscar, mapas o un mensaje. El WiFi y el GPS deben estar encendidos.", 15, SUAVE));
            gr.addView(texto("Si la red pide registrarte o aceptar (cafés, hoteles, aeropuertos), yo no meto tus datos. Toca el botón de abajo para abrir su página y acepta tú, viendo qué aceptas.", 15, SUAVE));
            gr.addView(boton("Abrir la página de la red", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("http://neverssl.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } }), alto());
            gr.addView(boton("Encender el WiFi", new Runnable() { @Override public void run() { wifi(Redes.this); } }), alto());
        }
        LinearLayout a = tarjeta(l, "Mis datos móviles"); uso = texto("", 20, TEXTO); a.addView(uso);
        a.addView(texto("Cuenta desde que activaste el medidor. Puede variar un poco contra lo que diga tu compañía. Solo mide cuánto; no ve qué apps ni qué páginas usas.", 15, SUAVE));
        final EditText g = campo("Tu plan en GB, por ejemplo: 5"), c = campo("Día en que se renueva, del 1 al 28"); g.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL); c.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (p.getInt("dat_plan", 0) > 0) g.setText(String.valueOf(Math.round(p.getInt("dat_plan", 0) / 102.4) / 10.0).replaceAll("\\.0$", "")); c.setText(String.valueOf(p.getInt("dat_corte", 1)));
        a.addView(texto("Mi plan (GB)", 15, SUAVE)); a.addView(g); a.addView(texto("Se renueva el día", 15, SUAVE)); a.addView(c);
        a.addView(boton("Guardar", new Runnable() { @Override public void run() { try { double d = g.getText().toString().trim().isEmpty() ? 0 : Double.parseDouble(g.getText().toString().trim().replace(',', '.')); int k = Integer.parseInt(c.getText().toString().trim()); if (k < 1 || k > 28 || d < 0 || d > 2000) throw new NumberFormatException(); p.edit().putInt("dat_plan", (int) Math.round(d * 1024)).putInt("dat_corte", k).remove("dat_avisado").apply(); aviso("Guardado"); ver(); } catch (NumberFormatException e) { aviso("Revisa los números"); } } }), alto());
        LinearLayout v = tarjeta(l, "Avisos"); v.addView(interruptor("Avisar cuando deje el WiFi y use datos", "dat_sin_wifi", true)); v.addView(interruptor("Decirlo también con voz", "dat_voz", false)); v.addView(texto("Además te aviso al llegar al 50, 80 y 100 por ciento de tu plan.", 16, SUAVE));
        LinearLayout r = tarjeta(l, "Redes conocidas");
        r.addView(texto(Build.VERSION.SDK_INT < 29 ? "Este teléfono guarda las redes desde sus propios ajustes de WiFi." : "Agrega las de tu casa, trabajo o familia. Cuando estén cerca, Android se conecta solo. El WiFi debe estar encendido: ninguna app puede prenderlo por ti, pero te abro el botón. La primera vez Android te pregunta si permites las redes que sugiere Alexia: toca Permitir.", 16, SUAVE));
        if (Build.VERSION.SDK_INT >= 29) {
            redes = texto("", 17, TEXTO); r.addView(redes); final EditText n = campo("Nombre de la red, tal cual"), k = campo("Contraseña"); k.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); r.addView(n); r.addView(k);
            r.addView(boton("Agregar red", new Runnable() { @Override public void run() { agregar(n, k); } }), alto());
            r.addView(boton("Quitar todas", new Runnable() { @Override public void run() { try { ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).removeNetworkSuggestions(Collections.<WifiNetworkSuggestion>emptyList()); } catch (RuntimeException e) { /* no habia */ } p.edit().remove("dat_redes").apply(); ver(); aviso("Quitadas"); } }), alto());
        }
        r.addView(boton("Encender o cambiar el WiFi", new Runnable() { @Override public void run() { wifi(Redes.this); } }), alto());
    }
    static void wifi(Context c) { try { c.startActivity(new Intent(Build.VERSION.SDK_INT >= 29 ? "android.settings.panel.action.WIFI" : android.provider.Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* sin panel */ } }
    /** La contraseña se le da a Android y no se guarda en Alexia. */
    private void agregar(EditText n, EditText k) {
        String a = n.getText().toString().trim(), b = k.getText().toString(); if (a.isEmpty()) { aviso("Escribe el nombre de la red"); return; } if (!b.isEmpty() && b.length() < 8) { aviso("La contraseña de WiFi tiene 8 letras o más"); return; }
        try {
            WifiNetworkSuggestion.Builder x = new WifiNetworkSuggestion.Builder().setSsid(a); if (!b.isEmpty()) x.setWpa2Passphrase(b);
            int q = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).addNetworkSuggestions(Collections.singletonList(x.build()));
            if (q != WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS && q != WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE) { aviso(q == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_APP_DISALLOWED ? "Android no lo permite. Activa “Control de WiFi” para Alexia." : "Android no aceptó esa red (" + q + ")"); return; }
        } catch (RuntimeException e) { aviso("Revisa el nombre y la contraseña"); return; }
        String l = Datos.p(this).getString("dat_redes", ""); if (!("\n" + l + "\n").contains("\n" + a + "\n")) Datos.p(this).edit().putString("dat_redes", l.isEmpty() ? a : l + "\n" + a).apply();
        n.setText(""); k.setText(""); aviso("Agregada: " + a); ver();
    }
    private void ver() {
        uso.setText(Consumo.resumen(this) + (Consumo.movil(this) ? "\nAhora: usando datos." : "\nAhora: sin gastar datos."));
        if (redes != null) { String l = Datos.p(this).getString("dat_redes", ""); redes.setText(l.isEmpty() ? "Todavía no agregas ninguna." : "• " + l.replace("\n", "\n• ")); }
        if (gratisTxt != null) {
            Gratis.revisar(this);
            boolean on = Gratis.activo(this), verde = on && Gratis.enGratis(this);
            String e = Gratis.estado(this);
            gratisTxt.setTextColor(verde ? 0xFF54D98C : on ? AMBAR : SUAVE);
            gratisTxt.setText(!on ? "Apagado." : (verde ? "● " : "") + (e.isEmpty() ? "Prendido." : e));
        }
    }
    private final android.os.Handler hh = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable late = new Runnable() { @Override public void run() { if (!isDestroyed()) { ver(); hh.postDelayed(this, 6000); } } };
    @Override protected void onResume() { super.onResume(); Vigia.poner(this); hh.removeCallbacks(late); hh.post(late); }
    @Override protected void onPause() { super.onPause(); hh.removeCallbacks(late); }
}
