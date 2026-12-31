package com.hubsocial.tren.gancho;

final class ReinicioMejoras {
    static volatile int partida = Integer.MIN_VALUE;

    private ReinicioMejoras() {
    }

    static synchronized boolean comprobar(int numero) {
        if (numero == partida) {
            return false;
        }
        int antes = partida;
        partida = numero;
        Mejoras.reiniciarTodo();
        MejorasTren.reiniciarTodo();
        Eleccion.reiniciar();
        Gancho.limpiarPendientes();
        Bloques.log("[OffTheRails] partida " + antes + " -> " + numero + ": mejoras del tren y del gancho a nivel 0");
        return true;
    }
}
