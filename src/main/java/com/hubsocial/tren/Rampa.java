package com.hubsocial.tren;

import com.hypixel.hytale.server.core.universe.world.World;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Rampa {
    static volatile boolean activo = true;
    static final int LARGO = 18, ALTO = 3, MESETA = 10;
    static final double CUELGA_MAX = 0.6;
    private static final Set<Integer> HECHAS = ConcurrentHashMap.newKeySet();

    private Rampa() {
    }

    static int[] corteDe(double x) {
        if (Tramos.enEspacio(x)) {
            return null;
        }
        int[] c = Via.corteDesde(Tramos.nivel(x), x - MESETA - LARGO);
        if (c == null || x < c[0] - LARGO || x >= c[0] + c[1] + MESETA + LARGO) {
            return null;
        }
        return c;
    }

    static double perfil(double x, int[] c) {
        double sube = c[0] - LARGO, baja = c[0] + c[1] + MESETA;
        if (x < sube) {
            return 0;
        }
        if (x < c[0]) {
            double u = (x - sube) / LARGO;
            return ALTO * u * u;
        }
        if (x < baja) {
            return ALTO;
        }
        double u = Math.min(1, (x - baja) / LARGO);
        return ALTO * (1 - u * u * (3 - 2 * u));
    }

    static double alto(double x) {
        int[] c = corteDe(x);
        return Math.max(c == null || !HECHAS.contains(c[0]) ? 0 : perfil(x, c), espacio(x));
    }

    static double espacio(double x) {
        double b = Despegue.borde();
        if (Double.isNaN(b) || x < b - Despegue.RAMPA || x >= b + Despegue.POSA) {
            return 0;
        }
        if (x < b) {
            return Despegue.rampa(x - (b - Despegue.RAMPA));
        }
        double u = (x - b) / Despegue.POSA;
        return Despegue.RAMPA_ALTO * (1 - u * u * (3 - 2 * u));
    }

    static double tren(double px) {
        if (HECHAS.isEmpty() && Double.isNaN(Despegue.borde())) {
            return 0;
        }
        int[] e = Diseno.forma().ejes();
        if (e.length == 0) {
            Fases.Fase f = Fases.actual();
            return Math.max(alto(px + f.x0 + 1), alto(px + f.x1 - 1));
        }
        double m = 0;
        for (int x : e) {
            m = Math.max(m, alto(px + x + 0.5));
        }
        return m;
    }

    static double cuelga(double x, double rampa) {
        return rampa <= 0 ? 0 : Math.min(CUELGA_MAX, Math.max(0, rampa - alto(x)));
    }

    static void construir(Via v, int x) {
        if (!activo) {
            return;
        }
        int[] c = corteDe(x + 0.5);
        if (c == null || x >= c[0] && x < c[0] + c[1]) {
            return;
        }
        HECHAS.add(c[0]);
        int h = (int) Math.round(perfil(x + 0.5, c));
        if (h <= 0) {
            return;
        }
        Tramos.Tramo tr = Tramos.TRAMOS[Tramos.nivel(x)];
        EstiloVia e = EstiloVia.de(tr);
        int relleno = id(tr.roca(), "Rock_Stone"), balasto = id(e.balasto(), "Soil_Gravel"), traviesa = id(e.traviesa(), "Wood_Darkwood_Planks");
        int carril = id(e.carril(), "Metal_Iron_Half"), muro = id(e.portal(), "Rock_Stone_Brick"), poste = id(e.poste(), "Wood_Darkwood_Beam");
        int tablon = id(e.madera(), "Wood_Darkwood_Planks"), farol = Bloques.id("Deco_Lantern");
        int fy = v.fy, cz = v.cz, cama = fy - 5 + h;
        boolean conTraviesa = Math.floorMod(x, 2) == 0, enPoste = Math.floorMod(x, 3) == 0;
        for (int dz = -5; dz <= 5; dz++) {
            int z = cz + dz, ad = Math.abs(dz);
            if (ad <= 4) {
                for (int y = fy - 4; y < cama; y++) {
                    Bloques.set(v.mundo, x, y, z, y == cama - 1 ? balasto : relleno);
                }
                Bloques.set(v.mundo, x, cama, z, conTraviesa ? traviesa : balasto);
                Bloques.set(v.mundo, x, cama + 1, z, ad == 3 ? carril : 0);
            } else {
                for (int y = fy - 5; y < cama; y++) {
                    Bloques.set(v.mundo, x, y, z, enPoste ? poste : muro);
                }
                Bloques.set(v.mundo, x, cama, z, enPoste ? poste : tablon);
                boolean labio = x == c[0] - 1 || x == c[0] + c[1];
                Bloques.set(v.mundo, x, cama + 1, z, labio && farol != 0 ? farol : 0);
            }
        }
    }

    private static int id(String nombre, String otro) {
        int i = nombre == null ? 0 : Bloques.id(nombre);
        return i != 0 ? i : Bloques.id(otro);
    }

    static void carrera(Juego j, int[] c, double rueda, Vector3d p) {
        if (!HECHAS.contains(c[0])) {
            return;
        }
        Salto s = j.tren.salto;
        double d = c[0] - rueda;
        if (d > LARGO + 1 || d < 0 || s.enAire()) {
            return;
        }
        Fases.Fase f = Fases.actual();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (s.rampaAvisada != c[0]) {
            s.rampaAvisada = c[0];
            Cubi.comentar(j.mundo, "rampa", T.r("hstren.cubi.rampa"), "GiroEntero", true);
            Efectos.silbato(j.tren, j.mundo);
            Efectos.sonido(j.tren, j.mundo, Efectos.ARRANQUE);
            Efectos.sonarTren(j.tren, j.mundo, Escena.CINE + "Sube", 1f, 1f);
            for (double x = f.x0 + 1; x <= f.x1; x += 6) {
                Efectos.fx(j.mundo, Efectos.P_VAPOR, Vagones.enTren(j.tren, p, x, -2.4, r.nextBoolean() ? 4 : -4), 1.4f);
            }
        }
        long ahora = System.nanoTime();
        if (ahora - s.rampaFxNs < 150_000_000L) {
            return;
        }
        s.rampaFxNs = ahora;
        Efectos.fx(j.mundo, Efectos.P_VAPOR, Vagones.enTren(j.tren, p, f.x1 - 2, 6 + r.nextDouble(), 0), 1.6f);
        Efectos.sonarTren(j.tren, j.mundo, Efectos.CLACK, 0.9f, (float) (1.25 - 0.3 * d / LARGO));
        int[] e = Diseno.forma().ejes();
        if (e.length > 0) {
            int ex = e[r.nextInt(e.length)];
            Efectos.fx(j.mundo, Efectos.P_CHISPAS, Vagones.enTren(j.tren, p, ex + 0.5, -2.8, r.nextBoolean() ? 4.4 : -4.4), 0.9f);
        }
    }

    private static final class Camino {
        static final int N = 512;
        final double[] x = new double[N], a = new double[N];
        int n, i;
    }

    private static final Map<World, Camino> CAMINOS = new ConcurrentHashMap<>();

    static void apuntar(World w, Tren t, double px) {
        Camino c = CAMINOS.computeIfAbsent(w, k -> new Camino());
        if (c.n > 0 && Math.abs(px - c.x[c.i]) > 6) {
            c.n = 0;
        }
        c.i = (c.i + 1) % Camino.N;
        c.x[c.i] = px;
        c.a[c.i] = t.salto.alto;
        c.n = Math.min(Camino.N, c.n + 1);
    }

    private static double altoCuando(Camino c, double px) {
        for (int k = 0; k < c.n; k++) {
            int a = (c.i - k + Camino.N) % Camino.N;
            if (c.x[a] <= px) {
                if (k == 0) {
                    return c.a[a];
                }
                int b = (a + 1) % Camino.N;
                double f = (px - c.x[a]) / Math.max(1e-6, c.x[b] - c.x[a]);
                return c.a[a] + (c.a[b] - c.a[a]) * Math.max(0, Math.min(1, f));
            }
        }
        return c.a[(c.i - c.n + 1 + Camino.N) % Camino.N];
    }

    static double articulado(World w, double dx) {
        Juego j = Juego.PARTIDAS.get(w);
        Camino c = CAMINOS.get(w);
        if (j == null || j.ultimaPos == null) {
            return Double.NaN;
        }
        Tren t = j.tren;
        Vector3d p = t.posicion();
        if (p == null) {
            p = j.ultimaPos;
        }
        Fases.Fase f = Fases.actual();
        double cola = f.x0;
        if (dx >= cola) {
            return p.y + Vagones.dy(t, Diseno.PIVOTE_X + dx);
        }
        if (c == null || c.n == 0) {
            return p.y;
        }
        double base = t.baseY + t.navY + t.flota;
        if (!Vagones.ACTIVO) {
            return base + alto(p.x + dx) + altoCuando(c, p.x + dx - cola);
        }
        return base + alto(p.x + dx) + Vagones.saltoEn(t, p.x, dx);
    }

    static double altoPivote(World w, double px) {
        Camino c = CAMINOS.get(w);
        return c == null || c.n == 0 ? 0 : altoCuando(c, px);
    }

    static double altoDetras(World w, Tren t, double px, double atras) {
        if (atras < 0.5) {
            return t.salto.alto;
        }
        Camino c = CAMINOS.get(w);
        if (c == null || c.n == 0) {
            return 0;
        }
        return altoCuando(c, px - atras);
    }

    static void olvidar(World w) {
        CAMINOS.remove(w);
        if (CAMINOS.isEmpty()) {
            HECHAS.clear();
        }
    }
}
