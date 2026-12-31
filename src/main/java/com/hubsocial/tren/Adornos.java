package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Vector3d;

final class Adornos {
    private static final float DE_FRENTE = (float) Math.PI;
    static final double EJE_Y = 0.75, VAIVEN = 0.27, PASO_VIA = 2.4;

    private record Fila(int fase, double x, boolean palanca, String modelo) {
    }

    private static final class Juego1 {
        int fase = -1;
        double via;
        final List<Fila> filas = new ArrayList<>();
        final List<Entidades.Ent> ents = new ArrayList<>();
    }

    private static final Map<World, Juego1> POR_MUNDO = new ConcurrentHashMap<>();
    private static final List<Fila> TABLA = leer();

    private Adornos() {
    }

    private static List<Fila> leer() {
        List<Fila> l = new ArrayList<>();
        try (InputStream in = Adornos.class.getResourceAsStream("/hstren/adornos.tsv")) {
            if (in == null) {
                Entidades.aviso1("sin-adornos", "Falta /hstren/adornos.tsv: tren sin adornos");
                return l;
            }
            BufferedReader b = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String s; (s = b.readLine()) != null; ) {
                String[] c = s.split("\t");
                if (!s.startsWith("#") && c.length >= 4) {
                    l.add(new Fila(Integer.parseInt(c[0]), Double.parseDouble(c[1]), "P".equals(c[2]), c[3].trim()));
                }
            }
        } catch (Exception e) {
            Entidades.aviso1("sin-adornos", "Adornos del tren: " + e);
        }
        return l;
    }

    static void paso(Juego j, Store<EntityStore> st) {
        if (st.isProcessing() || j.ultimaPos == null) {
            return;
        }
        Juego1 g = POR_MUNDO.computeIfAbsent(j.mundo, k -> new Juego1());
        if (g.fase != Fases.actual && !j.tren.reconstruyendo()) {
            vaciar(g);
            g.fase = Fases.actual;
            for (Fila f : TABLA) {
                if (f.fase == g.fase) {
                    g.filas.add(f);
                    g.ents.add(null);
                }
            }
        }
        for (int i = 0; i < g.ents.size(); i++) {
            if (g.ents.get(i) == null || !g.ents.get(i).viva()) {
                Fila f = g.filas.get(i);
                g.ents.set(i, Entidades.crear(st, Entidades.modelo(f.modelo, 1f), donde(j.tren, new Vector3d(j.ultimaPos), f), DE_FRENTE, 1f,
                        false, null));
            }
        }
    }

    private static Vector3d donde(Tren t, Vector3d piv, Fila f) {
        return Vagones.enTren(t, piv, f.x, f.palanca ? EJE_Y : 0, 0);
    }

    static void arrastrarTick(Store<EntityStore> st, World w, Tren tren, Vector3d piv, double dx) {
        Juego1 g = POR_MUNDO.get(w);
        if (g == null) {
            return;
        }
        g.via = (g.via + dx) % (Math.PI * 2 * PASO_VIA);
        for (int i = 0; i < g.ents.size(); i++) {
            Entidades.Ent e = g.ents.get(i);
            TransformComponent t = e == null || !e.viva() ? null : st.getComponent(e.ref, TransformComponent.getComponentType());
            if (t == null) {
                continue;
            }
            Fila f = g.filas.get(i);
            t.setPosition(donde(tren, piv, f));
            t.setRotation(Vagones.orientarSlot(tren, Vagones.slotVivo(f.x), 0f, DE_FRENTE,
                    f.palanca ? (float) (VAIVEN * Math.sin(g.via / PASO_VIA)) : 0f));
        }
    }

    private static void vaciar(Juego1 g) {
        g.ents.forEach(Entidades::quitar);
        g.ents.clear();
        g.filas.clear();
    }

    static void quitar(World w) {
        Juego1 g = POR_MUNDO.remove(w);
        if (g != null) {
            vaciar(g);
        }
    }
}
