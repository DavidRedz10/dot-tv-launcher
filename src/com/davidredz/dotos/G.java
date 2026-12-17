package com.davidredz.dotos;

/** Lo mínimo que la interfaz necesita para dibujarse: Android en el TV, Java2D en la vista previa. */
public interface G {
    int SANS = 0, DOT = 1, DOT_BOLD = 2;
    void rect(float x, float y, float w, float h, float r, int color);
    void stroke(float x, float y, float w, float h, float r, int color, float width, boolean dashed);
    /** Puntos del fondo, cada "step" desde (x0, y0) hasta llenar el lienzo. */
    void grid(float x0, float y0, float step, float r, int color);
    void circle(float cx, float cy, float r, int color);
    void line(float x1, float y1, float x2, float y2, int color, float width);
    void text(String s, float x, float baseline, float size, int font, int color);
    float measure(String s, float size, int font);
    /** Figura del icono de la app, de un solo color, centrada en el cuadro. */
    void icon(String pkg, float x, float y, float size, int color);
    /** Carátula de lo que suena, en blanco y negro. No dibuja nada si no hay. */
    void cover(float x, float y, float size);
}
