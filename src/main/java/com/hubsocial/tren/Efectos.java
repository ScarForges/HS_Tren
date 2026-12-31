package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.ColorLight;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.modules.entity.component.DynamicLight;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.modules.time.WorldTimeResource;
import com.hypixel.hytale.server.core.universe.world.ParticleUtil;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Efectos {
    static final String HUMO = "HS_Tren_Humo", HUMO_NEGRO = "HS_Tren_Humo_Negro", HUMO_REPOSO = "HS_Tren_Humo_Reposo";
    static final String P_VAPOR = "HS_Tren_Vapor", P_SILBATO = "HS_Tren_Vapor_Silbato", P_CHISPAS = "HS_Tren_Chispas_Freno";
    static final String P_BARRIDO = "HS_Tren_Barrido", P_VOLADURA = "HS_Tren_Voladura", P_POLVAREDA = "HS_Tren_Polvareda";
    static final String P_NIEBLA = "HS_Tren_Niebla", P_CUEVA = "HS_Tren_Cueva_Destellos", P_BAJA = "HS_Tren_Baja", P_BOTIN = "HS_Tren_Botin";
    static final String VAPOR = "HS_Tren_SFX_Vapor", SILBATO = "HS_Tren_SFX_Silbato";
    static final String ARRANQUE = "HS_Tren_SFX_Arranque", FRENO = "HS_Tren_SFX_Freno";
    static final String VICTORIA = Escena.CINE + "Victoria", DERROTA = Escena.CINE + "Derrota";
    static final String CLACK = "HS_Tren_SFX_Clack";
    static final double JUNTA = 12, BOGIE = 1.6;
    static final float FRENO_CADA = 4f;
    static final long ARRANQUE_CADA_MS = 8000;
    static final double CLACK_CADA = 26;
    static final float VAPOR_SON_CADA = 1.3f, VAPOR_VOL = 0.7f;
    static final long SILBATO_CADA_MS = 2500;
    static final double HUMO_NEGRO_BAJO = 25;
    static final double RUEDA_Y = -2.8, RUEDA_Z = 4.6;
    static final long SILBATO_MS = 900;
    private static final Map<String, Integer> IDX = new ConcurrentHashMap<>();
    private static final Map<World, Long> SILBANDO = new ConcurrentHashMap<>();
    private static final Map<World, Long> ARRANCADO = new ConcurrentHashMap<>();
    private static final Map<World, Long> PITADO = new ConcurrentHashMap<>();
    private static final Registro LOG = Registro.R;

    static final float CUPO_S = 18f, CUPO_MAX = 9f;
    static final float TEMBLOR_CADA = 3.5f, ARRANCAR_S = 1.6f;
    private float cupo = CUPO_MAX, arrancando, temblorCd, arrancaVapor;
    private float vapor, humo, chispas, chorro, cueva, faro, cortina, freno, vaporSon;
    private double clack, clack2 = -1;
    private int chug;
    private boolean lado, luzPuesta, luzOn, avisoLuz;
    private double vAntes;
    private boolean apagado;
    private int fallos;
    private static final int FALLOS_MAX = 200;
    boolean aTope;
    Via via;

    private static int indice(String nombre) {
        return IDX.computeIfAbsent(nombre, n -> {
            int i = SoundEvent.getAssetMap().getIndex(n);
            if (i < 0) {
                LOG.log(Level.WARNING, "[OffTheRails] Falta el sonido " + n);
            }
            return i;
        });
    }

    private static int red(Tren tren, Store<EntityStore> store) {
        Ref<EntityStore> r = tren.portador;
        if (r == null || !r.isValid()) {
            return -1;
        }
        NetworkId id = store.getComponent(r, NetworkId.getComponentType());
        return id == null ? -1 : id.getId();
    }

    private static void sonar(Tren tren, Store<EntityStore> store, String nombre) {
        sonar(tren, store, nombre, 1f, 1f);
    }

    private static float variar(float base, double amp) {
        return (float) (base + ThreadLocalRandom.current().nextDouble(-amp, amp));
    }

    private boolean gasta(float coste) {
        if (cupo >= coste) {
            cupo -= coste;
            return true;
        }
        return false;
    }

    private static void temblar(World mundo, Store<EntityStore> store, Vector3d centro, double radio, boolean fuerte) {
        try {
            com.hypixel.hytale.server.core.asset.type.camera.CameraEffect cam =
                    com.hypixel.hytale.server.core.asset.type.camera.CameraEffect.getAssetMap().getAsset(fuerte ? "Impact_Strong" : "Impact");
            if (cam == null) {
                return;
            }
            for (PlayerRef pr : mundo.getPlayerRefs()) {
                Ref<EntityStore> r = pr.getReference();
                TransformComponent t = r == null || !r.isValid() ? null : store.getComponent(r, TransformComponent.getComponentType());
                if (t != null && t.getPosition().distanceSquared(centro) <= radio * radio) {
                    pr.getPacketHandler().writeNoCache(cam.createCameraShakePacket());
                }
            }
        } catch (Throwable sinTemblor) {
        }
    }

    static void sonarTren(Tren tren, World mundo, String nombre, float volumen, float tono) {
        try {
            sonar(tren, mundo.getEntityStore().getStore(), nombre, volumen, tono);
        } catch (Throwable fallo) {
        }
    }

    private static void sonar(Tren tren, Store<EntityStore> store, String nombre, float volumen, float tono) {
        int i = indice(nombre);
        int n = red(tren, store);
        if (i >= 0 && n >= 0) {
            SoundUtil.playSoundEventEntity(i, n, volumen, tono, store);
        }
    }

    private static void en(Store<EntityStore> store, String nombre, Vector3d q, float volumen, float tono) {
        int i = indice(nombre);
        if (i >= 0) {
            SoundUtil.playSoundEvent3d(i, SoundCategory.SFX, q.x, q.y, q.z, volumen, tono, store);
        }
    }

    private void clacs(Tren tren, Store<EntityStore> store, Vector3d p, Fases.Fase f, double v, float vol, float tono) {
        int n = Math.max(1, (int) Math.round((f.x1 - f.x0) / CLACK_CADA));
        for (int i = 0; i < n; i++) {
            double x = f.x0 + (f.x1 - f.x0) * (i + 0.5) / n;
            Vector3d q = Vagones.enTren(tren, p, x + v * 0.05, RUEDA_Y, 0);
            boolean tunel = Tramos.tunelDe((int) Math.floor(q.x)) >= 0;
            en(store, Escena.CINE + (tunel ? "T_Clack_Tunel" : via != null && via.sobrePuente(q.x) ? "T_Clack_Puente" : "T_Clack"), q, vol,
                    tono * (1 + 0.03f * (i % 3 - 1)));
        }
    }

    static void arranque(Tren tren, World mundo) {
        try {
            long ahora = System.currentTimeMillis();
            Long antes = ARRANCADO.get(mundo);
            if (antes != null && ahora - antes < ARRANQUE_CADA_MS) {
                return;
            }
            ARRANCADO.entrySet().removeIf(e -> ahora - e.getValue() > 60_000);
            ARRANCADO.put(mundo, ahora);
            sonar(tren, mundo.getEntityStore().getStore(), ARRANQUE, 1f, variar(1f, 0.04));
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] arranque", fallo);
        }
    }

    static void jingle(World mundo, String nombre) {
        try {
            if (indice(nombre) >= 0) {
                SoundUtil.playSoundEvent2dToWorld(mundo, nombre, SoundCategory.Music);
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] jingle " + nombre, fallo);
        }
    }

    static void sonido(Tren tren, World mundo, String nombre) {
        try {
            sonar(tren, mundo.getEntityStore().getStore(), nombre);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] sonido " + nombre, fallo);
        }
    }

    static void silbato(Tren tren, World mundo) {
        try {
            long ahora = System.currentTimeMillis();
            Long antes = PITADO.get(mundo);
            if (antes != null && ahora - antes < SILBATO_CADA_MS) {
                return;
            }
            PITADO.entrySet().removeIf(e -> ahora - e.getValue() > 60_000);
            SILBANDO.entrySet().removeIf(e -> ahora - e.getValue() > 60_000);
            PITADO.put(mundo, ahora);
            sonar(tren, mundo.getEntityStore().getStore(), SILBATO, 1f, variar(1f, 0.035));
            SILBANDO.put(mundo, ahora + SILBATO_MS);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] silbato", fallo);
        }
    }

    static void turbo(Tren tren, World mundo) {
        try {
            if (!Nave.enEspacio) {
                silbato(tren, mundo);
                arranque(tren, mundo);
            }
            Vector3d p = tren.posicion();
            if (p == null) {
                return;
            }
            Fases.Fase f = Fases.actual();
            double[] ch = f.chimenea;
            double cz = Diseno.ZC + 0.5 - Diseno.PIVOTE_Z;
            fx(mundo, P_SILBATO, Vagones.enTren(tren, p, ch[0] + 0.5, Enlace.chimeneaMas + ch[1] + 0.6, cz), 1.6f);
            for (int i = 0; i < 3; i++) {
                double x = f.x0 + 1 + i * Math.max(1, (f.x1 - f.x0 - 2) / 2.0);
                fx(mundo, P_VAPOR, Vagones.enTren(tren, p, x, RUEDA_Y + 0.6, RUEDA_Z), 1.5f);
                fx(mundo, P_VAPOR, Vagones.enTren(tren, p, x, RUEDA_Y + 0.6, -RUEDA_Z), 1.5f);
            }
            fx(mundo, P_POLVAREDA, Vagones.enTren(tren, p, f.x0 - 2, RUEDA_Y + 0.4, 0), 1.4f);
            for (int i = 0; i < 2; i++) {
                double x = f.x0 + 1 + i * Math.max(1, f.x1 - f.x0 - 2);
                fx(mundo, P_CHISPAS, Vagones.enTren(tren, p, x, RUEDA_Y + 0.4, RUEDA_Z), 1.2f);
                fx(mundo, P_CHISPAS, Vagones.enTren(tren, p, x, RUEDA_Y + 0.4, -RUEDA_Z), 1.2f);
            }
            fx(mundo, P_VAPOR, Vagones.enTren(tren, p, ch[0] + 0.5, Enlace.chimeneaMas + ch[1] + 1.4, cz), 2.0f);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] turbo", fallo);
        }
    }

    static void turboListo(Tren tren, World mundo) {
        try {
            Vector3d p = tren.posicion();
            if (p == null) {
                return;
            }
            double[] ch = Fases.actual().chimenea;
            Vector3d boca = Vagones.enTren(tren, p, ch[0] + 0.5, Enlace.chimeneaMas + ch[1] + 0.6, Diseno.ZC + 0.5 - Diseno.PIVOTE_Z);
            fx(mundo, P_SILBATO, boca, 1.3f);
            fx(mundo, P_CHISPAS, boca, 1.0f);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] turboListo", fallo);
        }
    }

    static void sonido2d(World mundo, String nombre) {
        try {
            if (indice(nombre) >= 0) {
                SoundUtil.playSoundEvent2dToWorld(mundo, nombre, SoundCategory.SFX);
            }
        } catch (Throwable fallo) {
        }
    }

    static void fx(World mundo, String id, Vector3d donde) {
        fx(mundo, id, donde, 1f);
    }

    static float dura(String id) {
        return switch (id) {
            case "Gobliterator_State_Charging" -> 0.8f;
            case "Gobliterator_State_Breakdown", "Block_Treasure_Sparks", "Block_Gem_Sparks" -> 1f;
            case "Dungeon_Goblin_Water_Spout_Splash" -> 1.5f;
            default -> 0f;
        };
    }

    static void fx(World mundo, String id, Vector3d donde, float escala) {
        if (mundo == null || donde == null) {
            return;
        }
        try {
            Store<EntityStore> store = mundo.getEntityStore().getStore();
            ParticleUtil.spawnParticleEffect(id, donde, 0f, 0f, 0f, escala, dura(id), store);
        } catch (Throwable fallo) {
            if (IDX.putIfAbsent("fx:" + id, -1) == null) {
                LOG.log(Level.WARNING, "[OffTheRails] particula " + id, fallo);
            }
        }
    }

    static void voladura(World mundo, Vector3d boca, int cz) {
        try {
            Store<EntityStore> store = mundo.getEntityStore().getStore();
            for (int i = 0; i < 5; i++) {
                Vector3d q = new Vector3d(boca.x + (i % 2), boca.y + (i % 3) * 1.5, cz + 0.5 + (i - 2) * 2.5);
                ParticleUtil.spawnParticleEffect(i % 2 == 0 ? "Explosion_Medium" : "Explosion_Small", q, 0f, 0f, 0f, 2f, 0f, store);
            }
            ParticleUtil.spawnParticleEffect("Explosion_Big", new Vector3d(boca.x - 1, boca.y + 1, cz + 0.5), store);
            for (int i = -1; i <= 1; i++) {
                fx(mundo, P_VOLADURA, new Vector3d(boca.x - 0.5, boca.y - 1 + (i == 0 ? 2.5 : 0), cz + 0.5 + i * 3.5), 1.6f);
            }
            en(store, Escena.CINE + "T_Voladura", boca, 1f, 1f);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] voladura", fallo);
        }
    }

    static void algoSeAcerca(World mundo, Vector3d p, double velocidad) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double x0 = Juego.frente(p) + 14 + velocidad * 2;
        for (int i = 0; i < 4; i++) {
            double x = x0 + i * 13 + r.nextDouble(-3, 3);
            int lado = i % 2 == 0 ? 1 : -1;
            double z = p.z + lado * (9 + r.nextDouble() * 9);
            fx(mundo, P_NIEBLA, new Vector3d(x, p.y - 2.4, z), 1.5f);
            if (i < 2) {
                fx(mundo, P_POLVAREDA, new Vector3d(x + 6, p.y - 2.2, p.z - lado * (12 + r.nextDouble() * 6)), 1.2f);
            }
        }
    }

    static void botin(Tren tren, World mundo) {
        Vector3d p = tren.posicion();
        if (p == null) {
            return;
        }
        Fases.Fase f = Fases.actual();
        double v = tren.frenoCarga ? 0 : tren.velocidad;
        double medio = (f.x0 + f.x1) / 2.0, largo = (f.x1 - f.x0) / 2.0;
        for (int i = -1; i <= 1; i++) {
            if (i != 0 && largo < 8) {
                continue;
            }
            fx(mundo, P_BOTIN, new Vector3d(p.x + medio + i * largo * 0.6 + v * 0.4, p.y + 3.2, p.z), 1.3f);
        }
    }

    private static volatile java.lang.reflect.Field fNivel;
    private static volatile long buscarNivel;

    static double combustible() {
        java.lang.reflect.Field f = fNivel;
        if (f == null) {
            long ahora = System.currentTimeMillis();
            if (ahora < buscarNivel) {
                return 100;
            }
            buscarNivel = ahora + 15_000;
            try {
                Class<?> c = Class.forName("com.hubsocial.tren.gancho.Combustible", true, Efectos.class.getClassLoader());
                java.lang.reflect.Field n = c.getDeclaredField("nivel");
                n.setAccessible(true);
                fNivel = f = n;
            } catch (Throwable sinGancho) {
                return 100;
            }
            if (f == null) {
                return 100;
            }
        }
        try {
            return f.getDouble(null);
        } catch (Throwable raro) {
            return 100;
        }
    }

    void paso(Tren tren, World mundo, float dt) {
        if (apagado) {
            return;
        }
        try {
            Vector3d p = tren.posicion();
            if (p == null) {
                return;
            }
            Store<EntityStore> store = mundo.getEntityStore().getStore();
            ThreadLocalRandom r = ThreadLocalRandom.current();
            Fases.Fase f = Fases.actual();
            double v = tren.frenoCarga ? 0 : tren.velocidad;
            vapor -= dt;
            humo -= dt;
            chispas -= dt;
            chorro -= dt;
            cueva -= dt;
            faro -= dt;
            cortina -= dt;
            freno -= dt;
            vaporSon -= dt;
            arrancando -= dt;
            arrancaVapor -= dt;
            temblorCd -= dt;
            cupo = Math.min(CUPO_MAX, cupo + Math.min(dt, 0.5f) * CUPO_S);
            if (vAntes <= 0.3 && v > 0.3) {
                arrancando = ARRANCAR_S;
                if (temblorCd <= 0) {
                    temblorCd = TEMBLOR_CADA;
                    temblar(mundo, store, p, 40, false);
                }
            }
            if (arrancando > 0 && arrancaVapor <= 0 && v > 0.1) {
                arrancaVapor = 0.22f;
                if (gasta(2f)) {
                    double xa = f.x1 - 3.5;
                    fx(mundo, P_VAPOR, Vagones.enTren(tren, p, xa, RUEDA_Y + 0.6, RUEDA_Z), 1.4f);
                    fx(mundo, P_VAPOR, Vagones.enTren(tren, p, xa, RUEDA_Y + 0.6, -RUEDA_Z), 1.4f);
                }
            }
            boolean nave = Nave.enEspacio;
            if (vAntes > 0.3 && v <= 0.3 && !nave && !tren.frenoCarga) {
                sonar(tren, store, Escena.CINE + "T_Para", 1f, variar(1f, 0.04));
            }
            if (v > 1 && !tren.salto.enAire() && tren.flota == 0 && !Serpiente.partida()) {
                clack -= v * dt;
                if (clack <= 0) {
                    clack += JUNTA;
                    clacs(tren, store, p, f, v, (float) Math.min(1, 0.5 + v / 24), (float) (0.94 + r.nextDouble() * 0.1));
                    clack2 = BOGIE;
                }
                if (clack2 > 0) {
                    clack2 -= v * dt;
                    if (clack2 <= 0) {
                        clacs(tren, store, p, f, v, (float) Math.min(0.8, 0.4 + v / 28), (float) (0.98 + r.nextDouble() * 0.1));
                    }
                }
            }
            if (v > 0.1 && vapor <= 0) {
                vapor = (float) Math.max(0.35, Math.min(1.4, 3.2 / v));
                if (aTope) {
                    vapor *= 0.6f;
                }
                if (vaporSon <= 0 && !nave) {
                    vaporSon = VAPOR_SON_CADA;
                    sonar(tren, store, VAPOR, variar(VAPOR_VOL, 0.08), variar(1f, 0.06));
                }
                lado = !lado;
                double xr = f.x1 - 3.5 + v * 0.15;
                cupo -= 1f;
                fx(mundo, P_VAPOR, Vagones.enTren(tren, p, xr, RUEDA_Y + 0.6, lado ? RUEDA_Z : -RUEDA_Z),
                        (float) Math.max(0.8, Math.min(1.25, 0.8 + v / 30)));
                if ((aTope || f.n >= 2) && gasta(1f)) {
                    fx(mundo, P_VAPOR, Vagones.enTren(tren, p, xr - 5, RUEDA_Y + 0.6, lado ? -RUEDA_Z : RUEDA_Z));
                }
            }
            if (humo <= 0) {
                double[] ch = f.chimenea;
                Vector3d chimenea = Vagones.enTren(tren, p, ch[0] + 0.5, Enlace.chimeneaMas + ch[1], Diseno.ZC + 0.5 - Diseno.PIVOTE_Z);
                if (v > 0.1) {
                    double periodo = Math.max(0.3, Math.min(0.9, 2.4 / v));
                    chug++;
                    humo = (float) (periodo * (chug % 2 == 0 ? 0.55 : 1.45));
                    double nivel = combustible();
                    boolean negro = nivel < HUMO_NEGRO_BAJO || (nivel < HUMO_NEGRO_BAJO * 2 && chug % 2 == 0);
                    double pres = Math.max(0.6, Math.min(1.0, nivel / 60.0));
                    float esc = (float) (Math.max(0.8, Math.min(1.3, 0.8 + v / 24)) * (chug % 2 == 0 ? 1.12 : 0.9) * (0.85 + 0.15 * pres));
                    cupo -= 1f;
                    fx(mundo, negro ? HUMO_NEGRO : HUMO, chimenea, esc);
                    if (chug % 2 == 0 && !nave) {
                        float vol = aTope ? 1f : (float) Math.max(0.55, Math.min(1.0, 0.55 + v / 16));
                        float tono = (float) Math.max(0.92, Math.min(1.08, 0.92 + v * 0.012));
                        en(store, Escena.CINE + (Tramos.tunelDe((int) Math.floor(chimenea.x)) >= 0 ? "T_Chug_Tunel" : "T_Chug"),
                                new Vector3d(chimenea).add(v * 0.15, 0, 0), Math.min(1f, variar(vol, 0.05)), variar(tono, 0.025));
                    }
                    if (aTope) {
                        humo = Math.min(humo, 0.25f);
                        if (gasta(1f)) {
                            fx(mundo, HUMO, new Vector3d(chimenea).add(-1.5, 0.8, 0));
                        }
                    }
                } else {
                    humo = 1.6f;
                    fx(mundo, HUMO_REPOSO, chimenea);
                }
            }
            Long pita = SILBANDO.get(mundo);
            if (pita != null) {
                if (System.currentTimeMillis() > pita) {
                    SILBANDO.remove(mundo, pita);
                } else if (chorro <= 0) {
                    chorro = 0.1f;
                    double[] ch = f.chimenea;
                    fx(mundo, P_SILBATO, Vagones.enTren(tren, p, ch[0] - 1.5 + v * 0.1, Enlace.chimeneaMas + ch[1] - 0.4, 0.8));
                }
            }
            double acel = dt > 0 ? (v - vAntes) / dt : 0;
            vAntes = v;
            if (acel < -0.5 && v > 0.4 && chispas <= 0 && !tren.frenoCarga && !tren.mando.bajandoTurbo) {
                chispas = 0.14f;
                double x = f.x0 + 1 + r.nextDouble() * Math.max(1, f.x1 - f.x0 - 2);
                if (gasta(1f)) {
                    fx(mundo, P_CHISPAS, Vagones.enTren(tren, p, x, RUEDA_Y, r.nextBoolean() ? RUEDA_Z : -RUEDA_Z));
                }
                if (freno <= 0) {
                    freno = FRENO_CADA;
                    if (!nave) {
                        sonar(tren, store, FRENO, 1f, variar(1f, 0.05));
                    }
                }
            }
            double bd = tren.barreDelante, bt = tren.barreDetras;
            if (!Double.isNaN(bd) || !Double.isNaN(bt)) {
                tren.barreDelante = Double.NaN;
                tren.barreDetras = Double.NaN;
                if (cortina <= 0) {
                    cortina = 0.07f;
                    for (double rx : new double[]{bd, bt}) {
                        if (Double.isNaN(rx)) {
                            continue;
                        }
                        for (int i = -1; i <= 1; i++) {
                            fx(mundo, P_BARRIDO, new Vector3d(p.x + rx + 0.5, p.y + r.nextDouble() * 3.5, p.z + i * 3.2 + r.nextDouble(-0.8, 0.8)));
                        }
                    }
                }
            }
            int px = (int) Math.floor(p.x);
            int k = Tramos.tunelDe(px + f.x1);
            if (k >= 0 && cueva <= 0) {
                cueva = 0.3f;
                double x = p.x + r.nextDouble(-12, f.x1 + 30);
                int d = Tramos.bocaSalida(k) - (int) Math.floor(x);
                if ((d >= 112 && d < 168) || (d >= 52 && d < 93)) {
                    double z = p.z + (r.nextBoolean() ? 1 : -1) * r.nextDouble(6.5, 10.5);
                    fx(mundo, P_CUEVA, new Vector3d(x, p.y - 3.4 + r.nextDouble() * 1.5, z), 1.6f);
                }
            }
            if (faro <= 0) {
                faro = 0.5f;
                boolean oscuro = k >= 0 || Tramos.tunelDe(px + f.x0) >= 0;
                if (!oscuro) {
                    WorldTimeResource hora = store.getResource(WorldTimeResource.getResourceType());
                    oscuro = hora != null && hora.getSunlightFactor() < 0.35;
                }
                luz(tren, store, oscuro);
            }
        } catch (Throwable fallo) {
            if (fallos++ == 0) {
                LOG.log(Level.WARNING, "[OffTheRails] efectos del tren: fallo (se reintenta)", fallo);
            }
            if (fallos >= FALLOS_MAX) {
                apagado = true;
                LOG.log(Level.WARNING, "[OffTheRails] efectos del tren desactivados tras " + fallos + " fallos", fallo);
            }
        }
    }

    private void luz(Tren tren, Store<EntityStore> store, boolean on) {
        if ((luzPuesta && on == luzOn) || (!luzPuesta && !on) || store.isProcessing() || !tren.portador.isValid()) {
            return;
        }
        try {
            ColorLight c = on ? new ColorLight((byte) 12, (byte) 15, (byte) 12, (byte) 8) : new ColorLight((byte) 0, (byte) 0, (byte) 0, (byte) 0);
            DynamicLight dl = store.getComponent(tren.portador, DynamicLight.getComponentType());
            if (dl == null) {
                store.addComponent(tren.portador, DynamicLight.getComponentType(), new DynamicLight(c));
            } else {
                dl.setColorLight(c);
            }
            luzPuesta = true;
            luzOn = on;
        } catch (Throwable fallo) {
            luzPuesta = true;
            luzOn = on;
            if (!avisoLuz) {
                avisoLuz = true;
                LOG.log(Level.WARNING, "[OffTheRails] el faro del tren no se pudo encender", fallo);
            }
        }
    }
}
