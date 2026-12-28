package com.axel.alexia;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Agua y caminar: recuerda tomarte un vaso o moverte, lleva la cuenta del día y de los pasos, hasta tu meta.
 *  Todo se queda en este teléfono. Cada día empieza de cero. */
final class Bienestar {
    static String hoy() { Calendar c = Calendar.getInstance(); return String.format(Locale.US, "%04d%02d%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)); }
    static SharedPreferences p(Context c) { return Datos.p(c); }

    // ---------- Agua ----------
    static int metaVasos(Context c) { return p(c).getInt("bien_meta_vasos", 8); }
    static int mlVaso(Context c) { return p(c).getInt("bien_ml_vaso", 250); }
    static int vasos(Context c) { return p(c).getInt("bien_agua_" + hoy(), 0); }
    static void tomar(Context c, int n) { p(c).edit().putInt("bien_agua_" + hoy(), Math.max(0, vasos(c) + n)).apply(); limpiarViejo(c); }
    static boolean metaAgua(Context c) { return metaVasos(c) > 0 && vasos(c) >= metaVasos(c); }
    static String diceAgua(Context c) {
        int v = vasos(c), m = metaVasos(c);
        String litros = litros(v * mlVaso(c));
        if (m <= 0) return "Llevas " + v + (v == 1 ? " vaso" : " vasos") + " de agua hoy (" + litros + ").";
        if (v >= m) return "¡Ya llegaste a tu meta de agua! " + v + " de " + m + " vasos hoy.";
        return "Llevas " + v + " de " + m + " vasos de agua (" + litros + "). Te faltan " + (m - v) + ".";
    }
    static String litros(int ml) { return ml < 1000 ? ml + " ml" : String.format(Locale.US, "%.1f", ml / 1000.0).replaceAll("\\.0$", "") + " litros"; }

    // ---------- Pasos (del sensor del teléfono) ----------
    static int metaPasos(Context c) { return p(c).getInt("bien_meta_pasos", 6000); }
    static int pasos(Context c) { return p(c).getInt("bien_pasos_" + hoy(), 0); }
    static boolean metaCaminar(Context c) { return metaPasos(c) > 0 && pasos(c) >= metaPasos(c); }
    /** El sensor da el total desde que prendió el teléfono: guardamos la base del día y sumamos la diferencia. */
    static void sensor(Context c, long total) {
        SharedPreferences p = p(c); String dia = hoy(); long base = p.getLong("bien_pbase", -1);
        if (base < 0 || total < base || !dia.equals(p.getString("bien_pdia", ""))) { p.edit().putString("bien_pdia", dia).putLong("bien_pbase", total).apply(); return; }
        p.edit().putInt("bien_pasos_" + dia, (int) (total - base)).apply();
    }
    static String dicePasos(Context c) {
        int s = pasos(c), m = metaPasos(c);
        if (s == 0) return "Todavía no te cuento pasos hoy. Trae el teléfono contigo al caminar.";
        if (m <= 0) return "Llevas " + s + " pasos hoy.";
        if (s >= m) return "¡Ya cumpliste tu meta de pasos! " + s + " de " + m + ".";
        return "Llevas " + s + " de " + m + " pasos. Te faltan " + (m - s) + ".";
    }

    // ---------- Recordatorios ----------
    static boolean recAgua(Context c) { return p(c).getBoolean("bien_rec_agua", false); }
    static boolean recCaminar(Context c) { return p(c).getBoolean("bien_rec_caminar", false); }
    static int cadaMin(Context c) { return Math.max(20, p(c).getInt("bien_cada", 60)); }

    /** Lo que pidió por voz: "tomar|N" (se tomó N vasos), "cuanta" (agua), "pasos", o "". */
    static String orden(String dicho) {
        String t = Comandos.limpiar(dicho);
        if (t.matches(".*\\b(cuanta agua|cuantos vasos|cuanta agua llevo|mi agua|como voy con el agua|voy con el agua)\\b.*")) return "cuanta";
        if (t.matches(".*\\b(cuantos pasos|mis pasos|cuanto he caminado|cuanto camine|como voy de pasos|como voy con los pasos)\\b.*")) return "pasos";
        if (t.matches(".*\\b((ya )?(tome|bebi|me tome|me bebi|acabo de tomar) (un |dos |tres |cuatro |el |otro )*(vaso|vasos|agua)|(me |ya me )?hidrate|apunta(me)? (un |el |otro )?vaso|un vaso de agua|me acabo de tomar (un|el) (vaso|agua))\\b.*")) {
            int n = 1; Matcher m = Pattern.compile("\\b(un|una|dos|tres|cuatro|cinco|\\d+)\\s+vasos?\\b").matcher(t);
            if (m.find()) { String z = m.group(1); n = z.equals("un") || z.equals("una") ? 1 : z.equals("dos") ? 2 : z.equals("tres") ? 3 : z.equals("cuatro") ? 4 : z.equals("cinco") ? 5 : Math.max(1, Math.min(20, enteroDe(z))); }
            return "tomar|" + n;
        }
        return "";
    }
    private static int enteroDe(String s) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 1; } }

    /** Borra el conteo de agua y pasos de más de 8 días, para no acumular. */
    private static void limpiarViejo(Context c) {
        SharedPreferences p = p(c); Calendar k = Calendar.getInstance(); k.add(Calendar.DAY_OF_MONTH, -8); String corte = String.format(Locale.US, "%04d%02d%02d", k.get(Calendar.YEAR), k.get(Calendar.MONTH) + 1, k.get(Calendar.DAY_OF_MONTH));
        SharedPreferences.Editor e = p.edit(); boolean algo = false;
        for (String x : p.getAll().keySet()) if (x.startsWith("bien_agua_") || x.startsWith("bien_pasos_")) { String d = x.substring(x.lastIndexOf('_') + 1); if (d.matches("\\d{8}") && d.compareTo(corte) < 0) { e.remove(x); algo = true; } }
        if (algo) e.apply();
    }
    private Bienestar() { }
}
