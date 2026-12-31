package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerMouseButtonEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.events.AllWorldsLoadedEvent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class TrenPlugin extends JavaPlugin {
    private static final Registro LOG = Registro.R;

    public TrenPlugin(JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        getCommandRegistry().registerCommand(new ComandoTren());
        getEntityStoreRegistry().registerSystem(new SistemaTren());
        getEntityStoreRegistry().registerSystem(new ArmaduraFija());
        getEntityStoreRegistry().registerSystem(new Jefe.UsoCanon());
        getEntityStoreRegistry().registerSystem(new Entidades.Huerfanos());
        getEntityStoreRegistry().registerSystem(new Entidades.Usar());
        getEntityStoreRegistry().registerSystem(new Faenas.Usar());
        getEntityStoreRegistry().registerSystem(new Rotulos.Crafteo());
        getEntityStoreRegistry().registerSystem(new Vitrina.Abrir());
        getEntityStoreRegistry().registerSystem(new Proteccion.Romper());
        getEntityStoreRegistry().registerSystem(new Proteccion.Danar());
        getEntityStoreRegistry().registerSystem(new Proteccion.Poner());
        getEntityStoreRegistry().registerSystem(new Proteccion.SinDano());
        try {
            getEntityStoreRegistry().registerSystem(new VidaTren.Inmortal());
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[HS_Tren] Filtro de daño de la nave no aceptado: los jugadores podran morir en la nave", fallo);
        }
        try {
            getEntityStoreRegistry().registerSystem(new Jefe.Escudo());
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[HS_Tren] Filtro de escudo del jefe no aceptado", fallo);
        }
        try {
            getEntityStoreRegistry().registerSystem(new Privadas());
            Privadas.activo = true;
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[HS_Tren] Filtro de visibilidad no aceptado: el menu de Cubi lo veran todos", fallo);
        }
        getEventRegistry().registerGlobal(PlayerReadyEvent.class, TrenPlugin::alEntrar);
        getEventRegistry().registerGlobal(PlayerDisconnectEvent.class, TrenPlugin::alSalir);
        Despegue.marca = marcaDespegue();
        Nave.registrar();
        try {
            getEventRegistry().register(PlayerMouseButtonEvent.class, Nave::clic);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[HS_Tren] Sin clics de raton: la nave disparara sola al apuntar", fallo);
        }
        getEventRegistry().register(AllWorldsLoadedEvent.class, e -> CompletableFuture.delayedExecutor(5, TimeUnit.SECONDS).execute(() -> {
            if (!Partida.P.iniciada) {
                int m = Despegue.marca;
                Mundos.reservar(Tramos.ruta(), m > 0 ? Despegue.xPrueba(m) : Partida.arranque(0).x);
                if (m <= 0) {
                    Mundos.reservarAtajo();
                }
            }
        }));
        com.hubsocial.tren.gancho.ModuloGancho.setup(this);
        if ("1".equals(System.getProperty("hs.tren.sonda"))) {
            try {
                getEntityStoreRegistry().registerSystem((com.hypixel.hytale.component.system.ISystem<com.hypixel.hytale.server.core.universe.world.storage.EntityStore>)
                        Class.forName("com.hubsocial.tren.EspiaBorrado").getDeclaredConstructor().newInstance());
                var m = Class.forName("com.hubsocial.tren.SondaTren").getDeclaredMethod("lanzar");
                m.setAccessible(true);
                m.invoke(null);
                LOG.info("[HS_Tren] sonda de banco lanzada");
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[HS_Tren] -Dhs.tren.sonda=1 pero no hay sonda en este jar", fallo);
            }
        }
    }

    private int marcaDespegue() {
        try {
            Integer prop = Integer.getInteger("hs.tren.despegue");
            if (prop != null && prop > 0) {
                return Math.min(5, prop);
            }
            java.nio.file.Path dir = getDataDirectory();
            java.nio.file.Path[] sitios = {dir == null ? null : dir.resolve("despegue.txt"),
                    dir == null || dir.getParent() == null ? null : dir.getParent().resolve("HS_Tren-despegue.txt")};
            for (java.nio.file.Path f : sitios) {
                if (f != null && java.nio.file.Files.isRegularFile(f)) {
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("fase\\s*=\\s*(\\d)").matcher(java.nio.file.Files.readString(f));
                    int fase = Math.max(1, Math.min(5, m.find() ? Integer.parseInt(m.group(1)) : Despegue.FASE_PRUEBA));
                    LOG.log(Level.INFO, "[HS_Tren] Mundo de prueba del salto al Espacio (" + f + "): cada partida empieza antes de la rampa con el tren de la fase " + fase);
                    return fase;
                }
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[HS_Tren] No se pudo leer la marca del mundo de prueba del despegue", fallo);
        }
        return 0;
    }

    private static void alEntrar(PlayerReadyEvent e) {
        Ref<EntityStore> ref = e.getPlayerRef();
        if (ref == null || !ref.isValid()) {
            return;
        }
        World mundo = ref.getStore().getExternalData().getWorld();
        mundo.execute(() -> {
            try {
                if (!ref.isValid()) {
                    return;
                }
                PlayerRef pr = ref.getStore().getComponent(ref, PlayerRef.getComponentType());
                if (pr == null) {
                    return;
                }
                Objetivos.olvidar(pr.getUuid());
                Nave.alEntrar(ref, pr);
                Partida pa = Partida.P;
                if (pa.activo != null && pa.activo.mundo == mundo) {
                    pa.activo.clienteListo();
                }
                if (!pa.iniciada) {
                    Juego.titulo(pr, T.r("hstren.titulo.elTren"), T.r("hstren.titulo.preparandoTren"), false);
                    pa.iniciar();
                    return;
                }
                if (pa.viajando(pr.getUuid()) || Antesala.dentro(pr.getUuid())) {
                    return;
                }
                Juego j = pa.activo;
                if (j == null) {
                    Antesala.entrar(pr, mundo);
                    return;
                }
                if (j != null && j.mundo == mundo) {
                    j.porSubir.add(pr.getUuid());
                } else if (j != null) {
                    pa.llevarAlTren(pr, null);
                }
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[HS_Tren] Fallo al entrar en " + mundo.getName(), fallo);
            }
        });
    }

    private static void alSalir(PlayerDisconnectEvent e) {
        PlayerRef pr = e == null ? null : e.getPlayerRef();
        java.util.UUID u = pr == null ? null : pr.getUuid();
        if (u == null) {
            return;
        }
        Antesala.salir(u);
        Nave.salir(u);
        Planos.salir(u);
        Objetivos.olvidar(u);
        Avisos.olvidar(u);
        Proteccion.SinDano.olvidar(u);
        Espacio.olvidar(u);
        Partida.P.enViaje.remove(u);
    }

    @Override
    protected void start() {
        com.hubsocial.tren.gancho.ModuloGancho.start();
    }

    public static boolean falta(String item) {
        for (Tramos.Pedido ped : Partida.P.encargo()) {
            if (ped.item().equals(item)) {
                return Partida.P.entregado.getOrDefault(item, 0) < ped.cantidad();
            }
        }
        return false;
    }

    public static double topeEstela(com.hypixel.hytale.server.core.universe.world.World w) {
        Juego j = Partida.P.activo;
        if (j == null || j.mundo != w) {
            return Double.MAX_VALUE;
        }
        return Tramos.tieneTunel(j.tramo) ? Tramos.bocaEntrada(j.tramo) - 14
                : j.tramo < Tramos.TUNELES ? Tramos.FRONTERA[j.tramo] - 90 : Double.MAX_VALUE;
    }

    public static boolean decorado(int x, int lado) {
        for (int d = -8; d <= 8; d += 4) {
            int[] q = Via.decoradoEn(x + d);
            if (q != null && q[2] == lado) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void shutdown() {
        Planos.soltarTodos(null);
        Planos.apagar();
        Antesala.cerrarTodas();
        Nave.desregistrar();
        Nave.soltarTodos();
        for (Juego j : Juego.PARTIDAS.values()) {
            try {
                j.mundo.execute(j::terminar);
            } catch (Throwable ignorado) {
            }
        }
        Juego.PARTIDAS.clear();
    }
}
