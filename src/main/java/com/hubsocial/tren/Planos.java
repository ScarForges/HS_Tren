package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.AttachedToType;
import com.hypixel.hytale.protocol.CanMoveType;
import com.hypixel.hytale.protocol.ClientCameraView;
import com.hypixel.hytale.protocol.Direction;
import com.hypixel.hytale.protocol.MouseInputTargetType;
import com.hypixel.hytale.protocol.Position;
import com.hypixel.hytale.protocol.PositionDistanceOffsetType;
import com.hypixel.hytale.protocol.PositionType;
import com.hypixel.hytale.protocol.RotationType;
import com.hypixel.hytale.protocol.ServerCameraSettings;
import com.hypixel.hytale.protocol.packets.camera.SetServerCamera;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.entity.entities.player.hud.HudManager;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Planos {
    enum Tipo {
        SALIDA(6.5, false), TUNEL(5.0, false), MIRADOR(6.0, false), PUENTE(6.0, true), SALTO(3.2, true), ASALTO(3.0, true),
        MOMENTO(5.0, true), CONTRALUZ(7.0, false), DESPEGUE(7.0, false), TRAILER(8.5, false), VICTORIA(8.0, false),
        GUIA(1.5, false);

        final double dura;
        final boolean repite;

        Tipo(double dura, boolean repite) {
            this.dura = dura;
            this.repite = repite;
        }
    }

    static volatile boolean activos = true;
    static final double ENTRE = 40;
    private static volatile long forzadoHasta;
    static final float FOV = 74f;
    private static final long PERIODO_MS = 16;
    private static final Registro LOG = Registro.R;
    private static final Map<UUID, Toma> TOMAS = new ConcurrentHashMap<>();
    private static volatile long ultimo;
    static volatile boolean bandas = true;
    static final String CINE_KEY = "HSTrenCine", CINE_DOC = "Hud/HS_Tren/Cine.ui";
    private static final Set<UUID> CON_BANDAS = ConcurrentHashMap.newKeySet();
    private static volatile double[] pista;
    private static final ScheduledExecutorService RODAJE = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "HS_Tren-Rodaje");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY + 2);
        return t;
    });

    static {
        RODAJE.scheduleAtFixedRate(Planos::fotograma, 100, PERIODO_MS, TimeUnit.MILLISECONDS);
    }

    private Planos() {
    }

    private static final class Toma {
        final Tipo tipo;
        final PlayerRef pr;
        final World mundo;
        final long t0, t1;
        final Vector3d[] ruta, mira;
        final Vector3d centro;
        final int entidad;
        final Corte corte;
        volatile boolean acabar;
        boolean enviada;
        double ex, ey, ez;
        float eyaw, epitch, efov = FOV, eroll;
        long tEnv;

        Toma(Tipo tipo, PlayerRef pr, World mundo, long t0, Vector3d[] ruta, Vector3d[] mira, Vector3d centro, int entidad) {
            this(tipo, pr, mundo, t0, ruta, mira, centro, entidad, null);
        }

        Toma(Tipo tipo, PlayerRef pr, World mundo, long t0, Vector3d[] ruta, Vector3d[] mira, Vector3d centro, int entidad, Corte corte) {
            this.tipo = tipo;
            this.pr = pr;
            this.mundo = mundo;
            this.t0 = t0;
            this.t1 = t0 + (long) ((corte != null ? corte.dura() : tipo.dura) * 1e9);
            this.ruta = ruta;
            this.mira = mira;
            this.centro = centro;
            this.entidad = entidad;
            this.corte = corte;
        }
    }

    record Corte(String nombre, double dura, Vector3d[] ruta, Vector3d[] mira, Vector3d centro, boolean pegado, float fov0, float fov1,
                 float roll0, float roll1, double temblor0, double temblor1, boolean suave, boolean relevo, boolean loco) {
        Corte(String nombre, double dura, Vector3d[] ruta, Vector3d[] mira, Vector3d centro, boolean pegado, float fov0, float fov1,
              float roll0, float roll1, double temblor0, double temblor1, boolean suave, boolean relevo) {
            this(nombre, dura, ruta, mira, centro, pegado, fov0, fov1, roll0, roll1, temblor0, temblor1, suave, relevo, false);
        }
    }

    static final double RELEVO_S = 1.5;
    private static final Map<UUID, Object[]> RELEVO = new ConcurrentHashMap<>();

    static int corte(Juego j, Store<EntityStore> st, Corte c) {
        if (!activos || c == null) {
            return 0;
        }
        Vector3d piv = j.tren.posicion();
        if (piv == null) {
            return 0;
        }
        int entidad = -1;
        if (c.pegado()) {
            Ref<EntityStore> a = c.loco() ? Vagones.portadorLider(j.tren) : j.tren.portador;
            NetworkId id = a.isValid() ? st.getComponent(a, NetworkId.getComponentType()) : null;
            if (id == null || c.mira() == null) {
                return 0;
            }
            entidad = id.getId();
        }
        long t0 = System.nanoTime();
        int n = 0;
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            if (!apto(j, pr, st, piv, Tipo.DESPEGUE)) {
                continue;
            }
            RELEVO.remove(pr.getUuid());
            TOMAS.put(pr.getUuid(), new Toma(Tipo.DESPEGUE, pr, j.mundo, t0, c.ruta(), c.mira(), c.centro(), entidad, c));
            if (bandas) {
                bandas(pr, true);
            }
            n++;
        }
        ultimo = System.currentTimeMillis();
        forzadoHasta = 0;
        if (n > 0) {
            LOG.log(Level.INFO, "[OffTheRails] Corte " + c.nombre() + " a " + n + " jugador(es)" + (c.pegado() ? " (pegado al tren)" : ""));
        }
        return n;
    }

    static void relevado(UUID u) {
        if (u != null) {
            RELEVO.remove(u);
        }
    }

    static boolean libreEnViaje(Juego j, Vector3d[] ruta, double dx) {
        int n = 9;
        for (int i = 0; i < n; i++) {
            double k = i / (n - 1.0);
            Vector3d q = new Vector3d(curva(ruta, k)).add(dx * k, 0, 0);
            if (!libre(j, q)) {
                return false;
            }
        }
        return true;
    }

    static void salida(Juego j, Vector3d p, Store<EntityStore> st) {
        Fases.Fase f = Fases.actual();
        double frente = p.x + f.x1 + 1;
        int fy = j.via.fy, cz = j.via.cz;
        Vector3d centro = centroTren(f, cz);
        Vector3d[][] rutas = {
                {new Vector3d(frente + 30, fy + 20, cz + 24.5), new Vector3d(frente + 25, fy + 9, cz + 13.5), new Vector3d(frente + 17, fy + 2.5, cz + 7.5)},
                {new Vector3d(frente + 26, fy + 16, cz - 20.5), new Vector3d(frente + 22, fy + 7, cz - 11.5), new Vector3d(frente + 16, fy + 3, cz - 7.5)},
                {new Vector3d(frente + 16, fy + 2.2, cz + 7.5)},
                {new Vector3d(frente + 14, fy + 4.5, cz + 7.5)}};
        enElMundo(j, st, Tipo.SALIDA, rutas, centro);
    }

    static void tunel(Juego j, int boca, Store<EntityStore> st) {
        int fy = j.via.fy, cz = j.via.cz;
        Vector3d[][] rutas = {
                {new Vector3d(boca - 18, fy + 4, cz - 6.5), new Vector3d(boca - 7, fy + 6, cz - 6)},
                {new Vector3d(boca - 18, fy + 4, cz + 6.5), new Vector3d(boca - 7, fy + 6, cz + 6)},
                {new Vector3d(boca - 10, fy + 9, cz - 5.5)}};
        enElMundo(j, st, Tipo.TUNEL, rutas, centroTren(Fases.actual(), cz));
    }

    static void mirador(Juego j, int boca, Store<EntityStore> st) {
        int fy = j.via.fy, cz = j.via.cz;
        Vector3d[][] rutas = {
                {new Vector3d(boca + 10, fy + 3.5, cz + 6.5), new Vector3d(boca + 26, fy + 10, cz + 9.5), new Vector3d(boca + 44, fy + 20, cz + 12.5)},
                {new Vector3d(boca + 10, fy + 3.5, cz - 6.5), new Vector3d(boca + 26, fy + 10, cz - 9.5), new Vector3d(boca + 44, fy + 20, cz - 12.5)},
                {new Vector3d(boca + 30, fy + 11, cz + 0.5)},
                {new Vector3d(boca + 24, fy + 9, cz + 0.5)}};
        enElMundo(j, st, Tipo.MIRADOR, rutas, centroTren(Fases.actual(), cz));
    }

    static boolean hayPlanoActivo() {
        return !TOMAS.isEmpty();
    }

    static void puente(Juego j, int x0, int x1, int hondo, Store<EntityStore> st) {
        int fy = j.via.fy, cz = j.via.cz;
        double xm = (x0 + x1) / 2.0, bajo = fy - 6 - Math.max(12, Math.min(28, hondo * 0.52)), medio = fy - 13;
        Vector3d[][] rutas = {
                {new Vector3d(xm - 14, bajo, cz - 26.5), new Vector3d(xm + 10, bajo + 4, cz - 24.5)},
                {new Vector3d(xm - 14, bajo, cz + 26.5), new Vector3d(xm + 10, bajo + 4, cz + 24.5)},
                {new Vector3d(xm - 10, medio, cz - 20.5), new Vector3d(xm + 8, medio + 3, cz - 19.5)},
                {new Vector3d(xm - 10, medio, cz + 20.5), new Vector3d(xm + 8, medio + 3, cz + 19.5)}};
        enElMundo(j, st, Tipo.PUENTE, rutas, centroTren(Fases.actual(), cz));
    }

    static void salto(Juego j, int x0, int ancho, Store<EntityStore> st) {
        int fy = j.via.fy, cz = j.via.cz;
        double m = x0 + ancho / 2.0;
        Vector3d[][] rutas = {
                {new Vector3d(m + 4, fy + 3.5, cz - 9.5), new Vector3d(m + 4, fy + 5, cz - 9.5)},
                {new Vector3d(m + 4, fy + 6.5, cz - 9.5), new Vector3d(m + 4, fy + 8, cz - 9.5)},
                {new Vector3d(m + 4, fy + 4.5, cz + 10.5), new Vector3d(m + 4, fy + 6, cz + 10.5)},
                {new Vector3d(m + 8, fy + 9, cz + 0.5)}};
        enElMundo(j, st, Tipo.SALTO, rutas, centroTren(Fases.actual(), cz));
    }

    static void asalto(Juego j, int lado, Store<EntityStore> st) {
        Vector3d p = j.tren.posicion();
        if (p == null) {
            return;
        }
        Fases.Fase f = Fases.actual();
        double centro = p.x + (f.x0 + f.x1) / 2.0, largo = f.x1 - f.x0 + 1;
        Vector3d c, mira;
        if (lado != 0) {
            c = new Vector3d(centro + largo * 0.15 + 3, p.y + 9, p.z - lado * (11 + largo * 0.08));
            mira = new Vector3d(centro, p.y + 1, p.z + lado * 18);
        } else {
            c = new Vector3d(p.x + f.x0 - 9, p.y + 11, p.z - 7);
            mira = new Vector3d(p.x + f.x1 + 14, p.y + 7, p.z);
        }
        Vector3d c2 = new Vector3d(c).lerp(mira, 0.22);
        Vector3d[] ruta = {c, c2};
        if (!todoLibre(j, ruta)) {
            return;
        }
        pegado(j, st, Tipo.ASALTO, p, ruta, new Vector3d[]{mira});
    }

    static void momento(Juego j, Store<EntityStore> st) {
        if (!puedeLanzar(j, Tipo.MOMENTO)) {
            return;
        }
        Vector3d p = j.tren.posicion();
        if (p == null) {
            return;
        }
        Fases.Fase f = Fases.actual();
        double cx = p.x + (f.x0 + f.x1) / 2.0, largo = f.x1 - f.x0 + 1;
        Vector3d mira = new Vector3d(cx, p.y + 1, p.z);
        double r0 = 24 + largo * 0.12, a0 = Math.atan2(-1.0, 0.8);
        for (int intento = 0; intento < 2; intento++) {
            double alto0 = intento == 0 ? 15 : 24, alto1 = intento == 0 ? 10 : 18;
            Vector3d[] ruta = new Vector3d[5];
            for (int i = 0; i < ruta.length; i++) {
                double k = i / (ruta.length - 1.0), a = a0 + Math.toRadians(100) * k, r = r0 * (1 - 0.15 * k);
                ruta[i] = new Vector3d(cx + Math.cos(a) * r, p.y + alto0 + (alto1 - alto0) * k, p.z + Math.sin(a) * r);
            }
            if (todoLibre(j, ruta)) {
                pegado(j, st, Tipo.MOMENTO, p, ruta, new Vector3d[]{mira});
                return;
            }
        }
    }

    static boolean contraluz(Juego j, boolean ocaso, Store<EntityStore> st) {
        if (!puedeLanzar(j, Tipo.CONTRALUZ)) {
            return false;
        }
        Vector3d p = j.tren.posicion();
        if (p == null) {
            return false;
        }
        Fases.Fase f = Fases.actual();
        double fr = p.x + f.x1, tr = p.x + f.x0, cx = p.x + (f.x0 + f.x1) / 2.0;
        double[] a = pista;
        double avance = Math.max(0, Math.min(14, a == null ? 6 : a[3])) * Tipo.CONTRALUZ.dura;
        double[][] opciones = ocaso
                ? new double[][]{{-1, 4.5, 3}, {1, 4.5, 3}, {-1, 9, 7}, {1, 9, 7}, {0, 8, 7}}
                : new double[][]{{-1, 9, 6.5}, {1, 9, 6.5}, {0, 8, 6}};
        for (double[] o : opciones) {
            double s = o[0];
            Vector3d[] ruta = ocaso
                    ? new Vector3d[]{new Vector3d(fr + 30, p.y + o[1], p.z + s * 7), new Vector3d(fr + 23, p.y + o[2], p.z + s * 9.5)}
                    : new Vector3d[]{new Vector3d(tr - 16, p.y + o[1], p.z + s * 5), new Vector3d(tr - 10, p.y + o[2], p.z + s * 3)};
            Vector3d[] alFinal = {new Vector3d(ruta[1]).add(avance * 0.5, 0, 0), new Vector3d(ruta[1]).add(avance, 0, 0)};
            if (!todoLibre(j, ruta) || !todoLibre(j, alFinal)) {
                continue;
            }
            Vector3d mira = ocaso ? new Vector3d(cx - 10, p.y + 3, p.z) : new Vector3d(fr + 60, p.y + 5, p.z);
            return pegado(j, st, Tipo.CONTRALUZ, p, ruta, new Vector3d[]{mira}) > 0;
        }
        return false;
    }

    static void despegue(Juego j, int f5, Store<EntityStore> st) {
        int fy = j.via.fy, cz = j.via.cz;
        Vector3d[][] rutas = {
                {new Vector3d(f5 - 6, fy + 2, cz - 20.5), new Vector3d(f5 + 14, fy + 9, cz - 22.5), new Vector3d(f5 + 32, fy + 16, cz - 18.5)},
                {new Vector3d(f5 - 6, fy + 2, cz + 20.5), new Vector3d(f5 + 14, fy + 9, cz + 22.5), new Vector3d(f5 + 32, fy + 16, cz + 18.5)},
                {new Vector3d(f5 + 8, fy + 6, cz - 18.5)}};
        enElMundo(j, st, Tipo.DESPEGUE, rutas, centroTren(Fases.actual(), cz));
    }

    static void orbita(Juego j, double radio, double alto0, double alto1, double grados, Store<EntityStore> st) {
        Vector3d p = j.tren.posicion();
        if (p == null) {
            return;
        }
        Fases.Fase f = Fases.actual();
        double cx = p.x + (f.x0 + f.x1) / 2.0;
        Vector3d mira = new Vector3d(cx, p.y + 1.5, p.z);
        Vector3d[] ruta = new Vector3d[6];
        double a0 = Math.atan2(-1.0, 0.9);
        for (int i = 0; i < ruta.length; i++) {
            double k = i / (ruta.length - 1.0), a = a0 + Math.toRadians(grados) * k;
            ruta[i] = new Vector3d(cx + Math.cos(a) * radio, p.y + alto0 + (alto1 - alto0) * k, p.z + Math.sin(a) * radio);
        }
        forzarSiguiente();
        pegado(j, st, Tipo.TRAILER, p, ruta, new Vector3d[]{mira});
    }

    static void victoria(Juego j, Vector3d c, Store<EntityStore> st) {
        if (c == null) {
            return;
        }
        Vector3d mira = new Vector3d(c.x, c.y + 2.2 * Jefe.K, c.z);
        double[][] opciones = {{34, 8, 20, -140}, {26, 6, 17, -130}, {18, 5, 14, -110}};
        double a0 = Math.toRadians(-20);
        for (double[] o : opciones) {
            Vector3d[] ruta = new Vector3d[6];
            for (int i = 0; i < ruta.length; i++) {
                double k = i / (ruta.length - 1.0), a = a0 + Math.toRadians(o[3]) * k;
                ruta[i] = new Vector3d(c.x + Math.cos(a) * o[0], c.y + o[1] + (o[2] - o[1]) * k, c.z + Math.sin(a) * o[0]);
            }
            if (todoLibre(j, ruta)) {
                lanzar(j, st, Tipo.VICTORIA, ruta, new Vector3d[]{mira}, null, -1);
                return;
            }
        }
    }

    static boolean guia(Juego j, Store<EntityStore> st, Vector3d o, boolean enTren) {
        if (o == null || !puedeLanzar(j, Tipo.GUIA)) {
            return false;
        }
        Vector3d p = j.tren.posicion();
        if (p == null) {
            return false;
        }
        Vector3d mira = new Vector3d(o).add(0, 0.6, 0);
        double[][] opciones = {{1, 7, 10}, {-1, 7, 10}, {1, 11, 4}, {-1, 11, 4}};
        for (double[] op : opciones) {
            double s = op[0];
            Vector3d[] ruta = {new Vector3d(o).add(-op[2] - 4, op[1] + 3, s * (op[2] + 2)), new Vector3d(o).add(-op[2] * 0.45, op[1] * 0.5, s * op[2] * 0.55)};
            if (!todoLibre(j, ruta)) {
                continue;
            }
            forzarSiguiente();
            if (enTren) {
                return pegado(j, st, Tipo.GUIA, p, ruta, new Vector3d[]{mira}) > 0;
            }
            return lanzar(j, st, Tipo.GUIA, ruta, new Vector3d[]{mira}, null, -1) > 0;
        }
        return false;
    }

    static boolean enToma(UUID u) {
        Toma t = TOMAS.get(u);
        return t != null && !t.acabar;
    }

    static Set<UUID> enCine(World w) {
        if (TOMAS.isEmpty() && !Cinematica.activa) {
            return Set.of();
        }
        Set<UUID> s = new java.util.HashSet<>();
        if (Cinematica.activa) {
            for (PlayerRef pr : w.getPlayerRefs()) {
                s.add(pr.getUuid());
            }
            return s;
        }
        for (Toma t : TOMAS.values()) {
            if (t.mundo == w && !t.acabar && t.tipo != Tipo.GUIA) {
                s.add(t.pr.getUuid());
            }
        }
        return s;
    }

    static void forzarSiguiente() {
        ultimo = 0;
        forzadoHasta = System.currentTimeMillis() + 500;
    }

    static void seguir(Juego j, Vector3d p, Store<EntityStore> st) {
        long ahora = System.nanoTime();
        double[] a = pista;
        double vx = 0, vy = 0;
        if (a != null) {
            double dt = (ahora - a[5]) / 1e9;
            if (dt > 0.005 && dt < 0.5) {
                vx = 0.5 * a[3] + 0.5 * (p.x - a[0]) / dt;
                vy = 0.5 * a[4] + 0.5 * (p.y - a[1]) / dt;
            } else {
                vx = a[3];
                vy = a[4];
            }
        }
        double lx = 0, ly = 0, lvy = 0;
        TransformComponent tl = posLoco(j, st);
        if (tl != null) {
            lx = tl.getPosition().x - p.x;
            ly = tl.getPosition().y - p.y;
            double dt = a == null ? 0 : (ahora - a[5]) / 1e9;
            lvy = dt > 0.005 && dt < 0.5 && a[6] != 0 ? 0.5 * a[8] + 0.5 * (ly - a[7]) / dt : 0;
        }
        pista = new double[]{p.x, p.y, p.z, vx, vy, ahora, lx, ly, lvy};
        if (!CON_BANDAS.isEmpty()) {
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                if (CON_BANDAS.contains(pr.getUuid()) && !TOMAS.containsKey(pr.getUuid())) {
                    bandas(pr, false);
                }
            }
        }
        if (TOMAS.isEmpty()) {
            return;
        }
        for (Toma t : TOMAS.values()) {
            if (t.mundo != j.mundo || t.acabar) {
                continue;
            }
            Ref<EntityStore> ref = t.pr.getReference();
            if (ref == null || !ref.isValid() || Antesala.dentro(t.pr.getUuid()) || enMesa(t.pr.getUuid())
                    || st.getComponent(ref, DeathComponent.getComponentType()) != null) {
                t.acabar = true;
            }
        }
    }

    private static TransformComponent posLoco(Juego j, Store<EntityStore> st) {
        Ref<EntityStore> r = Vagones.portadorLider(j.tren);
        return r.isValid() ? st.getComponent(r, TransformComponent.getComponentType()) : null;
    }

    private static Vector3d centroTren(Fases.Fase f, int cz) {
        return new Vector3d((f.x0 + f.x1) / 2.0, 1.5, cz + 0.5);
    }

    private static void enElMundo(Juego j, Store<EntityStore> st, Tipo tipo, Vector3d[][] rutas, Vector3d centro) {
        if (!puedeLanzar(j, tipo)) {
            return;
        }
        for (Vector3d[] r : rutas) {
            if (todoLibre(j, r)) {
                lanzar(j, st, tipo, r, null, centro, -1);
                return;
            }
        }
    }

    private static boolean puedeLanzar(Juego j, Tipo tipo) {
        if (!activos) {
            return false;
        }
        if (Cinematica.activa && tipo != Tipo.SALIDA && tipo != Tipo.PUENTE && tipo != Tipo.TRAILER && tipo != Tipo.DESPEGUE) {
            return false;
        }
        if (System.currentTimeMillis() < forzadoHasta) {
            return true;
        }
        if (tipo.repite && System.currentTimeMillis() - ultimo < ENTRE * 1000) {
            return false;
        }
        boolean seguro = tipo == Tipo.SALIDA || tipo == Tipo.TUNEL || tipo == Tipo.MIRADOR || tipo == Tipo.DESPEGUE || tipo == Tipo.TRAILER
                || tipo == Tipo.VICTORIA || tipo == Tipo.GUIA;
        return seguro || (j.asaltos.vivos() == 0 && !j.asaltos.enEvento());
    }

    private static int pegado(Juego j, Store<EntityStore> st, Tipo tipo, Vector3d p, Vector3d[] ruta, Vector3d[] mira) {
        NetworkId id = j.tren.portador.isValid() ? st.getComponent(j.tren.portador, NetworkId.getComponentType()) : null;
        if (id == null) {
            return 0;
        }
        return lanzar(j, st, tipo, relativo(ruta, p), relativo(mira, p), null, id.getId());
    }

    private static Vector3d[] relativo(Vector3d[] v, Vector3d p) {
        Vector3d[] r = new Vector3d[v.length];
        for (int i = 0; i < v.length; i++) {
            r[i] = new Vector3d(v[i]).sub(p);
        }
        return r;
    }

    private static int lanzar(Juego j, Store<EntityStore> st, Tipo tipo, Vector3d[] ruta, Vector3d[] mira, Vector3d centro, int entidad) {
        long ahora = System.currentTimeMillis();
        if (!puedeLanzar(j, tipo)) {
            return 0;
        }
        forzadoHasta = 0;
        Vector3d piv = j.tren.posicion();
        if (piv == null) {
            return 0;
        }
        long t0 = System.nanoTime();
        int n = 0;
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            Toma ya = TOMAS.get(pr.getUuid());
            if ((ya != null && !ya.acabar && t0 < ya.t1 && (!Cinematica.activa || ya.corte != null)) || !apto(j, pr, st, piv, tipo)) {
                continue;
            }
            TOMAS.put(pr.getUuid(), new Toma(tipo, pr, j.mundo, t0, ruta, mira, centro, entidad));
            if (bandas) {
                bandas(pr, true);
            }
            n++;
        }
        if (n > 0) {
            ultimo = ahora;
            Vector3d c = ruta[0];
            LOG.log(Level.INFO, "[OffTheRails] Plano " + tipo + " a " + n + " jugador(es) desde " + (int) c.x + "," + (int) c.y + "," + (int) c.z
                    + (entidad >= 0 ? " (pegado al tren)" : ""));
        }
        return n;
    }

    private static boolean apto(Juego j, PlayerRef pr, Store<EntityStore> st, Vector3d piv, Tipo tipo) {
        Ref<EntityStore> ref = pr.getReference();
        if (ref == null || !ref.isValid() || Antesala.dentro(pr.getUuid()) || enMesa(pr.getUuid())
                || st.getComponent(ref, DeathComponent.getComponentType()) != null) {
            return false;
        }
        TransformComponent tc = st.getComponent(ref, TransformComponent.getComponentType());
        if (tc == null) {
            return false;
        }
        Vector3d q = tc.getPosition();
        return j.tren.encima(piv, q) || Nave.pilotando(pr.getUuid()) || Cinematica.activa || (tipo == Tipo.SALIDA && q.distance(piv) < 60)
                || (tipo == Tipo.VICTORIA && q.distance(piv) < 80);
    }

    private static void fotograma() {
        if (!RELEVO.isEmpty()) {
            relevos();
        }
        if (TOMAS.isEmpty()) {
            return;
        }
        long ahora = System.nanoTime();
        for (Map.Entry<UUID, Toma> e : TOMAS.entrySet()) {
            Toma t = e.getValue();
            try {
                if (t.acabar || ahora >= t.t1) {
                    if (TOMAS.remove(e.getKey(), t)) {
                        if (!t.acabar && t.corte != null && t.corte.relevo()) {
                            RELEVO.put(e.getKey(), new Object[]{t.pr, ahora + (long) (RELEVO_S * 1e9)});
                            quitarBandas(t.pr);
                        } else {
                            soltar(t.pr);
                        }
                    }
                    continue;
                }
                double u = (ahora - t.t0) / (double) (t.t1 - t.t0);
                Corte co = t.corte;
                double k = co != null && co.suave() ? (1 - Math.cos(Math.PI * u)) / 2
                        : 0.65 * u + 0.35 * (1 - Math.cos(Math.PI * u)) / 2;
                Vector3d c = curva(t.ruta, k);
                float fov = FOV, roll = 0f;
                if (co != null) {
                    fov = (float) (co.fov0() + (co.fov1() - co.fov0()) * k);
                    roll = (float) (co.roll0() + (co.roll1() - co.roll0()) * k);
                    double tem = co.temblor0() + (co.temblor1() - co.temblor0()) * u;
                    if (tem > 0.001) {
                        double s = (ahora - t.t0) / 1e9;
                        c = new Vector3d(c.x + tem * (0.6 * Math.sin(s * 31) + 0.4 * Math.sin(s * 53 + 1)),
                                c.y + tem * 0.7 * (0.6 * Math.sin(s * 37 + 2) + 0.4 * Math.sin(s * 61)),
                                c.z + tem * (0.6 * Math.sin(s * 43 + 4) + 0.4 * Math.sin(s * 29 + 3)));
                    }
                }
                Vector3d m;
                if (t.mira != null) {
                    m = curva(t.mira, k);
                } else {
                    double[] a = pista;
                    if (a == null) {
                        continue;
                    }
                    double dt = Math.max(0, Math.min(0.25, (ahora - a[5]) / 1e9));
                    m = new Vector3d(a[0] + a[3] * dt + t.centro.x, a[1] + a[4] * dt + t.centro.y, t.centro.z);
                    if (co != null && co.loco()) {
                        m.add(a[6], a[7] + a[8] * dt, 0);
                    }
                }
                double dx = m.x - c.x, dy = m.y - c.y, dz = m.z - c.z;
                float yaw = (float) Math.atan2(-dx, -dz);
                float pitch = (float) Math.max(-1.45, Math.min(1.45, Math.atan2(dy, Math.hypot(dx, dz))));
                boolean cambia = !t.enviada || Math.abs(c.x - t.ex) + Math.abs(c.y - t.ey) + Math.abs(c.z - t.ez) > 0.004
                        || Math.abs(yaw - t.eyaw) + Math.abs(pitch - t.epitch) > 0.0008 || ahora - t.tEnv > 250_000_000L
                        || Math.abs(fov - t.efov) > 0.05f || Math.abs(roll - t.eroll) > 0.002f;
                if (!cambia) {
                    continue;
                }
                t.pr.getPacketHandler().writeNoCache(new SetServerCamera(ClientCameraView.Custom, true, ajustes(c, yaw, pitch, roll, fov, t.entidad)));
                t.enviada = true;
                t.ex = c.x;
                t.ey = c.y;
                t.ez = c.z;
                t.eyaw = yaw;
                t.epitch = pitch;
                t.efov = fov;
                t.eroll = roll;
                t.tEnv = ahora;
            } catch (Throwable fallo) {
                if (TOMAS.remove(e.getKey(), t)) {
                    soltar(t.pr);
                }
            }
        }
    }

    private static ServerCameraSettings ajustes(Vector3d c, float yaw, float pitch, float roll, float fov, int entidad) {
        ServerCameraSettings cs = new ServerCameraSettings();
        cs.isFirstPerson = false;
        cs.displayCursor = false;
        cs.displayReticle = false;
        cs.allowPitchControls = false;
        cs.sendMouseMotion = false;
        cs.mouseInputTargetType = MouseInputTargetType.Any;
        cs.hideHeldItem = false;
        cs.eyeOffset = false;
        cs.positionDistanceOffsetType = PositionDistanceOffsetType.None;
        cs.rotationType = RotationType.Custom;
        cs.rotation = new Direction(yaw, pitch, roll);
        cs.canMoveType = CanMoveType.Always;
        cs.baseFov = fov;
        cs.positionLerpSpeed = 1f;
        cs.rotationLerpSpeed = 1f;
        if (entidad >= 0) {
            cs.attachedToType = AttachedToType.EntityId;
            cs.attachedToEntityId = entidad;
            cs.followAttachedEntity = false;
            cs.positionType = PositionType.AttachedToPlusOffset;
            cs.positionOffset = new Position(c.x, c.y, c.z);
        } else {
            cs.attachedToType = AttachedToType.None;
            cs.positionType = PositionType.Custom;
            cs.position = new Position(c.x, c.y, c.z);
        }
        return cs;
    }

    private static Vector3d curva(Vector3d[] p, double k) {
        int n = p.length;
        if (n == 1) {
            return p[0];
        }
        double s = Math.max(0, Math.min(1, k)) * (n - 1);
        int i = Math.min(n - 2, (int) Math.floor(s));
        double t = s - i, t2 = t * t, t3 = t2 * t;
        Vector3d p0 = p[Math.max(0, i - 1)], p1 = p[i], p2 = p[i + 1], p3 = p[Math.min(n - 1, i + 2)];
        return new Vector3d(
                0.5 * (2 * p1.x + (-p0.x + p2.x) * t + (2 * p0.x - 5 * p1.x + 4 * p2.x - p3.x) * t2 + (-p0.x + 3 * p1.x - 3 * p2.x + p3.x) * t3),
                0.5 * (2 * p1.y + (-p0.y + p2.y) * t + (2 * p0.y - 5 * p1.y + 4 * p2.y - p3.y) * t2 + (-p0.y + 3 * p1.y - 3 * p2.y + p3.y) * t3),
                0.5 * (2 * p1.z + (-p0.z + p2.z) * t + (2 * p0.z - 5 * p1.z + 4 * p2.z - p3.z) * t2 + (-p0.z + 3 * p1.z - 3 * p2.z + p3.z) * t3));
    }

    private static void relevos() {
        long ahora = System.nanoTime();
        for (Map.Entry<UUID, Object[]> e : RELEVO.entrySet()) {
            Object[] v = e.getValue();
            if (ahora >= (Long) v[1] && RELEVO.remove(e.getKey(), v) && !TOMAS.containsKey(e.getKey())) {
                soltar((PlayerRef) v[0]);
            }
        }
    }

    private static void soltar(PlayerRef pr) {
        try {
            pr.getPacketHandler().writeNoCache(new SetServerCamera(ClientCameraView.Custom, false, null));
        } catch (Throwable desconectado) {
        }
        quitarBandas(pr);
    }

    private static void quitarBandas(PlayerRef pr) {
        if (CON_BANDAS.contains(pr.getUuid())) {
            try {
                UUID w = pr.getWorldUuid();
                World mundo = w == null ? null : Universe.get().getWorld(w);
                if (mundo != null) {
                    mundo.execute(() -> {
                        if (!TOMAS.containsKey(pr.getUuid())) {
                            bandas(pr, false);
                        }
                    });
                }
            } catch (Throwable fuera) {
            }
        }
    }

    private static void bandas(PlayerRef pr, boolean poner) {
        try {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid()) {
                CON_BANDAS.remove(pr.getUuid());
                return;
            }
            Player p = ref.getStore().getComponent(ref, Player.getComponentType());
            if (p == null) {
                return;
            }
            HudManager hm = p.getHudManager();
            if (poner) {
                if (!(hm.getCustomHud(CINE_KEY) instanceof Cine)) {
                    hm.addCustomHud(pr, new Cine(pr));
                }
                CON_BANDAS.add(pr.getUuid());
            } else {
                if (hm.getCustomHud(CINE_KEY) instanceof Cine) {
                    hm.removeCustomHud(pr, CINE_KEY);
                }
                CON_BANDAS.remove(pr.getUuid());
            }
        } catch (Throwable fallo) {
            CON_BANDAS.remove(pr.getUuid());
            LOG.log(Level.WARNING, "[OffTheRails] Bandas de cine: no se pudieron " + (poner ? "poner" : "quitar"), fallo);
        }
    }

    static final class Cine extends CustomUIHud {
        Cine(PlayerRef pr) {
            super(pr, CINE_KEY);
        }

        @Override
        protected void build(UICommandBuilder c) {
            c.append(CINE_DOC);
        }
    }

    static void salir(UUID u) {
        if (u == null) {
            return;
        }
        TOMAS.remove(u);
        RELEVO.remove(u);
        CON_BANDAS.remove(u);
    }

    static void apagar() {
        RODAJE.shutdownNow();
    }

    static void soltarTodos(World w) {
        for (Map.Entry<UUID, Toma> e : TOMAS.entrySet()) {
            Toma t = e.getValue();
            if ((w == null || t.mundo == w) && TOMAS.remove(e.getKey(), t)) {
                soltar(t.pr);
            }
        }
        if (w == null) {
            for (Map.Entry<UUID, Object[]> e : RELEVO.entrySet()) {
                if (RELEVO.remove(e.getKey(), e.getValue())) {
                    soltar((PlayerRef) e.getValue()[0]);
                }
            }
        }
    }

    private static volatile Map<?, ?> mesaSesiones;
    private static volatile boolean sinMesa;

    private static boolean enMesa(UUID u) {
        if (u == null || sinMesa) {
            return false;
        }
        try {
            Map<?, ?> m = mesaSesiones;
            if (m == null) {
                ClassLoader cl = Planos.class.getClassLoader();
                var f = Class.forName("com.hubsocial.tren.gancho.Mesa", true, cl).getDeclaredField("SESIONES");
                f.setAccessible(true);
                m = (Map<?, ?>) f.get(null);
                mesaSesiones = m;
            }
            return m != null && m.containsKey(u);
        } catch (Throwable fallo) {
            sinMesa = true;
            return false;
        }
    }

    private static boolean todoLibre(Juego j, Vector3d[] ruta) {
        int n = ruta.length == 1 ? 1 : 9;
        for (int i = 0; i < n; i++) {
            if (!libre(j, curva(ruta, n == 1 ? 0 : i / (n - 1.0)))) {
                return false;
            }
        }
        return true;
    }

    private static boolean libre(Juego j, Vector3d s) {
        int x = (int) Math.floor(s.x), y = (int) Math.floor(s.y), z = (int) Math.floor(s.z);
        if (!Bloques.cargado(j.mundo, x, y, z)) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Bloques.get(j.mundo, x + dx, y + dy, z + dz) != 0) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
