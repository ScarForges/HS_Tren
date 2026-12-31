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
    public static final String VERSION = "0.50.4";

    ComandoTren() {
        super("tren", "El tren (staff): estado de la partida y pruebas");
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
            super("zona", "Empieza directo en Zona 1 (Tierra firme), Zona 2 (El Abismo · Mar de sal) o Zona 3 (El Espacio)");
            requirePermission(PERMISO);
            valor = withRequiredArg("n", "1 | 2 | 3", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            int z = valor.get(ctx);
            if (z < 1 || z > 3) {
                ctx.sendMessage(Message.raw("[Tren] Uso: /tren zona <1|2|3> (1 Tierra firme, 2 El Abismo, 3 El Espacio)"));
                return;
            }
            Cinematica.parar();
            Prefabs.olvidar();
            Partida.P.faseInicio = z >= 2 ? Fases.MAX : 1;
            Partida.P.reiniciar(Tramos.primerTramo(z));
            ctx.sendMessage(Message.raw("[Tren] Preparando " + T.es(Tramos.nombreZona(z)) + (z >= 2 ? " con el tren del final (fase "
                    + Fases.MAX + ")" : "") + "..."));
        }
    }

    static final class DespegueCmd extends AbstractPlayerCommand {
        private final OptionalArg<Integer> fase;
        private final OptionalArg<String> ver;

        DespegueCmd() {
            super("despegue", "Prueba el salto al Espacio: partida nueva poco antes de la rampa (por defecto, locomotora y 3 vagones)");
            requirePermission(PERMISO);
            fase = withOptionalArg("fase", "1-5 (4 = locomotora y 3 vagones)", ArgTypes.INTEGER);
            ver = withOptionalArg("ver", "si: solo dice como va", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            if (ver.provided(ctx)) {
                ctx.sendMessage(Message.raw("[Tren] Despegue: " + Despegue.resumen()));
                return;
            }
            int f = fase.provided(ctx) ? Math.max(1, Math.min(Fases.MAX, fase.get(ctx))) : Despegue.FASE_PRUEBA;
            Cinematica.parar();
            Prefabs.olvidar();
            double x = Despegue.xPrueba(f);
            Partida.P.prepararDespegue(f);
            Partida.P.reiniciarEnX(Tramos.SIERRAS, x);
            ctx.sendMessage(Message.raw("[Tren] Preparando la prueba del salto al Espacio (fase " + f + ", x=" + (int) x
                    + "): el tren arranca en cuanto subas."));
        }
    }

    static final class CinematicaCmd extends AbstractPlayerCommand {
        private final OptionalArg<String> estado;

        CinematicaCmd() {
            super("cinematica", "Lanza o para el recorrido tipo trailer por las 3 Zonas (Tierra firme, El Abismo y El Espacio)");
            requirePermission(PERMISO);
            estado = withOptionalArg("estado", "on | off", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = estado.provided(ctx) ? estado.get(ctx).trim().toLowerCase(java.util.Locale.ROOT) : "";
            boolean apagar = v.equals("off") || v.equals("no") || v.equals("parar") || v.equals("stop") || (v.isEmpty() && Cinematica.enMarcha());
            if (apagar) {
                Cinematica.parar();
                ctx.sendMessage(Message.raw("[Tren] Cinemática detenida."));
                return;
            }
            Prefabs.olvidar();
            Cinematica.empezar();
            ctx.sendMessage(Message.raw("[Tren] Cinemática pedida: primero se preparan los escenarios (1-2 min, el juego sigue) y luego sale de corrido: Zona 1 (Tierra firme), Zona 2 (El Abismo · Mar de sal) y Zona 3 (El Espacio + Gobliterator). Usa /tren cinematica para parar."));
        }
    }

    static final class TurboCmd extends AbstractPlayerCommand {
        TurboCmd() {
            super("turbo", "Turbo de vapor del tren (como F en la palanca): de viaje en marcha o de combate con el jefe");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Tren] No hay partida activa."));
                return;
            }
            j.mundo.execute(() -> j.turbo(pr));
        }
    }

    static final class HoraCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        HoraCmd() {
            super("hora", "La hora del dia del tren: auto (va con el tren), off (reloj vanilla) o una hora fija 0-24");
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
                ctx.sendMessage(Message.raw("[Tren] Jornada apagada: el reloj corre como vanilla"));
                return;
            }
            Jornada.activa = true;
            if (v.equals("auto") || v.equals("on") || v.equals("si")) {
                Jornada.fija = -1;
                ctx.sendMessage(Message.raw("[Tren] Jornada: la hora va con el tren"));
                return;
            }
            double h;
            try {
                h = Double.parseDouble(v);
            } catch (NumberFormatException e) {
                ctx.sendMessage(Message.raw("[Tren] Uso: /tren hora auto | off | 0-24"));
                return;
            }
            h = ((h % 24) + 24) % 24;
            Jornada.fija = h / 24.0;
            ctx.sendMessage(Message.raw("[Tren] Hora fija: " + String.format(java.util.Locale.ROOT, "%.1f", h) + " h (auto para volver)"));
        }
    }

    static final class PasajerosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        PasajerosOnOff() {
            super("pasajeros", "Saltos y escaleras con el tren en marcha (on|off)");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            boolean on = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            Pasajeros.activo = on;
            ctx.sendMessage(Message.raw("[Tren] Pasajeros " + (on ? "activados" : "desactivados") + " (empujones " + Pasajeros.empujones
                    + ", subidas al tren " + Pasajeros.subidas + ")"));
        }
    }

    static final class NaveOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        NaveOnOff() {
            super("nave", "Zona 3 y jefe: eres el tren (mira hacia donde ir; W/S acelera y frena; A/D; Espacio/agacharse; correr = boost; clic). on | off | invertir | camara | camara1 | camara2 | quiebro | boost | ver");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off | invertir | camara | camara1 | camara2 | fisica | quiebro | boost | ver", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            String que;
            if (v.equals("invertir")) {
                que = Nave.girarTeclas() ? "con las teclas giradas media vuelta (A/D al reves)" : "con las teclas normales";
            } else if (v.equals("camara")) {
                Nave.centrarCamara();
                que = "con la camara otra vez detras del tren";
            } else if (v.equals("camara1") || v.equals("camara2")) {
                Nave.ponerVista(v.endsWith("2") ? Timon.CUERPO : Timon.ORBITA);
                que = v.endsWith("2") ? "con la camara 2 (la del cuerpo, como el Calderin)" : "con la camara 1 (la que gira alrededor del tren)";
            } else if (v.equals("fisica")) {
                Nave.fisica = !Nave.fisica;
                que = "(fisica: sin efecto desde 0.21.0; 0.29.0: el tren va hacia donde mira el piloto)";
            } else if (v.equals("quiebro")) {
                Juego jq = Partida.P.activo;
                if (jq != null) {
                    jq.mundo.execute(Nave::forzarQuiebro);
                }
                que = "quiebro a la derecha";
            } else if (v.equals("boost")) {
                Juego jb = Partida.P.activo;
                if (jb != null) {
                    jb.mundo.execute(() -> Nave.forzarBoost(jb));
                }
                que = "boost (como si corriera un piloto)";
            } else if (v.equals("ver")) {
                que = Nave.activo ? "activada" : "desactivada";
            } else {
                boolean on = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
                Nave.activo = on;
                que = on ? "activada" : "desactivada (vuelve al eje y a la camara normal)";
            }
            Juego j = Partida.P.activo;
            String donde = j == null ? "" : String.format(java.util.Locale.ROOT, "; ahora y %+.1f z %+.1f", j.tren.navY, j.tren.navZ);
            ctx.sendMessage(Message.raw("[Tren] Nave " + que + " (" + Nave.resumen() + donde + ")"));
        }
    }

    static final class SerpienteOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        SerpienteOnOff() {
            super("serpiente", "Zona 3: el tren se parte en una serpiente voladora. on | off | ver");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off | ver", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            if (!v.equals("ver")) {
                Serpiente.activo = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            }
            ctx.sendMessage(Message.raw("[Tren] Serpiente " + Serpiente.resumen()));
        }
    }

    static final class ArosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        ArosOnOff() {
            super("aros", "Zona 3: encargo de aros y derribos (on) o de la caldera (off). on | off | ver");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off | ver", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            if (!v.equals("ver")) {
                Aros.activo = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            }
            ctx.sendMessage(Message.raw("[Tren] Aros " + Aros.resumen()));
        }
    }

    static final class GlobosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        GlobosOnOff() {
            super("globos", "Zona 3: voladores de la Zona 1 de frente. on | off | ver");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off | ver", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            if (!v.equals("ver")) {
                GlobosGoblin.activo = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            }
            ctx.sendMessage(Message.raw("[Tren] Globos " + GlobosGoblin.resumen()));
        }
    }

    static final class VidaCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        VidaCmd() {
            super("vida", "Nave: vida del tren y sus 3 vidas. ver | on | off (sin daño) | llena | caer (pierde una vida)");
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
            ctx.sendMessage(Message.raw("[Tren] Vida del tren: " + (j == null ? "sin partida" : j.vidaTren.resumen())));
        }
    }

    static final class InclinarCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        InclinarCmd() {
            super("inclinar", "El tren gira (nave y vagones; encendido por defecto): on | off | ver | prueba (24 s: 6 giros de 3 s con aviso en el chat)");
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
            ctx.sendMessage(Message.raw("[Tren] Inclinar: " + Inclina.resumen()));
        }
    }

    static final class AcosoCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        AcosoCmd() {
            super("acoso", "Zona 3: ataques del Megagobliterator Orbital. on | off | ver | andanada | cohete | rayo (ese ya)");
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
            ctx.sendMessage(Message.raw("[Tren] Acoso: " + Acoso.resumen()));
        }
    }

    static final class PlanosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        PlanosOnOff() {
            super("planos", "Activa o desactiva los planos de camara de cine (on|off)");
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
            ctx.sendMessage(Message.raw("[Tren] Planos de cine " + (on ? "activados" : "desactivados")));
        }
    }

    static final class PlanoCmd extends AbstractPlayerCommand {
        private final OptionalArg<String> tipo;

        PlanoCmd() {
            super("plano", "Lanza ya un plano de camara: salida, tunel, mirador, puente, asalto, aereo, salto, momento, ocaso o alba");
            requirePermission(PERMISO);
            tipo = withOptionalArg("tipo", "salida|tunel|mirador|puente|asalto|aereo|salto|momento|ocaso|alba", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            String t = tipo.provided(ctx) ? tipo.get(ctx).trim().toLowerCase(java.util.Locale.ROOT) : "asalto";
            if (j == null) {
                ctx.sendMessage(Message.raw("[Tren] No hay partida."));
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
            ctx.sendMessage(Message.raw("[Tren] Plano: " + t));
        }
    }

    static final class SaltoCmd extends AbstractPlayerCommand {
        SaltoCmd() {
            super("salto", "El tren salta ahora mismo");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j != null) {
                j.tren.salto.pedir(Momentos.ALTO, Salto.GRAVEDAD);
            }
            ctx.sendMessage(Message.raw(j == null ? "[Tren] No hay partida." : "[Tren] ¡Salto!"));
        }
    }

    static final class MomentoCmd extends AbstractPlayerCommand {
        private final OptionalArg<Integer> bioma;

        MomentoCmd() {
            super("momento", "Lanza ya el gran momento del bioma (o el de otro, 1-10)");
            requirePermission(PERMISO);
            bioma = withOptionalArg("bioma", "1-10", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            Momentos.Tipo[] q = Momentos.Tipo.values();
            int n = bioma.provided(ctx) ? bioma.get(ctx) : j == null ? 1 : j.tramo + 1;
            if (j == null || n < 1 || n > q.length) {
                ctx.sendMessage(Message.raw(j == null ? "[Tren] No hay partida." : "[Tren] Uso: /tren momento --bioma <1-10>"));
                return;
            }
            j.mundo.execute(() -> {
                Juego a = Partida.P.activo;
                if (a != null) {
                    a.momentos.forzar(q[n - 1]);
                }
            });
            ctx.sendMessage(Message.raw("[Tren] Gran momento: " + T.es(q[n - 1].titulo)));
        }
    }

    static final class FaseCmd extends AbstractPlayerCommand {
        private final RequiredArg<Integer> valor;

        FaseCmd() {
            super("fase", "El tren pasa a esa fase (1 dresina .. 5 completo), sin parar");
            requirePermission(PERMISO);
            valor = withRequiredArg("n", "1-" + Fases.MAX, ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            int n = valor.get(ctx);
            Juego j = Partida.P.activo;
            if (n < 1 || n > Fases.MAX) {
                ctx.sendMessage(Message.raw("[Tren] Uso: /tren fase <1-" + Fases.MAX + ">"));
                return;
            }
            if (j == null) {
                ctx.sendMessage(Message.raw("[Tren] No hay partida."));
                return;
            }
            j.mundo.execute(() -> {
                Juego a = Partida.P.activo;
                if (a != null) {
                    a.cambiarFase(n);
                }
            });
            ctx.sendMessage(Message.raw("[Tren] Fase " + n + " (" + T.es(Fases.de(n).nombre) + "): reconstruyendo el tren en marcha."));
        }
    }

    static final class Saltar extends AbstractPlayerCommand {
        Saltar() {
            super("saltar", "Salta el tutorial de Cubi");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            if (Antesala.pulsar(world, pr)) {
                return;
            }
            if (!Tutorial.activo()) {
                ctx.sendMessage(Message.raw("No hay tutorial en marcha."));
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
            ctx.sendMessage(Message.raw("El tren se está preparando: la partida empieza sola al entrar."));
            return;
        }
        boolean staff = pr == null || pr.hasPermission(PERMISO);
        Tramos.Tramo t = pa.actual();
        String encargo = j.abierto ? (j.tramo >= Tramos.TUNELES ? "¡Encargo cumplido: a por el jefe!" : "¡Encargo cumplido: paso abierto!")
                : "Caldera: " + T.es(pa.progresoTexto());
        ctx.sendMessage(Message.raw("Tramo " + (pa.tramo + 1) + " de " + Tramos.TRAMOS.length + " · " + t.nombre() + ". " + encargo
                + ". " + t.pista() + " Lleva el encargo a " + T.es(Fases.actual().dondeCaldera) + " (F en la caldera enciende o apaga el tren)."));
        if (pr != null) {
            Juego.titulo(pr, "Tramo " + (pa.tramo + 1) + " · " + t.nombre(), encargo, false);
        }
        if (!staff) {
            return;
        }
        Vector3d p = j.ultimaPos;
        ctx.sendMessage(Message.raw("Off The Rails " + VERSION + ": tramo " + (pa.tramo + 1) + " (" + pa.actual().nombre() + ") en " + j.mundo.getName()
                + " (" + Tramos.ruta() + "), x=" + (p == null ? "?" : (int) p.x) + (j.tramo < Tramos.TUNELES ? " (frontera " + Tramos.FRONTERA[j.tramo]
                + (j.abierto ? ", paso abierto" : ", paso cerrado") + ")" : "") + ", " + j.estado + ", "
                + String.format(java.util.Locale.ROOT, "%.1f", j.tren.velocidad) + " b/s. Fase " + Fases.actual().n + " (" + T.es(Fases.actual().nombre) + ")"
                + (j.tren.reconstruyendo() ? ", cambiando" : "") + ". Caldera: " + T.es(pa.progresoTexto())
                + ". Asaltos " + (Asaltos.activos ? "on" : "off") + " (" + j.asaltos.vivos() + " vivos)"
                + ". Pruebas: /tren zona <1-3> | cinematica | velocidad <n|-1> | cumplir | reiniciar | tramo <1-" + Tramos.TRAMOS.length + "> | fase <1-5> | asaltos <on|off> | asalto | jefe | salto | momento | planos <on|off> | plano | hora <auto|off|0-24>"));
    }

    static final class Velocidad extends AbstractPlayerCommand {
        private final RequiredArg<Double> valor;

        Velocidad() {
            super("velocidad", "Fuerza la velocidad (b/s, 0-30); -1 vuelve a la del tramo");
            requirePermission(PERMISO);
            valor = withRequiredArg("bloques", "bloques por segundo, -1 = la del tramo", ArgTypes.DOUBLE);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Tren] No hay partida."));
                return;
            }
            double v = valor.get(ctx);
            double vf = !Double.isFinite(v) || v < 0 ? -1 : Math.min(30, v);
            j.mundo.execute(() -> j.velocidadForzada = vf);
            ctx.sendMessage(Message.raw("[Tren] Velocidad " + (vf < 0 ? "del tramo" : vf + " b/s")));
        }
    }

    static final class Cumplir extends AbstractPlayerCommand {
        Cumplir() {
            super("cumplir", "Da por cumplido el encargo de la caldera (abre el paso de la sierra o lanza el jefe)");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Tren] No hay partida."));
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
            ctx.sendMessage(Message.raw("[Tren] Encargo cumplido a mano."));
        }
    }

    static final class Reiniciar extends AbstractPlayerCommand {
        Reiniciar() {
            super("reiniciar", "Partida nueva desde el tramo 1 (quita el tren y el mundo de la partida)");
            requirePermission(PERMISO);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Prefabs.olvidar();
            Cinematica.parar();
            Partida.P.reiniciar();
            ctx.sendMessage(Message.raw("[Tren] Partida nueva: preparando el tramo 1..."));
        }
    }

    static final class TramoCmd extends AbstractPlayerCommand {
        private final RequiredArg<Integer> valor;

        TramoCmd() {
            super("tramo", "Partida nueva empezando en ese tramo (1-10), para probar");
            requirePermission(PERMISO);
            valor = withRequiredArg("n", "1-" + Tramos.TRAMOS.length, ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            int n = valor.get(ctx);
            if (n < 1 || n > Tramos.TRAMOS.length) {
                ctx.sendMessage(Message.raw("[Tren] Uso: /tren tramo <1-" + Tramos.TRAMOS.length + ">"));
                return;
            }
            Prefabs.olvidar();
            Cinematica.parar();
            Partida.P.reiniciar(n - 1);
            ctx.sendMessage(Message.raw("[Tren] Partida nueva en el tramo " + n + " (" + Tramos.TRAMOS[n - 1].nombre() + "): preparando... "
                    + "Mesas y niveles abiertos hasta ahí; mejoras a 0 (/gancho tren <rama> <nivel>, /gancho nivel <n>)."));
        }
    }

    static final class RitmoCmd extends AbstractPlayerCommand {
        private final OptionalArg<Double> valor;

        RitmoCmd() {
            super("ritmo", "Ritmo de viaje: multiplica la velocidad de cada tramo (0,5-2,5; por defecto " + Juego.RITMO_DEFECTO + ")");
            requirePermission(PERMISO);
            valor = withOptionalArg("x", "multiplicador, p. ej. 1.4", ArgTypes.DOUBLE);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            if (valor.provided(ctx)) {
                double v = valor.get(ctx);
                if (!Double.isFinite(v) || v < 0.5 || v > 2.5) {
                    ctx.sendMessage(Message.raw("[Tren] Uso: /tren ritmo <0.5-2.5> (por defecto " + Juego.RITMO_DEFECTO + ")"));
                    return;
                }
                Juego.ritmo = v;
            }
            double s = Juego.segundosDeVia();
            ctx.sendMessage(Message.raw(String.format(java.util.Locale.ROOT, "[Tren] Ritmo x%.2f · via de la partida: %d min %02d s (sin turbo, paradas ni jefe)",
                    Juego.ritmo, (int) s / 60, (int) s % 60)));
        }
    }

    static final class AsaltosOnOff extends AbstractPlayerCommand {
        private final RequiredArg<String> valor;

        AsaltosOnOff() {
            super("asaltos", "Activa o desactiva los asaltos al tren (on|off)");
            requirePermission(PERMISO);
            valor = withRequiredArg("estado", "on | off", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            String v = valor.get(ctx).trim().toLowerCase(java.util.Locale.ROOT);
            boolean on = v.equals("on") || v.equals("si") || v.equals("true") || v.equals("1");
            if (!on && !(v.equals("off") || v.equals("no") || v.equals("false") || v.equals("0"))) {
                ctx.sendMessage(Message.raw("[Tren] Uso: /tren asaltos on|off"));
                return;
            }
            Asaltos.activos = on;
            Juego j = Partida.P.activo;
            if (!on && j != null) {
                j.mundo.execute(j.asaltos::limpiar);
            }
            ctx.sendMessage(Message.raw("[Tren] Asaltos " + (on ? "activados" : "desactivados (quitados los del tren)")));
        }
    }

    static final class Asalto extends AbstractPlayerCommand {
        private final OptionalArg<String> tipo;

        Asalto() {
            super("asalto", "Fuerza un asalto ahora (evento completo por defecto; abordaje, voladores, saboteador o jefe sueltos)");
            requirePermission(PERMISO);
            tipo = withOptionalArg("tipo", "evento | abordaje | salto | trepa | voladores | saboteador | jefe", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Tren] No hay partida."));
                return;
            }
            String t = tipo.provided(ctx) ? tipo.get(ctx).trim().toLowerCase(java.util.Locale.ROOT) : "evento";
            Asaltos.Tipo ti = t.startsWith("vol") ? Asaltos.Tipo.VOLADOR : t.startsWith("jefe") || t.startsWith("mini") ? Asaltos.Tipo.JEFE
                    : t.startsWith("salt") ? Asaltos.Tipo.SALTO : t.startsWith("trep") ? Asaltos.Tipo.TREPA
                    : t.startsWith("sab") ? Asaltos.Tipo.SABOTEADOR : t.startsWith("abo") || t.startsWith("emb") ? Asaltos.Tipo.ABORDAJE
                    : Asaltos.Tipo.EVENTO;
            j.mundo.execute(() -> j.asaltos.forzado = ti);
            ctx.sendMessage(Message.raw("[Tren] Asalto pedido (" + ti + "): sale en el proximo segundo si el tren va en marcha."));
        }
    }

    static final class JefeCmd extends AbstractPlayerCommand {
        JefeCmd() {
            super("jefe", "Lanza ya el jefe final (Gobliterator) en el tren activo");
            requirePermission(PERMISO);
            addSubCommand(new Fase());
            addSubCommand(new ActoCmd());
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Tren] No hay partida."));
                return;
            }
            j.mundo.execute(() -> lanzar(j));
            ctx.sendMessage(Message.raw("[Tren] Jefe final pedido (sale en el proximo segundo si el tren no esta en un tunel)."));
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
            super("fase", "Lleva al jefe final a la fase 1, 2 o 3");
            requirePermission(PERMISO);
            valor = withRequiredArg("n", "1 | 2 | 3", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Tren] No hay partida."));
                return;
            }
            int n = Math.max(1, Math.min(3, valor.get(ctx)));
            j.mundo.execute(() -> {
                JefeCmd.lanzar(j);
                j.jefe.faseForzada = n;
            });
            ctx.sendMessage(Message.raw("[Tren] Jefe final: fase " + n + " pedida (solo puede ir hacia delante)."));
        }
    }

    static final class ActoCmd extends AbstractPlayerCommand {
        private final RequiredArg<String> cual;

        ActoCmd() {
            super("acto", "Pasa el jefe final a esquiva, laser, coge, atiro o duelo");
            requirePermission(PERMISO);
            cual = withRequiredArg("cual", "esquiva | laser | coge | atiro | duelo", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef pr, World world) {
            Juego j = Partida.P.activo;
            if (j == null) {
                ctx.sendMessage(Message.raw("[Tren] No hay partida."));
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
            ctx.sendMessage(Message.raw("[Tren] Jefe final: acto " + (t.startsWith("d") ? "duelo" : a) + (t.startsWith("l") ? " con el laser" : "") + " pedido."));
        }
    }
}
