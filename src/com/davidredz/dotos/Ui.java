package com.davidredz.dotos;

import java.util.ArrayList;
import java.util.List;

/** Todo el diseño, sobre un lienzo de 1344x756. Aquí se cambia la apariencia. */
public final class Ui {
    public static final int WIDTH = 1344, HEIGHT = 756, MAX_APPS = 8;
    static final int BG = 0xFF0B0B0C, CARD = 0xFF1A1A1C, WHITE = 0xFFF4F4F4, GREY = 0xFF9A9A9E,
            DIM = 0xFF3A3A3E, RED = 0xFFFF3B30;

    /** Datos que cambian. */
    public static final class State {
        public String name = "David", greeting = "Buenas noches,", time = "20:45", weather = "--°C",
                network = "Sin red", ping = "-- ms", screenTime = "--", screenNote = "Falta dar permiso",
                storage = "--", storageNote = "", ram = "--",
                heroTitle = "TU PELÍCULA DE HOY", heroApp = "";
        public float screenRatio, storageRatio;
        public List<String> apps = new ArrayList<String>(), labels = new ArrayList<String>();
        /** fila 0: botón Reproducir; 1: apps y "+"; 2: tarjetas. */
        public int row = 1, col = 0;
    }

    public static int columns(State s, int row) {
        return row == 0 ? 1 : row == 1 ? s.apps.size() + 1 : 4;
    }

    public static void draw(G g, State s) {
        g.rect(0, 0, WIDTH, HEIGHT, 0, BG);
        for (int x = 18; x < WIDTH; x += 34)
            for (int y = 16; y < HEIGHT; y += 34) g.circle(x, y, 1.6f, 0xFF222225);
        header(g, s);
        greeting(g, s);
        hero(g, s);
        apps(g, s);
        cards(g, s);
    }

    private static void title(G g, String t, float x, float y) {
        g.text(t, x, y, 19, G.DOT_BOLD, WHITE);
        g.circle(x + g.measure(t, 19, G.DOT_BOLD) + 7, y - 14, 3, RED);
    }

    private static void header(G g, State s) {
        g.text("EVERYTHING OS", 68, 71, 24, G.DOT_BOLD, WHITE);
        g.circle(68 + g.measure("EVERYTHING OS", 24, G.DOT_BOLD) + 7, 50, 3.5f, RED);
        float cx = 68 + g.measure("EVERYTHING OS", 24, G.DOT_BOLD) + 24;
        g.rect(cx, 43, 118, 40, 20, CARD);
        g.text("android TV", cx + 59 - g.measure("android TV", 16, G.SANS) / 2, 69, 16, G.SANS, WHITE);

        float right = WIDTH - 68;
        g.rect(right - 112, 42, 112, 42, 21, CARD);
        g.text(s.network, right - 56 - g.measure(s.network, 14, G.SANS) / 2, 68, 14, G.SANS, WHITE);
        g.rect(right - 212, 42, 90, 42, 21, CARD);
        g.text(s.weather, right - 167 - g.measure(s.weather, 15, G.SANS) / 2, 68, 15, G.SANS, WHITE);
        g.text(s.time, right - 228 - g.measure(s.time, 28, G.DOT_BOLD), 73, 28, G.DOT_BOLD, WHITE);
    }

    private static void greeting(G g, State s) {
        g.text(s.greeting, 68, 194, 23, G.SANS, WHITE);
        String n = s.name.toUpperCase();
        float size = 68;
        while (size > 30 && g.measure(n, size, G.DOT) > 420) size -= 2;
        g.text(n, 68, 262, size, G.DOT, WHITE);
        g.circle(68 + g.measure(n, size, G.DOT) + 26, 240, 9, RED);
    }

    private static void hero(G g, State s) {
        float x = 562, y = 126, w = 714, h = 192;
        g.rect(x, y, w, h, 16, CARD);
        // Arte propio de puntos: sin fotogramas de películas que puedan traer reclamos.
        for (int i = 0; i < 24; i++)
            for (int j = 0; j < 11; j++) {
                float px = x + 360 + i * 14, py = y + 22 + j * 14;
                double d = Math.hypot(i - 15, j - 5);
                float r = (float) Math.max(0.8, 5.2 - d * 0.55);
                g.circle(px, py, r, d < 2.3 ? RED : 0xFF6A6A70);
            }
        g.rect(x + 20, y + 60, 120, 27, 13, 0xFF2A2A2D);
        g.circle(x + 34, y + 73, 4, RED);
        g.text("Recomendado", x + 45, y + 78, 13, G.SANS, WHITE);
        g.text(s.heroTitle, x + 21, y + 119, 24, G.DOT_BOLD, WHITE);
        boolean f = s.row == 0;
        g.rect(x + 20, y + 138, 122, 33, 8, f ? WHITE : 0xFF2A2A2D);
        g.text("▶  Reproducir", x + 34, y + 160, 14, G.SANS, f ? BG : WHITE);
        if (f) g.stroke(x + 15, y + 133, 132, 43, 12, WHITE, 2, false);
    }

    private static void apps(G g, State s) {
        title(g, "APLICACIONES", 68, 376);
        for (int i = 0; i <= s.apps.size(); i++) {
            float x = 68 + i * 137.3f, y = 394, size = 108;
            boolean f = s.row == 1 && s.col == i, add = i == s.apps.size();
            if (f) { x -= 5; y -= 5; size += 10; }
            if (add) {
                g.stroke(x, y, size, size, 20, f ? WHITE : GREY, 2, true);
                g.line(x + size / 2 - 12, y + size / 2, x + size / 2 + 12, y + size / 2, WHITE, 2);
                g.line(x + size / 2, y + size / 2 - 12, x + size / 2, y + size / 2 + 12, WHITE, 2);
            } else {
                g.rect(x, y, size, size, 20, f ? 0xFF2C2C30 : CARD);
                g.icon(s.apps.get(i), x + size / 2 - 29, y + size / 2 - 29, 58);
                if (f) {
                    g.stroke(x, y, size, size, 20, WHITE, 2.5f, false);
                    g.circle(x + size - 15, y + 15, 4.5f, RED);
                }
            }
            if (f) {
                String label = add ? "Elegir apps" : s.labels.get(i);
                g.text(label, x + size / 2 - g.measure(label, 14, G.SANS) / 2, y + size + 21, 14, G.SANS, WHITE);
            }
        }
    }

    private static void cards(G g, State s) {
        title(g, "ESTADÍSTICAS Y USO", 68, 585);
        card(g, s, 0, "HECHO CON CLAUDE", "Mi launcher", "Diseño propio", "Código abierto · MIT");
        card(g, s, 1, "TIEMPO EN PANTALLA", s.screenTime, "Total hoy", s.screenNote);
        card(g, s, 2, "ALMACENAMIENTO", s.storage, "libres", s.storageNote);
        card(g, s, 3, "RENDIMIENTO", s.ping, "Latencia a internet", "RAM libre " + s.ram);
        ring(g, 624, 668, s.screenRatio);
        ring(g, 931, 668, s.storageRatio);
    }

    private static void card(G g, State s, int i, String head, String value, String sub, String foot) {
        float x = 68 + i * 306.7f, y = 603;
        g.rect(x, y, 288, 128, 16, CARD);
        if (s.row == 2 && s.col == i) g.stroke(x, y, 288, 128, 16, WHITE, 2.5f, false);
        g.circle(x + 22, y + 25, 4, RED);
        g.text(head, x + 36, y + 31, 15, G.DOT_BOLD, GREY);
        g.text(value, x + 18, y + 66, 22, G.SANS, WHITE);
        g.text(sub, x + 18, y + 86, 13, G.SANS, GREY);
        g.text(foot, x + 18, y + 111, 13, G.SANS, GREY);
    }

    /** Anillo de puntos: cuántos se encienden según la proporción. */
    private static void ring(G g, float cx, float cy, float ratio) {
        for (int i = 0; i < 24; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 12;
            g.circle(cx + (float) Math.cos(a) * 24, cy + (float) Math.sin(a) * 24, 2.6f,
                    i < Math.round(ratio * 24) ? WHITE : DIM);
        }
    }
}
