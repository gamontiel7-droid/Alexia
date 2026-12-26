package com.axel.alexia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.util.List;

/** Traduce encima de cualquier app. Solo mira la pantalla cuando se toca su boton; la imagen se manda a Gemini y no se guarda. */
public final class Lente extends Service {
    static volatile Lente actual;
    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager w;
    private MediaProjection p;
    private VirtualDisplay pantalla;
    private ImageReader lector;
    private int W, H, vez = 0;
    private float d;
    private LinearLayout boton;
    private TextView letra;
    private FrameLayout notas;
    private String idioma = "español";
    private boolean trabajando;

    static void pedir(Context c, String que, String idioma) {
        Lente l = actual;
        if (l != null) { l.idioma = idioma.isEmpty() ? l.idioma : idioma; l.mirar(que); return; }
        c.startActivity(new Intent(c, PideVer.class).putExtra("que", que).putExtra("idioma", idioma).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }
    static void cerrar() { Lente l = actual; if (l != null) l.stopSelf(); }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(final Intent i, int f, int n) {
        if (i != null && "cerrar".equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        try { nota(); } catch (RuntimeException e) { stopSelf(); return START_NOT_STICKY; }
        if (i == null || i.getParcelableExtra("d") == null || p != null) { if (p == null) stopSelf(); return START_NOT_STICKY; }
        w = (WindowManager) getSystemService(WINDOW_SERVICE);
        d = getResources().getDisplayMetrics().density;
        String id = i.getStringExtra("idioma");
        if (id != null && !id.isEmpty()) idioma = id;
        try {
            p = ((MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE)).getMediaProjection(i.getIntExtra("c", 0), (Intent) i.getParcelableExtra("d"));
            p.registerCallback(new MediaProjection.Callback() { @Override public void onStop() { stopSelf(); } }, h);
            medir();
            pantalla = p.createVirtualDisplay("alexia-lente", W, H, getResources().getDisplayMetrics().densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, h);
        } catch (RuntimeException e) { Toast.makeText(this, "Android no dejó leer la pantalla", Toast.LENGTH_LONG).show(); stopSelf(); return START_NOT_STICKY; }
        actual = this;
        boton();
        final String que = i.getStringExtra("que");
        h.postDelayed(new Runnable() { @Override public void run() { mirar(que == null ? Notita.TRADUCE : que); } }, 700); // que se quite la ventana del permiso
        return START_NOT_STICKY;
    }
    private void medir() { Point t = new Point(); w.getDefaultDisplay().getRealSize(t); W = t.x; H = t.y; }

    private void nota() {
        NotificationManager m = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        m.createNotificationChannel(new NotificationChannel("lente", "Traductor de pantalla", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "lente").setSmallIcon(R.drawable.ic_nota).setContentTitle("Traductor de pantalla activo").setContentText("Solo mira cuando tocas su botón")
                .addAction(new Notification.Action.Builder(null, "Cerrar", PendingIntent.getService(this, 61, new Intent(this, Lente.class).setAction("cerrar"), PendingIntent.FLAG_IMMUTABLE)).build()).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(61, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION); else startForeground(61, n);
    }

    // ---------- Boton flotante: tocar traduce, la X cierra ----------
    private void boton() {
        boton = new LinearLayout(this);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xF0162138); g.setCornerRadius(26 * d); g.setStroke(Math.round(1.5f * d), 0xFF19B6D9); boton.setBackground(g);
        letra = texto("Traducir", 16);
        TextView x = texto("✕", 18);
        x.setContentDescription("Cerrar el traductor de pantalla");
        letra.setPadding(px(16), 0, px(10), 0); x.setPadding(px(10), 0, px(16), 0);
        boton.addView(letra, new LinearLayout.LayoutParams(-2, px(48))); boton.addView(x, new LinearLayout.LayoutParams(-2, px(48)));
        x.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { stopSelf(); } });
        final WindowManager.LayoutParams l = lugar(-2, -2, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        l.x = px(12); l.y = Math.round(H * .72f);
        letra.setOnTouchListener(new View.OnTouchListener() {
            float ax, ay; int ox, oy; boolean movio;
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) { ax = e.getRawX(); ay = e.getRawY(); ox = l.x; oy = l.y; movio = false; }
                else if (a == MotionEvent.ACTION_MOVE) { float dx = e.getRawX() - ax, dy = e.getRawY() - ay; if (Math.abs(dx) + Math.abs(dy) > 12 * d) movio = true; if (movio) { l.x = Math.max(0, ox + Math.round(dx)); l.y = Math.max(0, oy + Math.round(dy)); try { w.updateViewLayout(boton, l); } catch (RuntimeException x) { /* se cerro */ } } }
                else if (a == MotionEvent.ACTION_UP && !movio) { if (notas != null) quitarNotas(); else mirar(Notita.TRADUCE); }
                return true;
            }
        });
        try { w.addView(boton, l); } catch (RuntimeException e) { stopSelf(); }
    }
    private TextView texto(String s, int t) { TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(Color.WHITE); v.setTypeface(Typeface.DEFAULT_BOLD); v.setGravity(Gravity.CENTER); return v; }
    private int px(float v) { return Math.round(v * d); }
    private WindowManager.LayoutParams lugar(int a, int b, int f) {
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(a, b, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, f | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        if (Build.VERSION.SDK_INT >= 28) l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return l;
    }
    private void quitarNotas() { if (notas != null) { try { w.removeView(notas); } catch (RuntimeException e) { /* ya */ } notas = null; } if (letra != null) letra.setText("Traducir"); }

    // ---------- Mirar una vez ----------
    void mirar(final String que) {
        if (trabajando || pantalla == null) return;
        final String llave = Datos.p(this).getString("gemini", "");
        if (llave.length() < 11) { Toast.makeText(this, "Para traducir, guarda tu llave de Gemini en los ajustes", Toast.LENGTH_LONG).show(); return; }
        trabajando = true;
        quitarNotas();
        boton.setVisibility(View.INVISIBLE); // que no salga en la foto
        final int mia = ++vez;
        h.postDelayed(new Runnable() { @Override public void run() { foto(que, llave, mia); } }, 180);
    }
    private void foto(final String que, final String llave, final int mia) {
        medir();
        final boolean[] ya = {false};
        try {
            lector = ImageReader.newInstance(W, H, PixelFormat.RGBA_8888, 2);
            final ImageReader r = lector;
            r.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() { @Override public void onImageAvailable(ImageReader x) {
                if (ya[0]) return;
                Image m = null;
                Bitmap b = null;
                try {
                    m = x.acquireLatestImage();
                    if (m == null) return;
                    Image.Plane k = m.getPlanes()[0];
                    int ancho = k.getRowStride() / k.getPixelStride();
                    Bitmap t = Bitmap.createBitmap(ancho, H, Bitmap.Config.ARGB_8888);
                    t.copyPixelsFromBuffer(k.getBuffer());
                    float e = Math.min(1, 1400f / Math.max(W, H));
                    b = Bitmap.createScaledBitmap(ancho == W ? t : Bitmap.createBitmap(t, 0, 0, W, H), Math.round(W * e), Math.round(H * e), true);
                } catch (RuntimeException e) { /* se avisa abajo */ } finally { if (m != null) m.close(); }
                ya[0] = true;
                soltar();
                if (b == null) falla("No pude leer la pantalla", mia); else mandar(b, que, llave, mia);
            } }, h);
            pantalla.resize(W, H, getResources().getDisplayMetrics().densityDpi);
            pantalla.setSurface(r.getSurface());
        } catch (RuntimeException e) { soltar(); falla("No pude leer la pantalla", mia); return; }
        h.postDelayed(new Runnable() { @Override public void run() { if (!ya[0]) { ya[0] = true; soltar(); falla("No pude leer la pantalla", mia); } } }, 3000);
    }
    private void soltar() { try { if (pantalla != null) pantalla.setSurface(null); } catch (RuntimeException e) { /* se cerro */ } ImageReader r = lector; lector = null; if (r != null) { r.setOnImageAvailableListener(null, null); r.close(); } }
    private void falla(String s, int mia) { if (mia != vez) return; trabajando = false; if (boton != null) { boton.setVisibility(View.VISIBLE); letra.setText("Traducir"); } Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void mandar(final Bitmap b, final String que, final String llave, final int mia) {
        boton.setVisibility(View.VISIBLE);
        final boolean lee = Notita.LEE.equals(que);
        letra.setText(lee ? "Leyendo…" : "Traduciendo…");
        new Thread(new Runnable() { @Override public void run() {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 82, o);
            final String[] r = Gemini.suelto(llave, lee ? Notita.LEER : Notita.pide(idioma), "image/jpeg", o.toByteArray(), !lee, 40000);
            List<Notita> l = null;
            if (!lee && !r[0].isEmpty()) try { l = Notita.leer(r[0]); } catch (Exception e) { /* se avisa */ }
            final List<Notita> z = l;
            h.post(new Runnable() { @Override public void run() {
                if (mia != vez || actual == null) return;
                trabajando = false;
                if (r[0].isEmpty()) { falla(r[1], mia); return; }
                if (lee) { letra.setText("Traducir"); if (Voz.actual != null) Voz.actual.contar(r[0].replaceAll("[*#`]", "")); else Toast.makeText(Lente.this, r[0], Toast.LENGTH_LONG).show(); return; }
                if (z == null) { falla("No entendí la traducción. Toca otra vez.", mia); return; }
                if (z.isEmpty()) { falla("Todo está ya en " + idioma, mia); return; }
                pintar(z);
            } });
        } }, "lente").start();
    }

    /** Cada traduccion, encima de su texto. Tocar cualquier parte las quita. */
    private void pintar(List<Notita> l) {
        notas = new FrameLayout(this);
        for (Notita n : l) {
            TextView v = new TextView(this);
            v.setText(n.t);
            v.setTextColor(0xFF10203A);
            v.setGravity(Gravity.CENTER_VERTICAL);
            v.setPadding(px(4), px(1), px(4), px(1));
            GradientDrawable g = new GradientDrawable(); g.setColor(0xFFFFF6CF); g.setCornerRadius(4 * d); v.setBackground(g);
            int a = Math.max(px(40), Math.round(n.w * W) + px(8)), b = Math.max(px(18), Math.round(n.h * H) + px(4));
            v.setAutoSizeTextTypeUniformWithConfiguration(8, 22, 1, TypedValue.COMPLEX_UNIT_SP);
            FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(Math.min(a, W), b);
            q.gravity = Gravity.TOP | Gravity.LEFT;
            q.leftMargin = Math.max(0, Math.min(W - q.width, Math.round(n.x * W) - px(4))); q.topMargin = Math.max(0, Math.round(n.y * H) - px(2));
            notas.addView(v, q);
        }
        notas.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { quitarNotas(); } });
        try { w.addView(notas, lugar(W, H, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)); } catch (RuntimeException e) { notas = null; return; }
        letra.setText("Quitar notas");
        try { WindowManager.LayoutParams k = (WindowManager.LayoutParams) boton.getLayoutParams(); w.removeView(boton); w.addView(boton, k); } catch (RuntimeException e) { /* queda abajo */ } // el boton siempre arriba
    }
    @Override public void onDestroy() {
        actual = null; vez++;
        quitarNotas();
        if (boton != null) try { w.removeView(boton); } catch (RuntimeException e) { /* ya */ }
        soltar();
        if (pantalla != null) pantalla.release();
        if (p != null) try { p.stop(); } catch (RuntimeException e) { /* ya */ }
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
