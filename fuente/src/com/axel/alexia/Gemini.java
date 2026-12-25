package com.axel.alexia;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** Platica del DJ. Solo se usa si Axel guarda su propia llave en la app. */
final class Gemini {
    static final class Respuesta {
        String decir = "", accion = "nada", valor = "", error = null;
        final List<String> canciones = new ArrayList<String>();
        boolean esperar = false;
    }
    private static final String BASE = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final String[] MODELOS = {"gemini-flash-lite-latest", "gemini-flash-latest"};
    private static final String REGLAS =
        "Eres un DJ y asistente de voz dentro del auto de Axel, en la Ciudad de Mexico. Hablas espanol de Mexico, alegre y natural, "
        + "en una o dos frases cortas porque se lee en voz alta mientras maneja. Conoces musica: propones canciones reales, explicas en breve por que y las pones. "
        + "Si no estas seguro de un dato, no lo digas. Nunca digas la palabra Alexa. No hables de Uber ni inDrive. "
        + "Contesta SOLO un JSON con: decir (texto), accion (una de: poner, siguiente, pausa, seguir, nada), "
        + "valor (para poner: artista o genero en pocas palabras), "
        + "canciones (para poner: bloque de 8 canciones reales y conocidas del estilo pedido, cada una como \"Titulo - Artista\", variadas y sin repetir las anteriores; "
        + "en modo remix son 10, sin platicar entre ellas, ordenadas para mezclarse como en una fiesta: ritmo y energia parecidos entre una y la siguiente, subiendo poco a poco; "
        + "si pidio una cancion exacta, esa va primero y las demas son parecidas), esperar (true solo si haces una pregunta y necesitas su respuesta). "
        + "Si el contexto dice que le gusta o que no poner, respetalo y usalo para elegir. Si pide musica o que cambies, usa accion poner con algo distinto a lo ya puesto.";
    private final List<JSONObject> historia = new ArrayList<JSONObject>();

    void olvidar() { synchronized (historia) { historia.clear(); } }

    Respuesta preguntar(String llave, String texto, String contexto) {
        Respuesta r = new Respuesta();
        try {
            JSONObject u = turno("user", (contexto.isEmpty() ? "" : "[Contexto: " + contexto + "] ") + texto);
            JSONArray cont = new JSONArray();
            synchronized (historia) { for (JSONObject h : historia) cont.put(h); }
            cont.put(u);
            JSONObject cuerpo = new JSONObject()
                .put("system_instruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", REGLAS))))
                .put("contents", cont)
                .put("generationConfig", new JSONObject().put("responseMimeType", "application/json"));
            String salida = null;
            for (int v = 0; v < MODELOS.length * 2; v++) {
                String m = MODELOS[v / 2];
                // Primero pide pensar poco para contestar rapido; si el modelo no acepta ese ajuste, va sin el.
                JSONObject g = cuerpo.getJSONObject("generationConfig");
                if (v % 2 == 0) g.put("thinkingConfig", new JSONObject().put("thinkingLevel", "low")); else g.remove("thinkingConfig");
                HttpURLConnection c = (HttpURLConnection) new URL(BASE + m + ":generateContent").openConnection();
                try {
                    c.setRequestMethod("POST");
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(15000);
                    c.setDoOutput(true);
                    c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    c.setRequestProperty("x-goog-api-key", llave);
                    c.getOutputStream().write(cuerpo.toString().getBytes("UTF-8"));
                    int cod = c.getResponseCode();
                    if (cod == 200) { salida = todo(c.getInputStream()); break; }
                    InputStream er = c.getErrorStream();
                    String x = er == null ? "" : todo(er);
                    if (cod == 401 || cod == 403 || x.contains("API_KEY_INVALID") || x.contains("API key")) { r.error = "Gemini no aceptó la llave. Revísala en DJ que platica."; break; }
                    if (cod == 400 && v % 2 == 0) { r.error = "Gemini no entendió la pregunta."; continue; }
                    r.error = cod == 429 ? "Se acabaron las preguntas gratis de Gemini por ahora. Intenta en un rato." : "Gemini no contestó. Código " + cod + ".";
                    v |= 1; // al otro modelo
                } catch (java.net.UnknownHostException e) { r.error = "No hay internet para el DJ."; break; }
                catch (java.net.SocketTimeoutException e) { r.error = "Gemini tardó demasiado en contestar."; v |= 1;
                } finally { c.disconnect(); }
            }
            if (salida == null) return r;
            r.error = null;
            JSONArray partes = new JSONObject(salida).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < partes.length(); i++) if (!partes.getJSONObject(i).optBoolean("thought")) sb.append(partes.getJSONObject(i).optString("text"));
            String t = sb.toString().trim();
            int a = t.indexOf('{'), b = t.lastIndexOf('}');
            if (a < 0 || b < a) { r.decir = corto(t); return r; }
            JSONObject j = new JSONObject(t.substring(a, b + 1));
            r.decir = corto(j.optString("decir"));
            r.accion = j.optString("accion", "nada");
            r.valor = corto(j.optString("valor"));
            r.esperar = j.optBoolean("esperar");
            JSONArray cs = j.optJSONArray("canciones");
            if (cs != null) for (int i = 0; i < cs.length() && i < 10; i++) {
                String s = cs.optString(i).trim();
                if (s.length() > 2 && s.length() < 150) r.canciones.add(s);
            }
            synchronized (historia) {
                historia.add(u);
                historia.add(turno("model", j.toString()));
                while (historia.size() > 16) { historia.remove(0); historia.remove(0); }
            }
        } catch (Exception e) {
            r.error = "El DJ falló al contestar (" + e.getClass().getSimpleName() + ").";
        }
        return r;
    }

    private static String corto(String s) { return s.length() > 500 ? s.substring(0, 500) : s; }
    private static JSONObject turno(String rol, String t) throws Exception {
        return new JSONObject().put("role", rol).put("parts", new JSONArray().put(new JSONObject().put("text", t)));
    }
    private static String todo(InputStream in) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] x = new byte[8192];
        int n;
        while ((n = in.read(x)) > 0) b.write(x, 0, n);
        in.close();
        return b.toString("UTF-8");
    }
}
