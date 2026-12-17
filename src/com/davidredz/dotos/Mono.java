package com.davidredz.dotos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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

    /** Una figura ya calculada, leída de disco. */
    public static Mono of(int[] pixels, int width, int height) {
        return new Mono(pixels, width, height);
    }

    /** argb sin premultiplicar. Devuelve blanco con transparencia, recortado a la figura; null si está vacío. */
    public static Mono from(int[] argb, int w, int h) {
        return from(argb, w, h, true);
    }

    /** clean: quitar restos en las esquinas; no conviene en dibujos propios hechos de puntos sueltos. */
    public static Mono from(int[] argb, int w, int h, boolean clean) {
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
        boolean disc = Math.max(br, Math.max(bg, bb)) - Math.min(br, Math.min(bg, bb)) > 80 && round(argb, w, h);
        int[] alpha = new int[w * h];
        int solid = 0;
        for (int i = 0; i < w * h; i++) {
            float t = Math.max(0, Math.min(1, (dist[i] - threshold * 0.4f) / (threshold * 1.2f)));
            // Un disco de color conserva el círculo y se le recortan los detalles.
            alpha[i] = (int) ((disc ? 1 - t : t) * (argb[i] >>> 24));
            if (alpha[i] >= 128) solid++;
        }
        // Icono de un solo color sobre transparente: la figura es su propia silueta.
        if (solid < opaque * 0.03f)
            for (int i = 0; i < w * h; i++) alpha[i] = argb[i] >>> 24;

        if (clean) {
            clearCorners(argb, alpha, w, h);
            clearStrays(alpha, w, h);
        }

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
        int d = Math.max(3, w / 60);
        return x < d || y < d || x >= w - d || y >= h - d
                || (argb[y * w + x - d] >>> 24) < 40 || (argb[y * w + x + d] >>> 24) < 40
                || (argb[(y - d) * w + x] >>> 24) < 40 || (argb[(y + d) * w + x] >>> 24) < 40;
    }

    /** La parte opaca es un círculo: cuadrada y con un 78 % de su caja cubierta. */
    private static boolean round(int[] argb, int w, int h) {
        int left = w, top = h, right = -1, bottom = -1, n = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((argb[y * w + x] >>> 24) >= 128) {
                    n++;
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
        if (right < 0) return false;
        float cw = right - left + 1, ch = bottom - top + 1, cover = n / (cw * ch);
        return cw / ch > 0.95f && cw / ch < 1.05f && cover > 0.75f && cover < 0.82f;
    }

    /** Quita los restos del fondo que quedan sueltos en las esquinas (brillos, bordes). */
    private static void clearCorners(int[] argb, int[] alpha, int w, int h) {
        int total = 0, near = Math.max(4, w / 16);
        for (int a : alpha) if (a > 40) total++;
        boolean[] seen = new boolean[w * h];
        int[] queue = new int[w * h];
        for (int start = 0; start < w * h; start++) {
            if (seen[start] || alpha[start] <= 40) continue;
            int size = 0, end = 0;
            long sumX = 0, sumY = 0;
            boolean atEdge = false;
            queue[end++] = start;
            seen[start] = true;
            while (size < end) {
                int i = queue[size++], x = i % w, y = i / w;
                sumX += x;
                sumY += y;
                atEdge |= x < near || y < near || x >= w - near || y >= h - near
                        || (argb[i - near] >>> 24) < 40 || (argb[i + near] >>> 24) < 40
                        || (argb[i - near * w] >>> 24) < 40 || (argb[i + near * w] >>> 24) < 40;
                int[] next = {x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, y > 0 ? i - w : -1, y < h - 1 ? i + w : -1};
                for (int j : next)
                    if (j >= 0 && !seen[j] && alpha[j] > 40) {
                        seen[j] = true;
                        queue[end++] = j;
                    }
            }
            boolean corner = Math.abs(sumX / size - w / 2) > w / 4 && Math.abs(sumY / size - h / 2) > h / 4;
            if (atEdge && corner && size < total / 4)
                for (int k = 0; k < size; k++) alpha[queue[k]] = 0;
        }
    }

    /** Quita grupos pequeños que quedan lejos del resto de la figura, hacia una esquina. */
    private static void clearStrays(int[] alpha, int w, int h) {
        int r = Math.max(2, w / 24), total = 0;
        // La figura engordada: lo que queda a menos de 2r píxeles cuenta como un mismo grupo.
        boolean[] row = new boolean[w * h], fat = new boolean[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                if (alpha[y * w + x] <= 40) continue;
                total++;
                for (int i = Math.max(0, x - r); i <= Math.min(w - 1, x + r); i++) row[y * w + i] = true;
            }
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (row[y * w + x])
                    for (int j = Math.max(0, y - r); j <= Math.min(h - 1, y + r); j++) fat[j * w + x] = true;
        int[] queue = new int[w * h];
        List<int[]> groups = new ArrayList<int[]>();
        List<int[]> info = new ArrayList<int[]>(); // píxeles reales y centro de cada grupo
        int largest = 0;
        for (int start = 0; start < w * h; start++) {
            if (!fat[start]) continue;
            int size = 0, end = 0, real = 0;
            long sumX = 0, sumY = 0;
            queue[end++] = start;
            fat[start] = false;
            while (size < end) {
                int i = queue[size++], x = i % w, y = i / w;
                if (alpha[i] > 40) {
                    real++;
                    sumX += x;
                    sumY += y;
                }
                int[] next = {x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, y > 0 ? i - w : -1, y < h - 1 ? i + w : -1};
                for (int j : next)
                    if (j >= 0 && fat[j]) {
                        fat[j] = false;
                        queue[end++] = j;
                    }
            }
            if (real == 0) continue;
            largest = Math.max(largest, real);
            groups.add(Arrays.copyOf(queue, size));
            info.add(new int[] {real, (int) (sumX / real), (int) (sumY / real)});
        }
        for (int g = 0; g < groups.size(); g++) {
            int[] n = info.get(g);
            if (n[0] >= largest * 0.6f) continue;
            if (Math.abs(n[1] - w / 2) > w / 8 && Math.abs(n[2] - h / 2) > h / 8)
                for (int i : groups.get(g)) alpha[i] = 0;
        }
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

    /** La figura como matriz de n x n puntos, centrada y con un margen de un punto. */
    public boolean[] dots(int n) {
        boolean[] on = new boolean[n * n];
        // Las figuras macizas se achican un poco para que no pesen más que las de texto.
        float cell = (float) Math.max(Math.max(width, height) / (n - 2.0), Math.sqrt(width * height) / (n * 0.76));
        float left = (n - width / cell) / 2, top = (n - height / cell) / 2;
        for (int row = 0; row < n; row++)
            for (int col = 0; col < n; col++) {
                int sum = 0;
                for (int j = 0; j < 5; j++)
                    for (int i = 0; i < 5; i++) {
                        int x = (int) Math.floor((col - left + (i + 0.5f) / 5) * cell);
                        int y = (int) Math.floor((row - top + (j + 0.5f) / 5) * cell);
                        if (x >= 0 && y >= 0 && x < width && y < height) sum += pixels[y * width + x] >>> 24;
                    }
                on[row * n + col] = sum > 25 * 255 * 0.38f;
            }
        return on;
    }
}
