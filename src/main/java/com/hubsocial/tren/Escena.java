package com.hubsocial.tren;

import com.hypixel.hytale.server.core.asset.type.camera.CameraEffect;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Escena {
    static final String CINE = "HS_Tren_Cine_";
    static final String P_LLAMA = "Goblin_Launcher_Exhaust";
    static final double LLAMA_CADA = 0.35, ROCE_CADA = 0.09;

    private record Nota(double t, Consumer<Juego> que) {
    }

    private static final List<Nota> NOTAS = new ArrayList<>();
    private static double reloj, sigLlama, sigRoce;
    private static final String[] FONDO = {CINE + "Motor", CINE + "Aire", CINE + "Fuego",
        CINE + "T_Maquina", CINE + "T_Rodar", CINE + "T_Rapido", CINE + "T_Tunel"};
    private static final int TIERRA = 3;
    static final double VIENTO = 9, SIN_VIENTO = 7.5;
    private static boolean enTunel;
    private static final Entidades.Ent[] BUCLES = new Entidades.Ent[FONDO.length];

    private Escena() {
    }

    static void en(double s, Consumer<Juego> que) {
        NOTAS.add(new Nota(reloj + s, que));
    }

    static void suena(Juego j, String cual, float vol, float tono) {
        Aros.a2(j, CINE + cual, vol, tono);
    }

    static void suena3(Juego j, String cual, Vector3d donde, float vol, float tono) {
        Aros.a3(j, CINE + cual, donde, vol, tono);
    }

    static void temblar(Juego j, String cual) {
        try {
            CameraEffect cam = CameraEffect.getAssetMap().getAsset(cual);
            if (cam == null) {
                return;
            }
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                if (pr.getUuid() != null && !Antesala.dentro(pr.getUuid())) {
                    pr.getPacketHandler().writeNoCache(cam.createCameraShakePacket());
                }
            }
        } catch (Throwable sinTemblor) {
        }
    }

    static void paso(Juego j, float dt) {
        reloj += dt;
        if (!NOTAS.isEmpty()) {
            List<Nota> ya = new ArrayList<>();
            NOTAS.removeIf(n -> n.t() <= reloj && ya.add(n));
            for (Nota n : ya) {
                try {
                    n.que().accept(j);
                } catch (Throwable fallo) {
                    Registro.R.log(Level.WARNING, "[OffTheRails] Escena: fallo en una nota del guion", fallo);
                }
            }
        }
        Vector3d p = j.ultimaPos;
        boolean vuela = p != null && (Nave.modo(j) || Despegue.enVuelo(j.tren));
        if (!vuela) {
            callar(0, TIERRA);
            tierra(j, p);
            return;
        }
        callar(TIERRA, BUCLES.length);
        double prisa = Nave.prisa();
        Tren t = j.tren;
        bucle(j, 0, p, true);
        bucle(j, 1, p, t.velocidad > 3);
        bucle(j, 2, p, prisa > (BUCLES[2] == null ? 0.5 : 0.3));
        Fases.Fase f = Fases.actual();
        sigLlama -= dt * (1 + 1.5 * prisa);
        if (sigLlama <= 0) {
            sigLlama = LLAMA_CADA;
            float e = (float) (1.1 + 0.9 * prisa);
            for (int l = -1; l <= 1; l += 2) {
                llama(j, Vagones.enTren(t, p, f.x0 - 0.5, 0.2, l * 2.4), e);
            }
        }
        sigRoce -= dt * (1 + 2 * prisa);
        if (sigRoce <= 0) {
            sigRoce = ROCE_CADA;
            ThreadLocalRandom r = ThreadLocalRandom.current();
            double a = r.nextDouble() * 2 * Math.PI, d = 8 + r.nextDouble() * 9;
            Efectos.fx(j.mundo, Aros.P_ESTRELLA, new Vector3d(p.x + f.x1 + 12 + r.nextDouble() * 45, p.y + 2 + Math.sin(a) * d * 0.8,
                    p.z + Math.cos(a) * d), (float) (0.6 + 0.6 * prisa));
        }
    }

    static void llama(Juego j, Vector3d donde, float escala) {
        try {
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(P_LLAMA, donde, (float) (Math.PI / 2), 0f, 0f, escala,
                    0f, j.mundo.getEntityStore().getStore());
        } catch (Throwable sinLlama) {
        }
    }

    private static void bucle(Juego j, int i, Vector3d p, boolean suena) {
        Entidades.Ent e = BUCLES[i];
        if (!suena) {
            if (e != null) {
                Entidades.quitar(e);
                BUCLES[i] = null;
            }
            return;
        }
        com.hypixel.hytale.component.Store<com.hypixel.hytale.server.core.universe.world.storage.EntityStore> st = j.mundo.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        Vector3d q = new Vector3d(p).add(-8, 9, 0);
        if (e != null && e.viva() && e.ref.getStore() == st) {
            Entidades.colocar(st, e, q, 0f);
            return;
        }
        Entidades.quitar(e);
        BUCLES[i] = Entidades.sonido(st, q, FONDO[i]);
    }

    private static void tierra(Juego j, Vector3d p) {
        if (p == null || Nave.enEspacio) {
            callar(TIERRA, BUCLES.length);
            return;
        }
        Tren t = j.tren;
        double v = t.frenoCarga ? 0 : t.velocidad;
        boolean aire = t.salto.enAire(), tunel = Tramos.tunelDe((int) Math.floor(p.x)) >= 0;
        bucle(j, TIERRA, p, true);
        bucle(j, TIERRA + 1, p, v > 1 && !aire);
        bucle(j, TIERRA + 2, p, aire || v > (BUCLES[TIERRA + 2] == null ? VIENTO : SIN_VIENTO));
        bucle(j, TIERRA + 3, p, tunel);
        if (tunel != enTunel) {
            enTunel = tunel;
            if (v > 1) {
                Efectos.sonarTren(t, j.mundo, CINE + "T_Boca", 1f, tunel ? 0.9f : 1.1f);
            }
        }
    }

    private static void callar(int desde, int hasta) {
        for (int i = desde; i < hasta; i++) {
            if (BUCLES[i] != null) {
                Entidades.quitar(BUCLES[i]);
                BUCLES[i] = null;
            }
        }
    }

    static void olvidar() {
        NOTAS.clear();
        callar(0, BUCLES.length);
        enTunel = false;
        Mezcla.olvidar();
    }
}
