package com.hubsocial.tren;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent;
import com.hypixel.hytale.server.core.event.events.ecs.DamageBlockEvent;
import com.hypixel.hytale.server.core.event.events.ecs.PlaceBlockEvent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3i;

final class Proteccion {
    private Proteccion() {
    }

    static boolean esTren(ChunkGrid g) {
        if (g == null) {
            return false;
        }
        for (Juego j : Juego.PARTIDAS.values()) {
            Tren t = j.tren;
            if (t != null && t.esMio(g)) {
                return true;
            }
        }
        return false;
    }

    static boolean esEstructura(World w, Vector3i p) {
        if (w == null || p == null) {
            return false;
        }
        if (Antesala.enSala(w, p)) {
            return true;
        }
        Juego j = Juego.PARTIDAS.get(w);
        if (j == null || j.via == null) {
            return false;
        }
        int cz = j.via.cz, fy = j.via.fy;
        if (Via.enSalida(p.x) && p.z >= cz + 5 && p.z <= cz + Via.SALIDA_FONDO + 2 && p.y >= fy - 2 && p.y <= fy + 20) {
            return true;
        }
        if (Via.enEstacion(p.x) && p.z >= cz + 5 && p.z <= cz + 18 && p.y >= fy - 2 && p.y <= fy + 15) {
            return true;
        }
        return p.z >= cz - Via.ANCHO - 4 && p.z <= cz - Via.ANCHO + 1 && p.y >= fy - 7 && p.y <= fy + 5;
    }

    static final class Romper extends EntityEventSystem<EntityStore, BreakBlockEvent> {
        Romper() {
            super(BreakBlockEvent.class);
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.any();
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb, BreakBlockEvent ev) {
            try {
                if (!ev.isCancelled() && (esTren(ev.getChunkGrid()) || esEstructura(st.getExternalData().getWorld(), ev.getTargetBlock()))) {
                    ev.setCancelled(true);
                }
            } catch (Throwable t) {
                Entidades.aviso1("prot-romper", "Proteccion del tren (romper): " + t);
            }
        }
    }

    static final class Poner extends EntityEventSystem<EntityStore, PlaceBlockEvent> {
        Poner() {
            super(PlaceBlockEvent.class);
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.any();
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb, PlaceBlockEvent ev) {
            try {
                if (!ev.isCancelled() && (esTren(ev.getChunkGrid()) || Antesala.enSala(st.getExternalData().getWorld(), ev.getTargetBlock()))) {
                    ev.setCancelled(true);
                }
            } catch (Throwable t) {
                Entidades.aviso1("prot-poner", "Proteccion del tren (poner): " + t);
            }
        }
    }

    static final class SinDano extends com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem {
        static final java.util.Map<java.util.UUID, Long> traza = new java.util.concurrent.ConcurrentHashMap<>();

        static void olvidar(java.util.UUID u) {
            if (u != null) {
                traza.remove(u);
            }
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.any();
        }

        @Override
        public com.hypixel.hytale.component.SystemGroup<EntityStore> getGroup() {
            return com.hypixel.hytale.server.core.modules.entity.damage.DamageModule.get().getFilterDamageGroup();
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb,
                           com.hypixel.hytale.server.core.modules.entity.damage.Damage d) {
            try {
                if (d.isCancelled()) {
                    return;
                }
                com.hypixel.hytale.server.core.modules.entity.damage.DamageCause c = d.getCause();
                if (c == null || !(c.isOrInherits(com.hypixel.hytale.server.core.modules.entity.damage.DamageCause.FALL)
                        || c.isOrInherits(com.hypixel.hytale.server.core.modules.entity.damage.DamageCause.SUFFOCATION))) {
                    return;
                }
                com.hypixel.hytale.server.core.universe.PlayerRef pr = ch.getComponent(i, com.hypixel.hytale.server.core.universe.PlayerRef.getComponentType());
                if (pr == null) {
                    return;
                }
                if (Antesala.dentro(pr.getUuid())) {
                    d.setAmount(0f);
                    d.setCancelled(true);
                    return;
                }
                Juego j = Juego.PARTIDAS.get(st.getExternalData().getWorld());
                if (j == null || j.tren == null) {
                    return;
                }
                com.hypixel.hytale.server.core.modules.entity.component.TransformComponent t =
                        ch.getComponent(i, com.hypixel.hytale.server.core.modules.entity.component.TransformComponent.getComponentType());
                var piv = j.tren.posicion();
                if (t == null || (j.tramo != 0 && !j.tren.zonaSegura(piv, t.getPosition()))) {
                    return;
                }
                d.setAmount(0f);
                d.setCancelled(true);
                long ahora = System.currentTimeMillis();
                Long ult = traza.get(pr.getUuid());
                if (ult == null || ahora - ult > 3000) {
                    traza.put(pr.getUuid(), ahora);
                    Registro.R.log(java.util.logging.Level.INFO, "[OffTheRails][traza] zona segura: anulado dano " + c.getId() + " a " + pr.getUsername());
                }
            } catch (Throwable e) {
                Entidades.aviso1("prot-sindano", "Proteccion del tren (sin dano): " + e);
            }
        }
    }

    static final class Danar extends EntityEventSystem<EntityStore, DamageBlockEvent> {
        Danar() {
            super(DamageBlockEvent.class);
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.any();
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb, DamageBlockEvent ev) {
            try {
                if (!ev.isCancelled() && (esTren(ev.getChunkGrid()) || esEstructura(st.getExternalData().getWorld(), ev.getTargetBlock()))) {
                    ev.setDamage(0f);
                    ev.setCancelled(true);
                }
            } catch (Throwable t) {
                Entidades.aviso1("prot-danar", "Proteccion del tren (dañar): " + t);
            }
        }
    }
}
