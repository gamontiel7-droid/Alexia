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

public final class Pantalla extends Activity {
    static volatile boolean visible;
    private static final int FONDO = 0xFF0B1220, TARJETA = 0xFF162138, TEXTO = 0xFFEEF4FF, SUAVE = 0xFFB6C5DE, AZUL = 0xFF19B6D9, AMBAR = 0xFFFFB703;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Inicio inicio;
    private ScrollView hoja;
    private TextView estereo, auxFalta, auxContactos, auxLog;

    private TextView vozTexto, nombreTexto;
    private LinearLayout pendientes;
    private Button actualizar;
    private TextView version, spotify;
    private Button mandarA, central;
    private String pendientesAntes = null;
    private boolean encenderAlVolver;

    void verAjustes(boolean si) { hoja.setVisibility(si ? View.VISIBLE : View.GONE); inicio.setVisibility(si ? View.GONE : View.VISIBLE); if (si) hoja.scrollTo(0, 0); }
    @Override public void onBackPressed() { if (hoja.getVisibility() == View.VISIBLE) verAjustes(false); else if (!inicio.cerrarMenu()) moveTaskToBack(true); }
    void tocarCirculo() { if (Voz.actual == null) { Voz.reclamar = true; encender(); } else if (Voz.actual.pausada()) Voz.actual.usarAqui(); else Voz.actual.activar(); }
    void orden(String o) { if (Voz.actual == null) aviso("Primero toca el círculo para encender a Alexia"); else Voz.actual.orden(o); }
    void abrirApp(String paquete, String nombre) { Intent i = getPackageManager().getLaunchIntentForPackage(paquete); if (i == null) aviso("No tienes instalado " + nombre); else ir(i); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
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
            Datos.p(Pantalla.this).edit().putBoolean("encendida", false).apply();
            stopService(new Intent(Pantalla.this, Voz.class));
            verAjustes(false);
        } }), new LinearLayout.LayoutParams(0, dp(56), 1));
        l.addView(fila);

        pendientes = tarjeta(l, "Falta por activar");

        LinearLayout ac = tarjeta(l, "Actualización");
        version = texto("", 17, SUAVE);
        ac.addView(version);
        actualizar = boton("", new Runnable() { @Override public void run() {
            if (!Actualizador.hay(Pantalla.this)) { Actualizador.buscar(Pantalla.this, true); return; }
            if (!getPackageManager().canRequestPackageInstalls()) {
                aviso("Activa el permiso para Alexia, regresa y toca Actualizar otra vez");
                ir(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                return;
            }
            Actualizador.instalar(Pantalla.this);
        } });
        ac.addView(actualizar, alto());
        ac.addView(boton("Actualizar el estéreo", new Runnable() { @Override public void run() {
            if (!Voz.hayApp()) { aviso("El estéreo no está conectado, o le falta la versión 2.1"); return; }
            Voz.actual.actualizarEstereo();
            aviso("Mira el estéreo. Si hay versión nueva, toca Instalar ahí.");
        } }), alto());

        LinearLayout no = tarjeta(l, "Nombre al que responde");
        nombreTexto = texto("", 18, TEXTO);
        no.addView(nombreTexto);
        no.addView(texto("Escribe un nombre y dilo 5 veces. Los largos y poco comunes fallan menos, como “Rigoberta” o “Copiloto”. Hazlo con el auto detenido, y si puedes con el motor prendido.", 16, SUAVE));
        final EditText nn = campo("Nombre nuevo");
        nn.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
        no.addView(nn);
        no.addView(boton("Grabar y usar este nombre", new Runnable() { @Override public void run() {
            String x = nn.getText().toString().trim().replaceAll("\\s+", " ");
            if (x.length() < 3) { aviso("Escribe un nombre de 3 letras o más"); return; }
            grabarNombre(x);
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
        vo.addView(boton("Pegar enlace de una voz", new Runnable() { @Override public void run() { pegarVoz(""); } }), alto());
        vo.addView(boton("Conectar con Dalevoz", new Runnable() { @Override public void run() { conectarDalevoz(""); } }), alto());

        LinearLayout sp = tarjeta(l, "Conectar Spotify");
        spotify = texto("", 17, SUAVE);
        sp.addView(spotify);
        sp.addView(boton("Conectar Spotify", new Runnable() { @Override public void run() { conectarSpotify(); } }), alto());

        LinearLayout an = tarjeta(l, "Anotar en Productividad");
        an.addView(texto("Di: “guarda en gastos 200 de gasolina en efectivo”. Actívalo cuando Productividad ya tenga el enlace con Alexia; antes de eso no se guarda nada.", 16, SUAVE));
        an.addView(interruptor("Mandar a Productividad", "anotar", false));
        final String[] dv = {"donde estaba", "Waze", "la pantalla de inicio", "ningún lado: ver Productividad"};
        final Button al = boton("", null);
        al.setText("Al guardar, regresar a " + dv[Datos.p(this).getInt("al_guardar", 0)]);
        al.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            int k = (Datos.p(Pantalla.this).getInt("al_guardar", 0) + 1) % 4;
            Datos.p(Pantalla.this).edit().putInt("al_guardar", k).apply();
            al.setText("Al guardar, regresar a " + dv[k]);
        } });
        an.addView(al, alto());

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
        ll.addView(texto("Para leer tus WhatsApp hace falta el complemento Alexia Mensajes. Nada se envía solo: queda escrito y tú tocas enviar.", 16, SUAVE));
        ll.addView(boton("Descargar Alexia Mensajes", new Runnable() { @Override public void run() { ir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/gamontiel7-droid/Alexia/raw/main/Mensajes.apk"))); } }), alto());

        emergencia(l);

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

        LinearLayout dj = tarjeta(l, "DJ que platica");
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

        LinearLayout me = tarjeta(l, "Remix: canciones entrelazadas");
        me.addView(texto("La mezcla la hace Spotify. Actívala una sola vez en este teléfono, con el auto detenido:\n1. Abre Spotify y toca tu foto.\n2. Ajustes y privacidad > Reproducción.\n3. Sube Crossfade a 12 segundos.\n4. Prende Automix, si aparece.\nLuego di: “pon un remix de cumbias”.", 16, SUAVE));
        me.addView(boton("Abrir Spotify", new Runnable() { @Override public void run() {
            Intent i = getPackageManager().getLaunchIntentForPackage(Voz.SPOTIFY);
            if (i == null) aviso("No tienes instalado Spotify"); else ir(i);
        } }), alto());
        me.addView(interruptor("Ya lo activé en Spotify", "mezcla_lista", false));
        me.addView(boton("Poner o quitar el remix", new Runnable() { @Override public void run() {
            if (Voz.actual == null) aviso("Primero enciende a Alexia"); else Voz.actual.orden("remix");
        } }), alto());

        LinearLayout aj = tarjeta(l, "Otros ajustes");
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

        mostrarFalla();
    }

    // ---------- Donde suena la musica ----------
    private Button musicaEn;
    private void pintarMusica() { String n = Datos.p(this).getString("musica_en", ""); musicaEn.setText("La música suena: " + (n.isEmpty() ? "en este teléfono" : "en el estéreo (" + n + ")")); }

    /** Boton que va pasando por sus opciones. */
    private Button gira(final String clave, final String[] n) {
        final Button b = boton("", null);
        b.setText(n[Math.min(n.length - 1, Datos.p(this).getInt(clave, 0))]);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            int k = (Datos.p(Pantalla.this).getInt(clave, 0) + 1) % n.length;
            Datos.p(Pantalla.this).edit().putInt(clave, k).apply();
            b.setText(n[k]);
        } });
        return b;
    }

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
            Datos.archivoNombre(Pantalla.this, l.get(w)).delete();
            if (l.get(w).equals(Datos.p(Pantalla.this).getString("llamado", ""))) usarNombre("");
            aviso("Borrado");
        } });
    }

    private volatile Thread grabador;
    private void grabarNombre(final String n) {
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
                final List<short[]> l = oirNombre(n, t, yo);
                if (grabador != yo) return;
                decirEn(t, "Aprendiendo tu voz…\nPuede tardar medio minuto.");
                Oido o = new Oido(getAssets().open("oido.bin"));
                float[] m = Nombre.aprender(getAssets().open("nombre.bin"), o, l);
                if (Nombre.prueba(o, m, l, 0.95f) < 4) throw new IllegalStateException("No te salió parecido las 5 veces. Intenta otra vez, sin ruido.");
                if (grabador != yo) return;
                Datos.guardarNombre(Pantalla.this, n, m);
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

    private void decirEn(final TextView t, final String s) { h.post(new Runnable() { @Override public void run() { t.setText(s); } }); }

    /** Graba 5 veces la palabra; detecta sola cuando empiezas y cuando terminas. */
    private List<short[]> oirNombre(String n, TextView t, Thread yo) throws Exception {
        List<short[]> l = new java.util.ArrayList<short[]>();
        Thread.sleep(700);
        int min = android.media.AudioRecord.getMinBufferSize(16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT);
        android.media.AudioRecord r = new android.media.AudioRecord(android.media.MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 32000));
        try {
            if (r.getState() != android.media.AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("El micrófono está ocupado. Intenta otra vez.");
            r.startRecording();
            Escucha e = new Escucha();
            short[] b = new short[320];
            long fin = System.currentTimeMillis() + 60000;
            decirEn(t, "Di: “" + n + "”\n1 de 5");
            while (l.size() < 5) {
                if (grabador != yo) return l;
                if (System.currentTimeMillis() > fin) throw new IllegalStateException("No te escuché bien. Intenta otra vez, más cerca del teléfono.");
                int k = 0;
                while (k < b.length) { int q = r.read(b, k, b.length - k); if (q <= 0) throw new java.io.IOException("microfono"); k += q; }
                short[] p = e.oir(b);
                if (p == null) continue;
                p = Nombre.recortar(p);
                if (p == null) { decirEn(t, "Esa no salió clara.\nDi solo: “" + n + "”\n" + (l.size() + 1) + " de 5"); continue; }
                l.add(p);
                if (l.size() < 5) decirEn(t, "✔ Bien. Otra vez:\n“" + n + "”\n" + (l.size() + 1) + " de 5");
            }
        } finally { try { r.stop(); } catch (RuntimeException e) { /* no empezo */ } r.release(); }
        return l;
    }

    // ---------- Voz ----------

    private void pintarVoz() {
        android.content.SharedPreferences p = Datos.p(this);
        boolean con = !p.getString("dalevoz", "").isEmpty();
        vozTexto.setText("Ahora: " + (p.getString("voz_id", "").isEmpty() ? "propia" + (p.getString("voz_tel_nombre", "").isEmpty() ? "" : " (" + p.getString("voz_tel_nombre", "") + ")") : p.getString("voz_nombre", "")) + "\n" + (con ? "Las propias no tienen tope. Si Dalevoz se queda sin las gratis del día, contesto con la propia." : "Las propias no usan internet ni tienen tope."));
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

    /** Al tocar una se escucha y queda puesta; la lista sigue abierta para comparar. */
    private void probarPropias(final String lugar, final List<android.speech.tts.Voice> l) {
        String[] n = new String[l.size()];
        int ya = -1;
        for (int i = 0; i < n.length; i++) { n[i] = "Voz " + (i + 1); if (l.get(i).getName().equals(Datos.p(this).getString("voz_tel", "")) && Datos.p(this).getString("voz_id", "").isEmpty()) ya = i; }
        new AlertDialog.Builder(this).setTitle(lugar + ": toca para escuchar").setSingleChoiceItems(n, ya, new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) {
            Datos.p(Pantalla.this).edit().putString("voz_tel", l.get(w).getName()).putString("voz_tel_nombre", "Voz " + (w + 1) + ", " + lugar).apply();
            ponerVoz(null);
        } }).setPositiveButton("Listo", null).show();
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
    @Override protected void onActivityResult(int c, int r, Intent d) { super.onActivityResult(c, r, d); if (c == 21 && r == RESULT_OK && d != null && d.getData() != null) agregarContacto(d); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); }
    private void revisarEnlace() {
        Intent i = getIntent();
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
        revisarEnlace();
        h.post(refresco);
        if (System.currentTimeMillis() - Datos.p(this).getLong("buscado", 0) > 6 * 3600000L || Actualizador.nueva == 0) Actualizador.buscar(this, false);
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
        if (c == 12) { if (Voz.actual != null) encender(); if (!tiene(Manifest.permission.SEND_SMS)) aviso("Falta SMS. Si sale bloqueado: Datos de la app, tres puntos, Permitir ajustes restringidos."); return; }
        if (c == 11) { if (!Telefono.listo(this)) aviso("Sin esos permisos no puedo llamar"); return; }
        if (c == 10) { if (Enlace.permisoAnuncio(this)) hacerCentral(); else aviso("Sin ese permiso no me pueden encontrar"); return; }
        if (c == 9) { if (!Enlace.permiso(this)) aviso("Sin ese permiso no puedo recibir direcciones"); return; }
        if (c == 8) { if (Enlace.permiso(this)) elegirTelefono(); else aviso("Sin ese permiso no puedo pasar direcciones"); return; }
        if (tiene(Manifest.permission.RECORD_AUDIO)) { if (visible) encender(); else encenderAlVolver = true; }
        else aviso("Sin el micrófono no puedo escucharte");
    }

    private boolean tiene(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    private final Runnable refresco = new Runnable() { @Override public void run() {
        Voz v = Voz.actual;
        inicio.vuelta(v, pendientes.getVisibility() == View.VISIBLE);
        pintarAuxilio();
        if (v != null && v.pidiendo() && !v.pideId.equals(preguntado)) {
            preguntado = v.pideId;
            final String id = v.pideId;
            new AlertDialog.Builder(Pantalla.this).setTitle("¿Conectar " + v.pideNombre + "?").setMessage("Permítelo solo si en el estéreo ves el número " + Voz.numero(id) + ".")
                .setPositiveButton("Permitir", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null) Voz.actual.responderPermiso(id, true); } })
                .setNegativeButton("No", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null) Voz.actual.responderPermiso(id, false); } }).show();
        }
        final Permiso pd = v == null ? null : v.pideDireccion();
        if (pd != null && pd != dirVista) {
            dirVista = pd;
            if (dirDialogo != null) dirDialogo.dismiss();
            dirDialogo = new AlertDialog.Builder(Pantalla.this).setTitle(pd.nombre + " te manda una dirección").setMessage(pd.lugar())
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
                + (Actualizador.hay(Pantalla.this) && !Actualizador.novedades().isEmpty() ? "\n" + Actualizador.novedades() : "");
        if (!nv.contentEquals(version.getText())) version.setText(nv);
        String tb = Actualizador.textoBoton(Pantalla.this);
        if (!tb.contentEquals(actualizar.getText())) actualizar.setText(tb);
        verPendientes();
        h.postDelayed(this, hoja.getVisibility() == View.VISIBLE ? 700 : 300);
    } };

    // ---------- Sistema de emergencia ----------
    private void emergencia(LinearLayout l) {
        LinearLayout c = tarjeta(l, "Sistema de emergencia");
        c.addView(texto("Di “Alexa” y tu frase. Tendrás 20 segundos para poner tu código. Si no lo pones, o pones otro, se manda tu ubicación por SMS a tus contactos. La pantalla siempre dice “desactivado”.", 16, SUAVE));
        c.addView(interruptor("Activado", "aux_si", false));
        auxFalta = texto("", 17, AMBAR);
        c.addView(auxFalta);
        final EditText f = campo("Tu frase, por ejemplo: pon la rola de mi abuela"), k = campo("Código, de 4 a 12 números"), k2 = campo("Repite el código"), n = campo("Tu nombre en el mensaje"), x = campo("Liga y clave de tu GPS, si quieres mandarlas");
        f.setText(Datos.p(this).getString("aux_frase", "")); n.setText(Datos.p(this).getString("aux_nombre", "")); x.setText(Datos.p(this).getString("aux_extra", ""));
        k.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD); k2.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        x.setSingleLine(false);
        for (EditText e : new EditText[]{f, n, x, k, k2}) c.addView(e);
        c.addView(boton("Guardar", new Runnable() { @Override public void run() {
            String fr = f.getText().toString().trim(), a = k.getText().toString(), b = k2.getText().toString();
            if (!Alarma.esFrase(fr, fr) || !fr.contains(" ")) { aviso("La frase debe tener dos palabras o más"); return; }
            if ((!a.isEmpty() || !b.isEmpty()) && (!a.equals(b) || !a.matches("\\d{4,12}"))) { aviso("Los códigos no son iguales o les faltan números"); return; }
            android.content.SharedPreferences.Editor e = Datos.p(Pantalla.this).edit().putString("aux_frase", fr).putString("aux_nombre", n.getText().toString().trim()).putString("aux_extra", x.getText().toString().trim());
            try { if (!a.isEmpty()) e.putString("aux_codigo", Alarma.sellar(a)); } catch (Exception z) { aviso("No pude guardar el código"); return; }
            e.commit(); k.setText(""); k2.setText("");
            aviso("Guardado solo en este teléfono");
        } }), alto());
        auxContactos = texto("", 17, TEXTO);
        c.addView(auxContactos);
        c.addView(boton("Agregar contacto", new Runnable() { @Override public void run() {
            if (Auxilio.contactos(Pantalla.this).size() >= 5) { aviso("Son 5 como máximo"); return; }
            try { startActivityForResult(new Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI), 21); } catch (RuntimeException e) { aviso("Tu teléfono no abrió los contactos"); }
        } }), alto());
        c.addView(boton("Quitar contactos", new Runnable() { @Override public void run() { Datos.p(Pantalla.this).edit().remove("aux_contactos").apply(); } }), alto());
        c.addView(boton("Permitir mensajes y ubicación", new Runnable() { @Override public void run() {
            boolean ya = Datos.p(Pantalla.this).getBoolean("pidioAux", false);
            boolean falta = !tiene(Manifest.permission.SEND_SMS) || !tiene(Manifest.permission.ACCESS_FINE_LOCATION);
            if (!falta) { aviso("Ya están permitidos"); return; }
            if (ya && !shouldShowRequestPermissionRationale(Manifest.permission.SEND_SMS) && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) { aviso("Entra a Permisos y activa SMS y Ubicación"); ir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
            else { Datos.p(Pantalla.this).edit().putBoolean("pidioAux", true).apply(); requestPermissions(new String[]{Manifest.permission.SEND_SMS, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 12); }
        } }), alto());
        c.addView(gira("aux_911", new String[]{"911: que llamen mis contactos", "911: dejarlo puesto en la pantalla"}), alto());
        c.addView(texto("Android no deja que una app marque sola al 911. Si lo dejas puesto en la pantalla, quien esté contigo lo puede ver.", 16, SUAVE));
        c.addView(boton("Probar sin mandar nada", new Runnable() { @Override public void run() { if (Voz.actual == null) aviso("Primero enciende a Alexia"); else if (Datos.p(Pantalla.this).getString("aux_codigo", "").isEmpty()) aviso("Primero guarda tu código"); else Voz.actual.aux.pedir(true); } }), alto());
        c.addView(boton("Mandar un SMS de prueba", new Runnable() { @Override public void run() {
            if (Voz.actual == null) { aviso("Primero enciende a Alexia"); return; }
            if (Auxilio.contactos(Pantalla.this).isEmpty() || !tiene(Manifest.permission.SEND_SMS)) { aviso("Falta un contacto o el permiso de mensajes"); return; }
            StringBuilder q = new StringBuilder("Les llegará un SMS que dice que es prueba, con tu ubicación. Puede costar según tu plan.\n");
            for (String[] z : Auxilio.contactos(Pantalla.this)) q.append("\n• ").append(z[0]);
            new AlertDialog.Builder(Pantalla.this).setTitle("¿Mandar prueba?").setMessage(q).setPositiveButton("Mandar", new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int w) { if (Voz.actual != null) Voz.actual.aux.probarEnvio(); } }).setNegativeButton("No", null).show();
        } }), alto());
        auxLog = texto("", 16, SUAVE);
        c.addView(auxLog);
    }
    private void pintarAuxilio() {
        String s = Auxilio.falta(this);
        if (s.isEmpty()) s = Datos.p(this).getBoolean("aux_si", false) ? "" : "Todo listo. Falta encender “Activado”.";
        if (!s.contentEquals(auxFalta.getText())) auxFalta.setText(s);
        StringBuilder b = new StringBuilder("Se avisa a: ");
        List<String[]> l = Auxilio.contactos(this);
        for (int i = 0; i < l.size(); i++) b.append(i > 0 ? ", " : "").append(l.get(i)[0]);
        if (l.isEmpty()) b.append("nadie todavía");
        if (!b.toString().contentEquals(auxContactos.getText())) auxContactos.setText(b);
        String g = Datos.p(this).getString("aux_log", "");
        if (!g.contentEquals(auxLog.getText())) auxLog.setText(g);
    }
    private void agregarContacto(Intent d) {
        android.database.Cursor q = null;
        try {
            q = getContentResolver().query(d.getData(), new String[]{android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null);
            if (q == null || !q.moveToFirst()) { aviso("No pude leer ese contacto"); return; }
            String n = String.valueOf(q.getString(0)).replaceAll("[|\\n]", " "), u = Agenda.digitos(String.valueOf(q.getString(1)));
            if (u.replaceAll("[^0-9]", "").length() < 10) { aviso("Ese número no tiene 10 dígitos"); return; }
            String a = Datos.p(this).getString("aux_contactos", "");
            if (!a.contains("|" + u)) Datos.p(this).edit().putString("aux_contactos", a.isEmpty() ? n + "|" + u : a + "\n" + n + "|" + u).apply();
        } catch (RuntimeException e) { aviso("No pude leer ese contacto"); }
        finally { if (q != null) q.close(); }
    }

    private void verPendientes() {
        boolean encima = Settings.canDrawOverlays(this);
        boolean bat = ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
        boolean mic = tiene(Manifest.permission.RECORD_AUDIO);
        boolean bt = Enlace.permiso(this) || !Datos.p(this).getBoolean("recibir", true);
        final boolean lla = Telefono.listo(this);
        String clave = "" + encima + bat + mic + bt + lla;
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
        if (!lla) pendientes.addView(boton("Permitir llamadas y contactos", new Runnable() { @Override public void run() {
            if (Datos.p(Pantalla.this).getBoolean("pidioLlamar", false) && !shouldShowRequestPermissionRationale(Manifest.permission.CALL_PHONE) && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)) ir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, yo));
            else { Datos.p(Pantalla.this).edit().putBoolean("pidioLlamar", true).apply(); requestPermissions(new String[]{Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS, Manifest.permission.ANSWER_PHONE_CALLS}, 11); }
        } }), alto());
        pendientes.setVisibility(pendientes.getChildCount() > 1 ? View.VISIBLE : View.GONE);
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

    // ---------- Piezas ----------
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private LinearLayout columna() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private TextView texto(String s, int t, int c) { TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(c); v.setPadding(0, dp(4), 0, dp(4)); return v; }
    private LinearLayout.LayoutParams alto() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(10);
        return p;
    }
    private LinearLayout tarjeta(LinearLayout l, String t) {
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
    private Button boton(String t, final Runnable r) {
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
    private EditText campo(String s) {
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
    private Switch interruptor(String t, final String clave, boolean def) {
        Switch s = new Switch(this);
        s.setText(t);
        s.setTextSize(17);
        s.setTextColor(TEXTO);
        s.setMinHeight(dp(52));
        s.setChecked(Datos.p(this).getBoolean(clave, def));
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { @Override public void onCheckedChanged(CompoundButton b, boolean v) {
            Datos.p(Pantalla.this).edit().putBoolean(clave, v).apply();
        } });
        return s;
    }
    private void aviso(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    void ir(Intent i) { try { startActivity(i); } catch (RuntimeException e) { aviso("Tu teléfono no abrió esa pantalla"); } }
}
