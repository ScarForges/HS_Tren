package com.hubsocial.tren.gancho;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Cajas {
    static final String MODELO_CAJA = "HS_Gancho_Caja", MODELO_PARACAIDAS = "HS_Gancho_Paracaidas";
    static final String MODELO_CAJA_AEREA = "HS_Gancho_Caja_Aerea";
    static final String SONIDO = "HS_Tren_SFX_Cajas";
    static final double VEL_CAIDA = 1.6, LARGO = 4.5, AMPLITUD = 0.22, PERIODO = 2.6;
    static final double VIDA_SUELO = 60, RADIO_GANCHO = 3.4;
    static final float ESCALA = 1.5f;

    static float escala() {
        return Ajustes.sabotaje() ? 1f : ESCALA;
    }
    static final int ENTRE_MIN = 75, ENTRE_MAX = 110, PRIMERA_MIN = 50, PRIMERA_MAX = 62;
    static final int AEREO_MIN = 18, AEREO_MAX = 23;
    static final double ESTELA_LLEGA = 14, ESTELA_PASA = 4, ESTELA_CERCA = 16, ESTELA_LEJOS = 32, ESTELA_ACEL = 12, ESTELA_S = 45;
    static final double ESTELA_Y0 = 2.6, ESTELA_Y1 = 5.4, ESTELA_Z0 = 7, ESTELA_Z1 = 12, ESTELA_PASO = 8, ESTELA_FONDO = 35;
    static final double SOCORRO_DESDE = 25, SOCORRO_ENTRE = 40;
    static final double ADELANTO_S = 5, ADELANTO_MIN = 10, ADELANTO_MAX = 50;
    static final String P_ATERRIZA = "Block_Land_Hard_Dust", P_ASTILLAS = "Block_Break_Wood_Light", P_ABRE = "Block_Build_Generic_Dust",
            SND_ATERRIZA = "SFX_Wood_Land", SND_TELA = "SFX_Cloth_Break";
    static final double T_APLASTA = 0.45;
    static final String P_AVISO = "Block_Hit_Dust", P_BRILLO = "Block_Hit_Metal", P_RECOGE = "Block_Land_Hard_Metal", P_RECOGE2 = "Seed_Place_Dust";
    static final double AVISO_CADA = 1.1, BRILLO_AIRE = 0.9, BRILLO_SUELO = 2.0, APERTURA = 1.4;

    static final class Caja {
        final World mundo;
        final Vector3d ancla;
        final double fase, fase2;
        int suelo;
        final String item;
        final int n;
        Ref<EntityStore> cofre, tela;
        double t, tSuelo, tBusca, tAplasta;
        boolean enSuelo, recogida;
        boolean guiada, bloqueada;
        final boolean aerea = Mapa.tramo() >= 4;
        double vx, alto = Double.NaN;
        boolean suelta;
        double tAviso, tBrillo = ThreadLocalRandom.current().nextDouble(0.2, 1.2);
        Vector3d pos;

        Caja(World mundo, Vector3d ancla, int suelo, String item, int n) {
            this.mundo = mundo;
            this.ancla = ancla;
            this.suelo = suelo;
            this.item = item;
            this.n = n;
            ThreadLocalRandom r = ThreadLocalRandom.current();
            this.fase = r.nextDouble(Math.PI * 2);
            this.fase2 = r.nextDouble(Math.PI * 2);
            this.pos = new Vector3d(ancla).sub(0, LARGO, 0);
        }
    }

    static final Map<World, List<Caja>> POR_MUNDO = new ConcurrentHashMap<>();
    private static final Map<World, java.util.Set<Integer>> ESTACIONES = new ConcurrentHashMap<>();
    static final int ANDEN_DX = 14;
    static final double ANDEN_DZ = 8.5, ANDEN_VIDA = 150;
    static final int ANDEN_DESDE = 70, ANDEN_HASTA = 170;
    static volatile int deAnden;
    private static final Map<World, double[]> RELOJ = new ConcurrentHashMap<>();
    static volatile int eventos, creadas, recogidas;

    private Cajas() {
    }

    static List<Caja> de(World w) {
        return POR_MUNDO.computeIfAbsent(w, k -> new CopyOnWriteArrayList<>());
    }

    static void alSegundo(World w, AccesoTren.Estado t, double seg) {
        int tr = Mapa.tramo();
        if (tr >= 6) {
            for (Caja c : de(w)) {
                if (c.pos.x < t.x() - Ajustes.DETRAS_BORRAR) {
                    quitar(w, c);
                }
            }
            return;
        }
        boolean aereo = tr == 4 || tr == 5;
        double[] r = RELOJ.computeIfAbsent(w, k -> new double[]{0, aereo ? 6 : ThreadLocalRandom.current().nextInt(PRIMERA_MIN, PRIMERA_MAX + 1)});
        boolean socorro = AccesoTren.segundosTapia(t.juego()) >= SOCORRO_DESDE;
        if (aereo && !socorro && r[1] > AEREO_MAX) {
            r[1] = 8;
        }
        if (socorro && r[1] > SOCORRO_ENTRE) {
            r[1] = SOCORRO_ENTRE;
        }
        if (t.enMarcha()) {
            r[0] += seg;
            if (r[0] >= r[1]) {
                double v = Gancho.velTren(w);
                if (evento(w, t, v) > 0) {
                    r[0] = 0;
                    r[1] = socorro ? SOCORRO_ENTRE : aereo ? ThreadLocalRandom.current().nextInt(AEREO_MIN, AEREO_MAX + 1) : siguiente();
                } else {
                    r[0] = r[1] - REINTENTO;
                }
            }
        }
        if (t.enMarcha()) {
            anden(w, t);
        }
        for (Caja c : de(w)) {
            if (c.pos.x < t.x() - Ajustes.DETRAS_BORRAR) {
                quitar(w, c);
            }
        }
    }

    private static void anden(World w, AccesoTren.Estado t) {
        int tx = (int) Math.floor(t.x());
        java.util.Set<Integer> hechas = ESTACIONES.computeIfAbsent(w, k -> ConcurrentHashMap.newKeySet());
        for (int x = tx + ANDEN_DESDE; x <= tx + ANDEN_HASTA; x += 6) {
            int x0 = AccesoTren.estacion(x);
            if (x0 == Integer.MIN_VALUE || hechas.contains(x0)) {
                continue;
            }
            Vector3d pos = new Vector3d(x0 + ANDEN_DX + 0.5, t.fy(), t.cz() + ANDEN_DZ);
            if (Bloques.get(w, (int) Math.floor(pos.x), t.fy() - 1, (int) Math.floor(pos.z)) == Bloques.SIN_CARGAR) {
                return;
            }
            hechas.add(x0);
            Object[] b = Montones.tirarBioma();
            int n = Math.max(2, 3 * (int) b[1]);
            Store<EntityStore> st = w.getEntityStore().getStore();
            Caja c = new Caja(w, new Vector3d(pos).add(0, LARGO, 0), t.fy() - 1, (String) b[0], n);
            c.pos = new Vector3d(pos);
            c.enSuelo = true;
            c.tAplasta = T_APLASTA + 1;
            c.tSuelo = VIDA_SUELO - ANDEN_VIDA;
            c.cofre = Modelos.crear(st, MODELO_CAJA, c.pos, 0f, 0f, escala(), true);
            if (c.cofre == null) {
                return;
            }
            de(w).add(c);
            creadas++;
            deAnden++;
            Bloques.log("[HS_TrenGancho] caja en el anden de la estacion x=" + x0 + " (" + n + " " + b[0] + ")");
            return;
        }
    }

    private static double siguiente() {
        return ThreadLocalRandom.current().nextInt(ENTRE_MIN, ENTRE_MAX + 1);
    }

    static void finDePartida(World w) {
        ESTACIONES.remove(w);
        ROTULADO.remove(w);
        if (RELOJ.remove(w) == null) {
            return;
        }
        for (Caja c : de(w)) {
            quitar(w, c);
        }
    }

    static final double PARADO = 1, MARGEN_TUNEL = 8, REINTENTO = 8;
    static final int SUELO_MAX = 15;

    static int evento(World w, AccesoTren.Estado t, double v) {
        if (v < PARADO) {
            double x0 = Math.max(t.x() + Grua.X0, t.x() + Grua.X1 - 26), x1 = Math.min(t.x() + Grua.X1, t.tunelDesde() - MARGEN_TUNEL);
            if (t.x() > t.tunelHasta()) {
                x1 = t.x() + Grua.X1;
            }
            return x1 - x0 < 4 ? 0 : repartir(w, x0, (x1 - x0) / 4, 7, 13, t.cz(), t.fy(), true);
        }
        double x0 = t.x() + Grua.X1 + Math.max(ADELANTO_MIN, Math.min(ADELANTO_MAX, v * ADELANTO_S));
        if (x0 + 24 > t.tunelDesde() - MARGEN_TUNEL && t.x() + Grua.X0 < t.tunelHasta() + MARGEN_TUNEL) {
            return 0;
        }
        if (Mapa.tramo() >= 4 && com.hubsocial.tren.TrenPlugin.topeEstela(w) - x0 < v * 5) {
            return 0;
        }
        return lanzar(w, x0 - 12, t.cz(), t.fy(), true);
    }

    static int lanzar(World w, double tx, int cz, int fy, boolean aviso) {
        boolean aereo = Mapa.tramo() >= 4;
        return repartir(w, tx + 12, aereo ? ESTELA_PASO : 5.5, aereo ? ESTELA_Z0 : 5, aereo ? ESTELA_Z1 : 14, cz, fy, aviso);
    }

    private static int repartir(World w, double x0, double paso, double z0, double z1, int cz, int fy, boolean aviso) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int n = Gancho.velTren(w) < PARADO ? r.nextInt(3, 6) : Mapa.tramo() >= 4 ? 3 + Math.min(2, Math.max(0, w.getPlayerRefs().size() - 1)) : r.nextInt(2, 4), hechas = 0;
        int lado = r.nextBoolean() ? 1 : -1;
        for (int i = 0; i < n; i++) {
            lado = -lado;
            for (int intento = 0; intento < 6; intento++) {
                double x = x0 + i * paso + r.nextDouble(-1.5, 1.5);
                double z = cz + 0.5 + (intento % 2 == 0 ? lado : -lado) * r.nextDouble(z0, z1);
                double y = fy + (Mapa.tramo() >= 4 ? 14 : 22) + r.nextDouble(0, 4);
                if (Bloques.suelo(w, (int) Math.floor(x), (int) Math.floor(z), (int) y, fy - 58) > fy + SUELO_MAX) {
                    continue;
                }
                if (soltar(w, new Vector3d(x, y, z)) != null) {
                    hechas++;
                }
                break;
            }
        }
        if (hechas == 0) {
            return 0;
        }
        eventos++;
        if (aviso && hechas > 0) {
            avisar(w, Mapa.tramo() < 4 || !Integer.valueOf(Mapa.tramo()).equals(ROTULADO.put(w, Mapa.tramo())));
            TrenCubi.evento(w, "cajas");
        }
        Bloques.log("[HS_TrenGancho] cajas en paracaidas: " + hechas + " de " + n + " desde x " + Math.round(x0));
        return hechas;
    }

    private static Object[] botinZona2SiFalta(World w) {
        int tr = Mapa.tramo();
        if (tr != 4 && tr != 5) {
            return null;
        }
        boolean palos = false, piedra = false;
        for (MejorasTren.Rama r : MejorasTren.COMPRABLES) {
            Mejoras.Nivel sig = MejorasTren.siguiente(r);
            if (sig != null) {
                for (Mejoras.Material m : sig.coste()) {
                    if ("Ingredient_Stick".equals(m.item())) {
                        palos = true;
                    } else if ("Rubble_Stone".equals(m.item())) {
                        piedra = true;
                    }
                }
            }
        }
        if (w != null && (!palos || !piedra)) {
            for (PlayerRef pr : w.getPlayerRefs()) {
                Mejoras.Nivel sig = Mejoras.siguiente(pr.getUuid());
                if (sig != null) {
                    for (Mejoras.Material m : sig.coste()) {
                        if ("Ingredient_Stick".equals(m.item())) {
                            palos = true;
                        } else if ("Rubble_Stone".equals(m.item())) {
                            piedra = true;
                        }
                    }
                }
            }
        }
        if (!palos && !piedra) {
            return null;
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (rnd.nextDouble() >= 0.28) {
            return null;
        }
        String item = palos && piedra ? (rnd.nextBoolean() ? "Ingredient_Stick" : "Rubble_Stone")
                : palos ? "Ingredient_Stick" : "Rubble_Stone";
        return new Object[]{item, 4};
    }

    static Caja soltar(World w, Vector3d ancla) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        int bx = (int) Math.floor(ancla.x), bz = (int) Math.floor(ancla.z);
        int suelo = Bloques.suelo(w, bx, bz, (int) ancla.y, (int) ancla.y - 80);
        Object[] b = botinZona2SiFalta(w);
        if (b == null) {
            b = Montones.tirarCaja();
        }
        Caja c = new Caja(w, new Vector3d(ancla), suelo, (String) b[0], (int) b[1]);
        c.cofre = Modelos.crear(st, Mapa.tramo() >= 4 ? MODELO_CAJA_AEREA : MODELO_CAJA, c.pos, 0f, 0f, escala(), true);
        if (c.cofre == null && Mapa.tramo() >= 4) {
            c.cofre = Modelos.crear(st, MODELO_CAJA, c.pos, 0f, 0f, escala(), true);
        }
        c.tela = Modelos.crear(st, MODELO_PARACAIDAS, c.pos, 0f, 0f, escala(), true);
        if (c.cofre == null) {
            Modelos.quitar(st, c.tela);
            return null;
        }
        de(w).add(c);
        creadas++;
        particula(st, P_ABRE, ancla);
        particula(st, P_BRILLO, new Vector3d(ancla).sub(0, LARGO * 0.8, 0));
        particula(st, P_AVISO, new Vector3d(ancla).add(0.8, 0.3, 0));
        return c;
    }

    private static final Map<World, Integer> ROTULADO = new ConcurrentHashMap<>();

    private static void avisar(World w, boolean rotulo) {
        int snd = -1;
        try {
            snd = com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent.getAssetMap().getIndex(SONIDO);
        } catch (Throwable ignorado) {
        }
        boolean porTren = !rotulo || Combustible.avisoTren(w, true, T.r("hsgancho.cajas"), T.r("hsgancho.cajas.sub"));
        for (PlayerRef pr : w.getPlayerRefs()) {
            try {
                if (porTren) {
                    if (snd >= 0) {
                        com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent2dToPlayer(pr, snd,
                                com.hypixel.hytale.protocol.SoundCategory.UI);
                    }
                    continue;
                }
                com.hubsocial.tren.Avisos.mostrar(pr, null, T.resolver(T.r("hsgancho.cajas"), pr), T.resolver(T.r("hsgancho.cajas.sub"), pr), true);
                if (snd >= 0) {
                    com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent2dToPlayer(pr, snd,
                            com.hypixel.hytale.protocol.SoundCategory.UI);
                }
            } catch (Throwable t) {
                Bloques.aviso("[HS_TrenGancho] Aviso de cajas", t);
            }
        }
    }

    static void mover(World w, double dt) {
        List<Caja> l = POR_MUNDO.get(w);
        if (l == null || l.isEmpty()) {
            return;
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        Estela estela = null;
        for (Caja c : l) {
            c.t += dt;
            if (c.guiada) {
                if (!c.bloqueada) {
                    brillo(st, c, dt, BRILLO_AIRE);
                }
                continue;
            }
            if (c.enSuelo) {
                c.tSuelo += dt;
                if (c.tSuelo > VIDA_SUELO) {
                    quitar(w, c);
                    continue;
                }
                aplastar(st, c, dt);
                brillo(st, c, dt, BRILLO_SUELO);
                continue;
            }
            if (c.aerea) {
                if (estela == null) {
                    estela = Estela.de(w, st);
                }
                if (estela.tren != null) {
                    volar(w, st, c, estela, dt);
                    continue;
                }
            }
            if (c.suelo == Integer.MIN_VALUE) {
                c.tBusca += dt;
                if (c.tBusca >= 0.5) {
                    c.tBusca = 0;
                    int bx = (int) Math.floor(c.ancla.x), bz = (int) Math.floor(c.ancla.z);
                    c.suelo = Bloques.suelo(w, bx, bz, (int) c.ancla.y, (int) c.ancla.y - 80);
                }
            }
            if (c.t > 120) {
                quitar(w, c);
                continue;
            }
            double caida = Mapa.tramo() >= 6 ? VEL_CAIDA * 0.35 : VEL_CAIDA;
            boolean conoce = c.suelo != Integer.MIN_VALUE;
            double alt = conoce ? c.ancla.y - LARGO - (c.suelo + 1) : 99;
            double abre = Math.min(1, c.t / APERTURA);
            double facil = 0.3 + 0.7 * abre * abre * (3 - 2 * abre);
            double flare = conoce ? Math.max(0.45, Math.min(1, 0.45 + 0.55 * alt / 5)) : 1;
            c.ancla.y -= caida * facil * flare * dt;
            double env = 0.7 + 0.6 * Math.exp(-c.t / 2.5);
            double calma = conoce ? 0.55 + 0.45 * Math.max(0, Math.min(1, alt / 6)) : 1;
            double a = Ajustes.sabotaje() ? 0 : AMPLITUD * env * calma;
            double w0 = Math.PI * 2 / PERIODO;
            double viento = Ajustes.sabotaje() ? 0 : 0.05 * Math.sin(0.31 * c.t + c.fase2) + 0.03 * Math.sin(0.83 * c.t + c.fase);
            double ax = a * Math.sin(w0 * c.t + c.fase) + viento, az = a * 0.7 * Math.sin(w0 * 0.83 * c.t + c.fase2) + viento * 0.6;
            c.tAviso += dt;
            if (conoce && alt > 3 && alt < 60 && c.tAviso >= AVISO_CADA) {
                c.tAviso = 0;
                particula(st, P_AVISO, new Vector3d(c.ancla.x, c.suelo + 1.1, c.ancla.z));
            }
            Vector3d p = new Vector3d(c.ancla.x + LARGO * Math.sin(ax), c.ancla.y - LARGO * Math.cos(ax) * Math.cos(az),
                    c.ancla.z + LARGO * Math.sin(az));
            if (c.suelo != Integer.MIN_VALUE && p.y <= c.suelo + 1) {
                p.y = c.suelo + 1;
                c.enSuelo = true;
                c.tSuelo = Math.max(c.tSuelo, 0);
                Modelos.quitar(st, c.tela);
                c.tela = null;
                girar(st, c.cofre, 0, 0);
                aterrizar(st, p);
            } else {
                girar(st, c.cofre, (float) az, (float) -ax);
                girar(st, c.tela, (float) az, (float) -ax);
                Modelos.mover(st, c.tela, p);
            }
            c.pos = p;
            Modelos.mover(st, c.cofre, p);
            if (!c.enSuelo) {
                brillo(st, c, dt, c.aerea ? BRILLO_AIRE : BRILLO_AIRE * 1.6);
            }
        }
    }

    private record Estela(AccesoTren.Estado tren, double v, double tope, double[] gente) {
        static Estela de(World w, Store<EntityStore> st) {
            AccesoTren.Estado t = AccesoTren.de(w);
            if (t == null) {
                return new Estela(null, 0, 0, null);
            }
            double[] g = new double[w.getPlayerRefs().size() + 1];
            int n = 0;
            for (PlayerRef pr : w.getPlayerRefs()) {
                Ref<EntityStore> r = pr.getReference();
                TransformComponent tc = r == null || !r.isValid() ? null : st.getComponent(r, TransformComponent.getComponentType());
                if (tc == null) {
                    continue;
                }
                Vector3d p = tc.getPosition();
                if (Math.abs(p.z - t.cz()) < 14 && p.x > t.x() + Grua.X0 - 70 && p.x < t.x() + Grua.X1 + 6 && n < g.length) {
                    g[n++] = p.x;
                }
            }
            if (n == 0) {
                g[n++] = t.x() + Grua.X1 - 12;
            }
            return new Estela(t, Gancho.velTren(w), com.hubsocial.tren.TrenPlugin.topeEstela(w), java.util.Arrays.copyOf(g, n));
        }
    }

    static double pasa(double d, double v) {
        double llega = Math.min(v, ESTELA_LLEGA), pasa = Math.min(v, ESTELA_PASA);
        if (d >= ESTELA_LEJOS) {
            return llega;
        }
        if (d > ESTELA_CERCA) {
            return pasa + (llega - pasa) * (d - ESTELA_CERCA) / (ESTELA_LEJOS - ESTELA_CERCA);
        }
        return d >= -ESTELA_CERCA ? pasa : Math.min(v, pasa - ESTELA_CERCA - d);
    }

    private static void volar(World w, Store<EntityStore> st, Caja c, Estela e, double dt) {
        double d = Double.MAX_VALUE;
        for (double x : e.gente) {
            if (Math.abs(c.pos.x - x) < Math.abs(d)) {
                d = c.pos.x - x;
            }
        }
        if (!c.suelta && (c.t > ESTELA_S || c.ancla.x > e.tope && e.v > 2 || c.vx > 1 && choca(w, c, dt))) {
            c.suelta = true;
        }
        double quiere = c.suelta ? 0 : Math.max(0, e.v - pasa(d, e.v)), da = ESTELA_ACEL * dt * (c.suelta ? 2.5 : 1);
        c.vx += Math.max(-da, Math.min(da, quiere - c.vx));
        c.ancla.x += c.vx * dt;
        if (Double.isNaN(c.alto)) {
            c.alto = e.tren.fy() + ThreadLocalRandom.current().nextDouble(ESTELA_Y0, ESTELA_Y1);
        }
        double abre = Math.min(1, c.t / APERTURA), facil = 0.3 + 0.7 * abre * abre * (3 - 2 * abre), y = c.ancla.y - LARGO;
        boolean atras = c.suelta || d < -ESTELA_CERCA * 1.6;
        c.ancla.y -= (atras ? VEL_CAIDA * 2.4 : VEL_CAIDA * 1.35 * Math.max(0, Math.min(1, (y - c.alto) / 2.5))) * facil * dt;
        if (y < e.tren.fy() - ESTELA_FONDO || c.t > 120) {
            quitar(w, c);
            return;
        }
        double w0 = Math.PI * 2 / PERIODO, a = Ajustes.sabotaje() ? 0 : AMPLITUD * (0.6 + 0.6 * Math.exp(-c.t / 2.5));
        double ax = a * Math.sin(w0 * c.t + c.fase) - 0.3 * Math.min(1, c.vx / 15), az = a * 0.6 * Math.sin(w0 * 0.83 * c.t + c.fase2);
        Vector3d p = new Vector3d(c.ancla.x + LARGO * Math.sin(ax), c.ancla.y - LARGO * Math.cos(ax) * Math.cos(az), c.ancla.z + LARGO * Math.sin(az));
        girar(st, c.cofre, (float) az, (float) -ax);
        girar(st, c.tela, (float) az, (float) -ax);
        c.pos = p;
        Modelos.mover(st, c.tela, p);
        Modelos.mover(st, c.cofre, p);
        brillo(st, c, dt, BRILLO_AIRE);
    }

    private static boolean choca(World w, Caja c, double dt) {
        int x = (int) Math.floor(c.pos.x + 1.6 + c.vx * dt), z = (int) Math.floor(c.pos.z);
        for (double y : new double[]{c.pos.y + 0.6, c.pos.y + LARGO * 0.6, c.ancla.y + 0.5}) {
            int b = Bloques.get(w, x, (int) Math.floor(y), z);
            if (b > 0 && Bloques.solido(b)) {
                return true;
            }
        }
        return false;
    }

    private static void brillo(Store<EntityStore> st, Caja c, double dt, double cada) {
        c.tBrillo -= dt;
        if (c.tBrillo > 0 || c.recogida) {
            return;
        }
        c.tBrillo = cada * ThreadLocalRandom.current().nextDouble(0.8, 1.3);
        particula(st, P_BRILLO, new Vector3d(c.pos).add(0, 1.1 * escala(), 0));
    }

    private static void aterrizar(Store<EntityStore> st, Vector3d p) {
        particula(st, P_ATERRIZA, p);
        particula(st, P_ASTILLAS, new Vector3d(p).add(0, 0.4, 0));
        for (int i = 0; i < 4; i++) {
            double ang = i * Math.PI / 2 + Math.PI / 4;
            particula(st, P_AVISO, new Vector3d(p.x + Math.cos(ang) * 1.2, p.y + 0.1, p.z + Math.sin(ang) * 1.2));
        }
        sonar3d(st, SND_ATERRIZA, p);
        sonar3d(st, SND_TELA, new Vector3d(p).add(0, 1.5, 0));
    }

    private static void aplastar(Store<EntityStore> st, Caja c, double dt) {
        if (c.cofre == null || !c.cofre.isValid() || c.tAplasta > T_APLASTA) {
            return;
        }
        c.tAplasta += dt;
        try {
            com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent es = st.getComponent(c.cofre,
                    com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent.getComponentType());
            if (es != null) {
                double k = Math.min(1, c.tAplasta / T_APLASTA);
                es.setScale((float) (escala() * (1 - 0.14 * Math.sin(2 * Math.PI * k) * (1 - k))));
                double salto = 0.22 * Math.max(0, Math.sin(2 * Math.PI * k - 0.6)) * (1 - k);
                Modelos.mover(st, c.cofre, new Vector3d(c.pos).add(0, salto, 0));
            }
        } catch (Throwable ignorado) {
        }
    }

    private static void particula(Store<EntityStore> st, String id, Vector3d p) {
        try {
            com.hypixel.hytale.server.core.universe.world.ParticleUtil.spawnParticleEffect(id, new Vector3d(p), st);
        } catch (Throwable ignorado) {
        }
    }

    private static void sonar3d(Store<EntityStore> st, String id, Vector3d p) {
        try {
            int i = com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent.getAssetMap().getIndex(id);
            if (i >= 0) {
                com.hypixel.hytale.server.core.universe.world.SoundUtil.playSoundEvent3d(i, com.hypixel.hytale.protocol.SoundCategory.SFX,
                        p.x, p.y, p.z, st);
            }
        } catch (Throwable ignorado) {
        }
    }

    static void olvidar() {
        POR_MUNDO.keySet().removeIf(Gancho::muerto);
        ESTACIONES.keySet().removeIf(Gancho::muerto);
        RELOJ.keySet().removeIf(Gancho::muerto);
        ROTULADO.keySet().removeIf(Gancho::muerto);
    }

    private static void girar(Store<EntityStore> st, Ref<EntityStore> r, float pitch, float roll) {
        if (r == null || !r.isValid()) {
            return;
        }
        try {
            TransformComponent tc = st.getComponent(r, TransformComponent.getComponentType());
            if (tc != null) {
                tc.setRotation(new Rotation3f(pitch, 0f, roll));
            }
        } catch (Throwable ignorado) {
        }
    }

    static Caja guiada(World w, String item, int n, Vector3d pos) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (st.isProcessing()) {
            return null;
        }
        Caja c = new Caja(w, new Vector3d(pos).add(0, LARGO, 0), Integer.MIN_VALUE, item, n);
        c.guiada = c.bloqueada = true;
        c.pos = new Vector3d(pos);
        c.cofre = Modelos.crear(st, MODELO_CAJA, c.pos, 0f, 0f, escala(), true);
        if (c.cofre == null) {
            return null;
        }
        de(w).add(c);
        return c;
    }

    static void poner(Store<EntityStore> st, Caja c, Vector3d pos, double balanceo) {
        if (c.recogida) {
            return;
        }
        c.pos = new Vector3d(pos);
        Modelos.mover(st, c.cofre, pos);
        girar(st, c.cofre, 0, (float) balanceo);
        if (c.tela != null) {
            Modelos.mover(st, c.tela, pos);
            girar(st, c.tela, 0, (float) balanceo);
        }
    }

    static void tela(World w, Caja c) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (c == null || c.recogida || c.tela != null || st.isProcessing()) {
            return;
        }
        c.tela = Modelos.crear(st, MODELO_PARACAIDAS, c.pos, 0f, 0f, escala(), true);
        particula(st, P_ABRE, new Vector3d(c.pos).add(0, LARGO, 0));
    }

    static Caja cerca(World w, Vector3d pos, double r) {
        List<Caja> l = POR_MUNDO.get(w);
        if (l == null) {
            return null;
        }
        Caja mejor = null;
        double mejorD = r * r;
        for (Caja c : l) {
            if (c.recogida || c.bloqueada) {
                continue;
            }
            double d = new Vector3d(c.pos).add(0, 0.5 * ESCALA, 0).distanceSquared(pos);
            if (d <= mejorD) {
                mejorD = d;
                mejor = c;
            }
        }
        return mejor;
    }

    static boolean recoger(World w, Caja c) {
        if (c == null || c.recogida) {
            return false;
        }
        c.recogida = true;
        recogidas++;
        try {
            Store<EntityStore> st = w.getEntityStore().getStore();
            Vector3d m = new Vector3d(c.pos).add(0, 0.5 * ESCALA, 0);
            particula(st, P_RECOGE, m);
            particula(st, P_RECOGE2, m);
            particula(st, P_ABRE, new Vector3d(m).add(0, 0.6, 0));
            particula(st, P_BRILLO, new Vector3d(m).add(0, 1.0, 0));
        } catch (Throwable ignorado) {
        }
        quitar(w, c);
        return true;
    }

    static void quitar(World w, Caja c) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        Modelos.quitar(st, c.cofre);
        Modelos.quitar(st, c.tela);
        c.cofre = null;
        c.tela = null;
        List<Caja> l = POR_MUNDO.get(w);
        if (l != null) {
            l.remove(c);
        }
    }

    static int vivas(World w) {
        List<Caja> l = POR_MUNDO.get(w);
        return l == null ? 0 : l.size();
    }
}
