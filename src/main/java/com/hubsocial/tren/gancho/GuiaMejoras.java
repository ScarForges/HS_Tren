package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3d;

final class GuiaMejoras {
    static final String[] PASOS = {"gancho", "motor", "caldera", "grua", "blindaje"};
    static final double REGALO_S = 60, INICIO_S = 25;
    static final String FX_CHISPA = "HS_Tren_Botin", FX_HECHO = "Explosion_Small";

    private static int partida = Integer.MIN_VALUE;
    private static final Set<String> HECHOS = new HashSet<>();
    private static final Map<String, Integer> BASE = new HashMap<>();
    private static final Set<String> REGALADOS = new HashSet<>();
    private static boolean saltada, repeticion;
    private static double reloj, abiertoDesde = -1, ultimoFx;
    private static String actual;
    private static boolean mostrando;
    private static World mundo;
    private static Ref<EntityStore> marca;
    private static volatile Vector3d objetivo;

    private GuiaMejoras() {
    }

    private static MejorasTren.Rama rama(String id) {
        for (MejorasTren.Rama r : MejorasTren.RAMAS) {
            if (r.id().equals(id)) {
                return r;
            }
        }
        return null;
    }

    private static int nivelGancho(World w) {
        int n = 0;
        for (PlayerRef pr : w.getPlayerRefs()) {
            n = Math.max(n, Mejoras.nivel(pr.getUuid()));
        }
        return n;
    }

    private static int avance(World w, String id) {
        MejorasTren.Rama r = rama(id);
        return r == null ? nivelGancho(w) : MejorasTren.pasosDe(r);
    }

    private static void empezar(World w, boolean repetir) {
        HECHOS.clear();
        BASE.clear();
        REGALADOS.clear();
        saltada = false;
        repeticion = repetir;
        reloj = repetir ? INICIO_S : 0;
        abiertoDesde = -1;
        for (String id : PASOS) {
            BASE.put(id, repetir ? avance(w, id) : 0);
        }
    }

    static void procesar(World w, double dt, boolean segundo) {
        try {
            if (!segundo) {
                return;
            }
            Store<EntityStore> st = w.getEntityStore().getStore();
            if (st.isProcessing()) {
                return;
            }
            segundo(w, st);
        } catch (Throwable t) {
            Pulido.aviso1("guia-mejoras", "Guia de mejoras: " + t);
        }
    }

    private static void segundo(World w, Store<EntityStore> st) {
        Object np = Inventos.tren("partida");
        if (!(np instanceof Integer n)) {
            ocultar(st);
            return;
        }
        if (n != partida) {
            partida = n;
            empezar(w, false);
        }
        mundo = w;
        reloj += 1;
        Object orden = Inventos.tren("guiaOrden");
        if (orden instanceof Integer o && o == 1) {
            empezar(w, true);
            decir(w, T.r("hstren.guiaM.repetir"));
        } else if (orden instanceof Integer o && o == 2) {
            saltada = true;
            decir(w, T.r("hstren.guiaM.saltada"));
        }
        for (String id : PASOS) {
            if (!HECHOS.contains(id) && avance(w, id) > BASE.getOrDefault(id, 0)) {
                HECHOS.add(id);
                if (!saltada) {
                    celebrar(w, st, id);
                }
            }
        }
        String paso = saltada ? null : pendiente(w);
        Inventos.tren("guiaPendiente", paso != null);
        Inventos.tren("guiaHechos", String.join(",", HECHOS));
        monton(w, st);
        if (!paso_igual(paso)) {
            actual = paso;
            abiertoDesde = reloj;
        }
        boolean libre = Boolean.TRUE.equals(Inventos.tren("guiaLibre", w));
        if (paso == null || !libre) {
            ocultar(st);
            return;
        }
        PlayerRef quien = pagador(w, st, paso);
        if (quien == null && !repeticion && !REGALADOS.contains(paso) && reloj - abiertoDesde >= REGALO_S && MejorasTren.tramo <= 2) {
            regalar(w, st, paso);
            quien = pagador(w, st, paso);
        }
        Vector3d o = sitio(w, paso);
        if (o == null) {
            ocultar(st);
            return;
        }
        objetivo = o;
        mostrando = true;
        String nombre = nombre(paso);
        String clave = "gancho".equals(paso) ? "hstren.guiaM.gancho" : "hstren.guiaM.rama";
        String frase = T.r(clave, "rama", nombre);
        if (quien == null) {
            String falta = faltaTexto(w, st, paso);
            if (!falta.isEmpty()) {
                frase = frase + " | " + T.r("hstren.guiaM.falta", "lista", falta);
            }
        }
        Inventos.tren("guia", w, paso, frase, T.r(clave + ".r1", "rama", nombre), T.r(clave + ".r2", "rama", nombre),
                o.x, o.y, o.z);
    }

    private static String faltaTexto(World w, Store<EntityStore> st, String id) {
        for (PlayerRef pr : w.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            List<Mejoras.Material> c = ref == null || !ref.isValid() ? null : coste(id, pr);
            if (c == null) {
                continue;
            }
            List<String> l = new ArrayList<>();
            for (Mejoras.Material m : faltan(st, ref, c)) {
                l.add(T.r("hstren.encargo.linea", "n", m.cantidad(), "item", T.r("hstren.item." + m.item())));
            }
            return String.join(", ", l);
        }
        return "";
    }

    private static void monton(World w, Store<EntityStore> st) {
        Vector3d mejor = null;
        double md = 90 * 90;
        for (PlayerRef pr : w.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            TransformComponent tc = ref == null || !ref.isValid() ? null : st.getComponent(ref, TransformComponent.getComponentType());
            if (tc == null) {
                continue;
            }
            Vector3d q = tc.getPosition();
            for (Montones.Monton m : Montones.de(w)) {
                if (!m.vivo() || m.centro.x < q.x - 6) {
                    continue;
                }
                double d = m.centro.distanceSquared(q);
                if (d < md) {
                    md = d;
                    mejor = m.centro;
                }
            }
            break;
        }
        if (mejor == null) {
            Inventos.tren("guiaMonton", w, null, null, null);
        } else {
            Inventos.tren("guiaMonton", w, mejor.x, mejor.y, mejor.z);
        }
    }

    private static boolean paso_igual(String p) {
        return p == null ? actual == null : p.equals(actual);
    }

    private static String pendiente(World w) {
        for (String id : PASOS) {
            if (HECHOS.contains(id)) {
                continue;
            }
            MejorasTren.Rama r = rama(id);
            if (r == null) {
                for (PlayerRef pr : w.getPlayerRefs()) {
                    if (Mejoras.siguiente(pr.getUuid()) != null && TrenMesa.esquinaMesaTren(w) != null) {
                        return id;
                    }
                }
                continue;
            }
            if (r.activa() && MejorasTren.siguiente(r) != null && MejorasTren.abierta(r) && TrenMesa.esquinaMesaTren(w) != null) {
                return id;
            }
        }
        return null;
    }

    private static List<Mejoras.Material> coste(String id, PlayerRef pr) {
        MejorasTren.Rama r = rama(id);
        if (r != null) {
            return MejorasTren.costeRango(r);
        }
        Mejoras.Nivel n = Mejoras.siguiente(pr.getUuid());
        return n == null ? null : n.coste();
    }

    private static PlayerRef pagador(World w, Store<EntityStore> st, String id) {
        for (PlayerRef pr : w.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            List<Mejoras.Material> c = ref == null || !ref.isValid() ? null : coste(id, pr);
            if (c != null && faltan(st, ref, c).isEmpty()) {
                return pr;
            }
        }
        return null;
    }

    private static List<Mejoras.Material> faltan(Store<EntityStore> st, Ref<EntityStore> ref, List<Mejoras.Material> c) {
        List<Mejoras.Material> l = new ArrayList<>();
        for (Mejoras.Material m : c) {
            int q = m.cantidad() - MejoraHud.cuenta(st, ref, m.item());
            if (q > 0) {
                l.add(new Mejoras.Material(m.item(), q, m.modelo()));
            }
        }
        return l;
    }

    private static void regalar(World w, Store<EntityStore> st, String id) {
        REGALADOS.add(id);
        Vector3d o = sitio(w, id);
        PlayerRef pr = o == null ? null : Yunque.masCerca(st, w, o, 400);
        Ref<EntityStore> ref = pr == null ? null : pr.getReference();
        List<Mejoras.Material> c = ref == null || !ref.isValid() ? null : coste(id, pr);
        if (c == null) {
            return;
        }
        List<String> lista = new ArrayList<>();
        try {
            var inv = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_FIRST);
            for (Mejoras.Material m : faltan(st, ref, c)) {
                inv.addItemStack(new ItemStack(m.item(), m.cantidad()));
                lista.add(T.r("hstren.encargo.linea", "n", m.cantidad(), "item", T.r("hstren.item." + m.item())));
            }
        } catch (Throwable t) {
            Pulido.aviso1("guia-regalo", "Guia de mejoras (regalo): " + t);
            return;
        }
        if (lista.isEmpty()) {
            return;
        }
        TransformComponent tc = st.getComponent(ref, TransformComponent.getComponentType());
        if (tc != null) {
            Pulido.particulas(st, FX_CHISPA, new Vector3d(tc.getPosition()).add(0, 1.2, 0));
            Pulido.sonido3d(st, Pulido.SND_COGER, tc.getPosition());
        }
        decir(w, T.r("hstren.guiaM.regalo", "rama", nombre(id), "lista", String.join(", ", lista)));
    }

    private static String nombre(String id) {
        MejorasTren.Rama r = rama(id);
        return r == null ? T.r("hstren.guiaM.gancho.nombre") : MejorasTren.ramaT(r);
    }

    private static Vector3d sitio(World w, String id) {
        MejorasTren.Rama r = rama(id);
        Vector3d p = Yunque.pieza(w, r == null ? Yunque.GANCHO : Yunque.TREN + MejorasTren.COMPRABLES.indexOf(r));
        if (p != null) {
            return p;
        }
        Vector3d e = TrenMesa.esquinaMesaTren(w);
        return e == null ? null : new Vector3d(e).add(0.5, 1.6, 0.5);
    }

    private static void celebrar(World w, Store<EntityStore> st, String id) {
        Vector3d o = sitio(w, id);
        if (o != null) {
            Pulido.particulas(st, FX_HECHO, o);
            Pulido.particulas(st, FX_CHISPA, o);
        }
        int hechos = 0;
        for (String p : PASOS) {
            hechos += HECHOS.contains(p) ? 1 : 0;
        }
        String txt = hechos >= PASOS.length ? T.r("hstren.guiaM.hecho", "rama", nombre(id), "n", hechos, "total", PASOS.length)
                + " | " + T.r("hstren.guiaM.fin")
                : T.r("hstren.guiaM.hecho", "rama", nombre(id), "n", hechos, "total", PASOS.length);
        Inventos.tren("guiaHecho", w, txt);
    }

    private static void decir(World w, String txt) {
        Inventos.tren("guiaHecho", w, txt);
    }

    private static void ocultar(Store<EntityStore> st) {
        mostrando = false;
        objetivo = null;
    }

    static void arrastrar(Store<EntityStore> st, World w) {
    }
}
