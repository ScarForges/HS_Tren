package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.NonSerialized;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.Intangible;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

final class Modelos {
    static volatile String ultimoFallo = "";

    private Modelos() {
    }

    static Ref<EntityStore> crear(Store<EntityStore> st, String assetId, Vector3d p, float pitch, float yaw, float escala,
                                  boolean intangible) {
        try {
            ModelAsset a = ModelAsset.getAssetMap().getAsset(assetId);
            if (a == null) {
                ultimoFallo = "falta el ModelAsset " + assetId;
                return null;
            }
            Rotation3f rot = new Rotation3f(pitch, yaw, 0f);
            Holder<EntityStore> h = st.getRegistry().newHolder();
            h.addComponent(NetworkId.getComponentType(), new NetworkId(st.getExternalData().takeNextNetworkId()));
            h.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(p), rot));
            h.addComponent(ModelComponent.getComponentType(), new ModelComponent(Model.createScaledModel(a, 1.0f)));
            h.addComponent(EntityScaleComponent.getComponentType(), new EntityScaleComponent(Math.max(0.01f, escala)));
            h.addComponent(HeadRotation.getComponentType(), new HeadRotation(rot));
            h.ensureComponent(UUIDComponent.getComponentType());
            if (intangible) {
                h.ensureComponent(Intangible.getComponentType());
            }
            h.addComponent(EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
            Ref<EntityStore> r = st.addEntity(h, AddReason.SPAWN);
            if (r == null || !r.isValid()) {
                ultimoFallo = "addEntity devolvio null (" + assetId + ")";
                return null;
            }
            return r;
        } catch (Throwable t) {
            ultimoFallo = String.valueOf(t);
            return null;
        }
    }

    static boolean cambiarModelo(Store<EntityStore> st, Ref<EntityStore> r, String assetId) {
        try {
            ModelAsset a = ModelAsset.getAssetMap().getAsset(assetId);
            if (a == null || r == null || !r.isValid()) {
                ultimoFallo = "falta el ModelAsset " + assetId;
                return false;
            }
            st.putComponent(r, ModelComponent.getComponentType(), new ModelComponent(Model.createScaledModel(a, 1.0f)));
            return true;
        } catch (Throwable t) {
            ultimoFallo = String.valueOf(t);
            return false;
        }
    }

    static String textura(Store<EntityStore> st, Ref<EntityStore> r) {
        ModelComponent mc = r == null || !r.isValid() ? null : st.getComponent(r, ModelComponent.getComponentType());
        return mc == null || mc.getModel() == null ? null : mc.getModel().getTexture();
    }

    static void mover(Store<EntityStore> st, Ref<EntityStore> r, Vector3d p) {
        if (r == null || !r.isValid()) {
            return;
        }
        try {
            TransformComponent tc = st.getComponent(r, TransformComponent.getComponentType());
            if (tc != null) {
                tc.setPosition(new Vector3d(p));
            }
        } catch (Throwable t) {
            ultimoFallo = String.valueOf(t);
        }
    }

    static Vector3d posicion(Store<EntityStore> st, Ref<EntityStore> r) {
        if (r == null || !r.isValid()) {
            return null;
        }
        TransformComponent tc = st.getComponent(r, TransformComponent.getComponentType());
        return tc == null ? null : new Vector3d(tc.getPosition());
    }

    static void quitar(Store<EntityStore> st, Ref<EntityStore> r) {
        try {
            if (r != null && r.isValid()) {
                st.removeEntity(r, RemoveReason.REMOVE);
            }
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo quitar un modelo", t);
        }
    }
}
