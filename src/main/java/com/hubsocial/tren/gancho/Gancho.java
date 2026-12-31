package com.hubsocial.tren.gancho;

import com.hypixel.hytale.builtin.beam.AttachedBeam;
import com.hypixel.hytale.builtin.beam.BeamComponent;
import com.hypixel.hytale.builtin.beam.asset.Beam;
import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.NonSerialized;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.Intangible;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.item.ItemComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.EntityStatType;
import com.hypixel.hytale.server.npc.entities.NPCEntity;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.core.modules.projectile.component.Projectile;
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsProvider;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.ParticleUtil;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.joml.Vector3d;

final class Gancho {
    static final String MODELO_IDA = "HS_Gancho_Cabeza";
    static final String CFG_IDA = "HS_Gancho_Ida", CFG_VUELTA_PALO = "HS_Gancho_Vuelta_Palo", CFG_VUELTA_ROCA = "HS_Gancho_Vuelta_Roca";
    static final String CUERDA = "Rope", NODO_MANO = "R-Attachment";
    static final float ESCALA_CUERDA = 0.25f;

    static final String SND_MUERDE = "SFX_Tool_Hookshot_Attach", SND_RECOGE = "SFX_Tool_Hookshot_Reel_Local",
            SND_RECOGE_3D = "SFX_Tool_Hookshot_Reel", SND_POP = "SFX_Player_Pickup_Item", SND_GRUA = "SFX_Tool_Hookshot_Fire";
    static final String SND_DISPARO = "SFX_Tool_Hookshot_Fire", SND_DISPARO_LOCAL = "SFX_Tool_Hookshot_Fire_Local",
            SND_SECO = "SFX_Lever_Metal_Off", SND_CLAC = "SFX_Lever_Metal_On";
    static final long SECO_CADA_MS = 300;
    static final String P_ROCA = "Block_Hit_Stone", P_MADERA = "Block_Hit_Wood", P_CHISPAS = "Block_Hit_Metal",
            P_FALLO = "Block_Hit_Dust", P_POP = "Seed_Place_Dust", P_FIJADO = "Seed_Place_Dust";
    static final String STAT_FUERA = "HS_Gancho_Fuera";

    static final double RADIO_BOTIN = 2.2, RADIO_ARPON = 1.9;
    static final String ATURDIDO = "HS_Gancho_Aturdido";
    static final double ARPON_SEGUNDOS = 3.5;
    static final java.util.Set<String> VOLADORES = java.util.Set.of("Spirit_Root", "Spirit_Frost", "Spirit_Ember", "Scarak_Seeker",
            "Skeleton_Incandescent_Head");

    private static boolean volador(Store<EntityStore> st, Ref<EntityStore> r) {
        var n = r == null || !r.isValid() ? null : st.getComponent(r, com.hypixel.hytale.server.npc.components.NPCComponent.getComponentType());
        return n != null && n.getRoleName() != null && VOLADORES.contains(n.getRoleName());
    }

    static final double CONO_BASE = Math.toRadians(9), CONO_POR_BS = Math.toRadians(2.2);
    static final double VENTANA_BASE = 3.0, VENTANA_POR_BS = 0.6;
    static final double GIRO = 14;
    static final double DIRECTA = 5.0;
    static final double MUERDE_MONTON = 1.3, MUERDE_CAJA = 1.8;
    static final double T_MUERDE = 0.12, T_VIBRA = 0.25, VIBRA = 0.12, T_POP = 0.22;
    static final double PREVIA_CADA = 0.3;
    static final double VACIA = 1.6;
    static final double HIT_STOP = 0.05, T_ARRANQUE = 0.5, T_REBOTE = 0.22, ESTELA_CADA = 0.16;
    static final int MAX_IDAS = 2;
    static final long SIN_TREN_NS = 120_000_000L;
    static final long HIPO_NS = 1_000_000_000L;
    static final double VEL_GRUA = 30, VUELTA_GRUA = 20, ALCANCE_GRUA = 90;

    static volatile int botines, arponazos, tironesGrua;
    static final Map<UUID, Integer> ENTREGADO_SIN_JUGADOR = new ConcurrentHashMap<>();
    static volatile int enganches, fallos, entregas, cargas, ayudas;

    enum Fase { IDA, MUERDE, VUELTA, POP }

    static final class Tiro {
        final UUID dueno;
        Ref<EntityStore> punta, carga;
        Fase fase = Fase.IDA;
        final Vector3d rel = new Vector3d(), vel = new Vector3d(), origenRel = new Vector3d();
        final Vector3d mundo = new Vector3d(), antes = new Vector3d();
        final Vector3d agarre = new Vector3d();
        double t, tVuelta, tFase;
        double vAct = 1, estela;
        boolean marcoTren = true;
        double pxFijo;
        boolean grua;
        float escalaCarga = 1f;
        int signo = 1;
        Montones.Monton mon;
        Cajas.Caja caja;
        Ref<EntityStore> presa, suelto;
        String item;
        int n;
        ItemStack pila;
        boolean vacia;
        Integer oroPrevio;
        String pieza, garra;

        Tiro(UUID dueno) {
            this.dueno = dueno;
        }

        boolean conObjetivo() {
            return mon != null || caja != null || presa != null || suelto != null;
        }

        boolean fuera() {
            return fase != Fase.POP;
        }
    }

    private record Pedido(Ref<EntityStore> dueno, UUID uuid, Vector3d origen, Vector3d dir) {
    }

    private static final Map<World, List<Tiro>> TIROS = new ConcurrentHashMap<>();
    private static final Map<Store<EntityStore>, Queue<Pedido>> PEDIDOS = new ConcurrentHashMap<>();
    private static final Map<World, double[]> MARCO = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FUERA = new ConcurrentHashMap<>();
    private static final Map<World, double[]> PREVIA = new ConcurrentHashMap<>();
    private static final Map<String, Integer> SONIDOS = new ConcurrentHashMap<>();
    private static volatile int indiceCuerda = Integer.MIN_VALUE, indiceFuera = Integer.MIN_VALUE;
    private static volatile boolean trenEnlazado;

    private Gancho() {
    }

    static boolean conBuffer(Store<EntityStore> store, Consumer<CommandBuffer<EntityStore>> accion) {
        AtomicBoolean hecho = new AtomicBoolean();
        store.forEachChunk(TransformComponent.getComponentType(), (chunk, cb) -> {
            if (hecho.compareAndSet(false, true)) {
                accion.accept(cb);
            }
        });
        return hecho.get();
    }

    static boolean hayTrabajo(World w) {
        List<Tiro> l = TIROS.get(w);
        return l != null && !l.isEmpty();
    }

    static boolean gruaOcupada(World w) {
        return puntaGrua(w) != null;
    }

    static Vector3d puntaGrua(World w) {
        List<Tiro> l = TIROS.get(w);
        if (l != null) {
            for (Tiro t : l) {
                if (t.grua && t.fase != Fase.POP) {
                    return t.mundo;
                }
            }
        }
        return null;
    }

    static void pedir(Ref<EntityStore> dueno, UUID uuid, Vector3d origen, Vector3d dir) {
        if (dueno == null || uuid == null || origen == null || dir == null) {
            return;
        }
        PEDIDOS.computeIfAbsent(dueno.getStore(), k -> new ConcurrentLinkedQueue<>()).add(new Pedido(dueno, uuid, origen, dir));
    }

    static void alArrastreTren(Store<EntityStore> st, double[] d) {
        trenEnlazado = true;
        World w = st.getExternalData().getWorld();
        double dt = d[3];
        double[] viejo = MARCO.get(w);
        if (viejo != null && Math.abs(d[0] - viejo[0]) > Math.abs(d[4]) + 3) {
            rebasar(w, viejo[0], d[0]);
        }
        MARCO.put(w, new double[]{d[0], dt > 1e-6 ? d[4] / dt : 0, System.nanoTime(), d[1]});
        Grua.alto(w, d[1]);
        Giro.empezar(w);
        try {
            Eleccion.arrastrar(st, w, new Vector3d(d[0], d[1], d[2]));
            Inventos.arrastrar(st, w, new Vector3d(d[0], d[1], d[2]), dt, d[4]);
            arrastrar(st, w, d[0], dt);
            Yunque.arrastrar(st, w, dt);
            Mapa.arrastrar(st, w, dt);
            GuiaMejoras.arrastrar(st, w);
        } finally {
            Giro.fin();
        }
    }

    static void tickPropio(Store<EntityStore> st, double dt) {
        World w = st.getExternalData().getWorld();
        if (!hayTrabajo(w) && !Grua.hayBrazo(w)) {
            return;
        }
        double[] m = MARCO.get(w);
        long edad = m == null ? Long.MAX_VALUE : System.nanoTime() - (long) m[2];
        if (edad < SIN_TREN_NS) {
            return;
        }
        AccesoTren.Estado t = AccesoTren.de(w);
        if (trenEnlazado && t != null && edad < HIPO_NS) {
            return;
        }
        double px = t != null ? t.x() : m != null ? m[0] : 0;
        if (m != null && Math.abs(px - m[0]) > 3 + 40 * Math.max(dt, 0.05)) {
            rebasar(w, m[0], px);
        }
        double vel = m == null || dt <= 0 ? 0 : (px - m[0]) / dt;
        MARCO.put(w, new double[]{px, Math.max(0, Math.min(40, vel)), m == null ? 0 : m[2]});
        arrastrar(st, w, px, dt);
    }

    private static void rebasar(World w, double viejo, double nuevo) {
        List<Tiro> l = TIROS.get(w);
        if (l == null) {
            return;
        }
        double d = viejo - nuevo;
        for (Tiro t : l) {
            if (t.marcoTren) {
                t.rel.x += d;
                t.origenRel.x += d;
            }
        }
    }

    private static double pivoteX(World w) {
        double[] m = MARCO.get(w);
        if (m != null) {
            return m[0];
        }
        AccesoTren.Estado t = AccesoTren.de(w);
        return t == null ? 0 : t.x();
    }

    static double[] marco(World w) {
        double[] m = MARCO.get(w);
        return m == null ? null : new double[]{m[0], m.length > 3 ? m[3] : Double.NaN};
    }

    static double velTren(World w) {
        double[] m = MARCO.get(w);
        return m == null ? 0 : Math.max(0, m[1]);
    }

    private static double velIda(Tiro t) {
        return t.grua ? VEL_GRUA : Ajustes.velIdaDe(t.dueno);
    }

    private static double velVuelta(Tiro t) {
        return (t.grua ? VUELTA_GRUA : Ajustes.velVueltaDe(t.dueno)) * (t.vacia ? VACIA : 1.0);
    }

    private static double alcance(Tiro t) {
        return t.grua ? ALCANCE_GRUA : Ajustes.alcanceDe(t.dueno);
    }

    private static void arrastrar(Store<EntityStore> st, World w, double px, double dt) {
        try {
            Grua.arrastrar(st, w, px, dt);
        } catch (Throwable ignorado) {
        }
        List<Tiro> l = TIROS.get(w);
        if (l == null || l.isEmpty() || dt <= 0) {
            return;
        }
        for (Tiro t : l) {
            double p = t.marcoTren ? px : t.pxFijo;
            t.t += dt;
            t.tFase += dt;
            switch (t.fase) {
                case IDA -> {
                    if (t.punta == null || !t.punta.isValid()) {
                        continue;
                    }
                    double vel = velIda(t);
                    Vector3d obj = posObjetivo(st, t);
                    if (obj != null) {
                        Vector3d quiero = new Vector3d(obj.x - p, obj.y, obj.z).sub(t.rel);
                        double d = quiero.length();
                        if (d <= vel * dt) {
                            if (d > 1e-6) {
                                t.vel.set(quiero).mul(vel / d);
                            }
                            t.rel.set(obj.x - p, obj.y, obj.z);
                            break;
                        }
                        if (d > 1e-6) {
                            quiero.mul(vel / d);
                            if (d < DIRECTA) {
                                t.vel.set(quiero);
                            } else {
                                t.vel.add(new Vector3d(quiero).sub(t.vel).mul(Math.min(1.0, GIRO * dt)));
                            }
                        }
                    }
                    if (t.vel.lengthSquared() > 1e-9) {
                        t.vel.normalize().mul(vel);
                    }
                    t.rel.add(new Vector3d(t.vel).mul(dt));
                }
                case MUERDE -> {
                    Vector3d a = new Vector3d(t.agarre.x - p, t.agarre.y, t.agarre.z).sub(t.rel);
                    double d = a.length(), paso = velIda(t) * dt;
                    if (d > 1e-6 && t.tFase > HIT_STOP) {
                        t.rel.add(a.mul(Math.min(d, paso) / d));
                    }
                    if (t.tFase >= T_MUERDE) {
                        t.fase = Fase.VUELTA;
                        t.tFase = 0;
                        t.tVuelta = 0;
                    }
                }
                case VUELTA -> {
                    if (t.punta == null || !t.punta.isValid()) {
                        continue;
                    }
                    t.tVuelta += dt;
                    Vector3d dest = destino(w, st, t);
                    if (dest != null) {
                        Vector3d hacia = new Vector3d(dest.x - p, dest.y, dest.z).sub(t.rel);
                        double d = hacia.length();
                        double k = Math.min(1, t.tVuelta / T_ARRANQUE);
                        double f = 0.5 + 0.55 * k * k * (3 - 2 * k);
                        t.vAct = Math.abs(f);
                        double vel = velVuelta(t) * f;
                        if (d > 1e-6) {
                            double paso = Math.min(d, vel * dt);
                            t.vel.set(hacia).mul(Math.abs(vel) / d);
                            t.rel.add(hacia.mul(paso / d));
                        }
                    }
                }
                case POP -> {
                    Vector3d dest = t.grua ? null : destino(w, st, t);
                    if (dest != null) {
                        t.rel.set(dest.x - p, dest.y, dest.z);
                    }
                }
            }
            t.signo = -t.signo;
            t.mundo.set(t.rel.x + p, t.rel.y, t.rel.z);
            colocar(st, t);
        }
    }

    private static void colocar(Store<EntityStore> st, Tiro t) {
        try {
            Vector3d visto = new Vector3d(t.mundo);
            if (t.punta != null && t.punta.isValid()) {
                TransformComponent tc = st.getComponent(t.punta, TransformComponent.getComponentType());
                if (tc != null) {
                    tc.setPosition(new Vector3d(visto));
                    Vector3d v = t.fase == Fase.VUELTA ? new Vector3d(t.vel).negate() : t.vel;
                    double l = v.length();
                    if (t.grua) {
                        if (Math.hypot(v.x, v.z) > 1e-3 && t.fase != Fase.MUERDE) {
                            tc.setRotation(new Rotation3f(0f, (float) Math.atan2(-v.x, -v.z), 0f));
                        }
                    } else if (l > 1e-6 && t.fase != Fase.MUERDE) {
                        float yaw = (float) Math.atan2(-v.x, -v.z);
                        float pitch = (float) Math.asin(Math.max(-1, Math.min(1, v.y / l)));
                        tc.setRotation(new Rotation3f(pitch, yaw, 0f));
                    }
                }
            }
            if (t.carga != null && t.carga.isValid()) {
                TransformComponent cc = st.getComponent(t.carga, TransformComponent.getComponentType());
                Vector3d pos = new Vector3d(visto).add(0, t.grua ? -Grua.GARRA_CARGA : -0.35, 0);
                if (cc != null) {
                    cc.setPosition(pos);
                    if (t.fase == Fase.MUERDE) {
                        cc.setRotation(new Rotation3f(0f, (float) Math.atan2(t.vel.x, t.vel.z), 0f));
                    }
                }
                EntityScaleComponent es = st.getComponent(t.carga, EntityScaleComponent.getComponentType());
                if (es != null) {
                    if (t.fase == Fase.POP) {
                        double k = Math.min(1, t.tFase / T_POP);
                        es.setScale((float) Math.max(0.05, t.escalaCarga * (1 - k * k)));
                    } else {
                        es.setScale(t.escalaCarga);
                    }
                }
            }
        } catch (Throwable ignorado) {
        }
    }

    private static Vector3d manoDe(World w, Store<EntityStore> st, UUID dueno) {
        Ref<EntityStore> r = w.getEntityRef(dueno);
        if (r == null || !r.isValid()) {
            return null;
        }
        TransformComponent tc = st.getComponent(r, TransformComponent.getComponentType());
        return tc == null ? null : new Vector3d(tc.getPosition()).add(0, 1.2, 0);
    }

    private static Vector3d destino(World w, Store<EntityStore> st, Tiro t) {
        if (t.grua) {
            Vector3d g = t.vacia ? null : Grua.boca(w);
            if (g == null) {
                g = Grua.puntaDe(w);
            }
            if (g != null) {
                return g;
            }
        }
        return manoDe(w, st, t.dueno);
    }

    private static Vector3d posObjetivo(Store<EntityStore> st, Tiro t) {
        Vector3d p = posObjetivo0(st, t);
        if (p != null && t.grua) {
            p.add(0, Grua.GARRA_SOBRE, 0);
        }
        return p;
    }

    private static Vector3d posObjetivo0(Store<EntityStore> st, Tiro t) {
        if (t.mon != null) {
            if (t.mon.vivo()) {
                return new Vector3d(t.mon.centro);
            }
            t.mon = null;
        }
        if (t.caja != null) {
            if (!t.caja.recogida && t.caja.pos != null) {
                return new Vector3d(t.caja.pos).add(0, 0.5 * Cajas.ESCALA, 0);
            }
            t.caja = null;
        }
        if (t.suelto != null) {
            TransformComponent tc = t.suelto.isValid() ? st.getComponent(t.suelto, TransformComponent.getComponentType()) : null;
            if (tc != null) {
                return new Vector3d(tc.getPosition()).add(0, 0.3, 0);
            }
            t.suelto = null;
        }
        if (t.presa != null) {
            TransformComponent tc = t.presa.isValid() ? st.getComponent(t.presa, TransformComponent.getComponentType()) : null;
            if (tc != null && st.getComponent(t.presa, DeathComponent.getComponentType()) == null) {
                return new Vector3d(tc.getPosition()).add(0, 1.0, 0);
            }
            t.presa = null;
        }
        return null;
    }

    static void procesar(World w, double dt) {
        Store<EntityStore> store = w.getEntityStore().getStore();
        if (store.isProcessing()) {
            return;
        }
        List<Tiro> tiros = TIROS.computeIfAbsent(w, k -> new ArrayList<>());

        List<Object[]> viejos = new ArrayList<>();
        store.forEachChunk(Projectile.getComponentType(), (chunk, cb) -> {
            for (int i = 0; i < chunk.size(); i++) {
                ModelComponent mc = chunk.getComponent(i, ModelComponent.getComponentType());
                String id = mc == null || mc.getModel() == null ? null : mc.getModel().getModelAssetId();
                if (!(MODELO_IDA.equals(id) || Variante.IDA_B.equals(id))) {
                    continue;
                }
                StandardPhysicsProvider fis = chunk.getComponent(i, StandardPhysicsProvider.getComponentType());
                TransformComponent tc = chunk.getComponent(i, TransformComponent.getComponentType());
                Velocity v = chunk.getComponent(i, Velocity.getComponentType());
                if (fis == null || tc == null || fis.getCreatorUuid() == null) {
                    continue;
                }
                Vector3d dir = v == null ? new Vector3d() : new Vector3d(v.getVelocity());
                viejos.add(new Object[]{chunk.getReferenceTo(i), fis.getCreatorUuid(), new Vector3d(tc.getPosition()), dir});
            }
        });
        for (Object[] o : viejos) {
            @SuppressWarnings("unchecked")
            Ref<EntityStore> r = (Ref<EntityStore>) o[0];
            quitar(store, r);
            Vector3d dir = (Vector3d) o[3];
            if (dir.lengthSquared() < 1e-6) {
                dir.set(1, 0, 0);
            }
            nuevo(w, store, tiros, (UUID) o[1], (Vector3d) o[2], dir.normalize());
        }

        Queue<Pedido> q = PEDIDOS.get(store);
        if (q != null) {
            for (Pedido p; (p = q.poll()) != null; ) {
                if (p.dueno().isValid()) {
                    nuevo(w, store, tiros, p.uuid(), p.origen(), p.dir());
                }
            }
        }

        try {
            Grua.paso(w, store, dt);
        } catch (Throwable e) {
            Bloques.aviso("[HS_TrenGancho] Grua", e);
        }

        List<Ref<EntityStore>> sueltos = null, enemigos = null;
        for (Iterator<Tiro> it = tiros.iterator(); it.hasNext(); ) {
            Tiro t = it.next();
            if (t.grua) {
                garra(store, t);
            }
            if (t.fase == Fase.POP && t.grua && t.punta != null) {
                if (t.tFase >= Grua.T_SUELTA || !t.punta.isValid()) {
                    it.remove();
                    quitar(store, t.punta);
                    Modelos.quitar(store, t.carga);
                }
                continue;
            }
            if (t.fase == Fase.POP) {
                if (t.tFase >= T_POP || t.carga == null || !t.carga.isValid()) {
                    it.remove();
                    Modelos.quitar(store, t.carga);
                }
                continue;
            }
            if (t.punta == null || !t.punta.isValid()) {
                it.remove();
                Modelos.quitar(store, t.carga);
                if (t.fase != Fase.IDA && !t.vacia) {
                    entregarO(w, store, t.dueno, t.item, t.n, t.pila);
                }
                continue;
            }
            if (t.fase == Fase.IDA) {
                Vector3d pos = new Vector3d(t.mundo), medio = new Vector3d(t.mundo).add(t.antes).mul(0.5);
                if (t.grua) {
                    pos.y -= Grua.GARRA_SOBRE;
                    medio.y -= Grua.GARRA_SOBRE;
                }
                boolean resuelto = !t.grua && momento(w, store, t, pos, medio);
                if (resuelto) {
                } else if (t.conObjetivo()) {
                    resuelto = morderFijado(w, store, t, pos, medio);
                } else if (t.grua) {
                    volverVacia(t);
                    resuelto = true;
                } else {
                    Cajas.Caja caja = Cajas.cerca(w, pos, Cajas.RADIO_GANCHO);
                    if (caja == null) {
                        caja = Cajas.cerca(w, medio, Cajas.RADIO_GANCHO);
                    }
                    if (caja != null) {
                        resuelto = morderCaja(w, store, t, caja);
                    }
                    if (!resuelto) {
                        Montones.Monton m = Montones.cerca(w, pos, Ajustes.radioEnganche);
                        if (m == null) {
                            m = Montones.cerca(w, medio, Ajustes.radioEnganche);
                        }
                        if (m != null) {
                            morder(w, store, t, m);
                            resuelto = true;
                        }
                    }
                    int nv = Mejoras.nivel(t.dueno);
                    if (!resuelto && nv >= Mejoras.NV_BOTIN) {
                        if (sueltos == null) {
                            sueltos = sueltosFuera(w, store);
                        }
                        Ref<EntityStore> s = cercano(store, sueltos, pos, t.antes, RADIO_BOTIN, 0.3);
                        if (s != null && cogerSuelto(w, store, t, s)) {
                            sueltos.remove(s);
                            resuelto = true;
                        }
                    }
                    if (!resuelto) {
                        if (enemigos == null) {
                            enemigos = enemigos(store);
                        }
                        List<Ref<EntityStore>> presas = nv >= Mejoras.NV_ARPON ? enemigos
                                : enemigos.stream().filter(e -> volador(store, e)).toList();
                        Ref<EntityStore> presa = cercano(store, presas, pos, t.antes, RADIO_ARPON, 1.0);
                        if (presa != null) {
                            enemigos.remove(presa);
                            arponazo(w, store, t, presa);
                            resuelto = true;
                        }
                    }
                    if (!resuelto && t.t > 0.08) {
                        int b = Bloques.get(w, (int) Math.floor(pos.x), (int) Math.floor(pos.y), (int) Math.floor(pos.z));
                        if (b > 0 && Bloques.solido(b)) {
                            Montones.Monton m = Montones.cerca(w, pos, Ajustes.radioEnganche + 1.5);
                            if (m != null) {
                                morder(w, store, t, m);
                            } else {
                                fallos++;
                                particula(store, P_FALLO, pos, null);
                                volverVacia(t);
                            }
                            resuelto = true;
                        }
                    }
                }
                if (!resuelto && t.fase == Fase.IDA) {
                    double alc = alcance(t) + (t.conObjetivo() ? 8 : 0);
                    double tMax = alc / Math.max(1, velIda(t)) + (t.conObjetivo() ? 1.2 : 0.6);
                    if (t.rel.distance(t.origenRel) > alc || t.t > tMax) {
                        if (Ajustes.traza) {
                            Bloques.log("[HS_TrenGancho] traza: falla en " + pos + " t=" + String.format("%.2f", t.t));
                        }
                        fallos++;
                        if (!t.grua) {
                            particula(store, P_FALLO, pos, null);
                            sonar(w, store, t.dueno, SND_SECO);
                        }
                        volverVacia(t);
                    }
                }
            } else if (t.fase == Fase.VUELTA) {
                Vector3d dest = destino(w, store, t);
                double dist = dest == null ? 0 : t.mundo.distance(dest);
                boolean llega = dest == null || dist <= Ajustes.RADIO_ENTREGA || t.tVuelta > Ajustes.T_MAX_VUELTA;
                if (llega) {
                    if (Ajustes.traza) {
                        Bloques.log("[HS_TrenGancho] traza: vuelta en " + String.format("%.2f", t.tVuelta) + " s ("
                                + (t.vacia ? "vacia" : t.n + " " + t.item) + ")");
                    }
                    if (t.grua && !t.vacia && dest != null && dist < 3
                            && Grua.depositar(w, store, t.dueno, t.item, t.n, t.pila, t.pieza, t.escalaCarga)) {
                        Modelos.quitar(store, t.carga);
                        t.carga = null;
                        t.vacia = true;
                        t.fase = Fase.POP;
                        t.tFase = 0;
                        continue;
                    }
                    quitar(store, t.punta);
                    t.punta = null;
                    if (!t.grua) {
                        sonar(w, store, t.dueno, SND_CLAC);
                    }
                    if (!t.vacia) {
                        entregarO(w, store, t.dueno, t.item, t.n, t.pila);
                        if (dest != null) {
                            particula(store, P_POP, dest, null);
                        }
                        sonar(w, store, t.dueno, SND_POP);
                    }
                    if (!t.vacia && dest != null && dist < 3 && t.carga != null && t.carga.isValid()) {
                        t.fase = Fase.POP;
                        t.tFase = 0;
                    } else {
                        it.remove();
                        Modelos.quitar(store, t.carga);
                    }
                    continue;
                }
            }
            t.antes.set(t.mundo);
        }

        actualizarFuera(w, store, tiros);
        previa(w, store, tiros, dt);
    }

    static int maxActivos(UUID dueno) {
        return Mejoras.nivel(dueno) >= 4 ? 2 : 1;
    }

    static long enfriamientoMs(UUID dueno) {
        int nv = Mejoras.nivel(dueno);
        return Math.max(140, 480 - nv * 45L);
    }

    private static final Map<UUID, Long> ULTIMO_TIRO = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> ULTIMO_SECO = new ConcurrentHashMap<>();

    static void enSeco(PlayerRef pr, UUID dueno) {
        if (pr == null || dueno == null) {
            return;
        }
        long ahora = System.currentTimeMillis();
        Long antes = ULTIMO_SECO.get(dueno);
        if (antes != null && ahora - antes < SECO_CADA_MS) {
            return;
        }
        ULTIMO_SECO.put(dueno, ahora);
        Long tiro = ULTIMO_TIRO.get(dueno);
        boolean recargando = tiro != null && ahora - tiro < enfriamientoMs(dueno);
        Pulido.sonido2d(pr, SND_SECO, recargando ? 1.5f : 0.75f);
    }

    static boolean ocupado(World w, UUID dueno) {
        if (w == null || dueno == null) {
            return false;
        }
        Long ult = ULTIMO_TIRO.get(dueno);
        if (ult != null && System.currentTimeMillis() - ult < enfriamientoMs(dueno)) {
            return true;
        }
        List<Tiro> l = TIROS.get(w);
        if (l == null) {
            return false;
        }
        int activos = 0;
        for (Tiro x : l) {
            if (x.dueno.equals(dueno) && !x.grua && x.fuera()) {
                activos++;
            }
        }
        return activos >= maxActivos(dueno);
    }

    private static void nuevo(World w, Store<EntityStore> st, List<Tiro> tiros, UUID dueno, Vector3d origen, Vector3d dir) {
        if (ocupado(w, dueno)) {
            return;
        }
        Tiro t = new Tiro(dueno);
        double px = pivoteX(w);
        t.marcoTren = enTren(w, st, dueno);
        t.pxFijo = px;
        t.rel.set(origen.x - px, origen.y, origen.z);
        t.origenRel.set(t.rel);
        t.vel.set(dir).mul(Ajustes.velIdaDe(dueno));
        t.mundo.set(origen);
        t.antes.set(origen);
        Object fijado = elegir(w, st, dueno, origen, dir, true);
        fijar(t, fijado);
        Ref<EntityStore> rd = w.getEntityRef(dueno);
        t.punta = crearPunta(w, st, Variante.modeloIda(), origen, dir, rd, NODO_MANO);
        if (t.punta == null) {
            return;
        }
        ULTIMO_TIRO.put(dueno, System.currentTimeMillis());
        sonarDisparo(w, st, dueno, origen);
        tiros.add(t);
        if (fijado != null) {
            ayudas++;
            Vector3d pf = posDe(st, fijado);
            if (pf != null && rd != null && rd.isValid()) {
                particula(st, P_FIJADO, pf.add(0, 0.6, 0), List.of(rd));
            }
        }
        particula(st, P_POP, origen, otros(w, dueno));
        if (Ajustes.traza) {
            Bloques.log("[HS_TrenGancho] traza: tiro en " + origen + (t.conObjetivo() ? " (con ayuda)" : ""));
        }
    }

    private static void fijar(Tiro t, Object e) {
        if (e instanceof Montones.Monton m) {
            t.mon = m;
        } else if (e instanceof Cajas.Caja c) {
            t.caja = c;
        } else if (e instanceof Object[] par) {
            @SuppressWarnings("unchecked")
            Ref<EntityStore> r = (Ref<EntityStore>) par[1];
            if ("s".equals(par[0])) {
                t.suelto = r;
            } else {
                t.presa = r;
            }
        }
    }

    private static Vector3d posDe(Store<EntityStore> st, Object e) {
        if (e instanceof Montones.Monton m) {
            return new Vector3d(m.centro);
        }
        if (e instanceof Cajas.Caja c) {
            return c.pos == null ? null : new Vector3d(c.pos).add(0, 0.5 * Cajas.ESCALA, 0);
        }
        if (e instanceof Object[] par) {
            @SuppressWarnings("unchecked")
            Ref<EntityStore> r = (Ref<EntityStore>) par[1];
            TransformComponent tc = r == null || !r.isValid() ? null : st.getComponent(r, TransformComponent.getComponentType());
            return tc == null ? null : new Vector3d(tc.getPosition()).add(0, "s".equals(par[0]) ? 0.3 : 1.0, 0);
        }
        return null;
    }

    private static Object elegir(World w, Store<EntityStore> st, UUID dueno, Vector3d o, Vector3d d, boolean entidades) {
        double v = velTren(w);
        double cono = CONO_BASE + CONO_POR_BS * v, ventana = VENTANA_BASE + VENTANA_POR_BS * v;
        double alc = Ajustes.alcanceDe(dueno) + 4;
        double[] mejor = {Double.MAX_VALUE};
        Object[] elegido = new Object[1];
        List<Montones.Monton> ms = Montones.POR_MUNDO.get(w);
        if (ms != null) {
            double u = Ajustes.velIdaDe(dueno), deriva = enTren(w, st, dueno) ? v : 0, tope = Ajustes.alcanceDe(dueno) + 7;
            for (Montones.Monton m : ms) {
                if (m.vivo() && alcanzable(o, m.centro, u, deriva, tope)) {
                    puntuar(o, d, m.centro, cono, ventana, alc, 1.0, m, mejor, elegido);
                }
            }
        }
        List<Cajas.Caja> cs = Cajas.POR_MUNDO.get(w);
        if (cs != null) {
            for (Cajas.Caja c : cs) {
                if (!c.recogida && !c.bloqueada && c.pos != null) {
                    puntuar(o, d, new Vector3d(c.pos).add(0, 0.5 * Cajas.ESCALA, 0), cono, ventana, alc, 0.7, c, mejor, elegido);
                }
            }
        }
        int nv = Mejoras.nivel(dueno);
        if (entidades) {
            if (nv >= Mejoras.NV_BOTIN) {
                for (Ref<EntityStore> r : sueltosFuera(w, st)) {
                    TransformComponent tc = st.getComponent(r, TransformComponent.getComponentType());
                    if (tc != null) {
                        puntuar(o, d, new Vector3d(tc.getPosition()).add(0, 0.3, 0), cono, ventana * 0.7, alc, 1.1, new Object[]{"s", r},
                                mejor, elegido);
                    }
                }
            }
        }
        for (Ref<EntityStore> r : enemigos(st)) {
            boolean vuela = volador(st, r);
            TransformComponent tc = vuela || entidades && nv >= Mejoras.NV_ARPON
                    ? st.getComponent(r, TransformComponent.getComponentType()) : null;
            if (tc != null) {
                puntuar(o, d, new Vector3d(tc.getPosition()).add(0, 1.0, 0), cono, vuela ? ventana : ventana * 0.7, alc, vuela ? 0.7 : 1.2,
                        new Object[]{"p", r}, mejor, elegido);
            }
        }
        return elegido[0];
    }

    private static boolean alcanzable(Vector3d o, Vector3d c, double u, double v, double tope) {
        if (u <= v + 1) {
            return true;
        }
        double rx = c.x - o.x, largo2 = c.distanceSquared(o), a = u * u - v * v;
        return u * (-v * rx + Math.sqrt(v * v * rx * rx + a * largo2)) / a <= tope;
    }

    private static void puntuar(Vector3d o, Vector3d d, Vector3d c, double cono, double ventana, double alc, double peso, Object quien,
                                double[] mejor, Object[] elegido) {
        Vector3d v = new Vector3d(c).sub(o);
        double largo = v.length();
        double along = v.dot(d);
        if (along < 1.0 || largo > alc) {
            return;
        }
        double perp = new Vector3d(v).sub(new Vector3d(d).mul(along)).length();
        double ang = Math.atan2(perp, along);
        if (ang > cono && perp > ventana) {
            return;
        }
        double nota = (perp + 0.04 * along) * peso;
        if (nota < mejor[0]) {
            mejor[0] = nota;
            elegido[0] = quien;
        }
    }

    private static boolean enTren(World w, Store<EntityStore> st, UUID dueno) {
        AccesoTren.Estado t = AccesoTren.de(w);
        Vector3d mano = manoDe(w, st, dueno);
        if (t == null || mano == null) {
            return true;
        }
        double rx = mano.x - t.x(), rz = mano.z - t.ez(), ry = mano.y - 1.2 - t.ey();
        return rx >= Grua.TREN_X0 - 2 && rx <= Grua.TREN_X1 + 2 && Math.abs(rz) <= Grua.TREN_Z + 1 && ry >= Grua.TREN_Y0 - 1
                && ry <= Grua.TREN_Y1 + 2;
    }

    private static boolean morderFijado(World w, Store<EntityStore> store, Tiro t, Vector3d pos, Vector3d medio) {
        if (t.mon != null) {
            Vector3d c = t.mon.centro;
            if (Math.min(c.distance(pos), c.distance(medio)) <= MUERDE_MONTON) {
                morder(w, store, t, t.mon);
                return true;
            }
            return false;
        }
        if (t.caja != null) {
            Cajas.Caja c = t.caja;
            Vector3d cc = c.pos == null ? null : new Vector3d(c.pos).add(0, 0.5 * Cajas.ESCALA, 0);
            if (cc != null && Math.min(cc.distance(pos), cc.distance(medio)) <= MUERDE_CAJA) {
                return morderCaja(w, store, t, c) || volverVaciaV(t);
            }
            return false;
        }
        if (t.suelto != null) {
            Vector3d s = posDe(store, new Object[]{"s", t.suelto});
            if (s != null && Math.min(s.distance(pos), s.distance(medio)) <= RADIO_BOTIN) {
                return cogerSuelto(w, store, t, t.suelto) || volverVaciaV(t);
            }
            return false;
        }
        if (t.presa != null) {
            Vector3d s = posDe(store, new Object[]{"p", t.presa});
            if (s != null && Math.min(s.distance(pos), s.distance(medio)) <= RADIO_ARPON) {
                arponazo(w, store, t, t.presa);
                return true;
            }
        }
        return false;
    }

    private static boolean volverVaciaV(Tiro t) {
        volverVacia(t);
        return true;
    }

    private static boolean morderCaja(World w, Store<EntityStore> store, Tiro t, Cajas.Caja caja) {
        Vector3d donde = caja.pos == null ? new Vector3d(t.mundo) : new Vector3d(caja.pos).add(0, 0.5 * Cajas.ESCALA, 0);
        if (!Cajas.recoger(w, caja)) {
            return false;
        }
        enganches++;
        volver(w, store, t, caja.item, combo(w, caja.n), null, Cajas.MODELO_CAJA, 0.8f, donde, P_MADERA);
        return true;
    }

    static final double COMBO_S = 5, COMBO_MAX = 3;
    private static final Map<World, double[]> COMBO = new java.util.concurrent.ConcurrentHashMap<>();
    static volatile int combosMax;

    static int combo(World w, int n) {
        double[] c = COMBO.computeIfAbsent(w, k -> new double[]{0, 0});
        double ahora = System.nanoTime() / 1e9;
        c[0] = ahora - c[1] <= COMBO_S ? c[0] + 1 : 1;
        c[1] = ahora;
        double mult = Math.min(COMBO_MAX, 1 + 0.5 * (c[0] - 1));
        combosMax = Math.max(combosMax, (int) c[0]);
        if (c[0] >= 2) {
            String m = mult == Math.floor(mult) ? String.valueOf((int) mult) : String.format(java.util.Locale.ROOT, "%.1f", mult).replace('.', ',');
            Combustible.avisoTren(w, false, T.r("hsgancho.combo", "n", (int) c[0]), T.r("hsgancho.combo.sub", "m", m));
        }
        return Math.max(1, (int) Math.round(n * mult));
    }

    private static boolean momento(World w, Store<EntityStore> store, Tiro t, Vector3d pos, Vector3d medio) {
        double radio = Ajustes.radioEnganche * 0.8;
        Object[] q = TrenCubi.enganchar(w, pos, radio);
        if (q == null) {
            q = TrenCubi.enganchar(w, medio, radio);
        }
        if (q == null) {
            return false;
        }
        enganches++;
        volver(w, store, t, (String) q[0], combo(w, Inventos.alVuelo(w, store, new Vector3d(pos), (String) q[0], (int) q[1], t.dueno)), null, Mejoras.ROCA, 3f, new Vector3d(pos), P_ROCA);
        return true;
    }

    private static void arponazo(World w, Store<EntityStore> store, Tiro t, Ref<EntityStore> presa) {
        enganches++;
        Vector3d donde = posDe(store, new Object[]{"p", presa});
        arponear(w, store, t.dueno, presa);
        if (donde != null) {
            particula(store, P_CHISPAS, donde, null);
            sonar3d(store, SND_MUERDE, donde);
        }
        volverVacia(t);
    }

    private static void morder(World w, Store<EntityStore> store, Tiro t, Montones.Monton m) {
        int n = m.quitar(t.grua ? 1 : Ajustes.itemsDe(t.dueno));
        if (n <= 0) {
            fallos++;
            volverVacia(t);
            return;
        }
        if (t.grua) {
            tironesGrua++;
        } else {
            enganches++;
            TrenCubi.evento(w, "monton");
        }
        Object[] b = m.dar(n);
        t.oroPrevio = sortearOro(t);
        int trae = (int) b[1] * (t.oroPrevio >= 0 ? ORO_MULT : 1);
        volver(w, store, t, (String) b[0], Inventos.tiron(w, store, m, (String) b[0], trae, t.dueno, t.grua), null, m.pieza(), m.escalaPieza(), new Vector3d(m.centro),
                m.madera() ? P_MADERA : P_ROCA);
    }

    private static boolean cogerSuelto(World w, Store<EntityStore> store, Tiro t, Ref<EntityStore> suelto) {
        ItemComponent ic = suelto == null || !suelto.isValid() ? null : store.getComponent(suelto, ItemComponent.getComponentType());
        ItemStack pila = ic == null ? null : ic.getItemStack();
        if (pila == null || ItemStack.isEmpty(pila)) {
            return false;
        }
        Vector3d donde = posDe(store, new Object[]{"s", suelto});
        quitar(store, suelto);
        if (t.grua) {
            tironesGrua++;
        } else {
            enganches++;
            botines++;
        }
        volver(w, store, t, pila.getItemId(), pila.getQuantity(), pila, Mejoras.ROCA, 1.2f, donde, P_FALLO);
        if (!t.grua) {
            TrenCubi.evento(w, "botin");
        }
        return true;
    }

    private static void volver(World w, Store<EntityStore> store, Tiro t, String item, int n, ItemStack pila, String pieza, float escala,
                               Vector3d agarre, String particula) {
        t.fase = Fase.MUERDE;
        t.tFase = 0;
        t.tVuelta = 0;
        t.item = item;
        t.n = n;
        t.pila = pila;
        t.vacia = false;
        t.mon = null;
        t.caja = null;
        t.presa = null;
        t.suelto = null;
        t.agarre.set(agarre != null ? agarre : t.mundo);
        t.escalaCarga = escala;
        t.pieza = pieza;
        if (t.grua) {
            t.agarre.add(0, Grua.GARRA_SOBRE, 0);
        }
        if (pieza != null && t.carga == null) {
            t.carga = Modelos.crear(store, pieza, new Vector3d(t.agarre).add(0, t.grua ? -Grua.GARRA_CARGA : -0.35, 0), 0f, (float) Math.atan2(-t.vel.x, -t.vel.z),
                    escala, true);
            if (t.carga != null) {
                cargas++;
            }
        }
        if (particula != null) {
            particula(store, particula, t.agarre, null);
        }
        particula(store, P_CHISPAS, t.agarre, null);
        sonar3d(store, SND_MUERDE, t.agarre);
        if (t.grua) {
            Grua.tiron(w);
            Vector3d g = Grua.puntaDe(w);
            if (g != null) {
                sonar3d(store, SND_RECOGE_3D, g);
            }
        } else {
            sonar(w, store, t.dueno, SND_RECOGE);
        }
        tironDeOro(w, store, t);
        if (Ajustes.traza) {
            Bloques.log("[HS_TrenGancho] traza: muerde en " + t.agarre + ", vuelve con " + t.n + " " + item);
        }
    }

    static final double ORO_BASE = 0.04, ORO_NIVEL = 0.025;
    static final int ORO_MULT = 3, ESTRENO_TIRONES = 3;
    private static final Map<UUID, Integer> ESTRENO = new java.util.concurrent.ConcurrentHashMap<>();
    static volatile int tironesOro;

    static double probOro(UUID u) {
        return ORO_BASE + ORO_NIVEL * Mejoras.nivel(u);
    }

    static void estrenar(UUID u) {
        if (u != null) {
            ESTRENO.put(u, ESTRENO_TIRONES);
        }
    }

    private static int sortearOro(Tiro t) {
        if (t.grua || t.dueno == null) {
            return -1;
        }
        int e = ESTRENO.getOrDefault(t.dueno, 0);
        if (e <= 0 && java.util.concurrent.ThreadLocalRandom.current().nextDouble() >= probOro(t.dueno)) {
            return -1;
        }
        if (e > 0) {
            ESTRENO.put(t.dueno, e - 1);
        }
        return e;
    }

    private static void tironDeOro(World w, Store<EntityStore> store, Tiro t) {
        Integer previo = t.oroPrevio;
        t.oroPrevio = null;
        if (t.grua || t.dueno == null || t.item == null || t.n <= 0 || t.pila != null) {
            return;
        }
        int e = previo != null ? previo : sortearOro(t);
        if (e < 0) {
            return;
        }
        if (previo == null) {
            t.n *= ORO_MULT;
        }
        tironesOro++;
        for (int i = 0; i < 3; i++) {
            particula(store, P_CHISPAS, new Vector3d(t.agarre).add(0, 0.3 * i, 0), null);
        }
        particula(store, Mesa.PARTICULAS_MEJORA, t.agarre, null);
        Pulido.sonido3d(store, Pulido.SND_COMPRA, t.agarre);
        try {
            PlayerRef pr = Universe.get().getPlayer(t.dueno);
            if (pr != null) {
                com.hubsocial.tren.Avisos.mostrar(pr, null, T.resolver(T.r("hsgancho.oro"), pr), T.resolver(T.r(e > 0 ? "hsgancho.oro.estreno" : "hsgancho.oro.sub", "n", t.n, "quedan", Math.max(0, e - 1)), pr), false);
            }
        } catch (Throwable ignorado) {
        }
    }

    private static void volverVacia(Tiro t) {
        t.fase = Fase.VUELTA;
        t.tFase = 0;
        t.tVuelta = 0;
        t.vacia = true;
        t.mon = null;
        t.caja = null;
        t.presa = null;
        t.suelto = null;
    }

    private static void sonar(World w, Store<EntityStore> store, UUID dueno, String id) {
        try {
            Ref<EntityStore> r = w.getEntityRef(dueno);
            PlayerRef pr = r == null || !r.isValid() ? null : store.getComponent(r, PlayerRef.getComponentType());
            if (pr != null) {
                SoundUtil.playSoundEvent2dToPlayer(pr, id, SoundCategory.SFX);
            }
        } catch (Throwable ignorado) {
        }
    }

    private static void sonarDisparo(World w, Store<EntityStore> store, UUID dueno, Vector3d p) {
        sonar(w, store, dueno, SND_DISPARO_LOCAL);
        try {
            Ref<EntityStore> yo = w.getEntityRef(dueno);
            Integer i = SONIDOS.computeIfAbsent(SND_DISPARO, k -> {
                try {
                    int x = SoundEvent.getAssetMap().getIndex(k);
                    return x == Integer.MIN_VALUE ? -1 : x;
                } catch (Throwable e) {
                    return -1;
                }
            });
            if (i >= 0) {
                SoundUtil.playSoundEvent3d(i, SoundCategory.SFX, p.x, p.y, p.z, r -> yo == null || !yo.equals(r), store);
            }
        } catch (Throwable ignorado) {
        }
    }

    private static void sonar3d(Store<EntityStore> store, String id, Vector3d p) {
        try {
            Integer i = SONIDOS.computeIfAbsent(id, k -> {
                try {
                    int x = SoundEvent.getAssetMap().getIndex(k);
                    return x == Integer.MIN_VALUE ? -1 : x;
                } catch (Throwable e) {
                    return -1;
                }
            });
            if (i >= 0) {
                SoundUtil.playSoundEvent3d(i, SoundCategory.SFX, p.x, p.y, p.z, store);
            }
        } catch (Throwable ignorado) {
        }
    }

    private static void particula(Store<EntityStore> store, String id, Vector3d p, List<Ref<EntityStore>> a) {
        if (p == null || (a != null && a.isEmpty())) {
            return;
        }
        try {
            if (a == null) {
                ParticleUtil.spawnParticleEffect(id, new Vector3d(p), store);
            } else {
                ParticleUtil.spawnParticleEffect(id, new Vector3d(p), a, store);
            }
        } catch (Throwable ignorado) {
        }
    }

    private static List<Ref<EntityStore>> otros(World w, UUID dueno) {
        List<Ref<EntityStore>> l = new ArrayList<>();
        for (PlayerRef pr : w.getPlayerRefs()) {
            Ref<EntityStore> r = pr.getReference();
            if (r != null && r.isValid() && !pr.getUuid().equals(dueno)) {
                l.add(r);
            }
        }
        return l;
    }

    private static void actualizarFuera(World w, Store<EntityStore> store, List<Tiro> tiros) {
        int idx = indiceFuera();
        if (idx < 0) {
            return;
        }
        Map<UUID, Integer> cuenta = new HashMap<>();
        for (Tiro t : tiros) {
            if (!t.grua && t.fuera()) {
                cuenta.merge(t.dueno, 1, Integer::sum);
            }
        }
        for (PlayerRef pr : w.getPlayerRefs()) {
            try {
                UUID u = pr.getUuid();
                int n = Math.min(MAX_IDAS, cuenta.getOrDefault(u, 0));
                Integer antes = FUERA.get(u);
                if (antes != null && antes == n) {
                    continue;
                }
                Ref<EntityStore> r = pr.getReference();
                EntityStatMap sm = r == null || !r.isValid() ? null : store.getComponent(r, EntityStatMap.getComponentType());
                if (sm != null && sm.get(idx) != null) {
                    sm.setStatValue(idx, n);
                    FUERA.put(u, n);
                }
            } catch (Throwable ignorado) {
            }
        }
    }

    private static int indiceFuera() {
        int i = indiceFuera;
        if (i == Integer.MIN_VALUE) {
            try {
                i = EntityStatType.getAssetMap().getIndex(STAT_FUERA);
            } catch (Throwable t) {
                i = -1;
            }
            if (i == Integer.MIN_VALUE) {
                i = -1;
            }
            indiceFuera = i;
        }
        return i;
    }

    private static void previa(World w, Store<EntityStore> store, List<Tiro> tiros, double dt) {
        double[] acum = PREVIA.computeIfAbsent(w, k -> new double[1]);
        acum[0] += dt;
        if (acum[0] < PREVIA_CADA) {
            return;
        }
        acum[0] = 0;
        boolean hay = (Montones.POR_MUNDO.get(w) != null && !Montones.POR_MUNDO.get(w).isEmpty())
                || (Cajas.POR_MUNDO.get(w) != null && !Cajas.POR_MUNDO.get(w).isEmpty())
                || enemigos(store).stream().anyMatch(e -> volador(store, e));
        if (!hay) {
            return;
        }
        for (PlayerRef pr : w.getPlayerRefs()) {
            try {
                Ref<EntityStore> r = pr.getReference();
                if (r == null || !r.isValid()) {
                    continue;
                }
                ItemStack mano = InventoryComponent.getItemInHand(store, r);
                if (mano == null || ItemStack.isEmpty(mano) || !Variante.esGancho(mano.getItemId())) {
                    continue;
                }
                int idas = 0;
                for (Tiro t : tiros) {
                    if (t.dueno.equals(pr.getUuid()) && !t.grua && t.fase == Fase.IDA) {
                        idas++;
                    }
                }
                if (idas >= MAX_IDAS) {
                    continue;
                }
                Vector3d[] od = mirada(store, r);
                if (od == null) {
                    continue;
                }
                Object e = elegir(w, store, pr.getUuid(), od[0], od[1], false);
                Vector3d p = posDe(store, e);
                if (p != null) {
                    particula(store, P_FIJADO, p.add(0, 0.6, 0), List.of(r));
                }
            } catch (Throwable ignorado) {
            }
        }
    }

    private static Vector3d[] mirada(Store<EntityStore> store, Ref<EntityStore> r) {
        HeadRotation cabeza = store.getComponent(r, HeadRotation.getComponentType());
        TransformComponent tc = store.getComponent(r, TransformComponent.getComponentType());
        ModelComponent mc = store.getComponent(r, ModelComponent.getComponentType());
        if (cabeza == null || tc == null) {
            return null;
        }
        double yaw = cabeza.getRotation().y, pitch = cabeza.getRotation().x, cp = Math.cos(pitch);
        Vector3d dir = new Vector3d(-cp * Math.sin(yaw), Math.sin(pitch), -cp * Math.cos(yaw)).normalize();
        double ojo = mc == null || mc.getModel() == null ? 1.6 : mc.getModel().getEyeHeight();
        Vector3d derecha = new Vector3d(Math.cos(yaw), 0, -Math.sin(yaw));
        Vector3d o = new Vector3d(tc.getPosition()).add(0, ojo - 0.2, 0).add(new Vector3d(dir).mul(0.7)).add(derecha.mul(0.25));
        return new Vector3d[]{o, dir};
    }

    private static Ref<EntityStore> crearPunta(World w, Store<EntityStore> st, String modelo, Vector3d p, Vector3d dir, Ref<EntityStore> ancla,
                                               String nodo) {
        try {
            ModelAsset a = ModelAsset.getAssetMap().getAsset(modelo);
            if (a == null) {
                a = ModelAsset.getAssetMap().getAsset(MODELO_IDA);
            }
            if (a == null) {
                Bloques.aviso("[HS_TrenGancho] Falta el ModelAsset " + modelo + ": sin gancho", null);
                return null;
            }
            float yaw = (float) Math.atan2(-dir.x, -dir.z), pitch = (float) Math.asin(Math.max(-1, Math.min(1, dir.y)));
            Rotation3f rot = new Rotation3f(pitch, yaw, 0f);
            Holder<EntityStore> h = st.getRegistry().newHolder();
            h.addComponent(NetworkId.getComponentType(), new NetworkId(st.getExternalData().takeNextNetworkId()));
            h.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(p), rot));
            h.addComponent(ModelComponent.getComponentType(), new ModelComponent(Model.createScaledModel(a, 1.0f)));
            h.addComponent(HeadRotation.getComponentType(), new HeadRotation(rot));
            h.ensureComponent(UUIDComponent.getComponentType());
            h.ensureComponent(Intangible.getComponentType());
            h.addComponent(EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
            int cuerda = indiceCuerda();
            if (ancla != null && ancla.isValid() && cuerda >= 0) {
                try {
                    h.addComponent(BeamComponent.getComponentType(),
                            new BeamComponent(AttachedBeam.toEntity(cuerda, ESCALA_CUERDA, null, ancla, nodo)));
                } catch (Throwable sinCuerda) {
                    Bloques.aviso("[HS_TrenGancho] Gancho sin cuerda", sinCuerda);
                }
            }
            Ref<EntityStore> r = st.addEntity(h, AddReason.SPAWN);
            return r != null && r.isValid() ? r : null;
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo crear la punta del gancho", t);
            return null;
        }
    }

    private static int indiceCuerda() {
        int i = indiceCuerda;
        if (i == Integer.MIN_VALUE) {
            try {
                i = Beam.getAssetMap().getIndex(CUERDA);
            } catch (Throwable t) {
                i = -1;
            }
            if (i == Integer.MIN_VALUE) {
                i = -1;
            }
            indiceCuerda = i;
        }
        return i;
    }

    private static void quitar(Store<EntityStore> store, Ref<EntityStore> r) {
        try {
            if (r != null && r.isValid()) {
                store.removeEntity(r, RemoveReason.REMOVE);
            }
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo quitar una entidad del gancho", t);
        }
    }

    static void entregar(World w, Store<EntityStore> store, UUID dueno, String item, int n) {
        if (item == null || n <= 0) {
            return;
        }
        ItemStack pila;
        try {
            pila = new ItemStack(item, n);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo dar " + item, t);
            return;
        }
        entregarPila(w, store, dueno, pila);
    }

    private static final Map<UUID, List<ItemStack>> PENDIENTE = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> PENDIENTE_DESDE = new ConcurrentHashMap<>(), AVISO_LLENO = new ConcurrentHashMap<>();
    static final int MAX_PENDIENTE = 64;
    static final long CADUCA_MS = 3_600_000L, AVISO_LLENO_MS = 6_000L;
    static volatile int guardados;

    private static ItemStack meter(Store<EntityStore> st, Ref<EntityStore> rd, ItemStack pila) {
        if (rd == null || !rd.isValid() || st.getComponent(rd, DeathComponent.getComponentType()) != null) {
            return pila;
        }
        try {
            CombinedItemContainer inv = InventoryComponent.getCombined(st, rd, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            if (inv == null) {
                return pila;
            }
            ItemStack resto = inv.addItemStack(pila).getRemainder();
            return resto == null || ItemStack.isEmpty(resto) ? null : resto;
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo dar " + pila.getItemId(), t);
            return pila;
        }
    }

    static void limpiarPendientes() {
        PENDIENTE.clear();
        PENDIENTE_DESDE.clear();
        AVISO_LLENO.clear();
    }

    private static void guardar(UUID dueno, ItemStack s) {
        if (dueno == null || s == null || ItemStack.isEmpty(s)) {
            return;
        }
        List<ItemStack> l = PENDIENTE.computeIfAbsent(dueno, k -> new ArrayList<>());
        synchronized (l) {
            if (l.size() < MAX_PENDIENTE) {
                l.add(s);
                guardados++;
            }
        }
        PENDIENTE_DESDE.put(dueno, System.currentTimeMillis());
    }

    private static void avisarLleno(PlayerRef pr) {
        long ahora = System.currentTimeMillis();
        Long antes = AVISO_LLENO.get(pr.getUuid());
        if (antes == null || ahora - antes >= AVISO_LLENO_MS) {
            AVISO_LLENO.put(pr.getUuid(), ahora);
            pr.sendMessage(T.t("hsgancho.chat.inventarioLleno"));
        }
    }

    static void repartirPendientes(World w) {
        if (PENDIENTE.isEmpty()) {
            return;
        }
        long ahora = System.currentTimeMillis();
        PENDIENTE_DESDE.entrySet().removeIf(e -> {
            if (ahora - e.getValue() > CADUCA_MS) {
                PENDIENTE.remove(e.getKey());
                return true;
            }
            return false;
        });
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        for (PlayerRef pr : w.getPlayerRefs()) {
            List<ItemStack> l = PENDIENTE.get(pr.getUuid());
            if (l == null) {
                continue;
            }
            Ref<EntityStore> r = pr.getReference();
            if (r != null && r.isValid() && st.getComponent(r, DeathComponent.getComponentType()) != null) {
                PENDIENTE.remove(pr.getUuid(), l);
                PENDIENTE_DESDE.remove(pr.getUuid());
                continue;
            }
            boolean dado = false, queda;
            synchronized (l) {
                for (int i = 0; i < l.size(); i++) {
                    ItemStack resto = meter(st, r, l.get(i));
                    if (resto != l.get(i)) {
                        dado = true;
                    }
                    if (resto == null) {
                        l.remove(i--);
                    } else {
                        l.set(i, resto);
                    }
                }
                queda = !l.isEmpty();
            }
            if (!queda) {
                PENDIENTE.remove(pr.getUuid(), l);
                PENDIENTE_DESDE.remove(pr.getUuid());
            }
            if (dado) {
                pr.sendMessage(T.t(queda ? "hsgancho.chat.llegaParte" : "hsgancho.chat.llegaTodo"));
            }
        }
    }

    static boolean muerto(World w) {
        try {
            return w == null || (!w.isAlive() && Universe.get().getWorld(w.getName()) != w);
        } catch (Throwable t) {
            return false;
        }
    }

    static void purgarMundos() {
        for (World w : new ArrayList<>(TIROS.keySet())) {
            if (!muerto(w)) {
                continue;
            }
            TIROS.remove(w);
        }
        MARCO.keySet().removeIf(Gancho::muerto);
        PREVIA.keySet().removeIf(Gancho::muerto);
        PEDIDOS.keySet().removeIf(st -> {
            try {
                return muerto(st.getExternalData().getWorld());
            } catch (Throwable t) {
                return true;
            }
        });
        Montones.olvidar();
        Cajas.olvidar();
        Grua.olvidar();
    }

    private static void entregarO(World w, Store<EntityStore> store, UUID dueno, String item, int n, ItemStack pila) {
        Ref<EntityStore> rd = w.getEntityRef(dueno);
        if (rd == null || !rd.isValid()) {
            try {
                PlayerRef otro = Universe.get().getPlayer(dueno);
                Ref<EntityStore> ro = otro == null ? null : otro.getReference();
                World w2 = ro == null || !ro.isValid() ? null : ro.getStore().getExternalData().getWorld();
                if (w2 != null && w2 != w) {
                    w2.execute(() -> entregarO(w2, w2.getEntityStore().getStore(), dueno, item, n, pila));
                    return;
                }
            } catch (Throwable ignorado) {
            }
        }
        if (pila != null) {
            entregarPila(w, store, dueno, pila);
        } else if (item != null && n > 0) {
            entregar(w, store, dueno, item, n);
        }
    }

    static void entregarPila(World w, Store<EntityStore> store, UUID dueno, ItemStack pila) {
        if (pila == null || ItemStack.isEmpty(pila)) {
            return;
        }
        entregas++;
        Ref<EntityStore> rd = w.getEntityRef(dueno);
        PlayerRef pr = rd != null && rd.isValid() ? store.getComponent(rd, PlayerRef.getComponentType()) : null;
        if (pr == null && rd != null && rd.isValid()) {
            ENTREGADO_SIN_JUGADOR.merge(dueno, pila.getQuantity(), Integer::sum);
            return;
        }
        ItemStack resto = pr == null ? pila : meter(store, rd, pila);
        if (resto != null) {
            guardar(dueno, resto);
            if (pr != null && store.getComponent(rd, DeathComponent.getComponentType()) == null) {
                avisarLleno(pr);
            }
        }
    }

    static List<Ref<EntityStore>> sueltos(Store<EntityStore> store) {
        List<Ref<EntityStore>> out = new ArrayList<>();
        store.forEachChunk(ItemComponent.getComponentType(), (chunk, cb) -> {
            for (int i = 0; i < chunk.size(); i++) {
                out.add(chunk.getReferenceTo(i));
            }
        });
        return out;
    }

    private static List<Ref<EntityStore>> sueltosFuera(World w, Store<EntityStore> store) {
        List<Ref<EntityStore>> l = sueltos(store);
        AccesoTren.Estado t = AccesoTren.de(w);
        if (t == null) {
            return l;
        }
        double ejeZ = t.ez();
        l.removeIf(r -> {
            TransformComponent tc = r == null || !r.isValid() ? null : store.getComponent(r, TransformComponent.getComponentType());
            if (tc == null) {
                return true;
            }
            Vector3d q = tc.getPosition();
            double rx = q.x - t.x(), rz = q.z - ejeZ, ry = q.y - t.ey();
            return rx >= Grua.TREN_X0 && rx <= Grua.TREN_X1 && Math.abs(rz) <= Grua.TREN_Z && ry >= Grua.TREN_Y0 && ry <= Grua.TREN_Y1;
        });
        return l;
    }

    private static List<Ref<EntityStore>> enemigos(Store<EntityStore> store) {
        List<Ref<EntityStore>> out = new ArrayList<>();
        store.forEachChunk(NPCEntity.getComponentType(), (chunk, cb) -> {
            for (int i = 0; i < chunk.size(); i++) {
                if (chunk.getComponent(i, DeathComponent.getComponentType()) == null
                        && chunk.getComponent(i, com.hypixel.hytale.server.core.entity.Frozen.getComponentType()) == null) {
                    out.add(chunk.getReferenceTo(i));
                }
            }
        });
        return out;
    }

    private static Ref<EntityStore> cercano(Store<EntityStore> store, List<Ref<EntityStore>> lista, Vector3d pos, Vector3d antes, double r,
                                            double dy) {
        Ref<EntityStore> mejor = null;
        double md = r * r;
        Vector3d medio = new Vector3d(pos).add(antes).mul(0.5);
        for (Ref<EntityStore> e : lista) {
            if (e == null || !e.isValid()) {
                continue;
            }
            TransformComponent tc = store.getComponent(e, TransformComponent.getComponentType());
            if (tc == null) {
                continue;
            }
            Vector3d c = new Vector3d(tc.getPosition()).add(0, dy, 0);
            double d = Math.min(c.distanceSquared(pos), c.distanceSquared(medio));
            if (d < md) {
                md = d;
                mejor = e;
            }
        }
        return mejor;
    }

    private static void arponear(World w, Store<EntityStore> store, UUID dueno, Ref<EntityStore> presa) {
        AccesoTren.Estado t = AccesoTren.de(w);
        Ref<EntityStore> rd = w.getEntityRef(dueno);
        TransformComponent tp = store.getComponent(presa, TransformComponent.getComponentType());
        TransformComponent td = rd == null || !rd.isValid() ? null : store.getComponent(rd, TransformComponent.getComponentType());
        if (t == null || tp == null || td == null) {
            return;
        }
        Vector3d pd = td.getPosition();
        Boolean colgado = TrenCubi.arponear(w, presa, pd.x, tp.getPosition().z,
                volador(store, presa) ? ARPON_SEGUNDOS + 1.5 : ARPON_SEGUNDOS);
        if (colgado != null) {
            if (!colgado) {
                return;
            }
            Pulido.tinte(store, presa, ATURDIDO, true);
            arponazos++;
            TransformComponent tn = store.getComponent(presa, TransformComponent.getComponentType());
            if (tn != null) {
                particula(store, "Block_Build_Generic_Dust", tn.getPosition(), null);
                if (volador(store, presa)) {
                    var n = store.getComponent(presa, com.hypixel.hytale.server.npc.components.NPCComponent.getComponentType());
                    sonar3d(store, n.getRoleName().startsWith("Scarak") ? "SFX_Scarak_Seeker_Hurt" : "SFX_Spirit_Root_Hurt", tn.getPosition());
                }
            }
            TrenCubi.evento(w, "arpon");
            return;
        }
        double lado = Math.signum(tp.getPosition().z - t.ez());
        if (lado == 0) {
            lado = 1;
        }
        Vector3d destino = new Vector3d(pd.x + (t.enMarcha() ? 3 : 0), t.ey() + 0.3, t.ez() + lado * 5.8);
        try {
            tp.setPosition(destino);
            Velocity v = store.getComponent(presa, Velocity.getComponentType());
            if (v != null) {
                v.set(0, 0, 0);
            }
        } catch (Throwable e) {
            Bloques.aviso("[HS_TrenGancho] Arpon: no se pudo mover al enemigo", e);
            return;
        }
        Pulido.tinte(store, presa, ATURDIDO, true);
        arponazos++;
        particula(store, "Block_Build_Generic_Dust", destino, null);
        TrenCubi.evento(w, "arpon");
    }

    static boolean lanzarGrua(World w, Store<EntityStore> st, Montones.Monton m, Ref<EntityStore> suelto, UUID dueno, Vector3d desde,
                              Ref<EntityStore> brazo) {
        if (st.isProcessing() || dueno == null || desde == null || brazo == null || !brazo.isValid()) {
            return false;
        }
        Tiro t = new Tiro(dueno);
        t.grua = true;
        if (m != null && m.vivo()) {
            t.mon = m;
        } else if (suelto != null && suelto.isValid()) {
            t.suelto = suelto;
        } else {
            return false;
        }
        Vector3d obj = posObjetivo(st, t);
        if (obj == null) {
            return false;
        }
        Vector3d dir = new Vector3d(obj).sub(desde);
        if (dir.lengthSquared() < 1e-6) {
            dir.set(0, -1, 0);
        }
        dir.normalize();
        double px = pivoteX(w);
        t.pxFijo = px;
        t.rel.set(desde.x - px, desde.y, desde.z);
        t.origenRel.set(t.rel);
        t.vel.set(dir).mul(VEL_GRUA);
        t.mundo.set(desde);
        t.antes.set(desde);
        t.punta = crearPunta(w, st, Grua.GARRA_ABIERTA, desde, new Vector3d(dir.x, 0, dir.z).lengthSquared() > 1e-6
                ? new Vector3d(dir.x, 0, dir.z).normalize() : new Vector3d(0, 0, -1), brazo, Grua.NODO);
        if (t.punta == null) {
            return false;
        }
        t.garra = Grua.GARRA_ABIERTA;
        TIROS.computeIfAbsent(w, k -> new ArrayList<>()).add(t);
        sonar3d(st, SND_GRUA, desde);
        return true;
    }

    private static void garra(Store<EntityStore> store, Tiro t) {
        if (t.punta == null || !t.punta.isValid()) {
            return;
        }
        String g = switch (t.fase) {
            case IDA -> Grua.GARRA_ABIERTA;
            case MUERDE -> t.tFase < 0.06 ? Grua.GARRA_MEDIA : Grua.GARRA_CERRADA;
            case VUELTA -> t.vacia ? Grua.GARRA_MEDIA : Grua.GARRA_CERRADA;
            case POP -> t.tFase < 0.1 ? Grua.GARRA_MEDIA : Grua.GARRA_ABIERTA;
        };
        if (!g.equals(t.garra)) {
            t.garra = g;
            Modelos.cambiarModelo(store, t.punta, g);
        }
    }

    static void entregarDeposito(World w, Store<EntityStore> store, UUID dueno, String item, int n, ItemStack pila) {
        entregarO(w, store, dueno, item, n, pila);
    }

    static boolean tironGruaSuelto(World w, Store<EntityStore> store, Ref<EntityStore> suelto, UUID dueno) {
        if (suelto == null || !suelto.isValid() || store.isProcessing()) {
            return false;
        }
        ItemComponent ic = store.getComponent(suelto, ItemComponent.getComponentType());
        TransformComponent tc = store.getComponent(suelto, TransformComponent.getComponentType());
        ItemStack pila = ic == null ? null : ic.getItemStack();
        if (pila == null || ItemStack.isEmpty(pila) || tc == null) {
            return false;
        }
        Vector3d desde = new Vector3d(tc.getPosition()).add(0, 0.5, 0);
        quitar(store, suelto);
        tironesGrua++;
        vueltaDirecta(w, store, dueno, pila.getItemId(), pila.getQuantity(), pila, desde, Mejoras.ROCA, 1.2f);
        return true;
    }

    static boolean tironGrua(World w, Store<EntityStore> store, Montones.Monton m, UUID dueno) {
        int n = m.quitar(1);
        if (n <= 0) {
            return false;
        }
        Object[] b = m.dar(n);
        tironesGrua++;
        vueltaDirecta(w, store, dueno, (String) b[0], Inventos.tiron(w, store, m, (String) b[0], (int) b[1], dueno, true), null, new Vector3d(m.centro).add(0, 1, 0), m.pieza(), m.escalaPieza());
        return true;
    }

    private static void vueltaDirecta(World w, Store<EntityStore> store, UUID dueno, String item, int n, ItemStack pila, Vector3d desde,
                                      String pieza, float escala) {
        if (store.isProcessing()) {
            entregarO(w, store, dueno, item, n, pila);
            return;
        }
        Vector3d mano = manoDe(w, store, dueno);
        Vector3d dir = mano == null ? new Vector3d(0, 1, 0) : new Vector3d(desde).sub(mano);
        if (dir.lengthSquared() < 1e-6) {
            dir.set(0, 1, 0);
        }
        dir.normalize();
        Tiro t = new Tiro(dueno);
        double px = pivoteX(w);
        t.marcoTren = enTren(w, store, dueno);
        t.pxFijo = px;
        t.rel.set(desde.x - px, desde.y, desde.z);
        t.origenRel.set(t.rel);
        t.vel.set(dir);
        t.mundo.set(desde);
        t.antes.set(desde);
        t.punta = crearPunta(w, store, Variante.modeloIda(), desde, dir, w.getEntityRef(dueno), NODO_MANO);
        if (t.punta == null) {
            entregarO(w, store, dueno, item, n, pila);
            return;
        }
        volver(w, store, t, item, n, pila, pieza, escala, desde, null);
        TIROS.computeIfAbsent(w, k -> new ArrayList<>()).add(t);
    }
}
