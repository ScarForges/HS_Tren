package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.modules.entity.component.ActiveAnimationComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class GlobosGoblin {
    private static final Registro LOG = Registro.R;
    static final String[] MODELOS = {"Spirit_Root", "Scarak_Seeker"};
    static final float[] ESCALAS = {3.2f, 2.4f};
    static final double[] CENTROS = {0.8 * 3.2 / 2, 1.8 * 2.4 / 2};
    static final String ANIM = "Fly", ANIM_CAE = "Death";
    static volatile boolean activo = true;
    static final int VIDA = 3, ESCUADRON_VIDA = 2;
    static final double ESCUADRON_CURA = 12, ROZA = 4;
    static final double ACERCA = 3.5, ENTRA_Z = 34, ENTRA_X = 55;
    static final String[] ROCA = {"HS_Tren_Util_Roca", "HS_Tren_Util_Roca_Negra"};
    static final float ROCA_ESC = 8f;
    static final double ROCA_R = 5.4, ROCA_MORRO = 3.5, ROCA_ROZA = 7.5, ROCA_DANO = 18;
    static final double BOMBA_LADO = 7, BOMBA_ALTO = 7, BOMBA_DANO = 18;
    static final double CAE_S = 1.7, CAE_V = 5, GIRO_CAE = 4;
    static final float YAW = (float) (Math.PI / 2);
    static final String P_TOCADO = "Impact_Fire", P_EXPLOTA = "Explosion_Medium", P_HUMO = "HS_Tren_Humo_Negro";
    static final String P_DESTELLO = "HS_Tren_Destello", P_FUERTE = "Impact_Explosion", P_CHISPA = "Explosion_Small";
    static final String S_ESTALLA = "SFX_Gobliterator_Rocket_Barrage_Explosion";
    static final String[] S_VOZ = {"SFX_Spirit_Root_Alerted", "SFX_Scarak_Seeker_Alerted"};
    static final float ESC0 = 0.4f;
    static final double ENTRA_S = 0.9, GOLPE_S = 0.28, SALE_S = 0.45, HUMO_VUELO_S = 0.32, AVISO_DIST = 42;
    static final double BALANCEO = 0.07;

    static final class Globo {
        Entidades.Ent globo;
        float escala = 1f;
        double centroY = 1.5;
        int tipo;
        double x, ry, rz, fase;
        int lado;
        int vida = VIDA;
        double cae = -1, yawCae, vy, humo;
        boolean pasado;
        int[] escuadron;
        Vector3d pos;
        double edad, golpe = -1, sale = -1, humoVuelo, avisoT;
        boolean alarma;
    }

    private static final class Pena {
        Entidades.Ent ent;
        double x, ry, rz, edad, giro;
        boolean pasada;
    }

    private static final List<Globo> VIVOS = new ArrayList<>();
    private static final List<Pena> ROCAS = new ArrayList<>();
    static Globo mega;
    private static boolean avisado, avisoFallo, avisoModelo;
    static volatile int salidos, caidos, bombas, choques;

    private GlobosGoblin() {
    }

    static void paso(Juego j, float dt) {
        try {
            Vector3d piv = j.ultimaPos;
            boolean en = activo && piv != null && !j.retirado && Nave.modo(j) && j.estado == Juego.Estado.MARCHA
                    && Tramos.zona(j.tramo) == 3;
            if (!en) {
                quitarTodos();
                return;
            }
            Store<EntityStore> st = j.mundo.getEntityStore().getStore();
            if (st.isProcessing()) {
                return;
            }
            Tren t = j.tren;
            Vector3d cabeza = Vagones.enTren(t, piv, Aros.xCabeza(), 2, 0);
            double cab = cabeza.x;
            rocas(j, st, t, piv, cabeza, dt);
            for (Iterator<Globo> it = VIVOS.iterator(); it.hasNext(); ) {
                Globo g = it.next();
                if (g.globo == null || !g.globo.viva()) {
                    quitar(g);
                    it.remove();
                    continue;
                }
                g.edad += dt;
                if (g.golpe >= 0) {
                    g.golpe += dt;
                    if (g.golpe >= GOLPE_S) {
                        g.golpe = -1;
                    }
                }
                if (g.cae >= 0) {
                    g.cae += dt;
                    g.vy += 14 * dt;
                    g.pos.y -= (CAE_V + g.vy) * dt;
                    g.pos.x -= ACERCA * dt;
                    g.yawCae += GIRO_CAE * dt;
                    colocar(st, g, (float) (YAW + g.yawCae));
                    g.humo -= dt;
                    if (g.humo <= 0) {
                        g.humo = 0.15;
                        ThreadLocalRandom r = ThreadLocalRandom.current();
                        Efectos.fx(j.mundo, P_HUMO, new Vector3d(g.pos).add(r.nextDouble(-0.6, 0.6), g.centroY, r.nextDouble(-0.6, 0.6)), 1.2f);
                        Efectos.fx(j.mundo, P_TOCADO, new Vector3d(g.pos).add(0, g.centroY * 0.5, 0), 1.2f);
                        if (r.nextDouble() < 0.25 + g.cae / CAE_S * 0.35) {
                            Efectos.fx(j.mundo, P_CHISPA, new Vector3d(g.pos).add(r.nextDouble(-1.5, 1.5), g.centroY + r.nextDouble(-1, 1), r.nextDouble(-1.5, 1.5)), 0.5f);
                        }
                    }
                    if (g.cae >= CAE_S) {
                        estallido(j, g);
                        quitar(g);
                        it.remove();
                    }
                    continue;
                }
                g.x -= ACERCA * dt;
                g.fase += dt;
                g.pos = new Vector3d(g.x, t.baseY + g.ry + Math.sin(g.fase * 1.7) * 0.8, t.baseZ + g.rz + entrada(g, cab) + Math.sin(g.fase * 0.8) * 1.6);
                colocar(st, g, (float) (YAW + Math.sin(g.fase * 1.1 + 1.3) * BALANCEO));
                g.humoVuelo -= dt;
                if (g.humoVuelo <= 0 && g.sale < 0) {
                    g.humoVuelo = HUMO_VUELO_S;
                    Efectos.fx(j.mundo, P_HUMO, new Vector3d(g.pos).add(0, -0.4, 0), 0.9f);
                }
                if (!g.pasado && g.x <= cab) {
                    g.pasado = true;
                    double cy = cabeza.y, cz = cabeza.z;
                    double lado = Math.abs(g.pos.z - cz), alto = Math.abs(g.pos.y + g.centroY - cy);
                    if (lado < BOMBA_LADO && alto < BOMBA_ALTO && Nave.conBoost()) {
                        arrollar(j, g);
                        continue;
                    }
                    if (lado < BOMBA_LADO && alto < BOMBA_ALTO && !j.vidaTren.esquivando()) {
                        bomba(j, g);
                    } else if (lado < BOMBA_LADO + ROZA && alto < BOMBA_ALTO + ROZA) {
                        Nave.porLosPelos(j, centro(g));
                    }
                    if (g.escuadron != null) {
                        g.escuadron[0] = -1;
                    }
                }
                if (!g.pasado && g.x - cab < AVISO_DIST && Math.abs(g.pos.z - cabeza.z) < BOMBA_LADO + 2
                        && Math.abs(g.pos.y + g.centroY - cabeza.y) < BOMBA_ALTO + 2) {
                    if (!g.alarma) {
                        g.alarma = true;
                        Aros.a2(j, S_VOZ[g.tipo], 1f, 0.8f);
                    }
                    g.avisoT -= dt;
                    if (g.avisoT <= 0) {
                        g.avisoT = 0.5;
                        Efectos.fx(j.mundo, P_TOCADO, centro(g), 1.7f);
                    }
                }
                if (g.sale < 0 && g.x < piv.x - 45) {
                    g.sale = 0;
                }
                if (g.sale >= 0) {
                    g.sale += dt;
                    if (g.sale >= SALE_S) {
                        Efectos.fx(j.mundo, P_DESTELLO, centro(g), 4.0f);
                        quitar(g);
                        it.remove();
                    }
                }
            }
        } catch (Throwable fallo) {
            if (!avisoFallo) {
                avisoFallo = true;
                LOG.log(Level.WARNING, "[OffTheRails] Globos goblin: fallo (se sigue)", fallo);
            }
        }
    }

    private static double entrada(Globo g, double cab) {
        double k = Math.max(0, Math.min(1, (g.x - cab - ENTRA_X) / 70));
        return g.lado * ENTRA_Z * k * k;
    }

    static void escuadron(Juego j, Store<EntityStore> st, double cab, double d, double rz, double ry, int lado) {
        int tipo = ThreadLocalRandom.current().nextInt(MODELOS.length);
        int[] quedan = {3};
        Globo punta = nuevo(j, st, cab, d, rz, ry, lado, tipo, quedan);
        if (punta == null) {
            return;
        }
        for (int ala = -1; ala <= 1; ala += 2) {
            Globo g = nuevo(j, st, cab, d + 9, rz + 9 * ala, ry + 2.5, lado, tipo, quedan);
            if (g == null) {
                quedan[0] = -1;
            } else {
                g.fase = punta.fase;
            }
        }
        if (!avisado) {
            avisado = true;
            j.titularTodosPeq(T.r("hstren.globos.escuadron"), T.r("hstren.globos.escuadron.sub"));
            Cubi.comentar(j.mundo, "globos", T.r("hstren.cubi.globos"), "Ups", false);
        }
    }

    static void suelto(Juego j, Store<EntityStore> st, double cab, double d, double rz, double ry, int lado) {
        nuevo(j, st, cab, d, rz, ry, lado, ThreadLocalRandom.current().nextInt(MODELOS.length), null);
    }

    static void roca(Juego j, Store<EntityStore> st, double x, double rz, double ry, int tipo) {
        if (!activo) {
            return;
        }
        Pena r = new Pena();
        r.x = x;
        r.rz = rz;
        r.ry = ry;
        r.giro = x;
        r.ent = Entidades.crear(st, Entidades.modelo(ROCA[tipo % ROCA.length], 1f), new Vector3d(x, j.tren.baseY + Aros.ALTO_CENTRO + ry, j.tren.baseZ + rz),
                0f, ROCA_ESC * ESC0, false, null);
        if (r.ent != null) {
            ROCAS.add(r);
            if (r.ent.viva()) {
                try {
                    st.putComponent(r.ent.ref, com.hypixel.hytale.server.core.modules.entity.component.DynamicLight.getComponentType(),
                            new com.hypixel.hytale.server.core.modules.entity.component.DynamicLight(
                                    new com.hypixel.hytale.protocol.ColorLight((byte) 10, (byte) 15, (byte) 8, (byte) 4)));
                } catch (Throwable sinLuz) {
                    Entidades.aviso1("roca-luz", "Rocas sin luz dinamica: " + sinLuz);
                }
            }
        }
    }

    private static void rocas(Juego j, Store<EntityStore> st, Tren t, Vector3d piv, Vector3d cabeza, float dt) {
        for (Iterator<Pena> it = ROCAS.iterator(); it.hasNext(); ) {
            Pena r = it.next();
            r.edad += dt;
            if (!r.ent.viva() || r.x < piv.x - 70) {
                Entidades.quitar(r.ent);
                it.remove();
                continue;
            }
            Vector3d p = new Vector3d(r.x, t.baseY + Aros.ALTO_CENTRO + r.ry, t.baseZ + r.rz);
            r.giro += 0.35 * dt;
            Entidades.colocar(st, r.ent, p, new Rotation3f((float) (r.giro * 0.6), (float) r.giro, 0f));
            double u = Math.min(1, r.edad / ENTRA_S);
            Entidades.escala(st, r.ent, (float) (ROCA_ESC * (ESC0 + (1 - ESC0) * u * (2 - u))));
            if (r.pasada || r.x - ROCA_R * 0.5 > cabeza.x) {
                continue;
            }
            r.pasada = true;
            double d = Math.hypot(cabeza.y - p.y, cabeza.z - p.z);
            boolean toca = d < ROCA_R + ROCA_MORRO;
            if (toca && Nave.conBoost()) {
                Efectos.fx(j.mundo, P_EXPLOTA, p, 2.2f);
                Efectos.fx(j.mundo, P_FUERTE, p, 2f);
                Escena.suena(j, "T_Roca", 1f, 0.9f);
                j.titularTodosPeq(T.r("hstren.globos.arrollado"), "");
                Entidades.quitar(r.ent);
                it.remove();
            } else if (toca && !j.vidaTren.esquivando()) {
                choques++;
                Efectos.fx(j.mundo, P_EXPLOTA, new Vector3d(p).lerp(cabeza, 0.6), 1.4f);
                j.vidaTren.golpeTren(ROCA_DANO);
            } else if (d < ROCA_R + ROCA_ROZA) {
                Nave.porLosPelos(j, p);
            }
        }
    }

    private static Globo nuevo(Juego j, Store<EntityStore> st, double cab, double d, double rz, double ry, int lado, int tipo, int[] escuadron) {
        if (!activo) {
            return null;
        }
        Model m = Entidades.modelo(MODELOS[tipo], 1f);
        if (m == null) {
            if (!avisoModelo) {
                avisoModelo = true;
                LOG.log(Level.WARNING, "[OffTheRails] Voladores: falta el modelo " + MODELOS[tipo] + " (no salen)");
            }
            return null;
        }
        Tren t = j.tren;
        Globo g = new Globo();
        g.tipo = tipo;
        g.centroY = CENTROS[tipo];
        g.lado = lado;
        g.x = cab + d * (1 + ACERCA / Math.max(10, t.velocidad * Nave.multAvance()));
        g.rz = rz;
        g.ry = Aros.ALTO_CENTRO + ry - g.centroY;
        g.fase = ThreadLocalRandom.current().nextDouble() * 6;
        if (escuadron != null) {
            g.escuadron = escuadron;
            g.vida = ESCUADRON_VIDA;
        }
        g.pos = new Vector3d(g.x, t.baseY + g.ry, t.baseZ + g.rz + entrada(g, cab));
        g.escala = ESCALAS[tipo];
        g.globo = Entidades.crear(st, m, g.pos, YAW, g.escala * ESC0, false, ANIM);
        if (g.globo == null) {
            return null;
        }
        VIVOS.add(g);
        salidos++;
        Efectos.fx(j.mundo, P_DESTELLO, centro(g), 5.5f);
        Efectos.fx(j.mundo, P_HUMO, centro(g), 1.6f);
        return g;
    }

    private static void colocar(Store<EntityStore> st, Globo g, float yaw) {
        Entidades.colocar(st, g.globo, g.pos, yaw);
        Entidades.escala(st, g.globo, g.escala * escala(g));
    }

    private static float escala(Globo g) {
        double base = 1;
        if (g.edad < ENTRA_S) {
            double u = g.edad / ENTRA_S - 1, c1 = 1.0, c3 = c1 + 1;
            base = ESC0 + (1 - ESC0) * (1 + c3 * u * u * u + c1 * u * u);
        }
        if (g.golpe >= 0) {
            base *= 1 + 0.09 * Math.sin(Math.PI * g.golpe / GOLPE_S);
        }
        if (g.cae >= 0) {
            base *= 1 - 0.12 * Math.min(1, g.cae / CAE_S);
        } else if (g.sale >= 0) {
            double u = Math.min(1, g.sale / SALE_S);
            base *= 1 - 0.8 * u * u;
        }
        return (float) Math.max(0.05, base);
    }

    private static void bomba(Juego j, Globo g) {
        bombas++;
        Vector3d piv = j.ultimaPos;
        Vector3d donde = piv == null ? new Vector3d(g.pos) : Vagones.enTren(j.tren, piv, Aros.xCabeza(), 3, 0);
        Efectos.fx(j.mundo, P_EXPLOTA, donde, 1.6f);
        Efectos.fx(j.mundo, P_FUERTE, donde, 1.8f);
        Efectos.fx(j.mundo, P_CHISPA, new Vector3d(donde).add(1.5, 0.8, 1.2), 1f);
        Efectos.fx(j.mundo, P_TOCADO, new Vector3d(g.pos).add(0, g.centroY, 0), 1.4f);
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Juego.titulo(pr, T.r("hstren.globos.bomba"), T.r("hstren.globos.bomba.sub"), false);
        }
        j.vidaTren.golpe(BOMBA_DANO / VidaTren.FACTOR);
    }

    static void despejar(Juego j) {
        for (Globo g : VIVOS) {
            if (g.pos != null) {
                Efectos.fx(j.mundo, P_EXPLOTA, new Vector3d(g.pos).add(0, g.centroY, 0), 1.0f);
            }
            quitar(g);
        }
        VIVOS.clear();
    }

    static List<Globo> vivos() {
        List<Globo> l = new ArrayList<>(VIVOS.size());
        for (Globo g : VIVOS) {
            if (g.cae < 0 && g.sale < 0 && g.pos != null && g.globo != null && g.globo.viva()) {
                l.add(g);
            }
        }
        if (mega != null && mega.pos != null && mega.globo != null && mega.globo.viva()) {
            l.add(mega);
        }
        return l;
    }

    static Vector3d centro(Globo g) {
        return g == null || g.pos == null ? null : new Vector3d(g.pos).add(0, g.centroY, 0);
    }

    static void impacto(Juego j, Globo g) {
        if (g != null && g == mega) {
            Acoso.impacto(j);
            return;
        }
        if (g == null || g.cae >= 0 || !VIVOS.contains(g)) {
            return;
        }
        Vector3d c = centro(g);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Efectos.fx(j.mundo, P_TOCADO, c, 1.4f);
        g.golpe = 0;
        if (--g.vida > 0) {
            Efectos.fx(j.mundo, P_DESTELLO, new Vector3d(c).add(r.nextDouble(-1, 1), r.nextDouble(-1, 1), r.nextDouble(-1, 1)), 3.2f);
            return;
        }
        cae(j, g, c, false);
    }

    private static void cae(Juego j, Globo g, Vector3d c, boolean arrollado) {
        g.cae = 0;
        g.vy = 0;
        caidos++;
        animar(g.globo, ANIM_CAE);
        Efectos.fx(j.mundo, P_EXPLOTA, c, 1.2f);
        Efectos.fx(j.mundo, P_FUERTE, c, 1.4f);
        Aros.derriboGlobo(j, c);
        if (g.escuadron != null && g.escuadron[0] > 0 && --g.escuadron[0] == 0) {
            j.vidaTren.curar(ESCUADRON_CURA);
            Nave.recargarBoost(99);
            Efectos.fx(j.mundo, Aros.P_ARO_ORO, c, 1.8f);
            Aros.a2(j, Aros.S_COMBO, 1f, 1f);
            j.titularTodosPeq(T.r("hstren.globos.escuadronCaido"), T.r("hstren.globos.escuadronCaido.sub"));
        } else {
            j.titularTodosPeq(T.r(arrollado ? "hstren.globos.arrollado" : "hstren.aros.derribo"), T.r("hstren.aros.derribo.sub"));
        }
    }

    private static void arrollar(Juego j, Globo g) {
        Vector3d c = centro(g);
        Escena.temblar(j, "Impact_Strong");
        Efectos.fx(j.mundo, P_EXPLOTA, c, 1.8f);
        cae(j, g, c, true);
    }

    private static void estallido(Juego j, Globo g) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vector3d c = new Vector3d(g.pos).add(0, 2, 0);
        Efectos.fx(j.mundo, P_EXPLOTA, c, 1.4f);
        for (int i = 0; i < 3; i++) {
            Efectos.fx(j.mundo, P_CHISPA, new Vector3d(c).add(r.nextDouble(-2.5, 2.5), r.nextDouble(-0.5, 2), r.nextDouble(-2.5, 2.5)), 1f);
        }
        Efectos.fx(j.mundo, P_HUMO, c, 1.8f);
        Aros.a3(j, S_ESTALLA, c, 0.5f, (float) (0.92 + r.nextDouble() * 0.16));
    }

    private static void animar(Entidades.Ent e, String anim) {
        if (e == null || !e.viva()) {
            return;
        }
        try {
            Store<EntityStore> st = e.ref.getStore();
            ActiveAnimationComponent ac = st.getComponent(e.ref, ActiveAnimationComponent.getComponentType());
            if (ac != null) {
                ac.setPlayingAnimation(AnimationSlot.Status, anim);
            }
            AnimationUtils.playAnimation(e.ref, AnimationSlot.Status, anim, true, st);
        } catch (Throwable ignorado) {
        }
    }

    private static void quitar(Globo g) {
        Entidades.quitar(g.globo);
        g.globo = null;
    }

    private static void quitarTodos() {
        for (Globo g : VIVOS) {
            quitar(g);
        }
        VIVOS.clear();
        for (Pena r : ROCAS) {
            Entidades.quitar(r.ent);
        }
        ROCAS.clear();
    }

    static void olvidar() {
        quitarTodos();
        mega = null;
        avisado = false;
    }

    static String resumen() {
        return (activo ? "on" : "off") + "; flying " + VIVOS.size() + "; spawned " + salidos + ", shot down " + caidos + ", bombs " + bombas
                + "; rocks " + ROCAS.size() + ", hits " + choques;
    }
}
