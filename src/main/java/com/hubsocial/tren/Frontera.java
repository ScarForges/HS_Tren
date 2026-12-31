package com.hubsocial.tren;

import com.hypixel.hytale.server.core.universe.world.World;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class Frontera {
    static final int N = 7;
    static final int[] FIN = {512, 1280, 2176, 3168, 4256, 5440, 6560};
    static final int BUCLE = 160;
    static final int ADELANTE = 150;

    private static final Map<String, Frontera> POR_MUNDO = new ConcurrentHashMap<>();
    static volatile Frontera actual = new Frontera();

    private final int[] ext = new int[N];
    private final boolean[] fijo = new boolean[N];
    private int maxGen = Integer.MIN_VALUE;
    private double frente = Double.NEGATIVE_INFINITY;

    static Frontera de(World w) {
        return w == null ? actual : POR_MUNDO.computeIfAbsent(w.getName(), k -> new Frontera());
    }

    static void olvidar(World w) {
        if (w != null) {
            POR_MUNDO.remove(w.getName());
        }
    }

    synchronized double virt(double x) {
        double s = 0;
        for (int k = 0; k < N; k++) {
            double ini = FIN[k] + s;
            if (x < ini) {
                return x - s;
            }
            if (!fijo[k] || x < ini + ext[k]) {
                double u = x - ini;
                if (fijo[k] && u >= ext[k] - COLA) {
                    return FIN[k] - COLA + (u - (ext[k] - COLA));
                }
                int i = trozo(k, u);
                return vIni.get(k)[i] + (u - mIni.get(k)[i]);
            }
            s += ext[k];
        }
        return x - s;
    }

    static final int COLA = 192, MIN_T = 192, MAX_T = 320;
    private static final int[][] COSTURA = {{128, 224, 320, 512}, {960, 1088, 1184, 1280}, {1792, 1888, 1984, 2176}, {2784, 2976, 3072, 3168},
            {3680, 3872, 4064, 4256}, {4864, 5056, 5248, 5440}, {5792, 5984, 6176, 6368, 6560}};
    static final int SEP = 900, JIT = 80;
    private final java.util.Map<Integer, int[]> mIni = new java.util.HashMap<>(), vIni = new java.util.HashMap<>();
    private final int[] nTrozos = new int[N];

    private static int hash(int k, int s, int sal) {
        int h = k * 73856093 ^ s * 19349663 ^ sal * 83492791;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        return (h ^ (h >>> 15)) & 0x7fffffff;
    }

    static int pozoIni(int k) {
        int p = k == 0 ? 64 : Tramos.bocaSalidaV(k - 1) + 100;
        p = (p + 31) & ~31;
        return Math.min(p, FIN[k] - MIN_T);
    }

    private int trozo(int k, double u) {
        int[] mi = mIni.computeIfAbsent(k, q -> new int[16]), vi = vIni.computeIfAbsent(k, q -> new int[16]);
        int n = nTrozos[k];
        while (n == 0 || u >= mi[n]) {
            if (n + 1 >= mi.length) {
                mi = java.util.Arrays.copyOf(mi, mi.length * 2);
                vi = java.util.Arrays.copyOf(vi, vi.length * 2);
                mIni.put(k, mi);
                vIni.put(k, vi);
            }
            int[] c = COSTURA[k];
            int m = c.length - 1, a = hash(k, n, 2) % m;
            if (n > 0 && m > 1 && c[a] == vi[n - 1]) {
                a = (a + 1) % m;
            }
            vi[n] = c[a];
            mi[n + 1] = mi[n] + c[Math.min(m, a + 1 + hash(k, n, 1) % 2)] - c[a];
            n++;
        }
        nTrozos[k] = n;
        int a = 0, b = n - 1;
        while (a < b) {
            int m = (a + b + 1) >>> 1;
            if (mi[m] <= u) {
                a = m;
            } else {
                b = m - 1;
            }
        }
        return a;
    }

    synchronized int[] corteRep(int x, int ancho) {
        double s = 0;
        for (int k = 0; k < N; k++) {
            double ini = FIN[k] + s;
            if (x < ini) {
                return new int[0];
            }
            if (!fijo[k] || x < ini + ext[k]) {
                if (k >= 6) {
                    return null;
                }
                int u = (int) (x - ini), b = Math.floorDiv(u, SEP);
                int c = b * SEP + SEP / 2 + hash(k, b, 3) % (2 * JIT + 1) - JIT;
                if (fijo[k] && c + ancho > ext[k] - COLA) {
                    return null;
                }
                return u >= c && u < c + ancho ? new int[]{(int) ini + c, ancho} : null;
            }
            s += ext[k];
        }
        return new int[0];
    }

    synchronized boolean enRepeticion(double x) {
        double s = 0;
        for (int k = 0; k < N; k++) {
            double ini = FIN[k] + s;
            if (x < ini) {
                return false;
            }
            if (!fijo[k] || x < ini + ext[k]) {
                return true;
            }
            s += ext[k];
        }
        return false;
    }

    synchronized int chunkVirtual(int cx) {
        maxGen = Math.max(maxGen, cx * 32 + 31);
        return Math.floorDiv((int) Math.floor(virt(cx * 32.0)), 32);
    }

    synchronized double aMundo(double v) {
        double s = 0;
        boolean estimado = false;
        for (int k = 0; k < N; k++) {
            if (v < FIN[k]) {
                return v + s;
            }
            if (fijo[k]) {
                s += ext[k];
            } else if (!estimado) {
                s += calcular(k, s, frente);
                estimado = true;
            }
        }
        return v + s;
    }

    private int calcular(int k, double s, double fr) {
        double base = FIN[k] + s;
        double hace = Math.max(maxGen + 1.0, fr + ADELANTE);
        if (hace <= base) {
            return 0;
        }
        for (int i = 0; ; i++) {
            while (nTrozos[k] <= i) {
                trozo(k, nTrozos[k] == 0 ? 0 : mIni.get(k)[nTrozos[k]]);
            }
            int m = mIni.get(k)[i];
            if (base + m > maxGen && base + m + COLA >= hace) {
                return m + COLA;
            }
        }
    }

    synchronized void refrescar(double fr) {
        frente = fr;
    }

    synchronized boolean fijo(int k) {
        return k < 0 || k >= N || fijo[k];
    }

    synchronized int alargado(int k) {
        return k < 0 || k >= N ? 0 : ext[k];
    }

    synchronized boolean fijar(int k, double fr) {
        if (k < 0 || k >= N || fijo[k]) {
            return false;
        }
        double s = 0;
        for (int j = 0; j < k; j++) {
            if (!fijo[j]) {
                ext[j] = calcular(j, s, fr);
                fijo[j] = true;
            }
            s += ext[j];
        }
        frente = Math.max(frente, fr);
        ext[k] = calcular(k, s, fr);
        fijo[k] = true;
        Registro.R.info("[OffTheRails] Frontera " + k + " fijada: tramo alargado " + ext[k] + " bloques (sierra en x "
                + (int) (Tramos.FV[k] + s + ext[k]) + ", generado hasta " + maxGen + ")");
        return true;
    }

    synchronized void saltarA(int t) {
        for (int k = 0; k < Math.min(t, N); k++) {
            fijar(k, Double.NEGATIVE_INFINITY);
        }
    }
}
