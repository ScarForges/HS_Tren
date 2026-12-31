package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Cubi {
    static final Map<World, Cubi> POR_MUNDO = new ConcurrentHashMap<>();
    static double[] pasarela() {
        return Fases.actual().cubiPasarela;
    }

    static double[] mesas() {
        return Fases.actual().cubiMesas;
    }
    static final float ESCALA = 2.0f, ESC_BOCA = 0.85f;
    static final double SOBRE = 1.65;
    static final String VOZ_A = "HS_Tren_SFX_Cubi_Voz_A", VOZ_B = "HS_Tren_SFX_Cubi_Voz_B";
    static final String NOMBRE = "Cubi";
    static final long HUECO_SIEMPRE_MS = 15_000;
    static final int VOZ_PASOS = 12;
    private java.util.Set<java.util.UUID> cine = java.util.Set.of();
    private String[] trasCine;

    private static boolean util(String clave) {
        return clave.startsWith("eleccion") || clave.startsWith("jefe") || switch (clave) {
            case "anden", "estacion", "caldera_baja", "corteSalta", "troncosGancho", "palanca", "nave", "acoso" -> true;
            default -> false;
        };
    }

    static final long HUECO_MS = 60_000, REPETIR_MS = 90_000, GUIA_RESPETO_MS = 20_000, RELLENO_MS = 240_000;
    private long ultimoRelleno;

    private static boolean relleno(String clave) {
        return clave.startsWith("jornada") || clave.startsWith("combo") || clave.startsWith("superado") || clave.equals("botin")
                || clave.equals("grua") || clave.equals("mesa_gancho") || clave.startsWith("novedad");
    }
    static final double RADIO_VOZ = 40;
    private static final Map<String, Integer> SONIDOS = new ConcurrentHashMap<>();

    final World w;
    Entidades.Ent cubi, boca;
    final Vector3d rel = new Vector3d(pasarela()[0], pasarela()[1], pasarela()[2]);
    private char lugar = 'P';
    final Vector3d meta = new Vector3d(rel);
    Vector3d fijo;
    float yaw, yawBoca;
    boolean sinModelo;

    String texto;
    int nivel;
    private volatile Vector3d piesUlt;
    Voz.Plan plan;
    long t0, leerHasta;
    int paso;
    boolean completo;
    String firma;
    int lineas = -1;
    boolean conSeguir;
    private final ArrayDeque<String[]> cola = new ArrayDeque<>();
    private final Map<String, Long> dicho = new ConcurrentHashMap<>();
    private long ultimoComentario;
    private long barrido;
    private volatile char animo;
    private volatile long animoDesde, animoHasta;
    private long brilloEn;
    private float cabeceo, ladeo;
    private float cabMira;
    private long popDesde, saltitoDesde, proximoSaltito;
    private int ladoPop = 1;
    private double tonoFrase;
    private String ultimaFrase;
    private long ultimaFraseMs;
    static final long NO_REPETIR_MS = 30_000;
    static final String P_HABLA = "HS_Tren_Cubi_Habla", P_APARECE = "HS_Tren_Cubi_Aparece";

    static void animo(World w, char cual, double segundos) {
        Cubi c = w == null ? null : POR_MUNDO.get(w);
        if (c != null) {
            c.animo(cual, segundos);
        }
    }

    void animo(char cual, double segundos) {
        long ahora = System.currentTimeMillis();
        if (animo != cual || ahora > animoHasta) {
            animoDesde = ahora;
        }
        animo = cual;
        animoHasta = ahora + (long) (segundos * 1000);
    }

    private Vector3d cuerpo(Vector3d pies, long ahora) {
        double t = (ahora % 600_000L) / 1000.0;
        double dy = Math.sin(t * 2.1) * 0.06 + Math.sin(t * 0.83 + 1.3) * 0.02, dx = 0, dz = 0;
        float cab = cabMira;
        float lad = texto != null && !completo ? (float) (Math.sin(t * 3.3) * 0.10) : (float) (Math.sin(t * 0.7) * 0.03);
        if (texto != null && !completo) {
            cab += (float) (Math.sin(t * 5.5) * 0.03);
        }
        char a = ahora <= animoHasta ? animo : 0;
        double ta = (ahora - animoDesde) / 1000.0;
        double tp = (ahora - popDesde) / 1000.0;
        if (tp >= 0 && tp < 0.9) {
            if (tp < 0.28) {
                dy += Math.sin(tp / 0.28 * Math.PI) * 0.13;
            }
            lad += (float) (ladoPop * 0.2 * Math.exp(-tp * 5.0) * Math.cos(tp * 13.0));
            cab += (float) (-0.06 * Math.exp(-tp * 6.0));
        }
        if (a == 0 && texto == null) {
            if (proximoSaltito == 0) {
                proximoSaltito = ahora + 6000 + ThreadLocalRandom.current().nextLong(6000);
            } else if (ahora >= proximoSaltito) {
                saltitoDesde = ahora;
                proximoSaltito = ahora + 9000 + ThreadLocalRandom.current().nextLong(9000);
            }
            double ts = (ahora - saltitoDesde) / 1000.0;
            if (ts >= 0 && ts < 0.5) {
                dy += Math.sin(ts / 0.5 * Math.PI) * 0.16;
                cab += (float) (-0.05 * Math.sin(ts / 0.5 * Math.PI));
            }
        }
        if (a == 'A') {
            double fuerza = Math.max(0.25, 1 - ta * 0.35);
            dy = Math.abs(Math.sin(ta * Math.PI * 2.4)) * 0.42 * fuerza;
            lad = (float) (Math.sin(ta * Math.PI * 2.4) * 0.12);
        } else if (a == 'M') {
            dy = -0.12 + Math.sin(t * 31) * 0.012;
            dx = Math.sin(t * 43) * 0.022;
            dz = Math.cos(t * 37) * 0.022;
            lad = (float) (Math.sin(t * 29) * 0.05);
            cab = 0f;
        } else if (a == 'H') {
            dy += 0.18 * Math.min(1, ta * 1.5);
            cab = (float) (-0.12 * Math.min(1, ta * 1.5));
            lad = 0f;
        }
        cabeceo += (cab - cabeceo) * 0.2f;
        ladeo += (lad - ladeo) * 0.35f;
        return new Vector3d(pies.x + dx, pies.y + dy, pies.z + dz);
    }

    private void colocarCuerpo(Store<EntityStore> st, Vector3d pies, long ahora) {
        if (cubi == null || !cubi.viva()) {
            return;
        }
        TransformComponent tc = st.getComponent(cubi.ref, TransformComponent.getComponentType());
        if (tc != null) {
            tc.setPosition(cuerpo(pies, ahora));
            tc.setRotation(fijo == null ? Serpiente.orientar(Diseno.PIVOTE_X + rel.x, cabeceo, yaw, ladeo) : new Rotation3f(cabeceo, yaw, ladeo));
        }
    }

    private Cubi(World w) {
        this.w = w;
    }

    static Cubi de(World w) {
        return POR_MUNDO.computeIfAbsent(w, Cubi::new);
    }

    void decir(String txt, String gesto) {
        decir(txt, gesto, 0);
    }

    void decir(String txt, String gesto, int nv) {
        if (!Planos.enCine(w).isEmpty()) {
            if (nv == 0) {
                trasCine = new String[]{txt, gesto};
            }
            return;
        }
        cola.clear();
        String[] partes = T.paraMundo(txt, w).split(" \\| ");
        for (int i = 1; i < partes.length; i++) {
            cola.add(new String[]{partes[i], null, String.valueOf(nv)});
        }
        empezar(partes[0], gesto, nv);
    }

    void encolar(String txt, String gesto, int nv) {
        if (!Planos.enCine(w).isEmpty()) {
            if (nv == 0) {
                trasCine = new String[]{trasCine == null ? txt : trasCine[0] + " | " + txt, gesto};
            }
            return;
        }
        String[] partes = T.paraMundo(txt, w).split(" \\| ");
        int i = 0;
        if (texto == null) {
            empezar(partes[0], gesto, nv);
            i = 1;
        }
        for (; i < partes.length && cola.size() < 4; i++) {
            cola.add(new String[]{partes[i], i == 0 ? gesto : null, String.valueOf(nv)});
        }
    }

    boolean ocupado() {
        return texto != null;
    }

    private void empezar(String txt, String gesto, int nv) {
        texto = txt;
        nivel = nv;
        plan = Voz.plan(txt);
        t0 = System.currentTimeMillis();
        paso = 0;
        completo = false;
        leerHasta = 0;
        firma = null;
        popDesde = t0;
        ladoPop = -ladoPop;
        tonoFrase = ThreadLocalRandom.current().nextDouble(-1.2, 1.2);
        if (sinModelo) {
            for (PlayerRef pr : w.getPlayerRefs()) {
                if (MenuCubi.quiere(pr.getUuid(), nv)) {
                    Juego.titulo(pr, NOMBRE, txt, false);
                }
            }
        }
        gesto(gesto == null ? "Hablar" : gesto);
    }

    void pulsado() {
        if (texto != null) {
            siguiente();
        }
    }

    private void mirarCine() {
        boolean antes = !cine.isEmpty();
        cine = Planos.enCine(w);
        boolean hay = !cine.isEmpty();
        if (hay && !antes) {
            if (texto != null && nivel == 0 && trasCine == null) {
                StringBuilder s = new StringBuilder(texto);
                for (String[] c : cola) {
                    s.append(" | ").append(c[0]);
                }
                trasCine = new String[]{s.toString(), null};
            }
            cola.clear();
            texto = null;
            plan = null;
            firma = null;
        } else if (!hay && antes && trasCine != null) {
            String[] g = trasCine;
            trasCine = null;
            decir(g[0], g[1], 0);
        }
    }

    private void siguiente() {
        String[] s = cola.poll();
        if (s != null) {
            empezar(s[0], s[1], s.length > 2 ? Integer.parseInt(s[2]) : 0);
        } else {
            texto = null;
            plan = null;
            firma = null;
        }
    }

    static long lectura(String t) {
        return 1600 + 45L * (t == null ? 0 : t.length());
    }

    static void comentar(World w, String clave, String txt, String gesto, boolean urgente) {
        if (w == null || txt == null) {
            return;
        }
        Cubi c = de(w);
        if (!Planos.enCine(w).isEmpty()) {
            return;
        }
        long ahora = System.currentTimeMillis();
        Long antes = c.dicho.get(clave);
        if (antes != null && (ahora - antes < REPETIR_MS || util(clave) && !"caldera_baja".equals(clave))) {
            return;
        }
        if (ahora - c.ultimoComentario < HUECO_SIEMPRE_MS && !"caldera_baja".equals(clave) && !clave.startsWith("jefe")) {
            return;
        }
        if (txt.equals(c.ultimaFrase) && ahora - c.ultimaFraseMs < NO_REPETIR_MS) {
            return;
        }
        if (!urgente && (Tutorial.activo() || ahora - c.ultimoComentario < HUECO_MS || c.ocupado()
                || Tutorial.desdeUltimaFrase() < GUIA_RESPETO_MS)) {
            return;
        }
        if (relleno(clave) && ahora - c.ultimoRelleno < RELLENO_MS) {
            return;
        }
        if (relleno(clave)) {
            c.ultimoRelleno = ahora;
        }
        int nv = util(clave) ? 1 : 2;
        if (MenuCubi.nadieQuiere(w, nv)) {
            return;
        }
        c.dicho.put(clave, ahora);
        c.ultimoComentario = ahora;
        c.ultimaFrase = txt;
        c.ultimaFraseMs = ahora;
        if (urgente && !Tutorial.activo() && (!c.ocupado() || c.nivel == 2)) {
            c.decir(txt, gesto, nv);
        } else {
            c.encolar(txt, gesto, nv);
        }
    }

    void ir(double[] punto) {
        if (punto == null || !dentroDelTren(punto[0], punto[1], punto[2])) {
            double[] pa = pasarela();
            meta.set(pa[0], pa[1], pa[2]);
            return;
        }
        meta.set(punto[0], punto[1], punto[2]);
    }

    static final double HOLGURA_X = 4, HOLGURA_Z = 7, HOLGURA_Y = 9, SEPARADO = 30;

    static boolean dentroDelTren(double x, double y, double z) {
        Fases.Fase f = Fases.actual();
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) && x >= f.x0 - HOLGURA_X && x <= f.x1 + HOLGURA_X
                && Math.abs(z) <= HOLGURA_Z && Math.abs(y) <= HOLGURA_Y;
    }

    private volatile Vector3d pufEn, pufA;

    void ir(char donde) {
        lugar = donde;
        ir(donde == 'M' ? mesas() : pasarela());
    }

    void recolocar() {
        if (fijo == null) {
            ir(lugar);
        }
    }

    void paso(Vector3d pivote) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        long ahora = System.currentTimeMillis();
        if (ahora > barrido) {
            barrido = ahora + 5000;
            Entidades.barrer(st);
        }
        Vector3d pies = fijo != null ? new Vector3d(fijo) : pivote == null ? null : new Vector3d(pivote).add(rel);
        if (pies == null) {
            return;
        }
        if (!sinModelo && (cubi == null || !cubi.viva())) {
            Model m = Entidades.modelo(Entidades.CUBI, 1f);
            if (m == null) {
                sinModelo = true;
                Entidades.aviso1("sin-cubi", "Falta el modelo " + Entidades.CUBI + ": Cubi habla por titulos");
            } else {
                Entidades.quitar(cubi);
                cubi = Entidades.crear(st, m, pies, yaw, ESCALA, true, "Aparecer");
                if (cubi != null) {
                    Entidades.CUBIS.put(cubi.id, w);
                    Efectos.fx(w, P_APARECE, new Vector3d(pies).add(0, 1.0, 0));
                    animo('A', 1.0);
                }
            }
        }
        Vector3d pe = pufEn, pa = pufA;
        if (pe != null) {
            pufEn = null;
            pufA = null;
            if (cubi != null && cubi.viva()) {
                Efectos.fx(w, P_APARECE, new Vector3d(pe).add(0, 1.0, 0));
                if (pa != null) {
                    Efectos.fx(w, P_APARECE, new Vector3d(pa).add(0, 1.0, 0));
                }
                animo('A', 0.8);
            }
            Entidades.aviso1("cubi-puf", "Cubi se habia separado del tren: recolocado (" + (int) pe.x + "," + (int) pe.y + "," + (int) pe.z + ")");
        }
        if (fijo != null) {
            mirarAlMasCercano(st, pies, 1f, false);
            colocarCuerpo(st, pies, ahora);
            Entidades.colocar(st, boca, posBoca(pies), yawBoca);
        }
        piesUlt = pies;
        mirarCine();
        avanzarTexto(st, ahora);
        bocadillo(st, pies);
        if (cubi != null && cubi.viva()) {
            Privadas.ocultarA(cubi.id, cine);
        }
        if (boca != null && boca.viva()) {
            Privadas.ocultarA(boca.id, !cine.isEmpty() ? cine : texto == null ? null : MenuCubi.ocultos(w, nivel));
        }
        MenuCubi.paso(w, st, pies, fijo != null);
    }

    Vector3d pies() {
        Vector3d p = piesUlt;
        return p == null ? null : new Vector3d(p);
    }

    private void avanzarTexto(Store<EntityStore> st, long ahora) {
        if (texto == null) {
            return;
        }
        if (!completo && plan != null) {
            long el = ahora - t0;
            while (paso < plan.pasos.size() && plan.pasos.get(paso).tMs <= el) {
                Voz.Paso p = plan.pasos.get(paso++);
                if (p.son != 0 && paso <= VOZ_PASOS) {
                    voz(st, p);
                }
            }
            if (paso >= plan.pasos.size() || el > plan.total + 200) {
                completo = true;
                leerHasta = Math.max(ahora + 700, t0 + lectura(texto));
            }
        }
        if (completo && ahora > leerHasta) {
            siguiente();
        }
    }

    private void bocadillo(Store<EntityStore> st, Vector3d pies) {
        if (sinModelo) {
            return;
        }
        boolean seguir = !cola.isEmpty();
        int vis = -1;
        String f = texto == null ? "-" : texto.hashCode() + "|" + seguir;
        if (f.equals(firma) && boca != null && boca.viva()) {
            return;
        }
        Model m;
        int n = 1;
        if (texto == null) {
            m = Entidades.modeloVacio(Entidades.BOCADILLO);
        } else {
            n = Texto.lineas(texto);
            m = Entidades.modeloTexto(Entidades.BOCADILLO, Texto.piezas(texto, vis, NOMBRE, null,
                    seguir ? T.enIdioma(T.idiomaMundo(w), "hstren.cubi.seguir") : null), n);
        }
        if (m == null) {
            Entidades.aviso1("sin-bocadillo", "Falta el modelo " + Entidades.BOCADILLO + ": sin bocadillo");
            firma = f;
            return;
        }
        if (boca == null || !boca.viva()) {
            if (texto == null) {
                firma = f;
                return;
            }
            boca = Entidades.crear(st, m, posBoca(pies), yawBoca, ESC_BOCA, false, null);
        } else {
            Entidades.cambiarModelo(boca, m);
        }
        lineas = n;
        firma = f;
    }

    Vector3d posBoca(Vector3d pies) {
        return new Vector3d(pies).add(0, SOBRE - Texto.Y_PLACA / Texto.UPB * ESC_BOCA, 0);
    }

    private void voz(Store<EntityStore> st, Voz.Paso p) {
        long ahora = System.currentTimeMillis();
        Vector3d pu = piesUlt;
        if (ahora > brilloEn && pu != null && !sinModelo && !MenuCubi.nadieQuiere(w, nivel)) {
            brilloEn = ahora + 650;
            Efectos.fx(w, P_HABLA, new Vector3d(pu).add(0, 0.9, 0));
        }
        int idx = sonido(p.son == 'A' ? VOZ_A : VOZ_B);
        if (idx < 0) {
            return;
        }
        Vector3d c = fijo != null ? fijo : null;
        for (PlayerRef pr : w.getPlayerRefs()) {
            try {
                if (!MenuCubi.vozPara(pr.getUuid(), nivel)) {
                    continue;
                }
                if (c != null || cerca(st, pr, RADIO_VOZ)) {
                    SoundUtil.playSoundEvent2dToPlayer(pr, idx, SoundCategory.SFX, (float) p.vol, Voz.pitch(Math.max(-8.0, Math.min(8.0, p.semi + tonoFrase))));
                }
            } catch (Throwable t) {
                Entidades.aviso1("voz", "Voz de Cubi: " + t);
            }
        }
    }

    private boolean cerca(Store<EntityStore> st, PlayerRef pr, double r) {
        if (cubi == null || !cubi.viva()) {
            return true;
        }
        Ref<EntityStore> ref = pr.getReference();
        TransformComponent a = ref == null || !ref.isValid() ? null : st.getComponent(ref, TransformComponent.getComponentType());
        TransformComponent b = st.getComponent(cubi.ref, TransformComponent.getComponentType());
        return a == null || b == null || a.getPosition().distance(b.getPosition()) <= r;
    }

    static int sonido(String id) {
        Integer c = SONIDOS.get(id);
        if (c != null) {
            return c;
        }
        int i = -1;
        try {
            i = SoundEvent.getAssetMap().getIndex(id);
            if (i == Integer.MIN_VALUE) {
                i = -1;
            }
        } catch (Throwable ignorado) {
            i = -1;
        }
        if (i < 0) {
            Entidades.aviso1("snd-" + id, "Falta el sonido " + id);
        }
        SONIDOS.put(id, i);
        return i;
    }

    void gesto(String clave) {
        if (clave == null || cubi == null || !cubi.viva()) {
            return;
        }
        switch (clave) {
            case "GiroEntero" -> animo('A', 2.2);
            case "Saltito" -> animo('A', 1.0);
            case "Ups" -> animo('M', 2.5);
            case "Pensar" -> animo('H', 5.0);
            default -> {
            }
        }
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        try {
            AnimationUtils.playAnimation(cubi.ref, AnimationSlot.Status, clave, false, st);
        } catch (Throwable t) {
            Entidades.aviso1("anim", "Gesto de Cubi: " + t);
        }
    }

    static void arrastrarTick(Store<EntityStore> st, World w, Vector3d pivote, float dt) {
        try {
            Faenas.arrastrarTick(st, w, pivote);
        } catch (Throwable fallo) {
            Entidades.aviso1("faenas-tick", "Faenas de a bordo: " + fallo);
        }
        Cubi c = POR_MUNDO.get(w);
        if (c == null || c.fijo != null || pivote == null) {
            return;
        }
        if (!dentroDelTren(c.meta.x, c.meta.y, c.meta.z)) {
            double[] pa = pasarela();
            c.meta.set(pa[0], pa[1], pa[2]);
        }
        if (!dentroDelTren(c.rel.x, c.rel.y, c.rel.z) || c.rel.distance(c.meta) > SEPARADO) {
            c.pufEn = Vagones.enTren(Vagones.ultimo, pivote, c.rel.x, c.rel.y, c.rel.z);
            c.rel.set(c.meta);
            c.pufA = Vagones.enTren(Vagones.ultimo, pivote, c.meta.x, c.meta.y, c.meta.z);
        }
        double k = Math.min(1.0, dt * 1.8);
        c.rel.add(new Vector3d(c.meta).sub(c.rel).mul(k));
        Vector3d pies = Vagones.enTren(Vagones.ultimo, pivote, c.rel.x, c.rel.y, c.rel.z);
        long ahora = System.currentTimeMillis();
        c.mirarAlMasCercano(st, pies, Math.min(1f, dt * 4f), ahora <= c.animoHasta && c.animo == 'H');
        c.colocarCuerpo(st, pies, ahora);
        Entidades.colocar(st, c.boca, c.posBoca(pies), c.yawBoca);
        c.piesUlt = pies;
        MenuCubi.arrastrarTick(st, w, pies, dt);
    }

    private void mirarAlMasCercano(Store<EntityStore> st, Vector3d pies, float k, boolean horizonte) {
        Vector3d ojo = null;
        double mejor = 30 * 30;
        for (PlayerRef pr : w.getPlayerRefs()) {
            Ref<EntityStore> ref = pr.getReference();
            TransformComponent t = ref == null || !ref.isValid() ? null : st.getComponent(ref, TransformComponent.getComponentType());
            if (t == null) {
                continue;
            }
            double d = t.getPosition().distanceSquared(pies);
            if (d < mejor) {
                mejor = d;
                ojo = t.getPosition();
            }
        }
        if (ojo == null) {
            if (horizonte) {
                yaw = acercar(yaw, (float) (-Math.PI / 2), k);
            }
            return;
        }
        float y = (float) Math.atan2(-(ojo.x - pies.x), -(ojo.z - pies.z));
        double hor = Math.hypot(ojo.x - pies.x, ojo.z - pies.z);
        float objetivo = (float) Math.max(-0.14, Math.min(0.14, Math.atan2(ojo.y + 1.5 - (pies.y + 1.0), Math.max(hor, 0.5)) * 0.5));
        cabMira += (objetivo - cabMira) * Math.min(1f, k * 0.5f);
        yaw = acercar(yaw, horizonte ? (float) (-Math.PI / 2) : y, k);
        yawBoca = acercar(yawBoca, y, k);
    }

    static float acercar(float a, float b, float k) {
        double d = (b - a) % (2 * Math.PI);
        if (d > Math.PI) {
            d -= 2 * Math.PI;
        } else if (d < -Math.PI) {
            d += 2 * Math.PI;
        }
        return (float) (a + d * k);
    }

    static void quitar(World w) {
        MenuCubi.cerrarTodos(w);
        Cubi c = POR_MUNDO.remove(w);
        if (c == null) {
            return;
        }
        Vector3d adios = c.piesUlt;
        if (adios != null && c.cubi != null && c.cubi.viva()) {
            Efectos.fx(w, P_APARECE, new Vector3d(adios).add(0, 1.0, 0));
        }
        Entidades.quitar(c.cubi);
        Entidades.quitar(c.boca);
        c.cubi = null;
        c.boca = null;
    }

    static void pulsar(World w, PlayerRef pr) {
        if (Antesala.pulsar(w, pr)) {
            return;
        }
        Cubi c = POR_MUNDO.get(w);
        if (c == null) {
            return;
        }
        if (c.texto != null) {
            c.pulsado();
        }
        MenuCubi.alternar(w, pr, c.pies());
        c.gesto("Saltito");
    }

    private static volatile java.util.function.IntFunction<String> mejoras;

    static void registrarMejoras(java.util.function.IntFunction<String> f) {
        mejoras = f;
    }

    static String mejorasDe(int tramo) {
        java.util.function.IntFunction<String> f = mejoras;
        if (f == null) {
            return null;
        }
        try {
            return f.apply(tramo);
        } catch (Throwable t) {
            Entidades.aviso1("mejoras", "Mejoras de HS_TrenGancho: " + t);
            return null;
        }
    }

    static void evento(World w, String clave) {
        if (w == null || clave == null) {
            return;
        }
        w.execute(() -> {
            try {
                eventoAqui(w, clave);
            } catch (Throwable t) {
                Entidades.aviso1("evento-" + clave, "Evento de Cubi " + clave + ": " + t);
            }
        });
    }

    private static void eventoAqui(World w, String clave) {
        Tutorial.alEvento(w, clave);
        switch (clave) {
            case "caldera_baja" -> comentar(w, clave, T.r("hstren.cubi.calderaBaja"), "Ups", true);
            case "botin" -> comentar(w, clave, T.r("hstren.cubi.botin"), "Saltito", false);
            case "arpon" -> comentar(w, clave, T.r("hstren.cubi.arpon"), "Saltito", false);
            case "eleccion" -> comentar(w, clave + System.nanoTime(), T.r("hstren.cubi.eleccion"), "Saltito", true);
            case "grua" -> comentar(w, clave, T.r("hstren.cubi.grua"), "Inclinar", false);
            case "cajas" -> comentar(w, clave, T.r("hstren.cubi.cajas"), "Saltito", false);
            case "mesa_gancho" -> comentar(w, clave, T.r("hstren.cubi.mesaGancho"), "GiroEntero", false);
            default -> {
                if (clave.startsWith("mejora:")) {
                    comentarMejora(w, clave.substring(7));
                } else if (clave.startsWith("desbloqueo:")) {
                    Juego j = Partida.P.activo;
                    if (j != null && j.mundo == w) {
                        j.novedad(T.r("hstren.cubi.mesaTren", "lista", clave.substring(11)));
                    }
                }
            }
        }
    }

    private static void comentarMejora(World w, String rama) {
        String t = switch (rama) {
            case "motor" -> T.r("hstren.cubi.mejora.motor");
            case "caldera" -> T.r("hstren.cubi.mejora.caldera");
            case "carga" -> Fases.actual().cofres.length > 0 ? T.r("hstren.cubi.mejora.carga", "donde", Fases.actual().dondeMesas)
                    : T.r("hstren.cubi.mejora.cargaSinSitio");
            case "grua" -> T.r("hstren.cubi.mejora.grua");
            case "mirador" -> T.r("hstren.cubi.mejora.mirador");
            case "blindaje" -> T.r("hstren.cubi.mejora.blindaje");
            default -> null;
        };
        if (t != null) {
            comentar(w, "mejora:" + rama, t, "GiroEntero", true);
        }
    }

    static void mirador(Juego j, boolean ahora) {
        int nv = Ventajas.mirador;
        if (nv <= 0 || j == null || j.tramo >= Tramos.TUNELES) {
            return;
        }
        Tramos.Tramo sig = Tramos.TRAMOS[j.tramo + 1];
        Asaltos.Bioma b = Asaltos.BIOMAS.get(sig.mundo());
        String txt = (b != null && Asaltos.conMinijefe(j.tramo + 1)
                ? T.r("hstren.cubi.miradorJefe", "tramo", Tramos.nombreT(j.tramo + 1), "jefe", b.nombreJefe())
                : T.r("hstren.cubi.mirador", "tramo", Tramos.nombreT(j.tramo + 1)))
                + (nv >= 2 ? " | " + T.r("hstren.cubi.miradorEncargo", "encargo", sig.encargoTexto()) : "");
        comentar(j.mundo, "mirador" + j.tramo + "-" + nv, txt, "Pensar", ahora);
    }
}
