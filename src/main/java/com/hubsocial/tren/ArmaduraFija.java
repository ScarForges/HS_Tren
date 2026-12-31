package com.hubsocial.tren;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.ecs.DropItemEvent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

final class ArmaduraFija extends EntityEventSystem<EntityStore, DropItemEvent.Drop> {
    ArmaduraFija() {
        super(DropItemEvent.Drop.class);
    }

    @Override
    public Query<EntityStore> getQuery() {
        return Query.and(new Query[]{Player.getComponentType()});
    }

    @Override
    public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb, DropItemEvent.Drop ev) {
        try {
            ItemStack it = ev.getItemStack();
            String id = it == null ? null : it.getItemId();
            if (id != null && id.startsWith("Armor_")) {
                ev.setCancelled(true);
            }
        } catch (Throwable t) {
            Entidades.aviso1("arm-drop", "ArmaduraFija: " + t);
        }
    }
}
