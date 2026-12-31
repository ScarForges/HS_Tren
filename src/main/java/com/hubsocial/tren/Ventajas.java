package com.hubsocial.tren;

final class Ventajas {
    static volatile int mirador;
    static volatile int carga;

    static volatile int vagones;

    private Ventajas() {
    }

    static void vagones(int nivel) {
        int n = Math.max(0, Math.min(Fases.MAX - 1, nivel));
        int antes = vagones;
        vagones = n;
        if (n <= antes) {
            return;
        }
        Juego j = Partida.P.activo;
        if (j != null) {
            j.mundo.execute(() -> {
                Juego a = Partida.P.activo;
                if (a != null && a.mundo == j.mundo && Fases.actual < n + 1) {
                    a.cambiarFase(n + 1);
                }
            });
        }
    }

    static void fijar(int nivelMirador, int nivelCarga) {
        int antes = mirador;
        mirador = Math.max(0, Math.min(3, nivelMirador));
        carga = Math.max(0, Math.min(Tren.EXTRAS.length, nivelCarga));
        if (mirador > antes) {
            Juego j = Partida.P.activo;
            if (j != null) {
                j.mundo.execute(() -> Cubi.mirador(j, true));
            }
        }
    }
}
