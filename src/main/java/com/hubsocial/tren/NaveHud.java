package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.HudComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.entity.entities.player.hud.HudManager;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

final class NaveHud {
    private static final Registro LOG = Registro.R;
    static final String KEY = "HSTrenNaveHud";
    static final String DOC = "Hud/HS_Tren/Nave.ui";
    static final int VIDAS = 3, BALAS = 10;
    private static final float PASO_BARRA = 1 / 318f, PASO_ARO = 1 / 60f;
    private static final HudComponent[] OCULTAR = {HudComponent.Hotbar, HudComponent.StatusIcons,
            HudComponent.Health, HudComponent.Mana, HudComponent.Stamina, HudComponent.Oxygen, HudComponent.AmmoIndicator,
            HudComponent.UtilitySlotSelector, HudComponent.BlockVariantSelector, HudComponent.BuilderToolsLegend,
            HudComponent.BuilderToolsMaterialSlotSelector, HudComponent.Abilities, HudComponent.Sleep, HudComponent.Speedometer,
            HudComponent.Compass, HudComponent.InputBindings};
    private static final Map<UUID, Vista> ULTIMO = new ConcurrentHashMap<>();
    private static final Map<UUID, Set<HudComponent>> OCULTOS = new ConcurrentHashMap<>();

    private NaveHud() {
    }

    record Vista(boolean visto, int vidas, float vida, float resto, boolean golpe, int balas, boolean boostSi, float boostEspera, float boostUso,
                 boolean quiebroSi, float quiebroEspera, float quiebroUso) {
        Vista {
            vida = paso(vida, PASO_BARRA);
            resto = paso(resto, PASO_BARRA);
            boostEspera = paso(boostEspera, PASO_ARO);
            boostUso = paso(boostUso, PASO_ARO);
            quiebroEspera = paso(quiebroEspera, PASO_ARO);
            quiebroUso = paso(quiebroUso, PASO_ARO);
        }

        private static float paso(float v, float p) {
            return v <= 0 || Float.isNaN(v) ? 0f : v >= 1 ? 1f : Math.max(p, Math.round(v / p) * p);
        }
    }

    static void mostrar(PlayerRef pr, Vista v) {
        if (pr == null || v == null) {
            return;
        }
        try {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid()) {
                return;
            }
            Store<EntityStore> st = ref.getStore();
            Player p = st.getComponent(ref, Player.getComponentType());
            if (p == null) {
                return;
            }
            HudManager hm = p.getHudManager();
            UUID u = pr.getUuid();
            if (!OCULTOS.containsKey(u)) {
                Set<HudComponent> antes = EnumSet.noneOf(HudComponent.class);
                Set<HudComponent> visibles = hm.getVisibleHudComponents();
                for (HudComponent c : OCULTAR) {
                    if (visibles != null && visibles.contains(c)) {
                        antes.add(c);
                    }
                }
                OCULTOS.put(u, antes);
                if (!antes.isEmpty()) {
                    try {
                        hm.hideHudComponents(pr, antes.toArray(new HudComponent[0]));
                    } catch (Throwable fallo) {
                        LOG.log(Level.WARNING, "[OffTheRails] HUD de la nave: no se pudo ocultar el HUD vanilla", fallo);
                    }
                }
            }
            if (hm.getCustomHud(KEY) instanceof Hud h) {
                Vista antes = ULTIMO.get(u);
                if (v.equals(antes)) {
                    return;
                }
                UICommandBuilder c = new UICommandBuilder();
                volcar(c, v, antes);
                h.update(false, c);
            } else {
                hm.addCustomHud(pr, new Hud(pr, v));
            }
            ULTIMO.put(u, v);
        } catch (Throwable fallo) {
            Registro.R.log(Level.WARNING, "[OffTheRails] HUD de la nave: no se pudo actualizar", fallo);
        }
    }

    static void quitar(PlayerRef pr) {
        if (pr == null) {
            return;
        }
        UUID u = pr.getUuid();
        Set<HudComponent> antes = u == null ? null : OCULTOS.remove(u);
        boolean tenia = u != null && ULTIMO.remove(u) != null;
        if (antes == null && !tenia) {
            return;
        }
        try {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid()) {
                return;
            }
            Player p = ref.getStore().getComponent(ref, Player.getComponentType());
            if (p == null) {
                return;
            }
            HudManager hm = p.getHudManager();
            try {
                if (hm.getCustomHud(KEY) != null) {
                    hm.removeCustomHud(pr, KEY);
                }
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] HUD de la nave: no se pudo quitar", fallo);
            }
            if (antes != null && !antes.isEmpty()) {
                try {
                    hm.showHudComponents(pr, antes.toArray(new HudComponent[0]));
                } catch (Throwable fallo) {
                    LOG.log(Level.WARNING, "[OffTheRails] HUD de la nave: no se pudo devolver el HUD vanilla", fallo);
                }
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] HUD de la nave: fallo al quitar", fallo);
        }
    }

    static boolean puesto(UUID u) {
        return u != null && OCULTOS.containsKey(u);
    }

    static void olvidar(UUID u) {
        if (u != null) {
            OCULTOS.remove(u);
            ULTIMO.remove(u);
        }
    }

    private static void volcar(UICommandBuilder c, Vista x, Vista a) {
        if (a == null || a.visto() != x.visto()) {
            c.set("#NaveRaiz.Visible", x.visto());
        }
        for (int i = 0; i < VIDAS; i++) {
            if (a == null || i < a.vidas() != i < x.vidas()) {
                c.set("#NaveVida" + i + ".Visible", i < x.vidas());
            }
        }
        for (int i = 0; i < BALAS; i++) {
            if (a == null || i < a.balas() != i < x.balas()) {
                c.set("#NaveBala" + i + ".Visible", i < x.balas());
            }
        }
        if (a == null || a.vida() != x.vida()) {
            c.set("#NaveVida.Value", x.vida());
            c.set("#NaveBrillo.Value", x.vida());
        }
        if (a == null || a.resto() != x.resto()) {
            c.set("#NaveResto.Value", x.resto());
        }
        if (a == null || a.golpe() != x.golpe()) {
            c.set("#NaveBrillo.Visible", x.golpe());
        }
        if (a == null || a.boostSi() != x.boostSi()) {
            c.set("#NaveBoostSi.Visible", x.boostSi());
            c.set("#NaveBoostNo.Visible", !x.boostSi());
        }
        if (a == null || a.boostEspera() != x.boostEspera()) {
            c.set("#NaveBoostEspera.Value", x.boostEspera());
        }
        if (a == null || a.boostUso() != x.boostUso()) {
            c.set("#NaveBoostUso.Value", x.boostUso());
        }
        if (a == null || a.quiebroSi() != x.quiebroSi()) {
            c.set("#NaveQuiebroSi.Visible", x.quiebroSi());
            c.set("#NaveQuiebroNo.Visible", !x.quiebroSi());
        }
        if (a == null || a.quiebroEspera() != x.quiebroEspera()) {
            c.set("#NaveQuiebroEspera.Value", x.quiebroEspera());
        }
        if (a == null || a.quiebroUso() != x.quiebroUso()) {
            c.set("#NaveQuiebroUso.Value", x.quiebroUso());
        }
    }

    static final class Hud extends CustomUIHud {
        private final Vista v;

        Hud(PlayerRef pr, Vista v) {
            super(pr, KEY);
            this.v = v;
        }

        @Override
        protected void build(UICommandBuilder c) {
            c.append(DOC);
            volcar(c, v, null);
        }
    }
}
