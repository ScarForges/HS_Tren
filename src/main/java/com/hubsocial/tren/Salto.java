package com.hubsocial.tren;

final class Salto {
    enum Paso { NADA, AGACHA, VUELO, MUELLE, GUION }

    static final double HUNDE = 0.3, AGACHA_S = 0.5, MUELLE_S = 0.9;
    static final double GRAVEDAD = 9;
    static final double G_BAJA = 1.35, G_SUBE = 1 / Math.pow(2 - 1 / Math.sqrt(G_BAJA), 2);
    static final double EMPUJE = 1.4, MINIMA = 8;
    static volatile double extra = 1;
    volatile double turbo = 1;

    volatile Paso paso = Paso.NADA;
    volatile double alto;
    volatile double rampa;
    int rampaAvisada = Integer.MIN_VALUE;
    long rampaFxNs;
    private double vy, t, g = GRAVEDAD, altura, fuerza;
    private boolean boto;
    volatile boolean despega;
    volatile double golpe;
    volatile double escala = 1;
    private boolean gVuelo;
    private double gA0, gCima, gSube, gBaja, gT;

    boolean activo() {
        return paso != Paso.NADA;
    }

    boolean enAire() {
        return paso == Paso.VUELO || (paso == Paso.GUION && gVuelo);
    }

    void despegar(double cima, double sube, double baja) {
        if (paso != Paso.GUION) {
            paso = Paso.GUION;
            alto = Math.max(0, alto);
        }
        gVuelo = true;
        gA0 = alto;
        gCima = Math.max(cima, alto + 1);
        gSube = Math.max(0.5, sube);
        gBaja = Math.max(0.5, baja);
        gT = 0;
    }

    void soltarGuion() {
        if (paso == Paso.GUION) {
            paso = Paso.NADA;
            gVuelo = false;
            alto = 0;
        }
        escala = 1;
    }

    void pedir(double altura, double gravedad) {
        if (paso == Paso.NADA || paso == Paso.MUELLE) {
            this.altura = altura * extra * turbo;
            g = gravedad;
            boto = false;
            perfecto = false;
            t = 0;
            paso = Paso.AGACHA;
        }
    }

    boolean potenciar(double k) {
        if (paso != Paso.AGACHA || perfecto) {
            return false;
        }
        perfecto = true;
        altura *= k;
        return true;
    }

    volatile boolean perfecto;

    static double vuelo(double altura, double gravedad) {
        return 2 * Math.sqrt(2 * altura * extra / gravedad);
    }

    private double resto;
    private static final double RESTO_TAU = 0.25;

    double velocidad(double v) {
        if (v <= 0.5) {
            resto = 0;
            return v;
        }
        if (paso == Paso.VUELO) {
            resto = Math.max(v * EMPUJE, MINIMA) - v;
        }
        return v + resto;
    }

    void tick(double dt) {
        if (paso != Paso.VUELO && resto > 0) {
            resto = resto < 0.05 ? 0 : resto * Math.exp(-dt / RESTO_TAU);
        }
        if (paso == Paso.NADA) {
            return;
        }
        t += dt;
        switch (paso) {
            case AGACHA -> {
                double f = Math.min(1, t / AGACHA_S), hunde = HUNDE * Math.min(2.2, 0.8 + altura / 6);
                alto = -hunde * (f < 0.8 ? Math.sin(f / 0.8 * Math.PI / 2) : 1 + 0.25 * Math.sin((f - 0.8) / 0.2 * Math.PI));
                if (f >= 1) {
                    vy = Math.sqrt(2 * G_SUBE * g * altura);
                    paso = Paso.VUELO;
                    despega = true;
                }
            }
            case VUELO -> {
                vy -= (vy > 0 ? G_SUBE : G_BAJA) * g * dt;
                alto += vy * dt;
                if (alto <= 0 && vy < 0) {
                    double v = -vy;
                    golpe = Math.max(golpe, v);
                    alto = 0;
                    if (!boto && v > 4) {
                        boto = true;
                        vy = v * 0.28;
                    } else {
                        fuerza = Math.min(1, v / 8 + 0.35);
                        t = 0;
                        paso = Paso.MUELLE;
                    }
                }
            }
            case GUION -> {
                if (gVuelo) {
                    gT += dt * Math.max(0.02, Math.min(1, escala));
                    if (gT < gSube) {
                        double s = gT / gSube;
                        alto = gA0 + (gCima - gA0) * (2 * s - s * s);
                    } else if (gT < gSube + gBaja) {
                        alto = gCima * (1 + Math.cos(Math.PI * (gT - gSube) / gBaja)) / 2;
                    } else {
                        alto = 0;
                        gVuelo = false;
                        paso = Paso.NADA;
                    }
                }
            }
            default -> {
                alto = -HUNDE * fuerza * Math.exp(-4.5 * t) * Math.sin(13 * t);
                if (t >= MUELLE_S) {
                    alto = 0;
                    paso = Paso.NADA;
                }
            }
        }
    }
}
