package com.hubsocial.tren.gancho;

import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.InteractionState;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.WaitForDataFrom;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.universe.world.World;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import javax.annotation.Nonnull;
import org.joml.Vector3d;

public final class GanchoDisparo extends SimpleInstantInteraction {
    static final String TIPO = "HS_Gancho_Disparar";

    @Nonnull
    public static final BuilderCodec<GanchoDisparo> CODEC = BuilderCodec
            .builder(GanchoDisparo.class, GanchoDisparo::new, SimpleInstantInteraction.CODEC)
            .build();

    public GanchoDisparo() {
    }

    public static void dar(World w, Store<EntityStore> st, java.util.UUID dueno, String item, int n) {
        Gancho.entregar(w, st, dueno, item, n);
    }

    static void registrar() {
        Interaction.CODEC.register(TIPO, GanchoDisparo.class, CODEC);
    }

    private static void sentir(World w, PlayerRef pr, Vector3d origen, Vector3d dir) {
        try {
            Pulido.sonido2d(pr, Pulido.SND_TIC, 0.9f + ThreadLocalRandom.current().nextFloat() * 0.2f);
            if (w == null) {
                return;
            }
            Vector3d boca = new Vector3d(origen).add(new Vector3d(dir).mul(0.25));
            w.execute(() -> {
                try {
                    Store<EntityStore> st = w.getEntityStore().getStore();
                    if (!st.isProcessing()) {
                        Pulido.particulas(st, Gancho.P_POP, boca);
                    }
                } catch (Throwable ignorado) {
                }
            });
        } catch (Throwable ignorado) {
        }
    }

    @Nonnull
    @Override
    public WaitForDataFrom getWaitForDataFrom() {
        return WaitForDataFrom.Server;
    }

    @Override
    protected void simulateFirstRun(@Nonnull InteractionType tipo, @Nonnull InteractionContext ctx, @Nonnull CooldownHandler enfriamiento) {
    }

    @Override
    protected void firstRun(@Nonnull InteractionType tipo, @Nonnull InteractionContext ctx, @Nonnull CooldownHandler enfriamiento) {
        try {
            CommandBuffer<EntityStore> buffer = ctx.getCommandBuffer();
            Ref<EntityStore> jugador = ctx.getOwningEntity();
            if (buffer == null || jugador == null || !jugador.isValid()) {
                ctx.getState().state = InteractionState.Failed;
                return;
            }
            UUIDComponent uc = buffer.getComponent(jugador, UUIDComponent.getComponentType());
            HeadRotation cabeza = buffer.getComponent(jugador, HeadRotation.getComponentType());
            TransformComponent t = buffer.getComponent(jugador, TransformComponent.getComponentType());
            ModelComponent mc = buffer.getComponent(jugador, ModelComponent.getComponentType());
            if (uc == null || cabeza == null || t == null) {
                ctx.getState().state = InteractionState.Failed;
                return;
            }
            UUID quien = uc.getUuid();
            if (Gancho.ocupado(buffer.getExternalData().getWorld(), quien)) {
                Gancho.enSeco(buffer.getComponent(jugador, PlayerRef.getComponentType()), quien);
                ctx.getState().state = InteractionState.Failed;
                return;
            }
            double yaw = cabeza.getRotation().y, pitch = cabeza.getRotation().x, cp = Math.cos(pitch);
            Vector3d dir = new Vector3d(-cp * Math.sin(yaw), Math.sin(pitch), -cp * Math.cos(yaw)).normalize();
            double ojo = mc == null || mc.getModel() == null ? 1.6 : mc.getModel().getEyeHeight();
            Vector3d derecha = new Vector3d(Math.cos(yaw), 0, -Math.sin(yaw));
            Vector3d origen = new Vector3d(t.getPosition()).add(0, ojo - 0.2, 0).add(new Vector3d(dir).mul(0.7)).add(derecha.mul(0.25));
            Gancho.pedir(jugador, quien, origen, dir);
            sentir(buffer.getExternalData().getWorld(), buffer.getComponent(jugador, PlayerRef.getComponentType()), origen, dir);
        } catch (Throwable fallo) {
            ctx.getState().state = InteractionState.Failed;
        }
    }
}
