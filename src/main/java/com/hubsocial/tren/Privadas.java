package com.hubsocial.tren;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityVisibilityFilter;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class Privadas extends EntityVisibilityFilter {
    private static final Map<UUID, UUID> SOLO = new ConcurrentHashMap<>();
    private static final Map<UUID, Set<UUID>> OCULTA = new ConcurrentHashMap<>();
    private static final Map<UUID, UUID> PILOTOS = new ConcurrentHashMap<>();
    static volatile boolean activo;

    @SuppressWarnings({"rawtypes", "unchecked"})
    private final Query<EntityStore> query = Query.and(new Query[]{UUIDComponent.getComponentType(), ModelComponent.getComponentType()});

    static void soloPara(UUID entidad, UUID jugador) {
        if (entidad != null && jugador != null) {
            SOLO.put(entidad, jugador);
        }
    }

    static void ocultarA(UUID entidad, Set<UUID> quienes) {
        if (entidad == null) {
            return;
        }
        if (quienes == null || quienes.isEmpty()) {
            OCULTA.remove(entidad);
        } else {
            Set<UUID> antes = OCULTA.get(entidad);
            if (antes == null || !antes.equals(quienes)) {
                OCULTA.put(entidad, Set.copyOf(quienes));
            }
        }
    }

    static void ocultarJugador(UUID jugador, UUID entidad) {
        if (jugador != null) {
            PILOTOS.put(entidad != null ? entidad : jugador, jugador);
        }
    }

    static void mostrarJugador(UUID jugador) {
        if (jugador != null) {
            PILOTOS.values().removeIf(jugador::equals);
        }
    }

    static void olvidar(UUID entidad) {
        if (entidad != null) {
            SOLO.remove(entidad);
            OCULTA.remove(entidad);
        }
    }

    @Override
    public Query<EntityStore> getQuery() {
        return query;
    }

    @Override
    public boolean appliesTo(ArchetypeChunk<EntityStore> chunk, int index, CommandBuffer<EntityStore> buffer) {
        return (!SOLO.isEmpty() || !OCULTA.isEmpty() || !PILOTOS.isEmpty()) && chunk.getComponent(index, PlayerRef.getComponentType()) != null;
    }

    @Override
    public boolean isHidden(ArchetypeChunk<EntityStore> chunk, int index, Ref<EntityStore> objetivo, CommandBuffer<EntityStore> buffer) {
        try {
            UUIDComponent u = buffer.getComponent(objetivo, UUIDComponent.getComponentType());
            if (u == null) {
                return false;
            }
            UUID id = u.getUuid();
            UUID piloto = PILOTOS.get(id);
            if (piloto != null) {
                PlayerRef yo = chunk.getComponent(index, PlayerRef.getComponentType());
                return yo != null && !piloto.equals(yo.getUuid());
            }
            UUID dueno = SOLO.get(id);
            Set<UUID> ocultos = OCULTA.get(id);
            if (dueno == null && ocultos == null) {
                return false;
            }
            PlayerRef yo = chunk.getComponent(index, PlayerRef.getComponentType());
            if (yo == null) {
                return false;
            }
            UUID mio = yo.getUuid();
            return (dueno != null && !dueno.equals(mio)) || (ocultos != null && ocultos.contains(mio));
        } catch (Throwable t) {
            return false;
        }
    }
}
