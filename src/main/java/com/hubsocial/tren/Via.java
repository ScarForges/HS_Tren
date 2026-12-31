package com.hubsocial.tren;

import com.hypixel.hytale.server.core.universe.world.World;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Via {
    static final int ANCHO = 7;
    static final int LADO_NODO = 6;
    static final int PILAR_MAX = 72;
    static final int PRESUPUESTO = 4;
    static final int DELANTE = 260;
    static final int PARED = 8, TECHO = 12;
    static final int BOCA_ANCHO = 18, BOCA_ALTO = 22;

    static int medioHueco(int yy) {
        if (yy <= -6 || yy >= TECHO) {
            return -1;
        }
        return yy == TECHO - 1 ? 4 : yy == TECHO - 2 ? 6 : PARED - 1;
    }

    static int medioArco(int yy) {
        if (yy < -5 || yy > TECHO + 1) {
            return -1;
        }
        return yy <= TECHO - 2 ? PARED + 1 : yy == TECHO - 1 ? PARED : yy == TECHO ? PARED - 1 : PARED - 3;
    }

    static final class Nodo {
        final int x, y, z;
        final Tramos.Tramo tramo;

        Nodo(int x, int y, int z, Tramos.Tramo tramo) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.tramo = tramo;
        }
    }

    final World mundo;
    private Tramos.Tramo tramo;
    final int cz, fy;
    int siguienteX;
    static final boolean HAY_NODOS = false;
    int siguienteNodoX;
    int tunelDesde = Integer.MAX_VALUE, tunelHasta = Integer.MAX_VALUE;
    final boolean[] abierto = new boolean[Tramos.TUNELES], tapiada = new boolean[Tramos.TUNELES];
    static final int TAPIA = 3;
    final List<Nodo> nodos = new ArrayList<>();
    final Barranco barranco = new Barranco(this);

    Via(World mundo, int cz, int fy, int desdeX) {
        this.mundo = mundo;
        this.cz = cz;
        this.fy = fy;
        this.siguienteX = desdeX;
        this.siguienteNodoX = desdeX + 30;
        this.tramo = Tramos.TRAMOS[Tramos.nivel(desdeX)];
    }

    boolean enTunel(int x) {
        return Tramos.tunelDe(x) >= 0;
    }

    void abrirHasta(int hastaX, int presupuesto) {
        barranco.paso();
        int hechas = 0;
        while (siguienteX <= hastaX && hechas < presupuesto) {
            int margenZ = enSalida(siguienteX) ? SALIDA_FONDO + 2 : BOCA_ANCHO;
            if (!Bloques.cargado(mundo, siguienteX, fy, cz - BOCA_ANCHO)
                    || !Bloques.cargado(mundo, siguienteX, fy, cz + margenZ)
                    || !Bloques.cargado(mundo, siguienteX, fy - 16, cz)) {
                return;
            }
            if ((enEstacion(siguienteX) || enSalida(siguienteX))
                    && !Bloques.cargado(mundo, siguienteX + 1, fy, cz - ANCHO - 1)) {
                return;
            }
            boolean t = enTunel(siguienteX), cargada = !t && (enTunel(siguienteX + RELIEVE) || enTunel(siguienteX - RELIEVE) || decoradoEn(siguienteX) != null);
            columna(siguienteX);
            siguienteX++;
            hechas += t || cargada ? 2 : 1;
        }
    }

    private static boolean mirador(int x) {
        for (int k = 0; k < Tramos.SIERRAS; k++) {
            int s = Tramos.bocaSalida(k);
            if (x > s && x <= s + 40) {
                return true;
            }
        }
        return false;
    }

    private int roca() {
        int r = Bloques.id(tramo.roca());
        return r != 0 ? r : Bloques.id("Rock_Stone");
    }

    private static int primero(String... nombres) {
        for (String n : nombres) {
            int i = Bloques.id(n);
            if (i != 0) {
                return i;
            }
        }
        return 0;
    }

    static final int TERRAPLEN_MAX = 10;
    static final int PUENTE_DESDE = 6;
    static final int VANO = 18, CABALLETE = 6;
    static final int SENAL_CADA = 160;
    static final int ESTACION_CADA = 700, ESTACION_PRIMERA = 260, ESTACION_LARGO = 28;

    private EstiloVia estilo() {
        return EstiloVia.de(tramo);
    }

    private static int b(String nombre) {
        int i = Bloques.id(nombre);
        return i != 0 ? i : Bloques.id("Rock_Stone");
    }

    private int hueco(int x) {
        int n = 0;
        for (int y = fy - 6; n < 64; y--, n++) {
            if (Bloques.get(mundo, x, y, cz) != 0) {
                break;
            }
        }
        return n;
    }

    private int bajar(int x, int y, int z, int id, int max) {
        int n = 0;
        for (; n < max; y--, n++) {
            if (Bloques.get(mundo, x, y, z) != 0) {
                break;
            }
            Bloques.set(mundo, x, y, z, id);
        }
        return n;
    }

    private void columna(int x) {
        if (Tramos.enEspacio(x)) {
            return;
        }
        int v = (int) Math.floor(Tramos.virt(x)), f5 = Tramos.FV[Tramos.SIERRAS];
        if (v >= f5 - Despegue.RAMPA && v < f5) {
            rampaEspacio(x, x - v + f5);
            return;
        }
        tramo = Tramos.TRAMOS[Tramos.nivel(x)];
        boolean tunel = enTunel(x);
        int extra = mirador(x) ? 10 : 0;
        if (tunel) {
            for (int y = fy - 4; y < fy + TECHO; y++) {
                int m = medioHueco(y - fy);
                for (int z = cz - m; z <= cz + m; z++) {
                    if (Bloques.get(mundo, x, y, z) > 0) {
                        Bloques.set(mundo, x, y, z, 0);
                    }
                }
            }
        }
        for (int z = cz - ANCHO - 3 - extra; !tunel && z <= cz + ANCHO + 3 + extra; z++) {
            int dz = Math.abs(z - cz);
            int desdeY = dz <= ANCHO ? fy - 4 : fy - 4 + (dz - ANCHO) * (extra > 0 ? 1 : 3);
            for (int y = desdeY; y <= fy + 14; y++) {
                if (Bloques.get(mundo, x, y, z) > 0) {
                    Bloques.setPrefab(mundo, x, y, z, 0);
                }
            }
        }
        if (!tunel && enCorte(x)) {
            corte(x);
            seguir(x, ultimoPuente);
            vereda(x, true, null);
            return;
        }
        int hu = tunel ? 0 : hueco(x);
        boolean seguido = x == ultimaCol + 1;
        boolean venia = seguido && ultimoPuente;
        boolean puente = !tunel && (Tramos.enAbismo(x)
                || (venia ? hu >= 3 || hueco(x + 2) >= PUENTE_DESDE : hu >= PUENTE_DESDE && hueco(x + 2) >= 4));
        boolean trasCorte = seguido && enCorte(x - 1);
        if (seguido && puente && !ultimoPuente) {
            estribo(trasCorte ? x : x - 1, x);
        } else if (seguido && !puente && ultimoPuente) {
            estribo(trasCorte ? x : x - 1, x);
        }
        seguir(x, puente);
        if (puente) {
            apuntarPuente(x, Math.max(hu, 20));
            camaViaducto(x);
            puente(x, hu);
            estilo().adornarPuente(mundo, fy, cz, x);
        } else {
            Prefabs.Pieza pv = Prefabs.pieza("HS_Tren/Via_" + tramo.mundo().replace("HS_Tren_", "") + ".prefab.json");
            if (pv == null) {
                pv = Prefabs.pieza(Prefabs.VIA);
            }
            if (pv != null) {
                camaPrefab(x, pv, tunel);
            } else {
                cama(x, tunel, false);
            }
        }
        if (tunel) {
            tunel(x);
        } else {
            if (!relieve(x) && (Tramos.tunelDe(x + 1) >= 0 || Tramos.tunelDe(x - 1) >= 0)) {
                contrafuertes(x);
            }
            if (!puente) {
                estacion(x);
            }
            salida(x);
            if (!puente && Math.floorMod(x, SENAL_CADA) == SENAL_CADA / 2 && !enEstacion(x) && !enSalida(x)
                    && Rampa.corteDe(x + 0.5) == null && !enCorte(x - 1) && !enCorte(x + 1)) {
                senal(x);
            }
            Rampa.construir(this, x);
            int[] d = decoradoEn(x);
            decorado(x, puente, d);
            vereda(x, puente, d);
        }
        if (HAY_NODOS && !tunel && x >= siguienteNodoX && !enTunel(x + 20)) {
            nodo(x);
        }
    }

    private int ultimaCol = Integer.MIN_VALUE;
    private boolean ultimoPuente;

    private void seguir(int x, boolean puente) {
        ultimaCol = x;
        ultimoPuente = puente;
    }

    private void estribo(int a, int b) {
        EstiloVia e = estilo();
        int piedra = e.caballete() ? roca() : b(e.pilar()), relleno = roca();
        for (int x = a; x <= b; x++) {
            for (int dz = -6; dz <= 6; dz++) {
                int z = cz + dz, ad = Math.abs(dz);
                if (ad <= 5) {
                    bajar(x, fy - 6, z, ad == 5 || ad == 0 ? piedra : relleno, PILAR_MAX);
                } else {
                    bajar(x, fy - 7, z, piedra, 6);
                }
            }
            Bloques.set(mundo, x, fy - 5, cz - 5, piedra);
            Bloques.set(mundo, x, fy - 5, cz + 5, piedra);
        }
    }

    private void rampaEspacio(int x, int f5) {
        int d = x - (f5 - Despegue.RAMPA);
        int sube = (int) Math.floor(Despegue.rampa(d + 0.5));
        int yBase = fy - 5 + sube;
        int ultima = Despegue.RAMPA - 1;
        int hierro = b("Metal_Iron_Smooth"), bronce = b("Metal_Bronze_Smooth"), carril = b("Metal_Iron_Half");
        int farol = b("Deco_Lantern");
        for (int z = cz - 5; z <= cz + 5; z++) {
            int dz = Math.abs(z - cz);
            for (int y = yBase + 1; y <= fy + 14; y++) {
                if (Bloques.get(mundo, x, y, z) > 0) {
                    Bloques.set(mundo, x, y, z, 0);
                }
            }
            if (dz <= 4) {
                Bloques.set(mundo, x, yBase, z, dz == 4 || d % 4 == 0 ? bronce : hierro);
                Bloques.set(mundo, x, yBase + 1, z, dz == 3 ? carril : 0);
                Bloques.set(mundo, x, yBase - 1, z, hierro);
            } else {
                Bloques.set(mundo, x, yBase, z, bronce);
                if (d % 6 == 0 || d == ultima) {
                    Bloques.set(mundo, x, yBase + 1, z, farol);
                }
            }
        }
        if (d % 8 == 0 || d == ultima) {
            for (int dz : new int[]{-4, 4}) {
                bajar(x, yBase - 2, cz + dz, hierro, PILAR_MAX);
            }
        }
    }

    static int anchoCorte(int k) {
        return 6 + k / 2;
    }

    private static final java.util.Map<Long, Integer> PUNTOS = new java.util.concurrent.ConcurrentHashMap<>();

    static int punto(int k, double f) {
        return Tramos.aMundo(puntoV(k, f));
    }

    static int puntoV(int k, double f) {
        return PUNTOS.computeIfAbsent(k * 1_000_003L + Double.doubleToLongBits(f) * 31, q -> {
            int a = k == 0 ? 60 : Tramos.bocaSalidaV(k - 1) + 60, b = k < Tramos.TUNELES ? Tramos.bocaEntradaV(k) - 200 : Tramos.FV[k] - 300;
            int x = (int) (a + (b - a) * f);
            for (int v = 0; v < 8; v++) {
                boolean libre = true;
                for (int d = -36; d <= 40 && libre; d += 4) {
                    libre = estacionDeV(x + d) == Integer.MIN_VALUE;
                }
                if (libre) {
                    break;
                }
                x += 20;
            }
            return x;
        });
    }

    private static final double[] CORTES = {0.22};

    static int[] corteDesdeV(int k, double v) {
        if (k >= 6) {
            return null;
        }
        for (double f : CORTES) {
            int c = puntoV(k, f), n = anchoCorte(k);
            if (c + n > v && c + n < Tramos.FV[Tramos.SIERRAS] - 60) {
                return new int[]{c, n};
            }
        }
        return null;
    }

    static int[] corteDesde(int k, double x) {
        int x0 = (int) Math.floor(x);
        if (enCorte(x0)) {
            int a = x0;
            while (x0 - a < 24 && enCorte(a - 1)) {
                a--;
            }
            int n = 1;
            while (n < 24 && enCorte(a + n)) {
                n++;
            }
            return new int[]{a, n};
        }
        for (int d = 1; d <= 400; d++) {
            if (enCorte(x0 + d)) {
                int a = x0 + d, n = 1;
                while (n < 24 && enCorte(a + n)) {
                    n++;
                }
                return new int[]{a, n};
            }
        }
        return null;
    }

    static boolean enCorte(int x) {
        return corteEn(x) != null;
    }

    static int[] corteEn(int x) {
        int[] r = Frontera.actual.corteRep(x, anchoCorte(Math.min(5, Tramos.nivel(x))));
        if (r == null || r.length == 2) {
            return r;
        }
        int v = (int) Math.floor(Tramos.virt(x));
        int[] c = corteDesdeV(Tramos.nivelV(v), v);
        return c != null && v >= c[0] && v < c[0] + c[1] ? new int[]{x - (v - c[0]), c[1]} : null;
    }

    private static boolean enCorteViejo(int x) {
        int v = (int) Math.floor(Tramos.virt(x));
        int[] c = corteDesdeV(Tramos.nivelV(v), v);
        return c != null && v >= c[0] && v < c[0] + c[1];
    }

    private void corte(int x) {
        int[] c = corteEn(x);
        barranco.encargar(c[0], c[1]);
        int dentro = Math.min(x - c[0], c[0] + c[1] - 1 - x), hondo = 7 + 4 * Math.min(2, dentro);
        for (int dz = -ANCHO - 4; dz <= ANCHO + 4; dz++) {
            int h = hondo - Math.floorMod(x * 7 + dz * 13, 3);
            for (int y = fy - 4; y > fy - 5 - h; y--) {
                if (Bloques.get(mundo, x, y, cz + dz) > 0) {
                    Bloques.set(mundo, x, y, cz + dz, 0);
                }
            }
        }
    }

    List<int[]> hundir(int x, int hondo) {
        List<int[]> r = new ArrayList<>();
        for (int dz = -6; dz <= 6; dz++) {
            int h = hondo - Math.floorMod(x * 5 + dz * 11, 3) - Math.max(0, Math.abs(dz) - 4);
            for (int y = fy - 4; y > fy - 5 - h; y--) {
                int id = Bloques.get(mundo, x, y, cz + dz);
                if (id <= 0) {
                    continue;
                }
                Bloques.set(mundo, x, y, cz + dz, 0);
                if (y >= fy - 5 && r.size() < 3 && Math.floorMod(dz * 7 + x, 4) == 0) {
                    r.add(new int[]{x, y, cz + dz, id});
                }
            }
        }
        return r;
    }

    private void cama(int x, boolean tunel, boolean puente) {
        EstiloVia e = estilo();
        int balasto = b(e.balasto()), borde = b(e.borde()), traviesa = b(e.traviesa()), carril = b(e.carril());
        int tablero = b(e.tablero()), barandilla = b(e.barandilla()), relleno = roca();
        boolean conTraviesa = Math.floorMod(x, 2) == 0;
        int lado = puente ? 4 : ANCHO;
        for (int z = cz - lado; z <= cz + lado; z++) {
            int dz = Math.abs(z - cz);
            int arriba = dz <= 5 ? fy - 5 : fy - 5 - (dz - 5);
            int id = dz <= 4 && conTraviesa ? traviesa : dz <= 4 ? (puente ? tablero : balasto) : borde;
            Bloques.set(mundo, x, arriba, z, id);
            poner(x, fy - 4, z, dz == 3 ? carril : 0);
            if (!tunel && !puente) {
                int n = 0;
                for (int y = arriba - 1; n < TERRAPLEN_MAX; y--, n++) {
                    if (Bloques.get(mundo, x, y, z) != 0) {
                        break;
                    }
                    Bloques.set(mundo, x, y, z, n == 0 && dz <= 4 ? balasto : relleno);
                }
            }
        }
        if (puente) {
            Bloques.set(mundo, x, fy - 4, cz - 5, barandilla);
            Bloques.set(mundo, x, fy - 4, cz + 5, barandilla);
            Bloques.set(mundo, x, fy - 5, cz - 5, tablero);
            Bloques.set(mundo, x, fy - 5, cz + 5, tablero);
        }
    }

    private void camaPrefab(int x, Prefabs.Pieza pv, boolean sinTerraplen) {
        int col = pv.minX + Math.floorMod(x, pv.largo());
        java.util.Map<Integer, Integer> bajo = new java.util.HashMap<>();
        for (int i = 0; i < pv.n; i++) {
            if (pv.x[i] != col) {
                continue;
            }
            int y = fy + pv.y[i], z = cz + pv.z[i];
            Bloques.set(mundo, x, y, z, pv.id[i], pv.rot[i], pv.fill[i]);
            if (pv.id[i] != 0) {
                bajo.merge(z, y, Math::min);
            }
        }
        if (!sinTerraplen) {
            int relleno = roca();
            for (var en : bajo.entrySet()) {
                bajar(x, en.getValue() - 1, en.getKey(), relleno, TERRAPLEN_MAX);
            }
        }
    }

    private final java.util.ArrayDeque<int[]> puentes = new java.util.ArrayDeque<>();

    private static boolean soloCorte(int a, int b) {
        if (b < a || b - a > 24) {
            return false;
        }
        for (int x = a; x <= b; x++) {
            if (!enCorte(x)) {
                return false;
            }
        }
        return true;
    }

    private void apuntarPuente(int x, int hondo) {
        int[] u = puentes.peekLast();
        if (u != null && x <= u[1]) {
            return;
        }
        if (u != null && (x == u[1] + 1 || soloCorte(u[1] + 1, x - 1))) {
            u[1] = x;
            u[2] = Math.max(u[2], hondo);
            return;
        }
        puentes.addLast(new int[]{x, x, hondo});
        while (puentes.size() > 16) {
            puentes.pollFirst();
        }
    }

    boolean sobrePuente(double x) {
        for (int[] u : puentes) {
            if (x >= u[0] && x <= u[1] + 1) {
                return true;
            }
        }
        return false;
    }

    int[] puenteDesde(double x) {
        for (int[] u : puentes) {
            if (u[0] >= x && u[1] - u[0] >= 15 && u[2] >= 10) {
                return u.clone();
            }
        }
        return null;
    }

    private void camaViaducto(int x) {
        EstiloVia e = estilo();
        int traviesa = b(e.traviesa()), carril = b(e.carril());
        int tablero = b(e.tablero()), pilar = b(e.pilar()), barandilla = b(e.barandilla());
        boolean conTraviesa = Math.floorMod(x, 2) == 0;
        for (int z = cz - 4; z <= cz + 4; z++) {
            int dz = Math.abs(z - cz);
            Bloques.set(mundo, x, fy - 5, z, conTraviesa ? traviesa : tablero);
            poner(x, fy - 4, z, dz == 3 ? carril : 0);
        }
        boolean enPila = !e.caballete() && Math.floorMod(x, VANO) == 1;
        for (int s = -1; s <= 1; s += 2) {
            Bloques.set(mundo, x, fy - 5, cz + s * 5, pilar);
            Bloques.set(mundo, x, fy - 4, cz + s * 5, enPila ? pilar : barandilla);
            if (enPila) {
                Bloques.set(mundo, x, fy - 5, cz + s * 6, pilar);
                Bloques.set(mundo, x, fy - 4, cz + s * 6, b("Deco_Lantern"));
            }
        }
    }

    private void puente(int x, int hondo) {
        EstiloVia e = estilo();
        int pilar = b(e.pilar()), tablero = b(e.tablero()), claro = b(e.realce());
        switch (e.puente()) {
            case TORNAPUNTAS -> tornapuntas(x, tablero, claro);
            case CABALLETE -> caballete(x, pilar);
            case CELOSIA -> celosia(x, pilar, claro);
            default -> arcos(x, hondo, pilar, tablero, claro, e.puente() == EstiloVia.Puente.OJIVAL);
        }
    }

    private boolean siAire(int x, int y, int z, int id, int rot) {
        if (Bloques.get(mundo, x, y, z) != 0) {
            return false;
        }
        Bloques.set(mundo, x, y, z, id, rot, 0);
        return true;
    }

    private void tornapuntas(int x, int madera, int piedra) {
        int m = Math.floorMod(x, 12);
        for (int s = -1; s <= 1; s += 2) {
            Bloques.set(mundo, x, fy - 6, cz + s * 4, madera);
            if (m <= 1) {
                for (int dz = 3; dz <= 4; dz++) {
                    bajar(x, dz == 4 ? fy - 7 : fy - 6, cz + s * dz, piedra, PILAR_MAX);
                }
                siAire(x, fy - 13, cz + s * 5, piedra, 0);
            } else {
                int d = Math.min(m - 1, 12 - m);
                if (d <= 6) {
                    siAire(x, fy - 13 + d, cz + s * 4, madera, 0);
                    if (d < 6) {
                        siAire(x, fy - 12 + d, cz + s * 4, madera, 0);
                    }
                }
            }
        }
        if (m <= 1) {
            for (int dz = -2; dz <= 2; dz++) {
                siAire(x, fy - 6, cz + dz, piedra, 0);
                siAire(x, fy - 13, cz + dz, piedra, 0);
            }
        }
    }

    private void caballete(int x, int viga) {
        int tronco = b(estilo().tablero().replace("_Planks", "_Decorative")), m = Math.floorMod(x, CABALLETE);
        for (int s = -1; s <= 1; s += 2) {
            Bloques.set(mundo, x, fy - 6, cz + s * 4, tronco);
            if (m == 0) {
                int dz = 4;
                for (int n = 0; n < PILAR_MAX; n++) {
                    int y = fy - 7 - n;
                    if (!siAire(x, y, cz + s * dz, tronco, 0)) {
                        break;
                    }
                    if (n % 6 == 5 && dz < 9) {
                        dz++;
                        siAire(x, y, cz + s * dz, tronco, 0);
                    }
                }
            } else if (m != CABALLETE / 2) {
                siAire(x, fy - 6 - m, cz + s * 4, viga, 0);
                siAire(x, fy - 6 - (CABALLETE - m), cz + s * 4, viga, 0);
            } else {
                siAire(x, fy - 6 - m, cz + s * 4, tronco, 0);
            }
        }
        if (m == 0) {
            for (int n = 3; n < PILAR_MAX; n += 5) {
                int y = fy - 7 - n;
                if (Bloques.get(mundo, x, y, cz) != 0) {
                    break;
                }
                int hasta = Math.min(9, 4 + (n + 1) / 6);
                for (int dz = -hasta; dz <= hasta; dz++) {
                    siAire(x, y, cz + dz, tronco, 0);
                }
            }
        }
    }

    private void celosia(int x, int piedra, int cobre) {
        int m = Math.floorMod(x, VANO), abajo = fy - 13;
        if (m <= 2) {
            for (int dz = -4; dz <= 4; dz++) {
                if (m == 1 || Math.abs(dz) >= 3) {
                    bajar(x, fy - 6, cz + dz, piedra, PILAR_MAX);
                }
            }
            for (int s = -1; s <= 1; s += 2) {
                siAire(x, abajo - 1, cz + s * 5, piedra, 0);
                siAire(x, fy - 6, cz + s * 5, b("Soil_Snow_Brick"), 0);
            }
            return;
        }
        int alto = Math.abs(Math.floorMod(m - 3, 10) - 5), liso = b("Metal_Copper_Smooth");
        for (int s = -1; s <= 1; s += 2) {
            siAire(x, fy - 6, cz + s * 4, cobre, 0);
            siAire(x, abajo, cz + s * 4, cobre, 0);
            siAire(x, abajo + 1 + alto, cz + s * 4, liso, 0);
            if (alto > 0) {
                siAire(x, abajo + alto, cz + s * 4, liso, 0);
            }
        }
        if (alto == 0 || alto == 5) {
            for (int dz = -3; dz <= 3; dz++) {
                siAire(x, alto == 0 ? abajo : fy - 6, cz + dz, cobre, 0);
            }
        }
    }

    private void arcos(int x, int hondo, int pilar, int tablero, int claro, boolean ojiva) {
        int m = Math.floorMod(x, VANO);
        if (m <= 2) {
            for (int dz = -4; dz <= 4; dz++) {
                boolean cara = Math.abs(dz) == 4;
                for (int n = 0; n < PILAR_MAX; n++) {
                    int y = fy - 6 - n;
                    if (!siAire(x, y, cz + dz, cara && n % 12 == 11 ? claro : cara || m == 1 ? pilar : tablero, 0)) {
                        break;
                    }
                }
            }
            for (int dz : new int[]{-5, 5}) {
                Bloques.set(mundo, x, fy - 6, cz + dz, pilar);
                if (m == 1) {
                    bajar(x, fy - 7, cz + dz, pilar, PILAR_MAX);
                }
            }
        } else {
            double u = Math.max(-0.98, Math.min(0.98, (m - 10.0) / 7.5));
            double flecha = ojiva ? 0.9 * Math.pow(Math.abs(u), 1.15) : 1.0 - Math.sqrt(Math.max(0.0, 1.0 - u * u));
            int grueso = 2 + (int) Math.round((ojiva ? 14.0 : 11.0) * flecha);
            for (int dz = -4; dz <= 4; dz++) {
                boolean cara = Math.abs(dz) == 4;
                for (int n = 0; n < grueso; n++) {
                    if (!siAire(x, fy - 6 - n, cz + dz, cara ? n == grueso - 1 ? claro : pilar : tablero, 0)) {
                        break;
                    }
                }
            }
            Bloques.set(mundo, x, fy - 6, cz - 5, tablero);
            Bloques.set(mundo, x, fy - 6, cz + 5, tablero);
            if (ojiva && m == 10) {
                for (int n = 0; n < 4; n++) {
                    siAire(x, fy - 6 - grueso - n, cz, b("Deco_Iron_Chains_Vertical"), 1);
                }
                siAire(x, fy - 10 - grueso, cz, b("Deco_Lantern_Ceiling"), 0);
            }
        }
        if (!ojiva && Tramos.enAbismo(x) && hondo >= ARCADA_HONDO) {
            arcadaBaja(x, m, pilar, tablero, claro);
        }
    }

    static final int ARCADA_BAJA = 24, ARCADA_HONDO = 36;

    private void arcadaBaja(int x, int m, int pilar, int tablero, int claro) {
        int y = fy - 6 - ARCADA_BAJA;
        if (m <= 2) {
            for (int dz : new int[]{-5, 5}) {
                Bloques.set(mundo, x, y, cz + dz, claro);
            }
            return;
        }
        double u = Math.max(-0.98, Math.min(0.98, (m - 10.0) / 7.5));
        int grueso = 2 + (int) Math.round(8.0 * (1.0 - Math.sqrt(Math.max(0.0, 1.0 - u * u))));
        for (int dz = -3; dz <= 3; dz++) {
            boolean cara = Math.abs(dz) == 3;
            for (int n = 0; n < grueso; n++) {
                if (!siAire(x, y - n, cz + dz, cara ? n == grueso - 1 ? claro : pilar : tablero, 0)) {
                    break;
                }
            }
        }
        if (m == 10) {
            Bloques.set(mundo, x, y - grueso, cz, b("Deco_Lantern_Ceiling"));
        }
    }

    static final int PASO_CADA = 112, PASO_LARGO = 14, PASO_FONDO = 10, PASO_DZ = 12;
    static final int COLGADO_VANOS = 7, COLGADO_LARGO = 13;
    static final int PASO_OTRO = 15, OTROS = 4;

    private static final java.util.Map<String, String[]> PASOS = java.util.Map.of(
            "HS_Tren_Pradera", new String[]{"Vagoneta", "Paso_Nivel", "Torre_Agua", "Espantapajaros"},
            "HS_Tren_Bosque", new String[]{"Campamento", "Caracol", "Tirachinas", "Cargadero"},
            "HS_Tren_Canon", new String[]{"Tunel_Pintado", "Excavacion", "Salon", "Via_Muerta"},
            "HS_Tren_Tundra", new String[]{"Yeti", "Iglu", "Munecos", "Vagon_Helado"},
            "HS_Tren_Desierto", new String[]{"Colgado_Helados", "Colgado_Pesca", "Colgado_Salina"},
            "HS_Tren_Volcan", new String[]{"Colgado_Fragua", "Colgado_Banera", "Colgado_Asado"});

    static int[] decoradoEn(int x) {
        if (Tramos.enEspacio(x)) {
            return null;
        }
        int x0, largo, i, otro;
        if (Tramos.enAbismo(x)) {
            int paso = VANO * COLGADO_VANOS;
            i = Math.floorDiv(x + 5, paso);
            x0 = i * paso - 5;
            largo = COLGADO_LARGO;
            otro = VANO;
        } else {
            i = Math.floorDiv(x, PASO_CADA);
            x0 = i * PASO_CADA + 14 + azar(i, 3, 7) % 24;
            largo = PASO_LARGO;
            otro = PASO_OTRO;
        }
        if (x < x0 || x >= x0 + OTROS * otro + largo) {
            return null;
        }
        for (int v = 0; v <= OTROS && x >= x0; v++, x0 += otro) {
            if (sitioDecorado(x0, largo)) {
                return x < x0 + largo ? new int[]{x0, largo, (i & 1) == 0 ? 1 : -1, i} : null;
            }
        }
        return null;
    }

    private static boolean sitioDecorado(int x0, int largo) {
        if (Tramos.nivel(x0) != Tramos.nivel(x0 + largo) || Tramos.enAbismo(x0) != Tramos.enAbismo(x0 + largo)) {
            return false;
        }
        for (int d = -60; d <= largo + 30; d += 5) {
            int q = x0 + d;
            if (Tramos.tunelDe(q) >= 0 || Tramos.enEspacio(q) || d >= -30 && (enEstacion(q) || enSalida(q))
                    || d >= -8 && d <= largo + 8 && Rampa.corteDe(q + 0.5) != null) {
                return false;
            }
        }
        return true;
    }

    private int pasoX0 = Integer.MIN_VALUE, pasoY;
    private String paso, pasoAntes;

    private String siguientePaso(String[] lista, int i) {
        int n = lista.length, k = Math.floorMod(i + Math.floorDiv(i, n), n);
        for (int v = 0; v < n && (lista[k].equals(paso) || lista[k].equals(pasoAntes)); v++) {
            k = (k + 1) % n;
        }
        return lista[k];
    }

    private void decorado(int x, boolean puente, int[] d) {
        String[] lista = d == null ? null : PASOS.get(tramo.mundo());
        boolean colgado = Tramos.enAbismo(x);
        if (lista == null || puente != colgado) {
            return;
        }
        int lado = d[2], col = lado > 0 ? x - d[0] : d[0] + d[1] - 1 - x;
        if (d[0] != pasoX0) {
            if (x != d[0]) {
                return;
            }
            pasoX0 = d[0];
            pasoY = colgado ? fy - 5 : sitioLlano(d[0], d[1], lado);
            if (pasoY != Integer.MIN_VALUE) {
                String nuevo = siguientePaso(lista, d[3]);
                pasoAntes = paso;
                paso = nuevo;
            }
        }
        if (pasoY == Integer.MIN_VALUE) {
            return;
        }
        Prefabs.Pieza p = Prefabs.pieza("HS_Tren/Paso_" + paso + ".prefab.json");
        if (p == null || p.n == 0) {
            return;
        }
        int z0 = cz + lado * (colgado ? 6 : PASO_DZ), suelo = 0;
        if (!colgado) {
            for (int z = 0; z < PASO_FONDO; z++) {
                for (int y = pasoY; y <= pasoY + 11; y++) {
                    int id = Bloques.get(mundo, x, y, z0 + lado * z);
                    if (id > 0) {
                        suelo = Prefabs.esSuelo(id) ? id : suelo;
                        Bloques.setPrefab(mundo, x, y, z0 + lado * z, 0);
                    }
                }
                int s = Bloques.get(mundo, x, pasoY - 1, z0 + lado * z);
                suelo = Prefabs.esSuelo(s) ? s : suelo;
            }
            if (suelo == 0) {
                suelo = roca();
            }
        }
        for (int i = 0; i < p.n; i++) {
            if (p.x[i] != col) {
                continue;
            }
            int y = pasoY + p.y[i], z = z0 + lado * p.z[i], rot = p.rot[i], f = p.fill[i];
            if (lado < 0) {
                rot = (rot & ~3) | ((rot + 2) & 3);
                f = (-(f & 31) & 31) | (-(f >> 5 & 31) & 31) << 5 | (f & ~1023);
            }
            Bloques.setPrefab(mundo, x, y, z, p.id[i], rot, f);
            if (!colgado && p.y[i] <= 0 && f == 0) {
                bajar(x, y - 1, z, suelo, 4);
            }
        }
    }

    static final int VEREDA_FY = 20;

    private void vereda(int x, boolean puente, int[] d) {
        Prefabs.Pieza p = Prefabs.pieza("HS_Tren/Vereda_" + tramo.mundo().replace("HS_Tren_", "") + ".prefab.json");
        boolean abismo = Tramos.enAbismo(x);
        if (p == null || p.n == 0 || abismo && (!puente || enCorte(x))) {
            return;
        }
        int col = Math.floorMod(x, (p.largo() + VANO - 1) / VANO * VANO);
        boolean senal = Math.abs(Math.floorMod(x, SENAL_CADA) - SENAL_CADA / 2) <= 2, anden = enEstacion(x) || enSalida(x);
        int izq = Integer.MAX_VALUE, der = Integer.MAX_VALUE;
        for (int i = 0; i < p.n; i++) {
            if (p.x[i] != col) {
                continue;
            }
            int y = p.y[i], z = cz + p.z[i];
            boolean derecha = p.z[i] > 0, ocupado = d != null && d[2] > 0 == derecha || (derecha ? anden : senal);
            if (abismo) {
                if (!ocupado) {
                    Bloques.setPrefab(mundo, x, fy + y - VEREDA_FY, z, p.id[i], p.rot[i], p.fill[i]);
                }
                continue;
            }
            if (y > VEREDA_FY && "Deco_Rope".equals(p.nombre[i])) {
                siAire(x, fy + y - VEREDA_FY, z, p.id[i], p.rot[i]);
                continue;
            }
            if (puente || ocupado) {
                continue;
            }
            int s = derecha ? der : izq;
            if (s == Integer.MAX_VALUE) {
                s = sueloVereda(x, cz + (derecha ? 9 : -9));
                if (derecha) {
                    der = s;
                } else {
                    izq = s;
                }
            }
            if (s == Integer.MIN_VALUE) {
                continue;
            }
            boolean fijo = y >= VEREDA_FY;
            Bloques.setPrefab(mundo, x, fijo ? fy + y - VEREDA_FY : s + y, z, p.id[i], p.rot[i], p.fill[i]);
            if (y == VEREDA_FY) {
                bajar(x, fy - 1, z, p.id[i], 10);
            } else if (y == 0 && p.fill[i] == 0) {
                bajar(x, s - 1, z, Bloques.get(mundo, x, s - 1, cz + (derecha ? 9 : -9)), 2);
            }
        }
    }

    private int sueloVereda(int x, int z) {
        int y = fy + 1;
        while (y >= fy - 9 && Bloques.get(mundo, x, y, z) == 0) {
            y--;
        }
        return y < fy - 9 ? Integer.MIN_VALUE : Prefabs.esSuelo(Bloques.get(mundo, x, y, z)) ? y + 1
                : Prefabs.esSuelo(Bloques.get(mundo, x, y - 1, z)) ? y : Integer.MIN_VALUE;
    }

    private int sitioLlano(int x0, int largo, int lado) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, suma = 0, n = 0;
        for (int dx = 0; dx < largo; dx += 4) {
            for (int dz = 0; dz < PASO_FONDO; dz += 3) {
                int x = x0 + dx, z = cz + lado * (PASO_DZ + dz), y = fy + 4;
                if (!Bloques.cargado(mundo, x, fy, z)) {
                    return Integer.MIN_VALUE;
                }
                while (y > fy - 14 && !Prefabs.esSuelo(Bloques.get(mundo, x, y, z))) {
                    y--;
                }
                min = Math.min(min, y);
                max = Math.max(max, y);
                suma += y;
                n++;
            }
        }
        return max - min > 4 || min <= fy - 13 ? Integer.MIN_VALUE : Math.round((float) suma / n) + 1;
    }

    private int[] idsEstacion(Prefabs.Pieza p) {
        EstiloVia e = estilo();
        String[] f = e.familiaEstacion();
        return p.idsPara(tramo.mundo(), f[0], f[1], f[2], f[3]);
    }

    private void senal(int x) {
        int z = cz - ANCHO - 1;
        EstiloVia e = estilo();
        Prefabs.Pieza p = Prefabs.pieza(Prefabs.SENAL);
        if (p != null) {
            int[] ids = idsEstacion(p);
            int pie = b(e.anden());
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 0; dz++) {
                    if (Bloques.cargado(mundo, x + dx, fy - 7, z + dz)) {
                        bajar(x + dx, fy - 7, z + dz, pie, TERRAPLEN_MAX);
                    }
                }
            }
            for (int i = 0; i < p.n; i++) {
                int bx = x + p.x[i], by = fy - 6 + p.y[i], bz = z + p.z[i];
                if (Bloques.cargado(mundo, bx, by, bz)) {
                    Bloques.setPrefab(mundo, bx, by, bz, ids[i], p.rot[i], p.fill[i]);
                }
            }
            return;
        }
        bajar(x, fy - 7, z, b(e.anden()), TERRAPLEN_MAX);
        Bloques.set(mundo, x, fy - 6, z, b(e.anden()));
        for (int y = fy - 5; y <= fy + 1; y++) {
            Bloques.set(mundo, x, y, z, b("Metal_Iron_Fence"));
        }
        Bloques.set(mundo, x, fy + 2, z, b("Deco_Lantern"));
    }

    static int estacionDe(int x) {
        if (Tramos.enRepeticion(x)) {
            return Integer.MIN_VALUE;
        }
        int v = (int) Math.floor(Tramos.virt(x)), e = estacionDeV(v);
        return e == Integer.MIN_VALUE ? e : x - (v - e);
    }

    static int estacionDeV(int x) {
        if (x >= Tramos.FV[3] - 40) {
            return Integer.MIN_VALUE;
        }
        if (x >= 2000 && x < 2000 + ESTACION_LARGO) {
            return 2000;
        }
        int d = x - ESTACION_PRIMERA;
        if (d < 0) {
            return Integer.MIN_VALUE;
        }
        int x0 = x - Math.floorMod(d, ESTACION_CADA);
        if (x - x0 >= ESTACION_LARGO) {
            return Integer.MIN_VALUE;
        }
        for (int k = 0; k < Tramos.SIERRAS; k++) {
            if (x0 + ESTACION_LARGO + 40 >= Tramos.bocaEntradaV(k) && x0 - 60 <= Tramos.bocaSalidaV(k) + 40) {
                return Integer.MIN_VALUE;
            }
        }
        return x0;
    }

    static boolean enEstacion(int x) {
        return estacionDe(x) != Integer.MIN_VALUE;
    }

    private void estacion(int x) {
        int x0 = estacionDe(x);
        if (x0 == Integer.MIN_VALUE) {
            return;
        }
        int dx = x - x0, fin = ESTACION_LARGO - 1;
        EstiloVia e = estilo();
        int anden = b(e.anden()), tejado = b(e.tejado()), lleno = b(e.tejadoLleno()), madera = b(e.madera()), poste = b(e.poste());
        int relleno = roca(), fabrica = b(e.portal()), valla = b("Metal_Iron_Fence");
        for (int z = cz + 5; z <= cz + 18; z++) {
            for (int y = fy; y <= fy + 16; y++) {
                if (Bloques.get(mundo, x, y, z) > 0) {
                    Bloques.setPrefab(mundo, x, y, z, 0);
                }
            }
        }
        Prefabs.Pieza propia = Prefabs.pieza("HS_Tren/Estacion_" + bioma() + ".prefab.json");
        Prefabs.Pieza p = propia != null ? propia : Prefabs.pieza(Prefabs.ESTACION_PASO);
        if (p != null) {
            for (int z = cz + 6; z <= cz + 16; z++) {
                bajar(x, fy - 2, z, relleno, TERRAPLEN_MAX + 4);
            }
            int[] ids = propia != null ? p.id : idsEstacion(p);
            int col = p.minX + dx;
            for (int i = 0; i < p.n; i++) {
                if (p.x[i] == col) {
                    Bloques.setPrefab(mundo, x, fy - 1 + p.y[i], cz + 6 + p.z[i], ids[i], p.rot[i], p.fill[i]);
                }
            }
            if (dx == 0 || dx == fin) {
                senal(x);
            }
            return;
        }
        for (int z = cz + 6; z <= cz + 16; z++) {
            Bloques.set(mundo, x, fy - 1, z, z == cz + 6 ? lleno : anden);
            bajar(x, fy - 2, z, relleno, TERRAPLEN_MAX + 4);
        }
        if (dx >= 2 && dx <= fin - 2) {
            for (int z = cz + 6; z <= cz + 11; z++) {
                Bloques.set(mundo, x, fy + 4, z, tejado);
            }
            if (dx % 5 == 2 && (dx < 8 || dx > 16)) {
                for (int y = fy; y <= fy + 3; y++) {
                    Bloques.set(mundo, x, y, cz + 11, poste);
                }
            }
            if (dx % 5 == 0) {
                Bloques.set(mundo, x, fy + 3, cz + 8, b("Deco_Lantern_Ceiling"));
            }
        }
        if (dx <= 5 || (dx >= 19 && dx <= 21)) {
            Bloques.set(mundo, x, fy, cz + 16, valla);
        }
        if (dx == 4 || dx == 5 || dx == 19 || dx == 20) {
            Bloques.set(mundo, x, fy, cz + 11, b("Furniture_Village_Bench"));
        }
        if (dx >= 7 && dx <= 17) {
            boolean pared = dx == 8 || dx == 16, alero = dx == 7 || dx == 17;
            for (int z = cz + 12; z <= cz + 16 && !alero; z++) {
                boolean borde = pared || z == cz + 12 || z == cz + 16;
                boolean puerta = z == cz + 12 && dx == 12;
                boolean ventana = !pared && (z == cz + 12 || z == cz + 16) && (dx == 10 || dx == 14);
                Bloques.set(mundo, x, fy - 1, z, borde ? anden : madera);
                for (int y = fy; y <= fy + 3; y++) {
                    int id = 0;
                    if (borde && !(puerta && y <= fy + 1) && !(ventana && y == fy + 1)) {
                        id = (pared && (z == cz + 12 || z == cz + 16)) ? poste : madera;
                    }
                    Bloques.set(mundo, x, y, z, id);
                }
            }
            Bloques.set(mundo, x, fy + 4, cz + 12, lleno);
            Bloques.set(mundo, x, fy + 4, cz + 16, lleno);
            Bloques.set(mundo, x, fy + 4, cz + 17, tejado);
            Bloques.set(mundo, x, fy + 5, cz + 13, tejado);
            Bloques.set(mundo, x, fy + 5, cz + 15, tejado);
            Bloques.set(mundo, x, fy + 5, cz + 14, lleno);
            for (int z = cz + 13; z <= cz + 15; z++) {
                Bloques.set(mundo, x, fy + 4, z, pared ? madera : alero ? lleno : 0);
            }
            if (dx == 15) {
                for (int y = fy + 5; y <= fy + 7; y++) {
                    Bloques.set(mundo, x, y, cz + 15, fabrica);
                }
            }
            if (dx == 12) {
                Bloques.set(mundo, x, fy + 3, cz + 11, b("Deco_Lantern_Ceiling"));
            }
        }
        if (dx == 6) {
            Bloques.set(mundo, x, fy, cz + 13, b("Furniture_Tavern_Barrel"));
            Bloques.set(mundo, x, fy, cz + 14, b("Furniture_Tavern_Barrel"));
        }
        if (dx == 19) {
            Bloques.set(mundo, x, fy, cz + 14, b("Furniture_Village_Brazier"));
        }
        if (dx >= fin - 4 && dx <= fin - 2) {
            int t = dx - (fin - 4);
            for (int z = cz + 13; z <= cz + 15; z++) {
                int tz = z - (cz + 13);
                boolean esquina = (t == 0 || t == 2) && (tz == 0 || tz == 2);
                for (int y = fy; y <= fy + 3; y++) {
                    Bloques.set(mundo, x, y, z, esquina ? poste : 0);
                }
                boolean centro = t == 1 && tz == 1;
                for (int y = fy + 4; y <= fy + 7; y++) {
                    Bloques.set(mundo, x, y, z, centro && y > fy + 4 ? 0 : y == fy + 6 ? lleno : madera);
                }
                Bloques.set(mundo, x, fy + 8, z, centro ? lleno : tejado);
            }
            if (t == 0) {
                Bloques.set(mundo, x, fy + 5, cz + 12, b("Metal_Iron_Pipe_Long"));
            }
        }
        if (dx == 0 || dx == fin) {
            for (int y = fy; y <= fy + 2; y++) {
                Bloques.set(mundo, x, y, cz + 7, valla);
            }
            Bloques.set(mundo, x, fy + 3, cz + 7, b("Deco_Lantern"));
            senal(x);
        }
    }

    static final int SALIDA_X0 = -18, SALIDA_X1 = 26;
    static final int SALIDA_FONDO = 19, EDIFICIO_X0 = 12, EDIFICIO_X1 = 32, TORRE_X = 22;

    static boolean enSalida(int x) {
        return x >= SALIDA_X0 && x <= SALIDA_X1;
    }

    Vector3d anden(int n) {
        int fila = n % 5, col = (n / 5) % 2;
        return new Vector3d(-4.5 + fila * 2.5, fy, cz + 9.5 + col * 1.5);
    }

    private void salida(int x) {
        if (!enSalida(x)) {
            return;
        }
        int dx = x - SALIDA_X0, fin = SALIDA_X1 - SALIDA_X0;
        EstiloVia e = estilo();
        int anden = b(e.anden()), tejado = b(e.tejado()), lleno = b(e.tejadoLleno()), madera = b(e.madera()), poste = b(e.poste());
        int relleno = roca(), fabrica = b(e.portal()), valla = b("Metal_Iron_Fence"), farol = b("Deco_Lantern"), colgado = b("Deco_Lantern_Ceiling");
        for (int z = cz + 5; z <= cz + SALIDA_FONDO + 2; z++) {
            for (int y = fy; y <= fy + 20; y++) {
                if (Bloques.get(mundo, x, y, z) > 0) {
                    Bloques.setPrefab(mundo, x, y, z, 0);
                }
            }
        }
        Prefabs.Pieza p = Prefabs.pieza(Prefabs.ESTACION_SALIDA);
        if (p != null) {
            for (int z = cz + 6; z <= cz + SALIDA_FONDO; z++) {
                bajar(x, fy - 2, z, relleno, TERRAPLEN_MAX + 6);
            }
            int col = p.minX + dx;
            for (int i = 0; i < p.n; i++) {
                if (p.x[i] == col) {
                    Bloques.setPrefab(mundo, x, fy - 1 + p.y[i], cz + 6 + p.z[i], p.id[i], p.rot[i], p.fill[i]);
                }
            }
            if (dx == 0 || dx == fin) {
                senal(x);
            }
            return;
        }
        for (int z = cz + 6; z <= cz + SALIDA_FONDO; z++) {
            Bloques.set(mundo, x, fy - 1, z, z == cz + 6 ? lleno : anden);
            bajar(x, fy - 2, z, relleno, TERRAPLEN_MAX + 6);
        }
        if (dx >= 1 && dx <= fin - 1) {
            for (int z = cz + 6; z <= cz + 12; z++) {
                Bloques.set(mundo, x, fy + 5, z, z == cz + 6 ? lleno : tejado);
            }
            if (dx % 6 == 3) {
                for (int y = fy; y <= fy + 4; y++) {
                    Bloques.set(mundo, x, y, cz + 12, poste);
                }
            }
            if (dx % 4 == 1) {
                Bloques.set(mundo, x, fy + 4, cz + 9, colgado);
            }
        }
        boolean edificio = dx >= EDIFICIO_X0 && dx <= EDIFICIO_X1;
        if (edificio) {
            edificio(x, dx, anden, tejado, lleno, madera, poste, fabrica, colgado, farol);
        } else {
            Bloques.set(mundo, x, fy, cz + SALIDA_FONDO, valla);
        }
        if (dx == 4 || dx == 5 || dx == 36 || dx == 37) {
            Bloques.set(mundo, x, fy, cz + 13, b("Furniture_Village_Bench"));
        }
        if (dx == 7) {
            Bloques.set(mundo, x, fy, cz + 15, b("Furniture_Village_Crate"));
            Bloques.set(mundo, x, fy, cz + 16, b("Furniture_Tavern_Barrel"));
            Bloques.set(mundo, x, fy + 1, cz + 15, b("Furniture_Village_Crate"));
        }
        if (dx == 8) {
            Bloques.set(mundo, x, fy, cz + 16, b("Furniture_Village_Crate"));
        }
        if (dx == 34) {
            Bloques.set(mundo, x, fy, cz + 15, b("Furniture_Village_Brazier"));
        }
        if (dx >= fin - 4 && dx <= fin - 2) {
            int t = dx - (fin - 4);
            for (int z = cz + 15; z <= cz + 17; z++) {
                int tz = z - (cz + 15);
                boolean esquina = (t == 0 || t == 2) && (tz == 0 || tz == 2), centro = t == 1 && tz == 1;
                for (int y = fy; y <= fy + 3; y++) {
                    Bloques.set(mundo, x, y, z, esquina ? poste : 0);
                }
                for (int y = fy + 4; y <= fy + 7; y++) {
                    Bloques.set(mundo, x, y, z, centro && y > fy + 4 ? 0 : y == fy + 6 ? lleno : madera);
                }
                Bloques.set(mundo, x, fy + 8, z, centro ? lleno : tejado);
            }
            if (t == 0) {
                Bloques.set(mundo, x, fy + 5, cz + 14, b("Metal_Iron_Pipe_Long"));
            }
        }
        if (dx == 0 || dx == fin) {
            for (int y = fy; y <= fy + 3; y++) {
                Bloques.set(mundo, x, y, cz + 7, valla);
            }
            Bloques.set(mundo, x, fy + 4, cz + 7, farol);
            senal(x);
        }
    }

    private void edificio(int x, int dx, int anden, int tejado, int lleno, int madera, int poste, int fabrica, int colgado, int farol) {
        boolean pared = dx == EDIFICIO_X0 || dx == EDIFICIO_X1;
        int fondo = cz + SALIDA_FONDO, frente = cz + 13;
        for (int z = frente; z <= fondo; z++) {
            boolean borde = pared || z == frente || z == fondo;
            boolean puerta = z == frente && (dx == EDIFICIO_X0 + 5 || dx == EDIFICIO_X1 - 5);
            boolean ventana = !pared && (z == frente || z == fondo) && dx % 3 == 0;
            Bloques.set(mundo, x, fy - 1, z, borde ? anden : madera);
            for (int y = fy; y <= fy + 4; y++) {
                int id = 0;
                if (borde && !(puerta && y <= fy + 2) && !(ventana && (y == fy + 1 || y == fy + 2))) {
                    id = (pared && (z == frente || z == fondo)) || y == fy + 4 ? poste : fabrica;
                }
                Bloques.set(mundo, x, y, z, id);
            }
        }
        int medio = (frente + fondo) / 2;
        for (int z = frente - 1; z <= fondo + 1; z++) {
            int d = Math.abs(z - medio), y = fy + 5 + Math.max(0, 3 - d);
            Bloques.set(mundo, x, y, z, d == 0 ? lleno : tejado);
            for (int yy = fy + 5; yy < y; yy++) {
                Bloques.set(mundo, x, yy, z, pared ? fabrica : 0);
            }
        }
        if (dx == EDIFICIO_X0 + 5 || dx == EDIFICIO_X1 - 5) {
            Bloques.set(mundo, x, fy + 3, frente - 1, colgado);
        }
        int t = dx - TORRE_X;
        if (t >= -1 && t <= 1) {
            for (int z = medio - 1; z <= medio + 1; z++) {
                boolean centro = t == 0 && z == medio, hueco = t == 0 && (z == medio - 1 || z == medio + 1);
                for (int y = fy + 5; y <= fy + 12; y++) {
                    Bloques.set(mundo, x, y, z, centro ? 0 : hueco && y >= fy + 10 && y <= fy + 11 ? 0 : fabrica);
                }
                Bloques.set(mundo, x, fy + 13, z, centro ? lleno : tejado);
            }
            if (t == 0) {
                Bloques.set(mundo, x, fy + 14, medio, farol);
                Bloques.set(mundo, x, fy + 12, medio, colgado);
            }
        }
    }

    private boolean pieza(String clave, int x) {
        Prefabs.Pieza p = Prefabs.pieza(clave);
        if (p == null) {
            return false;
        }
        EstiloVia e = estilo();
        int[] bioma = {roca(), cascote(), b(e.portal()), b(e.poste()), b(e.traviesa())};
        int[] marca = new int[bioma.length];
        for (int m = 0; m < marca.length; m++) {
            marca[m] = Bloques.id(Prefabs.DEL_TRAMO[m]);
        }
        int col = p.minX + Math.floorMod(x, p.largo());
        for (int i = 0; i < p.n; i++) {
            if (p.x[i] == col) {
                int id = p.id[i];
                for (int m = 0; m < bioma.length; m++) {
                    if (id == marca[m]) {
                        id = bioma[m];
                        break;
                    }
                }
                Bloques.set(mundo, x, fy + p.y[i], cz + p.z[i], id, p.rot[i], p.fill[i]);
            }
        }
        return true;
    }

    static final java.util.Map<String, String[]> CUEVA = java.util.Map.of(
            "HS_Tren_Pradera", new String[]{"Cyan", "Rock_Stone_Stalactite_Large"},
            "HS_Tren_Bosque", new String[]{"Green", "Rock_Stone_Stalactite_Large"},
            "HS_Tren_Canon", new String[]{"Yellow", "Rock_Sandstone_Red_Stalactite_Large"},
            "HS_Tren_Tundra", new String[]{"Blue", "Rock_Ice_Stalactite_Large"},
            "HS_Tren_Volcan", new String[]{"Red", "Rock_Volcanic_Stalactite_Large"},
            "HS_Tren_Costa", new String[]{"Cyan", "Rock_Sandstone_White_Stalactite_Large"},
            "HS_Tren_Pantano", new String[]{"Green", "Rock_Lime_Stalactite_Large"},
            "HS_Tren_Desierto", new String[]{"Yellow", "Rock_Sandstone_Stalactite_Large"},
            "HS_Tren_Montana", new String[]{"Blue", "Rock_Ice_Stalactite_Large"},
            "HS_Tren_Ceniza", new String[]{"Red", "Rock_Basalt_Stalactite_Large"});
    static final String[] CUEVA_DEF = {"Purple", "Rock_Stone_Stalactite_Large"};

    private void poner(int x, int y, int z, int id) {
        int a = Bloques.get(mundo, x, y, z);
        if (a != id && a != Bloques.SIN_CARGAR) {
            Bloques.set(mundo, x, y, z, id);
        }
    }

    static int azar(int x, int y, int z) {
        long h = x * 73856093L ^ y * 19349663L ^ z * 83492791L;
        h ^= h >>> 13;
        return (int) (h & 0x7fffffff);
    }

    private boolean espectaculo(int x, int k) {
        int d = Tramos.bocaSalida(k) - x;
        String destino = Tramos.TRAMOS[Math.min(k + 1, Tramos.TRAMOS.length - 1)].mundo();
        if (d >= 110 && d < 170) {
            cueva(x, (170 - d) / 60.0, false, destino);
            return true;
        }
        if (d >= 50 && d < 95) {
            cueva(x, (95 - d) / 45.0, true, destino);
            return true;
        }
        return false;
    }

    private void cueva(int x, double t, boolean sima, String destino) {
        double s = Math.sin(Math.PI * t);
        int ancho = PARED + (int) Math.round((sima ? 4 : 7) * s);
        int alto = TECHO + (int) Math.round((sima ? 4 : 7) * s);
        int fondo = sima ? fy - 6 - (int) Math.round(14 * Math.min(1.0, s * 1.6)) : fy - 4;
        String[] c = CUEVA.getOrDefault(destino, CUEVA_DEF);
        int r = roca(), grande = b("Rock_Crystal_" + c[0] + "_Large"), medio = b("Rock_Crystal_" + c[0] + "_Medium");
        int bloque = b("Rock_Crystal_" + c[0] + "_Block"), estal = b(c[1]);
        EstiloVia e = estilo();
        for (int z = cz - ancho - 1; z <= cz + ancho + 1; z++) {
            int dz = Math.abs(z - cz);
            for (int y = fondo - 1; y <= fy + alto + 1; y++) {
                if (dz <= 4 && (y == fy - 5 || y == fy - 4)) {
                    continue;
                }
                boolean dentro = dz <= ancho && y >= fondo && y <= fy + alto;
                int h = azar(x, y, z), id;
                if (!dentro) {
                    id = h % 19 == 0 ? bloque : r;
                } else if (y == fy + alto && h % 5 == 0) {
                    id = estal;
                } else if (y == fondo && dz > (sima ? 4 : 5) && h % 4 == 0) {
                    id = h % 3 == 0 ? grande : medio;
                } else {
                    id = 0;
                }
                poner(x, y, z, id);
            }
        }
        if (sima) {
            for (int dz = -4; dz <= 4; dz++) {
                poner(x, fy - 6, cz + dz, b(e.tablero()));
            }
            if (Math.floorMod(x, VANO) <= 1) {
                for (int dz = -4; dz <= 4; dz++) {
                    for (int y = fy - 7; y >= fondo - 1; y--) {
                        poner(x, y, cz + dz, b(e.pilar()));
                    }
                }
            }
            poner(x, fy - 5, cz - 5, b(e.tablero()));
            poner(x, fy - 5, cz + 5, b(e.tablero()));
            poner(x, fy - 4, cz - 5, b(e.barandilla()));
            poner(x, fy - 4, cz + 5, b(e.barandilla()));
        }
    }

    private void fachada(int x, boolean conRoca) {
        int r = roca(), p = b(estilo().portal());
        for (int yy = -8; yy <= BOCA_ALTO; yy++) {
            int ancho = BOCA_ANCHO - Math.max(0, yy - 14);
            for (int z = cz - ancho; z <= cz + ancho; z++) {
                int dz = Math.abs(z - cz);
                if (dz <= medioHueco(yy)) {
                    continue;
                }
                boolean fabrica = dz <= medioArco(yy) || (yy == TECHO + 4 && dz <= PARED + 5);
                if (fabrica) {
                    poner(x, fy + yy, z, p);
                } else if (conRoca) {
                    poner(x, fy + yy, z, r);
                }
            }
        }
        poner(x, fy + TECHO - 3, cz - PARED + 1, b("Deco_Lantern_Ceiling"));
        poner(x, fy + TECHO - 3, cz + PARED - 1, b("Deco_Lantern_Ceiling"));
    }

    static final int RELIEVE = 4;

    private String bioma() {
        return tramo.mundo().replace("HS_Tren_", "");
    }

    private boolean relieve(int x) {
        for (int d = 1; d <= RELIEVE; d++) {
            int a = Tramos.tunelDe(x + d), b = Tramos.tunelDe(x - d);
            if (a < 0 && b < 0) {
                continue;
            }
            Prefabs.Pieza p = Prefabs.pieza("HS_Tren/Tunel_Boca_" + bioma() + ".prefab.json");
            if (p == null) {
                return false;
            }
            for (int z = cz - BOCA_ANCHO + 1; z <= cz + BOCA_ANCHO - 1; z++) {
                for (int y = fy - 4; y <= fy + BOCA_ALTO; y++) {
                    if (Math.abs(z - cz) > ANCHO + 3 && Bloques.get(mundo, x, y, z) > 0) {
                        Bloques.set(mundo, x, y, z, 0);
                    }
                }
            }
            columnaBoca(p, x, -d, a < 0);
            return true;
        }
        return false;
    }

    private boolean bocaBioma(int x, int k) {
        Prefabs.Pieza p = Prefabs.pieza("HS_Tren/Tunel_Boca_" + bioma() + ".prefab.json");
        if (p == null) {
            return false;
        }
        java.util.Set<Integer> hechas = columnaBoca(p, x, 0, x == Tramos.bocaSalida(k));
        int r = roca();
        for (int yy = -8; yy <= BOCA_ALTO; yy++) {
            int ancho = BOCA_ANCHO - Math.max(0, yy - 14);
            for (int dz = -ancho; dz <= ancho; dz++) {
                if (Math.abs(dz) > medioHueco(yy) && !hechas.contains(yy * 256 + dz)) {
                    poner(x, fy + yy, cz + dz, r);
                }
            }
        }
        return true;
    }

    private java.util.Set<Integer> columnaBoca(Prefabs.Pieza p, int x, int col, boolean salida) {
        java.util.Set<Integer> hechas = new java.util.HashSet<>();
        for (int i = 0; i < p.n; i++) {
            if (p.x[i] != col) {
                continue;
            }
            int dz = salida ? -p.z[i] : p.z[i], rot = salida ? (p.rot[i] & ~3) | ((p.rot[i] + 2) & 3) : p.rot[i];
            if (Bloques.get(mundo, x, fy + p.y[i], cz + dz) != p.id[i] || rot != 0) {
                Bloques.set(mundo, x, fy + p.y[i], cz + dz, p.id[i], rot, 0);
            }
            hechas.add(p.y[i] * 256 + dz);
            if (p.y[i] == -5 && col != 0) {
                bajar(x, fy - 6, cz + dz, p.id[i], TERRAPLEN_MAX);
            }
        }
        return hechas;
    }

    private void contrafuertes(int x) {
        int p = b(estilo().portal()), farol = b("Deco_Lantern");
        for (int s = -1; s <= 1; s += 2) {
            for (int dz = PARED + 2; dz <= PARED + 3; dz++) {
                int z = cz + s * dz;
                for (int y = fy - 5; y <= fy + TECHO + 1; y++) {
                    poner(x, y, z, p);
                }
                bajar(x, fy - 6, z, p, TERRAPLEN_MAX);
                poner(x, fy + TECHO + 2, z, farol);
            }
        }
        for (int yy = -5; yy <= TECHO + 1; yy++) {
            for (int dz = Math.max(medioHueco(yy) + 2, yy > TECHO ? 0 : 1); dz <= medioArco(yy); dz++) {
                poner(x, fy + yy, cz + dz, p);
                poner(x, fy + yy, cz - dz, p);
            }
        }
        for (int dz = -PARED - 5; dz <= PARED + 5; dz++) {
            poner(x, fy + TECHO + 4, cz + dz, p);
            if (Math.floorMod(dz, 2) == 1) {
                poner(x, fy + TECHO + 5, cz + dz, p);
            }
            if (Math.abs(dz) == PARED + 5 || Math.abs(dz) == 4) {
                poner(x, fy + TECHO + 3, cz + dz, p);
            }
        }
        for (int dz = -1; dz <= 1; dz++) {
            poner(x, fy + TECHO, cz + dz, p);
            poner(x, fy + TECHO + 1, cz + dz, p);
        }
        poner(x, fy + TECHO + 2, cz, p);
    }

    private void tunel(int x) {
        int k = Tramos.tunelDe(x);
        anillo(x, k);
        if (k >= 0 && !abierto[k] && x >= Tramos.bocaEntrada(k) && x < Tramos.bocaEntrada(k) + TAPIA) {
            tapiar(x);
            tapiada[k] = true;
        }
    }

    private boolean enHueco(int y, int z) {
        return y >= fy - 3 && Math.abs(z - cz) <= medioHueco(y - fy);
    }

    private int cascote() {
        int c = Bloques.idOpcional(tramo.roca().replace("_Mossy", "") + "_Cobble");
        return c == 0 ? roca() : c;
    }

    private void tapiar(int x) {
        int r = roca(), cascote = cascote();
        for (int y = fy - 3; y < fy + TECHO; y++) {
            for (int z = cz - PARED + 1; z <= cz + PARED - 1; z++) {
                if (enHueco(y, z)) {
                    Bloques.set(mundo, x, y, z, azar(x, y, z) % 3 == 0 ? cascote : r);
                }
            }
        }
    }

    org.joml.Vector3d abrir(int k) {
        if (k < 0 || k >= Tramos.TUNELES || abierto[k]) {
            return null;
        }
        abierto[k] = true;
        if (!tapiada[k]) {
            return null;
        }
        tapiada[k] = false;
        int x0 = Tramos.bocaEntrada(k);
        for (int x = x0; x < x0 + TAPIA; x++) {
            tramo = Tramos.TRAMOS[Tramos.nivel(x)];
            for (int y = fy - 3; y < fy + TECHO; y++) {
                for (int z = cz - PARED + 1; z <= cz + PARED - 1; z++) {
                    if (enHueco(y, z) && Bloques.get(mundo, x, y, z) > 0) {
                        Bloques.set(mundo, x, y, z, 0);
                    }
                }
            }
            anillo(x, k);
        }
        return new org.joml.Vector3d(x0 + 0.5, fy + 2, cz + 0.5);
    }

    private void anillo(int x, int k) {
        boolean boca = k >= 0 && (x == Tramos.bocaEntrada(k) || x == Tramos.bocaSalida(k));
        if (!boca && k >= 0 && espectaculo(x, k)) {
            return;
        }
        boolean conFarol = Math.floorMod(x, 16) == 0;
        if (pieza(Prefabs.TUNEL, x)) {
            if (boca && !bocaBioma(x, k)) {
                fachada(x, !pieza(Prefabs.TUNEL_BOCA, x));
            }
            return;
        }
        int r = roca();
        for (int y = fy - 6; y <= fy + TECHO + 1; y++) {
            for (int z = cz - PARED - 1; z <= cz + PARED + 1; z++) {
                if (Math.abs(z - cz) > medioHueco(y - fy)) {
                    Bloques.set(mundo, x, y, z, r);
                }
            }
        }
        if (conFarol && !boca) {
            int farol = Bloques.id("Deco_Lantern_Ceiling");
            Bloques.set(mundo, x, fy + TECHO - 3, cz - PARED + 1, farol);
            Bloques.set(mundo, x, fy + TECHO - 3, cz + PARED - 1, farol);
        }
        if (boca) {
            fachada(x, true);
        }
    }

    private void nodo(int x) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int lado = r.nextBoolean() ? 1 : -1;
        int z = cz + lado * LADO_NODO;
        String[] vis = tramo.bloqueNodo();
        int bloque = Bloques.id(vis[r.nextInt(vis.length)]);
        if (bloque == 0) {
            bloque = Bloques.id("Furniture_Village_Crate");
        }
        Bloques.set(mundo, x, fy, z, bloque);
        nodos.add(new Nodo(x, fy, z, tramo));
        siguienteNodoX = x + r.nextInt(tramo.sepMin(), tramo.sepMax() + 1);
    }

    void limpiarDetras(double colaX) {
        Iterator<Nodo> it = nodos.iterator();
        while (it.hasNext()) {
            Nodo n = it.next();
            if (n.x < colaX - 8) {
                Bloques.set(mundo, n.x, n.y, n.z, 0);
                it.remove();
            }
        }
    }
}
