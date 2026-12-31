package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Vector3d;

final class MenuCubi {
    static final float ESC = 0.6f;
    static final double SEP = 0.36, ARRIBA = 2.05, LADO = 1.7, FRENTE = 0.4;
    static final long VIDA_MS = 25_000, MIRAR_MS = 100;
    static final double LEJOS = 10, POP = 0.12;

    static final Map<UUID, Integer> COMENTARIOS = new ConcurrentHashMap<>();
    static final int DE_SERIE = 1;

    private static int coment(UUID u) {
        return COMENTARIOS.getOrDefault(u, DE_SERIE);
    }

    static final Set<UUID> SIN_VOZ = ConcurrentHashMap.newKeySet();
    static final String[] NOMBRE_COMENT = {T.r("hstren.menu.coment.normal"), T.r("hstren.menu.coment.pocos"), T.r("hstren.menu.coment.ninguno")};

    static final Map<UUID, Menu> BOTONES = new ConcurrentHashMap<>();
    static final Map<UUID, Menu> POR_JUGADOR = new ConcurrentHashMap<>();
    private static final Map<World, Long> MIRADO = new ConcurrentHashMap<>();

    static final class Boton {
        final String accion;
        String texto;
        Entidades.Ent e;
        boolean resaltado;
        float yaw;

        Boton(String accion, String texto) {
            this.accion = accion;
            this.texto = texto;
        }
    }

    static final class Menu {
        final World w;
        final PlayerRef pr;
        final UUID jugador;
        final List<Boton> botones = new ArrayList<>();
        final Vector3d lado = new Vector3d(), frente = new Vector3d();
        long hasta;

        Menu(World w, PlayerRef pr) {
            this.w = w;
            this.pr = pr;
            this.jugador = pr.getUuid();
        }

        Vector3d pos(Vector3d pies, int k) {
            Boton b = botones.get(k);
            double pop = b.resaltado ? POP : 0;
            return new Vector3d(pies).add(lado.x * LADO + frente.x * (FRENTE + pop), ARRIBA - k * SEP, lado.z * LADO + frente.z * (FRENTE + pop));
        }
    }

    private MenuCubi() {
    }

    static boolean quiere(UUID u, int nivel) {
        if (nivel <= 0 || u == null) {
            return true;
        }
        int c = coment(u);
        return nivel == 1 ? c < 2 : c < 1;
    }

    static boolean vozPara(UUID u, int nivel) {
        return u != null && !SIN_VOZ.contains(u) && quiere(u, nivel);
    }

    static Set<UUID> ocultos(World w, int nivel) {
        if (nivel <= 0) {
            return Set.of();
        }
        Set<UUID> s = new HashSet<>();
        for (PlayerRef pr : w.getPlayerRefs()) {
            if (!quiere(pr.getUuid(), nivel)) {
                s.add(pr.getUuid());
            }
        }
        return s;
    }

    static boolean nadieQuiere(World w, int nivel) {
        if (nivel <= 0) {
            return false;
        }
        boolean alguno = false;
        for (PlayerRef pr : w.getPlayerRefs()) {
            alguno = true;
            if (quiere(pr.getUuid(), nivel)) {
                return false;
            }
        }
        return alguno;
    }

    static void alternar(World w, PlayerRef pr, Vector3d pies) {
        Menu m = POR_JUGADOR.get(pr.getUuid());
        if (m != null) {
            cerrar(m);
            return;
        }
        abrir(w, pr, pies, "raiz");
    }

    private static void abrir(World w, PlayerRef pr, Vector3d pies, String pantalla) {
        Store<EntityStore> st = w.getEntityStore().getStore();
        if (st.isProcessing() || pies == null) {
            return;
        }
        Menu viejo = POR_JUGADOR.remove(pr.getUuid());
        Menu m = new Menu(w, pr);
        if (viejo != null) {
            m.lado.set(viejo.lado);
            m.frente.set(viejo.frente);
            quitarBotones(viejo);
        } else {
            Vector3d ojo = posJugador(st, pr);
            Vector3d d = ojo == null ? new Vector3d(0, 0, 1) : new Vector3d(ojo.x - pies.x, 0, ojo.z - pies.z);
            if (d.lengthSquared() < 1e-4) {
                d.set(0, 0, 1);
            }
            d.normalize();
            m.frente.set(d);
            m.lado.set(-d.z, 0, d.x);
        }
        for (String[] o : opciones(pantalla, pr.getUuid())) {
            m.botones.add(new Boton(o[0], o[1]));
        }
        m.hasta = System.currentTimeMillis() + VIDA_MS;
        POR_JUGADOR.put(m.jugador, m);
        for (int k = 0; k < m.botones.size(); k++) {
            Boton b = m.botones.get(k);
            Model mod = Entidades.modeloBoton(T.resolver(b.texto, pr));
            if (mod == null) {
                Entidades.aviso1("sin-boton", "Falta el modelo " + Entidades.ROTULO + ": sin menu de Cubi");
                cerrar(m);
                return;
            }
            Vector3d p = m.pos(pies, k);
            b.yaw = (float) Math.atan2(-m.frente.x, -m.frente.z);
            b.e = Entidades.crear(st, mod, p, b.yaw, ESC, true, null, Entidades.PISTA_OPCION, Privadas.activo ? m.jugador : null);
            if (b.e != null) {
                BOTONES.put(b.e.id, m);
            }
        }
    }

    private static List<String[]> opciones(String pantalla, UUID u) {
        List<String[]> l = new ArrayList<>();
        if ("ajustes".equals(pantalla)) {
            l.add(new String[]{"coment", textoComent(u)});
            l.add(new String[]{"voz", textoVoz(u)});
            l.add(new String[]{"volver", T.r("hstren.menu.volver")});
            return l;
        }
        if ("guia".equals(pantalla)) {
            l.add(new String[]{"guiaRepetir", T.r("hstren.menu.guiaRepetir")});
            if (Enlace.guiaHayPendiente) {
                l.add(new String[]{"guiaSaltar", T.r("hstren.menu.guiaSaltar")});
            }
            l.add(new String[]{"volver", T.r("hstren.menu.volver")});
            return l;
        }
        if ("atajos".equals(pantalla)) {
            l.add(new String[]{"atajoEspacio", T.r("hstren.menu.atajoEspacio")});
            l.add(new String[]{"atajoJefe", T.r("hstren.menu.atajoJefe")});
            l.add(new String[]{"volver", T.r("hstren.menu.volver")});
            return l;
        }
        l.add(new String[]{"que", T.r("hstren.menu.que")});
        l.add(new String[]{"guia", T.r("hstren.menu.guia")});
        l.add(new String[]{"repetir", T.r("hstren.menu.repetir")});
        if (Tutorial.activo() || Tutorial.enTutorial()) {
            l.add(new String[]{"saltar", T.r("hstren.menu.saltar")});
        }
        l.add(new String[]{"viene", T.r("hstren.menu.viene")});
        l.add(new String[]{"atajos", T.r("hstren.menu.atajos")});
        l.add(new String[]{"ajustes", T.r("hstren.menu.ajustes")});
        return l;
    }

    static void cerrar(Menu m) {
        if (m == null) {
            return;
        }
        POR_JUGADOR.remove(m.jugador, m);
        quitarBotones(m);
    }

    private static void quitarBotones(Menu m) {
        for (Boton b : m.botones) {
            if (b.e != null) {
                BOTONES.remove(b.e.id);
                Entidades.quitar(b.e);
                b.e = null;
            }
        }
        m.botones.clear();
    }

    static void cerrarTodos(World w) {
        for (Menu m : new ArrayList<>(POR_JUGADOR.values())) {
            if (m.w == w) {
                cerrar(m);
            }
        }
        MIRADO.remove(w);
    }

    static void pulsar(World w, UUID boton, PlayerRef pr) {
        Menu m = BOTONES.get(boton);
        if (m == null || pr == null || !m.jugador.equals(pr.getUuid())) {
            return;
        }
        Boton b = null;
        for (Boton x : m.botones) {
            if (x.e != null && boton.equals(x.e.id)) {
                b = x;
            }
        }
        if (b == null) {
            return;
        }
        m.hasta = System.currentTimeMillis() + VIDA_MS;
        Cubi c = Cubi.POR_MUNDO.get(w);
        Vector3d pies = c == null ? null : c.pies();
        UUID u = m.jugador;
        switch (b.accion) {
            case "que" -> {
                cerrar(m);
                if (c != null) {
                    c.decir(textoEncargo(), "Pensar");
                }
            }
            case "repetir" -> {
                cerrar(m);
                Tutorial.repetir(w);
            }
            case "saltar" -> {
                cerrar(m);
                Tutorial.saltarTodo(w);
            }
            case "viene" -> {
                cerrar(m);
                if (c != null) {
                    c.decir(textoViene(), "Pensar");
                }
            }
            case "guia" -> abrir(w, pr, pies, "guia");
            case "guiaRepetir" -> {
                cerrar(m);
                Enlace.guiaOrdenPedida = 1;
            }
            case "guiaSaltar" -> {
                cerrar(m);
                Enlace.guiaOrdenPedida = 2;
            }
            case "ajustes" -> abrir(w, pr, pies, "ajustes");
            case "atajos" -> abrir(w, pr, pies, "atajos");
            case "atajoEspacio", "atajoJefe" -> {
                cerrar(m);
                boolean jefe = "atajoJefe".equals(b.accion);
                java.util.concurrent.CompletableFuture.runAsync(() -> Partida.P.atajo(jefe));
                return;
            }
            case "volver" -> abrir(w, pr, pies, "raiz");
            case "coment" -> {
                COMENTARIOS.put(u, (coment(u) + 1) % NOMBRE_COMENT.length);
                retitular(b, textoComent(u), pr);
            }
            case "voz" -> {
                if (!SIN_VOZ.remove(u)) {
                    SIN_VOZ.add(u);
                }
                retitular(b, textoVoz(u), pr);
            }
            default -> {
            }
        }
        if (c != null) {
            c.gesto("Saltito");
        }
    }

    private static String textoComent(UUID u) {
        return T.r("hstren.menu.comentarios", "nivel", NOMBRE_COMENT[coment(u)]);
    }

    private static String textoVoz(UUID u) {
        return T.r("hstren.menu.voz", "valor", SIN_VOZ.contains(u) ? T.r("hstren.menu.no") : T.r("hstren.menu.si"));
    }

    private static void retitular(Boton b, String texto, PlayerRef pr) {
        b.texto = texto;
        Model mod = Entidades.modeloBoton(T.resolver(texto, pr));
        if (mod != null) {
            Entidades.cambiarModelo(b.e, mod);
        }
    }

    static String textoEncargo() {
        Partida pa = Partida.P;
        Juego j = pa.activo;
        if (j == null) {
            return T.r("hstren.menu.preparando");
        }
        Tramos.Tramo t = pa.actual();
        String cab = T.r("hstren.menu.tramo", "n", pa.tramo + 1, "total", Tramos.TRAMOS.length, "tramo", Tramos.nombreT(t));
        if (j.abierto) {
            return cab + " | " + (j.tramo >= Tramos.TUNELES ? T.r("hstren.menu.cumplidoJefe") : T.r("hstren.menu.cumplidoPaso"));
        }
        String ahora = Tutorial.objetivoAhora();
        if (ahora != null) {
            return ahora + " | " + T.r("hstren.menu.pide", "falta", falta(pa));
        }
        return cab + " | " + T.r("hstren.menu.pide", "falta", falta(pa)) + " | " + Tramos.pistaT(t)
                + " | " + T.r("hstren.menu.lleva", "donde", Fases.actual().dondeCaldera);
    }

    private static String falta(Partida pa) {
        List<String> l = new ArrayList<>();
        for (Tramos.Pedido p : pa.encargo()) {
            int resto = p.cantidad() - pa.entregado.getOrDefault(p.item(), 0);
            if (resto > 0) {
                l.add(T.r("hstren.encargo.linea", "n", resto, "item", Tramos.item(p.item())));
            }
        }
        if (l.isEmpty()) {
            return T.r("hstren.menu.faltaNada");
        }
        return T.lista(l);
    }

    static String textoViene() {
        Juego j = Partida.P.activo;
        if (j == null) {
            return T.r("hstren.menu.noSalido");
        }
        if (j.tramo >= Tramos.TUNELES) {
            return T.r("hstren.menu.ultima");
        }
        int s = j.tramo + 1;
        Tramos.Tramo sig = Tramos.TRAMOS[s];
        Asaltos.Bioma b = Asaltos.BIOMAS.get(sig.mundo());
        StringBuilder sb = new StringBuilder(b != null && Asaltos.conMinijefe(s)
                ? T.r("hstren.menu.vieneJefe", "tramo", Tramos.nombreT(s), "jefe", b.nombreJefe())
                : T.r("hstren.menu.vieneTramo", "tramo", Tramos.nombreT(s)));
        String mesa = Mesas.nueva(s);
        if (mesa != null) {
            sb.append(" | ").append(T.r("hstren.menu.vieneMesa", "donde", Fases.actual().dondeMesas, "mesa", mesa));
        }
        String mejoras = Cubi.mejorasDe(s);
        if (mejoras != null && !mejoras.isBlank()) {
            sb.append(" | ").append(T.r("hstren.menu.vieneMejoras", "mejoras", mejoras));
        }
        return sb.toString();
    }

    static void arrastrarTick(Store<EntityStore> st, World w, Vector3d pies, float dt) {
        if (POR_JUGADOR.isEmpty() || pies == null) {
            return;
        }
        for (Menu m : POR_JUGADOR.values()) {
            if (m.w != w) {
                continue;
            }
            colocar(st, m, pies, Math.min(1f, dt * 6f));
        }
    }

    private static void colocar(Store<EntityStore> st, Menu m, Vector3d pies, float k) {
        Vector3d ojo = posJugador(st, m.pr);
        for (int i = 0; i < m.botones.size(); i++) {
            Boton b = m.botones.get(i);
            if (b.e == null || !b.e.viva()) {
                continue;
            }
            Vector3d p = m.pos(pies, i);
            if (ojo != null) {
                b.yaw = Cubi.acercar(b.yaw, (float) Math.atan2(-(ojo.x - p.x), -(ojo.z - p.z)), k);
            }
            Entidades.colocar(st, b.e, p, b.yaw);
        }
    }

    static void paso(World w, Store<EntityStore> st, Vector3d pies, boolean fijo) {
        if (POR_JUGADOR.isEmpty() || pies == null) {
            return;
        }
        if (fijo) {
            for (Menu m : POR_JUGADOR.values()) {
                if (m.w == w) {
                    colocar(st, m, pies, 1f);
                }
            }
        }
        long ahora = System.currentTimeMillis();
        Long antes = MIRADO.get(w);
        if (antes != null && ahora - antes < MIRAR_MS) {
            return;
        }
        MIRADO.put(w, ahora);
        for (Menu m : new ArrayList<>(POR_JUGADOR.values())) {
            if (m.w != w) {
                continue;
            }
            Ref<EntityStore> ref = m.pr.getReference();
            Vector3d yo = posJugador(st, m.pr);
            if (ref == null || !ref.isValid() || ref.getStore() != st || yo == null || ahora > m.hasta
                    || yo.distanceSquared(pies) > LEJOS * LEJOS) {
                cerrar(m);
                continue;
            }
            int mirado = mirado(st, m, ref, yo, pies);
            for (int i = 0; i < m.botones.size(); i++) {
                Boton b = m.botones.get(i);
                boolean r = i == mirado;
                if (r != b.resaltado) {
                    b.resaltado = r;
                    Entidades.efecto(st, b.e, Rotulos.RESALTADO, r);
                }
            }
        }
    }

    private static int mirado(Store<EntityStore> st, Menu m, Ref<EntityStore> ref, Vector3d yo, Vector3d pies) {
        HeadRotation hr = st.getComponent(ref, HeadRotation.getComponentType());
        if (hr == null) {
            return -1;
        }
        ModelComponent mc = st.getComponent(ref, ModelComponent.getComponentType());
        double alto = mc == null || mc.getModel() == null ? 1.6 : mc.getModel().getEyeHeight();
        Vector3d ojo = new Vector3d(yo).add(0, alto, 0);
        double pitch = hr.getRotation().x, yaw = hr.getRotation().y, cp = Math.cos(pitch);
        Vector3d dir = new Vector3d(-cp * Math.sin(yaw), Math.sin(pitch), -cp * Math.cos(yaw));
        double yc = (Texto.Y_PLACA + Texto.altoT(1) * Texto.P / 2.0) / Texto.UPB * ESC;
        double hw = Texto.ANCHO_T * Texto.P / Texto.UPB / 2.0 * ESC * 1.05;
        double hh = Texto.altoT(1) * Texto.P / Texto.UPB / 2.0 * ESC + 0.04;
        int mejor = -1;
        double mejorT = 9.0;
        for (int i = 0; i < m.botones.size(); i++) {
            Vector3d c = m.pos(pies, i).add(0, yc, 0);
            Vector3d n = new Vector3d(ojo.x - c.x, 0, ojo.z - c.z);
            if (n.lengthSquared() < 1e-6) {
                continue;
            }
            n.normalize();
            double den = dir.dot(n);
            if (den > -1e-3) {
                continue;
            }
            double t = new Vector3d(c).sub(ojo).dot(n) / den;
            if (t <= 0 || t >= mejorT) {
                continue;
            }
            Vector3d local = new Vector3d(dir).mul(t).add(ojo).sub(c);
            double lx = local.x * n.z - local.z * n.x;
            if (Math.abs(lx) <= hw && Math.abs(local.y) <= hh) {
                mejorT = t;
                mejor = i;
            }
        }
        return mejor;
    }

    private static Vector3d posJugador(Store<EntityStore> st, PlayerRef pr) {
        Ref<EntityStore> ref = pr == null ? null : pr.getReference();
        if (ref == null || !ref.isValid() || ref.getStore() != st) {
            return null;
        }
        TransformComponent t = st.getComponent(ref, TransformComponent.getComponentType());
        return t == null ? null : new Vector3d(t.getPosition());
    }
}
