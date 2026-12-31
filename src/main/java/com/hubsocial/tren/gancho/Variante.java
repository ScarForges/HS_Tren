package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

final class Variante {
    static final String ITEM_A = "HS_Gancho", ITEM_B = "HS_Gancho_B";
    static final String IDA_B = "HS_Gancho_Cabeza_B", MESA_B = "HS_Gancho_Pieza_Gancho_B";
    static volatile boolean b = true;

    private Variante() {
    }

    static String item() {
        return b ? ITEM_B : ITEM_A;
    }

    static final String CFG_B = "HS_Gancho_Ida_B";

    static String cfgIda() {
        return b ? CFG_B : Gancho.CFG_IDA;
    }

    static String modeloIda() {
        return b ? IDA_B : Gancho.MODELO_IDA;
    }

    static String modeloMesa() {
        return b ? MESA_B : Mesa.MODELO_GANCHO;
    }

    static boolean esGancho(String itemId) {
        return ITEM_A.equals(itemId) || ITEM_B.equals(itemId);
    }

    static int cambiarInventario(Store<EntityStore> st, Ref<EntityStore> ref) {
        int n = 0;
        try {
            var inv = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_FIRST);
            String quiero = item();
            for (short i = 0; i < inv.getCapacity(); i++) {
                ItemStack s = inv.getItemStack(i);
                if (s != null && esGancho(s.getItemId()) && !quiero.equals(s.getItemId())) {
                    inv.setItemStackForSlot(i, new ItemStack(quiero, s.getQuantity()));
                    n++;
                }
            }
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudo cambiar el gancho del inventario", t);
        }
        return n;
    }
}
