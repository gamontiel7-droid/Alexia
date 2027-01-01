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

public final class Pantalla extends Piezas {
    static volatile boolean visible;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Inicio inicio;
    private Escribir escribir;
    void escribir(boolean si) { escribir.setVisibility(si ? View.VISIBLE : View.GONE); inicio.setVisibility(si ? View.GONE : View.VISIBLE); if (si) escribir.abrir(); else escribir.cerrar(); }
    void avisar(String s) { aviso(s); }
    private long otroVecino = 0;
    private ScrollView hoja;
    private TextView estereo;

    private TextView vozTexto, nombreTexto;
    private LinearLayout pendientes;
    private Button actualizar;
    private TextView version, spotify, appMusTxt;

    // ---------- App de música (elegir cuál) ----------
    private void pintarAppMus() {
        if (appMusTxt == null) return;
        String p = Datos.p(this).getString("app_musica", "");
        String n = "Spotify";
        if (!p.isEmpty()) try { n = String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(p, 0))); } catch (Exception e) { n = p; }
        appMusTxt.setText("Ahorita uso: " + n);
    }
    private java.util.List<String[]> appsDeMusica() { // [paquete, nombre]
        java.util.List<String[]> r = new java.util.ArrayList<String[]>();
        java.util.Set<String> ya = new java.util.HashSet<String>();
        android.content.pm.PackageManager pm = getPackageManager();
        try { if (pm.getLaunchIntentForPackage("com.spotify.music") != null && ya.add("com.spotify.music")) r.add(new String[]{"com.spotify.music", "Spotify"}); } catch (RuntimeException e) { }
        try { for (android.content.pm.ResolveInfo x : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC), 0)) { String p = x.activityInfo.packageName; if (ya.add(p)) r.add(new String[]{p, String.valueOf(x.loadLabel(pm))}); } } catch (RuntimeException e) { }
        // Apps de música/streaming (como Voxtrona) que exponen sesión de música, aunque no se marquen en la categoría de música:
        try { for (android.content.pm.ResolveInfo x : pm.queryIntentServices(new Intent("android.media.browse.MediaBrowserService"), 0)) { String p = x.serviceInfo.packageName; if (!p.equals(getPackageName()) && pm.getLaunchIntentForPackage(p) != null && ya.add(p)) r.add(new String[]{p, String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(p, 0)))}); } } catch (Exception e) { }
        // Apps que aceptan "buscar y reproducir" por voz:
        try { for (android.content.pm.ResolveInfo x : pm.queryIntentActivities(new Intent("android.media.action.MEDIA_PLAY_FROM_SEARCH"), 0)) { String p = x.activityInfo.packageName; if (!p.equals(getPackageName()) && ya.add(p)) r.add(new String[]{p, String.valueOf(x.loadLabel(pm))}); } } catch (RuntimeException e) { }
        for (String p : new String[]{"com.google.android.apps.youtube.music", "com.amazon.mp3", "deezer.android.app", "com.soundcloud.android", "com.audiomack", "com.apple.android.music", "com.aspiro.tidal", "com.clearchannel.iheartradio.controller"})
            try { if (pm.getLaunchIntentForPackage(p) != null && ya.add(p)) r.add(new String[]{p, String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(p, 0)))}); } catch (Exception e) { }
        return r;
    }
    private void elegirAppMusica() {
        final java.util.List<String[]> apps = appsDeMusica();
        if (apps.isEmpty()) { aviso("No encontré apps de música instaladas"); return; }
        final String[] nombres = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) nombres[i] = apps.get(i)[1];
        new AlertDialog.Builder(this).setTitle("¿Con cuál app de música?").setItems(nombres, new android.content.DialogInterface.OnClickListener() {
            @Override public void onClick(android.content.DialogInterface d, int k) {
                String paq = apps.get(k)[0];
                boolean spoti = paq.equals("com.spotify.music");
                Datos.p(Pantalla.this).edit().putString("app_musica", spoti ? "" : paq).apply();
                pintarAppMus();
                aviso(spoti ? "Listo: Spotify, con todas las funciones." : "Listo: " + nombres[k] + ". La abro y busco ahí; el DJ y “ponme tal canción” automático son de Spotify.");
            }
        }).setNegativeButton("Cancelar", null).show();
    }
    private Button mandarA, central;
    private String pendientesAntes = null;
    private boolean encenderAlVolver;

    void verAjustes(boolean si) { hoja.setVisibility(si ? View.VISIBLE : View.GONE); inicio.setVisibility(si ? View.GONE : View.VISIBLE); if (si) hoja.scrollTo(0, 0); }
    @Override public void onBackPressed() { if (escribir.getVisibility() == View.VISIBLE) escribir(false); else if (hoja.getVisibility() == View.VISIBLE) verAjustes(false); else if (!inicio.cerrarMenu()) moveTaskToBack(true); }
    void apagar() {
        Datos.p(this).edit().putBoolean("encendida", false).apply();
        // Con una emergencia activa solo parece apagada: el mapa sigue hasta desactivarla en Seguridad.
        if (Voz.actual != null && Voz.actual.protegida()) Voz.actual.fingir(true); else stopService(new Intent(this, Voz.class));
    }
    void tocarCirculo() { if (Voz.actual != null && Voz.actual.fingida) { Datos.p(this).edit().putBoolean("encendida", true).apply(); Voz.actual.fingir(false); } else if (Voz.actual == null) { Voz.reclamar = true; encender(); } else if (Voz.actual.pausada()) Voz.actual.usarAqui(); else if (Voz.actual.ocupada()) Voz.actual.cancelar(); else { Voz.actual.tocada(); Voz.actual.activar(); } }
    void orden(String o) { if (Voz.actual == null) aviso("Primero toca el círculo para encender a Alexia"); else Voz.actual.orden(o); }
    void abrirApp(String paquete, String nombre) { Intent i = getPackageManager().getLaunchIntentForPackage(paquete); if (i == null) aviso("No tienes instalado " + nombre); else ir(i); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Familia.rol(this).equals(Familia.NUEVO) || Familia.pendiente(this)) { startActivity(new Intent(this, Registro.class)); finish(); return; } // instalación nueva o en espera de aprobación: va a registro
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(FONDO);
        sc.setFillViewport(true);
        final LinearLayout l = columna();
        l.setPadding(dp(20), dp(20), dp(20), dp(32));
        sc.addView(l);
        sc.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
                l.setPadding(dp(20), dp(20) + i.getSystemWindowInsetTop(), dp(20), dp(32) + i.getSystemWindowInsetBottom());
                return i;
            }
        });
        android.widget.FrameLayout todo = new android.widget.FrameLayout(this);
        inicio = new Inicio(this);
        hoja = sc;
        todo.addView(inicio, new android.widget.FrameLayout.LayoutParams(-1, -1));
        todo.addView(sc, new android.widget.FrameLayout.LayoutParams(-1, -1));
        sc.setVisibility(View.GONE);
        escribir = new Escribir(this);
        escribir.setVisibility(View.GONE);
        todo.addView(escribir, new android.widget.FrameLayout.LayoutParams(-1, -1));
        setContentView(todo);

        TextView t = texto("Ajustes de Alexia", 28, TEXTO);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(t);
        LinearLayout fila = new LinearLayout(this);
        fila.setPadding(0, dp(12), 0, 0);
        fila.addView(boton("Regresar", new Runnable() { @Override public void run() { verAjustes(false); } }), new LinearLayout.LayoutParams(0, dp(56), 1));
        View hueco = new View(this);
        fila.addView(hueco, new LinearLayout.LayoutParams(dp(12), 1));
        fila.addView(boton("Apagar", new Runnable() { @Override public void run() {
            apagar();
            verAjustes(false);
        } }), new LinearLayout.LayoutParams(0, dp(56), 1));
        l.addView(fila);

        LinearLayout ac = tarjeta(l, "Actualización");
        if (Build.VERSION.SDK_INT >= 31) ac.addView(interruptor("Actualizarse sola al abrirla", "act_sola", true));
        version = texto("", 17, SUAVE);
        ac.addView(version);
        actualizar = boton("", new Runnable() { @Override public void run() {
            if (Actualizador.bajando()) { Actualizador.cancelar(); return; }
            if (!Actualizador.hay(Pantalla.this)) { Actualizador.buscar(Pantalla.this, true); return; }
            if (!permisoInstalar()) return;
            Actualizador.instalar(Pantalla.this);
        } });
        ac.addView(actualizar, alto());
        enlace = boton("", new Runnable() { @Override public void run() {
            if (!permisoInstalar()) return;
            if (Actualizador.enlaceListo(Pantalla.this)) Actualizador.abrirEnlace(Pantalla.this);
            else if (!Actualizador.hay(Pantalla.this)) Actualizador.buscar(Pantalla.this, true);
            else Actualizador.enlace(Pantalla.this);
        } });
        ac.addView(enlace, alto());
        ac.addView(boton("Actualizar el estéreo", new Runnable() { @Override public void run() {
            if (!Voz.hayApp()) { aviso("El estéreo no está conectado, o le falta la versión 2.1"); return; }
            Voz.actual.actualizarEstereo();
            aviso("Mira el estéreo. Si hay versión nueva, toca Instalar ahí.");
        } }), alto());

        l.addView(boton("Ordenar este menú a mi gusto", new Runnable() { @Override public void run() { ordenarMenu(); } }), alto());

        pendientes = tarjeta(l, "Falta por activar");

        LinearLayout ds0 = tarjeta(l, "Diseñar mi asistente");
        ds0.addView(texto("En lugar del círculo, un personaje que escucha, trabaja en su laptop, habla y baila según la música. Elige uno o dime tu idea y lo vamos ajustando. También por voz: “diseñar mi asistente”, “baila cumbia”.", 16, SUAVE));
        ds0.addView(boton("Diseñar", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Disenar.class)); } }), alto());
        ds0.addView(boton("Cambiar entre círculo y personaje", new Runnable() { @Override public void run() { boolean c = Orbe.traje().isEmpty(); Disenar.usar(Pantalla.this, c ? Disenar.ultimo(Pantalla.this) : ""); aviso(c ? "Puse a " + Traje.nombreDe(Orbe.traje()) : "Puse el círculo"); } }), alto());

        LinearLayout sg = tarjeta(l, "Seguridad");
        sg.addView(texto("Sistema de emergencia. Pide tu huella o el bloqueo de tu teléfono para entrar.", 16, SUAVE));
        sg.addView(boton("Abrir seguridad", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Seguridad.class)); } }), alto());
        LinearLayout en = tarjeta(l, "Encontrar mis teléfonos");
        en.addView(texto("Di “Alexa, ¿dónde estás?” y contesta a todo volumen. También puedes hacer sonar tu otro teléfono, ver dónde quedó o marcarlo como robado.", 16, SUAVE));
        en.addView(boton("Abrir", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Encontrar.class)); } }), alto());

        LinearLayout dw = tarjeta(l, "Datos y WiFi");
        dw.addView(texto("Mide tus datos y te avisa cuando se van acabando. Y el WiFi gratis de emergencia: si te quedas sin datos de viaje, Alexia se conecta sola al WiFi abierto que haya cerca.", 16, SUAVE));
        dw.addView(boton("Abrir datos y WiFi", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Redes.class)); } }), alto());

        LinearLayout fa = tarjeta(l, "Familia");
        if (Familia.familiar(this)) {
            fa.addView(texto("Tu asistente y tus datos. Aquí cambias tu nombre, tu personaje, tu música y le pides cosas a quien te invitó.", 16, SUAVE));
            fa.addView(boton("Mis datos", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Registro.class)); } }), alto());
        } else {
            fa.addView(texto("Comparte Alexia con tu familia: los invitas, les activas solo lo que ocupen, y te escriben lo que necesiten. Se maneja desde el teléfono y desde el estéreo.", 16, SUAVE));
            fa.addView(boton("Abrir el panel de la familia", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Panel.class)); } }), alto());
        }

        LinearLayout ca = tarjeta(l, "Calendario y pendientes");
        ca.addView(texto("Tu calendario, tareas, lista de compras y cuentas, guardados en este teléfono. Di: “qué tengo hoy”, “agrega leche a la lista”.", 16, SUAVE));
        ca.addView(boton("Abrir calendario", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Calendario.class)); } }), alto());

        LinearLayout ag = tarjeta(l, "Agua y caminar");
        ag.addView(texto("Pon tu meta de vasos de agua y de pasos. Alexia te va preguntando si ya tomaste agua y te invita a moverte, hasta tu meta del día. Di: “ya tomé agua”, “¿cuántos pasos llevo?”.", 16, SUAVE));
        ag.addView(boton("Abrir agua y caminar", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Agua.class)); } }), alto());

        LinearLayout bc = tarjeta(l, "Buscar una canción");
        bc.addView(texto("Si recuerdas un pedacito de la letra, di: “¿qué canción dice…?” y Alexia te la encuentra. Si la quieres buscar cantando o tarareando, di: “¿qué canción es esta?” y te abro el identificador de Google.", 16, SUAVE));
        bc.addView(boton("Buscar cantando o tarareando (Google)", new Runnable() { @Override public void run() { Intent i = getPackageManager().getLaunchIntentForPackage("com.google.android.googlequicksearchbox"); if (i != null) ir(i); else ir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=identificar+canci%C3%B3n"))); } }), alto());

        LinearLayout ry = tarjeta(l, "Recetas y ayudas");
        ry.addView(texto("Pídele una receta o un consejo (quitar el sarro, etc.): te da el paso a paso, te lo lee y te abre los mejores videos.", 15, SUAVE));
        ry.addView(boton("Abrir recetas y ayudas", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Ayudas.class)); } }), alto());
        LinearLayout or = tarjeta(l, "¿Qué se me da?");
        or.addView(texto("Unas preguntas sobre lo que te gusta y se te facilita, y Alexia te da una idea de tus aptitudes y qué trabajos podrías explorar. Es una guía, no un diagnóstico. Di: “¿qué se me da?”.", 16, SUAVE));
        or.addView(boton("Abrir orientación", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Orientacion.class)); } }), alto());

        LinearLayout bu = tarjeta(l, "Buscador");
        bu.addView(texto("Busca, lee y te resume. Di: “busca en internet…”, “investiga a fondo…” o “busca tacos cerca”. Lo que buscas viaja a Google o a Tavily para poder contestarte; tu ubicación exacta solo va a Google Maps cuando pides lugares.", 16, SUAVE));
        bu.addView(boton("Abrir el buscador", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Buscador.class)); } }), alto());
        bu.addView(boton("Poner la barra en mi pantalla de inicio", new Runnable() { @Override public void run() {
            android.appwidget.AppWidgetManager w = android.appwidget.AppWidgetManager.getInstance(Pantalla.this);
            if (!w.isRequestPinAppWidgetSupported() || !w.requestPinAppWidget(new android.content.ComponentName(Pantalla.this, Barra.class), null, null)) aviso("Déjale el dedo a tu pantalla de inicio, toca Widgets y elige Alexia");
        } }), alto());
        bu.addView(texto("Para que no se me acaben las búsquedas: saca una llave gratis de Tavily, sin tarjeta, y pégala aquí. Son 1,000 al mes. Una pregunta normal gasta 1; investigar a fondo, hasta 4.", 16, SUAVE));
        final EditText tv = campo(Datos.p(this).getString("tavily", "").isEmpty() ? "Llave de Tavily (opcional)" : "Llave guardada. Pega otra para cambiarla");
        tv.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        bu.addView(tv);
        bu.addView(boton("Guardar llave", new Runnable() { @Override public void run() { String x = tv.getText().toString().trim(); Datos.p(Pantalla.this).edit().putString("tavily", x).apply(); tv.setText(""); aviso(x.isEmpty() ? "Sin llave: uso el modo gratis" : "Llave guardada"); } }), alto());
        bu.addView(boton("Conseguir la llave", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://app.tavily.com"))); } }), alto());
        LinearLayout nv = tarjeta(l, "Notas de voz y tickets");
        nv.addView(texto("Di: “graba una nota”, “toma nota: …”, “guarda este ticket” o “dónde compro esto”.", 16, SUAVE));
        nv.addView(boton("Mis notas y grabadora", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Notas.class)); } }), alto());
        nv.addView(interruptor("Mandar mis notas a Productividad", "notas_prod", true));
        LinearLayout lb = tarjeta(l, "Audiolibros gratis");
        lb.addView(texto("Di: “dame un audiolibro de ventas y finanzas”, “sigue con mi audiolibro”, “adelanta 30 segundos” o “más rápido”.", 16, SUAVE));
        lb.addView(boton("Mis audiolibros", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Libros.class)); } }), alto());
        LinearLayout avs = tarjeta(l, "Alarmas y recordatorios");
        avs.addView(texto("Di: “pon la alarma a las 7” o “recuérdame a las 5 pasar por el paquete”.", 16, SUAVE));
        avs.addView(boton("Abrir", new Runnable() { @Override public void run() { ir(new Intent(Pantalla.this, Citas.class)); } }), alto());
        LinearLayout no = tarjeta(l, "Nombre al que responde");
        nombreTexto = texto("", 18, TEXTO);
        no.addView(nombreTexto);
        no.addView(texto("Escribe un nombre y dilo 5 veces, como lo dirías normalmente. Los largos y poco comunes fallan menos, como “Rigoberta” o “Copiloto”.\nSi a veces no te oye, usa “Enseñarle más”: repítelo con música, con el motor prendido o desde donde te sientas. Hazlo con el auto detenido.", 16, SUAVE));
        final EditText nn = campo("Nombre nuevo");
        nn.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
        no.addView(nn);
        no.addView(boton("Grabar y usar este nombre", new Runnable() { @Override public void run() {
            String x = nn.getText().toString().trim().replaceAll("\\s+", " ");
            if (x.length() < 3) { aviso("Escribe un nombre de 3 letras o más"); return; }
            grabarNombre(x);
        } }), alto());
        no.addView(boton("Enseñarle más el nombre que uso", new Runnable() { @Override public void run() {
            String x = Datos.p(Pantalla.this).getString("llamado", "");
            if (x.isEmpty()) { aviso("“Alexa” ya viene de fábrica. Esto es para un nombre que tú grabaste."); return; }
            grabarNombre(x, !Datos.rasgos(Pantalla.this, x).isEmpty());
        } }), alto());
        no.addView(boton("Cambiar a otro nombre guardado", new Runnable() { @Override public void run() { elegirNombre(false); } }), alto());
        no.addView(boton("Borrar un nombre", new Runnable() { @Override public void run() { elegirNombre(true); } }), alto());

        LinearLayout vo = tarjeta(l, "Voz de Alexia");
        vozTexto = texto("", 17, SUAVE);
        vo.addView(vozTexto);
        vo.addView(boton("Elegir voz", new Runnable() { @Override public void run() { elegirVoz(); } }), alto());
        vo.addView(masMenos("Tono", "voz_tono", 0, 1, -5, 5));
        vo.addView(masMenos("Velocidad", "voz_ritmo", 100, 10, 70, 140));
        vo.addView(boton("Escuchar cómo queda", new Runnable() { @Override public void run() { probarVoz(); } }), alto());
        vo.addView(gira("dj_voz", new String[]{"Voz del DJ: hombre, natural", "Voz del DJ: mujer, natural", "Voz del DJ: la misma de Alexia"}), alto());
        vo.addView(boton("Oír al DJ", new Runnable() { @Override public void run() { if (Voz.actual == null) aviso("Primero enciende a Alexia"); else Voz.actual.probarDj(); } }), alto());
        vo.addView(interruptor("Entenderte de corrido, sin esperar después del nombre", "de_corrido", false));
        vo.addView(interruptor("Voz más natural cuando hay internet", "voz_fina", true));
        vo.addView(boton("Estilo mayordomo elegante", new Runnable() { @Override public void run() { mayordomo(true); } }), alto());
        vo.addView(boton("Regresar a la voz normal", new Runnable() { @Override public void run() { mayordomo(false); } }), alto());
        vo.addView(boton("Pegar enlace de una voz", new Runnable() { @Override public void run() { pegarVoz(""); } }), alto());
        vo.addView(boton("Conectar con Dalevoz", new Runnable() { @Override public void run() { conectarDalevoz(""); } }), alto());

        LinearLayout am = tarjeta(l, "App de música");
        appMusTxt = texto("", 17, SUAVE);
        am.addView(appMusTxt);
        am.addView(boton("Elegir app de música", new Runnable() { @Override public void run() { elegirAppMusica(); } }), alto());
        am.addView(texto("Con Spotify funcionan TODAS las funciones (poner una canción por voz, DJ, sonar en el estéreo). Con otras apps: las abre y busca la canción, y los controles ◀ ⏸ ▶.", 16, SUAVE));
        pintarAppMus();

        LinearLayout sp = tarjeta(l, "Spotify (todas las funciones)");
        spotify = texto("", 17, SUAVE);
        sp.addView(spotify);
        sp.addView(boton("Conectar Spotify", new Runnable() { @Override public void run() { conectarSpotify(); } }), alto());
        sp.addView(texto("Cuando no haya internet pongo lo que tengas descargado. Para elegir qué: en Spotify abre tu lista descargada, toca Compartir, Copiar enlace, y pégalo aquí.", 16, SUAVE));
        final EditText lr = campo(Datos.p(this).getString("sin_red_uri", "").isEmpty() ? "Enlace de tu lista descargada" : "Lista guardada. Pega otra para cambiarla");
        sp.addView(lr);
        sp.addView(boton("Guardar lista sin internet", new Runnable() { @Override public void run() {
            String x = Salida.uri(lr.getText().toString());
            if (x.isEmpty()) { aviso("Ese enlace no es de una lista de Spotify"); return; }
            Datos.p(Pantalla.this).edit().putString("sin_red_uri", x).apply(); lr.setText(""); lr.setHint("Lista guardada. Pega otra para cambiarla"); aviso("Guardada para cuando no haya internet");
        } }), alto());

        LinearLayout an = tarjeta(l, "Anotar en Productividad");
        an.addView(texto("Di: “guarda en gastos 200 de gasolina en efectivo”, “necesito comprar leche, pan y huevo” o “nueva tarea: pagar la luz mañana a las 5”.\nSolo está guardado cuando oyes “Listo, quedó guardado”. Sin internet lo guardo aquí y lo mando después.", 16, SUAVE));
        an.addView(interruptor("Mandar a Productividad", "anotar", false));
        an.addView(texto("Si a un ingreso o gasto le falta la cantidad, el pago o la subcategoría, te lo pregunto. Escribe aquí tus subcategorías igual que en Productividad, separadas con comas. Si a una le dices de otra forma: Ue = uber efectivo", 16, SUAVE));
        for (final String tp : new String[]{"ingreso", "gasto"}) an.addView(boton("Subcategorías de " + tp, new Runnable() { @Override public void run() {
            final Categorias c = new Categorias(Voz.almacen(Pantalla.this));
            final EditText e = campo("");
            e.setSingleLine(false); e.setText(c.texto(tp)); e.setPadding(dp(20), dp(16), dp(20), dp(16));
            new AlertDialog.Builder(Pantalla.this).setTitle("Subcategorías de " + tp).setView(e).setNegativeButton("Cancelar", null).setPositiveButton("Guardar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) {
                if (Categorias.leer(e.getText().toString()).isEmpty()) { aviso("Escribe al menos una"); return; }
                c.guardar(tp, e.getText().toString()); aviso("Guardadas: " + c.nombres(tp));
            } }).show();
        } }), alto());
        an.addView(interruptor("Mis recordatorios también van a Tareas", "rec_tareas", true));
        notaCola = texto("", 16, AMBAR); an.addView(notaCola);
        an.addView(boton("Mandar lo pendiente", new Runnable() { @Override public void run() { Voz v = Voz.actual; if (v == null) aviso("Primero enciende a Alexia"); else if (v.cola().cuantas() == 0) aviso("No hay nada pendiente"); else v.mandarPendientes(); } }), alto());
        an.addView(boton("Borrar lo pendiente", new Runnable() { @Override public void run() { if (Voz.actual == null || Voz.actual.cola().cuantas() == 0) { aviso("No hay nada pendiente"); return; } new AlertDialog.Builder(Pantalla.this).setTitle("¿Borrar lo que falta mandar?").setMessage(Voz.actual.cola().lista()).setNegativeButton("No", null).setPositiveButton("Borrar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int k) { if (Voz.actual != null) Voz.actual.cola().vaciar(); } }).show(); } }), alto());
        notaUltima = texto("", 16, SUAVE); an.addView(notaUltima);
        final String[] dv = {"donde estaba", "Waze", "la pantalla de inicio", "ningún lado: ver Productividad"};
        final Button al = boton("", null);
        al.setText("Al guardar, regresar a " + dv[Datos.p(this).getInt("al_guardar", 0)]);
        al.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            int k = (Datos.p(Pantalla.this).getInt("al_guardar", 0) + 1) % 4;
            Datos.p(Pantalla.this).edit().putInt("al_guardar", k).apply();
            al.setText("Al guardar, regresar a " + dv[k]);
        } });
        an.addView(al, alto());

        LinearLayout rc = tarjeta(l, "Recibir una dirección con un código");
        rc.addView(texto("Di: “recibe una ubicación”. Sale un código que se escanea con la cámara de cualquier teléfono, sin instalar nada ni vincularse. Me mandan a dónde ir, te pregunto y, si aceptas, abro la ruta.", 16, SUAVE));
        rc.addView(boton("Mostrar mi código", new Runnable() { @Override public void run() { if (Voz.actual == null) aviso("Primero enciende a Alexia"); else Voz.actual.abrirBuzon(); } }), alto());

        LinearLayout di = tarjeta(l, "Direcciones entre teléfonos");
        di.addView(texto("Comparte una dirección de Waze o Maps con “Alexia Bluetooth” y se manda sola. Los dos teléfonos deben estar emparejados por Bluetooth.", 16, SUAVE));
        di.addView(texto("Cada teléfono pide permiso las primeras 2 veces. Después sus direcciones se abren solas.", 16, SUAVE));
        di.addView(boton("Olvidar teléfonos con permiso", new Runnable() { @Override public void run() { Voz.olvidarPermitidos(Pantalla.this); aviso("Listo. Volverán a pedir permiso."); } }), alto());
        di.addView(interruptor("Recibir direcciones en este teléfono", "recibir", true));
        di.addView(interruptor("Las que lleguen, abrirlas en el estéreo", "llegan_estereo", false));
        central = boton("", new Runnable() { @Override public void run() { hacerCentral(); } });
        di.addView(central, alto());
        di.addView(boton("Emparejar con otro teléfono", new Runnable() { @Override public void run() { ir(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); } }), alto());
        mandarA = boton("", new Runnable() { @Override public void run() { elegirTelefono(); } });
        di.addView(mandarA, alto());

        LinearLayout ll = tarjeta(l, "Llamadas y WhatsApp");
        ll.addView(texto("Di: “Alexa, llama a…” y el nombre. En el estéreo, toca Llamadas para ver tus contactos y el teclado.", 16, SUAVE));
        ll.addView(gira("llamada_por", new String[]{"Hablar con: el micrófono del teléfono", "Hablar con: el micrófono del estéreo"}), alto());
        ll.addView(texto("Con el micrófono del teléfono, la voz de la otra persona sale por el altavoz del teléfono. Android no deja separar las dos cosas.", 16, SUAVE));
        ll.addView(texto("El complemento Alexia Mensajes sirve para leer tus WhatsApp y para avisarte de los depósitos de Mercado Pago. Nada se envía solo: queda escrito y tú tocas enviar.", 16, SUAVE));
        ll.addView(boton("Descargar Alexia Mensajes", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/gamontiel7-droid/Alexia/raw/main/Mensajes.apk"))); } }), alto());
        ll.addView(interruptor("Avisar los depósitos de Mercado Pago", "mp", true));
        ll.addView(interruptor("Decir también la cantidad", "mp_monto", false));


        LinearLayout pr = tarjeta(l, "Probar escribiendo");
        final EditText e = campo("Ejemplo: pon cumbia");
        pr.addView(e);
        pr.addView(boton("Hacer esto", new Runnable() { @Override public void run() {
            String x = e.getText().toString().trim();
            if (Voz.actual == null) aviso("Primero enciende a Alexia");
            else if (!x.isEmpty()) Voz.actual.procesar(x);
        } }), alto());

        LinearLayout es = tarjeta(l, "Control en el estéreo");
        es.addView(interruptor("Permitir el control desde el estéreo", "estereo", true));
        estereo = texto("", 18, SUAVE);
        estereo.setTextIsSelectable(true);
        es.addView(estereo);
        es.addView(gira("mapa", new String[]{"Mapa preferido: Waze", "Mapa preferido: Google Maps"}), alto());
        es.addView(gira("mapa_en", new String[]{"Abrir mapas: en el estéreo", "Abrir mapas: en este teléfono", "Abrir mapas: en los dos"}), alto());
        if (Propia.sirve(this)) es.addView(interruptor("Red privada con el estéreo si se cae el WiFi (no usa internet ni Bluetooth)", "red_propia", true));
        es.addView(gira("sonido", new String[]{"Sonido: automático. Si falla el Bluetooth, por WiFi", "Sonido: siempre en el estéreo, por WiFi", "Sonido: solo por el teléfono"}), alto());
        musicaEn = boton("", new Runnable() { @Override public void run() { elegirMusica(); } });
        es.addView(musicaEn, alto());
        pintarMusica();
        es.addView(boton("Cambiar código", new Runnable() { @Override public void run() {
            Datos.p(Pantalla.this).edit().remove("codigo").apply();
            aviso("Código nuevo: " + Datos.codigo(Pantalla.this));
        } }), alto());
        es.addView(boton("Olvidar los estéreos conectados", new Runnable() { @Override public void run() {
            Datos.p(Pantalla.this).edit().remove("estereos").apply();
            aviso("Listo. Tendrán que pedir permiso otra vez.");
        } }), alto());

        LinearLayout dj = tarjeta(l, "Plática y DJ");
        dj.addView(texto("Pega aquí tu llave gratis de Gemini. Se guarda solo en este teléfono. Sin llave, las órdenes de música siguen funcionando.", 16, SUAVE));
        final EditText g = campo(Datos.p(this).getString("gemini", "").isEmpty() ? "Llave de Gemini" : "Llave guardada. Pega otra para cambiarla");
        g.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        dj.addView(g);
        dj.addView(boton("Guardar llave", new Runnable() { @Override public void run() {
            String x = g.getText().toString().trim();
            if (x.length() < 10) { aviso("Pega la llave completa"); return; }
            Datos.p(Pantalla.this).edit().putString("gemini", x).apply();
            g.setText("");
            g.setHint("Llave guardada. Pega otra para cambiarla");
            aviso("Llave guardada");
        } }), alto());
        dj.addView(boton("Conseguir la llave", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))); } }), alto());
        dj.addView(boton("Borrar la llave", new Runnable() { @Override public void run() {
            Datos.p(Pantalla.this).edit().remove("gemini").apply();
            g.setHint("Llave de Gemini");
            aviso("Llave borrada");
        } }), alto());

        dj.addView(interruptor("Seguir oyendo después de contestar", "seguir_platica", true));
        dj.addView(interruptor("Modo reunión", "reunion", false));
        dj.addView(texto("En reunión, cuando le pides algo la música no se corta: sigue de fondo y Alexia contesta encima. Le habla a todos, sin decir tu nombre ni “señor”.", 15, SUAVE));
        dj.addView(interruptor("Modo en fila", "enfila", false));
        dj.addView(texto("En fila, si ya suena algo las canciones que pidas se forman y suenan cuando acabe la de antes, en vez de cortarla. También puedes decir: “pon en la fila…”.", 15, SUAVE));
        LinearLayout me = tarjeta(l, "Que el DJ una las canciones");
        me.addView(texto("La mezcla la hace Spotify. Actívala una sola vez en este teléfono, con el auto detenido:\n1. Abre Spotify y toca tu foto.\n2. Ajustes y privacidad > Reproducción.\n3. Sube Crossfade a 12 segundos.\n4. Prende Automix, si aparece.\nLuego di: “modo DJ”, o “pon una mezcla de cumbias”.", 16, SUAVE));
        me.addView(boton("Abrir Spotify", new Runnable() { @Override public void run() {
            Intent i = getPackageManager().getLaunchIntentForPackage(Voz.SPOTIFY);
            if (i == null) aviso("No tienes instalado Spotify"); else ir(i);
        } }), alto());
        me.addView(interruptor("Ya lo activé en Spotify", "mezcla_lista", false));

        LinearLayout go = tarjeta(l, "Usar a Alexia en lugar de Google");
        go.addView(texto("Deja apretado el botón de inicio, o desliza desde una esquina, y sale Alexia.\n1. Toca el botón de abajo.\n2. Entra a “App de asistente digital” y elige Alexia.\nNo borres la app Google: Alexia usa su servicio para entender tu voz.", 16, SUAVE));
        go.addView(boton("Elegir a Alexia", new Runnable() { @Override public void run() { try { startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)); } catch (RuntimeException x) { ir(new Intent("android.settings.MANAGE_DEFAULT_APPS_SETTINGS")); } } }), alto());

        LinearLayout cm = tarjeta(l, "Cámara y traductor");
        cm.addView(texto("Di: “Alexa, graba”, “toma una foto”, “qué es esto” o “abre el traductor”.\nTus fotos y videos se guardan junto a los de tu cámara. Google Fotos los sube solo a tu nube si tiene encendida la copia de seguridad.", 16, SUAVE));
        cm.addView(texto("Traductor de pantalla: di “Alexa, traduce la pantalla” o “léeme la pantalla”. Queda un botón flotante para traducir encima de cualquier app. La imagen se manda a Gemini de Google para traducirla: no lo uses con tu banco ni con datos privados.", 16, SUAVE));
        cm.addView(boton("Abrir el traductor de pantalla", new Runnable() { @Override public void run() {
            if (!Settings.canDrawOverlays(Pantalla.this)) { aviso("Primero da el permiso de mostrar sobre otras apps, arriba en Falta por activar"); return; }
            moveTaskToBack(true);
            Lente.pedir(Pantalla.this, Notita.TRADUCE, "español");
        } }), alto());
        cm.addView(texto("Contra el mareo: di “Alexa, me estoy mareando”. Salen puntitos en las orillas que se mueven como el auto. Es para quien va de pasajero, no para el que maneja. Para quitarlos: “quita los puntitos”.", 16, SUAVE));
        cm.addView(boton("Poner o quitar los puntitos", new Runnable() { @Override public void run() { if (Mareo.actual != null) Mareo.quitar(); else if (!Mareo.poner(Pantalla.this)) aviso("Primero da el permiso de mostrar sobre otras apps"); } }), alto());
        cm.addView(boton("Revisar la copia en Google Fotos", new Runnable() { @Override public void run() { abrirApp("com.google.android.apps.photos", "Google Fotos"); } }), alto());
        cm.addView(texto("En Google Fotos toca tu foto, y ahí “Copia de seguridad”.", 16, SUAVE));

        LinearLayout co = tarjeta(l, "Conecta otro dispositivo");
        co.addView(texto("Enlaza otro aparato (otro teléfono o una tablet) para controlarlo desde aquí por voz y volumen. Instala Alexia ahí (entra como invitado, sin tu cuenta) y, en la misma red WiFi, se conecta solo. Toca el QR para verlo.", 16, SUAVE));
        co.addView(boton("WiFi aquí (misma red)", new Runnable() { @Override public void run() {
            aviso("Toca tu red y “Compartir” para pasarle tu WiFi al otro aparato, así quedan los dos en la misma red.");
            try {
                if (android.os.Build.VERSION.SDK_INT >= 29) ir(new Intent(android.provider.Settings.Panel.ACTION_WIFI));
                else ir(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS));
            } catch (Exception e) { try { ir(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)); } catch (Exception e2) { } }
        } }), alto());
        final android.widget.ImageView qr = new android.widget.ImageView(this);
        qr.setVisibility(View.GONE); qr.setAdjustViewBounds(true);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(dp(220), dp(220)); qp.topMargin = dp(8); qp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        co.addView(qr, qp);
        co.addView(boton("Mostrar código QR", new Runnable() { @Override public void run() {
            qr.setVisibility(View.VISIBLE);
            final String enlace = "https://github.com/gamontiel7-droid/Alexia/raw/main/Alexia.apk";
            new Thread(new Runnable() { @Override public void run() {
                android.graphics.Bitmap b = null;
                try {
                    String u = "https://api.qrserver.com/v1/create-qr-code/?size=500x500&margin=12&data=" + java.net.URLEncoder.encode(enlace, "UTF-8");
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
                    c.setConnectTimeout(8000); c.setReadTimeout(8000);
                    java.io.InputStream in = c.getInputStream(); try { b = android.graphics.BitmapFactory.decodeStream(in); } finally { in.close(); }
                } catch (Exception e) { /* sin internet o falló el servicio */ }
                final android.graphics.Bitmap bb = b;
                runOnUiThread(new Runnable() { @Override public void run() { if (bb != null) qr.setImageBitmap(bb); else aviso("No pude generar el QR ahorita. Revisa tu internet o usa Compartir liga."); } });
            } }, "qr").start();
        } }), alto());
        co.addView(boton("Compartir liga de instalación", new Runnable() { @Override public void run() { ir(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Instala Alexia para controlarla desde mi teléfono: https://github.com/gamontiel7-droid/Alexia/raw/main/Alexia.apk"), "Compartir Alexia")); } }), alto());
        co.addView(texto("Dispositivos enlazados", 17, TEXTO));
        final LinearLayout listaDisp = columna();
        co.addView(listaDisp);
        pintarDispositivos(listaDisp);

        LinearLayout aj = tarjeta(l, "Otros ajustes");
        aj.addView(boton("Regresar los botones a su lugar", new Runnable() { @Override public void run() {
            android.content.SharedPreferences.Editor e = Datos.p(Pantalla.this).edit();
            for (String k : Inicio.MOVIBLES) e.remove(k + "_x").remove(k + "_y");
            e.apply();
            inicio.rearmar();
            aviso("Listo");
        } }), alto());
        aj.addView(interruptor("Círculo flotante sobre otras apps", "flotante", true));
        aj.addView(interruptor("Circulito para controlar la música (no sale con el auto conectado)", "mando_bola", false));
        aj.addView(gira("luz", new String[]{"Pantalla: automática (día y noche)", "Pantalla: de día", "Pantalla: de noche"}), alto());
        aj.addView(texto("Qué tan fácil se activa con su nombre", 17, TEXTO));
        final Button s = boton("", null);
        final String[] n = {"Poco sensible", "Normal", "Muy sensible"};
        s.setText(n[Datos.p(this).getInt("sensible", 1)]);
        s.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            int k = (Datos.p(Pantalla.this).getInt("sensible", 1) + 1) % 3;
            Datos.p(Pantalla.this).edit().putInt("sensible", k).apply();
            s.setText(n[k]);
        } });
        aj.addView(s, alto());
        aj.addView(boton("Lo que le pedí recordar de mí", new Runnable() { @Override public void run() {
            String g = Voz.recuerdos(Pantalla.this);
            AlertDialog.Builder d = new AlertDialog.Builder(Pantalla.this).setTitle("Lo que recuerdo de ti").setMessage(g.isEmpty() ? "Nada todavía. Dile: “acuérdate de que…”. Se guarda en este teléfono y se usa al platicar con Gemini." : "• " + g.replace("\n", "\n• ")).setPositiveButton("Cerrar", null);
            if (!g.isEmpty()) d.setNegativeButton("Borrar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface x, int w) { Datos.p(Pantalla.this).edit().remove("recuerdos").apply(); aviso("Borrado"); } });
            d.show();
        } }), alto());
        aj.addView(boton("Ver o borrar mis gustos", new Runnable() { @Override public void run() {
            String g = new Gustos(Voz.almacen(Pantalla.this)).resumen();
            AlertDialog.Builder d = new AlertDialog.Builder(Pantalla.this).setTitle("Tus gustos").setMessage(g.isEmpty() ? "Todavía no hay nada guardado. Dile: “me gusta esta canción”." : g).setPositiveButton("Cerrar", null);
            if (!g.isEmpty()) d.setNegativeButton("Borrar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface x, int w) {
                if (Voz.actual != null) Voz.actual.olvidarGustos(); else new Gustos(Voz.almacen(Pantalla.this)).olvidar();
                aviso("Gustos borrados");
            } });
            d.show();
        } }), alto());
        aj.addView(interruptor("Regresar a Waze después de poner música", "volver", true));

        lista = l;
        for (int i = l.indexOfChild(pendientes) + 1; i < l.getChildCount(); i++) {
            View v = l.getChildAt(i);
            cuadros.put(((TextView) ((LinearLayout) v).getChildAt(0)).getText().toString(), v);
        }
        acomodar();

        mostrarFalla();
    }

    // ---------- Donde suena la musica ----------
    private Button musicaEn;
    private void pintarMusica() { String n = Datos.p(this).getString("musica_en", ""); musicaEn.setText("La música suena: " + (n.isEmpty() ? "en este teléfono" : "en el estéreo (" + n + ")")); }

    /** Boton que va pasando por sus opciones. */

    void elegirMusica() {
        final SpotifyWeb w = Voz.web(getApplicationContext());
        if (!w.conectado()) { aviso("Primero conecta Spotify"); return; }
        aviso("Buscando aparatos con Spotify abierto…");
        new Thread(new Runnable() { @Override public void run() {
            List<String> l = null;
            try { l = w.aparatos(); } catch (Exception e) { /* se avisa abajo */ }
            final List<String> r = l;
            h.post(new Runnable() { @Override public void run() {
                if (isFinishing()) return;
                if (r == null) { aviso("Spotify no contestó. Intenta otra vez."); return; }
                r.add(0, "En este teléfono");
                if (r.size() < 3) aviso("Si no ves tu estéreo, abre Spotify ahí con la misma cuenta y vuelve a tocar aquí");
                lista("¿Dónde suena la música?", r.toArray(new String[0]), new Elegido() { @Override public void es(int k) {
                    Datos.p(Pantalla.this).edit().putString("musica_en", k == 0 ? "" : r.get(k)).apply();
                    pintarMusica();
                } });
            } });
        } }).start();
    }

    // ---------- Nombre ----------

    private void pintarNombre() { nombreTexto.setText(Datos.p(this).getString("llamado", "").isEmpty() ? "Ahora: Alexa o Alexia" : "Ahora: " + Datos.llamado(this)); }

    private void usarNombre(String n) {
        Datos.p(this).edit().putString("llamado", n).commit();
        pintarNombre();
        if (Voz.actual != null) Voz.actual.grabarNombre(false);
    }

    private void elegirNombre(final boolean borrar) {
        final List<String> l = Datos.nombres(this);
        if (!borrar) l.add(0, "Alexa o Alexia");
        if (l.isEmpty()) { aviso("Todavía no has grabado ninguno"); return; }
        lista(borrar ? "¿Cuál borro?" : "¿A cuál responde?", l.toArray(new String[0]), new Elegido() { @Override public void es(int w) {
            if (!borrar) { usarNombre(w == 0 ? "" : l.get(w)); aviso("Listo. Di: " + Datos.llamado(Pantalla.this)); return; }
            Datos.borrarNombre(Pantalla.this, l.get(w));
            if (l.get(w).equals(Datos.p(Pantalla.this).getString("llamado", ""))) usarNombre("");
            aviso("Borrado");
        } });
    }

    /** Lo pide el diseñador: grabar como nombre el del personaje. */
    static volatile String porNombrar = "";
    private void grabarNombre(String n) { grabarNombre(n, false); }
    /** mas: se suma a lo que ya sabia de ese nombre. */
    private void grabarNombre(final String n, final boolean mas) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7); return; }
        final TextView t = texto("Prepárate…", 24, TEXTO);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), dp(24), dp(20), dp(24));
        final AlertDialog d = new AlertDialog.Builder(this).setTitle(n).setView(t).setNegativeButton("Cancelar", null).setCancelable(false).create();
        d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() { @Override public void onDismiss(android.content.DialogInterface x) {
            grabador = null;
            if (Voz.actual != null) Voz.actual.grabarNombre(false);
        } });
        d.show();
        if (Voz.actual != null) Voz.actual.grabarNombre(true);
        Thread h1 = new Thread(new Runnable() { @Override public void run() {
            final Thread yo = Thread.currentThread();
            String mal = null;
            try {
                final List<short[]> l = grabar5(n, t, yo, false);
                if (grabador != yo) return;
                decirEn(t, "Aprendiendo tu voz…\nPuede tardar medio minuto.");
                Oido o = new Oido(getAssets().open("oido.bin"));
                List<float[]> ra = Nombre.rasgos(o, l, 1f, true);
                if (mas) { List<float[]> de = Datos.rasgos(Pantalla.this, n); de.addAll(ra); ra = de.size() > 420 ? new java.util.ArrayList<float[]>(de.subList(de.size() - 420, de.size())) : de; }
                float[] m = Nombre.calcular(getAssets().open("nombre.bin"), ra);
                if (Nombre.prueba(o, m, l, 0.95f) < (mas ? 3 : 4)) throw new IllegalStateException("No te salió parecido las 5 veces. Intenta otra vez, sin ruido.");
                if (grabador != yo) return;
                Datos.guardarNombre(Pantalla.this, n, m);
                Datos.guardarRasgos(Pantalla.this, n, ra);
            } catch (IllegalStateException e) { mal = e.getMessage(); }
            catch (Exception e) { mal = "No pude grabar. Cierra otras apps que usen el micrófono."; }
            final String r = mal;
            h.post(new Runnable() { @Override public void run() {
                if (grabador != yo) return;
                if (r == null) usarNombre(n);
                if (d.isShowing()) d.dismiss();
                aviso(r == null ? "Listo. Ahora di: " + n : r);
            } });
        } }, "nombre");
        grabador = h1;
        h1.start();
    }

    // ---------- Voz ----------

    private void pintarVoz() {
        android.content.SharedPreferences p = Datos.p(this);
        boolean con = !p.getString("dalevoz", "").isEmpty();
        vozTexto.setText("Ahora: " + (p.getString("voz_id", "").isEmpty() ? "propia" + (p.getString("voz_tel_nombre", "").isEmpty() ? "" : " (" + p.getString("voz_tel_nombre", "") + ")") : p.getString("voz_nombre", "")) + "\n" + (con ? "Las propias no tienen tope. Si Dalevoz se queda sin las gratis del día, contesto con la propia." : "Las propias no usan internet ni tienen tope."));
    }

    /** Voz grave de hombre, pausada, y trato formal. Es un estilo propio, no la voz de nadie. */
    private void mayordomo(boolean si) {
        if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; }
        android.content.SharedPreferences.Editor e = Datos.p(this).edit().putBoolean("mayordomo", si).remove("voz_id").remove("voz_nombre").remove("voz_mia").putInt("voz_tono", si ? -2 : 0).putInt("voz_ritmo", si ? 90 : 100);
        String n = si ? Voz.actual.vozDeHombre() : "";
        if (!si) e.remove("voz_tel").remove("voz_tel_nombre");
        else if (!n.isEmpty()) e.putString("voz_tel", n).putString("voz_tel_nombre", "mayordomo");
        e.commit();
        for (Runnable r : pintores) r.run();
        pintarVoz();
        if (si && n.isEmpty()) aviso("Dejé el tono grave. Para una voz de hombre toca Elegir voz.");
        probarVoz();
    }
    private void probarVoz() {
        if (Voz.actual == null) aviso("Primero enciende a Alexia"); else Voz.actual.probarVoz();
    }

    /** Botones grandes de menos y mas para un ajuste de la voz. */
    private View masMenos(final String nombre, final String clave, final int normal, final int paso, final int min, final int max) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, dp(12), 0, 0);
        final TextView t = texto("", 18, TEXTO);
        t.setGravity(Gravity.CENTER);
        final Runnable pinta = new Runnable() { @Override public void run() {
            int v = Datos.p(Pantalla.this).getInt(clave, normal), d = (v - normal) / paso;
            t.setText(nombre + "\n" + (d == 0 ? "normal" : d > 0 ? "+" + d : "" + d));
        } };
        for (int k = -1; k <= 1; k++) {
            if (k == 0) { f.addView(t, new LinearLayout.LayoutParams(0, -2, 2)); continue; }
            final int s = k * paso;
            Button b = boton(k < 0 ? "−" : "+", new Runnable() { @Override public void run() {
                int v = Math.max(min, Math.min(max, Datos.p(Pantalla.this).getInt(clave, normal) + s));
                Datos.p(Pantalla.this).edit().putInt(clave, v).apply();
                pinta.run();
            } });
            b.setTextSize(26);
            b.setContentDescription((k < 0 ? "Menos " : "Más ") + nombre);
            f.addView(b, new LinearLayout.LayoutParams(0, dp(60), 1));
        }
        pintores.add(pinta);
        pinta.run();
        return f;
    }

    private void conectarDalevoz(String codigo) {
        final EditText e = campo("Pega aquí el código");
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setText(codigo);
        LinearLayout c = columna();
        c.setPadding(dp(20), dp(8), dp(20), 0);
        c.addView(texto(codigo.isEmpty() ? "1. Abre Dalevoz.\n2. Entra a Ajustes y busca “Conectar una app”.\n3. Escribe Alexia y toca “Generar código”.\n4. Regresa aquí y pégalo." : "Dalevoz mandó su código. Conéctalo solo si tú lo pediste.", 17, TEXTO));
        c.addView(e);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Conectar Dalevoz").setView(c)
            .setPositiveButton("Conectar", null).setNegativeButton("Cerrar", null)
            .setNeutralButton("Abrir Dalevoz", null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { ir(new Intent(Intent.ACTION_VIEW, Uri.parse(Dalevoz.CASA))); } });
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            try {
                Datos.p(Pantalla.this).edit().putString("dalevoz", Dalevoz.clave(e.getText().toString())).apply();
                d.dismiss();
                elegirDeDalevoz();
            } catch (Dalevoz.Falla x) { aviso(x.getMessage()); }
        } });
    }

    private void elegirVoz() {
        lista("¿Cuáles voces quieres ver?", new String[]{"Propias de Alexia\nSin internet y sin tope", "De Dalevoz\nCon tope gratis por día"}, new Elegido() { @Override public void es(int w) { if (w == 0) elegirPropia(); else elegirDeDalevoz(); } });
    }

    private void elegirPropia() {
        if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; }
        final List<android.speech.tts.Voice> l = Voz.actual.vocesPropias();
        final java.util.LinkedHashMap<String, List<android.speech.tts.Voice>> g = new java.util.LinkedHashMap<String, List<android.speech.tts.Voice>>();
        for (android.speech.tts.Voice v : l) {
            String c = v.getLocale().getCountry().equals("US") ? "Latino (Estados Unidos)" : v.getLocale().getCountry().isEmpty() ? "Español" : Dalevoz.lugar("es-" + v.getLocale().getCountry());
            if (!g.containsKey(c)) g.put(c, new ArrayList<android.speech.tts.Voice>());
            g.get(c).add(v);
        }
        final String[] n = g.keySet().toArray(new String[0]), t = new String[n.length + 1];
        for (int i = 0; i < n.length; i++) t[i] = n[i] + " (" + g.get(n[i]).size() + ")";
        t[n.length] = "Bajar más voces";
        lista("Voces propias", t, new Elegido() { @Override public void es(int w) {
            if (w == n.length) {
                aviso("Entra a Español e instala las voces que quieras. Luego regresa aquí.");
                try { startActivity(new Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)); }
                catch (RuntimeException e) { ir(new Intent("com.android.settings.TTS_SETTINGS")); }
                return;
            }
            probarPropias(n[w], g.get(n[w]));
        } });
    }

    /** Cada voz trae su botón Probar; al elegir una queda puesta. La lista sigue abierta para comparar. */
    private void probarPropias(final String lugar, final List<android.speech.tts.Voice> l) {
        ScrollView s = new ScrollView(this);
        final LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); s.addView(col);
        new AlertDialog.Builder(this).setTitle(lugar).setView(s).setPositiveButton("Listo", null).show();
        filasVoz(col, lugar, l);
    }
    private void filasVoz(final LinearLayout col, final String lugar, final List<android.speech.tts.Voice> l) {
        col.removeAllViews();
        for (int i = 0; i < l.size(); i++) {
            final int w = i; final android.speech.tts.Voice v = l.get(i);
            final boolean puesta = v.getName().equals(Datos.p(this).getString("voz_tel", "")) && Datos.p(this).getString("voz_id", "").isEmpty();
            LinearLayout fila = new LinearLayout(this);
            fila.addView(boton((puesta ? "✓ " : "") + "Voz " + (w + 1), new Runnable() { @Override public void run() {
                Datos.p(Pantalla.this).edit().putString("voz_tel", v.getName()).putString("voz_tel_nombre", "Voz " + (w + 1) + ", " + lugar).remove("voz_id").apply();
                ponerVoz(null); filasVoz(col, lugar, l); aviso("Esta voz quedó para Alexia");
            } }), new LinearLayout.LayoutParams(0, -2, 2));
            fila.addView(boton("▶ Probar", new Runnable() { @Override public void run() { if (Voz.actual != null) Voz.actual.probarVoz(v.getName(), "Hola, soy Alexia. Así me oigo."); } }), new LinearLayout.LayoutParams(0, -2, 1));
            col.addView(fila, alto());
        }
    }

    private void elegirDeDalevoz() {
        final String k = Datos.p(this).getString("dalevoz", "");
        if (k.isEmpty()) { conectarDalevoz(""); return; }
        aviso("Buscando tus voces…");
        new Thread(new Runnable() { @Override public void run() {
            List<Dalevoz.Una> l = null;
            String m = "";
            try { l = new Dalevoz(new java.io.File(getCacheDir(), "voz"), k).voces(); } catch (Dalevoz.Falla e) { m = e.getMessage(); }
            final List<Dalevoz.Una> r = l;
            final String mal = m;
            h.post(new Runnable() { @Override public void run() {
                if (isFinishing()) return;
                if (r == null) aviso(mal); else elegirSexo(r);
            } });
        } }).start();
    }

    private void elegirSexo(final List<Dalevoz.Una> l) {
        final String[] s = {"F", "M", "", "tel"};
        lista("¿Qué voz quieres?", new String[]{"Mujer", "Hombre", "Ver todas", "Mejor una voz propia"}, new Elegido() { @Override public void es(int w) {
            if (s[w].equals("tel")) { elegirPropia(); return; }
            List<Dalevoz.Una> r = new java.util.ArrayList<Dalevoz.Una>();
            for (Dalevoz.Una u : l) if (s[w].isEmpty() || u.sexo.equals(s[w])) r.add(u);
            elegirPais(r);
        } });
    }

    private void elegirPais(final List<Dalevoz.Una> l) {
        final java.util.LinkedHashMap<String, List<Dalevoz.Una>> g = new java.util.LinkedHashMap<String, List<Dalevoz.Una>>();
        for (Dalevoz.Una u : l) {
            String n = u.mia ? "Mis voces guardadas" : Dalevoz.lugar(u.lugar);
            if (!g.containsKey(n)) g.put(n, new java.util.ArrayList<Dalevoz.Una>());
            g.get(n).add(u);
        }
        if (g.isEmpty()) { aviso("Dalevoz no tiene voces de ese tipo"); return; }
        final String[] n = g.keySet().toArray(new String[0]), t = new String[n.length];
        for (int i = 0; i < n.length; i++) t[i] = n[i] + " (" + g.get(n[i]).size() + ")";
        lista("¿De qué país?", t, new Elegido() { @Override public void es(int w) {
            final List<Dalevoz.Una> v = g.get(n[w]);
            String[] e = new String[v.size()];
            for (int i = 0; i < e.length; i++) e[i] = v.get(i).etiqueta() + (v.get(i).creada ? "\n(suena con una voz parecida)" : "");
            lista(n[w], e, new Elegido() { @Override public void es(int q) { ponerVoz(v.get(q)); } });
        } });
    }

    private interface Elegido { void es(int w); }
    private void lista(String titulo, String[] n, final Elegido r) {
        new AlertDialog.Builder(this).setTitle(titulo).setItems(n, new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { r.es(w); } }).show();
    }

    private void ponerVoz(Dalevoz.Una u) {
        android.content.SharedPreferences.Editor e = Datos.p(this).edit();
        e.remove("voz_graves").remove("voz_medios").remove("voz_agudos");
        if (u == null) e.remove("voz_id").remove("voz_nombre").remove("voz_mia");
        else e.putString("voz_id", u.id).putBoolean("voz_mia", u.mia).putString("voz_nombre", u.etiqueta() + (u.lugar.isEmpty() ? "" : ", " + Dalevoz.lugar(u.lugar)));
        e.apply();
        pintarVoz();
        probarVoz();
    }

    /** Dalevoz puede mandar su codigo directo con alexia-axel://voz?c=... Siempre se pregunta antes. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); }
    private void revisarEnlace() {
        Intent i = getIntent();
        // Se abrio dejando apretado el boton de inicio, en lugar del asistente de Google.
        if (i != null && (Intent.ACTION_ASSIST.equals(i.getAction()) || "android.intent.action.VOICE_COMMAND".equals(i.getAction()))) {
            setIntent(new Intent());
            verAjustes(false); escribir(false);
            h.postDelayed(new Runnable() { @Override public void run() { if (visible) { if (Voz.actual == null) tocarCirculo(); else Voz.actual.activar(); } } }, 500);
            return;
        }
        Uri u = i == null ? null : i.getData();
        if (u == null || !"alexia-axel".equals(u.getScheme()) || !"voz".equals(u.getHost())) return;
        setIntent(new Intent());
        String c = u.getQueryParameter("c");
        if (c != null && c.length() < 2000) { if (Dalevoz.paquete(c) != null) pegarVoz(c); else conectarDalevoz(c); }
    }

    /** Guarda la voz que viene en un enlace de Dalevoz: su voz, tono, velocidad, graves y agudos. */
    private void pegarVoz(String enlace) {
        final EditText e = campo("Pega aquí el enlace");
        ClipboardManager cb = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        CharSequence x = null;
        if (enlace.isEmpty()) try { ClipData cd = cb.getPrimaryClip(); if (cd != null && cd.getItemCount() > 0) x = cd.getItemAt(0).getText(); } catch (RuntimeException z) { /* sin permiso */ }
        if (x != null && Dalevoz.paquete(x.toString()) != null) enlace = x.toString();
        e.setText(enlace);
        LinearLayout c = columna();
        c.setPadding(dp(20), dp(8), dp(20), 0);
        c.addView(texto("En Dalevoz comparte tu voz y copia el enlace. Pégalo aquí para que Alexia hable con ese tono.", 17, TEXTO));
        c.addView(e);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Voz de un enlace").setView(c).setPositiveButton("Guardar voz", null).setNegativeButton("Cerrar", null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final String k = Dalevoz.paquete(e.getText().toString());
            if (k == null) { aviso("Ese no es un enlace de voz de tu Dalevoz"); return; }
            d.dismiss();
            aviso("Leyendo la voz…");
            final String llave = Datos.p(Pantalla.this).getString("dalevoz", "");
            new Thread(new Runnable() { @Override public void run() {
                List<Dalevoz.Receta> l = null;
                List<Dalevoz.Una> mias = new ArrayList<Dalevoz.Una>();
                String m = "";
                try { l = Dalevoz.recetas(k, Dalevoz.CASA); } catch (Dalevoz.Falla z) { m = z.getMessage(); }
                if (l != null && !llave.isEmpty()) try { mias = new Dalevoz(new java.io.File(getCacheDir(), "voz"), llave).voces(); } catch (Dalevoz.Falla z) { /* se usa la parecida */ }
                final List<Dalevoz.Receta> r = l;
                final List<Dalevoz.Una> n = mias;
                final String mal = m;
                h.post(new Runnable() { @Override public void run() {
                    if (isFinishing()) return;
                    if (r == null) { aviso(mal); return; }
                    if (r.size() == 1) { usarReceta(r.get(0), n); return; }
                    String[] s = new String[r.size()];
                    for (int i = 0; i < s.length; i++) s[i] = r.get(i).nombre;
                    lista("¿Cuál voz uso?", s, new Elegido() { @Override public void es(int w) { usarReceta(r.get(w), n); } });
                } });
            } }).start();
        } });
    }

    private void usarReceta(Dalevoz.Receta x, List<Dalevoz.Una> mias) {
        android.content.SharedPreferences.Editor e = Datos.p(this).edit();
        String id = x.tipo.equals("creada") ? x.parecida() : "";
        boolean mia = false;
        if (id.isEmpty()) for (Dalevoz.Una u : mias) if (u.mia && u.nombre.equals(x.nombre)) { id = u.id; mia = true; }
        if (id.isEmpty()) { aviso(mias.isEmpty() ? "Primero toca Conectar con Dalevoz; esa voz solo suena desde ahí" : "Esa voz es solo una muestra. Guárdala en tu Dalevoz primero."); return; }
        e.putString("voz_id", id).putBoolean("voz_mia", mia).putString("voz_nombre", x.nombre + (mia ? "" : " (parecida)"))
            .putInt("voz_tono", x.tono).putInt("voz_ritmo", x.ritmo).putInt("voz_graves", x.graves).putInt("voz_medios", x.medios).putInt("voz_agudos", x.agudos).apply();
        for (Runnable r : pintores) r.run();
        pintarVoz();
        if (Datos.p(this).getString("dalevoz", "").isEmpty()) aviso("Voz guardada. Por ahora uso la voz del teléfono con ese tono; conecta Dalevoz para la otra.");
        else aviso("Voz guardada: " + x.nombre);
        probarVoz();
    }
    private final List<Runnable> pintores = new ArrayList<Runnable>();

    /** Espera en este mismo telefono la respuesta de Spotify despues de aceptar. */
    private void conectarSpotify() {
        final android.content.Context app = getApplicationContext();
        new Thread(new Runnable() { @Override public void run() {
            ServerSocket ss = null;
            String m = "No se conectó Spotify. Intenta otra vez.";
            try {
                synchronized (Pantalla.class) { if (espera != null) espera.close(); }
                InetAddress yo = InetAddress.getByName("127.0.0.1");
                try { ss = new ServerSocket(SpotifyWeb.PUERTO, 4, yo); } catch (java.io.IOException e) { ss = new ServerSocket(0, 4, yo); }
                synchronized (Pantalla.class) { espera = ss; }
                SpotifyWeb w = Voz.web(app);
                final String u = w.direccionEntrar(ss.getLocalPort());
                h.post(new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } });
                ss.setSoTimeout(300000);
                while (true) {
                    Socket s = ss.accept();
                    try {
                        s.setSoTimeout(5000);
                        String l = new java.io.BufferedReader(new java.io.InputStreamReader(s.getInputStream(), "ISO-8859-1")).readLine();
                        String[] p = l == null ? new String[0] : l.split(" ");
                        if (p.length < 2 || !p[1].startsWith("/callback?")) { s.getOutputStream().write("HTTP/1.1 404 No\r\nConnection: close\r\n\r\n".getBytes("UTF-8")); continue; }
                        Uri r = Uri.parse("http://127.0.0.1" + p[1]);
                        if (r.getQueryParameter("code") == null) m = "No aceptaste el permiso de Spotify";
                        else try { w.terminarEntrada(r.getQueryParameter("code"), r.getQueryParameter("state")); m = "Spotify conectado"; }
                        catch (SpotifyWeb.Falla e) { m = e.getMessage(); }
                        s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nConnection: close\r\n\r\n<!DOCTYPE html><meta name=viewport content='width=device-width'><title>Alexia</title><body style='background:#0b1220;color:#eef4ff;font:24px sans-serif;text-align:center;padding:80px 24px'><p>" + m + "</p><p><a style='display:inline-block;background:#19b6d9;color:#04202a;padding:18px 30px;border-radius:16px;text-decoration:none;font-weight:700' href='alexia-axel://abrir'>Regresar a Alexia</a></p>").getBytes("UTF-8"));
                        s.getOutputStream().flush();
                        break;
                    } finally { s.close(); }
                }
            } catch (java.net.SocketException e) { return; }
            catch (Exception e) { /* se avisa abajo */ }
            finally { if (ss != null) try { ss.close(); } catch (java.io.IOException e) { /* cerrado */ } }
            final String f = m;
            h.post(new Runnable() { @Override public void run() { Toast.makeText(app, f, Toast.LENGTH_LONG).show(); } });
        } }).start();
    }
    private static ServerSocket espera;
    private Permiso dirVista;
    private AlertDialog dirDialogo;
    private String preguntado = "", preguntadoMio = "";

    /** Este telefono recibe las direcciones: se anuncia como Alexia Bluetooth por 5 minutos. */
    private void hacerCentral() {
        if (!Enlace.permisoAnuncio(this)) { requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE}, 10); return; }
        if (!Enlace.encendido(this)) { aviso("Primero enciende el Bluetooth"); return; }
        final boolean ya = Enlace.NOMBRE.equals(Enlace.miNombre(this));
        AlertDialog.Builder d = new AlertDialog.Builder(this).setTitle("Recibir como Alexia Bluetooth")
            .setMessage("Este teléfono se verá con ese nombre por Bluetooth, también en tu estéreo. Durante 5 minutos otros podrán encontrarlo; acepta solo tus teléfonos.")
            .setPositiveButton(ya ? "Que me encuentren" : "Activar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface x, int w) {
                if (!ya) {
                    Datos.p(Pantalla.this).edit().putString("bt_antes", Enlace.miNombre(Pantalla.this)).apply();
                    if (!Enlace.ponerNombre(Pantalla.this, Enlace.NOMBRE)) { aviso("Tu teléfono no dejó cambiar el nombre. Cámbialo en Ajustes > Bluetooth."); return; }
                }
                Datos.p(Pantalla.this).edit().putBoolean("recibir", true).apply();
                ir(new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(android.bluetooth.BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300));
            } }).setNeutralButton("Cerrar", null);
        if (ya) d.setNegativeButton("Volver a mi nombre", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface x, int w) {
            String n = Datos.p(Pantalla.this).getString("bt_antes", "");
            Enlace.ponerNombre(Pantalla.this, n.isEmpty() ? Build.MODEL : n);
        } });
        d.show();
    }

    private void elegirTelefono() {
        if (!Enlace.permiso(this)) { requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 8); return; }
        final List<android.bluetooth.BluetoothDevice> l = Enlace.telefonos(this);
        final String[] n = new String[l.size() + 3], k = new String[n.length];
        n[0] = "A Alexia Bluetooth; si no está, preguntar"; k[0] = "";
        n[1] = "Siempre en este teléfono"; k[1] = "aqui";
        n[2] = "Siempre al estéreo"; k[2] = "estereo";
        for (int i = 0; i < l.size(); i++) { n[i + 3] = "Siempre a " + Enlace.nombre(l.get(i)); k[i + 3] = l.get(i).getAddress(); }
        if (l.isEmpty()) aviso("Para ver tu otro teléfono aquí, primero empareja los dos por Bluetooth");
        new AlertDialog.Builder(this).setTitle("Al compartir una dirección").setItems(n, new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) {
            Datos.p(Pantalla.this).edit().putString("mandar_a", k[w]).putString("mandar_nombre", w == 0 ? "" : n[w]).apply();
        } }).show();
    }

    @Override protected void onResume() {
        super.onResume();
        visible = true;
        pintarVoz();
        pintarNombre();
        if (!porNombrar.isEmpty()) { final String n = porNombrar; porNombrar = ""; h.postDelayed(new Runnable() { @Override public void run() { if (visible) grabarNombre(n); } }, 500); }
        revisarEnlace();
        h.post(refresco);
        if (System.currentTimeMillis() - Datos.p(this).getLong("buscado", 0) > 20 * 60000L || Actualizador.nueva == 0) Actualizador.buscar(this, false);
        if (encenderAlVolver) { encenderAlVolver = false; encender(); }
        else if (Voz.actual == null && Datos.p(this).getBoolean("encendida", false) && tiene(Manifest.permission.RECORD_AUDIO)) encender();
    }

    @Override protected void onPause() { super.onPause(); visible = false; h.removeCallbacks(refresco); }

    private void encender() {
        List<String> f = new ArrayList<String>();
        if (!tiene(Manifest.permission.RECORD_AUDIO)) f.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33 && !tiene(Manifest.permission.POST_NOTIFICATIONS) && !Datos.p(this).getBoolean("pidioNotas", false)) {
            f.add(Manifest.permission.POST_NOTIFICATIONS);
            Datos.p(this).edit().putBoolean("pidioNotas", true).apply();
        }
        if (!f.isEmpty()) { requestPermissions(f.toArray(new String[0]), 7); return; }
        try { Voz.encender(this); } catch (RuntimeException e) { aviso("No pude encender. Intenta otra vez."); }
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        super.onRequestPermissionsResult(c, p, r);
        if (c == 11) { if (!Telefono.listo(this)) aviso("Sin esos permisos no puedo llamar"); return; }
        if (c == 10) { if (Enlace.permisoAnuncio(this)) hacerCentral(); else aviso("Sin ese permiso no me pueden encontrar"); return; }
        if (c == 9) { if (!Enlace.permiso(this)) aviso("Sin ese permiso no puedo recibir direcciones"); return; }
        if (c == 8) { if (Enlace.permiso(this)) elegirTelefono(); else aviso("Sin ese permiso no puedo pasar direcciones"); return; }
        if (tiene(Manifest.permission.RECORD_AUDIO)) { if (visible) encender(); else encenderAlVolver = true; }
        else aviso("Sin el micrófono no puedo escucharte");
    }


    private TextView notaUltima, notaCola;
    private final Runnable refresco = new Runnable() { @Override public void run() {
        String nu = Datos.p(Pantalla.this).getString("nota_ultima", ""); if (!nu.isEmpty()) nu = "Lo último: " + nu; if (!nu.contentEquals(notaUltima.getText())) notaUltima.setText(nu);
        Voz v = Voz.actual;
        if (v != null) { String pe = v.cola().cuantas() == 0 ? "" : "Pendiente de mandar:\n" + v.cola().lista(); if (!pe.contentEquals(notaCola.getText())) notaCola.setText(pe); }
        if (v != null && hoja.getVisibility() != View.VISIBLE && escribir.getVisibility() != View.VISIBLE && v.libre()) Actualizador.sola(Pantalla.this);
        if (hoja.getVisibility() != View.VISIBLE && android.os.SystemClock.elapsedRealtime() > otroVecino) { otroVecino = android.os.SystemClock.elapsedRealtime() + 5000; Vecinos.buscar(Pantalla.this); }
        if (escribir.getVisibility() == View.VISIBLE) escribir.vuelta(v);
        inicio.vuelta(v, pendientes.getVisibility() == View.VISIBLE);
        if (v != null && v.pidiendo() && !v.pideId.equals(preguntado)) {
            preguntado = v.pideId;
            final String id = v.pideId;
            new AlertDialog.Builder(Pantalla.this).setTitle("¿Conectar " + v.pideNombre + "?").setMessage("Permítelo solo si en el estéreo ves el número " + Voz.numero(id) + ".")
                .setPositiveButton("Permitir", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null) Voz.actual.responderPermiso(id, true); } })
                .setNegativeButton("No", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null) Voz.actual.responderPermiso(id, false); } }).show();
        }
        final Permiso pd = v == null ? null : v.pideDireccion();
        if (pd != null && pd != dirVista && !isFinishing()) {
            dirVista = pd;
            if (dirDialogo != null) dirDialogo.dismiss();
            dirDialogo = new AlertDialog.Builder(Pantalla.this).setTitle(pd.suelta ? "Te mandan esta dirección" : pd.nombre + " te manda una dirección").setMessage(pd.lugar())
                .setPositiveButton("Permitir", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null && Voz.actual.pideDireccion() == pd) Voz.actual.responderDireccion(true); } })
                .setNegativeButton("No", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null && Voz.actual.pideDireccion() == pd) Voz.actual.responderDireccion(false); } }).show();
        } else if (pd == null && dirDialogo != null) { dirDialogo.dismiss(); dirDialogo = null; }
        if (v != null && !v.desconocido.isEmpty() && !v.desconocido.equals(preguntadoMio)) {
            preguntadoMio = v.desconocido;
            final String id = v.desconocido;
            new AlertDialog.Builder(Pantalla.this).setTitle("¿" + v.desconocidoNombre + " también es tuyo?").setMessage("Si dices que sí, Alexia solo estará activa en un teléfono a la vez. Solo se pregunta una vez.")
                .setPositiveButton("Sí, es mío", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null) Voz.actual.responderMio(id, true); } })
                .setNegativeButton("No", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null) Voz.actual.responderMio(id, false); } }).show();
        }
        if (v != null) { v.controlEstereo(); v.enlaceTelefonos(); v.reciboProductividad(); }
        boolean sc = !Datos.p(Pantalla.this).getString("sp_renovar", "").isEmpty();
        String st = sc ? "Conectado. Ya le puede dar play solo." : "Falta conectar. Hasta entonces, solo abre la búsqueda.";
        String sf = Datos.p(Pantalla.this).getString("sp_falla", "");
        if (!sf.isEmpty()) st += "\nÚltimo problema: " + sf;
        if (!st.contentEquals(spotify.getText())) spotify.setText(st);
        String ct = Enlace.NOMBRE.equals(Enlace.miNombre(Pantalla.this)) ? "Este recibe como “Alexia Bluetooth”" : "Hacer que este reciba las direcciones";
        if (!ct.contentEquals(central.getText())) central.setText(ct);
        String mn = Datos.p(Pantalla.this).getString("mandar_nombre", "");
        String mt = !Enlace.permiso(Pantalla.this) ? "Permitir Bluetooth" : mn.isEmpty() ? "Mandar: a Alexia Bluetooth, o preguntar" : mn;
        if (!mt.contentEquals(mandarA.getText())) mandarA.setText(mt);
        List<String> ds = Datos.direcciones();
        StringBuilder sb = new StringBuilder();
        if (ds.isEmpty()) sb.append("Conecta el estéreo a la zona WiFi de este teléfono, o los dos al mismo WiFi. Luego abre Alexia Estéreo y toca Conectar al teléfono.");
        else {
            sb.append("Abre Alexia Estéreo y toca Conectar al teléfono. Con distinta red cambia la dirección, pero la app la encuentra sola.\n\nSin la app, en Chrome del estéreo escribe:\n");
            for (String x : ds) sb.append(x.replace("http://", "")).append('\n');
            sb.append("Código: ").append(Datos.codigo(Pantalla.this));
        }
        if (!sb.toString().contentEquals(estereo.getText())) estereo.setText(sb);
        String nv = "Tienes la versión " + Actualizador.version(Pantalla.this) + (Actualizador.mensaje.isEmpty() ? "" : "\n" + Actualizador.mensaje)
                + (Actualizador.hay(Pantalla.this) && !Actualizador.novedades().isEmpty() ? "\nTrae todo lo que te falta:\n" + Actualizador.novedades() : "");
        if (!nv.contentEquals(version.getText())) version.setText(nv);
        String tb = Actualizador.textoBoton(Pantalla.this);
        if (!tb.contentEquals(actualizar.getText())) actualizar.setText(tb);
        int en = !Actualizador.hay(Pantalla.this) || Actualizador.bajando() ? 0 : Actualizador.enlaceListo(Pantalla.this) ? 2 : 1;
        if (en != enlaceAntes) {
            enlaceAntes = en;
            enlace.setVisibility(en == 0 ? View.GONE : View.VISIBLE);
            enlace.setText(en == 2 ? "Toca aquí para instalar" : "Generar enlace para instalar");
            enlace.setTextColor(en == 2 ? AMBAR : TEXTO);
            enlace.setPaintFlags(en == 2 ? enlace.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG : enlace.getPaintFlags() & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        }
        verPendientes();
        h.postDelayed(this, hoja.getVisibility() == View.VISIBLE ? 700 : 300);
    } };

    private void verPendientes() {
        boolean encima = Settings.canDrawOverlays(this);
        boolean bat = ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
        boolean mic = tiene(Manifest.permission.RECORD_AUDIO);
        boolean bt = Enlace.permiso(this) || !Datos.p(this).getBoolean("recibir", true);
        final boolean lla = Telefono.listo(this);
        final boolean rp = !Propia.sirve(this) || Propia.permiso(this) || !Datos.p(this).getBoolean("estereo", true) || !Datos.p(this).getBoolean("red_propia", true);
        String clave = "" + encima + bat + mic + bt + lla + rp;
        if (clave.equals(pendientesAntes)) return;
        pendientesAntes = clave;
        while (pendientes.getChildCount() > 1) pendientes.removeViewAt(1);
        final Uri yo = Uri.parse("package:" + getPackageName());
        if (!mic) pendientes.addView(boton("Permitir micrófono", new Runnable() { @Override public void run() {
            if (Datos.p(Pantalla.this).getBoolean("pidioMic", false) && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) ir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, yo));
            else { Datos.p(Pantalla.this).edit().putBoolean("pidioMic", true).apply(); encender(); }
        } }), alto());
        if (!encima) pendientes.addView(boton("Permitir abrir otras apps", new Runnable() { @Override public void run() { ir(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, yo)); } }), alto());
        if (!bat) pendientes.addView(boton("Mantener siempre activa", new Runnable() { @Override public void run() { ir(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, yo)); } }), alto());
        if (!bt) pendientes.addView(boton("Permitir Bluetooth para recibir direcciones", new Runnable() { @Override public void run() { requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 9); } }), alto());
        if (!rp) pendientes.addView(boton("Permitir la red privada con el estéreo", new Runnable() { @Override public void run() { requestPermissions(new String[]{Propia.permisoQue()}, 12); } }), alto());
        if (!lla) pendientes.addView(boton("Permitir llamadas y contactos", new Runnable() { @Override public void run() {
            if (Datos.p(Pantalla.this).getBoolean("pidioLlamar", false) && !shouldShowRequestPermissionRationale(Manifest.permission.CALL_PHONE) && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)) ir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, yo));
            else { Datos.p(Pantalla.this).edit().putBoolean("pidioLlamar", true).apply(); requestPermissions(new String[]{Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS, Manifest.permission.ANSWER_PHONE_CALLS}, 11); }
        } }), alto());
        pendientes.setVisibility(pendientes.getChildCount() > 1 ? View.VISIBLE : View.GONE);
    }

    private Button enlace;
    private int enlaceAntes = -1;
    private boolean permisoInstalar() {
        if (getPackageManager().canRequestPackageInstalls()) return true;
        aviso("Activa el permiso para Alexia, regresa y toca otra vez");
        ir(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
        return false;
    }

    // ---------- Acomodar el menu ----------
    private LinearLayout lista;
    private final java.util.LinkedHashMap<String, View> cuadros = new java.util.LinkedHashMap<String, View>();
    private List<String> orden() { return Orden.aplicar(new java.util.ArrayList<String>(cuadros.keySet()), Datos.p(this).getString("orden_menu", "")); }
    private void acomodar() {
        for (View v : cuadros.values()) lista.removeView(v);
        for (String x : orden()) lista.addView(cuadros.get(x));
    }
    private void ordenarMenu() {
        final List<String> o = orden();
        final LinearLayout c = columna();
        c.setPadding(dp(14), dp(8), dp(14), dp(8));
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(FONDO);
        sc.addView(c);
        pintarOrden(c, o);
        new AlertDialog.Builder(this).setTitle("Lo que más usas, arriba").setView(sc)
            .setPositiveButton("Guardar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) {
                Datos.p(Pantalla.this).edit().putString("orden_menu", Orden.guardar(o)).apply(); acomodar(); aviso("Menú acomodado");
            } })
            .setNeutralButton("Como venía", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) {
                Datos.p(Pantalla.this).edit().remove("orden_menu").apply(); acomodar(); aviso("Menú como venía");
            } })
            .setNegativeButton("Cancelar", null).show();
    }
    private void pintarOrden(final LinearLayout c, final List<String> o) {
        c.removeAllViews();
        String[] sim = {"⤒", "↑", "↓"}, dice = {"hasta arriba", "subir", "bajar"};
        for (int i = 0; i < o.size(); i++) {
            final int n = i;
            LinearLayout f = new LinearLayout(this);
            f.setGravity(Gravity.CENTER_VERTICAL);
            f.addView(texto(o.get(i), 17, TEXTO), new LinearLayout.LayoutParams(0, -2, 1));
            for (int k = 0; k < 3; k++) {
                final int a = k == 0 ? 0 : k == 1 ? n - 1 : n + 1;
                Button b = boton(sim[k], new Runnable() { @Override public void run() { Orden.mover(o, n, a); pintarOrden(c, o); } });
                b.setContentDescription(o.get(i) + ": " + dice[k]);
                b.setMinWidth(0); b.setMinimumWidth(0); b.setPadding(0, 0, 0, 0);
                b.setEnabled(k == 2 ? n < o.size() - 1 : n > 0);
                b.setAlpha(b.isEnabled() ? 1f : 0.3f);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(50), dp(56));
                p.leftMargin = dp(6); p.topMargin = dp(6);
                f.addView(b, p);
            }
            c.addView(f);
        }
    }

    private void mostrarFalla() {
        final String f = Datos.p(this).getString("falla", "");
        if (f.isEmpty()) return;
        new AlertDialog.Builder(this).setTitle("La app se cerró por una falla").setMessage("Copia el reporte y pégalo en el chat para arreglarla.")
            .setPositiveButton("Copiar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) {
                ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("falla", f));
                Datos.p(Pantalla.this).edit().remove("falla").apply();
            } }).setNegativeButton("Cerrar", null).show();
    }

    private void pintarDispositivos(final LinearLayout cont) {
        cont.removeAllViews();
        java.util.Set<String> s = Datos.p(this).getStringSet("estereos", new java.util.HashSet<String>());
        if (s.isEmpty()) { cont.addView(texto("Aún no hay aparatos enlazados. Muestra el código QR para conectar uno.", 15, SUAVE)); return; }
        for (final String e : new java.util.ArrayList<String>(s)) {
            String n = e.indexOf('\t') >= 0 ? e.substring(e.indexOf('\t') + 1) : "";
            final String nom = n.trim().isEmpty() ? "Dispositivo" : n.trim();
            LinearLayout fila = new LinearLayout(this); fila.setOrientation(LinearLayout.HORIZONTAL); fila.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams fp = alto(); fp.topMargin = dp(6);
            fila.addView(texto("• " + nom, 16, TEXTO), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            Button q = boton("Quitar", new Runnable() { @Override public void run() {
                java.util.Set<String> s2 = new java.util.HashSet<String>(Datos.p(Pantalla.this).getStringSet("estereos", new java.util.HashSet<String>()));
                s2.remove(e); Datos.p(Pantalla.this).edit().putStringSet("estereos", s2).commit();
                aviso("Quité " + nom + ". Se desconecta y se borra su enlace.");
                pintarDispositivos(cont);
            } });
            fila.addView(q, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            cont.addView(fila, fp);
        }
    }

}
