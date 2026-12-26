package com.axel.alexia.estereo;

/** Cuando es de noche en la Ciudad de Mexico, segun la fecha. */
final class Noche {
    /** Minutos del dia (hora del centro) en que sale y se mete el sol. */
    static int[] sol(int diaDelAnio) {
        double b = 2 * Math.PI * (diaDelAnio - 81) / 365, d = Math.toRadians(23.44) * Math.sin(b), l = Math.toRadians(19.43);
        double eq = 9.87 * Math.sin(2 * b) - 7.53 * Math.cos(b) - 1.5 * Math.sin(b);
        double medio = 720 + (99.13 - 90) * 4 - eq, m = Math.toDegrees(Math.acos((Math.sin(Math.toRadians(-.83)) - Math.sin(l) * Math.sin(d)) / (Math.cos(l) * Math.cos(d)))) * 4;
        return new int[]{(int) Math.round(medio - m), (int) Math.round(medio + m)};
    }
    /** modo: 0 automatico, 1 dia, 2 noche. */
    static boolean es(int modo, int diaDelAnio, int minuto) {
        if (modo != 0) return modo == 2;
        int[] s = sol(diaDelAnio);
        return minuto < s[0] || minuto >= s[1];
    }
    static boolean ahora(int modo) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return es(modo, c.get(java.util.Calendar.DAY_OF_YEAR), c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE));
    }
    /** Que tanto se oscurece de noche. */
    static final float VELO = .2f;
    private Noche() { }
}
