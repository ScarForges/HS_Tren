package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

public final class ComandoTren extends AbstractPlayerCommand {
    static final String PERMISO = "hs.tren.admin";
    public static final String VERSION = "0.50.5";

    ComandoTren() {
        super("tren", "Off The Rails: run status and admin tools");
        requirePermission(PERMISO);
        addSubCommand(new Velocidad());
        addSubCommand(new Cumplir());
        addSubCommand(new Reiniciar());
        addSubCommand(new AsaltosOnOff());
        addSubCommand(new Asalto());
        addSubCommand(new JefeCmd());
        addSubCommand(new TramoCmd());
        addSubCommand(new ZonaCmd());
        addSubCommand(new DespegueCmd());
        addSubCommand(new CinematicaCmd());
        addSubCommand(new TurboCmd());
        addSubCommand(new FaseCmd());
        addSubCommand(new Saltar());
        addSubCommand(new SaltoCmd());
        addSubCommand(new MomentoCmd());
        addSubCommand(new PlanosOnOff());
        addSubCommand(new PasajerosOnOff());
        addSubCommand(new NaveOnOff());
        addSubCommand(new SerpienteOnOff());
        addSubCommand(new ArosOnOff());
        addSubCommand(new GlobosOnOff());
        addSubCommand(new VidaCmd());
        addSubCommand(new InclinarCmd());
        addSubCommand(new AcosoCmd());
        addSubCommand(new PlanoCmd());
        addSubCommand(new HoraCmd());
        addSubCommand(new RitmoCmd());
    }

    static final class ZonaCmd extends AbstractPlayerCommand {
        private final RequiredArg<Integer> valor;

        ZonaCmd() {
            super("zona", "Start a run in Zone 1 (Solid Ground), Zone 2 (The Abyss) or Zone 3 (Outer Space)");
            requirePermission(PERMISO);
            valor = withRequiredArg("n", "1 | 2 | 3", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            int z = valor.get(ctx);
            if (z < 1 || z > 3) {
                ctx.sendMessage(Message.raw("[Train] Usage: /tren zona <1|2|3> (1 Solid Ground, 2 The Abyss, 3 Outer Space)"));
                return;
            }
            Cinematica.parar();
            Prefabs.olvidar();
            Partida.P.faseInicio = z >= 2 ? Fases.MAX : 1;
            Partida.P.reiniciar(Tramos.primerTramo(z));
            ctx.sendMessage(Message.raw("[Train] Preparing " + T.resolver(Tramos.nombreZona(z), pr) + (z >= 2 ? " with the late-game train (stage "
                    + Fases.MAX + ")" : "") + "..."));
        }
    }

    static final class DespegueCmd extends AbstractPlayerCommand {
        private final OptionalArg<Integer> fase;
        private final OptionalArg<String> ver;

        DespegueCmd() {
            super("despegue", "New run just before the ramp to Space (locomotive and 3 wagons by default)");
            requirePermission(PERMISO);
            fase = withOptionalArg("fase", "1-5 (4 = locomotive and 3 wagons)", ArgTypes.INTEGER);
            ver = withOptionalArg("ver", "si: only show the status", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            if (ver.provided(ctx)) {
                ctx.sendMessage(Message.raw("[Train] Launch: " + Despegue.resumen()));
                return;
            }
            int f = fase.provided(ctx) ? Math.max(1, Math.min(Fases.MAX, fase.get(ctx))) : Despegue.FASE_PRUEBA;
            Cinematica.parar();
            Prefabs.olvidar();
            double x = Despegue.xPrueba(f);
            Partida.P.prepararDespegue(f);
            Partida.P.reiniciarEnX(Tramos.SIERRAS, x);
            ctx.sendMessage(Message.raw("[Train] Preparing the jump to Space (stage " + f + ", x=" + (int) x
                    + "): the train leaves as soon as you get on."));
        }
    }

    static final class CinematicaCmd extends AbstractPlayerCommand {
        private final OptionalArg<String> estado;

        CinematicaCmd() {
            super("cinematica", "Play or stop the cinematic tour through the 3 zones");
            requirePermission(PERMISO);
            estado = withOptionalArg("estado", "on | off", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = estado.provided(ctx) ? estado.get(ctx).trim().toLowerCase(java.util.Locale.ROOT) : "";
            boolean apagar = v.equals("off") || v.equals("no") || v.equals("parar") || v.equals("stop") || (v.isEmpty() && Cinematica.enMarcha());
            if (apagar) {
                Cinematica.parar();
                ctx.sendMessage(Message.raw("[Train] Cinematic stopped."));
                return;
            }
            Prefabs.olvidar();
            Cinematica.empezar();
            ctx.sendMessage(Message.raw("[Train] Cinematic requested: the sets take 1-2 min to load, then Zones 1, 2 and 3 play in a row. Use /tren cinematica again to stop."));
        }
    }

    static final class TurboCmd extends AbstractPlayerCommand {
        TurboCmd() {
            super("turbo", "Fire the train turbo, same as F on the lever");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Train] No active run."));
                return;
            }
            j.mundo.execute(() -> j.turbo(pr));
        }
    }

    static final class HoraCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        HoraCmd() {
            super("hora", "Time of day: auto (follows the train), off (vanilla clock) or a fixed hour 0-24");
            requirePermission(PERMISO);
            valor = withRequiredArg("hora", "auto | off | 0-24", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT).replace(',', '.');
            Juego j = Partida.P.activo;
            if (v.equals("off") || v.equals("no")) {
                Jornada.activa = false;
                Jornada.fija = -1;
                if (j != null) {
                    j.mundo.execute(() -> Jornada.soltar(j.mundo));
                }
                ctx.sendMessage(Message.raw("[Train] Time of day: vanilla clock"));
                return;
            }
            Jornada.activa = true;
            if (v.equals("auto") || v.equals("on") || v.equals("si")) {
                Jornada.fija = -1;
                ctx.sendMessage(Message.raw("[Train] Time of day: follows the train"));
                return;
            }
            double h;
            try {
                h = Double.parseDouble(v);
            } catch (NumberFormatException e) {
                ctx.sendMessage(Message.raw("[Train] Usage: /tren hora auto | off | 0-24"));
                return;
            }
            h = ((h % 24) + 24) % 24;
            Jornada.fija = h / 24.0;
            ctx.sendMessage(Message.raw("[Train] Fixed time: " + String.format(java.util.Locale.ROOT, "%.1f", h) + " h (auto to go back)"));
        }
    }

    static final class PasajerosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        PasajerosOnOff() {
            super("pasajeros", "Jumps and ladders while the train moves (on|off)");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            boolean on = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            Pasajeros.activo = on;
            ctx.sendMessage(Message.raw("[Train] Passengers " + (on ? "on" : "off") + " (pushes " + Pasajeros.empujones
                    + ", boardings " + Pasajeros.subidas + ")"));
        }
    }

    static final class NaveOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        NaveOnOff() {
            super("nave", "Zone 3 and boss: fly the train (look to steer, W/S speed, A/D, jump/crouch, sprint to boost, click to shoot)");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off | invertir | camara | camara1 | camara2 | fisica | quiebro | boost | ver", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            String que;
            if (v.equals("invertir")) {
                que = Nave.girarTeclas() ? "keys inverted" : "keys normal";
            } else if (v.equals("camara")) {
                Nave.centrarCamara();
                que = "camera reset behind the train";
            } else if (v.equals("camara1") || v.equals("camara2")) {
                Nave.ponerVista(v.endsWith("2") ? Timon.CUERPO : Timon.ORBITA);
                que = v.endsWith("2") ? "camera 2 (body)" : "camera 1 (orbit)";
            } else if (v.equals("fisica")) {
                Nave.fisica = !Nave.fisica;
                que = "(physics: no effect, the train goes where the pilot looks)";
            } else if (v.equals("quiebro")) {
                Juego jq = Partida.P.activo;
                if (jq != null) {
                    jq.mundo.execute(Nave::forzarQuiebro);
                }
                que = "dodge right";
            } else if (v.equals("boost")) {
                Juego jb = Partida.P.activo;
                if (jb != null) {
                    jb.mundo.execute(() -> Nave.forzarBoost(jb));
                }
                que = "boost";
            } else if (v.equals("ver")) {
                que = Nave.activo ? "on" : "off";
            } else {
                boolean on = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
                Nave.activo = on;
                que = on ? "on" : "off (back to the track and the normal camera)";
            }
            Juego j = Partida.P.activo;
            String donde = j == null ? "" : String.format(java.util.Locale.ROOT, "; now y %+.1f z %+.1f", j.tren.navY, j.tren.navZ);
            ctx.sendMessage(Message.raw("[Train] Ship " + que + " (" + Nave.resumen() + donde + ")"));
        }
    }

    static final class SerpienteOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        SerpienteOnOff() {
            super("serpiente", "Zone 3: the train splits into a flying snake");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off | ver", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            if (!v.equals("ver")) {
                Serpiente.activo = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            }
            ctx.sendMessage(Message.raw("[Train] Snake " + Serpiente.resumen()));
        }
    }

    static final class ArosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        ArosOnOff() {
            super("aros", "Zone 3: rings and kills order (on) or boiler order (off)");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off | ver", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            if (!v.equals("ver")) {
                Aros.activo = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            }
            ctx.sendMessage(Message.raw("[Train] Rings " + Aros.resumen()));
        }
    }

    static final class GlobosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        GlobosOnOff() {
            super("globos", "Zone 3: flying critters ahead of the train");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off | ver", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            if (!v.equals("ver")) {
                GlobosGoblin.activo = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            }
            ctx.sendMessage(Message.raw("[Train] Critters " + GlobosGoblin.resumen()));
        }
    }

    static final class VidaCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        VidaCmd() {
            super("vida", "Ship: train health and its 3 lives (llena = refill, caer = lose one)");
            requirePermission(PERMISO);
            valor = withRequiredArg("accion", "ver | on | off | llena | caer", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            Juego j = Partida.P.activo;
            switch (v) {
                case "on", "si", "true", "1" -> VidaTren.activo = true;
                case "off", "no", "false", "0" -> VidaTren.activo = false;
                case "llena" -> {
                    if (j != null) {
                        j.mundo.execute(j.vidaTren::llenar);
                    }
                }
                case "caer" -> {
                    if (j != null) {
                        j.mundo.execute(j.vidaTren::forzarCaida);
                    }
                }
                default -> {
                }
            }
            ctx.sendMessage(Message.raw("[Train] Train health: " + (j == null ? "no active run" : j.vidaTren.resumen())));
        }
    }

    static final class InclinarCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        InclinarCmd() {
            super("inclinar", "Train tilt for the ship and wagons (on by default)");
            requirePermission(PERMISO);
            valor = withRequiredArg("accion", "on | off | ver | prueba", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            Juego j = Partida.P.activo;
            switch (v) {
                case "on", "si", "true", "1" -> Inclina.giran = true;
                case "off", "no", "false", "0" -> Inclina.giran = false;
                case "prueba" -> {
                    if (j != null) {
                        j.mundo.execute(() -> Inclina.prueba(j));
                    }
                }
                default -> {
                }
            }
            ctx.sendMessage(Message.raw("[Train] Tilt: " + Inclina.resumen()));
        }
    }

    static final class AcosoCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        AcosoCmd() {
            super("acoso", "Zone 3: attacks from the Orbital Megagobliterator");
            requirePermission(PERMISO);
            valor = withRequiredArg("accion", "on | off | ver | andanada | cohete | rayo", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            switch (v) {
                case "on", "si", "true", "1" -> Acoso.activo = true;
                case "off", "no", "false", "0" -> Acoso.activo = false;
                case "andanada" -> Acoso.forzar(Acoso.Tipo.ANDANADA);
                case "cohete" -> Acoso.forzar(Acoso.Tipo.COHETE);
                case "rayo" -> Acoso.forzar(Acoso.Tipo.RAYO);
                default -> {
                }
            }
            ctx.sendMessage(Message.raw("[Train] Orbital attacks: " + Acoso.resumen()));
        }
    }

    static final class PlanosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        PlanosOnOff() {
            super("planos", "Turn cinematic camera shots on or off");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            boolean on = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            Planos.activos = on;
            Juego j = Partida.P.activo;
            if (!on && j != null) {
                j.mundo.execute(() -> Planos.soltarTodos(j.mundo));
            }
            ctx.sendMessage(Message.raw("[Train] Cinematic shots " + (on ? "on" : "off")));
        }
    }

    static final class PlanoCmd extends AbstractPlayerCommand {
        private final OptionalArg<String> tipo;

        PlanoCmd() {
            super("plano", "Play a camera shot now");
            requirePermission(PERMISO);
            tipo = withOptionalArg("tipo", "salida|tunel|mirador|puente|asalto|aereo|salto|momento|ocaso|alba", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            String t = tipo.provided(ctx) ? tipo.get(ctx).trim().toLowerCase(java.util.Locale.ROOT) : "asalto";
            if (j == null) {
                ctx.sendMessage(Message.raw("[Train] No active run."));
                return;
            }
            j.mundo.execute(() -> {
                Vector3d p = j.tren.posicion();
                if (p == null) {
                    return;
                }
                Store<EntityStore> st = j.mundo.getEntityStore().getStore();
                int frente = (int) Math.floor(p.x + Fases.actual().x1 + 1);
                Planos.forzarSiguiente();
                switch (t) {
                    case "salida" -> Planos.salida(j, p, st);
                    case "mirador" -> Planos.mirador(j, frente + 25, st);
                    case "tunel" -> Planos.tunel(j, frente + 40, st);
                    case "puente" -> {
                        int[] pu = j.via.puenteDesde(frente);
                        if (pu != null) {
                            Planos.puente(j, pu[0], pu[1], pu[2], st);
                        } else {
                            Planos.puente(j, frente + 30, frente + 60, 20, st);
                        }
                    }
                    case "aereo" -> Planos.asalto(j, 0, st);
                    case "salto" -> Planos.salto(j, frente + 14, 8, st);
                    case "momento" -> Planos.momento(j, st);
                    case "ocaso" -> Planos.contraluz(j, true, st);
                    case "alba" -> Planos.contraluz(j, false, st);
                    default -> Planos.asalto(j, 1, st);
                }
            });
            ctx.sendMessage(Message.raw("[Train] Shot: " + t));
        }
    }

    static final class SaltoCmd extends AbstractPlayerCommand {
        SaltoCmd() {
            super("salto", "Make the train jump now");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j != null) {
                j.tren.salto.pedir(Momentos.ALTO, Salto.GRAVEDAD);
            }
            ctx.sendMessage(Message.raw(j == null ? "[Train] No active run." : "[Train] Jump!"));
        }
    }

    static final class MomentoCmd extends AbstractPlayerCommand {
        private final OptionalArg<Integer> bioma;

        MomentoCmd() {
            super("momento", "Play the biome's big moment now (or another one, 1-10)");
            requirePermission(PERMISO);
            bioma = withOptionalArg("bioma", "1-10", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            Momentos.Tipo[] q = Momentos.Tipo.values();
            int n = bioma.provided(ctx) ? bioma.get(ctx) : j == null ? 1 : j.tramo + 1;
            if (j == null || n < 1 || n > q.length) {
                ctx.sendMessage(Message.raw(j == null ? "[Train] No active run." : "[Train] Usage: /tren momento --bioma <1-10>"));
                return;
            }
            j.mundo.execute(() -> {
                Juego a = Partida.P.activo;
                if (a != null) {
                    a.momentos.forzar(q[n - 1]);
                }
            });
            ctx.sendMessage(Message.raw("[Train] Big moment: " + T.resolver(q[n - 1].titulo, pr)));
        }
    }

    static final class FaseCmd extends AbstractPlayerCommand {
        private final RequiredArg<Integer> valor;

        FaseCmd() {
            super("fase", "Change the train stage (1 handcar .. 5 full train)");
            requirePermission(PERMISO);
            valor = withRequiredArg("n", "1-" + Fases.MAX, ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            int n = valor.get(ctx);
            Juego j = Partida.P.activo;
            if (n < 1 || n > Fases.MAX) {
                ctx.sendMessage(Message.raw("[Train] Usage: /tren fase <1-" + Fases.MAX + ">"));
                return;
            }
            if (j == null) {
                ctx.sendMessage(Message.raw("[Train] No active run."));
                return;
            }
            j.mundo.execute(() -> {
                Juego a = Partida.P.activo;
                if (a != null) {
                    a.cambiarFase(n);
                }
            });
            ctx.sendMessage(Message.raw("[Train] Stage " + n + " (" + T.resolver(Fases.de(n).nombre, pr) + "): rebuilding the train on the move."));
        }
    }

    static final class Saltar extends AbstractPlayerCommand {
        Saltar() {
            super("saltar", "Skip Cubi's tutorial");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            if (Antesala.pulsar(world, pr)) {
                return;
            }
            if (!Tutorial.activo()) {
                ctx.sendMessage(Message.raw("No tutorial running."));
                return;
            }
            Tutorial.saltarTodo(world);
        }
    }

    @Override
    protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
        Partida pa = Partida.P;
        Juego j = pa.activo;
        if (j == null) {
            ctx.sendMessage(Message.raw("The train is getting ready: the run starts on its own."));
            return;
        }
        boolean staff = pr == null || pr.hasPermission(PERMISO);
        String encargo = j.abierto ? (j.tramo >= Tramos.TUNELES ? "Order done: go get the boss!" : "Order done: the pass is open!")
                : "Boiler: " + T.resolver(pa.progresoTexto(), pr);
        ctx.sendMessage(Message.raw("Section " + (pa.tramo + 1) + " of " + Tramos.TRAMOS.length + " · " + nombre(pa.tramo, pr) + ". " + encargo
                + ". " + T.resolver(T.r("hstren.tramo." + pa.tramo + ".pista"), pr) + " Take the order to " + T.resolver(Fases.actual().dondeCaldera, pr) + " (F on the boiler starts or stops the train)."));
        if (pr != null) {
            Juego.titulo(pr, "Section " + (pa.tramo + 1) + " · " + nombre(pa.tramo, pr), encargo, false);
        }
        if (!staff) {
            return;
        }
        Vector3d p = j.ultimaPos;
        ctx.sendMessage(Message.raw("Off The Rails " + VERSION + ": section " + (pa.tramo + 1) + " (" + nombre(pa.tramo, pr) + ") in " + j.mundo.getName()
                + " (" + Tramos.ruta() + "), x=" + (p == null ? "?" : (int) p.x) + (j.tramo < Tramos.TUNELES ? " (border " + Tramos.FRONTERA[j.tramo]
                + (j.abierto ? ", pass open" : ", pass closed") + ")" : "") + ", " + j.estado + ", "
                + String.format(java.util.Locale.ROOT, "%.1f", j.tren.velocidad) + " b/s. Stage " + Fases.actual().n + " (" + T.resolver(Fases.actual().nombre, pr) + ")"
                + (j.tren.reconstruyendo() ? ", changing" : "") + ". Boiler: " + T.resolver(pa.progresoTexto(), pr)
                + ". Raids " + (Asaltos.activos ? "on" : "off") + " (" + j.asaltos.vivos() + " alive)"
                + ". Commands: /tren zona <1-3> | cinematica | velocidad <n|-1> | cumplir | reiniciar | tramo <1-" + Tramos.TRAMOS.length + "> | fase <1-5> | asaltos <on|off> | asalto | jefe | salto | momento | planos <on|off> | plano | hora <auto|off|0-24>"));
    }

    static final class Velocidad extends AbstractPlayerCommand {
        private final RequiredArg<Double> valor;

        Velocidad() {
            super("velocidad", "Force the speed (blocks/s, 0-30); -1 goes back to normal");
            requirePermission(PERMISO);
            valor = withRequiredArg("bloques", "blocks per second, -1 = normal", ArgTypes.DOUBLE);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Train] No active run."));
                return;
            }
            double v = valor.get(ctx);
            double vf = !Double.isFinite(v) || v < 0 ? -1 : Math.min(30, v);
            j.mundo.execute(() -> j.velocidadForzada = vf);
            ctx.sendMessage(Message.raw("[Train] Speed " + (vf < 0 ? "back to normal" : vf + " b/s")));
        }
    }

    static final class Cumplir extends AbstractPlayerCommand {
        Cumplir() {
            super("cumplir", "Complete the boiler order (opens the pass or starts the boss)");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Train] No active run."));
                return;
            }
            j.mundo.execute(() -> {
                if (j.estado == Juego.Estado.ESPERA) {
                    j.cuenta = 0;
                    return;
                }
                if (j.estado != Juego.Estado.MARCHA) {
                    return;
                }
                for (Tramos.Pedido p : Partida.P.encargo()) {
                    Partida.P.entregado.put(p.item(), p.cantidad());
                }
                j.encargoCumplido();
            });
            ctx.sendMessage(Message.raw("[Train] Order completed."));
        }
    }

    static final class Reiniciar extends AbstractPlayerCommand {
        Reiniciar() {
            super("reiniciar", "Start a new run from section 1");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Prefabs.olvidar();
            Cinematica.parar();
            Partida.P.reiniciar();
            ctx.sendMessage(Message.raw("[Train] New run: preparing section 1..."));
        }
    }

    static final class TramoCmd extends AbstractPlayerCommand {
        private final RequiredArg<Integer> valor;

        TramoCmd() {
            super("tramo", "Start a new run at that section");
            requirePermission(PERMISO);
            valor = withRequiredArg("n", "1-" + Tramos.TRAMOS.length, ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            int n = valor.get(ctx);
            if (n < 1 || n > Tramos.TRAMOS.length) {
                ctx.sendMessage(Message.raw("[Train] Usage: /tren tramo <1-" + Tramos.TRAMOS.length + ">"));
                return;
            }
            Prefabs.olvidar();
            Cinematica.parar();
            Partida.P.reiniciar(n - 1);
            ctx.sendMessage(Message.raw("[Train] New run at section " + n + " (" + nombre(n - 1, pr) + "): preparing... "
                    + "Benches and levels unlocked up to there; upgrades at 0 (/gancho tren <branch> <level>, /gancho nivel <n>)."));
        }
    }

    static final class RitmoCmd extends AbstractPlayerCommand {
        private final OptionalArg<Double> valor;

        RitmoCmd() {
            super("ritmo", "Travel pace: multiplies the speed of every section (0.5-2.5; default " + Juego.RITMO_DEFECTO + ")");
            requirePermission(PERMISO);
            valor = withOptionalArg("x", "multiplier, e.g. 1.4", ArgTypes.DOUBLE);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            if (valor.provided(ctx)) {
                double v = valor.get(ctx);
                if (!Double.isFinite(v) || v < 0.5 || v > 2.5) {
                    ctx.sendMessage(Message.raw("[Train] Usage: /tren ritmo <0.5-2.5> (default " + Juego.RITMO_DEFECTO + ")"));
                    return;
                }
                Juego.ritmo = v;
            }
            double s = Juego.segundosDeVia();
            ctx.sendMessage(Message.raw(String.format(java.util.Locale.ROOT, "[Train] Pace x%.2f · run length: %d min %02d s (without turbo, stops or boss)",
                    Juego.ritmo, (int) s / 60, (int) s % 60)));
        }
    }

    static final class AsaltosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        AsaltosOnOff() {
            super("asaltos", "Turn train raids on or off");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            boolean on = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            if (!on && !(v.equals("off") || v.equals("no") || v.equals("false") || v.equals("0"))) {
                ctx.sendMessage(Message.raw("[Train] Usage: /tren asaltos on|off"));
                return;
            }
            Asaltos.activos = on;
            Juego j = Partida.P.activo;
            if (!on && j != null) {
                j.mundo.execute(j.asaltos::limpiar);
            }
            ctx.sendMessage(Message.raw("[Train] Raids " + (on ? "on" : "off (raiders removed)")));
        }
    }

    static final class Asalto extends AbstractPlayerCommand {
        private final OptionalArg<String> tipo;

        Asalto() {
            super("asalto", "Start a raid now (full event by default)");
            requirePermission(PERMISO);
            tipo = withOptionalArg("tipo", "evento | abordaje | salto | trepa | voladores | saboteador | jefe", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Train] No active run."));
                return;
            }
            String t = tipo.provided(ctx) ? tipo.get(ctx).trim().toLowerCase(java.util.Locale.ROOT) : "evento";
            Asaltos.Tipo ti = t.startsWith("vol") ? Asaltos.Tipo.VOLADOR : t.startsWith("jefe") || t.startsWith("mini") ? Asaltos.Tipo.JEFE
                    : t.startsWith("salt") ? Asaltos.Tipo.SALTO : t.startsWith("trep") ? Asaltos.Tipo.TREPA
                    : t.startsWith("sab") ? Asaltos.Tipo.SABOTEADOR : t.startsWith("abo") || t.startsWith("emb") ? Asaltos.Tipo.ABORDAJE
                    : Asaltos.Tipo.EVENTO;
            j.mundo.execute(() -> j.asaltos.forzado = ti);
            ctx.sendMessage(Message.raw("[Train] Raid requested (" + ti + "): starts in a second if the train is moving."));
        }
    }

    static final class JefeCmd extends AbstractPlayerCommand {
        JefeCmd() {
            super("jefe", "Start the final boss (Gobliterator) now");
            requirePermission(PERMISO);
            addSubCommand(new Fase());
            addSubCommand(new ActoCmd());
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Train] No active run."));
                return;
            }
            j.mundo.execute(() -> lanzar(j));
            ctx.sendMessage(Message.raw("[Train] Final boss requested (starts in a second unless the train is in a tunnel)."));
        }

        static void lanzar(Juego j) {
            if (j.estado == Juego.Estado.ESPERA) {
                j.cuenta = 0;
            }
            Vector3d p = j.ultimaPos;
            if (j.retirado || (p != null && j.via.enTunel((int) Math.floor(p.x)))) {
                return;
            }
            j.iniciarJefe();
        }
    }

    static final class Fase extends AbstractPlayerCommand {
        private final RequiredArg<Integer> valor;

        Fase() {
            super("fase", "Move the final boss to phase 1, 2 or 3");
            requirePermission(PERMISO);
            valor = withRequiredArg("n", "1 | 2 | 3", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Train] No active run."));
                return;
            }
            int n = Math.max(1, Math.min(3, valor.get(ctx)));
            j.mundo.execute(() -> {
                JefeCmd.lanzar(j);
                j.jefe.faseForzada = n;
            });
            ctx.sendMessage(Message.raw("[Train] Final boss: phase " + n + " requested (it can only move forward)."));
        }
    }

    static final class ActoCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> cual;

        ActoCmd() {
            super("acto", "Force a final boss act");
            requirePermission(PERMISO);
            cual = withRequiredArg("cual", "esquiva | laser | coge | atiro | duelo", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Train] No active run."));
                return;
            }
            String t = cual.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            Jefe.Acto a = t.startsWith("c") ? Jefe.Acto.COGE : t.startsWith("a") ? Jefe.Acto.A_TIRO : Jefe.Acto.ESQUIVA;
            j.mundo.execute(() -> {
                JefeCmd.lanzar(j);
                j.jefe.patronForzado = t.startsWith("l") ? Jefe.Patron.LASER : null;
                if (t.startsWith("d")) {
                    j.jefe.dueloForzado = true;
                } else {
                    j.jefe.actoForzado = a;
                }
            });
            ctx.sendMessage(Message.raw("[Train] Final boss: act " + (t.startsWith("d") ? "duel" : a) + (t.startsWith("l") ? " with the laser" : "") + " requested."));
        }
    }

    private static String nombre(int tramo, PlayerRef pr) {
        return T.resolver(T.r("hstren.tramo." + tramo), pr);
    }
}
