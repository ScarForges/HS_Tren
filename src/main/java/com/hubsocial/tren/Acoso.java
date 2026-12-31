package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Acoso {
    private static final Registro LOG = Registro.R;
    static volatile boolean activo = true;

    static final String CAMEO = Jefe.MODELO, ANIM_CAMEO = "Fly";
    static final float ESC_CAMEO = 3.2f;
    static final double MEGA_X = 70, MEGA_Y = 5, VIENE_X = -25, VIENE_Y = 14, VIENE_Z = 42;
    static final double LLEGA_S = 2.4, HUYE_S = 2.8;
    static final int AGUANTA = 20, AGUANTA_MAS = 10, DEVUELTO_VALE = 5;

    static final String M_ROJO = "HS_Tren_Acoso_Marco_Rojo", M_HUECO = "HS_Tren_Acoso_Marco_Hueco", COHETE = Tiros.M_COHETE;
    static final float ESC_MARCO = 24.6f, ESC_COHETE_ANDANADA = 5f;
    static final double LADO = 13, ANDANADA_T = 2.2, ANDANADA_DANO = 20, CENTRO_Y = 2.5;

    static final double FIJA_S = 1.3, COHETE_VEL = 26, COHETE_GIRO = 0.95, ESPOLETA = 3.2, COHETE_DANO = 24, COHETE_VIDA = 7;
    static final float ESC_COHETE = 5.5f;
    static final double VUELVE_S = 0.9, DEVUELTO_CURA = 8;
    static final double HUECO_BOOST = 3;

    static final String M_RAYO = "HS_Tren_Acoso_Rayo", M_AVISO = "HS_Tren_Acoso_Rayo_Aviso";
    static final float ESC_RAYO = 30f;
    static final int TRAMOS = 7;
    static final double RAYO_Z0 = 48, RAYO_Z1 = -54, RAYO_AVISO = 1.9, RAYO_T = 2.8, RAYO_DURA = 6, RAYO_MEDIO = 1.2, RAYO_DANO = 22;
    static final double TREN_ABAJO = 1.5, TREN_ARRIBA = 6;
    static final double LIBRA = 11;

    static final String P_EXPLOTA = "Explosion_Medium", P_CHISPA = "Explosion_Small", P_FUEGO = "Impact_Fire",
            P_CARGA = "Gobliterator_State_Charging";
    static final String S_PRE = "SFX_Gobliterator_Rocket_Barrage_Pre", S_FUEGO = "SFX_Gobliterator_Rocket_Barrage_Fire",
            S_EXPLOTA = "SFX_Gobliterator_Rocket_Barrage_Explosion", S_CARGA = "SFX_Ability_Charged_Shot_Charge",
            S_LANZA = "SFX_Ability_Charged_Shot_Launch", S_RAYO = Escena.CINE + "Rayo";

    enum Tipo { ANDANADA, COHETE, RAYO }

    private static Ataque ataque;
    private static volatile Tipo forzado;
    private static double reloj, bamboleo, tFase, humo;
    private static Entidades.Ent cameo;
    private static int fase, vistos, dados, lado = 1;
    private static boolean tocado, prestado, avisoFallo;
    private static boolean roto;
    private static Vector3d pos, salida;
    private static final java.util.ArrayDeque<Tipo> COLA = new java.util.ArrayDeque<>();
    static volatile int andanadas, cohetes, rayos, impactos, esquivados;

    private Acoso() {
    }

    static void paso(Juego j, float dt) {
        try {
            Vector3d piv = j.ultimaPos;
            boolean en = activo && piv != null && !j.retirado && Nave.modo(j) && j.estado == Juego.Estado.MARCHA && Tramos.zona(j.tramo) == 3;
            if (!en) {
                quitarTodo();
                return;
            }
            Store<EntityStore> st = j.mundo.getEntityStore().getStore();
            if (st.isProcessing() || dt <= 0 || dt > 1) {
                return;
            }
            reloj += dt;
            Tipo f = forzado;
            if (f != null) {
                forzado = null;
                boolean faltaba = fase != 1;
                llega();
                prestado = faltaba;
                COLA.add(f);
            }
            if (fase != 0) {
                mega(j, st, piv, dt);
            }
            if (ataque != null) {
                boolean fin;
                try {
                    fin = ataque.paso(j, st, piv, dt);
                } catch (Throwable fallo) {
                    fin = true;
                    aviso(fallo);
                }
                if (fin) {
                    if (ataque != null) {
                        ataque.quitar();
                        ataque = null;
                    }
                    vistos++;
                    if (prestado && COLA.isEmpty()) {
                        seVa(j);
                    }
                }
                return;
            }
            if (fase != 1 || COLA.isEmpty() || j.vidaTren.respiro()) {
                return;
            }
            Tipo t = COLA.poll();
            ataque = switch (t) {
                case ANDANADA -> new Andanada(j, st, piv);
                case COHETE -> new Cohete(j, piv);
                case RAYO -> new Rayo(j, st, piv);
            };
        } catch (Throwable fallo) {
            aviso(fallo);
        }
    }

    static void llega() {
        if (!activo || fase == 1) {
            return;
        }
        if (fase == 2) {
            fuera();
        }
        fase = 1;
        tFase = 0;
        dados = 0;
        vistos = 0;
        tocado = false;
        roto = false;
        pos = null;
        lado = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
    }

    static void ataca(Tipo t) {
        if (fase == 1) {
            COLA.add(t);
        }
    }

    static void seVa(Juego j) {
        if (fase == 1) {
            irse(j, false);
        }
    }

    static boolean huyoTocado() {
        return roto;
    }

    static void impacto(Juego j) {
        danar(j, 1);
    }

    private static void danar(Juego j, int n) {
        if (fase != 1 || pos == null) {
            return;
        }
        dados += n;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vector3d c = new Vector3d(pos).add(r.nextDouble(-3, 3), 2.4 * ESC_CAMEO + r.nextDouble(-3, 3), r.nextDouble(-3, 3));
        Efectos.fx(j.mundo, P_FUEGO, c, 1.6f);
        Efectos.fx(j.mundo, P_CHISPA, c, 0.7f);
        if (dados >= aguanta(j) && vistos > 0) {
            irse(j, true);
        }
    }

    private static int aguanta(Juego j) {
        return AGUANTA + AGUANTA_MAS * Math.max(0, j.mundo.getPlayerRefs().size() - 1);
    }

    private static void irse(Juego j, boolean roto) {
        fase = 2;
        tFase = 0;
        tocado = roto;
        Acoso.roto = roto;
        salida = pos;
        prestado = false;
        COLA.clear();
        GlobosGoblin.mega = null;
        if (!roto) {
            Aros.a2(j, Jefe.S_BURLA, 1f, 0.8f);
            return;
        }
        if (ataque != null) {
            ataque.deshacer(j);
            ataque = null;
        }
        if (pos != null) {
            Vector3d c = new Vector3d(pos).add(0, 2.4 * ESC_CAMEO, 0);
            Efectos.fx(j.mundo, P_EXPLOTA, c, 3.4f);
            Efectos.fx(j.mundo, Jefe.P_AVERIA, c, 2f);
        }
        Aros.a2(j, Jefe.S_AVERIA, 1f, 0.95f);
        j.vidaTren.curar(DEVUELTO_CURA);
        Aros.rastro();
    }

    private static void mega(Juego j, Store<EntityStore> st, Vector3d piv, float dt) {
        bamboleo += dt;
        tFase += dt;
        double morro = morroX(piv), by = j.tren.baseY, bz = j.tren.baseZ;
        float giro = (float) (Math.PI / 2);
        if (fase == 1) {
            double u = Math.min(1, tFase / LLEGA_S), k = u * u * (3 - 2 * u), v = Math.max(0, Math.min(1, (u - 0.6) / 0.4));
            pos = new Vector3d(morro + VIENE_X + (MEGA_X - VIENE_X) * k, by + VIENE_Y + (MEGA_Y - VIENE_Y) * k + Math.sin(bamboleo * 1.3) * 1.5 * k,
                    bz + lado * VIENE_Z * (1 - k * k) + Math.sin(bamboleo * 0.6) * 5 * k);
            giro = (float) (-Math.PI / 2 + Math.PI * v * v * (3 - 2 * v));
        } else {
            double u = Math.min(1, tFase / HUYE_S), k = u * u;
            Vector3d de = salida == null ? new Vector3d(morro + MEGA_X, by + MEGA_Y, bz) : salida;
            pos = new Vector3d(morro + MEGA_X + 110 * k, de.y + 30 * k, de.z + (tocado ? Math.sin(tFase * 7) * 3 : 0));
            giro = (float) (Math.PI / 2 - Math.PI * Math.min(1, u * 3));
            if (u >= 1) {
                Efectos.fx(j.mundo, Aros.P_DESTELLO, new Vector3d(pos).add(0, 2.4 * ESC_CAMEO, 0), 5f);
                fuera();
                return;
            }
        }
        if (cameo == null || !cameo.viva()) {
            Model m = Entidades.modelo(CAMEO, ESC_CAMEO);
            if (m == null) {
                Entidades.aviso1("acoso-cameo", "Acoso: falta el modelo " + CAMEO + " (ataca sin verse)");
                return;
            }
            boolean nuevo = cameo == null;
            cameo = Entidades.crear(st, m, pos, giro, 1f, false, ANIM_CAMEO);
            if (cameo != null && nuevo && fase == 1) {
                Aros.a2(j, Jefe.S_RISA, 1f, 0.8f);
                j.titularTodosPeq(T.r("hstren.acoso.llega"), T.r("hstren.acoso.llega.sub"));
                Cubi.comentar(j.mundo, "acoso", T.r("hstren.cubi.acoso"), "Ups", true);
            }
            return;
        }
        Entidades.colocar(st, cameo, pos, giro);
        if (fase == 1 && tFase > LLEGA_S * 0.8) {
            GlobosGoblin.Globo g = GlobosGoblin.mega;
            if (g == null) {
                g = new GlobosGoblin.Globo();
                g.centroY = 2.4 * ESC_CAMEO;
                GlobosGoblin.mega = g;
            }
            g.globo = cameo;
            g.pos = pos;
        }
        humo -= dt;
        if (humo <= 0 && (tocado || fase == 1 && dados * 2 >= aguanta(j))) {
            humo = tocado ? 0.07 : 0.2;
            Efectos.fx(j.mundo, GlobosGoblin.P_HUMO, new Vector3d(pos).add(0, 3 * ESC_CAMEO, 0), tocado ? 3f : 2f);
            if (tocado) {
                Efectos.fx(j.mundo, P_FUEGO, new Vector3d(pos).add(0, 2.4 * ESC_CAMEO, 0), 2f);
            }
        }
    }

    private static Vector3d cameoPos(Juego j, Vector3d piv) {
        return pos != null ? new Vector3d(pos) : new Vector3d(morroX(piv) + MEGA_X, j.tren.baseY + MEGA_Y, j.tren.baseZ);
    }

    private static void fuera() {
        fase = 0;
        tocado = false;
        prestado = false;
        GlobosGoblin.mega = null;
        Entidades.quitar(cameo);
        cameo = null;
        pos = null;
    }

    private static Vector3d boca(Juego j, Vector3d piv) {
        return cameoPos(j, piv).add(-0.8 * ESC_CAMEO, 3.6 * ESC_CAMEO, 0);
    }

    private static Vector3d eje(Vector3d piv, double gx) {
        return Serpiente.girar(gx, new Vector3d(piv.x + gx - Diseno.PIVOTE_X, piv.y + CENTRO_Y + Serpiente.dy(gx), piv.z + Serpiente.dz(gx)), piv);
    }

    static double morroX(Vector3d piv) {
        return eje(piv, Diseno.x1()).x + 1.5;
    }

    static Vector3d cabeza(Vector3d piv) {
        return eje(piv, Diseno.x1() - 3.5);
    }

    static List<Vector3d> cuerpo(Vector3d piv, double desdeGx) {
        List<Vector3d> l = new ArrayList<>();
        for (double gx = Math.max(Diseno.x0(), desdeGx); gx <= Diseno.x1(); gx += 2) {
            l.add(Serpiente.girar(gx, new Vector3d(piv.x + gx - Diseno.PIVOTE_X, piv.y + Serpiente.dy(gx), piv.z + Serpiente.dz(gx)), piv));
        }
        return l;
    }

    private static double velocidad(Juego j) {
        return Math.max(6, j.tren.velocidad * Nave.multAvance());
    }

    private static void golpe(Juego j, double dano, Vector3d donde) {
        if (j.vidaTren.esquivando()) {
            esquivados++;
            j.titularTodosPeq(T.r("hstren.acoso.esquivado"), "");
            return;
        }
        impactos++;
        if (donde != null) {
            Efectos.fx(j.mundo, P_EXPLOTA, donde, 1.6f);
        }
        j.vidaTren.golpeTren(dano);
    }

    private static Rotation3f giro(Vector3d v) {
        double l = Math.max(1e-6, v.length());
        return new Rotation3f((float) Math.asin(v.y / l), (float) Math.atan2(-v.x, -v.z), 0f);
    }

    private abstract static class Ataque {
        abstract boolean paso(Juego j, Store<EntityStore> st, Vector3d piv, float dt);

        abstract void quitar();

        void deshacer(Juego j) {
            quitar();
        }
    }

    private static final class Andanada extends Ataque {
        final double xp, ry, rz, distancia;
        final int hy, hz;
        final Entidades.Ent[] marcos = new Entidades.Ent[9];
        final Entidades.Ent[] misiles = new Entidades.Ent[9];
        final Vector3d[] origen = new Vector3d[9];
        boolean cruzado;
        double fin;

        Andanada(Juego j, Store<EntityStore> st, Vector3d piv) {
            andanadas++;
            Tren t = j.tren;
            double morro = morroX(piv);
            xp = morro + velocidad(j) * ANDANADA_T;
            distancia = xp - morro;
            Vector3d c0 = cabeza(piv);
            ry = Math.max(Nave.Y_MIN, Math.min(Nave.Y_MAX, c0.y - t.baseY - CENTRO_Y)) + CENTRO_Y;
            rz = Math.max(-Nave.Z_MAX, Math.min(Nave.Z_MAX, c0.z - t.baseZ));
            List<int[]> ok = new ArrayList<>();
            for (int iy = -1; iy <= 1; iy++) {
                for (int iz = -1; iz <= 1; iz++) {
                    if ((iy != 0 || iz != 0) && Math.abs(rz + iz * LADO) <= Nave.Z_MAX + 2 && ry - CENTRO_Y + iy * LADO >= Nave.Y_MIN - 1
                            && ry - CENTRO_Y + iy * LADO <= Nave.Y_MAX + 1) {
                        ok.add(new int[]{iy, iz});
                        if (iy == 0 || iz == 0) {
                            ok.add(new int[]{iy, iz});
                        }
                    }
                }
            }
            int[] h = ok.isEmpty() ? new int[]{0, 0} : ok.get(ThreadLocalRandom.current().nextInt(ok.size()));
            hy = h[0];
            hz = h[1];
            Model rojo = Entidades.modelo(M_ROJO, 1f), hueco = Entidades.modelo(M_HUECO, 1f), cohete = Entidades.modelo(COHETE, ESC_COHETE_ANDANADA);
            Vector3d b = boca(j, piv);
            for (int i = 0; i < 9; i++) {
                int iy = i / 3 - 1, iz = i % 3 - 1;
                boolean esHueco = iy == hy && iz == hz;
                marcos[i] = Entidades.crear(st, esHueco ? hueco : rojo, celda(t, iy, iz), 0f, ESC_MARCO, false, null);
                if (!esHueco && cohete != null) {
                    origen[i] = new Vector3d(b).add(0, iy * 1.5, iz * 1.5);
                    misiles[i] = Entidades.crear(st, cohete, origen[i], 0f, 1f, false, "Idle");
                }
            }
            Aros.a2(j, S_PRE, 1f, 1f);
            j.titularTodosPeq(T.r("hstren.acoso.andanada"), T.r("hstren.acoso.andanada.sub"));
        }

        Vector3d celda(Tren t, int iy, int iz) {
            return new Vector3d(xp, t.baseY + ry + iy * LADO, t.baseZ + rz + iz * LADO);
        }

        @Override
        boolean paso(Juego j, Store<EntityStore> st, Vector3d piv, float dt) {
            Tren t = j.tren;
            double morro = morroX(piv);
            for (int i = 0; i < 9; i++) {
                Entidades.colocar(st, marcos[i], celda(t, i / 3 - 1, i % 3 - 1), 0f);
            }
            if (cruzado) {
                return reloj >= fin;
            }
            double k = Math.max(0, Math.min(1, 1 - (xp - morro) / Math.max(1, distancia)));
            for (int i = 0; i < 9; i++) {
                if (misiles[i] == null || origen[i] == null) {
                    continue;
                }
                Vector3d a = origen[i], c = celda(t, i / 3 - 1, i % 3 - 1);
                double e = k * k * (3 - 2 * k);
                Vector3d p = new Vector3d(a.x + (c.x - a.x) * e, a.y + (c.y - a.y) * e + 6 * Math.sin(Math.PI * e), a.z + (c.z - a.z) * e);
                Entidades.colocar(st, misiles[i], p, giro(new Vector3d(c.x - a.x, c.y - a.y + 6 * Math.PI * Math.cos(Math.PI * e), c.z - a.z)));
            }
            if (k > 0.35 && k - dt / Math.max(0.3, ANDANADA_T) <= 0.35) {
                Aros.a2(j, S_FUEGO, 1f, 1f);
            }
            if (morro < xp) {
                return false;
            }
            cruzado = true;
            fin = reloj + 1.2;
            for (int i = 0; i < 9; i++) {
                Entidades.quitar(misiles[i]);
                misiles[i] = null;
                if (i / 3 - 1 != hy || i % 3 - 1 != hz) {
                    Efectos.fx(j.mundo, P_EXPLOTA, celda(t, i / 3 - 1, i % 3 - 1), 2.2f);
                }
            }
            Aros.a2(j, S_EXPLOTA, 1f, 0.9f);
            Vector3d c = cabeza(piv), g = celda(t, hy, hz);
            double dy = c.y - g.y, dz = c.z - g.z;
            boolean enHueco = Math.abs(dy) <= LADO / 2 + 0.5 && Math.abs(dz) <= LADO / 2 + 0.5;
            double fy = (c.y - (t.baseY + ry)) / LADO, fz = (c.z - (t.baseZ + rz)) / LADO;
            boolean fuera = Math.abs(fy) > 1.6 || Math.abs(fz) > 1.6;
            if (!enHueco && !fuera) {
                golpe(j, ANDANADA_DANO, c);
            } else if (enHueco) {
                Nave.recargarBoost(HUECO_BOOST);
                Efectos.fx(j.mundo, Aros.P_ARO_ORO, g, 1.6f);
                Aros.a2(j, Aros.S_ORO, 1f, 1f);
            }
            return false;
        }

        @Override
        void quitar() {
            for (int i = 0; i < 9; i++) {
                Entidades.quitar(marcos[i]);
                Entidades.quitar(misiles[i]);
            }
        }
    }

    private static final class Cohete extends Ataque {
        final double inicio;
        Entidades.Ent misil;
        Vector3d pos, vel, desde;
        double vivo, linea, vuelta;
        boolean lanzado, pasado;

        Cohete(Juego j, Vector3d piv) {
            cohetes++;
            inicio = reloj;
            Aros.a2(j, S_CARGA, 1f, 0.8f);
            j.titularTodosPeq(T.r("hstren.acoso.cohete"), T.r("hstren.acoso.cohete.sub"));
        }

        @Override
        boolean paso(Juego j, Store<EntityStore> st, Vector3d piv, float dt) {
            Vector3d b = boca(j, piv), c = cabeza(piv);
            if (!lanzado) {
                linea -= dt;
                if (linea <= 0) {
                    linea = 0.12;
                    for (int i = 1; i <= 8; i++) {
                        double k = i / 9.0;
                        Efectos.fx(j.mundo, P_FUEGO, new Vector3d(b.x + (c.x - b.x) * k, b.y + (c.y - b.y) * k, b.z + (c.z - b.z) * k), 0.6f);
                    }
                }
                if (reloj - inicio < FIJA_S) {
                    return false;
                }
                lanzado = true;
                pos = new Vector3d(b);
                vel = new Vector3d(c).sub(b).normalize().mul(COHETE_VEL);
                misil = Entidades.crear(st, Entidades.modelo(COHETE, ESC_COHETE), pos, yaw(vel), 1f, false, "Idle");
                Efectos.fx(j.mundo, P_CHISPA, b, 1.4f);
                Aros.a2(j, S_LANZA, 1f, 0.9f);
                return false;
            }
            if (desde != null) {
                vuelta += dt;
                double u = Math.min(1, vuelta / VUELVE_S), e = u * u;
                Vector3d q = cameoPos(j, piv).add(0, 2.4 * ESC_CAMEO, 0), antes = new Vector3d(pos);
                pos = new Vector3d(desde).lerp(q, e).add(0, 9 * Math.sin(Math.PI * e), 0);
                Entidades.colocar(st, misil, pos, giro(new Vector3d(pos).sub(antes)));
                if (u < 1) {
                    return false;
                }
                Efectos.fx(j.mundo, P_EXPLOTA, q, 3f);
                Aros.derriboGlobo(j, q);
                j.vidaTren.curar(DEVUELTO_CURA);
                danar(j, DEVUELTO_VALE);
                return true;
            }
            vivo += dt;
            if (!pasado) {
                Vector3d quiere = new Vector3d(c).sub(pos);
                if (quiere.lengthSquared() > 1e-6) {
                    Vector3d d = new Vector3d(vel).normalize(), q = quiere.normalize();
                    double ang = Math.acos(Math.max(-1, Math.min(1, d.dot(q)))), max = COHETE_GIRO * dt;
                    if (ang > 1e-4) {
                        double f = Math.min(1, max / ang);
                        Vector3d n = new Vector3d(d).mul(1 - f).add(new Vector3d(q).mul(f));
                        if (n.lengthSquared() > 1e-8) {
                            vel = n.normalize().mul(COHETE_VEL);
                        }
                    }
                }
                if (pos.x < morroX(piv) - 2) {
                    pasado = true;
                    vivo = Math.max(vivo, COHETE_VIDA - 0.8);
                }
            }
            pos.add(new Vector3d(vel).mul(dt));
            Entidades.colocar(st, misil, pos, giro(vel));
            if (!pasado) {
                for (Vector3d p : cuerpo(piv, Diseno.x1() - 16)) {
                    double dx = pos.x - p.x, dz = pos.z - p.z, dy = pos.y - (p.y + CENTRO_Y);
                    if (dx * dx + dy * dy + dz * dz < ESPOLETA * ESPOLETA) {
                        if (Nave.enTonel()) {
                            esquivados++;
                            desde = new Vector3d(pos);
                            Aros.a2(j, S_LANZA, 1f, 1.15f);
                            j.titularTodosPeq(T.r("hstren.acoso.devuelto"), T.r("hstren.acoso.devuelto.sub"));
                            return false;
                        }
                        if (j.vidaTren.esquivando()) {
                            Aros.a2(j, S_EXPLOTA, 0.8f, 1f);
                        }
                        golpe(j, COHETE_DANO, new Vector3d(pos));
                        return true;
                    }
                }
            }
            if (vivo >= COHETE_VIDA) {
                Efectos.fx(j.mundo, P_EXPLOTA, new Vector3d(pos), 1.4f);
                return true;
            }
            return false;
        }

        static float yaw(Vector3d v) {
            return (float) Math.atan2(-v.x, -v.z);
        }

        @Override
        void quitar() {
            Entidades.quitar(misil);
            misil = null;
        }
    }

    private static final class Rayo extends Ataque {
        final double inicio, xr, ryb;
        final Entidades.Ent[] aviso = new Entidades.Ent[TRAMOS], rayo = new Entidades.Ent[TRAMOS];
        boolean encendido, golpeado;
        double carga, chispa, tocaSig;

        Rayo(Juego j, Store<EntityStore> st, Vector3d piv) {
            rayos++;
            inicio = reloj;
            xr = morroX(piv) + velocidad(j) * RAYO_T;
            Vector3d c = cabeza(piv);
            ryb = c.y - j.tren.baseY;
            double y = ryb - CENTRO_Y;
            Aros.guia(xr, Math.max(-Nave.Z_MAX + 6, Math.min(Nave.Z_MAX - 6, c.z - j.tren.baseZ)), y + LIBRA <= Nave.Y_MAX - 3 ? y + LIBRA : y - LIBRA);
            Model m = Entidades.modelo(M_AVISO, 1f);
            for (int i = 0; i < TRAMOS; i++) {
                aviso[i] = Entidades.crear(st, m, tramo(j.tren, i), 0f, ESC_RAYO, false, null);
            }
            Aros.a2(j, S_CARGA, 1f, 0.6f);
            j.titularTodosPeq(T.r("hstren.acoso.rayo"), T.r("hstren.acoso.rayo.sub"));
        }

        Vector3d tramo(Tren t, int i) {
            double z = RAYO_Z0 + (RAYO_Z1 - RAYO_Z0) * (i + 0.5) / TRAMOS;
            return new Vector3d(xr, t.baseY + ryb, t.baseZ + z);
        }

        @Override
        boolean paso(Juego j, Store<EntityStore> st, Vector3d piv, float dt) {
            Tren t = j.tren;
            double edad = reloj - inicio;
            for (int i = 0; i < TRAMOS; i++) {
                Entidades.colocar(st, encendido ? rayo[i] : aviso[i], tramo(t, i), 0f);
            }
            if (!encendido) {
                carga -= dt;
                if (carga <= 0) {
                    carga = 0.25;
                    Efectos.fx(j.mundo, P_CARGA, boca(j, piv), 1.2f);
                }
                if (edad < RAYO_AVISO) {
                    return false;
                }
                encendido = true;
                Model m = Entidades.modelo(M_RAYO, 1f);
                for (int i = 0; i < TRAMOS; i++) {
                    Entidades.quitar(aviso[i]);
                    aviso[i] = null;
                    rayo[i] = Entidades.crear(st, m, tramo(t, i), 0f, ESC_RAYO, false, null);
                }
                Aros.a2(j, S_RAYO, 1f, 1f);
                return false;
            }
            if (edad >= RAYO_AVISO + RAYO_DURA) {
                return true;
            }
            double yb = t.baseY + ryb;
            chispa -= dt;
            if (chispa <= 0) {
                chispa = 0.2;
                ThreadLocalRandom r = ThreadLocalRandom.current();
                for (int i = 0; i < 3; i++) {
                    Efectos.fx(j.mundo, P_FUEGO, new Vector3d(xr + r.nextDouble(-1, 1), yb + r.nextDouble(-1, 1),
                            t.baseZ + RAYO_Z1 + r.nextDouble() * (RAYO_Z0 - RAYO_Z1)), 1.1f);
                }
            }
            if (!golpeado) {
                for (Vector3d p : cuerpo(piv, -1e9)) {
                    if (Math.abs(p.x - xr) < 1.5 && p.y - TREN_ABAJO < yb + RAYO_MEDIO && p.y + TREN_ARRIBA > yb - RAYO_MEDIO) {
                        if (reloj >= tocaSig && !j.vidaTren.respiro()) {
                            golpeado = true;
                            tocaSig = reloj + 1.5;
                            golpe(j, RAYO_DANO, new Vector3d(p.x, yb, p.z));
                        }
                        break;
                    }
                }
            }
            return false;
        }

        @Override
        void quitar() {
            for (int i = 0; i < TRAMOS; i++) {
                Entidades.quitar(aviso[i]);
                Entidades.quitar(rayo[i]);
            }
        }
    }

    static void despejar(Juego j) {
        Ataque a = ataque;
        ataque = null;
        if (a != null) {
            a.deshacer(j);
        }
        COLA.clear();
    }

    private static void quitarTodo() {
        if (ataque != null) {
            ataque.quitar();
            ataque = null;
        }
        COLA.clear();
        fuera();
    }

    static void olvidar() {
        quitarTodo();
        forzado = null;
    }

    static void forzar(Tipo t) {
        forzado = t;
    }

    private static void aviso(Throwable fallo) {
        if (!avisoFallo) {
            avisoFallo = true;
            LOG.log(Level.WARNING, "[HS_Tren] Acoso: fallo (se sigue)", fallo);
        }
    }

    static String resumen() {
        return (activo ? "on" : "off") + "; " + (ataque == null ? "sin ataque, pedidos " + COLA.size()
                : "en curso: " + ataque.getClass().getSimpleName()) + "; Megagobliterator " + (cameo != null && cameo.viva() ? "a la vista (" + dados + " impactos)" : "no")
                + "; andanadas " + andanadas + ", cohetes " + cohetes + ", rayos " + rayos + "; golpes " + impactos + ", esquivados " + esquivados;
    }
}
