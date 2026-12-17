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
                storage = "--", storageNote = "", ram = "--";
        public float screenRatio, storageRatio;
        public List<String> apps = new ArrayList<String>(), labels = new ArrayList<String>();
        /** fila 0: apps y "+"; 1: tarjetas. */
        public int row = 0, col = 0;
    }

    public static int columns(State s, int row) {
        return row == 0 ? s.apps.size() + 1 : 3;
    }

    public static void draw(G g, State s) {
        g.rect(0, 0, WIDTH, HEIGHT, 0, BG);
        for (int x = 18; x < WIDTH; x += 34)
            for (int y = 16; y < HEIGHT; y += 34) g.circle(x, y, 1.6f, 0xFF222225);
        header(g, s);
        art(g);
        clock(g, s);
        apps(g, s);
        cards(g, s);
    }

    private static void header(G g, State s) {
        g.text("EVERYTHING OS", 68, 70, 19, G.DOT_BOLD, GREY);
        g.circle(68 + g.measure("EVERYTHING OS", 19, G.DOT_BOLD) + 7, 56, 3, RED);
        String status = s.weather + "   ·   " + s.network;
        g.text(status, WIDTH - 68 - g.measure(status, 16, G.SANS), 69, 16, G.SANS, GREY);
    }

    /** Figura de puntos, solo decorativa. */
    private static void art(G g) {
        for (int i = 0; i < 24; i++)
            for (int j = 0; j < 11; j++) {
                double d = Math.hypot(i - 15, j - 5);
                float r = (float) Math.max(0.8, 5.2 - d * 0.55);
                g.circle(922 + i * 14, 148 + j * 14, r, d < 2.3 ? RED : 0xFF6A6A70);
            }
    }

    /** La hora es la protagonista; el saludo va debajo, pequeño. */
    private static void clock(G g, State s) {
        g.text(s.time, 62, 268, 176, G.DOT, WHITE);
        String hello = s.greeting + " " + s.name;
        g.text(hello, 70, 318, 21, G.SANS, GREY);
        g.circle(70 + g.measure(hello, 21, G.SANS) + 12, 311, 4, RED);
    }

    private static void apps(G g, State s) {
        for (int i = 0; i <= s.apps.size(); i++) {
            float x = 68 + i * 137.3f, y = 408, size = 108;
            boolean f = s.row == 0 && s.col == i, add = i == s.apps.size();
            if (f) { x -= 5; y -= 5; size += 10; }
            if (add) {
                g.stroke(x, y, size, size, 24, f ? WHITE : DIM, 2, true);
                g.line(x + size / 2 - 11, y + size / 2, x + size / 2 + 11, y + size / 2, f ? WHITE : GREY, 2);
                g.line(x + size / 2, y + size / 2 - 11, x + size / 2, y + size / 2 + 11, f ? WHITE : GREY, 2);
            } else {
                g.rect(x, y, size, size, 24, f ? 0xFF2C2C30 : CARD);
                g.icon(s.apps.get(i), x + size / 2 - 29, y + size / 2 - 29, 58);
                if (f) {
                    g.stroke(x, y, size, size, 24, WHITE, 2.5f, false);
                    g.circle(x + size - 15, y + 15, 4.5f, RED);
                }
            }
            if (f) {
                String label = add ? "Elegir apps" : s.labels.get(i);
                g.text(label, x + size / 2 - g.measure(label, 14, G.SANS) / 2, y + size + 23, 14, G.SANS, WHITE);
            }
        }
    }

    private static void cards(G g, State s) {
        card(g, s, 0, "TIEMPO EN PANTALLA", s.screenTime, s.screenNote);
        card(g, s, 1, "ALMACENAMIENTO", s.storage + " libres", s.storageNote);
        card(g, s, 2, "RED", s.ping, "RAM libre " + s.ram);
        ring(g, 68 + 390 - 52, 660, s.screenRatio);
        ring(g, 68 + 409 + 390 - 52, 660, s.storageRatio);
    }

    private static void card(G g, State s, int i, String head, String value, String foot) {
        float x = 68 + i * 409, y = 602;
        g.rect(x, y, 390, 116, 24, CARD);
        if (s.row == 1 && s.col == i) g.stroke(x, y, 390, 116, 24, WHITE, 2.5f, false);
        g.text(head, x + 24, y + 33, 14, G.DOT_BOLD, GREY);
        g.text(value, x + 24, y + 69, 26, G.SANS, WHITE);
        g.text(foot, x + 24, y + 94, 13, G.SANS, GREY);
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
