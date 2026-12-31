package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.NonSerialized;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.Intangible;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Vector3d;

final class Pulido {
    static final String RESALTADO = "HS_Tren_Resaltado", HECHO = "HS_Tren_Hecho", ERROR = "HS_Tren_Error",
            BLOQUEADO = "HS_Tren_Bloqueado", MAX = "HS_Tren_Max";
    static final String SND_TIC = "HS_Tren_SFX_Tic", SND_ERROR = "HS_Tren_SFX_No", SND_COGER = "SFX_Drop_Blocks_Wood",
            SND_ENTREGA = "HS_Tren_SFX_Echa";
    static final String SND_ABRIR_GANCHO = "HS_Tren_SFX_Abre", SND_CERRAR_GANCHO = "HS_Tren_SFX_Cierra",
            SND_ABRIR_TREN = "HS_Tren_SFX_Abre", SND_CERRAR_TREN = "HS_Tren_SFX_Cierra",
            SND_ABRIR_CALDERA = "SFX_Furnace_Bench_Open", SND_CERRAR_CALDERA = "SFX_Furnace_Bench_Close",
            SND_ABRIR_MAPA = "SFX_Drag_Items_Paper", SND_CERRAR_MAPA = "SFX_Drop_Items_Paper",
            SND_COMPRA = "HS_Tren_SFX_Encaja", SND_ENCAJE = "HS_Tren_SFX_Hierro";
    static final String FX_CHISPAS = "Block_Hit_Metal", FX_ENCAJE = "Block_Land_Hard_Metal";
    static volatile float PITCH_ROTULO = (float) (Math.PI / 2) * ("-1".equals(System.getProperty("hs.gancho.rotuloGiro")) ? -1f : 1f);

    static int invertirRotulo() {
        PITCH_ROTULO = -PITCH_ROTULO;
        return PITCH_ROTULO > 0 ? 1 : -1;
    }
    static final double TEXEL = 0.75 / 64.0, PIE_PLACA = 9.5 / 64.0;
    private static final Map<String, Integer> SONIDOS = new ConcurrentHashMap<>();
    private static final java.util.Set<String> AVISADOS = ConcurrentHashMap.newKeySet();

    private Pulido() {
    }

    static void aviso1(String clave, String txt) {
        if (AVISADOS.add(clave)) {
            Bloques.log("[HS_TrenGancho] " + txt);
        }
    }

    static String conTilde(String rama) {
        return "Grua".equals(rama) ? "Grúa" : rama;
    }

    static String corto(String item) {
        return switch (item) {
            case "Ingredient_Stick" -> T.r("hsgancho.corto.palos");
            case "Rubble_Stone" -> T.r("hsgancho.corto.piedra");
            case "Rail" -> T.r("hsgancho.corto.railes");
            case "Ingredient_Charcoal" -> T.r("hsgancho.corto.carbon");
            case "Ingredient_Bar_Iron" -> T.r("hsgancho.corto.hierro");
            case "Ingredient_Bar_Copper" -> T.r("hsgancho.corto.cobre");
            case "Ingredient_Bar_Silver" -> T.r("hsgancho.corto.plata");
            case "Ingredient_Bar_Gold" -> T.r("hsgancho.corto.oro");
            case "Ingredient_Bar_Cobalt" -> T.r("hsgancho.corto.cobalto");
            case "Ingredient_Bar_Adamantite" -> T.r("hsgancho.corto.adamantita");
            case "Ingredient_Leather_Light" -> T.r("hsgancho.corto.cueroLigero");
            case "Ingredient_Leather_Medium" -> T.r("hsgancho.corto.cueroMedio");
            case "Ingredient_Leather_Heavy" -> T.r("hsgancho.corto.cueroPesado");
            default -> MejoraHud.nombre(item);
        };
    }

    static void tinte(Store<EntityStore> st, Ref<EntityStore> r, String id, boolean on) {
        if (r == null || !r.isValid() || st.isProcessing()) {
            return;
        }
        try {
            EntityEffect fx = EntityEffect.getAssetMap().getAsset(id);
            if (fx == null) {
                aviso1("fx-" + id, "Falta el efecto " + id + " (HS_Tren 0.6.2): sin tinte");
                return;
            }
            EffectControllerComponent c = st.getComponent(r, EffectControllerComponent.getComponentType());
            if (c == null) {
                if (!on) {
                    return;
                }
                c = st.ensureAndGetComponent(r, EffectControllerComponent.getComponentType());
            }
            if (on) {
                c.addEffect(r, fx, st);
            } else {
                int i = EntityEffect.getAssetMap().getIndex(id);
                if (i >= 0 && c.hasEffect(i)) {
                    c.removeEffect(r, i, st);
                }
            }
        } catch (Throwable t) {
            aviso1("fx-err-" + id, "Tinte " + id + ": " + t);
        }
    }

    static int sonido(String id) {
        Integer c = SONIDOS.get(id);
        if (c != null) {
            return c;
        }
        int i;
        try {
            i = SoundEvent.getAssetMap().getIndex(id);
            if (i == Integer.MIN_VALUE) {
                i = -1;
            }
        } catch (Throwable t) {
            i = -1;
        }
        if (i < 0) {
            aviso1("snd-" + id, "Falta el sonido " + id);
        }
        SONIDOS.put(id, i);
        return i;
    }

    static void sonido2d(PlayerRef pr, String id, float pitch) {
        int i = sonido(id);
        if (pr == null || i < 0) {
            return;
        }
        try {
            SoundUtil.playSoundEvent2dToPlayer(pr, i, SoundCategory.SFX, 1f, pitch);
        } catch (Throwable t) {
            aviso1("snd2d", "Sonido " + id + ": " + t);
        }
    }

    static void sonido3d(Store<EntityStore> st, String id, Vector3d p) {
        int i = sonido(id);
        if (i < 0 || p == null) {
            return;
        }
        try {
            SoundUtil.playSoundEvent3d(i, SoundCategory.SFX, p, st);
        } catch (Throwable t) {
            aviso1("snd3d", "Sonido " + id + ": " + t);
        }
    }

    static void particulas(Store<EntityStore> st, String id, Vector3d p) {
        if (p == null) {
            return;
        }
        try {
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(id, p, st);
        } catch (Throwable t) {
            aviso1("fx-" + id, "Particulas " + id + ": " + t);
        }
    }

    static float pop(long ms, boolean nuevo) {
        if (nuevo) {
            if (ms >= 240) {
                return 1f;
            }
            double k = Math.max(0, ms) / 240.0 - 1;
            return (float) Math.max(0.08, 1 + 2.2 * k * k * k + 1.2 * k * k);
        }
        return ms >= 150 ? 1f : (float) (0.88 + 0.12 * Math.sin(Math.PI / 2 * Math.max(0, ms) / 150.0));
    }

    static Ref<EntityStore> crearRotulo(Store<EntityStore> st, String texto, Vector3d centro, double yawMesa, float escala) {
        Model m = TrenCubi.modeloRotulo(texto);
        if (m == null || st.isProcessing()) {
            return null;
        }
        try {
            Rotation3f rot = new Rotation3f(PITCH_ROTULO, (float) (yawMesa + Math.PI), 0f);
            Holder<EntityStore> h = st.getRegistry().newHolder();
            h.addComponent(NetworkId.getComponentType(), new NetworkId(st.getExternalData().takeNextNetworkId()));
            h.addComponent(TransformComponent.getComponentType(), new TransformComponent(origenRotulo(centro, yawMesa, texto, escala), rot));
            h.addComponent(ModelComponent.getComponentType(), new ModelComponent(m));
            h.addComponent(EntityScaleComponent.getComponentType(), new EntityScaleComponent(escala));
            h.ensureComponent(UUIDComponent.getComponentType());
            h.ensureComponent(Intangible.getComponentType());
            h.addComponent(EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
            Ref<EntityStore> r = st.addEntity(h, AddReason.SPAWN);
            return r != null && r.isValid() ? r : null;
        } catch (Throwable t) {
            aviso1("rotulo", "No se pudo crear el rotulo de la mesa: " + t);
            return null;
        }
    }

    static Vector3d origenRotulo(Vector3d centro, double yawMesa, String texto, float escala) {
        int medidas = texto == null ? 1 : TrenCubi.lineas(texto);
        int lineas = Math.max(1, Math.min(3, medidas > 0 ? medidas : texto.split("\n").length));
        double alto = (PIE_PLACA + (13 * lineas + 16) * TEXEL / 2.0) * escala;
        return new Vector3d(centro).sub(Mesa.ejeF(yawMesa).mul(alto));
    }

    static void cambiarRotulo(Store<EntityStore> st, Ref<EntityStore> r, String texto) {
        if (r == null || !r.isValid() || st.isProcessing()) {
            return;
        }
        Model m = TrenCubi.modeloRotulo(texto);
        if (m != null) {
            st.putComponent(r, ModelComponent.getComponentType(), new ModelComponent(m));
        }
    }

    static void escala(Store<EntityStore> st, Ref<EntityStore> r, float s) {
        if (r == null || !r.isValid()) {
            return;
        }
        EntityScaleComponent c = st.getComponent(r, EntityScaleComponent.getComponentType());
        if (c != null && Math.abs(c.getScale() - s) > 0.003f) {
            c.setScale(Math.max(0.01f, s));
        }
    }
}
