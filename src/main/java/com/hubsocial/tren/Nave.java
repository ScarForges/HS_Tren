package com.hubsocial.tren;

import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.Direction;
import com.hypixel.hytale.protocol.FlyMode;
import com.hypixel.hytale.protocol.ModelTransform;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.MouseButtonEvent;
import com.hypixel.hytale.protocol.MouseButtonState;
import com.hypixel.hytale.protocol.MouseButtonType;
import com.hypixel.hytale.protocol.MovementSettings;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.protocol.Packet;
import com.hypixel.hytale.protocol.Position;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.protocol.packets.camera.SetServerCamera;
import com.hypixel.hytale.protocol.packets.interaction.CancelInteractionChain;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChain;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChains;
import com.hypixel.hytale.protocol.packets.player.ClientMovement;
import com.hypixel.hytale.protocol.packets.player.ClientTeleport;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.cosmetics.CosmeticsModule;
import com.hypixel.hytale.server.core.entity.entities.player.movement.MovementManager;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.event.events.player.PlayerMouseButtonEvent;
import com.hypixel.hytale.server.core.io.adapter.PacketAdapters;
import com.hypixel.hytale.server.core.io.adapter.PacketFilter;
import com.hypixel.hytale.server.core.io.adapter.PlayerPacketWatcher;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.player.PlayerSkinComponent;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.modules.entity.teleport.TeleportAckTracker;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.ParticleUtil;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.PositionUtil;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Nave {
    private static final Registro LOG = Registro.R;
    static final double Z_MAX = 28, Y_MIN = -16, Y_MAX = 26, JEFE_Z = 18, JEFE_Y_MIN = -10, JEFE_Y_MAX = 17;
    static final double VZ_MAX = 13, VY_MAX = 10, VUELTA_K = 1.6, TAU_PEDIR = 0.12, TAU_SOLTAR = 0.30;
    static final double MUERTA = 0.12, GANANCIA = 2.2;
    static final float CAM_FOV = 78f;
    static final double CAM_FOCO_X = 6, CAM_FOCO_Y = 18, CAM_ATRAS = 25, CAM_PITCH = -0.24;
    static final double YAW_ADELANTE = -Math.PI / 2;
    static final double PITCH_MIN = -0.25, PITCH_MAX = 0.12;
    static final double FIJAR_ALCANCE = 110, MARCA_CADA = 0.2;
    static final double FIJAR_CONO = 0.14, FIJAR_CONO_JEFE = 0.18, SIN_BLANCO = 150;
    static final double FIJAR_CONO_JEFE_MIRADA = 0.30;
    static final double SITIO_MUERTA = 2, SITIO_K = 3, SITIO_CERCA = 4.5, SITIO_VUELVE = 0.33, SITIO_DORADO = 0.10;
    static final double LATIGO = 0.35, LATIGO_S = 0.25, LATIGO_CADA = 1.5, LATIGO_CAMARA_S = 0.4;
    static final double SOLO_BOOST = 0.12, SOLO_BOOST_S = 1.5;
    static final double CRITICO = 0.10;
    static final double PELOS_BOOST = 2, PELOS_CADA = 0.8;
    static final int PELOS_BALAS = 3;
    static final String P_FIJADO = "HS_Tren_Fijado";
    static final float MULT_CUERPO = 0.005f;
    static final double AGACHADO_SALIR_S = 1.0, AGACHADO_VOLVER_S = 0.7;
    static final double RECARGA = 0.2, ALCANCE = 90, RADIO_GOBLIN = 1.7, DANO_GOBLIN = 45;
    static final int BALAS = NaveHud.BALAS;
    static final double ESPERA_RECARGA = 0.6, BALA_CADA = 0.07, PRIMERA_BALA = 0.15, HUD_CADA = 0.05, CUERPO_CADA = 1.0;
    static final double BARRA_VEL = 15, BARRA_AGUANTA = 0.5, BARRA_RESTO_VEL = 8;
    static final String S_SIN_BALAS = "SFX_Hand_Crossbow_T2_Reload_Start_Local", S_LLENO = "SFX_Hand_Crossbow_T2_Load_Local";
    static final String MODELO_INVISIBLE = "HS_Tren_Piloto";
    static final double RAFAGA_MAX_S = 8;
    static final double ANCLA_MAX = 1.6, FUERA_MAX_S = 1.2, ANCLA_ENTRE_S = 1.5;
    static final double SIN_CLIC_S = 3, SIN_CLIC_OTRA_S = 6, CLIC_GUARDA = 0.25;
    static final String S_CANON = Escena.CINE + "Canon", S_ACIERTO = Escena.CINE + "Acierto";

    static final double EMPUJE_Z = 30, EMPUJE_Y = 26, ROCE = 2.6, MURO_K = 40, MURO_C = 6, MURO_TOPE = 70, BORDE = 2.5;
    static final double QUIEBRO_V = 24, QUIEBRO_S = 0.6, QUIEBRO_ENFRIA = 1.0;
    static final double TONEL_S = 0.8, TONEL_RETRASO = 0.09;
    private static double tonelT = -1;
    private static int tonelSg;
    static final long DOBLE_MIN_NS = 40_000_000L, DOBLE_NS = 320_000_000L;
    static final double ALABEO_V = 0.03, ALABEO_A = 0.003, ALABEO_MAX = 0.5, ALABEO_TAU = 0.12, GUINADA_MAX = Inclina.MAX_GUINADA,
            CABECEO_MAX = Inclina.MAX_CABECEO;
    static final double MORRO_PIDE = 0.65;
    static volatile boolean fisica = true;
    static volatile int quiebros, quiebrosEspacio;
    static final float VUELO_H = 11f, VUELO_V = 8.5f;
    static final float VUELO_QUIETO = 1.5f;
    static volatile int vista = Timon.ORBITA;
    static final double OJOS_Y = 1.6 + 0.6;
    static final double VIA_QUIETA_S = 4, VIA_TECLAS_S = 6, VIA_CAUTIVO_S = 1;
    static final double TECLA_V = 1, TECLA_S = 0.2, TECLAS_FUERA_S = 6;
    static final long TECLA_TRAS_MS = 250;
    static final double CLIC_S = 0.5;
    static final long CLIC_NS = 90_000_000L;
    private static final Set<InteractionType> QUITAR = EnumSet.of(InteractionType.Use, InteractionType.Primary, InteractionType.Secondary,
            InteractionType.Ability1, InteractionType.Ability2, InteractionType.Ability3, InteractionType.Ability4);
    static final double ANCLA_Y = 21;
    static final double SEG_VZ = 13.5, SEG_VY = 10.5, SEG_ACEL = 75, SEG_FRENO = 95;
    static final double CORREA_Z = 11, CORREA_Y = 9, CORREA_ANTES = 0.35;
    static final double HOP_DETRAS = 12, HOP_DELANTE = 34, HOP_ADELANTO = 16;
    static final double ABAJO_SALIR_S = 2.6;
    static final double TAP_ON = 0.55, TAP_OFF = 0.3, TAP_S = 0.5;
    static final short SIN_ROTACION = (short) (8 | 16 | 32 | 64 | 128 | 256);
    static final double RUMBO_GANA = 1.5, RUMBO_GANA_Y = 1.9, RUMBO_AVANCE = 13, RUMBO_TAU = 0.07, RUMBO_QUIETO = 0.025,
            RUMBO_QUIETO_Y = 0.045;
    static final double TECLA_VZ = 15, TECLA_VY = 11, TECLA_TAU = 0.06, TECLA_MUERTA = 0.15, GAS_MAS = 0.3, GAS_MENOS = 0.45;
    static final double NAVE_VZ = 22, NAVE_VY = 15;
    static final double NOTA_CADA = 3;
    static final int NOTAS_MAX = 200;
    static final double CRUCERO = 1.35, BOOST_MULT = 2.1, BOOST_S = 2.5, BOOST_TAU = 0.3, BOOST_ESTELA = 0.08, BOOST_RECARGA = 6, BOOST_ESQUIVA = 20,
            ESQUIVA_S = 0.6, BOOST_TOPES = 1.5, BOOST_INMUNE = 0.4;
    static volatile int boosts, esquivas;
    static volatile int hops, correas, vuelos;
    private static boolean avisoVuelo;
    private static double alabeoLat, alabeoTotal, guinadaPide, cabeceoPide, quiebroT = -1, quiebroEnfria;
    private static int quiebroSg, quiebroPedido;
    private static double rumboZ, rumboY, teclaZ, teclaY, gas, notaSig, boostHasta = -1, boostListo, boostK = 1, estelaSig, esquivaT = -1, esqZ, esqY;
    private static boolean boostAvisado = true, boostMarcha;
    private static int notas;

    static volatile boolean enEspacio;

    static volatile boolean activo = true;
    static volatile boolean invertir;
    static volatile double pilotado;
    static volatile int tomas, disparos, aciertos, intenciones, clics;
    static volatile boolean disparoSolo;
    private static final Map<InteractionType, Integer> TIPOS = new ConcurrentHashMap<>();
    private static final Map<UUID, Memoria> MEMORIA = new ConcurrentHashMap<>();
    private static final List<Toque> TOQUES = new ArrayList<>();

    private record Toque(double cuando, PlayerRef pr, float tono) {
    }

    private static final class Memoria {
        boolean cautiva, mirada, teclas;
    }

    private static final class Piloto {
        final PlayerRef pr;
        boolean camara, soltoAgachado, corria, rafaga, visto, saltaba, saludado;
        double agachado, recarga, rafagaHasta, anclaSig;
        double ax, ay, az;
        final Timon timon;
        int balas = BALAS;
        boolean recargando;
        double ultimoDisparo = -9, sigBala;
        final Vector3d vel = new Vector3d();
        double abajo, tapT = -9;
        double kz, ky, kx;
        volatile double[] red;
        int cuadra;
        volatile boolean quieto, quietoH;
        boolean lleva;
        final Memoria memo;
        boolean mandan;
        double ultTecla = -99, teclaS, quietaS, clavadaS, cautivoS;
        boolean huboClic;
        double sinClicS, guardado = -9;
        double camaraEn, latigoSig, frenteS;
        final java.util.ArrayDeque<double[]> lados = new java.util.ArrayDeque<>();
        final Set<Integer> quitadas = ConcurrentHashMap.newKeySet();
        final ConcurrentLinkedDeque<Integer> quitadasOrden = new ConcurrentLinkedDeque<>();
        volatile long ratonNs;
        long clicNs;
        int tapSg, tapPulso;
        Vector3d antes, destino;
        long destinoHasta, ultimoEnvio;

        Piloto(PlayerRef pr) {
            this.pr = pr;
            memo = MEMORIA.computeIfAbsent(pr.getUuid(), k -> new Memoria());
            timon = new Timon(pr, memo.cautiva);
        }
    }

    private static final class Entrada {
        volatile double x, z;
        int sgAntes, sgPulso;
        long pulsoNs;
        volatile int quiebro;
    }

    private static final Map<UUID, Piloto> PILOTOS = new ConcurrentHashMap<>();
    private static final Map<UUID, Entrada> ENTRADAS = new ConcurrentHashMap<>();
    private static final Map<UUID, double[]> A_PIE = new ConcurrentHashMap<>();
    private static final Map<String, Integer> SONIDOS = new ConcurrentHashMap<>();
    private static volatile PacketFilter filtro, filtroCamara;
    private static double reloj, enModo, enJefe, hudSig, cuerpoSig, hudVida = 1, hudResto = 1, hudMeta = 1, hudAguanta;
    private static final Map<UUID, Model> GUARDADOS = new ConcurrentHashMap<>();
    private static boolean avisoInvisible;
    private static int puestos;
    private static boolean aviso, avisoMirada, avisoSolo, jefeAntes;
    private static double camPitch = CAM_PITCH, pelosHasta, marcaSig;
    private static volatile Blanco fijado;
    private static Entidades.Ent ojo;
    static volatile int cadenas;

    private record Blanco(Vector3d donde, boolean jefe, GlobosGoblin.Globo globo, Ref<EntityStore> goblin, Tiros.Tiro tiro) {
    }

    private Nave() {
    }

    static void registrar() {
        try {
            filtro = PacketAdapters.registerInbound((PlayerPacketWatcher) Nave::paquete);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Nave: sin vigilante de movimiento (se pilotara con la mirada)", fallo);
        }
        try {
            filtroCamara = PacketAdapters.registerOutbound((PlayerPacketWatcher) (pr, p) -> {
                if (p instanceof SetServerCamera sc && pr != null && pr.getUuid() != null) {
                    Piloto piloto = PILOTOS.get(pr.getUuid());
                    if (piloto != null) {
                        piloto.timon.sale(sc);
                    }
                }
            });
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Nave: sin vigilante de camara", fallo);
        }
    }

    static void desregistrar() {
        PacketFilter f = filtro, c = filtroCamara;
        filtro = null;
        filtroCamara = null;
        try {
            if (f != null) {
                PacketAdapters.deregisterInbound(f);
            }
            if (c != null) {
                PacketAdapters.deregisterOutbound(c);
            }
        } catch (Throwable ignorado) {
        }
    }

    private static void paquete(PlayerRef pr, Packet p) {
        if (p instanceof SyncInteractionChains c) {
            Piloto piloto = c.updates == null || pr == null || pr.getUuid() == null ? null : PILOTOS.get(pr.getUuid());
            if (piloto != null) {
                interacciones(piloto, c);
            }
            return;
        }
        if (!(p instanceof ClientMovement cm) || pr == null || (cm.wishMovement == null && cm.lookOrientation == null
                && cm.velocity == null && cm.movementStates == null)) {
            return;
        }
        UUID u = pr.getUuid();
        Piloto piloto = u == null ? null : PILOTOS.get(u);
        if (piloto == null) {
            return;
        }
        Direction mira = cm.lookOrientation;
        if (mira != null) {
            piloto.timon.mirar(mira.yaw, mira.pitch, true);
        }
        if (cm.velocity != null) {
            piloto.red = new double[]{cm.velocity.x, cm.velocity.y, cm.velocity.z};
        }
        if (cm.movementStates != null) {
            piloto.quieto = cm.movementStates.idle;
            piloto.quietoH = cm.movementStates.horizontalIdle;
        }
        if (cm.wishMovement == null) {
            return;
        }
        Entrada e = ENTRADAS.computeIfAbsent(u, k -> new Entrada());
        Position w = cm.wishMovement;
        e.x = w.x;
        e.z = w.z;
        if (Math.abs(w.x) + Math.abs(w.z) > 1e-7) {
            intenciones++;
        }
        double ax = Math.abs(w.x);
        int sg = ax > 1e-7 && ax >= 0.5 * Math.abs(w.z) ? (w.x > 0 ? 1 : -1) : 0;
        if (sg != 0 && sg != e.sgAntes) {
            long ahora = System.nanoTime(), entre = ahora - e.pulsoNs;
            if (sg == e.sgPulso && entre >= DOBLE_MIN_NS && entre <= DOBLE_NS) {
                e.quiebro = sg;
                e.sgPulso = 0;
            } else {
                e.sgPulso = sg;
                e.pulsoNs = ahora;
            }
        }
        e.sgAntes = sg;
    }

    private static void interacciones(Piloto p, SyncInteractionChains c) {
        try {
            List<SyncInteractionChain> quedan = new ArrayList<>(c.updates.length), fuera = new ArrayList<>();
            boolean clic = false;
            for (SyncInteractionChain x : c.updates) {
                if (x != null && x.initial && x.interactionType != null) {
                    TIPOS.merge(x.interactionType, 1, Integer::sum);
                }
                boolean nueva = x != null && x.initial && x.forkedId == null && QUITAR.contains(x.interactionType);
                if (nueva) {
                    if (p.quitadas.add(x.chainId)) {
                        p.quitadasOrden.addLast(x.chainId);
                        while (p.quitadasOrden.size() > 64) {
                            Integer viejo = p.quitadasOrden.pollFirst();
                            if (viejo != null) {
                                p.quitadas.remove(viejo);
                            }
                        }
                    }
                    fuera.add(x);
                    clic |= x.interactionType != InteractionType.Use;
                } else if (x == null || !QUITAR.contains(x.interactionType) || !p.quitadas.contains(x.chainId)) {
                    quedan.add(x);
                }
            }
            if (quedan.size() < c.updates.length) {
                c.updates = quedan.toArray(new SyncInteractionChain[0]);
            }
            for (SyncInteractionChain x : fuera) {
                p.pr.getPacketHandler().writeNoCache(new CancelInteractionChain(x.chainId, x.forkedId));
            }
            long ahora = System.nanoTime();
            if (clic && ahora - p.ratonNs >= 3_000_000_000L && ahora - p.clicNs >= CLIC_NS) {
                p.clicNs = ahora;
                cadenas++;
                pulsar(p, true, null, CLIC_S);
            }
        } catch (Throwable fallo) {
            if (!avisoMirada) {
                avisoMirada = true;
                LOG.log(Level.WARNING, "[OffTheRails] Nave: fallo en el clic por interaccion", fallo);
            }
        }
    }

    private static void pulsar(Piloto p, boolean pulsa, Ref<EntityStore> clicado, double dura) {
        if (pulsa) {
            clics++;
        }
        Juego j = Partida.P.activo;
        if (j == null) {
            return;
        }
        j.mundo.execute(() -> {
            p.rafaga = pulsa;
            if (!pulsa) {
                return;
            }
            p.huboClic = true;
            p.sinClicS = 0;
            p.rafagaHasta = reloj + dura;
            if (modo(j) && j.jefe.enDuelo()) {
                if (reloj >= p.recarga) {
                    p.recarga = reloj + 0.12;
                    j.jefe.empujar(1, p.pr);
                }
                return;
            }
            if (reloj < p.recarga || p.recargando) {
                p.guardado = reloj + CLIC_GUARDA;
            }
            disparar(j, p, clicado, false);
        });
    }

    static void clic(PlayerMouseButtonEvent ev) {
        try {
            MouseButtonEvent mb = ev.getMouseButton();
            PlayerRef pr = ev.getPlayerRefComponent();
            if (mb == null || pr == null || mb.mouseButtonType != MouseButtonType.Left) {
                return;
            }
            Piloto p = PILOTOS.get(pr.getUuid());
            if (p == null) {
                return;
            }
            ev.setCancelled(true);
            p.ratonNs = System.nanoTime();
            pulsar(p, mb.state != MouseButtonState.Released, ev.getTargetEntityRef(), RAFAGA_MAX_S);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Nave: fallo en el clic", fallo);
        }
    }

    static boolean modo(Juego j) {
        return activo && !Cinematica.activa && !j.retirado && !Despegue.enCurso(j.tren)
                && ((Tramos.zona(j.tramo) == 3 && j.estado == Juego.Estado.MARCHA) || (j.estado == Juego.Estado.JEFE && j.jefe.activo()));
    }

    static boolean pilotando(UUID u) {
        return u != null && PILOTOS.containsKey(u);
    }

    static void tick(Juego j, Store<EntityStore> st, Vector3d piv, float dt) {
        Tren t = j.tren;
        if (dt <= 0 || dt > 0.5) {
            return;
        }
        reloj += dt;
        if (tonelT >= 0) {
            tonelT = tonelT >= TONEL_S + Vagones.N * TONEL_RETRASO ? -1 : tonelT + dt;
        }
        try {
            boolean modo = modo(j);
            enEspacio = modo || Despegue.enVuelo(t);
            boolean jefe = j.estado == Juego.Estado.JEFE;
            if (jefe && !jefeAntes) {
                A_PIE.clear();
            }
            jefeAntes = jefe;
            boostMarcha = modo && j.estado == Juego.Estado.MARCHA;
            boost(j, t, piv, dt);
            double tz = 0, ty = 0;
            double[] mando = null;
            boolean recentrar;
            if (modo) {
                enModo += dt;
                camPitch = jefe && j.jefe.activo() ? pitchHacia(piv, j.jefe.centro()) : CAM_PITCH;
                Piloto uno = null;
                for (Piloto p : PILOTOS.values()) {
                    uno = p;
                    break;
                }
                Blanco b = uno == null ? null : elegir(j, st, piv, uno.timon.rayo(piv), conoJefe(uno));
                fijado = b;
                marcaSig -= dt;
                if (b != null && marcaSig <= 0 && !PILOTOS.isEmpty()) {
                    marcaSig = MARCA_CADA;
                    Vector3d m = new Vector3d(b.donde());
                    j.mundo.execute(() -> Efectos.fx(j.mundo, P_FIJADO, m));
                }
                mando = pilotos(j, st, piv, dt);
                recentrar = mando == null;
                if (mando != null) {
                    pilotado += dt;
                }
                if (jefe) {
                    enJefe += dt;
                }
                disparoSolo(j);
            } else if (activo && !Cinematica.activa && !j.retirado && Despegue.enVuelo(t)) {
                A_PIE.clear();
                pilotos(j, st, piv, dt);
                recentrar = true;
                fijado = null;
                camPitch = CAM_PITCH;
            } else {
                if (!PILOTOS.isEmpty()) {
                    soltarTodos(j);
                }
                A_PIE.clear();
                recentrar = true;
                fijado = null;
                camPitch = CAM_PITCH;
            }
            if (!recentrar && mando != null) {
                seguir(j, t, mando, dt);
                anotar(t, dt);
                return;
            }
            quiebroPedido = 0;
            quiebroT = -1;
            esquivaT = -1;
            rumboZ = 0;
            rumboY = 0;
            teclaZ = 0;
            teclaY = 0;
            gas = 0;
            inclinacion(t, t.navVZ, t.navVY, 0, dt);
            if (recentrar) {
                if (t.navZ == 0 && t.navY == 0 && t.navVZ == 0 && t.navVY == 0) {
                    return;
                }
                tz = Math.max(-VZ_MAX, Math.min(VZ_MAX, -t.navZ * VUELTA_K));
                ty = Math.max(-VY_MAX, Math.min(VY_MAX, -t.navY * VUELTA_K));
            }
            t.navVZ += (tz - t.navVZ) * respuesta(tz, t.navVZ, dt);
            t.navVY += (ty - t.navVY) * respuesta(ty, t.navVY, dt);
            double z = t.navZ + t.navVZ * dt, y = t.navY + t.navVY * dt;
            if (z > Z_MAX || z < -Z_MAX) {
                z = Math.max(-Z_MAX, Math.min(Z_MAX, z));
                t.navVZ = 0;
            }
            if (y > Y_MAX || y < Y_MIN) {
                y = Math.max(Y_MIN, Math.min(Y_MAX, y));
                t.navVY = 0;
            }
            if (recentrar && Math.abs(z) < 0.02 && Math.abs(y) < 0.02 && Math.abs(t.navVZ) < 0.1 && Math.abs(t.navVY) < 0.1) {
                z = 0;
                y = 0;
                t.navVZ = 0;
                t.navVY = 0;
            }
            t.navZ = z;
            t.navY = y;
        } catch (Throwable fallo) {
            if (!aviso) {
                aviso = true;
                LOG.log(Level.WARNING, "[OffTheRails] Nave: fallo (se sigue)", fallo);
            }
        }
    }

    private static double[] pasillo(Juego j) {
        return j.estado == Juego.Estado.JEFE ? new double[]{-JEFE_Z, JEFE_Z, JEFE_Y_MIN, JEFE_Y_MAX} : new double[]{-Z_MAX, Z_MAX, Y_MIN, Y_MAX};
    }

    private static double pitchHacia(Vector3d piv, Vector3d c) {
        if (c == null) {
            return CAM_PITCH;
        }
        double dx = c.x - (piv.x + CAM_FOCO_X), dz = c.z - piv.z;
        return Math.max(PITCH_MIN, Math.min(PITCH_MAX, Math.atan2(c.y - (piv.y + CAM_FOCO_Y), Math.max(20, Math.hypot(dx, dz)))));
    }

    private static double quieto(double a, double muerta) {
        return Math.signum(a) * Math.max(0, Math.abs(a) - muerta);
    }

    private static double[] rumbo(Juego j, Piloto p, Vector3d piv) {
        Tren t = j.tren;
        Vector3d c = j.estado == Juego.Estado.JEFE && j.jefe.activo() ? j.jefe.centro() : null;
        if (c == null) {
            double va = avance(t);
            return new double[]{va * RUMBO_GANA * Math.tan(quieto(p.timon.lat(), RUMBO_QUIETO)),
                    va * RUMBO_GANA_Y * Math.tan(quieto(p.timon.pit(), RUMBO_QUIETO_Y))};
        }
        if (p.mandan || !p.camara) {
            return new double[]{0, 0};
        }
        Vector3d[] m = p.timon.rayo(piv);
        if (m[1].x < 0.3) {
            return new double[]{0, 0};
        }
        double[] pa = pasillo(j);
        double z, y, punta = 1;
        Vector3d oro = Tiros.doradoEnMira(m, SITIO_DORADO);
        if (oro != null && angulo(m, oro) < angulo(m, c)) {
            z = t.navZ + oro.z - piv.z;
            y = t.navY + oro.y - piv.y - Aros.ALTO_CENTRO;
        } else {
            double k = (c.x - m[0].x) / m[1].x;
            double dz = m[0].z + m[1].z * k - c.z, dy = m[0].y + m[1].y * k - c.y, d = Math.hypot(dz, dy);
            double f = d <= SITIO_MUERTA ? 0 : (d - SITIO_MUERTA) / d;
            z = dz * f;
            y = dy * f;
            if (d < SITIO_CERCA && (j.jefe.aTiro() || j.jefe.enDuelo())) {
                punta = SITIO_VUELVE;
            }
        }
        z = Math.max(pa[0], Math.min(pa[1], z));
        y = Math.max(pa[2], Math.min(pa[3], y));
        double vz = NAVE_VZ * punta, vy = NAVE_VY * punta;
        return new double[]{Math.max(-vz, Math.min(vz, (z - t.navZ) * SITIO_K)), Math.max(-vy, Math.min(vy, (y - t.navY) * SITIO_K))};
    }

    private static double conoJefe(Piloto p) {
        return p.mandan ? FIJAR_CONO_JEFE : FIJAR_CONO_JEFE_MIRADA;
    }

    private static void anotar(Tren t, float dt) {
        notaSig -= dt;
        if (notaSig > 0 || notas >= NOTAS_MAX) {
            return;
        }
        notaSig = NOTA_CADA;
        notas++;
        for (Piloto p : PILOTOS.values()) {
            double[] r = p.red;
            LOG.log(Level.INFO, String.format(java.util.Locale.ROOT, "[OffTheRails] Mando de %s: %s; rumbo %.0f/%.0f grados; teclas lado %+.1f alto %+.1f gas %+.1f"
                            + " (cuerpo %.1f %.1f %.1f, cliente %s, %s); nave y %+.1f z %+.1f a %+.1f %+.1f b/s; recolocado %d+%d; clics %d (%d por cadena), disparos %d, aciertos %d; manda %s, cautivo %s, cadenas %s%s",
                    p.pr.getUsername(), p.timon.resumen(), Math.toDegrees(p.timon.lat()), Math.toDegrees(p.timon.pit()), p.kz, p.ky, p.kx, p.vel.x, p.vel.y,
                    p.vel.z, r == null ? "nada" : String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", r[0], r[1], r[2]), (porRed(p) ? "manda el cliente" : "manda el cuerpo") + (p.quieto ? ", quieto" : p.quietoH ? ", quieto de lado" : "")
                            + (p.lleva ? ", lo lleva el tren" : ""),
                    t.navY, t.navZ, t.navVY, t.navVZ, hops, correas, clics, cadenas, disparos, aciertos,
                    p.mandan ? "teclas" : "mirada", p.cautivoS > 0.3 ? "si" : "no", TIPOS, solo(p) ? ", disparo solo" : ""));
        }
    }

    private static double avance(Tren t) {
        return Math.max(RUMBO_AVANCE, t.velocidad * boostK);
    }

    private static double contener(double v, double pos, double min, double max, double vuelta) {
        v = pos < min ? Math.max(v, Math.min(vuelta, (min - pos) * VUELTA_K)) : Math.max(v, -parar(pos - min));
        return pos > max ? Math.min(v, -Math.min(vuelta, (pos - max) * VUELTA_K)) : Math.min(v, parar(max - pos));
    }

    private static void seguir(Juego j, Tren t, double[] s, float dt) {
        double[] pa = pasillo(j);
        double kr = 1 - Math.exp(-dt / RUMBO_TAU), kt = 1 - Math.exp(-dt / TECLA_TAU);
        gas += (s[4] - gas) * kt;
        rumboZ += (s[0] - rumboZ) * kr;
        rumboY += (s[1] - rumboY) * kr;
        teclaZ += (s[2] * TECLA_VZ - teclaZ) * kt;
        teclaY += (s[3] * TECLA_VY - teclaY) * kt;
        quiebroEnfria -= dt;
        int q = quiebroPedido;
        quiebroPedido = 0;
        if (q != 0 && quiebroEnfria <= 0) {
            quiebroEnfria = QUIEBRO_ENFRIA;
            quiebroT = 0;
            quiebroSg = q;
            tonelT = 0;
            tonelSg = q;
            quiebros++;
            t.navVZ = Math.max(-QUIEBRO_V, Math.min(QUIEBRO_V, t.navVZ + q * QUIEBRO_V));
            j.vidaTren.esquivar(QUIEBRO_S);
            for (Piloto p : PILOTOS.values()) {
                PlayerRef quien = p.pr;
                j.mundo.execute(() -> Aros.a1(quien, Escena.CINE + "Tonel", 1f, 1f));
            }
        }
        boolean enQuiebro = quiebroT >= 0, esquiva = esquivaT >= 0;
        double topes = esquiva ? BOOST_TOPES : 1;
        double tvz = Math.max(-NAVE_VZ * topes, Math.min(NAVE_VZ * topes, rumboZ + teclaZ));
        double tvy = Math.max(-NAVE_VY * topes, Math.min(NAVE_VY * topes, rumboY + teclaY));
        if (enQuiebro) {
            double u = Math.min(1, quiebroT / QUIEBRO_S);
            tvz = quiebroSg * QUIEBRO_V * (1 - u) + tvz * u;
        }
        if (esquiva) {
            double u = Math.min(1, esquivaT / ESQUIVA_S);
            tvz = esqZ * BOOST_ESQUIVA * (1 - u) + tvz * u;
            tvy = esqY * BOOST_ESQUIVA * (1 - u) + tvy * u;
            esquivaT = u >= 1 ? -1 : esquivaT + dt;
        }
        tvz = contener(tvz, t.navZ, pa[0], pa[1], SEG_VZ);
        tvy = contener(tvy, t.navY, pa[2], pa[3], SEG_VY);
        double vz0 = t.navVZ, k = enQuiebro || esquiva ? 2 : 1;
        t.navVZ = acercar(t.navVZ, tvz, (frena(t.navVZ, tvz) ? SEG_FRENO : SEG_ACEL) * k * dt);
        t.navVY = acercar(t.navVY, tvy, (frena(t.navVY, tvy) ? SEG_FRENO : SEG_ACEL) * k * dt);
        double z = t.navZ + t.navVZ * dt, y = t.navY + t.navVY * dt;
        if (z > Z_MAX || z < -Z_MAX) {
            z = Math.max(-Z_MAX, Math.min(Z_MAX, z));
            t.navVZ = 0;
        }
        if (y > Y_MAX || y < Y_MIN) {
            y = Math.max(Y_MIN, Math.min(Y_MAX, y));
            t.navVY = 0;
        }
        t.navZ = z;
        t.navY = y;
        inclinacion(t, tvz, tvy, (t.navVZ - vz0) / dt, dt);
    }

    private static void pedirBoost(Juego j, Tren t, PlayerRef quien) {
        if (reloj < boostListo || !modo(j)) {
            return;
        }
        boostListo = reloj + BOOST_RECARGA;
        boostAvisado = false;
        boolean jefe = j.estado == Juego.Estado.JEFE;
        if (jefe) {
            double dz = rumboZ + teclaZ, dy = rumboY + teclaY, m = Math.hypot(dz, dy);
            if (m < 1) {
                dz = t.navZ >= 0 ? -1 : 1;
                dy = 0;
                m = 1;
            }
            esqZ = dz / m;
            esqY = dy / m;
            esquivaT = 0;
            t.navVZ += esqZ * BOOST_ESQUIVA;
            t.navVY += esqY * BOOST_ESQUIVA;
            j.vidaTren.esquivar(BOOST_INMUNE);
            boostHasta = reloj + ESQUIVA_S;
            esquivas++;
            j.mundo.execute(() -> j.turbo(quien));
        } else {
            boostHasta = reloj + BOOST_S;
            boosts++;
        }
        j.mundo.execute(() -> {
            Escena.suena(j, "Boost", 1f, jefe ? 1.12f : 1f);
            Escena.temblar(j, "Impact");
            Vector3d p = t.posicion();
            if (p == null) {
                return;
            }
            Fases.Fase f = Fases.actual();
            for (int l = -1; l <= 1; l += 2) {
                Efectos.fx(j.mundo, Efectos.P_VAPOR, Vagones.enTren(t, p, f.x0 - 2, Efectos.RUEDA_Y + 0.6, l * Efectos.RUEDA_Z), 1.8f);
                Efectos.fx(j.mundo, Efectos.P_CHISPAS, Vagones.enTren(t, p, f.x0 - 1, Efectos.RUEDA_Y + 0.4, l * Efectos.RUEDA_Z), 1.3f);
            }
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, Vagones.enTren(t, p, f.x0 - 3, Efectos.RUEDA_Y, 0), 1.2f);
            for (int l = -1; l <= 1; l += 2) {
                Escena.llama(j, Vagones.enTren(t, p, f.x0 - 0.5, 0.2, l * 2.4), 2.4f);
                Escena.llama(j, Vagones.enTren(t, p, f.x1 - 10, -2, l * 4.8), 1.3f);
            }
        });
    }

    private static void boost(Juego j, Tren t, Vector3d piv, float dt) {
        boolean dura = boostMarcha && reloj < boostHasta;
        boolean empuja = dura || esquivaT >= 0;
        if (empujaba && !empuja && modo(j)) {
            j.mundo.execute(() -> Escena.suena(j, "Boost_Fin", 1f, 1f));
        }
        empujaba = empuja;
        prisa += ((empuja ? 1 : 0) - prisa) * (1 - Math.exp(-dt / (empuja ? 0.10 : 0.45)));
        double pide = dura ? BOOST_MULT : boostMarcha && !PILOTOS.isEmpty() ? CRUCERO * (1 + (gas > 0 ? GAS_MAS : GAS_MENOS) * gas) : 1;
        boostK += (pide - boostK) * (1 - Math.exp(-dt / (dura ? BOOST_TAU : Math.abs(gas) > 0.1 ? 0.35 : 0.6)));
        if (Math.abs(boostK - pide) < 1e-3) {
            boostK = pide;
        }
        estelaSig -= dt;
        if ((dura || esquivaT >= 0) && estelaSig <= 0 && piv != null) {
            estelaSig = BOOST_ESTELA;
            Fases.Fase f = Fases.actual();
            double r = ThreadLocalRandom.current().nextDouble(-1.5, 1.5);
            Vector3d a = Vagones.enTren(t, piv, f.x0 - 2, Efectos.RUEDA_Y + 0.8, r);
            j.mundo.execute(() -> {
                Efectos.fx(j.mundo, Efectos.P_VAPOR, a, 1.3f);
                Efectos.fx(j.mundo, Efectos.P_CHISPAS, new Vector3d(a).add(-0.5, -0.3, 0), 0.9f);
            });
        }
        if (!boostAvisado && reloj >= boostListo) {
            boostAvisado = true;
            if (modo(j) && !PILOTOS.isEmpty()) {
                j.mundo.execute(() -> {
                    Efectos.turboListo(t, j.mundo);
                    Escena.suena(j, "Listo", 1f, 1f);
                });
            }
        }
    }

    private static double prisa;
    private static boolean empujaba;

    static double prisa() {
        return prisa;
    }

    static void voltereta(int sg) {
        tonelT = 0;
        tonelSg = sg;
    }

    static Vector3d[] poseCamara(Juego j, Vector3d piv, Vector3d jefe) {
        camPitch = pitchHacia(piv, jefe);
        return pose(camPitch);
    }

    static Vector3d[] pose(double cabeceo) {
        double c = Math.cos(cabeceo), s = Math.sin(cabeceo);
        Vector3d donde = new Vector3d(CAM_FOCO_X - CAM_ATRAS * c, CAM_FOCO_Y - CAM_ATRAS * s, 0);
        return new Vector3d[]{donde, new Vector3d(donde).add(30 * c, 30 * s, 0)};
    }

    static double multAvance() {
        return boostK;
    }

    static void forzarBoost(Juego j) {
        boostListo = 0;
        pedirBoost(j, j.tren, null);
    }

    private static void inclinacion(Tren t, double pz, double py, double az, float dt) {
        double objetivo = Math.max(-ALABEO_MAX, Math.min(ALABEO_MAX, ALABEO_V * t.navVZ + ALABEO_A * az));
        alabeoLat += (objetivo - alabeoLat) * (1 - Math.exp(-dt / ALABEO_TAU));
        if (quiebroT >= 0) {
            quiebroT = quiebroT >= QUIEBRO_S ? -1 : quiebroT + dt;
        }
        alabeoTotal = alabeoLat;
        double av = Math.max(RUMBO_AVANCE, t.velocidad * boostK), va = av * RUMBO_GANA, vy = av * RUMBO_GANA_Y;
        double g = MORRO_PIDE * Math.atan2(-pz, va) + (1 - MORRO_PIDE) * Math.atan2(-t.navVZ, va);
        double c = MORRO_PIDE * Math.atan2(py, vy) + (1 - MORRO_PIDE) * Math.atan2(t.navVY, vy);
        guinadaPide = Math.max(-GUINADA_MAX, Math.min(GUINADA_MAX, g));
        cabeceoPide = Math.max(-CABECEO_MAX, Math.min(CABECEO_MAX, c));
    }

    static double tonel(int s) {
        if (tonelT < 0) {
            return 0;
        }
        double u = (tonelT - s * TONEL_RETRASO) / TONEL_S;
        return u <= 0 || u >= 1 ? 0 : tonelSg * 2 * Math.PI * u * u * (3 - 2 * u);
    }

    static double alabeo() {
        return alabeoTotal;
    }

    static double guinada() {
        return guinadaPide;
    }

    static double cabeceo() {
        return cabeceoPide;
    }

    static boolean quiebroListo() {
        return quiebroEnfria <= 0;
    }

    static void forzarQuiebro() {
        quiebroPedido = 1;
    }

    static boolean enTonel() {
        return quiebroT >= 0;
    }

    static boolean conBoost() {
        return boostMarcha && reloj < boostHasta;
    }

    static void recargarBoost(double s) {
        boostListo = Math.max(reloj, boostListo - s);
    }

    static void recargarBalas(int n) {
        for (Piloto p : PILOTOS.values()) {
            p.balas = Math.min(BALAS, p.balas + n);
            p.recargando &= p.balas < BALAS;
        }
    }

    static void empujon(double s) {
        if (boostMarcha) {
            boostHasta = Math.max(boostHasta, reloj + s);
        }
    }

    static void porLosPelos(Juego j, Vector3d donde) {
        if (reloj < pelosHasta) {
            return;
        }
        pelosHasta = reloj + PELOS_CADA;
        recargarBoost(PELOS_BOOST);
        recargarBalas(PELOS_BALAS);
        Efectos.fx(j.mundo, Aros.P_DESTELLO, donde, 4.0f);
        Aros.a2(j, Aros.S_FALLA, 1f, 1.25f);
        j.titularTodosPeq(T.r("hstren.nave.pelos"), T.r("hstren.nave.pelos.sub"));
    }

    private static double[] pilotos(Juego j, Store<EntityStore> st, Vector3d piv, float dt) {
        for (Piloto p : PILOTOS.values()) {
            p.visto = false;
        }
        double suL = 0, suV = 0, skz = 0, sky = 0, skx = 0;
        boolean modo = modo(j);
        int n = 0;
        double[] sp = Fases.actual().spawn;
        Vector3d anc = new Vector3d(piv.x + sp[0], piv.y + ANCLA_Y, piv.z);
        double[] pa = pasillo(j);
        boolean suelo = j.tren.navY <= pa[2] + 0.3;
        int mira = entidad(st);
        Vector3d sitio = vista == Timon.CUERPO ? new Vector3d(piv.x + CAM_FOCO_X, piv.y + CAM_FOCO_Y - OJOS_Y, piv.z)
                : new Vector3d(anc.x + HOP_ADELANTO * 0.5, anc.y, anc.z);
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            UUID u = pr.getUuid();
            if (ref == null || !ref.isValid() || ref.getStore() != st || u == null
                    || st.getComponent(ref, DeathComponent.getComponentType()) != null) {
                continue;
            }
            MovementStatesComponent mc = st.getComponent(ref, MovementStatesComponent.getComponentType());
            MovementStates s = mc == null ? null : mc.getMovementStates();
            TransformComponent tc = st.getComponent(ref, TransformComponent.getComponentType());
            if (s == null || tc == null) {
                continue;
            }
            Vector3d q = tc.getPosition();
            Vector3d l = Vagones.aLocal(j.tren, piv, q);
            double lx = l.x + Diseno.PIVOTE_X, ly = l.y + Diseno.PIVOTE_Y, lz = l.z + Diseno.PIVOTE_Z;
            Piloto p = PILOTOS.get(u);
            if (p == null) {
                if (!Diseno.encima(lx, ly, lz) || s.mounting || s.sitting || s.sleeping || !volver(u, s, lx, ly, lz, dt)) {
                    continue;
                }
                p = new Piloto(pr);
                p.ax = lx;
                p.ay = ly;
                p.az = lz;
                PILOTOS.put(u, p);
                tomas++;
                ponerVuelo(ref, st, pr);
                enviarA(p, sitio, true, new Direction((float) YAW_ADELANTE, 0f, 0f));
                PlayerRef quien = pr;
                j.mundo.execute(() -> invisible(quien));
            }
            p.visto = true;
            if (!p.saludado && modo) {
                p.saludado = true;
                PlayerRef quien = pr;
                j.mundo.execute(() -> Juego.titulo(quien, T.r("hstren.nave.piloto"), T.r("hstren.nave.piloto.sub"), false));
            }
            if (ponerVuelo(ref, st, pr)) {
                vuelos++;
            }
            boolean toma = Planos.enToma(u);
            HeadRotation hr = st.getComponent(ref, HeadRotation.getComponentType());
            if (hr != null && hr.getRotation() != null) {
                p.timon.mirar(hr.getRotation().y, hr.getRotation().x, false);
            }
            if (toma) {
                if (p.camara) {
                    p.camara = false;
                    p.timon.parar();
                }
            } else if (!p.camara && vista == Timon.ORBITA && mira < 0) {
            } else if (!p.camara) {
                enviarA(p, sitio, true, new Direction((float) YAW_ADELANTE, (float) camPitch, 0f));
                p.camara = p.timon.empezar(mira, camPitch);
                p.camaraEn = reloj;
                p.clavadaS = 0;
                p.lados.clear();
            } else {
                p.timon.seguir(mira);
                p.timon.pulso();
            }
            int corte = Serpiente.corte();
            if (corte >= 0 && p.ax < corte) {
                double[] hueco = {0, 2, -2, 4, -4};
                p.ax = Diseno.PIVOTE_X + sp[0] + hueco[puestos++ % hueco.length];
                p.ay = Diseno.PIVOTE_Y + sp[1];
                p.az = Diseno.PIVOTE_Z + sp[2];
            }
            boolean libre = !esperando(p), al = libre && llegado(p, q);
            if (al && vista == Timon.ORBITA) {
                medir(p, q, dt, j.tren);
            }
            teclas(p, j.tren, modo && p.camara ? dt : 0);
            tap(p);
            if (suelo && p.ky < -0.5) {
                p.abajo += dt;
            } else if (p.ky > -0.2) {
                p.abajo = 0;
            }
            if (p.abajo >= ABAJO_SALIR_S && modo) {
                bajar(j, p);
                continue;
            }
            if (vista == Timon.CUERPO) {
                if (libre && q.distanceSquared(sitio) > 0.01) {
                    enviarA(p, sitio, false, null);
                }
            } else if (al) {
                double ex = q.x - anc.x, ey = q.y - anc.y, ez = q.z - anc.z;
                boolean atras = ex < -HOP_DETRAS || ex > HOP_DELANTE;
                boolean fuera = Math.abs(ez) > CORREA_Z || Math.abs(ey) > CORREA_Y;
                if (atras || fuera) {
                    double nx = atras ? anc.x + HOP_ADELANTO : q.x + j.tren.velocidad * 0.05;
                    Vector3d alli = new Vector3d(nx, anc.y + j.tren.navVY * CORREA_ANTES, anc.z + j.tren.navVZ * CORREA_ANTES);
                    if (enviarA(p, alli, false, null)) {
                        if (atras) {
                            hops++;
                        } else {
                            correas++;
                        }
                    }
                }
            }
            if (p.camara && modo) {
                p.sinClicS += dt;
                via(p, j.tren, dt);
                gestos(j, p, piv, dt);
            }
            double[] pide = rumbo(j, p, piv);
            suL += pide[0];
            suV += pide[1];
            skz += p.kz;
            sky += p.ky;
            skx += p.kx;
            n++;
            if (s.sprinting && !p.corria) {
                pedirBoost(j, j.tren, pr);
            }
            p.corria = s.sprinting;
            if (p.balas < BALAS && (p.recargando || reloj - p.ultimoDisparo >= ESPERA_RECARGA) && reloj >= p.sigBala) {
                p.balas++;
                p.sigBala = reloj + BALA_CADA;
                if (p.balas >= BALAS && p.recargando) {
                    p.recargando = false;
                    PlayerRef quien = pr;
                    j.mundo.execute(() -> Aros.a1(quien, S_LLENO, 0.8f, 1f));
                }
            }
            if (reloj <= p.guardado && reloj >= p.recarga && !p.recargando) {
                Piloto este = p;
                j.mundo.execute(() -> disparar(j, este, null, false));
            }
            if (p.rafaga && reloj >= p.recarga && !p.recargando) {
                if (reloj > p.rafagaHasta) {
                    p.rafaga = false;
                } else {
                    Piloto este = p;
                    j.mundo.execute(() -> disparar(j, este, null, false));
                }
            }
        }
        for (Iterator<Map.Entry<UUID, Piloto>> it = PILOTOS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Piloto> e = it.next();
            if (!e.getValue().visto) {
                it.remove();
                ENTRADAS.remove(e.getKey());
                soltar(e.getValue(), null);
            }
        }
        if (n == 0) {
            return null;
        }
        return new double[]{suL / n, suV / n, skz / n, sky / n, skx / n};
    }

    private static void via(Piloto p, Tren t, float dt) {
        double v = t.velocidad * boostK;
        boolean llevado = v > 4 && callado(p) && System.currentTimeMillis() - p.ultimoEnvio > 500 && Math.abs(p.vel.x - v) < 0.3 * v;
        p.cautivoS = llevado ? p.cautivoS + dt : 0;
        if (vista != Timon.ORBITA || p.memo.cautiva) {
            return;
        }
        if (p.timon.movida()) {
            p.clavadaS = 0;
            if (!p.memo.mirada) {
                p.memo.mirada = true;
                LOG.log(Level.INFO, "[OffTheRails] Nave: el raton llega con la via A (" + p.pr.getUsername() + ")");
            }
        } else {
            p.quietaS += p.memo.mirada || p.teclaS > 0 ? 0 : dt;
            p.clavadaS += !p.memo.mirada && p.teclaS > 0 ? dt : 0;
        }
        String por = p.cautivoS >= VIA_CAUTIVO_S ? "el tren lleva su cuerpo"
                : p.quietaS >= VIA_QUIETA_S ? "la mirada no se mueve"
                : p.clavadaS >= VIA_TECLAS_S ? "llegan teclas y la mirada no" : null;
        if (por != null) {
            p.memo.cautiva = true;
            p.mandan = false;
            p.teclaS = 0;
            p.timon.cautivar();
            LOG.log(Level.WARNING, "[OffTheRails] Nave: " + p.pr.getUsername() + " pasa a la via B: " + por);
        }
    }

    private static boolean callado(Piloto p) {
        double[] r = p.red;
        return p.quieto && (r == null || Math.sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2]) < TECLA_V);
    }

    private static void gestos(Juego j, Piloto p, Vector3d piv, float dt) {
        if (p.mandan) {
            p.lados.clear();
            p.frenteS = 0;
            return;
        }
        double lat = p.timon.lat();
        boolean jefe = j.estado == Juego.Estado.JEFE;
        if (reloj - p.camaraEn >= LATIGO_CAMARA_S) {
            p.lados.addLast(new double[]{reloj, lat});
            while (reloj - p.lados.peekFirst()[0] > LATIGO_S) {
                p.lados.pollFirst();
            }
            double gira = lat - p.lados.peekFirst()[1];
            Vector3d c = jefe && (j.jefe.aTiro() || j.jefe.enDuelo()) ? j.jefe.centro() : null;
            boolean apunta = c != null && angulo(p.timon.rayo(piv), c) < FIJAR_CONO_JEFE;
            if (Math.abs(gira) > LATIGO && reloj >= p.latigoSig && !apunta && quiebroListo()) {
                quiebroPedido = gira > 0 ? 1 : -1;
                p.latigoSig = reloj + LATIGO_CADA;
                p.lados.clear();
            }
        }
        boolean frente = !jefe && fijado == null && reloj >= boostListo && Math.abs(lat) < SOLO_BOOST && Math.abs(p.timon.pit()) < SOLO_BOOST;
        p.frenteS = frente ? p.frenteS + dt : 0;
        if (p.frenteS >= SOLO_BOOST_S) {
            p.frenteS = 0;
            pedirBoost(j, j.tren, p.pr);
        }
    }

    static void ponerVista(int v) {
        vista = v;
        MEMORIA.values().forEach(m -> m.cautiva = false);
        for (Piloto p : PILOTOS.values()) {
            p.antes = null;
            p.cuadra = 0;
            p.quietaS = 0;
            p.cautivoS = 0;
            p.timon.liberar();
        }
        centrarCamara();
    }

    static final int CUADRA = 6;

    private static boolean porRed(Piloto p) {
        return p.red != null && p.cuadra > -CUADRA;
    }

    private static void teclas(Piloto p, Tren t, float dt) {
        double[] r = p.red;
        boolean red = porRed(p);
        double x = red ? r[0] : p.vel.x, y = red ? r[1] : p.vel.y, z = red ? r[2] : p.vel.z, h = velH(), v = velV();
        double tren = t.velocidad * boostK, va = Math.sqrt(x * x + y * y + z * z);
        boolean suelta = vista == Timon.ORBITA && !p.timon.cautiva() && red;
        boolean pulsa = va > TECLA_V && (!p.quieto || suelta && !(tren > 4 && Math.abs(x - tren) < 0.3 * tren));
        pulsa &= dt > 0 && r != null && (red || vista != Timon.ORBITA || !p.timon.cautiva());
        if (!pulsa) {
            p.teclaS = 0;
        } else if (System.currentTimeMillis() - p.ultimoEnvio > TECLA_TRAS_MS) {
            p.teclaS += dt;
        }
        if (pulsa && (p.mandan || p.teclaS >= TECLA_S)) {
            p.ultTecla = reloj;
            p.mandan = true;
            if (!p.memo.teclas) {
                p.memo.teclas = true;
                LOG.log(Level.INFO, "[OffTheRails] Nave: llegan las teclas de " + p.pr.getUsername());
                Partida pa = Partida.P;
                if (pa.activo != null) {
                    pa.activo.mundo.execute(() -> Juego.titulo(p.pr, T.r("hstren.nave.teclas"), T.r("hstren.nave.teclas.sub"), false));
                }
            }
        } else if (p.mandan && reloj - p.ultTecla > TECLAS_FUERA_S) {
            p.mandan = false;
        }
        if (!pulsa || !p.memo.teclas) {
            p.lleva = red && p.quieto && !suelta && Math.hypot(x, z) > 3;
            p.kx = p.ky = p.kz = 0;
            return;
        }
        if (red && p.lleva) {
            x -= t.velocidad * boostK;
            y -= t.navVY;
            z -= t.navVZ;
        }
        if (vista == Timon.CUERPO) {
            double g = p.timon.yaw(), s = Math.sin(g), c = Math.cos(g), de = -s * x - c * z, la = c * x - s * z;
            x = de;
            z = la;
        }
        if (invertir) {
            x = -x;
            z = -z;
        }
        p.kx = p.quietoH && !suelta ? 0 : muerta(x / h);
        p.ky = muerta(y / v);
        p.kz = p.quietoH && !suelta ? 0 : muerta(z / h);
    }

    private static float velH() {
        return vista == Timon.CUERPO ? VUELO_QUIETO : VUELO_H;
    }

    private static float velV() {
        return vista == Timon.CUERPO ? VUELO_QUIETO : VUELO_V;
    }

    private static double muerta(double v) {
        double m = Math.abs(v);
        return m < TECLA_MUERTA ? 0 : Math.signum(v) * Math.min(1, (m - TECLA_MUERTA) / (1 - TECLA_MUERTA));
    }

    private static boolean volver(UUID u, MovementStates s, double lx, double ly, double lz, float dt) {
        double[] v = A_PIE.get(u);
        if (v == null) {
            return true;
        }
        if (!s.crouching) {
            v[0] = 0;
            v[1] = 1;
            return false;
        }
        if (!Diseno.enCabina(lx, ly, lz)) {
            v[0] = 0;
            v[1] = 0;
            return false;
        }
        if (v[1] == 0) {
            return false;
        }
        v[0] += dt;
        if (v[0] < AGACHADO_VOLVER_S) {
            return false;
        }
        A_PIE.remove(u);
        return true;
    }

    private static void bajar(Juego j, Piloto p) {
        UUID u = p.pr.getUuid();
        PILOTOS.remove(u);
        ENTRADAS.remove(u);
        A_PIE.put(u, new double[]{0, 0});
        soltar(p, j);
        j.mundo.execute(() -> Juego.titulo(p.pr, T.r("hstren.nave.apie"), T.r("hstren.nave.apie.sub"), false));
    }

    static void soltarTodos() {
        soltarTodos(null);
    }

    static void soltarTodos(Juego j) {
        for (Piloto p : PILOTOS.values()) {
            soltar(p, j);
        }
        PILOTOS.clear();
        ENTRADAS.clear();
    }

    private static void soltar(Piloto p, Juego j) {
        p.timon.soltar();
        double rx = p.ax - Diseno.PIVOTE_X, ry = p.ay - Diseno.PIVOTE_Y + 0.05, rz = p.az - Diseno.PIVOTE_Z;
        Runnable r = () -> {
            NaveHud.quitar(p.pr);
            visible(p.pr);
            try {
                Ref<EntityStore> ref = p.pr.getReference();
                if (ref != null && ref.isValid() && !ref.getStore().isProcessing()) {
                    Store<EntityStore> st = ref.getStore();
                    quitarVuelo(ref, st, p.pr);
                    if (j != null && !j.retirado && st == j.mundo.getEntityStore().getStore()) {
                        HeadRotation hr = st.getComponent(ref, HeadRotation.getComponentType());
                        Rotation3f giro = hr == null || hr.getRotation() == null ? new Rotation3f(0f, (float) YAW_ADELANTE, 0f)
                                : new Rotation3f(hr.getRotation());
                        devolver(j, ref, rx, ry, rz, giro);
                    }
                }
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Nave: no se pudo bajar del vuelo a " + p.pr.getUsername(), fallo);
            }
        };
        try {
            Ref<EntityStore> ref = p.pr.getReference();
            World w = ref != null && ref.isValid() ? ref.getStore().getExternalData().getWorld() : null;
            if (w != null) {
                w.execute(r);
            } else {
                NaveHud.olvidar(p.pr.getUuid());
                Privadas.mostrarJugador(p.pr.getUuid());
            }
        } catch (Throwable fallo) {
            NaveHud.olvidar(p.pr.getUuid());
            Privadas.mostrarJugador(p.pr.getUuid());
        }
    }

    static void hudes(Juego j, float dt) {
        if (PILOTOS.isEmpty() || dt <= 0) {
            return;
        }
        hudSig -= dt;
        cuerpoSig -= dt;
        boolean cuerpo = cuerpoSig <= 0;
        if (cuerpo) {
            cuerpoSig = CUERPO_CADA;
        }
        if (hudSig > 0 && !cuerpo) {
            return;
        }
        double hudSig0 = Math.max(-0.2, hudSig);
        hudSig = HUD_CADA;
        if (Despegue.enCurso(j.tren)) {
            for (Piloto p : PILOTOS.values()) {
                if (cuerpo) {
                    invisible(p.pr);
                }
            }
            return;
        }
        VidaTren v = j.vidaTren;
        double frac = v.frac(), paso = HUD_CADA - Math.min(0, hudSig0);
        if (frac < hudMeta - 1e-6) {
            hudAguanta = BARRA_AGUANTA;
        }
        hudMeta = frac;
        hudVida += (frac - hudVida) * (1 - Math.exp(-BARRA_VEL * paso));
        if (Math.abs(frac - hudVida) < 0.002) {
            hudVida = frac;
        }
        hudAguanta -= paso;
        if (hudResto < hudVida) {
            hudResto = hudVida;
        } else if (hudAguanta <= 0) {
            hudResto += (hudVida - hudResto) * (1 - Math.exp(-BARRA_RESTO_VEL * paso));
            if (hudResto - hudVida < 0.003) {
                hudResto = hudVida;
            }
        }
        boolean uso = reloj < boostHasta, listo = reloj >= boostListo;
        double bUso = uso ? (boostHasta - reloj) / Math.max(0.1, j.estado == Juego.Estado.JEFE ? ESQUIVA_S : BOOST_S) : 0;
        double bEspera = uso || listo ? 0
                : 1 - (boostListo - reloj) / Math.max(0.1, boostListo - Math.max(boostListo - BOOST_RECARGA, boostHasta));
        boolean gira = quiebroT >= 0, qListo = quiebroListo();
        double qUso = gira ? 1 - quiebroT / QUIEBRO_S : 0, qEspera = gira || qListo ? 0 : 1 - quiebroEnfria / QUIEBRO_ENFRIA;
        for (Piloto p : PILOTOS.values()) {
            NaveHud.mostrar(p.pr, new NaveHud.Vista(!Planos.enToma(p.pr.getUuid()), v.vidas(), (float) hudVida, (float) hudResto, v.destello(), p.balas, listo || uso,
                    (float) bEspera, (float) bUso, qListo || gira, (float) qEspera, (float) qUso));
            if (cuerpo) {
                invisible(p.pr);
            }
        }
    }

    private static void invisible(PlayerRef pr) {
        try {
            UUID u = pr.getUuid();
            Ref<EntityStore> ref = pr.getReference();
            if (u == null || !PILOTOS.containsKey(u) || ref == null || !ref.isValid() || ref.getStore().isProcessing()) {
                return;
            }
            Store<EntityStore> st = ref.getStore();
            UUIDComponent idc = st.getComponent(ref, UUIDComponent.getComponentType());
            Privadas.ocultarJugador(u, idc == null ? null : idc.getUuid());
            ModelComponent mc = st.getComponent(ref, ModelComponent.getComponentType());
            ModelAsset asset = ModelAsset.getAssetMap().getAsset(MODELO_INVISIBLE);
            if (asset == null) {
                if (!avisoInvisible) {
                    avisoInvisible = true;
                    LOG.log(Level.WARNING, "[OffTheRails] Nave: falta el modelo " + MODELO_INVISIBLE + ": el piloto se vera");
                }
                return;
            }
            if (mc == null || mc.getModel() == null || MODELO_INVISIBLE.equals(mc.getModel().getModelAssetId())) {
                return;
            }
            GUARDADOS.put(u, new Model(mc.getModel()));
            st.putComponent(ref, ModelComponent.getComponentType(), new ModelComponent(Model.createUnitScaleModel(asset)));
        } catch (Throwable fallo) {
            if (!avisoInvisible) {
                avisoInvisible = true;
                LOG.log(Level.WARNING, "[OffTheRails] Nave: no se pudo volver invisible al piloto", fallo);
            }
        }
    }

    private static void visible(PlayerRef pr) {
        UUID u = pr.getUuid();
        Privadas.mostrarJugador(u);
        Model guardado = u == null ? null : GUARDADOS.remove(u);
        try {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid() || ref.getStore().isProcessing()) {
                return;
            }
            restaurarModelo(ref, ref.getStore(), guardado);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Nave: no se pudo devolver el modelo a " + pr.getUsername(), fallo);
        }
    }

    private static void restaurarModelo(Ref<EntityStore> ref, Store<EntityStore> st, Model guardado) {
        ModelComponent mc = st.getComponent(ref, ModelComponent.getComponentType());
        String actual = mc == null || mc.getModel() == null ? null : mc.getModel().getModelAssetId();
        if (!MODELO_INVISIBLE.equals(actual)) {
            return;
        }
        Model vuelta = guardado != null ? new Model(guardado) : modeloSkin(ref, st);
        if (vuelta != null) {
            st.putComponent(ref, ModelComponent.getComponentType(), new ModelComponent(vuelta));
        }
        PlayerSkinComponent skin = st.getComponent(ref, PlayerSkinComponent.getComponentType());
        if (skin != null) {
            skin.setNetworkOutdated();
        }
    }

    private static Model modeloSkin(Ref<EntityStore> ref, Store<EntityStore> st) {
        try {
            PlayerSkinComponent skin = st.getComponent(ref, PlayerSkinComponent.getComponentType());
            return skin == null || skin.getPlayerSkin() == null ? null : CosmeticsModule.get().createModel(skin.getPlayerSkin());
        } catch (Throwable fallo) {
            return null;
        }
    }

    static void alEntrar(Ref<EntityStore> ref, PlayerRef pr) {
        try {
            UUID u = pr.getUuid();
            if (u != null && PILOTOS.containsKey(u)) {
                return;
            }
            NaveHud.olvidar(u);
            Privadas.mostrarJugador(u);
            if (ref != null && ref.isValid() && !ref.getStore().isProcessing()) {
                Store<EntityStore> st = ref.getStore();
                ModelComponent mc = st.getComponent(ref, ModelComponent.getComponentType());
                boolean eraPiloto = mc != null && mc.getModel() != null && MODELO_INVISIBLE.equals(mc.getModel().getModelAssetId());
                restaurarModelo(ref, st, u == null ? null : GUARDADOS.remove(u));
                MovementManager mm = st.getComponent(ref, MovementManager.getComponentType());
                if (eraPiloto && mm != null && mm.getSettings() != null && mm.getSettings().fly == FlyMode.Forced) {
                    quitarVuelo(ref, st, pr);
                }
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Nave: no se pudo arreglar el modelo de " + pr.getUsername() + " al entrar", fallo);
        }
    }

    static void salir(UUID u) {
        if (u == null) {
            return;
        }
        Piloto p = PILOTOS.remove(u);
        ENTRADAS.remove(u);
        A_PIE.remove(u);
        GUARDADOS.remove(u);
        NaveHud.olvidar(u);
        Privadas.mostrarJugador(u);
        if (p != null) {
            p.timon.soltar();
        }
    }

    static void olvidar() {
        soltarTodos();
        A_PIE.clear();
        GUARDADOS.clear();
        hudSig = 0;
        cuerpoSig = 0;
        enModo = 0;
        enJefe = 0;
        marcaSig = 0;
        clics = 0;
        cadenas = 0;
        TIPOS.clear();
        MEMORIA.clear();
        TOQUES.clear();
        disparoSolo = false;
        avisoSolo = false;
        fijado = null;
        jefeAntes = false;
        alabeoLat = 0;
        alabeoTotal = 0;
        guinadaPide = 0;
        cabeceoPide = 0;
        quiebroT = -1;
        quiebroEnfria = 0;
        tonelT = -1;
        quiebroPedido = 0;
        rumboZ = 0;
        rumboY = 0;
        teclaZ = 0;
        teclaY = 0;
        enEspacio = false;
        boostHasta = -1;
        boostListo = 0;
        boostK = 1;
        prisa = 0;
        empujaba = false;
        hudVida = 1;
        hudResto = 1;
        hudMeta = 1;
        boostAvisado = true;
        boostMarcha = false;
        esquivaT = -1;
        camPitch = CAM_PITCH;
        gas = 0;
        notas = 0;
        notaSig = 0;
        pelosHasta = 0;
    }

    private static void devolver(Juego j, Ref<EntityStore> ref, double rx, double ry, double rz, Rotation3f giro) {
        if (!ref.isValid() || !j.tren.portador.isValid()) {
            return;
        }
        Store<EntityStore> st = ref.getStore();
        if (st.getComponent(ref, DeathComponent.getComponentType()) != null) {
            return;
        }
        TransformComponent t = st.getComponent(j.tren.portador, TransformComponent.getComponentType());
        if (t == null) {
            return;
        }
        Vector3d destino = Vagones.enTren(j.tren, t.getPosition(), rx, ry, rz).add(j.tren.velocidad * 0.06, 0, 0);
        st.putComponent(ref, Teleport.getComponentType(), Teleport.createForPlayer(destino, giro));
    }

    static void pasoOjo(Juego j, Store<EntityStore> st) {
        if (!st.isProcessing() && j.ultimaPos != null && (ojo == null || !ojo.viva() || ojo.ref.getStore() != st)) {
            Entidades.quitar(ojo);
            ojo = Entidades.crear(st, Entidades.modelo("HS_Tren_Util_Ojo", 1f), foco(j.ultimaPos), 0f, 1f, false, null);
        }
    }

    static void moverOjo(Store<EntityStore> st, Vector3d piv) {
        if (ojo != null && ojo.viva() && ojo.ref.getStore() == st) {
            Entidades.colocar(st, ojo, foco(piv), 0f);
        }
    }

    static void quitarOjo() {
        Entidades.quitar(ojo);
        ojo = null;
    }

    private static Vector3d foco(Vector3d piv) {
        return new Vector3d(piv.x + CAM_FOCO_X, piv.y + CAM_FOCO_Y, piv.z);
    }

    private static int entidad(Store<EntityStore> st) {
        try {
            NetworkId id = ojo != null && ojo.viva() && ojo.ref.getStore() == st ? st.getComponent(ojo.ref, NetworkId.getComponentType()) : null;
            return id == null ? -1 : id.getId();
        } catch (Throwable fallo) {
            return -1;
        }
    }

    static double angulo(double a) {
        a = a % (2 * Math.PI);
        return a > Math.PI ? a - 2 * Math.PI : a < -Math.PI ? a + 2 * Math.PI : a;
    }

    static boolean cerca(Vector3d o, Vector3d d, Vector3d c, double radio) {
        double vx = c.x - o.x, vy = c.y - o.y, vz = c.z - o.z, t = vx * d.x + vy * d.y + vz * d.z;
        if (t < 2 || t > ALCANCE + CAM_ATRAS) {
            return false;
        }
        double px = vx - d.x * t, py = vy - d.y * t, pz = vz - d.z * t;
        return px * px + py * py + pz * pz <= radio * radio;
    }

    private static void disparar(Juego j, Piloto p, Ref<EntityStore> clicado, boolean soloBlanco) {
        if (!PILOTOS.containsKey(p.pr.getUuid()) || reloj < p.recarga || !modo(j)) {
            return;
        }
        if (j.jefe != null && j.jefe.enDuelo()) {
            p.recarga = reloj + RECARGA;
            j.jefe.empujar(Jefe.DUELO_PULSADO, p.pr);
            return;
        }
        if (p.recargando || p.balas <= 0) {
            if (!p.recargando) {
                p.recargando = true;
                p.sigBala = reloj + PRIMERA_BALA;
            }
            return;
        }
        Ref<EntityStore> ref = p.pr.getReference();
        if (ref == null || !ref.isValid()) {
            return;
        }
        Store<EntityStore> st = ref.getStore();
        Vector3d piv = j.tren.posicion();
        if (piv == null) {
            return;
        }
        Vector3d[] mira = p.timon.rayo(piv);
        Blanco b = elegir(j, st, piv, mira, conoJefe(p));
        if ((b == null || !b.jefe()) && j.jefe.esJefe(clicado)) {
            Vector3d c = j.jefe.centro();
            if (c != null) {
                b = new Blanco(c, true, null, null, null);
            }
        }
        if (soloBlanco && b == null) {
            return;
        }
        p.guardado = -9;
        p.recarga = reloj + RECARGA;
        p.ultimoDisparo = reloj;
        p.sigBala = Math.max(p.sigBala, reloj + ESPERA_RECARGA);
        if (--p.balas <= 0) {
            p.recargando = true;
            p.sigBala = reloj + PRIMERA_BALA;
            Aros.a1(p.pr, S_SIN_BALAS, 0.8f, 1f);
        }
        disparos++;
        Vector3d hasta = b != null ? new Vector3d(b.donde()) : new Vector3d(mira[1]).mul(SIN_BLANCO).add(mira[0]);
        Vector3d boca = boca(piv, hasta);
        sonar(S_CANON, boca, 1f, 1f, st);
        particula(Laser.P_IMPACTO, boca, 0.9f, st);
        if (b != null && b.jefe()) {
            aciertos++;
            boolean critico = angulo(mira, b.donde()) < CRITICO;
            TOQUES.add(new Toque(reloj + Jefe.NAVE_VUELO, p.pr, critico ? 0.8f : 1f));
            j.jefe.disparoNave(ref, boca, critico);
            return;
        }
        if (b == null && j.jefe.apuntado(mira[0], mira[1])) {
            j.jefe.rebote(boca);
            return;
        }
        if (b == null) {
            Laser.tiro(j, st, boca, hasta, 0, null, null);
            return;
        }
        aciertos++;
        final Blanco x = b;
        Laser.tiro(j, st, boca, hasta, 0, () -> sigue(j, st, x), w -> llega(j, st, p.pr, ref, x, w));
    }

    private static Vector3d sigue(Juego j, Store<EntityStore> st, Blanco b) {
        if (b.globo() != null) {
            return GlobosGoblin.vivos().contains(b.globo()) ? GlobosGoblin.centro(b.globo()) : null;
        }
        if (b.tiro() != null) {
            return j.jefe.tiros.blancos().contains(b.tiro()) ? j.jefe.tiros.centro(b.tiro()) : null;
        }
        Ref<EntityStore> g = b.goblin();
        TransformComponent t = g != null && g.isValid() && g.getStore() == st ? st.getComponent(g, TransformComponent.getComponentType()) : null;
        return t == null ? null : new Vector3d(t.getPosition()).add(0, 1.0, 0);
    }

    private static void llega(Juego j, Store<EntityStore> st, PlayerRef pr, Ref<EntityStore> ref, Blanco b, Vector3d w) {
        acierto(pr, 1f);
        particula(Laser.P_IMPACTO, w, 1.3f, st);
        if (b.globo() != null) {
            GlobosGoblin.impacto(j, b.globo());
            return;
        }
        if (b.tiro() != null) {
            j.jefe.tiros.impacto(b.tiro());
            return;
        }
        Ref<EntityStore> goblin = b.goblin();
        if (goblin != null && goblin.isValid() && ref.isValid() && st.getComponent(goblin, DeathComponent.getComponentType()) == null) {
            Aros.tocado(goblin);
            try {
                DamageSystems.executeDamage(goblin, st, new Damage(new Damage.EntitySource(ref), DamageCause.PROJECTILE, (float) (DANO_GOBLIN * Enlace.forja)));
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Nave: el disparo no pudo dañar al goblin", fallo);
            }
        }
    }

    private static Vector3d nariz(Vector3d piv) {
        return Serpiente.girar(Diseno.x1() + 1.5, new Vector3d(piv.x + Diseno.x1() + 1.5 - Diseno.PIVOTE_X, piv.y + 2.2,
                piv.z + Diseno.ZC + 0.5 - Diseno.PIVOTE_Z), piv);
    }

    private static Blanco elegir(Juego j, Store<EntityStore> st, Vector3d piv, Vector3d[] mira, double conoJefe) {
        Vector3d n = nariz(piv);
        Blanco mejor = null;
        double mp = Double.MAX_VALUE;
        try {
            if (j.jefe != null && j.jefe.activo()) {
                if (j.jefe.aTiro()) {
                    Vector3d c = j.jefe.centro();
                    mp = puntos(n, c, mira, FIJAR_ALCANCE + 30, conoJefe);
                    mejor = mp < Double.MAX_VALUE ? new Blanco(c, true, null, null, null) : null;
                }
                for (Tiros.Tiro t : j.jefe.tiros.blancos()) {
                    Vector3d c = j.jefe.tiros.centro(t);
                    double pu = puntos(n, c, mira, FIJAR_ALCANCE, FIJAR_CONO);
                    if (pu < mp) {
                        mp = pu;
                        mejor = new Blanco(c, false, null, null, t);
                    }
                }
            }
            for (GlobosGoblin.Globo g : GlobosGoblin.vivos()) {
                Vector3d c = GlobosGoblin.centro(g);
                double pu = puntos(n, c, mira, FIJAR_ALCANCE, FIJAR_CONO);
                if (pu < mp) {
                    mp = pu;
                    mejor = new Blanco(c, false, g, null, null);
                }
            }
            if (j.asaltos != null) {
                for (Ref<EntityStore> g : j.asaltos.refsVivos()) {
                    TransformComponent tg = g.isValid() && g.getStore() == st ? st.getComponent(g, TransformComponent.getComponentType()) : null;
                    if (tg == null || st.getComponent(g, DeathComponent.getComponentType()) != null) {
                        continue;
                    }
                    Vector3d c = new Vector3d(tg.getPosition()).add(0, 1.0, 0);
                    double pu = puntos(n, c, mira, FIJAR_ALCANCE, FIJAR_CONO);
                    if (pu < mp) {
                        mp = pu;
                        mejor = new Blanco(c, false, null, g, null);
                    }
                }
            }
        } catch (Throwable fallo) {
            return mejor;
        }
        return mejor;
    }

    private static double puntos(Vector3d n, Vector3d c, Vector3d[] mira, double alcance, double cono) {
        if (c == null) {
            return Double.MAX_VALUE;
        }
        double dn = c.distance(n), ang = angulo(mira, c);
        return dn > alcance || ang > cono ? Double.MAX_VALUE : ang * 60 + dn * 0.1;
    }

    private static double angulo(Vector3d[] mira, Vector3d c) {
        Vector3d v = new Vector3d(c).sub(mira[0]);
        return Math.acos(Math.max(-1, Math.min(1, v.dot(mira[1]) / Math.max(1e-6, v.length()))));
    }

    static double desvio(UUID u, Vector3d w) {
        Piloto p = u == null ? null : PILOTOS.get(u);
        Juego j = Partida.P.activo;
        Vector3d piv = j == null ? null : j.tren.posicion();
        return p == null || piv == null || w == null ? Math.PI : angulo(p.timon.rayo(piv), w);
    }

    private static Vector3d boca(Vector3d piv, Vector3d hasta) {
        Vector3d mejor = Serpiente.girar(Diseno.x1() + 1.5, new Vector3d(piv.x + Diseno.x1() + 1.5 - Diseno.PIVOTE_X, piv.y + 2.2,
                piv.z + Diseno.ZC + 0.5 - Diseno.PIVOTE_Z), piv);
        double md = mejor.distanceSquared(hasta);
        for (int[] c : Jefe.canones()) {
            double gx = c[0] + 0.5;
            Vector3d b = Serpiente.girar(gx, new Vector3d(piv.x + gx - Diseno.PIVOTE_X, piv.y + 1.6 + Serpiente.dy(gx),
                    piv.z + c[1] + 0.5 - Diseno.PIVOTE_Z + Serpiente.dz(gx)), piv);
            double d = b.distanceSquared(hasta);
            if (d < md) {
                md = d;
                mejor = b;
            }
        }
        return mejor;
    }

    private static boolean solo(Piloto p) {
        return p.sinClicS >= (p.huboClic ? SIN_CLIC_OTRA_S : SIN_CLIC_S);
    }

    private static void disparoSolo(Juego j) {
        for (Iterator<Toque> it = TOQUES.iterator(); it.hasNext(); ) {
            Toque q = it.next();
            if (reloj >= q.cuando()) {
                it.remove();
                j.mundo.execute(() -> acierto(q.pr(), q.tono()));
            }
        }
        for (Piloto p : PILOTOS.values()) {
            if (!p.camara || !solo(p) || reloj < p.recarga || p.recargando) {
                continue;
            }
            if (!avisoSolo) {
                avisoSolo = true;
                disparoSolo = true;
                LOG.log(Level.INFO, "[OffTheRails] Nave: sin clics de " + p.pr.getUsername() + ": los cañones disparan solos al apuntar");
            }
            j.mundo.execute(() -> disparar(j, p, null, true));
        }
    }

    private static boolean ponerVuelo(Ref<EntityStore> ref, ComponentAccessor<EntityStore> st, PlayerRef pr) {
        try {
            MovementManager mm = st.getComponent(ref, MovementManager.getComponentType());
            MovementSettings s = mm == null ? null : mm.getSettings();
            if (s == null) {
                return false;
            }
            if (s.fly == FlyMode.Forced && Math.abs(s.horizontalFlySpeed - velH()) < 1e-3 && Math.abs(s.verticalFlySpeed - velV()) < 1e-3) {
                return false;
            }
            s.fly = FlyMode.Forced;
            s.horizontalFlySpeed = velH();
            s.verticalFlySpeed = velV();
            mm.update(pr.getPacketHandler());
            return true;
        } catch (Throwable fallo) {
            if (!avisoVuelo) {
                avisoVuelo = true;
                LOG.log(Level.WARNING, "[OffTheRails] Nave: no se pudo poner a volar al piloto", fallo);
            }
            return false;
        }
    }

    private static void quitarVuelo(Ref<EntityStore> ref, ComponentAccessor<EntityStore> st, PlayerRef pr) {
        try {
            MovementManager mm = st.getComponent(ref, MovementManager.getComponentType());
            if (mm == null) {
                return;
            }
            mm.refreshDefaultSettings(ref, st);
            mm.applyDefaultSettings();
            mm.update(pr.getPacketHandler());
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Nave: no se pudo quitar el vuelo a " + pr.getUsername(), fallo);
        }
    }

    private static boolean esperando(Piloto p) {
        try {
            TeleportAckTracker tr = p.pr.getTeleportAckTracker();
            return tr != null && !tr.isEmpty();
        } catch (Throwable fallo) {
            return false;
        }
    }

    private static boolean llegado(Piloto p, Vector3d q) {
        if (p.destino == null) {
            return true;
        }
        if (q.distanceSquared(p.destino) < 1.0 || System.currentTimeMillis() > p.destinoHasta) {
            p.destino = null;
            p.antes = null;
            return true;
        }
        return false;
    }

    private static boolean enviarA(Piloto p, Vector3d sitio, boolean forzar, Direction mirada) {
        try {
            TeleportAckTracker tr = p.pr.getTeleportAckTracker();
            if (tr == null || !Double.isFinite(sitio.x) || !Double.isFinite(sitio.y) || !Double.isFinite(sitio.z)) {
                return false;
            }
            long ahora = System.currentTimeMillis();
            if (!forzar && !tr.isEmpty() && ahora - p.ultimoEnvio < 1000) {
                return false;
            }
            Vector3d a = new Vector3d(sitio);
            int n = tr.queueTeleport(a);
            Direction d = mirada != null ? mirada : new Direction(0f, 0f, 0f);
            ClientTeleport paquete = new ClientTeleport((byte) n, mirada != null ? (short) 0 : SIN_ROTACION, (short) 0,
                    new ModelTransform(PositionUtil.toPositionPacket(a), d, new Direction(d.yaw, d.pitch, d.roll)), mirada != null, false);
            if (!p.pr.getPacketHandler().writePacket(paquete, true)) {
                tr.rollback(n);
                return false;
            }
            p.ultimoEnvio = ahora;
            p.destino = new Vector3d(a);
            p.destinoHasta = ahora + 1500;
            p.antes = null;
            return true;
        } catch (Throwable fallo) {
            if (!avisoVuelo) {
                avisoVuelo = true;
                LOG.log(Level.WARNING, "[OffTheRails] Nave: teletransporte del piloto", fallo);
            }
            return false;
        }
    }

    private static void medir(Piloto p, Vector3d q, float dt, Tren t) {
        if (p.antes != null && dt > 0) {
            double vx = (q.x - p.antes.x) / dt, vy = (q.y - p.antes.y) / dt, vz = (q.z - p.antes.z) / dt;
            if (Math.abs(vx) <= 40 && Math.abs(vy) <= 30 && Math.abs(vz) <= 30) {
                p.vel.x += (vx - p.vel.x) * 0.35;
                p.vel.y += (vy - p.vel.y) * 0.35;
                p.vel.z += (vz - p.vel.z) * 0.35;
                double[] r = p.red;
                double medio = 0.5 * VUELO_H;
                if (r != null && Math.hypot(vx, vz) > medio) {
                    boolean miente = !p.quieto && Math.hypot(r[0], r[2]) < 1 && Math.hypot(vx - t.velocidad * boostK, vz - t.navVZ) > medio;
                    p.cuadra = Math.max(-20, Math.min(20, p.cuadra + (miente ? -1 : 1)));
                }
            }
        }
        if (p.antes == null) {
            p.antes = new Vector3d(q);
        } else {
            p.antes.set(q);
        }
    }

    private static void tap(Piloto p) {
        double v = p.kz;
        int sg = v > TAP_ON ? 1 : v < -TAP_ON ? -1 : Math.abs(v) < TAP_OFF ? 0 : p.tapSg;
        if (sg != 0 && sg != p.tapSg) {
            if (sg == p.tapPulso && reloj - p.tapT <= TAP_S) {
                quiebroPedido = sg;
                p.tapPulso = 0;
            } else {
                p.tapPulso = sg;
                p.tapT = reloj;
            }
        }
        p.tapSg = sg;
    }

    static boolean girarTeclas() {
        invertir = !invertir;
        centrarCamara();
        return invertir;
    }

    static void centrarCamara() {
        for (Piloto p : PILOTOS.values()) {
            p.camara = false;
        }
    }

    private static double parar(double d) {
        return d <= 0 ? 0 : Math.sqrt(2 * SEG_FRENO * d) * 0.9;
    }

    private static double acercar(double v, double objetivo, double paso) {
        return v < objetivo ? Math.min(objetivo, v + paso) : Math.max(objetivo, v - paso);
    }

    private static boolean frena(double v, double objetivo) {
        return Math.abs(objetivo) < Math.abs(v) - 1e-9 || objetivo * v < 0;
    }

    private static double eje(double v) {
        double m = Math.abs(v);
        return m < MUERTA ? 0 : Math.signum(v) * Math.min(1, (m - MUERTA) * GANANCIA);
    }

    private static double respuesta(double pedida, double v, float dt) {
        boolean pide = Math.abs(pedida) > Math.abs(v) + 0.05 && Math.signum(pedida) != -Math.signum(v);
        return 1 - Math.exp(-dt / (pide ? TAU_PEDIR : TAU_SOLTAR));
    }

    private static double margen(double d) {
        return Math.max(0, d) * 2.5;
    }

    private static void particula(String id, Vector3d donde, float escala, Store<EntityStore> st) {
        try {
            ParticleUtil.spawnParticleEffect(id, donde, 0f, 0f, 0f, escala, Efectos.dura(id), st);
        } catch (Throwable ignorado) {
        }
    }

    private static void sonar(String id, Vector3d donde, float vol, float tono, Store<EntityStore> st) {
        int i = SONIDOS.computeIfAbsent(id, n -> SoundEvent.getAssetMap().getIndex(n));
        if (i < 0) {
            return;
        }
        try {
            float k = Mezcla.deja(id, null);
            if (k > 0) {
                SoundUtil.playSoundEvent3d(i, SoundCategory.SFX, donde.x, donde.y, donde.z, vol * k, tono, st);
            }
        } catch (Throwable ignorado) {
        }
    }

    private static void acierto(PlayerRef pr, float tono) {
        Aros.a1(pr, S_ACIERTO, 1f, tono);
    }

    static void avisar(Juego j) {
        Mando m = j.tren.mando;
        if (m.naveAvisada || !modo(j) || j.estado != Juego.Estado.MARCHA || !m.espacioAvisado) {
            return;
        }
        m.naveAvisada = true;
        Cubi.comentar(j.mundo, "nave", T.r("hstren.cubi.nave"), "GiroEntero", false);
    }

    static String resumen() {
        StringBuilder quien = new StringBuilder();
        for (Piloto p : PILOTOS.values()) {
            quien.append(quien.length() == 0 ? "" : ", ").append(p.pr.getUsername()).append(" ").append(p.balas).append("/").append(BALAS)
                    .append(p.recargando ? " reloading" : "").append(GUARDADOS.containsKey(p.pr.getUuid()) ? " invisible" : "")
                    .append("; ").append(p.timon.resumen()).append("; keys ").append(porRed(p) ? "from packets" : "from body");
        }
        return PILOTOS.size() + " piloting [" + quien + "], " + A_PIE.size() + " on foot; piloted " + (int) pilotado + " s, " + tomas
                + " boardings; wishMovement " + (intenciones > 0 ? "yes (" + intenciones + ")" : "no")
                + "; clicks " + clics + " (" + cadenas + " chained)" + (disparoSolo ? " -> auto fire" : "") + "; shots " + disparos + ", hits " + aciertos
                + String.format(java.util.Locale.ROOT, "; heading z %+.1f y %+.1f, keys z %+.1f y %+.1f b/s", rumboZ, rumboY, teclaZ, teclaY)
                + "; boost x" + String.format(java.util.Locale.ROOT, "%.2f", boostK) + " (" + boosts + " running, " + esquivas + " dodges"
                + (reloj < boostListo ? ", recharging" : ", ready") + ")"
                + "; flight (dodges " + quiebros + ", moved ahead " + hops + ", leash " + correas + ", flight restored " + vuelos
                + ")" + (invertir ? "; keys inverted" : "") + "; camera " + vista + ", chains " + TIPOS + ", locked " + (fijado == null ? "nothing" : fijado.jefe() ? "boss" : fijado.globo() != null ? "critter" : fijado.tiro() != null ? "boss shot" : "goblin");
    }
}
