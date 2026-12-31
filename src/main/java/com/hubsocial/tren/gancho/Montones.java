package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Montones {
    enum Tipo {
        PALOS("Ingredient_Stick"), ROCAS("Rubble_Stone"),
        BIOMA("Rubble_Stone");

        final String item;

        Tipo(String item) {
            this.item = item;
        }
    }

    private static final String RELLENO = "HS_Gancho_Monte_Relleno";
    private static final int[][] MONTANA = {{0, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {1, 0, 1}, {-1, 0, -1}, {1, 0, -1}, {-1, 0, 1},
            {0, 1, 0}, {1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1}};
    private static final int[][] MENAS = {{0, 0, 0}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 0, -1}, {1, 0, 1}, {-1, 0, -1}, {1, 0, -1},
            {0, 1, 0}, {1, 1, 0}, {0, 1, 1}, {0, 2, 0}};

    private static volatile java.lang.reflect.Method mActual, mTirar, mItem, mMin, mMax;
    private static volatile Object partidaTren;
    private static volatile boolean sinBotin;

    private static Object tramoActual() {
        if (sinBotin) {
            return null;
        }
        try {
            if (mActual == null) {
                ClassLoader cl = AccesoTren.cargadorTren();
                Class<?> cP = Class.forName("com.hubsocial.tren.Partida", true, cl);
                Class<?> cT = Class.forName("com.hubsocial.tren.Tramos$Tramo", true, cl);
                Class<?> cB = Class.forName("com.hubsocial.tren.Tramos$Botin", true, cl);
                java.lang.reflect.Field fP = cP.getDeclaredField("P");
                fP.setAccessible(true);
                partidaTren = fP.get(null);
                mTirar = cT.getDeclaredMethod("tirar");
                    mItem = cB.getDeclaredMethod("item");
                mMin = cB.getDeclaredMethod("min");
                mMax = cB.getDeclaredMethod("max");
                for (java.lang.reflect.Method mm : new java.lang.reflect.Method[]{mTirar, mItem, mMin, mMax}) {
                    mm.setAccessible(true);
                }
                java.lang.reflect.Method a = cP.getDeclaredMethod("actual");
                a.setAccessible(true);
                mActual = a;
            }
            return mActual.invoke(partidaTren);
        } catch (Throwable t) {
            sinBotin = true;
            Bloques.aviso("[HS_TrenGancho] No se pudo leer el botin del tramo: los montones del bioma dan cascotes", t);
            return null;
        }
    }

    static Object[] tirarBioma() {
        Object tramo = tramoActual();
        if (tramo != null) {
            try {
                Object b = mTirar.invoke(tramo);
                int min = (int) mMin.invoke(b), max = (int) mMax.invoke(b);
                return new Object[]{(String) mItem.invoke(b), ThreadLocalRandom.current().nextInt(min, Math.max(min, max) + 1)};
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] Botin del tramo", t);
            }
        }
        return new Object[]{"Rubble_Stone", 1};
    }

    record Carga(String item, int min, int max) {
    }

    private static volatile java.lang.reflect.Method mNivel, mBotin, mPeso;
    private static volatile Object[] tramosTren;
    private static volatile boolean sinReparto;
    private static final Map<World, Map<Integer, double[]>> TURNOS = new ConcurrentHashMap<>();

    private static Carga elegir(World w, int x) {
        if (sinReparto) {
            return null;
        }
        try {
            if (tramosTren == null) {
                ClassLoader cl = AccesoTren.cargadorTren();
                Class<?> cTs = Class.forName("com.hubsocial.tren.Tramos", true, cl);
                Class<?> cT = Class.forName("com.hubsocial.tren.Tramos$Tramo", true, cl);
                Class<?> cB = Class.forName("com.hubsocial.tren.Tramos$Botin", true, cl);
                mNivel = cTs.getDeclaredMethod("nivel", double.class);
                mBotin = cT.getDeclaredMethod("botin");
                mPeso = cB.getDeclaredMethod("peso");
                mItem = cB.getDeclaredMethod("item");
                mMin = cB.getDeclaredMethod("min");
                mMax = cB.getDeclaredMethod("max");
                for (java.lang.reflect.Method mm : new java.lang.reflect.Method[]{mNivel, mBotin, mPeso, mItem, mMin, mMax}) {
                    mm.setAccessible(true);
                }
                java.lang.reflect.Field f = cTs.getDeclaredField("TRAMOS");
                f.setAccessible(true);
                tramosTren = (Object[]) f.get(null);
            }
            int nivel = (int) mNivel.invoke(null, (double) x);
            Object[] botin = (Object[]) mBotin.invoke(tramosTren[nivel]);
            double[] peso = new double[botin.length];
            for (int i = 0; i < peso.length; i++) {
                peso[i] = (int) mPeso.invoke(botin[i]);
            }
            double[] turno = TURNOS.computeIfAbsent(w, k -> new ConcurrentHashMap<>()).computeIfAbsent(nivel, k -> {
                double[] t = new double[peso.length];
                for (int i = 0; i < t.length; i++) {
                    t[i] = ThreadLocalRandom.current().nextDouble() * sumar(peso);
                }
                return t;
            });
            Object b = botin[turnar(turno, peso)];
            return new Carga((String) mItem.invoke(b), (int) mMin.invoke(b), (int) mMax.invoke(b));
        } catch (Throwable t) {
            sinReparto = true;
            Bloques.aviso("[HS_TrenGancho] No se pudo leer el botin por tramo: los montones del bioma vuelven a ser al azar", t);
            return null;
        }
    }

    private static double sumar(double[] v) {
        double s = 0;
        for (double d : v) {
            s += d;
        }
        return s;
    }

    static int turnar(double[] turno, double[] peso) {
        int mejor = 0;
        for (int i = 0; i < turno.length; i++) {
            turno[i] += peso[i];
            if (turno[i] > turno[mejor]) {
                mejor = i;
            }
        }
        turno[mejor] -= sumar(peso);
        return mejor;
    }

    private static volatile java.lang.reflect.Method mCaja;
    private static volatile boolean sinCaja;

    static Object[] tirarCaja() {
        if (!sinCaja) {
            try {
                if (mCaja == null) {
                    Class<?> cT = Class.forName("com.hubsocial.tren.Tramos", true, AccesoTren.cargadorTren());
                    java.lang.reflect.Method m = cT.getDeclaredMethod("botinCaja");
                    m.setAccessible(true);
                    mCaja = m;
                }
                Object[] r = (Object[]) mCaja.invoke(null);
                if (r != null && r.length == 2 && r[0] instanceof String && r[1] instanceof Integer) {
                    return r;
                }
            } catch (Throwable t) {
                sinCaja = true;
                Bloques.aviso("[HS_TrenGancho] No se pudo leer el botin de las cajas (Tramos.botinCaja): sale el del bioma", t);
            }
        }
        Object[] b = tirarBioma();
        return new Object[]{b[0], Math.max(2, 2 * (int) b[1])};
    }

    private static final java.util.concurrent.ScheduledExecutorService RELOJ_FX =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread th = new Thread(r, "HS-Montones-fx");
                th.setDaemon(true);
                return th;
            });
    private static final java.util.concurrent.atomic.AtomicInteger FX_PENDIENTES = new java.util.concurrent.atomic.AtomicInteger();
    private static final String FX_POLVO = "Seed_Place_Dust", FX_POLVO_GOLPE = "Block_Hit_Dust", FX_ROCA = "Block_Hit_Stone",
            FX_MADERA = "Block_Hit_Wood", FX_METAL = "Block_Hit_Metal";
    private static final String[] SND_MADERA = {"SFX_Wood_Land", "SFX_Drop_Blocks_Wood"},
            SND_MENA = {"HS_Tren_SFX_Hierro", "SFX_Stone_Hit"},
            SND_ROCA = {"SFX_Stone_Hit", "SFX_Gravel_Hit", "SFX_Stone_Land"};

    private static void fx(World w, long ms, java.util.function.Consumer<Store<EntityStore>> f) {
        if (w == null || FX_PENDIENTES.get() > 300) {
            return;
        }
        FX_PENDIENTES.incrementAndGet();
        try {
            RELOJ_FX.schedule(() -> {
                try {
                    if (Gancho.muerto(w)) {
                        FX_PENDIENTES.decrementAndGet();
                        return;
                    }
                    w.execute(() -> {
                        try {
                            f.accept(w.getEntityStore().getStore());
                        } catch (Throwable ignorado) {
                        } finally {
                            FX_PENDIENTES.decrementAndGet();
                        }
                    });
                } catch (Throwable t) {
                    FX_PENDIENTES.decrementAndGet();
                }
            }, Math.max(0, ms), java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (Throwable t) {
            FX_PENDIENTES.decrementAndGet();
        }
    }

    private static boolean valioso(Materiales.Material mat) {
        return mat != null && mat.mena() && !"cobre".equals(mat.clave()) && !"hierro".equals(mat.clave());
    }

    private static String particulaDe(Materiales.Material mat) {
        if (mat == null) {
            return FX_ROCA;
        }
        if (mat.madera()) {
            return FX_MADERA;
        }
        return mat.mena() && ThreadLocalRandom.current().nextInt(3) == 0 ? FX_METAL : FX_ROCA;
    }

    private static String sonidoDe(Materiales.Material mat) {
        String[] l = mat == null || !mat.madera() && !mat.mena() ? SND_ROCA : mat.madera() ? SND_MADERA : SND_MENA;
        return l[ThreadLocalRandom.current().nextInt(l.length)];
    }

    private static Vector3d alrededor(Vector3d c, double radio, double y) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double a = r.nextDouble(Math.PI * 2), d = radio * (0.4 + 0.6 * r.nextDouble());
        return new Vector3d(c.x + Math.cos(a) * d, y, c.z + Math.sin(a) * d);
    }

    private static void aparecer(World w, Vector3d c, Materiales.Material mat, boolean deVia) {
        final double suelo = c.y - 0.5;
        fx(w, 0, st -> Pulido.particulas(st, FX_POLVO, new Vector3d(c.x, suelo + 0.4, c.z)));
        fx(w, 120, st -> {
            Pulido.particulas(st, FX_POLVO, alrededor(c, 1.3, suelo + 0.2));
            Pulido.particulas(st, FX_POLVO, alrededor(c, 1.3, suelo + 0.2));
        });
        fx(w, 260, st -> {
            Pulido.particulas(st, particulaDe(mat), new Vector3d(c.x, suelo + 0.9, c.z));
            Pulido.particulas(st, FX_POLVO_GOLPE, alrededor(c, 1.0, suelo + 0.15));
            if (!deVia) {
                Pulido.sonido3d(st, sonidoDe(mat), new Vector3d(c));
            }
        });
    }

    private static void reaccion(World w, Vector3d c0, Materiales.Material mat, boolean ultimo) {
        final Vector3d c = new Vector3d(c0);
        final double suelo = c.y - 0.5;
        final boolean oro = valioso(mat);
        fx(w, 40, st -> {
            Pulido.particulas(st, particulaDe(mat), alrededor(c, 0.7, suelo + 1.6));
            Pulido.sonido3d(st, sonidoDe(mat), new Vector3d(c));
        });
        fx(w, 140, st -> {
            Pulido.particulas(st, particulaDe(mat), alrededor(c, 1.0, suelo + 1.0));
            Pulido.particulas(st, FX_POLVO_GOLPE, alrededor(c, 0.9, suelo + 0.5));
        });
        fx(w, 250, st -> {
            Pulido.particulas(st, particulaDe(mat), alrededor(c, 1.3, suelo + 0.25));
            Pulido.particulas(st, FX_POLVO, alrededor(c, 1.4, suelo + 0.15));
            if (ThreadLocalRandom.current().nextBoolean()) {
                Pulido.sonido3d(st, sonidoDe(mat), new Vector3d(c));
            }
        });
        if (oro) {
            fx(w, 90, st -> {
                Pulido.particulas(st, FX_METAL, alrededor(c, 0.6, suelo + 1.2));
                Pulido.sonido3d(st, "HS_Tren_SFX_Echa", new Vector3d(c));
            });
        }
        if (ultimo) {
            fx(w, 330, st -> {
                for (int i = 0; i < 3; i++) {
                    Pulido.particulas(st, FX_POLVO, alrededor(c, 1.6, suelo + 0.2 + 0.4 * i));
                }
                Pulido.particulas(st, FX_POLVO_GOLPE, new Vector3d(c.x, suelo + 0.5, c.z));
            });
            fx(w, 450, st -> {
                for (int i = 0; i < 2; i++) {
                    Pulido.particulas(st, FX_POLVO, alrededor(c, 2.0, suelo + 0.3));
                }
                Pulido.sonido3d(st, sonidoDe(mat), new Vector3d(c));
            });
        }
    }

    private static void esfumar(World w, Vector3d c0) {
        final Vector3d c = new Vector3d(c0);
        final double suelo = c.y - 0.5;
        fx(w, 0, st -> {
            Pulido.particulas(st, FX_POLVO, new Vector3d(c.x, suelo + 0.6, c.z));
            Pulido.particulas(st, FX_POLVO, alrededor(c, 1.4, suelo + 0.3));
        });
        fx(w, 160, st -> {
            Pulido.particulas(st, FX_POLVO, alrededor(c, 1.6, suelo + 0.3));
            Pulido.particulas(st, FX_POLVO_GOLPE, alrededor(c, 1.0, suelo + 0.5));
        });
    }

    private static void destello(World w, Monton m) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean oro = "oro".equals(m.material.clave());
        if (r.nextDouble() > (oro ? 0.5 : 0.22)) {
            return;
        }
        final Vector3d c = m.centro;
        final double suelo = c.y - 0.5;
        fx(w, r.nextInt(0, 900), st -> Pulido.particulas(st, FX_METAL, alrededor(c, 0.7, suelo + 1.2 + 1.0 * ThreadLocalRandom.current().nextDouble())));
    }

    static final class Monton {
        final World mundo;
        final Tipo tipo;
        final Vector3d centro;
        final boolean deVia;
        final List<int[]> bloques = new ArrayList<>();
        int tirones;
        int tironesIniciales;
        Carga carga;
        Materiales.Material material;

        Object[] dar(int n) {
            if (tipo != Tipo.BIOMA) {
                return new Object[]{tipo.item, n * ThreadLocalRandom.current().nextInt(2, 4)};
            }
            if (carga == null) {
                Object[] b = tirarBioma();
                return new Object[]{b[0], n * (int) b[1]};
            }
            return new Object[]{carga.item(), n * ThreadLocalRandom.current().nextInt(carga.min(), Math.max(carga.min(), carga.max()) + 1)};
        }

        String pieza() {
            return material.pieza();
        }

        float escalaPieza() {
            return material.escala() * Ajustes.escalaCarga / 3f;
        }

        boolean madera() {
            return material.madera();
        }

        Monton(World mundo, Tipo tipo, Vector3d centro, boolean deVia) {
            this.mundo = mundo;
            this.tipo = tipo;
            this.centro = centro;
            this.deVia = deVia;
        }

        boolean vivo() {
            return tirones > 0 && !bloques.isEmpty();
        }

        int bloquesEnMundo() {
            int n = 0;
            for (int[] b : bloques) {
                if (Bloques.get(mundo, b[0], b[1], b[2]) == b[3]) {
                    n++;
                }
            }
            return n;
        }

        int quitar(int n) {
            if (!vivo() || n <= 0) {
                return 0;
            }
            if (Ajustes.sabotaje()) {
                return n;
            }
            int quitarN = (bloques.size() + tirones - 1) / tirones;
            tirones--;
            for (int i = 0; i < quitarN && !bloques.isEmpty(); i++) {
                int[] b = bloques.remove(bloques.size() - 1);
                if (Bloques.get(mundo, b[0], b[1], b[2]) == b[3]) {
                    Bloques.set(mundo, b[0], b[1], b[2], 0);
                }
            }
            reaccion(mundo, centro, material, tirones <= 0 || bloques.isEmpty());
            if (tirones <= 0 || bloques.isEmpty()) {
                borrar();
            } else if (!material.mena()) {
                int[] b = bloques.get(0);
                int id = Bloques.id(material.bloque() + Math.min(tirones, 2));
                if (id != 0 && Bloques.get(mundo, b[0], b[1], b[2]) == b[3] && Bloques.set(mundo, b[0], b[1], b[2], id)) {
                    b[3] = id;
                }
            }
            return n;
        }

        void borrar() {
            for (int i = bloques.size() - 1; i >= 0; i--) {
                int[] b = bloques.get(i);
                if (Bloques.get(mundo, b[0], b[1], b[2]) == b[3]) {
                    Bloques.set(mundo, b[0], b[1], b[2], 0);
                }
            }
            bloques.clear();
            tirones = 0;
            List<Monton> l = POR_MUNDO.get(mundo);
            if (l != null) {
                l.remove(this);
            }
        }
    }

    static final Map<World, List<Monton>> POR_MUNDO = new ConcurrentHashMap<>();
    static final Monton SIN_CARGAR = new Monton(null, Tipo.PALOS, new Vector3d(), false);

    private Montones() {
    }

    static List<Monton> de(World w) {
        return POR_MUNDO.computeIfAbsent(w, k -> new CopyOnWriteArrayList<>());
    }

    static Monton crear(World w, Tipo tipo, int x, int z, int yArriba, int yAbajo, boolean deVia) {
        return crear(w, tipo, null, x, z, yArriba, yAbajo, deVia);
    }

    static Monton crear(World w, Tipo tipo, Carga fija, int x, int z, int yArriba, int yAbajo, boolean deVia) {
        int base = Bloques.suelo(w, x, z, yArriba, yAbajo);
        if (base == Integer.MIN_VALUE) {
            return Bloques.get(w, x, Math.max(yAbajo, 1), z) == Bloques.SIN_CARGAR ? SIN_CARGAR : null;
        }
        Map<Long, Integer> techo = new java.util.HashMap<>();
        Monton m = new Monton(w, tipo, new Vector3d(x + 0.5, base + 1.5, z + 0.5), deVia);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (tipo == Tipo.BIOMA) {
            m.carga = fija != null ? fija : elegir(w, x);
        }
        m.material = Materiales.de(m.carga != null ? m.carga.item() : tipo.item);
        if (m.material == null) {
            m.material = Materiales.de(Tipo.ROCAS.item);
        }
        boolean girar = rnd.nextBoolean();
        int sx = rnd.nextBoolean() ? 1 : -1, sz = rnd.nextBoolean() ? 1 : -1;
        boolean mena = m.material.mena();
        for (int[] p : mena ? MENAS : MONTANA) {
            int bx = x + sx * (girar ? p[2] : p[0]), bz = z + sz * (girar ? p[0] : p[2]);
            boolean centro = m.bloques.isEmpty();
            long k = (((long) bx) << 32) ^ (bz & 0xffffffffL);
            int y;
            if (p[1] == 0) {
                int g = Bloques.suelo(w, bx, bz, base + 2, base - 3);
                y = g == Integer.MIN_VALUE ? g : g + 1;
            } else {
                y = techo.containsKey(k) ? techo.get(k) + 1 : Integer.MIN_VALUE;
            }
            int actual = y == Integer.MIN_VALUE ? Bloques.SIN_CARGAR : Bloques.get(w, bx, y, bz);
            int id = Bloques.id(mena ? m.material.bloque() : centro ? m.material.bloque() + 3 : RELLENO);
            if (actual == Bloques.SIN_CARGAR || actual != 0 && Bloques.solido(actual) || id == 0 || !Bloques.set(w, bx, y, bz, id)) {
                if (centro) {
                    return null;
                }
                continue;
            }
            techo.put(k, y);
            m.bloques.add(new int[]{bx, y, bz, id});
        }
        if (m.bloques.isEmpty()) {
            return null;
        }
        m.tirones = Math.min(m.bloques.size(), rnd.nextInt(Ajustes.TIRONES_MIN, Ajustes.TIRONES_MAX + 1));
        m.tironesIniciales = m.tirones;
        de(w).add(m);
        aparecer(w, m.centro, m.material, deVia);
        return m;
    }

    private static int desnivel(World w, int x, int z, int yArriba, int yAbajo) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int[] d : new int[][]{{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            int g = Bloques.suelo(w, x + d[0], z + d[1], yArriba, yAbajo);
            if (g == Integer.MIN_VALUE) {
                return 99;
            }
            lo = Math.min(lo, g);
            hi = Math.max(hi, g);
        }
        return hi - lo;
    }

    static Monton cerca(World w, Vector3d pos, double r) {
        List<Monton> l = POR_MUNDO.get(w);
        if (l == null) {
            return null;
        }
        Monton mejor = null;
        double mejorD = r * r;
        for (Monton m : l) {
            if (!m.vivo()) {
                continue;
            }
            double dx = pos.x - m.centro.x, dz = pos.z - m.centro.z, dy = pos.y - m.centro.y;
            if (dy < -2.5 || dy > 3.5) {
                continue;
            }
            double d = dx * dx + dz * dz;
            if (d <= mejorD) {
                mejorD = d;
                mejor = m;
            }
        }
        return mejor;
    }

    private static final Map<World, Integer> ULTIMO_X = new ConcurrentHashMap<>();
    private static final Map<World, Integer> TX_ANTES = new ConcurrentHashMap<>();
    private static final Map<World, Object> PARTIDA = new ConcurrentHashMap<>();
    private static int lado = 1;

    static void alPaso(World w, AccesoTren.Estado t) {
        Object clave = t.tren() != null ? t.tren() : t.juego();
        if (PARTIDA.get(w) != clave) {
            PARTIDA.put(w, clave);
            TURNOS.remove(w);
            limpiarVia(w);
            ULTIMO_X.remove(w);
            TX_ANTES.remove(w);
        }
        int tx = (int) Math.floor(t.x());
        Integer antes = TX_ANTES.put(w, tx);
        if (antes != null && tx < antes - 60) {
            for (Monton m : de(w)) {
                if (m.deVia && m.centro.x > tx) {
                    if (m.vivo()) {
                        esfumar(w, m.centro);
                    }
                    m.borrar();
                }
            }
            ULTIMO_X.remove(w);
        }
        for (Monton m : de(w)) {
            if (m.deVia && m.centro.x < tx - Ajustes.DETRAS_BORRAR) {
                if (m.vivo()) {
                    esfumar(w, m.centro);
                }
                m.borrar();
            } else if (m.deVia && m.vivo() && m.material != null && m.centro.x > tx - 10 && m.centro.x < tx + 75) {
                if (valioso(m.material)) {
                    destello(w, m);
                }
                if (com.hubsocial.tren.TrenPlugin.falta(m.material.item())) {
                    Vector3d c = m.centro;
                    fx(w, 0, st -> Pulido.particulas(st, "HS_Gancho_Marca", c));
                }
            }
        }
        if (!t.enMarcha() || Mapa.tramo() == 4 || Mapa.tramo() == 5) {
            return;
        }
        if (Mapa.tramo() >= 6) {
            asteroides(w, t, tx);
            return;
        }
        int sep = Math.max(8, Ajustes.separacion);
        int desde = Math.max(ULTIMO_X.getOrDefault(w, Integer.MIN_VALUE / 2) + sep, tx + Ajustes.DELANTE_MIN);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int x = desde; x <= tx + Ajustes.DELANTE_MAX; x += sep) {
            if (x >= t.tunelDesde() - 6 && x <= t.tunelHasta() + 6) {
                ULTIMO_X.put(w, x);
                continue;
            }
            lado = -lado;
            if (com.hubsocial.tren.TrenPlugin.decorado(x, lado)) {
                lado = -lado;
            }
            int xx = x, z = 0, mejor = Integer.MAX_VALUE;
            for (int i = 0; i < 6 && mejor > 0; i++) {
                int px = x + r.nextInt(-5, 6), pz = t.cz() + lado * r.nextInt(Ajustes.LADO_MIN, Ajustes.LADO_MAX + 1);
                int q = desnivel(w, px, pz, t.fy() + 14, t.fy() - 8);
                if (q < mejor) {
                    mejor = q;
                    xx = px;
                    z = pz;
                }
            }
            Tipo bolsa = siguienteTipo(w);
            Tipo tipo = bolsa == Tipo.PALOS && Mapa.tramo() == 0 ? Tipo.ROCAS : bolsa;
            Monton m = crear(w, tipo, xx, z, t.fy() + 14, t.fy() - 8, true);
            if (m == SIN_CARGAR) {
                devolverTipo(w, bolsa);
                return;
            }
            ULTIMO_X.put(w, x);
        }
    }

    static final int AST_Z_MIN = 19, AST_Z_MAX = 27, AST_SEP = 30;

    private static void asteroides(World w, AccesoTren.Estado t, int tx) {
        int desde = Math.max(ULTIMO_X.getOrDefault(w, Integer.MIN_VALUE / 2) + AST_SEP, tx + Ajustes.DELANTE_MIN);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int x = desde; x <= tx + Ajustes.DELANTE_MAX; x += AST_SEP) {
            lado = -lado;
            int xx = x, z = 0, mejor = Integer.MAX_VALUE;
            for (int i = 0; i < 8 && mejor > 0; i++) {
                int px = x + r.nextInt(-8, 9), pz = t.cz() + lado * r.nextInt(AST_Z_MIN, AST_Z_MAX + 1);
                if (Bloques.get(w, px, t.fy() + 16, pz) != 0) {
                    continue;
                }
                int q = desnivel(w, px, pz, t.fy() + 16, t.fy() - 26);
                if (q < mejor) {
                    mejor = q;
                    xx = px;
                    z = pz;
                }
            }
            if (mejor > 2) {
                ULTIMO_X.put(w, x);
                continue;
            }
            Monton m = crear(w, Tipo.BIOMA, xx, z, t.fy() + 16, t.fy() - 26, true);
            if (m == SIN_CARGAR) {
                return;
            }
            ULTIMO_X.put(w, x);
        }
    }

    private static final Map<World, java.util.ArrayDeque<Tipo>> BOLSA = new ConcurrentHashMap<>();
    private static final Tipo[] BOLSA_LLENA = {Tipo.BIOMA, Tipo.BIOMA, Tipo.BIOMA, Tipo.BIOMA, Tipo.PALOS, Tipo.PALOS, Tipo.PALOS,
            Tipo.ROCAS, Tipo.ROCAS, Tipo.ROCAS};

    private static Tipo siguienteTipo(World w) {
        java.util.ArrayDeque<Tipo> b = BOLSA.computeIfAbsent(w, k -> new java.util.ArrayDeque<>());
        if (b.isEmpty()) {
            List<Tipo> l = new ArrayList<>(List.of(BOLSA_LLENA));
            java.util.Collections.shuffle(l, ThreadLocalRandom.current());
            b.addAll(l);
        }
        return b.poll();
    }

    private static void devolverTipo(World w, Tipo t) {
        java.util.ArrayDeque<Tipo> b = BOLSA.get(w);
        if (b != null) {
            b.addFirst(t);
        }
    }

    static void olvidar() {
        POR_MUNDO.keySet().removeIf(Gancho::muerto);
        ULTIMO_X.keySet().removeIf(Gancho::muerto);
        PARTIDA.keySet().removeIf(Gancho::muerto);
        BOLSA.keySet().removeIf(Gancho::muerto);
        TURNOS.keySet().removeIf(Gancho::muerto);
        TX_ANTES.keySet().removeIf(Gancho::muerto);
    }

    static void finDePartida(World w) {
        if (PARTIDA.remove(w) != null) {
            limpiarVia(w);
            ULTIMO_X.remove(w);
            TX_ANTES.remove(w);
        }
    }

    private static void limpiarVia(World w) {
        for (Monton m : de(w)) {
            if (m.deVia) {
                m.borrar();
            }
        }
    }

    static int vivos(World w) {
        List<Monton> l = POR_MUNDO.get(w);
        return l == null ? 0 : l.size();
    }
}
