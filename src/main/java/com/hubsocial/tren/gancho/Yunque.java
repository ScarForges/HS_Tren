package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.NonSerialized;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.event.events.ecs.UseEntityEvent;
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.Interactable;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.modules.interaction.Interactions;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import org.joml.Vector3d;

final class Yunque {
    static final int GANCHO = 0, ESPADA = 1, ARCO = 2, ARMADURA = 3, TREN = 4, HUECOS = 8;
    private static final double[] PESO = {10, 6, 5, 6, 9, 7, 8, 5};
    private static final String[] ID = {"gancho", "espada", "arco", "armadura", "motor", "caldera", "grua", "blindaje"},
            ARMA = {null, "Weapon_Sword_", "Weapon_Shortbow_"};
    static final double COLUMNA = 0.66, FILA_ALTA = 2.14, FILA_BAJA = 1.56, FONDO = 0.12, TALLA = 0.36, TALLA_MAS = 0.12, FONDO_MAS = 0.16;
    private static final double CAJA_X = COLUMNA / 2, CAJA_Y = (FILA_ALTA - FILA_BAJA) / 2, CAJA_Z = 0.15, CAJA_BAJA = 0.06, CAJA_FONDO = 0.22;
    static final double SUELTA_S = 0.22, GRACIA_S = 1.0;
    private static final double RETRASO_S = 0.5;

    private static double sitioX(int i) {
        return (i % 4 - 1.5) * COLUMNA;
    }

    private static double sitioY(int i) {
        return i < TREN ? FILA_ALTA : FILA_BAJA;
    }

    private static final String MODELO_ARMADURA = "HS_Gancho_Pide_Armor_Wood_Head";
    static final double CERCA = 5, LEJOS = 7;
    static final double ARCO_Y = 1.84, ARCO_RX = 1.14, ARCO_RY = 0.22, ARCO_Z = 0.1;
    static final double EN_YUNQUE = 0.5, TABLERO = 1.125;
    static final double CAE_S = 0.16, CADENCIA_S = 0.3, FIESTA_S = 1.1, RACHA_S = 1.6;
    static final double ORO = 0.08, ORO_RACHA = 0.015;
    static final int ORO_CADA = 9;
    static final double AVISO_S = 45;
    static final float ESC_CARTEL = 0.5f, ESC_BRASA = 0.2f;
    static final double LARGO_MARTILLO = 45.0 / 64.0 * 0.6;

    private static final String P = "HS_Gancho_Yunque_", USO_NULO = "Root_Carry_Dropped_Block", PISTA = "hsgancho.interactionHints.";
    private static final String[] MODELO = {Variante.MESA_B, "HS_Gancho_Pide_Weapon_Sword_Crude", "HS_Gancho_Pide_Weapon_Shortbow_Crude",
            MODELO_ARMADURA, P + "Motor", P + "Caldera", "HS_Gancho_Grua", "HS_Gancho_Canon"};
    private static final double[][] POSE = {{1.25, 0.45}, {Math.PI / 2, 0.75}, {Math.PI / 2, 0.6}, {0.45, 0}, {0.6, 0}, {0.3, 0}, {1.9, 0}, {2.3, 0}};
    private static final String NADA_M = "HS_Gancho_Mesa_Vacio";
    private static final Map<String, Double> OTRAS = Map.of(Variante.MESA_B, 0.95, P + "Motor", 0.6, P + "Caldera", 1.5, P + "Carga", 0.52,
            P + "Blindaje", 1.04, P + "Vagones", 0.62);

    static final Map<World, Escena> ESCENAS = new ConcurrentHashMap<>();
    private static final Map<UUID, Escena> USABLES = new ConcurrentHashMap<>();
    static volatile boolean hayMejora;
    private static final Map<World, Double> AVISADO = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<World, Set<String>> LISTAS = Collections.synchronizedMap(new WeakHashMap<>());

    static final class Pieza {
        final int i;
        Ref<EntityStore> ref, icono, etiqueta;
        String texto = "", puesto;
        UUID id;
        double x, y = TABLERO, z;
        float esc = 0.02f;
        double vx, vy, vz, ve;
        String tinte;
        boolean usoYunque;
        double foco;

        Pieza(int i) {
            this.i = i;
        }

        void mover(double tx, double ty, double tz, double te, double dt) {
            int n = (int) Math.max(1, Math.min(8, Math.ceil(dt / 0.01)));
            double h = dt / n, w = 15, w2 = w * w, c = 2 * 0.62 * w;
            for (int s = 0; s < n; s++) {
                vx += (w2 * (tx - x) - c * vx) * h;
                vy += (w2 * (ty - y) - c * vy) * h;
                vz += (w2 * (tz - z) - c * vz) * h;
                ve += (w2 * 1.15 * (te - esc) - c * 0.9 * ve) * h;
                x += vx * h;
                y += vy * h;
                z += vz * h;
                esc = (float) Math.max(0.02, esc + ve * h);
            }
        }
    }

    static final class Escena {
        final World w;
        final Pieza[] piezas = new Pieza[HUECOS];
        final List<Ref<EntityStore>> brasas = new ArrayList<>(), materiales = new ArrayList<>();
        final String[] matModelo = new String[4];
        final boolean[] matGris = new boolean[4];
        final String[] matTinte = new String[4];
        Object[] arm;
        final String[] modelo = MODELO.clone(), modeloSig = new String[HUECOS];
        final List<Ref<EntityStore>> cuentas = new ArrayList<>();
        final String[] cuenta = new String[4], cuentaTinte = new String[4];
        UUID quien, visto, pulsoDe;
        double pulso = -9, solo;
        int golpeada;
        int mejorado = -1;
        Ref<EntityStore> cartel, martillo;
        String texto = "";
        int enYunque = -1, encendidas;
        double t, golpe = -9, fallo = -9, ultimo = -9, fiesta = -9, oroEn = -9, cartelDesde, revisado = -9;
        boolean cae, subeRango, hito, oro;
        int oleada = 3, rachaGolpe;
        boolean cartelNace;
        int sinOro;
        int racha;
        PlayerRef herrero;
        List<Taller.Ficha> fichas = List.of();
        Vector3d base;

        Escena(World w) {
            this.w = w;
        }
    }

    private Yunque() {
    }

    static boolean activa() {
        return !ESCENAS.isEmpty();
    }

    private static Vector3d base(World w) {
        Vector3d e = TrenMesa.esquinaMesaTren(w);
        return e == null ? null : new Vector3d(e).add(0.5, 0, 0.5);
    }

    static void alYunque(World w, PlayerRef pr) {
        Escena e = ESCENAS.get(w);
        if (e != null && nueva(e, pr)) {
            golpear(e, pr);
        }
    }

    private static boolean nueva(Escena e, PlayerRef pr) {
        boolean si = !pr.getUuid().equals(e.pulsoDe) || e.t - e.pulso > SUELTA_S;
        e.pulsoDe = pr.getUuid();
        e.pulso = e.t;
        return si;
    }

    static void alPulsar(Escena e, UUID id, PlayerRef pr) {
        if (ESCENAS.get(e.w) != e || !nueva(e, pr)) {
            return;
        }
        for (Pieza p : e.piezas) {
            if (p == null || !id.equals(p.id)) {
                continue;
            }
            if (p.i == e.enYunque) {
                golpear(e, pr);
            } else {
                e.herrero = pr;
                e.quien = pr.getUuid();
                elegir(e, p.i);
                Pulido.sonido3d(e.w.getEntityStore().getStore(), Pulido.SND_COGER, pieza(e, p.i));
            }
            return;
        }
    }

    private static void elegir(Escena e, int i) {
        if (i != e.enYunque) {
            e.enYunque = i;
            e.racha = 0;
            e.revisado = -9;
        }
    }

    private static double cadencia(Escena e) {
        return Math.max(CAE_S + 0.02, CADENCIA_S - 0.012 * e.racha);
    }

    private static void golpear(Escena e, PlayerRef pr) {
        Ref<EntityStore> ref = pr == null ? null : pr.getReference();
        if (ref == null || !ref.isValid() || e.enYunque < 0 || e.cae || e.t - e.golpe < cadencia(e) || e.t - e.fallo < 2 * CADENCIA_S
                || e.t - e.fiesta < FIESTA_S) {
            return;
        }
        if (!pr.getUuid().equals(e.visto)) {
            e.herrero = pr;
            e.quien = pr.getUuid();
            e.revisado = -9;
            Pulido.sonido2d(pr, Pulido.SND_COGER, 1f);
            return;
        }
        Store<EntityStore> st = e.w.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        e.herrero = pr;
        e.quien = pr.getUuid();
        if (e.enYunque < TREN) {
            golpearMio(e, st, pr, ref);
            return;
        }
        MejorasTren.Rama r = MejorasTren.COMPRABLES.get(e.enYunque - TREN);
        Taller.Ficha antes = fichas(e, st, pr).get(e.enYunque);
        Taller.Resultado q = antes.estado() == Taller.Estado.LISTA ? Taller.comprar(r.id(), true, Mesa.inventarioDe(st, ref), true)
                : new Taller.Resultado(r.id(), 0, false, false, "", "");
        if (q.pasos() == 0) {
            e.fallo = e.ultimo = e.t;
            e.racha = 0;
            Pulido.sonido2d(pr, Pulido.SND_ERROR, 1f);
            noPuede(pr, antes);
            return;
        }
        e.racha = e.t - e.ultimo < RACHA_S ? Math.min(e.racha + 1, 12) : 0;
        e.golpe = e.ultimo = e.t;
        e.golpeada = e.enYunque;
        e.cae = true;
        e.rachaGolpe = e.racha;
        sonidoVar(st, Pulido.SND_COGER, punto(e, LARGO_MARTILLO, TABLERO + 0.4, 0.05), 0.35f, (float) (1.25 + 0.03 * e.racha + azar(-0.04, 0.04)));
        e.subeRango = q.rango();
        e.hito = q.hito();
        e.oro = false;
        if (e.subeRango) {
            e.fiesta = e.t;
            e.mejorado = e.enYunque;
            e.oleada = 0;
            TrenCubi.evento(e.w, "mejora:" + r.id());
            Inventos.estrenar(e.w, r);
        }
        Inventos.presion(e.w, Inventos.P_GOLPE);
        if (e.hito) {
            Inventos.llenar(e.w);
        }
    }

    private static void golpearMio(Escena e, Store<EntityStore> st, PlayerRef pr, Ref<EntityStore> ref) {
        int h = e.enYunque;
        Taller.Ficha antes = fichas(e, st, pr).get(h);
        boolean ok = antes.estado() == Taller.Estado.LISTA && switch (h) {
            case GANCHO -> Mesa.mejorarGancho(pr, Mesa.inventarioDe(st, ref));
            case ARMADURA -> "ok".equals(AccesoTren.mejorarArmadura(e.w, pr));
            default -> Mesa.mejorarArma(e.w, st, pr, ref, ARMA[h]);
        };
        if (!ok) {
            e.fallo = e.ultimo = e.t;
            e.racha = 0;
            Pulido.sonido2d(pr, Pulido.SND_ERROR, 1f);
            noPuede(pr, antes);
            return;
        }
        e.golpe = e.ultimo = e.t;
        e.golpeada = e.enYunque;
        e.cae = true;
        e.rachaGolpe = 0;
        e.subeRango = true;
        e.hito = false;
        e.oro = false;
        e.fiesta = e.t;
        e.mejorado = e.enYunque;
        e.oleada = 0;
        sonidoVar(st, Pulido.SND_COGER, punto(e, LARGO_MARTILLO, TABLERO + 0.4, 0.05), 0.35f, 1.25f);
        TrenCubi.evento(e.w, h == GANCHO ? "mesa_gancho" : "mejora:" + ID[h]);
        Bloques.log("[HS_TrenGancho] mesa: " + pr.getUsername() + " mejora " + ID[h] + " (" + T.es(antes.ahora()) + " -> " + T.es(antes.luego()) + ")");
    }

    static List<Taller.Ficha> fichas(Escena e, Store<EntityStore> st, PlayerRef pr) {
        ToIntFunction<String> b = bolsa(st, pr);
        List<Taller.Ficha> l = new ArrayList<>();
        l.add(fichaGancho(e, pr, b));
        l.add(fichaArma(e, st, pr, ESPADA, b));
        l.add(fichaArma(e, st, pr, ARCO, b));
        l.add(fichaArmadura(e, st, pr));
        for (int k = 0; k < MejorasTren.COMPRABLES.size(); k++) {
            MejorasTren.Rama r = MejorasTren.COMPRABLES.get(k);
            l.add(Taller.ficha(r, b));
            if (e != null) {
                e.modeloSig[TREN + k] = PiezasTren.modelo(r, MejorasTren.nivel(r) + 1);
            }
        }
        int mejor = -1;
        double nota = 0;
        for (int i = 0; i < l.size(); i++) {
            Taller.Ficha f = l.get(i);
            if (f.estado() != Taller.Estado.LISTA && f.estado() != Taller.Estado.FALTA) {
                continue;
            }
            double q = (f.estado() == Taller.Estado.LISTA ? 100 : 20 * f.completa()) + PESO[i] - 5 * f.rango();
            if (mejor < 0 || q > nota) {
                nota = q;
                mejor = i;
            }
        }
        if (mejor >= 0) {
            l.set(mejor, l.get(mejor).recomendar());
        }
        return l;
    }

    private static Taller.Ficha ficha(int hueco, String nombre, int rango, int max, String ahora, String luego, List<Mejoras.Material> pide,
                                      ToIntFunction<String> bolsa) {
        List<Taller.Coste> coste = new ArrayList<>();
        boolean llega = pide != null && !pide.isEmpty();
        Taller.Estado tope = llega ? null : Taller.Estado.MAXIMA;
        double hay = 0;
        if (tope == null) {
            for (Mejoras.Material m : pide) {
                int t = bolsa.applyAsInt(m.item());
                coste.add(new Taller.Coste(m.item(), Pulido.corto(m.item()), t, m.cantidad()));
                llega &= t >= m.cantidad();
                hay += Math.min(1, t / (double) Math.max(1, m.cantidad()));
            }
        }
        return new Taller.Ficha(ID[hueco], nombre, rango, max, 0, 1, ahora, luego, tope != null ? tope : llega ? Taller.Estado.LISTA : Taller.Estado.FALTA,
                "", coste, llega ? 1 : 0, coste.isEmpty() ? 1 : hay / coste.size(), false);
    }

    private static Taller.Ficha fichaGancho(Escena e, PlayerRef pr, ToIntFunction<String> bolsa) {
        int n = Mejoras.nivel(pr.getUuid());
        Mejoras.Nivel sig = Mejoras.siguiente(pr.getUuid());
        if (e != null) {
            e.modelo[GANCHO] = Variante.modeloMesa();
        }
        return ficha(GANCHO, T.r("hsgancho.rama.gancho"), n, Mejoras.MAXIMO, Mejoras.nombreT(Mejoras.NIVELES.get(n)), sig == null ? "" : Mejoras.nombreT(sig),
                sig == null ? null : sig.coste(), bolsa);
    }

    private static Taller.Ficha fichaArma(Escena e, Store<EntityStore> st, PlayerRef pr, int hueco, ToIntFunction<String> bolsa) {
        Mesa.Arma a = Mesa.armaDe(st, pr.getReference(), ARMA[hueco]);
        String rama = T.r("hsgancho.rama." + ID[hueco]);
        if (a == null) {
            return new Taller.Ficha(ID[hueco], rama, 0, 3, 0, 1, "", "", Taller.Estado.CERRADA, T.r("hsgancho.yunque.sinArma"), List.of(), 0, 0, false);
        }
        if (e != null) {
            e.modelo[hueco] = a.modelo != null ? a.modelo : MODELO[hueco];
            e.modeloSig[hueco] = a.modeloSig;
        }
        int tier = a.antes.endsWith("_Adamantite") ? 3 : a.antes.endsWith("_Iron") ? 2 : a.antes.endsWith("_Copper") ? 1 : 0;
        return ficha(hueco, rama, tier, 3, T.r("server.items." + a.antes + ".name"), a.sig == null ? "" : T.r("server.items." + a.sig + ".name"),
                a.sig == null ? null : a.coste, bolsa);
    }

    private static void noPuede(PlayerRef pr, Taller.Ficha f) {
        if (pr == null || f == null) {
            return;
        }
        switch (f.estado()) {
            case MAXIMA -> Mesa.decir(pr, T.r("hsgancho.yunque.yaMaximo", "rama", f.nombre()));
            case CERRADA -> Mesa.decir(pr, T.r("hsgancho.yunque.cerrada", "rama", f.nombre(), "cuando", f.cierre()));
            default -> Mesa.decirLista(pr, T.r("hsgancho.yunque.teFalta", "rama", f.nombre()), f.coste());
        }
    }

    static Taller.Ficha fichaArmadura(Escena e, Store<EntityStore> st, PlayerRef pr) {
        Object[] a = pr == null ? null : AccesoTren.armadura(st.getExternalData().getWorld(), pr);
        if (e != null) {
            e.arm = a;
        }
        String nombre = T.r("hsgancho.rama.armadura");
        if (a == null || a.length < 8) {
            return new Taller.Ficha("armadura", nombre, 0, 3, 0, 1, "", "", Taller.Estado.CERRADA, T.r("hsgancho.yunque.sinTren"), List.of(), 0, 0, false);
        }
        int t = (Integer) a[0], max = (Integer) a[1];
        String sig = (String) a[3];
        String[] items = (String[]) a[4];
        int[] cant = (int[]) a[5];
        if (e != null) {
            if (a[6] != null) {
                e.modelo[ARMADURA] = ((String) a[6]).replace("_Chest", "_Head");
            }
            e.modeloSig[ARMADURA] = a[7] == null ? null : ((String) a[7]).replace("_Chest", "_Head");
        }
        ToIntFunction<String> bolsa = pr == null ? i -> 0 : bolsa(st, pr);
        List<Taller.Coste> coste = new ArrayList<>();
        boolean llega = sig != null;
        double hay = 0;
        for (int k = 0; k < items.length; k++) {
            int tiene = bolsa.applyAsInt(items[k]);
            coste.add(new Taller.Coste(items[k], Pulido.corto(items[k]), tiene, cant[k]));
            llega &= tiene >= cant[k];
            hay += Math.min(1, tiene / (double) Math.max(1, cant[k]));
        }
        Taller.Estado est = sig == null ? Taller.Estado.MAXIMA : llega ? Taller.Estado.LISTA : Taller.Estado.FALTA;
        return new Taller.Ficha("armadura", nombre, t, max, 0, 1, (String) a[2], sig == null ? "" : sig, est, "", coste, llega ? 1 : 0,
                items.length == 0 ? 1 : hay / items.length, false);
    }

    static void procesar(World w, double dt) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        Escena e = ESCENAS.get(w);
        Vector3d b = base(w);
        PlayerRef cerca = b == null ? null : masCerca(st, w, b, e == null ? CERCA : LEJOS);
        if (cerca == null) {
            if (e == null || b == null || (e.solo += dt) > GRACIA_S) {
                quitar(w);
            }
            return;
        }
        if (e == null) {
            e = new Escena(w);
            e.base = b;
            ESCENAS.put(w, e);
        }
        e.solo = 0;
        e.t += dt;
        crear(e, st);
        if (e.cae && e.t - e.golpe >= CAE_S) {
            e.cae = false;
            impacto(e, st);
        }
        if (e.oleada < 3) {
            oleada(e, st);
        }
        if (e.t - e.revisado >= 0.25 && !e.cae) {
            e.revisado = e.t;
            PlayerRef h = null;
            for (PlayerRef pr : w.getPlayerRefs()) {
                h = pr.getUuid().equals(e.quien) && lejos(st, w, b, pr) < LEJOS ? pr : h;
            }
            if (h == null) {
                e.quien = null;
                h = cerca;
            }
            e.visto = h.getUuid();
            revisar(e, st, h);
        }
    }

    static PlayerRef masCerca(Store<EntityStore> st, World w, Vector3d b, double radio) {
        PlayerRef mejor = null;
        double md = radio;
        for (PlayerRef pr : w.getPlayerRefs()) {
            double d = lejos(st, w, b, pr);
            if (d < md) {
                md = d;
                mejor = pr;
            }
        }
        return mejor;
    }

    private static double lejos(Store<EntityStore> st, World w, Vector3d b, PlayerRef pr) {
        Ref<EntityStore> r = pr.getReference();
        TransformComponent t = r == null || !r.isValid() || r.getStore() != st ? null : st.getComponent(r, TransformComponent.getComponentType());
        if (t == null) {
            return Double.MAX_VALUE;
        }
        Vector3d p = t.getPosition();
        double dx = b.x - p.x, tarde = Gancho.velTren(w) * RETRASO_S;
        dx = dx > 0 ? Math.max(0, dx - tarde) : dx;
        return Math.sqrt(dx * dx + (p.y - b.y) * (p.y - b.y) + (p.z - b.z) * (p.z - b.z));
    }

    private static ToIntFunction<String> bolsa(Store<EntityStore> st, PlayerRef pr) {
        Ref<EntityStore> r = pr.getReference();
        return item -> r == null || !r.isValid() ? 0 : MejoraHud.cuenta(st, r, item);
    }

    private static void crear(Escena e, Store<EntityStore> st) {
        for (int i = 0; i < e.piezas.length; i++) {
            Pieza p = e.piezas[i];
            if (p == null) {
                p = e.piezas[i] = new Pieza(i);
            }
            if (p.ref == null || !p.ref.isValid()) {
                if (p.id != null) {
                    USABLES.remove(p.id);
                }
                p.usoYunque = i == e.enYunque;
                p.id = UUID.randomUUID();
                USABLES.put(p.id, e);
                p.ref = usable(e, st, p);
            }
            if (p.icono == null || !p.icono.isValid()) {
                p.tinte = null;
                p.puesto = modelo(e, i);
                p.icono = Modelos.crear(st, p.puesto, e.base, 0f, 0f, 0.01f, true);
            }
        }
        while (e.cuentas.size() < e.cuenta.length) {
            e.cuentas.add(rotulo(st, e.base, "0/0", 96));
        }
        while (e.materiales.size() < e.matModelo.length) {
            e.materiales.add(Modelos.crear(st, Mejoras.PALO, e.base, 0f, 0f, 0.01f, true));
        }
        if (e.martillo == null) {
            e.martillo = Modelos.crear(st, P + "Martillo", e.base, 0f, 0f, 0.01f, true);
        }
        if ((e.cartel == null || !e.cartel.isValid()) && !e.texto.isEmpty()) {
            e.cartel = rotulo(st, e.base, e.texto, ANCHO_CARTEL);
            e.cartelDesde = e.t;
            e.cartelNace = true;
        }
    }

    private static final int ANCHO_CARTEL = 186, ANCHO_NOMBRE = 118;

    private static Ref<EntityStore> rotulo(Store<EntityStore> st, Vector3d p, String texto, int ancho) {
        Ref<EntityStore> r = Pulido.crearRotulo(st, texto, p, 0, 0.02f);
        cambiar(st, r, texto, ancho);
        return r;
    }

    private static void cambiar(Store<EntityStore> st, Ref<EntityStore> r, String texto, int ancho) {
        Model m = r == null || !r.isValid() ? null : TrenCubi.modeloMini(texto, ancho);
        if (m != null) {
            st.putComponent(r, ModelComponent.getComponentType(), new ModelComponent(m));
        }
    }

    private static String modelo(Escena e, int i) {
        return e.modelo[i] != null && ModelAsset.getAssetMap().getAsset(e.modelo[i]) != null ? e.modelo[i] : MODELO[i];
    }

    private static Ref<EntityStore> usable(Escena e, Store<EntityStore> st, Pieza p) {
        ModelAsset a = ModelAsset.getAssetMap().getAsset(NADA_M);
        if (a == null) {
            Pulido.aviso1("yunque-" + p.i, "Falta el modelo " + NADA_M);
            return null;
        }
        try {
            Holder<EntityStore> h = st.getRegistry().newHolder();
            h.addComponent(NetworkId.getComponentType(), new NetworkId(st.getExternalData().takeNextNetworkId()));
            h.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(e.base), new Rotation3f(0f, 0f, 0f)));
            Model m = conCaja(a, p);
            h.addComponent(ModelComponent.getComponentType(), new ModelComponent(m));
            h.addComponent(BoundingBox.getComponentType(), new BoundingBox(m.getBoundingBox()));
            h.addComponent(EntityScaleComponent.getComponentType(), new EntityScaleComponent(1f));
            h.addComponent(UUIDComponent.getComponentType(), new UUIDComponent(p.id));
            h.ensureComponent(Interactable.getComponentType());
            h.addComponent(Interactions.getComponentType(), uso(p));
            h.addComponent(EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
            return st.addEntity(h, AddReason.SPAWN);
        } catch (Throwable t) {
            Pulido.aviso1("yunque-crear", "No se pudo crear una pieza del yunque: " + t);
            return null;
        }
    }

    static double[] medida(String modelo) {
        Double t = OTRAS.get(modelo);
        return t == null ? null : new double[]{t, t / 2};
    }

    private static Model conCaja(ModelAsset a, Pieza p) {
        return Model.createScaledModel(a, 1f).copyWithBoundingBox(new Box(-CAJA_X, -CAJA_Y, -CAJA_Z, CAJA_X, CAJA_Y, CAJA_Z));
    }

    private static Interactions uso(Pieza p) {
        Interactions u = new Interactions(Map.of(InteractionType.Use, USO_NULO));
        u.setInteractionHint(PISTA + (p.usoYunque ? "golpear" : ID[p.i]));
        return u;
    }

    private static void revisar(Escena e, Store<EntityStore> st, PlayerRef pr) {
        e.fichas = fichas(e, st, pr);
        for (Pieza pa : e.piezas) {
            String m = pa.i > GANCHO && pa.i < TREN && e.modeloSig[pa.i] != null && ModelAsset.getAssetMap().getAsset(e.modeloSig[pa.i]) != null
                    ? e.modeloSig[pa.i] : modelo(e, pa.i);
            if (pa.icono != null && pa.icono.isValid() && !m.equals(pa.puesto) && (pa.i != e.mejorado || e.t - e.fiesta > 0.7) && Modelos.cambiarModelo(st, pa.icono, m)) {
                pa.puesto = m;
                Pulido.particulas(st, Pulido.FX_CHISPAS, pieza(e, pa.i));
            }
        }
        if (e.enYunque < 0) {
            for (int i = 0; i < e.fichas.size(); i++) {
                if (e.fichas.get(i).recomendada()) {
                    elegir(e, i);
                }
            }
            e.enYunque = Math.max(0, e.enYunque);
            e.revisado = e.t;
        }
        for (Pieza p : e.piezas) {
            if (p.ref == null || !p.ref.isValid()) {
                continue;
            }
            boolean yo = p.i == e.enYunque;
            Taller.Ficha fi = e.fichas.get(p.i);
            if (yo != p.usoYunque) {
                p.usoYunque = yo;
                st.putComponent(p.ref, Interactions.getComponentType(), uso(p));
            }
            String q = fi.estado() == Taller.Estado.CERRADA ? Pulido.BLOQUEADO : fi.estado() == Taller.Estado.LISTA && !yo ? Pulido.RESALTADO : null;
            if (!Objects.equals(q, p.tinte)) {
                if (p.tinte != null) {
                    Pulido.tinte(st, p.icono, p.tinte, false);
                }
                if (q != null) {
                    Pulido.tinte(st, p.icono, q, true);
                }
                p.tinte = q;
            }
            String te = etiqueta(fi, T.idiomaMundo(e.w));
            if (!te.equals(p.texto) || p.etiqueta == null || !p.etiqueta.isValid()) {
                p.texto = te;
                if (p.etiqueta == null || !p.etiqueta.isValid()) {
                    p.etiqueta = rotulo(st, e.base, te, ANCHO_NOMBRE);
                } else {
                    cambiar(st, p.etiqueta, te, ANCHO_NOMBRE);
                }
            }
        }
        Taller.Ficha f = e.fichas.get(e.enYunque);
        encender(e, st, f.estado() == Taller.Estado.MAXIMA ? f.pasos() : f.paso());
        boolean pide = f.estado() == Taller.Estado.LISTA || f.estado() == Taller.Estado.FALTA;
        for (int k = 0; k < e.materiales.size(); k++) {
            Taller.Coste c = pide && k < f.coste().size() ? f.coste().get(k) : null;
            String m = c == null ? null : modeloDe(c.item());
            if (m != null && !m.equals(e.matModelo[k])) {
                Modelos.cambiarModelo(st, e.materiales.get(k), m);
            }
            e.matModelo[k] = m;
            String q = c == null ? null : c.llega() ? Pulido.HECHO : Pulido.ERROR;
            if (!Objects.equals(q, e.matTinte[k])) {
                if (e.matTinte[k] != null) {
                    Pulido.tinte(st, e.materiales.get(k), e.matTinte[k], false);
                }
                if (q != null) {
                    Pulido.tinte(st, e.materiales.get(k), q, true);
                }
                e.matTinte[k] = q;
            }
            String n = c == null ? "" : T.resolver(c.nombre(), T.idiomaMundo(e.w)) + " " + Math.min(c.tiene(), 999) + "/" + c.pide();
            if (!n.isEmpty() && !n.equals(e.cuenta[k])) {
                cambiar(st, e.cuentas.get(k), n, 192);
            }
            e.cuenta[k] = n;
            if (!Objects.equals(q, e.cuentaTinte[k])) {
                if (e.cuentaTinte[k] != null) {
                    Pulido.tinte(st, e.cuentas.get(k), e.cuentaTinte[k], false);
                }
                if (q != null) {
                    Pulido.tinte(st, e.cuentas.get(k), q, true);
                }
                e.cuentaTinte[k] = q;
            }
        }
        String t = cartel(f, T.idiomaMundo(e.w));
        if (!t.equals(e.texto)) {
            e.texto = t;
            e.cartelDesde = e.t;
            cambiar(st, e.cartel, t, ANCHO_CARTEL);
        }
    }

    static String modeloDe(String item) {
        String propio = switch (item) {
            case "Ingredient_Stick" -> Mejoras.PALO;
            case "Rubble_Stone" -> Mejoras.ROCA;
            case "Rail" -> Mejoras.RAIL;
            default -> null;
        };
        if (propio != null) {
            return propio;
        }
        return ModelAsset.getAssetMap().getAsset("HS_Gancho_Pide_" + item) != null ? "HS_Gancho_Pide_" + item : Mejoras.LINGOTE;
    }

    static String cartel(Taller.Ficha f, String idioma) {
        boolean tren = false;
        for (int i = TREN; i < HUECOS; i++) {
            tren |= ID[i].equals(f.id());
        }
        MejorasTren.Rama r = tren ? rama(f.id()) : null;
        String nombre = T.resolver(f.nombre(), idioma);
        return switch (f.estado()) {
            case MAXIMA -> nombre + " \n " + T.enIdioma(idioma, "hsgancho.yunque.maximo");
            case CERRADA -> nombre + " \n " + Taller.mayuscula(T.resolver(f.cierre(), idioma));
            default -> {
                StringBuilder s = new StringBuilder(nombre).append(' ').append(f.rango() + 1).append(" \n ")
                        .append(Taller.mayuscula(T.resolver(tren ? MejorasTren.nivelT(r, f.rango() + 1) : f.luego(), idioma)));
                if (tren) {
                    s.append(" \n ").append(T.enIdioma(idioma, "hsgancho.botin.mas", "n", MejorasTren.botinMas(MejorasTren.nivelTren())));
                }
                yield s.toString();
            }
        };
    }

    static String etiqueta(Taller.Ficha f, String idioma) {
        String n = T.resolver(f.nombre(), idioma);
        return switch (f.estado()) {
            case CERRADA -> n;
            case MAXIMA -> n + " " + T.enIdioma(idioma, "hsgancho.mesa.max");
            default -> n + " " + f.rango();
        };
    }

    private static MejorasTren.Rama rama(String id) {
        for (MejorasTren.Rama r : MejorasTren.RAMAS) {
            if (r.id().equals(id)) {
                return r;
            }
        }
        return MejorasTren.MOTOR;
    }

    private static String mayuscula(String s) {
        return s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1);
    }

    static String dec(double d) {
        return String.format(java.util.Locale.ROOT, "%.2f", d).replace('.', ',');
    }

    private static void encender(Escena e, Store<EntityStore> st, int n) {
        for (int k = 0; k < e.brasas.size(); k++) {
            boolean va = k < n;
            if (va != k < e.encendidas) {
                Pulido.tinte(st, e.brasas.get(k), va ? Pulido.BLOQUEADO : Pulido.RESALTADO, false);
                Pulido.tinte(st, e.brasas.get(k), va ? Pulido.RESALTADO : Pulido.BLOQUEADO, true);
            }
        }
        e.encendidas = n;
    }

    private static void impacto(Escena e, Store<EntityStore> st) {
        Vector3d p = junto(e, 0, TABLERO + 0.3, 0.1);
        int rc = e.rachaGolpe;
        Pulido.particulas(st, Pulido.FX_CHISPAS, p);
        for (int i = 0; i < Math.min(5, rc / 2); i++) {
            double s = (i % 2 == 0 ? 1 : -1) * (1 + i / 2) * 0.14;
            Pulido.particulas(st, Pulido.FX_CHISPAS, junto(e, s, TABLERO + 0.3 + 0.05 * i, 0.1));
        }
        if (rc >= 8) {
            Pulido.particulas(st, Pulido.FX_ENCAJE, p);
        }
        sonidoVar(st, Pulido.SND_ENCAJE, p, Math.min(1f, 0.75f + 0.03f * rc), (float) (0.92 + 0.025 * rc + azar(-0.04, 0.04)));
        Pulido.sonido2d(e.herrero, Pulido.SND_ENTREGA, (float) (0.92f + 0.012f * rc + azar(-0.03, 0.03)));
        e.revisado = -9;
        if (e.oro) {
            e.oro = false;
            e.oroEn = e.t;
            for (int i = 0; i < 5; i++) {
                Pulido.particulas(st, Pulido.FX_CHISPAS, junto(e, (i - 2) * 0.3, TABLERO + 0.5 + 0.12 * (2 - Math.abs(i - 2)), 0.15));
            }
            Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, p);
            Pulido.sonido3d(st, Pulido.SND_COMPRA, p);
        }
        if (e.subeRango) {
            encender(e, st, MejorasTren.PASOS);
            e.revisado = e.t + 0.5;
            Pulido.particulas(st, Pulido.FX_ENCAJE, p);
            Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, junto(e, 0, TABLERO + 0.9, 0.1));
            Pulido.sonido3d(st, Mesa.SONIDO_MEJORA, p);
        }
        if (e.hito) {
            Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, junto(e, 0, TABLERO + 1.4, 0.1));
            Pulido.sonido3d(st, Pulido.SND_COMPRA, p);
        }
    }

    private static void oleada(Escena e, Store<EntityStore> st) {
        double f = e.t - e.fiesta - CAE_S;
        double[] cuando = {0.12, 0.38, 0.62};
        if (f < cuando[e.oleada]) {
            return;
        }
        int o = e.oleada++;
        float tono = 1f + 0.12f * o;
        if (o == 0) {
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3;
                Pulido.particulas(st, Pulido.FX_CHISPAS, junto(e, Math.cos(a) * 0.45, TABLERO + 0.25, Math.sin(a) * 0.3));
            }
            sonidoVar(st, Pulido.SND_ENCAJE, junto(e, 0, TABLERO + 0.3, 0), 0.9f, tono);
        } else if (o == 1) {
            Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, junto(e, 0, TABLERO + 0.7, 0.1));
            for (int i = 0; i < 5; i++) {
                Pulido.particulas(st, Pulido.FX_ENCAJE, junto(e, (i - 2) * 0.35, TABLERO + 0.9 + 0.1 * (2 - Math.abs(i - 2)), 0.1));
            }
            sonidoVar(st, Pulido.SND_COMPRA, junto(e, 0, TABLERO + 0.7, 0), 0.9f, tono);
        } else {
            Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, junto(e, 0, TABLERO + 1.2, 0.1));
            Pulido.particulas(st, Pulido.FX_ENCAJE, junto(e, 0, TABLERO + 0.3, 0.1));
            sonidoVar(st, Pulido.SND_ENCAJE, junto(e, 0, TABLERO + 0.3, 0), 1f, 0.8f);
            sonidoVar(st, Mesa.SONIDO_MEJORA, junto(e, 0, TABLERO + 0.6, 0), 0.8f, 1.1f);
            Pulido.sonido2d(e.herrero, Pulido.SND_ENTREGA, 0.9f);
        }
    }

    private static double azar(double a, double b) {
        return java.util.concurrent.ThreadLocalRandom.current().nextDouble(a, b);
    }

    private static void sonidoVar(Store<EntityStore> st, String id, Vector3d p, float vol, float tono) {
        int i = Pulido.sonido(id);
        if (i < 0 || p == null) {
            return;
        }
        try {
            com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent3d(i,
                    com.hypixel.hytale.protocol.SoundCategory.SFX, p.x, p.y, p.z, vol, tono, st);
        } catch (Throwable t) {
            Pulido.sonido3d(st, id, p);
        }
    }

    static Vector3d pieza(World w, int i) {
        Escena e = ESCENAS.get(w);
        return e == null || i < 0 || i >= e.piezas.length || e.piezas[i] == null || base(w) == null ? null : pieza(e, i);
    }

    private static Vector3d pieza(Escena e, int i) {
        Vector3d b = base(e.w);
        return new Vector3d(b == null ? e.base : b).add(sitioX(i), sitioY(i), FONDO + FONDO_MAS);
    }

    private static Vector3d junto(Escena e, double x, double y, double z) {
        return punto(e, sitioX(e.golpeada) + x, sitioY(e.golpeada) + y - TABLERO - 0.3, z + FONDO + FONDO_MAS);
    }

    private static Vector3d punto(Escena e, double x, double y, double z) {
        return new Vector3d(e.base).add(x, y, z);
    }

    static void arrastrar(Store<EntityStore> st, World w, double dt) {
        Escena e = ESCENAS.get(w);
        Vector3d b = e == null ? null : base(w);
        if (b == null) {
            return;
        }
        e.base = b;
        double g = e.t - e.golpe, fi = e.t - e.fiesta - CAE_S;
        for (Pieza p : e.piezas) {
            if (p == null) {
                continue;
            }
            Taller.Ficha f = p.i < e.fichas.size() ? e.fichas.get(p.i) : null;
            boolean yo = p.i == e.enYunque, lista = f != null && f.estado() == Taller.Estado.LISTA;
            p.foco += ((yo ? 1 : 0) - p.foco) * (1 - Math.exp(-dt * 12));
            double x = sitioX(p.i), y = sitioY(p.i), z = FONDO + FONDO_MAS * p.foco, tam = TALLA + TALLA_MAS * p.foco;
            double esc = Math.max(0.03, Math.min(1, (e.t - 0.03 * p.i) / 0.2));
            poner(st, p.ref, b, x, y - CAJA_BAJA, CAJA_FONDO, 0, 0, 1);
            poner(st, p.etiqueta, b, x, y - 0.28 - 17 / 64.0 * 0.42, z + 0.12, 0, Math.PI, 0.42 * esc);
            y += lista && !yo ? 0.02 * Math.abs(Math.sin(e.t * 3 + p.i * 0.6)) : 0;
            double giro = POSE[p.i][0] + (0.1 + 0.35 * p.foco) * Math.sin(e.t * 1.1 + p.i);
            if (yo) {
                if (g >= CAE_S && g < CAE_S + 0.3) {
                    double u = (g - CAE_S) / 0.3, sq = Math.cos(u * Math.PI * 2) * (1 - u) * (1 - u);
                    esc *= 1 - 0.28 * sq;
                    y -= 0.035 * sq * (1 - u);
                }
                double q = e.t - e.fallo;
                if (q < 0.35) {
                    x += 0.04 * Math.sin(q * 55) * (1 - q / 0.35);
                }
            }
            if (p.i == e.mejorado && fi > 0.15 && fi < 1.0) {
                double u = (fi - 0.15) / 0.85, s = 1 - Math.pow(1 - u, 3);
                y += 0.12 * Math.sin(Math.PI * u);
                esc *= 1 + 0.3 * Math.sin(Math.PI * u);
                giro += Math.PI * 4 * s;
            }
            exponer(st, p.icono, p.puesto, b, x, y, z, tam * 1.15, tam, giro, POSE[p.i][1], esc);
        }
        int cuantos = 0;
        for (String m : e.matModelo) {
            cuantos += m == null ? 0 : 1;
        }
        for (int i = 0; i < e.materiales.size(); i++) {
            double lx = (i - (cuantos - 1) / 2.0) * (cuantos > 2 ? 0.31 : 0.4), u = Math.min(1, g / CAE_S);
            double esc = e.matModelo[i] == null ? 0.01 : Math.max(0.03, g < CAE_S ? 1 - 0.4 * u : Math.min(1, (g - CAE_S) / 0.14));
            double x = lx, y = 1.07 + 0.01 * Math.sin(e.t * 3 + i), z = 0.52;
            if (g < CAE_S) {
                x += (sitioX(e.golpeada) - x) * u;
                y += (sitioY(e.golpeada) - y) * u + 0.2 * Math.sin(Math.PI * u);
                z += (FONDO + FONDO_MAS - z) * u;
            }
            exponer(st, e.materiales.get(i), e.matModelo[i], b, x, y, z, 0.24, 0.18, 0.9 + 0.15 * Math.sin(e.t + i), 0, esc);
            if (i < e.cuentas.size()) {
                poner(st, e.cuentas.get(i), b, lx, 0.80, 0.56, 0, Math.PI, e.matModelo[i] == null ? 0.01 : cuantos > 2 ? 0.36 : 0.45);
            }
        }
        martillo(st, e, b, g);
        double ms = (e.t - e.cartelDesde) * 1000, c;
        if (e.cartelNace) {
            c = Pulido.pop((long) ms, true);
            e.cartelNace = ms < 240;
        } else if (ms < 260) {
            double u = ms / 260;
            c = 1 + 0.12 * Math.sin(u * Math.PI * 2.2) * Math.pow(1 - u, 1.5) - 0.1 * Math.pow(1 - u, 3);
        } else {
            c = 1;
        }
        poner(st, e.cartel, b, 0, 2.42, 0.2, 0, Math.PI, ESC_CARTEL * c);
    }

    private static void martillo(Store<EntityStore> st, Escena e, Vector3d b, double g) {
        double a, esc = g < 0.9 ? Math.min(1, g / 0.05) * Math.min(1, (0.9 - g) / 0.15) : 0;
        if (g < 0.07) {
            double u = g / 0.07;
            a = 30 - 50 * (u * u * (3 - 2 * u));
        } else if (g < CAE_S) {
            double u = (g - 0.07) / (CAE_S - 0.07);
            a = -20 + 115 * u * u * u;
        } else {
            double u = (g - CAE_S) / 0.4;
            a = 35 + 60 * Math.exp(-6 * u) * Math.cos(u * 13);
        }
        poner(st, e.martillo, b, sitioX(e.golpeada) + LARGO_MARTILLO, sitioY(e.golpeada) + 0.1, FONDO + FONDO_MAS + 0.05, -Math.toRadians(a), Math.PI / 2, 0.6 * Math.max(0.01, esc));
    }

    static void exponer(Store<EntityStore> st, Ref<EntityStore> r, String modelo, Vector3d b, double x, double y, double z, double ancho, double alto,
                        double giro, double lado, double por) {
        TransformComponent t = r == null || !r.isValid() ? null : st.getComponent(r, TransformComponent.getComponentType());
        if (t == null) {
            return;
        }
        double[] m = MedidasMesa.de(modelo);
        double cg = Math.cos(giro), sg = Math.sin(giro), cl = Math.cos(lado), sl = Math.sin(lado);
        double h = Math.abs(cl) * m[1] + Math.abs(sl) * m[2], f = Math.abs(sl) * m[1] + Math.abs(cl) * m[2];
        double w = Math.abs(sl) > 0.01 ? f : Math.hypot(m[0], m[2]) * 0.86;
        double k = Math.min(ancho / Math.max(0.05, w), alto / Math.max(0.05, h)) * por;
        double cy = cl * m[4] - sl * m[5], cz = sl * m[4] + cl * m[5];
        t.setPosition(new Vector3d(b.x + x - (cg * m[3] + sg * cz) * k, b.y + y - cy * k, b.z + z - (cg * cz - sg * m[3]) * k));
        t.setRotation(new Rotation3f((float) -lado, (float) (Math.PI + giro), 0f));
        Giro.pegar(t);
        Pulido.escala(st, r, (float) k);
    }

    static void poner(Store<EntityStore> st, Ref<EntityStore> r, Vector3d b, double x, double y, double z, double pitch, double yaw,
                              double esc) {
        TransformComponent t = r == null || !r.isValid() ? null : st.getComponent(r, TransformComponent.getComponentType());
        if (t != null) {
            t.setPosition(new Vector3d(b.x + x, b.y + y, b.z + z));
            t.setRotation(new Rotation3f((float) pitch, (float) yaw, 0f));
            Giro.pegar(t);
            Pulido.escala(st, r, (float) esc);
        }
    }

    static void alSegundo(World w, double reloj) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        Set<String> ahora = new HashSet<>();
        for (PlayerRef pr : w.getPlayerRefs()) {
            if (pr.getReference() != null && pr.getReference().isValid()) {
                List<Taller.Ficha> fs = fichas(null, st, pr);
                for (int i = 0; i < fs.size(); i++) {
                    if (fs.get(i).estado() == Taller.Estado.LISTA) {
                        ahora.add(i < TREN ? fs.get(i).id() + ":" + pr.getUuid() : fs.get(i).id());
                    }
                }
            }
        }
        hayMejora = !ahora.isEmpty();
        Set<String> antes = LISTAS.put(w, ahora);
        Vector3d b = base(w);
        if (b == null || ahora.isEmpty() || antes != null && antes.containsAll(ahora) || ESCENAS.containsKey(w)
                || reloj - AVISADO.getOrDefault(w, -AVISO_S) < AVISO_S) {
            return;
        }
        AVISADO.put(w, reloj);
        Vector3d p = b.add(0, TABLERO + 0.2, 0);
        Pulido.particulas(st, Pulido.FX_CHISPAS, p);
        Pulido.sonido3d(st, Pulido.SND_ENCAJE, p);
    }

    static void quitar(World w) {
        Escena e = ESCENAS.remove(w);
        if (e == null) {
            return;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        for (Pieza p : e.piezas) {
            if (p != null) {
                USABLES.remove(p.id);
                Modelos.quitar(st, p.ref);
                Modelos.quitar(st, p.icono);
                Modelos.quitar(st, p.etiqueta);
            }
        }
        e.brasas.forEach(r -> Modelos.quitar(st, r));
        e.materiales.forEach(r -> Modelos.quitar(st, r));
        e.cuentas.forEach(r -> Modelos.quitar(st, r));
        Modelos.quitar(st, e.cartel);
        Modelos.quitar(st, e.martillo);
    }

    static void purgar(Predicate<World> muerto) {
        ESCENAS.keySet().removeIf(muerto);
        USABLES.values().removeIf(e -> muerto.test(e.w));
    }

    static final class Usar extends EntityEventSystem<EntityStore, UseEntityEvent.Pre> {
        Usar() {
            super(UseEntityEvent.Pre.class);
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb, UseEntityEvent.Pre ev) {
            if (USABLES.isEmpty()) {
                return;
            }
            Ref<EntityStore> obj = ev.getTargetEntity();
            UUIDComponent u = obj == null || !obj.isValid() ? null : st.getComponent(obj, UUIDComponent.getComponentType());
            Escena e = u == null ? null : USABLES.get(u.getUuid());
            if (e == null) {
                return;
            }
            ev.setCancelled(true);
            PlayerRef pr = ch.getComponent(i, PlayerRef.getComponentType());
            UUID id = u.getUuid();
            if (pr != null) {
                e.w.execute(() -> alPulsar(e, id, pr));
            }
        }

        @Override
        public Query<EntityStore> getQuery() {
            return PlayerRef.getComponentType();
        }

        @Override
        public Set<Dependency<EntityStore>> getDependencies() {
            return Collections.singleton(RootDependency.first());
        }
    }
}
