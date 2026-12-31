package com.hubsocial.tren;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import java.util.logging.Level;

final class Diseno {
    static final int CHUNKS_X = 4, CHUNKS_Y = 1, CHUNKS_Z = 1;
    static final int LX = CHUNKS_X * 32, LY = CHUNKS_Y * 32, LZ = CHUNKS_Z * 32;
    static final int SUELO = 4;
    static final int Z0 = 12, Z1 = 20, ZC = 16;
    static final double PIVOTE_X = 80, PIVOTE_Y = SUELO, PIVOTE_Z = ZC + 0.5;
    static final int ALTO_ENCIMA = 10;

    private static final Registro LOG = Registro.R;
    record Forma(int[] id, int[] rot, int[] fill, int[] ejes) {
    }

    private static final java.util.concurrent.atomic.AtomicReferenceArray<Forma> FORMAS =
            new java.util.concurrent.atomic.AtomicReferenceArray<>(Fases.MAX + 1);
    static final String[][] CALDERA = {
            {"HS_Gancho_Caldera_Lado", "HS_Gancho_Caldera", "HS_Gancho_Caldera_Lado"},
            {"HS_Gancho_Caldera_Lado", "HS_Gancho_Caldera_Lado", "HS_Gancho_Caldera_Lado"}};
    static final String GANCHO_MAPA = "HS_Gancho_MesaMapa", GANCHO_MESA = "HS_Gancho_Mesa", GANCHO_MESA_TREN = "HS_Gancho_MesaTren",
            GANCHO_MESA_TREN_LADO = "HS_Gancho_MesaTren_Lado", GANCHO_MAPA_LADO = "HS_Gancho_MesaMapa_Lado";
    static final String BARRIL = "Throwable_Explosive_Barrel";

    private Diseno() {
    }

    static int indice(int x, int y, int z) {
        return (y * LZ + z) * LX + x;
    }

    static int[] bloques() {
        return forma().id();
    }

    static Forma forma() {
        return forma(Fases.actual);
    }

    static Forma forma(int n) {
        int k = Fases.de(n).n;
        Forma f = FORMAS.get(k);
        if (f == null) {
            synchronized (Diseno.class) {
                f = FORMAS.get(k);
                if (f == null) {
                    f = desdePrefab(Fases.de(k));
                    FORMAS.set(k, f);
                }
            }
        }
        return f;
    }

    static void olvidar() {
        synchronized (Diseno.class) {
            for (int i = 0; i < FORMAS.length(); i++) {
                FORMAS.set(i, null);
            }
        }
    }

    private static Forma desdePrefab(Fases.Fase fase) {
        int[] id = new int[LX * LY * LZ], rot = new int[LX * LY * LZ], fill = new int[LX * LY * LZ];
        Prefabs.Pieza p = Prefabs.pieza(fase.prefab);
        if (p == null) {
            LOG.log(Level.SEVERE, "[OffTheRails] Falta el prefab " + fase.prefab + ": se usa Tren.prefab.json");
            p = Prefabs.pieza(Prefabs.TREN);
        }
        int fuera = 0;
        if (p != null) {
            for (int i = 0; i < p.n; i++) {
                int x = p.x[i] + (int) PIVOTE_X, y = p.y[i] + SUELO, z = p.z[i] + ZC;
                if (x < 0 || y < 0 || z < 0 || x >= LX || y >= LY || z >= LZ) {
                    fuera++;
                    continue;
                }
                int k = indice(x, y, z);
                id[k] = p.id[i];
                rot[k] = p.rot[i];
                fill[k] = p.fill[i];
            }
        }
        if (fuera > 0) {
            LOG.log(Level.WARNING, "[OffTheRails] " + fuera + " bloques del prefab " + fase.prefab + " se salen del grid y no se ponen");
        }
        int[] ejes = ejes(id, rot, fill);
        piezasGancho(id, rot, fill, fase);
        Forma forma = new Forma(id, rot, fill, ejes);
        Vagones.comprobar(fase, forma);
        return forma;
    }

    private static void enganches(int[] id, Fases.Fase f) {
        int cadena = idSilencioso("Deco_Iron_Chains");
        if (cadena <= 0 || !Vagones.ACTIVO) {
            return;
        }
        for (int c : Vagones.juntas(f)) {
            for (int x = c - 1; x <= c; x++) {
                for (int lado = -1; lado <= 1; lado += 2) {
                    int gx = (int) PIVOTE_X + x, gy = SUELO - 2, gz = ZC + 2 * lado;
                    if (gx >= 0 && gx < LX && id[indice(gx, gy, gz)] == 0) {
                        id[indice(gx, gy, gz)] = cadena;
                    }
                }
            }
        }
    }

    private static int[] ejes(int[] id, int[] rot, int[] fill) {
        int hierro = Bloques.id("Metal_Iron"), n = 0;
        int[] r = new int[LX];
        for (int x = 1; x < LX - 1; x++) {
            if (id[indice(x, SUELO - 3, ZC - 4)] != hierro || id[indice(x, SUELO - 3, ZC - 3)] != hierro) {
                continue;
            }
            r[n++] = x - (int) PIVOTE_X;
            for (int lado = -1; lado <= 1; lado += 2) {
                int[][] celdas = {{x - 1, -2, 4}, {x, -2, 4}, {x + 1, -2, 4}, {x, -3, 4}, {x, -3, 3}};
                for (int[] c : celdas) {
                    int k = indice(c[0], SUELO + c[1], ZC + lado * c[2]);
                    id[k] = rot[k] = fill[k] = 0;
                }
            }
        }
        return java.util.Arrays.copyOf(r, n);
    }

    private static void piezasGancho(int[] id, int[] rot, int[] fill, Fases.Fase f) {
        int cx = Fases.gx(f.caldera);
        if (idSilencioso(CALDERA[0][1]) > 0) {
            for (int y = 0; y < CALDERA.length; y++) {
                for (int k = 0; k < 3; k++) {
                    int b = idSilencioso(CALDERA[y][k]);
                    if (b <= 0) {
                        b = idSilencioso("Rock_Stone_Brick");
                    }
                    poner(id, rot, fill, cx, SUELO + y, ZC - 1 + k, b);
                }
            }
        }
        poner(id, rot, fill, Fases.gx(f.mapa[0]), SUELO, Fases.gz(f.mapa[1]), idSilencioso(GANCHO_MAPA));
        poner(id, rot, fill, Fases.gx(f.mapa[0] - 1), SUELO, Fases.gz(f.mapa[1]), idSilencioso(GANCHO_MAPA_LADO));
        poner(id, rot, fill, Fases.gx(f.mesaTren[0]), SUELO, Fases.gz(f.mesaTren[1]), idSilencioso(GANCHO_MESA_TREN));
        for (int dx = -1; dx <= 1; dx += 2) {
            poner(id, rot, fill, Fases.gx(f.mesaTren[0] + dx), SUELO, Fases.gz(f.mesaTren[1]), idSilencioso(GANCHO_MESA_TREN_LADO));
        }
    }

    static boolean piezaGancho(int b) {
        return b > 0 && (b == idSilencioso(GANCHO_MESA) || b == idSilencioso(GANCHO_MAPA) || b == idSilencioso(GANCHO_MAPA_LADO)
                || b == idSilencioso(GANCHO_MESA_TREN) || b == idSilencioso(GANCHO_MESA_TREN_LADO));
    }

    private static void poner(int[] id, int[] rot, int[] fill, int x, int y, int z, int b) {
        poner(id, rot, fill, x, y, z, b, 0);
    }

    private static void poner(int[] id, int[] rot, int[] fill, int x, int y, int z, int b, int giro) {
        if (b > 0 && x >= 0 && y >= 0 && z >= 0 && x < LX && y < LY && z < LZ) {
            int k = indice(x, y, z);
            id[k] = b;
            rot[k] = giro;
            fill[k] = 0;
        }
    }

    static int idSilencioso(String nombre) {
        try {
            int i = BlockType.getAssetMap().getIndex(nombre);
            return Math.max(0, i);
        } catch (Throwable t) {
            return 0;
        }
    }

    static double x0() {
        return PIVOTE_X + Fases.actual().x0;
    }

    static double x1() {
        return PIVOTE_X + Fases.actual().x1;
    }

    static boolean enCaldera(double lx, double ly, double lz) {
        return encima(lx, ly, lz) && dentro(Fases.actual().entrega, lx, lz);
    }

    static boolean enCabina(double lx, double ly, double lz) {
        return encima(lx, ly, lz) && dentro(Fases.actual().cabina, lx, lz);
    }

    private static boolean dentro(double[] caja, double lx, double lz) {
        double px = lx - PIVOTE_X, pz = lz - ZC;
        return px >= caja[0] && px < caja[1] && pz >= caja[2] && pz < caja[3];
    }

    static boolean encima(double lx, double ly, double lz) {
        if (ly < SUELO - 1.5 || ly > SUELO + ALTO_ENCIMA) {
            return false;
        }
        Fases.Fase f = Fases.actual();
        return lx >= PIVOTE_X + f.x0 && lx <= PIVOTE_X + f.x1 + 1 && lz >= Z0 && lz <= Z1 + 1;
    }
}
