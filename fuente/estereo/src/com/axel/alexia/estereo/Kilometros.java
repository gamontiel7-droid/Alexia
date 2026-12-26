package com.axel.alexia.estereo;

/** Suma lo que se avanza con el GPS, sin contar los brincos de cuando el auto esta parado. */
final class Kilometros {
    double metros = 0;
    private double la, lo;
    private long hora = 0;
    private boolean hay;
    private double antes = 0;

    static double distancia(double a, double b, double c, double d) {
        double r = Math.PI / 180, x = Math.sin((c - a) * r / 2), y = Math.sin((d - b) * r / 2);
        return 12742000 * Math.asin(Math.sqrt(x * x + Math.cos(a * r) * Math.cos(c * r) * y * y));
    }
    /** ms: hora del punto; precision en metros; velocidad en m/s, o -1 si el GPS no la da. Verdadero si sumo algo. */
    boolean punto(double a, double b, float precision, float velocidad, long ms) {
        if (precision > 40) return false;
        // La velocidad del GPS es mucho mas fina que restar dos lugares: parado marca cero.
        if (hay && velocidad >= 0 && ms > hora && ms - hora <= 10000) {
            double dt = (ms - hora) / 1000.0, v = velocidad < 1 ? 0 : Math.min(velocidad, 55);
            double x = (v + antes) / 2 * dt;
            la = a; lo = b; hora = ms; antes = v;
            metros += x;
            return x > 0;
        }
        if (velocidad >= 0) antes = velocidad < 1 ? 0 : Math.min(velocidad, 55);
        if (!hay || ms < hora || ms - hora > 600000) { la = a; lo = b; hora = ms; hay = true; return false; }
        double d = distancia(la, lo, a, b), s = Math.max(.5, (ms - hora) / 1000.0);
        if (d < Math.max(30, precision * 2)) { if (ms - hora > 60000) hora = ms - 60000; return false; } // parado: se queda el punto de antes
        if (d / s > 55) { la = a; lo = b; hora = ms; return false; } // mas de 200 km/h: el GPS brinco
        metros += d; la = a; lo = b; hora = ms;
        return true;
    }
    static String texto(double m) { return m < 99950 ? String.format(java.util.Locale.US, "%.1f km", m / 1000) : Math.round(m / 1000) + " km"; }
    /** El dia cambia a las 4 de la mañana, para no cortar una noche de trabajo. */
    static String dia(java.util.Calendar c) { java.util.Calendar x = (java.util.Calendar) c.clone(); x.add(java.util.Calendar.HOUR_OF_DAY, -4); return x.get(java.util.Calendar.YEAR) + "-" + x.get(java.util.Calendar.DAY_OF_YEAR); }
}
