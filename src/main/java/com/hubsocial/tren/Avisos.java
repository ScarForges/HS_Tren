package com.hubsocial.tren;

import com.hypixel.hytale.protocol.packets.interface_.EventTitleStyle;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.util.EventTitleUtil;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class Avisos {
    private static final Registro LOG = Registro.R;
    static final float ENTRA = 0.2f, SALE = 0.35f;
    private static final long MARGEN = 80;
    static final int MAX = 3;
    static final long VALE = 5000, VALE_GRANDE = 8000;
    private static final Map<String, int[]> URGENTES = Map.ofEntries(
            Map.entry("hstren.salto.ya", new int[]{1200, 900}), Map.entry("hstren.momento.corte", new int[]{1500, 1100}),
            Map.entry("hstren.troncos.der", new int[]{2500, 1300}), Map.entry("hstren.troncos.izq", new int[]{2500, 1300}),
            Map.entry("hstren.acoso.andanada", new int[]{3000, 1600}), Map.entry("hstren.acoso.cohete", new int[]{3000, 1600}),
            Map.entry("hstren.acoso.rayo", new int[]{3000, 1600}), Map.entry("hstren.globos.bomba", new int[]{2500, 0}),
            Map.entry("hstren.titulo.palanca", new int[]{4000, 0}), Map.entry("hstren.titulo.calderaApagada", new int[]{4000, 0}),
            Map.entry("hstren.titulo.turboRecargando", new int[]{4000, 0}), Map.entry("hstren.titulo.fuera", new int[]{4000, 0}),
            Map.entry("hstren.jefe.palanca", new int[]{3000, 0}), Map.entry("hstren.jefe.turboRecargando", new int[]{3000, 0}),
            Map.entry("hstren.jefe.canon", new int[]{3000, 0}), Map.entry("hstren.jefe.canonCargado", new int[]{3000, 0}));
    private static final Map<String, Float> CORTOS = Map.of("hstren.momento.pradera", 1.2f, "hstren.momento.tundra", 1.0f);
    private static final String JEFE = "hstren.jefe.p.";

    private record Aviso(PlayerRef pr, String titulo, String sub, boolean grande, boolean urgente, long caduca, float dura) {
    }

    private static final class Sitio {
        long hasta, reserva;
        String puesto = "";
        final ArrayDeque<Aviso> cola = new ArrayDeque<>();
        boolean reloj;
    }

    private static final Map<UUID, Sitio> SITIOS = new ConcurrentHashMap<>();
    private static volatile boolean fallo;

    private Avisos() {
    }

    private static long ahora() {
        return System.nanoTime() / 1_000_000L;
    }

    public static void mostrar(PlayerRef pr, String clave, String titulo, String sub, boolean grande) {
        UUID u = pr == null ? null : pr.getUuid();
        if (u == null || titulo == null) {
            return;
        }
        String s = sub == null ? "" : sub;
        int[] prisa = clave == null ? null : clave.startsWith(JEFE) ? new int[]{3000, 2000} : URGENTES.get(clave);
        float dura = prisa != null && prisa[1] > 0 ? prisa[1] / 1000f : lectura(titulo, s, grande);
        if (clave != null && CORTOS.containsKey(clave)) {
            dura = CORTOS.get(clave);
        }
        long t = ahora();
        Aviso a = new Aviso(pr, titulo, s, grande, prisa != null, t + (prisa != null ? prisa[0] : grande ? VALE_GRANDE : VALE), dura);
        Sitio q = SITIOS.computeIfAbsent(u, k -> new Sitio());
        synchronized (q) {
            if (t < q.hasta && (titulo + '\n' + s).equals(q.puesto)) {
                return;
            }
            q.cola.removeIf(o -> o.titulo.equals(titulo));
            if (a.urgente) {
                q.cola.addFirst(a);
            } else {
                if (q.cola.size() >= MAX) {
                    Aviso sobra = null;
                    for (Aviso o : q.cola) {
                        if (!o.urgente && !o.grande) {
                            sobra = o;
                            break;
                        }
                    }
                    if (sobra == null && !grande) {
                        return;
                    }
                    if (sobra == null) {
                        q.cola.pollFirst();
                    } else {
                        q.cola.remove(sobra);
                    }
                }
                q.cola.addLast(a);
            }
            bombear(q, t);
        }
    }

    static float lectura(String titulo, String sub, boolean grande) {
        float s = 1.3f + 0.032f * (titulo.length() + sub.length()) + (grande ? 0.3f : 0);
        return Math.max(1.6f, Math.min(3.4f, s));
    }

    static void reservar(World w, double s) {
        long hasta = ahora() + (long) (Math.max(0, Math.min(8, s)) * 1000);
        for (PlayerRef pr : w.getPlayerRefs()) {
            Sitio q = pr.getUuid() == null ? null : SITIOS.computeIfAbsent(pr.getUuid(), k -> new Sitio());
            if (q != null) {
                synchronized (q) {
                    q.reserva = Math.max(q.reserva, hasta);
                }
            }
        }
    }

    static void limpiar(World w) {
        for (PlayerRef pr : w.getPlayerRefs()) {
            Sitio q = pr.getUuid() == null ? null : SITIOS.get(pr.getUuid());
            if (q != null) {
                synchronized (q) {
                    q.cola.clear();
                    q.reserva = 0;
                }
            }
        }
    }

    static void olvidar(UUID u) {
        if (u != null) {
            SITIOS.remove(u);
        }
    }

    private static void bombear(Sitio q, long t) {
        q.cola.removeIf(o -> o.caduca < t);
        if (q.cola.isEmpty()) {
            return;
        }
        if (t < q.hasta) {
            volver(q, q.hasta - t);
            return;
        }
        Aviso a = q.cola.peekFirst();
        if (t < q.reserva && !a.urgente) {
            volver(q, Math.min(500, q.reserva - t));
            return;
        }
        q.cola.pollFirst();
        q.puesto = a.titulo + '\n' + a.sub;
        q.hasta = t + (long) ((ENTRA + a.dura + SALE) * 1000) + MARGEN;
        try {
            EventTitleUtil.showEventTitleToPlayer(a.pr, Message.raw(a.titulo), Message.raw(a.sub), a.grande ? EventTitleStyle.Major : EventTitleStyle.Default,
                    EventTitleUtil.DEFAULT_ZONE, a.dura, ENTRA, SALE);
        } catch (Throwable e) {
            if (!fallo) {
                fallo = true;
                LOG.log(Level.WARNING, "[OffTheRails] Avisos: no se pudo mandar un rotulo", e);
            }
        }
        if (!q.cola.isEmpty()) {
            volver(q, q.hasta - t);
        }
    }

    private static void volver(Sitio q, long ms) {
        if (q.reloj) {
            return;
        }
        q.reloj = true;
        CompletableFuture.delayedExecutor(Math.max(20, ms), TimeUnit.MILLISECONDS).execute(() -> {
            synchronized (q) {
                q.reloj = false;
                bombear(q, ahora());
            }
        });
    }
}
