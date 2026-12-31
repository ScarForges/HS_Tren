package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import org.joml.Vector3d;

final class PiezasTren {
    static final String[] METAL = {"Copper", "Bronze", "Zinc", "Gold"};
    static final String CHIMENEA = "HS_Gancho_Chimenea_", ESCAPE = "HS_Gancho_Escape_";
    static final double ALTO_CHIMENEA = 1.3, ALTO_ESCAPE = 1.9;
    private static final double LADO = 4.78, SUELO_ESCAPE = -0.35, POP_S = 0.6, VUELO_S = 0.75;
    private static final int TROZOS = 6;

    private static final class Pieza {
        Ref<EntityStore> ref;
        double x, y, z, esc = 1, nace;
        String modelo;
    }

    private static final class Trozo {
        Ref<EntityStore> ref;
        Vector3d de, a;
        double t, giro;
    }

    private static final class Estado {
        final List<Pieza> piezas = new ArrayList<>();
        final List<Trozo> trozos = new ArrayList<>();
        String forma = "";
        double t, humo;
    }

    private static final Map<World, Estado> MUNDOS = new ConcurrentHashMap<>();

    private PiezasTren() {
    }

    static String metal(int rango) {
        return METAL[Math.max(0, Math.min(METAL.length, rango) - 1)];
    }

    static String modelo(MejorasTren.Rama r, int n) {
        return r == MejorasTren.CALDERA ? CHIMENEA + metal(n) : r == MejorasTren.MOTOR ? ESCAPE + metal(n) : null;
    }

    private static double[] pose(World w, double dx) {
        return Inventos.tren("pose", w, dx) instanceof double[] d ? d : new double[3];
    }

    static double dy(World w, double dx) {
        return pose(w, dx)[0];
    }

    private static double xEscape(double[] s, int i) {
        return s[0] < 2 ? 4.9 - 1.3 * i : s[1] + 3.2 + 1.3 * i;
    }

    static void procesar(World w, Store<EntityStore> st, double dt) {
        if (!(Inventos.tren("sitios") instanceof double[] s)) {
            return;
        }
        Estado e = MUNDOS.computeIfAbsent(w, k -> new Estado());
        e.t += dt;
        int m = MejorasTren.nivel(MejorasTren.MOTOR), c = MejorasTren.nivel(MejorasTren.CALDERA);
        String forma = m + "," + c + "," + (int) s[0];
        boolean falta = false;
        for (Pieza p : e.piezas) {
            falta |= p.ref == null || !p.ref.isValid();
        }
        if (falta || !forma.equals(e.forma)) {
            boolean estreno = !e.forma.isEmpty() && !falta;
            e.forma = forma;
            montar(w, e, st, s, m, c, estreno);
        }
        for (Trozo q : new ArrayList<>(e.trozos)) {
            if (q.t >= VUELO_S || q.ref == null || !q.ref.isValid()) {
                Vector3d p = Modelos.posicion(st, q.ref);
                Pulido.particulas(st, Pulido.FX_CHISPAS, p);
                Modelos.quitar(st, q.ref);
                e.trozos.remove(q);
                if (e.trozos.isEmpty()) {
                    Pulido.particulas(st, Pulido.FX_ENCAJE, p);
                    Pulido.sonido3d(st, Pulido.SND_ENCAJE, p);
                }
            }
        }
        e.humo -= dt;
        if (e.humo <= 0 && m > 0) {
            e.humo = ThreadLocalRandom.current().nextDouble(0.9, 1.6);
            boca(w, st, e, "Smoke_Black");
        }
    }

    private static void montar(World w, Estado e, Store<EntityStore> st, double[] s, int m, int c, boolean estreno) {
        e.piezas.forEach(p -> Modelos.quitar(st, p.ref));
        e.piezas.clear();
        double esc = 1 + 0.17 * (c - 1);
        if (c > 0) {
            poner(w, e, st, CHIMENEA + metal(c), s[2], s[3] - 1.05, 0, esc, estreno);
        }
        Inventos.tren("chimeneaMas", c > 0 ? ALTO_CHIMENEA * esc - 1.05 : 0.0);
        for (int i = 0; i < m; i++) {
            for (int l = -1; l <= 1; l += 2) {
                poner(w, e, st, ESCAPE + metal(m), xEscape(s, i), SUELO_ESCAPE, l * LADO, 1, estreno);
            }
        }
    }

    private static void poner(World w, Estado e, Store<EntityStore> st, String modelo, double x, double y, double z, double esc, boolean estreno) {
        Pieza p = new Pieza();
        p.x = x;
        p.y = y;
        p.z = z;
        p.esc = esc;
        p.nace = estreno ? e.t : e.t - POP_S;
        p.modelo = modelo;
        Inventos.Estado inv = Inventos.MUNDOS.get(w);
        if (inv == null || inv.p == null) {
            return;
        }
        p.ref = Modelos.crear(st, modelo, new Vector3d(inv.p).add(x, y, z), 0f, 0f, estreno ? 0.05f : (float) esc, true);
        if (p.ref == null) {
            Pulido.aviso1("pieza-" + modelo, "pieza del tren: " + Modelos.ultimoFallo);
            return;
        }
        e.piezas.add(p);
        if (estreno) {
            Pulido.particulas(st, Pulido.FX_ENCAJE, new Vector3d(inv.p).add(x, y + 1, z));
        }
    }

    private static void boca(World w, Store<EntityStore> st, Estado e, String fx) {
        List<Pieza> l = new ArrayList<>();
        for (Pieza p : e.piezas) {
            if (p.modelo.startsWith(ESCAPE)) {
                l.add(p);
            }
        }
        if (l.isEmpty()) {
            return;
        }
        Pieza p = l.get(ThreadLocalRandom.current().nextInt(l.size()));
        Vector3d q = Modelos.posicion(st, p.ref);
        if (q != null) {
            Pulido.particulas(st, fx, q.add(-0.65, ALTO_ESCAPE, 0));
        }
    }

    static void fuego(World w) {
        Estado e = MUNDOS.get(w);
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (e != null && !st.isProcessing()) {
            boca(w, st, e, "Explosion_Small");
        }
    }

    static void volar(World w, MejorasTren.Rama r) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        Inventos.Estado inv = Inventos.MUNDOS.get(w);
        Vector3d mesa = TrenMesa.esquinaMesaTren(w);
        if (st.isProcessing() || inv == null || inv.p == null || mesa == null || r == MejorasTren.VAGONES
                || !(Inventos.tren("sitios") instanceof double[] s)) {
            return;
        }
        int n = Math.max(1, MejorasTren.nivel(r));
        Vector3d a = r == MejorasTren.CALDERA ? new Vector3d(s[2], s[3], 0)
                : r == MejorasTren.MOTOR ? new Vector3d(xEscape(s, n - 1), 1, LADO)
                : r == MejorasTren.GRUA ? new Vector3d(s[4] - 3, 1.5, 0) : new Vector3d(0, 0.5, LADO);
        Estado e = MUNDOS.computeIfAbsent(w, k -> new Estado());
        Vector3d de = new Vector3d(mesa).add(0.5, 1.5, 0.5).sub(inv.p);
        List<Mejoras.Material> coste = r.niveles().get(Math.min(n, r.maximo())).coste();
        for (int i = 0; i < TROZOS; i++) {
            Trozo q = new Trozo();
            q.de = de;
            q.a = r == MejorasTren.MOTOR || r == MejorasTren.BLINDAJE ? new Vector3d(a.x, a.y, i % 2 == 0 ? a.z : -a.z) : a;
            q.t = -0.07 * i;
            q.giro = i;
            q.ref = Modelos.crear(st, coste.isEmpty() ? Mejoras.LINGOTE : Yunque.modeloDe(coste.get(i % coste.size()).item()), new Vector3d(inv.p).add(de), 0f, 0f, 0.05f, true);
            if (q.ref != null) {
                e.trozos.add(q);
            }
        }
    }

    static void arrastrar(Store<EntityStore> st, World w, Vector3d p, double dt) {
        Estado e = MUNDOS.get(w);
        if (e == null) {
            return;
        }
        double px = Double.NaN;
        double[] o = null;
        for (Pieza q : e.piezas) {
            if (q.x != px) {
                px = q.x;
                o = pose(w, px);
            }
            double u = (e.t - q.nace) / POP_S, k = u >= 1 ? 1 : u <= 0 ? 0.05 : 1 + 2.7 * Math.pow(u - 1, 3) + 1.7 * Math.pow(u - 1, 2);
            colocar(st, q.ref, p.x + q.x - Math.sin(o[2]) * q.y, p.y + o[0] + Math.cos(o[2]) * q.y, p.z + o[1] + q.z, 0, o[2], q.esc * Math.max(0.05, k));
        }
        for (Trozo q : e.trozos) {
            q.t += dt;
            double u = Math.max(0, Math.min(1, q.t / VUELO_S)), v = u * u * (3 - 2 * u);
            double x = q.de.x + (q.a.x - q.de.x) * v;
            double y = q.de.y + (q.a.y - q.de.y) * v + 2.2 * Math.sin(Math.PI * u);
            colocar(st, q.ref, p.x + x, p.y + y, p.z + q.de.z + (q.a.z - q.de.z) * v, q.giro + q.t * 9, 0, q.t < 0 ? 0.05 : 0.8);
        }
    }

    private static void colocar(Store<EntityStore> st, Ref<EntityStore> r, double x, double y, double z, double yaw, double roll, double esc) {
        TransformComponent t = r == null || !r.isValid() ? null : st.getComponent(r, TransformComponent.getComponentType());
        if (t != null) {
            t.setPosition(new Vector3d(x, y, z));
            t.setRotation(new Rotation3f(0f, (float) (yaw + Math.PI), (float) -roll));
            Giro.pegar(t);
            Pulido.escala(st, r, (float) esc);
        }
    }

    static void quitar(World w, Store<EntityStore> st) {
        Estado e = MUNDOS.remove(w);
        if (e != null) {
            e.piezas.forEach(p -> Modelos.quitar(st, p.ref));
            e.trozos.forEach(p -> Modelos.quitar(st, p.ref));
            Inventos.tren("chimeneaMas", 0.0);
            Inventos.tren("botin", 0.0);
        }
    }

    static void purgar(Predicate<World> muerto) {
        MUNDOS.keySet().removeIf(muerto);
    }
}
