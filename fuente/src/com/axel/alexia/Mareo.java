package com.axel.alexia;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/** Puntitos en las orillas que se mueven como el auto: el ojo ve lo mismo que siente el cuerpo, y marea menos. */
final class Mareo implements SensorEventListener {
    static volatile Mareo actual;
    private final WindowManager w;
    private final SensorManager s;
    private final Vista v;
    private final float[] g = new float[3];
    private boolean limpio; // el telefono ya entrega la aceleracion sin la gravedad
    private long antes = 0;
    float x = 0, y = 0;

    private Mareo(Context c) { w = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE); s = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE); v = new Vista(c); }

    static boolean poner(Context c) {
        if (actual != null) return true;
        if (!android.provider.Settings.canDrawOverlays(c)) return false;
        Mareo m = new Mareo(c.getApplicationContext());
        Sensor a = m.s.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
        m.limpio = a != null;
        if (a == null) a = m.s.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (a == null) return false;
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        l.alpha = .75f; // arriba de .8, Android no deja pasar los toques a la app de abajo
        if (Build.VERSION.SDK_INT >= 28) l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        try { m.w.addView(m.v, l); } catch (RuntimeException e) { return false; }
        m.s.registerListener(m, a, SensorManager.SENSOR_DELAY_GAME);
        actual = m;
        return true;
    }
    static void quitar() { Mareo m = actual; actual = null; if (m == null) return; m.s.unregisterListener(m); try { m.w.removeView(m.v); } catch (RuntimeException e) { /* ya no estaba */ } }

    /** A donde deben ir: al lado contrario de como empuja el auto, sin salirse. */
    static float meta(float a, float tope) { return Math.max(-tope, Math.min(tope, -a * tope / 3.5f)); }
    /** Se acercan de a poco: los baches no los hacen brincar. */
    static float paso(float va, float meta, float seg) { return va + (meta - va) * Math.min(1, seg * 3.2f); }

    @Override public void onSensorChanged(SensorEvent e) {
        float ax = e.values[0], az = e.values[2];
        if (!limpio) { for (int i = 0; i < 3; i++) g[i] += (e.values[i] - g[i]) * .02f; ax -= g[0]; az -= g[2]; }
        float seg = antes == 0 ? 0 : Math.min(.1f, (e.timestamp - antes) / 1e9f);
        antes = e.timestamp;
        // Acostado, los lados del telefono cambian.
        int giro = w.getDefaultDisplay().getRotation();
        if (giro == 1) ax = -e.values[1] + (limpio ? 0 : g[1]); else if (giro == 3) ax = e.values[1] - (limpio ? 0 : g[1]); else if (giro == 2) ax = -ax;
        float t = v.tope(), nx = paso(x, meta(ax, t), seg), ny = paso(y, meta(az, t), seg);
        boolean pinta = Math.abs(nx - v.px) > .6f || Math.abs(ny - v.py) > .6f;
        x = nx; y = ny;
        if (pinta) { v.px = x; v.py = y; v.invalidate(); }
    }
    @Override public void onAccuracyChanged(Sensor a, int b) { }

    private static final class Vista extends View {
        private final Paint n = new Paint(Paint.ANTI_ALIAS_FLAG), b = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        float px = 0, py = 0;
        Vista(Context c) { super(c); d = getResources().getDisplayMetrics().density; n.setColor(0xFF20262E); b.setColor(0xCCFFFFFF); }
        float tope() { return 34 * d; }
        @Override protected void onDraw(Canvas c) {
            float W = getWidth(), H = getHeight(), paso = 84 * d, r = 7 * d;
            // Dos hileras en cada orilla; el centro queda libre para leer.
            for (float y = -paso; y < H + paso; y += paso) for (int k = 0; k < 4; k++) {
                float x = k == 0 ? 14 * d : k == 1 ? 46 * d : k == 2 ? W - 46 * d : W - 14 * d, yy = y + (k == 1 || k == 2 ? paso / 2 : 0), q = k == 1 || k == 2 ? r * .7f : r;
                c.drawCircle(x + px, yy + py, q + 1.5f * d, b);
                c.drawCircle(x + px, yy + py, q, n);
            }
        }
    }
}
