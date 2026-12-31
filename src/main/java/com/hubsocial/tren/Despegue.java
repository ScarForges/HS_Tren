package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Despegue {
    private static final Registro LOG = Registro.R;
    static final int RAMPA = 48;
    static final double RAMPA_ALTO = 12;
    static final double POSA = 64;
    static final double V_RAMPA = 20, ACELERA_S = 2.2, CARGA_S = 3.0;
    static final double CIMA = 24, SUBE_S = 2.6, BAJA_S = 2.6;
    static final double LENTA_ANTES = 6, LENTA_MIN = 0.22, LENTA_ENTRA = 0.35, LENTA_AGUANTA = 1.55, LENTA_SALE = 0.7;
    static final double BORDE_S = 2.9, ESPACIO_S = 3.2, MANDOS_S = 3.3;
    static final int FASE_PRUEBA = 4;
    static final double PRUEBA_ANTES = 110, CARGA_REF = 50;
    static final String P_ESTRELLA = Aros.P_ESTRELLA, P_ESTALLIDO = "Explosion_Medium", P_CHISPAZO = "Goblin_Decorative_Sparks_Burst";
    static final String S_ESPACIO = "SFX_Event_Chapter_1_Complete_Sting";
    static volatile int marca;
    static volatile int hechos, rescatados, cortes;

    enum Paso { CARGA, RAMPA, LENTA }

    private static Tren tren;
    private static Paso paso;
    private static double reloj, tPaso, vIn, vCrucero, sigFx, sigEstrellas, sigRed;
    private static int corte;
    private static double sigTraca;
    private static int latidos, sonada;
    private static boolean saltado;
    private static final Map<UUID, Vector3d> ABORDO = new HashMap<>();
    private static final Map<UUID, Double> RESCATE = new HashMap<>();

    private Despegue() {
    }

    static boolean enCurso(Tren t) {
        return t != null && t == tren && paso != null;
    }

    static boolean enVuelo(Tren t) {
        return enCurso(t) && paso == Paso.LENTA;
    }

    static final double GIRO_RETRASO = 0.22, VUELTA_S = 2.4, VUELTA_ESPERA = 0.35;

    static double alabeo(Tren t, int s) {
        if (!enCurso(t)) {
            return 0;
        }
        if (paso != Paso.LENTA) {
            return (paso == Paso.CARGA ? 0.016 * Math.min(1, reloj / CARGA_S) : 0.022) * Math.sin(reloj * 21 + s * 1.7);
        }
        double u = Math.max(0, Math.min(1, (tPaso - s * 0.14) / BORDE_S));
        double v = Math.max(0, Math.min(1, (tPaso - BORDE_S - VUELTA_ESPERA - s * GIRO_RETRASO) / VUELTA_S));
        double vuelta = v >= 1 ? 0 : Nave.activo ? 2 * Math.PI * v * v * (3 - 2 * v) : 0.35 * Math.sin(2 * Math.PI * v);
        return -0.30 * Math.sin(Math.PI * u) + vuelta;
    }

    static boolean anunciarYa(Juego j) {
        return enCurso(j.tren) && corte >= 4 && Tramos.zona(j.tramo) == 3;
    }

    static double rampa(double d) {
        if (d <= 0) {
            return 0;
        }
        double k = Math.min(1, d / RAMPA);
        return RAMPA_ALTO * k * k;
    }

    static double xPrueba(int fase) {
        int f5 = Tramos.FV[Tramos.SIERRAS];
        return Math.floor(f5 - RAMPA - CARGA_REF - PRUEBA_ANTES - (Fases.de(fase).x1 + 1)) + 0.5;
    }

    static boolean esPrueba(double x) {
        for (int f = 1; f <= Fases.MAX; f++) {
            if (Math.abs(x - xPrueba(f)) < 0.01) {
                return true;
            }
        }
        return false;
    }

    static double borde() {
        return borde(Frontera.actual);
    }

    private static double borde(Frontera fr) {
        return fr != null && fr.fijo(Tramos.SIERRAS) ? Math.floor(fr.aMundo(Tramos.FV[Tramos.SIERRAS])) : Double.NaN;
    }

    static double distanciaCarga(double v) {
        return (v + V_RAMPA) / 2 * ACELERA_S + V_RAMPA * (CARGA_S - ACELERA_S);
    }

    static double escala(double t) {
        if (t < LENTA_ENTRA) {
            return 1 - (1 - LENTA_MIN) * (1 - Math.cos(Math.PI * t / LENTA_ENTRA)) / 2;
        }
        t -= LENTA_ENTRA;
        if (t < LENTA_AGUANTA) {
            return LENTA_MIN;
        }
        t -= LENTA_AGUANTA;
        return t < LENTA_SALE ? LENTA_MIN + (1 - LENTA_MIN) * (1 - Math.cos(Math.PI * t / LENTA_SALE)) / 2 : 1;
    }

    private static double vCarga(double t) {
        double k = Math.min(1, t / ACELERA_S);
        return vIn + (V_RAMPA - vIn) * (1 - Math.cos(Math.PI * k)) / 2;
    }

    static boolean empezar(Juego j, double fr, Store<EntityStore> st) {
        double f5 = borde(Frontera.de(j.mundo));
        double v = Math.max(0, j.tren.velocidad);
        if (Double.isNaN(f5) || fr < f5 - RAMPA - distanciaCarga(v) || fr >= f5 - LENTA_ANTES - 4 || enCurso(j.tren)) {
            return false;
        }
        Vector3d p = j.tren.posicion();
        if (p == null) {
            return false;
        }
        tren = j.tren;
        reloj = 0;
        tPaso = 0;
        vIn = v;
        vCrucero = Juego.velocidadTramo(Tramos.TRAMOS[Math.min(Tramos.TRAMOS.length - 1, Tramos.SIERRAS + 1)]);
        corte = 0;
        saltado = false;
        sigFx = 0;
        sigEstrellas = 0;
        sigRed = 0;
        ABORDO.clear();
        RESCATE.clear();
        abordo(j, p, st);
        tren.salto.escala = 1;
        hechos++;
        LOG.log(Level.INFO, "[OffTheRails] Despegue: empieza la secuencia con el frente en x=" + (int) fr + " a " + String.format("%.1f", v) + " b/s");
        Efectos.turbo(tren, j.mundo);
        sigTraca = 0;
        latidos = 0;
        sonada = 0;
        Escena.suena(j, "Carga", 1f, 1f);
        Escena.temblar(j, "Impact");
        Cubi.comentar(j.mundo, "despegue", T.r("hstren.cubi.despegue"), "GiroEntero", true);
        if (fr >= f5 - RAMPA) {
            paso = Paso.RAMPA;
            Escena.suena(j, "Rampa", 1f, 1f);
            cortar(j, st, 2, p, fr);
            j.titularTodos(T.r("hstren.titulo.despegue"), T.r("hstren.titulo.despegue.sub"));
        } else {
            paso = Paso.CARGA;
            cortar(j, st, 1, p, fr);
        }
        return true;
    }

    static void paso(Juego j, float dt, Vector3d p, Store<EntityStore> st) {
        if (!enCurso(j.tren) || j.retirado || dt <= 0 || dt > 0.5) {
            return;
        }
        try {
            reloj += dt;
            tPaso += dt;
            double f5 = borde(Frontera.de(j.mundo));
            if (Double.isNaN(f5)) {
                acabar(j);
                return;
            }
            Fases.Fase f = Fases.actual();
            double fr = p.x + f.x1 + 1;
            Salto s = tren.salto;
            switch (paso) {
                case CARGA -> {
                    tren.velocidad = vCarga(reloj);
                    chispas(j, p, f, dt);
                    sigRed -= dt;
                    if (sigRed <= 0) {
                        sigRed = 0.25;
                        red(j, p, st, f);
                    }
                    if (fr >= f5 - RAMPA) {
                        cambiar(Paso.RAMPA);
                        abordo(j, p, st);
                        cortar(j, st, 2, p, fr);
                        j.titularTodos(T.r("hstren.titulo.despegue"), T.r("hstren.titulo.despegue.sub"));
                        Efectos.silbato(tren, j.mundo);
                        Escena.suena(j, "Rampa", 1f, 1f);
                        Escena.temblar(j, "Impact_Strong");
                    }
                }
                case RAMPA -> {
                    tren.velocidad = vCarga(reloj);
                    chispas(j, p, f, dt);
                    sigRed -= dt;
                    if (sigRed <= 0) {
                        sigRed = 0.25;
                        red(j, p, st, f);
                    }
                    if (fr >= f5 - LENTA_ANTES) {
                        cambiar(Paso.LENTA);
                        cortar(j, st, 3, p, fr);
                        abordo(j, p, st);
                        Escena.suena(j, "Frena", 1f, 1f);
                    }
                }
                case LENTA -> {
                    double e = escala(tPaso);
                    s.escala = e;
                    double tm = tPaso - BORDE_S - ESPACIO_S;
                    double v = tm <= 0 ? V_RAMPA : V_RAMPA + (vCrucero - V_RAMPA) * (1 - Math.cos(Math.PI * Math.min(1, tm / MANDOS_S))) / 2;
                    tren.velocidad = v * e;
                    if (latidos < 3 && tPaso >= 0.30 + latidos * 0.62) {
                        latidos++;
                        Escena.suena(j, "Latido", 1f, 1f);
                    }
                    if ((sonada & 1) == 0 && tPaso >= LENTA_ENTRA + LENTA_AGUANTA) {
                        sonada |= 1;
                        Escena.suena(j, "Arranca", 1f, 1f);
                        Escena.temblar(j, "Impact");
                    }
                    if ((sonada & 2) == 0 && tPaso >= BORDE_S + VUELTA_ESPERA) {
                        sonada |= 2;
                        Escena.suena(j, "Vuelta", 1f, 1f);
                    }
                    if (!saltado && fr >= f5 - 1) {
                        saltado = true;
                        s.despegar(CIMA, SUBE_S, BAJA_S);
                        estallido(j, p, f);
                    }
                    if (corte == 3 && tPaso >= BORDE_S) {
                        cortar(j, st, 4, p, fr);
                        Efectos.jingle(j.mundo, S_ESPACIO);
                        Escena.suena(j, "Espacio", 1f, 1f);
                        Escena.temblar(j, "Impact_Strong");
                        for (int i = 0; i < 40; i++) {
                            estrella(j, p, f, true);
                        }
                    } else if (corte == 4 && tPaso >= BORDE_S + ESPACIO_S) {
                        cortar(j, st, 5, p, fr);
                        Escena.suena(j, "Mandos", 1f, 1f);
                    }
                    if (corte >= 4) {
                        sigEstrellas -= dt;
                        if (sigEstrellas <= 0) {
                            sigEstrellas = 0.08;
                            for (int i = 0; i < 3; i++) {
                                estrella(j, p, f, false);
                            }
                        }
                    }
                    sigRed -= dt;
                    if (sigRed <= 0) {
                        sigRed = 0.25;
                        red(j, p, st, f);
                    }
                    if (tPaso >= BORDE_S + ESPACIO_S + MANDOS_S) {
                        acabar(j);
                    }
                }
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Despegue: fallo (se corta la secuencia)", fallo);
            acabar(j);
        }
    }

    private static void cambiar(Paso nuevo) {
        paso = nuevo;
        tPaso = 0;
    }

    private static void acabar(Juego j) {
        Tren t = tren;
        paso = null;
        tren = null;
        Ambiente.adelanto = -1;
        if (t != null) {
            t.salto.escala = 1;
            if (!t.salto.enAire()) {
                t.salto.soltarGuion();
            }
        }
        LOG.log(Level.INFO, "[OffTheRails] Despegue: secuencia acabada (" + (int) reloj + " s, " + rescatados + " rescates en total)");
    }

    static void olvidar(Tren t) {
        if (t != null && t == tren) {
            paso = null;
            tren = null;
            Ambiente.adelanto = -1;
            t.salto.soltarGuion();
        }
    }

    private static void cortar(Juego j, Store<EntityStore> st, int n, Vector3d p, double fr) {
        corte = n;
        cortes++;
        Fases.Fase f = Fases.actual();
        double f5 = borde(Frontera.de(j.mundo));
        int fy = j.via.fy, cz = j.via.cz;
        double x0 = f.x0, x1 = f.x1;
        Ref<EntityStore> rl = Vagones.portadorLider(j.tren);
        TransformComponent tl = rl.isValid() ? st.getComponent(rl, TransformComponent.getComponentType()) : null;
        Vector3d loco = tl == null ? p : new Vector3d(tl.getPosition());
        Planos.Corte c = switch (n) {
            case 1 -> {
                double dist = Math.max(0, f5 - RAMPA - fr), dura = durCarga(dist);
                Vector3d[] mira = {v(4, 1.5, 0), v(16, 2.5, 0), v(26, 4, 0)};
                double[][] opciones = {{-1, 0, 0}, {1, 0, 0}, {-1, 4, -3}, {1, 4, -3}, {-1, 8, -4}};
                Planos.Corte elegido = null;
                for (double[] o : opciones) {
                    double l = o[0], y = o[1], q = o[2];
                    Vector3d[] ruta = {v(-20, y - 0.5, l * (13 + q)), v(-9, y + 0.6, l * (13.5 + q)), v(0, y + 2.4, l * (15 + q))};
                    if (libre(j, loco, ruta, dist)) {
                        elegido = new Planos.Corte("carrerilla", dura, ruta, mira, null, true, 58f, 74f, 0f, (float) (0.05 * l), 0.03, 0.14,
                                false, false, true);
                        break;
                    }
                }
                yield elegido != null ? elegido : new Planos.Corte("carrerilla (alto)", dura,
                        new Vector3d[]{v(-26, 14, -6), v(-18, 13, -4)}, mira, null, true, 62f, 78f, 0f, -0.04f, 0.02, 0.1, false, false, true);
            }
            case 2 -> {
                double dura = Math.max(0.8, (RAMPA - LENTA_ANTES - Math.max(0, fr - (f5 - RAMPA))) / Math.max(V_RAMPA * 0.85, tren.velocidad));
                Vector3d centro = v(-9, 1, cz + 0.5);
                double[][] opciones = {{-1, 0, 0}, {1, 0, 0}, {-1, 6, -6}, {1, 6, -6}, {-1, 12, -12}, {1, 12, -12}};
                Planos.Corte elegido = null;
                for (double[] o : opciones) {
                    double l = o[0];
                    Vector3d[] ruta = {v(f5 - 34, fy + 9 + o[1], cz + 0.5 + l * (31 + o[2])), v(f5 - 12, fy + 15 + o[1], cz + 0.5 + l * (27 + o[2]))};
                    if (Planos.libreEnViaje(j, ruta, 0)) {
                        elegido = new Planos.Corte("rampa", dura, ruta, null, centro, false, 62f, 56f, (float) (-0.04 * l), 0f, 0, 0.06,
                                false, false, true);
                        break;
                    }
                }
                yield elegido != null ? elegido : new Planos.Corte("rampa (alto)", dura,
                        new Vector3d[]{v(-42, 16, -14), v(-34, 15, -12)}, new Vector3d[]{v(-2, 3, 0), v(4, 5, 0)},
                        null, true, 66f, 74f, 0f, -0.05f, 0.04, 0.08, false, false, true);
            }
            case 3 -> {
                Vector3d[] mira = {v(0, 2, 0), v(3, 3, 0)};
                Planos.Corte elegido = null;
                for (int intento = 0; intento < 4 && elegido == null; intento++) {
                    double l = intento % 2 == 0 ? -1 : 1, sube = intento < 2 ? 0 : 5;
                    Vector3d[] ruta = new Vector3d[5];
                    for (int i = 0; i < ruta.length; i++) {
                        double k = i / (ruta.length - 1.0), a = Math.toRadians(-128 + 100 * k), r = 25 - 4 * k;
                        ruta[i] = v(Math.cos(a) * r, 0.5 + 6.5 * k + sube, l * Math.abs(Math.sin(a)) * r);
                    }
                    if (libre(j, loco, ruta, 15)) {
                        elegido = new Planos.Corte("borde", BORDE_S, ruta, mira, null, true, 56f, 64f, (float) (0.10 * l), (float) (-0.04 * l),
                                0.3, 0, false, false, true);
                    }
                }
                yield elegido != null ? elegido : new Planos.Corte("borde (alto)", BORDE_S,
                        new Vector3d[]{v(-26, 14, -14), v(-8, 12, -17)}, mira, null, true, 58f, 64f, 0.08f, 0f, 0.3, 0, false, false, true);
            }
            case 4 -> {
                Vector3d centro = v((x0 + x1) / 2 + 12, 1.5, cz + 0.5);
                double[][] opciones = {{-1, -9, 11.5, -5, 8.5}, {1, -9, 11.5, -5, 8.5}, {-1, 3, 12.5, 5, 9.5}, {1, 3, 12.5, 5, 9.5}};
                Planos.Corte elegido = null;
                for (double[] o : opciones) {
                    double l = o[0];
                    Vector3d[] ruta = {v(p.x + x0 - 6, p.y + o[1], cz + 0.5 + l * o[2]), v(p.x + x0 + 24, p.y + o[3], cz + 0.5 + l * o[4])};
                    if (Planos.libreEnViaje(j, ruta, 0)) {
                        elegido = new Planos.Corte("al espacio", ESPACIO_S, ruta, null, centro, false, 64f, 56f, (float) (-0.07 * l), 0f,
                                0.05, 0, false, false);
                        break;
                    }
                }
                yield elegido != null ? elegido : new Planos.Corte("al espacio (pegado)", ESPACIO_S,
                        new Vector3d[]{v(x0 - 8, -6, -12), v(x0 - 22, -10, -8)}, new Vector3d[]{v(x1, 4, 0), v(x1 + 30, 8, 0)},
                        null, true, 64f, 58f, -0.06f, 0f, 0.04, 0, false, false);
            }
            default -> {
                Vector3d[] nave = Nave.pose(Nave.CAM_PITCH);
                Vector3d[] ruta = {v(x1 + 40, 3, -15), v(x1 + 6, 11, -27), v(-4, 22, -20), nave[0]};
                Vector3d[] mira = {v(x1 - 14, 3, 0), v(8, 3, 0), v(10, 2, 0), nave[1]};
                boolean relevo = Nave.activo && !Cinematica.activa;
                yield new Planos.Corte("a los mandos", MANDOS_S, ruta, mira, null, true, 56f, Nave.CAM_FOV, 0.05f, 0f, 0, 0, true, relevo);
            }
        };
        if (Planos.corte(j, st, c) == 0 && n == 1) {
            LOG.log(Level.INFO, "[OffTheRails] Despegue: nadie a bordo para los planos (la secuencia sigue igual)");
        }
    }

    private static double durCarga(double dist) {
        double t = 0, x = 0;
        while (x < dist && t < 12) {
            x += vCarga(t) * 0.02;
            t += 0.02;
        }
        return Math.max(0.6, t);
    }

    private static boolean libre(Juego j, Vector3d p, Vector3d[] ruta, double dx) {
        Vector3d[] mundo = new Vector3d[ruta.length];
        for (int i = 0; i < ruta.length; i++) {
            mundo[i] = new Vector3d(ruta[i]).add(p);
        }
        return Planos.libreEnViaje(j, mundo, dx);
    }

    private static Vector3d v(double x, double y, double z) {
        return new Vector3d(x, y, z);
    }

    private static void chispas(Juego j, Vector3d p, Fases.Fase f, float dt) {
        sigTraca -= dt;
        double k = Math.max(0, Math.min(1, (tren.velocidad - 6) / (V_RAMPA - 6)));
        if (sigTraca <= 0) {
            sigTraca = 0.42 - 0.27 * k;
            Aros.a2(j, Efectos.CLACK, (float) (0.6 + 0.4 * k), (float) (0.9 + 0.35 * k));
        }
        sigFx -= dt;
        if (sigFx > 0) {
            return;
        }
        sigFx = 0.15;
        for (int l = -1; l <= 1; l += 2) {
            for (double x = f.x0 + 4; x <= f.x1 - 4; x += 14) {
                Efectos.fx(j.mundo, Efectos.P_CHISPAS, Vagones.enTren(tren, p, x, Efectos.RUEDA_Y, l * Efectos.RUEDA_Z));
            }
            Efectos.fx(j.mundo, Efectos.P_CHISPAS, Vagones.enTren(tren, p, f.x1 - 6, Efectos.RUEDA_Y, l * Efectos.RUEDA_Z), 1.3f);
            Escena.llama(j, Vagones.enTren(tren, p, f.x0 - 0.5, 0.2, l * 2.4), (float) (0.9 + 0.8 * k));
        }
        Efectos.fx(j.mundo, Efectos.P_VAPOR, Vagones.enTren(tren, p, f.x1 - 3, Efectos.RUEDA_Y + 0.6, 0), 1.4f);
    }

    private static void estallido(Juego j, Vector3d p, Fases.Fase f) {
        for (int l = -1; l <= 1; l += 2) {
            Efectos.fx(j.mundo, P_ESTALLIDO, Vagones.enTren(tren, p, f.x1 - 4, -3.5, l * 3), 1.6f);
            Efectos.fx(j.mundo, P_CHISPAZO, Vagones.enTren(tren, p, f.x1, -3, l * 5), 1.5f);
            Escena.llama(j, Vagones.enTren(tren, p, f.x0 - 0.5, 0.2, l * 2.4), 2.2f);
        }
        for (double x = f.x0 + 2; x <= f.x1; x += 6) {
            Efectos.fx(j.mundo, Efectos.P_VAPOR, Vagones.enTren(tren, p, x, -2.8, 0), 2.4f);
        }
        double b = borde(Frontera.de(j.mundo));
        if (!Double.isNaN(b)) {
            for (int l = -1; l <= 1; l++) {
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(b - 1, j.via.fy + RAMPA_ALTO - 3, j.via.cz + 0.5 + l * 4), 2f);
            }
        }
        Escena.suena(j, "Borde", 1f, 1f);
        Escena.temblar(j, "Impact_Strong");
        Ambiente.adelanto = Math.min(Tramos.TRAMOS.length - 1, Tramos.SIERRAS + 1);
        Ambiente.actualizar(j.mundo, p.x);
    }

    private static void estrella(Juego j, Vector3d p, Fases.Fase f, boolean cerca) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double x = cerca ? p.x + f.x0 + r.nextDouble() * (f.x1 - f.x0 + 40) : p.x + f.x1 + 15 + r.nextDouble() * 70;
        double y = p.y - 10 + r.nextDouble() * 30, z = p.z + (r.nextDouble() * 2 - 1) * (cerca ? 16 : 22);
        Efectos.fx(j.mundo, P_ESTRELLA, new Vector3d(x, y, z), cerca ? 1.6f : 1f);
    }

    private static void abordo(Juego j, Vector3d p, Store<EntityStore> st) {
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Vector3d q = sitio(pr, st);
            if (q != null && tren.encima(p, q)) {
                ABORDO.put(pr.getUuid(), Vagones.aLocal(tren, p, q));
            }
        }
    }

    private static void red(Juego j, Vector3d p, Store<EntityStore> st, Fases.Fase f) {
        if (ABORDO.isEmpty()) {
            return;
        }
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Vector3d rel = ABORDO.get(pr.getUuid());
            Vector3d q = rel == null || Nave.pilotando(pr.getUuid()) ? null : sitio(pr, st);
            if (q == null) {
                continue;
            }
            Vector3d l = Vagones.aLocal(tren, p, q);
            double rx = l.x, ry = l.y, rz = l.z;
            boolean dentroX = rx > f.x0 - 2 && rx < f.x1 + 3;
            boolean cayendo = ry < -1.2 && Math.abs(rz) < 5.5 && dentroX;
            boolean lejos = !(rx > f.x0 - 5 && rx < f.x1 + 6 && Math.abs(rz) < 8 && ry > -8 && ry < 22);
            Double ultimo = RESCATE.get(pr.getUuid());
            if ((cayendo || lejos) && (ultimo == null || reloj - ultimo > 1.5)) {
                RESCATE.put(pr.getUuid(), reloj);
                rescatados++;
                Partida.P.llevarAlTren(pr, new Vector3d(rel.x, Math.max(0.2, rel.y + 0.3), rel.z));
            }
        }
    }

    private static Vector3d sitio(PlayerRef pr, Store<EntityStore> st) {
        Ref<EntityStore> ref = pr.getReference();
        TransformComponent tc = ref == null || !ref.isValid() || ref.getStore() != st ? null : st.getComponent(ref, TransformComponent.getComponentType());
        return tc == null || st.getComponent(ref, DeathComponent.getComponentType()) != null ? null : tc.getPosition();
    }

    static String resumen() {
        return "launches=" + hechos + " cuts=" + cortes + " rescues=" + rescatados + (paso != null ? " RUNNING (" + paso + ", cut " + corte + ")" : "")
                + " · test world=" + (marca > 0 ? "yes (stage " + marca + ")" : "no");
    }
}
