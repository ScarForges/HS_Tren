package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.MovementSettings;
import com.hypixel.hytale.server.core.entity.entities.player.movement.MovementManager;
import com.hypixel.hytale.server.core.modules.entity.EntityModule;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

final class Espacio {
    static final double SALTO = 1.45, AMPLITUD = 0.45, PERIODO = 4.8;
    private static final Set<UUID> CON_SALTO = ConcurrentHashMap.newKeySet();
    private static boolean aviso;

    private Espacio() {
    }

    static void flotar(Juego j, float dt) {
        boolean espacio = Tramos.zona(j.tramo) == 3 && j.estado == Juego.Estado.MARCHA;
        Tren t = j.tren;
        double quiero = espacio ? AMPLITUD * Math.sin(2 * Math.PI * t.mando.reloj / PERIODO) : 0;
        double maxPaso = AMPLITUD * 2 * Math.PI / PERIODO * dt * 1.5;
        t.flota += Math.max(-maxPaso, Math.min(maxPaso, quiero - t.flota));
    }

    static void saltos(Juego j, Store<EntityStore> st) {
        boolean espacio = Tramos.zona(j.tramo) == 3 && (j.estado == Juego.Estado.MARCHA || j.estado == Juego.Estado.JEFE);
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid()) {
                continue;
            }
            boolean quiere = espacio && !Antesala.dentro(pr.getUuid());
            if (quiere != (CON_SALTO.contains(pr.getUuid()) && conSalto(ref, st))) {
                poner(pr, ref, st, quiere);
            }
        }
        if (espacio && !j.tren.mando.espacioAvisado) {
            j.tren.mando.espacioAvisado = true;
        }
    }

    static void soltarTodos(Juego j) {
        Store<EntityStore> st = j.mundo.getEntityStore().getStore();
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            if (ref != null && ref.isValid() && CON_SALTO.contains(pr.getUuid())) {
                poner(pr, ref, st, false);
            }
        }
    }

    static void olvidar(UUID u) {
        if (u != null) {
            CON_SALTO.remove(u);
        }
    }

    static void soltar(PlayerRef pr, Ref<EntityStore> ref) {
        if (CON_SALTO.contains(pr.getUuid())) {
            poner(pr, ref, ref.getStore(), false);
        }
    }

    private static boolean conSalto(Ref<EntityStore> ref, Store<EntityStore> st) {
        try {
            MovementManager mm = st.getComponent(ref, EntityModule.get().getMovementManagerComponentType());
            MovementSettings s = mm == null ? null : mm.getSettings(), d = mm == null ? null : mm.getDefaultSettings();
            return s != null && d != null && Math.abs(s.jumpForce - (float) (d.jumpForce * SALTO)) < 1e-3f;
        } catch (Throwable fallo) {
            return false;
        }
    }

    private static void poner(PlayerRef pr, Ref<EntityStore> ref, Store<EntityStore> st, boolean on) {
        try {
            MovementManager mm = st.getComponent(ref, EntityModule.get().getMovementManagerComponentType());
            if (mm == null) {
                return;
            }
            MovementSettings s = mm.getSettings(), d = mm.getDefaultSettings();
            if (s == null || d == null) {
                return;
            }
            s.jumpForce = on ? (float) (d.jumpForce * SALTO) : d.jumpForce;
            mm.update(pr.getPacketHandler());
            if (on) {
                CON_SALTO.add(pr.getUuid());
            } else {
                CON_SALTO.remove(pr.getUuid());
            }
        } catch (Throwable fallo) {
            CON_SALTO.remove(pr.getUuid());
            if (!aviso) {
                aviso = true;
                Registro.R.log(Level.WARNING, "[OffTheRails] Espacio: no se pudo cambiar el salto", fallo);
            }
        }
    }
}
