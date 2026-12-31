package com.hubsocial.tren;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.SystemGroup;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.protocol.packets.interface_.UpdateBossBar;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.entity.Frozen;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.modules.entity.component.HealthRegenState;
import com.hypixel.hytale.server.core.modules.entity.component.IgnoreDisableNPCIncomingDamage;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.modules.entitystats.modifier.Modifier;
import com.hypixel.hytale.server.core.modules.entitystats.modifier.StaticModifier;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.ParticleUtil;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.NPCPlugin;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Jefe {
    static final String ROL = "Goblin_Gobliterator_Phase1";
    static final String MODELO = "HS_Tren_Gobliterator_Cohete";
    static final String MODELO_2 = "HS_Tren_Gobliterator_Cohete_2";
    static final String MODELO_3 = "HS_Tren_Gobliterator_Cohete_3";
    static final String ANIMS = "Goblin_Gobliterator";
    static final String NOMBRE = "Gobliterator";
    static final String CANON = "HS_Tren_Canon";
    static final String PALANCA = "HS_Tren_Palanca";
    static final String P_CARGA = "Gobliterator_State_Charging", P_IMPACTO_CANON = "Gobliterator_Cannon_Hit";
    static final String P_EXPLOSION = "Explosion_Medium", P_BOCA = "Explosion_Small", P_LANZA = "Goblin_Launcher_Launch";
    static final String P_AVERIA = "Gobliterator_State_Breakdown", P_FASE = "Gobliterator_Transition_Phase2", P_FASE3 = "Gobliterator_Transition_Phase3";
    static final String P_CONO = "Gobliterator_Saw_Charge_Cone", P_REVIENTA = "Gobliterator_Self_Destruct_Explosion";
    static final String FX_ESCUDO = "HS_Tren_Jefe_Escudo", FX_MOTOR = "Goblin_Gobliterator_Engine", FX_CARGA = "HS_Tren_Jefe_Carga",
            FX_AVERIA = "HS_Tren_Jefe_Averia";
    static final String S_CANON = "SFX_Weapon_Goblin_Cannon_Fire", S_GOLPEADO = "SFX_Gobliterator_Hit", S_REBOTE = "HS_Tren_SFX_Hierro";
    static final String S_COHETES_PRE = "SFX_Gobliterator_Rocket_Barrage_Pre", S_COHETES = "SFX_Gobliterator_Rocket_Barrage_Fire";
    static final String S_EXPLOSION = "SFX_Gobliterator_Rocket_Barrage_Explosion";
    static final String S_FIJA = "SFX_Ability_Charged_Shot_Charge", S_LANZA = "SFX_Ability_Charged_Shot_Launch";
    static final String S_EMBISTE = "SFX_Gobliterator_Saw_Charge_Launch";
    static final String S_CUERNO = "SFX_Gobliterator_Arena_Horn", S_FASE = "SFX_Gobliterator_Phase_Transition_1_A";
    static final String S_AVERIA = "SFX_Gobliterator_Control_Loss_A", S_MUERTE = "SFX_Gobliterator_Death";
    static final String S_EMPUJA = Escena.CINE + "Empuja";
    static final String S_LASER_CARGA = "SFX_Gobliterator_Flamethrower_Charging";
    static final String S_RISA = "SFX_Goblin_Lobber_VO_Cackle", S_BURLA = "SFX_Goblin_Lobber_VO_Taunt", S_GRITO = "SFX_Goblin_Pilot_Fall_Scream";

    static final float VIDA_BASE = 1.2f;
    static final double FASE2 = 0.72, FASE3 = 0.50;
    static final double FASE_MIN = 38, AYUDA_DESDE = 35, AYUDA_S = 20, FASE_TOPE = 52;
    static final double REPARTO = 0.9;
    static final double VEL_JEFE = 12, VEL_TURBO = 18, ARRANCA = 10, FRENADA = 8, TURBO_DURA = 2, TURBO_RECARGA = 5;
    static final double CANON_DANO = 0.015, NAVE_DANO = 0.0025, NAVE_CRITICO = 1.6, COHETE_DANO = 0.027;
    static final double CHOQUE_DANO = 0.04;
    static final double CANON_RECARGA = 2.0, CANON_VUELO = 0.45, NAVE_VUELO = 0.25;
    static final double COHETE_CADA = 0.5;
    static final int MAX_CANONES = 6;

    static int[][] canones() {
        int[][] c = Fases.actual().canones;
        int[][] g = new int[c.length][];
        for (int i = 0; i < c.length; i++) {
            g[i] = new int[]{Fases.gx(c[i][0]), Fases.gz(c[i][1])};
        }
        return g;
    }
    static final String P_ESTELA = "Impact_Fire";
    static final int REINICIO_VICTORIA = 45;
    static final double BOTIN_TRAS = 30;
    static final int RESCATES = 1;
    static final int SIN_ROL_MAX = 20;
    static final double K = 4.5;
    static final double PECHO = 2.5 * K;
    private static final float DE_CARA = (float) (Math.PI / 2);
    static final double LEJOS = 38, CERCA = 19, CERCA_3 = 32;
    private static final double MUELLE = 2.5, MUELLE_SIGUE = 5, MUELLE_LLEGA = 1.9;

    static final double DANO_COHETE = 12, DANO_BARRIL = 13, DANO_BUSCADOR = 16, DANO_EMBESTIDA = 26;
    static final double VEL_COHETE = 25, VEL_BARRIL = 16, VEL_BUSCADOR = 21, VEL_DORADO = 17, VEL_CAIDO = 9, VEL_EMBESTIDA = 55;
    static final int CARRILES = 6;
    static final double PASO_MURO = 6.5;
    static final double SIGUE_S = 1.2, FIJA_S = 0.75, VUELVE_S = 1.7, EMBISTE = 8.5, EMBISTE_CASI = 12;
    static final double LASER_AVISO = 1.5, LASER_BARRE = 1.2, DANO_LASER = 18, LASER_RADIO = 3.3, LASER_CASI = 2.2;
    static final double DUELO_CARGA = 1.6, DUELO_JEFE = 0.20, DUELO_CANSA = 12, DUELO_CLIC = 0.05, DUELO_PULSADO = 1, DANO_DUELO = 12,
            DUELO_MIRA = 0.13, DUELO_SIN_MIRA = 0.35, DUELO_TOPE = 0.33;
    static final double[] RESPIRO = {0.9, 0.7, 0.45};
    static final double TANDA_CADA = 2.2;
    static final int TANDAS = 3;
    static final double SIN_FUELLE_S = 9, MAREADO_S = 7, ENTERO_S = 5;
    static final double SUELTO_MIRA = 0.065;
    static final int SUELTO_VIDA = 6;
    static final double CURA_DORADO = 10;
    static final double REMATE_S = 2.8;

    enum Acto { ESQUIVA, COGE, A_TIRO }

    enum Patron { RAFAGA, MURO, MINAS, LASER, BUSCADORES, EMBESTIDA }

    private static final Registro LOG = Registro.R;
    private static final String MOD_VIDA = "hs_tren_jefe";
    private static final Map<String, Integer> SONIDOS = new ConcurrentHashMap<>();

    private record Evento(double t, Consumer<Jefe> accion, boolean delJugador) {
        Evento(double t, Consumer<Jefe> accion) {
            this(t, accion, false);
        }
    }

    private void cortarAtaques() {
        eventos.removeIf(e -> !e.delJugador());
    }

    private final Juego j;
    int fase;
    private Ref<EntityStore> ref;
    private boolean preparado, muerto, derrota, hiriendo;
    private float vidaFrac = 1f;
    volatile int faseForzada;
    volatile Acto actoForzado;
    volatile Patron patronForzado;
    volatile boolean dueloForzado;
    private double reloj, hudSig, turboHasta, turboListo;
    private final List<Evento> eventos = new ArrayList<>();
    private final double[] recargaCanon = new double[MAX_CANONES];

    private Acto acto = Acto.ESQUIVA;
    private final ArrayDeque<Patron> bolsa = new ArrayDeque<>();
    private final Set<Patron> vistos = EnumSet.noneOf(Patron.class);
    private int vuelta;
    private double tFase;
    private boolean estampado;
    private double respingo;
    private final Entidades.Ent[] sueltos = new Entidades.Ent[2];
    private final int[] sueltosVida = new int[2];
    private double actoT;
    private float actoVida = 1f;
    private int tocados, criticos;
    private final int[] actoCuenta = new int[6];
    private double guionSig, cineHasta, tiroHasta, humoSig, coheteSig;
    private boolean llegado, escudo;
    private boolean avisoEscudo, avisoLleno;
    private Embestida emb;
    private Barrido las;
    private final Laser.Haz haz = new Laser.Haz();
    private Duelo duelo;
    private final Laser.Choque choque = new Laser.Choque();
    private double remate = -1;
    final Tiros tiros;
    int cogidos, devueltos, esquivados;

    private final Vector3d r = new Vector3d(), vr = new Vector3d();
    private Vector3d pos;
    private Vector3d quieto;
    private float yaw = DE_CARA, pitch, roll;
    private double nacido;

    private int intentos, sinRol;
    private int rescates = RESCATES;
    private boolean todosCaidos;
    private final Map<UUID, String> barraUltima = new ConcurrentHashMap<>();
    private int barraId = -1;
    private Vector3d piv;
    private Store<EntityStore> st;

    private static final class Embestida {
        int paso;
        double t, y, z, sigue, fija;
        boolean juzgada;
        Vector3d desde;
    }

    private static final class Barrido {
        int paso, quedan, marcados;
        boolean fila, juzgado;
        double t, y0, z0, y1, z1, y, z, minima, aviso;

        void apunta(double u) {
            y = y0 + (y1 - y0) * u;
            z = z0 + (z1 - z0) * u;
        }
    }

    private static final class Duelo {
        int paso;
        double t, lleva, u, ve, fuerza, chispa, tiembla;
    }

    Jefe(Juego j) {
        this.j = j;
        tiros = new Tiros(this, j);
    }

    boolean activo() {
        return fase >= 1 && fase <= 3;
    }

    boolean trenParado() {
        return fase >= 4;
    }

    boolean aTiro() {
        return activo() && (fase == 3 ? presentado && reloj >= cineHasta : acto == Acto.A_TIRO && llegado) && remate < 0 && duelo == null
                && ref != null && ref.isValid();
    }

    boolean embistiendo() {
        return emb != null && emb.paso >= 2;
    }

    int cohetes() {
        return tiros.guardados();
    }

    void iniciar() {
        if (fase != 0) {
            return;
        }
        fase = 1;
        reloj = 0;
        eventos.clear();
        j.asaltos.limpiar();
        j.tren.pedirCanones();
        presentado = false;
        j.vidaTren.llenar();
        Efectos.silbato(j.tren, j.mundo);
        Cubi.comentar(j.mundo, "jefe1", T.r("hstren.cubi.jefe1"), "Ups", true);
    }

    private boolean presentado;

    private void presentar(Vector3d p, Store<EntityStore> store) {
        presentado = true;
        cine(CARA_S - CARA_ANTES + GRUA_S);
        entrar(Acto.ESQUIVA, true);
        j.titularTodos(T.r("hstren.jefe.aparece"), T.r("hstren.jefe.aparece.sub"));
        j.encolar(T.r("hstren.jefe.controles"), T.r("hstren.jefe.controles.sub"));
        Escena.suena(j, "Jefe_Llega", 1f, 1f);
        Escena.temblar(j, "Impact_Strong");
        particula(P_FASE, pos, 2.4f);
        gesto("Alerted");
        Vector3d q = rel(p);
        double[][] caras = {{-4.5, 1.2, -2.2, -2.6, 2.6, -1.2}, {-4.5, 1.2, 2.2, -2.6, 2.6, 1.2}, {-4, 3.4, -1.6, -2.8, 3.2, -0.8}};
        for (double[] o : caras) {
            Vector3d[] ruta = {new Vector3d(q).add(o[0] * K, o[1] * K, o[2] * K), new Vector3d(q).add(o[3] * K, o[4] * K, o[5] * K)};
            if (libre(p, ruta, CARA_S)) {
                Planos.corte(j, store, new Planos.Corte("jefe: cara", CARA_S, ruta, new Vector3d[]{new Vector3d(q).add(0, 2.4 * K, 0),
                        new Vector3d(q).add(0, 3.2 * K, 0)}, null, true, 52f, 62f, 0.10f, -0.03f, 0.22, 0.02, false, false));
                break;
            }
        }
        Escena.en(CARA_S - CARA_ANTES, jg -> {
            if (jg.jefe == this) {
                grua("jefe: grua", -2.5 * K, 3 * K, -5 * K);
            }
        });
    }

    private void grua(String nombre, double dx, double dy, double dz) {
        Vector3d p = j.tren.posicion();
        if (p == null || pos == null || st == null || !activo()) {
            return;
        }
        Vector3d q = rel(p), d = new Vector3d(q).add(0, PECHO, 0);
        Vector3d[] fin = Nave.poseCamara(j, p, new Vector3d(p).add(d));
        Vector3d desde = new Vector3d(q).add(dx, dy, dz);
        Vector3d alto = new Vector3d(desde).lerp(fin[0], 0.5);
        alto.y = Math.max(desde.y, fin[0].y) + 1.5;
        Vector3d[] ruta = {desde, alto, fin[0]};
        if (!libre(p, ruta, GRUA_S)) {
            return;
        }
        Vector3d lejos = new Vector3d(fin[1]).sub(fin[0]).normalize().mul(d.distance(fin[0])).add(fin[0]);
        Planos.corte(j, st, new Planos.Corte(nombre, GRUA_S, ruta, new Vector3d[]{d, new Vector3d(d), lejos}, null, true,
                58f, Nave.CAM_FOV, -0.08f, 0f, 0.06, 0, true, Nave.modo(j)));
    }

    private static final double CARA_S = 2.2, CARA_ANTES = 0.3, GRUA_S = 2.4;

    private Vector3d rel(Vector3d p) {
        return new Vector3d(pos).sub(p);
    }

    private boolean libre(Vector3d p, Vector3d[] ruta, double dura) {
        Vector3d[] m = new Vector3d[ruta.length];
        for (int i = 0; i < m.length; i++) {
            m[i] = new Vector3d(ruta[i]).add(p);
        }
        return Planos.libreEnViaje(j, m, j.tren.velocidad * dura);
    }

    private void cine(double s) {
        cineHasta = reloj + s;
        guionSig = cineHasta + 1;
        quieto = piv == null || pos == null ? null : rel(piv);
        j.vidaTren.esquivar(s + 0.6);
    }

    private void gesto(String anim) {
        try {
            AnimationUtils.playAnimation(ref, AnimationSlot.Action, anim, ref.getStore());
        } catch (Throwable ignorado) {
        }
    }

    double velocidad(double actual, double velocidadForzada, float dt) {
        double quiere = !activo() ? 0 : reloj < turboHasta ? VEL_TURBO : VEL_JEFE;
        if (velocidadForzada >= 0) {
            quiere = Math.min(quiere, velocidadForzada);
        }
        return actual < quiere ? Math.min(quiere, actual + ARRANCA * dt) : Math.max(quiere, actual - FRENADA * dt);
    }

    void activarTurbo(PlayerRef pr) {
        PlayerRef avisa = pr != null && !Nave.pilotando(pr.getUuid()) ? pr : null;
        if (!activo()) {
            if (avisa != null) {
                Juego.titulo(avisa, T.r("hstren.jefe.palanca"), T.r("hstren.jefe.palanca.sub"), false);
            }
            return;
        }
        if (reloj < turboListo) {
            if (avisa != null) {
                Juego.titulo(avisa, T.r("hstren.jefe.turboRecargando"), T.r("hstren.jefe.turboRecargando.sub", "n", (int) Math.ceil(turboListo - reloj)), false);
            }
            return;
        }
        turboHasta = reloj + TURBO_DURA;
        turboListo = reloj + TURBO_RECARGA;
        Efectos.turbo(j.tren, j.mundo);
    }

    void paso(Vector3d p, float dt, boolean segundo, Store<EntityStore> store) {
        if (fase == 0) {
            return;
        }
        piv = p;
        st = store;
        reloj += dt;
        for (int i = 0; i < recargaCanon.length; i++) {
            recargaCanon[i] = Math.max(0, recargaCanon[i] - dt);
        }
        tiros.pasoFuegos(store, dt);
        if (fase == 4) {
            quitarBarra();
            return;
        }
        if (reloj >= hudSig) {
            hudSig = reloj + (duelo != null ? 0.1 : 0.25);
            barraVanilla();
        }
        if (ref == null || !ref.isValid()) {
            ref = null;
            preparado = false;
            soltarLaser();
            soltarDuelo();
            soltarEmbestida();
            quitarSueltos();
            tiros.despejar(store);
            if (segundo) {
                aparecer(p, store);
            }
            return;
        }
        if (store.getComponent(ref, DeathComponent.getComponentType()) != null) {
            victoria(store);
            return;
        }
        if (!preparado) {
            if (segundo) {
                preparar(store);
            }
            volar(dt);
            return;
        }
        leerVida(store);
        if (!presentado) {
            volar(dt);
            if (new Vector3d(r).sub(sitio()).length() < 5 || reloj - nacido > 3.5) {
                presentar(p, store);
            }
            return;
        }
        if (remate >= 0) {
            reventando(dt, store);
            return;
        }
        if (dueloForzado && reloj >= cineHasta) {
            dueloForzado = false;
            if (duelo == null) {
                empezarDuelo(store);
            }
        }
        if (duelo != null) {
            chocar(dt, store);
            volar(dt);
            tiros.paso(store, p, dt);
            if (segundo) {
                revisarCaidos(store);
            }
            return;
        }
        int objetivo = vidaFrac <= FASE3 + 0.004 ? 3 : vidaFrac <= FASE2 + 0.004 ? 2 : 1;
        if (objetivo > fase && emb == null) {
            cambiarFase(objetivo, store);
        } else if (fase == 3 && vidaFrac <= 0.004) {
            empezarDuelo(store);
            return;
        }
        if (!eventos.isEmpty()) {
            List<Evento> listos = new ArrayList<>();
            Iterator<Evento> it = eventos.iterator();
            while (it.hasNext()) {
                Evento e = it.next();
                if (e.t() <= reloj) {
                    it.remove();
                    listos.add(e);
                }
            }
            for (Evento e : listos) {
                try {
                    e.accion().accept(this);
                } catch (Throwable fallo) {
                    LOG.log(Level.WARNING, "[OffTheRails] Jefe: fallo en un ataque", fallo);
                }
            }
        }
        if (reloj >= cineHasta) {
            tFase += dt;
        }
        humear();
        guion(store);
        embestir(dt, store);
        barrer(dt, store);
        volar(dt);
        tiros.paso(store, p, dt);
        if (segundo) {
            revisarCaidos(store);
        }
    }

    private double principioFase() {
        return fase <= 1 ? 1 : fase == 2 ? FASE2 : FASE3;
    }

    private double sueloVuelta() {
        int n = fase <= 1 ? 2 : 3;
        return vuelta >= n ? finFase() : principioFase() - (principioFase() - finFase()) * Math.max(1, vuelta) / n;
    }

    private double suelo() {
        return Math.max(sueloVuelta(), finFase() + (principioFase() - finFase()) * (1 - tFase / FASE_MIN));
    }

    private double finFase() {
        return fase <= 1 ? FASE2 : fase == 2 ? FASE3 : 0;
    }

    private boolean enSuelo() {
        return vidaFrac <= sueloVuelta() + 0.002;
    }

    private double ayuda() {
        return 1 + 3 * Math.max(0, Math.min(1, (tFase - AYUDA_DESDE) / AYUDA_S));
    }

    private double reparto() {
        return 1 + REPARTO * (jugadores() - 1);
    }

    private double respiro() {
        return RESPIRO[Math.max(0, Math.min(2, fase - 1))];
    }

    private void apuntar() {
        int[] n = {tocados, criticos, cogidos, devueltos, esquivados, j.vidaTren.recibidos()};
        if (vuelta > 0 && reloj - actoT > 0.2) {
            LOG.log(Level.INFO, String.format(java.util.Locale.ROOT, "[OffTheRails] Jefe: fase %d vuelta %d %s: %.1f s; vida %.1f -> %.1f %%; cañonazos %d (%d al pecho),"
                            + " dorados cogidos %d, devueltos %d; esquivados %d, golpes al tren %d; fase %.0f s, ayuda x%.1f", fase, vuelta, duelo != null ? "DUELO" : acto,
                    reloj - actoT, actoVida * 100, vidaFrac * 100, n[0] - actoCuenta[0], n[1] - actoCuenta[1], n[2] - actoCuenta[2], n[3] - actoCuenta[3],
                    n[4] - actoCuenta[4], n[5] - actoCuenta[5], tFase, ayuda()));
        }
        System.arraycopy(n, 0, actoCuenta, 0, n.length);
        actoT = reloj;
        actoVida = vidaFrac;
    }

    private boolean lanzando() {
        for (Evento e : eventos) {
            if (!e.delJugador()) {
                return true;
            }
        }
        return false;
    }

    private boolean lanzandoJugador() {
        for (Evento e : eventos) {
            if (e.delJugador()) {
                return true;
            }
        }
        return false;
    }

    private void guion(Store<EntityStore> store) {
        if (reloj < cineHasta) {
            return;
        }
        Acto pide = actoForzado;
        if (pide != null) {
            actoForzado = null;
            cortarAtaques();
            soltarEmbestida();
            tiros.despejar(store);
            entrar(pide, false);
            Patron con = patronForzado;
            patronForzado = null;
            if (con != null) {
                bolsa.clear();
                bolsa.add(con);
            }
            return;
        }
        switch (acto) {
            case ESQUIVA -> {
                if (fase == 3 && vuelta < 3 && enSuelo()) {
                    escalon();
                    entrar(Acto.ESQUIVA, false);
                } else if (emb != null || las != null || lanzando() || tiros.peligro()) {
                    guionSig = Math.max(guionSig, reloj + respiro());
                } else if (reloj >= guionSig) {
                    if (!bolsa.isEmpty()) {
                        lanzar(bolsa.poll());
                    } else if (fase < 3) {
                        entrar(fase == 1 ? Acto.COGE : Acto.A_TIRO, false);
                    } else if (tFase > FASE_TOPE) {
                        reventon();
                    } else {
                        entrar(Acto.ESQUIVA, false);
                    }
                }
            }
            case COGE -> {
                if (reloj >= guionSig && !lanzando() && !tiros.dorados() && !tiros.peligro()) {
                    entrar(Acto.A_TIRO, false);
                }
            }
            case A_TIRO -> averiado();
        }
    }

    private void ataques() {
        bolsa.clear();
        switch (fase) {
            case 1 -> bolsa.addAll(vuelta <= 1 ? List.of(Patron.LASER, Patron.RAFAGA) : vuelta == 2 ? List.of(Patron.MURO, Patron.MINAS) : alAzar(2));
            case 2 -> {
                if (vuelta >= 2) {
                    bolsa.add(vuelta % 2 == 0 ? Patron.MINAS : Patron.BUSCADORES);
                }
                bolsa.add(Patron.EMBESTIDA);
            }
            default -> bolsa.addAll(vuelta <= 1 ? List.of(Patron.RAFAGA, Patron.MURO, Patron.LASER)
                    : vuelta == 2 ? List.of(Patron.MURO, Patron.MINAS, Patron.LASER) : alAzar(3));
        }
    }

    private static List<Patron> alAzar(int n) {
        List<Patron> l = new ArrayList<>(List.of(Patron.RAFAGA, Patron.MURO, Patron.MINAS, Patron.LASER));
        Collections.shuffle(l, ThreadLocalRandom.current());
        return l.subList(0, n);
    }

    private void entrar(Acto a, boolean callado) {
        apuntar();
        acto = a;
        llegado = false;
        guionSig = Math.max(guionSig, reloj + (fase == 3 ? 0.3 : 0.8));
        switch (a) {
            case ESQUIVA -> {
                vuelta++;
                ataques();
                Entidades.efecto(st, ref, FX_AVERIA, false);
                if (fase == 3) {
                    escudo(false);
                    colgarSueltos();
                    return;
                }
                escudo(true);
                quitarSueltos();
                if (!callado) {
                    animar("MechanicalBreakdownRecovery");
                    Aros.a2(j, S_BURLA, 1f, 0.8f);
                    if (fase == 1 && vuelta == 2) {
                        j.titularTodosPeq(T.r("hstren.jefe.acto.esquiva"), T.r("hstren.jefe.acto.esquiva.sub"));
                    }
                }
            }
            case COGE -> {
                escudo(true);
                animar("TrashThrowTaunt");
                Aros.a2(j, S_RISA, 1f, 0.8f);
                j.titularTodosPeq(T.r("hstren.jefe.acto.coge"), T.r("hstren.jefe.acto.coge.sub"));
                soltarDorados();
            }
            case A_TIRO -> {
                animar("MechanicalBreakdownEntry");
                Aros.a2(j, S_AVERIA, 1f, 1f);
                Entidades.efecto(st, ref, FX_AVERIA, true);
            }
        }
    }

    private void averiado() {
        double dura = fase != 2 ? SIN_FUELLE_S : estampado ? MAREADO_S : ENTERO_S;
        if (!llegado) {
            if (r.x - morro() - CERCA > 6 && reloj < guionSig + 2.5) {
                return;
            }
            llegado = true;
            escudo(false);
            tiroHasta = reloj + dura;
            coheteSig = 0;
            animar("MechanicalBreakdownLoop");
            Aros.a2(j, Aros.S_HECHO, 1f, 1f);
            j.titularTodosPeq(T.r("hstren.jefe.acto.atiro"), T.r(tiros.guardados() > 0 ? "hstren.jefe.acto.atiro.sub" : "hstren.jefe.acto.atiro.vacio"));
            if (fase >= 2 || vuelta >= 2) {
                colgarSueltos();
            }
            if (fase >= 2) {
                for (int i = 0; i < (estampado ? 3 : 1); i++) {
                    double lado = (i % 2 == 0 ? 1 : -1) * azar(6, 10);
                    en(0.8 + 1.6 * i, jf -> jf.caido(jf.boca(jf.r.z + lado), lado));
                }
            }
            return;
        }
        if (enSuelo() && reloj >= tiroHasta - dura + 3) {
            if (vidaFrac > finFase() + 0.004) {
                escalon();
                entrar(Acto.ESQUIVA, false);
            }
            return;
        }
        if (reloj >= tiroHasta && (tiros.enVuelo() == 0 && !lanzandoJugador() || reloj >= tiroHasta + 1.5)) {
            if (tFase > FASE_TOPE) {
                reventon();
            } else {
                entrar(Acto.ESQUIVA, false);
            }
        }
    }

    private void caido(Vector3d b, double lado) {
        Vector3d c = cabeza();
        double[] q = dentro(c.y + azar(-1.5, 1.5), c.z + lado);
        particula(P_LANZA, mundoDe(b), 1.5f);
        tiros.dorado(st, b, q[0], q[1], VEL_CAIDO);
    }

    private void escalon() {
        Vector3d w = centro();
        particula(P_EXPLOSION, w, 4f);
        Aros.a2(j, Tiros.S_BARRIL, 1f, 0.9f);
        Aros.a2(j, S_GRITO, 0.9f, 0.85f);
        tiros.piezas(st, mundoDe(boca(ThreadLocalRandom.current().nextBoolean() ? 99 : -99)), 3);
        tocado(34);
        if (las == null) {
            gesto("Hurt");
        }
    }

    private void reventon() {
        LOG.log(Level.INFO, "[OffTheRails] Jefe: fase " + fase + " a los " + Math.round(tFase) + " s: le revienta un cohete suyo y pasa");
        particula(Tiros.P_BARRIL, mundoDe(boca(99)), 1.6f);
        escalon();
        ponerVida(finFase());
    }

    private void tocado(double v) {
        if (emb == null) {
            vr.x += v;
            respingo = Math.min(1.4, respingo + v / 34);
        }
    }

    private void queja() {
        if (las != null || emb != null || acto != Acto.A_TIRO && lanzando()) {
            return;
        }
        gesto("Hurt");
        eventos.add(new Evento(reloj + 0.5, jf -> {
            if (jf.acto == Acto.A_TIRO && jf.llegado) {
                jf.animar("MechanicalBreakdownLoop");
            }
        }, true));
    }

    private void humear() {
        boolean averia = acto == Acto.A_TIRO && llegado;
        double cada = averia ? 0.9 : fase == 3 ? 0.7 : vidaFrac < (1 + FASE2) / 2 + 0.01 ? 1.6 : 0;
        if (cada <= 0 || reloj < humoSig || embistiendo()) {
            return;
        }
        humoSig = reloj + cada;
        particula(P_AVERIA, mundo(r.x + 0.9 * K, r.y + 3.9 * K, r.z), averia || fase == 3 ? 1.2f : 0.9f);
        if (fase == 3) {
            particula(P_ESTELA, mundo(r.x + 0.6 * K, r.y + azar(2.2, 4) * K, r.z + azar(-1.6, 1.6) * K), 1.8f);
        }
    }

    private Vector3d suelto(int i) {
        double lado = i == 0 ? 1 : -1;
        return new Vector3d(r).add(-0.5 * K, 3.1 * K + 0.25 * Math.sin(reloj * 17 + i), lado * 2.2 * K);
    }

    private void colgarSueltos() {
        for (int i = 0; i < sueltos.length; i++) {
            if (sueltos[i] == null) {
                sueltos[i] = Entidades.crear(st, Entidades.modelo(Tiros.M_LISTO, 5.5f), mundoDe(suelto(i)), DE_CARA, 1f, false, null);
                Entidades.efecto(st, sueltos[i], Tiros.FX_DORADO, true);
            }
            sueltosVida[i] = SUELTO_VIDA;
        }
    }

    private void quitarSueltos() {
        for (int i = 0; i < sueltos.length; i++) {
            Entidades.quitar(sueltos[i]);
            sueltos[i] = null;
        }
    }

    private int apuntaSuelto(Ref<EntityStore> tirador) {
        PlayerRef pr = tirador == null || !tirador.isValid() || st == null ? null : st.getComponent(tirador, PlayerRef.getComponentType());
        int cual = -1;
        double d = SUELTO_MIRA;
        for (int i = 0; pr != null && i < sueltos.length; i++) {
            double a = sueltos[i] == null ? 9 : Nave.desvio(pr.getUuid(), mundoDe(suelto(i)));
            if (a < d) {
                d = a;
                cual = i;
            }
        }
        return cual;
    }

    private void golpeSuelto(int i) {
        if (sueltos[i] == null || --sueltosVida[i] > 0) {
            return;
        }
        Vector3d b = suelto(i);
        Entidades.quitar(sueltos[i]);
        sueltos[i] = null;
        particula(P_BOCA, mundoDe(b), 2f);
        Aros.a2(j, S_COHETES, 0.9f, 1.2f);
        caido(b, i == 0 ? 9 : -9);
        tocado(8);
    }

    private void escudo(boolean on) {
        if (escudo == on || ref == null || st == null) {
            return;
        }
        escudo = on;
        Entidades.efecto(st, ref, FX_ESCUDO, on);
    }

    private void en(double s, Consumer<Jefe> que) {
        eventos.add(new Evento(reloj + s, que));
    }

    private void soltarDorados() {
        for (int i = 0; i < TANDAS; i++) {
            int n = i;
            en(0.6 + TANDA_CADA * i, jf -> {
                Vector3d c = jf.cabeza();
                double libre = c.z > 0 ? -1 : 1;
                jf.animar("CannonShoot");
                Aros.a2(jf.j, S_COHETES, 0.8f, 1.15f);
                if (vuelta == 1 && n < 2) {
                    jf.oro(c.y, c.z + (n == 0 ? 4 : 11) * libre);
                    return;
                }
                double y = c.y + azar(-2, 2);
                jf.oro(y, c.z - 10 * libre);
                jf.oro(y, c.z + 14 * libre);
                jf.oro(y, c.z + 17.5 * libre);
            });
            if (vuelta >= 2 && i == 1) {
                en(1.5 + TANDA_CADA * i, jf -> {
                    Vector3d c = jf.cabeza();
                    double[] d = jf.dentro(c.y, c.z);
                    jf.rojo(d[0], d[1], VEL_COHETE * 0.8);
                });
            }
        }
    }

    private void oro(double y, double z) {
        double[] q = dentro(y, z);
        Vector3d b = boca(q[1]);
        particula(P_LANZA, mundoDe(b), 1.5f);
        tiros.dorado(st, b, q[0], q[1], VEL_DORADO);
    }

    private void lanzar(Patron q) {
        boolean nuevo = vistos.add(q);
        if (nuevo) {
            String k = "hstren.jefe.p." + q.name().toLowerCase(java.util.Locale.ROOT);
            j.titularTodosPeq(T.r(k), T.r(k + ".sub"));
        }
        switch (q) {
            case RAFAGA -> {
                animar("CannonCharge");
                carga();
                int cuantos = nuevo ? 3 : fase == 3 ? 5 : 4;
                for (int i = 0; i < cuantos; i++) {
                    en((nuevo ? 1.5 : 1) + 0.7 * i, jf -> {
                        jf.animar("CannonShoot");
                        Vector3d c = jf.cabeza();
                        double[] d = jf.dentro(c.y, c.z);
                        jf.rojo(d[0], d[1], VEL_COHETE);
                        Aros.a2(jf.j, S_COHETES, 1f, 1f);
                    });
                }
            }
            case MURO -> muro(nuevo ? 1.7 : 1.2);
            case MINAS -> {
                animar("TrashThrowTaunt");
                Aros.a2(j, S_RISA, 1f, 0.8f);
                List<double[]> sitios = new ArrayList<>();
                Vector3d c = cabeza();
                for (int i = 0; i < 80 && sitios.size() < 5 + fase; i++) {
                    double[] d = sitios.isEmpty() ? dentro(c.y, c.z) : dentro(c.y + azar(-5, 5), c.z + azar(-16, 16));
                    boolean cabe = true;
                    for (double[] o : sitios) {
                        cabe &= Math.hypot(o[0] - d[0], o[1] - d[1]) > 5.5;
                    }
                    if (cabe) {
                        sitios.add(d);
                    }
                }
                for (int i = 0; i < sitios.size(); i++) {
                    double[] d = sitios.get(i);
                    en(0.6 + 0.14 * i, jf -> jf.tiros.barril(jf.st, jf.boca(d[1]), d[0], d[1], VEL_BARRIL, DANO_BARRIL));
                }
            }
            case BUSCADORES -> {
                animar("MountCannonCharge");
                Aros.a2(j, S_FIJA, 1f, 0.8f);
                chisporroteo();
                for (int i = 0; i < 2; i++) {
                    double lado = i % 2 == 0 ? 99 : -99;
                    en((nuevo ? 1.4 : 1) + 0.9 * i, jf -> {
                        jf.animar("MountCannonShoot");
                        jf.particula(P_LANZA, jf.mundoDe(jf.boca(lado)), 1.6f);
                        Aros.a2(jf.j, S_LANZA, 1f, 0.9f);
                        jf.tiros.buscador(jf.st, jf.boca(lado), jf.cabeza().add(0, azar(1, 5), azar(-14, 14)), VEL_BUSCADOR, DANO_BUSCADOR);
                    });
                }
            }
            case EMBESTIDA -> {
                emb = new Embestida();
                emb.sigue = nuevo ? 1.9 : SIGUE_S;
                emb.fija = nuevo ? 1.1 : FIJA_S;
                estampado = false;
                avisarEmbestida();
            }
            case LASER -> {
                las = new Barrido();
                las.quedan = nuevo ? 1 : 2;
                las.aviso = nuevo ? 2.3 : LASER_AVISO;
                apuntarLaser(st);
            }
        }
        if (fase == 3 && q != Patron.MURO) {
            double lado = cabeza().z > 0 ? -1 : 1;
            en(1.3, jf -> jf.oro(jf.cabeza().y, jf.cabeza().z + 11 * lado));
        }
    }

    private void carga() {
        Aros.a2(j, S_COHETES_PRE, 1f, 1f);
        chisporroteo();
    }

    private void chisporroteo() {
        particula(P_CARGA, mundoDe(boca(99)), 1.6f);
        particula(P_CARGA, mundoDe(boca(-99)), 1.6f);
    }

    private void rojo(double y, double z, double v) {
        Vector3d b = boca(z);
        particula(P_LANZA, mundoDe(b), 1.2f);
        tiros.cohete(st, b, y, z, v, DANO_COHETE);
    }

    private static double carril(int i) {
        return PASO_MURO * (i - (CARRILES - 1) / 2.0);
    }

    private void muro(double aviso) {
        animar("ClubSlamCharging");
        carga();
        Vector3d c = cabeza();
        double y = dentro(c.y, c.z)[0], dura = aviso + (r.x - morro()) / VEL_COHETE;
        int yo = (int) Math.max(0, Math.min(CARRILES - 1, Math.round(c.z / PASO_MURO + (CARRILES - 1) / 2.0))), ancho = fase >= 3 ? 1 : 2;
        boolean arriba = yo + ancho < CARRILES && (yo - ancho < 0 || ThreadLocalRandom.current().nextBoolean());
        int hueco = arriba ? yo + 1 : yo - ancho, oro = ancho == 1 ? hueco : arriba ? yo - 1 : yo + 1;
        List<Double> rojos = new ArrayList<>();
        for (int i = 0; i < CARRILES; i++) {
            if ((i < hueco || i >= hueco + ancho) && i != oro) {
                rojos.add(carril(i));
                tiros.marco(st, Acoso.M_ROJO, y, carril(i), Tiros.ESC_MARCO, aviso);
            }
        }
        tiros.marco(st, Acoso.M_HUECO, y, (carril(hueco) + carril(hueco + ancho - 1)) / 2, ancho == 1 ? 13f : 22f, dura);
        boolean hay = oro >= 0 && oro < CARRILES;
        en(aviso, jf -> {
            jf.animar("ClubSlamSwing");
            Aros.a2(jf.j, S_COHETES, 1f, 0.9f);
            for (double z : rojos) {
                if (jf.fase == 1) {
                    jf.rojo(y, z, VEL_COHETE);
                } else {
                    jf.rojo(y - 3.3, z, VEL_COHETE);
                    jf.rojo(y + 3.3, z, VEL_COHETE);
                }
            }
            if (hay) {
                jf.tiros.dorado(jf.st, jf.boca(carril(oro)), y, carril(oro), VEL_COHETE);
            }
        });
    }

    private void avisarEmbestida() {
        gesto("SawChargePrepare");
        Entidades.efecto(st, ref, FX_CARGA, true);
    }

    private static final double INCLINA = 0.55, PECHO_X = -Math.sin(INCLINA) * PECHO, PECHO_Y = Math.cos(INCLINA) * PECHO;

    private void embestir(float dt, Store<EntityStore> store) {
        Embestida e = emb;
        if (e == null) {
            return;
        }
        e.t += dt;
        Vector3d c = cabeza();
        switch (e.paso) {
            case 0 -> {
                e.y = c.y;
                e.z = c.z;
                if (e.t >= e.sigue) {
                    e.paso = 1;
                    e.t = 0;
                    double[] d = dentro(c.y, c.z);
                    e.y = d[0];
                    e.z = d[1];
                    tiros.marco(store, Acoso.M_ROJO, e.y, e.z, 34f, e.fija + LEJOS / VEL_EMBESTIDA);
                    Escena.suena(j, "Alarma", 1f, 1f);
                    particula(P_CONO, mundo(r.x, r.y + PECHO, r.z), 3f, (float) Nave.YAW_ADELANTE);
                }
            }
            case 1 -> {
                if (e.t >= e.fija) {
                    e.paso = 2;
                    e.t = 0;
                    gesto("SawCharge");
                    Aros.a2(j, S_EMBISTE, 1f, 1f);
                    particula(P_EXPLOSION, mundo(r.x + 3, r.y + PECHO, r.z), 3f);
                }
            }
            case 2 -> {
                r.x -= VEL_EMBESTIDA * dt;
                r.y += (e.y - PECHO_Y - r.y) * Math.min(1, 8 * dt);
                r.z += (e.z - r.z) * Math.min(1, 8 * dt);
                if (!e.juzgada && r.x + PECHO_X <= c.x) {
                    e.juzgada = true;
                    double d = Math.hypot(c.y - e.y, c.z - e.z);
                    Vector3d w = mundoDe(c);
                    Escena.temblar(j, "Impact_Strong");
                    if (d < EMBISTE) {
                        alcanza(null, DANO_EMBESTIDA, w);
                    } else {
                        esquivado(d < EMBISTE_CASI ? w : null);
                        estamparse();
                    }
                }
                if (emb != e) {
                    return;
                }
                if (r.x < -65) {
                    e.paso = 3;
                    e.t = 0;
                    e.desde = new Vector3d(r);
                    gesto(estampado ? "SawChargeCrash" : "SawChargeMiss");
                }
            }
            default -> {
                double u = Math.min(1, e.t / VUELVE_S), s = u * u * (3 - 2 * u);
                r.set(e.desde).lerp(sitio(), s).add(0, 34 * Math.sin(Math.PI * u), 0);
                vr.set(0, 0, 0);
                if (u >= 1) {
                    emb = null;
                    roll = 0;
                    guionSig = reloj;
                }
            }
        }
    }

    private void estamparse() {
        estampado = true;
        quitar(null, CHOQUE_DANO);
        Aros.a2(j, Tiros.S_BARRIL, 1f, 1f);
        Aros.a2(j, S_GRITO, 1f, 1f);
        tiros.piezas(st, mundoDe(pecho()), 3);
        for (int i = 0; i < 4; i++) {
            eventos.add(new Evento(reloj + 0.13 * i, jf -> jf.particula(P_EXPLOSION, jf.mundo(jf.r.x + azar(-1, 1) * K, jf.r.y + azar(1, 3.5) * K,
                    jf.r.z + azar(-1, 1) * K), 2.8f), true));
        }
    }

    private void soltarEmbestida() {
        emb = null;
        soltarLaser();
        tiros.quitarMarcas();
    }

    private Vector3d horno() {
        return new Vector3d(r).add(-Math.sin(yaw) * 1.1 * K, 2.2 * K, -Math.cos(yaw) * 1.1 * K);
    }

    private void apuntarLaser(Store<EntityStore> store) {
        Barrido l = las;
        Vector3d c = cabeza();
        double[] d = dentro(c.y, c.z);
        double lz = Nave.JEFE_Z + 4, my = (Nave.JEFE_Y_MIN + Nave.JEFE_Y_MAX) / 2.0 + Acoso.CENTRO_Y, ly = (Nave.JEFE_Y_MAX - Nave.JEFE_Y_MIN) / 2.0 + 3;
        double lado = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
        l.y0 = l.fila ? d[0] : my + lado * ly;
        l.y1 = l.fila ? d[0] : my - lado * ly;
        l.z0 = l.fila ? -lado * lz : d[1];
        l.z1 = l.fila ? lado * lz : d[1];
        l.paso = 0;
        l.t = 0;
        l.marcados = 0;
        l.juzgado = false;
        l.minima = 1e9;
        l.apunta(0);
        animar("FlamethrowerCharge");
        Aros.a2(j, S_LASER_CARGA, 1f, 1f);
        haz.carga(store, mundoDe(horno()));
    }

    private void barrer(float dt, Store<EntityStore> store) {
        Barrido l = las;
        if (l == null) {
            return;
        }
        l.t += dt;
        double aviso = l.aviso, barre = LASER_BARRE;
        if (l.paso == 0) {
            int n = l.fila ? 7 : 5;
            double u = Math.min(1, l.t / (0.65 * aviso));
            l.apunta(u < 1 ? u : 0);
            while (l.marcados < n && (l.marcados + 0.5) / n <= u) {
                double v = (l.marcados + 0.5) / n;
                tiros.marco(store, Acoso.M_ROJO, l.y0 + (l.y1 - l.y0) * v, l.z0 + (l.z1 - l.z0) * v, Tiros.ESC_MARCO, aviso - l.t + barre * v);
                l.marcados++;
            }
            haz.foco(store, 0.3 + 1.5 * Math.min(1, l.t / aviso));
            if (l.t >= aviso) {
                l.paso = 1;
                l.t = 0;
                l.apunta(0);
                haz.enciende(store, mundoDe(horno()));
                animar("FlamethrowerShoot");
                Escena.suena(j, "Laser", 1f, 1f);
                Escena.temblar(j, "Impact");
            }
            return;
        }
        double ay = l.y, az = l.z;
        l.apunta(Math.min(1, l.t / barre));
        haz.foco(store, 1.8 + 0.3 * Math.sin(reloj * 40));
        Vector3d c = cabeza();
        double dy = l.y - ay, dz = l.z - az, largo = dy * dy + dz * dz;
        double k = largo < 1e-9 ? 0 : Math.max(0, Math.min(1, ((c.y - ay) * dy + (c.z - az) * dz) / largo));
        double d = Math.hypot(c.y - ay - dy * k, c.z - az - dz * k);
        l.minima = Math.min(l.minima, d);
        if (!l.juzgado && d < LASER_RADIO) {
            l.juzgado = true;
            Vector3d w = mundoDe(c);
            if (j.vidaTren.esquivando()) {
                esquivado(w);
            } else {
                particula(Laser.P_IMPACTO, w, 3.5f);
                particula(P_BOCA, w, 2f);
                j.vidaTren.golpeTren(DANO_LASER);
            }
        }
        if (las != l || l.t < barre) {
            return;
        }
        if (!l.juzgado) {
            esquivado(l.minima < LASER_RADIO + LASER_CASI ? mundoDe(c) : null);
        }
        if (--l.quedan > 0) {
            l.aviso = LASER_AVISO;
            apuntarLaser(store);
        } else {
            soltarLaser();
        }
    }

    private void soltarLaser() {
        haz.quitar();
        if (las == null) {
            return;
        }
        las = null;
        try {
            if (ref != null && ref.isValid()) {
                AnimationUtils.stopAnimation(ref, AnimationSlot.Action, ref.getStore());
            }
        } catch (Throwable ignorado) {
        }
    }

    boolean enDuelo() {
        return duelo != null;
    }

    private Vector3d nariz() {
        Vector3d c = cabeza();
        return new Vector3d(morro() + 0.5, c.y, c.z);
    }

    private void empezarDuelo(Store<EntityStore> store) {
        apuntar();
        eventos.clear();
        quitarSueltos();
        soltarEmbestida();
        tiros.despejar(store);
        escudo(false);
        Entidades.efecto(store, ref, FX_AVERIA, false);
        acto = Acto.ESQUIVA;
        llegado = false;
        duelo = new Duelo();
        cargarDuelo(store);
        j.titularTodos(T.r("hstren.jefe.duelo"), T.r("hstren.jefe.duelo.sub"));
        LOG.log(Level.INFO, "[OffTheRails] Jefe: choque de rayos");
    }

    private void cargarDuelo(Store<EntityStore> store) {
        Duelo d = duelo;
        d.paso = 0;
        d.t = d.lleva = d.u = d.ve = d.fuerza = d.chispa = d.tiembla = 0;
        choque.carga(store, mundoDe(nariz()), mundoDe(horno()));
        animar("FlamethrowerCharge");
        Aros.a2(j, S_LASER_CARGA, 1f, 0.85f);
    }

    void empujar(double k, PlayerRef pr) {
        Duelo d = duelo;
        if (d == null || d.paso != 1) {
            return;
        }
        boolean mira = pr == null || !Nave.pilotando(pr.getUuid()) || Nave.desvio(pr.getUuid(), mundoDe(horno())) < DUELO_MIRA;
        d.fuerza += DUELO_CLIC * k * (mira ? 1 : DUELO_SIN_MIRA) / (1 + 0.6 * (jugadores() - 1));
        Aros.a1(pr, S_EMPUJA, 1f, (float) (1 + 0.25 * d.u));
    }

    private void chocar(float dt, Store<EntityStore> store) {
        Duelo d = duelo;
        d.t += dt;
        if (d.paso == 0) {
            choque.tam(store, 0.3 + 1.6 * Math.min(1, d.t / DUELO_CARGA), 1);
            if (d.t >= DUELO_CARGA) {
                d.paso = 1;
                d.t = 0;
                choque.enciende(store, mundoDe(nariz()), mundoDe(horno()));
                animar("FlamethrowerShoot");
                Escena.suena(j, "Laser", 1f, 0.9f);
                Escena.temblar(j, "Impact_Strong");
            }
            return;
        }
        d.lleva += dt;
        double fatiga = Math.max(0.15, 1 - d.lleva / DUELO_CANSA);
        double f = Math.min(d.fuerza, DUELO_TOPE * dt);
        d.fuerza = Math.min(0.1, d.fuerza - f);
        d.u += f - DUELO_JEFE * fatiga * (1 + 0.35 * Math.sin(d.lleva * 2.4)) * dt;
        d.ve += (Math.max(-1, Math.min(1, d.u)) - d.ve) * Math.min(1, 10 * dt);
        choque.tam(store, 1.8 + 0.25 * Math.sin(reloj * 37), 1.3 + 0.2 * Math.sin(reloj * 29) + 0.4 * Math.abs(d.ve));
        if (reloj >= d.chispa) {
            d.chispa = reloj + 0.16;
            particula(Laser.P_IMPACTO, new Vector3d(mundoDe(nariz())).lerp(mundoDe(horno()), encuentro(d)), (float) azar(1.6, 2.6));
        }
        if (reloj >= d.tiembla) {
            d.tiembla = reloj + 1.2;
            Escena.temblar(j, "Impact");
        }
        if (d.u >= 1) {
            apuntar();
            soltarDuelo();
            Vector3d w = mundoDe(horno());
            particula(Laser.P_IMPACTO, w, 6f);
            particula(P_EXPLOSION, w, 2.4f);
            Escena.suena(j, "Duelo_Gana", 1f, 1f);
            empezarRemate(store);
        } else if (d.u <= -1) {
            d.u = -0.1;
            Vector3d w = mundoDe(cabeza());
            particula(Laser.P_IMPACTO, w, 4f);
            particula(P_EXPLOSION, w, 1.6f);
            j.titularTodosPeq(T.r("hstren.jefe.duelo.pierde"), T.r("hstren.jefe.duelo.pierde.sub"));
            j.vidaTren.golpeTren(DANO_DUELO);
        }
    }

    private static double encuentro(Duelo d) {
        return 0.5 + 0.38 * d.ve;
    }

    private void soltarDuelo() {
        choque.quitar();
        duelo = null;
    }

    void alcanza(Tiros.Clase clase, double dano, Vector3d w) {
        if (Nave.enTonel() && (clase == Tiros.Clase.COHETE || clase == Tiros.Clase.BUSCADOR)) {
            esquivados++;
            j.titularTodosPeq(T.r("hstren.jefe.robado"), "");
            cogido(w);
            return;
        }
        if (j.vidaTren.esquivando()) {
            esquivado(w);
            return;
        }
        particula(P_EXPLOSION, w, clase == null ? 2.6f : 1.6f);
        j.vidaTren.golpeTren(dano);
    }

    void esquivado(Vector3d cerca) {
        esquivados++;
        if (cerca != null) {
            Nave.porLosPelos(j, cerca);
        }
    }

    void cogido(Vector3d w) {
        cogidos++;
        boolean cabe = tiros.guardar(st);
        int n = tiros.guardados();
        Efectos.fx(j.mundo, Aros.P_ARO_ORO, w, 1.5f);
        Efectos.fx(j.mundo, Aros.P_DESTELLO, w, 4.5f);
        Efectos.fx(j.mundo, Efectos.P_BOTIN, w, 1.2f);
        if (cabe && aTiro() && fase == 3) {
            eventos.add(new Evento(reloj + 0.35, jf -> {
                if (jf.aTiro() && jf.tiros.disparar(jf.st, null)) {
                    Aros.a2(jf.j, S_LANZA, 1f, 1.1f);
                }
            }, true));
        }
        if (!cabe) {
            j.vidaTren.curar(CURA_DORADO);
            Nave.recargarBoost(99);
            Aros.a2(j, Aros.S_ORO, 1f, 1f);
        } else if (n == Tiros.ARSENAL) {
            Aros.a2(j, Aros.S_COMBO, 1f, 1f);
            if (!avisoLleno) {
                avisoLleno = true;
                j.titularTodosPeq(T.r("hstren.jefe.lleno"), T.r("hstren.jefe.lleno.sub"));
            }
        } else {
            Aros.a2(j, Aros.S_ARO, 1f, Aros.tono(n));
        }
    }

    void perdido() {
        Aros.a2(j, Aros.S_FALLA, 1f, 1f);
    }

    double morro() {
        return Acoso.morroX(piv) - piv.x;
    }

    Vector3d cabeza() {
        Vector3d c = Acoso.cabeza(piv);
        return new Vector3d(c.x - piv.x, c.y - j.tren.baseY, c.z - j.tren.baseZ);
    }

    Vector3d mundo(double x, double y, double z) {
        return new Vector3d(piv.x + x, j.tren.baseY + y, j.tren.baseZ + z);
    }

    private Vector3d mundoDe(Vector3d q) {
        return mundo(q.x, q.y, q.z);
    }

    private Vector3d boca(double z) {
        return new Vector3d(r).add(0.4 * K, 3.4 * K, z >= r.z ? 1.9 * K : -1.9 * K);
    }

    Vector3d pecho() {
        return new Vector3d(r).add(Math.sin(pitch) * PECHO, Math.cos(pitch) * PECHO, 0);
    }

    private double[] dentro(double y, double z) {
        return new double[]{Math.max(Nave.JEFE_Y_MIN + 1, Math.min(Nave.JEFE_Y_MAX - 1, y - Acoso.CENTRO_Y)) + Acoso.CENTRO_Y,
                Math.max(-Nave.JEFE_Z + 1, Math.min(Nave.JEFE_Z - 1, z))};
    }

    private Vector3d sitio() {
        double mx = morro(), ny = j.tren.navY, nz = j.tren.navZ;
        if (duelo != null) {
            return new Vector3d(mx + 32, ny - 2, nz + (duelo.paso == 0 ? 0 : 7 * Math.sin(0.8 * duelo.lleva)));
        }
        if (emb != null && emb.paso <= 1) {
            return new Vector3d(mx + LEJOS + (emb.paso == 1 ? 8 : 0), emb.y - PECHO_Y, emb.z);
        }
        if (fase == 3 && acto == Acto.ESQUIVA) {
            return new Vector3d(mx + CERCA_3, ny + 2 + 1.4 * Math.sin(1.1 * reloj), 0.35 * nz + (las != null ? 4 : 9) * Math.sin(0.55 * reloj));
        }
        if (acto == Acto.A_TIRO || emb != null) {
            return new Vector3d(mx + CERCA, ny + 1.5 + 0.8 * Math.sin(1.3 * reloj), nz + 6 * Math.sin(0.8 * reloj));
        }
        double lado = las != null ? 0 : acto == Acto.COGE ? 8 * Math.sin(0.7 * reloj) : 5 * Math.sin(0.5 * reloj);
        return new Vector3d(mx + LEJOS, Math.max(0.8 * ny + 5, ny + 3) + 1.2 * Math.sin(1.1 * reloj), 0.45 * nz + lado);
    }

    private void volar(float dt) {
        if (pos == null || dt <= 0) {
            return;
        }
        if (quieto != null && (reloj < cineHasta || remate >= 0)) {
            r.set(quieto.x, piv.y + quieto.y - j.tren.baseY, piv.z + quieto.z - j.tren.baseZ);
            vr.set(0, 0, 0);
        } else {
            quieto = null;
            if (!embistiendo()) {
                double w = !presentado ? MUELLE_LLEGA : emb != null || duelo != null ? MUELLE_SIGUE : MUELLE;
                Vector3d o = sitio();
                int n = (int) Math.max(1, Math.ceil(dt / 0.02));
                double h = dt / n;
                for (int i = 0; i < n; i++) {
                    double ax = (o.x - r.x) * w * w - 2 * w * vr.x, ay = (o.y - r.y) * w * w - 2 * w * vr.y, az = (o.z - r.z) * w * w - 2 * w * vr.z;
                    vr.add(ax * h, ay * h, az * h);
                    r.add(vr.x * h, vr.y * h, vr.z * h);
                }
            }
        }
        double py = DE_CARA, pp = 0.14, pr = Math.max(-0.35, Math.min(0.35, 0.03 * vr.z));
        if (duelo != null) {
            pp = duelo.paso == 0 ? 0.12 : -0.08 + 0.2 * duelo.ve;
            pr = 0.05 * Math.sin(reloj * 23);
        } else if (emb != null) {
            switch (emb.paso) {
                case 0 -> pp = -0.1;
                case 1 -> pp = 0.3;
                case 2 -> pp = -INCLINA;
                default -> {
                    pp = -0.35;
                    py = emb.t < VUELVE_S * 0.7 ? -DE_CARA : DE_CARA;
                }
            }
        } else if (las != null) {
            Vector3d d = new Vector3d(morro(), las.y, las.z).sub(r.x, r.y + 2.2 * K, r.z);
            py = Math.atan2(-d.x, -d.z);
            pp = 0.5 * Math.asin(Math.max(-1, Math.min(1, d.y / Math.max(1, d.length()))));
            pr *= 0.5;
        } else if (acto == Acto.A_TIRO) {
            pp = 0.08;
            pr += 0.09 * Math.sin(reloj * 5.3) + 0.05 * Math.sin(reloj * 9.1);
        }
        pp += 0.35 * respingo;
        respingo *= Math.exp(-dt / 0.3);
        double k = 1 - Math.exp(-dt / 0.13);
        yaw = (float) (yaw + Math.IEEEremainder(py - yaw, 2 * Math.PI) * k);
        pitch = (float) (pitch + (pp - pitch) * k);
        roll = (float) (roll + (pr - roll) * k);
        if (emb != null && emb.paso == 3 && estampado) {
            roll = (float) (4 * Math.PI * Math.min(1, emb.t / VUELVE_S));
        }
        pos = mundo(r.x, r.y, r.z);
    }

    void arrastrarTick(Store<EntityStore> store, Vector3d p, double dx) {
        if (!activo()) {
            return;
        }
        piv = p;
        tiros.colocar(store, p);
        if (ref == null || !ref.isValid() || pos == null) {
            return;
        }
        TransformComponent t = store.getComponent(ref, TransformComponent.getComponentType());
        if (t == null) {
            return;
        }
        pos = quieto != null ? new Vector3d(p).add(quieto) : mundo(r.x, r.y, r.z);
        t.setPosition(new Vector3d(pos));
        t.setRotation(new Rotation3f(pitch, yaw, roll));
        for (int i = 0; i < sueltos.length; i++) {
            if (sueltos[i] != null) {
                Entidades.colocar(store, sueltos[i], mundoDe(suelto(i)), new Rotation3f(0.5f + (float) (0.12 * Math.sin(reloj * 21 + i)), DE_CARA, 0f));
            }
        }
        Barrido l = las;
        if (l != null) {
            haz.colocar(store, mundoDe(horno()), mundo(morro(), l.y, l.z));
        }
        Duelo d = duelo;
        if (d != null) {
            choque.colocar(store, mundoDe(nariz()), mundoDe(horno()), encuentro(d));
        }
    }

    private void cambiarFase(int nueva, Store<EntityStore> store) {
        apuntar();
        fase = nueva;
        vuelta = 0;
        tFase = 0;
        llegado = false;
        estampado = false;
        quitarSueltos();
        cortarAtaques();
        soltarEmbestida();
        tiros.despejar(store);
        bolsa.clear();
        Entidades.efecto(store, ref, FX_AVERIA, false);
        ponerModelo(store);
        sonar(S_FASE, pos, store);
        Escena.suena(j, "Jefe_Fase", 1f, nueva == 3 ? 0.9f : 1f);
        Escena.temblar(j, "Impact_Strong");
        particula(P_FASE, pos, 3f);
        particula(nueva == 3 ? P_FASE3 : P_EXPLOSION, centro(), 3f);
        gesto("PhaseTransitionStart");
        for (int i = 0; i < 4; i++) {
            int lado = i % 2 == 0 ? 99 : -99;
            en(0.3 + 0.7 * i, jf -> {
                jf.particula(P_EXPLOSION, jf.mundoDe(jf.boca(lado)), 2.6f);
                Aros.a2(jf.j, S_EXPLOSION, 0.9f, (float) azar(0.9, 1.1));
                jf.tiros.piezas(jf.st, jf.mundoDe(jf.boca(lado)), 2);
            });
        }
        cine(GRUA_S);
        grua("jefe: fase " + nueva, -2.5 * K, 3 * K, nueva == 2 ? -5 * K : 5 * K);
        entrar(Acto.ESQUIVA, true);
        j.titularTodos(T.r("hstren.jefe.fase" + nueva), T.r("hstren.jefe.fase" + nueva + ".sub"));
        Cubi.comentar(j.mundo, "jefe" + nueva, T.r("hstren.cubi.jefe" + nueva), nueva == 2 ? "Ups" : "GiroEntero", true);
    }

    private Model modelo() {
        return Entidades.modelo(fase >= 3 ? MODELO_3 : fase == 2 ? MODELO_2 : MODELO, (float) K);
    }

    private void ponerModelo(Store<EntityStore> store) {
        Model m = modelo();
        try {
            if (m != null && ref != null && ref.isValid()) {
                store.putComponent(ref, ModelComponent.getComponentType(), new ModelComponent(m));
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Jefe: no se pudo cambiar su modelo", fallo);
        }
    }

    private void empezarRemate(Store<EntityStore> store) {
        quitarSueltos();
        remate = 0;
        eventos.clear();
        soltarEmbestida();
        tiros.despejar(store);
        escudo(false);
        cine(REMATE_S);
        Entidades.efecto(store, ref, FX_AVERIA, true);
        animar("OutOfControl");
        Aros.a2(j, S_AVERIA, 1f, 0.9f);
        Aros.a2(j, S_GRITO, 1f, 0.9f);
        Escena.temblar(j, "Impact_Strong");
        Vector3d q = rel(piv);
        for (int lado = -1; lado <= 1; lado += 2) {
            Vector3d[] ruta = {new Vector3d(q).add(-3.4 * K, 1.6 * K, lado * 3.6 * K), new Vector3d(q).add(-5.2 * K, 3.2 * K, lado * 2.4 * K)};
            if (libre(piv, ruta, REMATE_S)) {
                Planos.corte(j, store, new Planos.Corte("jefe: remate", REMATE_S, ruta, new Vector3d[]{new Vector3d(q).add(0, 2.4 * K, 0)}, null, true,
                        60f, 70f, 0.06f * lado, -0.06f * lado, 0.1, 0.5, false, false));
                break;
            }
        }
    }

    private void reventando(float dt, Store<EntityStore> store) {
        double cada = 0.42 - 0.24 * Math.min(1, remate / REMATE_S);
        boolean estalla = (int) (remate / cada) != (int) ((remate + dt) / cada);
        remate += dt;
        volar(dt);
        double u = Math.min(1, remate / REMATE_S);
        yaw = (float) (DE_CARA + 9 * Math.PI * u * u);
        roll = (float) (0.45 * Math.sin(remate * 7) * u);
        pitch = (float) (0.35 * Math.sin(remate * 5.1) * u);
        if (estalla) {
            Vector3d w = mundo(r.x + azar(-1.3, 1.3) * K, r.y + azar(0.5, 4) * K, r.z + azar(-1.3, 1.3) * K);
            particula(P_EXPLOSION, w, (float) (1.6 + 1.6 * u));
            Aros.a2(j, S_EXPLOSION, 0.9f, (float) azar(0.9, 1.15));
            Escena.temblar(j, "Impact");
            tiros.piezas(store, w, 1);
        }
        if (remate >= REMATE_S) {
            victoria(store);
        }
    }

    private void barraVanilla() {
        int id = netId();
        if (id < 0) {
            return;
        }
        if (barraId >= 0 && id != barraId) {
            quitarBarra();
        }
        barraId = id;
        String nombre = nombreFase();
        Duelo du = duelo;
        String estado = !presentado || remate >= 0 ? "" : du != null ? T.r("hstren.jefe.barra.duelo") : T.r(aTiro() ? "hstren.jefe.barra.atiro" : acto == Acto.COGE ? "hstren.jefe.barra.coge"
                : "hstren.jefe.barra.esquiva");
        float prog = du != null ? (float) ((1 - du.ve) / 2) : Math.max(0f, Math.min(1f, vidaFrac));
        boolean dura = fase >= 3;
        Set<UUID> aqui = new HashSet<>();
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            if (pr.getUuid() != null) {
                aqui.add(pr.getUuid());
            }
        }
        barraUltima.keySet().retainAll(aqui);
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            try {
                UUID u = pr.getUuid();
                if (u == null) {
                    continue;
                }
                String texto = T.resolver(nombre, pr) + (estado.isEmpty() ? "" : "  ·  " + T.resolver(estado, pr));
                String k = id + "|" + texto + "|" + Math.round(prog * 400) + "|" + dura;
                if (k.equals(barraUltima.get(u))) {
                    continue;
                }
                pr.getPacketHandler().writeNoCache(new UpdateBossBar(id, Message.raw(texto).getFormattedMessage(), false, dura, prog));
                barraUltima.put(u, k);
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Jefe: no se pudo mandar la barra de jefe", fallo);
            }
        }
    }

    String nombreFase() {
        return T.r(fase == 1 ? "hstren.jefe.barra.fase1" : fase == 2 ? "hstren.jefe.barra.fase2" : "hstren.jefe.barra.fase3");
    }

    String consejo() {
        return T.r(duelo != null ? "hstren.jefe.hud.duelo" : acto == Acto.COGE ? "hstren.jefe.hud.coge" : acto == Acto.A_TIRO || fase == 3 ? "hstren.jefe.hud.atiro" : "hstren.jefe.hud.esquiva");
    }

    private void quitarBarra() {
        if (barraUltima.isEmpty()) {
            return;
        }
        int id = barraId;
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            try {
                if (pr.getUuid() != null && barraUltima.remove(pr.getUuid()) != null && id >= 0) {
                    pr.getPacketHandler().writeNoCache(new UpdateBossBar(id, null, true, false, null));
                }
            } catch (Throwable desconectado) {
            }
        }
        barraUltima.clear();
    }

    private int netId() {
        try {
            Ref<EntityStore> r = ref;
            NetworkId n = r != null && r.isValid() ? r.getStore().getComponent(r, NetworkId.getComponentType()) : null;
            return n == null ? -1 : n.getId();
        } catch (Throwable fallo) {
            return -1;
        }
    }

    void reintentarFase() {
        if (!activo() || ref == null || !ref.isValid() || st == null || remate >= 0) {
            return;
        }
        if (duelo != null) {
            cargarDuelo(st);
            return;
        }
        cortarAtaques();
        soltarEmbestida();
        tiros.despejar(st);
        Entidades.efecto(st, ref, FX_AVERIA, false);
        entrar(Acto.ESQUIVA, true);
        guionSig = reloj + 3.5;
        LOG.log(Level.INFO, "[OffTheRails] " + NOMBRE + ": el tren cayo en la fase " + fase + "; sigue con " + Math.round(vidaFrac * 100) + " % de vida");
    }

    private void ponerVida(double frac) {
        try {
            EntityStatMap m = st.getComponent(ref, EntityStatMap.getComponentType());
            int hp = DefaultEntityStatTypes.getHealth();
            EntityStatValue v = m == null ? null : m.get(hp);
            if (v != null && v.getMax() > 0) {
                m.setStatValue(hp, (float) Math.max(1, v.getMax() * frac));
                vidaFrac = (float) frac;
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Jefe: no se pudo poner su vida", fallo);
        }
    }

    private void aparecer(Vector3d p, Store<EntityStore> store) {
        Vector3d o = presentado ? sitio() : new Vector3d(morro() + 85, 40, 0);
        Vector3d donde = mundoDe(o);
        if (!Bloques.cargado(j.mundo, (int) Math.floor(donde.x), (int) Math.floor(donde.y), (int) Math.floor(donde.z))) {
            o = sitio();
            donde = mundoDe(o);
            if (!Bloques.cargado(j.mundo, (int) Math.floor(donde.x), (int) Math.floor(donde.y), (int) Math.floor(donde.z))) {
                return;
            }
        }
        try {
            NPCPlugin npc = NPCPlugin.get();
            int idx = npc == null ? -1 : npc.getIndex(ROL);
            if (idx < 0) {
                if (intentos++ == 0) {
                    LOG.log(Level.WARNING, "[OffTheRails] Jefe: no existe el rol " + ROL);
                }
                if (++sinRol >= SIN_ROL_MAX) {
                    LOG.log(Level.SEVERE, "[OffTheRails] Jefe: sin el rol " + ROL + " no hay combate: se da la partida por ganada");
                    victoria(store);
                }
                return;
            }
            Model cohete = modelo();
            if (cohete == null) {
                Entidades.aviso1("jefe-modelo", "Jefe: falta el modelo " + MODELO + " (sale el del juego)");
            }
            var par = npc.spawnEntity(store, idx, donde, new Rotation3f(0f, yaw, 0f), cohete, (c, holder, s) -> {
                holder.ensureComponent(EntityStore.REGISTRY.getNonSerializedComponentType());
                holder.putComponent(Frozen.getComponentType(), Frozen.get());
            }, null);
            if (par == null || par.first() == null || !par.first().isValid()) {
                sinAparecer(store);
                return;
            }
            sinRol = 0;
            ref = par.first();
            r.set(o);
            vr.set(0, 0, 0);
            pos = new Vector3d(donde);
            nacido = reloj;
            preparado = false;
            escudo = false;
            HealthRegenState cura = store.getComponent(ref, HealthRegenState.getComponentType());
            if (cura == null) {
                cura = new HealthRegenState();
                store.putComponent(ref, HealthRegenState.getComponentType(), cura);
            }
            cura.setRegenEnabled(false);
            store.putComponent(ref, IgnoreDisableNPCIncomingDamage.getComponentType(), IgnoreDisableNPCIncomingDamage.INSTANCE);
            Entidades.efecto(store, ref, FX_MOTOR, true);
            if (presentado) {
                escudo(!aTiro());
            } else {
                Aros.a2(j, S_CUERNO, 1f, 1f);
            }
            LOG.log(Level.INFO, "[OffTheRails] Jefe: " + ROL + " aparece en " + j.mundo.getName() + " (fase " + fase + ")");
        } catch (Throwable fallo) {
            if (intentos++ == 0) {
                LOG.log(Level.WARNING, "[OffTheRails] Jefe: no se pudo crear " + ROL, fallo);
            }
            sinAparecer(store);
        }
    }

    private void sinAparecer(Store<EntityStore> store) {
        if (++sinRol >= SIN_ROL_MAX) {
            LOG.log(Level.SEVERE, "[OffTheRails] Jefe: " + ROL + " no aparece: se da la partida por ganada");
            victoria(store);
        }
    }

    private void preparar(Store<EntityStore> store) {
        try {
            EntityStatMap m = store.getComponent(ref, EntityStatMap.getComponentType());
            int hp = DefaultEntityStatTypes.getHealth();
            if (m == null || m.get(hp) == null) {
                return;
            }
            m.putModifier(hp, MOD_VIDA, new StaticModifier(Modifier.ModifierTarget.MAX, StaticModifier.CalculationType.MULTIPLICATIVE, VIDA_BASE));
            m.maximizeStatValue(hp);
            if (vidaFrac < 0.999f) {
                EntityStatValue v = m.get(hp);
                m.setStatValue(hp, Math.max(1f, v.getMax() * vidaFrac));
            }
            preparado = true;
            EntityStatValue v = m.get(hp);
            LOG.log(Level.INFO, "[OffTheRails] " + NOMBRE + ": " + Math.round(v.getMax()) + " de vida (" + jugadores() + " a bordo)");
        } catch (Throwable fallo) {
            preparado = true;
            LOG.log(Level.WARNING, "[OffTheRails] Jefe: no se pudo escalar la vida", fallo);
        }
    }

    private void leerVida(Store<EntityStore> store) {
        try {
            EntityStatMap m = store.getComponent(ref, EntityStatMap.getComponentType());
            int hp = DefaultEntityStatTypes.getHealth();
            EntityStatValue v = m == null ? null : m.get(hp);
            if (v == null || v.getMax() <= 0) {
                return;
            }
            int ff = faseForzada;
            if (ff > 0) {
                faseForzada = 0;
                double frac = ff >= 3 ? FASE3 - 0.01 : ff == 2 ? FASE2 - 0.01 : 1.0;
                if (v.get() > v.getMax() * frac) {
                    m.setStatValue(hp, (float) (v.getMax() * frac));
                }
            }
            vidaFrac = Math.max(0f, v.get() / v.getMax());
        } catch (Throwable ignorado) {
        }
    }

    void usarCanon(PlayerRef pr, Ref<EntityStore> jugador) {
        if (!activo()) {
            Juego.titulo(pr, T.r("hstren.jefe.canonCargado"), T.r("hstren.jefe.canonCargado.sub"), false);
            return;
        }
        if (duelo != null) {
            empujar(1.5, pr);
            return;
        }
        if (!aTiro()) {
            Juego.titulo(pr, T.r("hstren.jefe.canon"), T.r("hstren.jefe.canon.apuntando"), false);
            return;
        }
        Store<EntityStore> store = j.mundo.getEntityStore().getStore();
        TransformComponent tj = store.getComponent(jugador, TransformComponent.getComponentType());
        Vector3d p = j.tren.posicion();
        if (tj == null || p == null) {
            return;
        }
        Vector3d lj = aLocal(p, tj.getPosition());
        int mejor = -1;
        double md = 16;
        int[][] CANONES = canones();
        for (int i = 0; i < CANONES.length && i < recargaCanon.length; i++) {
            double dx = CANONES[i][0] + 0.5 - lj.x, dz = CANONES[i][1] + 0.5 - lj.z;
            double d = dx * dx + dz * dz;
            if (d < md) {
                md = d;
                mejor = i;
            }
        }
        if (mejor < 0) {
            return;
        }
        if (recargaCanon[mejor] > 0) {
            Juego.titulo(pr, T.r("hstren.jefe.canon"), T.r("hstren.jefe.canon.recargando", "n", (int) Math.ceil(recargaCanon[mejor])), false);
            return;
        }
        recargaCanon[mejor] = CANON_RECARGA;
        boolean norte = CANONES[mejor][1] < Diseno.ZC;
        Vector3d boca = local(p, CANONES[mejor][0] + 0.5, Fases.actual().canonesForma ? 2.0 : 1.0, CANONES[mejor][1] + (norte ? -0.5 : 1.5));
        sonar(S_CANON, boca, store);
        particula(P_BOCA, boca, 0.8f);
        particula(Efectos.P_VAPOR, boca, 1.0f);
        estela(boca, pos == null ? null : new Vector3d(pos).add(0, PECHO, 0), 1.5, CANON_VUELO, 3, 0.7f);
        eventos.add(new Evento(reloj + CANON_VUELO, jf -> jf.impactoCanon(jugador), true));
    }

    private void impactoCanon(Ref<EntityStore> tirador) {
        if (herir(tirador, CANON_DANO)) {
            Vector3d w = centro();
            particula(P_IMPACTO_CANON, w, 3f);
            particula(P_BOCA, w, 2f);
            sonar(S_GOLPEADO, w, st);
        }
    }

    private boolean herir(Ref<EntityStore> tirador, double frac) {
        return aTiro() && quitar(tirador, frac * ayuda() * Enlace.forja / reparto());
    }

    private boolean quitar(Ref<EntityStore> tirador, double frac) {
        try {
            int hp = DefaultEntityStatTypes.getHealth();
            EntityStatMap m = st.getComponent(ref, EntityStatMap.getComponentType());
            EntityStatValue v = m == null ? null : m.get(hp);
            if (v == null) {
                return false;
            }
            double antes = v.get(), dano = Math.min(v.getMax() * frac, antes - Math.max(1, v.getMax() * suelo()));
            if (dano > 0) {
                Damage.Source fuente = tirador != null && tirador.isValid() ? new Damage.EntitySource(tirador) : new Damage.EnvironmentSource("hs_tren_nave");
                hiriendo = true;
                try {
                    DamageSystems.executeDamage(ref, st, new Damage(fuente, DamageCause.PROJECTILE, (float) dano));
                } finally {
                    hiriendo = false;
                }
                v = m.get(hp);
                if (v != null && v.get() > antes - dano + 1) {
                    Entidades.aviso1("jefe-dano", "Jefe: el daño no le llega entero (" + (antes - v.get()) + " de " + dano + "): se le quita directamente");
                    m.setStatValue(hp, (float) (antes - dano));
                }
            }
            return true;
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Jefe: no se le pudo dañar", fallo);
            return false;
        }
    }

    private double restante() {
        return vidaFrac - sueloVuelta();
    }

    Vector3d centro() {
        return pos == null ? null : new Vector3d(pos).add(Math.sin(pitch) * PECHO, Math.cos(pitch) * PECHO, 0);
    }

    boolean esJefe(Ref<EntityStore> e) {
        return e != null && aTiro() && ref.equals(e);
    }

    void disparoNave(Ref<EntityStore> tirador, Vector3d desde, boolean critico) {
        Vector3d c = centro();
        if (c == null) {
            return;
        }
        int s = apuntaSuelto(tirador);
        Laser.tiro(j, st, desde, s < 0 ? c : mundoDe(suelto(s)), NAVE_VUELO, s < 0 ? this::centro : () -> mundoDe(suelto(s)), null);
        eventos.add(new Evento(reloj + NAVE_VUELO, jf -> jf.impactoNave(tirador, critico && s < 0, s), true));
        double danoCohete = COHETE_DANO * ayuda() * Enlace.forja / reparto();
        if (reloj >= coheteSig && restante() > tiros.enVuelo() * danoCohete * 0.8 && tiros.disparar(st, tirador)) {
            coheteSig = reloj + COHETE_CADA;
            Aros.a2(j, S_LANZA, 1f, 1.1f);
        }
    }

    private void impactoNave(Ref<EntityStore> tirador, boolean critico, int suelto) {
        if (herir(tirador, NAVE_DANO * (critico ? NAVE_CRITICO : 1))) {
            tocados++;
            Vector3d w = suelto >= 0 ? mundoDe(suelto(suelto)) : centro().add(azar(-1, 1) * K * 0.5, azar(-1, 1) * K * 0.8, azar(-1, 1) * K * 0.5);
            particula(Laser.P_IMPACTO, w, critico ? 2.6f : 1.7f);
            if (critico) {
                criticos++;
                particula(P_IMPACTO_CANON, w, 1.6f);
            }
            sonar(S_GOLPEADO, w, st);
            if (suelto >= 0) {
                golpeSuelto(suelto);
            }
        }
    }

    void impactoCohete(Ref<EntityStore> tirador) {
        Vector3d w = centro();
        if (w == null || !activo()) {
            return;
        }
        boolean primero = devueltos == 0;
        particula(P_EXPLOSION, w, primero ? 5f : 3.2f);
        particula(P_IMPACTO_CANON, w, primero ? 5f : 3.4f);
        Aros.a2(j, S_EXPLOSION, 1f, 0.95f);
        Escena.temblar(j, "Impact");
        if (herir(tirador, COHETE_DANO)) {
            devueltos++;
            tocado(primero ? 48 : 22);
            queja();
            tiros.piezas(st, mundoDe(boca(devueltos % 2 == 0 ? 99 : -99)), primero ? 4 : 1);
            if (primero) {
                particula(Tiros.P_BARRIL, w, 1.6f);
                Aros.a2(j, Tiros.S_BARRIL, 1f, 0.9f);
                Aros.a2(j, S_GRITO, 1f, 0.95f);
                Aros.a2(j, Aros.S_COMBO, 1f, 1f);
            }
        }
    }

    void rebote(Vector3d desde) {
        Vector3d c = centro();
        if (c == null) {
            return;
        }
        double ry = azar(-1, 1) * K, rz = azar(-1, 1) * K * 0.6;
        Laser.tiro(j, st, desde, c.add(-0.5 * K, ry, rz), NAVE_VUELO, null, w -> {
            particula(Laser.P_IMPACTO, w, 1.6f);
            sonar(S_REBOTE, w, st);
            Laser.tiro(j, st, w, new Vector3d(w).add(azar(-30, 10), (ry >= 0 ? 1 : -1) * azar(25, 50), (rz >= 0 ? 1 : -1) * azar(30, 60)), 0.3, null, null);
        });
        if (!avisoEscudo) {
            avisoEscudo = true;
            j.titularTodosPeq(T.r("hstren.jefe.escudo"), T.r("hstren.jefe.escudo.sub"));
        }
    }

    boolean apuntado(Vector3d cam, Vector3d dir) {
        Vector3d c = centro();
        return c != null && activo() && presentado && remate < 0 && Nave.cerca(cam, dir, c, 2 * K);
    }

    private void estela(Vector3d desde, Vector3d hasta, double alto, double dura, int pasos, float escala) {
        if (desde == null || hasta == null) {
            return;
        }
        for (int i = 1; i <= pasos; i++) {
            double k = i / (double) (pasos + 1);
            Vector3d q = new Vector3d(desde.x + (hasta.x - desde.x) * k, desde.y + (hasta.y - desde.y) * k + alto * 4 * k * (1 - k),
                    desde.z + (hasta.z - desde.z) * k);
            eventos.add(new Evento(reloj + dura * k, jf -> jf.particula(P_ESTELA, q, escala), true));
        }
    }

    static final class Escudo extends DamageEventSystem {
        @Override
        public SystemGroup<EntityStore> getGroup() {
            return DamageModule.get().getFilterDamageGroup();
        }

        @Override
        @SuppressWarnings({"rawtypes", "unchecked"})
        public Query<EntityStore> getQuery() {
            return Query.and(new Query[]{EntityStatMap.getComponentType()});
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> st, CommandBuffer<EntityStore> cb, Damage d) {
            try {
                if (d == null || d.isCancelled()) {
                    return;
                }
                World w = st.getExternalData().getWorld();
                Juego jg = w == null ? null : Juego.PARTIDAS.get(w);
                if (jg == null || jg.retirado || jg.jefe == null) {
                    return;
                }
                Jefe jf = jg.jefe;
                Ref<EntityStore> r = chunk.getReferenceTo(i);
                if (jf.ref == null || !jf.ref.equals(r) || jf.hiriendo) {
                    return;
                }
                if (!jf.aTiro() || jf.duelo != null || jf.remate >= 0) {
                    d.setCancelled(true);
                    return;
                }
                EntityStatMap m = chunk.getComponent(i, EntityStatMap.getComponentType());
                EntityStatValue v = m == null ? null : m.get(DefaultEntityStatTypes.getHealth());
                if (v == null || v.getMax() <= 0) {
                    d.setCancelled(true);
                    return;
                }
                double suelo = Math.max(1, v.getMax() * jf.suelo());
                double maxDano = Math.max(0, v.get() - suelo);
                if (maxDano <= 0) {
                    d.setCancelled(true);
                } else if (d.getAmount() > maxDano) {
                    d.setAmount((float) maxDano);
                }
            } catch (Throwable fallo) {
                Entidades.aviso1("jefe-escudo", "Filtro de escudo del jefe: " + fallo);
            }
        }
    }

    static final class UsoCanon extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {
        UsoCanon() {
            super(UseBlockEvent.Pre.class);
        }

        @Override
        public Query<EntityStore> getQuery() {
            return Query.and(new Query[]{Player.getComponentType()});
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb, UseBlockEvent.Pre ev) {
            try {
                if (ev.getBlockType() == null) {
                    return;
                }
                String bid = ev.getBlockType().getId();
                boolean esCanon = CANON.equals(bid);
                String bl = bid == null ? "" : bid.toLowerCase(java.util.Locale.ROOT);
                boolean esPalanca = !esCanon && (bl.contains("palanca") || bl.contains("lever"));
                if (!esCanon && !esPalanca) {
                    return;
                }
                World w = st.getExternalData().getWorld();
                if (!Juego.PARTIDAS.containsKey(w)) {
                    if (esPalanca) {
                        LOG.info("[OffTheRails] palanca: F en " + bid + " fuera de partida (" + (w == null ? "?" : w.getName()) + ") -> nada");
                    }
                    return;
                }
                ev.setCancelled(true);
                PlayerRef pr = ch.getComponent(i, PlayerRef.getComponentType());
                Ref<EntityStore> ref = ch.getReferenceTo(i);
                if (pr == null || ref == null) {
                    return;
                }
                w.execute(() -> {
                    Juego jg = Juego.PARTIDAS.get(w);
                    if (jg != null && ref.isValid()) {
                        if (esCanon) {
                            jg.jefe.usarCanon(pr, ref);
                        } else {
                            String res = jg.turbo(pr);
                            LOG.info("[OffTheRails] palanca: " + pr.getUsername() + " -> " + res);
                        }
                    } else if (!esCanon) {
                        LOG.info("[OffTheRails] palanca: " + pr.getUsername() + " -> sin partida o jugador no valido");
                    }
                });
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Fallo al usar el cañon o la palanca", fallo);
            }
        }
    }

    private void victoria(Store<EntityStore> store) {
        if (muerto) {
            return;
        }
        muerto = true;
        fase = 4;
        eventos.clear();
        soltarLaser();
        soltarDuelo();
        quitarSueltos();
        quitarBarra();
        tiros.quitar();
        Escena.suena(j, "Jefe_Muere", 1f, 1f);
        Escena.temblar(j, "Impact_Strong");
        Musica.rematar();
        Vector3d fin = pos == null ? null : new Vector3d(pos);
        if (fin != null) {
            sonar(S_MUERTE, fin, store);
            Vector3d c = new Vector3d(fin).add(0, PECHO, 0);
            particula(P_REVIENTA, c, 4f);
            particula(P_FASE, c, 4f);
            temblor(fin, 160, true);
            tiros.fuegos(store, c);
            double[][] puntos = {{1.2, 2.5, 0.4}, {-1.0, 1.6, -0.8}, {0.4, 3.4, 1.0}, {-0.6, 0.8, 1.2}, {1.0, 1.2, -1.2}, {0, 2.2, 0}};
            World wf = j.mundo;
            for (int ex = 0; ex < puntos.length; ex++) {
                double[] o = puntos[ex];
                boolean gorda = ex == puntos.length - 1, tanda = ex == 2 || gorda;
                long delay = 300L + ex * 380L + (gorda ? 500L : 0L);
                CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS).execute(() -> wf.execute(() -> {
                    if (j.retirado) {
                        return;
                    }
                    Vector3d q = new Vector3d(fin).add(o[0] * K, o[1] * K, o[2] * K);
                    sonar(S_EXPLOSION, q, wf.getEntityStore().getStore());
                    particula(gorda ? P_REVIENTA : P_EXPLOSION, q, gorda ? 4f : 3f);
                    if (tanda) {
                        tiros.fuegos(wf.getEntityStore().getStore(), q);
                    }
                    if (gorda) {
                        temblor(fin, 160, true);
                    }
                }));
            }
        }
        Ref<EntityStore> e = ref;
        ref = null;
        try {
            if (e != null && e.isValid()) {
                store.removeEntity(e, RemoveReason.REMOVE);
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Jefe: no se pudo quitar", fallo);
        }
        Efectos.botin(j.tren, j.mundo);
        j.asaltos.limpiar();
        Efectos.silbato(j.tren, j.mundo);
        VidaTren v = j.vidaTren;
        int nota = 100 - 4 * v.recibidos() - 15 * v.perdidas() + Math.min(20, 2 * devueltos);
        j.nota = new String[]{T.r("hstren.resumen.nota", "n", nota >= 92 ? "S" : nota >= 78 ? "A" : nota >= 60 ? "B" : "C"),
                T.r("hstren.resumen.nota.sub", "g", v.recibidos(), "c", devueltos, "e", esquivados)};
        j.victoria(T.r("hstren.jefe.victoria"), REINICIO_VICTORIA);
        if (fin != null) {
            Planos.victoria(j, fin, store);
        }
        botin(store);
        Partida.P.reiniciarEn(REINICIO_VICTORIA, Partida.P.numero);
        LOG.log(Level.INFO, "[OffTheRails] Jefe derrotado en " + j.mundo.getName() + ": nota " + nota + ", " + v.recibidos() + " golpes, "
                + v.perdidas() + " vidas, " + cogidos + " cohetes cogidos, " + devueltos + " devueltos, " + esquivados + " esquivados");
    }

    private void botin(Store<EntityStore> store) {
        Tramos.Tramo t = Tramos.TRAMOS[Math.min(j.tramo, Tramos.TRAMOS.length - 1)];
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> r = pr.getReference();
            if (r == null || !r.isValid() || store.getComponent(r, DeathComponent.getComponentType()) != null) {
                continue;
            }
            StringBuilder sb = new StringBuilder();
            try {
                CombinedItemContainer inv = InventoryComponent.getCombined(store, r, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
                if (inv != null) {
                    for (Tramos.Pedido ped : t.encargo()) {
                        int n = Math.max(1, ped.cantidad() / 2);
                        if (inv.addItemStack(new ItemStack(ped.item(), n)).succeeded()) {
                            sb.append(sb.length() == 0 ? "" : ", ").append(T.r("hstren.premio.linea", "n", n, "item", Tramos.item(ped.item())));
                        }
                    }
                    for (int i = 0; i < 4; i++) {
                        Tramos.Botin b = t.tirar();
                        if (inv.addItemStack(new ItemStack(b.item(), b.max() * 2)).succeeded()) {
                            sb.append(sb.length() == 0 ? "" : ", ").append(T.r("hstren.premio.linea", "n", b.max() * 2, "item", Tramos.item(b.item())));
                        }
                    }
                }
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Jefe: no se pudo dar el botin a " + pr.getUsername(), fallo);
            }
            j.tituloLuego(pr, T.r("hstren.premio.jefe"), sb.length() == 0 ? T.r("hstren.premio.lleno") : sb.toString(), BOTIN_TRAS);
        }
    }

    private void revisarCaidos(Store<EntityStore> store) {
        if (derrota) {
            return;
        }
        int total = 0, vivos = 0;
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> r = pr.getReference();
            if (r == null || !r.isValid()) {
                continue;
            }
            total++;
            if (store.getComponent(r, DeathComponent.getComponentType()) == null) {
                vivos++;
            }
        }
        boolean caidos = total > 0 && vivos == 0;
        boolean nuevaCaida = caidos && !todosCaidos;
        todosCaidos = caidos;
        if (nuevaCaida && rescates > 0) {
            rescates--;
            j.titularTodos(T.r("hstren.jefe.rescate"), T.r("hstren.jefe.rescate.sub"));
            Cubi.comentar(j.mundo, "rescate", T.r("hstren.cubi.rescate"), "Ups", true);
            return;
        }
        if (nuevaCaida) {
            derrota = true;
            fase = 4;
            eventos.clear();
            soltarLaser();
            soltarDuelo();
            soltarEmbestida();
            quitarSueltos();
            quitarBarra();
            tiros.quitar();
            Partida.P.derrota(T.r("hstren.derrota.jefe"));
        }
    }

    void limpiar() {
        quitarBarra();
        if (ref != null && ref.isValid()) {
            try {
                ref.getStore().removeEntity(ref, RemoveReason.REMOVE);
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Jefe: no se pudo quitar", fallo);
            }
        }
        ref = null;
        eventos.clear();
        soltarLaser();
        soltarDuelo();
        quitarSueltos();
        tiros.quitar();
    }

    private int jugadores() {
        return Math.max(1, Math.min(4, j.mundo.getPlayerRefs().size()));
    }

    private static double azar(double a, double b) {
        return a + ThreadLocalRandom.current().nextDouble() * (b - a);
    }

    private Vector3d local(Vector3d piv, double lx, double ly, double lz) {
        if (Vagones.ACTIVO) {
            return Vagones.enTren(j.tren, piv, lx - Diseno.PIVOTE_X, ly, lz - Diseno.PIVOTE_Z);
        }
        return Serpiente.girar(lx, new Vector3d(piv.x + lx - Diseno.PIVOTE_X, piv.y + ly + Serpiente.dy(lx),
                piv.z + lz - Diseno.PIVOTE_Z + Serpiente.dz(lx)), piv);
    }

    private Vector3d aLocal(Vector3d piv, Vector3d w) {
        if (Vagones.ACTIVO) {
            Vector3d l = Vagones.aLocal(j.tren, piv, w);
            return new Vector3d(l.x + Diseno.PIVOTE_X, l.y + Diseno.PIVOTE_Y, l.z + Diseno.PIVOTE_Z);
        }
        return new Vector3d(w.x - piv.x + Diseno.PIVOTE_X, w.y - piv.y + Diseno.PIVOTE_Y, w.z - piv.z + Diseno.PIVOTE_Z);
    }

    private void animar(String anim) {
        if (ref == null || !ref.isValid()) {
            return;
        }
        try {
            AnimationUtils.playAnimation(ref, AnimationSlot.Action, ANIMS, anim, ref.getStore());
        } catch (Throwable ignorado) {
        }
    }

    private void temblor(Vector3d centro, double radio, boolean fuerte) {
        if (centro == null || st == null) {
            return;
        }
        try {
            com.hypixel.hytale.server.core.asset.type.camera.CameraEffect cam =
                    com.hypixel.hytale.server.core.asset.type.camera.CameraEffect.getAssetMap().getAsset(fuerte ? "Impact_Strong" : "Impact");
            if (cam == null) {
                return;
            }
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                Ref<EntityStore> r = pr.getReference();
                TransformComponent t = r == null || !r.isValid() ? null : st.getComponent(r, TransformComponent.getComponentType());
                if (t != null && t.getPosition().distanceSquared(centro) <= radio * radio) {
                    pr.getPacketHandler().writeNoCache(cam.createCameraShakePacket());
                }
            }
        } catch (Throwable ignorado) {
        }
    }

    private void particula(String id, Vector3d donde, float escala) {
        if (donde == null) {
            return;
        }
        try {
            Store<EntityStore> s = st != null ? st : j.mundo.getEntityStore().getStore();
            ParticleUtil.spawnParticleEffect(id, donde, 0f, 0f, 0f, escala, Efectos.dura(id), s);
        } catch (Throwable ignorado) {
        }
    }

    private void particula(String id, Vector3d donde, float escala, float giro) {
        try {
            ParticleUtil.spawnParticleEffect(id, donde, giro, 0f, 0f, escala, Efectos.dura(id), st);
        } catch (Throwable ignorado) {
        }
    }

    private void sonar(String id, Vector3d donde, Store<EntityStore> store) {
        if (donde == null) {
            return;
        }
        int i = SONIDOS.computeIfAbsent(id, n -> {
            int k = SoundEvent.getAssetMap().getIndex(n);
            if (k < 0) {
                LOG.log(Level.WARNING, "[OffTheRails] Jefe: falta el sonido " + n);
            }
            return k;
        });
        if (i < 0) {
            return;
        }
        try {
            float k = Mezcla.deja(id, null);
            if (k > 0) {
                SoundUtil.playSoundEvent3d(i, SoundCategory.SFX, donde.x, donde.y, donde.z, k, 1f, store);
            }
        } catch (Throwable ignorado) {
        }
    }
}
