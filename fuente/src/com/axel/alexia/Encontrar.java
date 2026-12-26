package com.axel.alexia;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Ajustes > Encontrar mis telefonos. Pide huella porque aqui se ven ubicaciones. */
public final class Encontrar extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout hoja, equipos;
    private boolean dentro, quedate, verCodigo, trabajando;
    private List<Grupo.Equipo> lista = new ArrayList<Grupo.Equipo>();
    private String nota = "Buscando…", vista = "";
    private Grupo grupo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().getDecorView().setBackgroundColor(FONDO);
        android.app.KeyguardManager k = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        Intent i = k != null && k.isDeviceSecure() ? k.createConfirmDeviceCredentialIntent("Encontrar mis teléfonos", "Confirma que eres tú") : null;
        if (i != null) try { startActivityForResult(i, 31); return; } catch (RuntimeException e) { /* sin esa pantalla */ }
        dentro = true;
    }
    @Override protected void onActivityResult(int c, int r, Intent d) { super.onActivityResult(c, r, d); if (c == 31) { if (r == RESULT_OK) dentro = true; else finish(); } }
    @Override protected void onResume() { super.onResume(); quedate = false; h.post(refresco); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(refresco); }
    @Override protected void onStop() { super.onStop(); if (dentro && !quedate) finish(); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { super.onRequestPermissionsResult(c, p, r); if (Voz.actual != null) try { Voz.encender(this); } catch (RuntimeException e) { /* al volver a encender */ } armar(); }

    private int cuenta = 0;
    private final Runnable refresco = new Runnable() { @Override public void run() {
        if (dentro) {
            if (hoja == null) armar();
            if (cuenta++ % 8 == 0) traer();
        }
        h.postDelayed(this, 1000);
    } };
    private String codigo() { return Datos.p(this).getString("gr_codigo", ""); }

    private void armar() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(FONDO);
        hoja = columna();
        final LinearLayout l = hoja;
        l.setPadding(dp(20), dp(20), dp(20), dp(32));
        sc.addView(l);
        sc.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { l.setPadding(dp(20), dp(20) + i.getSystemWindowInsetTop(), dp(20), dp(32) + i.getSystemWindowInsetBottom()); return i; } });
        setContentView(sc);
        TextView t = texto("Encontrar mis teléfonos", 28, TEXTO);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(t);
        l.addView(boton("Regresar", new Runnable() { @Override public void run() { finish(); } }), alto());
        final String c = codigo();
        vista = "";
        if (c.isEmpty()) { sinGrupo(l); return; }
        if (Datos.p(this).getBoolean("robado", false)) {
            LinearLayout r = tarjeta(l, "Este teléfono está marcado como robado");
            r.addView(boton("Ya lo tengo", new Runnable() { @Override public void run() { if (Voz.actual != null) Voz.actual.buscar.robado(false, ""); else Datos.p(Encontrar.this).edit().putBoolean("robado", false).apply(); armar(); } }), alto());
        }
        equipos = columna();
        l.addView(equipos);
        pintar();
        LinearLayout a = tarjeta(l, "Unir otro teléfono");
        a.addView(texto("En el otro teléfono abre Alexia, Ajustes, Encontrar mis teléfonos, toca “Ya tengo un código” y escribe este:", 16, SUAVE));
        final TextView k = texto(verCodigo ? c : "•••• •••• ••••", 28, TEXTO);
        k.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        a.addView(k);
        a.addView(boton(verCodigo ? "Ocultar código" : "Ver código", new Runnable() { @Override public void run() { verCodigo = !verCodigo; armar(); } }), alto());
        a.addView(texto("Quien tenga este código puede ver dónde están tus teléfonos. No lo compartas.", 16, AMBAR));
        permiso(a);
        LinearLayout s = tarjeta(l, "Salir");
        s.addView(boton("Sacar este teléfono del grupo", new Runnable() { @Override public void run() {
            new AlertDialog.Builder(Encontrar.this).setTitle("¿Sacar este teléfono?").setMessage("Ya no podrás encontrarlo desde los otros.").setPositiveButton("Sacar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { salir(c); } }).setNegativeButton("No", null).show();
        } }), alto());
    }
    private void permiso(LinearLayout a) {
        if (tiene(android.Manifest.permission.ACCESS_FINE_LOCATION)) return;
        a.addView(texto("Falta el permiso de ubicación en este teléfono.", 16, AMBAR));
        a.addView(boton("Permitir ubicación", new Runnable() { @Override public void run() { requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, 12); } }), alto());
    }

    private void sinGrupo(LinearLayout l) {
        LinearLayout a = tarjeta(l, "Empezar");
        a.addView(texto("Une tus teléfonos con un código. Después, desde cualquiera puedes hacer sonar el otro, ver su última ubicación o marcarlo como robado. Los datos viajan cifrados.", 16, SUAVE));
        a.addView(boton("Este es mi primer teléfono", new Runnable() { @Override public void run() { entrar(Grupo.nuevoCodigo(), true); } }), alto());
        LinearLayout b = tarjeta(l, "Ya tengo un código");
        final EditText e = campo("Código de tu otro teléfono");
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        b.addView(e);
        b.addView(boton("Unir este teléfono", new Runnable() { @Override public void run() { String c = Grupo.limpiar(e.getText().toString()); if (c.isEmpty()) aviso("Son 12 letras y números. Revísalo."); else entrar(c, false); } }), alto());
        permiso(a);
    }
    private void entrar(final String c, final boolean nuevo) {
        if (trabajando) return;
        trabajando = true;
        aviso("Un momento…");
        final org.json.JSONObject estado = Buscar.estado(this, false, "");
        new Thread(new Runnable() { @Override public void run() {
            String m = null;
            try {
                Grupo g = new Grupo(c, Vivo.CASA);
                if (!nuevo) g.lista(); // si no existe, no se crea uno por error
                g.reportar(Datos.id(Encontrar.this), estado);
            } catch (Grupo.Falla f) { m = f.codigo == 404 ? "Ese código no existe. Revísalo en tu otro teléfono." : f.codigo == 429 ? "Ya hay 6 teléfonos unidos, o se intentó muchas veces hoy." : "No se pudo. Intenta en un rato."; }
            catch (Exception x) { m = "No pude conectarme. Revisa tu internet."; }
            final String r = m;
            h.post(new Runnable() { @Override public void run() {
                trabajando = false;
                if (r != null) { aviso(r); return; }
                Datos.p(Encontrar.this).edit().putString("gr_codigo", c).remove("gr_n").commit();
                grupo = null; verCodigo = nuevo; cuenta = 0;
                Vigia.poner(Encontrar.this);
                if (Voz.actual != null) Voz.actual.buscar.recargar();
                armar();
            } });
        } }).start();
    }
    private void salir(final String c) {
        Datos.p(this).edit().remove("gr_codigo").remove("gr_n").putBoolean("robado", false).commit();
        if (Voz.actual != null) { Voz.actual.aux.robo(false); Voz.actual.avisarPerdido(false); Voz.actual.buscar.recargar(); }
        lista = new ArrayList<Grupo.Equipo>();
        new Thread(new Runnable() { @Override public void run() { try { new Grupo(c, Vivo.CASA).quitar(Datos.id(Encontrar.this)); } catch (Exception e) { /* se borra solo con el tiempo */ } } }).start();
        armar();
    }

    private void traer() {
        final String c = codigo();
        if (c.isEmpty() || trabajando) return;
        trabajando = true;
        new Thread(new Runnable() { @Override public void run() {
            List<Grupo.Equipo> l = null;
            try { if (grupo == null) grupo = new Grupo(c, Vivo.CASA); l = grupo.lista(); } catch (Exception e) { /* sin internet */ }
            final List<Grupo.Equipo> r = l;
            h.post(new Runnable() { @Override public void run() { trabajando = false; if (r != null) { lista = r; nota = ""; } else nota = "Sin internet. Esto es lo último que supe."; if (!codigo().isEmpty() && equipos != null) pintar(); } });
        } }).start();
    }
    static String hace(long ms) { long m = Math.max(0, ms) / 60000; return m < 2 ? "hace un momento" : m < 60 ? "hace " + m + " minutos" : m < 1440 ? "hace " + m / 60 + (m / 60 == 1 ? " hora" : " horas") : "hace " + m / 1440 + (m / 1440 == 1 ? " día" : " días"); }

    private void pintar() {
        long ahora = System.currentTimeMillis();
        StringBuilder k = new StringBuilder(nota);
        for (Grupo.Equipo e : lista) k.append(e.id).append(e.nombre).append(e.llamado).append(e.robado).append(e.suena).append(e.liga).append(hace(ahora - e.visto)).append(hace(ahora - e.hora)).append(e.bateria);
        if (k.toString().equals(vista)) return;
        vista = k.toString();
        equipos.removeAllViews();
        if (!((android.os.PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName())) {
            equipos.addView(texto("Para que este teléfono suene aunque esté dormido, falta este permiso:", 17, AMBAR));
            equipos.addView(boton("Permitir que no se duerma", new Runnable() { @Override public void run() { quedate = true; vista = ""; ir(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); } }), alto());
        }
        equipos.addView(texto("Suena aunque Alexia esté en pausa o apagada en ese teléfono. Solo necesita internet y pila.", 16, SUAVE));
        if (!nota.isEmpty()) equipos.addView(texto(nota, 17, SUAVE));
        for (final Grupo.Equipo e : lista) {
            boolean yo = e.id.equals(Datos.id(this));
            LinearLayout c = tarjeta(equipos, e.nombre + (yo ? " (este)" : "") + (e.llamado.isEmpty() || e.llamado.equals("Alexa") ? "" : " · " + e.llamado));
            boolean cerca = ahora - e.visto < 6 * 60000L;
            c.addView(texto((e.robado ? "MARCADO COMO ROBADO\n" : "") + (cerca ? "Con internet" : "Sin contacto desde " + hace(ahora - e.visto)) + (e.bateria >= 0 ? " · batería " + e.bateria + "%" : "") + (e.suena ? "\nEstá sonando" : ""), 17, e.robado ? AMBAR : TEXTO));
            c.addView(texto(e.hayLugar ? "Última ubicación: " + hace(ahora - e.hora) + ", con " + Math.round(e.precision) + " metros de margen" : "Todavía no manda su ubicación", 16, SUAVE));
            if (e.hayLugar) c.addView(boton("Ver en el mapa", new Runnable() { @Override public void run() { quedate = true; ir(new Intent(Intent.ACTION_VIEW, Uri.parse(Alarma.mapa(e.la, e.lo)))); } }), alto());
            if (yo) continue;
            c.addView(boton(e.suena ? "Callarlo" : "Hacerlo sonar", new Runnable() { @Override public void run() { mandar(e, e.suena ? "calla" : "suena", "", cercaTexto(e)); } }), alto());
            if (e.robado) {
                if (!e.liga.isEmpty()) c.addView(boton("Seguirlo en vivo", new Runnable() { @Override public void run() { quedate = true; ir(new Intent(Intent.ACTION_VIEW, Uri.parse(e.liga))); } }), alto());
                c.addView(boton("Ya lo recuperé", new Runnable() { @Override public void run() { mandar(e, "normal", "", "Listo. Se apaga cuando tenga internet."); } }), alto());
            } else c.addView(boton("Marcar como robado", new Runnable() { @Override public void run() { robado(e); } }), alto());
        }
    }
    private String cercaTexto(Grupo.Equipo e) { return System.currentTimeMillis() - e.visto < 6 * 60000L ? "Le avisé. Puede tardar un minuto." : "Le avisé, pero está sin internet. Sonará si se conecta en los próximos 15 minutos."; }
    private void robado(final Grupo.Equipo e) {
        final EditText m = campo("Mensaje en su pantalla (opcional)");
        new AlertDialog.Builder(this).setTitle("¿Marcar " + e.nombre + " como robado?").setMessage("Mandará mapa en vivo y fotos a tus teléfonos. En su pantalla dirá que está perdido; puedes poner un número para que te llamen.").setView(m)
                .setPositiveButton("Marcar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { mandar(e, "robado", m.getText().toString().trim(), "Listo. Empieza en cuanto tenga internet."); } }).setNegativeButton("No", null).show();
    }
    private void mandar(final Grupo.Equipo e, final String que, final String m, final String bien) {
        new Thread(new Runnable() { @Override public void run() {
            String r = bien;
            try { if (grupo == null) grupo = new Grupo(codigo(), Vivo.CASA); grupo.mandar(e.id, que, Datos.nombre(Encontrar.this), m, System.currentTimeMillis()); } catch (Exception x) { r = "No pude mandarlo. Revisa tu internet."; }
            final String q = r;
            h.post(new Runnable() { @Override public void run() { aviso(q); cuenta = 5; } });
        } }).start();
    }
}
