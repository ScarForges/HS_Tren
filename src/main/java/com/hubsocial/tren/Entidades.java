package com.hubsocial.tren;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.modules.entity.component.AudioComponent;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.component.system.RefSystem;
import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAttachment;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.event.events.ecs.UseEntityEvent;
import com.hypixel.hytale.server.core.modules.entity.component.ActiveAnimationComponent;
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.Intangible;
import com.hypixel.hytale.server.core.modules.entity.component.Interactable;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.modules.interaction.Interactions;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Entidades {
    static final String CUBI = "HS_Tren_Cubi", BOCADILLO = "HS_Tren_Bocadillo", ROTULO = "HS_Tren_Rotulo";
    static final String ROTULO_MESA = "HS_Tren_RotuloMesa";
    static final String PISTA_CUBI = "hstren.interactionHints.cubi";
    static final String PISTA_OPCION = "hstren.interactionHints.opcion";
    static final String USO_NULO = "Root_Carry_Dropped_Block";

    static final Set<UUID> VIVOS = ConcurrentHashMap.newKeySet();
    static final Map<UUID, World> CUBIS = new ConcurrentHashMap<>();
    private static final Registro LOG = Registro.R;
    private static final Set<String> AVISADOS = ConcurrentHashMap.newKeySet();

    private Entidades() {
    }

    static boolean esNuestro(String modelo) {
        return CUBI.equals(modelo) || BOCADILLO.equals(modelo) || ROTULO.equals(modelo)
                || (modelo != null && modelo.startsWith("HS_Tren_Util_"));
    }

    static void aviso1(String clave, String txt) {
        if (AVISADOS.add(clave)) {
            LOG.log(Level.WARNING, "[OffTheRails] " + txt);
        }
    }

    static final class Ent {
        UUID id;
        Ref<EntityStore> ref;

        boolean viva() {
            return ref != null && ref.isValid();
        }
    }

    static Model modelo(String asset, float escala) {
        ModelAsset a = ModelAsset.getAssetMap().getAsset(asset);
        return a == null ? null : Model.createScaledModel(a, escala);
    }

    static Model modeloTexto(String asset, List<String[]> piezas, int lineas) {
        ModelAsset a = ModelAsset.getAssetMap().getAsset(asset);
        if (a == null) {
            return null;
        }
        Model b = Model.createUnitScaleModel(a);
        ModelAttachment[] at = new ModelAttachment[piezas.size()];
        for (int i = 0; i < at.length; i++) {
            at[i] = new ModelAttachment(piezas.get(i)[0], piezas.get(i)[1], null, null, 1.0);
        }
        double yc = (Texto.Y_PLACA + Texto.altoT(lineas) * Texto.P / 2.0) / Texto.UPB;
        Map<String, String> cond = b.getConditionalAttachmentIds();
        return b.withAttachments(at, cond == null ? Map.of() : cond).copyWithBoundingBox(new Box(-0.1, yc - 0.08, -0.1, 0.1, yc + 0.08, 0.1));
    }

    static Model modeloBoton(String texto) {
        ModelAsset a = ModelAsset.getAssetMap().getAsset(ROTULO);
        if (a == null) {
            return null;
        }
        List<String[]> piezas = Texto.piezas(texto, -1, null, null, null);
        Model b = Model.createUnitScaleModel(a);
        ModelAttachment[] at = new ModelAttachment[piezas.size()];
        for (int i = 0; i < at.length; i++) {
            at[i] = new ModelAttachment(piezas.get(i)[0], piezas.get(i)[1], null, null, 1.0);
        }
        double y0 = Texto.Y_PLACA / Texto.UPB, y1 = (Texto.Y_PLACA + Texto.altoT(1) * Texto.P) / Texto.UPB;
        double hw = Texto.ANCHO_T * Texto.P / Texto.UPB / 2.0 * 0.9;
        Map<String, String> cond = b.getConditionalAttachmentIds();
        return b.withAttachments(at, cond == null ? Map.of() : cond).copyWithBoundingBox(new Box(-hw, y0, -hw, hw, y1, hw));
    }

    static Model modeloVacio(String asset) {
        ModelAsset a = ModelAsset.getAssetMap().getAsset(asset);
        return a == null ? null : Model.createUnitScaleModel(a);
    }

    static Ent crear(Store<EntityStore> st, Model model, Vector3d p, float yaw, float escala, boolean usable, String anim) {
        return crear(st, model, p, yaw, escala, usable, anim, PISTA_CUBI, null);
    }

    static Ent crear(Store<EntityStore> st, Model model, Vector3d p, float yaw, float escala, boolean usable, String anim, String pista,
                     UUID soloPara) {
        if (model == null || st == null || st.isProcessing()) {
            return null;
        }
        UUIDComponent idc = UUIDComponent.randomUUID();
        UUID u = idc.getUuid();
        VIVOS.add(u);
        if (soloPara != null) {
            Privadas.soloPara(u, soloPara);
        }
        try {
            Holder<EntityStore> h = EntityStore.REGISTRY.newHolder();
            h.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(p), new Rotation3f(0f, yaw, 0f)));
            h.addComponent(NetworkId.getComponentType(), new NetworkId(st.getExternalData().takeNextNetworkId()));
            h.addComponent(UUIDComponent.getComponentType(), idc);
            h.addComponent(ModelComponent.getComponentType(), new ModelComponent(model));
            if (escala != 1f) {
                h.addComponent(EntityScaleComponent.getComponentType(), new EntityScaleComponent(Math.max(0.01f, escala)));
            }
            if (model.getBoundingBox() != null) {
                h.addComponent(BoundingBox.getComponentType(), new BoundingBox(model.getBoundingBox()));
            }
            if (anim != null) {
                ActiveAnimationComponent a = new ActiveAnimationComponent();
                a.setPlayingAnimation(AnimationSlot.Status, anim);
                h.addComponent(ActiveAnimationComponent.getComponentType(), a);
            }
            if (usable) {
                h.ensureComponent(Interactable.getComponentType());
                Interactions usos = new Interactions(Map.of(InteractionType.Use, USO_NULO));
                usos.setInteractionHint(pista == null ? PISTA_CUBI : pista);
                h.addComponent(Interactions.getComponentType(), usos);
            } else {
                h.ensureComponent(Intangible.getComponentType());
            }
            h.ensureComponent(EntityStore.REGISTRY.getNonSerializedComponentType());
            Ref<EntityStore> ref = st.addEntity(h, AddReason.SPAWN);
            if (ref == null) {
                VIVOS.remove(u);
                Privadas.olvidar(u);
                return null;
            }
            Ent e = new Ent();
            e.id = u;
            e.ref = ref;
            return e;
        } catch (Throwable t) {
            VIVOS.remove(u);
            Privadas.olvidar(u);
            aviso1("crear-" + model.getModelAssetId(), "No se pudo crear la entidad " + model.getModelAssetId() + ": " + t);
            return null;
        }
    }

    static Ent sonido(Store<EntityStore> st, Vector3d p, String sonido) {
        int i = SoundEvent.getAssetMap().getIndex(sonido);
        if (i < 0 || st == null || st.isProcessing()) {
            return null;
        }
        UUIDComponent idc = UUIDComponent.randomUUID();
        UUID u = idc.getUuid();
        VIVOS.add(u);
        try {
            Holder<EntityStore> h = EntityStore.REGISTRY.newHolder();
            h.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(p), new Rotation3f(0f, 0f, 0f)));
            h.addComponent(NetworkId.getComponentType(), new NetworkId(st.getExternalData().takeNextNetworkId()));
            h.addComponent(UUIDComponent.getComponentType(), idc);
            AudioComponent a = new AudioComponent();
            a.addSound(i);
            h.addComponent(AudioComponent.getComponentType(), a);
            h.ensureComponent(Intangible.getComponentType());
            h.ensureComponent(EntityStore.REGISTRY.getNonSerializedComponentType());
            Ref<EntityStore> ref = st.addEntity(h, AddReason.SPAWN);
            if (ref != null) {
                Ent e = new Ent();
                e.id = u;
                e.ref = ref;
                return e;
            }
        } catch (Throwable fallo) {
            aviso1("sonido", "No se pudo crear el sonido " + sonido + ": " + fallo);
        }
        VIVOS.remove(u);
        return null;
    }

    static void quitar(Ent e) {
        if (e == null) {
            return;
        }
        try {
            if (e.ref != null && e.ref.isValid() && !e.ref.getStore().isProcessing()) {
                e.ref.getStore().removeEntity(e.ref, RemoveReason.REMOVE);
            }
        } catch (Throwable t) {
            aviso1("quitar", "No se pudo quitar una entidad (la recoge el barrido): " + t);
        } finally {
            if (e.id != null) {
                VIVOS.remove(e.id);
                CUBIS.remove(e.id);
                Privadas.olvidar(e.id);
                MenuCubi.BOTONES.remove(e.id);
            }
            e.ref = null;
        }
    }

    static void cambiarModelo(Ent e, Model m) {
        if (e == null || m == null || !e.viva() || e.ref.getStore().isProcessing()) {
            return;
        }
        Store<EntityStore> st = e.ref.getStore();
        st.putComponent(e.ref, ModelComponent.getComponentType(), new ModelComponent(m));
        if (m.getBoundingBox() != null) {
            st.putComponent(e.ref, BoundingBox.getComponentType(), new BoundingBox(m.getBoundingBox()));
        }
    }

    static void colocar(Store<EntityStore> st, Ent e, Vector3d p, float yaw) {
        colocar(st, e, p, new Rotation3f(0f, yaw, 0f));
    }

    static void colocar(Store<EntityStore> st, Ent e, Vector3d p, Rotation3f giro) {
        if (e == null || !e.viva()) {
            return;
        }
        TransformComponent tc = st.getComponent(e.ref, TransformComponent.getComponentType());
        if (tc != null) {
            tc.setPosition(p);
            tc.setRotation(giro);
        }
    }

    static void escala(Store<EntityStore> st, Ent e, float s) {
        if (e == null || !e.viva()) {
            return;
        }
        EntityScaleComponent c = st.getComponent(e.ref, EntityScaleComponent.getComponentType());
        if (c != null && Math.abs(c.getScale() - s) > 0.004f) {
            c.setScale(Math.max(0.01f, s));
        }
    }

    static void efecto(Store<EntityStore> st, Ent e, String id, boolean on) {
        efecto(st, e == null ? null : e.ref, id, on);
    }

    static void efecto(Store<EntityStore> st, Ref<EntityStore> ref, String id, boolean on) {
        if (ref == null || !ref.isValid() || st == null || st.isProcessing()) {
            return;
        }
        try {
            EntityEffect fx = EntityEffect.getAssetMap().getAsset(id);
            EffectControllerComponent ctrl = st.getComponent(ref, EffectControllerComponent.getComponentType());
            if (fx == null) {
                aviso1("fx-" + id, "Falta el efecto " + id + " (sin tinte)");
                return;
            }
            if (ctrl == null) {
                ctrl = st.ensureAndGetComponent(ref, EffectControllerComponent.getComponentType());
            }
            if (on) {
                ctrl.addEffect(ref, fx, st);
            } else {
                int idx = EntityEffect.getAssetMap().getIndex(id);
                if (idx >= 0 && ctrl.hasEffect(idx)) {
                    ctrl.removeEffect(ref, idx, st);
                }
            }
        } catch (Throwable t) {
            aviso1("fx-err-" + id, "Efecto " + id + ": " + t);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static int barrer(Store<EntityStore> st) {
        if (st == null || st.isProcessing()) {
            return 0;
        }
        int[] n = {0};
        st.forEachChunk(Query.and(new Query[]{ModelComponent.getComponentType(), UUIDComponent.getComponentType()}),
                (ArchetypeChunk<EntityStore> ac, CommandBuffer<EntityStore> cb) -> {
                    for (int i = 0; i < ac.size(); i++) {
                        ModelComponent m = ac.getComponent(i, ModelComponent.getComponentType());
                        String id = m == null || m.getModel() == null ? null : m.getModel().getModelAssetId();
                        if (!esNuestro(id)) {
                            continue;
                        }
                        UUIDComponent u = ac.getComponent(i, UUIDComponent.getComponentType());
                        if (u == null || !VIVOS.contains(u.getUuid())) {
                            cb.removeEntity(ac.getReferenceTo(i), RemoveReason.REMOVE);
                            n[0]++;
                        }
                    }
                });
        return n[0];
    }

    static final class Huerfanos extends RefSystem<EntityStore> {
        @Override
        @SuppressWarnings({"rawtypes", "unchecked"})
        public Query<EntityStore> getQuery() {
            return Query.and(new Query[]{ModelComponent.getComponentType(), UUIDComponent.getComponentType()});
        }

        @Override
        public void onEntityAdded(Ref<EntityStore> ref, AddReason reason, Store<EntityStore> store, CommandBuffer<EntityStore> buffer) {
            try {
                ModelComponent m = buffer.getComponent(ref, ModelComponent.getComponentType());
                String id = m == null || m.getModel() == null ? null : m.getModel().getModelAssetId();
                if (!esNuestro(id)) {
                    return;
                }
                UUIDComponent u = buffer.getComponent(ref, UUIDComponent.getComponentType());
                if (u == null || !VIVOS.contains(u.getUuid())) {
                    buffer.removeEntity(ref, RemoveReason.REMOVE);
                }
            } catch (Throwable t) {
                aviso1("huerfano", "Huerfanos: " + t);
            }
        }

        @Override
        public void onEntityRemove(Ref<EntityStore> ref, RemoveReason reason, Store<EntityStore> store, CommandBuffer<EntityStore> buffer) {
        }
    }

    static final class Usar extends EntityEventSystem<EntityStore, UseEntityEvent.Pre> {
        Usar() {
            super(UseEntityEvent.Pre.class);
        }

        @Override
        public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store, CommandBuffer<EntityStore> buffer,
                           UseEntityEvent.Pre ev) {
            if (CUBIS.isEmpty() && MenuCubi.BOTONES.isEmpty() && Vitrina.PIEZAS.isEmpty()) {
                return;
            }
            try {
                Ref<EntityStore> obj = ev.getTargetEntity();
                if (obj == null || !obj.isValid()) {
                    return;
                }
                UUIDComponent u = store.getComponent(obj, UUIDComponent.getComponentType());
                if (u != null && Vitrina.PIEZAS.containsKey(u.getUuid())) {
                    ev.setCancelled(true);
                    PlayerRef pr = chunk.getComponent(index, PlayerRef.getComponentType());
                    World wv = store.getExternalData().getWorld();
                    UUID pieza = u.getUuid();
                    if (pr != null && wv != null) {
                        wv.execute(() -> Vitrina.pulsar(wv, pieza, pr));
                    }
                    return;
                }
                if (u != null && MenuCubi.BOTONES.containsKey(u.getUuid())) {
                    ev.setCancelled(true);
                    PlayerRef pr = chunk.getComponent(index, PlayerRef.getComponentType());
                    World wb = store.getExternalData().getWorld();
                    UUID boton = u.getUuid();
                    if (pr != null && wb != null) {
                        wb.execute(() -> MenuCubi.pulsar(wb, boton, pr));
                    }
                    return;
                }
                World w = u == null ? null : CUBIS.get(u.getUuid());
                if (w == null) {
                    return;
                }
                ev.setCancelled(true);
                PlayerRef pr = chunk.getComponent(index, PlayerRef.getComponentType());
                if (pr != null) {
                    w.execute(() -> Cubi.pulsar(w, pr));
                }
            } catch (Throwable t) {
                aviso1("usar", "F sobre Cubi: " + t);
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
