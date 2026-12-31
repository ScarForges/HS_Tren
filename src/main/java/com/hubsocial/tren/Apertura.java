package com.hubsocial.tren;

import com.hubsocial.tren.gancho.ModuloGancho;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;
import com.hypixel.hytale.math.vector.Rotation3f;

final class Apertura {
    static final boolean ACTIVA = !"false".equals(System.getProperty("hs.tren.apertura"));
    static final double ESPERA_MAX = 8;
    static final double MULT = 1.4, PUENTE_X0 = 34, PUENTE_X1 = 106, ROBO_X = 172;
    static final double RECUERDA_S = 7, REGALO_S = 15, ASALTO_S = 4;
    private static final Vector3d CUBIERTA = new Vector3d(0, 0.1, 0), FUERA = new Vector3d(3.5, 2.6, -9);
    static final String ITEM = "Ingredient_Fibre";
    static final int CUANTOS = 4;
    private static final float ESCALA = 2.6f;
    private static final double CUELGA = 2.5, AGARRA = 2.0, SUELTA = 5.6, LISTA = 8.6, SE_VA = 9.4;
    private static final double[][] VUELO = {{0, -60, 26, -34}, {1.35, -17, 8.5, -9}, {AGARRA, 0, 3.3, 0}, {2.5, 7, 4, -0.5}, {3.6, 26, 12, -4},
            {4.6, 35, 15.5, -3}, {SUELTA, 33, 14.5, -13}, {7, 58, 27, -32}, {SE_VA, 150, 62, -70}};

    private enum Paso { NADA, PUENTE, ROBO, CAJA, FIN }

    private final Juego j;
    private Paso paso = Paso.NADA;
    private double esperaT, robo, cajaT, faroT;
    private int golpe;
    private int[] puente;
    private boolean avisoPuente, recordado;
    private volatile boolean cliente;
    private Entidades.Ent villano;
    private Object caja;
    private final Vector3d posV = new Vector3d(), posC = new Vector3d(CUBIERTA);

    Apertura(Juego j) {
        this.j = j;
    }

    boolean toca() {
        return ACTIVA && j.tramo == 0 && !j.pruebaDespegue && !Cinematica.activa && Partida.P.inicioMarcha == 0;
    }

    boolean activa() {
        return paso != Paso.NADA && paso != Paso.FIN;
    }

    void clienteListo() {
        cliente = true;
    }

    boolean lista(float dt, boolean pasajero) {
        if (caja == null && j.ultimaPos != null) {
            caja = ModuloGancho.cajaDelTren(j.mundo, ITEM, CUANTOS, enTren(j.ultimaPos, CUBIERTA));
        }
        if (!pasajero) {
            return false;
        }
        esperaT += dt;
        return cliente || esperaT > ESPERA_MAX;
    }

    void empezar() {
        paso = Paso.PUENTE;
    }

    double mult(double m) {
        return activa() ? Math.max(MULT, m) : m;
    }

    void paso(Vector3d p, float dt, Store<EntityStore> st) {
        if (!activa() || st.isProcessing()) {
            return;
        }
        switch (paso) {
            case PUENTE -> {
                if (puente == null && p.x > 14) {
                    puente = j.via.puenteDesde(18);
                    if (puente == null || puente[0] > PUENTE_X1) {
                        puente = new int[]{(int) PUENTE_X0, (int) PUENTE_X1};
                    }
                }
                if (puente == null) {
                    return;
                }
                j.momentos.derrumbeSalida(p, j.tren.velocidad, dt, puente[0], puente[1], st);
                if (!avisoPuente && p.x > puente[0] + 14) {
                    avisoPuente = true;
                    j.titularTodos(T.r("hstren.ap.puente"), T.r("hstren.ap.puente.sub"));
                    Cubi.comentar(j.mundo, "apPuente", T.r("hstren.ap.cubi.puente"), "Ups", true);
                    Efectos.silbato(j.tren, j.mundo);
                }
                if (p.x > ROBO_X && !j.tren.salto.activo()) {
                    paso = Paso.ROBO;
                    robo = 0;
                    posV.set(en(0));
                    Model m = Entidades.modelo(Jefe.MODELO, ESCALA);
                    villano = m == null ? null : Entidades.crear(st, m, enTren(p, posV), (float) (-Math.PI / 2), 1f, false, "Fly");
                    Aros.a2(j, Jefe.S_CUERNO, 1f, 1f);
                }
            }
            case ROBO -> robar(p, st);
            case CAJA -> {
                cajaT += dt;
                if ((faroT -= dt) <= 0) {
                    faroT = 1;
                    Faro.apuntar(j, enTren(p, posC), true);
                    Faro.segundo(j, st);
                }
                if (caja == null || ModuloGancho.cajaCogida(caja)) {
                    acabar();
                } else if (cajaT > REGALO_S) {
                    ModuloGancho.cajaFuera(j.mundo, caja);
                    j.momentos.darEncargo(p, st, CUANTOS);
                    Efectos.botin(j.tren, j.mundo);
                    Cubi.comentar(j.mundo, "apCubi", T.r("hstren.ap.cubi.toma"), "GiroEntero", true);
                    acabar();
                } else if (!recordado && cajaT > RECUERDA_S) {
                    recordado = true;
                    j.titularTodos(T.r("hstren.ap.caja"), T.r("hstren.ap.caja.sub"));
                }
            }
            default -> {
            }
        }
    }

    private void robar(Vector3d p, Store<EntityStore> st) {
        if (golpe == 0 && robo >= AGARRA - 0.1) {
            golpe++;
            Aros.a2(j, Jefe.S_EMBISTE, 1f, 1f);
            for (int i = -4; i <= 4; i += 2) {
                Efectos.fx(j.mundo, Efectos.P_CHISPAS, Vagones.enTren(j.tren, p, i, 0.4, i % 4 == 0 ? 1.5 : -1.5), 1.6f);
            }
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, enTren(p, CUBIERTA), 1.4f);
            j.titularTodos(T.r("hstren.ap.robo"), T.r("hstren.ap.robo.sub"));
        } else if (golpe == 1 && robo >= 3.7) {
            golpe++;
            Aros.a2(j, Jefe.S_RISA, 1f, 0.8f);
        } else if (golpe == 2 && robo >= SUELTA) {
            golpe++;
            ModuloGancho.cajaTela(j.mundo, caja);
            Efectos.fx(j.mundo, "Explosion_Small", enTren(p, posV), 1.4f);
            Aros.a2(j, Jefe.S_AVERIA, 0.9f, 1f);
            Cubi.comentar(j.mundo, "apSuelta", T.r("hstren.ap.cubi.suelta"), "Saltito", true);
        } else if (golpe == 3 && robo >= LISTA) {
            golpe++;
            ModuloGancho.cajaLibre(caja);
            j.titularTodos(T.r("hstren.ap.caja"), T.r("hstren.ap.caja.sub"));
        } else if (golpe == 4 && robo >= SE_VA) {
            Entidades.quitar(villano);
            villano = null;
            paso = Paso.CAJA;
        }
    }

    private void acabar() {
        paso = Paso.FIN;
        caja = null;
        Faro.apuntar(j, null, false);
        Tutorial.alEvento(j.mundo, "botin");
        j.encolarEncargo(Tramos.TRAMOS[0]);
        j.momentos.forzar(Momentos.Tipo.PRADERA);
        j.asaltos.primero(ASALTO_S);
    }

    void limpiar() {
        Entidades.quitar(villano);
        villano = null;
        if (caja != null) {
            ModuloGancho.cajaFuera(j.mundo, caja);
            caja = null;
        }
        paso = Paso.FIN;
    }

    void arrastrarTick(Store<EntityStore> st, Vector3d piv, float dt) {
        if (caja == null && villano == null) {
            return;
        }
        double balanceo = 0;
        if (paso == Paso.ROBO || paso == Paso.CAJA) {
            robo += dt;
            Vector3d v = en(Math.min(robo, SE_VA)), d = new Vector3d(v).sub(posV);
            posV.set(v);
            if (villano != null && dt > 0) {
                double vx = d.x / dt + j.tren.velocidad, vz = d.z / dt;
                Entidades.colocar(st, villano, enTren(piv, posV), new Rotation3f(-0.25f, (float) Math.atan2(-vx, -vz), 0f));
            }
            if (robo >= AGARRA && robo < SUELTA) {
                posC.lerp(new Vector3d(posV).sub(0, CUELGA, 0), Math.min(1, (robo - AGARRA) / 0.3));
                balanceo = 0.25 * Math.sin(robo * 7);
            } else if (robo >= SUELTA) {
                double k = Math.min(1, (robo - SUELTA) / (LISTA - SUELTA)), s = k * k * (3 - 2 * k);
                posC.set(en(SUELTA)).sub(0, CUELGA, 0).lerp(FUERA, s);
                posC.y += 0.35 * Math.sin(robo * 1.7) * s;
                balanceo = 0.14 * Math.sin(robo * 2.1);
            }
        }
        if (caja != null) {
            ModuloGancho.cajaEn(st, caja, enTren(piv, posC), balanceo);
        }
    }

    private Vector3d enTren(Vector3d piv, Vector3d rel) {
        return Math.abs(rel.x) < 6 && Math.abs(rel.z) < 5 ? Vagones.enTren(j.tren, piv, rel.x, rel.y, rel.z)
                : new Vector3d(piv).add(rel);
    }

    private static Vector3d en(double s) {
        int i = 0;
        while (i < VUELO.length - 2 && s > VUELO[i + 1][0]) {
            i++;
        }
        double[] a = VUELO[i], b = VUELO[i + 1];
        double h = b[0] - a[0], u = Math.max(0, Math.min(1, (s - a[0]) / h)), u2 = u * u, u3 = u2 * u;
        double[] r = new double[4];
        for (int c = 1; c < 4; c++) {
            r[c] = (2 * u3 - 3 * u2 + 1) * a[c] + (u3 - 2 * u2 + u) * h * pendiente(i, c) + (3 * u2 - 2 * u3) * b[c] + (u3 - u2) * h * pendiente(i + 1, c);
        }
        return new Vector3d(r[1], r[2], r[3]);
    }

    private static double pendiente(int i, int c) {
        double[] a = VUELO[Math.max(0, i - 1)], b = VUELO[Math.min(VUELO.length - 1, i + 1)];
        return (b[c] - a[c]) / (b[0] - a[0]);
    }
}
