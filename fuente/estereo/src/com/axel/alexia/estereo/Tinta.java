package com.axel.alexia.estereo;

/** El estilo caricatura: todo con contorno de tinta hecho a mano, que tiembla tantito, colores planos y rayitas de sombra. Vale para cualquier personaje. */
final class Tinta extends Lienzo {
    static final int NEGRO = 0xFF14101F;
    private Lienzo g;
    private int color = -1, n = 0, vez = 0;
    private boolean firme = true, grande = false;
    /** cada cuanto cambia el pulso de la mano: ocho veces por segundo. */
    void de(Lienzo g, float t) { this.g = g; vez = (int) (t * 8) % 97; n = 0; }
    private float pulso(int k) { int h = (n * 73 + k * 151 + vez * 389) * 2654435 & 1023; return (h / 511.5f - 1) * .85f; }
    private void tinta() { n++; g.color(NEGRO); }
    private void vuelve() { g.color(color); }
    @Override void guarda() { g.guarda(); }
    @Override void regresa() { g.regresa(); }
    @Override void imagen(Object bmp, float x, float y, float r) { g.imagen(bmp, x, y, r); }
    @Override void mueve(float x, float y) { g.mueve(x, y); }
    @Override void gira(float a) { g.gira(a); }
    @Override void escala(float x, float y) { g.escala(x, y); }
    @Override void color(int c) { color = c; firme = (c >>> 24) > 225; grande = false; g.color(c); }
    /** Sin degradados: un solo color, como de historieta. */
    @Override void tono(float x, float y, float r, int a, int b) { int m = 0xFF000000; for (int i = 0; i < 24; i += 8) m |= (int) ((a >>> i & 255) * .38f + (b >>> i & 255) * .62f) << i; color(m); grande = true; }
    @Override void ovalo(float x, float y, float a, float b, float k) {
        if (k > 0 || !firme || Math.min(a, b) < 5) { g.ovalo(x, y, a, b, k); return; }
        boolean gr = grande && a > 24 && b > 20;
        tinta(); g.ovalo(x + pulso(1), y + pulso(2), a + 2.3f, b + 2.3f, 0); vuelve(); g.ovalo(x, y, a, b, 0);
        if (gr) { g.color(0x5514101F); for (int i = 0; i < 4; i++) { float q = .5f + i * .13f, w = (float) Math.sqrt(Math.max(0, 1 - q * q)); g.linea(new float[]{x + a * q, y + b * w * .86f, x + a * (q + .1f), y + b * w * .4f}, 1.7f); } vuelve(); }
    }
    @Override void caja(float x, float y, float a, float b, float r, float k) {
        if (k > 0 || !firme || Math.min(a - x, b - y) < 7) { g.caja(x, y, a, b, r, k); return; }
        float p = pulso(1), q = pulso(2); tinta(); g.caja(x - 2.2f + p, y - 2.2f + q, a + 2.2f + p, b + 2.2f + q, r + 2, 0); vuelve(); g.caja(x, y, a, b, r, 0);
    }
    @Override void linea(float[] p, float k) {
        if (firme && k >= 5) { float[] q = p.clone(); tinta(); for (int i = 0; i < q.length; i++) q[i] += pulso(i) * .7f; g.linea(q, k + 4.2f); vuelve(); }
        g.linea(p, k);
    }
    @Override void figura(float[] p, boolean s, float k) {
        if (firme && k == 0) { float[] q = p.clone(); tinta(); for (int i = 0; i < q.length; i++) q[i] += pulso(i) * .8f; g.figura(q, s, 4.6f); vuelve(); }
        g.figura(p, s, k);
    }
    @Override void arco(float x, float y, float a, float b, float d, float c, float k) {
        if (firme && k >= 5) { tinta(); g.arco(x, y, a, b, d, c, k + 4); vuelve(); }
        g.arco(x, y, a, b, d, c, k);
    }
}
