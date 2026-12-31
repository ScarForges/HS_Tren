package com.hubsocial.tren;

import java.util.Map;

final class Fases {
    static final int MAX = 5;
    static final int GIRO_GANCHO = 2;

    static int giroGancho() {
        return GIRO_GANCHO;
    }

    static final class Fase {
        final int n;
        final String prefab, nombre;
        final int x0, x1;
        final int caldera;
        final int[] mapa, gancho, mesaTren;
        final Map<String, int[]> mesas;
        final int[][] cofres;
        final int[][] canones;
        final boolean canonesForma;
        final double[] spawn;
        final double[] cubiPasarela, cubiMesas;
        final double[] chimenea;
        final double[] entrega, cabina;
        final int[][] sab;
        final String dondeCaldera, dondeMesas, anuncio;

        Fase(int n, String prefab, String nombre, int x0, int x1, int caldera, int[] mapa, int[] gancho, int[] mesaTren,
             Map<String, int[]> mesas, int[][] cofres, int[][] canones, boolean canonesForma, double[] spawn, double[] cubiPasarela,
             double[] cubiMesas, double[] chimenea, double[] entrega, double[] cabina, int[][] sab, String dondeCaldera, String dondeMesas,
             String anuncio) {
            this.n = n;
            this.prefab = prefab;
            this.nombre = nombre;
            this.x0 = x0;
            this.x1 = x1;
            this.caldera = caldera;
            this.mapa = mapa;
            this.gancho = gancho;
            this.mesaTren = mesaTren;
            this.mesas = mesas;
            this.cofres = cofres;
            this.canones = canones;
            this.canonesForma = canonesForma;
            this.spawn = spawn;
            this.cubiPasarela = cubiPasarela;
            this.cubiMesas = cubiMesas;
            this.chimenea = chimenea;
            this.entrega = entrega;
            this.cabina = cabina;
            this.sab = sab;
            this.dondeCaldera = dondeCaldera;
            this.dondeMesas = dondeMesas;
            this.anuncio = anuncio;
        }
    }

    private static final Map<String, int[]> MESAS_1 = Map.of("HS_Tren_Mesa_Taller", new int[]{-3, -3}, "HS_Tren_Mesa_Fundicion",
            new int[]{-1, -3}, "HS_Tren_Mesa_Forja", new int[]{0, 3}, "HS_Tren_Mesa_Armeria", new int[]{3, 3});
    private static final Map<String, int[]> MESAS_2 = Map.of("HS_Tren_Mesa_Taller", new int[]{-5, -3}, "HS_Tren_Mesa_Fundicion",
            new int[]{-2, -3}, "HS_Tren_Mesa_Forja", new int[]{-2, 3}, "HS_Tren_Mesa_Armeria", new int[]{1, 3});
    private static final int[] MESA_MEJORAS = {-3, -3};
    private static final int[][] COFRES_2 = {{3, 3}, {6, -3}, {6, 3}};
    private static final int[][] CANONES_2 = {{-6, -3}, {3, -3}};
    private static final int[][] SAB_3 = {{15, -2}, {15, 2}, {13, 0}, {14, -2}, {14, 2}};
    private static final double[] PASARELA = {9.5, 1.4, 0.0}, MESAS_CUBI = {-1.0, 1.3, 2.0}, SPAWN_2 = {0.5, 0.1, 0.0};
    private static final String CABINA = T.r("hstren.fase.cabina"), VAGON_TALLER = T.r("hstren.fase.vagonTaller");

    static final Fase[] FASES = {
            null,
            new Fase(1, "HS_Tren/HS_Tren_Fase1_Dresina.prefab.json", T.r("hstren.fase.1.nombre"), -5, 5, 4,
                    new int[]{4, -3}, new int[]{-4, 3}, MESA_MEJORAS, MESAS_1, new int[0][], new int[][]{{4, -2}, {4, 3}}, false,
                    new double[]{-3.5, 0.1, 0.0}, new double[]{3.5, 1.4, 2.0}, new double[]{-1.0, 1.3, 2.0}, new double[]{4, 2.9},

                    new double[]{3, 4, -1, 2}, new double[]{0, 5, -3, 4}, new int[][]{{3, -2}, {3, 2}, {2, -2}, {2, 2}, {1, 2}},
                    T.r("hstren.fase.1.caldera"), T.r("hstren.fase.1.mesas"), T.r("hstren.fase.1.anuncio")),
            new Fase(2, "HS_Tren/HS_Tren_Fase2_Locomotora.prefab.json", T.r("hstren.fase.2.nombre"), -7, 25, 15,
                    new int[]{1, -3}, new int[]{-6, 3}, MESA_MEJORAS, MESAS_2, COFRES_2, CANONES_2, false,
                    SPAWN_2, PASARELA, MESAS_CUBI, new double[]{22, 6},
                    new double[]{11, 26, -4, 5}, new double[]{11, 26, -4, 5}, new int[][]{{13, -2}, {13, 2}, {12, 0}, {12, -2}, {12, 2}},
                    CABINA, T.r("hstren.fase.2.mesas"),
                    T.r("hstren.fase.2.anuncio")),
            new Fase(3, "HS_Tren/HS_Tren_Fase3_Trabajo.prefab.json", T.r("hstren.fase.3.nombre"), -25, 33, 17,
                    new int[]{1, -3}, new int[]{-6, 3}, MESA_MEJORAS, MESAS_2, COFRES_2, CANONES_2, false,
                    SPAWN_2, PASARELA, MESAS_CUBI, new double[]{27, 9},
                    new double[]{11, 34, -4, 5}, new double[]{11, 34, -4, 5}, SAB_3, CABINA, VAGON_TALLER,
                    T.r("hstren.fase.3.anuncio")),
            new Fase(4, "HS_Tren/HS_Tren_Fase4_Blindado.prefab.json", T.r("hstren.fase.4.nombre"), -43, 34, 17,
                    new int[]{1, -3}, new int[]{-6, 3}, MESA_MEJORAS, MESAS_2, COFRES_2, CANONES_2, false,
                    SPAWN_2, PASARELA, MESAS_CUBI, new double[]{27, 8},
                    new double[]{11, 35, -4, 5}, new double[]{11, 35, -4, 5}, SAB_3, CABINA, VAGON_TALLER,
                    T.r("hstren.fase.4.anuncio")),
            new Fase(5, "HS_Tren/HS_Tren_Fase5_Completo.prefab.json", T.r("hstren.fase.5.nombre"), -61, 38, 17,
                    new int[]{1, -3}, new int[]{-6, 3}, MESA_MEJORAS, MESAS_2, COFRES_2,
                    new int[][]{{-40, -4}, {-36, -4}, {-32, -4}, {-40, 4}, {-36, 4}, {-32, 4}}, true,
                    SPAWN_2, PASARELA, MESAS_CUBI, new double[]{31, 9},
                    new double[]{11, 39, -4, 5}, new double[]{11, 39, -4, 5}, SAB_3, CABINA, VAGON_TALLER,
                    T.r("hstren.fase.5.anuncio"))};

    static volatile int actual = 1;

    private Fases() {
    }

    static Fase actual() {
        return FASES[Math.max(1, Math.min(MAX, actual))];
    }

    static Fase de(int n) {
        return FASES[Math.max(1, Math.min(MAX, n))];
    }

    static int fase() {
        return actual().n;
    }

    static int[] celda(String clave) {
        Fase f = actual();
        int[] c = switch (clave == null ? "" : clave) {
            case "caldera" -> new int[]{f.caldera, 0};
            case "pasillo" -> new int[]{f.caldera - 1, 0};
            case "mapa" -> f.mapa;
            case "gancho" -> f.gancho;
            case "mesaTren" -> f.mesaTren;
            default -> null;
        };
        return c == null ? null : new int[]{(int) Diseno.PIVOTE_X + c[0], Diseno.SUELO, Diseno.ZC + c[1]};
    }

    static double[] huella() {
        Fase f = actual();
        return new double[]{f.x0, f.x1 + 1};
    }

    static int gx(int x) {
        return (int) Diseno.PIVOTE_X + x;
    }

    static int gz(int z) {
        return Diseno.ZC + z;
    }
}
