package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

final class ComandoGancho extends AbstractPlayerCommand {
    static final String PERMISO = "hs.tren.admin";

    ComandoGancho() {
        super("gancho", "Grapple admin tools");
        requirePermission(PERMISO);
        addSubCommand(new Dar());
        addSubCommand(new Monton());
        addSubCommand(new Ajuste("alcance", "Range multiplier (1 = base)", 0));
        addSubCommand(new Ajuste("velocidad", "Speed multiplier (1 = base)", 1));
        addSubCommand(new Ajuste("items", "Items per pull (1 = base)", 2));
        addSubCommand(new DarMesa());
        addSubCommand(new NivelCmd());
        addSubCommand(new CombustibleCmd());
        addSubCommand(new CalderaCmd());
        addSubCommand(new ModeloCmd());
        addSubCommand(new CajasCmd());
        addSubCommand(new DarBloque("mapa", "Get the map table", Mapa.BLOQUE, "[Map] Here is the map table"));
        addSubCommand(new TrenCmd());
        addSubCommand(new RotuloCmd());
        addSubCommand(new ElegirCmd());
        addSubCommand(new TurboCmd());
    }

    static final class TurboCmd extends AbstractPlayerCommand {
        TurboCmd() {
            super("turbo", "Start the train turbo");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            world.execute(() -> Inventos.llenar(world));
            ctx.sendMessage(Message.raw("[Grapple] Turbo (as soon as the train is in the open)."));
        }
    }

    static final class ElegirCmd extends AbstractPlayerCommand {
        ElegirCmd() {
            super("elegir", "Offer the three upgrades to pick from");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Eleccion.pedida = true;
            ctx.sendMessage(Message.raw("[Grapple] Pick 1 of 3 (F on one)."));
        }
    }

    static final class TrenCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> rama;
        private final RequiredArg<Integer> nivel;

        TrenCmd() {
            super("tren", "Set the level of a train upgrade");
            requirePermission(PERMISO);
            rama = withRequiredArg("rama", "motor|caldera|carga|grua|mirador|blindaje|vagones", ArgTypes.STRING);
            nivel = withRequiredArg("nivel", "0-5", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String q = rama.get(ctx).trim().toLowerCase(java.util.Locale.ROOT).replace('ú', 'u');
            MejorasTren.Rama r = null;
            StringBuilder ids = new StringBuilder();
            for (MejorasTren.Rama x : MejorasTren.RAMAS) {
                if (!x.activa()) {
                    continue;
                }
                ids.append(ids.length() == 0 ? "" : "|").append(x.id());
                if (x.id().equals(q)) {
                    r = x;
                }
            }
            if (r == null) {
                ctx.sendMessage(Message.raw("[Grapple] Usage: /gancho tren <" + ids + "> <level>"));
                return;
            }
            int n = Math.max(0, Math.min(r.maximo(), nivel.get(ctx)));
            MejorasTren.Rama rr = r;
            world.execute(() -> {
                MejorasTren.fijar(rr, n);
                Inventos.estrenar(world, rr);
            });
            ctx.sendMessage(Message.raw("[Grapple] " + r.id() + ": level " + n + " of " + r.maximo()
                    + " (" + (n == 0 ? "base" : T.resolver(MejorasTren.nivelT(r, n), pr)) + ")"));
        }
    }

    static final class RotuloCmd extends AbstractPlayerCommand {
        RotuloCmd() {
            super("rotulo", "Flip the flat bench signs");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            int s = Pulido.invertirRotulo();
            ctx.sendMessage(Message.raw("[Grapple] Flat signs turned " + (s > 0 ? "+1 (default)" : "-1 (inverted)")
                    + ": close and reopen the bench to see it."));
        }
    }

    static final class CajasCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> ya;

        CajasCmd() {
            super("cajas", "Drop the parachute crates now");
            requirePermission(PERMISO);
            ya = withRequiredArg("ya", "ya", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            if (!"ya".equalsIgnoreCase(ya.get(ctx).trim())) {
                ctx.sendMessage(Message.raw("[Grapple] Usage: /gancho cajas ya"));
                return;
            }
            AccesoTren.Estado t = AccesoTren.de(world);
            int n;
            if (t != null) {
                n = Cajas.evento(world, t, Gancho.velTren(world));
            } else {
                Vector3d p = store.getComponent(ref, TransformComponent.getComponentType()).getPosition();
                n = Cajas.lanzar(world, p.x - 12, (int) Math.floor(p.z), (int) Math.floor(p.y), true);
            }
            ctx.sendMessage(Message.raw("[Grapple] Parachute crates: " + n + (t != null ? " by the train" : " next to you (no train)")));
        }
    }

    static final class ModeloCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> v;

        ModeloCmd() {
            super("modelo", "Grapple look: a (claws) or b (harpoon tip)");
            requirePermission(PERMISO);
            v = withRequiredArg("variante", "a|b", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String x = v.get(ctx).trim().toLowerCase();
            if (!x.equals("a") && !x.equals("b")) {
                ctx.sendMessage(Message.raw("[Grapple] Usage: /gancho modelo a|b"));
                return;
            }
            Variante.b = x.equals("b");
            int n = Variante.cambiarInventario(store, ref);
            ctx.sendMessage(Message.raw("[Grapple] Model " + x + (Variante.b ? " (harpoon tip)" : " (claws)") + "; grapples changed in your inventory: " + n));
        }
    }

    static final class CombustibleCmd extends AbstractPlayerCommand {
        private final RequiredArg<Integer> n;

        CombustibleCmd() {
            super("combustible", "Set the train fuel (0-100 %)");
            requirePermission(PERMISO);
            n = withRequiredArg("n", "0-100", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Combustible.fijar(n.get(ctx));
            ctx.sendMessage(Message.raw("[Boiler] Fuel " + Math.round(Combustible.nivel) + " %"
                    + (Combustible.nivel <= 0 ? " (the train stops; the run is lost after " + (int) Combustible.GRACIA_S + " s)" : "")));
        }
    }

    static final class CalderaCmd extends AbstractPlayerCommand {
        CalderaCmd() {
            super("caldera", "Boiler status, and get one");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Vector3d c = TrenMesa.esquinaCaldera(world);
            var tx = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_FIRST).addItemStack(new ItemStack(Caldera.BLOQUE, 1));
            ctx.sendMessage(Message.raw("[Boiler] Fuel " + Math.round(Combustible.nivel) + " %, out of fuel "
                    + Math.round(Combustible.sinCombustible) + " s; train boiler "
                    + (c == null ? "no train here" : "at " + Mesa.p3(c)) + "; " + (tx.succeeded() ? "here is a boiler" : "inventory full")));
        }
    }

    @Override
    protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
        ctx.sendMessage(Message.raw("Off The Rails " + ModuloGancho.VERSION + ": range " + Ajustes.alcanceReal() + " b, out "
                + Ajustes.velIdaReal() + " b/s, back " + Ajustes.velVueltaReal() + " b/s, " + Ajustes.itemsPorTiron
                + " per pull; piles here: " + Montones.vivos(world) + "; train " + (AccesoTren.de(world) != null ? "yes" : "no")
                + ". /gancho dar | monton palos|rocas | alcance n | velocidad n | items n | dar mesatren | mapa | mesa | nivel n | combustible n | caldera"));
    }

    static final class Dar extends AbstractPlayerCommand {
        Dar() {
            super("dar", "Get the grapple");
            requirePermission(PERMISO);
            addSubCommand(new DarBloque("mesatren", "Get the train upgrade bench", MesaTren.BLOQUE, "[Train] Here is the train bench"));
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            var tx = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_FIRST).addItemStack(new ItemStack(Variante.item(), 1));
            ctx.sendMessage(Message.raw(tx.succeeded() ? "[Grapple] Here is the grapple" : "[Grapple] Inventory full"));
        }
    }

    static final class DarBloque extends AbstractPlayerCommand {
        private final String item, ok;

        DarBloque(String nombre, String desc, String item, String ok) {
            super(nombre, desc);
            requirePermission(PERMISO);
            this.item = item;
            this.ok = ok;
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            var tx = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_FIRST).addItemStack(new ItemStack(item, 1));
            ctx.sendMessage(Message.raw(tx.succeeded() ? ok : "[Grapple] Inventory full"));
        }
    }

    static final class DarMesa extends AbstractPlayerCommand {
        DarMesa() {
            super("mesa", "Get the grapple upgrade bench");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            var tx = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_FIRST).addItemStack(new ItemStack(Mesa.BLOQUE, 1));
            ctx.sendMessage(Message.raw(tx.succeeded() ? "[Grapple] Here is the upgrade bench" : "[Grapple] Inventory full"));
        }
    }

    static final class NivelCmd extends AbstractPlayerCommand {
        private final RequiredArg<Integer> n;

        NivelCmd() {
            super("nivel", "Set your grapple level (0-" + Mejoras.MAXIMO + ")");
            requirePermission(PERMISO);
            n = withRequiredArg("n", "0-" + Mejoras.MAXIMO, ArgTypes.INTEGER);
            addUsageVariant(new NivelOtro());
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            fijarNivel(ctx, pr, n.get(ctx));
        }
    }

    static final class NivelOtro extends AbstractPlayerCommand {
        private final RequiredArg<Integer> n;
        private final RequiredArg<PlayerRef> jugador;

        NivelOtro() {
            super("Set a player's grapple level (0-" + Mejoras.MAXIMO + ")");
            requirePermission(PERMISO);
            n = withRequiredArg("n", "0-" + Mejoras.MAXIMO, ArgTypes.INTEGER);
            jugador = withRequiredArg("jugador", "online player", ArgTypes.PLAYER_REF);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            fijarNivel(ctx, jugador.get(ctx), n.get(ctx));
        }
    }

    static void fijarNivel(CommandContext ctx, PlayerRef quien, int pedido) {
        if (quien == null) {
            ctx.sendMessage(Message.raw("[Grapple] Player not found"));
            return;
        }
        int v = Math.max(0, Math.min(Mejoras.MAXIMO, pedido));
        Mejoras.fijar(quien.getUuid(), v);
        String txt = "[Grapple] " + quien.getUsername() + ": level " + v + ", range "
                + String.format(java.util.Locale.ROOT, "%.1f", Ajustes.alcanceDe(quien.getUuid())) + " b, " + Ajustes.itemsDe(quien.getUuid()) + " per pull";
        ctx.sendMessage(Message.raw(txt));
    }

    static final class Monton extends AbstractPlayerCommand {
        private final RequiredArg<String> tipo;

        Monton() {
            super("monton", "Place a pile 10 blocks away: sticks, rocks, a material or all of them");
            requirePermission(PERMISO);
            tipo = withRequiredArg("tipo", "palos | rocas | material | todos", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
            Vector3d p = new Vector3d(tc.getPosition());
            String que = tipo.get(ctx);
            int x = (int) Math.floor(p.x) + 10, z = (int) Math.floor(p.z), y = (int) Math.floor(p.y);
            if ("todos".equalsIgnoreCase(que)) {
                int i = 0, hechos = 0;
                for (Materiales.Material mat : Materiales.POR_ITEM.values()) {
                    Montones.Monton h = Montones.crear(world, Montones.Tipo.BIOMA, new Montones.Carga(mat.item(), 1, 3), x + 8 * (i / 2),
                            z + (i % 2 == 0 ? -5 : 5), y + 12, y - 12, false);
                    i++;
                    if (h != null && h != Montones.SIN_CARGAR) {
                        hechos++;
                    }
                }
                ctx.sendMessage(Message.raw("[Grapple] " + hechos + " of " + i + " piles placed"));
                return;
            }
            Materiales.Material mat = Materiales.porClave(que);
            if (mat != null) {
                Montones.Monton h = Montones.crear(world, Montones.Tipo.BIOMA, new Montones.Carga(mat.item(), 1, 3), x, z, y + 12, y - 12, false);
                ctx.sendMessage(Message.raw(h == null || h == Montones.SIN_CARGAR ? "[Grapple] No ground there"
                        : "[Grapple] Pile of " + mat.clave() + " at " + x + "," + z + " (" + h.tirones + " pulls)"));
                return;
            }
            ctx.sendMessage(Message.raw("[Grapple] Unknown material. Try: todos, " + String.join(", ",
                    Materiales.POR_ITEM.values().stream().map(Materiales.Material::clave).toList())));
        }
    }

    static final class Ajuste extends AbstractPlayerCommand {
        private final RequiredArg<Double> valor;
        private final int cual;

        Ajuste(String nombre, String desc, int cual) {
            super(nombre, desc);
            requirePermission(PERMISO);
            this.cual = cual;
            valor = withRequiredArg("n", desc, ArgTypes.DOUBLE);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            double v = valor.get(ctx);
            if (!Double.isFinite(v) || v <= 0) {
                ctx.sendMessage(Message.raw("[Grapple] Invalid value"));
                return;
            }
            switch (cual) {
                case 0 -> Ajustes.multAlcance = Math.min(5, v);
                case 1 -> Ajustes.multVelocidad = Math.min(5, v);
                default -> Ajustes.itemsPorTiron = (int) Math.max(1, Math.min(20, v));
            }
            ctx.sendMessage(Message.raw("[Grapple] range " + Ajustes.alcanceReal() + " b, out " + Ajustes.velIdaReal()
                    + " b/s, back " + Ajustes.velVueltaReal() + " b/s, " + Ajustes.itemsPorTiron + " per pull"));
        }
    }
}
