package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Tareas, compras y cuentas guardadas en este telefono, para quien no usa Productividad. */
final class Pendientes {
    static final class Uno { String id = "", tipo = "", texto = "", pago = ""; double monto; long hora; boolean hecho; }
    static List<Uno> leer(String s) {
        List<Uno> l = new ArrayList<Uno>();
        try { JSONArray a = new JSONArray(s); for (int i = 0; i < a.length(); i++) { JSONObject j = a.getJSONObject(i); Uno u = new Uno(); u.id = j.optString("id"); u.tipo = j.optString("t"); u.texto = j.optString("x"); u.pago = j.optString("p"); u.monto = j.optDouble("m", 0); u.hora = j.optLong("h"); u.hecho = j.optBoolean("ok"); l.add(u); } } catch (JSONException e) { /* vacio */ }
        return l;
    }
    static String escribir(List<Uno> l) {
        JSONArray a = new JSONArray();
        try { for (Uno u : l) a.put(new JSONObject().put("id", u.id).put("t", u.tipo).put("x", u.texto).put("p", u.pago).put("m", u.monto).put("h", u.hora).put("ok", u.hecho)); } catch (JSONException e) { return "[]"; }
        return a.toString();
    }
    static List<Uno> todos(android.content.Context c) { return leer(Datos.p(c).getString("pend_local", "[]")); }
    static void guardar(android.content.Context c, List<Uno> l) {
        // Lo hecho hace mas de un mes se quita solo; las cuentas se quedan un año.
        long ya = System.currentTimeMillis();
        for (int i = l.size() - 1; i >= 0; i--) { Uno u = l.get(i); boolean di = dinero(u); if (di ? ya - u.hora > 366 * 86400000L : u.hecho && ya - u.hora > 31 * 86400000L) l.remove(i); }
        Datos.p(c).edit().putString("pend_local", escribir(l)).apply();
    }
    static void agregar(android.content.Context c, String tipo, String texto, double monto, String pago) { List<Uno> l = todos(c); Uno u = new Uno(); u.id = Datos.azar(); u.tipo = tipo; u.texto = texto; u.monto = monto; u.pago = pago; u.hora = System.currentTimeMillis(); l.add(0, u); guardar(c, l); }
    static boolean dinero(Uno u) { return u.tipo.equals("gasto") || u.tipo.equals("ingreso"); }

    /** Lo que pregunta de lo suyo: {tareas}, {compras}, {cuentas}, {hoy}, {mañana}, {abrir}. null si no es eso. */
    static String[] pregunta(String dicho) {
        String t = Comandos.limpiar(dicho);
        if (t.matches("(?:abre|abreme|muestra|muestrame|ver|enseñame)(?: el| mi| mis| la)? (?:calendario|pendientes|tareas|agenda|lista de compras|compras|cuentas)")) return new String[]{"abrir"};
        if (t.matches("(?:que|cuales|dime|leeme|lee)(?: son| es)?(?: que)?(?: mis| las| los)? ?(?:tareas|pendientes)(?: tengo| hay| pendientes)?(?: hoy)?|que me falta(?: por hacer)?")) return new String[]{"tareas"};
        if (t.matches("(?:que|cual|dime|leeme|lee)(?: es| hay| tengo)?(?: que)?(?: en| mi| la)* ?(?:lista (?:de (?:compras|el super)|del (?:super|mandado))|comprar)|que (?:falta|me falta|hay que|tengo que) comprar")) return new String[]{"compras"};
        if (t.matches("cuanto (?:he |llevo |me he )?(?:gaste|gastado|gane|ganado)(?: en total)?(?: (?:este|en el) mes| hoy)?")) return new String[]{"cuentas"};
        if (t.matches("(?:que|cuales)(?: es lo que)? (?:tengo|hay|eventos tengo|planes tengo|citas tengo)(?: (?:para|en mi calendario|en la agenda))?(?: el dia de)? hoy")) return new String[]{"hoy"};
        if (t.matches("(?:que|cuales)(?: es lo que)? (?:tengo|hay|eventos tengo|planes tengo|citas tengo)(?: (?:para|en mi calendario|en la agenda))?(?: el dia de)? mañana")) return new String[]{"mañana"};
        return null;
    }
    /** Lo que contesta de tareas, compras o cuentas del mes. */
    static String di(List<Uno> l, String que, long ya) {
        StringBuilder s = new StringBuilder(); int n = 0;
        if (que.equals("cuentas")) {
            Calendar a = Calendar.getInstance(), b = Calendar.getInstance(); a.setTimeInMillis(ya); double g = 0, i = 0;
            for (Uno u : l) { b.setTimeInMillis(u.hora); if (a.get(Calendar.MONTH) != b.get(Calendar.MONTH) || a.get(Calendar.YEAR) != b.get(Calendar.YEAR)) continue; if (u.tipo.equals("gasto")) g += u.monto; else if (u.tipo.equals("ingreso")) i += u.monto; }
            return g == 0 && i == 0 ? "Este mes no has anotado gastos ni ingresos." : "Este mes llevas " + pesos(g) + " de gastos y " + pesos(i) + " de ingresos.";
        }
        String tipo = que.equals("compras") ? "compra" : "tarea";
        for (Uno u : l) if (u.tipo.equals(tipo) && !u.hecho) { if (n < 6) s.append(n == 0 ? "" : ", ").append(u.texto); n++; }
        if (n == 0) return tipo.equals("compra") ? "Tu lista de compras está vacía." : "No tienes tareas pendientes.";
        return (tipo.equals("compra") ? "Falta comprar: " : n == 1 ? "Tienes una tarea: " : "Tienes " + n + " tareas: ") + s + (n > 6 ? ", y " + (n - 6) + " más" : "") + ".";
    }
    static String pesos(double m) { return (m == Math.rint(m) ? String.valueOf((long) m) : String.format(Locale.ROOT, "%.2f", m)) + " pesos"; }
    private Pendientes() { }
}
