package com.hubsocial.tren.gancho;

import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import org.joml.Vector3d;

final class Giro {
    private static volatile Thread hilo;
    private static volatile World mundo;

    private Giro() {
    }

    static boolean torcido(World w) {
        return w != null && Boolean.TRUE.equals(Inventos.tren("torcido", w));
    }

    static void empezar(World w) {
        if (torcido(w)) {
            mundo = w;
            hilo = Thread.currentThread();
        }
    }

    static void fin() {
        hilo = null;
        mundo = null;
    }

    static boolean activo() {
        return hilo == Thread.currentThread();
    }

    static void pegar(TransformComponent t) {
        if (!activo() || t == null) {
            return;
        }
        Vector3d p = t.getPosition();
        Rotation3f r = t.getRotation();
        double[] q = girar(mundo, p, r.x, r.y, r.z);
        if (q != null) {
            t.setPosition(new Vector3d(q[0], q[1], q[2]));
            t.setRotation(new Rotation3f((float) q[3], (float) q[4], (float) q[5]));
        }
    }

    static Vector3d punto(World w, Vector3d p) {
        double[] q = p == null || !torcido(w) ? null : girar(w, p, 0, 0, 0);
        return q == null ? p : new Vector3d(q[0], q[1], q[2]);
    }

    static double guinada(World w, Vector3d p) {
        double[] q = p == null || !torcido(w) ? null : girar(w, p, 0, 0, 0);
        return q == null ? 0 : q[4];
    }

    private static double[] girar(World w, Vector3d p, double x, double y, double z) {
        return Inventos.tren("girar", w, new double[]{p.x, p.y, p.z, x, y, z}) instanceof double[] q && q.length == 6 ? q : null;
    }
}
