package com.hubsocial.tren;

import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.config.WorldWorldMapConfig;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.IWorldGenProvider;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.bson.BsonDocument;
import org.bson.BsonString;

final class Mundos {
    private static final String SESION = Long.toString(System.currentTimeMillis() / 1000L, 36);
    private static final Registro LOG = Registro.R;
    static final int MAPA_RADIO = 10;

    private Mundos() {
    }

    static IWorldGenProvider proveedor(String estructura) {
        BsonDocument gen = new BsonDocument("Type", new BsonString("HytaleGenerator")).append("WorldStructure", new BsonString(estructura));
        return IWorldGenProvider.CODEC.decode(gen);
    }

    static CompletableFuture<World> crear(String estructura) {
        return crear(estructura, "hs_tren_" + SESION + "_p" + Partida.P.numero);
    }

    private static CompletableFuture<World> crear(String estructura, String nombre) {
        Universe u = Universe.get();
        World ya = u.getWorld(nombre);
        if (ya != null) {
            return CompletableFuture.completedFuture(ya);
        }
        WorldConfig c = new WorldConfig();
        c.setSeed(ThreadLocalRandom.current().nextLong());
        c.setWorldGenProvider(proveedor(estructura));
        c.setDeleteOnRemove(true);
        c.setDeleteOnUniverseStart(true);
        try {
            WorldWorldMapConfig mapa = new WorldWorldMapConfig();
            mapa.setViewRadiusMin(Math.min(3, MAPA_RADIO));
            mapa.setViewRadiusMax(MAPA_RADIO);
            c.setWorldMapConfig(mapa);
        } catch (Throwable t) {
            LOG.log(java.util.logging.Level.WARNING, "[OffTheRails] Sin tope de radio del mapa: " + t);
        }
        return u.makeWorld(nombre, u.validateWorldPath(nombre), c).thenApply(w -> {
            GenEstirado.instalar(w);
            return w;
        });
    }

    static final class Reserva {
        final String estructura;
        final double x;
        final CompletableFuture<World> mundo;
        final CompletableFuture<Anclas> anclas;

        Reserva(String estructura, double x, CompletableFuture<World> mundo, CompletableFuture<Anclas> anclas) {
            this.estructura = estructura;
            this.x = x;
            this.mundo = mundo;
            this.anclas = anclas;
        }
    }

    private static Reserva reserva;
    private static final Map<Double, Reserva> CINE = new ConcurrentHashMap<>();
    private static int reservas;

    static synchronized void reservar(String estructura, double x) {
        if (reserva != null && !reserva.mundo.isCompletedExceptionally()) {
            return;
        }
        reserva = null;
        reserva = nueva(estructura, x);
    }

    static synchronized void reservarCine(String estructura, double x) {
        Reserva r = CINE.get(x);
        if (r != null && r.estructura.equals(estructura) && !r.mundo.isCompletedExceptionally() && !r.anclas.isCompletedExceptionally()) {
            return;
        }
        Reserva n = nueva(estructura, x);
        if (n != null) {
            CINE.put(x, n);
        }
    }

    static void reservarAtajo() {
        if ("false".equals(System.getProperty("hs.tren.atajo"))) {
            return;
        }
        Reserva r;
        synchronized (Mundos.class) {
            r = reserva;
        }
        double x = Partida.arranque(Tramos.primerTramo(3)).x;
        if (r == null) {
            reservarCine(Tramos.ruta(), x);
        } else {
            r.anclas.whenComplete((a, fallo) -> reservarCine(Tramos.ruta(), x));
        }
    }

    static boolean enCine(double x) {
        return CINE.containsKey(x);
    }

    static synchronized int cineListos() {
        int n = 0;
        for (Reserva r : CINE.values()) {
            if (r.anclas.isDone()) {
                n++;
            }
        }
        return n;
    }

    static int cineTotal() {
        return CINE.size();
    }

    static synchronized void soltarCine() {
        for (Reserva r : CINE.values()) {
            r.anclas.thenAccept(a -> r.mundo.thenAccept(w -> w.execute(a::soltarTodo)));
            r.mundo.thenAccept(w -> Partida.P.retirarMundo(w, 0));
        }
        CINE.clear();
    }

    private static Reserva nueva(String estructura, double x) {
        try {
            String nombre = "hs_tren_" + SESION + "_r" + (++reservas);
            CompletableFuture<World> fw = crear(estructura, nombre);
            CompletableFuture<Anclas> fa = new CompletableFuture<>();
            fw.whenComplete((w, fallo) -> {
                if (fallo != null || w == null) {
                    fa.completeExceptionally(fallo != null ? fallo : new IllegalStateException("sin mundo"));
                    return;
                }
                w.execute(() -> Anclas.preparar(w, x).whenComplete((a, f2) -> {
                    if (f2 != null) {
                        fa.completeExceptionally(f2);
                    } else {
                        fa.complete(a);
                    }
                }));
            });
            LOG.info("[OffTheRails] Preparando de antemano el mundo de la partida siguiente: " + nombre + " (x " + (int) x + ")");
            return new Reserva(estructura, x, fw, fa);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] No se pudo reservar el mundo de la partida siguiente", fallo);
            return null;
        }
    }

    static synchronized void reservarForzado(String estructura, double x) {
        if (reserva != null && reserva.estructura.equals(estructura) && reserva.x == x && !reserva.mundo.isCompletedExceptionally()) {
            return;
        }
        if (reserva != null) {
            Reserva vieja = reserva;
            reserva = null;
            vieja.anclas.thenAccept(a -> vieja.mundo.thenAccept(w -> w.execute(a::soltarTodo)));
            vieja.mundo.thenAccept(w -> Partida.P.retirarMundo(w, 0));
        }
        reservar(estructura, x);
    }

    static synchronized Reserva tomar(String estructura, double x) {
        Reserva c = CINE.get(x);
        if (c != null && c.estructura.equals(estructura)) {
            CINE.remove(x);
            if (!c.mundo.isCompletedExceptionally() && !c.anclas.isCompletedExceptionally()) {
                return c;
            }
            c.mundo.thenAccept(w -> Partida.P.retirarMundo(w, 0));
        }
        Reserva r = reserva;
        if (r == null || r.mundo.isCompletedExceptionally() || r.anclas.isCompletedExceptionally()) {
            reserva = null;
            if (r != null) {
                r.mundo.thenAccept(w -> Partida.P.retirarMundo(w, 0));
            }
            return null;
        }
        if (!r.estructura.equals(estructura) || r.x != x) {
            return null;
        }
        reserva = null;
        return r;
    }
}
