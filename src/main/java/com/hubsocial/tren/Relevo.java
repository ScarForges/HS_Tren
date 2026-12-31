package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Relevo {
    private enum Paso { ENTRA, LUZ, SALE, REPASO }

    static final double V_TUNEL = 34, ACELERA = 16;
    static final double ENTRA_MAX = 3.4, LUZ_MAX = 9, SALE_S = 2.4, REPASO_S = 2.5, MARTILLO = 0.34;

    private static final Registro LOG = Registro.R;
    private static Tren tren;
    private static Paso paso;
    private static int tunel, fase, viejoX0, viejoX1;
    private static double tPaso, reloj, sigFx, sigMartillo;
    private static boolean pedida;

    private Relevo() {
    }

    static boolean enCurso(Tren t) {
        return paso != null && t != null && t == tren;
    }

    private static int leToca(Juego j) {
        return Math.min(Fases.MAX, j.tramo + 2);
    }

    static boolean toca(Juego j) {
        return j != null && j.abierto && !j.retirado && !Cinematica.activa && Tramos.tieneTunel(j.tramo) && Fases.actual < leToca(j);
    }

    static boolean empezar(Juego j, Vector3d p, double fr, int boca, Store<EntityStore> st) {
        if (paso != null && tren != j.tren) {
            paso = null;
        }
        double dist = Math.max(10, Math.min(26, j.tren.velocidad * 1.3));
        if (paso != null || !toca(j) || fr < boca - dist || fr >= boca - 2) {
            return false;
        }
        tren = j.tren;
        tunel = j.tramo;
        fase = leToca(j);
        viejoX0 = Fases.actual().x0;
        viejoX1 = Fases.actual().x1;
        reloj = 0;
        sigFx = 0;
        sigMartillo = 0;
        pedida = false;
        LOG.log(Level.INFO, "[OffTheRails] Relevo: fase " + Fases.actual + " -> " + fase + " en el tunel " + tunel);
        cambiar(Paso.ENTRA);
        Efectos.silbato(tren, j.mundo);
        Escena.suena(j, "Carga", 0.8f, 1f);
        cortar(j, st, p);
        return true;
    }

    private static void cambiar(Paso nuevo) {
        paso = nuevo;
        tPaso = 0;
    }

    static void paso(Juego j, float dt, Vector3d p, Store<EntityStore> st) {
        if (!enCurso(j.tren) || j.retirado || dt <= 0 || dt > 0.5) {
            return;
        }
        try {
            if (j.estado != Juego.Estado.MARCHA) {
                acabar(j, p, st);
                return;
            }
            reloj += dt;
            tPaso += dt;
            int entra = Tramos.bocaEntrada(tunel), sale = Tramos.bocaSalida(tunel);
            Fases.Fase f = Fases.actual(), nueva = Fases.de(fase);
            double fr = p.x + f.x1 + 1;
            switch (paso) {
                case ENTRA -> {
                    if (fr >= entra) {
                        acelerar(dt);
                        chispas(j, p, f, dt);
                    }
                    if (p.x + nueva.x1 + 5 > entra + 8 && (p.x + f.x0 > entra + 2 || fr > entra + 40 || tPaso > ENTRA_MAX)) {
                        cambiar(Paso.LUZ);
                        cortar(j, st, p);
                        Escena.suena(j, "Rampa", 0.9f, 1f);
                    }
                }
                case LUZ -> {
                    acelerar(dt);
                    chispas(j, p, f, dt);
                    sigMartillo -= dt;
                    if (sigMartillo <= 0) {
                        sigMartillo = MARTILLO * (0.8 + 0.5 * ThreadLocalRandom.current().nextDouble());
                        Escena.suena(j, "Taller", 1f, 1f);
                    }
                    double morro = p.x + nueva.x1 + 1;
                    if (!pedida && (p.x + nueva.x0 > entra + 1 || morro > sale - 60)) {
                        pedida = true;
                        j.cambiarFase(fase, true);
                        Escena.temblar(j, "Impact");
                    }
                    if (morro > sale - 14 || tPaso > LUZ_MAX) {
                        if (!pedida) {
                            pedida = true;
                            j.cambiarFase(fase, true);
                        }
                        j.rematarFase(p, st);
                        cambiar(Paso.SALE);
                        cortar(j, st, p);
                        Efectos.silbato(tren, j.mundo);
                    }
                }
                case SALE -> {
                    tren.velocidad = frenando(j, tPaso);
                    if (fr >= sale - 2 && sigFx < 1e6) {
                        sigFx = 1e9;
                        reventar(j, sale);
                    }
                    if (tPaso >= SALE_S) {
                        cambiar(Paso.REPASO);
                        cortar(j, st, p);
                    }
                }
                case REPASO -> {
                    tren.velocidad = frenando(j, SALE_S + tPaso);
                    if (tPaso >= REPASO_S) {
                        acabar(j, p, st);
                    }
                }
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Relevo: fallo (se corta la secuencia)", fallo);
            acabar(j, p, st);
        }
    }

    private static void acelerar(float dt) {
        tren.velocidad = Math.min(Math.max(V_TUNEL, tren.velocidad), tren.velocidad + ACELERA * dt);
    }

    private static double frenando(Juego j, double t) {
        double cru = Juego.velocidadTramo(Tramos.TRAMOS[j.tramo]);
        double k = Math.min(1, t / (SALE_S + REPASO_S));
        return V_TUNEL + (cru - V_TUNEL) * (1 - Math.cos(Math.PI * k)) / 2;
    }

    private static void acabar(Juego j, Vector3d p, Store<EntityStore> st) {
        try {
            if (Fases.actual < fase && toca(j)) {
                j.cambiarFase(fase, false);
            }
        } finally {
            paso = null;
            tren = null;
        }
        LOG.log(Level.INFO, "[OffTheRails] Relevo: acabado en " + String.format(java.util.Locale.ROOT, "%.1f", reloj) + " s, fase " + Fases.actual);
    }

    static void olvidar(Tren t) {
        if (t != null && t == tren) {
            paso = null;
            tren = null;
        }
    }

    private static Vector3d v(double x, double y, double z) {
        return new Vector3d(x, y, z);
    }

    private static void cortar(Juego j, Store<EntityStore> st, Vector3d p) {
        int fy = j.via.fy, cz = j.via.cz, entra = Tramos.bocaEntrada(tunel), sale = Tramos.bocaSalida(tunel);
        Fases.Fase f = Fases.actual();
        Planos.Corte c = switch (paso) {
            case ENTRA -> {
                Vector3d centro = v((viejoX0 + viejoX1) / 2.0, 1.5, cz + 0.5);
                Planos.Corte e = null;
                for (double[] o : new double[][]{{-1, 0}, {1, 0}, {-1, 5}, {1, 5}}) {
                    Vector3d[] ruta = {v(entra - 20, fy + 3 + o[1], cz + 0.5 + o[0] * 7), v(entra - 8, fy + 5 + o[1], cz + 0.5 + o[0] * 6.5)};
                    if (e == null && Planos.libreEnViaje(j, ruta, 0)) {
                        e = new Planos.Corte("relevo: entra", ENTRA_MAX + 1, ruta, null, centro, false, 66f, 56f, 0f, (float) (0.05 * o[0]),
                                0, 0.08, false, false);
                    }
                }
                yield e != null ? e : new Planos.Corte("relevo: entra (pegado)", ENTRA_MAX + 1, new Vector3d[]{v(viejoX0 - 8, 7, 0), v(viejoX0 - 5, 6, 0)},
                        new Vector3d[]{v(viejoX1 + 10, 3, 0)}, null, true, 68f, 60f, 0f, 0f, 0.02, 0.08, false, false);
            }
            case LUZ -> {
                double x = Fases.de(fase).x1 + 5;
                yield new Planos.Corte("relevo: la luz", LUZ_MAX + 1, new Vector3d[]{v(x, 5.5, -1.5), v(x + 0.5, 4, 1), v(x + 1, 4.5, 0)},
                        new Vector3d[]{v(x + 30, 3, 0.8), v(x + 30, 3.5, -0.6), v(x + 30, 3.5, 0)}, null, true, 62f, 88f, -0.07f, 0.03f,
                        0.05, 0.16, false, false);
            }
            case SALE -> {
                Vector3d centro = v(f.x1 - 5, 2, cz + 0.5);
                Planos.Corte e = null;
                for (double[] o : new double[][]{{-1, 0}, {1, 0}, {-1, 5}, {1, 5}, {-1, 10}}) {
                    Vector3d[] ruta = {v(sale + 34, fy + 1.5 + o[1], cz + 0.5 + o[0] * 8), v(sale + 58, fy + 5 + o[1], cz + 0.5 + o[0] * 11)};
                    if (e == null && Planos.libreEnViaje(j, ruta, 0)) {
                        e = new Planos.Corte("relevo: sale", SALE_S + 1, ruta, null, centro, false, 46f, 66f, 0f, (float) (-0.05 * o[0]),
                                0.02, 0.1, false, false);
                    }
                }
                yield e != null ? e : new Planos.Corte("relevo: sale (pegado)", SALE_S + 1, new Vector3d[]{v(f.x1 + 16, 4, -5), v(f.x1 + 22, 7, -7)},
                        new Vector3d[]{v(f.x1 - 6, 3, 0)}, null, true, 56f, 66f, 0f, 0f, 0.03, 0.08, false, false);
            }
            case REPASO -> {
                double largo = f.x1 - f.x0 + 1, hasta = f.x0 + Math.min(52, largo * 0.75), lejos = 12 + largo * 0.05, avance = tren.velocidad * REPASO_S;
                Vector3d[] mira = {v(f.x0 + 7, 2, 0), v((f.x0 + hasta) / 2 + 9, 2.5, 0), v(hasta + 14, 3, 0)};
                Planos.Corte e = null;
                for (double[] o : new double[][]{{-1, 0, 0}, {1, 0, 0}, {-1, 5, -2}, {1, 5, -2}, {-1, 10, -5}}) {
                    Vector3d[] ruta = {v(f.x0 - 7, 4 + o[1], o[0] * (lejos + o[2] - 3)), v((f.x0 + hasta) / 2, 6 + o[1], o[0] * (lejos + o[2])),
                            v(hasta, 8 + o[1], o[0] * (lejos + o[2] + 1))};
                    if (e != null) {
                        break;
                    }
                    Vector3d[] mundo = new Vector3d[ruta.length];
                    for (int i = 0; i < ruta.length; i++) {
                        mundo[i] = new Vector3d(ruta[i]).add(p);
                    }
                    if (Planos.libreEnViaje(j, mundo, avance)) {
                        e = new Planos.Corte("relevo: repaso", REPASO_S, ruta, mira, null, true, 60f, 70f, (float) (0.04 * o[0]), 0f, 0.03, 0,
                                false, false);
                    }
                }
                yield e != null ? e : new Planos.Corte("relevo: repaso (alto)", REPASO_S, new Vector3d[]{v(f.x0 - 10, 13, -4), v(hasta - 12, 13, -3)},
                        mira, null, true, 64f, 72f, 0f, 0f, 0.03, 0, false, false);
            }
        };
        Planos.corte(j, st, c);
    }

    private static void chispas(Juego j, Vector3d p, Fases.Fase f, float dt) {
        sigFx -= dt;
        if (sigFx > 0) {
            return;
        }
        sigFx = 0.14;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double x = paso == Paso.LUZ ? p.x + Fases.de(fase).x1 + 14 + r.nextDouble() * 10 : p.x + f.x1 - 3;
        for (int l = -1; l <= 1; l += 2) {
            Efectos.fx(j.mundo, Efectos.P_CHISPAS, v(x, p.y - 2 + r.nextDouble() * 5, p.z + l * 6), 1.4f);
        }
        Efectos.fx(j.mundo, Efectos.P_VAPOR, v(x + 4, p.y - 2, p.z + (r.nextBoolean() ? 5 : -5)), 1.8f);
    }

    private static void reventar(Juego j, int sale) {
        int fy = j.via.fy;
        double cz = j.via.cz + 0.5;
        for (int l = -1; l <= 1; l += 2) {
            Efectos.fx(j.mundo, Efectos.P_SILBATO, v(sale + 1, fy + 1, cz + l * 6), 2.4f);
            Efectos.fx(j.mundo, Efectos.P_VAPOR, v(sale + 3, fy - 2, cz + l * 5), 3f);
            Efectos.fx(j.mundo, Efectos.P_CHISPAS, v(sale + 1, fy - 2, cz + l * 4.5), 2f);
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, v(sale + 2, fy - 3, cz + l * 7), 1.6f);
        }
        Escena.suena(j, "Revela", 1f, 1f);
        Escena.temblar(j, "Impact_Strong");
        j.anunciarFase(true);
    }
}
