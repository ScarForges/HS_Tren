package com.hubsocial.tren;

import com.hypixel.hytale.builtin.weather.components.WeatherTracker;
import com.hypixel.hytale.builtin.weather.resources.WeatherResource;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.asset.type.weather.config.Weather;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.logging.Level;

final class Ambiente {
    private static final String PREFIJO = "HS_Tren_Dia_", DEL_MOD = "HS_Tren_";
    private static final String[] VANILLA = {
            "Zone1_Sunny",
            "Zone1_Oak_Forest_Windy",
            "Zone2_Blazing_Light",
            "Zone3_Snow",
            "Zone2_Cloudy_Light",
            "Zone4_Lava_Fields",
            "Zone3_Northern_Lights"};

    private record Momento(double hasta, int tormenta) {
        private Momento(double hasta) {
            this(hasta, 0);
        }
    }

    private static final Momento[][] MOMENTOS = {
            {new Momento(0.36), new Momento(0.72), new Momento(1)},
            {new Momento(0.40), new Momento(0.70, 50), new Momento(1)},
            {new Momento(0.36), new Momento(0.70, 45), new Momento(1)},
            {new Momento(0.36), new Momento(0.64, 45), new Momento(1)},
            {new Momento(0.46), new Momento(0.78), new Momento(1)},
            {new Momento(0.36), new Momento(0.72), new Momento(1)},
            {new Momento(0.34), new Momento(0.68), new Momento(1)}};
    private static final float TRANSICION = 14, AL_DESPEGAR = 6;
    private static final long MINIMO_MS = 18_000;
    private static final double SALTO = 120;

    private static final Set<String> MIOS = new HashSet<>();
    private static final String[][] ELEGIDO = new String[VANILLA.length][];
    static volatile int adelanto = -1;
    private static boolean aviso;

    private static final Set<World> VISTOS = Collections.newSetFromMap(new WeakHashMap<>());
    private static WeakReference<World> mundoDe = new WeakReference<>(null);
    private static int nivel = -1, momento;
    private static long desde;
    private static double ultimaX;
    private static boolean ajeno;

    private Ambiente() {
    }

    private static String de(int n, int m) {
        if (ELEGIDO[n] == null) {
            String base = PREFIJO + Tramos.TRAMOS[n].mundo().replace(DEL_MOD, "");
            String repuesto = existe(base) ? base : existe(VANILLA[n]) ? VANILLA[n] : null;
            String[] l = new String[MOMENTOS[n].length];
            for (int i = 0; i < l.length; i++) {
                String id = i == 0 ? base : base + "_" + (i + 1);
                l[i] = existe(id) ? id : repuesto;
                if (l[i] != null) {
                    MIOS.add(l[i]);
                }
                if (!id.equals(l[i])) {
                    Registro.R.log(Level.WARNING, "[OffTheRails] Ambiente: falta el clima " + id + " (va " + l[i] + ")");
                }
            }
            ELEGIDO[n] = l;
        }
        return ELEGIDO[n][m];
    }

    private static boolean existe(String id) {
        return Weather.getAssetMap().getIndex(id) >= 0;
    }

    private static double recorrido(int n, double x) {
        double a = n == 0 ? Partida.ARRANQUE.x : Tramos.bocaSalida(n - 1), b = Tramos.bocaEntrada(n);
        return b > a ? Math.max(0, Math.min(1, (x - a) / (b - a))) : 1;
    }

    private static void avanzar(World mundo, int n, double x) {
        long ahora = System.currentTimeMillis();
        Momento[] l = MOMENTOS[n];
        double u = recorrido(n, x);
        if (mundoDe.get() != mundo || n != nivel || Math.abs(x - ultimaX) > SALTO) {
            mundoDe = new WeakReference<>(mundo);
            nivel = n;
            desde = ahora;
            momento = 0;
            while (momento < l.length - 1 && u >= l[momento].hasta) {
                momento++;
            }
        } else if (momento < l.length - 1 && ahora - desde >= MINIMO_MS) {
            Momento m = l[momento];
            if (u >= m.hasta || m.tormenta > 0 && ahora - desde >= m.tormenta * 1000L) {
                momento++;
                desde = ahora;
            }
        }
        ultimaX = x;
    }

    static void actualizar(World mundo, double x) {
        try {
            String puesto = mundo.getWorldConfig().getForcedWeather();
            boolean estreno = VISTOS.add(mundo);
            int n = Math.max(0, Math.min(VANILLA.length - 1, Math.max(Tramos.nivel(x), adelanto))), antes = nivel;
            avanzar(mundo, n, x);
            String quiero = de(n, momento);
            if (puesto != null && !MIOS.contains(puesto) && !(estreno && puesto.startsWith(DEL_MOD))) {
                ajeno = true;
                return;
            }
            if (ajeno) {
                ajeno = false;
                if (MOMENTOS[n][momento].tormenta > 0 && momento < MOMENTOS[n].length - 1) {
                    momento++;
                    desde = System.currentTimeMillis();
                    quiero = de(n, momento);
                }
            }
            if (quiero == null || quiero.equals(puesto)) {
                return;
            }
            Store<EntityStore> st = mundo.getEntityStore().getStore();
            float s = estreno || puesto == null ? 0 : adelanto >= 0 && n != antes ? AL_DESPEGAR : n == antes ? TRANSICION : 0;
            if (s > 0) {
                fundir(mundo, st, puesto, quiero, s);
            }
            WeatherResource wr = st.getResource(WeatherResource.getResourceType());
            if (wr != null) {
                wr.setForcedWeather(quiero);
            }
            mundo.getWorldConfig().setForcedWeather(quiero);
        } catch (Throwable fallo) {
            if (!aviso) {
                aviso = true;
                Registro.R.log(Level.WARNING, "[OffTheRails] Ambiente: no se pudo poner el clima del bioma", fallo);
            }
        }
    }

    private static void fundir(World mundo, Store<EntityStore> st, String de, String a, float segundos) {
        int viejo = Weather.getAssetMap().getIndex(de), nuevo = Weather.getAssetMap().getIndex(a);
        for (PlayerRef pr : mundo.getPlayerRefs()) {
            Ref<EntityStore> r = pr.getReference();
            WeatherTracker t = r == null || !r.isValid() ? null : st.getComponent(r, WeatherTracker.getComponentType());
            if (t != null && t.getWeatherIndex() == viejo) {
                t.sendWeatherIndex(pr, nuevo, segundos);
            }
        }
    }
}
