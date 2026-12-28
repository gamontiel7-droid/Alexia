package com.axel.alexia;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** El panel del dueño: quien se registro, que tiene activo, que pide, y la invitacion para otro telefono. */
public final class Panel extends Piezas {
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout l; private ScrollView rollo; private String llave = "", abierta = "", antes = ""; private JSONObject datos;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        rollo = new ScrollView(this); rollo.setBackgroundColor(FONDO); l = columna(); l.setPadding(dp(16), dp(16), dp(16), dp(30)); rollo.addView(l);
        rollo.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
        setContentView(rollo);
    }
    private final Runnable vida = new Runnable() { @Override public void run() { ver(); h.postDelayed(this, 15000); } };
    @Override protected void onResume() { super.onResume(); llave = Datos.p(this).getString("panel_llave", ""); h.removeCallbacks(vida); if (Familia.familiar(this)) { finish(); return; } if (llave.isEmpty()) entrar(); else { if (datos == null) { l.removeAllViews(); l.addView(texto("Cargando…", 18, SUAVE)); } h.post(vida); } }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(vida); }
    @Override public void onBackPressed() { if (abierta.isEmpty()) super.onBackPressed(); else { abierta = ""; antes = ""; pintar(); } }

    private void entrar() {
        l.removeAllViews(); titulo("Familia");
        l.addView(texto("Escribe tu código de dueño. Se usa una sola vez y deja este teléfono como tu panel.", 17, SUAVE));
        final EditText e = campo("Código de dueño"); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS); l.addView(e, alto());
        l.addView(boton("Entrar", new Runnable() { @Override public void run() { final String k = e.getText().toString().trim(); if (k.length() < 8) { aviso("Revisa el código"); return; } mandar(new Hace() { @Override public JSONObject es() throws Exception { Familia.soyDueno(Panel.this, k); return new JSONObject(); } }, new Luego() { @Override public void es(JSONObject j) { llave = Datos.p(Panel.this).getString("panel_llave", ""); h.post(vida); } }); } }), alto());
    }
    private void titulo(String t) { TextView v = texto(t, 27, TEXTO); v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); l.addView(v); }
    private interface Hace { JSONObject es() throws Exception; }
    private interface Luego { void es(JSONObject j); }
    private void mandar(final Hace q, final Luego z) {
        new Thread(new Runnable() { @Override public void run() { JSONObject j = null; String m = null; int k = 0; try { j = q.es(); } catch (Exception e) { m = e instanceof Familia.Falla ? e.getMessage() : "No se pudo. Intenta otra vez."; k = e instanceof Familia.Falla ? ((Familia.Falla) e).codigo : 0; }
            final JSONObject r = j; final String x = m; final int c = k; h.post(new Runnable() { @Override public void run() { if (isDestroyed()) return; if (x != null) { if (c == 401) { Datos.p(Panel.this).edit().remove("panel_llave").apply(); llave = ""; h.removeCallbacks(vida); entrar(); } else aviso(x); return; } z.es(r); } }); } }, "familia").start();
    }
    private void pide(final String ruta, final JSONObject c, final Luego z) { mandar(new Hace() { @Override public JSONObject es() throws Exception { return Familia.pedir("POST", ruta, llave, c); } }, z); }
    private void ver() { if (llave.isEmpty()) return; mandar(new Hace() { @Override public JSONObject es() throws Exception { return Familia.pedir("GET", "/panel/lista", llave, null); } }, new Luego() { @Override public void es(JSONObject j) { datos = j; pintar(); } }); }
    private JSONObject persona(String id) { JSONArray a = datos.optJSONArray("personas"); for (int i = 0; a != null && i < a.length(); i++) if (a.optJSONObject(i).optString("id").equals(id)) return a.optJSONObject(i); return null; }

    private void pintar() {
        if (datos == null || (abierta + datos).equals(antes)) return; antes = abierta + datos;
        l.removeAllViews();
        if (!abierta.isEmpty() && persona(abierta) != null) { detalle(persona(abierta)); return; }
        abierta = "";
        titulo("Familia");
        JSONArray a = datos.optJSONArray("personas"); int n = 0;
        for (int i = 0; a != null && i < a.length(); i++) n += a.optJSONObject(i).optInt("nuevos");
        Datos.p(this).edit().putInt("panel_nuevos", n).apply();
        l.addView(boton("＋ Invitar: generar código", new Runnable() { @Override public void run() { invitar(); } }), alto());
        if (a == null || a.length() == 0) l.addView(texto("Todavía nadie se registra. Invita a alguien y aparecerá aquí con su nombre y correo.", 17, SUAVE), alto());
        // Primero, quienes acaban de registrarse y esperan tu aprobación.
        boolean hayPend = false;
        for (int i = 0; a != null && i < a.length(); i++) if (!a.optJSONObject(i).optBoolean("aprobado", true)) hayPend = true;
        if (hayPend) {
            LinearLayout pe = tarjeta(l, "Quieren entrar");
            for (int i = 0; i < a.length(); i++) {
                final JSONObject p = a.optJSONObject(i); if (p.optBoolean("aprobado", true)) continue;
                final String id = p.optString("id");
                TextView t = texto(p.optString("nombre") + "\n" + p.optString("correo"), 17, TEXTO); t.setTextColor(AMBAR); pe.addView(t);
                LinearLayout fila = new LinearLayout(this);
                fila.addView(boton("Aprobar", new Runnable() { @Override public void run() { try { pide("/panel/persona/" + id + "/aprobar", new JSONObject().put("si", true), new Luego() { @Override public void es(JSONObject j) { aviso("Aprobado"); ver(); } }); } catch (Exception e) { /* no pasa */ } } }), new LinearLayout.LayoutParams(0, -2, 1));
                fila.addView(boton("Rechazar", new Runnable() { @Override public void run() { new AlertDialog.Builder(Panel.this).setTitle("¿Rechazar a " + p.optString("nombre") + "?").setMessage("Se borra su registro. Podrás invitarlo de nuevo con otro código.").setNegativeButton("No", null).setPositiveButton("Rechazar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { try { pide("/panel/persona/" + id + "/aprobar", new JSONObject().put("si", false), refresca); } catch (Exception e) { /* no pasa */ } } }).show(); } }), new LinearLayout.LayoutParams(0, -2, 1));
                pe.addView(fila, alto());
            }
        }
        for (int i = 0; a != null && i < a.length(); i++) {
            final JSONObject p = a.optJSONObject(i); if (!p.optBoolean("aprobado", true)) continue; int m = p.optInt("nuevos");
            Button b = boton((m > 0 ? "✉ " + m + "   " : "") + p.optString("nombre") + (p.optBoolean("activo") ? "" : "  (en pausa)") + "\n" + p.optString("correo"), new Runnable() { @Override public void run() { abierta = p.optString("id"); pintar(); rollo.scrollTo(0, 0); } });
            b.setMaxLines(4); if (m > 0) b.setTextColor(AMBAR); l.addView(b, alto());
        }
        JSONArray v = datos.optJSONArray("invitaciones");
        if (v != null && v.length() > 0) { LinearLayout t = tarjeta(l, "Invitaciones sin usar"); for (int i = 0; i < v.length(); i++) { final JSONObject x = v.optJSONObject(i); LinearLayout f = new LinearLayout(this); f.addView(boton((x.optString("para").isEmpty() ? "Sin nombre" : x.optString("para")) + ": ver código", new Runnable() { @Override public void run() { invitacion(x.optString("para"), x.optString("codigo")); } }), new LinearLayout.LayoutParams(0, -2, 2)); f.addView(boton("Quitar", new Runnable() { @Override public void run() { try { pide("/panel/cancelar", new JSONObject().put("codigo", x.optString("codigo")), refresca); } catch (Exception e) { /* no pasa */ } } }), new LinearLayout.LayoutParams(0, -2, 1)); t.addView(f, alto()); } }
        LinearLayout o = tarjeta(l, "Más");
        o.addView(boton("Usar el panel en otro teléfono mío", new Runnable() { @Override public void run() { pide("/panel/otro", null, new Luego() { @Override public void es(JSONObject j) { copiar("Código de dueño, dura una hora", j.optString("codigo")); } }); } }), alto());
        o.addView(boton("Conectar con Módulo maestro", new Runnable() { @Override public void run() { new AlertDialog.Builder(Panel.this).setTitle("Llave para Módulo maestro").setMessage("Con ella Módulo maestro ve la lista, activa funciones y contesta mensajes. No puede invitar ni borrar. Si ya tenías una, deja de servir.").setNegativeButton("Cancelar", null).setPositiveButton("Crear llave", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { pide("/panel/modulo", null, new Luego() { @Override public void es(JSONObject j) { copiar("Llave de Módulo maestro", j.optString("llave")); } }); } }).show(); } }), alto());
    }
    private final Luego refresca = new Luego() { @Override public void es(JSONObject j) { ver(); } };
    private void copiar(String t, final String k) { new AlertDialog.Builder(this).setTitle(t).setMessage(k + "\n\nNo la pegues en un chat.").setPositiveButton("Copiar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("", k)); aviso("Copiada"); } }).show(); }
    private void invitar() {
        final EditText e = campo("Nombre, por ejemplo: Sam"); e.setTextColor(0xFF111111);
        new AlertDialog.Builder(this).setTitle("¿Para quién es?").setView(e).setNegativeButton("Cancelar", null).setPositiveButton("Generar código", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { final String n = e.getText().toString().trim(); try { pide("/panel/invitar", new JSONObject().put("para", n), new Luego() { @Override public void es(JSONObject j) { invitacion(n, j.optString("codigo")); ver(); } }); } catch (Exception x) { /* no pasa */ } } }).show();
    }
    /** Muestra el código para que bajen la app y se enlacen, con opción de copiarlo o compartir todo (con la liga de descarga). */
    private void invitacion(final String n, final String c) {
        final String apk = "https://github.com/gamontiel7-droid/Alexia/raw/main/Alexia.apk";
        final String msg = (n.isEmpty() ? "Hola" : "Hola, " + n) + ". Te invito a usar Alexia, mi asistente de voz para Android.\n\n1) Baja la app aquí:\n" + apk + "\n\n2) Ábrela y mete tu código:\n" + c + "\n\n(O entra directo a este enlace, que hace las dos cosas y dura 7 días:\n" + Familia.CASA + "/i/" + c + ")";
        new AlertDialog.Builder(this).setTitle("Invitación" + (n.isEmpty() ? "" : " para " + n))
            .setMessage("Dale este código para que baje la app y se enlace:\n\n" + c + "\n\nO comparte el mensaje completo con la liga de descarga. Dura 7 días.")
            .setPositiveButton("Compartir todo", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { ir(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg), "Mandar invitación")); } })
            .setNeutralButton("Copiar código", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("codigo", c)); aviso("Código copiado: " + c); } })
            .setNegativeButton("Cerrar", null).show();
    }

    private void detalle(final JSONObject p) {
        final String id = p.optString("id"), base = "/panel/persona/" + id; final int m = p.optInt("nuevos");
        titulo(p.optString("nombre"));
        l.addView(texto(p.optString("correo") + "\nLa abrió: " + Apunte.fecha(p.optLong("vista")) + "  ·  versión " + p.optString("version") + "\nSe registró: " + Apunte.fecha(p.optLong("alta")), 16, SUAVE));
        Button b = boton(m > 0 ? "✉ " + m + " mensajes nuevos" : "Mensajes", new Runnable() { @Override public void run() { ir(new Intent(Panel.this, Pedir.class).putExtra("persona", id).putExtra("nombre", p.optString("nombre"))); } }); if (m > 0) b.setTextColor(AMBAR); l.addView(b, alto());
        LinearLayout f = tarjeta(l, "Funciones"); f.addView(texto("Activa solo lo que ocupe. Le llega la próxima vez que abra Alexia, o en menos de media hora.", 16, SUAVE));
        String tiene = p.optJSONArray("funciones") == null ? "" : p.optJSONArray("funciones").toString();
        for (final String[] x : Funciones.TODAS) {
            final Switch s = new Switch(this); s.setText(x[1] + "\n" + x[2]); s.setTextSize(17); s.setTextColor(TEXTO); s.setPadding(0, dp(8), 0, dp(8)); s.setMinHeight(dp(60)); s.setChecked(tiene.contains("\"" + x[0] + "\""));
            s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { @Override public void onCheckedChanged(CompoundButton q, final boolean v) { try { pide(base + "/funcion", new JSONObject().put("funcion", x[0]).put("si", v), new Luego() { @Override public void es(JSONObject j) { try { p.put("funciones", j.getJSONArray("funciones")); antes = abierta + datos; } catch (Exception e) { /* se ve en la siguiente vuelta */ } } }); } catch (Exception e) { /* no pasa */ } } });
            f.addView(s, new LinearLayout.LayoutParams(-1, -2));
        }
        final boolean ac = p.optBoolean("activo");
        l.addView(boton(ac ? "Poner en pausa" : "Quitar la pausa", new Runnable() { @Override public void run() { try { pide(base + "/activo", new JSONObject().put("si", !ac), refresca); } catch (Exception e) { /* no pasa */ } } }), alto());
        l.addView(boton("Borrar su registro", new Runnable() { @Override public void run() { new AlertDialog.Builder(Panel.this).setTitle("¿Borrar a " + p.optString("nombre") + "?").setMessage("Se borran su registro y sus mensajes. Para volver necesitará otra invitación.").setNegativeButton("No", null).setPositiveButton("Borrar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { pide(base + "/borrar", null, new Luego() { @Override public void es(JSONObject j) { abierta = ""; ver(); } }); } }).show(); } }), alto());
        l.addView(boton("Regresar a la lista", new Runnable() { @Override public void run() { onBackPressed(); } }), alto());
    }
}
