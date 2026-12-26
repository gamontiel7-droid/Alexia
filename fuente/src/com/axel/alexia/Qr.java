package com.axel.alexia;

/** Dibuja un codigo QR (texto normal, correccion media, versiones 1 a 10). Sin librerias, para no pesar. */
public final class Qr {
    // por version: codigos de correccion por bloque, bloques cortos, datos del corto, bloques largos
    private static final int[][] M = {{10, 1, 16, 0}, {16, 1, 28, 0}, {26, 1, 44, 0}, {18, 2, 32, 0}, {24, 2, 43, 0}, {16, 4, 27, 0}, {18, 4, 31, 0}, {22, 2, 38, 2}, {22, 3, 36, 2}, {26, 4, 43, 1}};
    private static final int[][] CENTROS = {{}, {6, 18}, {6, 22}, {6, 26}, {6, 30}, {6, 34}, {6, 22, 38}, {6, 24, 42}, {6, 26, 46}, {6, 28, 50}};
    private final int n;
    private final boolean[][] c, fijo;
    private Qr(int v) { n = 17 + 4 * v; c = new boolean[n][n]; fijo = new boolean[n][n]; }

    /** [renglon][columna], verdadero es negro; null si no cabe. */
    public static boolean[][] de(String s) {
        byte[] t;
        try { t = s.getBytes("UTF-8"); } catch (java.io.UnsupportedEncodingException e) { return null; }
        for (int v = 1; v <= 10; v++) {
            int[] m = M[v - 1];
            int total = m[1] * m[2] + m[3] * (m[2] + 1), largo = v < 10 ? 8 : 16;
            if (4 + largo + 8 * t.length > 8 * total) continue;
            byte[] d = new byte[total];
            int p = poner(d, 0, 4, 4);
            p = poner(d, p, t.length, largo);
            for (byte b : t) p = poner(d, p, b & 255, 8);
            p = Math.min(8 * total, p + 4);
            for (int i = (p + 7) / 8, k = 0; i < total; i++, k++) d[i] = (byte) (k % 2 == 0 ? 0xEC : 0x11);
            return new Qr(v).armar(v, mezclar(d, m));
        }
        return null;
    }
    private static int poner(byte[] d, int p, int v, int bits) { for (int i = bits - 1; i >= 0; i--, p++) if ((v >> i & 1) == 1) d[p / 8] |= 128 >> p % 8; return p; }

    // ---------- Correccion de errores ----------
    private static int por(int a, int b) { int r = 0; for (int i = 7; i >= 0; i--) { r = r << 1 ^ (r >> 7) * 0x11D; r ^= (b >> i & 1) * a; } return r; }
    private static int[] resto(byte[] d, int a, int z, int g) {
        int[] f = new int[g];
        f[g - 1] = 1;
        for (int i = 0, r = 1; i < g; i++, r = por(r, 2)) for (int k = 0; k < g; k++) { f[k] = por(f[k], r); if (k + 1 < g) f[k] ^= f[k + 1]; }
        int[] x = new int[g];
        for (int i = a; i < z; i++) {
            int q = (d[i] & 255) ^ x[0];
            System.arraycopy(x, 1, x, 0, g - 1);
            x[g - 1] = 0;
            for (int k = 0; k < g; k++) x[k] ^= por(f[k], q);
        }
        return x;
    }
    private static byte[] mezclar(byte[] d, int[] m) {
        int b = m[1] + m[3], g = m[0], p = 0;
        int[] ini = new int[b + 1];
        int[][] e = new int[b][];
        for (int i = 0; i < b; i++) { ini[i + 1] = ini[i] + m[2] + (i >= m[1] ? 1 : 0); e[i] = resto(d, ini[i], ini[i + 1], g); }
        byte[] r = new byte[d.length + b * g];
        for (int k = 0; k <= m[2]; k++) for (int i = 0; i < b; i++) if (ini[i] + k < ini[i + 1]) r[p++] = d[ini[i] + k];
        for (int k = 0; k < g; k++) for (int i = 0; i < b; i++) r[p++] = (byte) e[i][k];
        return r;
    }

    // ---------- Dibujo ----------
    private void fija(int y, int x, boolean v) { if (y >= 0 && x >= 0 && y < n && x < n) { c[y][x] = v; fijo[y][x] = true; } }
    private boolean[][] armar(int v, byte[] d) {
        for (int i = 0; i < n; i++) { fija(6, i, i % 2 == 0); fija(i, 6, i % 2 == 0); }
        int[][] q = {{3, 3}, {3, n - 4}, {n - 4, 3}};
        for (int[] o : q) for (int y = -4; y <= 4; y++) for (int x = -4; x <= 4; x++) { int k = Math.max(Math.abs(y), Math.abs(x)); fija(o[0] + y, o[1] + x, k != 2 && k != 4); }
        int[] a = CENTROS[v - 1];
        for (int i = 0; i < a.length; i++) for (int k = 0; k < a.length; k++) {
            if (i == 0 && k == 0 || i == 0 && k == a.length - 1 || i == a.length - 1 && k == 0) continue;
            for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) fija(a[i] + y, a[k] + x, Math.max(Math.abs(y), Math.abs(x)) != 1);
        }
        formato(0);
        if (v >= 7) {
            int r = v;
            for (int i = 0; i < 12; i++) r = r << 1 ^ (r >> 11) * 0x1F25;
            int z = v << 12 | r;
            for (int i = 0; i < 18; i++) { fija(n - 11 + i % 3, i / 3, (z >> i & 1) == 1); fija(i / 3, n - 11 + i % 3, (z >> i & 1) == 1); }
        }
        int p = 0;
        for (int x = n - 1; x >= 1; x -= 2) {
            if (x == 6) x = 5;
            for (int k = 0; k < n; k++) for (int j = 0; j < 2; j++) {
                int col = x - j, y = (x + 1 & 2) == 0 ? n - 1 - k : k;
                if (!fijo[y][col] && p < d.length * 8) { c[y][col] = (d[p / 8] >> 7 - p % 8 & 1) == 1; p++; }
            }
        }
        int mejor = 0, menos = Integer.MAX_VALUE;
        for (int m = 0; m < 8; m++) { tapar(m); formato(m); int w = castigo(); if (w < menos) { menos = w; mejor = m; } tapar(m); }
        tapar(mejor);
        formato(mejor);
        return c;
    }
    private void formato(int m) {
        int r = m; // correccion media: 00
        for (int i = 0; i < 10; i++) r = r << 1 ^ (r >> 9) * 0x537;
        int z = (m << 10 | r) ^ 0x5412;
        for (int i = 0; i < 15; i++) {
            boolean b = (z >> i & 1) == 1;
            if (i < 6) fija(i, 8, b); else if (i == 6) fija(7, 8, b); else if (i == 7) fija(8, 8, b); else if (i == 8) fija(8, 7, b); else fija(8, 14 - i, b);
            if (i < 8) fija(8, n - 1 - i, b); else fija(n - 15 + i, 8, b);
        }
        fija(n - 8, 8, true);
    }
    private void tapar(int m) {
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            if (fijo[y][x]) continue;
            int k = m == 0 ? (x + y) % 2 : m == 1 ? y % 2 : m == 2 ? x % 3 : m == 3 ? (x + y) % 3 : m == 4 ? (x / 3 + y / 2) % 2 : m == 5 ? x * y % 2 + x * y % 3 : m == 6 ? (x * y % 2 + x * y % 3) % 2 : ((x + y) % 2 + x * y % 3) % 2;
            c[y][x] ^= k == 0;
        }
    }
    private int castigo() {
        int w = 0, negros = 0;
        for (int l = 0; l < 2; l++) for (int i = 0; i < n; i++) {
            int seg = 0, h = 0;
            boolean a = false;
            for (int k = 0; k < n; k++) {
                boolean b = l == 0 ? c[i][k] : c[k][i];
                if (k > 0 && b == a) { if (++seg == 5) w += 3; else if (seg > 5) w++; } else seg = 1;
                a = b;
                h = (h << 1 | (b ? 1 : 0)) & 0x7FF;
                if (k >= 10 && (h == 0x5D0 || h == 0x05D)) w += 40;
                if (l == 0 && b) negros++;
            }
        }
        for (int y = 1; y < n; y++) for (int x = 1; x < n; x++) if (c[y][x] == c[y - 1][x] && c[y][x] == c[y][x - 1] && c[y][x] == c[y - 1][x - 1]) w += 3;
        return w + Math.abs(negros * 20 - n * n * 10) / (n * n) * 10;
    }
}
