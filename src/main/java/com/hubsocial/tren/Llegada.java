package com.hubsocial.tren;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleBinaryOperator;

final class Llegada {
    enum Paso { CARRERA, IMPULSO, VUELO, ATERRIZAJE, AGARRE, TREPA, SUBIDA, A_BORDO }

    enum Aviso { CORRE, IMPULSO, DESPEGA, ATERRIZA, AGARRA, TREPA, SUBE, A_BORDO, ANDA, QUIETO, AMAGA, PEGA, EN_SU_SITIO, ACECHA }

    static final double CIERRE = 6.5;
    static final double LEJOS = 27, LEJOS_AZAR = 3, LEJOS_CADA = 1.5, LEJOS_MAX = 34;
    static final double SALTO_A = 6.5, IMPULSO_S = 0.3, VUELO_S = 1.0, ATERRIZAJE_S = 0.5, SALTO_ALTO = 3.2;
    static final double AGARRE_A = 2.4, AGARRE_S = 0.35, AGARRE_Y = -2.6, TREPA_V = 1.3, SUBIDA_S = 0.6, PEGADO = 0.45;
    static final double ANDAR = 2.8, ANDAR_BESTIA = 3.6, ALCANCE = 1.9, ALCANCE_DA = 2.5, AMAGO_S = 0.75, DESCANSO_S = 1.7;
    static final double ENCAJE_S = 0.35, ENCAJE_ATRAS = 0.7;
    static final double PERDIDO_S = 12;

    static final Set<String> BESTIAS = Set.of("Wolf_Black", "Wolf_White", "Snake_Marsh", "Hyena", "Scorpion", "Leopard_Snow", "Emberwulf",
            "Toad_Rhino_Magma");
    static final Set<String> TREPADORES = Set.of("Zombie", "Zombie_Sand", "Fen_Stalker", "Skeleton_Sand_Assassin");
    static final Map<String, String[]> ATAQUES = Map.of("Wolf_Black", new String[]{"Wolf_Black_Default", "Bite"},
            "Wolf_White", new String[]{"Wolf_Black_Default", "Bite"}, "Snake_Marsh", new String[]{"Snake_Marsh_Default", "Bite"},
            "Hyena", new String[]{"Hyena_Default", "Bite"}, "Scorpion", new String[]{"Scorpion_Default", "Sting"},
            "Emberwulf", new String[]{"Emberwulf_Default", "Bite"}, "Leopard_Snow", new String[]{"Tiger_Sabertooth_Default", "Bite"},
            "Toad_Rhino_Magma", new String[]{"Toad_Rhino_Default", "Headbutt"});
    static final String ANIMS = "HS_Tren_Asalto";

    static final class Mapa {
        final Fases.Fase fase;
        final int x0, n;
        static final int ANCHO = Diseno.Z1 - Diseno.Z0 + 1;
        final boolean[][] pisable;
        final List<Sitio> saltos = new ArrayList<>(), trepas = new ArrayList<>();

        Mapa(Fases.Fase f, int[] id) {
            fase = f;
            x0 = Fases.gx(f.x0);
            n = f.x1 - f.x0 + 1;
            pisable = new boolean[n][ANCHO];
            boolean[][] mesa = new boolean[n][ANCHO];
            for (int[] m : f.mesas.values()) {
                ocupar(mesa, m[0] - 1, m[1]);
                ocupar(mesa, m[0], m[1]);
            }
            ocupar(mesa, f.gancho[0], f.gancho[1]);
            ocupar(mesa, f.gancho[0] + 1, f.gancho[1]);
            ocupar(mesa, f.mapa[0] - 1, f.mapa[1]);
            ocupar(mesa, f.mapa[0], f.mapa[1]);
            for (int[] c : f.cofres) {
                ocupar(mesa, c[0], c[1]);
            }
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < ANCHO; k++) {
                    int x = x0 + i, z = Diseno.Z0 + k;
                    pisable[i][k] = !mesa[i][k] && lleno(id, x, Diseno.SUELO - 1, z) && !lleno(id, x, Diseno.SUELO, z)
                            && !lleno(id, x, Diseno.SUELO + 1, z);
                }
            }
            int[] s = cerca(Diseno.PIVOTE_X + f.spawn[0], Diseno.PIVOTE_Z + f.spawn[2]);
            int[][] d = s == null ? null : distancias(s[0], s[1], null);
            if (d == null) {
                return;
            }
            for (int i = 1; i < n - 1; i++) {
                for (int lado = -1; lado <= 1; lado += 2) {
                    int k = lado < 0 ? 1 : ANCHO - 2, borde = lado < 0 ? 0 : ANCHO - 1;
                    if (d[i][k] < 0) {
                        continue;
                    }
                    int x = x0 + i, zb = Diseno.Z0 + borde, zi = Diseno.Z0 + k;
                    if (hueco(id, x, zb, 1, 2) && hueco(id, x, zi, 0, 2)) {
                        trepas.add(new Sitio(x + 0.5, zi + 0.5, lado));
                    }
                    if (hueco(id, x, zb, 1, 6) && hueco(id, x, zi, 0, 6)) {
                        saltos.add(new Sitio(x + 0.5, zi + 0.5, lado));
                    }
                }
            }
        }

        private void ocupar(boolean[][] m, int px, int pz) {
            int i = px - fase.x0, k = pz + Diseno.ZC - Diseno.Z0;
            if (i >= 0 && i < n && k >= 0 && k < ANCHO) {
                m[i][k] = true;
            }
        }

        private static boolean lleno(int[] id, int x, int y, int z) {
            return x >= 0 && y >= 0 && z >= 0 && x < Diseno.LX && y < Diseno.LY && z < Diseno.LZ && id[Diseno.indice(x, y, z)] > 0;
        }

        private static boolean hueco(int[] id, int x, int z, int desde, int hasta) {
            for (int y = desde; y <= hasta; y++) {
                if (lleno(id, x, Diseno.SUELO + y, z)) {
                    return false;
                }
            }
            return true;
        }

        int[] cerca(double lx, double lz) {
            int ci = (int) Math.floor(lx) - x0, ck = (int) Math.floor(lz) - Diseno.Z0;
            int[] mejor = null;
            int md = Integer.MAX_VALUE;
            for (int i = Math.max(0, ci - 3); i <= Math.min(n - 1, ci + 3); i++) {
                for (int k = Math.max(0, ck - 3); k <= Math.min(ANCHO - 1, ck + 3); k++) {
                    int q = (i - ci) * (i - ci) + (k - ck) * (k - ck);
                    if (pisable[i][k] && q < md) {
                        md = q;
                        mejor = new int[]{i, k};
                    }
                }
            }
            return mejor;
        }

        int[][] distancias(int oi, int ok, boolean[][] ocupada) {
            int[][] d = new int[n][ANCHO];
            for (int[] f : d) {
                Arrays.fill(f, -1);
            }
            d[oi][ok] = 0;
            ArrayDeque<int[]> cola = new ArrayDeque<>();
            cola.add(new int[]{oi, ok});
            while (!cola.isEmpty()) {
                int[] c = cola.poll();
                for (int[] v : VECINOS) {
                    int i = c[0] + v[0], k = c[1] + v[1];
                    if (i >= 0 && k >= 0 && i < n && k < ANCHO && d[i][k] < 0 && pisable[i][k] && (ocupada == null || !ocupada[i][k])) {
                        d[i][k] = d[c[0]][c[1]] + 1;
                        cola.add(new int[]{i, k});
                    }
                }
            }
            return d;
        }
    }

    private static final int[][] VECINOS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    record Sitio(double x, double z, int lado) {
        double borde() {
            return lado < 0 ? Diseno.Z0 : Diseno.Z1 + 1;
        }
    }

    private static volatile Mapa mapa;

    static void olvidar() {
        mapa = null;
    }

    static Mapa mapa() {
        Mapa m = mapa;
        Fases.Fase f = Fases.actual();
        if (m == null || m.fase != f) {
            m = new Mapa(f, Diseno.bloques());
            mapa = m;
        }
        return m;
    }

    final Sitio sitio;
    final boolean trepa, bestia;
    double[] hueco;
    Paso paso = Paso.CARRERA;
    double x, y, z;
    float yaw;
    final List<Aviso> avisos = new ArrayList<>(4);
    private double t, total, ox, oy, oz, amago, descanso = 0.6;
    private boolean andando, acechado; boolean amagando;
    static final double ACECHA_S = 1.5;

    Llegada(Sitio sitio, boolean trepa, boolean bestia, double x, double y, double z) {
        this.sitio = sitio;
        this.trepa = trepa;
        this.bestia = bestia;
        this.x = x;
        this.y = y;
        this.z = z;
        double d = destinoZ() - z;
        yaw = rumbo(sitio.x() - x, d);
        avisos.add(Aviso.CORRE);
    }

    static float rumbo(double dx, double dz) {
        return (float) Math.atan2(-dx, -dz);
    }

    boolean aBordo() {
        return paso == Paso.A_BORDO;
    }

    private double aturdido, ex, ez;
    private double brinco;
    static final double SUBIDO_MAX = 5;

    void encajar(double[] quien) {
        amagando = false;
        descanso = Math.max(descanso, 0.9);
        if (paso == Paso.VUELO || paso == Paso.ATERRIZAJE || paso == Paso.AGARRE) {
            return;
        }
        aturdido = ENCAJE_S;
        ex = ez = 0;
        if (andando) {
            andando = false;
            avisos.add(Aviso.QUIETO);
        }
        if (paso == Paso.A_BORDO && quien != null) {
            double dx = x - quien[0], dz = z - quien[2], d = Math.hypot(dx, dz);
            if (d > 1e-3) {
                ex = dx / d * ENCAJE_ATRAS / ENCAJE_S;
                ez = dz / d * ENCAJE_ATRAS / ENCAJE_S;
            }
        }
        if (paso == Paso.TREPA) {
            y = Math.max(AGARRE_Y, y - 0.6);
        }
    }

    private void retroceder(double dt) {
        Mapa m = mapa();
        double nx = x + ex * dt, nz = z + ez * dt;
        int i = (int) Math.floor(nx) - m.x0, k = (int) Math.floor(nz) - Diseno.Z0;
        if (i >= 0 && k >= 0 && i < m.n && k < Mapa.ANCHO && m.pisable[i][k]) {
            x = nx;
            z = nz;
        }
    }

    boolean enTierra() {
        return paso == Paso.CARRERA || paso == Paso.IMPULSO;
    }

    private double destinoZ() {
        return sitio.borde() + sitio.lado() * (trepa ? AGARRE_A : SALTO_A);
    }

    private void pasar(Paso p, Aviso a) {
        paso = p;
        t = 0;
        ox = x;
        oy = y;
        oz = z;
        avisos.add(a);
    }

    boolean avanzar(double dt, double vTren, DoubleBinaryOperator suelo, double[] objetivo, boolean[][] ocupada) {
        if (aturdido > 0) {
            aturdido -= dt;
            if (paso == Paso.A_BORDO) {
                retroceder(dt);
            }
            return true;
        }
        t += dt;
        total += dt;
        switch (paso) {
            case CARRERA -> {
                double dx = sitio.x() - x, dz = destinoZ() - z, d = Math.hypot(dx, dz), a = CIERRE * dt;
                if (d > 1e-6) {
                    double f = Math.min(1, a / d);
                    x += dx * f;
                    z += dz * f;
                    yaw = girar(yaw, rumbo(dx / d * CIERRE + vTren, dz / d * CIERRE), dt * 8);
                }
                pisar(suelo, dt);
                if (!acechado && d <= CIERRE * ACECHA_S) {
                    acechado = true;
                    avisos.add(Aviso.ACECHA);
                }
                if (d <= a) {
                    if (trepa) {
                        pasar(Paso.AGARRE, Aviso.AGARRA);
                    } else {
                        pasar(Paso.IMPULSO, Aviso.IMPULSO);
                    }
                }
                return total < PERDIDO_S;
            }
            case IMPULSO -> {
                yaw = girar(yaw, alTren(), dt * 14);
                pisar(suelo, dt);
                if (t >= IMPULSO_S) {
                    pasar(Paso.VUELO, Aviso.DESPEGA);
                }
            }
            case VUELO -> {
                double f = Math.min(1, t / VUELO_S);
                arco(f, sitio.x(), 0, sitio.z(), SALTO_ALTO + 0.5 * Math.max(0, -oy));
                yaw = alTren();
                if (f >= 1) {
                    pasar(Paso.ATERRIZAJE, Aviso.ATERRIZA);
                }
            }
            case ATERRIZAJE -> {
                if (t >= ATERRIZAJE_S) {
                    pasar(Paso.A_BORDO, Aviso.A_BORDO);
                }
            }
            case AGARRE -> {
                double f = Math.min(1, t / AGARRE_S);
                arco(f, sitio.x(), Math.max(AGARRE_Y, oy), sitio.borde() + sitio.lado() * PEGADO, 0.7);
                yaw = girar(yaw, alTren(), dt * 14);
                if (f >= 1) {
                    pasar(Paso.TREPA, Aviso.TREPA);
                }
            }
            case TREPA -> {
                y = Math.min(-0.5, y + TREPA_V * dt);
                yaw = alTren();
                if (y >= -0.5) {
                    pasar(Paso.SUBIDA, Aviso.SUBE);
                }
            }
            case SUBIDA -> {
                double f = Math.min(1, t / SUBIDA_S);
                double alza = Math.min(1, f / 0.55), cruza = Math.max(0, (f - 0.35) / 0.65);
                y = f < 0.55 ? oy + (1.1 - oy) * alza : 1.1 * (1 - Math.pow((f - 0.55) / 0.45, 2));
                z = oz + (sitio.z() - oz) * cruza;
                if (f >= 1) {
                    y = 0;
                    pasar(Paso.A_BORDO, Aviso.A_BORDO);
                }
            }
            case A_BORDO -> pelear(dt, objetivo, ocupada);
        }
        return true;
    }

    private float alTren() {
        return sitio.lado() < 0 ? (float) Math.PI : 0f;
    }

    private void arco(double f, double hx, double hy, double hz, double alto) {
        x = ox + (hx - ox) * f;
        z = oz + (hz - oz) * f;
        y = oy + (hy - oy) * f + 4 * alto * f * (1 - f);
    }

    private void pisar(DoubleBinaryOperator suelo, double dt) {
        double s = suelo.applyAsDouble(x, z);
        if (!Double.isNaN(s)) {
            y += Math.max(-14 * dt, Math.min(9 * dt, s - y));
        }
    }

    static float girar(float de, float a, double max) {
        double d = Math.IEEEremainder(a - de, Math.PI * 2);
        return (float) (de + Math.max(-max, Math.min(max, d)));
    }

    private void pelear(double dt, double[] objetivo, boolean[][] ocupada) {
        y = Math.max(0, y - 8 * dt);
        descanso -= dt;
        if (amagando) {
            amago -= dt;
            if (brinco > 0) {
                y = brinco * Math.min(1, 1 - amago / AMAGO_S);
            }
            if (amago <= 0) {
                amagando = false;
                descanso = DESCANSO_S;
                avisos.add(Aviso.PEGA);
            }
            return;
        }
        double[] h = hueco != null ? hueco : objetivo;
        if (h == null) {
            quieto();
            return;
        }
        double hx = h[0], hz = h[h.length - 1];
        double d = Math.hypot(hx - x, hz - z);
        if (hueco != null && d < 0.15) {
            avisos.add(Aviso.EN_SU_SITIO);
            return;
        }
        if (hueco == null && d <= ALCANCE) {
            yaw = girar(yaw, rumbo(hx - x, hz - z), dt * 10);
            quieto();
            if (descanso <= 0 && h[1] < SUBIDO_MAX) {
                brinco = h[1] < 2.2 ? 0 : Math.min(2.5, h[1] - 1);
                amagando = true;
                amago = AMAGO_S;
                avisos.add(Aviso.AMAGA);
            }
            return;
        }
        double[] sig = siguiente(hx, hz, ocupada);
        if (sig == null) {
            quieto();
            return;
        }
        double dx = sig[0] - x, dz = sig[1] - z, q = Math.hypot(dx, dz), a = (bestia ? ANDAR_BESTIA : ANDAR) * dt;
        if (q > 1e-6) {
            double f = Math.min(1, a / q);
            x += dx * f;
            z += dz * f;
            yaw = girar(yaw, rumbo(dx, dz), dt * 10);
        }
        if (!andando) {
            andando = true;
            avisos.add(Aviso.ANDA);
        }
    }

    private void quieto() {
        if (andando) {
            andando = false;
            avisos.add(Aviso.QUIETO);
        }
    }

    private double[] siguiente(double hx, double hz, boolean[][] ocupada) {
        Mapa m = mapa();
        int[] yo = m.cerca(x, z), el = m.cerca(hx, hz);
        if (yo == null || el == null) {
            return null;
        }
        if (yo[0] == el[0] && yo[1] == el[1]) {
            return hueco != null ? new double[]{hx, hz} : null;
        }
        int[][] d = m.distancias(el[0], el[1], ocupada);
        if (d[yo[0]][yo[1]] < 0) {
            d = m.distancias(el[0], el[1], null);
        }
        int mejor = d[yo[0]][yo[1]];
        int[] c = null;
        for (int[] v : VECINOS) {
            int i = yo[0] + v[0], k = yo[1] + v[1];
            if (i >= 0 && k >= 0 && i < m.n && k < Mapa.ANCHO && d[i][k] >= 0 && d[i][k] < mejor && (ocupada == null || !ocupada[i][k])) {
                mejor = d[i][k];
                c = new int[]{i, k};
            }
        }
        return c == null ? null : new double[]{m.x0 + c[0] + 0.5, Diseno.Z0 + c[1] + 0.5};
    }

    boolean alcanza(double[] o) {
        return Math.hypot(o[0] - x, o[2] - z) <= ALCANCE_DA && Math.abs(o[1] - y) < 2.5;
    }

    boolean recolocar() {
        if (!aBordo()) {
            return false;
        }
        int[] c = mapa().cerca(x, z);
        if (c == null) {
            return false;
        }
        x = mapa().x0 + c[0] + 0.5;
        z = Diseno.Z0 + c[1] + 0.5;
        return true;
    }
}
