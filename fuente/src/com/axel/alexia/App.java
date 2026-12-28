package com.axel.alexia;

import android.app.Application;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Si la app falla, guarda el reporte para poder arreglarla. */
public final class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Familia.empezar(this); // decide si este teléfono es del dueño o de un familiar, y con qué nombre
        Orbe.ponerTraje(Disenar.de(this));
        Orbe.animar = Datos.p(this).getBoolean("animar", true);
        try { Vigia.poner(this); } catch (RuntimeException e) { /* se intenta al abrir */ }
        final Thread.UncaughtExceptionHandler antes = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable e) {
                StringWriter w = new StringWriter();
                e.printStackTrace(new PrintWriter(w));
                String s = "Alexia " + Actualizador.version(App.this) + ", Android " + android.os.Build.VERSION.RELEASE + ", " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + "\n" + w;
                Datos.p(App.this).edit().putString("falla", s.length() > 6000 ? s.substring(0, 6000) : s).commit();
                if (antes != null) antes.uncaughtException(t, e);
            }
        });
    }
}
