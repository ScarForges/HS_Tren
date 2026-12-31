package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.EventTitleStyle;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.EventTitleUtil;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Juego {
    enum Estado { ESPERA, MARCHA, TUNEL, JEFE, FINAL }

    static final Map<World, Juego> PARTIDAS = new ConcurrentHashMap<>();
    static final int CUENTA = 8;
    static final double RADIO_PESCA = 4.0;
    static final int GRACIA = 1;
    static final double RADIO_PERDIDO = 120;
    static final int EXCAVAR_A = 450;
    static final double IMPULSO = 1.9;
    static final double COLA_PEQ = 3.5, COLA_GRANDE = 5.0;
    static final int SIERRA_A_LA_VISTA = 320;
    static final double ESTACION_LENTO = 0.7;
    static final double PARADO = 0.2;

    private static final Registro LOG = Registro.R;

    final World mundo;
    final int tramo;
    final Tren tren;
    final Via via;
    final Anclas anclas;
    Efectos efectos = new Efectos();
    final Asaltos asaltos = new Asaltos(this);
    final Jefe jefe = new Jefe(this);
    final Momentos momentos = new Momentos(this);
    final Faenas faenas = new Faenas(this);
    Estado estado;
    double cuenta = CUENTA;
    double velocidadForzada = -1;
    volatile Vector3d ultimaPos;
    boolean pasoPendiente, pendSegundo, pendCuarto;
    float pendDt;
    private boolean salidaAnunciada;
    private String novedadPendiente;
    volatile boolean retirado;
    boolean abierto, impulso;
    volatile double segundosTapia;
    private final ArrayDeque<String[]> cola = new ArrayDeque<>();
    private double colaEspera;
    private boolean tutorial;
    private int vivosAntes;
    private boolean sierraVista, paradoAntes, primeraEstacion = true;
    private int ultimaEstacion = Integer.MIN_VALUE;
    static final double ANDEN_MAX = 45;
    private double anden;
    private boolean andenLlamado;
    private int miradorPlano;
    private int tunelPlano, puentePlano = Integer.MIN_VALUE;
    private boolean despegueHecho;

    final Map<UUID, Integer> fuera = new ConcurrentHashMap<>();
    final Set<UUID> muertos = ConcurrentHashMap.newKeySet();
    final Set<UUID> porSubir = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Vector3d> sitio = new ConcurrentHashMap<>();
    final VidaTren vidaTren = new VidaTren(this);
    String[] nota;

    private Juego(World mundo, int tramo, Tren tren, Via via, Estado estado, Anclas anclas) {
        this.anclas = anclas;
        this.mundo = mundo;
        this.tramo = tramo;
        this.tren = tren;
        this.via = via;
        this.estado = estado;
    }

    static Juego crear(World mundo, int tramo, Vector3d pivote, Anclas anclas) {
        if (anclas == null) {
            anclas = new Anclas(mundo, pivote.y);
        }
        anclas.tomada = true;
        Frontera.actual = Frontera.de(mundo);
        Frontera.actual.saltarA(tramo);
        Tramos.refrescar();
        anclas.actualizar(pivote.x);
        int cz = (int) Math.floor(pivote.z);
        int fy = (int) Math.floor(pivote.y);
        int x0 = (int) Math.floor(pivote.x);
        Via via = new Via(mundo, cz, fy, x0 - 20);
        for (int k = 0; k < Math.min(tramo, Tramos.TUNELES); k++) {
            via.abierto[k] = true;
        }
        via.abrirHasta(x0 + Via.DELANTE, 400);
        Tren tren = Tren.crear(mundo, pivote);
        anclas.anclarGrid(tren.chunkGrid);
        for (com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid g : tren.porAnclar) {
            anclas.anclarGrid(g);
        }
        tren.porAnclar.clear();
        boolean directo = Cinematica.activa || tramo > 0;
        Juego j = new Juego(mundo, tramo, tren, via, directo ? Estado.MARCHA : Estado.ESPERA, anclas);
        j.cuenta = directo ? 0 : CUENTA;
        j.abierto = Cinematica.activa;
        j.ultimaPos = new Vector3d(pivote);
        j.salidaAnunciada = true;
        j.tutorial = tramo == 0 && !Cinematica.activa;
        j.paradoAntes = !directo;
        if (tramo >= Tramos.TRAMOS.length - 1) {
            Aros.olvidar();
        }
        tren.velocidad = directo ? velocidadTramo(Tramos.TRAMOS[tramo]) : 0;
        tren.pedirMesas(tramo);
        LOG.log(Level.INFO, "[OffTheRails] Tren en " + mundo.getName() + ", tramo " + (tramo + 1) + " (" + Tramos.TRAMOS[tramo].nombre() + ")");
        return j;
    }

    boolean pruebaDespegue;
    final Apertura apertura = new Apertura(this);
    private boolean clienteListo;
    private double paraJefe = 5;

    boolean hayCliente() {
        return clienteListo;
    }

    void clienteListo() {
        clienteListo = true;
        apertura.clienteListo();
    }

    void prepararPruebaDespegue() {
        pruebaDespegue = true;
        abierto = true;
        if (tramo >= 0 && tramo < via.abierto.length) {
            via.abierto[tramo] = true;
        }
        estado = Estado.ESPERA;
        cuenta = 4;
        tren.velocidad = 0;
    }

    static double frente(Vector3d p) {
        return p.x - Diseno.PIVOTE_X + Diseno.LX;
    }

    void paso(float dt, boolean segundo, boolean cuarto) {
        if (retirado) {
            return;
        }
        Vector3d p = tren.posicion();
        if (p == null) {
            return;
        }
        ultimaPos = p;
        tren.mando.reloj += dt;
        Espacio.flotar(this, dt);
        Vagones.paso(this);
        Serpiente.paso(this, dt);
        Aros.paso(this, dt);
        GlobosGoblin.paso(this, dt);
        Acoso.paso(this, dt);
        Escena.paso(this, dt);
        Musica.paso(this, dt);
        Laser.paso(this, dt);
        Nave.hudes(this, dt);
        Partida pa = Partida.P;
        Store<EntityStore> store = mundo.getEntityStore().getStore();
        Planos.seguir(this, p, store);
        Cinematica.paso(this, dt, p, store);
        Tramos.Tramo t = Tramos.TRAMOS[tramo];
        if (tren.reconstruyendo() && !store.isProcessing()) {
            try {
                if (tren.reconstruir(BLOQUES_POR_PASO)) {
                    faseLista(p, store);
                }
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Fallo al cambiar de fase el tren", fallo);
            }
        }
        colaPaso(dt);
        try {
            Tutorial.paso(this);
            Cubi.de(mundo).paso(p);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Fallo en Cubi", fallo);
        }

        tren.mando.bajandoTurbo = false;
        switch (estado) {
            case ESPERA -> {
                if (Cinematica.activa) {
                    estado = Estado.MARCHA;
                    cuenta = 0;
                    break;
                }
                if (apertura.toca()) {
                    if (apertura.lista(dt, hayPasajero(p, store))) {
                        cuenta = 0;
                        estado = Estado.MARCHA;
                        pa.inicioMarcha = System.currentTimeMillis();
                        cola.clear();
                        tren.velocidad = velocidad(t) * Apertura.MULT;
                        Tutorial.empezarCallado(this);
                        apertura.empezar();
                        Efectos.silbato(tren, mundo);
                        titularTodos(Tramos.nombreZona(Tramos.zona(tramo)), Tramos.nombreT(t));
                    }
                    break;
                }
                double antes = cuenta;
                boolean deSalida = pa.enAnden(this);
                if (cuenta > 0 && !hayPasajero(p, store)) {
                    if (!deSalida || mundo.getPlayerRefs().isEmpty()) {
                        break;
                    }
                    anden += dt;
                    if (!andenLlamado && anden > 4) {
                        andenLlamado = true;
                        Cubi.comentar(mundo, "anden", T.r("hstren.cubi.anden"), "Saltito", true);
                    }
                    if (anden < ANDEN_MAX) {
                        break;
                    }
                    cuenta = Math.min(cuenta, 6);
                }
                if (tutorial) {
                    Tutorial.empezar(this);
                }
                cuenta -= dt;
                cuenta = faenas.salida(cuenta, dt);
                int s = (int) Math.ceil(cuenta);
                if ((tramo == 0 || pruebaDespegue) && pa.inicioMarcha == 0 && (int) Math.ceil(antes) != s && s <= 3 && s > 0) {
                    titularTodosPeq(T.r("hstren.titulo.arrancaEn", "n", s), "");
                }
                if (cuenta <= 0) {
                    estado = Estado.MARCHA;
                    if (pa.inicioMarcha == 0) {
                        pa.inicioMarcha = System.currentTimeMillis();
                    }
                    cola.clear();
                    Efectos.silbato(tren, mundo);
                    int z = Tramos.zona(tramo);
                    if (pruebaDespegue) {
                        titularTodos(T.r("hstren.despegue.prueba"), T.r("hstren.despegue.prueba.sub"));
                    } else {
                        titularTodos(Tramos.nombreZona(z), T.r("hstren.titulo.tramoPista", "tramo", Tramos.nombreT(t), "pista", Tramos.pistaT(t)));
                        encolarEncargo(t);
                        Cubi.mirador(this, false);
                    }
                    if (deSalida) {
                        Planos.salida(this, p, store);
                    }
                }
            }
            case MARCHA -> {
                if (tramo < Tramos.TUNELES && p.x >= Tramos.FRONTERA[tramo]) {
                    avanzarNivel();
                    return;
                }
                sierraALaVista(p);
                Mando m = tren.mando;
                double frenoAsaltos = m.turbo() ? Math.max(1, asaltos.multVelocidad()) : asaltos.multVelocidad();
                double pedida = controlTunel(p, m.conTurbo(velocidad(t) * frenoAsaltos * estacion(p) * apertura.mult(momentos.multVelocidad()) * faenas.mult()), dt, store);
                m.bajandoTurbo = !m.turbo() && m.turboHasta > 0 && m.reloj - m.turboHasta < Mando.BAJADA_DURA && velocidadForzada != 0
                        && abierto && tren.velocidad > pedida + 0.3;
                double nueva = m.bajandoTurbo ? Mando.rampa(tren.velocidad, pedida, dt, Mando.FRENO_SUAVE) : Mando.rampa(tren.velocidad, pedida, dt);
                tren.velocidad = abierto ? nueva : Math.min(nueva, pedida);
                if (!salidaAnunciada && tramo > 0 && !Relevo.enCurso(tren) && (Despegue.anunciarYa(this)
                        || (!Despegue.enCurso(tren) && p.x - 12 > Tramos.bocaSalida(tramo - 1)))) {
                    salidaAnunciada = true;
                    Efectos.silbato(tren, mundo);
                    int z = Tramos.zona(tramo), zAntes = Tramos.zona(tramo - 1);
                    if (z != zAntes) {
                        titularTodos(T.r("hstren.titulo.zonaNueva", "zona", Tramos.nombreZona(z)),
                                T.r("hstren.titulo.tramoPista", "tramo", Tramos.nombreT(t), "pista", Tramos.pistaT(t)));
                    } else {
                        titularTodos(T.r("hstren.titulo.zonaTramo", "zona", Tramos.nombreZona(z), "tramo", Tramos.nombreT(t)), Tramos.pistaT(t));
                    }
                    encolarEncargo(t);
                    if (novedadPendiente != null) {
                        novedad(novedadPendiente);
                    }
                    String mesa = Mesas.nueva(tramo);
                    if (mesa != null) {
                        String donde = Fases.actual().dondeMesas;
                        encolar(T.r("hstren.titulo.mesaNueva"), T.r("hstren.titulo.mesaNueva.sub", "mesa", mesa, "donde", donde));
                        Cubi.comentar(mundo, "mesa" + tramo, T.r("hstren.cubi.mesaNueva", "donde", donde, "mesa", mesa), "Saltito", false);
                    }
                    Cubi.mirador(this, false);
                }
            }
            case TUNEL -> tren.velocidad = Mando.rampa(tren.velocidad, tren.mando.conTurbo(velocidad(t)), dt);
            case JEFE -> tren.velocidad = jefe.velocidad(tren.velocidad, velocidadForzada, dt);
            case FINAL -> tren.velocidad = Math.max(0, tren.velocidad - Jefe.FRENADA * dt);
        }
        if (!Cinematica.activa && tramo > 0 && Tramos.tieneTunel(tramo - 1) && miradorPlano < tramo && (estado == Estado.MARCHA || estado == Estado.TUNEL)) {
            int boca = Tramos.bocaSalida(tramo - 1);
            double fr = p.x + Fases.actual().x1 + 1;
            if (Relevo.enCurso(tren)) {
                miradorPlano = tramo;
            } else if (fr >= boca - 16 && fr < boca + 4) {
                miradorPlano = tramo;
                Planos.mirador(this, boca, store);
            }
        }
        if (estado == Estado.MARCHA) {
            double fr = p.x + Fases.actual().x1 + 1;
            if (tramo == Tramos.SIERRAS && abierto && !despegueHecho && (!Cinematica.activa || Cinematica.rodando(this))
                    && Despegue.empezar(this, fr, store)) {
                despegueHecho = true;
            }
            if (!Cinematica.activa && abierto && Tramos.tieneTunel(tramo) && tunelPlano <= tramo) {
                int boca = Tramos.bocaEntrada(tramo);
                double dist = Math.max(12, Math.min(32, tren.velocidad * 2.5));
                if (Relevo.empezar(this, p, fr, boca, store)) {
                    tunelPlano = tramo + 1;
                } else if (!Relevo.toca(this) && fr >= boca - dist && fr < boca - 4) {
                    tunelPlano = tramo + 1;
                    Planos.tunel(this, boca, store);
                }
            }
            if (!Cinematica.activa && Tramos.zona(tramo) <= 2) {
                int[] pu = via.puenteDesde(fr + 4);
                double distPuente = Math.max(8, Math.min(22, tren.velocidad * 1.6));
                if (pu != null && pu[0] != puentePlano && pu[0] - fr <= distPuente) {
                    puentePlano = pu[0];
                    if (tramo < 3 && !apertura.activa()) {
                        Planos.puente(this, pu[0], pu[1], pu[2], store);
                    }
                    if (!apertura.activa()) Cubi.comentar(mundo, "puente" + pu[0], Tramos.zona(tramo) == 2
                            ? T.r("hstren.cubi.viaductoAbismo")
                            : T.r("hstren.cubi.viaducto"), "Saltito", false);
                }
            }
            if (Tramos.zona(tramo) == 3 && cuarto) {
                Fases.Fase f = Fases.actual();
                Efectos.fx(mundo, Efectos.P_VAPOR, Vagones.enTren(tren, p, f.x0 - 1, -2.2, 0), 1.4f);
                Efectos.fx(mundo, Efectos.P_CHISPAS, Vagones.enTren(tren, p, f.x0 - 2, -2.4, 2), 1.0f);
                Efectos.fx(mundo, Efectos.P_CHISPAS, Vagones.enTren(tren, p, f.x0 - 2, -2.4, -2), 1.0f);
            }
        }

        Despegue.paso(this, dt, p, store);
        Relevo.paso(this, dt, p, store);
        boolean turboViaje = estado != Estado.JEFE && tren.mando.turbo();
        efectos.aTope = (impulso && tramo < Tramos.TUNELES && Tramos.bocaEntrada(tramo) - frente(p) < 200)
                || (tramo > 0 && !salidaAnunciada && estado == Estado.MARCHA)
                || turboViaje;
        tren.salto.turbo = turboViaje ? Mando.SALTO_TURBO : 1;
        if (cuarto) {
            mando(segundo);
        }
        if (segundo) {
            Espacio.saltos(this, store);
            Nave.avisar(this);
        }
        efectos.via = via;
        efectos.paso(tren, mundo, dt);
        boolean paradoAhora = tren.velocidad < PARADO;
        if (paradoAntes && !paradoAhora && (estado == Estado.MARCHA || estado == Estado.JEFE)) {
            alArrancar(p, store);
        }
        paradoAntes = paradoAhora;
        try {
            asaltos.paso(new Vector3d(p.x, tren.baseY + tren.navY, p.z), dt, segundo, store);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Fallo en los asaltos", fallo);
        }
        try {
            jefe.paso(p, dt, segundo, store);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Fallo en el jefe final", fallo);
        }
        try {
            Ruedas.paso(this, store);
            if (Nave.modo(this) || Despegue.enVuelo(tren)) {
                Nave.pasoOjo(this, store);
            } else {
                Nave.quitarOjo();
            }
            Adornos.paso(this, store);
            momentos.paso(p, dt, store);
            apertura.paso(p, dt, store);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Fallo en el momento del bioma", fallo);
        }
        try {
            faenas.paso(p, dt, store);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Fallo en las faenas de a bordo", fallo);
            faenas.limpiar();
        }
        int objetivo = (int) p.x + Via.DELANTE;
        if (tramo < Tramos.SIERRAS && abierto && Tramos.bocaEntrada(tramo) - frente(p) <= EXCAVAR_A) {
            objetivo = Math.max(objetivo, Tramos.bocaSalida(tramo) + 45);
        }
        anclas.hastaExtra = objetivo + (tramo >= Tramos.TUNELES || Despegue.enCurso(tren) ? 192 : 32);
        via.abrirHasta(objetivo, Via.PRESUPUESTO + (int) Math.ceil(tren.velocidad * dt) + 1);
        try {
            Vitrina.paso(this, store);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Fallo en la vitrina de las mesas", fallo);
        }
        if (pa.atajoJefe && clienteListo && estado == Estado.MARCHA && tramo >= Tramos.TUNELES && (paraJefe -= dt) <= 0) {
            pa.atajoJefe = false;
            iniciarJefe();
        }
        if (cuarto || segundo) {
            Rotulos.resaltar(this);
            double fx = p.x - Diseno.PIVOTE_X + Diseno.LX + 24, z0 = p.z - Diseno.PIVOTE_Z + 1, z1 = p.z - Diseno.PIVOTE_Z + Diseno.LZ - 1;
            boolean listo = anclas.enTick(fx, p.y, z0) && anclas.enTick(fx, p.y, z1)
                    && anclas.enTick(p.x, p.y, z0) && anclas.enTick(p.x, p.y, z1);
            if (listo) {
                double cabe = Math.max(24, tren.velocidad * Nave.multAvance() * (tramo >= Tramos.TUNELES ? 4 : 3));
                double libre = anclas.libre(fx, p.y, z0, z1, cabe);
                tren.ritmoCarga = libre >= cabe ? 1 : Math.max(0.3, libre / cabe);
            } else {
                anclas.actualizar(p.x);
            }
            if (listo != !tren.frenoCarga) {
                tren.frenoCarga = !listo;
                if (!listo) {
                    LOG.info("[OffTheRails] " + mundo.getName() + ": el tren espera a que se genere la via de delante (x=" + (int) fx + ")");
                }
            }
        }
        if (segundo) {
            Frontera fr = Frontera.de(mundo);
            Frontera.actual = fr;
            fr.refrescar(frente(p));
            if (abierto && tramo < Tramos.TUNELES) {
                fr.fijar(tramo, frente(p));
            }
            Tramos.refrescar();
            anclas.actualizar(p.x);
            if (!tren.reconstruyendo()) {
                tren.pedirExtras(Ventajas.carga);
            }
            tren.colocarMesas();
            try {
                Rotulos.sincronizar(this);
                asaltoCubi();
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] Fallo en los rotulos", fallo);
            }
            via.limpiarDetras(p.x + Fases.actual().x0);
            traerRezagados();
            tunelInforme(p);
        }

        for (PlayerRef pr : mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid()) {
                continue;
            }
            UUID id = pr.getUuid();
            if (store.getComponent(ref, DeathComponent.getComponentType()) != null) {
                if (muertos.add(id)) {
                    fuera.remove(id);
                    pa.muertes.incrementAndGet();
                    vaciar(pr, ref, store);
                }
                continue;
            }
            if (muertos.remove(id)) {
                reaparecido(pr, ref, store);
                LOG.log(Level.INFO, "[OffTheRails][traza] " + pr.getUsername() + " reaparecido: se le devolvera al tren");
                porSubir.add(id);
            }
            if (porSubir.remove(id)) {
                pa.llevarAlTren(pr, null);
                saludo(pr);
                continue;
            }
            TransformComponent tj = store.getComponent(ref, TransformComponent.getComponentType());
            if (tj == null) {
                continue;
            }
            Vector3d pj = tj.getPosition();
            boolean encima = tren.encima(p, pj) || Nave.pilotando(id);
            if (encima) {
                pa.enViaje.remove(id);
                if (segundo && pa.conKit.add(id)) {
                    kit(pr, ref, store);
                }
                var mov = tramo == 0 && segundo
                        ? store.getComponent(ref, com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent.getComponentType()) : null;
                if (mov != null && mov.getMovementStates() != null && mov.getMovementStates().onGround) {
                    Vector3d l = Vagones.aLocal(tren, p, pj);
                    if (l.y > -0.5) {
                        sitio.put(id, l);
                    }
                }
            }
            if (Via.HAY_NODOS && cuarto && encima) {
                pescar(pr, ref, store, pj);
            }
            if (cuarto && encima && estado == Estado.MARCHA && (enCaldera(p, pj) || junto(p, pj))) {
                entregar(pr, ref, store);
            }
            if (segundo) {
                revisarFuera(pr, ref, p, pj, encima || tren.zonaSegura(p, pj));
            }
        }
    }

    private double controlTunel(Vector3d p, double v, float dt, Store<EntityStore> store) {
        boolean ultimo = tramo >= Tramos.TUNELES;
        double fr = frente(p);
        if (!abierto) {
            cartelTapia(false, 0, dt);
            segundosTapia = 0;
            sigueAviso(fr);
            return v;
        }
        anclas.desdeExtra = Integer.MAX_VALUE;
        cartelTapia(false, 0, dt);
        segundosTapia = 0;
        if (impulso && !ultimo) {
            if (tramo == Tramos.SIERRAS) {
                return Math.min(v * IMPULSO, Despegue.V_RAMPA * 0.7 + 0.1 * Math.max(0, Tramos.FRONTERA[tramo] - fr - 110));
            }
            return v * IMPULSO;
        }
        return v;
    }

    volatile int vueltas;

    private void sigueAviso(double fr) {
        if (vueltas > 0 || Cinematica.activa || estado != Estado.MARCHA || !Tramos.enRepeticion(fr)) {
            return;
        }
        vueltas++;
        String falta = Partida.P.faltaTexto();
        titularTodosPeq(T.r("hstren.titulo.vuelta"), tramo >= Tramos.TUNELES ? T.r("hstren.titulo.gobliterator.cerrado")
                : falta.isEmpty() ? T.r("hstren.titulo.vuelta.echad") : T.r("hstren.titulo.vuelta.falta", "falta", falta));
        LOG.info("[OffTheRails] " + mundo.getName() + ": tramo " + (tramo + 1) + " alargado esperando el encargo (x " + (int) fr + ")");
    }

    private Entidades.Ent cartel;
    private String cartelPuesto;
    private double cartelReloj, cartelChispas;

    private void cartelTapia(boolean quiero, int boca, float dt) {
        if (!quiero || Cinematica.activa) {
            quitarCartel();
            return;
        }
        cartelReloj -= dt;
        cartelChispas -= dt;
        Vector3d sitio = new Vector3d(boca - 0.6, via.fy + 0.2, via.cz + 0.5);
        if (cartelChispas <= 0) {
            cartelChispas = 1.6;
            for (int dz = -2; dz <= 2; dz += 2) {
                Efectos.fx(mundo, Efectos.P_CUEVA, new Vector3d(boca - 0.3, via.fy + 1.5 + Math.abs(dz) * 0.4, via.cz + 0.5 + dz), 1.2f);
            }
        }
        if (cartelReloj > 0 && cartel != null && cartel.viva()) {
            return;
        }
        cartelReloj = 1.0;
        int[] tot = Partida.P.totalEncargo();
        String texto = T.resolver(T.r("hstren.tapia.cartel", "n", tot[0], "total", tot[1]), T.idiomaMundo(mundo));
        if (cartel != null && cartel.viva()) {
            if (!texto.equals(cartelPuesto)) {
                com.hypixel.hytale.server.core.asset.type.model.config.Model m = Entidades.modeloTexto(Entidades.ROTULO, Texto.piezas(texto, -1, null, null, null), Texto.lineas(texto));
                if (m != null) {
                    Entidades.cambiarModelo(cartel, m);
                    cartelPuesto = texto;
                }
            }
            return;
        }
        Store<EntityStore> st = mundo.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        com.hypixel.hytale.server.core.asset.type.model.config.Model m = Entidades.modeloTexto(Entidades.ROTULO, Texto.piezas(texto, -1, null, null, null), Texto.lineas(texto));
        float yaw = (float) Math.atan2(10.0, 0.0);
        cartel = Entidades.crear(st, m, sitio, yaw, 1.7f, false, null);
        cartelPuesto = texto;
    }

    private void quitarCartel() {
        if (cartel != null) {
            Entidades.quitar(cartel);
            cartel = null;
            cartelPuesto = null;
            cartelReloj = 0;
        }
    }

    private void sierraALaVista(Vector3d p) {
        if (sierraVista) {
            return;
        }
        boolean ultimo = tramo >= Tramos.TUNELES;
        if (!abierto && !ultimo) {
            return;
        }
        int boca = ultimo ? Tramos.FRONTERA[Tramos.FRONTERA.length - 1] : Tramos.bocaEntrada(tramo);
        if (boca - frente(p) > SIERRA_A_LA_VISTA) {
            return;
        }
        sierraVista = true;
        Efectos.silbato(tren, mundo);
        if (ultimo) {
            titularTodos(T.r("hstren.titulo.gobliterator"), abierto ? T.r("hstren.titulo.gobliterator.abierto") : T.r("hstren.titulo.gobliterator.cerrado"));
        } else if (!Tramos.tieneTunel(tramo)) {
            titularTodos(T.r("hstren.titulo.rampaVista"), abierto ? T.r("hstren.titulo.rampaVista.abierto")
                    : T.r("hstren.titulo.rampaVista.cerrado"));
            Cubi.comentar(mundo, "sierra" + tramo, abierto ? T.r("hstren.cubi.rampa.abierto")
                    : T.r("hstren.cubi.rampa.cerrado"), "GiroEntero", true);
        } else {
            Tramos.Tramo sig = Tramos.TRAMOS[tramo + 1];
            titularTodos(T.r("hstren.titulo.sierra", "del", Tramos.delT(sig)), abierto ? T.r("hstren.titulo.sierra.abierto")
                    : T.r("hstren.titulo.sierra.cerrado"));
            Cubi.comentar(mundo, "sierra" + tramo, abierto ? T.r("hstren.cubi.sierra.abierto")
                    : T.r("hstren.cubi.sierra.cerrado"), "Pensar", true);
        }
    }

    private double estacion(Vector3d p) {
        if (apertura.activa()) {
            return 1;
        }
        int px = (int) Math.floor(p.x);
        int x0 = Integer.MIN_VALUE;
        Fases.Fase fa = Fases.actual();
        for (int x = px + fa.x0; x <= px + fa.x1 && x0 == Integer.MIN_VALUE; x += 7) {
            x0 = Via.estacionDe(x);
        }
        if (x0 == Integer.MIN_VALUE) {
            return 1;
        }
        if (x0 != ultimaEstacion) {
            ultimaEstacion = x0;
            Efectos.silbato(tren, mundo);
            if (primeraEstacion) {
                Cubi.comentar(mundo, "estacion", T.r("hstren.cubi.estacion"), "Saltito", true);
            }
            primeraEstacion = false;
        }
        return ESTACION_LENTO;
    }

    private void alArrancar(Vector3d p, Store<EntityStore> store) {
        Efectos.arranque(tren, mundo);
        Partida pa = Partida.P;
        boolean alguien = false;
        for (PlayerRef pr : mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid() || store.getComponent(ref, DeathComponent.getComponentType()) != null) {
                continue;
            }
            TransformComponent tj = store.getComponent(ref, TransformComponent.getComponentType());
            if (tj != null && !tren.encima(p, tj.getPosition()) && !pa.viajando(pr.getUuid()) && !Nave.pilotando(pr.getUuid())) {
                pa.llevarAlTren(pr, null);
                alguien = true;
            }
        }
        if (alguien) {
            encolar(T.r("hstren.titulo.alTren"), T.r("hstren.titulo.alTren.sub"));
        }
        try {
            asaltos.alArrancar(p, store);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Fallo al bajar a los asaltantes del tren", fallo);
        }
    }

    private void tunelInforme(Vector3d p) {
        int k = -1;
        if (tramo > 0 && Tramos.tieneTunel(tramo - 1) && p.x + Fases.actual().x0 - 48 <= Tramos.bocaSalida(tramo - 1) + 6) {
            k = tramo - 1;
        } else if (Tramos.tieneTunel(tramo)) {
            k = tramo;
        }
        via.tunelDesde = k < 0 ? Integer.MAX_VALUE : Tramos.bocaEntrada(k);
        via.tunelHasta = k < 0 ? Integer.MAX_VALUE : Tramos.bocaSalida(k);
    }

    private boolean hayPasajero(Vector3d p, Store<EntityStore> store) {
        for (PlayerRef pr : mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            TransformComponent tj = ref == null || !ref.isValid() ? null : store.getComponent(ref, TransformComponent.getComponentType());
            if (tj != null && (tren.encima(p, tj.getPosition()) || Nave.pilotando(pr.getUuid()))) {
                return true;
            }
        }
        return false;
    }

    static final double RITMO_DEFECTO = 2.1;
    static volatile double ritmo = RITMO_DEFECTO;

    static double velocidadTramo(Tramos.Tramo t) {
        return t.velocidad() * ritmo;
    }

    static double segundosDeVia() {
        double s = 0;
        for (int i = 0; i < Tramos.TRAMOS.length && i < Tramos.FRONTERA.length; i++) {
            s += (Tramos.FRONTERA[i] - (i == 0 ? 0 : Tramos.FRONTERA[i - 1])) / velocidadTramo(Tramos.TRAMOS[i]);
        }
        return s;
    }

    private double velocidad(Tramos.Tramo t) {
        return velocidadForzada >= 0 ? velocidadForzada : velocidadTramo(t);
    }

    volatile Vector3d calderaRel;

    private boolean junto(Vector3d piv, Vector3d pj) {
        Vector3d c = calderaRel;
        if (c == null) {
            return false;
        }
        return Vagones.aLocal(tren, piv, pj).distanceSquared(c) <= 9;
    }

    private boolean enCaldera(Vector3d piv, Vector3d pj) {
        Vector3d l = Vagones.aLocal(tren, piv, pj);
        return Diseno.enCaldera(l.x + Diseno.PIVOTE_X, l.y + Diseno.PIVOTE_Y, l.z + Diseno.PIVOTE_Z);
    }

    private void saludo(PlayerRef pr) {
        if (Cinematica.activa) {
            return;
        }
        Tramos.Tramo t = Tramos.TRAMOS[tramo];
        if (estado == Estado.ESPERA) {
            titulo(pr, T.r("hstren.titulo.elTren"), T.r("hstren.titulo.elTren.sub"), true);
        } else {
            titulo(pr, T.r("hstren.titulo.tramoN", "n", tramo + 1, "tramo", Tramos.nombreT(t)),
                    T.r("hstren.titulo.calderaProgreso", "progreso", Partida.P.progresoTexto()), false);
        }
    }

    boolean entregar(PlayerRef pr, Ref<EntityStore> ref, Store<EntityStore> store) {
        Partida pa = Partida.P;
        CombinedItemContainer inv;
        try {
            inv = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
        } catch (Throwable fallo) {
            return false;
        }
        if (inv == null) {
            return false;
        }
        Map<String, Integer> falta = new HashMap<>();
        for (Tramos.Pedido ped : pa.encargo()) {
            int f = ped.cantidad() - pa.entregado.getOrDefault(ped.item(), 0);
            if (f > 0) {
                falta.put(ped.item(), f);
            }
        }
        if (falta.isEmpty()) {
            return false;
        }
        int echadas = 0;
        for (short s = 0; s < inv.getCapacity(); s++) {
            ItemStack st = inv.getItemStack(s);
            if (ItemStack.isEmpty(st)) {
                continue;
            }
            String item = st.getItemId();
            Integer f = falta.get(item);
            if (f == null || f <= 0 || Vitrina.esMejora(item)) {
                continue;
            }
            int n = Math.min(f, st.getQuantity());
            var tx = inv.removeItemStackFromSlot(s, n);
            if (tx != null && tx.succeeded()) {
                pa.entregado.merge(item, n, Integer::sum);
                falta.put(item, f - n);
                echadas += n;
            }
        }
        if (echadas == 0) {
            return false;
        }
        llamarada(echadas, pa.encargoCompleto());
        int hechas = 0;
        for (Tramos.Pedido ped : pa.encargo()) {
            Integer f = falta.get(ped.item());
            if (f != null && f <= 0) {
                hechas++;
                falta.remove(ped.item());
            }
        }
        if (pa.encargoCompleto()) {
            Enlace.encargosHechos++;
        } else if (hechas > 0) {
            Enlace.lineasHechas += hechas;
        }
        Cubi.evento(mundo, "entrega");
        Aros.a1(pr, Aros.S_MONEDA, 0.9f, 1f);
        if (pa.encargoCompleto()) {
            Aros.a2(this, Aros.S_COMBO, 1f, 1f);
            encargoCumplido();
        } else {
            titularTodosPeq(T.r("hstren.titulo.caldera"), pa.progresoTexto());
        }
        return true;
    }

    void llamarada(int echadas, boolean ultima) {
        Vector3d c = calderaRel, p = ultimaPos;
        if (c == null || p == null) {
            return;
        }
        Vector3d boca = Vagones.enTren(tren, p, c.x - 0.55, c.y + 0.35, c.z);
        int n = Math.min(4, echadas);
        Efectos.fx(mundo, "Impact_Fire", boca, ultima ? 1.8f : 0.6f + 0.15f * n);
        if (ultima) {
            Efectos.fx(mundo, "Impact_Fire", new Vector3d(boca).add(0, 0.5, 0), 1.4f);
        }
        Aros.a3(this, "HS_Tren_SFX_Carbon", boca, ultima ? 1f : 0.6f + 0.1f * n, ultima ? 0.8f : 1.12f - 0.05f * n);
    }

    void encargoCumplido() {
        if (abierto) {
            return;
        }
        abierto = true;
        if (tramo >= Tramos.TUNELES) {
            iniciarJefe();
            return;
        }
        impulso = true;
        if (ultimaPos != null) {
            Frontera.de(mundo).fijar(tramo, frente(ultimaPos));
            Tramos.refrescar();
        }
        Vector3d boca = via.abrir(tramo);
        Efectos.silbato(tren, mundo);
        if (boca != null) {
            Efectos.voladura(mundo, boca, via.cz);
        }
        quitarCartel();
        anclas.desdeExtra = Integer.MAX_VALUE;
        Tramos.Tramo sig = Tramos.TRAMOS[tramo + 1];
        if (Tramos.tieneTunel(tramo)) {
            titularTodos(T.r("hstren.titulo.encargoListo"), T.r("hstren.titulo.encargoListo.tunel", "del", Tramos.delT(sig)));
            Cubi.comentar(mundo, "paso" + tramo, T.r("hstren.cubi.encargoListo.tunel"), "GiroEntero", true);
        } else {
            titularTodos(T.r("hstren.titulo.encargoListo"), T.r("hstren.titulo.encargoListo.rampa"));
            Cubi.comentar(mundo, "paso" + tramo, T.r("hstren.cubi.encargoListo.rampa"), "GiroEntero", true);
        }
    }

    void iniciarJefe() {
        if (estado == Estado.JEFE || estado == Estado.FINAL) {
            return;
        }
        estado = Estado.JEFE;
        jefe.iniciar();
    }

    String turbo(PlayerRef pr) {
        if (Cinematica.activa) {
            return "cinematica activa";
        }
        if (estado == Estado.JEFE) {
            jefe.activarTurbo(pr);
            return "turbo de combate (jefe)";
        }
        Mando m = tren.mando;
        if (estado != Estado.MARCHA && estado != Estado.TUNEL) {
            if (pr != null) {
                titulo(pr, T.r("hstren.titulo.palanca"), T.r("hstren.titulo.palanca.noMarcha"), true);
            }
            return "no: estado " + estado;
        }
        if (velocidadForzada == 0) {
            if (pr != null) {
                titulo(pr, T.r("hstren.titulo.calderaApagada"), T.r("hstren.titulo.calderaApagada.turbo"), true);
            }
            return "no: caldera apagada";
        }
        if (m.turbo()) {
            if (pr != null) {
                titulo(pr, T.r("hstren.titulo.turbo"), T.r("hstren.titulo.palanca.yaActivo", "s", m.faltan()), true);
            }
            return "no: ya activo (" + m.faltan() + " s)";
        }
        if (!abierto && tren.velocidad < PARADO) {
            if (pr != null) {
                titulo(pr, T.r("hstren.titulo.palanca"), T.r("hstren.titulo.palanca.pasoCerrado"), true);
            }
            return "no: parado ante el paso cerrado";
        }
        if (!m.listo()) {
            if (pr != null) {
                titulo(pr, T.r("hstren.titulo.turboRecargando"), T.r("hstren.titulo.listoEn", "s", m.faltan()), true);
            }
            return "no: recargando (" + m.faltan() + " s)";
        }
        m.disparar();
        Efectos.turbo(tren, mundo);
        String quien = pr != null ? pr.getUsername() : T.r("hstren.titulo.maquinista");
        titularTodosPeq(T.r("hstren.titulo.turbo"), T.r("hstren.titulo.turbo.sub", "quien", quien));
        if (!m.turboExplicado) {
            m.turboExplicado = true;
            Cubi.comentar(mundo, "turbo", T.r("hstren.cubi.turbo"), "GiroEntero", true);
        }
        LOG.log(Level.INFO, "[OffTheRails] Turbo de viaje (" + T.es(quien) + ") en x=" + (ultimaPos == null ? 0 : (int) ultimaPos.x));
        return "TURBO activado";
    }

    private void mando(boolean segundo) {
        Mando m = tren.mando;
        boolean conPalanca = Fases.actual().n >= 2;
        if (segundo && conPalanca && !m.palancaAvisada && estado == Estado.MARCHA && !Cinematica.activa) {
            m.palancaAvisada = true;
            encolar(T.r("hstren.titulo.palancaTurbo"), T.r("hstren.titulo.palancaTurbo.sub"));
            Cubi.comentar(mundo, "palanca", T.r("hstren.cubi.palanca"), "Saltito", false);
        }
        Mando.cadaCuarto(this, (estado == Estado.MARCHA || estado == Estado.TUNEL) && !Cinematica.activa);
        if (estado == Estado.JEFE && jefe.activo() && !Cinematica.activa) {
            Objetivos.refrescar(mundo, jefe.nombreFase(), java.util.List.of(new Objetivos.Fila(jefe.consejo(), 0, 1),
                    new Objetivos.Fila(T.r("hstren.jefe.hud.cohetes"), jefe.cohetes(), Tiros.ARSENAL)), "");
            return;
        }
        if ((estado != Estado.MARCHA && estado != Estado.TUNEL) || Cinematica.activa) {
            Objetivos.quitar(mundo);
            return;
        }
        if (velocidadForzada == 0 && m.turbo()) {
            m.turboHasta = m.reloj;
        }
        Partida pa = Partida.P;
        Map<String, Integer> llevan = llevanEncargo();
        String tit = pa.tituloHud(llevan);
        java.util.List<Objetivos.Fila> filas = pa.filasHud(llevan);
        if (velocidadForzada == 0 && !Nave.modo(this)) {
            filas.add(0, new Objetivos.Fila(T.r("hstren.hud.paradoCaldera"), 0, 1));
        }
        String[] tut = Tutorial.hud();
        if (tut != null) {
            tit = tut[0];
            filas.add(0, new Objetivos.Fila(tut[1], 0, 1));
        }
        int c = (int) Math.round(Enlace.botin * 100);
        Objetivos.refrescar(mundo, tit, filas, c <= 0 ? ""
                : T.r("hstren.hud.botin", "e", c / 100, "d", String.format(java.util.Locale.ROOT, "%02d", c % 100)));
    }

    Map<String, Integer> llevanEncargo() {
        Map<String, Integer> out = new HashMap<>();
        java.util.Set<String> pide = new java.util.HashSet<>();
        for (Tramos.Pedido ped : Partida.P.encargo()) {
            pide.add(ped.item());
        }
        for (PlayerRef pr : mundo.getPlayerRefs()) {
            try {
                if (Antesala.dentro(pr.getUuid())) {
                    continue;
                }
                Ref<EntityStore> ref = pr.getReference();
                if (ref == null || !ref.isValid()) {
                    continue;
                }
                CombinedItemContainer inv = InventoryComponent.getCombined(ref.getStore(), ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
                if (inv == null) {
                    continue;
                }
                for (short s = 0; s < inv.getCapacity(); s++) {
                    ItemStack st = inv.getItemStack(s);
                    if (!ItemStack.isEmpty(st) && pide.contains(st.getItemId()) && !Vitrina.esMejora(st.getItemId())) {
                        out.merge(st.getItemId(), st.getQuantity(), Integer::sum);
                    }
                }
            } catch (Throwable ignorado) {
            }
        }
        return out;
    }

    private void avanzarNivel() {
        Partida pa = Partida.P;
        int t = tramo + 1;
        estado = Estado.FINAL;
        retirado = true;
        quitarCartel();
        try {
            asaltos.rematarEvento();
            asaltos.limpiar();
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] No se pudieron quitar los asaltantes al cambiar de nivel", fallo);
        }
        momentos.limpiar();
        apertura.limpiar();
        Juego j = new Juego(mundo, t, tren, via, Estado.MARCHA, anclas);
        j.asaltos.heredar(asaltos);
        j.efectos = efectos;
        j.paradoAntes = paradoAntes;
        j.ultimaEstacion = ultimaEstacion;
        j.primeraEstacion = primeraEstacion;
        j.ultimaPos = ultimaPos;
        j.velocidadForzada = velocidadForzada;
        j.fuera.putAll(fuera);
        j.muertos.addAll(muertos);
        j.porSubir.addAll(porSubir);
        j.salidaAnunciada = false;
        j.clienteListo = clienteListo;
        Avisos.limpiar(mundo);
        j.faseAntes = faseAntes;
        if (!tren.reconstruyendo()) {
            tren.pedirMesas(t);
        }
        pa.tramo = t;
        pa.entregado.clear();
        PARTIDAS.put(mundo, j);
        pa.activo = j;
        LOG.log(Level.INFO, "[OffTheRails] Nivel " + (t + 1) + " (" + Tramos.TRAMOS[t].nombre() + ") en x=" + (int) ultimaPos.x);
    }

    static final int BLOQUES_POR_PASO = 600;

    void cambiarFase(int n) {
        cambiarFase(n, false);
    }

    void cambiarFase(int n, boolean callado) {
        Fases.Fase nueva = Fases.de(n);
        Serpiente.deshacerYa(this, true);
        if (tren.reconstruyendo()) {
            tren.reconstruir(Integer.MAX_VALUE);
        }
        int antes = Fases.actual;
        if (nueva.n == antes) {
            return;
        }
        faseAntes = Fases.de(antes);
        java.util.List<Mesas.Mesa> piezas = new java.util.ArrayList<>();
        Fases.actual = nueva.n;
        for (Mesas.Mesa m : Mesas.TODAS) {
            Mesas.Mesa e = m.desdeTramo() <= tramo ? Mesas.enFase(m) : null;
            if (e != null) {
                piezas.add(e);
            }
        }
        piezas.addAll(Tren.extras(Ventajas.carga));
        if (jefe.activo()) {
            piezas.addAll(Tren.canones());
        }
        int cuantos = tren.cambiarFase(nueva.n, piezas);
        LOG.log(Level.INFO, "[OffTheRails] Fase " + antes + " -> " + nueva.n + " (" + T.es(nueva.nombre) + "): " + cuantos + " bloques a cambiar");
        try {
            asaltos.recolocarSaboteadores();
            Cubi.de(mundo).recolocar();
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] Cambio de fase: no se pudo recolocar a Cubi o a los saboteadores", fallo);
        }
        if (!callado) {
            Efectos.silbato(tren, mundo);
            anunciarFase(nueva.n > antes);
        }
        if (cuantos == 0) {
            Vector3d p = tren.posicion();
            if (p != null) {
                tren.reconstruir(1);
                faseLista(p, mundo.getEntityStore().getStore());
            }
        }
    }

    void anunciarFase(boolean sube) {
        Fases.Fase f = Fases.actual();
        titularTodos(sube ? T.r("hstren.titulo.trenCrece") : T.r("hstren.titulo.trenCambia"),
                T.r("hstren.titulo.faseDe", "n", f.n, "max", Fases.MAX, "nombre", f.nombre));
        Cubi.comentar(mundo, "fase" + f.n, f.anuncio, sube ? "GiroEntero" : "Ups", true);
    }

    void rematarFase(Vector3d p, Store<EntityStore> store) {
        if (tren.reconstruyendo() && !store.isProcessing() && tren.reconstruir(Integer.MAX_VALUE)) {
            faseLista(p, store);
        }
    }

    private Fases.Fase faseAntes;

    private void faseLista(Vector3d p, Store<EntityStore> store) {
        tren.pedirMesas(tramo);
        tren.pedirExtras(Ventajas.carga);
        if (jefe.activo()) {
            tren.pedirCanones();
        }
        tren.colocarMesas();
        Fases.Fase f = Fases.actual(), a = faseAntes == null ? f : faseAntes;
        faseAntes = null;
        Diseno.Forma forma = Diseno.forma(f.n);
        double xa = Math.min(f.x0, a.x0) - 2, xb = Math.max(f.x1, a.x1) + 3;
        for (PlayerRef pr : mundo.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            if (ref == null || !ref.isValid() || store.getComponent(ref, DeathComponent.getComponentType()) != null) {
                continue;
            }
            TransformComponent tj = store.getComponent(ref, TransformComponent.getComponentType());
            if (tj == null) {
                continue;
            }
            Vector3d pj = tj.getPosition();
            double rx = pj.x - p.x, ry = pj.y - p.y, rz = pj.z - p.z;
            if (rx < xa || rx > xb || Math.abs(rz) > 6 || ry < -3 || ry > Diseno.ALTO_ENCIMA + 2) {
                continue;
            }
            int gx = (int) Math.floor(rx + Diseno.PIVOTE_X), gy = (int) Math.floor(ry + Diseno.PIVOTE_Y), gz = (int) Math.floor(rz + Diseno.PIVOTE_Z);
            if (macizo(forma, gx, gy, gz) || macizo(forma, gx, gy + 1, gz)) {
                LOG.log(Level.INFO, "[OffTheRails][traza] " + pr.getUsername() + " dentro de un bloque tras el cambio de fase: al piso");
                Partida.P.llevarAlTren(pr, null);
            }
        }
    }

    private static boolean macizo(Diseno.Forma f, int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= Diseno.LX || y >= Diseno.LY || z >= Diseno.LZ) {
            return false;
        }
        int id = f.id()[Diseno.indice(x, y, z)];
        if (id == 0) {
            return false;
        }
        try {
            com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType bt =
                    com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType.getAssetMap().getAsset(id);
            return bt == null || bt.getMaterial() == null || !"Empty".equals(bt.getMaterial().name());
        } catch (Throwable t) {
            return true;
        }
    }

    void novedad(String texto) {
        if (!salidaAnunciada) {
            novedadPendiente = texto;
            return;
        }
        novedadPendiente = null;
        encolar(T.r("hstren.titulo.mejorasNuevas"), texto);
        Cubi.comentar(mundo, "novedad" + tramo, T.r("hstren.cubi.novedad", "texto", texto), "Saltito", false);
    }

    private void traerRezagados() {
        Partida pa = Partida.P;
        if (pa.activo != this) {
            return;
        }
        for (PlayerRef pr : Universe.get().getPlayers()) {
            UUID w = pr.getWorldUuid();
            if (w == null || w.equals(mundo.getWorldConfig().getUuid())) {
                continue;
            }
            if (!pa.viajando(pr.getUuid()) && !Antesala.dentro(pr.getUuid())) {
                pa.llevarAlTren(pr, null);
            }
        }
    }

    private void reaparecido(PlayerRef pr, Ref<EntityStore> ref, Store<EntityStore> store) {
        vaciar(pr, ref, store);
        kit(pr, ref, store);
        titulo(pr, T.r("hstren.titulo.deVuelta"), T.r("hstren.titulo.deVuelta.sub"), false);
    }

    static final String[][] KIT = {{"Weapon_Sword_Crude", "1"}, {"Weapon_Shortbow_Crude", "1"}, {"Weapon_Arrow_Crude", "24"}, {"Food_Bread", "4"}};
    static final String GANCHO = "HS_Gancho_B", GANCHO_A = "HS_Gancho";

    private static void kit(PlayerRef pr, Ref<EntityStore> ref, Store<EntityStore> store) {
        try {
            CombinedItemContainer inv = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_FIRST);
            var items = com.hypixel.hytale.server.core.asset.type.item.config.Item.getAssetMap();
            String gancho = items.getAsset(GANCHO) != null ? GANCHO : items.getAsset(GANCHO_A) != null ? GANCHO_A : null;
            if (gancho != null && !tiene(inv, GANCHO) && !tiene(inv, GANCHO_A)) {
                inv.addItemStack(new ItemStack(gancho, 1));
            }
            for (String[] k : Vitrina.kit(pr.getUuid(), KIT)) {
                inv.addItemStack(new ItemStack(k[0], Integer.parseInt(k[1])));
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] No se pudo dar el kit a " + pr.getUsername(), fallo);
        }
    }

    private static boolean tiene(CombinedItemContainer inv, String item) {
        for (short s = 0; s < inv.getCapacity(); s++) {
            ItemStack st = inv.getItemStack(s);
            if (!ItemStack.isEmpty(st) && item.equals(st.getItemId())) {
                return true;
            }
        }
        return false;
    }

    private static void vaciar(PlayerRef pr, Ref<EntityStore> ref, Store<EntityStore> store) {
        try {
            CombinedItemContainer inv = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
            if (inv != null) {
                inv.clear();
            }
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] No se pudo vaciar el inventario de " + pr.getUsername(), fallo);
        }
    }

    private void revisarFuera(PlayerRef pr, Ref<EntityStore> ref, Vector3d pivote, Vector3d pj, boolean encima) {
        UUID id = pr.getUuid();
        if (encima) {
            fuera.put(id, 0);
            return;
        }
        if (estado == Estado.ESPERA || Partida.P.viajando(id)) {
            return;
        }
        if (Cinematica.activa) {
            fuera.put(id, 0);
            porSubir.add(id);
            return;
        }
        boolean parado = estado == Estado.FINAL || (estado == Estado.JEFE && jefe.trenParado()) || tren.velocidad < PARADO;
        if (pj.distance(pivote) > RADIO_PERDIDO) {
            LOG.log(Level.INFO, "[OffTheRails][traza] " + pr.getUsername() + " lejos del tren (dist " + String.format(java.util.Locale.ROOT, "%.1f", pj.distance(pivote)) + " > " + RADIO_PERDIDO + ", pos " + pj + "): se le devolvera al tren");
            porSubir.add(id);
            return;
        }
        if (parado) {
            fuera.put(id, 0);
            return;
        }
        if (tramo == 0) {
            fuera.put(id, 0);
            Partida.P.llevarAlTren(pr, sitio.get(id));
            return;
        }
        if (Nave.modo(this)) {
            fuera.put(id, 0);
            porSubir.add(id);
            return;
        }
        int s = fuera.merge(id, 1, Integer::sum);
        if (s <= GRACIA) {
            return;
        }
        if (s == GRACIA + 1) {
            titulo(pr, T.r("hstren.titulo.fuera"), T.r("hstren.titulo.fuera.sub"), false);
        }
        Damage d = new Damage(new Damage.EnvironmentSource("hs_tren"), DamageCause.ENVIRONMENT, 2f * (s - GRACIA));
        DamageSystems.executeDamage(ref, ref.getStore(), d);
    }

    private void pescar(PlayerRef pr, Ref<EntityStore> ref, Store<EntityStore> store, Vector3d pj) {
        Iterator<Via.Nodo> it = via.nodos.iterator();
        while (it.hasNext()) {
            Via.Nodo n = it.next();
            double dx = n.x + 0.5 - pj.x, dy = n.y + 0.5 - (pj.y + 1.0), dz = n.z + 0.5 - pj.z;
            if (dx * dx + dy * dy + dz * dz > RADIO_PESCA * RADIO_PESCA) {
                continue;
            }
            it.remove();
            Bloques.set(mundo, n.x, n.y, n.z, 0);
            Tramos.Botin b = n.tramo.tirar();
            int cant = ThreadLocalRandom.current().nextInt(b.min(), b.max() + 1);
            try {
                CombinedItemContainer inv = InventoryComponent.getCombined(store, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
                var tx = inv == null ? null : inv.addItemStack(new ItemStack(b.item(), cant));
                if (tx != null && tx.succeeded() && tx.getRemainder() == null) {
                    pr.sendMessage(T.t("hstren.chat.botin", "n", cant, "item", Tramos.item(b.item())));
                } else {
                    pr.sendMessage(T.t("hstren.chat.inventarioLleno", "item", Tramos.item(b.item())));
                }
            } catch (Throwable fallo) {
                LOG.log(Level.WARNING, "[OffTheRails] No se pudo dar " + b.item(), fallo);
            }
        }
    }

    void encolar(String titulo, String sub) {
        if (Cinematica.activa) {
            return;
        }
        if (cola.size() < 8) {
            cola.add(new String[]{titulo, sub});
        }
    }

    private void colaPaso(float dt) {
        colaEspera -= dt;
        if (colaEspera <= 0 && !cola.isEmpty()) {
            String[] a = cola.poll();
            titularTodosPeq(a[0], a[1]);
        }
    }

    void titularTodos(String titulo, String sub) {
        if (Cinematica.activa) {
            return;
        }
        titularCine(titulo, sub);
    }

    void titularCine(String titulo, String sub) {
        colaEspera = Math.max(colaEspera, COLA_GRANDE);
        for (PlayerRef pr : mundo.getPlayerRefs()) {
            titulo(pr, titulo, sub, true);
        }
    }

    void titularTodosPeq(String titulo, String sub) {
        if (Cinematica.activa) {
            return;
        }
        colaEspera = Math.max(colaEspera, COLA_PEQ);
        for (PlayerRef pr : mundo.getPlayerRefs()) {
            titulo(pr, titulo, sub, false);
        }
    }

    void tituloLuego(PlayerRef pr, String titulo, String sub, double segundos) {
        CompletableFuture.delayedExecutor((long) (segundos * 1000), TimeUnit.MILLISECONDS)
                .execute(() -> mundo.execute(() -> {
                    if (!retirado) {
                        titulo(pr, titulo, sub, false);
                    }
                }));
    }

    static void titulo(PlayerRef pr, String titulo, String sub, boolean grande) {
        if (Cinematica.activa) {
            EventTitleUtil.showEventTitleToPlayer(pr, Message.raw(T.resolver(titulo, pr)), Message.raw(T.resolver(sub, pr)),
                    grande ? EventTitleStyle.Major : EventTitleStyle.Default,
                    EventTitleUtil.DEFAULT_ZONE, EventTitleUtil.DEFAULT_DURATION, EventTitleUtil.DEFAULT_FADE_DURATION, EventTitleUtil.DEFAULT_FADE_DURATION);
            return;
        }
        Avisos.mostrar(pr, T.clave(titulo), T.resolver(titulo, pr), T.resolver(sub, pr), grande);
    }

    private void encolarResumen(boolean largo) {
        Partida pa = Partida.P;
        int cajas = pa.cajasRecogidas();
        encolar(T.r("hstren.resumen.tiempo", "t", pa.tiempoTexto()), T.r("hstren.resumen.tramo", "n", tramo + 1, "total", Tramos.TRAMOS.length,
                "tramo", Tramos.nombreT(Math.min(tramo, Tramos.TRAMOS.length - 1))));
        encolar(T.r("hstren.resumen.asaltos", "n", pa.asaltosRechazados.get()), T.r("hstren.resumen.abatidos", "n", pa.abatidos.get()));
        if (largo || cajas > 0) {
            encolar(cajas >= 0 ? T.r("hstren.resumen.cajas", "n", cajas) : T.r("hstren.resumen.buenViaje"), T.r("hstren.resumen.muertes", "n", pa.muertes.get()));
        } else {
            encolar(T.r("hstren.resumen.muertes", "n", pa.muertes.get()), "");
        }
    }

    void victoria(String sub, int reinicioS) {
        Planos.soltarTodos(mundo);
        Partida.P.terminada = true;
        estado = Estado.FINAL;
        cola.clear();
        Avisos.limpiar(mundo);
        titularTodos(T.r("hstren.titulo.victoria"), sub);
        if (!Musica.rematando()) {
            Efectos.jingle(mundo, Efectos.VICTORIA);
        }
        Cubi.comentar(mundo, "victoria", T.r("hstren.cubi.victoria"), "GiroEntero", true);
        encolar(T.r("hstren.resumen.titulo"), T.r("hstren.resumen.final"));
        if (nota != null) {
            encolar(nota[0], nota[1]);
        }
        encolarResumen(true);
        encolar(T.r("hstren.titulo.ganada"), T.r("hstren.titulo.nuevaEn", "s", reinicioS));
    }

    void derrota(String motivo) {
        Planos.soltarTodos(mundo);
        estado = Estado.FINAL;
        tren.velocidad = 0;
        momentos.limpiar();
        apertura.limpiar();
        try {
            asaltos.limpiar();
            if (jefe.fase >= 1 && jefe.fase <= 3) {
                jefe.fase = 4;
            }
            jefe.limpiar();
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] No se pudieron quitar los asaltantes", fallo);
        }
        cola.clear();
        Avisos.limpiar(mundo);
        titularTodos(T.r("hstren.titulo.derrota"), motivo);
        Efectos.jingle(mundo, Efectos.DERROTA);
        Cubi.comentar(mundo, "derrota", T.r("hstren.cubi.derrota"), "Ups", true);
        encolarResumen(false);
        encolar(T.r("hstren.titulo.nueva"), T.r("hstren.titulo.nueva.sub"));
    }

    void encolarEncargo(Tramos.Tramo t) {
        if (Partida.P.ultimo() && Aros.encargoNave()) {
            Aros.olvidar();
            encolar(T.r("hstren.aros.titulo"), T.r("hstren.aros.titulo.sub", "aros", Aros.META_AROS));
        } else {
            encolar(T.r("hstren.titulo.caldera"), T.r("hstren.titulo.encargo", "encargo", t.encargoTexto()));
        }
    }

    void terminar() {
        boolean esActivo = Partida.P.activo == null || Partida.P.activo == this;
        Despegue.olvidar(tren);
        Relevo.olvidar(tren);
        quitarCartel();
        Serpiente.deshacerYa(this, false);
        if (esActivo) {
            Pasajeros.olvidarTodos();
            Nave.olvidar();
            Nave.quitarOjo();
            Laser.olvidar();
            Aros.olvidar();
            GlobosGoblin.olvidar();
            Acoso.olvidar();
            Inclina.olvidar();
            Escena.olvidar();
        }
        Planos.soltarTodos(mundo);
        Objetivos.quitar(mundo);
        Musica.olvidar(mundo);
        Espacio.soltarTodos(this);
        momentos.limpiar();
        apertura.limpiar();
        Ruedas.quitar(mundo);
        Adornos.quitar(mundo);
        try {
            asaltos.limpiar();
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] No se pudieron quitar los asaltantes", fallo);
        }
        try {
            jefe.limpiar();
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] No se pudo quitar el jefe", fallo);
        }
        try {
            Cubi.quitar(mundo);
            Rotulos.quitar(mundo);
            Vitrina.quitar(mundo);
        } catch (Throwable fallo) {
            LOG.log(Level.WARNING, "[OffTheRails] No se pudo quitar a Cubi o los rotulos", fallo);
        }
        tren.quitar();
        if (Vagones.ultimo == tren) {
            Vagones.ultimo = null;
        }
        Frontera.olvidar(mundo);
        Rampa.olvidar(mundo);
        anclas.soltarTodo();
    }

    private void asaltoCubi() {
        int v = asaltos.vivos();
        if (asaltos.enEvento()) {
            vivosAntes = v;
            return;
        }
        if (v > 0 && vivosAntes == 0 && estado == Estado.MARCHA) {
            Cubi.comentar(mundo, "asalto", Ventajas.mirador >= 3 ? T.r("hstren.cubi.asaltoCuento", "n", v) : T.r("hstren.cubi.asalto"), "Ups", true);
        } else if (v == 0 && vivosAntes > 0) {
            Cubi.comentar(mundo, "asalto_fin", T.r("hstren.cubi.asaltoFin"), "Saltito", false);
        }
        vivosAntes = v;
    }
}
