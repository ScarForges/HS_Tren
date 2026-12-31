package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class Combustible {
    static final double DURACION_S = 270, POR_PALO = 12.5, GRACIA_S = 20;

    interface Motor {
        boolean anda();

        void parar();

        void reanudar();

        void avisar(String titulo, String sub);

        default void avisarPeq(String titulo, String sub) {
            avisar(titulo, sub);
        }
    }

    static volatile double nivel = 100;
    static volatile double sinCombustible;
    static volatile boolean parado;
    static volatile boolean encendida = true;
    static volatile int perdidas;
    static Runnable perder = Combustible::perderDeVerdad;
    private static int partida = Integer.MIN_VALUE;
    private static double vfGuardada = -1;
    private static long ultAviso = -1;
    private static volatile World mundoActivo;

    private Combustible() {
    }

    static synchronized void reiniciar() {
        nivel = 100;
        sinCombustible = 0;
        parado = false;
        encendida = true;
        ultAviso = -1;
        banda = 0;
        minimo = 100;
        escalon = 0;
        tEscalon = ultAlarma = ultRecordatorio = ultHumo = 0;
    }

    static boolean enEspacio(World w) {
        if (Mapa.tramo() >= 6) {
            return true;
        }
        if (!preparar()) {
            return false;
        }
        try {
            Object j = fActivo.get(partidaP);
            return j != null && (w == null || fMundo.get(j) == w) && bloqueadaEnEspacio(j);
        } catch (Throwable ignorado) {
            return false;
        }
    }

    private static boolean bloqueadaEnEspacio(Object j) throws ReflectiveOperationException {
        if (fTramo.getInt(j) >= 6) {
            return true;
        }
        return fEstado != null && "JEFE".equals(String.valueOf(fEstado.get(j)));
    }

    static synchronized boolean alternar(World w) {
        if (enEspacio(w)) {
            encendida = true;
            nivel = 100;
            return true;
        }
        encendida = !encendida;
        nivel = encendida ? 100 : 0;
        sinCombustible = 0;
        if (preparar()) {
            try {
                Object j = fActivo.get(partidaP);
                if (j != null && (w == null || fMundo.get(j) == w)) {
                    Motor m = motor(j);
                    if (encendida) {
                        parado = false;
                        m.reanudar();
                        m.avisarPeq(T.r("hsgancho.caldera.encendida"), T.r("hsgancho.caldera.encendida.sub"));
                    } else {
                        parado = true;
                        m.parar();
                        m.avisarPeq(T.r("hsgancho.caldera.apagada"), T.r("hsgancho.caldera.apagada.sub"));
                    }
                }
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] caldera: fallo al encender/apagar", t);
            }
        }
        return encendida;
    }

    static final int[] UMBRAL = {100, 50, 25, 10};
    private static int banda;
    private static double minimo = 100;

    private static final long CD_ALARMA_MS = 9_000, CD_RECORDATORIO_MS = 45_000, PRIMER_RECORDATORIO_MS = 20_000, CD_HUMO_MS = 5_000;
    private static final String FX_HUMO_BAJO = "Smoke_Black", FX_ESTALLIDO_BAJO = "Explosion_Small";
    private static final String[] SND_ALARMA = {Pulido.SND_ERROR, Pulido.SND_ENCAJE, Caldera.SONIDO_PURGA};
    private static int escalon;
    private static long tEscalon, ultAlarma, ultRecordatorio, ultHumo;

    private static int escalonDe(double n, boolean enc) {
        if (!enc || n <= 0) {
            return 3;
        }
        return n <= 10 ? 2 : n <= 25 ? 1 : 0;
    }

    static synchronized void avisosNivel(Motor m) {
        World w = mundoActivo;
        if (w == null) {
            return;
        }
        long ahora = System.currentTimeMillis();
        int e = escalonDe(nivel, encendida);
        if (e != escalon) {
            int ant = escalon;
            escalon = e;
            tEscalon = ahora;
            if (e > ant) {
                if (e == 3) {
                    ultRecordatorio = ahora;
                } else if (e == 2 && ahora - ultAlarma >= CD_ALARMA_MS) {
                    ultAlarma = ahora;
                    efectosCaldera(w, 2, false);
                } else if (e == 1 && ahora - ultHumo >= CD_HUMO_MS) {
                    ultHumo = ahora;
                    efectosCaldera(w, 1, false);
                }
            } else if (ant >= 2) {
                celebrar(w);
            }
            return;
        }
        if (e == 1 && ahora - ultHumo >= CD_HUMO_MS) {
            ultHumo = ahora;
            efectosCaldera(w, 1, false);
        } else if (e == 2 && ahora - ultAlarma >= CD_ALARMA_MS) {
            ultAlarma = ahora;
            efectosCaldera(w, 2, false);
        } else if (e == 3 && ahora - tEscalon >= PRIMER_RECORDATORIO_MS && ahora - ultRecordatorio >= CD_RECORDATORIO_MS) {
            ultRecordatorio = ahora;
            efectosCaldera(w, 3, true);
            m.avisarPeq(T.r("hsgancho.caldera.apagada"), T.r("hsgancho.caldera.apagada.sub"));
        }
    }

    private static float azarTono(double a, double b) {
        return (float) java.util.concurrent.ThreadLocalRandom.current().nextDouble(a, b);
    }

    private static void sonidoTono(Store<EntityStore> st, String id, Vector3d p, float vol, float tono) {
        int i = Pulido.sonido(id);
        if (i < 0 || p == null) {
            return;
        }
        try {
            com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent3d(i,
                    com.hypixel.hytale.protocol.SoundCategory.SFX, p.x, p.y, p.z, vol, tono, st);
        } catch (Throwable t) {
            Pulido.sonido3d(st, id, p);
        }
    }

    private static void enMundo(World w, long ms, java.util.function.Consumer<Store<EntityStore>> r) {
        Runnable t = () -> w.execute(() -> {
            try {
                Store<EntityStore> es = w.getEntityStore().getStore();
                if (!es.isProcessing()) {
                    r.accept(es);
                }
            } catch (Throwable x) {
                Bloques.aviso("[HS_TrenGancho] combustible: efecto de aviso", x);
            }
        });
        if (ms <= 0) {
            t.run();
        } else {
            java.util.concurrent.CompletableFuture.runAsync(t, java.util.concurrent.CompletableFuture.delayedExecutor(ms,
                    java.util.concurrent.TimeUnit.MILLISECONDS));
        }
    }

    private static void efectosCaldera(World w, int nivelAviso, boolean fuerte) {
        enMundo(w, 0, es -> {
            Vector3d c = TrenMesa.esquinaCaldera(w);
            if (c == null) {
                return;
            }
            Vector3d boca = new Vector3d(c.x - 0.05, c.y + 0.85, c.z + 0.5);
            Pulido.particulas(es, FX_HUMO_BAJO, new Vector3d(boca.x, boca.y + 0.3, boca.z));
            if (nivelAviso >= 2) {
                Pulido.particulas(es, FX_HUMO_BAJO, new Vector3d(boca.x, boca.y + 0.55, boca.z));
                String s = SND_ALARMA[java.util.concurrent.ThreadLocalRandom.current().nextInt(SND_ALARMA.length)];
                float t = azarTono(0.85, 1.15);
                sonidoTono(es, s, boca, fuerte ? 0.7f : 0.5f, t);
                enMundo(w, 170, e2 -> sonidoTono(e2, s, boca, fuerte ? 0.6f : 0.4f, t * 0.8f));
            }
        });
    }

    private static void celebrar(World w) {
        Bloques.log("[HS_TrenGancho] combustible: recuperado desde casi vacio");
        enMundo(w, 0, es -> {
            Vector3d c = TrenMesa.esquinaCaldera(w);
            if (c == null) {
                return;
            }
            Vector3d boca = new Vector3d(c.x - 0.05, c.y + 0.85, c.z + 0.5);
            sonidoTono(es, Pulido.SND_COMPRA, boca, 0.8f, azarTono(0.95, 1.05));
            sonidoTono(es, Caldera.SONIDO_PURGA, boca, 0.7f, azarTono(0.85, 1.0));
            Pulido.particulas(es, Caldera.PARTICULAS, boca);
            Pulido.particulas(es, Pulido.FX_CHISPAS, new Vector3d(boca.x, boca.y + 0.15, boca.z));
            Pulido.particulas(es, FX_ESTALLIDO_BAJO, new Vector3d(boca.x, boca.y + 0.2, boca.z));
            enMundo(w, 140, e2 -> {
                sonidoTono(e2, Pulido.SND_ENCAJE, boca, 0.5f, azarTono(0.9, 1.05));
                Pulido.particulas(e2, Pulido.FX_CHISPAS, new Vector3d(boca.x, boca.y + 0.3, boca.z));
                Pulido.particulas(e2, Caldera.PARTICULAS, new Vector3d(boca.x, boca.y + 0.25, boca.z));
            });
        });
    }

    static synchronized void fijar(double pct) {
        nivel = Math.max(0, Math.min(100, pct));
        encendida = nivel > 0;
    }

    static synchronized boolean echarPalo() {
        if (nivel >= 100) {
            return false;
        }
        if (!Ajustes.sabotaje()) {
            nivel = Math.min(100, nivel + POR_PALO / MejorasTren.multDeposito());
        }
        return true;
    }

    static double duracion() {
        return DURACION_S * MejorasTren.multDeposito() / MejorasTren.multConsumo();
    }

    static final boolean GASTA = false;

    static synchronized void paso(double dt, Motor m) {
        if (encendida) {
            nivel = 100;
            sinCombustible = 0;
            if (parado) {
                parado = false;
                m.reanudar();
            }
        } else {
            nivel = 0;
            if (!parado) {
                parado = true;
                m.parar();
            }
        }
    }

    private static boolean listo, fallido;
    private static Object partidaP;
    private static Field fNumero, fActivo, fVelForzada, fTren, fMundo, fVelocidad, fTramo, fEstado;
    private static Object[] tramos;
    private static Method mTramoVel;
    private static Field fRitmo;
    private static double vfMotor = Double.NaN;
    private static Method mReiniciar, mTitular, mTitularPeq, mDerrota;

    static synchronized boolean preparar() {
        if (listo || fallido) {
            return listo;
        }
        try {
            ClassLoader cl = AccesoTren.cargadorTren();
            Class<?> cPartida = Class.forName("com.hubsocial.tren.Partida", true, cl);
            Class<?> cJuego = Class.forName("com.hubsocial.tren.Juego", true, cl);
            Class<?> cTren = Class.forName("com.hubsocial.tren.Tren", true, cl);
            partidaP = abrir(cPartida.getDeclaredField("P")).get(null);
            fNumero = abrir(cPartida.getDeclaredField("numero"));
            fActivo = abrir(cPartida.getDeclaredField("activo"));
            mReiniciar = abrir(cPartida.getDeclaredMethod("reiniciar"));
            try {
                mDerrota = abrir(cPartida.getDeclaredMethod("derrota", String.class));
            } catch (NoSuchMethodException viejo) {
                mDerrota = null;
            }
            fVelForzada = abrir(cJuego.getDeclaredField("velocidadForzada"));
            fTren = abrir(cJuego.getDeclaredField("tren"));
            fMundo = abrir(cJuego.getDeclaredField("mundo"));
            mTitular = abrir(cJuego.getDeclaredMethod("titularTodos", String.class, String.class));
            try {
                mTitularPeq = abrir(cJuego.getDeclaredMethod("titularTodosPeq", String.class, String.class));
            } catch (NoSuchMethodException viejo) {
                mTitularPeq = mTitular;
            }
            fVelocidad = abrir(cTren.getDeclaredField("velocidad"));
            fTramo = abrir(cJuego.getDeclaredField("tramo"));
            try {
                fEstado = abrir(cJuego.getDeclaredField("estado"));
            } catch (NoSuchFieldException viejo) {
                fEstado = null;
            }
            Class<?> cTramos = Class.forName("com.hubsocial.tren.Tramos", true, cl);
            tramos = (Object[]) abrir(cTramos.getDeclaredField("TRAMOS")).get(null);
            mTramoVel = abrir(tramos.getClass().getComponentType().getDeclaredMethod("velocidad"));
            try {
                fRitmo = abrir(cJuego.getDeclaredField("ritmo"));
            } catch (NoSuchFieldException viejo) {
                fRitmo = null;
            }
            listo = true;
            Bloques.log("[HS_TrenGancho] combustible: acceso al tren OK (Partida.P, velocidadForzada, reiniciar)");
        } catch (Throwable t) {
            fallido = true;
            Bloques.aviso("[HS_TrenGancho] combustible: no se pudo leer HS_Tren (el tren no gasta combustible)", t);
        }
        return listo;
    }

    private static <T extends java.lang.reflect.AccessibleObject> T abrir(T o) {
        o.setAccessible(true);
        return o;
    }

    static void alSegundo(World w, double dt) {
        if (!preparar()) {
            return;
        }
        try {
            int num = fNumero.getInt(partidaP);
            ReinicioMejoras.comprobar(num);
            if (num != partida) {
                partida = num;
                reiniciar();
            }
            Object j = fActivo.get(partidaP);
            if (j == null || fMundo.get(j) != w) {
                return;
            }
            mundoActivo = w;
            novedadesTramo(w, num, fTramo.getInt(j));
            danoAsaltos();
            Motor m = motor(j);
            if (bloqueadaEnEspacio(j) && !encendida) {
                encendida = true;
                nivel = 100;
            }
            paso(dt, m);
            avisosNivel(m);
            aplicarMotor(j);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] combustible: fallo en el paso", t);
        }
    }

    private static void aplicarMotor(Object j) throws ReflectiveOperationException {
        double vf = fVelForzada.getDouble(j);
        if (bloqueadaEnEspacio(j)) {
            if (vf == vfMotor) {
                fVelForzada.setDouble(j, -1);
            }
            vfMotor = Double.NaN;
            return;
        }
        if (vf == 0) {
            return;
        }
        boolean mia = vf < 0 || vf == vfMotor;
        if (!mia) {
            return;
        }
        double mult = MejorasTren.multVelocidad();
        double objetivo = mult > 1.0001 ? (double) mTramoVel.invoke(tramos[fTramo.getInt(j)]) * ritmo() * mult : -1;
        if (objetivo != vf) {
            fVelForzada.setDouble(j, objetivo);
        }
        vfMotor = objetivo < 0 ? Double.NaN : objetivo;
    }

    private static double ritmo() {
        try {
            double r = fRitmo == null ? 1 : fRitmo.getDouble(null);
            return Double.isFinite(r) && r > 0 ? r : 1;
        } catch (Throwable t) {
            return 1;
        }
    }

    static synchronized void motorYa() {
        if (!preparar()) {
            return;
        }
        try {
            Object j = fActivo.get(partidaP);
            if (j != null) {
                aplicarMotor(j);
            }
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] combustible: turbo", t);
        }
    }

    private static int tramoVisto = -1, partidaTramo = Integer.MIN_VALUE;

    private static void novedadesTramo(World w, int num, int t) {
        if (num != partidaTramo) {
            partidaTramo = num;
            tramoVisto = -1;
        }
        MejorasTren.tramo = t;
        if (t == tramoVisto) {
            return;
        }
        boolean primero = tramoVisto < 0;
        tramoVisto = t;
        if (primero) {
            return;
        }
        String nuevas = MejorasTren.abiertosEn(t);
        if (!nuevas.isEmpty()) {
            TrenCubi.evento(w, "desbloqueo:" + nuevas);
        }
    }

    private static Method mDanoAsaltos;
    private static boolean asaltosBuscado;

    private static void danoAsaltos() {
        if (!asaltosBuscado) {
            asaltosBuscado = true;
            try {
                Class<?> c = Class.forName("com.hubsocial.tren.Asaltos", true, AccesoTren.cargadorTren());
                mDanoAsaltos = abrir(c.getDeclaredMethod("tomarDanoCaldera"));
                Bloques.log("[HS_TrenGancho] combustible: asaltos de HS_Tren enlazados (los saboteadores queman combustible)");
            } catch (Throwable t) {
                mDanoAsaltos = null;
                Bloques.log("[HS_TrenGancho] combustible: HS_Tren sin asaltos (version vieja); la caldera no recibe dano");
            }
        }
        if (mDanoAsaltos == null) {
            return;
        }
        try {
            mDanoAsaltos.invoke(null);
        } catch (Throwable t) {
            Bloques.aviso("[HS_TrenGancho] combustible: fallo al leer el dano de los asaltos", t);
            mDanoAsaltos = null;
        }
    }

    static synchronized void restar(double segundos) {
        nivel = Math.max(0, nivel - segundos * 100.0 / duracion());
    }

    static boolean avisoTren(World w, boolean grande, String titulo, String sub) {
        if (!preparar()) {
            return false;
        }
        try {
            Object j = fActivo.get(partidaP);
            if (j == null || fMundo.get(j) != w) {
                return false;
            }
            (grande ? mTitular : mTitularPeq).invoke(j, titulo, sub);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static Motor motor(Object j) {
        return new Motor() {
            @Override
            public boolean anda() {
                try {
                    return fVelocidad.getDouble(fTren.get(j)) > 0.01;
                } catch (Throwable t) {
                    return false;
                }
            }

            @Override
            public void parar() {
                try {
                    double vf = fVelForzada.getDouble(j);
                    vfGuardada = vf == 0 ? -1 : vf;
                    fVelForzada.setDouble(j, 0);
                } catch (Throwable t) {
                    Bloques.aviso("[HS_TrenGancho] combustible: no se pudo parar el tren", t);
                }
            }

            @Override
            public void reanudar() {
                try {
                    if (fVelForzada.getDouble(j) == 0) {
                        fVelForzada.setDouble(j, vfGuardada);
                    }
                } catch (Throwable t) {
                    Bloques.aviso("[HS_TrenGancho] combustible: no se pudo reanudar el tren", t);
                }
            }

            @Override
            public void avisar(String titulo, String sub) {
                try {
                    mTitular.invoke(j, titulo, sub);
                } catch (Throwable t) {
                    Bloques.aviso("[HS_TrenGancho] combustible: aviso", t);
                }
            }

            @Override
            public void avisarPeq(String titulo, String sub) {
                try {
                    mTitularPeq.invoke(j, titulo, sub);
                } catch (Throwable t) {
                    Bloques.aviso("[HS_TrenGancho] combustible: aviso", t);
                }
            }
        };
    }

    private static void perderDeVerdad() {
        Bloques.log("[HS_TrenGancho] combustible: 20 s sin combustible -> se pierde la partida (Partida.reiniciar)");
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                if (mDerrota != null) {
                    mDerrota.invoke(partidaP, T.r("hsgancho.derrota.combustible"));
                    return;
                }
                mReiniciar.invoke(partidaP);
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] combustible: no se pudo terminar la partida", t);
            }
        });
    }
}
