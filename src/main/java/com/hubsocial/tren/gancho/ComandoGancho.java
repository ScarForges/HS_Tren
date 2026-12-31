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
        super("gancho", "Pruebas del gancho y los montones del tren");
        requirePermission(PERMISO);
        addSubCommand(new Dar());
        addSubCommand(new Monton());
        addSubCommand(new Ajuste("alcance", "Multiplicador de alcance (mejora; 1 = base)", 0));
        addSubCommand(new Ajuste("velocidad", "Multiplicador de velocidad (mejora; 1 = base)", 1));
        addSubCommand(new Ajuste("items", "Items por tiron (mejora; 1 = base)", 2));
        addSubCommand(new Prueba());
        addSubCommand(new DarMesa());
        addSubCommand(new NivelCmd());
        addSubCommand(new CombustibleCmd());
        addSubCommand(new CalderaCmd());
        addSubCommand(new ModeloCmd());
        addSubCommand(new CajasCmd());
        addSubCommand(new DarBloque("mapa", "Te da la mesa de seleccion de mapa", Mapa.BLOQUE, "[Mapa] Toma la mesa de mapa"));
        addSubCommand(new TrenCmd());
        addSubCommand(new RotuloCmd());
        addSubCommand(new ElegirCmd());
        addSubCommand(new TurboCmd());
    }

    static final class TurboCmd extends AbstractPlayerCommand {
        TurboCmd() {
            super("turbo", "Arranca ya el turbo del tren");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            world.execute(() -> Inventos.llenar(world));
            ctx.sendMessage(Message.raw("[Gancho] Turbo (en cuanto el tren vaya a cielo abierto)."));
        }
    }

    static final class ElegirCmd extends AbstractPlayerCommand {
        ElegirCmd() {
            super("elegir", "Salen ya las tres mejoras para elegir una");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Eleccion.pedida = true;
            ctx.sendMessage(Message.raw("[Gancho] Elige 1 de 3 (F en una)."));
        }
    }

    static final class TrenCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> rama;
        private final RequiredArg<Integer> nivel;

        TrenCmd() {
            super("tren", "Fija el nivel de una mejora del tren (motor, caldera, carga, grua, mirador, blindaje)");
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
                ctx.sendMessage(Message.raw("[Gancho] Usa /gancho tren <" + ids + "> <nivel>"));
                return;
            }
            int n = Math.max(0, Math.min(r.maximo(), nivel.get(ctx)));
            MejorasTren.Rama rr = r;
            world.execute(() -> {
                MejorasTren.fijar(rr, n);
                Inventos.estrenar(world, rr);
            });
            ctx.sendMessage(Message.raw("[Gancho] " + Pulido.conTilde(r.nombre()) + " del tren: nivel " + n + " de " + r.maximo()
                    + " (" + (n == 0 ? "sin mejorar" : r.niveles().get(n).nombre()) + ")"));
        }
    }

    static final class RotuloCmd extends AbstractPlayerCommand {
        RotuloCmd() {
            super("rotulo", "Invierte el giro de los carteles planos de las mesas (en caliente)");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            int s = Pulido.invertirRotulo();
            ctx.sendMessage(Message.raw("[Gancho] Carteles planos con giro " + (s > 0 ? "+1 (el de serie)" : "-1 (invertido)")
                    + ": vale para los que se abran desde ahora (cierra y vuelve a abrir la mesa)."));
        }
    }

    static final class CajasCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> ya;

        CajasCmd() {
            super("cajas", "Lanza ya el evento de cajas en paracaidas");
            requirePermission(PERMISO);
            ya = withRequiredArg("ya", "ya", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            if (!"ya".equalsIgnoreCase(ya.get(ctx).trim())) {
                ctx.sendMessage(Message.raw("[Gancho] Usa /gancho cajas ya"));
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
            ctx.sendMessage(Message.raw("[Gancho] Cajas en paracaidas: " + n + (t != null ? " junto al tren" : " junto a ti (no hay tren)")));
        }
    }

    static final class ModeloCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> v;

        ModeloCmd() {
            super("modelo", "Variante visual del gancho: a (garras) o b (punta de arpon)");
            requirePermission(PERMISO);
            v = withRequiredArg("variante", "a|b", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String x = v.get(ctx).trim().toLowerCase();
            if (!x.equals("a") && !x.equals("b")) {
                ctx.sendMessage(Message.raw("[Gancho] Usa /gancho modelo a|b"));
                return;
            }
            Variante.b = x.equals("b");
            int n = Variante.cambiarInventario(store, ref);
            ctx.sendMessage(Message.raw("[Gancho] Modelo " + x + (Variante.b ? " (punta de arpon)" : " (garras)") + "; ganchos cambiados en tu inventario: " + n));
        }
    }

    static final class CombustibleCmd extends AbstractPlayerCommand {
        private final RequiredArg<Integer> n;

        CombustibleCmd() {
            super("combustible", "Fija el combustible del tren (0-100 %)");
            requirePermission(PERMISO);
            n = withRequiredArg("n", "0-100", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Combustible.fijar(n.get(ctx));
            ctx.sendMessage(Message.raw("[Caldera] Combustible " + Math.round(Combustible.nivel) + " %"
                    + (Combustible.nivel <= 0 ? " (el tren se para; a los " + (int) Combustible.GRACIA_S + " s se pierde)" : "")));
        }
    }

    static final class CalderaCmd extends AbstractPlayerCommand {
        CalderaCmd() {
            super("caldera", "Estado de la caldera del tren y te da una para probar");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Vector3d c = TrenMesa.esquinaCaldera(world);
            var tx = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_FIRST).addItemStack(new ItemStack(Caldera.BLOQUE, 1));
            ctx.sendMessage(Message.raw("[Caldera] Combustible " + Math.round(Combustible.nivel) + " %, sin combustible "
                    + Math.round(Combustible.sinCombustible) + " s; caldera del tren "
                    + (c == null ? "no hay tren aqui" : "en " + Mesa.p3(c)) + "; " + (tx.succeeded() ? "toma una caldera" : "inventario lleno")));
        }
    }

    @Override
    protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
        ctx.sendMessage(Message.raw("HS_TrenGancho " + ModuloGancho.VERSION + ": alcance " + Ajustes.alcanceReal() + " b, ida "
                + Ajustes.velIdaReal() + " b/s, vuelta " + Ajustes.velVueltaReal() + " b/s, " + Ajustes.itemsPorTiron
                + " por tiron; montones aqui: " + Montones.vivos(world) + "; tren " + (AccesoTren.de(world) != null ? "si" : "no")
                + ". /gancho dar | monton palos|rocas | alcance n | velocidad n | items n | dar mesatren | mapa | mesa | nivel n | combustible n | caldera | autoprueba"));
    }

    static final class Dar extends AbstractPlayerCommand {
        Dar() {
            super("dar", "Te da el gancho");
            requirePermission(PERMISO);
            addSubCommand(new DarBloque("mesatren", "Te da la mesa de mejora del tren", MesaTren.BLOQUE, "[Tren] Toma la mesa del tren"));
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            var tx = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_FIRST).addItemStack(new ItemStack(Variante.item(), 1));
            ctx.sendMessage(Message.raw(tx.succeeded() ? "[Gancho] Toma el gancho" : "[Gancho] Inventario lleno"));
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
            ctx.sendMessage(Message.raw(tx.succeeded() ? ok : "[Gancho] Inventario lleno"));
        }
    }

    static final class DarMesa extends AbstractPlayerCommand {
        DarMesa() {
            super("mesa", "Te da la mesa de mejora del gancho");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            var tx = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_FIRST).addItemStack(new ItemStack(Mesa.BLOQUE, 1));
            ctx.sendMessage(Message.raw(tx.succeeded() ? "[Gancho] Toma la mesa de mejora" : "[Gancho] Inventario lleno"));
        }
    }

    static final class NivelCmd extends AbstractPlayerCommand {
        private final RequiredArg<Integer> n;

        NivelCmd() {
            super("nivel", "Fija tu nivel de gancho (0-" + Mejoras.MAXIMO + ")");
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
            super("Fija el nivel de gancho de un jugador (0-" + Mejoras.MAXIMO + ")");
            requirePermission(PERMISO);
            n = withRequiredArg("n", "0-" + Mejoras.MAXIMO, ArgTypes.INTEGER);
            jugador = withRequiredArg("jugador", "jugador conectado", ArgTypes.PLAYER_REF);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            fijarNivel(ctx, jugador.get(ctx), n.get(ctx));
        }
    }

    static void fijarNivel(CommandContext ctx, PlayerRef quien, int pedido) {
        if (quien == null) {
            ctx.sendMessage(Message.raw("[Gancho] No encuentro a ese jugador"));
            return;
        }
        int v = Math.max(0, Math.min(Mejoras.MAXIMO, pedido));
        Mejoras.fijar(quien.getUuid(), v);
        String txt = "[Gancho] " + quien.getUsername() + ": nivel " + v + ", alcance "
                + String.format(java.util.Locale.ROOT, "%.1f", Ajustes.alcanceDe(quien.getUuid())) + " b, " + Ajustes.itemsDe(quien.getUuid()) + " por tiron";
        ctx.sendMessage(Message.raw(txt));
    }

    static final class Monton extends AbstractPlayerCommand {
        private final RequiredArg<String> tipo;

        Monton() {
            super("monton", "Pone un monton a 10 bloques (en +X): palos, rocas, un material (cobre, savia, piel_ligera...) o todos en fila");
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
                ctx.sendMessage(Message.raw("[Gancho] " + hechos + " de " + i + " montones de material puestos"));
                return;
            }
            Materiales.Material mat = Materiales.porClave(que);
            if (mat != null) {
                Montones.Monton h = Montones.crear(world, Montones.Tipo.BIOMA, new Montones.Carga(mat.item(), 1, 3), x, z, y + 12, y - 12, false);
                ctx.sendMessage(Message.raw(h == null || h == Montones.SIN_CARGAR ? "[Gancho] No hay suelo ahi"
                        : "[Gancho] Monton de " + mat.clave() + " en " + x + "," + z + " (" + h.tirones + " tirones)"));
                return;
            }
            ctx.sendMessage(Message.raw("[Gancho] No conozco ese material. Prueba: todos, " + String.join(", ",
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
                ctx.sendMessage(Message.raw("[Gancho] Valor no valido"));
                return;
            }
            switch (cual) {
                case 0 -> Ajustes.multAlcance = Math.min(5, v);
                case 1 -> Ajustes.multVelocidad = Math.min(5, v);
                default -> Ajustes.itemsPorTiron = (int) Math.max(1, Math.min(20, v));
            }
            ctx.sendMessage(Message.raw("[Gancho] alcance " + Ajustes.alcanceReal() + " b, ida " + Ajustes.velIdaReal()
                    + " b/s, vuelta " + Ajustes.velVueltaReal() + " b/s, " + Ajustes.itemsPorTiron + " por tiron"));
        }
    }

    static final class Prueba extends AbstractPlayerCommand {
        Prueba() {
            super("autoprueba", "Monton + maniqui que dispara el gancho aqui al lado; resultado en el chat y el log");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
            Vector3d p = tc.getPosition();
            Autoprueba.lanzar(world, (int) Math.floor(p.x) + 3, (int) Math.floor(p.z) + 6, s -> {
                Bloques.log(s);
                pr.sendMessage(Message.raw(s));
            });
        }
    }
}
