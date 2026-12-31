package com.hubsocial.tren;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.protocol.BenchRequirement;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.HytaleServer;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.event.events.ecs.CraftRecipeEvent;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.ParticleUtil;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.joml.Vector3d;

final class Rotulos {
    static final double ALTO = 1.55, CERCA = 4.8;
    static final float ESC = 0.001f, ESC_CERCA = 0.62f, ESC_DETALLE = 0.56f;
    static final double DX_MESA2 = -0.5;
    static final Map<String, Double> ALTO_MESA = Map.of("HS_Tren_Mesa_Fundicion", 2.2, "HS_Tren_Mesa_Forja", 2.05,
            "HS_Tren_Mesa_Armeria", 2.2);
    static final Map<String, String> DETALLE = Map.of(
            "HS_Tren_Mesa_Taller", T.r("hstren.rotulo.detalle.taller"),
            "HS_Tren_Mesa_Fundicion", T.r("hstren.rotulo.detalle.fundicion"),
            "HS_Tren_Mesa_Forja", T.r("hstren.rotulo.detalle.forja"),
            "HS_Tren_Mesa_Armeria", T.r("hstren.rotulo.detalle.armeria"));
    static final String RESALTADO = "HS_Tren_Resaltado", HECHO = "HS_Tren_Hecho";
    static final String CHISPAS = "Block_Gem_Sparks";

    record Sitio(String texto, int x, int z, double alto, double dx) {
    }

    static final Map<String, Sitio> EXTRA = new ConcurrentHashMap<>();
    static final Map<World, Map<String, Rotulo>> POR_MUNDO = new ConcurrentHashMap<>();

    static final class Rotulo {
        Sitio sitio;
        Entidades.Ent e;
        String puesto;
        String bloque, detalle;
        float esc = 0.001f, escMeta = ESC, yaw;
        float vel;
        long cambioResalte;
        boolean resaltado;
        long saltoDesde;
        Util tipo;
        Entidades.Ent util;
        long obraDesde;
    }

    record Util(String modelo, float esc, String particulas, String sonido, int[] golpes, int dura, double dx, double zl, double y) {
    }

    static final String MARTILLO = "HS_Tren_Util_Martillo", SIERRA = "HS_Tren_Util_Sierra", LINGOTE = "HS_Tren_Util_Lingote",
            ESCUDO = "HS_Tren_Util_Escudo";
    static final Map<String, Util> UTILES = Map.of(
            "HS_Tren_Mesa_Taller", new Util(SIERRA, 0.3f, "Block_Hit_Wood", "SFX_Lumbermill_Bench_Processing", new int[]{260, 620, 980},
                    1350, 0, 0.55, 1.12),
            "HS_Tren_Mesa_Fundicion", new Util(LINGOTE, 1.0f, "Impact_Fire", "SFX_Furnace_Bench_Processing_End", new int[]{220}, 1400,
                    0, 0.8, 0.8),
            "HS_Tren_Mesa_Forja", new Util(MARTILLO, 0.6f, "Block_Hit_Metal", "HS_Tren_SFX_Hierro", new int[]{340, 680, 1020}, 1350,
                    0.32, 0.68, 1.2),
            "HS_Tren_Mesa_Armeria", new Util(ESCUDO, 0.45f, "Block_Gem_Sparks", "HS_Tren_SFX_Hierro", new int[]{900}, 1350,
                    -0.3, 0.55, 1.31));
    static final double LARGO_MARTILLO = 45.0 / 64.0 * 0.6;
    static final float GIRO_MARTILLO = -1f;

    static double suave(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    static double aparece(double t, int dura) {
        if (t < 0 || t >= dura) {
            return 0;
        }
        if (t < 160) {
            double k = t / 160.0 - 1;
            return 1 + 2.2 * k * k * k + 1.2 * k * k;
        }
        return t > dura - 180 ? (dura - t) / 180.0 : 1;
    }

    static double anguloMartillo(double t, int[] golpes) {
        double a = 15;
        for (int i = 0; i < golpes.length; i++) {
            double d = t - golpes[i];
            if (d < -260) {
                break;
            }
            if (d < -100) {
                a = (i == 0 ? 15 : 78) + ((-20) - (i == 0 ? 15 : 78)) * suave((d + 260) / 160.0);
            } else if (d < 0) {
                double k = (d + 100) / 100.0;
                a = -20 + 120 * k * k;
            } else {
                a = 100 - 22 * Math.min(1, d / 80.0);
            }
        }
        return a;
    }

    static double[] pose(Vector3d piv, Rotulo r, double t) {
        Util u = r.tipo;
        double lado = Math.signum(Diseno.PIVOTE_Z - (r.sitio.z() + 0.5));
        double x = piv.x + r.sitio.x() + 0.5 + r.sitio.dx() - Diseno.PIVOTE_X + u.dx(), y = piv.y + u.y(),
                z = piv.z + r.sitio.z() - Diseno.PIVOTE_Z + u.zl();
        double pitch = 0, yaw = 0, gx = x, gy = y, gz = z;
        switch (u.modelo()) {
            case SIERRA -> {
                double baja = 0;
                for (int g : u.golpes()) {
                    baja = Math.max(baja, 1 - Math.abs(t - g) / 130.0);
                }
                x += 0.4 * Math.sin(Math.PI * 2 * t / u.dura());
                y -= 0.06 * baja;
                yaw = t * 0.022;
                gx = x;
                gy = y;
            }
            case LINGOTE -> {
                double k = suave(t / 500.0);
                z += 0.5 * k;
                y += 0.4 * k + 0.02 * Math.sin(t / 110.0);
                yaw = t * 0.004;
                gy = y + 0.05;
                gz = z;
            }
            case MARTILLO -> {
                double a = Math.toRadians(anguloMartillo(t, u.golpes()));
                yaw = Math.PI / 2;
                pitch = GIRO_MARTILLO * a;
                gx = x - LARGO_MARTILLO * Math.sin(Math.toRadians(100));
                gy = y + LARGO_MARTILLO * Math.cos(Math.toRadians(100)) - 0.04;
            }
            default -> {
                double k = Math.min(1, t / 900.0), fr = 1 - (1 - k) * (1 - k) * (1 - k);
                y += 0.12 * Math.sin(Math.PI * k);
                yaw = Math.PI * 4 * fr + (lado < 0 ? Math.PI : 0);
                gy = y + 0.25;
            }
        }
        return new double[]{x, y, z, pitch, yaw, gx, gy, gz};
    }

    private static void moverUtil(Store<EntityStore> st, Vector3d piv, Rotulo r, long ahora) {
        if (r.util == null || !r.util.viva() || r.tipo == null) {
            return;
        }
        double t = ahora - r.obraDesde;
        double[] q = pose(piv, r, t);
        TransformComponent tc = st.getComponent(r.util.ref, TransformComponent.getComponentType());
        if (tc != null) {
            double gx = r.sitio.x() + 0.5 + r.sitio.dx();
            tc.setPosition(Serpiente.girar(gx, new Vector3d(q[0], q[1] + Serpiente.dy(gx), q[2] + Serpiente.dz(gx)), piv));
            tc.setRotation(Serpiente.orientar(gx, (float) q[3], (float) q[4], 0f));
        }
        Entidades.escala(st, r.util, (float) Math.max(0.01, r.tipo.esc() * aparece(t, r.tipo.dura())));
    }

    private static void obrar(World w, Juego j, Store<EntityStore> st, Rotulo r) {
        Util u = r.tipo;
        if (u == null || st.isProcessing()) {
            return;
        }
        long sello = System.currentTimeMillis();
        if (r.util == null || !r.util.viva()) {
            Entidades.quitar(r.util);
            r.util = null;
            Model m = Entidades.modelo(u.modelo(), 1f);
            if (m == null) {
                Entidades.aviso1("sin-" + u.modelo(), "Falta el modelo " + u.modelo() + ": la mesa crafteara sin su util");
                return;
            }
            r.obraDesde = sello;
            double[] q = pose(j.ultimaPos, r, 0);
            r.util = Entidades.crear(st, m, new Vector3d(q[0], q[1], q[2]), (float) q[4], 0.02f, false, null);
            if (r.util == null) {
                return;
            }
            if (LINGOTE.equals(u.modelo())) {
                Entidades.efecto(st, r.util, RESALTADO, true);
            }
        }
        r.obraDesde = sello;
        for (int ms : u.golpes()) {
            HytaleServer.get().getTaskScheduler().schedule(() -> w.execute(() -> golpe(w, r, sello, ms)), ms, TimeUnit.MILLISECONDS);
        }
    }

    private static void golpe(World w, Rotulo r, long sello, int ms) {
        try {
            Juego j = Juego.PARTIDAS.get(w);
            Map<String, Rotulo> mios = POR_MUNDO.get(w);
            if (j == null || j.ultimaPos == null || mios == null || !mios.containsValue(r) || r.obraDesde != sello || r.tipo == null
                    || r.util == null || !r.util.viva()) {
                return;
            }
            Store<EntityStore> st = w.getEntityStore().getStore();
            double[] q = pose(j.ultimaPos, r, ms);
            Vector3d p = new Vector3d(q[5], q[6], q[7]);
            ParticleUtil.spawnParticleEffect(r.tipo.particulas(), p, 0f, 0f, 0f, 1f, Efectos.dura(r.tipo.particulas()), st);
            int i = SoundEvent.getAssetMap().getIndex(r.tipo.sonido());
            if (i >= 0) {
                SoundUtil.playSoundEvent3d(i, SoundCategory.SFX, p, st);
            } else {
                Entidades.aviso1("snd-" + r.tipo.sonido(), "Falta el sonido " + r.tipo.sonido());
            }
        } catch (Throwable t) {
            Entidades.aviso1("golpe", "Golpe de la mesa: " + t);
        }
    }

    private static void quitarUtil(Rotulo r) {
        if (r.util != null) {
            Entidades.quitar(r.util);
            r.util = null;
        }
    }

    private Rotulos() {
    }

    static void registrar(String clave, String texto, int x, int z, double alto) {
        if (clave == null) {
            return;
        }
        if (texto == null || texto.isBlank()) {
            EXTRA.remove(clave);
        } else {
            double dx = "gancho:mesa".equals(clave) ? -DX_MESA2 : "gancho:mapa".equals(clave) ? DX_MESA2 : 0;
            EXTRA.put(clave, new Sitio(texto, x, z, alto, dx));
        }
    }

    static Model modeloMesa(String texto) {
        if (texto == null || texto.isBlank()) {
            return Entidades.modeloVacio(Entidades.ROTULO_MESA);
        }
        return Entidades.modeloTexto(Entidades.ROTULO_MESA, Texto.piezas(texto, -1, null, null, null), Texto.lineas(texto));
    }

    static Model modeloMini(String texto, int ancho) {
        if (texto == null || texto.isBlank()) {
            return Entidades.modeloVacio(Entidades.ROTULO_MESA);
        }
        Texto.cargar();
        java.util.List<String> lineas = new java.util.ArrayList<>();
        for (String l : texto.split("\n")) {
            java.util.List<String> pal = Texto.palabras(l.trim());
            for (java.util.List<Integer> idx : Texto.voraz(pal, Math.min(ancho, 2 * Texto.LIM))) {
                StringBuilder sb = new StringBuilder();
                for (int k : idx) {
                    sb.append(sb.length() == 0 ? "" : " ").append(pal.get(k));
                }
                lineas.add(sb.toString());
            }
        }
        lineas = lineas.subList(0, Math.min(Texto.LINEAS, lineas.size()));
        int w = 0;
        for (String l : lineas) {
            w = Math.max(w, Texto.medir(l));
        }
        int n = lineas.size(), p = Math.max(32, Math.min(192, (w + 6 + 15) / 16 * 16));
        java.util.List<String[]> piezas = new java.util.ArrayList<>(Texto.piezas(String.join(" \n ", lineas), -1, null, null, null));
        piezas.set(0, new String[]{Texto.DIR + "/P/MiniA" + n + "_" + p + ".blockymodel", Texto.DIR + "/Mini_Madera.png"});
        piezas.add(1, new String[]{Texto.DIR + "/P/MiniB" + n + "_" + p + ".blockymodel", Texto.DIR + "/Mini_Laton.png"});
        return Entidades.modeloTexto(Entidades.ROTULO_MESA, piezas, n);
    }

    static String nombre(Mesas.Mesa m) {
        return switch (m.bloque()) {
            case "HS_Tren_Mesa_Taller" -> T.r("hstren.items.HS_Tren_Mesa_Taller.name");
            case "HS_Tren_Mesa_Fundicion" -> T.r("hstren.items.HS_Tren_Mesa_Fundicion.name");
            case "HS_Tren_Mesa_Forja" -> T.r("hstren.items.HS_Tren_Mesa_Forja.name");
            case "HS_Tren_Mesa_Armeria" -> T.r("hstren.items.HS_Tren_Mesa_Armeria.name");
            case "HS_Gancho_Mesa" -> T.r("hstren.rotulo.mejorasGancho");
            default -> m.nombre();
        };
    }

    static void sincronizar(Juego j) {
        Store<EntityStore> st = j.mundo.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        Map<String, Sitio> quiero = new HashMap<>();
        Map<String, String> bloques = new HashMap<>();
        for (Mesas.Mesa t : Mesas.TODAS) {
            Mesas.Mesa m = t.desdeTramo() <= j.tramo ? Mesas.enFase(t) : null;
            if (m != null) {
                quiero.put("mesa:" + m.x() + "," + m.z(),
                        new Sitio(nombre(m), m.x(), m.z(), ALTO_MESA.getOrDefault(m.bloque(), ALTO), DX_MESA2));
                bloques.put("mesa:" + m.x() + "," + m.z(), m.bloque());
            }
        }
        quiero.putAll(EXTRA);
        Map<String, Rotulo> mios = POR_MUNDO.computeIfAbsent(j.mundo, k -> new ConcurrentHashMap<>());
        for (Iterator<Map.Entry<String, Rotulo>> it = mios.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Rotulo> e = it.next();
            if (!quiero.containsKey(e.getKey())) {
                Entidades.quitar(e.getValue().e);
                quitarUtil(e.getValue());
                it.remove();
            }
        }
        Vector3d piv = j.ultimaPos;
        if (piv == null) {
            return;
        }
        String idioma = T.idiomaMundo(j.mundo);
        for (Map.Entry<String, Sitio> e : quiero.entrySet()) {
            Rotulo r = mios.computeIfAbsent(e.getKey(), k -> new Rotulo());
            r.sitio = e.getValue();
            r.bloque = bloques.get(e.getKey());
            r.detalle = r.bloque == null ? null : DETALLE.get(r.bloque);
            Util u = r.bloque == null ? null : UTILES.get(r.bloque);
            if (u != r.tipo) {
                quitarUtil(r);
                r.tipo = u;
            }
            if (r.e == null || !r.e.viva()) {
                Entidades.quitar(r.e);
                r.resaltado = false;
                String texto = visible(r, idioma);
                Model m = modelo(texto);
                if (m == null) {
                    Entidades.aviso1("sin-rotulo", "Falta el modelo " + Entidades.ROTULO + ": sin rotulos en las mesas");
                    return;
                }
                r.esc = 0.001f;
                r.vel = 0f;
                r.e =Entidades.crear(st, m, pos(piv, r), r.yaw, r.esc, false, null);
                r.puesto = texto;
            } else {
                repintar(r, idioma);
            }
        }
    }

    private static String visible(Rotulo r, String idioma) {
        return T.resolver(r.resaltado && r.detalle != null ? r.detalle : r.sitio.texto(), idioma);
    }

    private static void repintar(Rotulo r, String idioma) {
        String texto = visible(r, idioma);
        if (!texto.equals(r.puesto)) {
            Model m = modelo(texto);
            if (m != null) {
                Entidades.cambiarModelo(r.e, m);
                r.puesto = texto;
            }
        }
    }

    private static Model modelo(String texto) {
        return Entidades.modeloTexto(Entidades.ROTULO, Texto.piezas(texto, -1, null, null, null), Texto.lineas(texto));
    }

    static Vector3d pos(Vector3d piv, Rotulo r) {
        double salto = 0;
        long t = System.currentTimeMillis() - r.saltoDesde;
        if (t >= 0 && t < 600) {
            salto = Math.sin(Math.PI * t / 600.0) * 0.25;
        }
        double gx = r.sitio.x() + 0.5 + r.sitio.dx();
        return Serpiente.girar(gx, new Vector3d(piv.x + gx - Diseno.PIVOTE_X, piv.y + r.sitio.alto() + salto + Serpiente.dy(gx),
                piv.z + r.sitio.z() + 0.5 - Diseno.PIVOTE_Z + Serpiente.dz(gx)), piv);
    }

    static void resaltar(Juego j) {
        Map<String, Rotulo> mios = POR_MUNDO.get(j.mundo);
        Vector3d piv = j.ultimaPos;
        if (mios == null || piv == null) {
            return;
        }
        Store<EntityStore> st = j.mundo.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        boolean enCine = Cinematica.activa || Planos.hayPlanoActivo();
        long ahora = System.currentTimeMillis();
        String idioma = null;
        for (Rotulo r : mios.values()) {
            if (r.util != null && (r.tipo == null || !r.util.viva() || ahora - r.obraDesde > r.tipo.dura() + 100)) {
                quitarUtil(r);
            }
            if (r.e == null || !r.e.viva()) {
                continue;
            }
            Vector3d p = pos(piv, r);
            p.y = piv.y + ALTO;
            boolean mirando = !enCine && alguienMirando(st, j.mundo, p, r.resaltado ? CERCA + 0.9 : CERCA, r.resaltado);
            if (mirando != r.resaltado && !enCine && ahora - r.cambioResalte < 600) {
                mirando = r.resaltado;
            }
            if (mirando != r.resaltado) {
                r.cambioResalte = ahora;
                r.resaltado = mirando;
                Entidades.efecto(st, r.e, RESALTADO, mirando);
                if (idioma == null) {
                    idioma = T.idiomaMundo(j.mundo);
                }
                repintar(r, idioma);
            }
            r.escMeta = !mirando ? ESC : r.detalle != null ? ESC_DETALLE : ESC_CERCA;
            if (r.bloque != null && Vitrina.abierta(j.mundo, r.bloque)) {
                r.escMeta = ESC;
            }
        }
    }

    private static boolean alguienMirando(Store<EntityStore> st, World w, Vector3d p, double radio, boolean yaEncendido) {
        double cono = yaEncendido ? 0.55 : 0.72;
        double md = radio * radio;
        for (PlayerRef pr : w.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            TransformComponent t = ref == null || !ref.isValid() ? null : st.getComponent(ref, TransformComponent.getComponentType());
            if (t == null) {
                continue;
            }
            Vector3d q = t.getPosition();
            double dx = p.x - q.x, dy = (p.y - 1.0) - q.y, dz = p.z - q.z;
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 > md) {
                continue;
            }
            double horiz = Math.hypot(dx, dz);
            if (horiz < 1.0) {
                return true;
            }
            HeadRotation hr = st.getComponent(ref, HeadRotation.getComponentType());
            if (hr == null) {
                return true;
            }
            double yaw = hr.getRotation().y;
            double lx = -Math.sin(yaw), lz = -Math.cos(yaw);
            double dot = (dx * lx + dz * lz) / horiz;
            if (dot >= cono) {
                return true;
            }
        }
        return false;
    }

    static Vector3d masCercano(Store<EntityStore> st, World w, Vector3d p, double radio) {
        Vector3d mejor = null;
        double md = radio * radio;
        for (PlayerRef pr : w.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            TransformComponent t = ref == null || !ref.isValid() ? null : st.getComponent(ref, TransformComponent.getComponentType());
            if (t == null) {
                continue;
            }
            double d = t.getPosition().distanceSquared(p.x, p.y - 1.0, p.z);
            if (d < md) {
                md = d;
                mejor = t.getPosition();
            }
        }
        return mejor;
    }

    static void arrastrarTick(Store<EntityStore> st, World w, Vector3d piv, float dt) {
        Map<String, Rotulo> mios = POR_MUNDO.get(w);
        if (mios == null || piv == null) {
            return;
        }
        float h = Math.max(0.001f, Math.min(0.05f, dt));
        boolean enCine = Cinematica.activa || Planos.hayPlanoActivo();
        long ahora = System.currentTimeMillis();
        for (Rotulo r : mios.values()) {
            if (r.sitio != null) {
                moverUtil(st, piv, r, ahora);
            }
            if (r.e == null || !r.e.viva() || r.sitio == null) {
                continue;
            }
            Vector3d p = pos(piv, r);
            if (!enCine) {
                Vector3d ojo = masCercano(st, w, p, 14);
                if (ojo != null) {
                    r.yaw = Cubi.acercar(r.yaw, (float) Math.atan2(-(ojo.x - p.x), -(ojo.z - p.z)), Math.min(1f, dt * 6f));
                }
            }
            float meta = enCine ? ESC : r.escMeta;
            boolean sube = meta > r.esc;
            float c = sube ? 15f : 24.5f;
            r.vel += ((meta - r.esc) * 150f - r.vel * c) * h;
            r.esc = Math.max(ESC, r.esc + r.vel * h);
            if (r.esc <= ESC) {
                r.vel = Math.max(0f, r.vel);
            }
            double vis = Math.min(1.0, Math.max(0.0, (r.esc - ESC) / (ESC_DETALLE - ESC)));
            p.y += 0.035 * vis * Math.sin(ahora / 900.0 + (System.identityHashCode(r) % 628) / 100.0);
            Entidades.colocar(st, r.e, p, r.yaw);
            Entidades.escala(st, r.e, r.esc);
        }
    }

    static void celebrar(World w, Vector3d jugador, String banco) {
        Juego j = Juego.PARTIDAS.get(w);
        Map<String, Rotulo> mios = POR_MUNDO.get(w);
        if (j == null || mios == null || j.ultimaPos == null || jugador == null) {
            return;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        Rotulo mejor = null;
        double md = 6 * 6;
        for (Map.Entry<String, Rotulo> e : mios.entrySet()) {
            if (banco == null || !banco.equals(e.getValue().bloque)) {
                continue;
            }
            double d = pos(j.ultimaPos, e.getValue()).distanceSquared(jugador);
            if (d < md) {
                md = d;
                mejor = e.getValue();
            }
        }
        if (mejor == null || mejor.e == null || !mejor.e.viva()) {
            return;
        }
        mejor.saltoDesde = System.currentTimeMillis();
        Entidades.efecto(st, mejor.e, HECHO, true);
        obrar(w, j, st, mejor);
        try {
            Vector3d p = pos(j.ultimaPos, mejor).add(0, -0.4, 0);
            ParticleUtil.spawnParticleEffect(CHISPAS, p, 0f, 0f, 0f, 1f, Efectos.dura(CHISPAS), st);
        } catch (Throwable t) {
            Entidades.aviso1("chispas", "Chispas de la mesa: " + t);
        }
    }

    static void quitar(World w) {
        Map<String, Rotulo> mios = POR_MUNDO.remove(w);
        if (mios == null) {
            return;
        }
        for (Rotulo r : mios.values()) {
            Entidades.quitar(r.e);
            quitarUtil(r);
        }
        mios.clear();
    }

    static final class Crafteo extends EntityEventSystem<EntityStore, CraftRecipeEvent.Post> {
        Crafteo() {
            super(CraftRecipeEvent.Post.class);
        }

        @Override
        public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store, CommandBuffer<EntityStore> buffer,
                           CraftRecipeEvent.Post ev) {
            try {
                World w = store.getExternalData().getWorld();
                if (Juego.PARTIDAS.get(w) == null) {
                    return;
                }
                TransformComponent t = chunk.getComponent(index, TransformComponent.getComponentType());
                Vector3d p = t == null ? null : new Vector3d(t.getPosition());
                CraftingRecipe rec = ev.getCraftedRecipe();
                MaterialQuantity out = rec == null ? null : rec.getPrimaryOutput();
                String item = out == null ? null : out.getItemId();
                String banco = null;
                BenchRequirement[] req = rec == null ? null : rec.getBenchRequirement();
                if (req != null) {
                    for (BenchRequirement b : req) {
                        if (b != null && b.id != null && UTILES.containsKey(b.id)) {
                            banco = b.id;
                        }
                    }
                }
                String mesa = banco;
                w.execute(() -> alCraftear(w, p, item, mesa));
            } catch (Throwable fallo) {
                Entidades.aviso1("crafteo", "Crafteo: " + fallo);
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

    static void alCraftear(World w, Vector3d p, String item, String banco) {
        celebrar(w, p, banco);
        Cubi.evento(w, "craft");
        if (item == null) {
            return;
        }
        for (Tramos.Pedido ped : Partida.P.encargo()) {
            if (item.equals(ped.item())) {
                Cubi.comentar(w, "craft:" + item, T.r("hstren.cubi.craftEncargo", "item", Tramos.item(ped.item()), "donde", Fases.actual().dondeCaldera),
                        "Saltito", false);
                return;
            }
        }
    }
}
