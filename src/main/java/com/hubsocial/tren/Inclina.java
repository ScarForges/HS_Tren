package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import java.util.logging.Level;

final class Inclina {
    static volatile boolean giran = !"false".equalsIgnoreCase(System.getProperty("hs.tren.gridsGiran", "true"));
    static final double MAX_ALABEO = 1.1, MAX_CABECEO = 0.5, MAX_GUINADA = 0.78, TAU = 0.13;
    private static double pruebaHasta, reloj;
    private static double alabeo, guinada, cabeceo;
    private static final double[] R = {1, 0, 0, 0, 1, 0, 0, 0, 1};
    private static boolean girado;
    static volatile int aplicados;
    private static boolean ahora;

    private Inclina() {
    }

    static boolean permitido(Juego j) {
        return giran && j != null && Nave.modo(j);
    }

    static void tick(Juego j, Store<EntityStore> st, float dt) {
        if (dt <= 0 || dt > 0.5) {
            return;
        }
        reloj += dt;
        double a = 0, g = 0, c = 0;
        ahora = false;
        if (reloj < pruebaHasta) {
            pruebaTick(j, st);
            return;
        } else if (pruebaPaso >= 0) {
            pruebaPoner(j, st, -1);
            pruebaPaso = -1;
        }
        if (permitido(j)) {
            a = Nave.alabeo();
            g = Nave.guinada();
            c = Nave.cabeceo();
            ahora = true;
        }
        a = Math.max(-MAX_ALABEO, Math.min(MAX_ALABEO, a));
        g = Math.max(-MAX_GUINADA, Math.min(MAX_GUINADA, g));
        c = Math.max(-MAX_CABECEO, Math.min(MAX_CABECEO, c));
        double k = 1 - Math.exp(-dt / TAU);
        alabeo += (a - alabeo) * k;
        guinada += (g - guinada) * k;
        cabeceo += (c - cabeceo) * k;
        boolean casiRecto = Math.abs(alabeo) < 1e-3 && Math.abs(guinada) < 1e-3 && Math.abs(cabeceo) < 1e-3 && a == 0 && g == 0 && c == 0;
        if (casiRecto) {
            alabeo = 0;
            guinada = 0;
            cabeceo = 0;
        }
        double pv = Vagones.cabeceoPrincipal(j.tren), extra = Vagones.alabeoExtra(j.tren, Vagones.PRINCIPAL);
        total = alabeo + extra;
        matriz(R, total, guinada, cabeceo + pv);
        boolean recto = casiRecto && pv == 0 && extra == 0;
        if (recto && !principalGirado) {
            girado = false;
            total = 0;
            return;
        }
        Ref<EntityStore> p = j.tren.portador;
        TransformComponent tc = p != null && p.isValid() ? st.getComponent(p, TransformComponent.getComponentType()) : null;
        if (tc != null) {
            tc.setRotation(new Rotation3f((float) total, (float) guinada, (float) (cabeceo + pv)));
            aplicados++;
        }
        girado = !recto;
        principalGirado = !recto;
    }

    private static boolean principalGirado;

    static boolean girada() {
        return girado;
    }

    static boolean ahora() {
        return ahora;
    }

    static double alabeoCabeza() {
        return alabeo;
    }

    private static double total;

    static double alabeoTotal() {
        return total;
    }

    static double guinadaCabeza() {
        return guinada;
    }

    static double cabeceoCabeza() {
        return cabeceo;
    }

    static Vector3d girar(Vector3d piv, Vector3d p) {
        if (!girado || piv == null || p == null) {
            return p;
        }
        return aplicar(R, piv, p);
    }

    static Rotation3f orientar(float x, float y, float z) {
        return girado ? componer(R, x, y, z) : new Rotation3f(x, y, z);
    }

    static Rotation3f componer(double[] m, float x, float y, float z) {
        double[] l = new double[9];
        matriz(l, x, y, z);
        double[] r = new double[9];
        for (int f = 0; f < 3; f++) {
            for (int c = 0; c < 3; c++) {
                r[f * 3 + c] = m[f * 3] * l[c] + m[f * 3 + 1] * l[3 + c] + m[f * 3 + 2] * l[6 + c];
            }
        }
        double ex = Math.asin(Math.max(-1, Math.min(1, -r[5])));
        double ey = Math.atan2(r[2], r[8]);
        double ez = Math.atan2(r[3], r[4]);
        return new Rotation3f((float) ex, (float) ey, (float) ez);
    }

    static final double PRUEBA_PASO = 4, PRUEBA_GIRADO = 3, PRUEBA_ANG = 0.45;
    private static double pruebaDesde;
    private static int pruebaPaso = -1;
    private static final String[] EJES = {"X (alabeo: de lado)", "Y (guinada: morro a un lado)", "Z (cabeceo: morro arriba)"};

    static void prueba(Juego j) {
        if (j != null && j.tren != null && j.tren.portador != null && j.tren.portador.isValid()) {
            Store<EntityStore> st = j.tren.portador.getStore();
            if (st.getComponent(j.tren.portador, HeadRotation.getComponentType()) == null) {
                st.addComponent(j.tren.portador, HeadRotation.getComponentType(), new HeadRotation(new Rotation3f(0f, 0f, 0f)));
            }
        }
        pruebaDesde = reloj;
        pruebaHasta = reloj + 6 * PRUEBA_PASO;
        pruebaPaso = -1;
    }

    private static void pruebaTick(Juego j, Store<EntityStore> st) {
        double t = reloj - pruebaDesde;
        int paso = Math.max(0, Math.min(5, (int) Math.floor(t / PRUEBA_PASO)));
        boolean gira = t - paso * PRUEBA_PASO < PRUEBA_GIRADO;
        if (paso != pruebaPaso) {
            pruebaPaso = paso;
            boolean cabeza = j.tren.portador != null && j.tren.portador.isValid()
                    && st.getComponent(j.tren.portador, HeadRotation.getComponentType()) != null;
            String txt = "[Tren] PRUEBA DE GIRO " + (paso + 1) + "/6: " + (paso < 3 ? "CUERPO" : "CABEZA") + " del portador, eje "
                    + EJES[paso % 3] + ", " + Math.round(Math.toDegrees(PRUEBA_ANG)) + " grados durante " + (int) PRUEBA_GIRADO
                    + " s. ¿Gira el tren?" + (paso >= 3 && !cabeza ? " (OJO: el portador no tiene cabeza)" : "");
            Registro.R.log(Level.INFO, "[HS_Tren] " + txt);
            try {
                for (PlayerRef pr : Universe.get().getPlayers()) {
                    pr.sendMessage(Message.raw(txt));
                }
            } catch (Throwable ignorado) {
            }
        }
        pruebaPoner(j, st, gira ? paso : -1);
    }

    private static void pruebaPoner(Juego j, Store<EntityStore> st, int modo) {
        Ref<EntityStore> p = j.tren.portador;
        if (p == null || !p.isValid()) {
            return;
        }
        Rotation3f cuerpo = new Rotation3f(0f, 0f, 0f), cabeza = new Rotation3f(0f, 0f, 0f);
        if (modo >= 0) {
            float[] v = new float[3];
            v[modo % 3] = (float) PRUEBA_ANG;
            Rotation3f r = new Rotation3f(v[0], v[1], v[2]);
            if (modo < 3) {
                cuerpo = r;
            } else {
                cabeza = r;
            }
        }
        TransformComponent tc = st.getComponent(p, TransformComponent.getComponentType());
        if (tc != null) {
            tc.setRotation(cuerpo);
            aplicados++;
        }
        HeadRotation hr = st.getComponent(p, HeadRotation.getComponentType());
        if (hr != null) {
            hr.setRotation(cabeza);
        }
    }

    static void olvidar() {
        alabeo = 0;
        total = 0;
        guinada = 0;
        cabeceo = 0;
        girado = false;
        principalGirado = false;
        ahora = false;
        pruebaHasta = 0;
        pruebaPaso = -1;
        matriz(R, 0, 0, 0);
    }

    static String resumen() {
        return "los grids giran: " + (giran ? "on" : "off") + "; cabeza alabeo " + grados(alabeo) + ", guiñada " + grados(guinada) + ", cabeceo " + grados(cabeceo)
                + "; giros mandados " + aplicados + (reloj < pruebaHasta ? " (PRUEBA)" : "");
    }

    private static String grados(double r) {
        return Math.round(Math.toDegrees(r)) + "°";
    }

    static void matriz(double[] m, double alabeo, double guinada, double cabeceo) {
        double cg = Math.cos(guinada), sg = Math.sin(guinada), ca = Math.cos(alabeo), sa = Math.sin(alabeo);
        double cc = Math.cos(cabeceo), sc = Math.sin(cabeceo);
        m[0] = cg * cc + sg * sa * sc;
        m[1] = -cg * sc + sg * sa * cc;
        m[2] = sg * ca;
        m[3] = ca * sc;
        m[4] = ca * cc;
        m[5] = -sa;
        m[6] = -sg * cc + cg * sa * sc;
        m[7] = sg * sc + cg * sa * cc;
        m[8] = cg * ca;
    }

    static Vector3d aplicar(double[] m, Vector3d piv, Vector3d p) {
        double x = p.x - piv.x, y = p.y - piv.y, z = p.z - piv.z;
        return new Vector3d(piv.x + m[0] * x + m[1] * y + m[2] * z, piv.y + m[3] * x + m[4] * y + m[5] * z,
                piv.z + m[6] * x + m[7] * y + m[8] * z);
    }
}
