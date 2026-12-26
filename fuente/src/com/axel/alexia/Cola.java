package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Lo que falta mandar a Productividad. Vive en el telefono: no se pierde sin internet ni al reiniciar. Cada cosa conserva su numero, asi nunca se guarda dos veces. */
final class Cola {
    volatile boolean notas; // Productividad ya sabe recibir notas
    synchronized boolean conNotas() { JSONArray t = todo(); for (int i = 0; i < t.length(); i++) if (t.optJSONObject(i).optString("tipo").equals("nota")) return true; return false; }
    static final long[] ESPERAS = {0, 5 * 60000L, 30 * 60000L};
    private final SpotifyWeb.Almacen a;
    Cola(SpotifyWeb.Almacen a) { this.a = a; }
    private JSONArray todo() { try { return new JSONArray(a.leer("notas_cola").isEmpty() ? "[]" : a.leer("notas_cola")); } catch (JSONException e) { return new JSONArray(); } }

    synchronized void poner(String id, Anotar n, String dicho, long hora, boolean callada) {
        try { a.guardar("notas_cola", todo().put(new JSONObject().put("id", id).put("tipo", n.tipo).put("concepto", n.concepto).put("pago", n.pago).put("cat", n.categoria).put("monto", n.monto).put("dicho", dicho.length() > 200 ? dicho.substring(0, 200) : dicho).put("hora", hora).put("callada", callada).put("veces", 0).put("ultima", 0)).toString()); } catch (JSONException e) { /* no pasa */ }
    }
    /** Una nota; seg mayor que cero avisa que Productividad puede pedir su audio. */
    synchronized void nota(String id, String texto, long hora, int seg) {
        try { a.guardar("notas_cola", todo().put(new JSONObject().put("id", id).put("tipo", "nota").put("concepto", texto).put("pago", "").put("monto", -1).put("dicho", "").put("hora", hora).put("seg", seg).put("callada", true).put("veces", 0).put("ultima", 0)).toString()); } catch (JSONException e) { /* no pasa */ }
    }
    synchronized int cuantas() { return todo().length(); }
    /** La primera que ya toca; insiste: sin importar cuantas veces fallo. null si no hay. */
    synchronized JSONObject sigue(long ya, boolean insiste) {
        JSONArray t = todo();
        JSONObject r = null;
        for (int i = 0; i < t.length(); i++) { JSONObject x = t.optJSONObject(i); if (x.optString("tipo").equals("nota") && !notas) continue; int v = x.optInt("veces"); if ((insiste && ya - x.optLong("ultima") > 20000 || v < ESPERAS.length && ya - x.optLong("ultima") >= ESPERAS[v]) && (r == null || v < r.optInt("veces"))) r = x; } // las que ya fallaron van al final
        return r;
    }
    synchronized void quitar(String id) { JSONArray t = todo(), r = new JSONArray(); for (int i = 0; i < t.length(); i++) if (!t.optJSONObject(i).optString("id").equals(id)) r.put(t.optJSONObject(i)); a.guardar("notas_cola", r.toString()); }
    synchronized void intento(String id, long ya) { try { JSONArray t = todo(); for (int i = 0; i < t.length(); i++) if (t.getJSONObject(i).optString("id").equals(id)) t.getJSONObject(i).put("veces", t.getJSONObject(i).optInt("veces") + 1).put("ultima", ya); a.guardar("notas_cola", t.toString()); } catch (JSONException e) { /* igual */ } }
    synchronized void vaciar() { a.guardar("notas_cola", "[]"); }
    static Anotar nota(JSONObject x) { Anotar n = new Anotar(); n.tipo = x.optString("tipo"); n.concepto = x.optString("concepto"); n.pago = x.optString("pago"); n.categoria = x.optString("cat"); n.monto = x.optDouble("monto", -1); return n; }
    synchronized String lista() { StringBuilder s = new StringBuilder(); JSONArray t = todo(); for (int i = 0; i < t.length() && i < 8; i++) s.append(s.length() == 0 ? "" : "\n").append("• ").append(nota(t.optJSONObject(i)).resumen()); return s.toString(); }

    /** Lo que se manda, igual que siempre. Lo dicho hace mas de 11 horas lleva su fecha escrita, porque Productividad lo apunta con la de hoy. */
    static JSONObject carta(JSONObject x, String clave, long ya) throws JSONException {
        long hora = x.optLong("hora");
        String c = x.optString("concepto");
        boolean dinero = x.optString("tipo").matches("gasto|ingreso");
        String k = dinero ? x.optString("cat") : "";
        // Productividad acomoda por el nombre exacto de la categoria. Las de 4 letras o mas las reconoce tambien junto a una nota.
        boolean sola = !k.isEmpty() && (Comandos.limpiar(k).length() < 4 || Comandos.limpiar(k).equals("mantenimiento") || Comandos.limpiar(k).contains(" "));
        if (sola || !k.isEmpty() && c.isEmpty()) c = k;
        else if (!k.isEmpty() && !(" " + Comandos.limpiar(c) + " ").contains(" " + Comandos.limpiar(k) + " ")) c = k + " " + c;
        if (dinero && !sola && ya - hora > 11 * 3600000L) c = (c + " (del " + new java.text.SimpleDateFormat("d/M", java.util.Locale.US).format(new java.util.Date(hora)) + ")").trim();
        JSONObject j = new JSONObject().put("v", 1).put("id", x.getString("id")).put("clave", clave).put("tipo", x.getString("tipo")).put("concepto", c).put("pago", x.optString("pago")).put("hora", hora).put("dicho", x.optString("dicho"));
        if (!k.isEmpty()) { j.put("cat", k); if (!x.optString("concepto").isEmpty()) j.put("nota", x.optString("concepto")); }
        if (x.optInt("seg") > 0) j.put("seg", x.optInt("seg")).put("audio", true);
        if (x.optDouble("monto", -1) > 0) j.put("monto", x.optDouble("monto"));
        return j;
    }
}
