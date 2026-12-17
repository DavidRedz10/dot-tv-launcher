package com.davidredz.dotos;

/**
 * Convierte el icono de una app en una figura de un solo color, sin su fondo, para que todos se vean iguales.
 * Toma como fondo el color del borde del icono. Java puro, para poder probarlo en el PC.
 */
public final class Mono {
    public final int[] pixels;
    public final int width, height;

    private Mono(int[] pixels, int width, int height) {
        this.pixels = pixels;
        this.width = width;
        this.height = height;
    }

    /** argb sin premultiplicar. Devuelve blanco con transparencia, recortado a la figura; null si está vacío. */
    public static Mono from(int[] argb, int w, int h) {
        int[] count = new int[4096], red = new int[4096], green = new int[4096], blue = new int[4096];
        int best = -1;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int c = argb[y * w + x];
                if ((c >>> 24) < 200 || !edge(argb, w, h, x, y)) continue;
                int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, k = (r >> 4) << 8 | (g >> 4) << 4 | b >> 4;
                count[k]++;
                red[k] += r;
                green[k] += g;
                blue[k] += b;
                if (best < 0 || count[k] > count[best]) best = k;
            }
        if (best < 0) return null;
        int br = red[best] / count[best], bg = green[best] / count[best], bb = blue[best] / count[best];

        // Umbral de Otsu sobre la distancia al fondo: separa la figura también en fondos con degradado.
        int[] dist = new int[w * h], histogram = new int[256];
        int opaque = 0;
        for (int i = 0; i < w * h; i++) {
            int c = argb[i], r = (c >> 16 & 255) - br, g = (c >> 8 & 255) - bg, b = (c & 255) - bb;
            dist[i] = Math.min(255, (int) Math.sqrt((r * r + g * g + b * b) / 3.0 * 1.6));
            if ((c >>> 24) >= 128) {
                histogram[dist[i]]++;
                opaque++;
            }
        }
        int threshold = Math.max(40, otsu(histogram, opaque));
        int[] alpha = new int[w * h];
        int solid = 0;
        for (int i = 0; i < w * h; i++) {
            float t = Math.max(0, Math.min(1, (dist[i] - threshold + 16) / 32f));
            alpha[i] = (int) (t * (argb[i] >>> 24));
            if (alpha[i] >= 128) solid++;
        }
        // Icono de un solo color sobre transparente: la figura es su propia silueta.
        if (solid < opaque * 0.03f)
            for (int i = 0; i < w * h; i++) alpha[i] = argb[i] >>> 24;

        int left = w, top = h, right = -1, bottom = -1;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (alpha[y * w + x] > 40) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
        if (right < 0) return null;
        int cw = right - left + 1, ch = bottom - top + 1;
        int[] out = new int[cw * ch];
        for (int y = 0; y < ch; y++)
            for (int x = 0; x < cw; x++) out[y * cw + x] = alpha[(y + top) * w + x + left] << 24 | 0xFFFFFF;
        return new Mono(out, cw, ch);
    }

    /** Está cerca del borde exterior del icono (de la imagen o de la zona transparente). */
    private static boolean edge(int[] argb, int w, int h, int x, int y) {
        int d = 3;
        return x < d || y < d || x >= w - d || y >= h - d
                || (argb[y * w + x - d] >>> 24) < 40 || (argb[y * w + x + d] >>> 24) < 40
                || (argb[(y - d) * w + x] >>> 24) < 40 || (argb[(y + d) * w + x] >>> 24) < 40;
    }

    private static int otsu(int[] histogram, int total) {
        long sum = 0, below = 0;
        for (int i = 0; i < 256; i++) sum += (long) i * histogram[i];
        int count = 0, best = 0;
        double top = 0;
        for (int i = 0; i < 256; i++) {
            count += histogram[i];
            below += (long) i * histogram[i];
            if (count == 0 || count == total) continue;
            double diff = (double) below / count - (double) (sum - below) / (total - count);
            double between = diff * diff * count * (total - count);
            if (between > top) {
                top = between;
                best = i;
            }
        }
        return best;
    }

    /** Escala para que figuras anchas y cuadradas pesen parecido dentro de la tarjeta. */
    public float scale(float maxWidth, float maxHeight, float area) {
        return (float) Math.min(Math.min(maxWidth / width, maxHeight / height), Math.sqrt(area / (width * height)));
    }
}
