package com.hubsocial.tren.gancho;

import com.hypixel.hytale.server.core.plugin.PluginBase;
import com.hypixel.hytale.server.core.plugin.PluginManager;
import com.hypixel.hytale.server.core.universe.world.World;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import org.joml.Vector3d;

final class AccesoTren {
    record Estado(Object juego, Object tren, double x, int cz, int fy, boolean enMarcha, int tunelDesde, int tunelHasta, double ez,
                  double ey) {
    }

    private static boolean listo, fallido;
    private static Map<?, ?> partidas;
    private static Field fTren, fVia, fEstado, fUltimaPos, fCz, fFy, fTunelDesde, fTunelHasta;
    private static Method mPosicion;
    private static Field fNavY, fNavZ;
    private static Method mEstacion;
    private static Field fTapia;

    private AccesoTren() {
    }

    static synchronized boolean preparar() {
        if (listo || fallido) {
            return listo;
        }
        try {
            ClassLoader cl = cargador();
            Class<?> cJuego = Class.forName("com.hubsocial.tren.Juego", false, cl);
            Class<?> cTren = Class.forName("com.hubsocial.tren.Tren", false, cl);
            Class<?> cVia = Class.forName("com.hubsocial.tren.Via", false, cl);
            Field fp = abrir(cJuego.getDeclaredField("PARTIDAS"));
            partidas = (Map<?, ?>) fp.get(null);
            fTren = abrir(cJuego.getDeclaredField("tren"));
            fVia = abrir(cJuego.getDeclaredField("via"));
            fEstado = abrir(cJuego.getDeclaredField("estado"));
            fUltimaPos = abrir(cJuego.getDeclaredField("ultimaPos"));
            mPosicion = cTren.getDeclaredMethod("posicion");
            mPosicion.setAccessible(true);
            try {
                fNavY = abrir(cTren.getDeclaredField("navY"));
                fNavZ = abrir(cTren.getDeclaredField("navZ"));
            } catch (NoSuchFieldException viejo) {
                fNavY = null;
                fNavZ = null;
            }
            fCz = abrir(cVia.getDeclaredField("cz"));
            fFy = abrir(cVia.getDeclaredField("fy"));
            fTunelDesde = abrir(cVia.getDeclaredField("tunelDesde"));
            fTunelHasta = abrir(cVia.getDeclaredField("tunelHasta"));
            try {
                mEstacion = cVia.getDeclaredMethod("estacionDe", int.class);
                mEstacion.setAccessible(true);
            } catch (NoSuchMethodException viejo) {
                mEstacion = null;
            }
            try {
                fTapia = abrir(cJuego.getDeclaredField("segundosTapia"));
            } catch (NoSuchFieldException viejo) {
                fTapia = null;
            }
            listo = true;
            Bloques.log("[HS_TrenGancho] acceso al tren OK (Juego.PARTIDAS, tren, via, estado)");
        } catch (Throwable t) {
            fallido = true;
            Bloques.aviso("[HS_TrenGancho] No se pudo leer HS_Tren por reflexion: los montones de la via quedan apagados", t);
        }
        return listo;
    }

    private static Field abrir(Field f) {
        f.setAccessible(true);
        return f;
    }

    static ClassLoader cargadorTren() {
        return cargador();
    }

    private static ClassLoader cargador() {
        try {
            Class.forName("com.hubsocial.tren.TrenPlugin", false, AccesoTren.class.getClassLoader());
            return AccesoTren.class.getClassLoader();
        } catch (Throwable ignorado) {
        }
        for (PluginBase p : PluginManager.get().getPlugins()) {
            if (p.getClass().getName().equals("com.hubsocial.tren.TrenPlugin")) {
                return p.getClass().getClassLoader();
            }
        }
        throw new IllegalStateException("HS_Tren no esta cargado");
    }

    static double segundosTapia(Object juego) {
        if (fTapia == null || juego == null) {
            return 0;
        }
        try {
            return fTapia.getDouble(juego);
        } catch (Throwable t) {
            return 0;
        }
    }

    static Estado de(World w) {
        if (!preparar()) {
            return null;
        }
        try {
            Object j = partidas.get(w);
            if (j == null) {
                return null;
            }
            Object tren = fTren.get(j);
            Object via = fVia.get(j);
            Vector3d p = tren == null ? null : (Vector3d) mPosicion.invoke(tren);
            if (p == null) {
                p = (Vector3d) fUltimaPos.get(j);
            }
            if (p == null || via == null) {
                return null;
            }
            String est = String.valueOf(fEstado.get(j));
            boolean marcha = "MARCHA".equals(est) || "ESPERA".equals(est);
            int cz = fCz.getInt(via), fy = fFy.getInt(via);
            double nz = 0, ny = 0;
            if (tren != null && fNavZ != null && fNavY != null) {
                nz = fNavZ.getDouble(tren);
                ny = fNavY.getDouble(tren);
            }
            return new Estado(j, tren, p.x, cz, fy, marcha, fTunelDesde.getInt(via), fTunelHasta.getInt(via), cz + 0.5 + nz, fy + ny);
        } catch (Throwable t) {
            return null;
        }
    }

    static int estacion(int x) {
        Method m = mEstacion;
        if (m == null) {
            return Integer.MIN_VALUE;
        }
        try {
            return (int) m.invoke(null, x);
        } catch (Throwable t) {
            mEstacion = null;
            Bloques.aviso("[HS_TrenGancho] Via.estacionDe de HS_Tren", t);
            return Integer.MIN_VALUE;
        }
    }

    private static volatile Method mArticulado;
    private static volatile boolean articuladoProbado;

    static double articulado(World w, double dx) {
        if (!articuladoProbado) {
            articuladoProbado = true;
            try {
                Method m = Class.forName("com.hubsocial.tren.Rampa", false, cargador()).getDeclaredMethod("articulado", World.class, double.class);
                m.setAccessible(true);
                mArticulado = m;
            } catch (Throwable viejo) {
                mArticulado = null;
            }
        }
        Method m = mArticulado;
        if (m == null) {
            return Double.NaN;
        }
        try {
            return (double) m.invoke(null, w, dx);
        } catch (Throwable t) {
            return Double.NaN;
        }
    }

    private static volatile Method mMejoraGancho;
    private static volatile boolean mejoraProbada;

    static boolean mejoraGancho(World w, com.hypixel.hytale.server.core.universe.PlayerRef pr) {
        if (!mejoraProbada) {
            mejoraProbada = true;
            try {
                Method m = Class.forName("com.hubsocial.tren.Vitrina", false, cargador())
                        .getDeclaredMethod("abrirGancho", World.class, com.hypixel.hytale.server.core.universe.PlayerRef.class);
                m.setAccessible(true);
                mMejoraGancho = m;
            } catch (Throwable viejo) {
                mMejoraGancho = null;
            }
        }
        Method m = mMejoraGancho;
        if (m == null) {
            return false;
        }
        try {
            return (boolean) m.invoke(null, w, pr);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Vitrina.abrirGancho de HS_Tren", t);
            return false;
        }
    }

    private static volatile Method mArma, mArmaMejorada;
    private static volatile boolean armaProbada;

    private static void probarArma() {
        if (armaProbada) {
            return;
        }
        armaProbada = true;
        try {
            Class<?> c = Class.forName("com.hubsocial.tren.Vitrina", false, cargador());
            Method a = c.getDeclaredMethod("armaGancho", String.class);
            a.setAccessible(true);
            Method b = c.getDeclaredMethod("armaMejorada", World.class, com.hypixel.hytale.server.core.universe.PlayerRef.class,
                    String.class, String.class);
            b.setAccessible(true);
            mArma = a;
            mArmaMejorada = b;
        } catch (Throwable viejo) {
            mArma = null;
            mArmaMejorada = null;
        }
    }

    static Object[] armaGancho(String itemId) {
        probarArma();
        Method m = mArma;
        if (m == null || itemId == null) {
            return null;
        }
        try {
            return (Object[]) m.invoke(null, itemId);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Vitrina.armaGancho de HS_Tren", t);
            return null;
        }
    }

    static void armaMejorada(World w, com.hypixel.hytale.server.core.universe.PlayerRef pr, String antes, String sig) {
        probarArma();
        Method m = mArmaMejorada;
        if (m == null) {
            return;
        }
        try {
            m.invoke(null, w, pr, antes, sig);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Vitrina.armaMejorada de HS_Tren", t);
        }
    }

    private static volatile Method mArmadura, mMejorarArmadura;
    private static volatile boolean armaduraProbada;

    private static void probarArmadura() {
        if (armaduraProbada) {
            return;
        }
        armaduraProbada = true;
        try {
            Class<?> c = Class.forName("com.hubsocial.tren.Vitrina", false, cargador());
            Method a = c.getDeclaredMethod("armadura", World.class, com.hypixel.hytale.server.core.universe.PlayerRef.class);
            a.setAccessible(true);
            Method b = c.getDeclaredMethod("mejorarArmadura", World.class, com.hypixel.hytale.server.core.universe.PlayerRef.class);
            b.setAccessible(true);
            mArmadura = a;
            mMejorarArmadura = b;
        } catch (Throwable viejo) {
            mArmadura = null;
            mMejorarArmadura = null;
        }
    }

    static Object[] armadura(World w, com.hypixel.hytale.server.core.universe.PlayerRef pr) {
        probarArmadura();
        Method m = mArmadura;
        if (m == null || pr == null) {
            return null;
        }
        try {
            return (Object[]) m.invoke(null, w, pr);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Vitrina.armadura de HS_Tren", t);
            return null;
        }
    }

    static String mejorarArmadura(World w, com.hypixel.hytale.server.core.universe.PlayerRef pr) {
        probarArmadura();
        Method m = mMejorarArmadura;
        if (m == null || pr == null) {
            return "error";
        }
        try {
            return String.valueOf(m.invoke(null, w, pr));
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Vitrina.mejorarArmadura de HS_Tren", t);
            return "error";
        }
    }

    static java.util.Set<?> mundos() {
        return preparar() ? partidas.keySet() : java.util.Set.of();
    }
}
