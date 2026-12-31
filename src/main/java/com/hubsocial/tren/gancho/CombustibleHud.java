package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.entity.entities.player.hud.HudManager;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class CombustibleHud {
    static final String KEY = "HSTrenGanchoCombustible";
    static final String DOC = "Hud/HS_TrenGancho/Combustible.ui";
    static final int SEGMENTOS = 20;
    static final boolean ACTIVO = false;
    private static final Map<UUID, String> ULTIMO = new ConcurrentHashMap<>();

    private CombustibleHud() {
    }

    record Vista(String titulo, int llenos, String aviso) {
        String clave() {
            return titulo + "|" + llenos + "|" + aviso;
        }
    }

    static Vista vista(double nivel, double sinComb, int palos) {
        int llenos = (int) Math.ceil(Math.max(0, Math.min(100, nivel)) / (100.0 / SEGMENTOS) - 1e-9);
        String aviso;
        if (nivel <= 0) {
            aviso = T.r("hsgancho.hud.parado", "n", Math.max(0, (long) Math.ceil(Combustible.GRACIA_S - sinComb)));
        } else if (palos == 0 && nivel < 100) {
            aviso = T.r("hsgancho.hud.faltanPalos");
        } else if (nivel <= 20) {
            aviso = T.r("hsgancho.hud.quedaPoco");
        } else {
            aviso = "";
        }
        return new Vista(T.r("hsgancho.hud.combustible", "n", Math.round(Math.ceil(nivel))), llenos, aviso);
    }

    static void refrescar(World w, boolean enPartida) {
        enPartida &= ACTIVO;
        if (!enPartida && ULTIMO.isEmpty()) {
            return;
        }
        for (PlayerRef pr : w.getPlayerRefs()) {
            try {
                Ref<EntityStore> ref = pr.getReference();
                if (ref == null || !ref.isValid()) {
                    continue;
                }
                Store<EntityStore> st = ref.getStore();
                Player p = st.getComponent(ref, Player.getComponentType());
                if (p == null) {
                    continue;
                }
                HudManager hm = p.getHudManager();
                if (!enPartida) {
                    if (ULTIMO.remove(pr.getUuid()) != null) {
                        hm.removeCustomHud(pr, KEY);
                    }
                    continue;
                }
                Vista v = vista(Combustible.nivel, Combustible.sinCombustible, MejoraHud.cuenta(st, ref, Caldera.PALO));
                String k = v.clave();
                if (hm.getCustomHud(KEY) instanceof Hud h) {
                    if (k.equals(ULTIMO.get(pr.getUuid()))) {
                        continue;
                    }
                    UICommandBuilder c = new UICommandBuilder();
                    h.volcar(c, v);
                    h.update(false, c);
                } else {
                    hm.addCustomHud(pr, new Hud(pr, v));
                }
                ULTIMO.put(pr.getUuid(), k);
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] HUD de combustible: no se pudo mostrar", t);
            }
        }
    }

    static final class Hud extends CustomUIHud {
        private final Vista v;
        private final PlayerRef pr;

        Hud(PlayerRef pr, Vista v) {
            super(pr, KEY);
            this.v = v;
            this.pr = pr;
        }

        @Override
        protected void build(UICommandBuilder c) {
            c.append(DOC);
            volcar(c, v);
        }

        void volcar(UICommandBuilder c, Vista x) {
            c.set("#ComTitulo.Text", T.resolver(x.titulo(), pr));
            c.set("#ComAviso.Text", T.resolver(x.aviso(), pr));
            for (int i = 0; i < SEGMENTOS; i++) {
                c.set("#ComSeg" + i + ".Visible", i < x.llenos());
            }
        }
    }
}
