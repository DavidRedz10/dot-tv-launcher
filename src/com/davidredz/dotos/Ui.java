package com.davidredz.dotos;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Todo el diseño, sobre un lienzo de 1344x756. Aquí se cambia la apariencia. */
public final class Ui {
    public static final int WIDTH = 1344, HEIGHT = 756, MAX_APPS = 8;
    static final int RED = 0xFFFF3B30;
    // Colores del tema activo; theme() los cambia.
    static int BG, CARD, FOCUS, FG, GREY, DIM, DOTS, ART;

    /** Aplica el tema claro u oscuro y devuelve el color de fondo. */
    public static int theme(boolean light) {
        BG = light ? 0xFFF1F1EE : 0xFF0B0B0C;
        CARD = light ? 0xFFFFFFFF : 0xFF1A1A1C;
        FOCUS = light ? 0xFFFFFFFF : 0xFF2C2C30;
        FG = light ? 0xFF141416 : 0xFFF4F4F4;
        GREY = light ? 0xFF66666B : 0xFF9A9A9E;
        DIM = light ? 0xFFC9C9C6 : 0xFF3A3A3E;
        DOTS = light ? 0xFFD3D3CF : 0xFF222225;
        ART = light ? 0xFF8E8E92 : 0xFF6A6A70;
        return BG;
    }

    /** Datos que cambian. */
    public static final class State {
        public String name = "", greeting = "Buenas noches,", time = "20:45", date = "JUEVES 17 DE DICIEMBRE", weather = "--°C",
                network = "Sin red", ping = "-- ms", screenTime = "--", screenNote = "Falta dar permiso",
                storage = "--", storageNote = "", ram = "--";
        public float screenRatio, storageRatio;
        public List<String> apps = new ArrayList<String>(), labels = new ArrayList<String>();
        /** fila 0: botones de arriba; 1: entradas HDMI; 2: apps y "+"; 3: tarjetas. */
        public int row = 1, col = 0;
        /** "Auto", "Claro" u "Oscuro". */
        public String themeMode = "Auto";
        /** Texto del botón de apagado; null si el TV no lo permite. */
        public String timer;
        /** Se está cambiando de sitio la app enfocada. */
        public boolean moving;
        /** Nombres de las entradas del TV; vacía en un Chromecast u otra caja. */
        public List<String> inputs = new ArrayList<String>();
        public boolean light;
        /** Barras de señal Wi-Fi (1 a 4); 0 si no hay Wi-Fi. */
        public int wifiBars;
    }

    public static int columns(State s, int row) {
        return row == 0 ? (s.timer == null ? 2 : 3) : row == 1 ? s.apps.size() + 1 : row == 2 ? s.inputs.size() : 3;
    }

    public static void draw(G g, State s) {
        theme(s.light);
        g.rect(0, 0, WIDTH, HEIGHT, 0, BG);
        for (int x = 18; x < WIDTH; x += 34)
            for (int y = 16; y < HEIGHT; y += 34) g.circle(x, y, 1.6f, DOTS);
        header(g, s);
        art(g);
        clock(g, s);
        apps(g, s);
        inputs(g, s);
        cards(g, s);
    }

    private static void header(G g, State s) {
        g.text("EVERYTHING OS", 68, 70, 19, G.DOT_BOLD, GREY);
        g.circle(68 + g.measure("EVERYTHING OS", 19, G.DOT_BOLD) + 7, 56, 3, RED);
        // Con Wi-Fi se dibujan las barras; con cable o sin red, el texto.
        boolean wifi = s.wifiBars > 0;
        String status = s.weather + "   ·   " + (wifi ? "" : s.network);
        // Botones, de derecha a izquierda: ajustes, tema y apagado (si el TV lo permite).
        int first = s.timer == null ? 1 : 0;
        float x = pill(g, "Ajustes", WIDTH - 68, s.row == 0 && s.col == 2 - first);
        x = pill(g, "Tema: " + s.themeMode, x - 10, s.row == 0 && s.col == 1 - first);
        if (s.timer != null) x = pill(g, s.timer, x - 10, s.row == 0 && s.col == 0);
        float right = x - 20 - (wifi ? 25 : 0);
        g.text(status, right - g.measure(status, 16, G.SANS), 69, 16, G.SANS, GREY);
        if (wifi)
            for (int i = 0; i < 4; i++)
                g.rect(x - 44 + i * 7, 69 - (5 + i * 4), 4, 5 + i * 4, 1, i < s.wifiBars ? FG : DIM);
    }

    /** Botón que termina en "right"; devuelve dónde empieza. */
    private static float pill(G g, String label, float right, boolean focus) {
        float w = g.measure(label, 15, G.SANS) + 32, x = right - w;
        g.rect(x, 46, w, 34, 17, focus ? FG : CARD);
        g.text(label, x + 16, 69, 15, G.SANS, focus ? BG : FG);
        return x;
    }

    /** "JUEVES 17 DE DICIEMBRE", sin tildes para la fuente de puntos. */
    public static String date(Calendar c) {
        String[] days = {"DOMINGO", "LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO"};
        String[] months = {"ENERO", "FEBRERO", "MARZO", "ABRIL", "MAYO", "JUNIO", "JULIO", "AGOSTO",
                "SEPTIEMBRE", "OCTUBRE", "NOVIEMBRE", "DICIEMBRE"};
        return days[c.get(Calendar.DAY_OF_WEEK) - 1] + " " + c.get(Calendar.DAY_OF_MONTH)
                + " DE " + months[c.get(Calendar.MONTH)];
    }

    /** Figura de puntos, solo decorativa. */
    private static void art(G g) {
        for (int i = 0; i < 24; i++)
            for (int j = 0; j < 11; j++) {
                double d = Math.hypot(i - 15, j - 5);
                float r = (float) Math.max(0.8, 5.2 - d * 0.55);
                g.circle(922 + i * 14, 148 + j * 14, r, d < 2.3 ? RED : ART);
            }
    }

    /** La hora es la protagonista; el saludo va debajo, pequeño. */
    private static void clock(G g, State s) {
        g.text(s.date, 68, 124, 22, G.DOT_BOLD, GREY);
        g.text(s.time, 62, 268, 176, G.DOT, FG);
        // Sin nombre, el saludo va solo y sin la coma.
        String hello = s.name.length() == 0 ? s.greeting.replace(",", "") : s.greeting + " " + s.name;
        g.text(hello, 70, 318, 21, G.SANS, GREY);
        g.circle(70 + g.measure(hello, 21, G.SANS) + 12, 311, 4, RED);
    }

    /** Selector de entrada, abajo a la izquierda. Los nombres largos se recortan. */
    private static void inputs(G g, State s) {
        float x = 68;
        for (int i = 0; i < s.inputs.size(); i++) {
            String name = fit(g, s.inputs.get(i), 19, G.SANS, 78);
            float w = Math.min(146, g.measure(name, 19, G.SANS) + 76);
            boolean f = s.row == 2 && s.col == i;
            g.rect(x, 654, w, 64, 22, f ? FG : CARD);
            port(g, x + 18, 678, f ? BG : FG);
            g.text(name, x + 58, 693, 19, G.SANS, f ? BG : FG);
            x += w + 10;
        }
    }

    private static String fit(G g, String text, float size, int font, float max) {
        if (g.measure(text, size, font) <= max) return text;
        while (text.length() > 1 && g.measure(text + "…", size, font) > max)
            text = text.substring(0, text.length() - 1);
        return text + "…";
    }

    /** Conector HDMI en matriz de puntos, con los contactos en rojo. */
    private static void port(G g, float x, float y, int color) {
        String[] rows = {"#########", "#.......#", "#.ooooo.#", "##.....##", ".#######."};
        for (int r = 0; r < rows.length; r++)
            for (int c = 0; c < rows[r].length(); c++) {
                char p = rows[r].charAt(c);
                if (p != '.') g.rect(x + c * 3.3f, y + r * 3.3f, 2.9f, 2.9f, 0, p == 'o' ? RED : color);
            }
    }

    private static void apps(G g, State s) {
        for (int i = 0; i <= s.apps.size(); i++) {
            float x = 68 + i * 137.3f, y = 372, size = 108;
            boolean f = s.row == 1 && s.col == i, add = i == s.apps.size();
            if (f) { x -= 5; y -= 5; size += 10; }
            if (add) {
                g.stroke(x, y, size, size, 24, f ? FG : DIM, 2, true);
                g.line(x + size / 2 - 11, y + size / 2, x + size / 2 + 11, y + size / 2, f ? FG : GREY, 2);
                g.line(x + size / 2, y + size / 2 - 11, x + size / 2, y + size / 2 + 11, f ? FG : GREY, 2);
            } else {
                g.rect(x, y, size, size, 24, f ? FOCUS : CARD);
                g.icon(s.apps.get(i), x + size / 2 - 29, y + size / 2 - 29, 58);
                if (f) {
                    g.stroke(x, y, size, size, 24, FG, 2.5f, false);
                    g.circle(x + size - 15, y + 15, 4.5f, RED);
                }
            }
            if (f) {
                String label = add ? "Elegir apps" : s.moving ? "‹ Mover ›" : s.labels.get(i);
                g.text(label, x + size / 2 - g.measure(label, 14, G.SANS) / 2, y + size + 23, 14, G.SANS, FG);
            }
        }
    }

    /** Estadísticas compactas en la esquina inferior derecha. */
    private static void cards(G g, State s) {
        card(g, s, 0, "EN PANTALLA", s.screenTime, s.screenNote, 130);
        card(g, s, 1, "ESPACIO LIBRE", s.storage, s.storageNote, 130);
        card(g, s, 2, "RED", s.ping, "RAM libre " + s.ram, 162);
        ring(g, CARDS_X + 160, 682, s.screenRatio);
        ring(g, CARDS_X + 196 + 160, 682, s.storageRatio);
    }

    private static final float CARDS_X = WIDTH - 68 - 578;

    private static void card(G g, State s, int i, String head, String value, String foot, float room) {
        float x = CARDS_X + i * 196, y = 622;
        g.rect(x, y, 186, 96, 22, CARD);
        if (s.row == 3 && s.col == i) g.stroke(x, y, 186, 96, 22, FG, 2.5f, false);
        g.text(head, x + 16, y + 28, 13, G.DOT_BOLD, GREY);
        g.text(fit(g, value, 21, G.SANS, room), x + 16, y + 59, 21, G.SANS, FG);
        g.text(fit(g, foot, 12, G.SANS, room), x + 16, y + 80, 12, G.SANS, GREY);
    }

    /** Anillo de puntos: cuántos se encienden según la proporción. */
    private static void ring(G g, float cx, float cy, float ratio) {
        for (int i = 0; i < 24; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 12;
            g.circle(cx + (float) Math.cos(a) * 15, cy + (float) Math.sin(a) * 15, 1.8f,
                    i < Math.round(ratio * 24) ? FG : DIM);
        }
    }
}
