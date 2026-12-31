package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.NonSerialized;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.event.events.ecs.UseEntityEvent;
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.Interactable;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.modules.interaction.Interactions;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import org.joml.Vector3d;

final class Eleccion {
    record Carta(String id, String nombre, String efecto, String modelo, double ancho, double centroY, int tope) {
    }

    private static final String P = "HS_Gancho_Pide_", Y = "HS_Gancho_Yunque_";
    static final List<Carta> CARTAS = List.of(
            new Carta("motor", "Pistón caliente", "El tren corre un 8 % más", Y + "Motor", 0, 0, 5),
            new Carta("honda", "Presión a tope", "El tren corre un 6 % más y salta más", Y + "Caldera", 0, 0, 4),
            new Carta("lento", "Garra fina", "Un 10 % más de botín y alcance", P + "Ingredient_Charcoal", 0.477, 0.051, 5),
            new Carta("brazo", "Brazo largo", "El gancho llega un 15 % más lejos", Variante.MESA_B, 0, 0, 5),
            new Carta("cable", "Cable de acero", "El gancho va un 20 % más rápido", P + "Ingredient_Bar_Silver", 0.406, 0.047, 5),
            new Carta("doble", "Garra doble", "Cada tirón arranca 1 más", Y + "Carga", 0, 0, 2),
            new Carta("iman", "Imán", "El gancho atrapa desde más lejos", P + "Ingredient_Bar_Iron", 0.406, 0.047, 3),
            new Carta("botin", "Botín gordo", "Un 15 % más de material", P + "Ingredient_Bar_Gold", 0.406, 0.047, 5),
            new Carta("grua", "Grúa engrasada", "La grúa va un 20 % más rápida", "HS_Gancho_Grua", 0, 0, 3),
            new Carta("chapa", "Chapa de choque", "Los goblins salen volando antes", P + "Armor_Iron_Chest", 0.935, 0.008, 4),
            new Carta("muelles", "Muelles de acero", "El tren salta un 20 % más alto", P + "Ingredient_Bar_Copper", 0.406, 0.047, 3));
    static final Map<String, Integer> TIENE = new ConcurrentHashMap<>();

    static final double SEPARA = 1.65, ALTO = 1.45, CARTEL = 1.0, ANCHO = 0.85;
    static final float ESC_CARTEL = 0.5f;

    private static boolean dresina() {
        return Grua.X0 > -6;
    }

    private static double x() {
        return dresina() ? 0.5 : 4;
    }

    private static double sube() {
        return dresina() ? 0.2 : 0;
    }
    static final double CAE_S = 1.5, ESPERA_S = 18, FIN_S = 1.8;
    private static final int MEDIO_TUNEL = 95;
    private static final double DE_CARA = Math.PI / 2;
    private static final String USO_NULO = "Root_Carry_Dropped_Block", PISTA = "hsgancho.interactionHints.carta_";

    static final Map<World, Escena> ESCENAS = new ConcurrentHashMap<>();
    private static final Map<UUID, Escena> USABLES = new ConcurrentHashMap<>();
    private static int tramoVisto = -1;
    static volatile boolean pedida;

    static final class Pieza {
        final Carta c;
        Ref<EntityStore> ref, cartel;
        UUID id;
        String tinte;
        boolean sono, aterrizo, mira, polvo1, polvo2;
        double lum, chispa;
        Vector3d ult;

        Pieza(Carta c) {
            this.c = c;
        }
    }

    static final class Escena {
        final World w;
        final List<Pieza> piezas = new ArrayList<>();
        double t, elegidaEn = -1;
        int elegida = -1, aviso = 99;
        Vector3d base;

        Escena(World w) {
            this.w = w;
        }
    }

    private Eleccion() {
    }

    static int n(String id) {
        return TIENE.getOrDefault(id, 0);
    }

    static double multVelocidad() {
        return 1 + 0.08 * n("motor") + 0.06 * n("honda");
    }

    static double multDeposito() {
        return 1;
    }

    static double multConsumo() {
        return 1;
    }

    static double multAlcance() {
        return 1 + 0.15 * n("brazo") + 0.10 * n("lento");
    }

    static double multGancho() {
        return 1 + 0.2 * n("cable");
    }

    static double bonusBotin() {
        return 0.15 * n("botin") + 0.10 * n("lento");
    }

    static double multGrua() {
        return Math.pow(0.8, n("grua"));
    }

    static double multDano() {
        return Math.pow(0.88, n("chapa"));
    }

    private static void aplicar() {
        Ajustes.radioEnganche = 3.0 + n("iman");
        TrenCubi.muelles(1 + 0.2 * n("muelles") + 0.1 * n("honda"));
        Inventos.tren("chapa", multDano());
    }

    static void reiniciar() {
        TIENE.clear();
        tramoVisto = -1;
        aplicar();
    }

    static List<Carta> sortear() {
        List<Carta> l = new ArrayList<>();
        for (Carta c : CARTAS) {
            if (n(c.id()) < c.tope() && !(c.id().equals("grua") && MejorasTren.nivel(MejorasTren.GRUA) < 1)) {
                l.add(c);
            }
        }
        Collections.shuffle(l, ThreadLocalRandom.current());
        return l.subList(0, Math.min(3, l.size()));
    }

    static void alSegundo(World w, AccesoTren.Estado t) {
        int tramo = Mapa.tramo();
        if (tramo >= 6) {
            tramoVisto = tramo;
            pedida = false;
            return;
        }
        boolean fuera = tramo > 0 && Mapa.frontera != null && t.x() - 25 > Mapa.frontera[Math.min(tramo, Mapa.frontera.length) - 1] + MEDIO_TUNEL;
        if (tramoVisto < 0 || tramo < tramoVisto) {
            tramoVisto = tramo;
        } else if (tramo > tramoVisto && fuera) {
            tramoVisto = tramo;
            pedida = true;
        }
        if (pedida && !ESCENAS.containsKey(w) && !Boolean.TRUE.equals(Inventos.tren("cine", w))) {
            pedida = false;
            empezar(w);
        }
    }

    static Escena empezar(World w) {
        Vector3d b = base(w);
        List<Carta> l = sortear();
        if (b == null || l.isEmpty()) {
            return null;
        }
        Escena e = new Escena(w);
        e.base = b;
        l.forEach(c -> e.piezas.add(new Pieza(c)));
        ESCENAS.put(w, e);
        TrenCubi.evento(w, "eleccion");
        return e;
    }

    private static Vector3d base(World w) {
        double[] m = Gancho.marco(w);
        AccesoTren.Estado t = AccesoTren.de(w);
        return t == null ? null : new Vector3d((m == null ? t.x() : m[0]) + x(), (m == null || Double.isNaN(m[1]) ? t.ey() : m[1]) + sube(), t.ez());
    }

    static void procesar(World w, double dt) {
        Escena e = ESCENAS.get(w);
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (e == null || st.isProcessing()) {
            return;
        }
        if (AccesoTren.de(w) == null) {
            quitar(w);
            return;
        }
        e.t += dt;
        for (int i = 0; i < e.piezas.size(); i++) {
            Pieza p = e.piezas.get(i);
            if (p.ref == null && e.elegida < 0) {
                crear(e, st, p, i);
            }
            if (!p.sono && e.t > 0.55 + 0.12 * i) {
                p.sono = true;
                Vector3d q = new Vector3d(e.base).add(0, 0.1, z(e, i));
                Pulido.sonido3d(st, Pulido.SND_ENCAJE, q);
                Pulido.particulas(st, Pulido.FX_ENCAJE, q);
            }
            if (!p.aterrizo && e.elegida < 0 && e.t > CAE_S + 0.12 * i) {
                p.aterrizo = true;
                Pulido.particulas(st, Pulido.FX_CHISPAS, new Vector3d(e.base).add(0, ALTO - 0.3, z(e, i)));
            }
            if (p.cartel == null && e.elegida < 0 && e.t > CAE_S + 0.1 * i) {
                p.cartel = Pulido.crearRotulo(st, T.paraMundo(T.r("hsgancho.carta." + p.c.id() + ".nombre") + " \n "
                        + T.r("hsgancho.carta." + p.c.id() + ".efecto"), e.w), e.base, 0, 0.02f);
                Pulido.sonido3d(st, Pulido.SND_COGER, e.base);
            }
        }
        if (e.elegida < 0) {
            Inventos.tren("eleccionViva", w);
            if (e.t > CAE_S + 0.2) {
                mirada(e, st, dt, Gancho.velTren(w) < 1);
            }
            double queda = ESPERA_S - e.t;
            if (queda < 5 && queda > 0 && (int) Math.ceil(queda) < e.aviso) {
                e.aviso = (int) Math.ceil(queda);
                Pulido.sonido3d(st, Pulido.SND_TIC, new Vector3d(e.base).add(0, ALTO, 0));
            }
            if (e.t > ESPERA_S) {
                elegir(e, ThreadLocalRandom.current().nextInt(e.piezas.size()));
            }
        } else if (e.t - e.elegidaEn <= FIN_S) {
            festejo(e, st, dt);
        }
        if (e.elegida >= 0 && e.t - e.elegidaEn > FIN_S) {
            Vector3d q = new Vector3d(e.base).add(1.5, 1, 0);
            Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, q);
            Pulido.sonido3d(st, Pulido.SND_COMPRA, q);
            quitar(w);
        }
    }

    private static void mirada(Escena e, Store<EntityStore> st, double dt, boolean vale) {
        boolean[] mira = new boolean[e.piezas.size()];
        try {
            for (PlayerRef pr : e.w.getPlayerRefs()) {
                Ref<EntityStore> r = pr.getReference();
                if (!vale || r == null || !r.isValid()) {
                    continue;
                }
                TransformComponent tc = st.getComponent(r, TransformComponent.getComponentType());
                HeadRotation hr = st.getComponent(r, HeadRotation.getComponentType());
                if (tc == null || hr == null) {
                    continue;
                }
                double yaw = hr.getRotation().y, pitch = hr.getRotation().x, cp = Math.cos(pitch);
                Vector3d dir = new Vector3d(-cp * Math.sin(yaw), Math.sin(pitch), -cp * Math.cos(yaw));
                Vector3d ojo = new Vector3d(tc.getPosition()).add(0, 1.6, 0);
                int mejor = -1;
                double md = 0.8;
                for (int i = 0; i < e.piezas.size(); i++) {
                    Vector3d v = new Vector3d(e.base.x - ojo.x, e.base.y + ALTO - ojo.y, e.base.z + z(e, i) - ojo.z);
                    double t = v.dot(dir);
                    if (t < 0.3 || t > 12) {
                        continue;
                    }
                    double d = new Vector3d(v).sub(new Vector3d(dir).mul(t)).length();
                    if (d < md) {
                        md = d;
                        mejor = i;
                    }
                }
                if (mejor >= 0) {
                    mira[mejor] = true;
                }
            }
        } catch (Throwable t) {
            Pulido.aviso1("carta-mira", "Mirada de las cartas: " + t);
        }
        for (int i = 0; i < mira.length; i++) {
            Pieza p = e.piezas.get(i);
            p.lum = Math.max(0, Math.min(1, p.lum + (mira[i] ? 1 : -1) * dt * 6));
            if (mira[i] != p.mira) {
                p.mira = mira[i];
                Pulido.tinte(st, p.ref, Pulido.RESALTADO, mira[i]);
                if (mira[i]) {
                    Pulido.sonido3d(st, Pulido.SND_TIC, new Vector3d(e.base).add(0, ALTO, z(e, i)));
                }
            }
        }
    }

    private static void festejo(Escena e, Store<EntityStore> st, double dt) {
        double u = e.t - e.elegidaEn;
        for (int i = 0; i < e.piezas.size(); i++) {
            Pieza p = e.piezas.get(i);
            if (i == e.elegida) {
                p.chispa += dt;
                if (p.chispa > 0.14 && u < FIN_S * 0.85 && p.ult != null) {
                    p.chispa = 0;
                    Pulido.particulas(st, Pulido.FX_CHISPAS, p.ult);
                }
            } else {
                Vector3d suelo = new Vector3d(e.base).add(0, 0.2, z(e, i));
                if (!p.polvo1 && u > 0.05) {
                    p.polvo1 = true;
                    Pulido.particulas(st, Pulido.FX_ENCAJE, suelo);
                }
                if (!p.polvo2 && u > 0.55) {
                    p.polvo2 = true;
                    Pulido.particulas(st, Pulido.FX_ENCAJE, suelo);
                }
            }
        }
    }

    private static double z(Escena e, int i) {
        return (i - (e.piezas.size() - 1) / 2.0) * SEPARA;
    }

    private static double[] talla(Carta c) {
        if (c.ancho() > 0) {
            return new double[]{ANCHO / Math.max(c.ancho(), 0.5), c.centroY()};
        }
        double[] m = Yunque.medida(c.modelo());
        return m != null ? new double[]{ANCHO / m[0] * (c.id().equals("doble") ? 0.7 : 1), m[1]} : c.modelo().endsWith("_Grua") ? new double[]{0.17, 3.3} : new double[]{0.8, 0.4};
    }

    private static void crear(Escena e, Store<EntityStore> st, Pieza p, int i) {
        ModelAsset a = ModelAsset.getAssetMap().getAsset(p.c.modelo());
        if (a == null) {
            Pulido.aviso1("carta-" + i, "Falta el modelo " + p.c.modelo());
            return;
        }
        try {
            double[] k = talla(p.c);
            double r = 0.55 / k[0];
            p.id = UUID.randomUUID();
            Holder<EntityStore> h = st.getRegistry().newHolder();
            h.addComponent(NetworkId.getComponentType(), new NetworkId(st.getExternalData().takeNextNetworkId()));
            h.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(e.base).add(0, 12, z(e, i)), new Rotation3f(0f, 0f, 0f)));
            Model m = Model.createScaledModel(a, 1f).copyWithBoundingBox(new Box(-r, k[1] - r, -r, r, k[1] + r, r));
            h.addComponent(ModelComponent.getComponentType(), new ModelComponent(m));
            h.addComponent(BoundingBox.getComponentType(), new BoundingBox(m.getBoundingBox()));
            h.addComponent(EntityScaleComponent.getComponentType(), new EntityScaleComponent((float) k[0]));
            h.addComponent(UUIDComponent.getComponentType(), new UUIDComponent(p.id));
            h.ensureComponent(Interactable.getComponentType());
            Interactions u = new Interactions(Map.of(InteractionType.Use, USO_NULO));
            u.setInteractionHint(PISTA + p.c.id());
            h.addComponent(Interactions.getComponentType(), u);
            h.addComponent(EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
            USABLES.put(p.id, e);
            p.ref = st.addEntity(h, AddReason.SPAWN);
        } catch (Throwable t) {
            Pulido.aviso1("carta-crear", "No se pudo crear una mejora para elegir: " + t);
        }
    }

    static void alPulsar(Escena e, UUID id) {
        for (int i = 0; ESCENAS.get(e.w) == e && i < e.piezas.size(); i++) {
            if (id.equals(e.piezas.get(i).id)) {
                elegir(e, i);
                return;
            }
        }
    }

    static void elegir(Escena e, int i) {
        if (e.elegida >= 0 || e.t < CAE_S * 0.6) {
            return;
        }
        e.elegida = i;
        e.elegidaEn = e.t;
        Carta c = e.piezas.get(i).c;
        TIENE.merge(c.id(), 1, Integer::sum);
        aplicar();
        Store<EntityStore> st = e.w.getEntityStore().getStore();
        for (Pieza p : e.piezas) {
            USABLES.remove(p.id);
            Modelos.quitar(st, p.cartel);
            p.cartel = null;
            if (p.mira) {
                p.mira = false;
                Pulido.tinte(st, p.ref, Pulido.RESALTADO, false);
            }
        }
        Pieza p = e.piezas.get(i);
        Pulido.tinte(st, p.ref, Pulido.HECHO, true);
        Vector3d q = new Vector3d(e.base).add(0, ALTO, z(e, i));
        Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, q);
        Pulido.particulas(st, Pulido.FX_CHISPAS, q);
        Pulido.sonido3d(st, Pulido.SND_ENTREGA, q);
        Pulido.sonido3d(st, Pulido.SND_ENCAJE, q);
        Bloques.log("[HS_TrenGancho] elegida: " + c.nombre() + " (" + c.efecto() + "), lleva " + n(c.id()));
    }

    static void arrastrar(Store<EntityStore> st, World w, Vector3d piv) {
        Escena e = ESCENAS.get(w);
        if (e == null) {
            return;
        }
        e.base = new Vector3d(piv.x + x(), piv.y + sube(), piv.z);
        for (int i = 0; i < e.piezas.size(); i++) {
            Pieza p = e.piezas.get(i);
            double[] k = talla(p.c);
            double esc = k[0], z = z(e, i), x = 0, y, pitch = 0, yaw = DE_CARA + 0.55 * Math.sin(e.t * 0.9 + i * 1.3), q = e.t - 0.12 * i;
            if (e.elegida >= 0) {
                double u = e.t - e.elegidaEn;
                if (i == e.elegida) {
                    double f = Math.min(1, u / (FIN_S * 0.9));
                    y = ALTO + 1.3 * Math.sin(Math.PI * Math.min(1, f * 1.25)) - 0.6 * f * f;
                    x = 2.6 * f * f;
                    z *= 1 - f;
                    yaw += u * 9;
                    esc *= 1 + 0.35 * Math.sin(Math.PI * f) - 0.6 * f * f;
                } else {
                    double f = Math.min(1, u / 0.9);
                    y = ALTO * (1 - f * f) - 0.35 * f + 0.06 * Math.sin(u * 30) * (1 - f);
                    pitch = 0.25 * f * Math.sin(u * 4 + i);
                    yaw += u * 3;
                    esc *= Math.pow(1 - f, 1.4);
                }
            } else {
                y = cae(Math.max(0, q));
                if (q < CAE_S) {
                    yaw += (CAE_S - Math.max(0, q)) * 5;
                } else {
                    y += 0.07 * Math.sin(e.t * 1.8 + i * 1.7) + 0.13 * p.lum;
                    yaw += 0.5 * (q - CAE_S);
                    esc *= 1 + 0.14 * p.lum + 0.03 * p.lum * Math.sin(e.t * 8);
                    double queda = ESPERA_S - e.t;
                    if (queda < 5 && queda > 0) {
                        esc *= 1 + 0.07 * Math.max(0, Math.sin(e.t * (6 + (5 - queda) * 2.4)));
                    }
                }
                esc *= Pulido.pop((long) (Math.max(0, q) * 1000), true);
            }
            p.ult = new Vector3d(e.base).add(x, y, z);
            Yunque.poner(st, p.ref, e.base, x, y - k[1] * esc, z, pitch, yaw, Math.max(0.02, esc));
            double s = q - CAE_S;
            if (p.cartel != null) {
                Yunque.poner(st, p.cartel, e.base, 0, ALTO + CARTEL * 0.62, z, 0, DE_CARA, ESC_CARTEL * Pulido.pop((long) (s * 1000), s < 0.3));
            }
        }
    }

    static double cae(double q) {
        double g = 30, suelo = 0.45, t1 = Math.sqrt(2 * 9 / g);
        if (q < t1) {
            return suelo + 9 - g * q * q / 2;
        }
        double u = q - t1, t2 = 0.42;
        if (u < t2) {
            return suelo + 4 * 0.8 * (u / t2) * (1 - u / t2);
        }
        double s = Math.min(1, (u - t2) / Math.max(0.1, CAE_S - t1 - t2));
        return suelo + (ALTO - suelo) * s * s * (3 - 2 * s);
    }

    static void quitar(World w) {
        Escena e = ESCENAS.remove(w);
        if (e == null) {
            return;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        for (Pieza p : e.piezas) {
            if (p.id != null) {
                USABLES.remove(p.id);
            }
            Modelos.quitar(st, p.ref);
            Modelos.quitar(st, p.cartel);
        }
    }

    static void purgar(Predicate<World> muerto) {
        ESCENAS.keySet().removeIf(muerto);
        USABLES.values().removeIf(e -> muerto.test(e.w));
    }

    static final class Usar extends EntityEventSystem<EntityStore, UseEntityEvent.Pre> {
        Usar() {
            super(UseEntityEvent.Pre.class);
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb, UseEntityEvent.Pre ev) {
            if (USABLES.isEmpty()) {
                return;
            }
            Ref<EntityStore> obj = ev.getTargetEntity();
            UUIDComponent u = obj == null || !obj.isValid() ? null : st.getComponent(obj, UUIDComponent.getComponentType());
            Escena e = u == null ? null : USABLES.get(u.getUuid());
            if (e != null) {
                ev.setCancelled(true);
                UUID id = u.getUuid();
                e.w.execute(() -> alPulsar(e, id));
            }
        }

        @Override
        public Query<EntityStore> getQuery() {
            return PlayerRef.getComponentType();
        }

        @Override
        public Set<Dependency<EntityStore>> getDependencies() {
            return Collections.singleton(RootDependency.first());
        }
    }
}
