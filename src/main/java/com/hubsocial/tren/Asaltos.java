package com.hubsocial.tren;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.protocol.BlockMaterial;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.entity.Frozen;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.item.ItemComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.modules.entitystats.modifier.Modifier;
import com.hypixel.hytale.server.core.modules.entitystats.modifier.StaticModifier;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import com.hypixel.hytale.server.npc.role.Role;
import com.hypixel.hytale.server.npc.role.support.MarkedEntitySupport;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Asaltos {
    static final boolean ACTIVOS_POR_DEFECTO = true;
    static volatile boolean activos = ACTIVOS_POR_DEFECTO;

    static final double[] CADA_EVENTO = {90, 90, 80, 80, 50, 50, 60};
    static final double PRIMER_EVENTO = 95, AVISO_S = 5, COMBATE_MIN = 22, COMBATE_MAX = 30;
    static final int[] MAX_POR_TRAMO = {1, 2, 0};
    static final double TRAS_TUNEL = 8, TRAS_TUNEL_MAX = 12;
    static final double ANTES_TUNEL = 12;
    static final double TRAS_TUTORIAL = 25;
    static final double OLEADA_CADA = 8, PRORROGA = 25;
    static final double OLEADA_CADA_SUAVE = 14;
    static final double OLEADA_CADA_AIRE = 10;
    private static final int FLECHAS = 32;
    static final double PICA_DESDE = 12, PICA_FRENO = 2;
    static final int VOLADORES_DESDE = 1, SABOTEADORES_DESDE = 2;
    static final int PREMIO_BASE = 2;
    private static final String S = Escena.CINE + "T_";
    static final String S_AVISO = "HS_Tren_SFX_Aviso", S_RECHAZADO = "HS_Tren_SFX_Rechazado", S_PREMIO = "HS_Tren_SFX_Premio";
    static final double JEFE_FRACCION = 0.5, JEFE_SEGUNDOS = 180, JEFE_REINTENTO = 90, JEFE_PENDIENTE = 60;
    static final int MINIJEFE_PRIMERO = 1, MINIJEFE_CADA = 2;
    static final boolean MINIJEFES = false;

    static boolean conMinijefe(int t) {
        return MINIJEFES && t >= MINIJEFE_PRIMERO && (t - MINIJEFE_PRIMERO) % MINIJEFE_CADA == 0;
    }
    static final double DANO_CALDERA_BASE = 1.0, DANO_CALDERA_POR_NIVEL = 0.25;
    static final double FRENO_CON_GANCHO = 0.7, FRENO_SIN_GANCHO = 0.5, FRENO_SEGUNDOS = 6;
    static final double ATRAS = 60, CAIDA = 25, LADO = 40;
    static final double EMB_DELANTE = 55, EMB_DELANTE_AZAR = 35, EMB_LADO_MIN = 10, EMB_LADO_MAX = 16, EMB_TIRADORES = 0.67;
    static final double SAB_VIDA_BASE = 20, SAB_VIDA_POR_NIVEL = 3;
    static double[][] huecos() {
        int[][] c = Fases.actual().sab;
        double[][] h = new double[c.length][];
        for (int i = 0; i < c.length; i++) {
            h[i] = new double[]{Fases.gx(c[i][0]) + 0.5, Fases.gz(c[i][1]) + 0.5};
        }
        return h;
    }
    static final String[] SAB_ROLES = {"Goblin_Scrapper", "Goblin_Miner"};
    static final Map<String, String[]> SAB_ANIMS = Map.of(
            "Goblin_Scrapper", new String[]{"SwingWeaponAir", "HitFaceClub", "Dig", "Threaten"},
            "Goblin_Miner", new String[]{"KickGround", "MineFluid", "LaughEvil"});
    static final double MINIJEFE_LENTO = 0.6, MINIJEFE_CERCA = 45;

    private static final Registro LOG = Registro.R;
    private static final String MOD_VIDA = "hs_tren_asalto";

    private static double danoPendiente;
    private static volatile long ultimaToma;

    static synchronized double tomarDanoCaldera() {
        ultimaToma = System.currentTimeMillis();
        double d = danoPendiente;
        danoPendiente = 0;
        return d;
    }

    static synchronized void sumarDanoCaldera(double s) {
        danoPendiente = Math.min(120, danoPendiente + s);
    }

    static boolean hayGancho() {
        return System.currentTimeMillis() - ultimaToma < 5000;
    }

    record Bioma(String[] suelo, String[] tiradores, String[] voladores, String jefe, String nombreJefe, String clima, String aviso) {
    }

    static final Map<String, Bioma> BIOMAS = new LinkedHashMap<>();

    static {
        BIOMAS.put("HS_Tren_Pradera", new Bioma(new String[]{"Trork_Warrior", "Trork_Brawler", "Trork_Mauler"},
                new String[]{"Trork_Shaman", "Goblin_Lobber"}, new String[]{"Spirit_Root"}, "Trork_Chieftain", T.r("hstren.bioma.pradera.jefe"),
                "HS_Tren_Asalto_Pradera", T.r("hstren.bioma.pradera.aviso")));
        BIOMAS.put("HS_Tren_Costa", new Bioma(new String[]{"Skeleton_Pirate_Captain", "Zombie_Sand"},
                new String[]{"Skeleton_Pirate_Gunner", "Skeleton_Archer"}, new String[]{"Spirit_Root"}, "Skeleton_Pirate_Striker", T.r("hstren.bioma.costa.jefe"),
                "HS_Tren_Asalto_Costa", T.r("hstren.bioma.costa.aviso")));
        BIOMAS.put("HS_Tren_Bosque", new Bioma(new String[]{"Trork_Warrior", "Trork_Mauler", "Wolf_Black"},
                new String[]{"Trork_Shaman", "Skeleton_Archer"}, new String[]{"Spirit_Root"}, "Hedera", T.r("hstren.bioma.bosque.jefe"),
                "HS_Tren_Asalto_Bosque", T.r("hstren.bioma.bosque.aviso")));
        BIOMAS.put("HS_Tren_Pantano", new Bioma(new String[]{"Snake_Marsh", "Fen_Stalker", "Zombie"},
                new String[]{"Skeleton_Mage", "Skeleton_Archer"}, new String[]{"Spirit_Root"}, "Crocodile", T.r("hstren.bioma.pantano.jefe"),
                "HS_Tren_Asalto_Pantano", T.r("hstren.bioma.pantano.aviso")));
        BIOMAS.put("HS_Tren_Canon", new Bioma(new String[]{"Outlander_Peon", "Outlander_Berserker", "Hyena"},
                new String[]{"Outlander_Hunter", "Outlander_Stalker", "Outlander_Sorcerer"}, new String[]{"Scarak_Seeker"},
                "Golem_Crystal_Earth", T.r("hstren.bioma.canon.jefe"),
                "HS_Tren_Asalto_Canon", T.r("hstren.bioma.canon.aviso")));
        BIOMAS.put("HS_Tren_Desierto", new Bioma(new String[]{"Skeleton_Sand_Soldier", "Skeleton_Sand_Assassin", "Scorpion"},
                new String[]{"Skeleton_Sand_Archer", "Skeleton_Sand_Ranger", "Skeleton_Sand_Mage"}, new String[]{"Scarak_Seeker"},
                "Golem_Crystal_Sand", T.r("hstren.bioma.desierto.jefe"),
                "HS_Tren_Asalto_Desierto", T.r("hstren.bioma.desierto.aviso")));
        BIOMAS.put("HS_Tren_Tundra", new Bioma(new String[]{"Skeleton_Frost_Soldier", "Skeleton_Frost_Fighter", "Wolf_White"},
                new String[]{"Skeleton_Frost_Archer", "Skeleton_Frost_Ranger", "Skeleton_Frost_Mage"}, new String[]{"Spirit_Frost"},
                "Yeti", T.r("hstren.bioma.tundra.jefe"),
                "HS_Tren_Asalto_Tundra", T.r("hstren.bioma.tundra.aviso")));
        BIOMAS.put("HS_Tren_Montana", new Bioma(new String[]{"Skeleton_Frost_Knight", "Leopard_Snow", "Wolf_White"},
                new String[]{"Skeleton_Frost_Archer", "Skeleton_Frost_Ranger", "Skeleton_Frost_Archmage"}, new String[]{"Spirit_Frost"},
                "Golem_Crystal_Frost", T.r("hstren.bioma.montana.jefe"),
                "HS_Tren_Asalto_Montana", T.r("hstren.bioma.montana.aviso")));
        BIOMAS.put("HS_Tren_Volcan", new Bioma(new String[]{"Skeleton_Burnt_Soldier", "Skeleton_Burnt_Knight", "Emberwulf"},
                new String[]{"Skeleton_Burnt_Archer", "Skeleton_Burnt_Gunner", "Skeleton_Burnt_Alchemist"}, new String[]{"Spirit_Ember"},
                "Golem_Crystal_Flame", T.r("hstren.bioma.volcan.jefe"),
                "HS_Tren_Asalto_Volcan", T.r("hstren.bioma.volcan.aviso")));
        BIOMAS.put("HS_Tren_Ceniza", new Bioma(new String[]{"Skeleton_Burnt_Lancer", "Skeleton_Incandescent_Footman", "Toad_Rhino_Magma"},
                new String[]{"Skeleton_Incandescent_Mage", "Skeleton_Burnt_Gunner", "Skeleton_Burnt_Wizard"},
                new String[]{"Spirit_Ember", "Skeleton_Incandescent_Head", "Spirit_Frost"}, "Golem_Firesteel", T.r("hstren.bioma.ceniza.jefe"),
                "HS_Tren_Asalto_Ceniza", T.r("hstren.bioma.ceniza.aviso")));
    }

    enum Tipo { ABORDAJE, SABOTEADOR, VOLADOR, JEFE, EMBOSCADA, EVENTO, SALTO, TREPA }

    static final class Asaltante {
        final Ref<EntityStore> ref;
        final Tipo tipo;
        final String rol;
        final float vida;
        float vidaFija;
        int segundos;
        boolean preparado;
        int oleada;
        double lx, lz, anim;
        boolean aBordo;
        volatile Vector3d ultima;
        boolean evento, sinBotinVanilla;
        Llegada llegada;
        double[] vuelo;
        double refrescoAnim;
        String moviendo = "Idle";
        double reponer = -1;
        float vidaVista = -1;

        Asaltante(Ref<EntityStore> ref, Tipo tipo, String rol, float vida) {
            this.ref = ref;
            this.tipo = tipo;
            this.rol = rol;
            this.vida = vida;
        }
    }

    static final double ARPON_LADO = 5.2;

    private static final class Presa {
        final Ref<EntityStore> ref;
        final double lx, lz;
        final float yaw;
        final long hasta;
        double ly;
        Vector3d desde;
        final long cogida = System.nanoTime();

        Presa(Ref<EntityStore> ref, double lx, double lz, float yaw, long hasta) {
            this.ref = ref;
            this.lx = lx;
            this.lz = lz;
            this.yaw = yaw;
            this.hasta = hasta;
        }
    }

    private final List<Presa> presas = new ArrayList<>();

    static final double SALTAN = 0.6;
    static final double GOLPE_BASE = 8, GOLPE_POR_NIVEL = 1;
    static final double TIRA_GOLPE = 11, TIRA_VIDA = 0.35, TIRA_GOLPE_CHAPA = 6, TIRA_VIDA_CHAPA = 0.6;
    static final float PISADA_S = 0.35f;
    static final double CERCA_JUGADOR = 14;

    private final List<Asaltante> caidos = new ArrayList<>();

    private final Juego j;
    private final List<Asaltante> vivos = new ArrayList<>();
    private double tEvento = PRIMER_EVENTO, marcha, jefeEn = JEFE_SEGUNDOS;
    private int eventosTramo;
    private Evento ev;
    private boolean creandoEvento;
    private boolean climaPuesto;
    private boolean avisoClima;

    static final class Evento {
        final Bioma bioma;
        final double combate;
        double t, proxOleada = 0;
        int oleada, abatidos;
        boolean combateEmpezado;
        boolean finAvisado;
        final boolean yaAbierto;
        int lado = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;

        Evento(Bioma bioma, double combate, boolean yaAbierto) {
            this.bioma = bioma;
            this.combate = combate;
            this.yaAbierto = yaAbierto;
        }
    }
    private boolean jefeHecho;
    private boolean preparado, jefePendiente;
    private double freno;
    private boolean saboteando;
    private double avisoCaldera;
    private int picando;
    private double avisoPica;
    volatile Tipo forzado;
    private boolean avisoRol, avisoNpc, avisoBarrera;
    private final Set<Long> barreras = new HashSet<>();
    private int franjaDesde = Integer.MIN_VALUE, franjaHasta = Integer.MIN_VALUE, franjaY;
    private final Map<Integer, Integer> oleadas = new HashMap<>();
    private int oleadaActual;

    Asaltos(Juego j) {
        this.j = j;
    }

    int vivos() {
        return vivos.size();
    }

    java.util.List<Ref<EntityStore>> refsVivos() {
        java.util.List<Ref<EntityStore>> l = new ArrayList<>(vivos.size());
        for (Asaltante a : vivos) {
            if (a.ref != null && a.ref.isValid()) {
                l.add(a.ref);
            }
        }
        return l;
    }

    boolean enEvento() {
        return ev != null;
    }

    void adelantarEvento(double s) {
        if (ev == null) {
            tEvento = Math.min(tEvento, Math.max(s, j.tramo >= 6 ? 8 : 20));
        }
    }

    void primero(double s) {
        if (ev == null) {
            tEvento = s;
        }
    }

    void paso(Vector3d p, float dt, boolean segundo, Store<EntityStore> store) {
        if (!presas.isEmpty()) {
            revisarPresas(store, false);
        }
        if (vivos.isEmpty() && barreras.isEmpty() && caidos.isEmpty() && !activos && forzado == null && ev == null) {
            return;
        }
        detectarBajas(store);
        moverLlegadas(p, dt, store);
        if (hayABordo()) {
            franja(p);
        } else if (!barreras.isEmpty()) {
            quitarFranja();
        }
        if (!segundo) {
            return;
        }
        if (freno > 0) {
            freno = Math.max(0, freno - 1);
        }
        avisoCaldera = Math.max(0, avisoCaldera - 1);
        avisoPica = Math.max(0, avisoPica - 1);
        barrer(p, store);

        boolean puede = puedeSalir(p);
        Tipo f = forzado;
        if (f != null) {
            forzado = null;
            if (f == Tipo.EVENTO) {
                if (ev == null && j.estado == Juego.Estado.MARCHA) {
                    empezarEvento();
                }
            } else if (puede || j.estado == Juego.Estado.MARCHA) {
                lanzar(f, p, store);
            }
        }
        if (ev != null) {
            pasoEvento(p, puede, store);
        }
        if (!activos || !puede) {
            return;
        }
        int n = jugadores();
        if (!preparado) {
            preparado = true;
            jefeHecho = !jefePendiente && !conMinijefe(nivel());
            if (jefePendiente) {
                jefeEn = marcha + JEFE_PENDIENTE;
            }
        }
        marcha += 1;
        if (ev == null) {
            if (Tutorial.activo() && !(Apertura.ACTIVA && j.tramo == 0)) {
                tEvento = Math.max(tEvento, TRAS_TUTORIAL);
            }
            boolean bloqueado = j.momentos.enMomento() || j.apertura.activa() || Cinematica.activa || eventosTramo >= MAX_POR_TRAMO[Tramos.zona(nivel()) - 1]
                    || Enlace.eligiendo() || Relevo.enCurso(j.tren) || Planos.hayPlanoActivo() || cercaDelTunel(p);
            if (!bloqueado) {
                tEvento -= 1;
            }
            if (j.faenas.ocupa()) {
                tEvento = Math.max(tEvento, 3);
            }
            if (tEvento <= 0) {
                if (!bloqueado) {
                    empezarEvento();
                }
            } else if (!jefeHecho && !j.faenas.ocupa() && (marcha >= jefeEn || fraccionEncargo() >= JEFE_FRACCION)) {
                lanzar(Tipo.JEFE, p, store);
            }
        }
    }

    private void empezarEvento() {
        Bioma b = bioma();
        int nivel = nivel();
        eventosTramo++;
        ev = new Evento(b, COMBATE_MIN + (COMBATE_MAX - COMBATE_MIN) * nivel / (double) Math.max(1, CADA_EVENTO.length - 1), j.abierto);
        j.titularTodos(T.r("hstren.asalto.seAcerca"), b.aviso());
        Efectos.sonido(j.tren, j.mundo, S_AVISO);
        Cubi.comentar(j.mundo, "evento" + Partida.P.asaltosRechazados.get() + "-" + j.tramo,
                T.r(Ventajas.mirador >= 3 ? "hstren.cubi.asaltoMirador" : "hstren.cubi.asaltoAviso"), "Ups", true);
        clima(b.clima());
        LOG.log(Level.INFO, "[OffTheRails] Evento de asalto en el tramo " + (j.tramo + 1) + " (" + b.clima() + ", " + (int) ev.combate + " s)");
    }

    private void pasoEvento(Vector3d p, boolean puede, Store<EntityStore> store) {
        Evento e = ev;
        e.t += 1;
        if (!e.yaAbierto && j.abierto) {
            ganarEvento(store);
            return;
        }
        double tc = e.t - AVISO_S;
        if (tc < 0) {
            seAcerca(p, e.lado);
            return;
        }
        if (!e.combateEmpezado) {
            e.combateEmpezado = true;
            j.titularTodosPeq(T.r("hstren.asalto.asalto"), T.r("hstren.asalto.asalto.sub", "n", (int) e.combate));
        }
        if (tc < e.combate) {
            if (!vivos.isEmpty()) {
                Cubi.animo(j.mundo, 'M', 1.6);
            }
            if (e.oleada > 0 && Tramos.zona(nivel()) < 2 && vivos.stream().noneMatch(a -> a.evento)) {
                e.proxOleada = Math.min(e.proxOleada, tc + (suave() ? 4 : 2));
            }
            if (puede && tc >= e.proxOleada) {
                e.proxOleada = tc + (Tramos.zona(nivel()) >= 2 ? OLEADA_CADA_AIRE : suave() ? OLEADA_CADA_SUAVE : OLEADA_CADA);
                oleadaEvento(e, p, store);
            }
            return;
        }
        int quedan = 0;
        for (Asaltante a : vivos) {
            if (a.evento) {
                quedan++;
            }
        }
        if (quedan > 0) {
            Cubi.animo(j.mundo, 'M', 1.6);
            if (!e.finAvisado) {
                e.finAvisado = true;
                j.titularTodosPeq(T.r("hstren.asalto.noVienen"),
                        quedan == 1 ? T.r("hstren.asalto.noVienen.uno") : T.r("hstren.asalto.noVienen.varios", "n", quedan));
            }
        }
        if (quedan == 0) {
            terminarEvento(true, store);
        } else if (tc >= e.combate + PRORROGA) {
            terminarEvento(false, store);
        }
    }

    private void oleadaEvento(Evento e, Vector3d p, Store<EntityStore> store) {
        int nivel = nivel();
        int k = e.oleada++;
        creandoEvento = true;
        try {
            if (Tramos.zona(nivel) >= 2) {
                if (Tramos.zona(nivel) == 2 && (k == 1 || k == 2 && nivel == 5)) {
                    lanzar(Tipo.SABOTEADOR, p, store);
                }
                lanzar(Tipo.VOLADOR, p, store);
            } else if (k % 2 == 1 && nivel >= VOLADORES_DESDE) {
                lanzar(Tipo.VOLADOR, p, store);
            } else if (k % 4 == 2 && nivel >= SABOTEADORES_DESDE) {
                lanzar(Tipo.SABOTEADOR, p, store);
            } else {
                ladoOla = e.lado;
                e.lado = -e.lado;
                lanzar(Tipo.ABORDAJE, p, store);
            }
        } finally {
            creandoEvento = false;
            ladoOla = 0;
        }
    }

    private int ladoOla;

    private void seAcerca(Vector3d p, int lado) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Fases.Fase f = Fases.actual();
        for (int i = 0; i < 4; i++) {
            double x = p.x + f.x0 + (f.x1 - f.x0) * i / 3.0 + j.tren.velocidad * 2 + r.nextDouble(-3, 3);
            Efectos.fx(j.mundo, Efectos.P_NIEBLA, new Vector3d(x, p.y - 2.4, p.z + lado * (11 + r.nextDouble() * 7)), 1.5f);
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(x + 6, p.y - 2.2, p.z + lado * (13 + r.nextDouble() * 6)), 1.2f);
        }
    }

    private void terminarEvento(boolean rechazado, Store<EntityStore> store) {
        Evento e = ev;
        ev = null;
        clima(null);
        int n = jugadores();
        tEvento = CADA_EVENTO[nivel()] * (1 - 0.06 * (n - 1)) * azar();
        if (!rechazado) {
            Iterator<Asaltante> it = vivos.iterator();
            while (it.hasNext()) {
                Asaltante a = it.next();
                if (a.evento) {
                    quitar(a);
                    it.remove();
                }
            }
            j.titularTodosPeq(T.r("hstren.asalto.huyen"), T.r("hstren.asalto.huyen.sub"));
            return;
        }
        Partida.P.asaltosRechazados.incrementAndGet();
        Efectos.sonido(j.tren, j.mundo, S_RECHAZADO);
        Efectos.silbato(j.tren, j.mundo);
        j.titularTodos(T.r("hstren.asalto.rechazado"),
                e.abatidos > 0 ? T.r("hstren.asalto.rechazado.abatidos", "n", e.abatidos) : T.r("hstren.asalto.rechazado.sub"));
        Cubi.comentar(j.mundo, "evento_fin" + Partida.P.asaltosRechazados.get(), T.r("hstren.cubi.asaltoRechazado"), "Saltito", true);
        premio(store, PREMIO_BASE + nivel() / 3, T.r("hstren.premio.asalto"));
        Efectos.sonido(j.tren, j.mundo, S_PREMIO);
        Efectos.botin(j.tren, j.mundo);
    }

    private void clima(String id) {
        if (id == null && !climaPuesto) {
            return;
        }
        try {
            if (id != null && com.hypixel.hytale.server.core.asset.type.weather.config.Weather.getAssetMap().getIndex(id) < 0) {
                if (!avisoClima) {
                    avisoClima = true;
                    LOG.log(Level.WARNING, "[OffTheRails] Asaltos: falta el clima " + id + " (el evento va sin cambio de clima)");
                }
                return;
            }
            Store<EntityStore> st = j.mundo.getEntityStore().getStore();
            com.hypixel.hytale.builtin.weather.resources.WeatherResource wr =
                    st.getResource(com.hypixel.hytale.builtin.weather.resources.WeatherResource.getResourceType());
            if (wr != null) {
                wr.setForcedWeather(id);
            }
            j.mundo.getWorldConfig().setForcedWeather(id);
            climaPuesto = id != null;
        } catch (Throwable fallo) {
            if (!avisoClima) {
                avisoClima = true;
                LOG.log(Level.WARNING, "[OffTheRails] Asaltos: no se pudo cambiar el clima a " + id, fallo);
            }
        }
    }

    private boolean puedeSalir(Vector3d p) {
        if (j.retirado || j.estado != Juego.Estado.MARCHA || Partida.P.activo != j) {
            return false;
        }
        int x = (int) Math.floor(p.x);
        Fases.Fase f = Fases.actual();
        return !j.via.enTunel(x + f.x0 - 3) && !j.via.enTunel(x) && !j.via.enTunel(x + f.x1 + 7)
                && !Via.enEstacion(x) && !Via.enSalida(x) && !j.mundo.getPlayerRefs().isEmpty();
    }

    double multVelocidad() {
        double m = 1;
        if (freno > 0) {
            m *= hayGancho() ? FRENO_CON_GANCHO : FRENO_SIN_GANCHO;
        }
        Vector3d p = j.ultimaPos;
        if (p != null) {
            double centro = p.x + (Fases.actual().x0 + Fases.actual().x1) / 2.0;
            for (Asaltante a : vivos) {
                Vector3d q = a.ultima;
                if (a.tipo == Tipo.JEFE && q != null && Math.abs(q.x - centro) < MINIJEFE_CERCA) {
                    m *= MINIJEFE_LENTO;
                    break;
                }
            }
        }
        return m;
    }

    private int nivel() {
        return Math.max(0, Math.min(CADA_EVENTO.length - 1, j.tramo));
    }

    private int jugadores() {
        return Math.max(1, Math.min(4, j.mundo.getPlayerRefs().size()));
    }

    private int tope() {
        return jugadores() == 1 && Tramos.zona(nivel()) == 2 ? 5 : Math.min(9, 4 + 2 * jugadores());
    }

    private void flechas(Store<EntityStore> store) {
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            CombinedItemContainer inv = ref == null || !ref.isValid() ? null
                    : InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            if (inv == null) {
                continue;
            }
            int[] n = {0};
            inv.forEach((slot, s) -> {
                if (s != null && "Weapon_Arrow_Crude".equals(s.getItemId())) {
                    n[0] += s.getQuantity();
                }
            });
            if (n[0] < FLECHAS) {
                inv.addItemStack(new ItemStack("Weapon_Arrow_Crude", FLECHAS - n[0]));
            }
        }
    }

    private static double azar() {
        return 0.85 + ThreadLocalRandom.current().nextDouble() * 0.3;
    }

    private boolean suave() {
        return jugadores() == 1 && nivel() == 0;
    }

    private boolean cercaDelTunel(Vector3d p) {
        return j.abierto && j.tramo < Tramos.TUNELES
                && Tramos.bocaEntrada(j.tramo) - Juego.frente(p) < ANTES_TUNEL * Math.max(6, j.tren.velocidad);
    }

    private void ganarEvento(Store<EntityStore> store) {
        if (!ev.combateEmpezado) {
            ev = null;
            clima(null);
            return;
        }
        for (Asaltante a : vivos) {
            if (a.evento && a.tipo != Tipo.JEFE && a.ref.isValid() && store.getComponent(a.ref, DeathComponent.getComponentType()) == null
                    && despedirUno(a)) {
                ev.abatidos++;
            }
        }
        terminarEvento(true, store);
    }

    void rematarEvento() {
        if (ev != null) {
            ganarEvento(j.mundo.getEntityStore().getStore());
        }
    }

    private Bioma bioma() {
        Bioma b = BIOMAS.get(Tramos.TRAMOS[nivel()].mundo());
        return b != null ? b : BIOMAS.get("HS_Tren_Pradera");
    }

    private double fraccionEncargo() {
        Partida pa = Partida.P;
        int total = 0, hecho = 0;
        for (Tramos.Pedido ped : pa.encargo()) {
            total += ped.cantidad();
            hecho += Math.min(ped.cantidad(), pa.entregado.getOrDefault(ped.item(), 0));
        }
        return total == 0 ? 0 : (double) hecho / total;
    }

    private boolean trenParado() {
        return j.tren.velocidad < Juego.PARADO;
    }

    private void lanzar(Tipo tipo, Vector3d p, Store<EntityStore> store) {
        int nivel = nivel();
        int n = jugadores();
        Bioma b = bioma();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float vidaN = 1 + 0.2f * (n - 1);
        switch (tipo) {
            case EVENTO -> {
            }
            case ABORDAJE, EMBOSCADA, SABOTEADOR, SALTO, TREPA -> {
                int grupo = tipo == Tipo.SABOTEADOR ? 0 : (creandoEvento && !suave() ? 3 : 2) + nivel / 4 + (n - 1);
                if (creandoEvento) {
                    grupo = Math.max(0, Math.min(grupo, 2 + 2 * n - vivos.size()));
                }
                int sabot = tipo == Tipo.SABOTEADOR || !creandoEvento ? 1 + (nivel >= 6 ? 1 : 0) : 0;
                int ole = nuevaOleada();
                int hechos = 0;
                int corren = 0;
                if (grupo > 0 && tipo != Tipo.EMBOSCADA) {
                    corren = carga(p, grupo, b, vidaN, ole, store, tipo);
                    hechos = corren;
                    grupo = corren > 0 ? 0 : grupo;
                }
                boolean abordaje = grupo > 0 && corren == 0 && trenParado() && tipo != Tipo.EMBOSCADA;
                if (abordaje) {
                    franja(p);
                    for (int i = 0; i < grupo; i++) {
                        double lx = Diseno.x0() + 1 + r.nextDouble() * Math.max(1, Diseno.x1() - Diseno.x0() - 2);
                        double lz = r.nextBoolean() ? Diseno.Z0 + 0.5 : Diseno.Z1 + 0.5;
                        Asaltante a = spawn(b.suelo()[r.nextInt(b.suelo().length)], local(p, lx, 0.05, lz), Tipo.ABORDAJE, vidaN, store, ole,
                                (float) (r.nextDouble() * Math.PI * 2));
                        if (a == null) {
                            break;
                        }
                        a.aBordo = true;
                        hechos++;
                    }
                } else if (grupo > 0 && !trenParado()) {
                    hechos += emboscada(p, grupo, b, vidaN, ole, store, corren > 0);
                }
                int sab = saboteadores(sabot, ole, store);
                if (hechos > 0 || sab > 0) {
                    String quien = sab <= 0 ? "" : " · " + (sab == 1 ? T.r("hstren.asalto.goblinCaldera") : T.r("hstren.asalto.goblinsCaldera", "n", sab));
                    if (hechos == 0) {
                        j.titularTodosPeq(T.r("hstren.asalto.trepando"), T.r("hstren.asalto.trepando.sub"));
                    } else if (corren > 0) {
                        int d = ladoDe(ole);
                        String lado = d > 0 ? ".der" : d < 0 ? ".izq" : "";
                        j.titularTodosPeq(T.r("hstren.asalto.alAbordaje"),
                                (corren == 1 ? T.r("hstren.asalto.corre" + lado) : T.r("hstren.asalto.corren" + lado, "n", corren)) + quien);
                    } else if (abordaje) {
                        j.titularTodosPeq(T.r("hstren.asalto.abordaje"), T.r("hstren.asalto.abordaje.sub", "n", hechos) + quien);
                    } else {
                        j.titularTodosPeq(T.r("hstren.asalto.emboscada"),
                                (hechos > 0 ? T.r("hstren.asalto.emboscada.sub", "n", hechos) : T.r("hstren.asalto.emboscada.lados")) + quien);
                    }
                }
            }
            case VOLADOR -> {
                int cuantos = Math.min(3, 1 + nivel / 3 + (n >= 3 || nivel == 5 ? 1 : 0));
                int ole = nuevaOleada();
                int hechos = 0;
                for (int i = 0; i < cuantos; i++) {
                    double lx = Diseno.x1() - 6 + r.nextDouble() * 14;
                    double ly = 6 + r.nextDouble() * 3;
                    double lz = Diseno.ZC + 0.5 + (r.nextBoolean() ? 1 : -1) * (6 + r.nextDouble() * 3);
                    String rol = b.voladores()[r.nextInt(b.voladores().length)];
                    Asaltante a = spawn(rol, local(p, lx, ly, lz), Tipo.VOLADOR, vidaN, store, ole, (float) (r.nextDouble() * Math.PI * 2));
                    if (a == null) {
                        break;
                    }
                    a.vidaFija = 24f * vidaN;
                    Efectos.fx(j.mundo, Efectos.P_NIEBLA, local(p, lx, ly, lz), 0.7f);
                    hechos++;
                }
                if (hechos > 0) {
                    flechas(store);
                    j.titularTodosPeq(T.r("hstren.asalto.aereo"),
                            hechos == 1 ? T.r("hstren.asalto.aereo.uno") : T.r("hstren.asalto.aereo.varios", "n", hechos));
                }
            }
            case JEFE -> {
                if (tieneJefe()) {
                    return;
                }
                int ole = nuevaOleada();
                float vida = (float) (1.0 + 0.125 * nivel + 0.4 * (n - 1));
                boolean parado = trenParado();
                int lado = r.nextBoolean() ? 1 : -1;
                float yaw = lado > 0 ? 0f : (float) Math.PI;
                double x = parado ? p.x + (Fases.actual().x0 + Fases.actual().x1) / 2.0 : Juego.frente(p) + 80;
                if (j.via.enTunel((int) Math.floor(x))) {
                    jefeEn = marcha + 20;
                    return;
                }
                Vector3d donde = alSuelo(x, p.z + lado * 12, p.y);
                Asaltante a = donde == null ? null : spawn(b.jefe(), donde, Tipo.JEFE, vida, store, ole, yaw);
                if (a != null) {
                    a.ultima = new Vector3d(donde);
                    jefeHecho = true;
                    Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(donde).add(0, 0.5, 0), 2f);
                    for (int i = 0; i < 2 + (n >= 3 ? 1 : 0); i++) {
                        Vector3d q = alSuelo(x + (i % 2 == 0 ? -5 : 5) - r.nextDouble() * 2, p.z + lado * (14 + r.nextDouble() * 3), p.y);
                        if (q == null || spawn(b.tiradores()[r.nextInt(b.tiradores().length)], q, Tipo.EMBOSCADA, vidaN, store, ole, yaw) == null) {
                            break;
                        }
                    }
                    String frase = parado ? (lado > 0 ? "hstren.asalto.minijefe.paradoDer" : "hstren.asalto.minijefe.paradoIzq")
                            : (lado > 0 ? "hstren.asalto.minijefe.esperaDer" : "hstren.asalto.minijefe.esperaIzq");
                    j.titularTodos(T.r("hstren.asalto.minijefe"), T.r(frase, "jefe", b.nombreJefe()));
                } else {
                    jefeEn = marcha + JEFE_REINTENTO;
                }
            }
        }
    }

    private int emboscada(Vector3d p, int grupo, Bioma b, float vidaN, int ole, Store<EntityStore> store, boolean soloTiradores) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double x0 = Juego.frente(p) + EMB_DELANTE + r.nextDouble() * EMB_DELANTE_AZAR;
        int lado = r.nextBoolean() ? 1 : -1;
        int hechos = 0;
        for (int i = 0; i < grupo; i++) {
            lado = -lado;
            double x = x0 + i * 4 + r.nextDouble(-1.5, 1.5);
            double dz = EMB_LADO_MIN + r.nextDouble() * (EMB_LADO_MAX - EMB_LADO_MIN);
            int xi = (int) Math.floor(x);
            if (j.via.enTunel(xi) || Via.enEstacion(xi) || Via.enSalida(xi)) {
                continue;
            }
            Vector3d q = alSuelo(x, p.z + lado * dz, p.y);
            if (q == null) {
                continue;
            }
            String[] roles = soloTiradores || r.nextDouble() < EMB_TIRADORES ? b.tiradores() : b.suelo();
            if (spawn(roles[r.nextInt(roles.length)], q, Tipo.EMBOSCADA, vidaN, store, ole, lado > 0 ? 0f : (float) Math.PI) == null) {
                break;
            }
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(q).add(0, 0.4, 0), 0.8f);
            hechos++;
        }
        return hechos;
    }

    private int carga(Vector3d p, int cuantos, Bioma b, float vidaN, int ole, Store<EntityStore> store, Tipo estilo) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int hechos = 0;
        for (int i = 0; i < cuantos; i++) {
            String rol = b.suelo()[r.nextInt(b.suelo().length)];
            if (estilo == Tipo.TREPA && Llegada.BESTIAS.contains(rol)) {
                for (String otro : b.suelo()) {
                    rol = Llegada.BESTIAS.contains(otro) ? rol : otro;
                }
            }
            boolean bestia = Llegada.BESTIAS.contains(rol);
            boolean trepa = !bestia && (estilo == Tipo.TREPA
                    || estilo != Tipo.SALTO && (Llegada.TREPADORES.contains(rol) || r.nextDouble() >= SALTAN));
            if (correr(p, rol, trepa, Tipo.ABORDAJE, vidaN, ole, i, null, store) != null
                    || !bestia && estilo == Tipo.ABORDAJE && correr(p, rol, !trepa, Tipo.ABORDAJE, vidaN, ole, i, null, store) != null) {
                hechos++;
            }
        }
        return hechos;
    }

    private int ladoDe(int ole) {
        int s = 0;
        for (Asaltante a : vivos) {
            if (a.oleada == ole && a.llegada != null) {
                s += a.llegada.sitio.lado();
            }
        }
        return Integer.signum(s);
    }

    private Asaltante correr(Vector3d p, String rol, boolean trepa, Tipo tipo, float vida, int ole, int i, Double cercaDe, Store<EntityStore> store) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Llegada.Mapa m = Llegada.mapa();
        List<Llegada.Sitio> todos = trepa ? m.trepas : m.saltos, libres = new ArrayList<>();
        double radio = cercaDe == null ? CERCA_JUGADOR : 8;
        if (cercaDe == null) {
            List<Double> gente = new ArrayList<>();
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                Ref<EntityStore> g = pr.getReference();
                TransformComponent tg = g == null || !g.isValid() ? null : store.getComponent(g, TransformComponent.getComponentType());
                if (tg != null && j.tren.encima(p, tg.getPosition())) {
                    gente.add(enGrid(p, tg.getPosition())[0]);
                }
            }
            Double x = gente.isEmpty() ? null : gente.get(r.nextInt(gente.size()));
            if (x != null && todos.stream().anyMatch(s -> Math.abs(s.x() - x) <= CERCA_JUGADOR)) {
                cercaDe = x;
            }
        }
        for (Llegada.Sitio s : todos) {
            boolean ocupado = cercaDe != null && Math.abs(s.x() - cercaDe) > radio;
            for (Asaltante a : vivos) {
                ocupado |= a.llegada != null && !a.llegada.aBordo() && a.llegada.sitio.lado() == s.lado() && Math.abs(a.llegada.sitio.x() - s.x()) < 2;
            }
            if (!ocupado) {
                libres.add(s);
            }
        }
        if (ladoOla != 0 && libres.stream().anyMatch(s -> s.lado() == ladoOla)) {
            libres.removeIf(s -> s.lado() != ladoOla);
        }
        for (int intento = 0; intento < 6 && !libres.isEmpty(); intento++) {
            Llegada.Sitio s = libres.remove(r.nextInt(libres.size()));
            double lejos = Math.min(Llegada.LEJOS_MAX, Llegada.LEJOS + r.nextDouble() * Llegada.LEJOS_AZAR + i * Llegada.LEJOS_CADA) - intento * 2;
            double lx = s.x() + r.nextDouble(-7, 5), lz = s.borde() + s.lado() * lejos;
            double qx = p.x + lx - Diseno.PIVOTE_X;
            int qxi = (int) Math.floor(qx);
            if (j.via.enTunel(qxi) || Via.enEstacion(qxi) || Via.enSalida(qxi)) {
                continue;
            }
            Vector3d q = alSuelo(qx, p.z + lz - Diseno.PIVOTE_Z, p.y);
            if (q == null) {
                continue;
            }
            Llegada l = new Llegada(s, trepa, Llegada.BESTIAS.contains(rol), q.x - p.x + Diseno.PIVOTE_X, q.y - p.y, q.z - p.z + Diseno.PIVOTE_Z);
            Asaltante a = spawn(rol, q, tipo, vida, store, ole, l.yaw, true);
            if (a == null) {
                return null;
            }
            a.llegada = l;
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(q).add(0, 0.4, 0), 0.8f);
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, local(p, s.x(), 0.6, s.borde() + s.lado() * 1.5), 0.6f);
            return a;
        }
        return null;
    }

    private void moverLlegadas(Vector3d p, float dt, Store<EntityStore> store) {
        caidos.removeIf(a -> !a.ref.isValid());
        for (Asaltante a : caidos) {
            volar(a, dt, store);
        }
        Iterator<Asaltante> it = vivos.iterator();
        while (it.hasNext()) {
            Asaltante a = it.next();
            if (a.vuelo != null && a.ref.isValid()) {
                volar(a, dt, store);
                continue;
            }
            if (!a.ref.isValid()) {
                continue;
            }
            float golpe = golpeDe(a, store);
            if (golpe > 0 && encajado(a, golpe, p, store)) {
                continue;
            }
            Llegada l = a.llegada;
            if (l == null) {
                continue;
            }
            Ref<EntityStore> obj = l.aBordo() && l.hueco == null ? pasajeroCercano(p, l, store) : null;
            double[] donde = obj == null ? null : enGrid(p, store.getComponent(obj, TransformComponent.getComponentType()).getPosition());
            boolean sigue = l.avanzar(Math.min(dt, 0.1), j.tren.velocidad, (x, z) -> sueloCerca(p, x, z, l.y), donde, l.aBordo() ? ocupadas(a) : null);
            if (!sigue) {
                quitar(a);
                it.remove();
                fin(a);
                continue;
            }
            for (Llegada.Aviso av : l.avisos) {
                mostrar(a, av, p, obj, donde, store);
            }
            l.avisos.clear();
            reponerMovimiento(a, golpe, dt, store);
            a.refrescoAnim -= dt;
            if (a.llegada != null && l.paso == Llegada.Paso.CARRERA && a.refrescoAnim <= 0) {
                a.refrescoAnim = PISADA_S;
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, deLlegada(p, l, 0.15), 0.3f);
            }
        }
    }

    private void mostrar(Asaltante a, Llegada.Aviso av, Vector3d p, Ref<EntityStore> obj, double[] donde, Store<EntityStore> store) {
        Llegada l = a.llegada;
        Vector3d aqui = deLlegada(p, l, 0);
        String propio = l.bestia ? null : Llegada.ANIMS;
        switch (av) {
            case CORRE -> {
                a.refrescoAnim = PISADA_S;
                animar(a, AnimationSlot.Movement, null, "Run", store);
            }
            case ACECHA -> {
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(aqui).add(0, 0.2, 0), 0.55f);
                sonar(a.rol.startsWith("Trork") ? "SFX_Trork_Exertion" : S + "Zarpa", true, aqui, store);
            }
            case IMPULSO -> {
                animar(a, AnimationSlot.Movement, null, "Idle", store);
                if (propio != null) {
                    animar(a, AnimationSlot.Action, propio, "Impulso", store);
                }
                sonar("SFX_Trork_Exertion", a.rol.startsWith("Trork"), aqui, store);
            }
            case DESPEGA -> {
                animar(a, AnimationSlot.Movement, null, l.bestia ? "JumpRun" : "Fall", store);
                if (propio != null) {
                    animar(a, AnimationSlot.Action, propio, "Vuelo", store);
                }
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, aqui.add(0, 0.3, 0), 0.9f);
            }
            case ATERRIZA -> {
                animar(a, AnimationSlot.Movement, null, "Idle", store);
                if (propio != null) {
                    animar(a, AnimationSlot.Action, propio, "Aterrizaje", store);
                }
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(aqui).add(0, 0.2, 0), 0.7f);
                sonar(S + "Aborda", true, aqui, store);
            }
            case AGARRA -> animar(a, AnimationSlot.Movement, null, "Jump", store);
            case TREPA -> {
                animar(a, AnimationSlot.Movement, null, "ClimbUp", store);
                sonar(S + "Trepa", true, aqui, store);
            }
            case SUBE -> {
                animar(a, AnimationSlot.Movement, null, "Idle", store);
                animar(a, AnimationSlot.Action, Llegada.ANIMS, "Subida", store);
                sonar("SFX_Player_Mantle", true, aqui, store);
            }
            case A_BORDO -> {
                animar(a, AnimationSlot.Movement, null, "Idle", store);
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(aqui).add(0, 0.1, 0), 0.4f);
                if (l.trepa) {
                    sonar(S + "Aborda", true, aqui, store);
                }
            }
            case QUIETO -> animar(a, AnimationSlot.Movement, null, "Idle", store);
            case ANDA -> animar(a, AnimationSlot.Movement, null, l.bestia ? "Run" : "Walk", store);
            case AMAGA -> {
                String[] at = Llegada.ATAQUES.get(a.rol);
                animar(a, AnimationSlot.Action, at != null ? at[0] : Llegada.ANIMS, at != null ? at[1] : "Golpe", store);
                Entidades.efecto(store, a.ref, AVISO_GOLPE, true);
                sonar(voz(a.rol, false), true, aqui, store);
            }
            case PEGA -> {
                Entidades.efecto(store, a.ref, AVISO_GOLPE, false);
                if (obj != null && donde != null && l.alcanza(donde)) {
                    try {
                        DamageSystems.executeDamage(obj, store, new Damage(new Damage.EntitySource(a.ref), DamageCause.PHYSICAL,
                                (float) (GOLPE_BASE + GOLPE_POR_NIVEL * nivel())));
                    } catch (Throwable fallo) {
                        LOG.log(Level.WARNING, "[OffTheRails] Asaltos: no se pudo dañar a un jugador", fallo);
                    }
                }
            }
            case EN_SU_SITIO -> {
                animar(a, AnimationSlot.Movement, null, "Idle", store);
                a.llegada = null;
            }
        }
    }

    private static void animar(Asaltante a, AnimationSlot hueco, String juego, String anim, Store<EntityStore> store) {
        try {
            if (juego == null && hueco == AnimationSlot.Movement) {
                moverse(a, anim, store);
            } else if (juego == null) {
                AnimationUtils.playAnimation(a.ref, hueco, anim, store);
            } else {
                AnimationUtils.playAnimation(a.ref, hueco, juego, anim, store);
            }
        } catch (Throwable ignorado) {
        }
    }

    private static void reponerMovimiento(Asaltante a, float golpe, double dt, Store<EntityStore> store) {
        if (golpe > 0) {
            a.reponer = 0.45;
        }
        if (a.reponer > 0 && (a.reponer -= dt) <= 0 && !a.moviendo.equals("Idle")) {
            animar(a, AnimationSlot.Movement, null, a.moviendo, store);
        }
    }

    private static float golpeDe(Asaltante a, Store<EntityStore> store) {
        EntityStatMap st = store.getComponent(a.ref, EntityStatMap.getComponentType());
        var v = st == null ? null : st.get(DefaultEntityStatTypes.getHealth());
        if (v == null) {
            return 0;
        }
        float golpe = a.vidaVista < 0 ? 0 : a.vidaVista - v.get();
        a.vidaVista = v.get();
        return golpe > 0.01f ? golpe : 0;
    }

    private boolean encajado(Asaltante a, float golpe, Vector3d p, Store<EntityStore> store) {
        Llegada l = a.llegada;
        boolean encima = l != null ? !l.enTierra() : a.tipo == Tipo.SABOTEADOR;
        if (a.tipo == Tipo.JEFE || l == null && !encima || store.getComponent(a.ref, DeathComponent.getComponentType()) != null) {
            return false;
        }
        boolean chapa = Enlace.multDanoTren < 0.999;
        var v = store.getComponent(a.ref, EntityStatMap.getComponentType()).get(DefaultEntityStatTypes.getHealth());
        if (encima && (golpe >= (chapa ? TIRA_GOLPE_CHAPA : TIRA_GOLPE) || v.get() <= v.getMax() * (chapa ? TIRA_VIDA_CHAPA : TIRA_VIDA))) {
            return despedirUno(a);
        }
        Entidades.efecto(store, a.ref, "Red_Flash", true);
        if (l != null) {
            Entidades.efecto(store, a.ref, AVISO_GOLPE, false);
            Ref<EntityStore> quien = masCercano(a, store);
            TransformComponent tq = quien == null ? null : store.getComponent(quien, TransformComponent.getComponentType());
            l.encajar(tq == null ? null : enGrid(p, tq.getPosition()));
        }
        return false;
    }

    private static final String AVISO_GOLPE = "Unblockable";

    private static String voz(String rol, boolean cae) {
        if (rol.startsWith("Trork")) {
            return cae ? "SFX_Trork_Death" : "SFX_Trork_Alerted";
        }
        if (rol.startsWith("Wolf")) {
            return cae ? "SFX_Wolf_Death" : "SFX_Wolf_Alerted";
        }
        if (rol.startsWith("Hyena")) {
            return cae ? "SFX_Hyena_Death" : "SFX_Hyena_Alerted";
        }
        if (rol.startsWith("Skeleton")) {
            return cae ? "SFX_Skeleton_Death_1" : "SFX_Skeleton_Alerted";
        }
        return cae ? "SFX_Goblin_Pilot_Fall_Scream" : "SFX_Trork_Exertion";
    }

    private static void moverse(Asaltante a, String anim, Store<EntityStore> store) {
        a.moviendo = anim;
        a.reponer = -1;
        fijarMovimiento(a, anim, store);
        if (anim.equals("Idle")) {
            AnimationUtils.stopAnimation(a.ref, AnimationSlot.Status, store);
        } else {
            AnimationUtils.playAnimation(a.ref, AnimationSlot.Status, anim, store);
        }
    }

    private static void fijarMovimiento(Asaltante a, String anim, Store<EntityStore> store) {
        var mc = store.getComponent(a.ref, com.hypixel.hytale.server.core.modules.entity.component.ModelComponent.getComponentType());
        if (mc == null || mc.getModel() == null || !mc.getModel().getAnimationSetMap().containsKey(anim)) {
            return;
        }
        var activa = store.getComponent(a.ref, com.hypixel.hytale.server.core.modules.entity.component.ActiveAnimationComponent.getComponentType());
        if (activa == null) {
            activa = new com.hypixel.hytale.server.core.modules.entity.component.ActiveAnimationComponent();
            store.putComponent(a.ref, com.hypixel.hytale.server.core.modules.entity.component.ActiveAnimationComponent.getComponentType(), activa);
        }
        activa.setPlayingAnimation(AnimationSlot.Status, anim.equals("Idle") ? null : anim);
        var mov = store.getComponent(a.ref, com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent.getComponentType());
        if (mov != null && mov.getMovementStates() != null) {
            var m = mov.getMovementStates();
            m.running = anim.equals("Run");
            m.walking = anim.equals("Walk");
            m.climbing = anim.equals("ClimbUp");
            m.falling = anim.equals("Fall");
            m.jumping = anim.startsWith("Jump");
            m.idle = m.horizontalIdle = anim.equals("Idle");
            m.onGround = !m.climbing && !m.falling && !m.jumping;
        }
    }

    private static void sonar(String id, boolean si, Vector3d donde, Store<EntityStore> store) {
        int i = si ? com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent.getAssetMap().getIndex(id) : -1;
        if (i >= 0) {
            com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent3d(i, com.hypixel.hytale.protocol.SoundCategory.SFX, donde, store);
        }
    }

    private double[] enGrid(Vector3d p, Vector3d q) {
        Vector3d l = Vagones.aLocal(j.tren, p, q);
        return new double[]{l.x + Diseno.PIVOTE_X, l.y, l.z + Diseno.PIVOTE_Z};
    }

    private boolean enCabina(Vector3d p, Vector3d q) {
        double[] l = enGrid(p, q);
        return Diseno.enCabina(l[0], l[1] + Diseno.PIVOTE_Y, l[2]);
    }

    private Ref<EntityStore> pasajeroCercano(Vector3d p, Llegada l, Store<EntityStore> store) {
        Ref<EntityStore> mejor = null;
        double md = Double.MAX_VALUE;
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> r = pr.getReference();
            TransformComponent t = r == null || !r.isValid() ? null : store.getComponent(r, TransformComponent.getComponentType());
            if (t == null || !j.tren.encima(p, t.getPosition()) || store.getComponent(r, DeathComponent.getComponentType()) != null) {
                continue;
            }
            double[] q = enGrid(p, t.getPosition());
            double d = Math.hypot(q[0] - l.x, q[2] - l.z);
            if (d < md) {
                md = d;
                mejor = r;
            }
        }
        return mejor;
    }

    private boolean[][] ocupadas(Asaltante yo) {
        Llegada.Mapa m = Llegada.mapa();
        boolean[][] o = new boolean[m.n][Llegada.Mapa.ANCHO];
        for (Asaltante a : vivos) {
            boolean clavado = a.tipo == Tipo.SABOTEADOR && a.llegada == null;
            if (a == yo || !clavado && (a.llegada == null || !a.llegada.aBordo())) {
                continue;
            }
            int i = (int) Math.floor(clavado ? a.lx : a.llegada.x) - m.x0, k = (int) Math.floor(clavado ? a.lz : a.llegada.z) - Diseno.Z0;
            if (i >= 0 && k >= 0 && i < m.n && k < Llegada.Mapa.ANCHO) {
                o[i][k] = true;
            }
        }
        return o;
    }

    private double sueloCerca(Vector3d p, double lx, double lz, double y) {
        int bx = (int) Math.floor(p.x + lx - Diseno.PIVOTE_X), bz = (int) Math.floor(p.z + lz - Diseno.PIVOTE_Z);
        double yo = p.y + y, mejor = Double.NaN;
        int alto = (int) Math.floor(yo) + 5, libres = 0;
        for (int yb = alto; yb >= alto - 14; yb--) {
            int id = Bloques.get(j.mundo, bx, yb, bz);
            if (id == Bloques.SIN_CARGAR) {
                return Double.NaN;
            }
            BlockType bt = id <= 0 ? null : BlockType.getAssetMap().getAsset(id);
            if (bt == null || bt.getMaterial() != BlockMaterial.Solid) {
                libres++;
                continue;
            }
            if (libres >= 2) {
                double s = yb + 1.0;
                if (Double.isNaN(mejor) || Math.abs(s - yo) < Math.abs(mejor - yo)) {
                    mejor = s;
                }
            }
            libres = 0;
        }
        return Double.isNaN(mejor) ? mejor : mejor - p.y;
    }

    int saboteadores(int cuantos, int ole, Store<EntityStore> store) {
        Vector3d p = j.tren.posicion();
        if (p == null) {
            return 0;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int n = jugadores();
        int hechos = 0;
        for (int i = 0; i < cuantos; i++) {
            double[] hueco = huecoLibre();
            if (hueco == null) {
                break;
            }
            String rol = SAB_ROLES[r.nextInt(SAB_ROLES.length)];
            Asaltante a = correr(p, rol, true, Tipo.SABOTEADOR, 1f, ole, i, hueco[0], store);
            if (a != null) {
                a.llegada.hueco = hueco;
            } else {
                a = spawn(rol, local(p, hueco[0], 0.0, hueco[1]), Tipo.SABOTEADOR, 1f, store, ole, (float) (-Math.PI / 2));
            }
            if (a == null) {
                break;
            }
            a.lx = hueco[0];
            a.lz = hueco[1];
            a.vidaFija = (float) ((SAB_VIDA_BASE + SAB_VIDA_POR_NIVEL * nivel()) * (1 + 0.2 * (n - 1)));
            hechos++;
        }
        return hechos;
    }

    void recolocarSaboteadores() {
        double[][] h = huecos();
        int i = 0;
        vivos.removeIf(a -> {
            if (a.llegada == null || a.llegada.recolocar()) {
                return false;
            }
            quitar(a);
            fin(a);
            return true;
        });
        for (Asaltante a : vivos) {
            if (a.tipo != Tipo.SABOTEADOR) {
                continue;
            }
            if (i < h.length) {
                a.lx = h[i][0];
                a.lz = h[i][1];
            } else {
                a.lx = h[h.length - 1][0];
                a.lz = h[h.length - 1][1];
            }
            if (a.llegada != null) {
                a.llegada.hueco = new double[]{a.lx, a.lz};
            }
            i++;
        }
    }

    int sacudir(float dano) {
        int n = 0;
        for (Asaltante a : new ArrayList<>(vivos)) {
            if (a.llegada == null || !a.llegada.aBordo() || !a.ref.isValid()) {
                continue;
            }
            Store<EntityStore> st = a.ref.getStore();
            if (st.getComponent(a.ref, DeathComponent.getComponentType()) == null) {
                DamageSystems.executeDamage(a.ref, st, new Damage(new Damage.EnvironmentSource("hs_tren"), DamageCause.PHYSICAL, dano));
                n++;
            }
        }
        return n;
    }

    List<Ref<EntityStore>> blancos() {
        List<Ref<EntityStore>> l = new ArrayList<>();
        for (Asaltante a : vivos) {
            if (a.vuelo == null && a.ref.isValid() && a.ref.getStore().getComponent(a.ref, DeathComponent.getComponentType()) == null) {
                l.add(a.ref);
            }
        }
        return l;
    }

    int despedir(int cuantos) {
        int n = 0;
        for (Asaltante a : vivos) {
            if (n >= cuantos) {
                break;
            }
            boolean encima = a.llegada != null ? !a.llegada.enTierra() : a.tipo == Tipo.SABOTEADOR;
            if (a.vuelo != null || a.tipo == Tipo.JEFE || !encima || !a.ref.isValid()) {
                continue;
            }
            Store<EntityStore> st = a.ref.getStore();
            TransformComponent t = st.getComponent(a.ref, TransformComponent.getComponentType());
            if (t == null || st.getComponent(a.ref, DeathComponent.getComponentType()) != null || !despedirUno(a)) {
                continue;
            }
            if (n == 0) {
                sonar(S + "Despedido", true, t.getPosition(), st);
            }
            n++;
        }
        return n;
    }

    private boolean despedirUno(Asaltante a) {
        if (a.vuelo != null || !a.ref.isValid()) {
            return false;
        }
        Store<EntityStore> st = a.ref.getStore();
        TransformComponent t = st.getComponent(a.ref, TransformComponent.getComponentType());
        if (t == null) {
            return false;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vector3d q = t.getPosition();
        double lado = (a.llegada != null ? a.llegada.z : a.lz) >= Diseno.ZC + 0.5 ? 1 : -1;
        boolean vuela = a.tipo == Tipo.VOLADOR;
        a.vuelo = new double[]{q.x, q.y + 0.3, q.z, j.tren.velocidad * 0.7 + r.nextDouble(-2, 2),
                vuela ? r.nextDouble(2, 4) : r.nextDouble(11, 14), lado * (vuela ? r.nextDouble(4, 6) : r.nextDouble(8, 12)), 0};
        boolean bestia = a.llegada != null && a.llegada.bestia;
        a.llegada = null;
        Entidades.efecto(st, a.ref, AVISO_GOLPE, false);
        Entidades.efecto(st, a.ref, "Red_Flash", true);
        animar(a, AnimationSlot.Movement, null, bestia ? "JumpRun" : "Fall", st);
        if (!bestia) {
            animar(a, AnimationSlot.Action, Llegada.ANIMS, "Vuelo", st);
        }
        Efectos.fx(j.mundo, Efectos.P_VAPOR, new Vector3d(q).add(0, 0.5, 0), 0.8f);
        Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(q).add(0, 0.3, 0), 1.0f);
        sonar(S + "Zarpa", true, q, st);
        sonar(voz(a.rol, true), true, q, st);
        return true;
    }

    private void volar(Asaltante a, float dt, Store<EntityStore> store) {
        double[] v = a.vuelo;
        TransformComponent t = store.getComponent(a.ref, TransformComponent.getComponentType());
        if (t == null) {
            return;
        }
        if (v[6] > 90) {
            v[6] += dt;
            if (v[6] > 91.5 && a.ref.isValid() && !store.isProcessing()) {
                store.removeEntity(a.ref, RemoveReason.REMOVE);
            }
            return;
        }
        v[6] += dt;
        v[4] -= 16 * dt;
        for (int i = 0; i < 3; i++) {
            v[i] += v[i + 3] * dt;
        }
        t.setPosition(new Vector3d(v[0], v[1], v[2]));
        t.setRotation(new Rotation3f((float) Math.IEEEremainder(v[6] * 9, Math.PI * 2), v[5] > 0 ? (float) Math.PI : 0f,
                (float) (0.5 * Math.sin(v[6] * 7))));
        a.refrescoAnim -= dt;
        if (a.refrescoAnim <= 0) {
            a.refrescoAnim = 0.12;
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(v[0], v[1], v[2]), 0.35f);
        }
        Velocity vel = store.getComponent(a.ref, Velocity.getComponentType());
        if (vel != null) {
            vel.set(0, 0, 0);
        }
        if (v[4] < 0 && v[1] < j.tren.baseY - (a.tipo == Tipo.VOLADOR && Tramos.zona(nivel()) >= 2 ? 25 : 3.4) || v[6] > 3) {
            v[6] = 99;
            t.setRotation(new Rotation3f(0f, 0f, 0f));
            Efectos.fx(j.mundo, Efectos.P_POLVAREDA, new Vector3d(v[0], v[1], v[2]), 1.2f);
            sonar(S + "Baja", true, new Vector3d(v[0], v[1], v[2]), store);
            if (store.getComponent(a.ref, DeathComponent.getComponentType()) == null) {
                DamageSystems.executeDamage(a.ref, store, new Damage(new Damage.EnvironmentSource("hs_tren"), DamageCause.PHYSICAL, 9999f));
            }
        }
    }

    int nuevaOleada() {
        return ++oleadaActual;
    }

    private double[] huecoLibre() {
        for (double[] h : huecos()) {
            boolean ocupado = false;
            for (Asaltante a : vivos) {
                if (a.tipo == Tipo.SABOTEADOR && a.lx == h[0] && a.lz == h[1]) {
                    ocupado = true;
                    break;
                }
            }
            if (!ocupado) {
                return h;
            }
        }
        return null;
    }

    private boolean tieneJefe() {
        for (Asaltante a : vivos) {
            if (a.tipo == Tipo.JEFE) {
                return true;
            }
        }
        return false;
    }

    private Vector3d local(Vector3d piv, double lx, double ly, double lz) {
        return Vagones.enTren(j.tren, piv, lx - Diseno.PIVOTE_X, ly, lz - Diseno.PIVOTE_Z);
    }

    private static Vector3d localTierra(Vector3d piv, double lx, double ly, double lz) {
        return new Vector3d(piv.x + lx - Diseno.PIVOTE_X, piv.y + ly, piv.z + lz - Diseno.PIVOTE_Z);
    }

    private Vector3d deLlegada(Vector3d piv, Llegada l, double mas) {
        return l.enTierra() ? localTierra(piv, l.x, l.y + mas, l.z) : local(piv, l.x, l.y + mas, l.z);
    }

    private Rotation3f dePie(double lx, float yaw) {
        return Vagones.orientar(j.tren, lx, 0f, yaw, 0f);
    }

    private Vector3d alSuelo(double x, double z, double yVia) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        int y0 = (int) Math.floor(yVia) + 14;
        int libres = 0;
        for (int y = y0; y >= y0 - 30; y--) {
            int id = Bloques.get(j.mundo, bx, y, bz);
            if (id == Bloques.SIN_CARGAR) {
                return null;
            }
            BlockType bt = id <= 0 ? null : BlockType.getAssetMap().getAsset(id);
            boolean solido = bt != null && bt.getMaterial() == BlockMaterial.Solid;
            if (!solido) {
                libres++;
                continue;
            }
            if (libres >= 2) {
                return new Vector3d(bx + 0.5, y + 1.0, bz + 0.5);
            }
            libres = 0;
        }
        return null;
    }

    private Asaltante spawn(String rol, Vector3d pos, Tipo tipo, float vida, Store<EntityStore> store, int ole, float yaw) {
        return spawn(rol, pos, tipo, vida, store, ole, yaw, false);
    }

    private Asaltante spawn(String rol, Vector3d pos, Tipo tipo, float vida, Store<EntityStore> store, int ole, float yaw, boolean llevado) {
        if (vivos.size() >= tope()) {
            return null;
        }
        if (!Bloques.cargado(j.mundo, (int) Math.floor(pos.x), (int) Math.floor(pos.y), (int) Math.floor(pos.z))) {
            return null;
        }
        try {
            NPCPlugin npc = NPCPlugin.get();
            int idx = npc == null ? -1 : npc.getIndex(rol);
            if (idx < 0) {
                if (!avisoRol) {
                    avisoRol = true;
                    LOG.log(Level.WARNING, "[OffTheRails] Asaltos: no existe el rol de NPC " + rol);
                }
                return null;
            }
            boolean congelar = llevado || tipo == Tipo.SABOTEADOR;
            var par = npc.spawnEntity(store, idx, pos, new Rotation3f(0f, yaw, 0f), null, (c, holder, s) -> {
                holder.ensureComponent(EntityStore.REGISTRY.getNonSerializedComponentType());
                if (congelar) {
                    holder.putComponent(Frozen.getComponentType(), Frozen.get());
                }
            }, null);
            if (par == null || par.first() == null || !par.first().isValid()) {
                return null;
            }
            Asaltante a = new Asaltante(par.first(), tipo, rol, vida);
            a.oleada = ole;
            a.evento = creandoEvento;
            vivos.add(a);
            if (!a.evento) {
                oleadas.merge(ole, 1, Integer::sum);
            }
            sinBotinVanilla(a, store);
            return a;
        } catch (Throwable fallo) {
            if (!avisoNpc) {
                avisoNpc = true;
                LOG.log(Level.WARNING, "[OffTheRails] Asaltos: no se pudo crear el NPC " + rol, fallo);
            }
            return null;
        }
    }

    private void fin(Asaltante a) {
        Integer q = oleadas.get(a.oleada);
        if (q == null) {
            return;
        }
        if (q <= 1) {
            oleadas.remove(a.oleada);
            if (!j.retirado && j.estado != Juego.Estado.FINAL) {
                Partida.P.asaltosRechazados.incrementAndGet();
            }
        } else {
            oleadas.put(a.oleada, q - 1);
        }
    }

    private void detectarBajas(Store<EntityStore> store) {
        Iterator<Asaltante> it = vivos.iterator();
        while (it.hasNext()) {
            Asaltante a = it.next();
            if (!a.ref.isValid()) {
                it.remove();
                fin(a);
                if (a.tipo == Tipo.JEFE) {
                    jefePerdido();
                }
                continue;
            }
            if (store.getComponent(a.ref, DeathComponent.getComponentType()) != null) {
                it.remove();
                Partida.P.abatidos.incrementAndGet();
                TransformComponent donde = store.getComponent(a.ref, TransformComponent.getComponentType());
                boolean encima = a.llegada != null ? !a.llegada.enTierra() : a.tipo == Tipo.SABOTEADOR || a.tipo == Tipo.VOLADOR;
                if (a.vuelo != null ? a.vuelo[6] < 90 : encima && a.tipo != Tipo.JEFE && despedirUno(a)) {
                    caidos.add(a);
                }
                if (donde != null) {
                    Efectos.fx(j.mundo, Efectos.P_BAJA, new Vector3d(donde.getPosition()).add(0, 0.9, 0), a.tipo == Tipo.JEFE ? 2.2f : 1.2f);
                    if (a.tipo != Tipo.JEFE && a.vuelo == null) {
                        sonar(S + "Baja", true, new Vector3d(donde.getPosition()), store);
                    }
                }
                if (a.evento && ev != null) {
                    ev.abatidos++;
                }
                fin(a);
                if (a.tipo != Tipo.JEFE) {
                    try {
                        soltarBotin(a, store);
                    } catch (Throwable fallo) {
                        LOG.log(Level.WARNING, "[OffTheRails] Asaltos: no se pudo soltar el botin de " + a.rol, fallo);
                    }
                }
                if (a.tipo == Tipo.SABOTEADOR || a.llegada != null || a.vuelo != null) {
                    try {
                        store.removeComponentIfExists(a.ref, Frozen.getComponentType());
                    } catch (Throwable ignorado) {
                    }
                }
                if (a.tipo == Tipo.JEFE) {
                    botinJefe(store);
                }
            }
        }
    }

    void arrastrarTick(Store<EntityStore> store, Vector3d p, double dx) {
        if (!presas.isEmpty()) {
            arrastrarPresas(store, p);
        }
        if (vivos.isEmpty()) {
            return;
        }
        Vector3d via = new Vector3d(p.x, j.tren.baseY + j.tren.navY, p.z);
        for (Asaltante a : vivos) {
            if (!a.ref.isValid()) {
                continue;
            }
            TransformComponent t = store.getComponent(a.ref, TransformComponent.getComponentType());
            if (t == null) {
                continue;
            }
            if (a.vuelo != null) {
                continue;
            }
            if (a.llegada != null) {
                if (store.getComponent(a.ref, DeathComponent.getComponentType()) == null) {
                    Llegada l = a.llegada;
                    t.setPosition(l.enTierra() ? localTierra(via, l.x, l.y, l.z) : local(p, l.x, l.y, l.z));
                    t.setRotation(l.enTierra() ? new Rotation3f(0f, l.yaw, 0f) : dePie(l.x, l.yaw));
                    HeadRotation cabeza = store.getComponent(a.ref, HeadRotation.getComponentType());
                    if (cabeza != null) {
                        cabeza.setRotation(new Rotation3f(0f, l.yaw, 0f));
                    }
                    Velocity v = store.getComponent(a.ref, Velocity.getComponentType());
                    if (v != null) {
                        v.set(0, 0, 0);
                    }
                }
                continue;
            }
            if (a.tipo == Tipo.SABOTEADOR) {
                if (store.getComponent(a.ref, DeathComponent.getComponentType()) == null) {
                    t.setPosition(local(p, a.lx, 0.0, a.lz));
                    t.setRotation(dePie(a.lx, (float) (-Math.PI / 2)));
                }
                continue;
            }
            if (a.tipo != Tipo.VOLADOR || store.getComponent(a.ref, Frozen.getComponentType()) != null
                    || store.getComponent(a.ref, DeathComponent.getComponentType()) != null) {
                continue;
            }
            Vector3d q = t.getPosition();
            a.lz = q.z - p.z + Diseno.PIVOTE_Z;
            if (dx <= 0 || dx > 5) {
                continue;
            }
            Fases.Fase f = Fases.actual();
            t.setPosition(new Vector3d(Math.max(p.x + f.x0 - 2, Math.min(p.x + f.x1 + 6, q.x + dx)),
                    Math.max(p.y + 1, Math.min(p.y + 10, q.y)), Math.max(p.z - 10, Math.min(p.z + 10, q.z))));
        }
    }

    void alArrancar(Vector3d p, Store<EntityStore> store) {
        int caen = 0;
        for (Asaltante a : vivos) {
            if (!a.aBordo || !a.ref.isValid()) {
                continue;
            }
            a.aBordo = false;
            TransformComponent t = store.getComponent(a.ref, TransformComponent.getComponentType());
            if (t == null) {
                continue;
            }
            Vector3d q = t.getPosition();
            int lado = q.z >= p.z ? 1 : -1;
            Vector3d abajo = alSuelo(q.x, p.z + lado * 9, p.y);
            t.setPosition(abajo != null ? abajo : new Vector3d(q.x, p.y - 4, p.z + lado * 9));
            caen++;
        }
        if (caen > 0) {
            quitarFranja();
            j.titularTodosPeq(T.r("hstren.asalto.arranca"), T.r(caen == 1 ? "hstren.asalto.arranca.uno" : "hstren.asalto.arranca.varios"));
        }
    }

    private boolean hayABordo() {
        for (Asaltante a : vivos) {
            if (a.aBordo) {
                return true;
            }
        }
        return false;
    }

    private void barrer(Vector3d p, Store<EntityStore> store) {
        int nivel = nivel();
        saboteando = false;
        picando = 0;
        boolean aire = Tramos.zona(nivel) >= 2;
        Iterator<Asaltante> it = vivos.iterator();
        while (it.hasNext()) {
            Asaltante a = it.next();
            if (!a.ref.isValid() || a.vuelo != null) {
                continue;
            }
            TransformComponent t = store.getComponent(a.ref, TransformComponent.getComponentType());
            if (t == null) {
                continue;
            }
            Vector3d q = t.getPosition();
            a.ultima = new Vector3d(q);
            if (a.llegada == null && (q.x < p.x - ATRAS || q.y < p.y - CAIDA || Math.abs(q.z - p.z) > LADO)) {
                quitar(a);
                it.remove();
                fin(a);
                if (a.tipo == Tipo.JEFE) {
                    jefePerdido();
                }
                continue;
            }
            a.segundos++;
            if (aire && a.tipo == Tipo.VOLADOR && a.segundos >= PICA_DESDE && !Cinematica.activa && pica(q, p)
                    && store.getComponent(a.ref, Frozen.getComponentType()) == null) {
                picando++;
            }
            if (!a.sinBotinVanilla) {
                sinBotinVanilla(a, store);
            }
            if (!a.preparado && a.segundos >= 1) {
                preparar(a, store);
            }
            if (a.llegada != null || a.vuelo != null) {
                continue;
            }
            if (a.tipo == Tipo.SABOTEADOR) {
                animarSaboteador(a, store);
            } else if (a.tipo == Tipo.VOLADOR || a.aBordo) {
                try {
                    NPCComponent npc = store.getComponent(a.ref, NPCComponent.getComponentType());
                    if (npc != null) {
                        npc.setLeashPoint(new Vector3d(q));
                    }
                } catch (Throwable ignorado) {
                }
            }
            if (a.tipo == Tipo.SABOTEADOR
                    && enCabina(p, q)) {
                saboteando = true;
                sumarDanoCaldera(DANO_CALDERA_BASE + DANO_CALDERA_POR_NIVEL * nivel);
            }
        }
        if (saboteando) {
            boolean primero = freno <= 0;
            freno = FRENO_SEGUNDOS;
            if (primero || avisoCaldera <= 0) {
                avisoCaldera = 8;
                j.titularTodosPeq(T.r("hstren.asalto.sabotean"), T.r("hstren.asalto.sabotean.sub"));
            }
        }
        if (picando > 0) {
            freno = Math.max(freno, PICA_FRENO);
            if (avisoPica <= 0 && !saboteando) {
                avisoPica = 10;
                j.titularTodosPeq(picando == 1 ? T.r("hstren.asalto.pica.uno") : T.r("hstren.asalto.pica.varios", "n", picando),
                        T.r("hstren.asalto.pica.sub"));
            }
        }
    }

    private static boolean pica(Vector3d q, Vector3d p) {
        Fases.Fase f = Fases.actual();
        return q.x >= p.x + f.x0 - 2 && q.x <= p.x + f.x1 + 4 && Math.abs(q.z - p.z) < 10 && q.y > p.y - 2 && q.y < p.y + 12;
    }

    private void animarSaboteador(Asaltante a, Store<EntityStore> store) {
        a.anim -= 1;
        if (a.anim > 0) {
            return;
        }
        String[] an = SAB_ANIMS.get(a.rol);
        if (an == null || an.length == 0) {
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        a.anim = 1 + r.nextInt(2);
        try {
            AnimationUtils.playAnimation(a.ref, AnimationSlot.Action, an[r.nextInt(an.length)], store);
        } catch (Throwable ignorado) {
        }
    }

    private void preparar(Asaltante a, Store<EntityStore> store) {
        a.preparado = true;
        try {
            if (a.vidaFija > 0 || a.vida > 1.001f) {
                EntityStatMap st = store.getComponent(a.ref, EntityStatMap.getComponentType());
                int hp = DefaultEntityStatTypes.getHealth();
                if (st != null && st.get(hp) != null && st.get(hp).getMax() > 0) {
                    float mult = a.vidaFija > 0 ? a.vidaFija / st.get(hp).getMax() : a.vida;
                    st.putModifier(hp, MOD_VIDA, new StaticModifier(Modifier.ModifierTarget.MAX, StaticModifier.CalculationType.MULTIPLICATIVE, mult));
                    st.maximizeStatValue(hp);
                    a.vidaVista = -1;
                } else {
                    a.preparado = a.segundos > 5;
                }
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Asaltos: no se pudo ajustar la vida de " + a.rol, fallo);
        }
        if (a.tipo == Tipo.SABOTEADOR) {
            return;
        }
        try {
            Ref<EntityStore> obj = masCercano(a, store);
            MarkedEntitySupport m = obj == null ? null : store.getComponent(a.ref, MarkedEntitySupport.getComponentType());
            if (m != null && m.getMarkedEntitySlotCount() > 0) {
                m.setMarkedEntity(MarkedEntitySupport.DEFAULT_TARGET_SLOT, obj);
            }
        } catch (Throwable ignorado) {
        }
    }

    private Ref<EntityStore> masCercano(Asaltante a, Store<EntityStore> store) {
        TransformComponent ta = store.getComponent(a.ref, TransformComponent.getComponentType());
        if (ta == null) {
            return null;
        }
        Ref<EntityStore> mejor = null;
        double md = Double.MAX_VALUE;
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> r = pr.getReference();
            TransformComponent tj = r == null || !r.isValid() ? null : store.getComponent(r, TransformComponent.getComponentType());
            if (tj == null) {
                continue;
            }
            double d = tj.getPosition().distanceSquared(ta.getPosition());
            if (d < md) {
                md = d;
                mejor = r;
            }
        }
        return mejor;
    }

    private void jefePerdido() {
        jefeHecho = false;
        jefeEn = marcha + JEFE_REINTENTO;
        j.titularTodosPeq(T.r("hstren.asalto.minijefeAtras"), T.r("hstren.asalto.minijefeAtras.sub"));
    }

    private void botinJefe(Store<EntityStore> store) {
        j.titularTodosPeq(T.r("hstren.asalto.minijefeDerrotado"), T.r("hstren.asalto.minijefeDerrotado.sub"));
        Efectos.botin(j.tren, j.mundo);
        premio(store, 3 + nivel() / 2, T.r("hstren.premio.minijefe"));
    }

    private void premio(Store<EntityStore> store, int tiradas, String titulo) {
        Tramos.Tramo t = Tramos.TRAMOS[Math.min(j.tramo, Tramos.TRAMOS.length - 1)];
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid() || store.getComponent(ref, DeathComponent.getComponentType()) != null) {
                continue;
            }
            StringBuilder sb = new StringBuilder();
            try {
                CombinedItemContainer inv = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
                if (inv == null) {
                    continue;
                }
                for (int i = 0; i < tiradas; i++) {
                    Tramos.Botin b = t.tirar();
                    var tx = inv.addItemStack(new ItemStack(b.item(), b.max()));
                    if (tx.succeeded()) {
                        sb.append(sb.length() == 0 ? "" : ", ").append(T.r("hstren.premio.linea", "n", b.max(), "item", Tramos.item(b.item())));
                    }
                }
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Asaltos: no se pudo dar el premio a " + pr.getUsername(), fallo);
            }
            j.tituloLuego(pr, titulo, sb.length() == 0 ? T.r("hstren.premio.lleno") : sb.toString(), 3.5);
        }
    }

    private void sinBotinVanilla(Asaltante a, Store<EntityStore> store) {
        try {
            NPCComponent npc = store.getComponent(a.ref, NPCComponent.getComponentType());
            Role role = npc == null ? null : npc.getRole();
            if (role != null) {
                if (!role.hasDroppedDeathItems()) {
                    role.setDeathItemsDropped();
                }
                a.sinBotinVanilla = true;
            }
        } catch (Throwable ignorado) {
            a.sinBotinVanilla = a.segundos > 5;
        }
    }

    private void soltarBotin(Asaltante a, Store<EntityStore> store) {
        Tramos.Tramo t = Tramos.TRAMOS[Math.min(j.tramo, Tramos.TRAMOS.length - 1)];
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<ItemStack> botin = new ArrayList<>();
        List<String> nombres = new ArrayList<>();
        int tiradas = 1 + (a.evento && r.nextDouble() < 0.35 ? 1 : 0);
        for (int i = 0; i < tiradas; i++) {
            Tramos.Botin b = t.tirar();
            botin.add(new ItemStack(b.item(), r.nextInt(b.min(), b.max() + 1)));
            nombres.add(Tramos.item(b.item()));
        }
        TransformComponent tc = store.getComponent(a.ref, TransformComponent.getComponentType());
        Vector3d q = tc != null ? new Vector3d(tc.getPosition()) : a.ultima;
        if (a.tipo == Tipo.SABOTEADOR || a.tipo == Tipo.VOLADOR || a.vuelo != null || a.llegada != null && !a.llegada.enTierra()) {
            Ref<EntityStore> obj = masCercano(a, store);
            CombinedItemContainer inv = obj == null ? null : InventoryComponent.getCombined(store, obj, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            if (inv != null) {
                List<ItemStack> sobra = new ArrayList<>();
                StringBuilder txt = new StringBuilder();
                for (int i = 0; i < botin.size(); i++) {
                    ItemStack st = botin.get(i);
                    var tx = inv.addItemStack(st);
                    if (!tx.succeeded() || tx.getRemainder() != null) {
                        sobra.add(tx.getRemainder() != null ? tx.getRemainder() : st);
                    }
                    txt.append(i == 0 ? "" : ", ").append(T.r("hstren.premio.linea", "n", st.getQuantity(), "item", nombres.get(i)));
                }
                PlayerRef pr = store.getComponent(obj, PlayerRef.getComponentType());
                if (pr != null) {
                    pr.sendMessage(T.msg(pr, T.r("hstren.chat.botinAsalto", "lista", txt.toString())));
                }
                if (sobra.isEmpty()) {
                    return;
                }
                botin = sobra;
                TransformComponent tj = store.getComponent(obj, TransformComponent.getComponentType());
                q = tj != null ? new Vector3d(tj.getPosition()) : q;
            }
        }
        if (q == null) {
            return;
        }
        var holders = ItemComponent.generateItemDrops(store, botin, new Vector3d(q).add(0, 1, 0), new Rotation3f(0f, (float) (r.nextDouble() * Math.PI * 2), 0f));
        if (holders != null && holders.length > 0) {
            store.addEntities(holders, AddReason.SPAWN);
        }
    }

    private static long clave(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (y & 0xFFF) << 26) | (z & 0x3FFFFFF);
    }

    private void franja(Vector3d p) {
        int id = Bloques.id("Barrier");
        if (id == 0) {
            if (!avisoBarrera) {
                avisoBarrera = true;
                LOG.log(Level.WARNING, "[OffTheRails] Asaltos: falta el bloque Barrier; los asaltantes de suelo caeran a la via");
            }
            return;
        }
        int y = (int) Math.floor(p.y) - 1;
        int cz = (int) Math.floor(p.z);
        int desde = (int) Math.floor(p.x + Fases.actual().x0) - 1;
        int hasta = (int) Math.floor(p.x + Fases.actual().x1) + 4;
        if (!barreras.isEmpty() && y != franjaY) {
            quitarFranja();
        }
        franjaY = y;
        if (franjaHasta < desde - 1) {
            if (!barreras.isEmpty()) {
                quitarFranja();
            }
            franjaHasta = desde - 1;
            franjaDesde = desde;
        }
        while (franjaHasta < hasta) {
            int x = franjaHasta + 1;
            if (!Bloques.cargado(j.mundo, x, y, cz - 4) || !Bloques.cargado(j.mundo, x, y, cz + 4)) {
                break;
            }
            for (int z = cz - 4; z <= cz + 4; z++) {
                if (Bloques.get(j.mundo, x, y, z) == 0 && Bloques.set(j.mundo, x, y, z, id)) {
                    barreras.add(clave(x, y, z));
                }
            }
            franjaHasta = x;
        }
        while (franjaDesde < desde) {
            int x = franjaDesde;
            for (int z = cz - 4; z <= cz + 4; z++) {
                if (barreras.remove(clave(x, y, z)) && Bloques.get(j.mundo, x, y, z) == id) {
                    Bloques.set(j.mundo, x, y, z, 0);
                }
            }
            franjaDesde++;
        }
    }

    private void quitarFranja() {
        int id = Bloques.id("Barrier");
        for (long k : barreras) {
            int x = (int) (k >> 38), y = (int) ((k >> 26) & 0xFFF), z = (int) (k & 0x3FFFFFF);
            x = (x << 6) >> 6;
            z = (z << 6) >> 6;
            if (y >= 2048) {
                y -= 4096;
            }
            if (id != 0 && Bloques.get(j.mundo, x, y, z) == id) {
                Bloques.set(j.mundo, x, y, z, 0);
            }
        }
        barreras.clear();
        franjaDesde = franjaHasta = Integer.MIN_VALUE;
    }

    static boolean arponear(World w, Ref<EntityStore> presa, double xMundo, double zMundo, double segundos) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        if (j == null || j.retirado || j.asaltos == null) {
            return false;
        }
        return j.asaltos.enganchar(presa, xMundo, zMundo, segundos);
    }

    private boolean enganchar(Ref<EntityStore> presa, double xMundo, double zMundo, double segundos) {
        Vector3d p = j.ultimaPos;
        if (presa == null || !presa.isValid() || p == null || segundos <= 0) {
            return false;
        }
        Store<EntityStore> st = presa.getStore();
        if (st.isProcessing() || st.getComponent(presa, DeathComponent.getComponentType()) != null
                || st.getComponent(presa, Frozen.getComponentType()) != null || st.getComponent(presa, PlayerRef.getComponentType()) != null) {
            return false;
        }
        for (Presa q : presas) {
            if (q.ref.equals(presa)) {
                return false;
            }
        }
        double lx = Math.max(Diseno.x0() + 1, Math.min(Diseno.x1() - 1, xMundo - p.x + Diseno.PIVOTE_X));
        boolean norte = zMundo < p.z;
        double lz = Diseno.PIVOTE_Z + (norte ? -ARPON_LADO : ARPON_LADO);
        float yaw = norte ? (float) Math.PI : 0f;
        try {
            st.putComponent(presa, Frozen.getComponentType(), Frozen.get());
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Arpon: no se pudo congelar la presa", fallo);
            return false;
        }
        Presa colgada = new Presa(presa, lx, lz, yaw, System.nanoTime() + (long) (segundos * 1e9));
        colgada.ly = vivos.stream().anyMatch(a -> a.tipo == Tipo.VOLADOR && a.ref.equals(presa)) ? 0.6 : 0.0;
        TransformComponent antes = st.getComponent(presa, TransformComponent.getComponentType());
        colgada.desde = antes == null ? null : new Vector3d(antes.getPosition()).sub(p);
        presas.add(colgada);
        colocarPresa(st, colgada, p);
        return true;
    }

    private void colocarPresa(Store<EntityStore> store, Presa q, Vector3d p) {
        if (!q.ref.isValid() || store.getComponent(q.ref, DeathComponent.getComponentType()) != null) {
            return;
        }
        TransformComponent t = store.getComponent(q.ref, TransformComponent.getComponentType());
        if (t == null) {
            return;
        }
        Vector3d sitio = local(p, q.lx, q.ly, q.lz);
        double k = (System.nanoTime() - q.cogida) / 0.35e9;
        if (k < 1 && q.desde != null) {
            Vector3d origen = new Vector3d(p).add(q.desde);
            sitio.sub(origen).mul(k).add(origen);
        }
        t.setPosition(sitio);
        t.setRotation(dePie(q.lx, q.yaw));
        Velocity v = store.getComponent(q.ref, Velocity.getComponentType());
        if (v != null) {
            v.set(0, 0, 0);
        }
    }

    private void arrastrarPresas(Store<EntityStore> store, Vector3d p) {
        for (Presa q : presas) {
            colocarPresa(store, q, p);
        }
    }

    private void revisarPresas(Store<EntityStore> store, boolean todas) {
        long ahora = System.nanoTime();
        for (Iterator<Presa> it = presas.iterator(); it.hasNext(); ) {
            Presa q = it.next();
            if (!q.ref.isValid()) {
                it.remove();
                continue;
            }
            if (todas || ahora >= q.hasta || store.getComponent(q.ref, DeathComponent.getComponentType()) != null) {
                try {
                    store.removeComponentIfExists(q.ref, Frozen.getComponentType());
                } catch (Throwable fallo) {
                    LOG.log(Level.WARNING, "[OffTheRails] Arpon: no se pudo soltar la presa", fallo);
                }
                it.remove();
            }
        }
    }

    private void soltarPresas() {
        if (presas.isEmpty()) {
            return;
        }
        try {
            revisarPresas(j.mundo.getEntityStore().getStore(), true);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Arpon: no se pudieron soltar las presas", fallo);
            presas.clear();
        }
    }

    private void quitar(Asaltante a) {
        if (a.ref.isValid()) {
            try {
                a.ref.getStore().removeEntity(a.ref, RemoveReason.REMOVE);
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Asaltos: no se pudo quitar " + a.rol, fallo);
            }
        }
    }

    void heredar(Asaltos viejo) {
        tEvento = Math.min(TRAS_TUNEL_MAX, Math.max(TRAS_TUNEL, viejo.tEvento));
        jefePendiente = viejo.preparado ? !viejo.jefeHecho : viejo.jefePendiente || conMinijefe(viejo.nivel());
    }

    void limpiar() {
        soltarPresas();
        ev = null;
        clima(null);
        tEvento = Math.max(tEvento, 60);
        for (Asaltante a : vivos) {
            quitar(a);
        }
        vivos.clear();
        for (Asaltante a : caidos) {
            quitar(a);
        }
        caidos.clear();
        oleadas.clear();
        quitarFranja();
        freno = 0;
    }
}
