package com.axel.alexia.estereo;

/** Lo minimo para dibujar al personaje. Asi el mismo dibujo sirve en el telefono, en el estereo y en las pruebas. */
abstract class Lienzo {
    abstract void guarda();
    abstract void regresa();
    abstract void mueve(float x, float y);
    abstract void gira(float grados);
    abstract void escala(float x, float y);
    abstract void color(int argb);
    /** El siguiente relleno va de un color al otro, del centro hacia afuera, hasta el siguiente color(). */
    abstract void tono(float x, float y, float r, int adentro, int afuera);
    /** grosor 0: relleno. */
    abstract void ovalo(float x, float y, float rx, float ry, float grosor);
    abstract void caja(float x, float y, float w, float h, float redondo, float grosor);
    abstract void linea(float[] p, float grosor);
    abstract void figura(float[] p, boolean suave, float grosor);
    abstract void arco(float x, float y, float rx, float ry, float desde, float cuanto, float grosor);
    /** Dibuja una foto (bmp) recortada en un círculo de radio r centrado en x,y. bmp puede ser null. */
    void imagen(Object bmp, float x, float y, float r) {}
}
