package com.hubsocial.tren;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.event.events.ecs.UseEntityEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Faenas {
    enum Tipo {
        CARBON(12), VALVULA(11), ENGANCHE(13), BRASAS(14);

        final double dura;

        Tipo(double dura) {
            this.dura = dura;
        }

        String clave() {
            return "hstren.faena." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    static final double[] ENTRE_1 = {13, 19}, ENTRE_2 = {8, 12};
    static final double GRUPO = 0.7;
    static final double RESPIRO_S = 7, PRIMERA_S = 75;
    static final int GENTE_GRUPO = 3;
    static final double[] SACO_1 = {32, 46}, SACO_2 = {15, 22};
    static final double SACO_ANTES = 4.5, SACO_VIDA = 14;
    static final int CARBON_META = 4, SALIDA_META = 3;
    static final double LLAMA_CADA = 1.5, LLAMA_VENTANA = 0.65, PALADA_CADA = 0.3;
    static final double CARBON_MULT = 1.25, CARBON_S = 8, CARBON_TURBO = 6;
    static final double VALVULA_TURBO = 8, ENGANCHE_TURBO = 5;
    static final int VALVULA_ECHA = 4, ENGANCHE_GOLPES = 3, BRASAS_N = 3, PREMIO = 2;
    static final double BRASAS_LENTO = 7;
    static final double SALIDA_MAX = 11;
    static final double LLEGAR = 6;
    static final double ANTES_TUNEL = 7;
    static final long TRAGA_MS = 3000;

    private static final String C = Escena.CINE, VAPOR = "HS_Tren_SFX_Vapor";
    private static final String M_CARBON = "HS_Tren_Util_Carbonera", M_VALVULA = "HS_Tren_Util_Valvula",
            M_ENGANCHE = "HS_Tren_Util_Enganche_Flojo", M_BRASAS = "HS_Tren_Util_Brasas";
    private static final Registro LOG = Registro.R;

    private static final class Pieza {
        final Vector3d rel;
        final Entidades.Ent ent;
        final float escala;

        Pieza(Vector3d rel, Entidades.Ent ent, float escala) {
            this.rel = rel;
            this.ent = ent;
            this.escala = escala;
        }
    }

    private static final class Faena {
        final Tipo tipo;
        final List<Pieza> piezas = new ArrayList<>();
        final Vector3d sitio = new Vector3d();
        double t, dura, fx, palada;
        int van, meta;
        boolean salida;

        Faena(Tipo tipo) {
            this.tipo = tipo;
            this.dura = tipo.dura;
        }
    }

    private static final Map<UUID, Juego> USABLES = new ConcurrentHashMap<>();
    private static final Map<String, Integer> VISTAS = new ConcurrentHashMap<>();
    private static volatile int partida = -1;

    private final Juego j;
    private final List<Faena> vivas = new ArrayList<>();
    private Tipo ultima;
    private double pausa, sacoEn, impulso, salidaT;
    private boolean empezada, ocupadoAntes, salidaHecha, faroMio;
    private long tragaHasta;
    private int hechas, perdidas;

    Faenas(Juego j) {
        this.j = j;
    }

    private static ThreadLocalRandom r() {
        return ThreadLocalRandom.current();
    }

    private static double entre(double[] d) {
        return r().nextDouble(d[0], d[1]);
    }

    boolean urgente() {
        return !vivas.isEmpty();
    }

    boolean ocupa() {
        return urgente() && j.mundo.getPlayerRefs().size() < GENTE_GRUPO;
    }

    double mult() {
        double m = impulso > 0 ? CARBON_MULT : 1;
        if (j.momentos.corriendo()) {
            return 1;
        }
        return m;
    }

    boolean faro() {
        Vector3d p = j.ultimaPos;
        if (vivas.isEmpty() || p == null) {
            return false;
        }
        Faro.apuntar(j, new Vector3d(p).add(vivas.get(0).sitio), true);
        return true;
    }

    double salida(double cuenta, float dt) {
        if (cuenta <= 0 || salidaHecha || j.tramo != 0 || Partida.P.inicioMarcha != 0 || Cinematica.activa || j.pruebaDespegue) {
            return cuenta;
        }
        Store<EntityStore> st = j.mundo.getEntityStore().getStore();
        if (st.isProcessing() || j.ultimaPos == null) {
            return cuenta;
        }
        salidaT += dt;
        if (vivas.isEmpty()) {
            Faena f = new Faena(Tipo.CARBON);
            f.salida = true;
            f.meta = SALIDA_META;
            f.dura = 1e9;
            if (carbonera(f, st) || salidaT > 2) {
                f.sitio.set(caldera());
                vivas.add(f);
            }
        }
        if (salidaT >= SALIDA_MAX) {
            salidaHecha = true;
            soltarTodas();
            return cuenta;
        }
        for (Faena f : vivas) {
            llamear(f, dt);
        }
        senalar(st);
        return Math.max(cuenta, 3.5);
    }

    boolean saliendo() {
        return j.tramo == 0 && !salidaHecha && Partida.P.inicioMarcha == 0;
    }

    void paso(Vector3d p, float dt, Store<EntityStore> st) {
        if (st.isProcessing()) {
            return;
        }
        if (partida != Partida.P.numero) {
            partida = Partida.P.numero;
            VISTAS.clear();
        }
        impulso = Math.max(0, impulso - dt);
        if (j.estado == Juego.Estado.ESPERA) {
            return;
        }
        if (!empezada) {
            empezada = salidaHecha = true;
            soltarTodas();
            pausa = j.tramo == 0 ? PRIMERA_S : RESPIRO_S;
            sacoEn = 6;
        }
        if (!abierto()) {
            if (!vivas.isEmpty()) {
                soltarTodas();
            }
            pausa = Math.max(pausa, RESPIRO_S);
            return;
        }
        for (Faena f : new ArrayList<>(vivas)) {
            avanzar(f, p, dt, st);
        }
        boolean ocupado = j.momentos.enMomento() || j.asaltos.enEvento() || Tramos.tunelDe((int) p.x) >= 0;
        if (ocupadoAntes && !ocupado) {
            pausa = Math.max(pausa, RESPIRO_S);
        }
        ocupadoAntes = ocupado;
        int gente = abordo(p, st).size();
        pausa -= dt;
        sacoEn -= dt;
        if (gente == 0) {
            return;
        }
        boolean grupo = gente >= GENTE_GRUPO;
        if (pausa <= 0 && vivas.size() < (grupo ? 2 : 1)) {
            pausa = nueva(p, grupo, st) ? entre(Tramos.zona(j.tramo) == 1 ? ENTRE_1 : ENTRE_2) * (grupo ? GRUPO : 1) : 0.5;
        }
        if (sacoEn <= 0 && (grupo || vivas.isEmpty() && !j.asaltos.enEvento())) {
            sacoEn = saco(p, st) ? entre(Tramos.zona(j.tramo) == 1 ? SACO_1 : SACO_2) : 1;
        }
        senalar(st);
    }

    private boolean abierto() {
        return j.estado == Juego.Estado.MARCHA && !j.apertura.activa() && j.tramo < 6 && !j.tren.reconstruyendo() && !Cinematica.activa && !Relevo.enCurso(j.tren)
                && !Despegue.enCurso(j.tren) && !Despegue.enVuelo(j.tren) && !Nave.modo(j);
    }

    private void senalar(Store<EntityStore> st) {
        if (Tutorial.enTutorial() && j.estado != Juego.Estado.ESPERA) {
            faroMio = false;
            return;
        }
        if (faro()) {
            faroMio = true;
            long s = System.currentTimeMillis() / 1000;
            if (s != faroSeg) {
                faroSeg = s;
                Faro.segundo(j, st);
            }
            Faro.tick(j, st);
        } else if (faroMio) {
            faroMio = false;
            Faro.apagar();
        }
    }

    private long faroSeg;

    private boolean nueva(Vector3d p, boolean grupo, Store<EntityStore> st) {
        if (j.velocidadForzada == 0 || j.tren.velocidad < 3 || j.momentos.enMomento() || j.momentos.corriendo()
                || Via.enEstacion((int) p.x) || (!grupo && (j.asaltos.enEvento() || j.asaltos.vivos() > 0 || Enlace.eligiendo()))) {
            return false;
        }
        List<Vector3d> gente = abordo(p, st);
        Vector3d cal = caldera();
        double lejos = Double.MAX_VALUE;
        for (Vector3d q : gente) {
            lejos = Math.min(lejos, Math.abs(q.x - cal.x));
        }
        Vector3d uno = gente.get(r().nextInt(gente.size()));
        List<Tipo> l = new ArrayList<>(List.of(Tipo.values()));
        Collections.shuffle(l, r());
        if (l.remove(ultima)) {
            l.add(ultima);
        }
        for (Tipo t : l) {
            boolean enCaldera = t == Tipo.CARBON || t == Tipo.VALVULA;
            if (vivas.stream().anyMatch(f -> f.tipo == t || enCaldera && (f.tipo == Tipo.CARBON || f.tipo == Tipo.VALVULA))) {
                continue;
            }
            double llegar = enCaldera ? lejos / LLEGAR : 1.5;
            if (llegar > 6 || previsto(p, t.dura + llegar, llegar + ANTES_TUNEL)) {
                continue;
            }
            Faena f = new Faena(t);
            f.dura += llegar;
            if (switch (t) {
                case CARBON -> carbonera(f, st);
                case VALVULA -> valvula(f, st);
                case ENGANCHE -> enganche(f, uno, st);
                case BRASAS -> brasas(f, uno, st);
            }) {
                vivas.add(f);
                ultima = t;
                anunciar(t.clave());
                LOG.log(Level.INFO, "[OffTheRails] Faena: " + t + " (" + Math.round(f.dura) + " s)");
                return true;
            }
            quitar(f);
        }
        return false;
    }

    private void anunciar(String clave) {
        if (VISTAS.merge(clave, 1, Integer::sum) <= 2) {
            j.titularTodosPeq(T.r(clave), T.r(clave + ".sub"));
        }
    }

    private boolean previsto(Vector3d p, double s, double tunel) {
        double v = Math.max(6, j.tren.velocidad), hasta = v * s;
        if (j.momentos.faltaMomento(p) + Momentos.ESPERA_FAENA < hasta) {
            return true;
        }
        double rueda = p.x + Momentos.ejeDelante();
        int[] c = Via.corteDesde(j.tramo, rueda - 2);
        if (c != null && c[0] - rueda < hasta + 45) {
            return true;
        }
        for (double x = p.x; x < p.x + Fases.actual().x1 + v * tunel; x += 8) {
            if (Tramos.tunelDe((int) x) >= 0) {
                return true;
            }
        }
        return false;
    }

    private Vector3d caldera() {
        Vector3d c = j.calderaRel;
        return c != null ? new Vector3d(c) : new Vector3d(Fases.actual().caldera + 0.5, 0.5, 0);
    }

    private boolean poner(Faena f, String modelo, Vector3d rel, float escala, String pista, Store<EntityStore> st) {
        Entidades.Ent e = Entidades.crear(st, Entidades.modelo(modelo, 1f), Vagones.enTren(j.tren, j.ultimaPos, rel.x, rel.y, rel.z), 0f,
                escala, true, null, pista, null);
        if (e == null) {
            return false;
        }
        f.piezas.add(new Pieza(rel, e, escala));
        USABLES.put(e.id, j);
        return true;
    }

    private boolean carbonera(Faena f, Store<EntityStore> st) {
        f.meta = Math.max(f.meta, f.salida ? SALIDA_META : CARBON_META);
        Vector3d c = caldera(), q = hueco(c.x - 1, c.x - 5, c.x + 5, List.of(), 1.4);
        if (q == null) {
            return false;
        }
        f.sitio.set(c);
        if (!poner(f, M_CARBON, q, 1.05f, "hstren.interactionHints.palada", st)) {
            return false;
        }
        Aros.a3(j, C + "Sube", enMundo(c), 0.8f, 0.8f);
        return true;
    }

    private boolean valvula(Faena f, Store<EntityStore> st) {
        Vector3d c = caldera(), q = hueco(c.x - 1, c.x - 6, c.x + 6, List.of(), 1.4);
        if (q == null) {
            return false;
        }
        f.meta = 1;
        f.sitio.set(q).add(0, 0.6, 0);
        Aros.a3(j, C + "Boost_Fin", enMundo(q), 1f, 0.9f);
        return poner(f, M_VALVULA, q, 0.98f, "hstren.interactionHints.valvula", st);
    }

    private boolean enganche(Faena f, Vector3d uno, Store<EntityStore> st) {
        int mejor = Integer.MIN_VALUE;
        for (int x : Vagones.juntas(Fases.actual())) {
            if (mejor == Integer.MIN_VALUE || Math.abs(x - uno.x) < Math.abs(mejor - uno.x)) {
                mejor = x;
            }
        }
        if (mejor == Integer.MIN_VALUE) {
            return false;
        }
        f.dura += Math.min(5, Math.abs(mejor - uno.x) / LLEGAR);
        f.meta = ENGANCHE_GOLPES;
        Vector3d q = new Vector3d(mejor, 0.02, 0);
        f.sitio.set(q).add(0, 0.73, 0);
        Aros.a3(j, C + "Agacha", enMundo(q), 1f, 0.9f);
        return poner(f, M_ENGANCHE, q, 1f, "hstren.interactionHints.apretar", st);
    }

    private boolean brasas(Faena f, Vector3d uno, Store<EntityStore> st) {
        if (Fases.actual().n < 2) {
            return false;
        }
        List<Vector3d> l = new ArrayList<>();
        for (int i = 0; i < BRASAS_N; i++) {
            Vector3d q = hueco(uno.x + r().nextDouble(-5, 5), uno.x - 9, uno.x + 9, l, 2.5);
            if (q != null) {
                l.add(q);
            }
        }
        if (l.size() < 2) {
            return false;
        }
        for (Vector3d q : l) {
            if (poner(f, M_BRASAS, q, 1f, "hstren.interactionHints.apagar", st)) {
                f.meta++;
            }
        }
        if (f.meta == 0) {
            return false;
        }
        f.sitio.set(l.get(0)).add(0, 0.4, 0);
        Vector3d ch = Enlace.chimenea(j.mundo);
        if (ch != null) {
            Efectos.fx(j.mundo, "Explosion_Small", ch, 1f);
        }
        Aros.a3(j, C + "T_Estallido", ch == null ? enMundo(l.get(0)) : ch, 0.6f, 1.2f);
        return true;
    }

    private Vector3d hueco(double x, double x0, double x1, List<Vector3d> otras, double separa) {
        Fases.Fase f = Fases.actual();
        int[] id = Diseno.forma().id();
        List<double[]> no = new ArrayList<>();
        no.add(new double[]{f.mapa[0] + 0.5, f.mapa[1]});
        no.add(new double[]{f.gancho[0] + 0.5, f.gancho[1]});
        no.add(new double[]{f.mesaTren[0] + 0.5, f.mesaTren[1]});
        no.add(new double[]{f.caldera - 0.5, 0});
        no.add(new double[]{f.spawn[0], f.spawn[2]});
        for (int[][] g : new int[][][]{f.cofres, f.canones}) {
            for (int[] c : g) {
                no.add(new double[]{c[0] + 0.5, c[1]});
            }
        }
        double[] pal = Mando.palanca();
        if (pal != null) {
            no.add(new double[]{pal[0] + 0.5, pal[1]});
        }
        Vector3d mejor = null;
        double md = Double.MAX_VALUE;
        for (int gx = (int) Math.floor(Diseno.PIVOTE_X + Math.max(x0, f.x0 + 1)); gx < Diseno.PIVOTE_X + Math.min(x1, f.x1); gx++) {
            for (int gz = Diseno.Z0 + 1; gz < Diseno.Z1; gz++) {
                if (gx < 1 || gx >= Diseno.LX - 1 || !libre(id, gx, gz)
                        || (libre(id, gx - 1, gz) ? 1 : 0) + (libre(id, gx + 1, gz) ? 1 : 0) + (libre(id, gx, gz - 1) ? 1 : 0)
                        + (libre(id, gx, gz + 1) ? 1 : 0) < 2) {
                    continue;
                }
                double rx = gx + 0.5 - Diseno.PIVOTE_X, rz = gz - Diseno.ZC, d = Math.abs(rx - x) + 0.3 * Math.abs(rz) + r().nextDouble(0.4);
                boolean cabe = d < md;
                for (int i = 0; cabe && i < no.size(); i++) {
                    cabe = Math.hypot(no.get(i)[0] - rx, no.get(i)[1] - rz) >= 1.3;
                }
                for (int i = 0; cabe && i < otras.size(); i++) {
                    cabe = Math.hypot(otras.get(i).x - rx, otras.get(i).z - rz) >= separa;
                }
                if (cabe) {
                    md = d;
                    mejor = new Vector3d(rx, 0.02, rz);
                }
            }
        }
        return mejor;
    }

    private static boolean libre(int[] id, int gx, int gz) {
        return id[Diseno.indice(gx, Diseno.SUELO, gz)] == 0 && id[Diseno.indice(gx, Diseno.SUELO + 1, gz)] == 0
                && id[Diseno.indice(gx, Diseno.SUELO - 1, gz)] != 0;
    }

    private Vector3d enMundo(Vector3d rel) {
        return Vagones.enTren(j.tren, j.ultimaPos, rel.x, rel.y, rel.z);
    }

    private List<Vector3d> abordo(Vector3d p, Store<EntityStore> st) {
        List<Vector3d> l = new ArrayList<>();
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Vector3d q = Momentos.sitio(pr, st);
            if (q != null && j.tren.encima(p, q)) {
                l.add(Vagones.aLocal(j.tren, p, q));
            }
        }
        return l;
    }

    private void avanzar(Faena f, Vector3d p, float dt, Store<EntityStore> st) {
        f.t += dt;
        if (f.t >= f.dura) {
            perder(f, p, st);
            return;
        }
        double prisa = f.t / f.dura;
        switch (f.tipo) {
            case CARBON -> llamear(f, dt);
            case VALVULA -> {
                if ((f.fx -= dt) <= 0) {
                    f.fx = 0.35;
                    Aros.a3(j, "HS_Tren_SFX_Valvula_Siseo", enMundo(f.sitio), (float) (0.35 + 0.65 * prisa), (float) (0.8 + 0.45 * prisa));
                }
            }
            case ENGANCHE -> {
                if ((f.fx -= dt) <= 0) {
                    f.fx = 0.9 - 0.45 * prisa;
                    Aros.a3(j, r().nextInt(3) == 0 ? "HS_Tren_SFX_Rechina" : C + "T_Clack", enMundo(f.sitio), 1f, (float) (0.85 + 0.2 * prisa));
                    Efectos.fx(j.mundo, Efectos.P_CHISPAS, enMundo(f.sitio), 0.8f);
                }
            }
            case BRASAS -> {
                if ((f.palada -= dt) <= 0) {
                    f.palada = 0.9;
                    Aros.a3(j, "HS_Tren_SFX_Brasas", enMundo(f.sitio), (float) (0.6 + 0.4 * prisa), 1f);
                }
                if (f.t > BRASAS_LENTO && (f.fx -= dt) <= 0) {
                    f.fx = 1.2;
                    for (Pieza z : f.piezas) {
                        Efectos.fx(j.mundo, "HS_Tren_Humo_Negro", enMundo(z.rel), 0.7f);
                    }
                }
            }
        }
    }

    private void llamear(Faena f, float dt) {
        f.palada -= dt;
        double antes = f.fx;
        f.fx = (f.fx + dt) % LLAMA_CADA;
        if (f.fx < antes || antes == 0) {
            Vector3d boca = enMundo(caldera().add(-0.6, 0.35, 0));
            Efectos.fx(j.mundo, "Explosion_Small", boca, 0.7f);
            Aros.a3(j, "HS_Tren_SFX_Llamarada", boca, 0.8f, 1f);
        }
    }

    boolean palada() {
        for (Faena f : vivas) {
            if (f.tipo == Tipo.CARBON) {
                if (f.palada <= 0) {
                    f.palada = PALADA_CADA;
                    boolean llama = f.fx < LLAMA_VENTANA;
                    f.van += llama ? 2 : 1;
                    Vector3d boca = enMundo(caldera().add(-0.6, 0.35, 0));
                    Aros.a3(j, "HS_Tren_SFX_Carbon", boca, 1f, llama ? 1.06f : 0.94f);
                    Efectos.fx(j.mundo, Efectos.P_CHISPAS, boca, llama ? 1.3f : 0.8f);
                    if (llama) {
                        Efectos.fx(j.mundo, "Explosion_Small", boca, 1f);
                        Aros.a3(j, C + "Acierto", boca, 1f, 0.9f);
                    }
                    if (f.van >= f.meta) {
                        cumplir(f);
                    }
                }
                return true;
            }
        }
        return j.estado == Juego.Estado.ESPERA && j.tramo == 0 || System.currentTimeMillis() < tragaHasta;
    }

    void tragar() {
        tragaHasta = System.currentTimeMillis() + TRAGA_MS;
    }

    private static void pulsar(World w, UUID id) {
        Juego j = USABLES.get(id);
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (j == null || j.retirado || j.mundo != w || j.ultimaPos == null || st.isProcessing()) {
            return;
        }
        Faenas yo = j.faenas;
        for (Faena f : yo.vivas) {
            for (Pieza z : f.piezas) {
                if (z.ent.id == null || !z.ent.id.equals(id)) {
                    continue;
                }
                yo.pulsada(f, z);
                return;
            }
        }
    }

    private void pulsada(Faena f, Pieza z) {
        Vector3d q = enMundo(z.rel);
        switch (f.tipo) {
            case CARBON -> palada();
            case VALVULA -> cumplir(f);
            case ENGANCHE -> {
                if (f.palada > f.t) {
                    return;
                }
                f.palada = f.t + 0.25;
                f.van++;
                Aros.a3(j, "HS_Tren_SFX_Llave", q, 1f, 0.92f + 0.04f * f.van);
                Efectos.fx(j.mundo, "Block_Hit_Metal", q, 1.4f);
                if (f.van >= f.meta) {
                    cumplir(f);
                }
            }
            case BRASAS -> {
                f.van++;
                Aros.a3(j, VAPOR, q, 0.8f, 1.35f);
                Efectos.fx(j.mundo, Efectos.P_VAPOR, q, 1f);
                f.piezas.remove(z);
                USABLES.remove(z.ent.id);
                Entidades.quitar(z.ent);
                if (f.van >= f.meta) {
                    cumplir(f);
                } else {
                    f.sitio.set(f.piezas.get(0).rel).add(0, 0.4, 0);
                }
            }
        }
    }

    private void cumplir(Faena f) {
        hechas++;
        Vector3d p = j.ultimaPos, q = enMundo(f.sitio);
        Store<EntityStore> st = j.mundo.getEntityStore().getStore();
        Mando m = j.tren.mando;
        quitar(f);
        switch (f.tipo) {
            case CARBON -> {
                tragar();
                Efectos.silbato(j.tren, j.mundo);
                Enlace.vapor(j.mundo, false);
                if (f.salida) {
                    salidaHecha = true;
                    j.cuenta = 0;
                    return;
                }
                impulso = CARBON_S;
                m.recargar(CARBON_TURBO);
                Efectos.sonarTren(j.tren, j.mundo, "HS_Tren_SFX_Arranque", 1f, 1.05f);
            }
            case VALVULA -> {
                Enlace.vapor(j.mundo, true);
                Enlace.despedir(j.mundo, VALVULA_ECHA);
                if (!m.turbo() && Enlace.libre(j.mundo) && !Cinematica.activa && j.velocidadForzada != 0) {
                    m.disparar();
                    m.usos--;
                    Efectos.turbo(j.tren, j.mundo);
                } else {
                    m.recargar(VALVULA_TURBO);
                }
                Aros.a3(j, C + "T_Despedido", q, 1f, 1f);
            }
            case ENGANCHE -> {
                m.recargar(ENGANCHE_TURBO);
                Aros.a3(j, C + "Aro_Oro", q, 1f, 1f);
                premio(p, st);
            }
            case BRASAS -> {
                Aros.a2(j, C + "Combo", 0.9f, 1f);
                premio(p, st);
            }
        }
    }

    private void premio(Vector3d p, Store<EntityStore> st) {
        String[] d = j.momentos.darEncargo(p, st, PREMIO);
        j.titularTodosPeq(T.r("hstren.salto.premio", "n", d[1], "item", d[0]), "");
    }

    private void perder(Faena f, Vector3d p, Store<EntityStore> st) {
        perdidas++;
        Vector3d q = enMundo(f.sitio);
        quitar(f);
        switch (f.tipo) {
            case CARBON -> {
                Aros.a3(j, C + "T_Para", q, 0.7f, 0.85f);
            }
            case VALVULA -> {
                for (int i = -1; i <= 1; i++) {
                    Efectos.fx(j.mundo, Efectos.P_VAPOR, new Vector3d(q).add(i * 1.5, 0.5, 0), 2.4f);
                }
                Efectos.fx(j.mundo, "Explosion_Small", q, 1.2f);
                Aros.a3(j, C + "T_Estallido", q, 0.9f, 1.1f);
            }
            case ENGANCHE -> {
                Aros.a3(j, C + "Cae", q, 1f, 0.9f);
                Efectos.fx(j.mundo, Efectos.P_CHISPAS, q, 1.6f);
            }
            case BRASAS -> {
                for (Pieza z : f.piezas) {
                    Efectos.fx(j.mundo, "HS_Tren_Humo_Negro", enMundo(z.rel), 1f);
                }
            }
        }
    }

    private boolean saco(Vector3d p, Store<EntityStore> st) {
        double v = j.tren.velocidad, x = p.x + Fases.actual().x1 + Math.max(24, v * SACO_ANTES);
        if (v < 3 || j.velocidadForzada == 0 || j.momentos.enMomento() || j.momentos.corriendo()) {
            return false;
        }
        int[] c = Via.corteDesde(j.tramo, x - 14);
        if (c != null && c[0] < x + 14) {
            return false;
        }
        for (int d = -10; d <= 10; d += 5) {
            if (Tramos.tunelDe((int) x + d) >= 0 || Via.enEstacion((int) x + d)) {
                return false;
            }
        }
        if (!j.momentos.poste(p, x, r().nextBoolean() ? 1 : -1, SACO_VIDA, st)) {
            return false;
        }
        anunciar("hstren.faena.saco");
        Aros.a3(j, C + "T_Silba", new Vector3d(p).add(Fases.actual().x1, 2, 0), 0.8f, 0.85f);
        return true;
    }

    void sacoPescado(Vector3d q) {
        Efectos.fx(j.mundo, Efectos.P_BOTIN, q, 1f);
        Aros.a3(j, C + "Aro_Oro", q, 1f, 1.05f);
        j.tren.mando.recargar(3);
    }

    private void quitar(Faena f) {
        for (Pieza z : f.piezas) {
            if (z.ent.id != null) {
                USABLES.remove(z.ent.id);
            }
            Entidades.quitar(z.ent);
        }
        vivas.remove(f);
    }

    private void soltarTodas() {
        new ArrayList<>(vivas).forEach(this::quitar);
        if (faroMio) {
            faroMio = false;
            Faro.apagar();
        }
    }

    void limpiar() {
        soltarTodas();
        impulso = 0;
        if (hechas + perdidas > 0) {
            LOG.log(Level.INFO, "[OffTheRails] Faenas del tramo " + (j.tramo + 1) + ": " + hechas + " hechas, " + perdidas + " perdidas");
            hechas = perdidas = 0;
        }
    }

    static void arrastrarTick(Store<EntityStore> st, World w, Vector3d piv) {
        Juego j = USABLES.isEmpty() || piv == null ? null : Juego.PARTIDAS.get(w);
        if (j == null) {
            return;
        }
        for (Faena f : j.faenas.vivas) {
            double prisa = Math.min(1, f.t / f.dura), s = Math.sin(f.t * 23);
            for (Pieza z : f.piezas) {
                double y = z.rel.y;
                float alabeo = 0;
                if (f.tipo == Tipo.ENGANCHE) {
                    double suelto = 1 - f.van / (double) f.meta;
                    y += Math.abs(s) * 0.12 * suelto;
                    alabeo = (float) (s * 0.16 * suelto);
                } else if (f.tipo == Tipo.VALVULA) {
                    alabeo = (float) (s * (0.02 + 0.09 * prisa));
                }
                float e = f.tipo == Tipo.CARBON ? z.escala * (1 - 0.35f * Math.min(1f, f.van / (float) f.meta))
                        : f.tipo == Tipo.VALVULA ? (float) (z.escala * (1 + 0.15 * prisa)) : z.escala;
                Rotation3f giro = Vagones.orientarSlot(j.tren, Vagones.slotVivo(z.rel.x), 0f, 0f, alabeo);
                Entidades.colocar(st, z.ent, Vagones.enTren(j.tren, piv, z.rel.x, y, z.rel.z), giro);
                Entidades.escala(st, z.ent, e);
            }
        }
    }

    static final class Usar extends EntityEventSystem<EntityStore, UseEntityEvent.Pre> {
        Usar() {
            super(UseEntityEvent.Pre.class);
        }

        @Override
        public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store, CommandBuffer<EntityStore> buffer,
                           UseEntityEvent.Pre ev) {
            if (USABLES.isEmpty()) {
                return;
            }
            try {
                Ref<EntityStore> obj = ev.getTargetEntity();
                UUIDComponent u = obj == null || !obj.isValid() ? null : store.getComponent(obj, UUIDComponent.getComponentType());
                if (u == null || !USABLES.containsKey(u.getUuid())) {
                    return;
                }
                ev.setCancelled(true);
                World w = store.getExternalData().getWorld();
                UUID id = u.getUuid();
                w.execute(() -> pulsar(w, id));
            } catch (Throwable t) {
                Entidades.aviso1("faena-usar", "F en una faena: " + t);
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
