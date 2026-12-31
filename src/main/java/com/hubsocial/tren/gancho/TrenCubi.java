package com.hubsocial.tren.gancho;

import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.lang.reflect.Method;

final class TrenCubi {
    private static volatile boolean buscado;
    private static Method mEvento, mRegistrar, mModeloMesa, mVentajas, mModeloMini;
    private static Method mVagones;
    private static Method mArponear, mLineas, mLineasSinTope;

    private TrenCubi() {
    }

    private static Method mEnganchar;
    private static java.lang.reflect.Field fMuelles;
    private static boolean buscadoMomentos;

    private static synchronized void buscarMomentos() {
        if (buscadoMomentos) {
            return;
        }
        buscadoMomentos = true;
        try {
            ClassLoader cl = AccesoTren.cargadorTren();
            mEnganchar = abrir(Class.forName("com.hubsocial.tren.Momentos", true, cl)
                    .getDeclaredMethod("enganchar", World.class, org.joml.Vector3d.class, double.class));
            fMuelles = Class.forName("com.hubsocial.tren.Salto", true, cl).getDeclaredField("extra");
            fMuelles.setAccessible(true);
            Bloques.log("[HS_TrenGancho] momentos y saltos de HS_Tren enlazados");
        } catch (Throwable t) {
            Bloques.log("[HS_TrenGancho] HS_Tren sin momentos (version vieja): " + t);
        }
    }

    static Object[] enganchar(World w, org.joml.Vector3d p, double radio) {
        buscarMomentos();
        try {
            return mEnganchar == null ? null : (Object[]) mEnganchar.invoke(null, w, p, radio);
        } catch (Throwable t) {
            mEnganchar = null;
            Bloques.aviso("[HS_TrenGancho] Momentos.enganchar", t);
            return null;
        }
    }

    static void muelles(double extra) {
        buscarMomentos();
        try {
            if (fMuelles != null) {
                fMuelles.setDouble(null, extra);
            }
        } catch (Throwable t) {
            fMuelles = null;
        }
    }

    private static synchronized void buscar() {
        if (buscado) {
            return;
        }
        buscado = true;
        try {
            ClassLoader cl = AccesoTren.cargadorTren();
            Class<?> cCubi = Class.forName("com.hubsocial.tren.Cubi", true, cl);
            Class<?> cRot = Class.forName("com.hubsocial.tren.Rotulos", true, cl);
            Class<?> cVen = Class.forName("com.hubsocial.tren.Ventajas", true, cl);
            mEvento = abrir(cCubi.getDeclaredMethod("evento", World.class, String.class));
            mRegistrar = abrir(cRot.getDeclaredMethod("registrar", String.class, String.class, int.class, int.class, double.class));
            mModeloMesa = abrir(cRot.getDeclaredMethod("modeloMesa", String.class));
            mModeloMini = abrir(cRot.getDeclaredMethod("modeloMini", String.class, int.class));
            mVentajas = abrir(cVen.getDeclaredMethod("fijar", int.class, int.class));
            try {
                mVagones = abrir(cVen.getDeclaredMethod("vagones", int.class));
            } catch (NoSuchMethodException viejo) {
                Bloques.log("[HS_TrenGancho] HS_Tren sin fases (version vieja): Vagones no cambia el tren");
            }
            Bloques.log("[HS_TrenGancho] Cubi y rotulos de HS_Tren enlazados");
        } catch (Throwable t) {
            Bloques.log("[HS_TrenGancho] HS_Tren sin Cubi/rotulos (version vieja): " + t);
        }
        try {
            ClassLoader cl = AccesoTren.cargadorTren();
            Class<?> cAsa = Class.forName("com.hubsocial.tren.Asaltos", true, cl);
            mArponear = abrir(cAsa.getDeclaredMethod("arponear", World.class, Ref.class, double.class, double.class, double.class));
        } catch (Throwable t) {
            Bloques.log("[HS_TrenGancho] HS_Tren sin Asaltos.arponear (version vieja): el arpon solo aturde: " + t);
        }
        try {
            ClassLoader cl = AccesoTren.cargadorTren();
            Class<?> cTex = Class.forName("com.hubsocial.tren.Texto", true, cl);
            mLineas = abrir(cTex.getDeclaredMethod("lineas", String.class));
            mLineasSinTope = abrir(cTex.getDeclaredMethod("lineasSinTope", String.class));
        } catch (Throwable t) {
            Bloques.log("[HS_TrenGancho] HS_Tren sin Texto.lineasSinTope (version vieja): carteles medidos a ojo: " + t);
        }
    }

    static Boolean arponear(World w, Ref<EntityStore> presa, double x, double z, double segundos) {
        buscar();
        Method m = mArponear;
        if (m == null) {
            return null;
        }
        try {
            return (Boolean) m.invoke(null, w, presa, x, z, segundos);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Asaltos.arponear", t);
            return false;
        }
    }

    static int lineas(String texto) {
        buscar();
        return medir(mLineas, texto);
    }

    static int lineasSinTope(String texto) {
        buscar();
        return medir(mLineasSinTope, texto);
    }

    private static int medir(Method m, String texto) {
        if (m == null) {
            return -1;
        }
        try {
            return (int) m.invoke(null, texto);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Texto.lineas", t);
            return -1;
        }
    }

    static void enlazar() {
        try {
            ClassLoader cl = AccesoTren.cargadorTren();
            Class<?> cSis = Class.forName("com.hubsocial.tren.SistemaTren", true, cl);
            Method m = abrir(cSis.getDeclaredMethod("registrarArrastre", java.util.function.BiConsumer.class));
            java.util.function.BiConsumer<com.hypixel.hytale.component.Store<EntityStore>, double[]> f = Gancho::alArrastreTren;
            m.invoke(null, f);
            Bloques.log("[HS_TrenGancho] gancho enlazado al tick del tren");
        } catch (Throwable t) {
            Bloques.log("[HS_TrenGancho] HS_Tren sin registrarArrastre (version vieja): el gancho va en su propio tick: " + t);
        }
        try {
            ClassLoader cl = AccesoTren.cargadorTren();
            Class<?> cCubi = Class.forName("com.hubsocial.tren.Cubi", true, cl);
            Method m = abrir(cCubi.getDeclaredMethod("registrarMejoras", java.util.function.IntFunction.class));
            java.util.function.IntFunction<String> f = MejorasTren::abiertosEn;
            m.invoke(null, f);
        } catch (Throwable t) {
            Bloques.log("[HS_TrenGancho] HS_Tren sin Cubi.registrarMejoras (version vieja): " + t);
        }
    }

    private static Method abrir(Method m) {
        m.setAccessible(true);
        return m;
    }

    static void evento(World w, String clave) {
        buscar();
        if (mEvento == null || w == null) {
            return;
        }
        try {
            mEvento.invoke(null, w, clave);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Cubi.evento " + clave, t);
            mEvento = null;
        }
    }

    static void rotulo(String clave, String texto, int x, int z, double alto) {
        buscar();
        if (mRegistrar == null) {
            return;
        }
        try {
            mRegistrar.invoke(null, clave, texto, x, z, alto);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Rotulos.registrar", t);
            mRegistrar = null;
        }
    }

    static Model modeloMini(String texto, int ancho) {
        buscar();
        try {
            return mModeloMini == null ? null : (Model) mModeloMini.invoke(null, texto, ancho);
        } catch (Throwable t) {
            Pulido.aviso1("mini", "Rotulos.modeloMini: " + t);
            return null;
        }
    }

    static Model modeloRotulo(String texto) {
        buscar();
        if (mModeloMesa == null) {
            return null;
        }
        try {
            return (Model) mModeloMesa.invoke(null, texto);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Rotulos.modeloMesa", t);
            mModeloMesa = null;
            return null;
        }
    }

    static void vagones(int nivel) {
        buscar();
        if (mVagones == null) {
            return;
        }
        try {
            mVagones.invoke(null, nivel);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Ventajas.vagones", t);
            mVagones = null;
        }
    }

    static void ventajas(int mirador, int carga) {
        buscar();
        if (mVentajas == null) {
            return;
        }
        try {
            mVentajas.invoke(null, mirador, carga);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] Ventajas.fijar", t);
            mVentajas = null;
        }
    }
}
