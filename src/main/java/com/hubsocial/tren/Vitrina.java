package com.hubsocial.tren;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.ParticleUtil;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Vitrina {
    static final String PREFIJO = "HS_Tren_Util_Vit_", PISTA = "hstren.interactionHints.fabricar", PISTA_OBJ = "hstren.interactionHints.recoger";
    static final String GANCHO = "HS_Gancho_Mesa";
    static final Set<String> MESAS = Set.of();
    static final Set<String> VIEJAS = Set.of("HS_Tren_Mesa_Taller", "HS_Tren_Mesa_Forja", "HS_Tren_Mesa_Fundicion", "HS_Tren_Mesa_Armeria");
    static final double CERCA = 6.0, TALLA = 0.48, TALLA_OBJ = 0.85, PASO_X = 0.62, Y_OBJ = 2.0, Y_PIEZA = 1.35, FUERA = 0.5, CAJA = 0.4,
            TOLERANCIA = 0.5;
    static final long AVISO_MS = 3500, LEJOS_MS = 20_000, ENTRA_MS = 380, ESCALON_MS = 60, CIERRE_MS = 480, VUELO_MS = 560, NO_MS = 380,
            HECHO_MS = 420, CEREMONIA_MS = 900;
    static final String SND_NO = "HS_Tren_SFX_No", SND_ABRIR = "HS_Tren_SFX_Abre", SND_CERRAR = "HS_Tren_SFX_Cierra",
            SND_ECHAR = "HS_Tren_SFX_Echa", SND_GOLPE = "HS_Tren_SFX_Hierro", SND_MEJORA = "HS_Tren_SFX_Mejora",
            FX_GOLPE = "Block_Hit_Metal", FX_POLVO = "Block_Land_Hard_Dust", FX_MEJORA = "Upgrade_Celebration";
    static final float ESC_CARTEL = 0.5f;

    record Cadena(String clave, String mesa, String[] tiers) {
    }

    static final Cadena[] CADENAS = {
            new Cadena("espada", GANCHO, tiers("Weapon_Sword_", "Crude", "Copper", "Iron", "Adamantite")),
            new Cadena("arco", GANCHO, tiers("Weapon_Shortbow_", "Crude", "Copper", "Iron", "Adamantite")),
            new Cadena("casco", "HS_Tren_Mesa_Armeria", armadura("Head")),
            new Cadena("peto", "HS_Tren_Mesa_Armeria", armadura("Chest")),
            new Cadena("guantes", "HS_Tren_Mesa_Armeria", armadura("Hands")),
            new Cadena("grebas", "HS_Tren_Mesa_Armeria", armadura("Legs")),
    };
    static final String[] DE_SALIDA = {"espada", "arco"};

    static final int ARM = 100;
    static final String[] ARM_PIEZA = {"Head", "Chest", "Hands", "Legs"}, ARM_TIER = {"Wood", "Copper", "Iron", "Adamantite"};
    static final String[] ARM_CADENA = {"casco", "peto", "guantes", "grebas"};
    static final double FACTOR_SET = 0.25;

    private static String[] tiers(String base, String... t) {
        String[] r = new String[t.length];
        for (int i = 0; i < t.length; i++) {
            r[i] = base + t[i];
        }
        return r;
    }

    private static String[] armadura(String pieza) {
        return tiers("Armor_", "Wood_" + pieza, "Copper_" + pieza, "Iron_" + pieza, "Adamantite_" + pieza);
    }

    static String base(String id) {
        return id != null && id.startsWith("HS_Tren_R_") ? id.substring("HS_Tren_R_".length()) : id;
    }

    static int[] tierDe(String id) {
        String b = base(id);
        if (b == null) {
            return null;
        }
        for (int c = 0; c < CADENAS.length; c++) {
            String[] t = CADENAS[c].tiers();
            for (int k = 0; k < t.length; k++) {
                if (t[k].equals(b)) {
                    return new int[]{c, k};
                }
            }
        }
        return null;
    }

    static boolean esMejora(String id) {
        return id != null && (id.startsWith("Tool_") || id.startsWith("Weapon_") || id.startsWith("Armor_")) && tierDe(id) != null;
    }

    private static final Map<String, List<MaterialQuantity>> COSTE = new ConcurrentHashMap<>();

    static List<MaterialQuantity> coste(String item) {
        List<MaterialQuantity> l = COSTE.get(item);
        if (l != null) {
            return l;
        }
        l = List.of();
        try {
            for (var en : CraftingRecipe.getAssetMap().getAssetMap().entrySet()) {
                CraftingRecipe rec = en.getValue();
                MaterialQuantity out = rec == null ? null : rec.getPrimaryOutput();
                if (out == null || out.getItemId() == null || rec.getInput() == null || !item.equals(base(out.getItemId()))) {
                    continue;
                }
                List<MaterialQuantity> c = new ArrayList<>();
                for (MaterialQuantity mq : rec.getInput()) {
                    if (mq != null && mq.getQuantity() > 0 && tierDe(mq.getItemId()) == null) {
                        c.add(mq);
                    }
                }
                if (!c.isEmpty()) {
                    boolean nuestra = String.valueOf(en.getKey()).contains("HS_Tren_R_");
                    if (nuestra || l.isEmpty()) {
                        l = List.copyOf(c);
                    }
                    if (nuestra) {
                        break;
                    }
                }
            }
        } catch (Throwable t) {
            Entidades.aviso1("vit-coste", "Mejora: no se pudo leer la receta de " + item + ": " + t);
        }
        if (!l.isEmpty()) {
            COSTE.put(item, l);
        } else {
            Entidades.aviso1("vit-coste-" + item, "Mejora: sin receta HS_Tren_R_" + item + " (no se puede mejorar a el)");
        }
        return l;
    }

    static final class Pieza {
        Vit v;
        int i;
        boolean obj;
        MaterialQuantity mq;
        String modelo;
        Entidades.Ent e;
        double esc, cy;
        volatile boolean puede, mira;
        Boolean tinte;
        volatile long noDesde = -1, hechoDesde = -1;
        long reTenir;
    }

    static final class Vuelo {
        Entidades.Ent e;
        Vector3d desde;
        Ref<EntityStore> jugador;
        boolean haciaMesa;
        long t0;
        double esc, cy;
    }

    static final class Vit {
        World w;
        String bloque;
        double bx, bz, lado;
        final List<Pieza> piezas = new ArrayList<>();
        final List<Vuelo> vuelos = new ArrayList<>();
        Entidades.Ent cartel;
        String cartelPuesto, aviso;
        volatile long abierta, cierreDesde = -1, cartelDesde, avisoHasta, ceremonia = -1;
        UUID dueno;
        String duenoNombre;
        ItemStack objeto;
        int cadena = -1, tier = -1;
        String siguiente;
        List<MaterialQuantity> coste = List.of();
        int[] dado = new int[0];
        long revisado, lejosDesde = -1, cartelVisto;
        int miradaVista = -2;
    }

    static final Map<World, Map<String, Vit>> POR_MUNDO = new ConcurrentHashMap<>();
    static final Map<UUID, Pieza> PIEZAS = new ConcurrentHashMap<>();
    static final Map<UUID, List<ItemStack>> PENDIENTES = new ConcurrentHashMap<>();
    static final Map<UUID, Map<Integer, Integer>> MEJOR = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> ULTIMO_NO = new ConcurrentHashMap<>();
    private static long ultimoRepaso;

    private Vitrina() {
    }

    static List<String[]> kit(UUID quien, String[][] base) {
        List<String[]> l = new ArrayList<>();
        Map<Integer, Integer> m = quien == null ? null : MEJOR.get(quien);
        Set<Integer> puestas = new HashSet<>();
        for (String[] k : base) {
            int[] td = tierDe(k[0]);
            if (td != null) {
                puestas.add(td[0]);
                int t = Math.max(td[1], m == null ? 0 : m.getOrDefault(td[0], 0));
                l.add(new String[]{CADENAS[td[0]].tiers()[t], k[1]});
            } else {
                l.add(k);
            }
        }
        for (String c : DE_SALIDA) {
            for (int i = 0; i < CADENAS.length; i++) {
                if (CADENAS[i].clave().equals(c) && puestas.add(i)) {
                    int t = m == null ? 0 : m.getOrDefault(i, 0);
                    l.add(new String[]{CADENAS[i].tiers()[t], "1"});
                }
            }
        }
        return l;
    }

    private static void apuntarMejor(UUID quien, String item) {
        int[] td = tierDe(item);
        if (quien != null && td != null) {
            MEJOR.computeIfAbsent(quien, k -> new ConcurrentHashMap<>()).merge(td[0], td[1], Math::max);
        }
    }

    static void abrir(World w, PlayerRef pr, String bloque) {
        Juego j = Juego.PARTIDAS.get(w);
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (j == null || j.ultimaPos == null || st.isProcessing() || pr == null) {
            return;
        }
        Mesas.Mesa m = mesa(j, bloque);
        Ref<EntityStore> ref = pr.getReference();
        if (m == null || ref == null || !ref.isValid()) {
            return;
        }
        Map<String, Vit> mias = POR_MUNDO.computeIfAbsent(w, k -> new ConcurrentHashMap<>());
        long ahora = System.currentTimeMillis();
        Vit v = mias.get(bloque);
        if (v != null && v.cierreDesde < 0 && v.objeto != null) {
            if (!pr.getUuid().equals(v.dueno)) {
                avisar(st, j, v, T.r("hstren.vitrina.ocupada", "mesa", nombreMesa(bloque), "quien", v.duenoNombre), ahora);
                no(st, v.piezas.isEmpty() ? null : v.piezas.get(0), centro(j.ultimaPos, v, Y_OBJ), pr.getUuid(), ahora);
                return;
            }
            int ele = rayo(st, j.ultimaPos, v, ref);
            if (ele >= 0) {
                pulsarPieza(w, v.piezas.get(ele), pr);
                return;
            }
            if (!echarTodo(w, st, j, v, pr, ref)) {
                no(st, v.piezas.get(0), centro(j.ultimaPos, v, Y_OBJ), pr.getUuid(), ahora);
            }
            return;
        }
        if (v != null && v.cierreDesde < 0 && v.objeto == null && v.ceremonia < 0) {
            quitar(v);
            mias.remove(bloque, v);
            v = null;
        }
        if (v != null) {
            return;
        }
        InventoryComponent.Hotbar hb = st.getComponent(ref, InventoryComponent.Hotbar.getComponentType());
        byte slot = hb == null ? -1 : hb.getActiveSlot();
        ItemStack mano = hb == null || slot < 0 ? null : hb.getInventory().getItemStack((short) slot);
        int[] td = ItemStack.isEmpty(mano) ? null : tierDe(mano.getItemId());
        v = nueva(w, j, m, bloque, pr, ahora);
        if (td == null || !CADENAS[td[0]].mesa().equals(bloque)) {
            v.aviso = T.r("hstren.vitrina.pon", "mesa", nombreMesa(bloque), "tipos", T.r("hstren.vitrina.tipos." + clave(bloque)));
            v.avisoHasta = ahora + AVISO_MS;
            mias.put(bloque, v);
            revisar(st, v, true);
            return;
        }
        String[] t = CADENAS[td[0]].tiers();
        String sig = td[1] + 1 < t.length ? t[td[1] + 1] : null;
        List<MaterialQuantity> c = sig == null ? List.of() : coste(sig);
        if (sig == null || c.isEmpty()) {
            v.aviso = T.r("hstren.vitrina.tope", "nombre", nombreItem(mano.getItemId()));
            v.avisoHasta = ahora + AVISO_MS;
            mias.put(bloque, v);
            revisar(st, v, true);
            return;
        }
        ItemStack puesto = mano;
        try {
            var tx = hb.getInventory().removeItemStackFromSlot((short) slot);
            if (tx == null || !tx.succeeded()) {
                Entidades.aviso1("vit-poner", "Mejora: no se pudo quitar de la mano " + mano.getItemId() + " a " + pr.getUsername());
                return;
            }
        } catch (Throwable fallo) {
            Entidades.aviso1("vit-poner2", "Mejora: fallo al poner el objeto: " + fallo);
            return;
        }
        v.objeto = puesto;
        v.cadena = td[0];
        v.tier = td[1];
        v.siguiente = sig;
        v.coste = c;
        v.dado = new int[c.size()];
        Pieza o = pieza(v, 0, true, null, modeloDe(puesto.getItemId(), sig));
        v.piezas.add(o);
        for (int k = 0; k < c.size(); k++) {
            v.piezas.add(pieza(v, k + 1, false, c.get(k), modeloDe(idMaterial(c.get(k)), null)));
        }
        mias.put(bloque, v);
        for (Pieza p : v.piezas) {
            crearPieza(st, j.ultimaPos, p);
        }
        revisar(st, v, true);
        Vector3d cc = centro(j.ultimaPos, v, 1.0);
        sonar(st, SND_ABRIR, cc, 0.8f, 0.95f + (float) azar(0, 0.1));
        sonar(st, SND_GOLPE, cc, 0.6f, 1.2f);
        fx(st, FX_POLVO, cc);
        Cubi.evento(w, "craft");
        Registro.R.info("[OffTheRails] mejora: " + pr.getUsername() + " pone " + puesto.getItemId() + " en " + bloque + " (-> " + sig + ")");
    }

    static boolean abrirGancho(World w, PlayerRef pr) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        if (j == null || pr == null || mesa(j, GANCHO) == null) {
            return false;
        }
        Map<String, Vit> mias = POR_MUNDO.get(w);
        Vit v = mias == null ? null : mias.get(GANCHO);
        boolean ocupada = v != null && (v.objeto != null || v.ceremonia >= 0 || v.cierreDesde >= 0);
        if (!ocupada) {
            return false;
        }
        if (v != null && v.cierreDesde >= 0) {
            return true;
        }
        abrir(w, pr, GANCHO);
        return true;
    }

    static final double LARGO_ARMA = 0.75, LARGO_MATERIAL = 0.34;

    static Object[] armaGancho(String itemId) {
        int[] td = tierDe(itemId);
        if (td == null || !GANCHO.equals(CADENAS[td[0]].mesa())) {
            return null;
        }
        String[] t = CADENAS[td[0]].tiers();
        String antes = t[td[1]];
        String sig = td[1] + 1 < t.length ? t[td[1] + 1] : null;
        List<MaterialQuantity> c = sig == null ? List.of() : coste(sig);
        if (c.isEmpty()) {
            sig = null;
        }
        String[] items = new String[c.size()], mods = new String[c.size()];
        int[] cant = new int[c.size()];
        double[] esc = new double[c.size()];
        for (int k = 0; k < c.size(); k++) {
            items[k] = idMaterial(c.get(k));
            cant[k] = c.get(k).getQuantity();
            mods[k] = items[k] == null ? null : modeloDe(items[k], null);
            esc[k] = escala(items[k], LARGO_MATERIAL);
        }
        for (int k = 0; k < mods.length; k++) {
            mods[k] = deGancho(mods[k]);
        }
        return new Object[]{antes, sig, items, cant, mods, esc, deGancho(modeloDe(antes, null)), escala(antes, LARGO_ARMA),
                sig == null ? null : deGancho(modeloDe(sig, null)), sig == null ? 1.0 : escala(sig, LARGO_ARMA)};
    }

    private static String deGancho(String m) {
        if (m == null || !m.startsWith(PREFIJO)) {
            return m;
        }
        String g = "HS_Gancho_Pide_" + m.substring(PREFIJO.length());
        return ModelAsset.getAssetMap().getAsset(g) != null ? g : m;
    }

    private static double escala(String id, double largo) {
        double[] med = id == null ? null : VitrinaMedidas.MEDIDA.get(id);
        return med == null ? largo : largo / Math.max(0.25, med[0]);
    }

    static void armaMejorada(World w, PlayerRef pr, String antes, String sig) {
        if (w == null || pr == null || sig == null) {
            return;
        }
        apuntarMejor(pr.getUuid(), sig);
        Juego j = Juego.PARTIDAS.get(w);
        Store<EntityStore> st = w.getEntityStore().getStore();
        for (Tramos.Pedido ped : Partida.P.encargo()) {
            int[] tp = tierDe(ped.item()), tn = tierDe(sig);
            if (tp != null && tn != null && tp[0] == tn[0] && tn[1] >= tp[1] && Partida.P.entregado.getOrDefault(ped.item(), 0) < ped.cantidad()) {
                Cubi.comentar(w, "mejora:" + ped.item(), T.r("hstren.cubi.mejoraEncargo", "item", Tramos.item(ped.item())), "Saltito", false);
            }
        }
        if (j != null && !st.isProcessing()) {
            acreditar(j, st);
        }
        Registro.R.info("[OffTheRails] mejora (mesa del gancho): " + pr.getUsername() + " mejora " + antes + " -> " + sig);
    }

    static int tierArmadura(UUID quien) {
        Map<Integer, Integer> m = quien == null ? null : MEJOR.get(quien);
        return m == null ? 0 : Math.max(0, Math.min(ARM_TIER.length - 1, m.getOrDefault(ARM, 0)));
    }

    static String piezaArmadura(int tier, int k) {
        return "Armor_" + ARM_TIER[tier] + "_" + ARM_PIEZA[k];
    }

    private static int cadena(String clave) {
        for (int i = 0; i < CADENAS.length; i++) {
            if (CADENAS[i].clave().equals(clave)) {
                return i;
            }
        }
        return -1;
    }

    static Map<String, Integer> costeSet(int t) {
        Map<String, Integer> suma = new java.util.LinkedHashMap<>();
        if (t <= 0 || t >= ARM_TIER.length) {
            return suma;
        }
        for (int k = 0; k < ARM_PIEZA.length; k++) {
            for (MaterialQuantity mq : coste(piezaArmadura(t, k))) {
                String id = idMaterial(mq);
                if (id != null) {
                    suma.merge(id, mq.getQuantity(), Integer::sum);
                }
            }
        }
        suma.replaceAll((id, q) -> Math.max(1, (int) Math.ceil(q * FACTOR_SET)));
        return suma;
    }

    static Object[] armadura(World w, PlayerRef pr) {
        int t = tierArmadura(pr == null ? null : pr.getUuid());
        int sig = t + 1 < ARM_TIER.length ? t + 1 : -1;
        Map<String, Integer> c = sig < 0 ? Map.of() : costeSet(sig);
        if (c.isEmpty()) {
            sig = -1;
        }
        String[] items = c.keySet().toArray(new String[0]);
        int[] cant = new int[items.length];
        for (int k = 0; k < items.length; k++) {
            cant[k] = c.get(items[k]);
        }
        return new Object[]{t, ARM_TIER.length - 1, T.r("hstren.armadura." + t), sig < 0 ? null : T.r("hstren.armadura." + sig), items, cant,
                "HS_Gancho_Pide_" + piezaArmadura(t, 1), sig < 0 ? null : "HS_Gancho_Pide_" + piezaArmadura(sig, 1)};
    }

    static String mejorarArmadura(World w, PlayerRef pr) {
        Store<EntityStore> st = w == null ? null : w.getEntityStore().getStore();
        Ref<EntityStore> ref = pr == null ? null : pr.getReference();
        if (st == null || st.isProcessing() || ref == null || !ref.isValid()) {
            return "error";
        }
        int t = tierArmadura(pr.getUuid());
        if (t + 1 >= ARM_TIER.length) {
            return "max";
        }
        Map<String, Integer> c = costeSet(t + 1);
        if (c.isEmpty()) {
            return "max";
        }
        List<ItemStack> pila = new ArrayList<>();
        c.forEach((id, q) -> pila.add(new ItemStack(id, q)));
        try {
            CombinedItemContainer inv = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            if (inv == null || !inv.canRemoveItemStacks(pila)) {
                return "falta";
            }
            var tx = inv.removeItemStacks(pila);
            if (tx == null || !tx.succeeded()) {
                return "error";
            }
        } catch (Throwable fallo) {
            Entidades.aviso1("arm-cobro", "Armadura: no se pudo cobrar: " + fallo);
            return "error";
        }
        MEJOR.computeIfAbsent(pr.getUuid(), k -> new ConcurrentHashMap<>()).put(ARM, t + 1);
        for (int k = 0; k < ARM_PIEZA.length; k++) {
            apuntarMejor(pr.getUuid(), piezaArmadura(t + 1, k));
        }
        vestir(st, pr, ref);
        String antes = T.r("hstren.armadura." + t), sig = T.r("hstren.armadura." + (t + 1));
        Juego.titulo(pr, T.r("hstren.vitrina.mejorado"), T.r("hstren.vitrina.mejorado.sub", "antes", antes, "sig", sig), false);
        Juego j = Juego.PARTIDAS.get(w);
        for (Tramos.Pedido ped : Partida.P.encargo()) {
            int[] tp = tierDe(ped.item());
            if (tp != null && ped.item().startsWith("Armor_") && t + 1 >= tp[1] && Partida.P.entregado.getOrDefault(ped.item(), 0) < ped.cantidad()) {
                Cubi.comentar(w, "mejora:" + ped.item(), T.r("hstren.cubi.mejoraEncargo", "item", Tramos.item(ped.item())), "Saltito", false);
            }
        }
        if (j != null) {
            acreditar(j, st);
        }
        Registro.R.info("[OffTheRails] armadura: " + pr.getUsername() + " sube el set a " + ARM_TIER[t + 1]);
        return "ok";
    }

    static void vestir(Store<EntityStore> st, PlayerRef pr, Ref<EntityStore> ref) {
        if (st == null || st.isProcessing() || pr == null || ref == null || !ref.isValid()) {
            return;
        }
        try {
            InventoryComponent.Armor arm = st.getComponent(ref, InventoryComponent.Armor.getComponentType());
            ItemContainer ac = arm == null ? null : arm.getInventory();
            CombinedItemContainer inv = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            if (ac == null || inv == null) {
                return;
            }
            int t = tierArmadura(pr.getUuid());
            boolean cambio = false;
            for (int k = 0; k < ARM_PIEZA.length; k++) {
                int c = cadena(ARM_CADENA[k]);
                short hueco = (short) com.hypixel.hytale.protocol.ItemArmorSlot.valueOf(ARM_PIEZA[k]).getValue();
                if (c < 0 || hueco < 0 || hueco >= ac.getCapacity()) {
                    continue;
                }
                for (short s = 0; s < inv.getCapacity(); s++) {
                    ItemStack it = inv.getItemStack(s);
                    int[] td = ItemStack.isEmpty(it) ? null : tierDe(it.getItemId());
                    if (td != null && td[0] == c && td[1] < t) {
                        inv.removeItemStackFromSlot(s);
                    }
                }
                String quiero = piezaArmadura(t, k);
                ItemStack hay = ac.getItemStack(hueco);
                if (!ItemStack.isEmpty(hay) && quiero.equals(base(hay.getItemId()))) {
                    continue;
                }
                boolean tenia = false;
                for (short s = 0; s < inv.getCapacity() && !tenia; s++) {
                    ItemStack it = inv.getItemStack(s);
                    if (!ItemStack.isEmpty(it) && quiero.equals(base(it.getItemId()))) {
                        var tx = inv.removeItemStackFromSlot(s, 1);
                        tenia = tx != null && tx.succeeded();
                    }
                }
                var tx = ac.setItemStackForSlot(hueco, new ItemStack(quiero, 1));
                if (tx == null || !tx.succeeded()) {
                    if (tenia) {
                        dar(st, ref, new ItemStack(quiero, 1), false);
                    }
                    Entidades.aviso1("arm-vestir-" + k, "Armadura: no se pudo poner " + quiero + " en el hueco " + hueco);
                    continue;
                }
                cambio = true;
                int[] td = ItemStack.isEmpty(hay) ? null : tierDe(hay.getItemId());
                if (!ItemStack.isEmpty(hay) && (td == null || td[0] != c)) {
                    if (!dar(st, ref, hay, false)) {
                        PENDIENTES.computeIfAbsent(pr.getUuid(), q -> new CopyOnWriteArrayList<>()).add(hay);
                    }
                }
            }
            if (cambio) {
                arm.setOutdatedEquipment(true);
                arm.markDirty();
            }
        } catch (Throwable fallo) {
            Entidades.aviso1("arm-vestir", "Armadura: no se pudo vestir a " + pr.getUsername() + ": " + fallo);
        }
    }

    private static Vit nueva(World w, Juego j, Mesas.Mesa m, String bloque, PlayerRef pr, long ahora) {
        Vit v = new Vit();
        v.w = w;
        v.bloque = bloque;
        situar(v, m);
        v.abierta = v.cartelDesde = ahora;
        v.dueno = pr.getUuid();
        v.duenoNombre = pr.getUsername();
        return v;
    }

    private static void situar(Vit v, Mesas.Mesa m) {
        v.bx = m.x() + 0.5 + Rotulos.DX_MESA2 - Diseno.PIVOTE_X;
        v.bz = m.z() + 0.5 - Diseno.PIVOTE_Z;
        double s = Math.signum(Diseno.PIVOTE_Z - (m.z() + 0.5));
        v.lado = s == 0 ? 1 : s;
    }

    private static Pieza pieza(Vit v, int i, boolean obj, MaterialQuantity mq, String modelo) {
        Pieza p = new Pieza();
        p.v = v;
        p.i = i;
        p.obj = obj;
        p.mq = mq;
        p.modelo = modelo;
        String id = modelo == null ? null : modelo.startsWith(PREFIJO) ? modelo.substring(PREFIJO.length()) : null;
        double[] med = id == null ? null : VitrinaMedidas.MEDIDA.get(id);
        double talla = obj ? TALLA_OBJ : TALLA;
        p.esc = med == null ? talla / 0.5 * 0.5 : talla / Math.max(0.3, med[0]);
        p.cy = med == null ? 0.2 : med[2];
        return p;
    }

    private static String modeloDe(String id, String otro) {
        for (String c : new String[]{id, otro}) {
            if (c == null) {
                continue;
            }
            if (ModelAsset.getAssetMap().getAsset(PREFIJO + c) != null) {
                return PREFIJO + c;
            }
            if (ModelAsset.getAssetMap().getAsset("HS_Gancho_Pide_" + c) != null) {
                return "HS_Gancho_Pide_" + c;
            }
        }
        return null;
    }

    private static String idMaterial(MaterialQuantity mq) {
        return mq.getItemId() != null ? mq.getItemId() : "Wood_Trunk".equals(mq.getResourceTypeId()) ? "Wood_Oak_Trunk" : null;
    }

    private static Mesas.Mesa mesa(Juego j, String bloque) {
        if (GANCHO.equals(bloque)) {
            int[] c = Fases.celda("gancho");
            return c == null ? null : new Mesas.Mesa(GANCHO, "Gancho", c[0], c[2], 0);
        }
        for (Mesas.Mesa t : Mesas.TODAS) {
            if (t.bloque().equals(bloque) && t.desdeTramo() <= j.tramo) {
                return Mesas.enFase(t);
            }
        }
        return null;
    }

    private static String clave(String bloque) {
        return bloque.endsWith("Forja") ? "forja" : bloque.endsWith("Armeria") ? "armeria" : "taller";
    }

    private static String nombreMesa(String bloque) {
        if (GANCHO.equals(bloque)) {
            return T.r("hstren.vitrina.mesaGancho");
        }
        return T.r("hstren.items." + bloque + ".name");
    }

    private static String nombreItem(String id) {
        return T.r("server.items." + base(id) + ".name");
    }

    private static String nombre(MaterialQuantity mq) {
        return mq.getItemId() != null ? T.r("server.items." + mq.getItemId() + ".name") : T.r("hstren.vitrina.recurso." + mq.getResourceTypeId());
    }

    private static void crearPieza(Store<EntityStore> st, Vector3d piv, Pieza p) {
        ModelAsset a = p.modelo == null ? null : ModelAsset.getAssetMap().getAsset(p.modelo);
        if (a == null) {
            return;
        }
        double r = (p.obj ? CAJA * 1.4 : CAJA) / p.esc;
        Model m = Model.createScaledModel(a, 1f).copyWithBoundingBox(new Box(-r, p.cy - r, -r, r, p.cy + r, r));
        double[] h = hueco(p);
        p.e = Entidades.crear(st, m, new Vector3d(piv).add(p.v.bx + h[0], 1.0, p.v.bz + h[2]), 0f, 0.02f, true, null, p.obj ? PISTA_OBJ : PISTA, null);
        p.tinte = null;
        if (p.e != null) {
            PIEZAS.put(p.e.id, p);
        }
    }

    static double[] hueco(Pieza p) {
        if (p.obj) {
            return new double[]{0, Y_OBJ, p.v.lado * FUERA * 0.6};
        }
        int n = Math.max(1, p.v.piezas.size() - 1);
        return new double[]{(p.i - 1 - (n - 1) / 2.0) * PASO_X, Y_PIEZA, p.v.lado * FUERA};
    }

    private static Vector3d centro(Vector3d piv, Vit v, double alto) {
        return new Vector3d(piv.x + v.bx, piv.y + alto, piv.z + v.bz + v.lado * FUERA);
    }

    private static Vector3d donde(Vector3d piv, Pieza p) {
        double[] h = hueco(p);
        return new Vector3d(piv).add(p.v.bx + h[0], h[1], p.v.bz + h[2]);
    }

    static void pulsar(World w, UUID id, PlayerRef pr) {
        Pieza p = PIEZAS.get(id);
        Juego j0 = Juego.PARTIDAS.get(w);
        if (p != null && j0 != null && j0.ultimaPos != null && pr != null && !w.getEntityStore().getStore().isProcessing()) {
            int ele = rayo(w.getEntityStore().getStore(), j0.ultimaPos, p.v, pr.getReference());
            if (ele >= 0) {
                p = p.v.piezas.get(ele);
            }
        }
        pulsarPieza(w, p, pr);
    }

    private static void pulsarPieza(World w, Pieza p, PlayerRef pr) {
        Juego j = Juego.PARTIDAS.get(w);
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (p == null || j == null || j.ultimaPos == null || st.isProcessing() || pr == null || p.v.cierreDesde >= 0 || p.v.objeto == null) {
            return;
        }
        Ref<EntityStore> ref = pr.getReference();
        if (ref == null || !ref.isValid()) {
            return;
        }
        Vit v = p.v;
        long ahora = System.currentTimeMillis();
        if (!pr.getUuid().equals(v.dueno)) {
            avisar(st, j, v, T.r("hstren.vitrina.ocupada", "mesa", nombreMesa(v.bloque), "quien", v.duenoNombre), ahora);
            no(st, p, donde(j.ultimaPos, p), pr.getUuid(), ahora);
            return;
        }
        if (p.obj) {
            devolver(st, v, pr, ref, true);
            cerrar(st, j.ultimaPos, v, ahora);
            return;
        }
        if (!echar(w, st, j, v, p, pr, ref)) {
            no(st, p, donde(j.ultimaPos, p), pr.getUuid(), ahora);
        }
    }

    private static boolean echarTodo(World w, Store<EntityStore> st, Juego j, Vit v, PlayerRef pr, Ref<EntityStore> ref) {
        boolean algo = false;
        for (Pieza p : new ArrayList<>(v.piezas)) {
            if (!p.obj && v.cierreDesde < 0) {
                algo |= echar(w, st, j, v, p, pr, ref);
            }
        }
        return algo;
    }

    private static boolean echar(World w, Store<EntityStore> st, Juego j, Vit v, Pieza p, PlayerRef pr, Ref<EntityStore> ref) {
        int k = p.i - 1;
        if (v.objeto == null || v.ceremonia >= 0 || k < 0 || k >= v.dado.length) {
            return false;
        }
        int falta = v.coste.get(k).getQuantity() - v.dado[k];
        if (falta <= 0) {
            return false;
        }
        int n = 0;
        try {
            CombinedItemContainer inv = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            int tiene = inv == null ? 0 : inv.countRemovableMaterial(v.coste.get(k));
            n = Math.min(falta, tiene);
            if (n > 0 && !inv.removeMaterial(v.coste.get(k).clone(n)).succeeded()) {
                n = 0;
            }
        } catch (Throwable t) {
            Entidades.aviso1("vit-echar", "Mejora: fallo al echar: " + t);
            n = 0;
        }
        if (n <= 0) {
            return false;
        }
        v.dado[k] += n;
        long ahora = System.currentTimeMillis();
        v.revisado = 0;
        v.cartelPuesto = null;
        p.hechoDesde = ahora;
        p.noDesde = -1;
        Vector3d d = donde(j.ultimaPos, p);
        sonar(st, SND_ECHAR, d, 0.7f, 0.95f + (float) azar(0, 0.25));
        fx(st, Rotulos.CHISPAS, d);
        volar(st, j.ultimaPos, p, ref, true);
        boolean completo = true;
        for (int i = 0; i < v.dado.length; i++) {
            completo &= v.dado[i] >= v.coste.get(i).getQuantity();
        }
        if (completo) {
            mejorar(w, st, j, v, pr, ref);
        }
        return true;
    }

    private static void mejorar(World w, Store<EntityStore> st, Juego j, Vit v, PlayerRef pr, Ref<EntityStore> ref) {
        long ahora = System.currentTimeMillis();
        String antes = v.objeto.getItemId(), sig = v.siguiente;
        ItemStack nuevo = new ItemStack(sig, 1);
        v.objeto = null;
        v.dado = new int[v.coste.size()];
        if (!dar(st, ref, nuevo, true)) {
            PENDIENTES.computeIfAbsent(pr.getUuid(), k -> new CopyOnWriteArrayList<>()).add(nuevo);
            pr.sendMessage(T.msg(pr, T.r("hstren.vitrina.pendiente", "nombre", nombreItem(sig))));
        }
        apuntarMejor(pr.getUuid(), sig);
        v.ceremonia = ahora;
        Pieza o = v.piezas.isEmpty() ? null : v.piezas.get(0);
        String mod = modeloDe(sig, null);
        if (o != null && o.e != null && mod != null) {
            ModelAsset a = ModelAsset.getAssetMap().getAsset(mod);
            if (a != null) {
                Entidades.cambiarModelo(o.e, Model.createScaledModel(a, 1f));
                Entidades.efecto(st, o.e, Rotulos.HECHO, true);
            }
        }
        Vector3d c = centro(j.ultimaPos, v, Y_OBJ);
        sonar(st, SND_MEJORA, c, 1f, 1f);
        sonar(st, SND_GOLPE, c, 0.9f, 0.9f + (float) azar(0, 0.2));
        fx(st, FX_MEJORA, c);
        fx(st, FX_GOLPE, c);
        Rotulos.Util u = Rotulos.UTILES.get(v.bloque);
        if (u != null) {
            sonar(st, u.sonido(), c, 0.7f, 1f);
            fx(st, u.particulas(), c);
        }
        Juego.titulo(pr, T.r("hstren.vitrina.mejorado"), T.r("hstren.vitrina.mejorado.sub", "antes", nombreItem(antes), "sig", nombreItem(sig)), false);
        TransformComponent tc = st.getComponent(ref, TransformComponent.getComponentType());
        Rotulos.alCraftear(w, tc == null ? c : new Vector3d(tc.getPosition()), null, v.bloque);
        for (Tramos.Pedido ped : Partida.P.encargo()) {
            int[] tp = tierDe(ped.item()), tn = tierDe(sig);
            if (tp != null && tn != null && tp[0] == tn[0] && tn[1] >= tp[1] && Partida.P.entregado.getOrDefault(ped.item(), 0) < ped.cantidad()) {
                Cubi.comentar(w, "mejora:" + ped.item(), T.r("hstren.cubi.mejoraEncargo", "item", Tramos.item(ped.item())), "Saltito", false);
            }
        }
        acreditar(j, st);
        Registro.R.info("[OffTheRails] mejora: " + pr.getUsername() + " mejora " + antes + " -> " + sig + " en " + v.bloque);
    }

    private static boolean dar(Store<EntityStore> st, Ref<EntityStore> ref, ItemStack s, boolean mano) {
        if (ref == null || !ref.isValid() || ItemStack.isEmpty(s)) {
            return false;
        }
        try {
            if (mano) {
                InventoryComponent.Hotbar hb = st.getComponent(ref, InventoryComponent.Hotbar.getComponentType());
                byte slot = hb == null ? -1 : hb.getActiveSlot();
                ItemContainer c = hb == null ? null : hb.getInventory();
                if (c != null && slot >= 0 && slot < c.getCapacity() && ItemStack.isEmpty(c.getItemStack((short) slot))) {
                    var tx = c.setItemStackForSlot((short) slot, s);
                    if (tx != null && tx.succeeded()) {
                        return true;
                    }
                }
            }
            CombinedItemContainer meter = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_FIRST);
            return meter != null && meter.canAddItemStack(s) && meter.addItemStack(s).succeeded();
        } catch (Throwable t) {
            Entidades.aviso1("vit-dar", "Mejora: no se pudo dar " + s.getItemId() + ": " + t);
            return false;
        }
    }

    private static void devolver(Store<EntityStore> st, Vit v, PlayerRef pr, Ref<EntityStore> ref, boolean avisar) {
        if (v.objeto == null || v.dueno == null) {
            return;
        }
        List<ItemStack> l = new ArrayList<>();
        l.add(v.objeto);
        for (int k = 0; k < v.dado.length; k++) {
            String id = v.dado[k] > 0 ? idMaterial(v.coste.get(k)) : null;
            if (id != null) {
                l.add(new ItemStack(id, v.dado[k]));
            }
        }
        String nombre = nombreItem(v.objeto.getItemId());
        v.objeto = null;
        v.dado = new int[v.coste.size()];
        boolean todo = true;
        for (ItemStack s : l) {
            if (pr == null || !dar(st, ref, s, s == l.get(0))) {
                PENDIENTES.computeIfAbsent(v.dueno, k -> new CopyOnWriteArrayList<>()).add(s);
                todo = false;
            }
        }
        if (pr != null && avisar) {
            pr.sendMessage(T.msg(pr, T.r(todo ? "hstren.vitrina.devuelto" : "hstren.vitrina.pendiente", "nombre", nombre)));
        }
        Registro.R.info("[OffTheRails] mejora: se devuelve " + nombre + " a " + v.duenoNombre + (todo ? "" : " (parte pendiente: no le cabe)"));
    }

    private static void no(Store<EntityStore> st, Pieza p, Vector3d d, UUID quien, long ahora) {
        Long antes = ULTIMO_NO.get(quien);
        if (antes != null && ahora - antes < NO_MS) {
            return;
        }
        ULTIMO_NO.put(quien, ahora);
        if (p != null && p.e != null) {
            p.noDesde = ahora;
            p.hechoDesde = -1;
            Entidades.efecto(st, p.e, Rotulos.RESALTADO, false);
            Entidades.efecto(st, p.e, "HS_Tren_Bloqueado", false);
            Entidades.efecto(st, p.e, "HS_Tren_Error", true);
            p.tinte = null;
            p.reTenir = ahora + 560;
        }
        sonar(st, SND_NO, d, 0.8f, 0.7f + (float) azar(0, 0.08));
    }

    private static void avisar(Store<EntityStore> st, Juego j, Vit v, String txt, long ahora) {
        v.aviso = txt;
        v.avisoHasta = ahora + AVISO_MS;
        v.cartelPuesto = null;
    }

    private static void volar(Store<EntityStore> st, Vector3d piv, Pieza p, Ref<EntityStore> jugador, boolean haciaMesa) {
        ModelAsset a = p.modelo == null ? null : ModelAsset.getAssetMap().getAsset(p.modelo);
        if (a == null) {
            return;
        }
        Vuelo f = new Vuelo();
        double[] h = hueco(p);
        f.desde = new Vector3d(p.v.bx + h[0], h[1], p.v.bz + h[2]);
        f.esc = p.esc;
        f.cy = p.cy;
        f.jugador = jugador;
        f.haciaMesa = haciaMesa;
        f.t0 = System.currentTimeMillis();
        f.e = Entidades.crear(st, Model.createScaledModel(a, 1f), new Vector3d(piv).add(f.desde), 0f, (float) p.esc * 0.6f, false, null);
        if (f.e != null) {
            p.v.vuelos.add(f);
        }
    }

    static void paso(Juego j, Store<EntityStore> st) {
        if (st.isProcessing() || j.ultimaPos == null) {
            return;
        }
        long ahora = System.currentTimeMillis();
        if (ahora - ultimoRepaso > 1000) {
            ultimoRepaso = ahora;
            pendientes(j.mundo, st);
            for (PlayerRef pr : j.mundo.getPlayerRefs()) {
                if (!Antesala.dentro(pr.getUuid())) {
                    vestir(st, pr, pr.getReference());
                }
            }
            acreditar(j, st);
        }
        Map<String, Vit> mias = POR_MUNDO.get(j.mundo);
        if (mias == null || mias.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Vit> en : mias.entrySet()) {
            Vit v = en.getValue();
            for (int k = v.vuelos.size() - 1; k >= 0; k--) {
                Vuelo f = v.vuelos.get(k);
                if (ahora - f.t0 >= VUELO_MS) {
                    TransformComponent tc = f.e != null && f.e.viva() ? st.getComponent(f.e.ref, TransformComponent.getComponentType()) : null;
                    if (tc != null && !f.haciaMesa) {
                        sonar(st, SND_ECHAR, new Vector3d(tc.getPosition()), 0.6f, 1.2f);
                    }
                    Entidades.quitar(f.e);
                    v.vuelos.remove(k);
                }
            }
            if (v.cierreDesde >= 0) {
                if (ahora - v.cierreDesde >= CIERRE_MS && v.vuelos.isEmpty()) {
                    quitar(v);
                    mias.remove(en.getKey(), v);
                }
                continue;
            }
            Mesas.Mesa m = mesa(j, v.bloque);
            PlayerRef dueno = jugador(j.mundo, v.dueno);
            Ref<EntityStore> dref = dueno == null ? null : dueno.getReference();
            if (m == null || dueno == null || dref == null || !dref.isValid()) {
                devolver(st, v, dueno, dref, dueno != null);
                cerrar(st, j.ultimaPos, v, ahora);
                continue;
            }
            situar(v, m);
            if (v.ceremonia >= 0) {
                if (ahora - v.ceremonia >= CEREMONIA_MS) {
                    if (!v.piezas.isEmpty()) {
                        volar(st, j.ultimaPos, v.piezas.get(0), dref, false);
                    }
                    cerrar(st, j.ultimaPos, v, ahora);
                }
                continue;
            }
            if (v.objeto == null) {
                if (ahora > v.avisoHasta) {
                    cerrar(st, j.ultimaPos, v, ahora);
                    continue;
                }
            } else {
                Vector3d pj = posicion(st, dref);
                boolean lejos = pj == null || pj.distance(centro(j.ultimaPos, v, 1.0)) > CERCA;
                v.lejosDesde = lejos ? v.lejosDesde < 0 ? ahora : v.lejosDesde : -1;
                if (v.lejosDesde >= 0 && ahora - v.lejosDesde > LEJOS_MS) {
                    devolver(st, v, dueno, dref, true);
                    cerrar(st, j.ultimaPos, v, ahora);
                    continue;
                }
            }
            for (Pieza p : v.piezas) {
                if (p.e == null || !p.e.viva()) {
                    crearPieza(st, j.ultimaPos, p);
                }
                if (p.reTenir > 0 && ahora >= p.reTenir) {
                    p.reTenir = 0;
                    Entidades.efecto(st, p.e, "HS_Tren_Error", false);
                    p.tinte = null;
                }
            }
            int mirada = mirada(st, j.ultimaPos, v);
            if (ahora - v.revisado > 500) {
                revisar(st, v, false);
            }
            if (mirada != v.miradaVista || ahora - v.cartelVisto > 250 || v.cartelPuesto == null) {
                v.miradaVista = mirada;
                v.cartelVisto = ahora;
                cartel(st, j.ultimaPos, v, mirada, ahora);
            }
        }
    }

    private static PlayerRef jugador(World w, UUID id) {
        if (id == null) {
            return null;
        }
        for (PlayerRef pr : w.getPlayerRefs()) {
            if (id.equals(pr.getUuid())) {
                return pr;
            }
        }
        return null;
    }

    private static Vector3d posicion(Store<EntityStore> st, Ref<EntityStore> r) {
        TransformComponent tc = r == null || !r.isValid() ? null : st.getComponent(r, TransformComponent.getComponentType());
        return tc == null ? null : new Vector3d(tc.getPosition());
    }

    private static void pendientes(World w, Store<EntityStore> st) {
        if (PENDIENTES.isEmpty()) {
            return;
        }
        for (PlayerRef pr : w.getPlayerRefs()) {
            List<ItemStack> l = PENDIENTES.get(pr.getUuid());
            if (l == null || l.isEmpty() || Antesala.dentro(pr.getUuid())) {
                continue;
            }
            Ref<EntityStore> ref = pr.getReference();
            boolean algo = false;
            for (ItemStack s : l) {
                if (dar(st, ref, s, false)) {
                    l.remove(s);
                    algo = true;
                }
            }
            if (algo) {
                pr.sendMessage(T.msg(pr, T.r("hstren.vitrina.recibido")));
            }
            if (l.isEmpty()) {
                PENDIENTES.remove(pr.getUuid(), l);
            }
        }
    }

    static void acreditar(Juego j, Store<EntityStore> st) {
        Partida pa = Partida.P;
        Map<Integer, Integer> hay = new HashMap<>();
        for (PlayerRef pr : j.mundo.getPlayerRefs()) {
            try {
                Ref<EntityStore> ref = pr.getReference();
                if (ref == null || !ref.isValid() || Antesala.dentro(pr.getUuid())) {
                    continue;
                }
                CombinedItemContainer inv = InventoryComponent.getCombined(st, ref, InventoryComponent.EVERYTHING);
                for (short s = 0; inv != null && s < inv.getCapacity(); s++) {
                    ItemStack it = inv.getItemStack(s);
                    int[] td = ItemStack.isEmpty(it) ? null : tierDe(it.getItemId());
                    if (td != null) {
                        hay.merge(td[0], td[1], Math::max);
                        apuntarMejor(pr.getUuid(), it.getItemId());
                    }
                }
            } catch (Throwable ignorado) {
            }
        }
        if (j.abierto) {
            return;
        }
        int hechas = 0;
        for (Tramos.Pedido ped : pa.encargo()) {
            int[] tp = esMejora(ped.item()) ? tierDe(ped.item()) : null;
            if (tp != null && pa.entregado.getOrDefault(ped.item(), 0) < ped.cantidad() && hay.getOrDefault(tp[0], -1) >= tp[1]) {
                pa.entregado.put(ped.item(), ped.cantidad());
                hechas++;
            }
        }
        if (hechas == 0) {
            return;
        }
        if (pa.encargoCompleto()) {
            Enlace.encargosHechos++;
            j.encargoCumplido();
        } else {
            Enlace.lineasHechas += hechas;
            j.titularTodosPeq(T.r("hstren.titulo.caldera"), pa.progresoTexto());
        }
    }

    private static void revisar(Store<EntityStore> st, Vit v, boolean ya) {
        v.revisado = System.currentTimeMillis();
        CombinedItemContainer inv = inventario(st, v.w, v.dueno);
        for (Pieza p : v.piezas) {
            boolean puede = false, lleno = false;
            if (!p.obj && p.i - 1 < v.dado.length) {
                lleno = v.dado[p.i - 1] >= v.coste.get(p.i - 1).getQuantity();
                try {
                    puede = !lleno && inv != null && inv.countRemovableMaterial(v.coste.get(p.i - 1)) > 0;
                } catch (Throwable t) {
                    Entidades.aviso1("vit-revisar", "Mejora: no se pudo mirar el inventario: " + t);
                }
            } else if (p.obj) {
                puede = true;
            }
            p.puede = puede || lleno;
            boolean tinte = puede || lleno;
            if (p.reTenir == 0 && p.e != null && p.e.viva() && (p.tinte == null || p.tinte != tinte)) {
                Entidades.efecto(st, p.e, tinte ? "HS_Tren_Bloqueado" : Rotulos.RESALTADO, false);
                Entidades.efecto(st, p.e, tinte ? (lleno ? Rotulos.HECHO : Rotulos.RESALTADO) : "HS_Tren_Bloqueado", true);
                p.tinte = tinte;
            }
        }
        if (ya) {
            v.cartelPuesto = null;
        }
    }

    private static CombinedItemContainer inventario(Store<EntityStore> st, World w, UUID quien) {
        PlayerRef pr = jugador(w, quien);
        Ref<EntityStore> r = pr == null ? null : pr.getReference();
        try {
            return r == null || !r.isValid() ? null : InventoryComponent.getCombined(st, r, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
        } catch (Throwable t) {
            return null;
        }
    }

    private static int mirada(Store<EntityStore> st, Vector3d piv, Vit v) {
        int delDueno = -1, otra = -1;
        boolean[] mira = new boolean[v.piezas.size()];
        try {
            for (PlayerRef pr : v.w.getPlayerRefs()) {
                int mejor = rayo(st, piv, v, pr.getReference());
                if (mejor >= 0) {
                    mira[mejor] = true;
                    if (pr.getUuid().equals(v.dueno)) {
                        delDueno = mejor;
                    } else if (otra < 0) {
                        otra = mejor;
                    }
                }
            }
        } catch (Throwable t) {
            Entidades.aviso1("vit-mirada", "Mejora: mirada: " + t);
        }
        for (Pieza p : v.piezas) {
            if (mira[p.i] && !p.mira && p.e != null) {
                sonar(st, "HS_Tren_SFX_Tic", donde(piv, p), 0.6f, 0.95f + 0.02f * (p.i % 6));
            }
            p.mira = mira[p.i];
        }
        return delDueno >= 0 ? delDueno : otra;
    }

    private static int rayo(Store<EntityStore> st, Vector3d piv, Vit v, Ref<EntityStore> r) {
        TransformComponent tc = r == null || !r.isValid() ? null : st.getComponent(r, TransformComponent.getComponentType());
        HeadRotation hr = tc == null ? null : st.getComponent(r, HeadRotation.getComponentType());
        if (hr == null || piv == null) {
            return -1;
        }
        double yaw = hr.getRotation().y, pitch = hr.getRotation().x, cp = Math.cos(pitch);
        Vector3d dir = new Vector3d(-cp * Math.sin(yaw), Math.sin(pitch), -cp * Math.cos(yaw));
        Vector3d ojo = new Vector3d(tc.getPosition()).add(0, 1.6, 0);
        int mejor = -1;
        double md = TOLERANCIA;
        for (Pieza p : v.piezas) {
            if (p.e == null) {
                continue;
            }
            Vector3d d = donde(piv, p).sub(ojo);
            double t = d.dot(dir);
            if (t < 0.3 || t > CERCA + 2) {
                continue;
            }
            double dist = new Vector3d(d).sub(new Vector3d(dir).mul(t)).length() - (p.mira ? 0.12 : 0) - (p.obj ? 0.15 : 0);
            if (dist < md) {
                md = dist;
                mejor = p.i;
            }
        }
        return mejor;
    }

    private static void cartel(Store<EntityStore> st, Vector3d piv, Vit v, int mirada, long ahora) {
        String plantilla;
        if (v.aviso != null && ahora < v.avisoHasta) {
            plantilla = v.aviso;
        } else if (v.objeto == null) {
            return;
        } else if (mirada == 0) {
            plantilla = T.r("hstren.vitrina.objeto", "nombre", nombreItem(v.objeto.getItemId()), "sig", nombreItem(v.siguiente));
        } else if (mirada > 0) {
            Pieza p = v.piezas.get(mirada);
            int k = p.i - 1, total = v.coste.get(k).getQuantity();
            String n = nombre(v.coste.get(k));
            plantilla = v.dado[k] >= total ? T.r("hstren.vitrina.piezaLista", "item", n, "n", v.dado[k], "total", total)
                    : T.r(p.puede ? "hstren.vitrina.pieza" : "hstren.vitrina.piezaFalta", "item", n, "n", v.dado[k], "total", total);
        } else {
            List<String> partes = new ArrayList<>();
            for (int k = 0; k < v.coste.size(); k++) {
                int f = v.coste.get(k).getQuantity() - v.dado[k];
                if (f > 0) {
                    partes.add(T.r("hstren.vitrina.cantidad", "n", f, "item", nombre(v.coste.get(k))));
                }
            }
            plantilla = T.r("hstren.vitrina.pide", "nombre", nombreItem(v.objeto.getItemId()), "sig", nombreItem(v.siguiente), "falta", T.lista(partes));
        }
        String texto = T.paraMundo(plantilla, v.w);
        if (texto.equals(v.cartelPuesto) && v.cartel != null && v.cartel.viva()) {
            return;
        }
        Model m = Entidades.modeloTexto(Entidades.ROTULO, Texto.piezas(texto, -1, null, null, null), Texto.lineas(texto));
        if (m == null) {
            return;
        }
        if (v.cartel == null || !v.cartel.viva()) {
            v.cartel = Entidades.crear(st, m, centro(piv, v, Y_OBJ + 0.7), 0f, 0.02f, false, null);
            v.cartelDesde = ahora;
        } else {
            Entidades.cambiarModelo(v.cartel, m);
        }
        v.cartelPuesto = texto;
    }

    private static void cerrar(Store<EntityStore> st, Vector3d piv, Vit v, long ahora) {
        if (v.cierreDesde >= 0) {
            return;
        }
        v.cierreDesde = ahora;
        for (Pieza p : v.piezas) {
            if (p.e != null) {
                PIEZAS.remove(p.e.id);
            }
        }
        Vector3d c = centro(piv, v, 1.0);
        sonar(st, SND_CERRAR, c, 0.7f, 0.95f + (float) azar(0, 0.1));
        fx(st, FX_POLVO, c);
    }

    private static void quitar(Vit v) {
        for (Pieza p : v.piezas) {
            if (p.e != null) {
                PIEZAS.remove(p.e.id);
            }
            Entidades.quitar(p.e);
        }
        for (Vuelo f : v.vuelos) {
            Entidades.quitar(f.e);
        }
        v.vuelos.clear();
        Entidades.quitar(v.cartel);
        v.cartel = null;
    }

    static boolean abierta(World w, String bloque) {
        Map<String, Vit> mias = bloque == null ? null : POR_MUNDO.get(w);
        Vit v = mias == null ? null : mias.get(bloque);
        return v != null && v.cierreDesde < 0;
    }

    static void quitar(World w) {
        Map<String, Vit> mias = POR_MUNDO.remove(w);
        if (mias == null) {
            return;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        for (Vit v : mias.values()) {
            PlayerRef pr = jugador(w, v.dueno);
            devolver(st, v, st.isProcessing() ? null : pr, pr == null ? null : pr.getReference(), pr != null);
            quitar(v);
        }
        mias.clear();
    }

    static void arrastrarTick(Store<EntityStore> st, World w, Vector3d piv) {
        Map<String, Vit> mias = POR_MUNDO.get(w);
        if (mias == null || mias.isEmpty() || piv == null) {
            return;
        }
        long ahora = System.currentTimeMillis();
        for (Vit v : mias.values()) {
            double cierre = v.cierreDesde < 0 ? 0 : Math.min(1, (ahora - v.cierreDesde) / (double) CIERRE_MS);
            for (Pieza p : v.piezas) {
                if (p.e == null || !p.e.viva()) {
                    continue;
                }
                double[] h = hueco(p);
                double te = ahora - v.abierta - ESCALON_MS * p.i, k = Math.max(0, Math.min(1, te / ENTRA_MS));
                double x = h[0], z = h[2], y = 1.0 + (h[1] - 1.0) * (1 - (1 - k) * (1 - k) * (1 - k));
                double s = p.esc * atras(te / 300.0), yaw = ahora / (p.obj ? 1100.0 : 1400.0) + p.i * 0.9;
                y += (p.obj ? 0.07 : 0.045) * Math.sin(ahora / 430.0 + p.i * 1.3) * k;
                if (!p.obj) {
                    int q = p.i - 1;
                    boolean lleno = q < v.dado.length && v.dado[q] >= v.coste.get(q).getQuantity();
                    if (lleno) {
                        s *= 0.7;
                    } else if (p.puede) {
                        s *= 1 + 0.07 * Math.sin(ahora / 150.0 + p.i);
                    } else {
                        s *= 0.85;
                        y -= 0.04;
                    }
                }
                if (p.mira) {
                    s *= 1.3;
                    y += 0.12;
                    yaw = ahora / 600.0 + p.i * 0.9;
                }
                long th = ahora - p.hechoDesde;
                if (p.hechoDesde >= 0 && th < HECHO_MS) {
                    s *= 1 + 0.35 * Math.sin(Math.PI * th / (double) HECHO_MS);
                    y += 0.15 * Math.sin(Math.PI * th / (double) HECHO_MS);
                }
                long tn = ahora - p.noDesde;
                if (p.noDesde >= 0 && tn < NO_MS) {
                    double f = tn / (double) NO_MS;
                    x += 0.08 * Math.sin(f * 38) * (1 - f);
                }
                if (p.obj && v.ceremonia >= 0) {
                    double c = Math.min(1, (ahora - v.ceremonia) / (double) CEREMONIA_MS);
                    y += 0.5 * Math.sin(Math.PI * c);
                    yaw = ahora / 70.0;
                    s *= 1 + 0.4 * Math.sin(Math.PI * c);
                } else if (!p.obj && v.ceremonia >= 0) {
                    double c = Math.min(1, (ahora - v.ceremonia) / (double) (CEREMONIA_MS / 2));
                    x *= 1 - c;
                    y += (Y_OBJ - h[1]) * c;
                    s *= 1 - c;
                }
                if (cierre > 0) {
                    y -= 0.75 * cierre * cierre;
                    s *= 1 - cierre;
                }
                s = Math.max(0.01, s);
                poner(st, p.e, new Vector3d(piv.x + v.bx + x, piv.y + y - p.cy * s, piv.z + v.bz + z), 0, (float) yaw, (float) s);
            }
            for (Vuelo f : v.vuelos) {
                if (f.e == null || !f.e.viva()) {
                    continue;
                }
                double k = Math.min(1, (ahora - f.t0) / (double) VUELO_MS);
                Vector3d mesa = new Vector3d(piv).add(f.desde), yo = mesa;
                TransformComponent tj = f.jugador != null && f.jugador.isValid() ? st.getComponent(f.jugador, TransformComponent.getComponentType()) : null;
                if (tj != null) {
                    yo = new Vector3d(tj.getPosition()).add(0, 1.1, 0);
                }
                Vector3d a = f.haciaMesa ? yo : mesa, b = f.haciaMesa ? mesa : yo;
                double e = k * k * (3 - 2 * k), s = Math.max(0.01, f.esc * (f.haciaMesa ? 0.5 + 0.3 * k : 1 - 0.65 * k));
                Vector3d q = new Vector3d(a).lerp(b, e).add(0, 0.7 * Math.sin(Math.PI * k), 0);
                poner(st, f.e, q.sub(0, f.cy * s, 0), 0, (float) (ahora / 90.0), (float) s);
            }
            if (v.cartel != null && v.cartel.viva()) {
                Vector3d p = centro(piv, v, Y_OBJ + 0.75);
                Vector3d ojo = Rotulos.masCercano(st, w, p, 14);
                float yaw = ojo == null ? 0f : (float) Math.atan2(-(ojo.x - p.x), -(ojo.z - p.z));
                double s = ESC_CARTEL * atras((ahora - v.cartelDesde) / 300.0) * (1 - cierre);
                Entidades.colocar(st, v.cartel, p, yaw);
                Entidades.escala(st, v.cartel, (float) Math.max(0.01, s));
            }
        }
    }

    private static double atras(double t) {
        if (t <= 0) {
            return 0.02;
        }
        if (t >= 1) {
            return 1;
        }
        double k = t - 1;
        return 1 + 2.2 * k * k * k + 1.2 * k * k;
    }

    private static void poner(Store<EntityStore> st, Entidades.Ent e, Vector3d q, float pitch, float yaw, float s) {
        TransformComponent tc = st.getComponent(e.ref, TransformComponent.getComponentType());
        if (tc != null) {
            tc.setPosition(q);
            tc.setRotation(new Rotation3f(pitch, yaw, 0f));
        }
        Entidades.escala(st, e, s);
    }

    private static double azar(double a, double b) {
        return ThreadLocalRandom.current().nextDouble(a, b + 1e-9);
    }

    private static void sonar(Store<EntityStore> st, String id, Vector3d p, float vol, float tono) {
        try {
            int i = SoundEvent.getAssetMap().getIndex(id);
            if (i >= 0 && p != null) {
                SoundUtil.playSoundEvent3d(i, SoundCategory.SFX, p.x, p.y, p.z, vol, tono, st);
            } else if (i < 0) {
                Entidades.aviso1("vit-snd-" + id, "Mejora: falta el sonido " + id);
            }
        } catch (Throwable t) {
            Entidades.aviso1("vit-snd", "Mejora: sonido: " + t);
        }
    }

    private static void fx(Store<EntityStore> st, String id, Vector3d p) {
        try {
            ParticleUtil.spawnParticleEffect(id, p, st);
        } catch (Throwable t) {
            Entidades.aviso1("vit-fx-" + id, "Mejora: particulas " + id + ": " + t);
        }
    }

    static final class Abrir extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {
        Abrir() {
            super(UseBlockEvent.Pre.class);
        }

        @Override
        public void handle(int i, ArchetypeChunk<EntityStore> ch, Store<EntityStore> st, CommandBuffer<EntityStore> cb, UseBlockEvent.Pre ev) {
            try {
                String bid = ev.getBlockType() == null ? null : ev.getBlockType().getId();
                if (bid == null || !(MESAS.contains(bid) || VIEJAS.contains(bid))) {
                    return;
                }
                World w = st.getExternalData().getWorld();
                if (!Juego.PARTIDAS.containsKey(w)) {
                    return;
                }
                ev.setCancelled(true);
                PlayerRef pr = ch.getComponent(i, PlayerRef.getComponentType());
                if (pr != null && MESAS.contains(bid)) {
                    w.execute(() -> {
                        try {
                            abrir(w, pr, bid);
                        } catch (Throwable t) {
                            Entidades.aviso1("vit-abrir", "Mejora: no se pudo abrir: " + t);
                        }
                    });
                }
            } catch (Throwable t) {
                Entidades.aviso1("vit-uso", "Mejora: F en la mesa: " + t);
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
