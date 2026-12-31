package com.hubsocial.tren;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Cinematica {
    static volatile boolean activa;
    static volatile boolean preparando;
    private static volatile int generacion;
    static final int PREPARA_MAX_S = 240;
    private static int acto;
    private static World mundoActo;
    private static boolean esperandoCambio;
    private static double t;
    private static int hito;

    private record Acto(int tramo, double x, int fase, double vel, double dura, String titulo, String sub) {
    }

    private static final Acto[] ACTOS = {
            new Acto(0, 0.5, 2, 9.0, 13, T.r("hstren.cine.acto1"), T.r("hstren.cine.acto1.sub")),
            new Acto(2, 2190.5, 3, 9.0, 15, T.r("hstren.cine.acto2"), T.r("hstren.cine.acto2.sub")),
            new Acto(4, 3620.5, 4, 10.0, 16, T.r("hstren.cine.acto3"), T.r("hstren.cine.acto3.sub")),
            new Acto(5, 5490.5, 5, 12.0, 25, T.r("hstren.cine.acto4"), T.r("hstren.cine.acto4.sub"))
    };

    private Cinematica() {
    }

    static boolean rodando(Juego j) {
        return activa && mundoActo == j.mundo && !esperandoCambio;
    }

    static boolean enMarcha() {
        return activa || preparando;
    }

    static synchronized void empezar() {
        activa = false;
        preparando = true;
        int gen = ++generacion;
        String ruta = Tramos.ruta();
        for (int i = 1; i < ACTOS.length; i++) {
            Mundos.reservarCine(ruta, ACTOS[i].x);
        }
        long t0 = System.currentTimeMillis();
        int[] vuelta = {0};
        Runnable[] mirar = new Runnable[1];
        mirar[0] = () -> {
            if (gen != generacion || !preparando) {
                return;
            }
            int listos = Mundos.cineListos(), total = Mundos.cineTotal();
            long s = (System.currentTimeMillis() - t0) / 1000;
            if (listos >= total || s >= PREPARA_MAX_S) {
                avisar(T.t("hstren.cine.listo", "listos", listos, "total", total, "s", s));
                Registro.R.log(Level.INFO, "[OffTheRails] Cinematica: escenarios " + listos + "/" + total + " en " + s + " s");
                synchronized (Cinematica.class) {
                    if (gen != generacion || !preparando) {
                        return;
                    }
                    preparando = false;
                    activa = true;
                    acto = 0;
                    mundoActo = null;
                    esperandoCambio = true;
                    t = 0;
                    hito = 0;
                    lanzarActo(0);
                }
                return;
            }
            if (vuelta[0]++ % 10 == 0) {
                avisar(T.t("hstren.cine.preparando", "listos", listos, "total", total, "s", s));
            }
            CompletableFuture.delayedExecutor(1, TimeUnit.SECONDS).execute(mirar[0]);
        };
        mirar[0].run();
    }

    private static void avisar(Message m) {
        try {
            for (PlayerRef pr : Universe.get().getPlayers()) {
                pr.sendMessage(m);
            }
        } catch (Throwable ignorado) {
        }
    }

    static synchronized void parar() {
        generacion++;
        if (preparando) {
            preparando = false;
            Mundos.soltarCine();
        }
        if (!activa) {
            return;
        }
        activa = false;
        Mundos.soltarCine();
        mundoActo = null;
        esperandoCambio = false;
        Juego j = Partida.P.activo;
        if (j != null) {
            j.mundo.execute(() -> {
                Planos.soltarTodos(j.mundo);
                j.velocidadForzada = -1;
            });
        }
    }

    private static volatile Juego viejo;

    static synchronized void pararSiActiva() {
        if (activa) {
            parar();
        }
    }

    private static void lanzarActo(int idx) {
        if (idx < 0 || idx >= ACTOS.length) {
            parar();
            return;
        }
        Acto a = ACTOS[idx];
        viejo = Partida.P.activo;
        esperandoCambio = true;
        Registro.R.log(Level.INFO, "[OffTheRails] Cinematica acto " + (idx + 1) + "/" + ACTOS.length + ": " + T.es(a.titulo));
        Partida.P.cambiarActoCinematica(a.tramo, a.x, a.fase);
    }

    static void paso(Juego j, float dt, Vector3d p, Store<EntityStore> st) {
        if (!activa) {
            return;
        }
        if (acto < 0 || acto >= ACTOS.length) {
            parar();
            return;
        }
        Acto a = ACTOS[acto];
        if (mundoActo != j.mundo) {
            if (j == viejo || j.tramo != a.tramo && !(acto == 3 && j.tramo == 6)) {
                return;
            }
            if (j.mundo.getPlayerRefs().isEmpty()) {
                j.velocidadForzada = 0;
                return;
            }
            mundoActo = j.mundo;
            esperandoCambio = false;
            t = 0;
            hito = 0;
            j.abierto = true;
            j.velocidadForzada = a.vel;
            if (acto > 0) {
                j.tren.velocidad = a.vel;
            }
            j.titularCine(a.titulo, a.sub);
            if (acto + 1 < ACTOS.length && !Mundos.enCine(ACTOS[acto + 1].x)) {
                Mundos.reservarForzado(Tramos.ruta(), ACTOS[acto + 1].x);
            }
        }
        if (esperandoCambio) {
            return;
        }
        t += dt;
        switch (acto) {
            case 0 -> {
                if (hito == 0 && t > 0.8) {
                    hito = 1;
                    Planos.forzarSiguiente();
                    Planos.salida(j, p, st);
                } else if (hito == 1 && t > 7.0) {
                    hito = 2;
                    Planos.orbita(j, 24, 10, 6, 105, st);
                }
            }
            case 1 -> {
                if (hito == 0 && t > 0.8) {
                    hito = 1;
                    Planos.forzarSiguiente();
                    Planos.puente(j, 2195, 2260, 44, st);
                } else if (hito == 1 && t > 6.5) {
                    hito = 2;
                    Planos.orbita(j, 30, 6, 15, 115, st);
                }
            }
            case 2 -> {
                if (hito == 0 && t > 0.8) {
                    hito = 1;
                    j.asaltos.forzado = Asaltos.Tipo.VOLADOR;
                    Planos.forzarSiguiente();
                    int xm = (int) Math.floor(p.x) + 28;
                    Planos.puente(j, xm - 25, xm + 25, 48, st);
                } else if (hito == 1 && t > 6.5) {
                    hito = 2;
                    Planos.orbita(j, 32, 7, 17, 125, st);
                }
            }
            case 3 -> {
                if (hito == 0 && t > 10.6) {
                    hito = 1;
                    j.velocidadForzada = 9.5;
                    j.titularCine(T.r("hstren.cine.espacio"), T.r("hstren.cine.espacio.sub"));
                    Planos.orbita(j, 32, 9, 17, 130, st);
                } else if (hito == 1 && t > 18.6) {
                    hito = 2;
                    j.velocidadForzada = -1;
                    j.iniciarJefe();
                    j.titularCine(T.r("hstren.jefe.aparece"), T.r("hstren.cine.jefe.sub"));
                }
            }
            default -> {
            }
        }
        if (t >= a.dura) {
            if (acto + 1 < ACTOS.length) {
                acto++;
                lanzarActo(acto);
            } else {
                parar();
            }
        }
    }
}
