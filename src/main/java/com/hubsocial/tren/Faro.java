package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.ColorLight;
import com.hypixel.hytale.server.core.modules.entity.component.DynamicLight;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

final class Faro {
    static final String P_HAZ = "HS_Tren_Guia_Haz", P_RASTRO = "HS_Tren_Guia_Rastro";
    static final String FLECHA = "Arrow_Iron";
    static final float FLECHA_ESCALA = 3.0f;
    static final double RASTRO_DESDE = 7, RASTRO_PASO = 2.5;
    static final int RASTRO_MAX = 5, JUGADORES_MAX = 4;

    private static World mundo;
    private static Vector3d rel, abs;
    private static Entidades.Ent flecha;

    private Faro() {
    }

    static void apuntar(Juego j, Vector3d donde, boolean enTren) {
        if (donde == null || j == null) {
            rel = null;
            abs = null;
            return;
        }
        mundo = j.mundo;
        Vector3d p = j.ultimaPos;
        if (enTren && p != null) {
            rel = new Vector3d(donde).sub(p);
            abs = null;
        } else {
            abs = new Vector3d(donde);
            rel = null;
        }
    }

    static Vector3d donde(Juego j) {
        Vector3d r = rel, a = abs;
        if (a != null) {
            return a;
        }
        if (r == null || j == null || j.ultimaPos == null) {
            return null;
        }
        return new Vector3d(j.ultimaPos).add(r);
    }

    static void segundo(Juego j, Store<EntityStore> st) {
        Entidades.Ent vieja = flecha;
        if (vieja != null && (vieja.ref == null || vieja.ref.getStore() != st)) {
            flecha = null;
            if (vieja.id != null) {
                Entidades.VIVOS.remove(vieja.id);
            }
        }
        Vector3d o = j == null || j.mundo != mundo ? null : donde(j);
        if (o == null || st.isProcessing()) {
            if (o == null) {
                quitar();
            }
            return;
        }
        try {
            if (flecha == null || !flecha.viva()) {
                quitar();
                flecha = Entidades.crear(st, Entidades.modelo(FLECHA, 1f), new Vector3d(o).add(0, 2.2, 0), 0f, FLECHA_ESCALA, false, null);
                if (flecha != null && flecha.viva()) {
                    try {
                        st.putComponent(flecha.ref, DynamicLight.getComponentType(),
                                new DynamicLight(new ColorLight((byte) 10, (byte) 15, (byte) 12, (byte) 5)));
                    } catch (Throwable sinLuz) {
                        Entidades.aviso1("faro-luz", "Faro sin luz dinamica: " + sinLuz);
                    }
                }
            }
            Efectos.fx(j.mundo, P_HAZ, new Vector3d(o).add(0, -0.4, 0));
        } catch (Throwable t) {
            Entidades.aviso1("faro", "Faro del tutorial: " + t);
        }
    }

    private static void rastro(Juego j, Store<EntityStore> st, Vector3d o) {
        int n = 0;
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            if (n++ >= JUGADORES_MAX) {
                return;
            }
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid()) {
                continue;
            }
            TransformComponent tc = st.getComponent(ref, TransformComponent.getComponentType());
            if (tc == null) {
                continue;
            }
            Vector3d q = new Vector3d(tc.getPosition()).add(0, 1.1, 0);
            double d = q.distance(o);
            if (d < RASTRO_DESDE) {
                continue;
            }
            Vector3d dir = new Vector3d(o).sub(q).normalize();
            for (int i = 1; i <= RASTRO_MAX; i++) {
                double k = 1.5 + i * RASTRO_PASO;
                if (k > d - 2) {
                    break;
                }
                Efectos.fx(j.mundo, P_RASTRO, new Vector3d(q).add(dir.x * k, dir.y * k, dir.z * k));
            }
        }
    }

    static void tick(Juego j, Store<EntityStore> st) {
        Entidades.Ent e = flecha;
        if (e == null || !e.viva() || e.ref.getStore() != st || j.mundo != mundo) {
            return;
        }
        Vector3d o = donde(j);
        if (o == null) {
            return;
        }
        double t = System.currentTimeMillis() % 100_000L / 1000.0;
        TransformComponent tc = st.getComponent(e.ref, TransformComponent.getComponentType());
        if (tc != null) {
            tc.setPosition(new Vector3d(o).add(0, 1.8 + 0.35 * Math.abs(Math.sin(t * 3.2)), 0));
            tc.setRotation(new Rotation3f((float) (-Math.PI / 2), (float) (t * 1.8 % (2 * Math.PI)), 0f));
        }
    }

    static void quitar() {
        Entidades.Ent e = flecha;
        flecha = null;
        if (e != null) {
            Entidades.quitar(e);
        }
    }

    static void apagar() {
        rel = null;
        abs = null;
        quitar();
    }
}
