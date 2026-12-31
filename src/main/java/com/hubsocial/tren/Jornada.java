package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.modules.time.WorldTimeResource;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.logging.Level;

final class Jornada {
    static volatile boolean activa = true;
    static volatile double fija = -1;

    private static final double[] HORA = {
            0.22,
            0.33,
            0.48,
            0.62,
            0.74,
            0.835,
            0.837,
            0.845};
    private static final double PASO_MIN = 0.00005;
    private static final double SALTO = 0.08;
    private static final double INTERP = 0.9;
    private static boolean aviso;
    private static World hechoEn;
    private static int hechos;

    private Jornada() {
    }

    static double hora(double x) {
        int n = Tramos.nivel(x);
        double a = n == 0 ? Partida.ARRANQUE.x : Tramos.FRONTERA[n - 1];
        double b = Tramos.FRONTERA[Math.min(n, Tramos.FRONTERA.length - 1)];
        double u = b > a ? Math.max(0, Math.min(1, (x - a) / (b - a))) : 1;
        return HORA[n] + (HORA[n + 1] - HORA[n]) * u;
    }

    static void actualizar(World mundo, double x) {
        if (!activa) {
            return;
        }
        try {
            Store<EntityStore> st = mundo.getEntityStore().getStore();
            WorldTimeResource t = st.getResource(WorldTimeResource.getResourceType());
            if (t == null) {
                return;
            }
            WorldConfig cfg = mundo.getWorldConfig();
            if (!cfg.isGameTimePaused()) {
                cfg.setGameTimePaused(true);
                cfg.markChanged();
            }
            double h = fija >= 0 ? fija : hora(x);
            if (fija < 0) {
                comentar(mundo, h);
                contraluz(mundo, h, st);
            }
            double quiero = h - Math.floor(h);
            double d = quiero - t.getDayProgress();
            d -= Math.floor(d);
            boolean adelante = d <= 0.5;
            double dist = adelante ? d : 1 - d;
            if (dist < PASO_MIN || t.isInterpolating()) {
                return;
            }
            if (dist > SALTO) {
                t.setDayTime(quiero, mundo, st);
            } else {
                t.startDayTimeInterpolation(quiero, INTERP, adelante, true, mundo, st);
            }
        } catch (Throwable fallo) {
            if (!aviso) {
                aviso = true;
                Registro.R.log(Level.WARNING, "[OffTheRails] Jornada: no se pudo poner la hora del tren", fallo);
            }
        }
    }

    static void soltar(World mundo) {
        try {
            WorldConfig cfg = mundo.getWorldConfig();
            if (cfg.isGameTimePaused()) {
                cfg.setGameTimePaused(false);
                cfg.markChanged();
            }
        } catch (Throwable ignorado) {
        }
    }

    private static void contraluz(World mundo, double h, Store<EntityStore> st) {
        Juego j = Partida.P.activo;
        if (j == null || j.mundo != mundo || j.estado != Juego.Estado.MARCHA) {
            return;
        }
        if (hechoEn != mundo) {
            hechoEn = mundo;
            hechos = 0;
        }
        int cual = h >= 0.78 && h < 0.81 ? 1 : 0;
        if (cual == 0 || (hechos & cual) != 0) {
            return;
        }
        if (Planos.contraluz(j, cual == 1, st)) {
            hechos |= cual;
        }
    }

    private static void comentar(World mundo, double h) {
        Juego j = Partida.P.activo;
        if (j == null || j.mundo != mundo) {
            return;
        }
        if (h >= 0.785 && h < 0.81) {
            Cubi.comentar(mundo, "jornada-ocaso", T.r("hstren.cubi.atardecer"), "Pensar", false);
        } else if (h >= 0.835 && h < 0.837) {
            Cubi.comentar(mundo, "jornada-noche", T.r("hstren.cubi.noche"), "GiroEntero", false);
        }
    }
}
