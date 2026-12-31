package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Partida {
    static final double SUELO_Y = 104.0;
    static final Vector3d ARRANQUE = new Vector3d(0.5, SUELO_Y, 0.5);

    private static final Registro LOG = Registro.R;
    static final Partida P = new Partida();

    volatile boolean iniciada;
    volatile int numero;
    volatile int tramo;
    volatile Juego activo;
    volatile World mundo;
    final Map<String, Integer> entregado = new ConcurrentHashMap<>();
    final Map<UUID, Long> enViaje = new ConcurrentHashMap<>();

    static final int REINICIO_DERROTA = 14;
    volatile long inicioMarcha;
    final AtomicInteger asaltosRechazados = new AtomicInteger(), abatidos = new AtomicInteger(), muertes = new AtomicInteger();
    volatile int cajasInicio = -1;
    final Set<UUID> conKit = ConcurrentHashMap.newKeySet();
    volatile boolean terminada;

    private Partida() {
    }

    Tramos.Tramo actual() {
        return Tramos.TRAMOS[Math.min(tramo, Tramos.TRAMOS.length - 1)];
    }

    boolean ultimo() {
        return tramo >= Tramos.TRAMOS.length - 1;
    }

    Tramos.Pedido[] encargo() {
        return ultimo() && Aros.encargoNave() ? Aros.PEDIDOS : actual().encargo();
    }

    boolean encargoCompleto() {
        for (Tramos.Pedido p : encargo()) {
            if (entregado.getOrDefault(p.item(), 0) < p.cantidad()) {
                return false;
            }
        }
        return true;
    }

    String progresoTexto() {
        StringBuilder sb = new StringBuilder();
        for (Tramos.Pedido p : encargo()) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(T.r("hstren.encargo.progreso", "item", Tramos.item(p.item()), "n",
                    Math.min(p.cantidad(), entregado.getOrDefault(p.item(), 0)), "total", p.cantidad()));
        }
        return sb.toString();
    }

    String tituloHud() {
        if (encargoCompleto()) {
            return T.r("hstren.hud.encargoCumplido");
        }
        int t = Math.min(tramo, Tramos.TRAMOS.length - 1);
        return T.r("hstren.hud.encargo", "tramo", Tramos.nombreT(t), "n", t + 1, "total", Tramos.TRAMOS.length);
    }

    java.util.List<Objetivos.Fila> filasHud(Map<String, Integer> llevan) {
        java.util.List<Objetivos.Fila> l = new java.util.ArrayList<>();
        for (Tramos.Pedido p : encargo()) {
            int dado = Math.min(p.cantidad(), entregado.getOrDefault(p.item(), 0));
            int encima = llevan == null ? 0 : Math.min(p.cantidad() - dado, llevan.getOrDefault(p.item(), 0));
            l.add(new Objetivos.Fila(Tramos.item(p.item()) + (encima > 0 ? " +" + encima : ""), dado, p.cantidad()));
        }
        return l;
    }

    boolean hayQueEntregar(Map<String, Integer> llevan) {
        if (llevan == null || llevan.isEmpty() || encargoCompleto()) {
            return false;
        }
        for (Tramos.Pedido p : encargo()) {
            if (entregado.getOrDefault(p.item(), 0) < p.cantidad() && llevan.getOrDefault(p.item(), 0) > 0) {
                return true;
            }
        }
        return false;
    }

    String tituloHud(Map<String, Integer> llevan) {
        return hayQueEntregar(llevan) ? T.r("hstren.hud.encargoLlevar") : tituloHud();
    }

    int[] totalEncargo() {
        int n = 0, t = 0;
        for (Tramos.Pedido p : encargo()) {
            n += Math.min(p.cantidad(), entregado.getOrDefault(p.item(), 0));
            t += p.cantidad();
        }
        return new int[]{n, t};
    }

    String faltaTexto() {
        StringBuilder sb = new StringBuilder();
        for (Tramos.Pedido p : encargo()) {
            int f = p.cantidad() - entregado.getOrDefault(p.item(), 0);
            if (f > 0) {
                sb.append(sb.length() > 0 ? " · " : "").append(T.r("hstren.encargo.falta", "item", Tramos.item(p.item()), "n", f));
            }
        }
        return sb.toString();
    }

    static Vector3d arranque(int t0) {
        if (t0 <= 0) {
            return new Vector3d(ARRANQUE);
        }
        int base = Tramos.tieneTunel(t0 - 1) ? Tramos.bocaSalidaV(t0 - 1) + 70 : Tramos.FV[t0 - 1] + 60;
        return new Vector3d(base + 0.5, SUELO_Y, ARRANQUE.z);
    }

    synchronized void cambiarActoCinematica(int t0, double xExacta, int fase) {
        int n = ++numero;
        iniciada = true;
        int tt = Math.max(0, Math.min(Tramos.TRAMOS.length - 1, t0));
        Vector3d arr = Double.isNaN(xExacta) ? arranque(tt) : new Vector3d(xExacta, SUELO_Y, ARRANQUE.z);
        String ruta = Tramos.ruta();
        Mundos.Reserva r = Mundos.tomar(ruta, arr.x);
        (r != null ? r.mundo : Mundos.crear(ruta)).thenAccept(w -> w.execute(() -> (r != null ? r.anclas : Anclas.preparar(w, arr.x))
                .thenAccept(anc -> Anclas.cuandoListo(w, anc, arr, () -> {
            try {
                if (n != numero || !Cinematica.activa) {
                    anc.soltarTodo();
                    retirarMundo(w, 0);
                    return;
                }
                Juego anterior = activo;
                World mundoAnterior = mundo;
                tramo = tt;
                entregado.clear();
                enAnden.set(0);
                terminada = false;
                Fases.actual = Math.max(1, Math.min(Fases.MAX, fase));
                Juego j = Juego.crear(w, tt, arr, anc);
                Juego.PARTIDAS.put(w, j);
                mundo = w;
                activo = j;
                enViaje.clear();
                LOG.log(Level.INFO, "[OffTheRails] Cinematica acto listo en " + w.getName() + " tramo=" + (tt + 1) + " x=" + (int) arr.x + " fase=" + Fases.actual);
                for (PlayerRef pr : Universe.get().getPlayers()) {
                    llevarAlTren(pr, null);
                }
                if (anterior != null && anterior != j) {
                    World wa = anterior.mundo;
                    CompletableFuture.delayedExecutor(2500, TimeUnit.MILLISECONDS).execute(() -> {
                        Juego.PARTIDAS.remove(wa, anterior);
                        anterior.retirado = true;
                        wa.execute(anterior::terminar);
                        retirarMundo(wa, 0);
                    });
                } else if (mundoAnterior != null && mundoAnterior != w) {
                    retirarMundo(mundoAnterior, 0);
                }
            } catch (Throwable fallo) {
                LOG.log(Level.SEVERE, "[OffTheRails] Cinematica: no se pudo preparar el acto", fallo);
                Cinematica.parar();
            }
        })))).exceptionally(fallo -> {
            LOG.log(Level.SEVERE, "[OffTheRails] Cinematica: no se pudo crear el mundo del acto", fallo);
            Cinematica.parar();
            return null;
        });
    }

    synchronized void reiniciarEnX(int t0, double xExacta) {
        for (Juego j : Juego.PARTIDAS.values()) {
            Juego.PARTIDAS.remove(j.mundo, j);
            j.retirado = true;
            j.mundo.execute(j::terminar);
            retirarMundo(j.mundo, 0);
        }
        World viejo = mundo;
        mundo = null;
        retirarMundo(viejo, 0);
        activo = null;
        iniciada = false;
        enViaje.clear();
        iniciar(t0, xExacta);
    }

    volatile int faseInicio = 1;
    volatile boolean atajoJefe;

    void atajo(boolean jefe) {
        Cinematica.pararSiActiva();
        faseInicio = Fases.MAX;
        atajoJefe = jefe;
        reiniciar(Tramos.primerTramo(3));
        atajoJefe = jefe;
    }
    volatile boolean pruebaDespegue;

    void prepararDespegue(int fase) {
        faseInicio = fase;
        pruebaDespegue = true;
    }

    synchronized void iniciar(int pedido) {
        iniciar(pedido, Double.NaN);
    }

    synchronized void iniciar(int pedido, double xExacta) {
        if (iniciada) {
            return;
        }
        if (pedido < 0 && Double.isNaN(xExacta) && Despegue.marca > 0 && !Cinematica.activa) {
            prepararDespegue(Despegue.marca);
            pedido = Tramos.SIERRAS;
            xExacta = Despegue.xPrueba(Despegue.marca);
        }
        boolean prueba = pruebaDespegue;
        if (pedido != Tramos.primerTramo(3)) {
            atajoJefe = false;
        }
        pruebaDespegue = false;
        iniciada = true;
        numero++;
        mundo = null;
        int t0 = Math.max(0, Math.min(Tramos.TRAMOS.length - 1, pedido >= 0 ? pedido : Integer.getInteger("hs.tren.tramo0", 0)));
        tramo = t0;
        entregado.clear();
        inicioMarcha = 0;
        asaltosRechazados.set(0);
        abatidos.set(0);
        muertes.set(0);
        conKit.clear();
        Vitrina.MEJOR.clear();
        enAnden.set(0);
        terminada = false;
        Fases.actual = Math.max(1, Math.min(Fases.MAX, faseInicio));
        faseInicio = 1;
        Ventajas.vagones = 0;
        cajasInicio = cajasGancho();
        Vector3d arr = Double.isNaN(xExacta) ? arranque(t0) : new Vector3d(xExacta, SUELO_Y, ARRANQUE.z);
        String ruta = Tramos.ruta();
        int n = numero;
        if (!Cinematica.activa) {
            Antesala.todos();
        }
        Mundos.Reserva r = Mundos.tomar(ruta, arr.x);
        if (r != null) {
            LOG.log(Level.INFO, "[OffTheRails] Partida " + n + ": usa el mundo preparado de antemano");
        }
        (r != null ? r.mundo : Mundos.crear(ruta)).thenAccept(w -> w.execute(() -> (r != null ? r.anclas : Anclas.preparar(w, arr.x))
                .thenAccept(anc -> Anclas.cuandoListo(w, anc, arr, () -> {
            try {
                if (n != numero) {
                    anc.soltarTodo();
                    retirarMundo(w, 0);
                    return;
                }
                Juego j = Juego.crear(w, t0, arr, anc);
                if (prueba) {
                    j.prepararPruebaDespegue();
                }
                Juego.PARTIDAS.put(w, j);
                mundo = w;
                activo = j;
                LOG.log(Level.INFO, "[OffTheRails] Partida " + n + " en " + w.getName() + " (" + ruta + ")" + (prueba ? " · prueba del despegue" : ""));
                for (PlayerRef pr : Universe.get().getPlayers()) {
                    if (!Antesala.dentro(pr.getUuid())) {
                        llevarAlTren(pr, null);
                    }
                }
                Antesala.listo();
            } catch (Throwable fallo) {
                LOG.log(Level.SEVERE, "[OffTheRails] No se pudo crear el tren", fallo);
                iniciada = false;
                Antesala.cerrarTodas();
            }
        })))).exceptionally(fallo -> {
            LOG.log(Level.SEVERE, "[OffTheRails] No se pudo crear el mundo de la partida (¿falta el WorldStructure " + ruta + "?)", fallo);
            iniciada = false;
            Antesala.cerrarTodas();
            return null;
        });
    }

    void llevarAlTren(PlayerRef pr, Vector3d relativo) {
        StackTraceElement[] pila = Thread.currentThread().getStackTrace();
        LOG.log(Level.INFO, "[OffTheRails][traza] llevarAlTren " + pr.getUsername() + " relativo=" + relativo + " desde "
                + (pila.length > 2 ? pila[2].getMethodName() + ":" + pila[2].getLineNumber() : "?"));
        Juego j = activo;
        if (j == null) {
            return;
        }
        UUID mundoId = pr.getWorldUuid();
        World origen = mundoId == null ? null : Universe.get().getWorld(mundoId);
        if (origen == null) {
            return;
        }
        enViaje.put(pr.getUuid(), System.currentTimeMillis());
        origen.execute(() -> {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid()) {
                return;
            }
            Vector3d piv = j.ultimaPos;
            double[] sp = Fases.actual().spawn;
            Vector3d destino = relativo == null ? Vagones.enTren(j.tren, piv, sp[0], sp[1], sp[2])
                    : Vagones.enTren(j.tren, piv, relativo.x, relativo.y, relativo.z);
            float yaw = (float) (-Math.PI / 2);
            boolean anden = relativo == null && enAnden(j);
            if (anden) {
                destino = j.via.anden(enAnden.getAndIncrement());
                yaw = 0f;
            }
            ref.getStore().putComponent(ref, Teleport.getComponentType(),
                    Teleport.createForPlayer(j.mundo, destino, new Rotation3f(0f, yaw, 0f)));
            if (anden) {
                CompletableFuture.delayedExecutor(2500, TimeUnit.MILLISECONDS).execute(() -> j.mundo.execute(
                        () -> Juego.titulo(pr, T.r("hstren.titulo.estacionSalida"), T.r("hstren.titulo.estacionSalida.sub"), true)));
            }
            j.porSubir.remove(pr.getUuid());
            j.fuera.put(pr.getUuid(), 0);
        });
    }

    synchronized void iniciar() {
        iniciar(-1, Double.NaN);
    }
    final AtomicInteger enAnden = new AtomicInteger();

    boolean enAnden(Juego j) {
        Vector3d piv = j.ultimaPos;
        return !Apertura.ACTIVA && !Cinematica.activa && j.estado == Juego.Estado.ESPERA && j.tramo == 0 && inicioMarcha == 0 && piv != null && Via.enSalida((int) Math.floor(piv.x));
    }

    boolean viajando(UUID id) {
        Long t = enViaje.get(id);
        return t != null && System.currentTimeMillis() - t < 15000;
    }

    void retirarMundo(World w, int intento) {
        if (w == null || intento > 20) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                if (Juego.PARTIDAS.containsKey(w) || w == mundo || !w.getPlayerRefs().isEmpty()) {
                    retirarMundo(w, intento + 1);
                    return;
                }
                Universe.get().removeWorldAsync(w.getName());
                LOG.log(Level.INFO, "[OffTheRails] Mundo de partida retirado: " + w.getName());
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] No se pudo retirar " + w.getName(), fallo);
            }
        }, CompletableFuture.delayedExecutor(20, TimeUnit.SECONDS));
    }

    String tiempoTexto() {
        long t0 = inicioMarcha;
        long s = t0 == 0 ? 0 : Math.max(0, (System.currentTimeMillis() - t0) / 1000);
        return s / 60 + " min " + String.format(java.util.Locale.ROOT, "%02d", s % 60) + " s";
    }

    int cajasRecogidas() {
        int i = cajasInicio, a = cajasGancho();
        return i < 0 || a < 0 ? -1 : Math.max(0, a - i);
    }

    private static volatile java.lang.reflect.Field fCajas;
    private static volatile boolean sinGancho;

    static int cajasGancho() {
        if (sinGancho) {
            return -1;
        }
        try {
            java.lang.reflect.Field f = fCajas;
            if (f == null) {
                ClassLoader cl = Partida.class.getClassLoader();
                f = Class.forName("com.hubsocial.tren.gancho.Cajas", true, cl).getDeclaredField("recogidas");
                f.setAccessible(true);
                fCajas = f;
            }
            return f.getInt(null);
        } catch (Throwable fallo) {
            sinGancho = true;
            LOG.log(Level.WARNING, "[OffTheRails] No se pudo leer Cajas.recogidas de HS_TrenGancho (el resumen va sin cajas)", fallo);
            return -1;
        }
    }

    synchronized void derrota(String motivo) {
        Juego j = activo;
        if (terminada) {
            return;
        }
        terminada = true;
        int n = numero;
        if (j != null) {
            j.mundo.execute(() -> j.derrota(motivo == null ? T.r("hstren.derrota.generica") : motivo));
        }
        reiniciarEn(j == null ? 1 : REINICIO_DERROTA, n);
    }

    void reiniciarEn(int segundos, int n) {
        Mundos.reservar(Tramos.ruta(), arranque(0).x);
        Mundos.reservarAtajo();
        CompletableFuture.runAsync(() -> {
            if (esPartida(n)) {
                Cinematica.pararSiActiva();
                reiniciarSi(n);
            }
        }, CompletableFuture.delayedExecutor(segundos, TimeUnit.SECONDS));
    }

    private synchronized boolean esPartida(int n) {
        return numero == n;
    }

    private synchronized void reiniciarSi(int n) {
        if (numero == n) {
            reiniciar();
        }
    }

    synchronized void reiniciar() {
        reiniciar(-1);
    }

    synchronized void reiniciar(int t0) {
        for (Juego j : Juego.PARTIDAS.values()) {
            Juego.PARTIDAS.remove(j.mundo, j);
            j.retirado = true;
            j.mundo.execute(j::terminar);
            retirarMundo(j.mundo, 0);
        }
        World viejo = mundo;
        mundo = null;
        retirarMundo(viejo, 0);
        activo = null;
        iniciada = false;
        enViaje.clear();
        iniciar(t0);
    }
}
