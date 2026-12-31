package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.joml.Vector3d;

final class TrenMesa {
    static final String TALLER = "HS_Tren_Mesa_Taller";
    static volatile int CELDA_X = -1, CELDA_Z = -1;
    static volatile int mx = -1, my = -1, mz = -1;
    static double px, py, pz;
    static volatile boolean cambiada;
    static volatile int cx = -1, cz = -1, pasX = -1, pasZ = -1;
    private static Method mCelda, mHuella;
    static volatile double yawGancho;
    static final String[][] CALDERA = {
            {Caldera.LADO, Caldera.BLOQUE, Caldera.LADO},
            {Caldera.LADO, Caldera.LADO, Caldera.LADO}};
    private static Method mBloques, mIndice;
    static volatile boolean disenoParcheado;
    static String fallo;

    private static Field fTren, fGrid;
    private static Method mGridDe;
    private static Method mPosicion, mCrear, mPedir, mColocar, mQuitar;
    private static Field fPartidas;
    private static Constructor<?> kAnclas;
    private static Method mAnclarGrid, mActualizar, mSoltarTodo;
    static Object anclasPrueba;

    private TrenMesa() {
    }

    static synchronized boolean preparar() {
        try {
            ClassLoader cl = AccesoTren.cargadorTren();
            Class<?> cDiseno = Class.forName("com.hubsocial.tren.Diseno", true, cl);
            Class<?> cTren = Class.forName("com.hubsocial.tren.Tren", true, cl);
            Class<?> cJuego = Class.forName("com.hubsocial.tren.Juego", true, cl);
            px = leerD(cDiseno, "PIVOTE_X");
            py = leerD(cDiseno, "PIVOTE_Y");
            pz = leerD(cDiseno, "PIVOTE_Z");
            my = leerI(cDiseno, "SUELO");
            fTren = abrir(cJuego.getDeclaredField("tren"));
            fPartidas = abrir(cJuego.getDeclaredField("PARTIDAS"));
            fGrid = abrir(cTren.getDeclaredField("chunkGrid"));
            try {
                mGridDe = abrir(cTren.getDeclaredMethod("gridDe", int.class));
            } catch (NoSuchMethodException antiguo) {
                mGridDe = null;
            }
            mPosicion = abrir(cTren.getDeclaredMethod("posicion"));
            mCrear = abrir(cTren.getDeclaredMethod("crear", World.class, Vector3d.class));
            mPedir = abrir(cTren.getDeclaredMethod("pedirMesas", int.class));
            mColocar = abrir(cTren.getDeclaredMethod("colocarMesas"));
            mQuitar = abrir(cTren.getDeclaredMethod("quitar"));
            Class<?> cAnclas = Class.forName("com.hubsocial.tren.Anclas", true, cl);
            kAnclas = abrir(cAnclas.getDeclaredConstructor(World.class, double.class));
            mAnclarGrid = abrir(cAnclas.getDeclaredMethod("anclarGrid", ChunkGrid.class));
            mActualizar = abrir(cAnclas.getDeclaredMethod("actualizar", double.class));
            mSoltarTodo = abrir(cAnclas.getDeclaredMethod("soltarTodo"));
            mBloques = abrir(cDiseno.getDeclaredMethod("bloques"));
            mIndice = abrir(cDiseno.getDeclaredMethod("indice", int.class, int.class, int.class));
            Class<?> cFases = Class.forName("com.hubsocial.tren.Fases", true, cl);
            mCelda = abrir(cFases.getDeclaredMethod("celda", String.class));
            mHuella = abrir(cFases.getDeclaredMethod("huella"));
            try {
                yawGancho = (Integer) abrir(cFases.getDeclaredMethod("giroGancho")).invoke(null) * Math.PI / 2;
            } catch (NoSuchMethodException viejo) {
                yawGancho = 0;
            }
            if (Ajustes.sabotaje()) {
                fallo = "sabotaje";
                return false;
            }
            refrescar();
            cambiada = true;
            disenoParcheado = true;
            Bloques.log("[HS_TrenGancho] piezas del gancho segun la fase de HS_Tren: mesa " + mx + "," + my + "," + mz + ", caldera " + cx + "," + cz
                    + ", mapa " + Mapa.CELDA_X + "," + Mapa.CELDA_Z + ", mesa del tren " + MesaTren.CELDA_X + "," + MesaTren.CELDA_Z);
            return true;
        } catch (Throwable t) {
            fallo = String.valueOf(t);
            Bloques.aviso("[HS_TrenGancho] No se pudo preparar la mesa del gancho en el tren", t);
        }
        return false;
    }

    private static <T extends java.lang.reflect.AccessibleObject> T abrir(T o) {
        o.setAccessible(true);
        return o;
    }

    private static double leerD(Class<?> c, String n) throws Exception {
        return abrir(c.getDeclaredField(n)).getDouble(null);
    }

    private static int leerI(Class<?> c, String n) throws Exception {
        return abrir(c.getDeclaredField(n)).getInt(null);
    }

    static Vector3d esquina(World w) {
        try {
            Object tren = trenDe(w);
            Vector3d p = tren == null ? null : (Vector3d) mPosicion.invoke(tren);
            return p == null ? null : esquina(p);
        } catch (Throwable t) {
            return null;
        }
    }

    static Vector3d esquina(Vector3d pivote) {
        return mx < 0 ? null : new Vector3d(pivote.x - px + mx, pivote.y - py + my, pivote.z - pz + mz);
    }

    static Vector3d esquinaCaldera(World w) {
        try {
            Object tren = trenDe(w);
            Vector3d p = tren == null ? null : (Vector3d) mPosicion.invoke(tren);
            return p == null || cx < 0 ? null : new Vector3d(p.x - px + cx, p.y - py + my, p.z - pz + cz);
        } catch (Throwable t) {
            return null;
        }
    }

    static synchronized void refrescar() {
        if (mCelda == null) {
            return;
        }
        try {
            int[] g = (int[]) mCelda.invoke(null, "gancho"), c = (int[]) mCelda.invoke(null, "caldera"),
                    m = (int[]) mCelda.invoke(null, "mapa"), t = (int[]) mCelda.invoke(null, "mesaTren"),
                    p = (int[]) mCelda.invoke(null, "pasillo");
            mx = CELDA_X = g == null ? -1 : g[0];
            mz = CELDA_Z = g == null ? -1 : g[2];
            cx = c == null ? -1 : c[0];
            cz = c == null ? -1 : c[2];
            pasX = p == null ? -1 : p[0];
            pasZ = p == null ? -1 : p[2];
            Mapa.CELDA_X = m == null ? -1 : m[0];
            Mapa.CELDA_Z = m == null ? -1 : m[2];
            MesaTren.CELDA_X = t == null ? -1 : t[0];
            MesaTren.CELDA_Z = t == null ? -1 : t[2];
            double[] h = (double[]) mHuella.invoke(null);
            Grua.X0 = h[0];
            Grua.X1 = h[1];
            Grua.TREN_X0 = h[0] - 1 - (MejorasTren.nivel(MejorasTren.GRUA) > 0 ? Grua.LARGO_VAGON : 0);
            Grua.TREN_X1 = h[1] + 2;
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] No se pudieron leer las celdas de la fase de HS_Tren", t);
            mCelda = null;
        }
    }

    static synchronized boolean parchearDiseno() {
        refrescar();
        return disenoParcheado;
    }

    static boolean pedirCaldera(Object tren) {
        boolean ok = parchearDiseno();
        try {
            World w = mundoDe(tren);
            if (w != null) {
                MesaTren.vivir(w, tren);
            }
        } catch (Throwable t) {
            Pulido.aviso1("mesatren-vivir", "Mesa del tren (pulido): " + t);
        }
        return ok;
    }

    private static World mundoDe(Object tren) {
        if (tren == null || fPartidas == null || fTren == null) {
            return null;
        }
        try {
            for (java.util.Map.Entry<?, ?> en : ((java.util.Map<?, ?>) fPartidas.get(null)).entrySet()) {
                if (en.getValue() != null && fTren.get(en.getValue()) == tren && en.getKey() instanceof World mundo) {
                    return mundo;
                }
            }
        } catch (Throwable t) {
        }
        return null;
    }

    private static ChunkGrid grid(Object tren, int x) throws Exception {
        if (mGridDe != null) {
            return (ChunkGrid) mGridDe.invoke(tren, x);
        }
        return (ChunkGrid) fGrid.get(tren);
    }

    static int celda(Object tren, int x, int y, int z) {
        try {
            ChunkGrid g = grid(tren, x);
            Ref<ChunkStore> sec = g == null ? null : g.getChunkSectionReferenceAtBlock(x, y, z);
            if (sec == null || !sec.isValid()) {
                return 0;
            }
            BlockSection bs = g.getStore().getComponent(sec, BlockSection.getComponentType());
            return bs == null ? 0 : bs.get(x, y, z);
        } catch (Throwable t) {
            return 0;
        }
    }

    static Vector3d esquinaMapa(World w) {
        try {
            Object tren = trenDe(w);
            Vector3d p = tren == null ? null : (Vector3d) mPosicion.invoke(tren);
            return p == null || Mapa.CELDA_X < 0 ? null : new Vector3d(p.x - px + Mapa.CELDA_X, p.y - py + my, p.z - pz + Mapa.CELDA_Z);
        } catch (Throwable t) {
            return null;
        }
    }

    static Vector3d esquinaMesaTren(World w) {
        try {
            Object tren = trenDe(w);
            Vector3d p = tren == null ? null : (Vector3d) mPosicion.invoke(tren);
            return p == null || MesaTren.CELDA_X < 0 ? null : new Vector3d(p.x - px + MesaTren.CELDA_X, p.y - py + my + PiezasTren.dy(w, MesaTren.CELDA_X + 0.5 - px),
                    p.z - pz + MesaTren.CELDA_Z);
        } catch (Throwable t) {
            return null;
        }
    }

    static int mesaTrenEnTren(Object tren) {
        return celda(tren, MesaTren.CELDA_X, my, MesaTren.CELDA_Z);
    }

    static int mapaEnTren(Object tren) {
        return celda(tren, Mapa.CELDA_X, my, Mapa.CELDA_Z);
    }

    static int calderaEnTren(Object tren) {
        return celda(tren, cx, my, cz);
    }
    static void colocar(Object tren) throws Exception {
        mColocar.invoke(tren);
    }

    private static Field fPortador;

    @SuppressWarnings("unchecked")
    static Ref<com.hypixel.hytale.server.core.universe.world.storage.EntityStore> portador(Object tren) {
        try {
            if (tren == null) {
                return null;
            }
            if (fPortador == null) {
                fPortador = abrir(tren.getClass().getDeclaredField("portador"));
            }
            return (Ref<com.hypixel.hytale.server.core.universe.world.storage.EntityStore>) fPortador.get(tren);
        } catch (Throwable t) {
            return null;
        }
    }

    static Ref<com.hypixel.hytale.server.core.universe.world.storage.EntityStore> portadorDe(World w) {
        try {
            return portador(trenDe(w));
        } catch (Throwable t) {
            return null;
        }
    }

    static Object trenDe(World w) throws Exception {
        if (fPartidas == null) {
            return null;
        }
        Object j = ((java.util.Map<?, ?>) fPartidas.get(null)).get(w);
        return j == null ? null : fTren.get(j);
    }

    static int bloqueEnTren(Object tren) {
        try {
            ChunkGrid g = grid(tren, mx);
            Ref<ChunkStore> sec = g == null ? null : g.getChunkSectionReferenceAtBlock(mx, my, mz);
            if (sec == null || !sec.isValid()) {
                return 0;
            }
            BlockSection bs = g.getStore().getComponent(sec, BlockSection.getComponentType());
            return bs == null ? 0 : bs.get(mx, my, mz);
        } catch (Throwable t) {
            return 0;
        }
    }

    static Object crearTren(World w, Vector3d donde) throws Exception {
        Object a = kAnclas.newInstance(w, donde.y);
        mActualizar.invoke(a, donde.x);
        Object t = mCrear.invoke(null, w, donde);
        mAnclarGrid.invoke(a, fGrid.get(t));
        try {
            Field fp = abrir(t.getClass().getDeclaredField("porAnclar"));
            java.util.List<?> l = (java.util.List<?>) fp.get(t);
            for (Object g : l) {
                mAnclarGrid.invoke(a, g);
            }
            l.clear();
        } catch (NoSuchFieldException antiguo) {
        }
        anclasPrueba = a;
        return t;
    }

    static void pedirYColocar(Object tren) throws Exception {
        mPedir.invoke(tren, 0);
        mColocar.invoke(tren);
    }

    static void quitarTren(Object tren) {
        try {
            mQuitar.invoke(tren);
            if (anclasPrueba != null) {
                mSoltarTodo.invoke(anclasPrueba);
                anclasPrueba = null;
            }
        } catch (Throwable ignorado) {
        }
    }
}
