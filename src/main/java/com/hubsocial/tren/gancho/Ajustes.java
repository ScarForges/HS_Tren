package com.hubsocial.tren.gancho;

final class Ajustes {
    private Ajustes() {
    }

    static volatile double alcance = 22;
    static volatile double velIda = 30;
    static volatile double velVuelta = 26;
    static volatile double multAlcance = 1;
    static volatile double multVelocidad = 1;
    static volatile int itemsPorTiron = 1;
    static volatile double radioEnganche = 3.0;
    static final double RADIO_ENTREGA = 1.4;
    static final double T_MAX_VUELTA = 5.0;

    static volatile int unidadesPorBloque = 2;
    static volatile int separacion = 24;
    static final int DELANTE_MIN = 60, DELANTE_MAX = 120;
    static final int DETRAS_BORRAR = 60;
    static final int LADO_MIN = 13, LADO_MAX = 22;
    static final int TIRONES_MIN = 2, TIRONES_MAX = 3;

    static double alcanceReal() {
        return alcance * multAlcance;
    }

    static double velIdaReal() {
        return velIda * multVelocidad;
    }

    static double velVueltaReal() {
        return velVuelta * multVelocidad;
    }

    static double alcanceDe(java.util.UUID u) {
        return alcanceReal() * Mejoras.de(u).multAlcance() * Eleccion.multAlcance();
    }

    static double velIdaDe(java.util.UUID u) {
        return velIdaReal() * Mejoras.de(u).multVelocidad() * Eleccion.multGancho();
    }

    static double velVueltaDe(java.util.UUID u) {
        return velVueltaReal() * Mejoras.de(u).multVelocidad() * Eleccion.multGancho();
    }

    static int itemsDe(java.util.UUID u) {
        return Math.max(1, itemsPorTiron) * Math.max(1, Mejoras.de(u).items()) + Eleccion.n("doble");
    }

    static volatile float escalaCarga = 3.0f;

    static boolean sabotaje() {
        return "1".equals(System.getProperty("hs.gancho.sabotaje"));
    }

    static volatile boolean traza = "1".equals(System.getProperty("hs.gancho.autoprueba"));
}
