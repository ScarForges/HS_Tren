package com.hubsocial.tren;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Barranco {
    static final int PRESUPUESTO = 6000;
    static final int HONDO = 32, Y_MIN = 6;
    static final int ARRIBA = 40;
    private static final int CERCA = Via.ANCHO + 4;

    private final Via via;
    private final Set<Integer> encargados = new HashSet<>();
    private final ArrayDeque<int[]> cola = new ArrayDeque<>(), espera = new ArrayDeque<>();
    private int esperaTick;
    private long ultimoLog;

    Barranco(Via via) {
        this.via = via;
    }

    private static double suave(double v, double a, double b) {
        double t = Math.max(0, Math.min(1, (v - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private static double fase(int c0, int k) {
        return (Via.azar(c0, k, 911) % 6283) / 1000.0;
    }

    static int largo(int c0, int lado) {
        return 70 + Via.azar(c0, lado + 5, 77) % 51;
    }

    private static double rampa(int u) {
        return suave(Math.abs(u), CERCA + 1, 40);
    }

    private static double punta(int c0, int u) {
        int l = largo(c0, u < 0 ? -1 : 1);
        return suave(l - Math.abs(u), 0, 26);
    }

    static double centro(int c0, int n, int u) {
        return c0 + n / 2.0 + rampa(u) * (6 * Math.sin(u * 0.045 + fase(c0, 1)) + 2.2 * Math.sin(u * 0.13 + fase(c0, 2)));
    }

    static double medio(int c0, int n, int u) {
        double w = n / 2.0 + rampa(u) * (1.5 + 1.5 * Math.sin(u * 0.07 + fase(c0, 3)));
        return w * (0.2 + 0.8 * punta(c0, u));
    }

    int fondo(int c0, int u) {
        int cama = via.fy - 5;
        int d = Math.max(8, Math.min(HONDO, cama - Y_MIN));
        int ruido = rampa(u) > 0 ? Via.azar(c0, u, 3) % 3 - 1 : 0;
        return cama - (int) Math.round(d * (0.12 + 0.88 * punta(c0, u))) + ruido;
    }

    private double ancho(int c0, int n, int u, int y, int yb) {
        int cama = via.fy - 5;
        double w = medio(c0, n, u), r = rampa(u);
        if (y >= cama) {
            return w + Math.min(10, (y - cama) * 0.45) * r;
        }
        double t = (cama - y) / (double) Math.max(1, cama - yb);
        double saliente = ((Via.azar(c0, u >> 2, y >> 1) % 5) - 2) * 0.6 * r;
        return Math.max(1.1, w * (1 - 0.4 * t) + saliente);
    }

    private static final String[][] ESTRATOS = {
            {"Rock_Stone", "Rock_Shale", "Rock_Stone", "Rock_Calcite", "Rock_Stone", "Soil_Dirt"},
            {"Rock_Stone_Mossy", "Rock_Stone", "Rock_Shale", "Rock_Stone", "Rock_Stone_Mossy", "Rock_Slate"},
            {"Rock_Sandstone_Red", "Rock_Sandstone", "Rock_Sandstone_Red", "Rock_Chalk", "Rock_Sandstone_Red", "Rock_Sandstone_White"},
            {"Rock_Slate", "Rock_Stone", "Rock_Ice", "Rock_Slate", "Rock_Calcite", "Rock_Shale"},
            {"Rock_Salt", "Rock_Sandstone_White", "Rock_Salt", "Rock_Chalk", "Rock_Marble", "Rock_Sandstone_White"},
            {"Rock_Basalt", "Rock_Volcanic", "Rock_Basalt", "Rock_Magma_Cooled", "Rock_Volcanic", "Rock_Basalt"}};
    private static final String[] SUELO = {"Soil_Gravel", "Soil_Gravel_Mossy", "Soil_Gravel_Sand_Red", "Soil_Gravel", "Soil_Gravel_Sand_White",
            "Rock_Magma_Cooled"};
    private static final String[] CASCOTE = {"Rubble_Stone", "Rubble_Stone", "Rubble_Sandstone", "Rubble_Slate", "Rubble_Marble", "Rubble_Basalt"};

    private static int id(String n, int def) {
        int i = Bloques.idOpcional(n);
        return i != 0 ? i : def;
    }

    void encargar(int c0, int n) {
        if (!encargados.add(c0)) {
            return;
        }
        int a = largo(c0, -1), b = largo(c0, 1);
        for (int d = 0; d <= Math.max(a, b); d++) {
            if (d <= b) {
                cola.add(new int[]{c0, n, d});
            }
            if (d > 0 && d <= a) {
                cola.add(new int[]{c0, n, -d});
            }
        }
        if (System.currentTimeMillis() - ultimoLog > 2000) {
            ultimoLog = System.currentTimeMillis();
            Registro.R.info("[OffTheRails] Barranco en x " + c0 + " (ancho " + n + "): " + (a + b + 1) + " franjas, hondo hasta y " + fondo(c0, 0));
        }
    }

    void paso() {
        if (++esperaTick >= 20 && !espera.isEmpty()) {
            esperaTick = 0;
            cola.addAll(espera);
            espera.clear();
        }
        int gasto = 0, mira = cola.size();
        while (gasto < PRESUPUESTO && mira-- > 0 && !cola.isEmpty()) {
            int[] f = cola.poll();
            int g = franja(f[0], f[1], f[2]);
            if (g < 0) {
                if (espera.size() < 4000) {
                    espera.add(f);
                }
                gasto += 4;
            } else {
                gasto += g;
            }
        }
    }

    boolean ocupado() {
        return !cola.isEmpty();
    }

    private int franja(int c0, int n, int u) {
        int z = via.cz + u, fy = via.fy, cama = fy - 5;
        double c = centro(c0, n, u);
        int xc = (int) Math.floor(c);
        int yb = fondo(c0, u), yTop = fy + (Math.abs(u) <= CERCA ? 0 : ARRIBA);
        double wMax = medio(c0, n, u) + 10 * rampa(u) + 3;
        int x0 = (int) Math.floor(c - wMax) - 2, x1 = (int) Math.ceil(c + wMax) + 2;
        if (!Bloques.cargado(via.mundo, x0, fy, z) || !Bloques.cargado(via.mundo, x1, fy, z) || !Bloques.cargado(via.mundo, xc, yb, z)) {
            return -1;
        }
        int k = Math.min(5, Tramos.nivel(c0));
        String[] est = ESTRATOS[k];
        int roca = id(Tramos.TRAMOS[k].roca(), Bloques.id("Rock_Stone"));
        int[] estr = new int[est.length];
        for (int i = 0; i < est.length; i++) {
            estr[i] = id(est[i], roca);
        }
        int ancho = x1 - x0 + 1, coste = 0;
        int[] superficie = new int[ancho];
        java.util.Arrays.fill(superficie, Integer.MIN_VALUE);
        boolean cerca = Math.abs(u) <= CERCA;
        double ola = 2 * Math.sin(u * 0.05 + fase(c0, 4));
        for (int y = yTop; y >= yb; y--) {
            double w = ancho(c0, n, u, y, yb);
            int xa = Math.max(x0, (int) Math.floor(c - w) - 3), xb = Math.min(x1, (int) Math.ceil(c + w) + 2);
            for (int x = xa; x <= xb; x++) {
                int id = Bloques.get(via.mundo, x, y, z);
                coste++;
                if (id == Bloques.SIN_CARGAR) {
                    continue;
                }
                int i = x - x0;
                if (id > 0 && superficie[i] == Integer.MIN_VALUE) {
                    superficie[i] = y;
                }
                double dx = Math.abs(x + 0.5 - c);
                if (dx < w) {
                    if (cerca && y >= cama + 1) {
                        continue;
                    }
                    if (id > 0) {
                        if (!cerca && y < cama - 3 && dx > w - 1 && Via.azar(x, y, z) % 37 == 0) {
                            Bloques.set(via.mundo, x, y, z, estr[Math.floorMod((int) Math.floor((y + ola) / 3.0), estr.length)]);
                        } else {
                            Bloques.set(via.mundo, x, y, z, 0);
                        }
                        coste += 3;
                    }
                } else if (dx < w + 2 && id > 0 && superficie[i] != Integer.MIN_VALUE && y <= superficie[i] - 3
                        && !(cerca && y >= cama - Via.TERRAPLEN_MAX - 2)) {
                    int e = estr[Math.floorMod((int) Math.floor((y + ola + (x & 1)) / 3.0), estr.length)];
                    if (e != id) {
                        Bloques.set(via.mundo, x, y, z, e);
                        coste += 3;
                    }
                }
            }
        }
        String[] cue = Via.CUEVA.getOrDefault(Tramos.TRAMOS[k].mundo(), Via.CUEVA_DEF);
        int estal = id(cue[1], 0), raiz = id("Plant_Roots_Cave", 0);
        int cristalG = id("Rock_Crystal_" + cue[0] + "_Large", 0), cristalM = id("Rock_Crystal_" + cue[0] + "_Medium", 0);
        int suelo = id(SUELO[k], roca), cascote = id(CASCOTE[k], 0);
        String fluido = k == 5 ? "Lava_Source" : k == 4 ? "Water_Source" : null;
        int capas = k == 5 ? 1 : 2;
        for (int y = Math.min(cama - 2, yTop); y > yb; y--) {
            double w = ancho(c0, n, u, y, yb);
            for (int x = (int) Math.floor(c - w) - 1; x <= (int) Math.ceil(c + w); x++) {
                if (Math.abs(x + 0.5 - c) >= w || Bloques.get(via.mundo, x, y, z) != 0) {
                    continue;
                }
                int h = Via.azar(x * 3 + 1, y, z), arriba = Bloques.get(via.mundo, x, y + 1, z), abajo = Bloques.get(via.mundo, x, y - 1, z);
                coste += 3;
                if (arriba > 0 && arriba != estal && arriba != raiz && h % 5 == 0) {
                    int id = k <= 1 && y > cama - 10 && raiz != 0 && h % 2 == 0 ? raiz : estal;
                    if (id != 0) {
                        Bloques.set(via.mundo, x, y, z, id);
                        coste += 3;
                    }
                } else if (abajo > 0 && y - 1 > yb && h % 23 == 0) {
                    int id = h % 3 == 0 ? cristalG : cristalM;
                    if (id != 0) {
                        Bloques.set(via.mundo, x, y, z, id);
                        coste += 3;
                    }
                }
            }
        }
        double wb = ancho(c0, n, u, yb, yb);
        for (int x = (int) Math.floor(c - wb) - 1; x <= (int) Math.ceil(c + wb); x++) {
            if (Math.abs(x + 0.5 - c) >= wb) {
                continue;
            }
            int bajo = Bloques.get(via.mundo, x, yb - 1, z);
            coste += 2;
            if (bajo <= 0) {
                continue;
            }
            if (bajo != suelo) {
                Bloques.set(via.mundo, x, yb - 1, z, suelo);
                coste += 3;
            }
            if (fluido != null) {
                for (int y = yb; y < yb + capas; y++) {
                    if (Bloques.get(via.mundo, x, y, z) == 0 && Math.abs(x + 0.5 - c) < ancho(c0, n, u, y, yb)) {
                        Bloques.fluido(via.mundo, x, y, z, fluido);
                        coste += 3;
                    }
                }
            } else if (cascote != 0 && Via.azar(x, yb, z * 7) % 6 == 0) {
                Bloques.set(via.mundo, x, yb, z, cascote);
                coste += 3;
            }
        }
        return coste;
    }

    void niebla(int c0, int n) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int k = Math.min(5, Tramos.nivel(c0));
        for (int i = 0; i < 3; i++) {
            int lado = r.nextBoolean() ? 1 : -1, u = lado * r.nextInt(6, Math.max(7, largo(c0, lado) - 10));
            Vector3d q = new Vector3d(centro(c0, n, u), fondo(c0, u) + 1.5, via.cz + u);
            String p = k >= 4 ? Efectos.P_VAPOR : i == 0 ? Efectos.P_POLVAREDA : Efectos.P_NIEBLA;
            Efectos.fx(via.mundo, p, q, k >= 4 ? 2.2f : 1.8f);
        }
    }

    List<int[]> desmoronar(int c0, int n, int max) {
        List<int[]> r = new ArrayList<>();
        ThreadLocalRandom a = ThreadLocalRandom.current();
        for (int i = 0; i < max * 3 && r.size() < max; i++) {
            int lado = a.nextBoolean() ? 1 : -1, u = lado * a.nextInt(CERCA + 1, 35), z = via.cz + u;
            int cama = via.fy - 5;
            double c = centro(c0, n, u), w = medio(c0, n, u);
            int x = a.nextBoolean() ? (int) Math.floor(c - w) - 1 : (int) Math.ceil(c + w);
            for (int y = via.fy + ARRIBA / 2; y >= cama - 4; y--) {
                int id = Bloques.get(via.mundo, x, y, z);
                if (id == Bloques.SIN_CARGAR) {
                    break;
                }
                if (id > 0) {
                    if (Bloques.set(via.mundo, x, y, z, 0)) {
                        r.add(new int[]{x, y, z, id});
                    }
                    break;
                }
            }
        }
        return r;
    }
}
