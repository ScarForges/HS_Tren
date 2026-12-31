package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.entity.entities.player.hud.HudManager;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class MejoraHud {
    static final boolean ACTIVO = false;

    static final String KEY = "HSTrenGanchoMejora";
    static final String DOC = "Hud/HS_TrenGancho/Mejora.ui";
    static final int FILAS = 4;
    static final Map<UUID, Vista> FORZADA = new ConcurrentHashMap<>();
    private static final Map<UUID, String> ULTIMO = new ConcurrentHashMap<>();

    private MejoraHud() {
    }

    static String nombre(String item) {
        return switch (item) {
            case "Ingredient_Stick" -> T.r("hsgancho.material.palos");
            case "Rubble_Stone" -> T.r("hsgancho.material.piedra");
            case "Rail" -> T.r("hsgancho.material.railes");
            case "Ingredient_Charcoal" -> T.r("hsgancho.material.carbon");
            case "Ingredient_Bar_Cobalt" -> T.r("hsgancho.material.cobalto");
            case "Ingredient_Bar_Iron" -> T.r("hsgancho.material.hierro");
            case "Ingredient_Bar_Copper" -> T.r("hsgancho.material.cobre");
            case "Ingredient_Bar_Silver" -> T.r("hsgancho.material.plata");
            case "Ingredient_Bar_Gold" -> T.r("hsgancho.material.oro");
            case "Ingredient_Bar_Adamantite" -> T.r("hsgancho.material.adamantita");
            case "Ingredient_Leather_Light" -> T.r("hsgancho.material.cueroLigero");
            case "Ingredient_Leather_Medium" -> T.r("hsgancho.material.cueroMedio");
            case "Ingredient_Leather_Heavy" -> T.r("hsgancho.material.cueroPesado");
            default -> item;
        };
    }

    record Vista(String titulo, String[] nombres, String[] cuentas, boolean[] ok) {
        String clave() {
            return titulo + "|" + String.join(",", nombres) + "|" + String.join(",", cuentas);
        }
    }

    static int cuenta(Store<EntityStore> st, Ref<EntityStore> ref, String item) {
        int[] n = {0};
        try {
            var inv = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            if (inv != null) {
                inv.forEach((slot, s) -> {
                    if (s != null && item.equals(s.getItemId())) {
                        n[0] += s.getQuantity();
                    }
                });
            }
        } catch (Throwable t) {
            return 0;
        }
        return n[0];
    }

    static Vista deCoste(String titulo, List<Mejoras.Material> c, Store<EntityStore> st, Ref<EntityStore> ref) {
        String[] nom = new String[FILAS], cue = new String[FILAS];
        boolean[] ok = new boolean[FILAS];
        for (int i = 0; i < FILAS; i++) {
            if (c != null && i < c.size()) {
                Mejoras.Material m = c.get(i);
                int t = Math.min(cuenta(st, ref, m.item()), 9999);
                nom[i] = nombre(m.item());
                cue[i] = t + " / " + m.cantidad();
                ok[i] = t >= m.cantidad();
            } else {
                nom[i] = "";
                cue[i] = "";
            }
        }
        return new Vista(titulo, nom, cue, ok);
    }

    static Vista vista(UUID u, Store<EntityStore> st, Ref<EntityStore> ref) {
        Vista f = FORZADA.get(u);
        if (f != null) {
            return f;
        }
        String[] nom = new String[FILAS], cue = new String[FILAS];
        boolean[] ok = new boolean[FILAS];
        Mejoras.Nivel sig = Mejoras.siguiente(u);
        if (sig == null) {
            for (int i = 0; i < FILAS; i++) {
                nom[i] = "";
                cue[i] = "";
            }
            return new Vista(T.r("hsgancho.hud.maximo", "max", Mejoras.MAXIMO), nom, cue, ok);
        }
        List<Mejoras.Material> c = sig.coste();
        for (int i = 0; i < FILAS; i++) {
            if (i < c.size()) {
                Mejoras.Material m = c.get(i);
                int t = Math.min(cuenta(st, ref, m.item()), 9999);
                nom[i] = nombre(m.item());
                cue[i] = t + " / " + m.cantidad();
                ok[i] = t >= m.cantidad();
            } else {
                nom[i] = "";
                cue[i] = "";
            }
        }
        return new Vista(T.r("hsgancho.hud.nivel", "n", Mejoras.nivel(u) + 1, "nivel", Mejoras.nombreT(sig)), nom, cue, ok);
    }

    static void refrescar(World w, boolean enPartida) {
        enPartida &= ACTIVO;
        for (PlayerRef pr : w.getPlayerRefs()) {
            pintar(pr, enPartida);
        }
    }

    static void pintar(PlayerRef pr, boolean enPartida) {
        {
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
                if (!enPartida) {
                    if (ULTIMO.remove(pr.getUuid()) != null) {
                        hm.removeCustomHud(pr, KEY);
                    }
                    return;
                }
                Vista v = vista(pr.getUuid(), st, ref);
                String k = v.clave();
                if (hm.getCustomHud(KEY) instanceof Hud h) {
                    if (k.equals(ULTIMO.get(pr.getUuid()))) {
                        return;
                    }
                    UICommandBuilder c = new UICommandBuilder();
                    h.volcar(c, v);
                    h.update(false, c);
                } else {
                    hm.addCustomHud(pr, new Hud(pr, v));
                }
                ULTIMO.put(pr.getUuid(), k);
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] HUD de mejora: no se pudo mostrar", t);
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
            c.set("#MejTitulo.Text", T.resolver(x.titulo(), pr));
            for (int i = 0; i < FILAS; i++) {
                c.set("#MejNom" + i + ".Text", T.resolver(x.nombres()[i], pr));
                c.set("#MejCta" + i + ".Text", x.cuentas()[i]);
                c.set("#MejOk" + i + ".Visible", x.ok()[i]);
            }
        }
    }
}
