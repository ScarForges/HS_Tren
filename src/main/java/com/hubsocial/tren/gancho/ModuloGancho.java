package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

public final class ModuloGancho {
    static final String VERSION = com.hubsocial.tren.ComandoTren.VERSION;

    private ModuloGancho() {
    }

    public static void setup(JavaPlugin mod) {
        GanchoDisparo.registrar();
        mod.getCommandRegistry().registerCommand(new ComandoGancho());
        mod.getEntityStoreRegistry().registerSystem(new SistemaGancho());
        mod.getEntityStoreRegistry().registerSystem(new Mesa.Uso());
        mod.getEntityStoreRegistry().registerSystem(new Yunque.Usar());
        mod.getEntityStoreRegistry().registerSystem(new Eleccion.Usar());
        mod.getEntityStoreRegistry().registerSystem(new Mapa.Usar());
        mod.getEntityStoreRegistry().registerSystem(new Grua.Usar());
        mod.getEventRegistry().register(com.hypixel.hytale.server.core.event.events.player.PlayerMouseButtonEvent.class, Mesa::alBoton);
        mod.getEventRegistry().register(com.hypixel.hytale.server.core.event.events.player.PlayerMouseMotionEvent.class, Mesa::alMover);
        Mejoras.cargar(mod.getDataDirectory());
        MejorasTren.cargar(mod.getDataDirectory());
        boolean tren = AccesoTren.preparar();
        boolean mesaTren = TrenMesa.preparar();
        Bloques.log("[HS_TrenGancho] " + VERSION + " ACTIVO (montones junto a la via + gancho HS_Gancho + caldera y combustible del tren + mesa de mejora HS_Gancho_Mesa (niveles 0-" + Mejoras.MAXIMO + "); tren leido="
                + tren + "; mesa en el tren=" + mesaTren + (Ajustes.sabotaje() ? "; SABOTAJE" : "") + ")");
        if ("1".equals(System.getProperty("hs.gancho.autoprueba"))) {
            Thread t = new Thread(ModuloGancho::autopruebaBanco, "HS_TrenGancho-banco");
            t.setDaemon(true);
            t.start();
        }
    }

    public static void start() {
        TrenMesa.parchearDiseno();
        TrenCubi.enlazar();
    }

    public static Object cajaDelTren(World w, String item, int n, Vector3d pos) {
        return Cajas.guiada(w, item, n, pos);
    }

    public static void cajaEn(Store<EntityStore> st, Object caja, Vector3d pos, double balanceo) {
        Cajas.poner(st, (Cajas.Caja) caja, pos, balanceo);
    }

    public static void cajaTela(World w, Object caja) {
        Cajas.tela(w, (Cajas.Caja) caja);
    }

    public static void cajaLibre(Object caja) {
        if (caja != null) {
            ((Cajas.Caja) caja).bloqueada = false;
        }
    }

    public static boolean cajaCogida(Object caja) {
        return ((Cajas.Caja) caja).recogida || ((Cajas.Caja) caja).cofre == null;
    }

    public static void cajaFuera(World w, Object caja) {
        Cajas.quitar(w, (Cajas.Caja) caja);
    }

    private static void autopruebaBanco() {
        try {
            for (int i = 0; i < 120; i++) {
                Thread.sleep(1000);
                Universe u = Universe.get();
                World w = u == null ? null : u.getDefaultWorld();
                if (w != null && i >= 15) {
                    Bloques.log("[HS_TrenGancho] autoprueba de banco en " + w.getName());
                    Autoprueba.lanzar(w, 0, 0, Bloques::log);
                    return;
                }
            }
            Bloques.log("AUTOPRUEBA gancho FALLA: no hay mundo por defecto");
        } catch (InterruptedException ignorado) {
            Thread.currentThread().interrupt();
        }
    }
}
