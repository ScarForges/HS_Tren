package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Laser {
    static final String M_AZUL = "HS_Tren_Laser_Azul", M_ROJO = "HS_Tren_Laser_Rojo", M_GUIA = "HS_Tren_Laser_Guia", M_FOCO = "HS_Tren_Laser_Foco";
    static final String P_IMPACTO = "Laser_Impact";
    private static final double VEL = 260, TARDA_MAX = 0.6, TARDA_MIN = 0.07;
    private static final float ESC_AZUL = 1.3f;
    private static final int TOPE = 48;

    private static final class Trazo {
        Juego j;
        Entidades.Ent ent;
        Vector3d a, b;
        double t, dura;
        Supplier<Vector3d> blanco;
        Consumer<Vector3d> llega;
    }

    private static final List<Trazo> TRAZOS = new ArrayList<>();

    private Laser() {
    }

    static void tiro(Juego j, Store<EntityStore> st, Vector3d desde, Vector3d hasta, double dura, Supplier<Vector3d> blanco, Consumer<Vector3d> llega) {
        if (desde == null || hasta == null) {
            return;
        }
        Vector3d p = j.tren.posicion();
        if (p == null || TRAZOS.size() >= TOPE) {
            if (llega != null) {
                llega.accept(hasta);
            }
            return;
        }
        Trazo z = new Trazo();
        z.j = j;
        z.a = rel(j, p, desde);
        z.b = rel(j, p, hasta);
        z.dura = dura > 0 ? dura : Math.max(TARDA_MIN, Math.min(TARDA_MAX, desde.distance(hasta) / VEL));
        z.blanco = blanco;
        z.llega = llega;
        z.ent = Entidades.crear(st, Entidades.modelo(M_AZUL, ESC_AZUL), desde, 0f, 1f, false, null);
        TRAZOS.add(z);
        colocar(st, p, z);
    }

    private static Vector3d rel(Juego j, Vector3d piv, Vector3d w) {
        return new Vector3d(w.x - piv.x, w.y - j.tren.baseY, w.z - j.tren.baseZ);
    }

    private static Vector3d mundo(Juego j, Vector3d piv, Vector3d q) {
        return new Vector3d(piv.x + q.x, j.tren.baseY + q.y, j.tren.baseZ + q.z);
    }

    static void paso(Juego j, float dt) {
        if (TRAZOS.isEmpty()) {
            return;
        }
        Vector3d p = j.tren.posicion();
        for (Trazo z : new ArrayList<>(TRAZOS)) {
            if (z.j != j) {
                continue;
            }
            z.t += dt;
            Vector3d w = p == null || z.blanco == null ? null : z.blanco.get();
            if (w != null) {
                z.b = rel(j, p, w);
            }
            if (z.t < z.dura && p != null) {
                continue;
            }
            Entidades.quitar(z.ent);
            TRAZOS.remove(z);
            if (z.llega != null && p != null) {
                try {
                    z.llega.accept(mundo(j, p, z.b));
                } catch (Throwable fallo) {
                    Registro.R.log(Level.WARNING, "[OffTheRails] Laser: fallo al llegar", fallo);
                }
            }
        }
    }

    static void colocar(Juego j, Store<EntityStore> st, Vector3d piv) {
        for (Trazo z : TRAZOS) {
            if (z.j == j) {
                colocar(st, piv, z);
            }
        }
    }

    private static void colocar(Store<EntityStore> st, Vector3d piv, Trazo z) {
        Vector3d q = new Vector3d(z.a).lerp(z.b, Math.max(0, Math.min(1, z.t / z.dura)));
        Entidades.colocar(st, z.ent, mundo(z.j, piv, q), giro(new Vector3d(z.b).sub(z.a), 0f));
    }

    static Rotation3f giro(Vector3d d, float roll) {
        double l = Math.max(1e-4, d.length());
        return new Rotation3f((float) Math.asin(Math.max(-1, Math.min(1, d.y / l))), (float) Math.atan2(-d.x, -d.z), roll);
    }

    static void olvidar() {
        for (Trazo z : TRAZOS) {
            Entidades.quitar(z.ent);
        }
        TRAZOS.clear();
    }

    static final class Haz {
        private static final int GUIAS = 5, TRAMOS = 6;
        private static final float ESC_GUIA = 2f, ESC_HAZ = 1.6f, ESC_FOCO = 1.3f;
        private final Entidades.Ent[] guia = new Entidades.Ent[GUIAS], haz = new Entidades.Ent[TRAMOS];
        private Entidades.Ent foco;
        private float rueda;

        void carga(Store<EntityStore> st, Vector3d a) {
            quitar();
            foco = Entidades.crear(st, Entidades.modelo(M_FOCO, ESC_FOCO), a, 0f, 0.3f, false, null);
            for (int i = 0; i < GUIAS; i++) {
                guia[i] = Entidades.crear(st, Entidades.modelo(M_GUIA, ESC_GUIA), a, 0f, 1f, false, null);
            }
        }

        void foco(Store<EntityStore> st, double e) {
            Entidades.escala(st, foco, (float) e);
        }

        void enciende(Store<EntityStore> st, Vector3d a) {
            soltar(guia);
            for (int i = 0; i < TRAMOS; i++) {
                haz[i] = Entidades.crear(st, Entidades.modelo(M_ROJO, ESC_HAZ), a, 0f, 1f, false, null);
            }
        }

        void colocar(Store<EntityStore> st, Vector3d a, Vector3d b) {
            if (foco == null && guia[0] == null && haz[0] == null) {
                return;
            }
            Vector3d d = new Vector3d(b).sub(a);
            if (d.lengthSquared() < 1e-6) {
                return;
            }
            d.normalize();
            rueda = (float) Nave.angulo(rueda + 0.55 + 0.3 * ThreadLocalRandom.current().nextDouble());
            Entidades.colocar(st, foco, new Vector3d(a), giro(d, rueda * 0.5f));
            poner(st, guia, a, d, 10 * ESC_GUIA, 0f, 0f);
            poner(st, haz, a, d, 10 * ESC_HAZ, rueda, 2.1f);
        }

        private static void poner(Store<EntityStore> st, Entidades.Ent[] tramos, Vector3d a, Vector3d d, double largo, float roll, float cada) {
            for (int i = 0; i < tramos.length; i++) {
                Entidades.colocar(st, tramos[i], new Vector3d(d).mul(largo * (i + 0.5)).add(a), giro(d, roll + cada * i));
            }
        }

        private static void soltar(Entidades.Ent[] tramos) {
            for (int i = 0; i < tramos.length; i++) {
                Entidades.quitar(tramos[i]);
                tramos[i] = null;
            }
        }

        void quitar() {
            Entidades.quitar(foco);
            foco = null;
            soltar(guia);
            soltar(haz);
        }
    }

    static final class Choque {
        private static final int TRAMOS = 4;
        private static final float ESC = 2.2f;
        private static final double LARGO = 4 * ESC;
        private final Entidades.Ent[] azul = new Entidades.Ent[TRAMOS], rojo = new Entidades.Ent[TRAMOS];
        private Entidades.Ent focoAzul, focoRojo, bola, ruido;
        private float rueda;

        void carga(Store<EntityStore> st, Vector3d a, Vector3d b) {
            quitar();
            focoAzul = Entidades.crear(st, Entidades.modelo("HS_Tren_Laser_Foco_Azul", 1f), a, 0f, 0.3f, false, null);
            focoRojo = Entidades.crear(st, Entidades.modelo(M_FOCO, 1.3f), b, 0f, 0.3f, false, null);
        }

        void enciende(Store<EntityStore> st, Vector3d a, Vector3d b) {
            for (int i = 0; i < TRAMOS; i++) {
                azul[i] = Entidades.crear(st, Entidades.modelo("HS_Tren_Laser_Duelo_Azul", ESC), a, 0f, 1f, false, null);
                rojo[i] = Entidades.crear(st, Entidades.modelo("HS_Tren_Laser_Duelo_Rojo", ESC), b, 0f, 1f, false, null);
            }
            bola = Entidades.crear(st, Entidades.modelo("HS_Tren_Laser_Choque", 1f), new Vector3d(a).lerp(b, 0.5), 0f, 1.2f, false, null);
            ruido = Entidades.sonido(st, a, Escena.CINE + "Duelo");
        }

        void tam(Store<EntityStore> st, double focos, double choque) {
            Entidades.escala(st, focoAzul, (float) focos);
            Entidades.escala(st, focoRojo, (float) focos);
            Entidades.escala(st, bola, (float) choque);
        }

        void colocar(Store<EntityStore> st, Vector3d a, Vector3d b, double f) {
            if (focoAzul == null && bola == null) {
                return;
            }
            Vector3d d = new Vector3d(b).sub(a);
            double l = d.length();
            if (l < 1) {
                return;
            }
            d.mul(1 / l);
            Vector3d menos = new Vector3d(d).negate(), m = new Vector3d(d).mul(l * f).add(a);
            rueda = (float) Nave.angulo(rueda + 0.55 + 0.3 * ThreadLocalRandom.current().nextDouble());
            Entidades.colocar(st, focoAzul, new Vector3d(a), giro(d, rueda * 0.5f));
            Entidades.colocar(st, focoRojo, new Vector3d(b), giro(menos, rueda * 0.5f));
            Entidades.colocar(st, bola, new Vector3d(m), giro(d, -rueda));
            Entidades.colocar(st, ruido, new Vector3d(a), 0f);
            poner(st, azul, a, d, l * f);
            poner(st, rojo, b, menos, l * (1 - f));
        }

        private void poner(Store<EntityStore> st, Entidades.Ent[] tramos, Vector3d a, Vector3d d, double l) {
            double primero = Math.min(LARGO / 2, l / 2), hueco = Math.max(0, l - LARGO) / (TRAMOS - 1);
            for (int i = 0; i < TRAMOS; i++) {
                Entidades.colocar(st, tramos[i], new Vector3d(d).mul(primero + hueco * i).add(a), giro(d, rueda + 2.1f * i));
            }
        }

        void quitar() {
            Entidades.quitar(focoAzul);
            Entidades.quitar(focoRojo);
            Entidades.quitar(bola);
            Entidades.quitar(ruido);
            focoAzul = focoRojo = bola = ruido = null;
            Haz.soltar(azul);
            Haz.soltar(rojo);
        }
    }
}
