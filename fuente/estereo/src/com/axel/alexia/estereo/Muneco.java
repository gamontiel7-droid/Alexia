package com.axel.alexia.estereo;

import org.json.JSONArray;
import org.json.JSONObject;

/** El personaje que puede ir en lugar del circulo: escucha y toma nota, trabaja en su laptop, habla, canta y baila segun la musica. Mide 200 de alto, con el centro en 0,0. */
final class Muneco {
    static final int ESPERA = 0, OYENDO = 1, PENSANDO = 2, HABLANDO = 3, DORMIDO = 4;
    // Postura: posicion, inclinacion, cabeza, brazos (0 abajo, 90 a un lado, 180 arriba), pies, estirado, boca, ojos, vuelta
    private static final int X = 0, Y = 1, G = 2, CG = 3, CY = 4, AI = 5, BI = 6, AD = 7, BD = 8, PIX = 9, PIY = 10, PDX = 11, PDY = 12, SX = 13, SY = 14, BOCA = 15, OJO = 16, VU = 17, MX = 18, MY = 19, N = 20;
    private final float[] p = new float[N], q = new float[N];
    final String forma, ojos, boca, espalda;
    private final String suLentes, suCabeza, suCuello, suMano;
    private String lentes, cabeza, cuello, mano, ropa = "", ropaAntes = "";
    /** Sin animacion: solo respira, toma nota, busca en su laptop y mueve la boca al hablar. */
    boolean sereno = false;
    private float cambio = -9, golpe = -9;
    private final int c1, c2, c3;
    private final JSONArray extras;
    private final boolean entero, gomi, persona, dibujo, comic, tortuga, marina, retrato;
    /** La foto del modo retrato (un android.graphics.Bitmap, como Object para no atar este archivo a Android). null = sin foto, dibuja un círculo. */
    static Object retratoImg;
    // La persona: sus rasgos salen de la foto o de como la describan.
    private final String cabello, cara, cejas, nariz, barba, vestido; private final int tez, cpelo; private final boolean bigote, aretes, pecas, suCara;
    /** El dibujo hecho a mano: {color, grosor, relleno} y sus puntos. */
    private float[][] trazos = new float[0][]; private int[] tzColor = new int[0]; private float[] tzGrueso = new float[0]; private boolean[] tzLleno = new boolean[0];
    private Tinta tinta;
    private float antes = -1, latido = 0, fase = 0;
    private Lienzo g;
    private float t;
    private int modo;
    private String baile = "";
    private float w, hombroY, caderaY, caraY, caraR, manoIX, manoIY, manoDX, manoDY;

    Muneco(JSONObject j) {
        forma = j.optString("forma", "gomi"); ojos = j.optString("ojos"); lentes = suLentes = j.optString("lentes"); boca = j.optString("boca"); cabeza = suCabeza = j.optString("cabeza"); cuello = suCuello = j.optString("cuello"); mano = suMano = j.optString("mano"); espalda = j.optString("espalda");
        tortuga = forma.equals("tortuga"); marina = tortuga && !j.optString("medio").equals("tierra");
        c1 = tortuga ? (marina ? 0xFF2E9E6E : 0xFF7A9A3A) : tinta(j.optString("c1"), 0xFFFF4FA3);
        c2 = tortuga ? (marina ? 0xFF8FE0C0 : 0xFFBFD98A) : tinta(j.optString("c2"), 0xFF38E1D6);
        c3 = tortuga ? 0xFFF2CE6B : tinta(j.optString("c3"), 0xFFFFE45C);
        extras = j.optJSONArray("extras");
        gomi = forma.equals("gomi"); persona = forma.equals("persona"); dibujo = forma.equals("dibujo"); retrato = forma.equals("retrato"); comic = j.optString("estilo").equals("caricatura");
        cabello = j.optString("cabello", "corto"); cara = j.optString("cara", "ovalada"); cejas = j.optString("cejas"); nariz = j.optString("nariz", "chica"); barba = j.optString("barba"); vestido = j.optString("ropa", "playera");
        tez = tinta(j.optString("piel"), 0xFFE3AE86); cpelo = tinta(j.optString("cpelo"), 0xFF2B1D17); bigote = j.optBoolean("bigote"); aretes = j.optBoolean("aretes"); pecas = j.optBoolean("pecas"); suCara = j.optBoolean("con_cara");
        JSONArray tz = dibujo ? j.optJSONArray("trazos") : null;
        if (tz != null) {
            int n = tz.length(); trazos = new float[n][]; tzColor = new int[n]; tzGrueso = new float[n]; tzLleno = new boolean[n];
            for (int i = 0; i < n; i++) { JSONObject o = tz.optJSONObject(i); JSONArray q = o == null ? null : o.optJSONArray("p"); int m = q == null ? 0 : q.length() / 2 * 2; float[] v = new float[Math.max(4, m)]; for (int k = 0; k < m; k++) v[k] = (float) q.optDouble(k, 0); if (m == 2) { v[2] = v[0] + .1f; v[3] = v[1]; } trazos[i] = v; tzColor[i] = o == null ? 0 : tinta(o.optString("c"), 0xFF14101F); tzGrueso[i] = o == null ? 1 : (float) o.optDouble("g", 3); tzLleno[i] = o != null && o.optInt("r") == 1; }
        }
        entero = !forma.matches("robot|gato|perro|conejo|oso|ajolote|buho|persona|tortuga");
        w = gomi ? 50 : persona ? 27 : dibujo ? 46 : forma.equals("radio") || forma.equals("casete") ? 62 : forma.equals("cactus") || forma.equals("gota") || forma.equals("fantasma") ? 38 : forma.equals("clip") ? 26 : forma.equals("gel") ? 46 : forma.equals("retrato") ? 54 : entero ? 48 : 30;
        hombroY = gomi ? 24 : entero ? 12 : 14; caderaY = gomi ? 66 : entero ? 56 : 58;
        caraY = gomi ? 8 : entero ? -8 : -48; caraR = entero ? 40 : 46;
        quieto(p, 0);
    }
    static int tinta(String s, int si) { try { return s.matches("#[0-9A-Fa-f]{6}") ? 0xFF000000 | Integer.parseInt(s.substring(1), 16) : si; } catch (RuntimeException e) { return si; } }

    /** Pasos por minuto de cada baile. */
    static float ritmo(String b) { return b.equals("balada") ? 66 : b.equals("salsa") ? 184 : b.equals("cumbia") ? 98 : b.equals("reggaeton") ? 94 : b.equals("rock") ? 132 : b.equals("electronica") ? 126 : b.equals("banda") ? 124 : b.equals("hiphop") ? 92 : b.equals("bachata") ? 126 : b.equals("jazz") ? 104 : b.equals("remix") ? 128 : 116; }

    /** Su pareja de baile: llega bailando despues de un rato, dan vueltas juntos y se va. */
    private Muneco par; private int rol = 0; private float junto = 0, desde = 0;
    private static final String DE_DOS = "salsa|cumbia|banda|bachata|balada|jazz";
    private Muneco pareja() {
        try {
            JSONObject j = new JSONObject().put("forma", forma).put("ojos", ojos.equals("pestanas") ? "grandes" : "pestanas");
            j.put("c1", gomi ? "#FFB03A" : hex(c2)).put("c2", gomi ? "#FF6FB1" : hex(c1)).put("c3", gomi ? "#B06BFF" : hex(mezcla(c3, 0xFFFFFFFF, .25f)));
            if (comic) j.put("estilo", "caricatura");
            if (persona) j.put("ojos", "pestanas").put("piel", hex(mezcla(tez, 0xFFFFE0C8, .15f))).put("cpelo", cabello.matches("largo|ondulado|coleta|chongo|trenzas") ? "#2B1D17" : "#7A3F22").put("cabello", cabello.matches("largo|ondulado") ? "coleta" : "ondulado").put("aretes", true).put("ropa", "playera");
            else if (dibujo) j.put("forma", "bola");
            Muneco m = new Muneco(j); m.rol = 1; return m;
        } catch (org.json.JSONException e) { return null; }
    }
    private static String hex(int c) { String h = Integer.toHexString(c & 0xFFFFFF); return "#" + "000000".substring(h.length()) + h; }

    /** t en segundos. */
    void dibujar(Lienzo l, float ahora, int m, String b, float parte) {
        float d = antes < 0 ? 1 : Math.max(0, Math.min(.1f, ahora - antes));
        boolean baila = m == ESPERA && b != null && !b.isEmpty() && !b.matches("laptop|" + ESCENAS);
        if (!baila) desde = 0; else desde += d * ritmo(b) / 60f;
        float c = desde % 96;
        boolean ven = baila && c > 6 && c < 80;
        junto += ((ven ? 1 : 0) - junto) * Math.min(1, d * 3.2f);
        if (ven && par == null) par = pareja();
        if (junto < .02f && !ven) par = null;
        rol = par != null && junto > .5f ? -1 : 0;
        float k = par == null ? 0 : junto, e = 1 - .25f * k;
        if (comic) { if (tinta == null) tinta = new Tinta(); tinta.de(l, sereno ? 0 : ahora); l = tinta; }
        l.guarda();
        l.escala(parte * e, parte * e);
        l.mueve(-64 * k, 103 / e - 103);
        if (comic && !sereno) garabatos(l, ahora);
        uno(l, ahora, m, b);
        l.regresa();
        if (par == null || k < .02f) return;
        l.guarda();
        l.escala(parte * e, parte * e);
        l.mueve(64 + 190 * (1 - k), 103 / e - 103);
        par.latido = latido;
        par.uno(l, ahora, m, b);
        l.regresa();
    }
    /** Rayones de colores alrededor, como pintados encima de la pelicula: cambian cada medio segundo. */
    private void garabatos(Lienzo l, float ahora) {
        int v = (int) (ahora * 1.8f); int[] co = {c3, c2, 0xFFFFFFFF, 0xFFFF4F7B, 0xFF5CFFE0};
        float[][] d = {{-84, -52}, {86, -40}, {-86, 22}, {88, 34}, {-58, -96}, {62, -98}};
        for (int i = 0; i < 4; i++) {
            int k = (v + i * 7) * 31 % 97; float[] c = d[(v + i * 2 + i / 3) % 6]; float x = c[0] + k % 9 - 4, y = c[1] + k % 7 - 3, s = 7 + k % 4; l.color(co[(v + i) % 5]);
            switch ((v + i * 3) % 6) {
                case 0: l.linea(new float[]{x - s * .3f, y - s * 1.3f, x - s * .7f, y, x + s * .3f, y - s * .1f, x - s * .2f, y + s * 1.3f}, 3.2f); break;
                case 1: { float[] q = new float[20]; for (int n = 0; n < 10; n++) { double a = n * .6283 - 1.57; float r = n % 2 == 0 ? s * 1.3f : s * .55f; q[n * 2] = x + r * cos(a); q[n * 2 + 1] = y + r * sen(a); } l.figura(q, false, 2.6f); break; }
                case 2: { float[] q = new float[36]; for (int n = 0; n < 18; n++) { double a = n * .75; float r = s * 1.3f * n / 17; q[n * 2] = x + r * cos(a); q[n * 2 + 1] = y + r * sen(a); } l.linea(q, 2.6f); break; }
                case 3: l.figura(new float[]{x, y + s, x - s * 1.4f, y - s * .3f, x - s * .8f, y - s * 1.3f, x, y - s * .5f, x + s * .8f, y - s * 1.3f, x + s * 1.4f, y - s * .3f}, true, 2.8f); break;
                case 4: for (int n = -1; n <= 1; n++) l.linea(new float[]{x + n * 6, y - s, x + n * 9, y + s * .8f}, 3); break;
                default: l.linea(new float[]{x - s, y - s * .6f, x - s * .4f, y + s * .6f, x + s * .2f, y - s * .6f, x + s * .8f, y + s * .6f, x + s * 1.4f, y - s * .6f}, 3);
            }
        }
    }
    private void uno(Lienzo l, float ahora, int m, String b) {
        g = l; t = ahora; modo = m; baile = b == null ? "" : b;
        float d = antes < 0 ? 1 : Math.max(0, Math.min(.1f, ahora - antes));
        antes = ahora;
        boolean laptop = m == PENSANDO || m == ESPERA && baile.equals("laptop"), esc = baile.equals("traduce") && m != PENSANDO && m != DORMIDO || m == ESPERA && baile.matches(ESCENAS) || m == HABLANDO && baile.matches("dj|remix"), baila = m == ESPERA && !baile.isEmpty() && !laptop && !esc;
        if (rol < 1) latido += d * ritmo(baile) / 60f;
        vestir(baila ? baile : "");
        if (esc) { if (baile.matches("maneja|panico")) lentes = "sol"; else if (baile.equals("lee")) lentes = "vista"; else { cabeza = "audifonos"; if (!baile.equals("traduce")) lentes = "sol"; } } // al conducir: lentes negros
        quieto(q, t);
        if (esc) escena(); else if (m == DORMIDO) dormir(); else if (m == OYENDO) nota(); else if (laptop) teclear(); else if (m == HABLANDO) hablar(); else if (baila) { bailar(); if (rol != 0) dueto(); } else gracias();
        if (tortuga && !baila && m != DORMIDO && m != HABLANDO) tortugaMueve();
        float dg = t - golpe;
        if (dg >= 0 && dg < .9f) dolido(dg);
        float s = dg >= 0 && dg < .3f ? .75f : d >= 1 ? 1 : Math.min(1, d * (baila ? 16 : 9));
        for (int i = 0; i < N; i++) p[i] += (q[i] - p[i]) * s;
        g.guarda();
        if (tortuga) tortugaFondo();
        sombra();
        g.mueve(p[X], p[Y]);
        g.guarda();
        g.mueve(0, 70); g.gira(p[G]); g.escala(p[SX] * p[VU], p[SY]); g.mueve(0, -70);
        atras();
        if (esc && baile.equals("traduce")) { g.color(0xFF7A4A26); g.linea(new float[]{-17, 74, -24, 96 - p[Y]}, 6); g.linea(new float[]{17, 74, 24, 96 - p[Y]}, 6); g.color(0xFFB9793F); g.caja(-36, 64, 36, 76, 6, 0); }
        if (!dibujo) piernas(); // un dibujo cobra vida tal cual, sin piernas ni brazos añadidos
        if (entero) { g.guarda(); cuerpoEntero(); g.regresa(); } else { torso(); g.guarda(); g.mueve(0, p[CY] - 6); g.gira(p[CG]); g.mueve(0, 6); testa(); cara(); sombrero(); extras("cabeza"); g.regresa(); }
        if (entero && !dibujo && !retrato) { g.guarda(); g.mueve(0, p[CY]); cara(); sombrero(); extras("cabeza"); g.regresa(); }
        extras("cuerpo");
        if (!dibujo) ropa();
        pescuezo();
        if (!dibujo) { if (esc) mueble(); else if (laptop) compu(); else if (m == OYENDO) libreta(); }
        if (!dibujo) { brazo(-1); brazo(1); }
        if (!dibujo && m != OYENDO && !laptop && !esc) enMano();
        if (!dibujo && esc && m == HABLANDO && !baile.equals("traduce")) { String su = mano; mano = "microfono"; enMano(); mano = su; }
        g.regresa();
        if (dg >= 0 && dg < .8f) estrellas(dg); else if (t - cambio < .7f && rol < 1) nubecita(t - cambio); else if (esc) { if (baile.equals("traduce")) globos(); else if (!baile.matches("maneja|lee|panico")) notas(); } else if (baila) { if (rol < 1) notas(); } else if (m == DORMIDO) zetas(); else if (laptop) ideas();
        g.regresa();
    }

    /** Las figuras de a dos. El (rol -1) va a la izquierda y ella (rol 1) a la derecha. */
    private void dueto() {
        float b = latido, u = b % 8 / 8, s = sen(b * 3.1416f), r = Math.abs(s), e = sen(u * 3.1416f), z = Math.min(1, Math.min(u, 1 - u) * 5);
        int f = (int) (b / 8) % 6; boolean el = rol < 0;
        int A = el ? AD : AI, A2 = el ? BD : BI, O = el ? AI : AD, O2 = el ? BI : BD; // la mano de en medio y la de afuera
        q[MX] = -rol * .8f; q[OJO] = 1;
        if (!baile.matches(DE_DOS)) { // en espejo, y a ratos chocan las manos
            if (!el) { q[X] = -q[X]; q[G] = -q[G]; q[CG] = -q[CG]; }
            if (f % 3 == 2 && mano.isEmpty()) { q[A] = 100; q[A2] = 100 + 60 * r; q[Y] -= 8 * r; q[BOCA] = .7f; }
            return;
        }
        if (!el) { q[X] = -q[X]; q[G] = -q[G]; q[CG] = -q[CG]; }
        q[VU] = 1; q[A] = 84 + 8 * s; q[A2] = 92 - 8 * s; q[O] = 62 + 10 * s; q[O2] = el ? 118 + 16 * s : 30 + 16 * s; q[BOCA] = .45f;
        if (f == 1 || f == 4 && el) { // la vuelta, tomados de la mano por arriba
            boolean gira = f == 4 || !el;
            if (gira) { q[VU] = cos(u * 25.133f); q[O] = 40 + 60 * z; q[O2] = 60 + 40 * z; q[A] = 84 + 66 * z; q[A2] = 92 + 78 * z; q[Y] = -6 * r; q[BOCA] = .75f; } else { q[A] = 84 + 56 * z; q[A2] = 92 + 70 * z; q[CG] = 6 * s; }
        } else if (f == 4) { q[AI] = q[AD] = 60 + 30 * r; q[BI] = q[BD] = 150; q[BOCA] = .8f; } // ella le aplaude
        else if (f == 5 && u < .55f && el) { q[CG] = 15 * sen(b * 5); q[G] = 7 * sen(b * 3.3f); q[OJO] = .05f; q[AI] = q[AD] = 74 + 20 * s; q[BI] = q[BD] = 100; q[BOCA] = .3f; } // y queda mareado
        else if (f == 5 && u < .55f) { q[Y] = -5 * r; q[BOCA] = 1; q[OJO] = .05f; q[AI] = 40; q[BI] = -60; } // ella se carcajea
        else if (f == 3 || f == 0 && baile.equals("banda")) { // la caida: ella se echa para atras y el la detiene
            float k = Math.min(1, e * 1.7f) * (baile.equals("banda") ? 1 : .72f);
            if (el) { q[X] = 2 * k; q[G] = 12 * k; q[CG] = 9 * k; q[PIX] = -14 * k; q[A] = 84 - 14 * k; q[A2] = 92 - 22 * k; q[O] = 70 + 80 * k; q[O2] = 110 + 60 * k; q[BOCA] = .3f + .4f * k; }
            else { q[X] = -20 * k; q[G] = 38 * k + 2 * s * k; q[Y] = 5 * k; q[CG] = 12 * k; q[O] = 62 + 90 * k; q[O2] = 60 + 110 * k; q[PIX] = -26 * k; q[PIY] = -34 * k; q[BOCA] = .4f + .5f * k; q[OJO] = k > .5f ? .05f : 1; }
        } else if (f == 2) { // la cargada
            float k = u > .25f && u < .75f ? sen((u - .25f) * 6.2832f) : 0;
            if (el) { q[X] = 26 * z; q[SY] = 1 - .1f * k; q[SX] = 1 + .07f * k; q[A] = 84 + 40 * k; q[A2] = 92 + 70 * k; q[O] = 60 + 60 * k; q[O2] = 110 + 50 * k; q[CG] = 5 * sen(b * 14) * k; q[MY] = -.8f * k; q[BOCA] = .3f + .3f * k; }
            else { q[X] = -14 * z; q[Y] = -44 * k; q[O] = 60 + 90 * k; q[O2] = 90 + 80 * k; q[PIX] = -16 * k; q[PIY] = -20 * k; q[PDX] = 18 * k; q[PDY] = -30 * k; q[BOCA] = .4f + .6f * k; }
        }
    }
    /** La falda de ella: se abre cuando gira. */
    private void falda() {
        float a = gomi ? 50 : entero ? w : 31, y = gomi ? 44 : 42, z = 82, v = 1.12f + .34f * (1 - Math.abs(p[VU])) + .1f * Math.abs(sen(latido * 3.1416f)), o = 7 * sen(latido * 3.1416f);
        int c = ropa.equals("banda") ? 0xFF2F6FE0 : ropa.equals("cumbia") ? 0xFFFFFFFF : ropa.equals("salsa") ? 0xFFE5233F : ropa.equals("bachata") ? 0xFF8A2BE0 : 0xFFFF4FA3, d = ropa.equals("cumbia") ? 0xFFE5383B : 0xFFFFD23F;
        float[] q = new float[24]; q[0] = -a * .82f; q[1] = y; q[2] = a * .82f; q[3] = y; for (int i = 0; i < 10; i++) { q[4 + i * 2] = a * v * (1 - i / 4.5f) + o; q[5 + i * 2] = z + (i % 2 == 0 ? 5 : -3) - 4 * Math.abs(1 - i / 4.5f); }
        g.color(c); g.figura(q, false, 0); float[] h = new float[20]; System.arraycopy(q, 4, h, 0, 20); g.color(d); g.linea(h, 5); g.color(mezcla(c, 0xFF101428, .25f)); g.linea(new float[]{-a * .8f, y, 0, y + 3, a * .8f, y}, 5);
    }

    /** Lo tocaron: se hace para atras como si recibiera el golpe, rebota y sigue escuchando. No dice nada. */
    void golpe(float ahora) { golpe = ahora; }
    private void dolido(float a) {
        float k = (float) Math.exp(-4.2f * a), c = cos(a * 13);
        q[SX] = (1 - .2f * k * c) * (a < .12f ? 1.12f : 1); q[SY] = 1 - .2f * k * c; q[Y] = -13 * k * c; q[G] = -15 * k * c; q[CG] = 10 * k * sen(a * 15); q[X] = -8 * k * c;
        q[AI] = q[AD] = 60 + 75 * k; q[BI] = q[BD] = 110 + 50 * k; q[PIX] = -9 * k; q[PDX] = 9 * k; q[BOCA] = .1f + .7f * k; q[OJO] = a < .3f ? .05f : 1.2f;
    }
    private void estrellas(float a) {
        float y = (entero ? -62 : -92) + p[Y], k = Math.min(1, (.8f - a) * 4);
        for (int i = 0; i < 4; i++) { double z = a * 5 + i * 1.5708; float x = 46 * cos(z), v = y + 11 * sen(z), r = 5 + 2.5f * sen(z); estrella(x, v, r, alfa(i % 2 == 0 ? 0xFFFFE45C : 0xFFFFFFFF, k)); }
    }
    private void estrella(float x, float y, float r, int c) { float[] q = new float[20]; for (int i = 0; i < 10; i++) { double a = i * .6283185 - 1.5708; float z = i % 2 == 0 ? r * 1.35f : r * .6f; q[i * 2] = x + z * cos(a); q[i * 2 + 1] = y + z * sen(a); } g.color(c); g.figura(q, false, 0); }
    /** Se cambia de ropa detras de una nubecita. */
    private void nubecita(float a) { float k = a / .7f; for (int i = 0; i < 12; i++) { double z = i * .5236; float r = 30 + 60 * k; g.color(alfa(i % 3 == 0 ? c3 : i % 3 == 1 ? 0xFFFFFFFF : c2, .8f * (1 - k))); g.ovalo(p[X] + r * cos(z), 10 + r * sen(z), 15 * (1 - k * .6f), 15 * (1 - k * .6f), 0); } }

    // ---------- Escenas: acompaña lo que Alexia esta haciendo ----------
    static final String ESCENAS = "dj|remix|traduce|maneja|lee|panico";
    private void escena() {
        float b = latido, s = sen(b * 3.1416f), r = Math.abs(s);
        if (baile.equals("maneja")) { // va manejando, gira el volante y a ratos saluda
            float v = sen(t * .9f) + .4f * sen(t * 2.3f); boolean hola = t % 9 > 7.4f;
            q[Y] = 1.4f * sen(t * 11) + 1.5f * sen(t * 3.1f); q[G] = 4 * v; q[CG] = -3 * v; q[MX] = hola ? 0 : v * .7f; q[MY] = -.05f; q[AI] = 34 + 9 * v; q[BI] = -52 + 9 * v; q[AD] = 34 - 9 * v; q[BD] = -52 - 9 * v; q[BOCA] = hola ? .5f : .05f;
            if (hola) { q[AD] = 92; q[BD] = 160 + 24 * sen(t * 11); }
        } else if (baile.equals("panico")) { // va rapidisimo: se agarra fuerte del volante, echado para atras como si el aire se lo llevara
            float tn = sen(t * 20);
            q[G] = -14 + 2.2f * tn; q[Y] = -3 + 1.2f * Math.abs(sen(t * 16)); q[CG] = -5; q[X] = 1.2f * sen(t * 13); // echado para atras y tenso
            q[AI] = 46 + 3 * tn; q[BI] = -68; q[AD] = 46 - 3 * tn; q[BD] = 68; // las dos manos agarradas fuerte del volante
            q[BOCA] = 1; q[OJO] = 1.35f; // boca abierta, ojos pelados
        } else if (baile.equals("lee")) { // sentado leyendo, con los dos brazos sosteniendo el libro
            q[Y] = 6; q[PIX] = -7; q[PDX] = 7; q[PIY] = -1; q[PDY] = -1; q[CG] = 2 + 1.5f * sen(t * .7f); q[G] = 6;
            q[OJO] = t % 3.6f < .12f ? .05f : 1; q[MY] = .5f; q[BOCA] = .04f; // mira el libro (pupila abajo)
            q[AI] = 58; q[BI] = 80; q[AD] = 58; q[BD] = -80; // sostiene el libro
        } else if (baile.equals("traduce")) { // sentado, con audifonos y muy atento; cuando traduce, habla con las manos
            q[Y] = 6; q[PIX] = -7; q[PDX] = 7; q[PIY] = -2 + 3 * sen(t * 4); q[PDY] = -2;
            if (modo == HABLANDO) { hablar(); q[Y] = 6; q[MX] = .6f * sen(t * 1.3f); }
            else { boolean izq = t % 5 < 2.5f; q[CG] = izq ? -11 : 11; q[MX] = izq ? -.9f : .9f; q[CY] = 1.5f * Math.abs(sen(t * 3)); q[AI] = izq ? 104 : 26; q[BI] = izq ? 208 : -40; q[AD] = izq ? 26 : 104; q[BD] = izq ? -40 : 208; q[OJO] = t % 3.3f < .12f ? .05f : 1.18f; }
        } else { // DJ: una mano en el audifono, la otra raya el disco; en remix las dos al aire
            boolean aire = (int) (b / 8) % 6 == 5; int v = (int) (b / 8) % 2;
            q[Y] = -4 * r; q[CG] = 8 * s; q[CY] = 5 * r; q[X] = 5 * sen(b * 1.57f); q[BOCA] = aire ? .9f : .3f;
            float ra = 13 * sen(b * 12.566f) * ((int) b % 4 > 1 ? 1 : .2f);
            q[AI] = 38; q[BI] = -14 + ra; q[AD] = 38; q[BD] = -14 - ra;
            if (v == 0) { q[AD] = 104; q[BD] = 208; } else { q[AI] = 104; q[BI] = 208; }
            if (modo == HABLANDO) { q[BOCA] = .25f + .75f * Math.abs(sen(t * 9) * sen(t * 5.3f + 1)); q[AI] = 38; q[BI] = -14 + ra; q[AD] = 38; q[BD] = 192; } // al microfono
            else if (aire) { q[AI] = q[AD] = 132 + 14 * s; q[BI] = q[BD] = 172 + 12 * s; q[Y] = -14 * r; }
        }
    }
    /** Lo que va enfrente de el: la mesa de mezclas o el coche. */
    private void mueble() {
        if (baile.equals("traduce")) return;
        g.guarda(); g.mueve(-p[X], -p[Y]);
        if (baile.equals("lee")) { // un libro abierto en las manos y una taza de cafe humeante a un lado
            g.color(0xFFE8ECF5); g.figura(new float[]{-34, 34, 0, 28, 34, 34, 34, 70, 0, 64, -34, 70}, false, 0);
            g.color(0xFFC9D3E8); g.linea(new float[]{0, 28, 0, 64}, 3);
            g.color(0xFF8CA0C8); for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 4; i++) g.linea(new float[]{k * 7, 40 + i * 6, k * 28, 40 + i * 6}, 1.6f);
            float tx = 54, ty = 70; // la taza
            g.color(0xFFFFFFFF); g.caja(tx - 13, ty - 12, tx + 13, ty + 10, 3, 0); g.color(0xFF6B4A2E); g.ovalo(tx, ty - 10, 10, 3.5f, 0);
            g.color(0xFFFFFFFF); g.arco(tx + 13, ty - 2, 7, 7, 300, 300, 3.4f);
            g.color(alfa(0xFFFFFFFF, .5f)); for (int i = 0; i < 3; i++) { float u = (t * .7f + i * .33f) % 1; g.linea(new float[]{tx - 5 + 4 * sen(t * 3 + i), ty - 14 - 18 * u, tx - 5 + 5 * sen(t * 3 + i + 1), ty - 16 - 26 * u}, 2.2f * (1 - u)); }
        } else if (baile.equals("maneja") || baile.equals("panico")) {
            float y = 1.4f * sen(t * 12);
            for (int i = 0; i < 4; i++) { float u = (t * 1.4f + i * .25f) % 1; g.color(alfa(0xFFFFFFFF, .5f * u)); for (int k = -1; k <= 1; k += 2) g.linea(new float[]{k * (66 + 26 * u), 84 + 16 * u, k * (70 + 34 * u), 88 + 17 * u}, 1.5f + 2.5f * u); }
            g.color(0xFF1B2136); g.caja(-62, 78, -42, 105, 6, 0); g.caja(42, 78, 62, 105, 6, 0);
            g.color(alfa(0xFFBFE9FF, .2f)); g.figura(new float[]{-54, 56 + y, -44, 16 + y, 44, 16 + y, 54, 56 + y}, false, 0); g.color(0xFFC9D3E8); g.linea(new float[]{-56, 56 + y, -45, 16 + y, 45, 16 + y, 56, 56 + y}, 3.4f);
            g.color(0xFF232B45); g.guarda(); g.mueve(0, 46 + y); g.gira(26 * (sen(t * .9f) + .4f * sen(t * 2.3f))); g.ovalo(0, 0, 19, 16, 5); g.linea(new float[]{-17, 0, 17, 0}, 4); g.color(c3); g.ovalo(0, 0, 5, 5, 0); g.regresa();
            g.color(0xFFE5383B); g.figura(new float[]{-60, 58 + y, 60, 58 + y, 70, 74 + y, 68, 96 + y, -68, 96 + y, -70, 74 + y}, false, 0); g.color(0xFFFF6B6B); g.linea(new float[]{-58, 60 + y, 58, 60 + y}, 4);
            g.color(0xFF1B2136); g.caja(-30, 76 + y, 30, 88 + y, 5, 0); g.color(0xFF9AA8C4); for (int i = -2; i <= 2; i++) g.linea(new float[]{i * 11, 78 + y, i * 11, 86 + y}, 2); for (int k = -1; k <= 1; k += 2) { g.color(alfa(0xFFFFF3B0, .35f)); g.ovalo(k * 50, 77 + y, 16, 14, 0); g.color(0xFFFFF8D8); g.ovalo(k * 50, 77 + y, 9.5f, 8.5f, 0); }
        } else {
            boolean re = (int) (latido / 8) % 6 > 3; float e = (float) Math.exp(-4 * (latido % 1));
            if (re) for (int i = 0; i < 4; i++) { float a = 34 * sen(t * 1.7f + i * 1.6f); g.guarda(); g.mueve(-66 + i * 44, 62); g.gira(a); g.color(alfa(i % 2 == 0 ? c2 : 0xFFFF4FD8, .1f + .14f * e)); g.figura(new float[]{-3, 0, 3, 0, 20, -150, -20, -150}, false, 0); g.regresa(); }
            g.color(0xFF232B45); g.caja(-76, 58, 76, 102, 9, 0); g.color(0xFF3A4568); g.caja(-76, 54, 76, 68, 7, 0);
            for (int k = -1; k <= 1; k += 2) { g.color(0xFF10131F); g.ovalo(k * 45, 60, 25, 9.5f, 0); g.color(0xFF55618A); g.ovalo(k * 45, 60, 18, 6.6f, 1.3f); g.ovalo(k * 45, 60, 12.5f, 4.6f, 1.3f); g.color(k < 0 ? c2 : c3); g.ovalo(k * 45, 60, 7, 2.7f, 0); double a = t * 7 * k; g.color(0xCCFFFFFF); g.linea(new float[]{k * 45 + 10 * cos(a), 60 + 3.6f * sen(a), k * 45 + 22 * cos(a), 60 + 8.2f * sen(a)}, 2); }
            for (int i = 0; i < 15; i++) { float a = 4 + 21 * Math.abs(sen(latido * 3.1f + i * 1.7f)) * (.45f + .55f * e); g.color(i % 3 == 0 ? c3 : i % 3 == 1 ? c2 : 0xFFFF4FA3); g.caja(-66 + i * 9, 98 - a, -60 + i * 9, 98, 1.5f, 0); }
        }
        g.regresa();
    }
    /** Dos globos de platica: uno habla en un idioma y sale en el otro. */
    private void globos() {
        boolean ha = modo == HABLANDO, izq = ha || t % 5 < 2.5f;
        for (int k = -1; k <= 1; k += 2) { boolean on = ha || (k < 0) == izq; float x = k * 74, y = -66 + 3 * sen(t * 2 + k); g.color(alfa(k < 0 ? c2 : c3, on ? .95f : .3f)); g.caja(x - 23, y - 15, x + 23, y + 13, 9, 0); g.figura(new float[]{x - k * 6, y + 11, x - k * 17, y + 10, x - k * 21, y + 23}, false, 0); g.color(alfa(0xFF172038, on ? .9f : .35f)); for (int i = 0; i < 3; i++) { float l = on ? 5 + 4 * Math.abs(sen(t * 6 + i * 1.3f + k)) : 4; if (k < 0) g.linea(new float[]{x - 12 + i * 12, y - l * .8f, x - 12 + i * 12, y + l * .8f}, 4); else g.ovalo(x - 12 + i * 12, y - (on ? 3 * sen(t * 7 - i) : 0), 3.8f, 3.8f, 0); } }
    }

    // ---------- Vestuario: cada musica trae el suyo ----------
    private void vestir(String b) {
        ropa = b;
        if (!ropa.equals(ropaAntes)) { ropaAntes = ropa; cambio = t; }
        lentes = suLentes; cabeza = suCabeza; cuello = suCuello; mano = suMano;
        if (b.isEmpty()) return;
        lentes = suLentes.equals("sol") ? "sol" : ""; cuello = ""; mano = "";
        if (b.equals("rock")) { cabeza = "mohicana"; mano = "guitarra"; }
        else if (b.equals("salsa")) cabeza = "fedora";
        else if (b.equals("cumbia")) { cabeza = "vueltiao"; cuello = "paliacate"; mano = "maracas"; }
        else if (b.equals("reggaeton")) { cabeza = "gorra"; lentes = "sol"; cuello = "cadena"; }
        else if (b.equals("pop")) { cabeza = suCabeza; lentes = "estrella"; mano = "microfono"; }
        else if (b.equals("balada")) { cabeza = suCabeza; cuello = "mono"; mano = "microfono"; }
        else if (b.equals("electronica")) { cabeza = "audifonos"; mano = "luces"; }
        else if (b.equals("banda")) { cabeza = "vaquero"; cuello = "paliacate"; }
        else if (b.equals("hiphop")) { cabeza = "gorro"; cuello = "cadena"; }
        else if (b.equals("bachata")) { cabeza = "fedora"; mano = "rosa"; }
        else if (b.equals("jazz")) { cabeza = "fedora"; lentes = "sol"; cuello = "corbata"; mano = "saxofon"; }
        if (rol != 0 && b.matches(DE_DOS)) mano = "";
        if (rol > 0 && b.matches(DE_DOS)) { cabeza = b.equals("banda") ? "vaquero" : b.equals("cumbia") || b.equals("salsa") ? "flor" : "mono"; lentes = ""; if (!b.equals("banda")) cuello = b.equals("balada") || b.equals("jazz") ? "collar" : ""; }
    }
    private void ropa() {
        if (ropa.isEmpty()) return;
        if (rol > 0 && ropa.matches(DE_DOS)) { falda(); return; }
        if (dibujo) return; // no se tapa lo que dibujo
        float a = gomi ? 52 : entero ? w * .93f : 29, y = gomi ? 20 : entero ? 14 : 6, z = gomi ? 60 : 58;
        if (forma.equals("radio") || forma.equals("casete") || forma.equals("cactus")) y = 22;
        if (ropa.equals("rock") || ropa.equals("banda")) { // chaleco
            boolean ro = ropa.equals("rock"); int c = ro ? 0xFF1B1D2A : 0xFF7A4A26;
            for (int k = -1; k <= 1; k += 2) { g.color(c); g.figura(new float[]{k * a, y - 2, k * a * .34f, y - 1, k * a * .28f, z, k * a * .86f, z - 2, k * a * 1.03f, y + 20}, false, 0); g.color(ro ? 0xFFC9D3E8 : 0xFFE8C68A); g.linea(new float[]{k * a * .34f, y, k * a * .28f, z - 1}, 2.2f); for (int i = 0; i < 3; i++) { if (ro) estrella(k * a * .66f, y + 8 + i * 12, 2.6f, 0xFFDDE5F5); else g.linea(new float[]{k * a * (.45f + i * .16f), z - 1, k * a * (.45f + i * .16f), z + 6 + 2 * sen(t * 9 + i)}, 1.8f); } }
            if (!ro) { g.color(0xFF4A2A14); g.linea(new float[]{-a * .8f, z - 1, a * .8f, z - 1}, 6); g.color(0xFFFFC93C); g.ovalo(0, z - 1, 9, 6.5f, 0); g.color(0xFFB57C00); g.ovalo(0, z - 1, 5, 3.4f, 1.6f); }
        } else if (ropa.equals("salsa") || ropa.equals("bachata") || ropa.equals("cumbia")) { // camisa con olanes, abierta
            int c = ropa.equals("salsa") ? 0xFFE5233F : ropa.equals("cumbia") ? 0xFFF7F3E8 : 0xFF2B2140, o = ropa.equals("salsa") ? 0xFFFFD23F : ropa.equals("cumbia") ? 0xFFE5383B : 0xFFFF6FB1;
            for (int k = -1; k <= 1; k += 2) { g.color(c); g.figura(new float[]{k * a * 1.02f, y - 2, k * a * .42f, y - 3, k * 4, z - 8, k * a * .2f, z + 2, k * a * .9f, z}, false, 0); g.color(o); for (int i = 0; i < 4; i++) g.ovalo(k * (a * .42f - i * a * .1f), y + 1 + i * (z - y - 10) / 3.4f, 5 + sen(t * 6 + i), 4.4f, 0); }
            g.color(o); g.linea(new float[]{-a * .84f, z + 1, 0, z + 4, a * .84f, z + 1}, 5.5f);
        } else if (ropa.equals("balada") || ropa.equals("jazz")) { // saco
            int c = ropa.equals("jazz") ? 0xFF27345E : 0xFF15172A; g.color(0xFFF8F9FF); g.figura(new float[]{-a * .4f, y - 2, a * .4f, y - 2, 0, z}, false, 0);
            for (int k = -1; k <= 1; k += 2) { g.color(c); g.figura(new float[]{k * a * 1.02f, y - 3, k * a * .36f, y - 3, 0, z - 6, 0, z + 2, k * a * .9f, z + 1}, false, 0); g.color(mezcla(c, 0xFFFFFFFF, .2f)); g.figura(new float[]{k * a * .36f, y - 3, k * a * .66f, y + 12, k * 3, z - 9}, false, 0); }
            g.color(0xFFFFC93C); g.ovalo(0, z - 3, 2.6f, 2.6f, 0);
        } else if (ropa.equals("pop")) { // chamarra de brillos
            for (int k = -1; k <= 1; k += 2) { g.color(0xFFFF4FA3); g.figura(new float[]{k * a, y - 2, k * a * .3f, y - 2, k * a * .2f, z, k * a * .88f, z}, false, 0); for (int i = 0; i < 7; i++) { float b = Math.max(0, sen(t * 7 + i * 1.9f + k)); g.color(alfa(i % 2 == 0 ? 0xFFFFFFFF : 0xFFFFE45C, .35f + .65f * b)); g.ovalo(k * a * (.36f + .11f * (i * 3 % 5)), y + 5 + i * 5.4f, 1.6f + 1.3f * b, 1.6f + 1.3f * b, 0); } }
        } else if (ropa.equals("electronica")) { for (int i = 0; i < 3; i++) { g.color(alfa(i == 0 ? 0xFF5CFFE0 : i == 1 ? 0xFFFF4FD8 : 0xFFFFE45C, .55f + .45f * sen(t * 9 + i * 2))); g.linea(new float[]{-a * .86f, y + 8 + i * 12, 0, y + 14 + i * 12, a * .86f, y + 8 + i * 12}, 4); } }
        else { // playera o sudadera
            int c = ropa.equals("hiphop") ? 0xFF3A2F8A : 0xFFF2F4FA; g.color(c); g.figura(new float[]{-a, y - 2, -a * .4f, y - 3, 0, y + 5, a * .4f, y - 3, a, y - 2, a * 1.02f, y + 20, a * .9f, z + 3, -a * .9f, z + 3, -a * 1.02f, y + 20}, false, 0);
            g.color(ropa.equals("hiphop") ? 0xFFFFB703 : 0xFFFF4F7B); g.caja(-a * .9f, z - 6, a * .9f, z - 1, 1, 0); if (ropa.equals("hiphop")) g.caja(-14, z - 24, 14, z - 10, 5, 0); else estrella(0, y + 26, 8, 0xFF8A4BE0);
        }
    }
    /** Zapatos segun el baile: {color, suela, tipo 0 normal 1 bota 2 dos tonos}. */
    private int[] zapato() {
        if (ropa.equals("rock")) return new int[]{0xFF1B1D2A, 0xFFC9D3E8, 1}; if (ropa.equals("banda")) return new int[]{0xFF8A5A33, 0xFF4A2A14, 1};
        if (ropa.equals("salsa") || ropa.equals("jazz")) return new int[]{0xFF15172A, 0xFFF8F9FF, 2}; if (ropa.equals("bachata") || ropa.equals("balada")) return new int[]{0xFF2A2036, 0xFF7A2A3C, 2};
        if (ropa.equals("cumbia")) return new int[]{0xFF9A6A3C, 0xFF5A3A1E, 0}; if (ropa.equals("reggaeton") || ropa.equals("hiphop")) return new int[]{0xFFF8F9FF, 0xFFFF4F5E, 3}; return new int[]{gomi || persona ? c3 : c2, 0, 0};
    }

    // ---------- Posturas ----------
    private void quieto(float[] z, float t) {
        java.util.Arrays.fill(z, 0);
        float a = sen(t * 2);
        z[Y] = a * 1.5f; z[SX] = 1 - a * .012f; z[SY] = 1 + a * .018f; z[VU] = 1; z[OJO] = t % 3.7f < .13f || t % 11 > 10.86f ? .05f : 1;
        z[AI] = 24 + 3 * a; z[BI] = 12; z[AD] = 24 + 3 * a; z[BD] = 12; z[CG] = 2 * sen(t * .9f);
        z[MX] = sen(t * .7f) * .5f; z[MY] = sen(t * .45f) * .3f;
    }
    private void dormir() { q[OJO] = 0; q[CG] = 10 + 2 * sen(t); q[CY] = 3; q[AI] = q[AD] = 14; q[SY] = .96f + .03f * sen(t * 1.4f); }
    /** Escucha: voltea a verte, asiente y va apuntando. */
    private void nota() {
        q[CG] = 7 * sen(t * 1.3f); q[CY] = 2 * Math.abs(sen(t * 3)); q[G] = 3; q[MY] = t % 2.6f < 1.1f ? .8f : -.2f; q[MX] = t % 2.6f < 1.1f ? .4f : 0;
        q[AI] = 28; q[BI] = -62; q[AD] = 42 + 5 * sen(t * 13); q[BD] = -72 + 7 * sen(t * 17);
        q[OJO] = t % 2.9f < .12f ? .05f : 1.1f;
    }
    /** Trabaja en la laptop: teclea rapido, se acerca a la pantalla y a ratos voltea a verte. */
    private void teclear() {
        boolean mira = t % 6 > 4.9f;
        q[Y] = 2; q[G] = 0; q[CG] = mira ? 9 : 3 * sen(t * 1.1f); q[CY] = mira ? -2 : 3 + sen(t * 5); q[MY] = mira ? -.3f : .9f; q[MX] = mira ? 0 : .6f * sen(t * 2.2f);
        q[AI] = 34 + 6 * sen(t * 19); q[BI] = -58 + 8 * sen(t * 23); q[AD] = 34 + 6 * sen(t * 21 + 1); q[BD] = -58 + 8 * sen(t * 25 + 2);
        if (mira) { q[AD] = 60; q[BD] = 150 + 12 * sen(t * 9); q[BOCA] = .25f; }
        // Si lo acaban de tocar mientras busca: con una mano sigue tecleando y con la otra se soba la cabeza.
        float dg = t - golpe;
        if (golpe > 0 && dg > .85f && dg < 5.5f) { float r = (float) Math.exp(-.45f * (dg - .85f)); q[AD] = 148; q[BD] = 60 + 22 * sen(t * 7); q[CG] = 6 * sen(t * 7) * r; q[MX] = .15f * sen(t * 7); q[BOCA] = .12f; }
    }
    private void hablar() {
        if (sereno) { q[BOCA] = .2f + .6f * Math.abs(sen(t * 9) * sen(t * 5.3f + 1)); return; }
        q[BOCA] = .25f + .75f * Math.abs(sen(t * 9) * sen(t * 5.3f + 1)); q[CG] = 5 * sen(t * 2.1f); q[Y] = -2 * Math.abs(sen(t * 4));
        float a = sen(t * 1.7f); q[AI] = 40 + 20 * a; q[BI] = 95 + 30 * sen(t * 2.9f); q[AD] = 40 - 20 * a; q[BD] = 95 + 30 * sen(t * 2.3f + 2);
    }
    /** Cuando no hay nada que hacer, cada rato hace una gracia distinta. */
    private void gracias() {
        if (sereno) return;
        float c = t % 9; int k = (int) (t / 9) * 7 % 6;
        if (c > 3.2f) return;
        float a = c / 3.2f, e = sen(a * 3.1416f);
        if (k == 0) { q[AD] = 90; q[BD] = 160 + 25 * sen(t * 11); q[BOCA] = .5f; q[CG] = 8; } // saluda
        else if (k == 1) { q[Y] = -26 * Math.abs(sen(a * 9.42f)); q[SY] = 1 + .12f * sen(a * 18.8f); q[SX] = 1 - .1f * sen(a * 18.8f); q[AI] = q[AD] = 120; q[BI] = q[BD] = 160; q[BOCA] = .8f; } // brinca
        else if (k == 2) { q[VU] = cos(a * 12.566f); q[AI] = q[AD] = 90; q[BI] = q[BD] = 95; q[BOCA] = .6f; } // da vueltas
        else if (k == 3) { q[AI] = q[AD] = 150 * e; q[BI] = q[BD] = 175 * e; q[SY] = 1 + .12f * e; q[SX] = 1 - .06f * e; q[BOCA] = e; q[OJO] = 1 - e * .95f; } // bosteza y se estira
        else if (k == 4) { boolean ya = a > .62f; q[CY] = ya ? 9 * (1 - a) * 2.6f : -9 * a; q[OJO] = a > .35f && a < .75f ? .05f : 1; q[BOCA] = ya && a < .74f ? 1 : a < .6f ? a : 0; q[X] = ya ? 9 * sen(t * 40) * (1 - a) : 0; q[SX] = ya ? 1.08f - (a - .62f) * .2f : 1; } // estornuda
        else { q[CG] = 16 * sen(a * 6.28f); q[MX] = sen(a * 6.28f); q[G] = 4 * sen(a * 6.28f); } // curiosea
    }
    private void bailar() {
        float b = latido, s = sen(b * 3.1416f), s2 = sen(b * 6.2832f), r = Math.abs(s), c = cos(b * 3.1416f);
        int v = (int) (b / 8) % 4;
        boolean canta = (int) (b / 8) % 2 == 0;
        q[OJO] = 1; q[MX] = s * .5f; q[MY] = 0;
        if (baile.equals("balada")) { // canta con sentimiento
            q[X] = 9 * sen(b * 1.57f); q[G] = 6 * sen(b * 1.57f); q[CG] = 9 * sen(b * 1.57f + .6f); q[OJO] = b % 8 < 6 ? .04f : 1; q[BOCA] = canta ? .35f + .6f * Math.abs(sen(b * 2.1f)) : .15f;
            q[AI] = v % 2 == 0 ? 62 + 14 * s : 26; q[BI] = v % 2 == 0 ? 105 + 14 * s : -70; q[AD] = 36; q[BD] = mano.equals("microfono") ? 196 : -66;
        } else if (baile.equals("salsa")) {
            float k = b % 4; q[X] = 13 * (k < 2 ? sen(k * 1.57f) : -sen((k - 2) * 1.57f)); q[Y] = -3 * r; q[G] = 7 * s; q[CG] = -7 * s;
            q[PIX] = k < 1 ? -9 : 0; q[PIY] = k < 1 ? -9 * r : 0; q[PDX] = k > 2 && k < 3 ? 9 : 0; q[PDY] = k > 2 && k < 3 ? -9 * r : 0;
            q[AI] = 52 + 16 * s; q[BI] = 125 + 22 * c; q[AD] = 52 - 16 * s; q[BD] = 125 - 22 * c; q[BOCA] = .35f; if (b % 16 > 12) q[VU] = cos((b % 16 - 12) * 3.1416f);
        } else if (baile.equals("cumbia")) { // un pie atras y la mano dando vuelta al sombrero
            q[X] = 16 * sen(b * .785f); q[Y] = -4 * r; q[G] = 5 * s; q[CG] = 6 * s; q[PIX] = s > 0 ? -12 * s : 0; q[PIY] = s > 0 ? -5 * s : 0; q[PDX] = s < 0 ? -12 * s : 0; q[PDY] = s < 0 ? 5 * s : 0;
            boolean der = v % 2 == 0; float up = 150 + 14 * s2; q[der ? AD : AI] = up; q[der ? BD : BI] = up + 22 * c; q[der ? AI : AD] = 48; q[der ? BI : BD] = -52; q[BOCA] = .4f + .2f * s; if (b % 32 > 28) q[VU] = cos((b % 32 - 28) * 3.1416f / 2 * 2);
        } else if (baile.equals("reggaeton")) { // abajo, abajo
            float k = b % 1, golpe = k < .2f || k > .7f && k < .85f ? 1 : 0; q[SY] = .88f + .05f * (1 - golpe); q[SX] = 1.05f; q[Y] = 5 + 5 * golpe; q[X] = 11 * s; q[G] = -9 * s; q[CG] = 12 * s; q[PIX] = -8; q[PDX] = 8;
            q[AI] = v % 2 == 0 ? 70 + 35 * s : 130; q[BI] = v % 2 == 0 ? 20 + 60 * r : 175 + 15 * s2; q[AD] = v % 2 == 0 ? 70 - 35 * s : 34; q[BD] = v % 2 == 0 ? 20 + 60 * r : -40; q[BOCA] = canta ? .3f + .5f * r : .2f;
        } else if (baile.equals("rock")) {
            q[Y] = -5 * r; q[CG] = 6 * s; q[CY] = 9 * s2; q[G] = 5 * s; q[OJO] = r > .3f ? .05f : 1; q[BOCA] = canta ? .9f : .4f; q[PIX] = -9; q[PDX] = 9; q[PDY] = v == 1 ? -8 * r : 0;
            q[AI] = 82; q[BI] = 62 + 9 * s; q[AD] = 34 + 9 * s2; q[BD] = -62 + 22 * sen(b * 12.566f); if (v == 3) { q[AI] = 150; q[BI] = 178; }
        } else if (baile.equals("electronica")) {
            q[Y] = -20 * r; q[SY] = .94f + .1f * r; q[SX] = 1.05f - .07f * r; q[CG] = 5 * s; q[AI] = 125 + 28 * s2; q[BI] = 170 + 14 * s2; q[AD] = v % 2 == 0 ? 125 + 28 * s2 : 60; q[BD] = v % 2 == 0 ? 170 + 14 * s2 : 80 + 55 * s2; q[BOCA] = .55f;
        } else if (baile.equals("banda")) { // brinquito, pataditas y manos al cinto
            q[Y] = -12 * r; q[X] = 14 * sen(b * .785f); q[G] = 6 * s; q[CG] = -5 * s; q[PIX] = s > 0 ? -14 * s : 0; q[PIY] = s > 0 ? -12 * s : 0; q[PDX] = s < 0 ? -14 * s : 0; q[PDY] = s < 0 ? 12 * s : 0;
            q[AI] = 58; q[BI] = -64; q[AD] = v % 2 == 0 ? 58 : 150; q[BD] = v % 2 == 0 ? -64 : 176 + 10 * s2; q[BOCA] = canta ? .3f + .6f * r : .3f;
        } else if (baile.equals("hiphop")) {
            q[Y] = 4 + 5 * r; q[SY] = .95f; q[G] = 10 * sen(b * 1.57f); q[CG] = -13 * sen(b * 1.57f); q[X] = 8 * sen(b * 1.57f); q[AI] = 48 + 28 * s; q[BI] = 100 + 40 * s; q[AD] = 48 - 28 * s; q[BD] = 100 - 40 * s; q[BOCA] = canta ? .25f + .6f * Math.abs(sen(b * 9.4f)) : .15f; q[PIX] = -6; q[PDX] = 6;
        } else if (baile.equals("bachata")) { // tres pasos y cadera
            float k = b % 8, z = k < 4 ? k / 3 : 1 - (k - 4) / 3; z = Math.max(0, Math.min(1, z)); boolean cad = k > 3 && k < 4 || k > 7; q[X] = -16 + 32 * z; q[G] = cad ? (k < 4 ? -13 : 13) : 5 * s; q[CG] = cad ? (k < 4 ? 9 : -9) : 0; q[PDY] = cad && k < 4 ? -6 : 0; q[PIY] = cad && k > 4 ? -6 : 0;
            q[AI] = 48; q[BI] = 118 + 10 * s; q[AD] = 34; q[BD] = -58; q[OJO] = b % 16 < 9 ? .05f : 1; q[BOCA] = canta ? .3f + .4f * r : .12f;
        } else if (baile.equals("jazz")) {
            q[X] = 8 * sen(b * 1.57f); q[G] = 5 * sen(b * 1.57f); q[CG] = 8 * s; q[AI] = 46; q[BI] = 118 + 26 * r; q[AD] = 46; q[BD] = 118 + 26 * (1 - r); q[OJO] = v == 1 ? .05f : 1; q[BOCA] = canta ? .3f + .4f * r : .1f; q[PDY] = -4 * r;
        } else { // pop
            q[X] = 14 * s; q[Y] = -9 * r; q[G] = 6 * s; q[CG] = 8 * s; q[PIY] = s > .2f ? -7 * s : 0; q[PDY] = s < -.2f ? 7 * s : 0;
            q[AI] = v == 2 ? 140 : 62 + 26 * s; q[BI] = v == 2 ? 165 + 22 * s2 : 118 + 38 * s; q[AD] = mano.equals("microfono") && canta ? 38 : v == 2 ? 140 : 62 - 26 * s; q[BD] = mano.equals("microfono") && canta ? 192 : v == 2 ? 165 - 22 * s2 : 118 - 38 * s; q[BOCA] = canta ? .25f + .7f * Math.abs(sen(b * 4.7f)) : .4f; q[OJO] = b % 16 > 13 ? .05f : 1;
        }
    }

    // ---------- Dibujo ----------
    private void sombra() { float k = 1 + Math.min(0, p[Y]) / 60; g.color(0x55000000); g.ovalo(p[X] * .9f, 103, 48 * k, 7 * k, 0); }
    private static int mezcla(int a, int b, float k) { int r = 0; for (int i = 0; i < 32; i += 8) r |= Math.round((a >>> i & 255) * (1 - k) + (b >>> i & 255) * k) << i; return r; }
    private static int alfa(int c, float k) { return Math.round((c >>> 24) * k) << 24 | c & 0xFFFFFF; }
    private static int oscuro(int c) { return mezcla(c, 0xFF101428, .38f); }
    private static int claro(int c) { return mezcla(c, 0xFFFFFFFF, .45f); }
    /** Gomi cambia de color poco a poco. */
    private int piel() { if (!gomi) return c1; if (rol > 0) return c1; float k = t / 6 % 3; int a = k < 1 ? c1 : k < 2 ? c2 : c3, b = k < 1 ? c2 : k < 2 ? c3 : c1; float z = k % 1; return vuelta(a, b, z * z * (3 - 2 * z)); }
    /** Pasa de un color a otro por el arcoiris, sin ponerse gris. */
    private static int vuelta(int a, int b, float k) {
        float[] x = hsv(a), y = hsv(b); float d = y[0] - x[0]; if (d > 180) d -= 360; if (d < -180) d += 360;
        float h = (x[0] + d * k + 360) % 360, s = x[1] + (y[1] - x[1]) * k, v = x[2] + (y[2] - x[2]) * k;
        int r = 0; for (int i = 0; i < 3; i++) { float z = (5 - 2 * i + h / 60) % 6; r = r << 8 | Math.round(255 * (v - v * s * Math.max(0, Math.min(Math.min(z, 4 - z), 1)))); }
        return 0xFF000000 | r;
    }
    private static float[] hsv(int c) { float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f, m = Math.max(r, Math.max(g, b)), d = m - Math.min(r, Math.min(g, b)); float h = d == 0 ? 0 : m == r ? 60 * ((g - b) / d) : m == g ? 60 * ((b - r) / d + 2) : 60 * ((r - g) / d + 4); return new float[]{(h + 360) % 360, m == 0 ? 0 : d / m, m}; }

    private void piernas() {
        int c = gomi ? piel() : persona ? c2 : dibujo ? oscuro(c1) : forma.equals("robot") ? 0xFF9AA8C4 : entero ? 0xFF2B3350 : c1;
        for (int k = -1; k <= 1; k += 2) {
            float x = k * (entero ? 19 : 14), px = x + p[k < 0 ? PIX : PDX], py = 94 + p[k < 0 ? PIY : PDY] - p[Y];
            g.color(gomi ? mezcla(c, 0xFF101428, .2f) : c);
            float rx = (x + px) / 2 + k * Math.max(0, 8 - (py - caderaY) * .12f);
            g.linea(new float[]{x, caderaY, rx, (caderaY + py) / 2, px, py}, gomi ? 13 : persona ? 12 : 9);
            int[] za = zapato();
            g.color(za[0]);
            if (za[2] == 1) g.linea(new float[]{px, py - 13, px, py}, 14);
            g.ovalo(px + k * 5, py + 2, 14, 8, 0);
            if (za[2] == 2) { g.color(za[1]); g.ovalo(px + k * 11, py + 2.5f, 7.5f, 6, 0); g.color(0x99FFFFFF); g.ovalo(px + k * 10, py - .5f, 4 + sen(t * 5), 1.6f, 0); }
            else if (za[2] == 3) { g.color(za[1]); g.linea(new float[]{px + k * 5 - 11, py + 7.5f, px + k * 5 + 11, py + 7.5f}, 4); g.linea(new float[]{px + k * 2, py - 2, px + k * 9, py + 2}, 3); }
            else if (za[2] == 1) { g.color(za[1]); g.linea(new float[]{px - 6, py - 12, px + 6, py - 12}, 2.6f); }
            else { g.color(0x33FFFFFF); g.ovalo(px + k * 3, py - 1, 7, 3, 0); }
        }
    }
    private void brazo(int k) {
        float a = rad(p[k < 0 ? AI : AD]), b = rad(p[k < 0 ? BI : BD]), x = k * (w - (gomi ? 4 : 2)), y = hombroY, l1 = gomi ? 21 : 26, l2 = gomi ? 21 : 26;
        if (gomi) { l1 += 3 * sen(t * 3 + k); l2 += 4 * sen(t * 2.3f + k); }
        float ex = x + k * l1 * sen(a), ey = y + l1 * cos(a), mx = ex + k * l2 * sen(b), my = ey + l2 * cos(b);
        int c = gomi ? mezcla(piel(), 0xFF101428, .12f) : persona ? tez : dibujo ? oscuro(c1) : forma.equals("robot") ? 0xFF9AA8C4 : entero ? 0xFF2B3350 : mezcla(c1, 0xFF101428, .14f);
        g.color(c); g.linea(new float[]{x, y, ex, ey, mx, my}, gomi ? 13 : 9);
        if (persona) { g.color(vestido.equals("playera") || vestido.equals("vestido") ? c1 : mezcla(c1, 0xFF101428, .1f)); if (vestido.equals("playera") || vestido.equals("vestido")) g.linea(new float[]{x, y, x + (ex - x) * .7f, y + (ey - y) * .7f}, 12); else g.linea(new float[]{x, y, ex, ey, ex + (mx - ex) * .7f, ey + (my - ey) * .7f}, 12); }
        g.color(manos()); g.ovalo(mx, my, persona ? 7.5f : 9, persona ? 7.5f : 9, 0);
        if (k < 0) { manoIX = mx; manoIY = my; } else { manoDX = mx; manoDY = my; }
    }
    private int manos() { return gomi ? claro(piel()) : persona ? tez : dibujo ? claro(c1) : entero || forma.equals("robot") ? 0xFFF4F7FF : claro(c1); }
    private void atras() {
        if (persona) cabelloAtras();
        if (espalda.equals("capa")) { float o = 6 * sen(t * 3) + p[X] * -.6f; g.color(c3); g.figura(new float[]{-w * .7f, hombroY - 12, w * .7f, hombroY - 12, w + 14 + o, 82, 0 + o, 90, -w - 14 + o, 82}, true, 0); }
        else if (espalda.equals("alas")) { float a = 10 * sen(t * 6); g.color(alfa(c3, .85f)); for (int k = -1; k <= 1; k += 2) g.figura(new float[]{k * (w - 8), hombroY + 4, k * (w + 26), hombroY - 34 - a, k * (w + 40), hombroY - 8 - a, k * (w + 22), hombroY + 22}, true, 0); }
        else if (espalda.equals("mochila")) { g.color(c3); g.caja(-w - 10, hombroY - 8, w + 10, hombroY + 42, 12, 0); }
        if (entero || persona) return;
        g.color(c1);
        float m = sen(t * (baile.isEmpty() ? 3 : 8));
        if (forma.equals("gato")) g.linea(new float[]{20, 58, 42, 54, 52 + 5 * m, 32, 46 + 9 * m, 14}, 9);
        else if (forma.equals("perro")) g.linea(new float[]{20, 54, 36, 42, 42 + 8 * m, 28}, 10);
        else if (forma.equals("conejo")) { g.color(claro(c1)); g.ovalo(32, 52, 10, 10, 0); }
        else if (forma.equals("ajolote")) { g.color(claro(c1)); g.figura(new float[]{18, 50, 44, 44 + 5 * m, 58, 26 + 8 * m, 50, 56 + 5 * m, 24, 66}, true, 0); }
    }
    private void torso() {
        if (persona) { cuerpo(); return; }
        g.tono(-10, 18, 62, claro(c1), c1);
        if (forma.equals("robot")) { g.color(c1); g.caja(-30, 4, 30, 62, 12, 0); g.color(oscuro(c1)); g.caja(-19, 14, 19, 44, 7, 0); for (int i = 0; i < 3; i++) { g.color(sen(t * 4 + i * 2) > 0 ? i == 0 ? 0xFF5CFFA0 : i == 1 ? c3 : c2 : 0xFF46506E); g.ovalo(-11 + i * 11, 24, 3.6f, 3.6f, 0); } g.color(c2); g.caja(-13, 33, -13 + 26 * (.55f + .45f * sen(t * 3)), 37, 2, 0); g.color(0xFF9AA8C4); g.caja(-8, -8, 8, 8, 3, 0); }
        else if (tortuga) {
            g.color(0xFFF2E0B0); g.ovalo(0, 46, 24, 24, 0); // panza clara
            g.tono(-10, 8, 72, claro(c1), c1); g.ovalo(0, 30, 35, 33, 0); // caparazón
            g.color(oscuro(c1)); g.arco(0, 30, 35, 33, 200, 140, 4); // orilla de abajo
            g.color(alfa(c3, .92f)); g.ovalo(0, 16, 9, 8, 0); g.ovalo(0, 40, 9, 9, 0); // placas del centro
            for (int k = -1; k <= 1; k += 2) { g.ovalo(k * 18, 24, 8, 8, 0); g.ovalo(k * 16, 44, 8, 8, 0); }
            g.color(oscuro(c1)); for (int k = -1; k <= 1; k += 2) { g.linea(new float[]{k * 7, 12, k * 26, 30}, 2); g.linea(new float[]{0, 30, k * 24, 48}, 2); }
        }
        else { g.ovalo(0, 34, 31, 34, 0); g.color(alfa(claro(c1), .75f)); g.ovalo(0, 38, 19, 24, 0); }
    }
    /** El mar o la tierra atrás de la tortuga. */
    private void tortugaFondo() {
        if (marina) {
            for (int i = 0; i < 3; i++) { g.color(alfa(0xFF35B6E8, .33f)); float[] o = new float[22]; for (int j = 0; j <= 10; j++) { float xx = -100 + j * 20; o[j * 2] = xx; o[j * 2 + 1] = -46 + i * 46 + 6 * sen(xx * .05f + t * 1.3f + i); } g.linea(o, 5); }
            for (int i = 0; i < 7; i++) { float bt = (t * .35f + i * .32f) % 1f; g.color(alfa(0xFFBFEBFF, .55f * (1 - bt))); float bx = -70 + i * 22 + 7 * sen(t * 2 + i); float r = 2.5f + i % 3; g.ovalo(bx, 96 - 170 * bt, r, r, 0); }
        } else {
            g.color(0xFF6B4A2A); g.caja(-110, 100, 110, 140, 0, 0); g.color(0xFF3F7D38); g.caja(-110, 94, 110, 103, 0, 0);
            for (int i = -5; i <= 5; i++) { g.color(0xFF4E9A46); float gx = i * 20 + 4 * sen(t * .7f + i); g.linea(new float[]{gx, 100, gx - 5 + 3 * sen(t * 2 + i), 84, gx + 2, 100}, 3); }
            g.color(0xFF59C24A); g.figura(new float[]{36, 92, 50, 78, 62, 92, 50, 100}, true, 0); g.color(0xFF2F7A2A); g.linea(new float[]{37, 92, 61, 92}, 1.6f);
        }
    }
    /** Nada (marina) o camina y come (tierra). */
    private void tortugaMueve() {
        if (marina) {
            q[Y] = 5 * sen(t * 1.5f); q[G] = 7 * sen(t * 1.5f); q[CG] = 5 * sen(t * 1.5f + .6f); q[BOCA] = .12f;
            q[AI] = 80 + 55 * sen(t * 3); q[BI] = 120 + 20 * sen(t * 3); q[AD] = 80 - 55 * sen(t * 3); q[BD] = 120 - 20 * sen(t * 3);
            q[PIX] = 5 * sen(t * 3); q[PDX] = -5 * sen(t * 3); q[PIY] = 3 * sen(t * 3); q[PDY] = -3 * sen(t * 3);
        } else {
            boolean come = t % 8 > 6f;
            q[G] = 3 * sen(t * 1.4f); q[PIX] = 9 * sen(t * 2.6f); q[PDX] = -9 * sen(t * 2.6f);
            if (come) { q[CY] = 11; q[Y] = 6; q[CG] = 0; q[BOCA] = .55f * Math.abs(sen(t * 11)); q[AI] = 60; q[BI] = 150; q[AD] = 60; q[BD] = 150; }
            else { q[Y] = 1.5f * Math.abs(sen(t * 2.6f)); q[AI] = 40 + 8 * sen(t * 2.6f); q[AD] = 40 - 8 * sen(t * 2.6f); q[BI] = -44; q[BD] = -44; q[BOCA] = .12f; }
        }
    }
    private void testa() {
        float y = caraY;
        if (persona) { rostro(y); return; }
        if (forma.equals("robot")) {
            g.color(0xFF9AA8C4); g.linea(new float[]{0, y - 38, 0, y - 54}, 4); g.color(sen(t * 5) > 0 ? c3 : c2); g.ovalo(0, y - 57, 6, 6, 0);
            g.color(c2); g.caja(-54, y - 12, -44, y + 12, 4, 0); g.caja(44, y - 12, 54, y + 12, 4, 0);
            g.tono(-16, y - 18, 80, claro(c1), c1); g.caja(-46, y - 36, 46, y + 34, 18, 0); g.color(0xFF172038); g.caja(-37, y - 25, 37, y + 24, 13, 0);
            return;
        }
        if (forma.equals("gato") || forma.equals("oso") || forma.equals("perro") || forma.equals("conejo") || forma.equals("buho")) for (int k = -1; k <= 1; k += 2) {
            float o = 3 * sen(t * 2.3f + k);
            g.color(c1);
            if (forma.equals("gato")) { g.figura(new float[]{k * 44, y - 8, k * 42 + o, y - 58, k * 12, y - 36}, false, 0); g.color(c2); g.figura(new float[]{k * 37, y - 22, k * 37 + o, y - 46, k * 22, y - 34}, false, 0); }
            else if (forma.equals("oso")) { g.ovalo(k * 34, y - 34, 16, 16, 0); g.color(c2); g.ovalo(k * 34, y - 34, 9, 9, 0); }
            else if (forma.equals("perro")) { g.color(oscuro(c1)); g.figura(new float[]{k * 30, y - 38, k * 58, y - 18, k * 60 + o * 2, y + 22, k * 42 + o, y + 18}, true, 0); }
            else if (forma.equals("conejo")) { g.figura(new float[]{k * 26, y - 30, k * 30 + o * 2, y - 84, k * 14 + o * 2, y - 88, k * 6, y - 38}, true, 0); g.color(c2); g.figura(new float[]{k * 21, y - 40, k * 25 + o * 2, y - 74, k * 16 + o * 2, y - 76, k * 12, y - 42}, true, 0); }
            else g.figura(new float[]{k * 42, y - 16, k * 44, y - 52, k * 14, y - 40}, true, 0);
        }
        if (forma.equals("ajolote")) for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 3; i++) { float o = 4 * sen(t * 3 + i), ay = y - 20 + i * 17; g.color(c2); g.linea(new float[]{k * 40, ay, k * 62, ay - 12 + i * 9 + o}, 8); g.ovalo(k * 65, ay - 13 + i * 9 + o, 6, 6, 0); }
        g.tono(-16, y - 18, 84, claro(c1), c1);
        g.ovalo(0, y, forma.equals("ajolote") ? 52 : 47, 42, 0);
        if (forma.equals("buho")) { g.color(claro(c1)); g.ovalo(-17, y - 2, 20, 21, 0); g.ovalo(17, y - 2, 20, 21, 0); }
        else if (!forma.equals("ajolote")) { g.color(alfa(0xFFFFFFFF, .55f)); g.ovalo(0, y + 19, 21, 14, 0); g.color(0xFF3A2438); g.ovalo(0, y + 9, 5.5f, 4, 0); }
        if (forma.equals("gato")) { g.color(0x99FFFFFF); for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 2; i++) g.linea(new float[]{k * 26, y + 12 + i * 7, k * 54, y + 8 + i * 11}, 1.6f); }
    }

    // La gelatina: su orilla se mueve sola y a ratos se vuelve otra figura.
    private float orilla(double a, int cual) {
        float s = sen(a), c = cos(a);
        if (cual == 1) { float k = (float) Math.abs(((a * 5 / 6.2831853 + 1.25) % 1) - .5) * 2; return 38 + 30 * k; } // estrella
        if (cual == 2) { double de = Math.atan2(c, -s), ab = Math.atan2(c, s); return (float) (50 - 18 * Math.exp(-de * de / .05) + 12 * Math.exp(-Math.pow(Math.abs(de) - .72, 2) / .16) + 17 * Math.exp(-ab * ab / .07) - 9 * Math.exp(-Math.pow(Math.abs(ab) - .85, 2) / .16)); } // corazon
        if (cual == 3) return Math.min(62, 46 / Math.max(.72f, Math.max(Math.abs(s), Math.abs(c)))); // cuadro
        if (cual == 4) return 44 + 14 * Math.max(0, -s) * Math.max(0, -s) * Math.max(0, -s) + 6 * Math.max(0, s); // gota
        return 53 + (s > 0 ? 3 * s : 0) + 3.4f * c * c; // redondito y cachetón
    }
    private void gelatina() {
        int c = piel(), n = 60;
        float z = t % 14, k = !sereno && modo == ESPERA && baile.isEmpty() ? Math.max(0, Math.min(1, Math.min((z - 9) * 2.4f, (13.4f - z) * 2.4f))) : 0;
        int cual = 1 + (int) (t / 14) % 4;
        k = k * k * (3 - 2 * k);
        float fu = modo == HABLANDO ? 3 : baile.isEmpty() ? 1.6f : 2.6f, golpe = (float) Math.exp(-3 * (latido % 1)) * (baile.isEmpty() || modo != ESPERA ? 0 : 3);
        float[] q = new float[n * 2];
        for (int i = 0; i < n; i++) {
            double a = i * 6.2831853 / n;
            float r = orilla(a, 0) * (1 - k) + orilla(a, cual) * k + fu * sen(3 * a + t * 4) + fu * .7f * sen(5 * a - t * 5.3f) + golpe * sen(2 * a + 1.57f);
            q[i * 2] = r * cos(a) * 1.03f; q[i * 2 + 1] = 10 + r * sen(a) * (sen(a) > 0 ? .96f : 1.12f);
        }
        // Orejitas suaves que rebotan
        for (int j = -1; j <= 1; j += 2) { float o = 5 * sen(t * 2.6f + j) - p[X] * .25f, ca = 1 - k; if (ca < .05f) break; g.guarda(); g.mueve(j * 31, -32); g.gira(j * (24 + (modo == OYENDO ? -14 : modo == DORMIDO ? 34 : 0)) + o); g.escala(ca, ca * (modo == OYENDO ? 1.2f : 1)); g.color(mezcla(c, 0xFF2A1450, .1f)); g.ovalo(0, -12, 13.5f, 21, 0); g.color(mezcla(claro(c), 0xFFFF8FB8, .45f)); g.ovalo(0, -11, 7, 13.5f, 0); g.regresa(); }
        g.color(alfa(claro(c), .5f)); g.figura(q, true, 5); // orilla de gelatina
        g.tono(-12, -16, 92, claro(c), mezcla(c, 0xFF2A1450, .24f)); g.figura(q, true, 0);
        // Burbujas que suben por dentro
        for (int i = 0; i < 7; i++) { float u = (t * (.13f + .03f * (i % 3)) + i * .37f) % 1, bx = 34 * sen(i * 2.4f) * (1 - .3f * u) + 3 * sen(t * 2 + i); g.color(alfa(0xFFFFFFFF, .34f * (1 - Math.abs(2 * u - 1)))); g.ovalo(bx, 50 - 84 * u, 3 + i % 3 * 1.6f, 3 + i % 3 * 1.6f, 0); }
        // Pancita clara, pecas de colores y brillo
        g.color(alfa(claro(claro(c)), .42f)); g.ovalo(0, 46, 29, 19, 0);
        int[] pe = {c2, c3, c1}; for (int i = 0; i < 6; i++) { g.color(alfa(pe[i % 3], .55f)); g.ovalo((i < 3 ? -1 : 1) * (43 - i % 3 * 3.5f), 26 + i % 3 * 11, 3.4f - i % 3 * .5f, 3.4f - i % 3 * .5f, 0); }
        g.color(0x8CFFFFFF); g.arco(0, 8, 41, 45, 206, 36, 6); g.ovalo(-17, -34, 3.8f, 3.4f, 0);
        // Su antenita: la bolita se prende cuando escucha
        if (cabeza.isEmpty() || cabeza.equals("audifonos")) { float o = 9 * sen(t * 2.7f) - p[X] * .5f, lu = modo == OYENDO ? .6f + .4f * sen(t * 9) : .25f; g.color(mezcla(c, 0xFF2A1450, .15f)); g.linea(new float[]{0, -46, 1 + o * .15f, -57, 4 + o * .5f, -66, 9 + o, -73}, 5); g.color(alfa(c3, .5f * lu)); g.ovalo(10 + o, -77, 17, 17, 0); g.color(c3); g.ovalo(10 + o, -77, 8.5f, 8.5f, 0); g.color(0xCCFFFFFF); g.ovalo(7.5f + o, -80, 2.6f, 2.6f, 0); }
    }
    // ---------- La persona ----------
    private float anchoCara() { return cara.equals("redonda") ? 43 : cara.equals("alargada") ? 35 : cara.equals("cuadrada") ? 39 : 38.5f; }
    private float altoCara() { return cara.equals("redonda") ? 41 : cara.equals("alargada") ? 47 : cara.equals("cuadrada") ? 42 : 44; }
    private void cabelloAtras() {
        float y = caraY + p[CY], r = anchoCara(), o = 4 * sen(t * 2.4f) - p[X] * .3f; int h = mezcla(cpelo, 0xFF101428, .18f); g.color(h);
        if (cabello.equals("largo")) g.figura(new float[]{-r - 3, y - 26, -r - 9, y + 14, -r - 7 + o, y + 62, -r * .3f + o, y + 68, r * .3f + o, y + 68, r + 7 + o, y + 62, r + 9, y + 14, r + 3, y - 26}, true, 0);
        else if (cabello.equals("ondulado")) for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 5; i++) g.ovalo(k * (r + 1 + (i % 2) * 5) + o * i * .2f, y - 16 + i * 17, 14, 13, 0);
        else if (cabello.equals("coleta")) g.figura(new float[]{r * .3f, y - 34, r + 14, y - 34, r + 26 + o, y - 4, r + 19 + o * 2, y + 34, r + 8 + o, y + 6}, true, 0);
        else if (cabello.equals("trenzas")) for (int k = -1; k <= 1; k += 2) { for (int i = 0; i < 5; i++) g.ovalo(k * (r + 4) + o * i * .25f, y + 14 + i * 13, 8.5f - i * .7f, 8.5f, 0); g.color(c3); g.ovalo(k * (r + 4) + o * 1.3f, y + 75, 6, 5, 0); g.color(h); }
        else if (cabello.equals("chongo")) g.ovalo(0, y - altoCara() - 14, 17, 15, 0);
        else if (cabello.equals("afro")) for (int i = 0; i < 13; i++) { double z = 3.1416 + (i - 6) * .29 + 1.5708; g.ovalo((r + 7) * cos(z), y - 8 + (altoCara() + 7) * sen(z), 19, 19, 0); }
    }
    private void rostro(float y) {
        float r = anchoCara(), a = altoCara();
        g.color(mezcla(tez, 0xFF7A3B2A, .12f)); for (int k = -1; k <= 1; k += 2) g.ovalo(k * r, y + 3, 7.5f, 10, 0);
        if (aretes) { g.color(0xFFFFC93C); for (int k = -1; k <= 1; k += 2) g.ovalo(k * (r + 2), y + 15, 5.2f, 5.2f, 0); }
        g.tono(-12, y - 14, 78, mezcla(tez, 0xFFFFFFFF, .22f), tez);
        if (cara.equals("cuadrada")) g.caja(-r, y - a, r, y + a - 1, 24, 0); else if (cara.equals("alargada") || cara.equals("redonda")) g.ovalo(0, y, r, a, 0); else g.figura(new float[]{-r * .7f, y - a * 1.05f, r * .7f, y - a * 1.05f, r * 1.2f, y - a * .3f, r * 1.08f, y + a * .42f, r * .4f, y + a * 1.06f, -r * .4f, y + a * 1.06f, -r * 1.08f, y + a * .42f, -r * 1.2f, y - a * .3f}, true, 0);
        int h = cpelo; float by = y + 19;
        if (barba.equals("sombra")) { g.color(alfa(h, .24f)); g.figura(new float[]{-r * .92f, y + 8, -r * .8f, y + a * .75f, 0, y + a * 1.02f, r * .8f, y + a * .75f, r * .92f, y + 8, r * .5f, y + 14, 0, y + 9, -r * .5f, y + 14}, true, 0); }
        else if (barba.equals("corta") || barba.equals("larga")) { float l = barba.equals("larga") ? 24 : 3; g.color(h); g.figura(new float[]{-r * 1.02f, y + 2, -r * .96f, y + a * .7f, -r * .45f, y + a + l, r * .45f, y + a + l, r * .96f, y + a * .7f, r * 1.02f, y + 2, r * .72f, y + 12, r * .42f, y + 11, 0, y + 9, -r * .42f, y + 11, -r * .72f, y + 12}, true, 0); g.color(mezcla(tez, 0xFFB5523F, .28f)); g.ovalo(0, by + 3, 14, 7.5f, 0); }
        else if (barba.equals("candado")) { g.color(h); g.ovalo(0, by + 4, 17, 15, 5.5f); }
        if (bigote || barba.equals("candado") || barba.equals("larga")) { g.color(h); g.figura(new float[]{-19, by - 2, -9, by - 10, 0, by - 7, 9, by - 10, 19, by - 2, 9, by - 3.4f, 0, by - 2.6f, -9, by - 3.4f}, true, 0); }
        g.color(mezcla(tez, 0xFF8A3E2C, .34f));
        if (nariz.equals("ancha")) { g.ovalo(0, y + 7, 7.5f, 4.6f, 0); } else if (nariz.equals("larga")) g.linea(new float[]{-1, y - 6, 4.5f, y + 7, -2, y + 8.5f}, 3); else g.arco(0, y + 4, 4.6f, 4, 20, 140, 3);
        if (pecas) { g.color(alfa(0xFF9A5230, .6f)); for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 3; i++) g.ovalo(k * (19 + i * 5), y + 9 + i % 2 * 5, 1.5f, 1.5f, 0); }
        // El cabello de enfrente
        if (cabello.equals("calvo")) { g.color(0x66FFFFFF); g.arco(-10, y - 20, 16, 14, 200, 60, 4); return; }
        g.color(cabello.equals("rapado") ? alfa(h, .5f) : h);
        float t0 = y - a;
        if (cabello.equals("rizado") || cabello.equals("ondulado") || cabello.equals("afro")) { int n = cabello.equals("afro") ? 9 : 8; for (int i = 0; i < n; i++) { double z = 3.1416 + .12 + i * (2.9 / (n - 1)); g.ovalo((r - 2) * cos(z), y - 6 + (a - 3) * sen(z), 12.5f + i % 2 * 2, 12 + i % 2 * 1.5f, 0); } return; }
        if (cabello.equals("puntas")) { float[] q = new float[30]; for (int i = 0; i < 13; i++) { double z = 3.05 + i * (3.24 / 12); float k = i % 2 == 0 ? 1.02f : 1.36f; q[i * 2] = (r * k) * cos(z); q[i * 2 + 1] = y - 6 + (a * k) * sen(z); } q[26] = r * .55f; q[27] = y - 22; q[28] = -r * .55f; q[29] = y - 22; g.figura(q, false, 0); return; }
        float f = cabello.equals("fleco") ? 9 : 0;
        g.figura(new float[]{-r - 2, y + (cabello.equals("rapado") ? -8 : 1), -r - 3, y - 24, -r * .62f, t0 - 6, 0, t0 - 9, r * .62f, t0 - 6, r + 3, y - 24, r + 2, y + (cabello.equals("rapado") ? -8 : 1), r * .84f, y - 15, r * .5f, y - 27 + f, 0, y - 28 + f, -r * .5f, y - 27 + f, -r * .84f, y - 15}, true, 0);
        if (cabello.equals("lado")) g.figura(new float[]{-r * .7f, t0 + 9, -r * .2f, t0 - 13, r * .8f, t0 - 8, r * 1.12f, y - 17, r * .5f, y - 24, -r * .1f, y - 25}, true, 0);
        else if (cabello.equals("copete")) g.figura(new float[]{-r * .8f, t0 + 14, -r * .75f, t0 - 13, 0, t0 - 24, r * .9f, t0 - 15, r * .95f, t0 + 9, r * .2f, t0 + 13}, true, 0);
        else if (cabello.equals("largo") || cabello.equals("trenzas") || cabello.equals("coleta") || cabello.equals("chongo")) g.figura(new float[]{0, t0 - 5, -r * .9f, t0 + 6, -r * 1.06f, y - 6, -r * .7f, y - 20, 0, t0 + 13, r * .7f, y - 20, r * 1.06f, y - 6, r * .9f, t0 + 6}, true, 0);
        if (!cabello.equals("rapado")) { g.color(0x33FFFFFF); g.arco(-6, t0 + 13, r * .6f, 13, 205, 70, 4); }
    }
    private void cuerpo() {
        g.color(mezcla(tez, 0xFF7A3B2A, .18f)); g.caja(-8, -14, 8, 8, 4, 0);
        g.tono(-10, 14, 60, claro(c1), c1);
        if (vestido.equals("vestido")) g.figura(new float[]{-24, 0, 24, 0, 21, 28, 37, 76, -37, 76, -21, 28}, false, 0); else g.caja(-28, 0, 28, 63, 13, 0);
        if (vestido.equals("camisa")) { g.color(claro(claro(c1))); for (int k = -1; k <= 1; k += 2) g.figura(new float[]{0, 9, k * 13, -3, k * 17, 9}, false, 0); g.color(oscuro(c1)); g.linea(new float[]{0, 9, 0, 61}, 1.8f); for (int i = 0; i < 4; i++) g.ovalo(0, 17 + i * 12, 2, 2, 0); }
        else if (vestido.equals("sudadera")) { g.color(oscuro(c1)); g.arco(0, 1, 17, 10, 0, 180, 5.5f); g.caja(-16, 38, 16, 54, 6, 0); g.color(0xFFF4F7FF); for (int k = -1; k <= 1; k += 2) g.linea(new float[]{k * 6, 10, k * 7 + sen(t * 3 + k), 26}, 2); }
        else if (vestido.equals("traje")) { g.color(0xFFF8F9FF); g.figura(new float[]{-12, 0, 12, 0, 0, 34}, false, 0); g.color(c3); g.figura(new float[]{-4, 3, 4, 3, 5.5f, 24, 0, 31, -5.5f, 24}, false, 0); g.color(oscuro(c1)); for (int k = -1; k <= 1; k += 2) g.figura(new float[]{k * 12, -1, k * 21, 8, k * 2, 36}, false, 0); }
        else { g.color(mezcla(tez, 0xFF7A3B2A, .1f)); g.arco(0, 0, 11, 7, 0, 180, 5); if (vestido.equals("playera")) { g.color(c3); g.caja(-28, 28, 28, 35, 0, 0); } }
    }

    private void cuerpoEntero() {
        int o = oscuro(c1);
        if (gomi) { gelatina(); return; }
        if (dibujo) {
            g.guarda(); g.mueve(0, 60); g.escala(1 + .05f * p[BOCA], 1 - .04f * p[BOCA] + .012f * sen(t * 2)); g.mueve(0, -60);
            for (int i = 0; i < trazos.length; i++) { g.color(tzColor[i]); if (tzLleno[i]) g.figura(trazos[i], trazos[i].length > 12, 0); else g.linea(trazos[i], tzGrueso[i]); }
            g.regresa(); return;
        }
        if (forma.equals("radio")) {
            g.color(0xFF9AA8C4); g.arco(0, -34, 42, 26, 180, 180, 6); g.linea(new float[]{40, -36, 62, -78 + 3 * sen(t * 5)}, 3); g.color(c3); g.ovalo(62, -80 + 3 * sen(t * 5), 4, 4, 0);
            g.tono(-20, -20, 120, claro(c1), c1); g.caja(-66, -42, 66, 60, 16, 0); g.color(o); g.caja(-58, 26, 58, 54, 9, 0);
            float z = baile.isEmpty() ? 1 : 1 + .14f * (float) Math.exp(-4 * (latido % 1)); for (int k = -1; k <= 1; k += 2) { g.color(c2); g.ovalo(k * 40, 40, 13, 13, 0); g.color(0xFF172038); g.ovalo(k * 40, 40, 9 * z, 9 * z, 0); g.color(c3); g.ovalo(k * 40, 40, 3.5f * z, 3.5f * z, 0); }
            for (int i = 0; i < 7; i++) { float a = baile.isEmpty() ? 4 : 4 + 14 * Math.abs(sen(latido * 3 + i * 1.7f)); g.color(i % 2 == 0 ? c2 : c3); g.caja(-22 + i * 6.6f, 51 - a, -18 + i * 6.6f, 51, 1.5f, 0); }
        } else if (forma.equals("casete")) {
            g.tono(-20, -20, 120, claro(c1), c1); g.caja(-68, -40, 68, 58, 12, 0); g.color(0xFFF7F1E1); g.caja(-58, -31, 58, 32, 8, 0); g.color(c2); g.caja(-58, 20, 58, 25, 0, 0); g.color(c3); g.caja(-58, 25, 58, 30, 0, 0);
            g.color(o); g.figura(new float[]{-34, 58, -28, 40, 28, 40, 34, 58}, false, 0); for (int k = -1; k <= 1; k += 2) { g.guarda(); g.mueve(k * 12, 49); g.gira(t * (baile.isEmpty() ? 60 : 240)); g.color(0xFFF7F1E1); g.ovalo(0, 0, 6.5f, 6.5f, 0); g.color(o); g.linea(new float[]{-6, 0, 6, 0}, 2); g.linea(new float[]{0, -6, 0, 6}, 2); g.regresa(); }
        } else if (forma.equals("estrella")) {
            float[] q = new float[20]; for (int i = 0; i < 10; i++) { double a = i * .6283185 - 1.5708; float r = i % 2 == 0 ? 78 : 46; q[i * 2] = r * cos(a); q[i * 2 + 1] = 6 + r * sen(a); } g.color(c2); g.figura(q, true, 9); g.tono(-10, -16, 100, claro(c1), c1); g.figura(q, true, 0);
        } else if (forma.equals("nube")) { g.tono(-10, -20, 110, 0xFFFFFFFF, c1); g.ovalo(-34, 16, 30, 28, 0); g.ovalo(34, 16, 30, 28, 0); g.ovalo(-14, -14, 32, 32, 0); g.ovalo(20, -8, 28, 28, 0); g.caja(-52, 10, 52, 46, 20, 0); g.ovalo(0, 8, 42, 34, 0); }
        else if (forma.equals("planeta")) { g.color(c3); g.guarda(); g.mueve(0, 6); g.gira(-16); g.arco(0, 0, 82, 21, 180, 180, 8); g.regresa(); g.tono(-16, -16, 96, claro(c1), c1); g.ovalo(0, 6, 54, 54, 0); g.color(alfa(c2, .7f)); g.ovalo(-28, 34, 9, 6, 0); g.ovalo(30, -26, 10, 8, 0); g.ovalo(33, 30, 6, 5, 0); g.color(c3); g.guarda(); g.mueve(0, 6); g.gira(-16); g.arco(0, 12, 82, 21, 14, 152, 8); g.regresa(); }
        else if (forma.equals("gota")) { g.tono(-12, -6, 90, claro(c1), c1); g.figura(new float[]{0, -74, 18, -40, 40, -4, 46, 26, 28, 54, 0, 62, -28, 54, -46, 26, -40, -4, -18, -40}, true, 0); g.color(0x88FFFFFF); g.arco(0, 14, 34, 38, 150, 50, 5); }
        else if (forma.equals("fantasma")) { float[] q = new float[]{-42, 60, -46, 10, -40, -32, 0, -58, 40, -32, 46, 10, 42, 60, 28, 50 + 5 * sen(t * 4), 14, 62, 0, 50 + 5 * sen(t * 4 + 1), -14, 62, -28, 50 + 5 * sen(t * 4 + 2)}; g.tono(-12, -20, 100, 0xFFFFFFFF, c1); g.figura(q, true, 0); }
        else if (forma.equals("cactus")) { g.color(c1); g.linea(new float[]{0, -30, 0, 46}, 74); g.color(o); for (int i = -1; i <= 1; i++) g.linea(new float[]{i * 20, -44 + Math.abs(i) * 8, i * 20, 58}, 2); g.color(claro(c1)); for (int i = 0; i < 10; i++) { float ax = i % 2 == 0 ? -37 : 37, ay = -30 + i / 2 * 20; g.linea(new float[]{ax, ay, ax * 1.17f, ay - 3}, 2.4f); } g.color(c2); for (int i = 0; i < 5; i++) g.ovalo(16 + 7 * cos(i * 1.257), -68 + 7 * sen(i * 1.257), 5.5f, 5.5f, 0); g.color(c3); g.ovalo(16, -68, 4.5f, 4.5f, 0); }
        else if (forma.equals("taza")) { for (int i = -1; i <= 1; i++) { g.color(0x77FFFFFF); float y = 5 * sen(t * 2 + i); g.linea(new float[]{i * 17, -46, i * 17 + y, -58, i * 17 - y, -70}, 4); } g.color(c1); g.arco(54, 8, 17, 20, -90, 180, 9); g.tono(-14, -10, 100, claro(c1), c1); g.figura(new float[]{-52, -38, 52, -38, 47, 40, 32, 60, -32, 60, -47, 40}, false, 0); g.color(c2); g.ovalo(0, -38, 52, 10, 0); g.color(0xFF5A3424); g.ovalo(0, -38, 44, 7, 0); }
        else if (forma.equals("foco")) { g.color(0xFF9AA8C4); g.caja(-20, 40, 20, 62, 6, 0); g.color(0xFF6D7A97); for (int i = 0; i < 2; i++) g.linea(new float[]{-20, 47 + i * 8, 20, 47 + i * 8}, 2.5f); g.color(alfa(c3, .25f + .15f * sen(t * 3))); g.ovalo(0, -8, 66, 66, 0); g.tono(-8, -20, 80, 0xFFFFFFF0, c1); g.ovalo(0, -8, 50, 50, 0); }
        else if (forma.equals("clip")) {
            // Clip de oficina ORIGINAL (no es Clippy): alambre metálico en dos vueltas, con un brillo.
            float w1 = baile.isEmpty() ? 0 : 2 * sen(t * 4); // se mece suave
            g.color(oscuro(c1)); g.caja(-22, -52, 22, 58, 22, 10);
            g.color(c1); g.caja(-22, -52, 22, 58, 22, 6.5f);
            g.color(c1); g.caja(-10 + w1, -34, 12 + w1, 30, 11, 6.5f);
            g.color(alfa(0xFFFFFFFF, .55f)); g.linea(new float[]{-15, -38, -15, 36}, 2.5f);
            g.color(c3); g.ovalo(0, 56, 5, 5, 0);
        }
        else if (forma.equals("gel")) {
            // Gelatina que ondula y cambia de forma (ORIGINAL, no es el Flubber de la película).
            int n = 16; float[] q = new float[n * 2];
            for (int i = 0; i < n; i++) { double a = i * 2 * Math.PI / n; float rr = 44 + 8 * sen(t * 2.2f + i * 1.3f) + 5 * sen(t * 3.3f + i * 0.7f); q[i * 2] = rr * cos(a); q[i * 2 + 1] = 10 + rr * 0.9f * sen(a); }
            g.tono(-14, -16, 92, claro(c1), c1); g.figura(q, true, 0);
            g.color(alfa(0xFFFFFFFF, .4f)); g.ovalo(-16, -10, 15, 10, 0);
        }
        else if (retrato) {
            // Modo retrato: muestra la foto recortada en círculo. Si no hay foto, un círculo sobrio para reservar el lugar.
            if (retratoImg != null) { g.imagen(retratoImg, 0, 6, 54); g.color(alfa(0xFFFFFFFF, .14f)); g.ovalo(0, 6, 54, 54, 2.5f); }
            else { g.tono(-14, -14, 95, claro(c1), c1); g.ovalo(0, 6, 52, 52, 0); g.color(alfa(0xFFFFFFFF, .7f)); g.ovalo(0, -4, 12, 12, 0); g.arco(0, 30, 22, 22, 200, 140, 4); }
        }
        else { g.tono(-14, -14, 90, claro(c1), c1); g.ovalo(0, 6, 52, 52, 0); }
    }

    private void cara() {
        if (dibujo && suCara) return;
        float y = caraY, s = gomi ? 1.72f : ojos.equals("grandes") ? 1.35f : 1.12f, x = (gomi ? 20.5f : forma.equals("robot") ? 17 : 16) * (s > 1 ? 1.08f : 1), ab = Math.max(0, p[OJO]), yo = y - 6;
        boolean rob = forma.equals("robot"), sol = lentes.equals("sol");
        for (int k = -1; k <= 1; k += 2) {
            float r = 11 * s, ox = k * x, oy = yo;
            if (sol) continue;
            if (ab < .3f) { g.color(rob ? c2 : 0xFF251B3A); g.arco(ox, oy + 1, r * .8f, r * .5f, baile.isEmpty() && modo == DORMIDO ? 0 : 180, 180, 3.6f); continue; }
            if (ojos.equals("pixel") || rob) { g.color(c2); g.caja(ox - r * .75f, oy - r * ab, ox + r * .75f, oy + r * ab, ojos.equals("pixel") ? 1 : r * .5f, 0); g.color(0xCCFFFFFF); g.caja(ox - r * .4f, oy - r * .6f * ab, ox - r * .05f, oy - r * .1f * ab, 1, 0); continue; }
            if (ojos.equals("felices") && modo != OYENDO) { g.color(0xFF251B3A); g.arco(ox, oy + 3, r * .85f, r * .9f, 180, 180, 4); continue; }
            g.color(0xFFFFFFFF); g.ovalo(ox, oy, r, r * ab, 0);
            float px = ox + p[MX] * r * .38f, py = oy + p[MY] * r * .38f + (gomi ? 1.6f * sen(t * 6 + k) : 0), pr = r * (gomi ? .68f : .62f);
            g.color(0xFF1B1530); g.ovalo(px, py, pr, pr * Math.min(1, ab), 0); g.color(0xFFFFFFFF); g.ovalo(px - pr * .34f, py - pr * .38f, pr * .34f, pr * .34f, 0); g.color(0xAAFFFFFF); g.ovalo(px + pr * .36f, py + pr * .38f, pr * .17f, pr * .17f, 0); if (gomi) { g.color(0x553C9BFF); g.arco(px, py, pr * .72f, pr * .72f, 25, 130, pr * .22f); }
            if (ojos.equals("pestanas")) { g.color(0xFF251B3A); for (int i = 0; i < 3; i++) { double a = -1.57 + k * (.35 + i * .38); g.linea(new float[]{ox + r * cos(a), oy + r * sen(a), ox + (r + 6) * cos(a), oy + (r + 6) * sen(a)}, 2.4f); } }
        }
        if (gomi) { g.color(oscuro(piel())); float e = modo == OYENDO ? -4 : modo == PENSANDO ? 2 : 0; for (int k = -1; k <= 1; k += 2) g.linea(new float[]{k * (x + 8), yo - 25 + e * (k > 0 ? 1.6f : 1), k * (x - 5), yo - 28 - e}, 4); }
        if (lentes.equals("estrella")) { for (int k = -1; k <= 1; k += 2) { float[] z = new float[20]; for (int i = 0; i < 10; i++) { double a = i * .6283185 - 1.5708; float r = (i % 2 == 0 ? 17.5f : 11.5f) * Math.max(1, s * .92f); z[i * 2] = k * x + r * cos(a); z[i * 2 + 1] = yo + r * sen(a); } g.color(0xFFFFE45C); g.figura(z, false, 4.4f); g.color(0x33FF4FA3); g.figura(z, false, 0); } g.color(0xFFFFE45C); g.linea(new float[]{-x + 11 * s, yo - 2, x - 11 * s, yo - 2}, 4); }
        else if (!lentes.isEmpty()) { g.color(sol ? 0xFF10131F : 0xFF1E2742); for (int k = -1; k <= 1; k += 2) { float r = 12 * s + 2; if (sol) g.caja(k * x - r, yo - r * .72f, k * x + r, yo + r * .72f, 6, 0); else g.ovalo(k * x, yo, r + 1, r + 1, 3.4f); } g.linea(new float[]{-x + 9 * s, yo - 2, x - 9 * s, yo - 2}, 3.4f); if (sol) { g.color(0x66FFFFFF); for (int k = -1; k <= 1; k += 2) g.linea(new float[]{k * x - 6, yo + 3, k * x + 1, yo - 5}, 3); } }
        if (persona && !cejas.equals("no")) { g.color(mezcla(cpelo, 0xFF101428, .25f)); float gr = cejas.equals("gruesas") ? 5 : cejas.equals("finas") ? 2.6f : 3.8f, e = modo == OYENDO ? -3 : modo == PENSANDO ? 2 : 0; for (int k = -1; k <= 1; k += 2) g.linea(new float[]{k * (x - 8), yo - 17 + (k > 0 ? e : -e * .3f), k * (x + 2), yo - 20 + e, k * (x + 9), yo - 16 + e}, gr); }
        // Cachetes y boca
        if (!rob) { g.color(alfa(gomi ? 0xFFFF3B6B : 0xFFFF6B8A, .38f)); float cx = gomi ? x + 13 : x + 15 * s, cy = gomi ? y + 15 : y + 9; for (int k = -1; k <= 1; k += 2) { g.ovalo(k * cx, cy, gomi ? 9 : 7, gomi ? 6.5f : 4.5f, 0); } if (gomi) { g.color(0x66FFFFFF); for (int k = -1; k <= 1; k += 2) g.ovalo(k * cx - 3, cy - 2, 2.4f, 1.6f, 0); } }
        float by = y + (gomi ? 17 : entero ? 15 : rob ? 13 : 19), a = Math.max(0, p[BOCA]), bw = (gomi ? 12.5f : 12) * (1 - .2f * a);
        if (forma.equals("buho")) { g.color(c3); g.figura(new float[]{-7, y + 5, 7, y + 5, 0, y + 16 + 5 * a}, false, 0); if (a > .2f) { g.color(0xFF5A1730); g.ovalo(0, y + 17 + 3 * a, 4, 4 * a, 0); } return; }
        if (rob) { g.color(c3); for (int i = -3; i <= 3; i++) { float z = 1.6f + 7 * a * Math.abs(sen(t * 14 + i * 1.3f)); g.caja(i * 5 - 1.7f, by - z, i * 5 + 1.7f, by + z, 1.5f, 0); } return; }
        if (a > .12f) {
            float bh = 3 + 13 * a; g.color(0xFF5A1238); g.figura(new float[]{-bw, by - 2, 0, by - 1, bw, by - 2, bw * .72f, by + bh * .8f, 0, by + bh, -bw * .72f, by + bh * .8f}, true, 0); g.color(0xFFFF7B9C); g.ovalo(0, by + bh * .72f, bw * .5f, bh * .24f, 0); if (gomi) { g.color(0xFFFFFFFF); g.caja(-3.6f, by - 1.5f, 3.6f, by + 3.4f, 1.8f, 0); }
        } else { g.color(0xFF4A1A3C); if (boca.equals("linea")) g.linea(new float[]{-8, by + 2, 8, by + 2}, 3.4f); else g.arco(0, by - 4, bw, boca.equals("risa") || gomi ? 12 : 8, 18, 144, 3.8f); if (gomi && modo != DORMIDO) { g.color(0xFFFFFFFF); g.caja(-3.2f, by + 6.5f, 3.2f, by + 11, 1.8f, 0); if (modo == OYENDO || modo == PENSANDO) { g.color(0xFFFF7B9C); g.ovalo(8.5f, by + 7.5f, 4.4f, 4, 0); } } }
    }
    private void sombrero() {
        float y = gomi ? -46 : forma.equals("radio") || forma.equals("casete") ? -40 : forma.equals("estrella") ? -48 : forma.equals("gota") ? -52 : forma.equals("cactus") ? -60 : forma.equals("fantasma") ? -52 : forma.equals("nube") ? -40 : forma.equals("taza") ? -46 : entero ? dibujo ? -62 : -48 : persona ? caraY - altoCara() + 7 : caraY - 37, r = gomi || !entero ? 40 : 34;
        if (forma.equals("robot")) y = caraY - 34;
        if (cabeza.equals("gorra")) { g.color(c3); g.figura(new float[]{-r * .8f, y + 6, -r * .66f, y - 18, 0, y - 28, r * .66f, y - 18, r * .8f, y + 6}, true, 0); g.color(oscuro(c3)); g.linea(new float[]{0, y + 5, r * 1.3f, y + 8}, 8); g.ovalo(0, y - 26, 4, 3, 0); }
        else if (cabeza.equals("sombrero")) { g.color(c3); g.ovalo(0, y + 3, r * 1.75f, 12, 0); g.color(oscuro(c3)); g.arco(0, y + 3, r * 1.66f, 9, 10, 160, 3); g.color(c3); g.figura(new float[]{-r * .62f, y + 2, -r * .36f, y - 32, r * .36f, y - 32, r * .62f, y + 2}, true, 0); g.color(c2); g.linea(new float[]{-r * .56f, y - 5, 0, y - 1, r * .56f, y - 5}, 6); }
        else if (cabeza.equals("vaquero")) { g.color(0xFF8A5A33); g.figura(new float[]{-r * 1.5f, y - 10, -r * .7f, y + 6, r * .7f, y + 6, r * 1.5f, y - 10, r * .6f, y + 1, -r * .6f, y + 1}, true, 0); g.linea(new float[]{-r * .8f, y + 2, r * .8f, y + 2}, 9); g.figura(new float[]{-r * .62f, y + 2, -r * .52f, y - 28, 0, y - 20, r * .52f, y - 28, r * .62f, y + 2}, true, 0); g.color(c3); g.linea(new float[]{-r * .58f, y - 4, r * .58f, y - 4}, 5); }
        else if (cabeza.equals("corona")) { g.color(0xFFFFC93C); g.figura(new float[]{-r * .66f, y + 6, -r * .78f, y - 22, -r * .36f, y - 7, 0, y - 28, r * .36f, y - 7, r * .78f, y - 22, r * .66f, y + 6}, false, 0); g.color(c2); g.ovalo(0, y - 3, 4.5f, 4.5f, 0); }
        else if (cabeza.equals("mono")) { g.color(c3); g.figura(new float[]{r * .5f, y + 2, r * .06f, y - 13, r * .1f, y + 16}, true, 0); g.figura(new float[]{r * .5f, y + 2, r * .94f, y - 13, r * .9f, y + 16}, true, 0); g.color(oscuro(c3)); g.ovalo(r * .5f, y + 2, 6, 6, 0); }
        else if (cabeza.equals("flor")) { g.color(c3); for (int i = 0; i < 6; i++) g.ovalo(r * .6f + 9 * cos(i * 1.047), y + 4 + 9 * sen(i * 1.047), 6.5f, 6.5f, 0); g.color(0xFFFFFFFF); g.ovalo(r * .6f, y + 4, 5.5f, 5.5f, 0); }
        else if (cabeza.equals("audifonos")) { float cy = entero ? caraY - 4 : caraY, ex = entero ? w + 2 : 48; g.color(0xFF232B45); g.arco(0, cy, ex, cy - y + 14, 180, 180, 7); for (int k = -1; k <= 1; k += 2) { g.color(c3); g.caja(k * ex - 8, cy - 14, k * ex + 8, cy + 14, 7, 0); g.color(oscuro(c3)); g.caja(k * ex - 4, cy - 8, k * ex + 4, cy + 8, 4, 0); } }
        else if (cabeza.equals("antena")) { g.color(0xFF9AA8C4); for (int k = -1; k <= 1; k += 2) { float o = 5 * sen(t * 4 + k); g.linea(new float[]{k * 12, y + 4, k * 22 + o, y - 24}, 3.4f); g.color(c3); g.ovalo(k * 22 + o, y - 26, 6, 6, 0); g.color(0xFF9AA8C4); } }
        else if (cabeza.equals("mohicana")) { for (int i = 0; i < 7; i++) { float a = -54 + i * 18, h1 = 27 + 5 * sen(t * 8 + i) - Math.abs(i - 3) * 3; g.color(i % 2 == 0 ? 0xFFFF2E6E : 0xFFFF7A3D); g.guarda(); g.mueve(0, y + 26); g.gira(a * .62f); g.figura(new float[]{-7, -22, 7, -22, 1 + 3 * sen(t * 6 + i), -24 - h1}, false, 0); g.regresa(); } }
        else if (cabeza.equals("fedora")) { boolean cl = ropa.equals("salsa"); int c = cl ? 0xFFF8F9FF : 0xFF23253A; g.color(c); g.guarda(); g.mueve(0, y + 3); g.gira(-7); g.ovalo(0, 0, r * 1.22f, 8, 0); g.figura(new float[]{-r * .74f, 0, -r * .6f, -27, -r * .2f, -24, 0, -20, r * .2f, -24, r * .6f, -27, r * .74f, 0}, true, 0); g.color(cl ? 0xFFE5233F : ropa.equals("bachata") ? 0xFFFF6FB1 : 0xFF8FA6E8); g.linea(new float[]{-r * .62f, -4, 0, -1.5f, r * .62f, -4}, 6.5f); g.regresa(); }
        else if (cabeza.equals("vueltiao")) { g.color(0xFFF3E6C4); g.ovalo(0, y + 3, r * 1.7f, 12.5f, 0); g.color(0xFF2B2118); g.ovalo(0, y + 3, r * 1.42f, 9.6f, 2.6f); for (int i = 0; i < 14; i++) { double a = i * .4488; g.ovalo(r * 1.56f * cos(a), y + 3 + 11 * sen(a), 2.4f, 1.6f, 0); } g.color(0xFFF3E6C4); g.figura(new float[]{-r * .66f, y + 2, -r * .52f, y - 27, 0, y - 31, r * .52f, y - 27, r * .66f, y + 2}, true, 0); g.color(0xFF2B2118); g.linea(new float[]{-r * .55f, y - 5, 0, y - 2, r * .55f, y - 5}, 3.4f); g.linea(new float[]{-r * .48f, y - 14, 0, y - 11, r * .48f, y - 14}, 2.6f); }
        else if (cabeza.equals("gorro")) { g.color(0xFFFFB703); g.figura(new float[]{-r * .98f, y + 11, -r * .8f, y - 14, 0, y - 27, r * .8f, y - 14, r * .98f, y + 11}, true, 0); g.color(0xFFD98F00); g.linea(new float[]{-r * .82f, y + 6, 0, y + 1, r * .82f, y + 6}, 10); g.color(0xFFFFE3A0); g.ovalo(4 * sen(t * 5), y - 28, 7.5f, 7.5f, 0); }
        else if (cabeza.equals("copete")) { g.color(c3); g.figura(new float[]{-r * .7f, y + 9, -r * .74f, y - 14, -4, y - 30, r * .8f, y - 26, r * .4f, y - 9, r * .7f, y + 6}, true, 0); }
    }
    private void pescuezo() {
        float y = gomi ? 39 : entero ? 40 : 4; int c = c3;
        if (entero && (forma.equals("radio") || forma.equals("casete"))) y = 62;
        if (cuello.equals("corbata")) { g.color(c); g.figura(new float[]{-6, y, 6, y, 4, y + 8, -4, y + 8}, false, 0); g.figura(new float[]{-4, y + 8, 4, y + 8, 9, y + 32, 0, y + 40, -9, y + 32}, false, 0); }
        else if (cuello.equals("mono")) { g.color(c); g.figura(new float[]{0, y + 4, -19, y - 6, -19, y + 14}, false, 0); g.figura(new float[]{0, y + 4, 19, y - 6, 19, y + 14}, false, 0); g.color(oscuro(c)); g.ovalo(0, y + 4, 5, 5, 0); }
        else if (cuello.equals("bufanda")) { g.color(c); g.linea(new float[]{-24, y, 0, y + 6, 24, y}, 12); float o = 5 * sen(t * 3); g.linea(new float[]{17, y + 4, 21 + o, y + 32}, 11); g.color(oscuro(c)); g.linea(new float[]{15 + o, y + 32, 27 + o, y + 32}, 3); }
        else if (cuello.equals("cadena")) { g.color(0xFFFFC93C); for (int i = 0; i <= 10; i++) { double a = 3.1416 * i / 10; g.ovalo(27 * cos(a), y - 6 + 22 * sen(a) + (i == 5 ? 0 : 0), 3.6f, 3.6f, 0); } estrella(0, y + 22, 7, 0xFFFFE9A0); }
        else if (cuello.equals("paliacate")) { g.color(0xFFE5233F); g.linea(new float[]{-25, y - 5, 0, y + 2, 25, y - 5}, 8); g.figura(new float[]{-13, y, 13, y, 2 + 3 * sen(t * 4), y + 21}, false, 0); g.color(0xFFFFFFFF); for (int i = -1; i <= 1; i++) g.ovalo(i * 7, y + 5 - Math.abs(i) * 2, 1.5f, 1.5f, 0); }
        else if (cuello.equals("collar")) { g.color(0xFFFFC93C); g.arco(0, y - 3, 22, 16, 10, 160, 4); g.ovalo(0, y + 15, 8, 8, 0); g.color(0xFFB57C00); g.ovalo(0, y + 15, 4.5f, 4.5f, 2); }
    }
    private void enMano() {
        String m = rol == 0 && mano.isEmpty() && modo == ESPERA && (baile.equals("balada") || baile.equals("pop")) ? "microfono" : rol == 0 && mano.isEmpty() && modo == ESPERA && baile.equals("rock") ? "guitarra" : mano;
        float x = manoDX, y = manoDY;
        if (m.equals("microfono")) { g.guarda(); g.mueve(x, y); g.gira(-28); g.color(0xFF232B45); g.linea(new float[]{0, 6, 0, -12}, 6.5f); g.color(0xFFB9C4DB); g.ovalo(0, -18, 8, 8.5f, 0); g.color(0xFF6D7A97); g.linea(new float[]{-7, -18, 7, -18}, 1.4f); g.regresa(); }
        else if (m.equals("maracas")) for (int k = -1; k <= 1; k += 2) { g.guarda(); g.mueve(k < 0 ? manoIX : x, k < 0 ? manoIY : y); g.gira(k * 18 + 12 * sen(t * 18)); g.color(0xFF8A5A33); g.linea(new float[]{0, 6, 0, -12}, 5); g.color(c3); g.ovalo(0, -22, 10, 12, 0); g.color(c2); g.linea(new float[]{-9, -22, 9, -22}, 4); g.regresa(); }
        else if (m.equals("guitarra")) { g.guarda(); g.mueve(4, 44); g.gira(-24); g.color(0xFF5A3424); g.linea(new float[]{-20, 0, -76, 0}, 6.5f); g.color(0xFF3A2116); g.caja(-88, -6, -72, 6, 3, 0); g.color(c3); g.ovalo(2, 0, 21, 18, 0); g.ovalo(-17, 0, 14, 13, 0); g.color(0xFF2B1810); g.ovalo(-8, 0, 6, 6, 0); g.color(0xCCFFFFFF); for (int i = -1; i <= 1; i++) g.linea(new float[]{-74, i * 1.7f, 12, i * 1.7f}, .8f); g.regresa(); g.color(manos()); g.ovalo(manoIX, manoIY, 9, 9, 0); g.ovalo(x, y, 9, 9, 0); }
        else if (m.equals("trompeta")) { g.guarda(); g.mueve(x, y); g.gira(-12); g.color(0xFFFFC93C); g.linea(new float[]{-22, 0, 24, 0}, 6); g.figura(new float[]{20, -3, 42, -15, 42, 15, 20, 3}, false, 0); g.color(0xFFB57C00); for (int i = 0; i < 3; i++) g.linea(new float[]{-6 + i * 8, 0, -6 + i * 8, -9}, 3.4f); g.regresa(); }
        else if (m.equals("luces")) for (int k = -1; k <= 1; k += 2) { float hx = k < 0 ? manoIX : x, hy = k < 0 ? manoIY : y; int c = k < 0 ? 0xFF5CFFE0 : 0xFFFF4FD8; g.color(alfa(c, .3f)); g.linea(new float[]{hx, hy, hx + k * 7, hy - 25}, 13); g.color(mezcla(c, 0xFFFFFFFF, .45f)); g.linea(new float[]{hx, hy + 3, hx + k * 7, hy - 25}, 5.5f); }
        else if (m.equals("rosa")) { g.color(0xFF2E9E57); g.linea(new float[]{x, y + 12, x, y - 16}, 3); g.ovalo(x + 5, y - 5, 5, 2.6f, 0); g.color(0xFFE5233F); g.ovalo(x, y - 21, 8, 7.5f, 0); g.color(0xFFB31432); g.arco(x, y - 21, 4.4f, 4, 200, 250, 2); }
        else if (m.equals("saxofon")) { g.guarda(); g.mueve(x - 4, y - 4); g.gira(8); g.color(0xFFFFC93C); g.linea(new float[]{-20, -30, -8, -30, -2, 18, 8, 26, 18, 18}, 7.5f); g.figura(new float[]{12, 19, 24, 21, 32, -3, 12, -1}, false, 0); g.color(0xFFB57C00); g.ovalo(22, -2, 10, 3.6f, 0); for (int i = 0; i < 3; i++) g.ovalo(-6 + i * 1.4f, -14 + i * 10, 3, 3, 0); g.regresa(); g.color(manos()); g.ovalo(x, y, 8, 8, 0); }
        else if (m.equals("flor")) { g.color(0xFF2E9E57); g.linea(new float[]{x, y + 12, x, y - 14}, 3.4f); g.color(c3); for (int i = 0; i < 6; i++) g.ovalo(x + 7 * cos(i * 1.047), y - 20 + 7 * sen(i * 1.047), 5, 5, 0); g.color(0xFFFFFFFF); g.ovalo(x, y - 20, 4.4f, 4.4f, 0); }
    }
    /** La laptop va enfrente: se ve la tapa por atras y la luz de la pantalla le da en la cara. */
    private void compu() {
        g.color(alfa(0xFFBFF3FF, .16f + .05f * sen(t * 7))); g.figura(new float[]{-34, 40, 34, 40, 46, -20, -46, -20}, false, 0);
        g.color(0xFF7D89A6); g.caja(-46, 74, 46, 82, 4, 0);
        g.color(0xFFC9D3E8); g.caja(-40, 38, 40, 76, 6, 0); g.color(0xFFA9B6D1); g.caja(-40, 70, 40, 76, 3, 0);
        g.color(c3); g.ovalo(0, 56, 7, 7, 0); g.color(0xFFFFFFFF); g.ovalo(0, 56, 3, 3, 0);
    }
    /** Libreta y lapiz; los renglones se van llenando. */
    private void libreta() {
        g.guarda(); g.mueve(2, 45); g.gira(-7); g.color(0xFFFFB703); g.caja(-24, -20, 24, 24, 4, 0); g.color(0xFFFFFFFF); g.caja(-21, -15, 21, 21, 2, 0);
        float k = t * .9f % 4; g.color(0xFF4C6FB5); for (int i = 0; i < 4; i++) { float l = Math.max(0, Math.min(1, k - i)); if (l > 0) g.linea(new float[]{-16, -9 + i * 8, -16 + 32 * l, -9 + i * 8 + (l < 1 ? 1.3f * sen(t * 30) : 0)}, 2.4f); }
        g.color(0xFF6D7A97); for (int i = -2; i <= 2; i++) g.linea(new float[]{i * 9, -23, i * 9, -16}, 2.4f);
        g.regresa();
        float a = rad(p[AD]), b = rad(p[BD]), lb = gomi ? 21 : 26, x = w - (gomi ? 4 : 2) + lb * sen(a) + lb * sen(b), y = hombroY + lb * cos(a) + lb * cos(b);
        g.color(0xFFFF6B3D); g.linea(new float[]{x + 9, y - 20, x - 5, y + 6}, 5); g.color(0xFFFFE3B8); g.linea(new float[]{x - 5, y + 6, x - 7, y + 10}, 4); g.color(0xFF1B1530); g.ovalo(x - 8, y + 11.5f, 1.8f, 1.8f, 0);
    }
    private void notas() {
        for (int i = 0; i < 3; i++) { float u = (t * .42f + i * .333f) % 1, x = (i - 1) * 58 + 12 * sen(t * 2 + i * 2) + (i == 1 ? 34 : 0), y = -30 - 78 * u, a = 1 - Math.abs(2 * u - 1); g.color(alfa(i == 0 ? c2 : i == 1 ? c3 : claro(c1), a)); g.ovalo(x, y, 6, 4.6f, 0); g.linea(new float[]{x + 5, y - 1, x + 5, y - 19}, 2.6f); g.linea(new float[]{x + 5, y - 19, x + 13, y - 14}, 3.4f); }
    }
    private void zetas() { for (int i = 0; i < 3; i++) { float u = (t * .3f + i * .333f) % 1, s = 4 + 5 * u, x = 42 + 22 * u, y = -58 - 44 * u; g.color(alfa(0xFFFFFFFF, .8f * (1 - u))); g.linea(new float[]{x - s, y - s, x + s, y - s, x - s, y + s, x + s, y + s}, 2.6f); } }
    /** Buscando: puntitos que salen de la laptop y, a ratos, una idea. */
    private void ideas() {
        for (int i = 0; i < 3; i++) { g.color(alfa(c2, .35f + .65f * Math.max(0, sen(t * 5 - i * .9f)))); g.ovalo(56 + i * 13, -62 - i * 9, 4 + i * 1.5f, 4 + i * 1.5f, 0); }
        if (t % 6 > 4.9f) { g.color(0xFFFFE45C); g.ovalo(-62, -72, 11, 11, 0); g.color(0xFF9AA8C4); g.caja(-67, -61, -57, -54, 2, 0); g.color(0xAAFFE45C); for (int i = 0; i < 5; i++) { double a = 3.14 + i * .785; g.linea(new float[]{-62 + 16 * cos(a), -72 + 16 * sen(a), -62 + 22 * cos(a), -72 + 22 * sen(a)}, 2.6f); } }
    }
    /** Piezas que pidio al diseñarlo: circulos, cajas, triangulos y lineas pegados a la cabeza o al cuerpo. */
    private void extras(String donde) {
        for (int i = 0; extras != null && i < extras.length(); i++) {
            JSONObject e = extras.optJSONObject(i);
            if (e == null || !donde.equals(e.optString("p"))) continue;
            float an = (float) e.optDouble("w", 10) / 2, al = (float) e.optDouble("h", 10) / 2; String f = e.optString("f");
            g.guarda(); g.mueve((float) e.optDouble("x"), (donde.equals("cabeza") ? caraY : 36) + (float) e.optDouble("y")); g.gira((float) e.optDouble("g")); g.color(tinta(e.optString("c"), c3));
            if (f.equals("caja")) g.caja(-an, -al, an, al, Math.min(an, al) * .3f, 0); else if (f.equals("triangulo")) g.figura(new float[]{-an, al, 0, -al, an, al}, false, 0); else if (f.equals("linea")) g.linea(new float[]{-an, 0, an, 0}, Math.max(2, al * 2)); else g.ovalo(0, 0, an, al, 0);
            g.regresa();
        }
    }
    private static float rad(float a) { return a * .0174533f; }
    private static float sen(double v) { return (float) Math.sin(v); }
    private static float cos(double v) { return (float) Math.cos(v); }
}
