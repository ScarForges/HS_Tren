package com.hubsocial.tren;

final class Mesas {
    record Mesa(String bloque, String nombre, int x, int z, int desdeTramo) {
    }

    static final Mesa[] TODAS = {
    };

    private Mesas() {
    }

    static Mesa enFase(Mesa m) {
        int[] c = Fases.actual().mesas.get(m.bloque());
        return c == null ? null : new Mesa(m.bloque(), m.nombre(), Fases.gx(c[0]), Fases.gz(c[1]), m.desdeTramo());
    }

    static String nueva(int tramo) {
        for (Mesa m : TODAS) {
            if (m.desdeTramo() == tramo && tramo > 0) {
                return Rotulos.nombre(m);
            }
        }
        return null;
    }
}
