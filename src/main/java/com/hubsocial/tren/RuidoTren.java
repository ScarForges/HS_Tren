package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class RuidoTren {
    private static final String SFX = "HS_Tren_SFX_";
    private static final String[] BUCLE = {Escena.CINE + "T_Rodar_Vivo", Escena.CINE + "T_Puente", Escena.CINE + "T_Caldera", Escena.CINE + "T_Combate"};
    private static final int VIVO = 0, PUENTE = 1, CALDERA = 2, COMBATE = 3;
    private static final Entidades.Ent[] BUCLES = new Entidades.Ent[BUCLE.length];
    static final double CORRE = 7, YA_NO_CORRE = 6;
    static final double VAGON = 13, TIRON_S = 0.11;
    static final double AVISO_TUNEL_S = 1.8;
    static final double PUENTE_COLA_S = 1.2;
    private static double vAntes, cruje = 4, rechina = 40, puente;
    private static int tunelPitado = -1, estacion = Integer.MIN_VALUE;
    private static boolean aviso;

    private RuidoTren() {
    }

    static void paso(Juego j, float dt) {
        try {
            Vector3d p = j.ultimaPos;
            if (p == null || Nave.enEspacio || Nave.modo(j) || Despegue.enCurso(j.tren)) {
                callar();
                return;
            }
            Tren t = j.tren;
            Fases.Fase f = Fases.actual();
            double v = t.frenoCarga ? 0 : t.velocidad;
            boolean aire = t.salto.enAire(), pelea = j.asaltos.enEvento() || j.estado == Juego.Estado.JEFE;
            puente = j.via != null && j.via.sobrePuente(p.x) || Tramos.enAbismo(p.x) ? PUENTE_COLA_S : puente - dt;
            Vector3d medio = new Vector3d(p).add(-8, 9, 0);
            bucle(j, VIVO, medio, !aire && v > (BUCLES[VIVO] == null ? CORRE : YA_NO_CORRE));
            bucle(j, PUENTE, medio, puente > 0 && v > 1 && !aire && Tramos.tunelDe((int) Math.floor(p.x)) < 0);
            bucle(j, CALDERA, hogar(j, p, f), Efectos.combustible() > 0);
            bucle(j, COMBATE, medio, pelea);
            if (vAntes <= 0.3 && v > 0.3) {
                tiron(j, f, 1f);
            } else if (vAntes > 0.3 && v <= 0.3) {
                tiron(j, f, 0.7f);
            }
            vAntes = v;
            sueltos(j, t, p, f, v, pelea, dt);
            silbatos(j, p, f, v);
        } catch (Throwable fallo) {
            if (!aviso) {
                aviso = true;
                Registro.R.log(Level.WARNING, "[OffTheRails] RuidoTren: fallo (sigue sin el)", fallo);
            }
        }
    }

    private static void sueltos(Juego j, Tren t, Vector3d p, Fases.Fase f, double v, boolean pelea, float dt) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double prisa = v < 1 ? 0.4 : Math.min(1.5, 0.7 + v / 15);
        cruje -= dt * (pelea ? 0.4 : 1) * prisa;
        if (cruje <= 0) {
            cruje = r.nextDouble(3.5, 8.5);
            Aros.a3(j, SFX + "Cruje", Vagones.enTren(t, p, r.nextDouble(f.x0 + 1, f.x1), 1, r.nextDouble(-2.5, 2.5)),
                    (float) r.nextDouble(0.55, 1), (float) r.nextDouble(0.9, 1.1));
        }
        if (v > 4 && !pelea) {
            rechina -= dt;
            if (rechina <= 0) {
                rechina = r.nextDouble(35, 75);
                Aros.a3(j, SFX + "Rechina", Vagones.enTren(t, p, r.nextDouble(f.x0 + 1, f.x1), Efectos.RUEDA_Y, r.nextBoolean() ? 3 : -3),
                        (float) r.nextDouble(0.6, 1), (float) r.nextDouble(0.9, 1.08));
            }
        }
    }

    private static void silbatos(Juego j, Vector3d p, Fases.Fase f, double v) {
        if (v <= 1) {
            return;
        }
        double morro = p.x + f.x1;
        int k = Tramos.tunelDe((int) Math.floor(morro + v * AVISO_TUNEL_S));
        if (k >= 0 && k != tunelPitado && j.abierto && Tramos.tunelDe((int) Math.floor(morro)) < 0) {
            tunelPitado = k;
            pita(j, p, f, "Silbato_Tunel");
        }
        int e = Via.estacionDe((int) Math.floor(p.x + f.x0));
        if (e == Integer.MIN_VALUE && estacion != Integer.MIN_VALUE) {
            pita(j, p, f, "Silbato_Corto");
        }
        estacion = e;
    }

    private static void pita(Juego j, Vector3d p, Fases.Fase f, String cual) {
        Vector3d boca = Vagones.enTren(j.tren, p, f.chimenea[0] - 1.5, Enlace.chimeneaMas + f.chimenea[1] - 0.4, 0.8);
        Efectos.sonarTren(j.tren, j.mundo, SFX + cual, 1f, 1f);
        Efectos.fx(j.mundo, Efectos.P_SILBATO, boca, 1.2f);
    }

    private static void tiron(Juego j, Fases.Fase f, float vol) {
        int n = Math.max(1, Math.min(6, (int) ((f.x1 - f.x0) / VAGON)));
        for (int i = 0; i < n; i++) {
            double dx = f.x1 - (i + 0.8) * (f.x1 - f.x0) / n;
            float k = vol * (1 - 0.08f * i), tono = 1.04f - 0.03f * i;
            Escena.en(i * TIRON_S, q -> {
                if (q.ultimaPos != null) {
                    Aros.a3(q, SFX + "Enganche", Vagones.enTren(q.tren, q.ultimaPos, dx, Efectos.RUEDA_Y + 1, 0), k, tono);
                }
            });
        }
    }

    private static Vector3d hogar(Juego j, Vector3d p, Fases.Fase f) {
        return j.calderaRel != null ? new Vector3d(p).add(j.calderaRel) : Vagones.enTren(j.tren, p, f.chimenea[0] + 0.5, 1, 0);
    }

    private static void bucle(Juego j, int i, Vector3d q, boolean suena) {
        Entidades.Ent e = BUCLES[i];
        if (!suena) {
            if (e != null) {
                Entidades.quitar(e);
                BUCLES[i] = null;
            }
            return;
        }
        Store<EntityStore> st = j.mundo.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        if (e != null && e.viva() && e.ref.getStore() == st) {
            Entidades.colocar(st, e, q, 0f);
            return;
        }
        Entidades.quitar(e);
        BUCLES[i] = Entidades.sonido(st, q, BUCLE[i]);
    }

    private static void callar() {
        for (int i = 0; i < BUCLES.length; i++) {
            if (BUCLES[i] != null) {
                Entidades.quitar(BUCLES[i]);
                BUCLES[i] = null;
            }
        }
    }

    static void olvidar() {
        callar();
        vAntes = 0;
        puente = 0;
        cruje = 4;
        rechina = 40;
        tunelPitado = -1;
        estacion = Integer.MIN_VALUE;
    }
}
