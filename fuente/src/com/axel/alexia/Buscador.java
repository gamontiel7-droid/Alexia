package com.axel.alexia;

import android.Manifest;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** El buscador de Alexia: respuesta resumida, resultados de Google y lugares cercanos con su boton para ir en Waze. */
public final class Buscador extends Piezas {
    static final int RESPUESTA = 0, GOOGLE = 1, LUGARES = 2;
    static volatile Buscador actual;
    private final Handler h = new Handler(Looper.getMainLooper());
    private EditText campo;
    private LinearLayout hoja, pie;
    private ScrollView rollo;
    private FrameLayout marco;
    private WebView web;
    private final Button[] modos = new Button[3], pestanas = new Button[5];
    private android.widget.HorizontalScrollView chips;
    private TextView franja;
    private int pestana = 0;
    private String resumen = "";
    private void franja(String t) { resumen = t; franja.setText(t); franja.setVisibility(t.isEmpty() || modo != GOOGLE ? View.GONE : View.VISIBLE); }
    private Button ir;
    private int modo = RESPUESTA;
    private String que = "", enWeb = "", esperando = "";
    private long mostrado = 0;
    private Lugar lugar;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        actual = this;
        final LinearLayout l = columna();
        l.setBackgroundColor(FONDO);
        l.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { l.setPadding(dp(10), dp(8) + i.getSystemWindowInsetTop(), dp(10), i.getSystemWindowInsetBottom() + dp(6)); return i; } });
        setContentView(l);
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        campo = campo("Pregúntame lo que sea");
        campo.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        campo.setOnEditorActionListener(new TextView.OnEditorActionListener() { @Override public boolean onEditorAction(TextView v, int a, KeyEvent e) { if (e != null && e.getAction() != KeyEvent.ACTION_DOWN) return true; escrito(); return true; } });
        f.addView(campo, new LinearLayout.LayoutParams(0, -2, 1));
        f.addView(chico("🎤", "Preguntar hablando", new Runnable() { @Override public void run() { hablar(); } }));
        f.addView(chico("🔍", "Buscar", new Runnable() { @Override public void run() { escrito(); } }));
        l.addView(f);
        LinearLayout m = new LinearLayout(this);
        String[] n = {"Respuesta", "Google", "Lugares"};
        for (int i = 0; i < 3; i++) { final int k = i; modos[i] = boton(n[i], new Runnable() { @Override public void run() { ver(k); } }); modos[i].setTextSize(16); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(50), 1); p.setMargins(dp(3), dp(6), dp(3), dp(6)); m.addView(modos[i], p); }
        l.addView(m);
        // Pestañas de Google, como en su pagina.
        chips = new android.widget.HorizontalScrollView(this);
        chips.setHorizontalScrollBarEnabled(false);
        LinearLayout ch = new LinearLayout(this);
        String[] cn = {"Todo", "Imágenes", "Videos", "Noticias", "Compras", "Traducir"};
        for (int i = 0; i < 6; i++) { final int k = i; Button bt = boton(cn[i], new Runnable() { @Override public void run() { if (k == 5) { ir(new Intent(Buscador.this, Traductor.class)); return; } pestana = k; enWeb = ""; ver(GOOGLE); } }); bt.setTextSize(15); bt.setMinWidth(0); bt.setMinimumWidth(0); bt.setPadding(dp(14), 0, dp(14), 0); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(44)); p.setMargins(dp(3), 0, dp(3), dp(6)); ch.addView(bt, p); if (i < 5) pestanas[i] = bt; }
        chips.addView(ch);
        l.addView(chips);
        // El resumen de Alexia, arriba de los resultados. Tocarlo abre la respuesta completa.
        franja = texto("", 17, TEXTO);
        franja.setMaxLines(6); franja.setEllipsize(android.text.TextUtils.TruncateAt.END); franja.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable fg = new GradientDrawable(); fg.setColor(0xFF162138); fg.setCornerRadius(dp(14)); fg.setStroke(dp(1), 0xFF19B6D9); franja.setBackground(fg);
        franja.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { if (Investigador.ultimo != null && Investigador.ultimo.pregunta.equals(que)) { modo = RESPUESTA; pintarModo(); mostrado = Investigador.ultimo.id; pintar(Investigador.ultimo); } } });
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2); fp.bottomMargin = dp(6);
        franja.setVisibility(View.GONE);
        l.addView(franja, fp);
        marco = new FrameLayout(this);
        rollo = new ScrollView(this);
        hoja = columna();
        hoja.setPadding(dp(4), 0, dp(4), dp(20));
        rollo.addView(hoja);
        marco.addView(rollo);
        l.addView(marco, new LinearLayout.LayoutParams(-1, 0, 1));
        pie = columna();
        ir = boton("", new Runnable() { @Override public void run() { if (lugar != null) vamos(lugar); } });
        ir.setTextSize(21); ir.setTypeface(Typeface.DEFAULT_BOLD); ir.setMaxLines(2);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xFF1B8A4B); g.setCornerRadius(dp(16)); ir.setBackground(g);
        LinearLayout.LayoutParams pi = new LinearLayout.LayoutParams(-1, dp(66)); pi.topMargin = dp(8);
        pie.addView(ir, pi);
        LinearLayout d = new LinearLayout(this);
        Button co = boton("Comentarios y fotos", new Runnable() { @Override public void run() { if (web != null && web.getUrl() != null) afuera(web.getUrl()); } }), in = boton("Investígalo", new Runnable() { @Override public void run() { if (lugar != null) investigar("Opiniones, precios aproximados, horario y qué recomiendan de " + lugar.nombre + " en la Ciudad de México y alrededores", true); } });
        for (Button x : new Button[]{co, in}) { x.setTextSize(16); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(52), 1); p.setMargins(dp(2), dp(6), dp(2), 0); d.addView(x, p); }
        con = boton("", new Runnable() { @Override public void run() { elegirMapa(null); } });
        con.setTextSize(16); LinearLayout.LayoutParams pc = new LinearLayout.LayoutParams(-1, dp(48)); pc.topMargin = dp(6);
        pie.addView(d);
        l.addView(con, pc);
        pie.setVisibility(View.GONE);
        l.addView(pie);
        pintar(null);
        entrar(getIntent());
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); entrar(i); }
    private Button chico(String s, String d, Runnable r) { Button b = boton(s, r); b.setContentDescription(d); b.setMinWidth(0); b.setMinimumWidth(0); b.setPadding(0, 0, 0, 0); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(54), dp(54)); p.leftMargin = dp(6); b.setLayoutParams(p); return b; }

    private void entrar(Intent i) {
        if (i == null) return;
        String goo = i.getStringExtra("google"), lug = i.getStringExtra("lugares"), pagina = i.getStringExtra("pagina"), q = i.getStringExtra("q");
        long id = i.getLongExtra("id", 0);
        String bu = i.getStringExtra("busca"), ce = i.getStringExtra("cercano");
        i.removeExtra("busca"); i.removeExtra("cercano");
        cercano = "";
        if (ce != null) { cercano = ce; vistos = -1; lugar = null; cercaLista = false; final String cq = ce; final int mio = ++cercanoN; enWeb = ""; poner(ce); ver(LUGARES);
            h.postDelayed(new Runnable() { @Override public void run() { if (mio == cercanoN && cq.equals(cercano)) alCercano(null); } }, 17000); return; }
        boolean mic = i.getBooleanExtra("mic", false), teclado = i.getBooleanExtra("teclado", false);
        i.removeExtra("mic"); i.removeExtra("teclado");
        if (bu != null) { modo = GOOGLE; poner(bu); escrito(); }
        else if (goo != null) { resumen = ""; pestana = 0; poner(goo); esperando = ""; if (Investigador.ultimo != null) mostrado = Investigador.ultimo.id; ver(GOOGLE); }
        else if (lug != null) { poner(lug); ver(LUGARES); }
        else if (pagina != null) { resumen = ""; poner(q == null ? "" : q); modo = GOOGLE; enWeb = pagina; abrir(pagina, false); pintarModo(); }
        else if (id != 0) { for (Investigador.Hallazgo x : Investigador.todos(this)) if (x.id == id) { poner(x.pregunta); mostrado = id; modo = RESPUESTA; pintarModo(); pintar(x); } }
        else if (q != null) { poner(q); modo = RESPUESTA; pintarModo(); esperando = q; pintar(null); }
        if (mic) h.postDelayed(new Runnable() { @Override public void run() { hablar(); } }, 350);
        else if (teclado) h.postDelayed(new Runnable() { @Override public void run() { campo.requestFocus(); ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(campo, 0); } }, 350);
    }
    // "Vamos al BBVA mas cercano": en cuanto sale la lista, escoge y abre la ruta sola.
    private String cercano = "";
    private int cercanoN = 0, vistos = -1;
    private boolean cercaLista, cercaPidio; // que no lea la lista de la busqueda anterior
    private void mirarCercano() {
        if (cercano.isEmpty() || web == null || !cercaLista) return;
        if (lugar != null) { alCercano(lugar); return; } // solo habia uno y Google lo abrio directo
        final String q = cercano;
        web.evaluateJavascript(Cercano.LISTA, new android.webkit.ValueCallback<String>() { @Override public void onReceiveValue(String s) {
            if (!q.equals(cercano) || s == null) return;
            int n; try { n = new org.json.JSONArray(s).length(); } catch (org.json.JSONException e) { return; }
            if (n == 0 || n != vistos) { vistos = n; return; } // que termine de llegar la lista
            Lugar l = Cercano.elegir(s, q, punto);
            if (l != null) alCercano(l);
        } });
    }
    private void alCercano(Lugar l) {
        String q = cercano;
        cercano = "";
        if (l != null && l.km == 0 && !punto.isEmpty()) { String[] a = punto.split(","), b = l.punto.split(","); l.km = Cercano.km(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(b[0]), Double.parseDouble(b[1])); }
        Voz v = Voz.actual;
        if (v != null && !v.fingida) v.vamosA(q, l); else if (l != null) vamos(l);
    }

    private void poner(String s) { que = s; campo.setText(s); campo.setSelection(campo.length()); ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(campo.getWindowToken(), 0); campo.clearFocus(); }

    private static String temaAntes = "";
    private static long temaHora = 0;
    private void escrito() {
        String t = campo.getText().toString().trim();
        if (t.isEmpty()) return;
        Pedido p = Pedido.de(t);
        if (p != null && p.tipo.equals(Pedido.LUGARES)) { poner(p.que); ver(LUGARES); return; }
        if (p != null && p.tipo.equals(Pedido.MARCA)) { poner(t); marca(p.que); return; }
        // "¿Y cuanto cuesta?" se busca con el tema de antes.
        String antes = temaHora > 0 && android.os.SystemClock.elapsedRealtime() - temaHora < Hilo.DURA ? temaAntes : "";
        poner(Hilo.une(antes, p == null || p.que.isEmpty() ? t : p.que));
        if (!Hilo.depende(t)) temaAntes = que;
        temaHora = android.os.SystemClock.elapsedRealtime();
        if (modo != LUGARES) investigar(que, p != null && p.tipo.equals(Pedido.HONDO)); else ver(modo);
    }
    /** Los resultados de Google salen al instante; el resumen se escribe arriba en cuanto llega. */
    private void enseguida(String q) {
        modo = GOOGLE; pestana = 0; enWeb = "";
        franja("Leyendo para darte el resumen…");
        pintarModo();
        cargar(Lugar.google(q), false);
    }
    /** Escribe: contesta con letras, sin voz. */
    private void investigar(String q, final boolean hondo) {
        poner(q);
        esperando = q;
        if (hondo) { modo = RESPUESTA; pintarModo(); } else enseguida(q);
        Investigador.hacer(this, q, hondo, new Investigador.Listo() { @Override public void listo(final Investigador.Hallazgo x) { h.post(new Runnable() { @Override public void run() { if (Voz.actual != null) Voz.actual.sabe(x); if (hondo && (actual == null || !visible)) Voz.avisarHallazgo(getApplicationContext(), x); } }); }
            @Override public void parcial(final Investigador.Hallazgo x) { final String b = x.breve; h.post(new Runnable() { @Override public void run() { if (!hondo && x.pregunta.equals(que)) franja(b); } }); } });
        pintar(null);
    }
    private void marca(String m) {
        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("marca", m));
        aviso("Copié “" + m + "”. Pégalo en el buscador del IMPI.");
        modo = GOOGLE; enWeb = MARCIA; abrir(MARCIA, false); pintarModo();
    }
    static final String MARCIA = "https://marcia.impi.gob.mx/marcas/search/quick";

    /** Con voz: la misma Alexia oye y contesta hablando. */
    private void hablar() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 5); return; }
        final Voz v = Voz.actual;
        if (v == null) {
            try { Voz.encender(this); } catch (RuntimeException e) { aviso("Abre a Alexia para encenderla"); return; }
            h.postDelayed(new Runnable() { @Override public void run() { if (Voz.actual != null) Voz.actual.preguntar(); else aviso("Alexia no encendió. Ábrela una vez."); } }, 1800);
        } else if (v.fingida) aviso("Alexia está desactivada. Actívala primero."); else v.preguntar();
    }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (c == 5 && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) hablar();
        if (c == 6 && alTener != null) { Runnable x = alTener; alTener = null; donde(x); } }

    // ---------- Pantallas ----------
    private void pintarModo() {
        for (int i = 0; i < 3; i++) { GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(14)); g.setColor(i == modo ? 0xFF1673A8 : 0xFF2A3B5C); modos[i].setBackground(g); }
        rollo.setVisibility(modo == RESPUESTA ? View.VISIBLE : View.GONE);
        if (web != null) web.setVisibility(modo == RESPUESTA ? View.GONE : View.VISIBLE);
        if (modo != LUGARES) { lugar = null; pie.setVisibility(View.GONE); }
        pintarCon();
        chips.setVisibility(modo == GOOGLE ? View.VISIBLE : View.GONE);
        franja.setVisibility(resumen.isEmpty() || modo != GOOGLE ? View.GONE : View.VISIBLE);
        for (int i = 0; i < 5; i++) { GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(22)); g.setColor(i == pestana ? 0xFF1673A8 : 0xFF2A3B5C); pestanas[i].setBackground(g); }
    }
    private void ver(int m) {
        String t = campo.getText().toString().trim();
        if (!t.isEmpty()) que = t;
        modo = m;
        pintarModo();
        if (que.isEmpty()) { if (m != RESPUESTA) aviso("Primero escribe o di qué buscas"); modo = RESPUESTA; pintarModo(); return; }
        if (m == RESPUESTA) { Investigador.Hallazgo u = Investigador.ultimo; if (esperando.isEmpty() && (u == null || !u.pregunta.equals(que))) investigar(que, false); return; }
        if (m == GOOGLE) { cargar(Lugar.google(que, pestana), false); return; }
        final String q = que;
        donde(new Runnable() { @Override public void run() {
            if (modo != LUGARES || !q.equals(que)) return;
            if (punto.isEmpty()) aviso("Sin tu ubicación no puedo ordenar por cercanía. Prende la ubicación del teléfono.");
            cargar(Lugar.cerca(q, punto), true);
        } });
    }
    private void cargar(String u, boolean mapa) { if (u.equals(enWeb) && web != null) return; enWeb = u; cercaPidio = mapa; abrir(u, mapa); }

    // ---------- Donde esta, de ahorita: si no, "lo mas cercano" saldria mal ----------
    private String punto = "";
    private long puntoHora = 0;
    private void tomar(android.location.Location l) { if (l != null && l.getTime() > puntoHora) { puntoHora = l.getTime(); punto = String.format(java.util.Locale.US, "%.6f,%.6f", l.getLatitude(), l.getLongitude()); } }
    private boolean fresco() { return !punto.isEmpty() && System.currentTimeMillis() - puntoHora < 60000; }
    private void donde(final Runnable listo) {
        String[] p = Datos.p(this).getString("ult_lugar", "").split(",");
        if (p.length == 4) try { long t = Long.parseLong(p[3]); if (t > puntoHora) { puntoHora = t; punto = p[0] + "," + p[1]; } } catch (NumberFormatException e) { /* sin ultima */ }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) { if (!pidioLugar) { pidioLugar = true; alTener = listo; requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 6); } else listo.run(); return; }
        final android.location.LocationManager m = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
        final String[] de = {"gps", "network"};
        for (String x : new String[]{"gps", "network", "passive"}) try { tomar(m.getLastKnownLocation(x)); } catch (RuntimeException e) { /* ese no esta */ }
        if (fresco()) { listo.run(); return; }
        final boolean[] ya = {false};
        final android.location.LocationListener o = new android.location.LocationListener() {
            @Override public void onLocationChanged(android.location.Location l) { tomar(l); if (!ya[0]) { ya[0] = true; m.removeUpdates(this); listo.run(); } }
            @Override public void onStatusChanged(String s, int i, Bundle b) { }
            @Override public void onProviderEnabled(String s) { }
            @Override public void onProviderDisabled(String s) { }
        };
        for (String x : de) try { m.requestLocationUpdates(x, 0, 0, o, Looper.getMainLooper()); } catch (RuntimeException e) { /* apagado */ }
        h.postDelayed(new Runnable() { @Override public void run() { if (!ya[0]) { ya[0] = true; m.removeUpdates(o); listo.run(); } } }, 5000);
    }
    private boolean pidioLugar;
    private Runnable alTener;

    private void abrir(String u, boolean mapa) {
        if (web == null) {
            try { web = new WebView(this); } catch (RuntimeException e) { afuera(u); return; }
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setAllowFileAccess(false);
            s.setAllowContentAccess(false);
            s.setGeolocationEnabled(false);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            s.setBuiltInZoomControls(true);
            s.setDisplayZoomControls(false);
            web.setWebViewClient(new WebViewClient() {
                // Solo paginas: ninguna puede abrir otra app por su cuenta.
                @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                    Lugar b = modo == LUGARES ? Lugar.boton(r.getUrl().toString()) : null;
                    if (b != null) { vamos(b); return true; }
                    if ("alexia.invalid".equals(r.getUrl().getHost())) return true;
                    String x = String.valueOf(r.getUrl().getScheme()); return !x.equals("https") && !x.equals("http"); }
                @Override public void doUpdateVisitedHistory(WebView v, String x, boolean r) { revisar(x); }
                @Override public void onPageFinished(WebView v, String x) { if (cercaPidio && modo == LUGARES) { cercaPidio = false; cercaLista = true; lugar = null; } if (modo == LUGARES) v.evaluateJavascript("(function(){var m=document.querySelector('meta[name=viewport]')||document.head.appendChild(document.createElement('meta'));m.name='viewport';m.content='width=424'})()", null); revisar(x); }
            });
            marco.addView(web, new FrameLayout.LayoutParams(-1, -1));
        }
        String base = WebSettings.getDefaultUserAgent(this).replace("; wv", "").replaceAll("Version/\\S+ ", "");
        // La pagina de mapas para celular insiste en abrir su app; la de computadora trae la lista completa y cabe bien.
        web.getSettings().setUserAgentString(mapa ? base.replaceAll("\\(Linux; Android[^)]*\\)", "(X11; Linux x86_64)").replace(" Mobile", "") : base);
        web.loadUrl(u);
    }
    private void revisar(String u) {
        Lugar l = modo == LUGARES ? Lugar.de(u) : null;
        if (l == null ? lugar == null : lugar != null && l.punto.equals(lugar.punto) && l.nombre.equals(lugar.nombre)) return;
        lugar = l;
        pie.setVisibility(l == null ? View.GONE : View.VISIBLE);
        if (l != null) ir.setText("Ir a " + l.nombre);
    }
    private Button con;
    private void pintarCon() { con.setVisibility(modo == LUGARES ? View.VISIBLE : View.GONE); con.setText("Ir abre: " + (Datos.p(this).getInt("mapa", 0) == 1 ? "Google Maps" : "Waze") + "  ·  cambiar"); }
    /** Se pregunta una sola vez; despues se cambia con el boton de abajo. */
    private void elegirMapa(final Lugar l) {
        new android.app.AlertDialog.Builder(this).setTitle("¿Con cuál quieres ir siempre?").setItems(new String[]{"Waze", "Google Maps"}, new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface d, int k) {
            Datos.p(Buscador.this).edit().putInt("mapa", k).putBoolean("mapa_elegido", true).apply();
            pintarCon();
            if (l != null) vamos(l);
        } }).show();
    }
    /** Al estereo si esta conectado; si no, en este telefono. */
    private void vamos(Lugar l) {
        if (!Datos.p(this).getBoolean("mapa_elegido", false)) { elegirMapa(l); return; }
        String[] a = l.punto.split(",");
        String u = Mapas.enlace(Datos.p(this).getInt("mapa", 0) == 1, "", new double[]{Double.parseDouble(a[0]), Double.parseDouble(a[1])});
        Voz v = Voz.actual;
        if (v != null && !v.fingida) { aviso(v.ir(u) ? "Va al estéreo: " + l.nombre : "Vamos a " + l.nombre); return; }
        if (!Mapas.esGoogle(u)) { waze(l); return; }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Mapas.paraAbrir(u))).setPackage(Mapas.MAPS)); } catch (RuntimeException e) { ir(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
    }
    private void waze(Lugar l) {
        Uri u = Uri.parse("https://waze.com/ul?ll=" + l.punto.replace(",", "%2C") + "&navigate=yes");
        try { startActivity(new Intent(Intent.ACTION_VIEW, u).setPackage("com.waze").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { ir(new Intent(Intent.ACTION_VIEW, u)); }
    }
    private void afuera(String u) { if (u.matches("https?://.+")) ir(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }

    private void pintar(final Investigador.Hallazgo x) {
        hoja.removeAllViews();
        alInicio = x == null && esperando.isEmpty();
        rollo.scrollTo(0, 0);
        if (x == null && !esperando.isEmpty()) {
            hoja.addView(texto("Buscando y leyendo…", 24, TEXTO));
            hoja.addView(texto("“" + esperando + "”\n\nPuedes salir o hacer otra cosa: sigo trabajando.", 18, SUAVE));
            return;
        }
        if (x == null) {
            hoja.addView(texto("¿Qué busco?", 26, TEXTO));
            hoja.addView(texto("Escribe o toca el micrófono. Por voz también puedes decir:\n• “Alexa, busca en internet…”\n• “Alexa, investiga a fondo…” y te aviso al terminar\n• “Alexa, busca tacos cerca”", 17, SUAVE));
            final AppWidgetManager w = AppWidgetManager.getInstance(this);
            if (w.getAppWidgetIds(new ComponentName(this, Barra.class)).length == 0) hoja.addView(boton("Poner la barra en mi pantalla de inicio", new Runnable() { @Override public void run() { barra(); } }), alto());
            List<Investigador.Hallazgo> l = Investigador.todos(this);
            if (!l.isEmpty()) { TextView t = texto("Lo último que busqué", 20, TEXTO); t.setPadding(0, dp(22), 0, 0); hoja.addView(t); }
            for (final Investigador.Hallazgo y : l) { Button b = boton((y.hondo ? "🔎 " : "") + y.pregunta, new Runnable() { @Override public void run() { poner(y.pregunta); mostrado = y.id; pintar(y); } }); b.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT); b.setPadding(dp(16), dp(8), dp(16), dp(8)); hoja.addView(b, alto()); }
            if (!l.isEmpty()) hoja.addView(boton("Borrar el historial", new Runnable() { @Override public void run() { Investigador.olvidar(Buscador.this); pintar(null); } }), alto());
            return;
        }
        if (!x.error.isEmpty()) { hoja.addView(texto(x.error, 20, AMBAR)); hoja.addView(boton("Intentar otra vez", new Runnable() { @Override public void run() { investigar(x.pregunta, x.hondo); } }), alto()); hoja.addView(boton("Verlo en Google", new Runnable() { @Override public void run() { poner(x.pregunta); ver(GOOGLE); } }), alto()); return; }
        TextView a = texto(x.breve, 21, TEXTO); a.setTextIsSelectable(true); a.setLineSpacing(0, 1.12f); hoja.addView(a);
        if (!x.largo.isEmpty()) { TextView d = texto(x.largo, 18, SUAVE); d.setTextIsSelectable(true); d.setLineSpacing(0, 1.15f); d.setPadding(0, dp(14), 0, dp(8)); hoja.addView(d); }
        hoja.addView(boton("Leer en voz alta", new Runnable() { @Override public void run() { if (Voz.actual != null && !Voz.actual.fingida) Voz.actual.leer(x.breve); else aviso("Primero enciende a Alexia"); } }), alto());
        if (!x.hondo) hoja.addView(boton("Investigar a fondo", new Runnable() { @Override public void run() { investigar(x.pregunta, true); } }), alto());
        hoja.addView(boton("Compartir", new Runnable() { @Override public void run() { StringBuilder s = new StringBuilder(x.breve).append("\n\n").append(x.largo).append("\n"); for (String[] f : x.fuentes) s.append("\n").append(f[0]).append(": ").append(f[1]); ir(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s.toString()), "Compartir")); } }), alto());
        if (!x.fuentes.isEmpty()) { TextView t = texto("De dónde salió", 19, TEXTO); t.setPadding(0, dp(20), 0, 0); hoja.addView(t); }
        for (final String[] f : x.fuentes) { Button b = boton(f[0], new Runnable() { @Override public void run() { afuera(f[1]); } }); b.setTextSize(16); b.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT); b.setPadding(dp(16), dp(6), dp(16), dp(6)); hoja.addView(b, alto()); }
        if (!x.sugerencias.isEmpty()) try { // Google pide mostrar sus busquedas sugeridas junto a la respuesta
            WebView s = new WebView(this);
            s.setBackgroundColor(0);
            s.setWebViewClient(new WebViewClient() { @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { afuera(r.getUrl().toString()); return true; } });
            s.loadDataWithBaseURL(null, x.sugerencias, "text/html", "utf-8", null);
            hoja.addView(s, new LinearLayout.LayoutParams(-1, dp(70)));
        } catch (RuntimeException e) { /* sin sugerencias */ }
        hoja.addView(texto("Puede haber errores: en trámites, dinero o salud, confirma en la fuente oficial.", 14, SUAVE));
    }
    void barra() {
        AppWidgetManager w = AppWidgetManager.getInstance(this);
        if (!w.isRequestPinAppWidgetSupported() || !w.requestPinAppWidget(new ComponentName(this, Barra.class), null, null)) aviso("Déjale el dedo a tu pantalla de inicio, toca Widgets y elige Alexia");
    }

    private boolean visible, alInicio;
    private final Runnable vida = new Runnable() { @Override public void run() {
        Investigador.Hallazgo u = Investigador.ultimo;
        String t = Investigador.trabajando;
        if (u != null && u.id != mostrado && (u.pregunta.equals(esperando) || u.pregunta.equals(que))) { mostrado = u.id; esperando = ""; if (modo == RESPUESTA) { poner(u.pregunta); pintar(u); if (u.agotado) ver(GOOGLE); } else if (modo == GOOGLE) { franja(u.error.isEmpty() ? u.breve : u.agotado ? "" : u.error); pintar(u); } }
        else if (esperando.isEmpty() && !t.isEmpty() && !t.equals(que) && modo == RESPUESTA && Voz.actual != null && Voz.actual.buscando()) { poner(t); esperando = t; pintar(null); enseguida(t); }
        mirarCercano();
        if (modo == LUGARES && web != null) { revisar(web.getUrl()); if (lugar == null && web.getUrl() != null && web.getUrl().contains("/maps/search/")) web.evaluateJavascript(Lugar.ordenar(punto, Lugar.porCalificacion(que)), null); }
        h.postDelayed(this, 700);
    } };
    @Override protected void onResume() { super.onResume(); visible = true; if (web != null) web.onResume(); h.removeCallbacks(vida); h.post(vida); }
    @Override protected void onPause() { super.onPause(); visible = false; if (web != null) web.onPause(); h.removeCallbacks(vida); }
    @Override protected void onDestroy() { if (actual == this) actual = null; h.removeCallbacksAndMessages(null); if (web != null) { marco.removeView(web); web.destroy(); web = null; } super.onDestroy(); }
    @Override public void onBackPressed() {
        if (modo != RESPUESTA && web != null && web.canGoBack()) { web.goBack(); return; }
        if (!alInicio || modo != RESPUESTA) { Investigador.Hallazgo u = Investigador.ultimo; mostrado = u == null ? 0 : u.id; esperando = ""; que = ""; enWeb = ""; campo.setText(""); resumen = ""; pestana = 0; modo = RESPUESTA; pintarModo(); if (web != null) web.clearHistory(); pintar(null); return; }
        super.onBackPressed();
    }
}
