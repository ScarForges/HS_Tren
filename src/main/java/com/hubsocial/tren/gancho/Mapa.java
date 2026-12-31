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
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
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
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.joml.Vector3d;

final class Mapa {
    static final String BLOQUE = "HS_Gancho_MesaMapa", LADO = "HS_Gancho_MesaMapa_Lado";
    static final String MODELO_MESA = "Blocks/HS_Gancho/HS_Gancho_MesaMapa.blockymodel";
    static volatile int CELDA_X = -1, CELDA_Z = -1;
    static final double CERCA = 5, LEJOS = 7, MANUAL_S = 20, PULSO_S = 0.25;
    static final boolean MAQUETA = false;
    static final double BAJO = 26 / 32.0, ALTO = 33 / 32.0, VIA_B = 12 / 32.0, VIA_A = -3 / 32.0, VIA_X = 28 / 32.0, SOBRE_VIA = 2 / 32.0;
    static final double X0 = -0.76, PASO = 0.335, Z_B = 0.17, Z_A = -0.265;
    static final float ESC_BIOMA = 0.46f, ESC_TREN = 0.45f, ESC_GRANDE = 0.72f, ESC_CARTEL = 0.5f;
    static final double GRANDE_Y = MAQUETA ? 1.42 : 1.7, CARTEL_Y = MAQUETA ? 2.06 : 2.5, PIDE = 0.2;

    private static final String USO_NULO = "Root_Carry_Dropped_Block", PISTA = "hsgancho.interactionHints.mapa_";
    private static final Map<String, double[]> MEDIDA = Map.ofEntries(
            Map.entry("Ingredient_Fibre", new double[]{0.813, 0.000, 0.047, -0.125}),
            Map.entry("Ingredient_Stick", new double[]{0.312, 0.008, 0.031, -0.002}),
            Map.entry("Rubble_Stone", new double[]{0.451, -0.001, 0.049, 0.012}),
            Map.entry("Tool_Pickaxe_Crude", new double[]{1.023, 0.000, 0.512, 0.000}),
            Map.entry("Tool_Pickaxe_Copper", new double[]{1.023, 0.000, 0.512, 0.000}),
            Map.entry("Food_Fish_Raw", new double[]{0.797, 0.028, 0.084, -0.063}),
            Map.entry("Tool_Hatchet_Crude", new double[]{0.936, 0.000, 0.468, 0.044}),
            Map.entry("Wood_Oak_Trunk", new double[]{0.500, 0.000, 0.125, 0.000}),
            Map.entry("Ingredient_Charcoal", new double[]{0.477, -0.012, 0.051, -0.024}),
            Map.entry("Ingredient_Leather_Light", new double[]{0.607, 0.015, 0.205, 0.073}),
            Map.entry("Ingredient_Tree_Sap", new double[]{0.250, 0.000, 0.000, 0.000}),
            Map.entry("Food_Wildmeat_Cooked", new double[]{0.777, -0.005, 0.138, -0.026}),
            Map.entry("Ingredient_Bar_Copper", new double[]{0.406, 0.000, 0.047, 0.000}),
            Map.entry("Weapon_Sword_Copper", new double[]{1.274, 0.001, 0.645, 0.000}),
            Map.entry("Weapon_Shortbow_Copper", new double[]{1.200, 0.000, 0.600, 0.000}),
            Map.entry("Weapon_Shield_Copper", new double[]{0.972, -0.039, 0.487, 0.019}),
            Map.entry("Armor_Copper_Chest", new double[]{0.935, 0.008, 0.060, 0.002}),
            Map.entry("Ingredient_Bar_Iron", new double[]{0.406, 0.000, 0.047, 0.000}),
            Map.entry("Ingredient_Bar_Silver", new double[]{0.406, 0.000, 0.047, 0.000}),
            Map.entry("Armor_Iron_Head", new double[]{0.547, 0.000, 0.289, 0.016}),
            Map.entry("Armor_Iron_Chest", new double[]{0.935, 0.008, 0.060, 0.002}),
            Map.entry("Ingredient_Bar_Adamantite", new double[]{0.406, 0.000, 0.047, 0.000}),
            Map.entry("Ingredient_Bar_Gold", new double[]{0.406, 0.000, 0.047, 0.000}),
            Map.entry("Ingredient_Bar_Cobalt", new double[]{0.406, 0.000, 0.047, 0.000}));

    record Pedido(String item, int cantidad, String nombre) {
    }

    static final Map<World, Escena> ESCENAS = new ConcurrentHashMap<>();
    private static final Map<UUID, Escena> USABLES = new ConcurrentHashMap<>();

    static final class Bioma {
        Ref<EntityStore> ref;
        UUID id;
        String tinte;
        float esc = 0.02f;
    }

    static final class Escena {
        final World w;
        final Bioma[] biomas;
        final List<Ref<EntityStore>> pide = new ArrayList<>();
        final List<Pedido> faltan = new ArrayList<>();
        final String[] pideModelo = new String[4];
        Ref<EntityStore> tren, grande, cartel;
        String texto = "";
        int elegido = -1, tramo = -1;
        double t, eligio = -99, cartelDesde, revisado = -9, llego = -9, yawTren = Double.NaN, rec = Double.NaN, textoDesde = -9;
        final double[] pideDesde = {-9, -9, -9, -9};
        Vector3d base;

        Escena(World w) {
            this.w = w;
            biomas = new Bioma[cuantos()];
        }
    }
    private static Object tramosArr;
    private static Object[] original;
    private static Method mMundo, mNombre, mZona, mArosNave;
    private static Pedido[][] pedidos;
    private static Pedido[] pedidosNave;
    static int[] frontera;
    private static Map<?, ?> entregado;
    private static Field fTramo, fNumero;
    private static Object partida;
    static volatile int numeroVisto = Integer.MIN_VALUE;
    static volatile String fallo = "";

    private Mapa() {
    }

    static synchronized boolean preparar() {
        if (original != null) {
            return true;
        }
        try {
            ClassLoader cl = AccesoTren.cargadorTren();
            Class<?> cTramos = Class.forName("com.hubsocial.tren.Tramos", true, cl);
            Class<?> cTramo = Class.forName("com.hubsocial.tren.Tramos$Tramo", true, cl);
            Class<?> cPartida = Class.forName("com.hubsocial.tren.Partida", true, cl);
            tramosArr = abrir(cTramos.getDeclaredField("TRAMOS")).get(null);
            mMundo = abrir(cTramo.getDeclaredMethod("mundo"));
            mNombre = abrir(cTramo.getDeclaredMethod("nombre"));
            try {
                mZona = abrir(cTramos.getDeclaredMethod("zona", int.class));
            } catch (Throwable sinZona) {
                mZona = null;
            }
            partida = abrir(cPartida.getDeclaredField("P")).get(null);
            fTramo = abrir(cPartida.getDeclaredField("tramo"));
            fNumero = abrir(cPartida.getDeclaredField("numero"));
            int n = Array.getLength(tramosArr);
            frontera = (int[]) abrir(cTramos.getDeclaredField("FRONTERA")).get(null);
            entregado = (Map<?, ?>) abrir(cPartida.getDeclaredField("entregado")).get(partida);
            pedidos = new Pedido[n][];
            for (int i = 0; i < n; i++) {
                Object enc = abrir(cTramo.getDeclaredMethod("encargo")).invoke(Array.get(tramosArr, i));
                pedidos[i] = new Pedido[Array.getLength(enc)];
                for (int k = 0; k < pedidos[i].length; k++) {
                    Object o = Array.get(enc, k);
                    Class<?> c = o.getClass();
                    pedidos[i][k] = new Pedido((String) abrir(c.getDeclaredMethod("item")).invoke(o),
                            (Integer) abrir(c.getDeclaredMethod("cantidad")).invoke(o), (String) abrir(c.getDeclaredMethod("nombre")).invoke(o));
                }
            }
            original = new Object[n];
            for (int i = 0; i < n; i++) {
                original[i] = Array.get(tramosArr, i);
            }
            try {
                Class<?> cAros = Class.forName("com.hubsocial.tren.Aros", true, cl);
                mArosNave = abrir(cAros.getDeclaredMethod("encargoNave"));
                Object pNave = abrir(cAros.getDeclaredField("PEDIDOS")).get(null);
                int ln = Array.getLength(pNave);
                pedidosNave = new Pedido[ln];
                for (int k = 0; k < ln; k++) {
                    Object o = Array.get(pNave, k);
                    Class<?> c = o.getClass();
                    pedidosNave[k] = new Pedido((String) abrir(c.getDeclaredMethod("item")).invoke(o),
                            (Integer) abrir(c.getDeclaredMethod("cantidad")).invoke(o), (String) abrir(c.getDeclaredMethod("nombre")).invoke(o));
                }
            } catch (Throwable sinAros) {
                mArosNave = null;
                pedidosNave = null;
            }
            numeroVisto = fNumero.getInt(partida);
            Bloques.log("[HS_TrenGancho] mapa: " + n + " tramos en HS_Tren: " + String.join(", ", nombres()));
            return true;
        } catch (Throwable t) {
            fallo = String.valueOf(t);
            Bloques.aviso("[HS_TrenGancho] No se pudieron leer los tramos de HS_Tren", t);
            return false;
        }
    }

    private static <T extends java.lang.reflect.AccessibleObject> T abrir(T o) {
        o.setAccessible(true);
        return o;
    }

    static int cuantos() {
        return original == null ? 0 : Math.min(original.length, 10);
    }

    static String mundoDe(Object tramo) {
        try {
            return (String) mMundo.invoke(tramo);
        } catch (Throwable t) {
            return "?";
        }
    }

    static String nombreDe(int i) {
        try {
            return (String) mNombre.invoke(original[i]);
        } catch (Throwable t) {
            return "?";
        }
    }

    static int zonaDe(int i) {
        try {
            if (mZona != null) {
                return (Integer) mZona.invoke(null, i);
            }
        } catch (Throwable t) {
        }
        return cuantos() == 7 ? (i < 4 ? 1 : i < 6 ? 2 : 3) : 0;
    }

    static String[] nombres() {
        String[] r = new String[original.length];
        for (int i = 0; i < r.length; i++) {
            r[i] = nombreDe(i) + " (" + mundoDe(original[i]) + ")";
        }
        return r;
    }

    private static String sufijo(int i) {
        String m = mundoDe(original[i]);
        return m.startsWith("HS_Tren_") ? m.substring(8) : m;
    }

    static String modelo(int i) {
        return "HS_Gancho_Bioma_" + sufijo(i);
    }

    static int tramo() {
        try {
            return fTramo.getInt(partida);
        } catch (Throwable t) {
            return 0;
        }
    }

    static int actual() {
        return Math.max(0, Math.min(tramo(), cuantos() - 1));
    }

    private static Pedido[] pedidosDe(int i) {
        if (pedidosNave != null && mArosNave != null && i == pedidos.length - 1) {
            try {
                if (Boolean.TRUE.equals(mArosNave.invoke(null))) {
                    return pedidosNave;
                }
            } catch (Throwable ignorado) {
            }
        }
        return pedidos[i];
    }

    static List<Pedido> faltan(int i) {
        List<Pedido> r = new ArrayList<>();
        int t = tramo();
        for (Pedido p : pedidosDe(i)) {
            if (i > t || i == t && dado(p) < p.cantidad()) {
                r.add(p);
            }
        }
        return r;
    }

    private static int dado(Pedido p) {
        return entregado.get(p.item()) instanceof Integer n ? n : 0;
    }

    static String info(int i) {
        return info(i, T.ES);
    }

    static String info(int i, String idioma) {
        int t = tramo();
        StringBuilder enc = new StringBuilder();
        int linea = 6;
        for (Pedido p : pedidosDe(i)) {
            String q = T.oDefecto(idioma, "hstren.item." + p.item(), p.nombre()) + " " + (i == t ? Math.min(dado(p), p.cantidad()) + "/" : "") + p.cantidad();
            boolean salto = linea + 3 + q.length() > ANCHO_LINEA;
            enc.append(enc.length() == 0 ? "" : salto ? " \n " : " · ").append(q);
            linea = salto ? q.length() : linea + 3 + q.length();
        }
        return infoDe(zonaDe(i), i, t, T.oDefecto(idioma, "hstren.tramo." + i, nombreDe(i)), enc.toString(),
                T.resolver(MejorasTren.abiertosEn(i), idioma), i == cuantos() - 1, idioma);
    }

    static java.util.function.ToIntFunction<String> medidor = TrenCubi::lineasSinTope;
    static final int LINEAS_PLACA = 3, LARGO_RESERVA = 88, ANCHO_LINEA = 47;

    static boolean cabe(String s) {
        int n = medidor.applyAsInt(s);
        return n < 0 ? s.length() <= LARGO_RESERVA : n <= LINEAS_PLACA;
    }

    static String infoDe(int i, int t, String nombre, String encargo, String abre, boolean ultimo) {
        return infoDe(0, i, t, nombre, encargo, abre, ultimo, T.ES);
    }

    static String infoDe(int zona, int i, int t, String nombre, String encargo, String abre, boolean ultimo, String idioma) {
        String estado = i < t ? T.enIdioma(idioma, "hsgancho.mapa.pasado") : i == t ? T.enIdioma(idioma, "hsgancho.mapa.aqui")
                : i == t + 1 ? T.enIdioma(idioma, "hsgancho.mapa.siguiente") : T.enIdioma(idioma, "hsgancho.mapa.faltan", "n", i - t);
        String cab = (i + 1) + ". " + nombre + " · " + estado;
        String z = zona >= 1 && zona <= 3 ? T.enIdioma(idioma, "hsgancho.mapa.zona", "z", zona, "cab", cab) : cab;
        boolean sinEnc = encargo == null || encargo.isEmpty();
        String cal = sinEnc ? "" : i < t ? " \n " + T.enIdioma(idioma, "hsgancho.mapa.completa") : " \n " + T.enIdioma(idioma, "hsgancho.mapa.pide", "encargo", encargo);
        String sola = sinEnc || i < t ? cal : " \n " + encargo;
        String ab = abre == null || abre.isEmpty() ? "" : " \n " + T.enIdioma(idioma, "hsgancho.mapa.abre", "abre", abre);
        String fin = ultimo ? " \n " + T.enIdioma(idioma, "hsgancho.mapa.final") : "";
        for (String o : new String[]{z + cal + ab + fin, z + cal + ab, z + cal + fin, z + cal, cab + cal + ab + fin, cab + cal + ab, cab + cal + fin,
                cab + cal, z + sola, cab + sola, z + ab, cab + ab, z, cab}) {
            if (cabe(o)) {
                return o;
            }
        }
        return cab;
    }

    static synchronized void alSegundo() {
        if (!preparar()) {
            return;
        }
        try {
            numeroVisto = fNumero.getInt(partida);
        } catch (Throwable t) {
            fallo = String.valueOf(t);
        }
    }

    static boolean activa() {
        return !ESCENAS.isEmpty();
    }

    static Vector3d base(World w) {
        Vector3d e = TrenMesa.esquinaMapa(w);
        return e == null ? null : new Vector3d(e).add(0, 0, 0.5);
    }

    static double[] sitio(int i) {
        return i < 5 ? new double[]{X0 + PASO * i, BAJO, Z_B} : new double[]{X0 + PASO * (9 - i), ALTO, Z_A};
    }

    static double recorrido(double x) {
        int t = actual();
        double a = t == 0 ? 0 : frontera[t - 1], b = frontera[t];
        return t + Math.max(0, Math.min(1, (x - a) / (b - a)));
    }

    static double[] enVia(double r) {
        if (r <= 4.5) {
            return new double[]{Math.max(-0.85, X0 + PASO * (r - 0.5)), BAJO, VIA_B, 0};
        }
        double ult = X0 + PASO * 4;
        if (r >= 5.5) {
            return new double[]{ult - PASO * (r - 5.5), ALTO, VIA_A, Math.PI};
        }
        double recta = VIA_X - ult, cuesta = VIA_B - VIA_A, d = (r - 4.5) * (2 * recta + cuesta);
        if (d < recta) {
            return new double[]{ult + d, BAJO, VIA_B, 0};
        }
        if (d < recta + cuesta) {
            double u = (d - recta) / cuesta;
            return new double[]{VIA_X, BAJO + (ALTO - BAJO) * u, VIA_B - cuesta * u, Math.PI / 2};
        }
        return new double[]{VIA_X - (d - recta - cuesta), ALTO, VIA_A, Math.PI};
    }

    static void siguiente(World w) {
        Escena e = ESCENAS.get(w);
        if (e != null && e.elegido >= 0 && e.biomas.length > 0) {
            elegir(e, (e.elegido + 1) % e.biomas.length);
        }
    }

    static void alPulsar(Escena e, UUID id) {
        for (int i = 0; ESCENAS.get(e.w) == e && i < e.biomas.length; i++) {
            if (e.biomas[i] != null && id.equals(e.biomas[i].id)) {
                elegir(e, i);
                return;
            }
        }
    }

    private static void elegir(Escena e, int i) {
        if (e.t - e.eligio < PULSO_S) {
            return;
        }
        e.eligio = e.t;
        mostrar(e, i);
        Pulido.sonido3d(e.w.getEntityStore().getStore(), Pulido.SND_COGER, new Vector3d(e.base).add(0, GRANDE_Y, 0));
    }

    private static void mostrar(Escena e, int i) {
        if (i != e.elegido) {
            e.elegido = i;
            e.cartelDesde = e.t;
            e.revisado = -9;
            if (MAQUETA) {
                Modelos.cambiarModelo(e.w.getEntityStore().getStore(), e.grande, modelo(i));
            }
        }
    }

    static void alUsar(Store<EntityStore> st, UseBlockEvent.Pre ev) {
        ev.setCancelled(true);
        World w = st.getExternalData().getWorld();
        w.execute(() -> siguiente(w));
    }

    static void procesar(World w, double dt) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        Escena e = ESCENAS.get(w);
        Vector3d b = cuantos() == 0 ? null : base(w);
        if (b == null || Yunque.masCerca(st, w, b, e == null ? CERCA : LEJOS) == null) {
            quitar(w);
            return;
        }
        paso(w, st, b, dt);
    }

    static Escena paso(World w, Store<EntityStore> st, Vector3d b, double dt) {
        Escena e = ESCENAS.get(w);
        if (e == null) {
            e = new Escena(w);
            e.base = b;
            e.tramo = actual();
            ESCENAS.put(w, e);
            Pulido.sonido3d(st, Pulido.SND_ABRIR_MAPA, b);
        }
        e.t += dt;
        if (e.tramo != actual()) {
            int viejo = e.tramo;
            e.tramo = actual();
            e.llego = e.t;
            if (e.elegido == viejo) {
                e.elegido = -1;
            }
            e.eligio = -99;
            e.revisado = -9;
            double[] s = sitio(e.tramo), o = sitio(Math.max(0, Math.min(viejo, 9)));
            Vector3d celeb = MAQUETA ? new Vector3d(b).add(s[0], s[1] + 0.2, s[2]) : new Vector3d(b).add(0, CARTEL_Y - 0.25, -0.1);
            Pulido.particulas(st, Mesa.PARTICULAS_MEJORA, celeb);
            Pulido.particulas(st, Pulido.FX_CHISPAS, new Vector3d(celeb).add(0, 0.08, 0));
            if (MAQUETA && viejo >= 0 && viejo != e.tramo) {
                Pulido.particulas(st, Pulido.FX_ENCAJE, new Vector3d(b).add(o[0], o[1] + 0.1, o[2]));
            }
            Pulido.sonido3d(st, Pulido.SND_ENCAJE, celeb);
        }
        if (e.elegido < 0 || e.t - e.eligio > MANUAL_S) {
            mostrar(e, e.tramo);
        }
        crear(e, st);
        if (e.t - e.revisado >= 0.25) {
            e.revisado = e.t;
            revisar(e, st);
        }
        return e;
    }

    private static void crear(Escena e, Store<EntityStore> st) {
        for (int i = 0; MAQUETA && i < e.biomas.length; i++) {
            Bioma p = e.biomas[i] == null ? e.biomas[i] = new Bioma() : e.biomas[i];
            if (p.ref == null || !p.ref.isValid()) {
                if (p.id != null) {
                    USABLES.remove(p.id);
                }
                p.tinte = null;
                p.id = UUID.randomUUID();
                USABLES.put(p.id, e);
                p.ref = usable(e, st, p, i);
            }
        }
        if (MAQUETA && (e.tren == null || !e.tren.isValid())) {
            e.tren = Modelos.crear(st, "HS_Gancho_Mapa_Tren", e.base, 0f, 0f, 0.01f, true);
        }
        if (MAQUETA && (e.grande == null || !e.grande.isValid())) {
            e.grande = Modelos.crear(st, modelo(e.elegido), e.base, 0f, 0f, 0.01f, true);
        }
        while (e.pide.size() < e.pideModelo.length) {
            e.pide.add(Modelos.crear(st, Mejoras.PALO, e.base, 0f, 0f, 0.01f, true));
        }
        if ((e.cartel == null || !e.cartel.isValid()) && !e.texto.isEmpty()) {
            e.cartel = Pulido.crearRotulo(st, e.texto, e.base, 0, ESC_CARTEL);
        }
    }

    private static Ref<EntityStore> usable(Escena e, Store<EntityStore> st, Bioma p, int i) {
        ModelAsset a = ModelAsset.getAssetMap().getAsset(modelo(i));
        if (a == null) {
            Pulido.aviso1("mapa-" + i, "Falta el modelo " + modelo(i));
            return null;
        }
        try {
            Holder<EntityStore> h = st.getRegistry().newHolder();
            h.addComponent(NetworkId.getComponentType(), new NetworkId(st.getExternalData().takeNextNetworkId()));
            h.addComponent(TransformComponent.getComponentType(), new TransformComponent(new Vector3d(e.base), new Rotation3f(0f, 0f, 0f)));
            Model m = Model.createScaledModel(a, 1f).copyWithBoundingBox(new Box(-0.35, 0, -0.3, 0.35, 0.6, 0.3));
            h.addComponent(ModelComponent.getComponentType(), new ModelComponent(m));
            h.addComponent(BoundingBox.getComponentType(), new BoundingBox(m.getBoundingBox()));
            h.addComponent(EntityScaleComponent.getComponentType(), new EntityScaleComponent(p.esc));
            h.addComponent(UUIDComponent.getComponentType(), new UUIDComponent(p.id));
            h.ensureComponent(Interactable.getComponentType());
            Interactions u = new Interactions(Map.of(InteractionType.Use, USO_NULO));
            u.setInteractionHint(PISTA + sufijo(i));
            h.addComponent(Interactions.getComponentType(), u);
            h.addComponent(EntityStore.REGISTRY.getNonSerializedComponentType(), NonSerialized.get());
            return st.addEntity(h, AddReason.SPAWN);
        } catch (Throwable t) {
            Pulido.aviso1("mapa-crear", "No se pudo crear un bioma del mapa: " + t);
            return null;
        }
    }

    private static void revisar(Escena e, Store<EntityStore> st) {
        for (int i = 0; i < e.biomas.length; i++) {
            Bioma p = e.biomas[i];
            if (p == null) {
                continue;
            }
            String q = i == e.elegido ? Pulido.RESALTADO : i > e.tramo + 1 ? Pulido.BLOQUEADO : i < e.tramo ? Pulido.HECHO : null;
            if (!Objects.equals(q, p.tinte)) {
                if (p.tinte != null) {
                    Pulido.tinte(st, p.ref, p.tinte, false);
                }
                if (q != null) {
                    Pulido.tinte(st, p.ref, q, true);
                }
                p.tinte = q;
            }
        }
        e.faltan.clear();
        e.faltan.addAll(faltan(e.elegido));
        for (int k = 0; k < e.pideModelo.length; k++) {
            String m = k < e.faltan.size() && MEDIDA.containsKey(e.faltan.get(k).item()) ? "HS_Gancho_Pide_" + e.faltan.get(k).item() : null;
            if (m != null && !m.equals(e.pideModelo[k])) {
                Modelos.cambiarModelo(st, e.pide.get(k), m);
                e.pideDesde[k] = e.t;
            }
            e.pideModelo[k] = m;
        }
        String t = info(e.elegido, T.idiomaMundo(e.w));
        if (!t.equals(e.texto)) {
            if (!e.texto.isEmpty()) {
                e.textoDesde = e.t;
            }
            e.texto = t;
            Pulido.cambiarRotulo(st, e.cartel, t);
        }
    }

    static void arrastrar(Store<EntityStore> st, World w, double dt) {
        Escena e = ESCENAS.get(w);
        Vector3d b = e == null ? null : base(w);
        if (b == null) {
            return;
        }
        e.base = b;
        double k = 1 - Math.exp(-dt * 10), q = e.t - e.cartelDesde;
        for (int i = 0; i < e.biomas.length; i++) {
            Bioma p = e.biomas[i];
            if (p == null || p.ref == null || !p.ref.isValid()) {
                continue;
            }
            boolean aqui = i == e.tramo;
            double[] s = sitio(i);
            double meta = ESC_BIOMA * (aqui ? 1.1 + 0.03 * Math.sin(e.t * 2.6) : 1), sale0 = e.t - 0.05 * i;
            if (sale0 > 0 && sale0 < 0.3) {
                p.esc = (float) (meta * Pulido.pop((long) (sale0 * 1000), true));
            } else if (sale0 >= 0.3) {
                p.esc += (float) ((meta - p.esc) * k);
            }
            double dy = aqui ? 0.02 * Math.abs(Math.sin(e.t * 2.6)) : i == e.tramo + 1 ? 0.012 * (1 + Math.sin(e.t * 1.8)) : 0, u = (e.t - e.llego) / 0.7;
            if (aqui && u < 1) {
                dy += 0.3 * Math.sin(Math.PI * u);
            }
            Yunque.poner(st, p.ref, b, s[0], s[1] + dy, s[2], 0, Math.PI, p.esc);
        }
        double objetivo = recorrido(b.x);
        e.rec = Double.isNaN(e.rec) ? objetivo : e.rec + (objetivo - e.rec) * (1 - Math.exp(-dt * 3.5));
        double[] v = enVia(e.rec);
        e.yawTren = Double.isNaN(e.yawTren) ? v[3] : e.yawTren + (v[3] - e.yawTren) * k;
        Yunque.poner(st, e.tren, b, v[0], v[1] + SOBRE_VIA + 0.003 * Math.sin(e.t * 22), v[2], 0, Math.PI * 1.5 + e.yawTren, ESC_TREN * Math.min(1, e.t / 0.4));
        double sale = Pulido.pop((long) (q * 1000), e.t < 0.3) * Pulido.pop((long) ((e.t - e.textoDesde) * 1000), false);
        Yunque.poner(st, e.grande, b, 0, GRANDE_Y + 0.015 * Math.sin(e.t * 1.6) - 0.35 * (1 - Math.min(1, q / 0.16)), -0.05, 0,
                Math.PI + 0.5 * Math.sin(e.t * 0.7), ESC_GRANDE * sale * Math.min(1, 0.3 + q / 0.16));
        int n = Math.min(e.faltan.size(), e.pide.size());
        for (int i = 0; i < e.pide.size(); i++) {
            double[] m = e.pideModelo[i] == null || i >= n ? null : MEDIDA.get(e.faltan.get(i).item());
            if (m == null) {
                Yunque.poner(st, e.pide.get(i), b, 0, GRANDE_Y, -0.05, 0, 0, 0.01);
                continue;
            }
            double esc = PIDE / m[0] * Math.max(0.03, Pulido.pop((long) (Math.min(q - 0.08 * i, e.t - e.pideDesde[i % 4] - 0.05 * i) * 1000), true)), x = (i % 2 == 0 ? -1 : 1) * (0.42 + 0.25 * (i / 2));
            double y = GRANDE_Y + 0.17 + 0.02 * Math.sin(e.t * 2 + i * 1.7);
            Yunque.poner(st, e.pide.get(i), b, x, y - m[2] * esc, 0.02, 0, Math.PI + 0.6 + 0.5 * Math.sin(e.t * 0.9 + i), esc);
        }
        Yunque.poner(st, e.cartel, b, 0, CARTEL_Y, -0.1, 0, Math.PI, ESC_CARTEL * sale);
    }

    static void quitar(World w) {
        Escena e = ESCENAS.remove(w);
        if (e == null) {
            return;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        for (Bioma p : e.biomas) {
            if (p != null) {
                USABLES.remove(p.id);
                Modelos.quitar(st, p.ref);
            }
        }
        e.pide.forEach(r -> Modelos.quitar(st, r));
        Modelos.quitar(st, e.tren);
        Modelos.quitar(st, e.grande);
        Modelos.quitar(st, e.cartel);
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
            if (e != null) {
                ev.setCancelled(true);
                UUID id = u.getUuid();
                e.w.execute(() -> alPulsar(e, id));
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
