package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Tutorial {
    static final long PRIMEROS_MAX_MS = 180_000;
    static final long ATASCO_MS = 75_000, ATASCO_PRIMEROS_MS = 45_000, ATASCO_TOPE_MS = 240_000;
    static final long ESTABLE_MS = 2_500;
    static final long ENTRE_FRASES_MS = 20_000;
    static final long CALLADO_ATASCO_MS = 90_000;

    private static int partida = -1;
    private static boolean primeros;
    private static long primerosDesde;
    private static boolean callado;
    private static boolean saludado;

    private static String objetivo;
    private static String objetivoTexto;
    private static String[] pistas = new String[0];
    private static char punto = 'P';
    private static String gestoObj = "Inclinar";
    private static long objetivoDesde;
    private static int tramoAnuncios = -1;
    private static final Set<String> anunciados = new HashSet<>();
    private static long ultimoAvance;
    private static long proximaPista;
    private static int pistaN;
    private static String ultimaDicha;
    private static long ultimaFraseMs;
    private static long proximoCalculo;
    private static boolean tapiaDicha;
    private static int tapiaTramo = -1;

    private static String candidato;
    private static long candidatoDesde;

    static final String[] PASOS_TUT = {"pesca", "caldera"};
    static final int N_TUT = PASOS_TUT.length;
    static final int P_PESCA = 0, P_CALDERA = 1, P_MESA = 2, P_TURBO = 3, P_SALTO = 4;
    static final long RECUERDA_TITULO_MS = 30_000, PISTA_MS = 60_000;
    static final long DIR_TRAS_MS = 4_000, DIR_ENTRE_MS = 8_000;
    static final double DIR_FUERA = 55, DIR_DETRAS = 130;
    private static boolean tut, introHecha;
    private static final boolean[] hechoTut = new boolean[N_TUT];
    private static int pasoTut = -1;
    private static double turboBase = -1;
    private static long pasoTutDesde, proxTitulo, proxPista;
    private static int pistaTut;
    private static boolean tituloPend, camaraHecha;
    private static Vector3d mesaRel;
    private static volatile String[] hudTut;
    private static final Map<java.util.UUID, Long> DIR_AVISO = new HashMap<>();

    private Tutorial() {
    }

    static boolean enTutorial() {
        return partida == Partida.P.numero && tut;
    }

    static String[] hud() {
        return enTutorial() ? hudTut : null;
    }

    private static void empezarTut(Juego j) {
        tut = true;
        introHecha = false;
        java.util.Arrays.fill(hechoTut, false);
        pasoTut = -1;
        pistaTut = 0;
        tituloPend = false;
        camaraHecha = false;
        mesaRel = null;
        hudTut = null;
        DIR_AVISO.clear();
        turboBase = j == null ? -1 : j.tren.mando.turboHasta;
        Faro.apagar();
    }

    private static void intro(Juego j) {
        if (j == null || j.mundo == null) {
            return;
        }
        j.titularCine(j.faenas.saliendo() ? T.r("hstren.faena.salida") : T.r("hstren.tut2.intro"),
                j.faenas.saliendo() ? T.r("hstren.faena.salida.sub") : T.r("hstren.tut2.intro.sub", "total", N_TUT));
        Cubi c = Cubi.de(j.mundo);
        c.ir('P');
        decir(j.mundo, T.r("hstren.tut2.cubi.intro", "total", N_TUT), "Aparecer");
        saludado = true;
    }

    private static void marcar(int i) {
        if (i >= 0 && i < N_TUT && !hechoTut[i]) {
            hechoTut[i] = true;
            proximoCalculo = 0;
        }
    }

    private static void detectarRapido(Juego j) {
        try {
            if (P_SALTO < N_TUT && !hechoTut[P_SALTO] && j.estado == Juego.Estado.MARCHA && j.tren.salto.enAire()) {
                marcar(P_SALTO);
            }
        } catch (Throwable ignorado) {
        }
    }

    private static boolean algunoEnToma(World w) {
        for (PlayerRef pr : w.getPlayerRefs()) {
            if (Planos.enToma(pr.getUuid())) {
                return true;
            }
        }
        return false;
    }

    private static boolean tutorial(Juego j, Store<EntityStore> st, Cubi c, long ahora) {
        World w = j.mundo;
        if (turboBase < 0) {
            turboBase = j.tren.mando.turboHasta;
        }
        if (!Enlace.guiaHechosCsv.isEmpty()) {
            marcar(P_MESA);
        }
        if (j.tren.mando.turboHasta > turboBase + 0.01) {
            marcar(P_TURBO);
        }
        for (int v : Partida.P.entregado.values()) {
            if (v > 0) {
                marcar(P_CALDERA);
                break;
            }
        }
        String[] gm = Enlace.guiaAhora(w);
        if (gm != null && "gancho".equals(gm[0]) && j.ultimaPos != null) {
            Vector3d d = Enlace.guiaDonde(w);
            if (d != null) {
                mesaRel = new Vector3d(d).sub(j.ultimaPos);
            }
        }
        int paso = -1, hechos = 0;
        for (int i = 0; i < N_TUT; i++) {
            if (hechoTut[i]) {
                hechos++;
            } else if (paso < 0 && (i != P_TURBO || Fases.actual().n >= 2)) {
                paso = i;
            }
        }
        if (hechos >= N_TUT) {
            tut = false;
            hudTut = null;
            Faro.apagar();
            feedback(w, 6);
            j.titularCine(T.r("hstren.tut.fin"), T.r("hstren.tut.fin.sub"));
            c.ir('P');
            decir(w, T.r("hstren.tut.cubi.fin"), "GiroEntero");
            return true;
        }
        if (paso < 0) {
            hudTut = null;
            if (!j.faenas.faro()) {
                Faro.apuntar(j, null, false);
            }
            Faro.segundo(j, st);
            return false;
        }
        String id = PASOS_TUT[paso];
        String instr = T.r("hstren.tut2." + id), lineaHud = T.r("hstren.tut2." + id + ".hud");
        hudTut = new String[]{T.r("hstren.tut2.hud", "n", paso + 1, "total", N_TUT), lineaHud};
        if (j.velocidadForzada == 0 && !Cinematica.activa) {
            Faro.apuntar(j, null, false);
            Faro.segundo(j, st);
            return false;
        }
        boolean libre = j.estado == Juego.Estado.MARCHA && !Cinematica.activa && Boolean.TRUE.equals(Enlace.guiaLibre(w));
        if (!libre) {
            if (!j.faenas.faro()) {
                Faro.apuntar(j, null, false);
            }
            Faro.segundo(j, st);
            return j.estado == Juego.Estado.MARCHA;
        }
        Fases.Fase f = Fases.actual();
        Vector3d o = null;
        boolean enTren = true;
        switch (paso) {
            case P_PESCA -> {
                Vector3d m = Enlace.guiaMontonMundo == w ? Enlace.guiaMontonPos : null;
                o = m == null ? null : new Vector3d(m);
                enTren = false;
            }
            case P_CALDERA -> {
                Vector3d p = j.ultimaPos, cr = j.calderaRel;
                o = p == null ? null : cr != null ? new Vector3d(p).add(cr) : new Vector3d(p).add(f.caldera + 0.5, 1.0, 0);
            }
            case P_MESA -> {
                Vector3d p = j.ultimaPos;
                o = mesaRel != null && p != null ? new Vector3d(p).add(mesaRel) : Enlace.guiaDonde(w);
            }
            case P_TURBO -> {
                Vector3d p = j.ultimaPos;
                o = p == null ? null : new Vector3d(p).add(f.n == 2 ? 14.5 : 16.5, 0.6, 3.0);
            }
            default -> {
            }
        }
        if (j.faenas.faro()) {
            o = null;
        } else {
            Faro.apuntar(j, o, enTren);
        }
        Faro.segundo(j, st);
        if (paso != pasoTut) {
            boolean completado = pasoTut >= 0 && hechoTut[pasoTut];
            pasoTut = paso;
            pasoTutDesde = ahora;
            pistaTut = 0;
            proxPista = ahora + PISTA_MS;
            tituloPend = true;
            irTut(c, j, o, enTren);
            if (completado) {
                feedback(w, hechos);
            }
            if (!introHecha) {
                introHecha = true;
                if (!saludado) {
                    intro(j);
                }
                c.encolar(instr, "Inclinar", 0);
            } else {
                decir(w, (completado ? T.r("hstren.tut2.bien") + " " : "") + instr, "Inclinar");
            }
            tituloPend = !mostrarTitulo(j, completado, paso, instr);
        } else {
            if (tituloPend) {
                tituloPend = !mostrarTitulo(j, false, paso, instr);
            }
            if (ahora >= proxTitulo) {
                proxTitulo = ahora + RECUERDA_TITULO_MS;
                for (PlayerRef pr : w.getPlayerRefs()) {
                    Juego.titulo(pr, T.r("hstren.tut2.titulo", "n", paso + 1, "total", N_TUT), instr, false);
                }
            }
            if (ahora >= proxPista && !urgenteEnCurso(c)) {
                proxPista = ahora + PISTA_MS;
                pistaTut++;
                String pista = paso == P_CALDERA
                        ? T.r("hstren.tut2.caldera.pista", "falta", Partida.P.faltaTexto())
                        : T.r("hstren.tut2." + id + ".pista");
                irTut(c, j, o, enTren);
                decir(w, pista, "Pensar");
                proxTitulo = ahora + RECUERDA_TITULO_MS;
                for (PlayerRef pr : w.getPlayerRefs()) {
                    Juego.titulo(pr, T.r("hstren.tut2.titulo", "n", paso + 1, "total", N_TUT), pista, false);
                }
            } else if (enTren && o != null) {
                irTut(c, j, o, true);
            }
        }
        if (!camaraHecha && paso == P_PESCA && o != null && !tituloPend && ahora - pasoTutDesde > 1000) {
            camaraHecha = Planos.guia(j, st, o, false) || ahora - pasoTutDesde > 20_000;
        }
        if (o != null && ahora - pasoTutDesde > DIR_TRAS_MS && ahora < proxTitulo - 2_000) {
            direccion(w, st, o, lineaHud, ahora);
        }
        objetivo = "tut:" + id;
        objetivoTexto = instr;
        gestoObj = "Inclinar";
        return true;
    }

    private static boolean mostrarTitulo(Juego j, boolean completado, int paso, String instr) {
        if (algunoEnToma(j.mundo)) {
            return false;
        }
        String t = T.r(completado ? "hstren.tut2.hecho" : "hstren.tut2.titulo", "n", paso + 1, "total", N_TUT);
        j.titularCine(t, instr);
        proxTitulo = System.currentTimeMillis() + RECUERDA_TITULO_MS;
        return true;
    }

    private static void direccion(World w, Store<EntityStore> st, Vector3d o, String lineaHud, long ahora) {
        for (PlayerRef pr : w.getPlayerRefs()) {
            try {
                Long ult = DIR_AVISO.get(pr.getUuid());
                if (ult != null && ahora - ult < DIR_ENTRE_MS) {
                    continue;
                }
                Ref<EntityStore> ref = pr.getReference();
                if (ref == null || !ref.isValid() || Planos.enToma(pr.getUuid())) {
                    continue;
                }
                TransformComponent tc = st.getComponent(ref, TransformComponent.getComponentType());
                HeadRotation hr = st.getComponent(ref, HeadRotation.getComponentType());
                if (tc == null || hr == null) {
                    continue;
                }
                Vector3d q = tc.getPosition();
                double dx = o.x - q.x, dz = o.z - q.z;
                if (dx * dx + dz * dz < 9) {
                    continue;
                }
                double yaw = hr.getRotation().y, fx = -Math.sin(yaw), fz = -Math.cos(yaw);
                double ang = Math.toDegrees(Math.atan2(fx * dz - fz * dx, fx * dx + fz * dz));
                if (Math.abs(ang) < DIR_FUERA) {
                    continue;
                }
                String k = Math.abs(ang) > DIR_DETRAS ? "hstren.tut2.dir.atras" : ang > 0 ? "hstren.tut2.dir.der" : "hstren.tut2.dir.izq";
                DIR_AVISO.put(pr.getUuid(), ahora);
                Juego.titulo(pr, T.r(k), lineaHud, false);
            } catch (Throwable uno) {
            }
        }
    }

    private static void irTut(Cubi c, Juego j, Vector3d o, boolean enTren) {
        Vector3d p = j.ultimaPos;
        if (o != null && enTren && p != null) {
            c.ir(new double[]{o.x - p.x - 1.6, o.y - p.y - 0.6, o.z - p.z});
        } else {
            c.ir('P');
        }
    }

    static boolean activo() {
        return partida == Partida.P.numero && primeros;
    }

    static long desdeUltimaFrase() {
        return System.currentTimeMillis() - ultimaFraseMs;
    }

    static void empezar(Juego j) {
        if (partida == Partida.P.numero) {
            return;
        }
        reiniciar();
        primeros = true;
        primerosDesde = System.currentTimeMillis();
        empezarTut(j);
        intro(j);
    }

    static void empezarCallado(Juego j) {
        if (partida == Partida.P.numero) {
            return;
        }
        reiniciar();
        primeros = true;
        primerosDesde = System.currentTimeMillis();
        empezarTut(j);
        introHecha = true;
        saludado = true;
        camaraHecha = true;
    }

    private static void reiniciar() {
        partida = Partida.P.numero;
        callado = false;
        saludado = false;
        objetivo = null;
        candidato = null;
        anunciados.clear();
        tramoAnuncios = -1;
        tapiaTramo = -1;
        ultimaDicha = null;
        ultimoAvance = System.currentTimeMillis();
    }

    private static void saludar(World w) {
        saludado = true;
        Cubi c = Cubi.de(w);
        c.ir('P');
        decir(w, T.r("hstren.guia.hola"), "Aparecer");
    }

    private static final long SOCORRO_MS = 60_000, SOCORRO_CADA_MS = 7_000;
    private static long socorroEn;
    private static int socorroTramo = -1, socorroPartida = -1;

    private static void socorro(Juego j, long ahora) {
        Partida pa = Partida.P;
        if (j.abierto || j.estado != Juego.Estado.MARCHA || Cinematica.activa || j.ultimaPos == null
                || (pa.ultimo() && Aros.encargoNave())) {
            return;
        }
        if (socorroTramo != j.tramo || socorroPartida != pa.numero) {
            if (!Tramos.enRepeticion(Juego.frente(j.ultimaPos))) {
                return;
            }
            socorroTramo = j.tramo;
            socorroPartida = pa.numero;
            socorroEn = ahora + SOCORRO_MS;
        }
        if (ahora < socorroEn) {
            return;
        }
        socorroEn = ahora + SOCORRO_CADA_MS;
        for (Tramos.Pedido ped : pa.encargo()) {
            int hay = pa.entregado.getOrDefault(ped.item(), 0);
            if (hay >= ped.cantidad()) {
                continue;
            }
            pa.entregado.put(ped.item(), hay + 1);
            boolean todo = pa.encargoCompleto();
            j.llamarada(1, todo);
            Aros.a2(j, Aros.S_MONEDA, 0.9f, 1f);
            Registro.R.info("[OffTheRails] socorro: la caldera recibe 1 de " + ped.item() + " (tramo " + (j.tramo + 1) + ")");
            if (todo) {
                Enlace.encargosHechos++;
                Aros.a2(j, Aros.S_COMBO, 1f, 1f);
                j.encargoCumplido();
            } else {
                if (hay + 1 >= ped.cantidad()) {
                    Enlace.lineasHechas++;
                }
                j.titularTodosPeq(T.r("hstren.titulo.caldera"), pa.progresoTexto());
            }
            return;
        }
    }

    static void paso(Juego j) {
        long ahora = System.currentTimeMillis();
        if (j == null || j.mundo == null) {
            return;
        }
        socorro(j, ahora);
        if (tut) {
            Faro.tick(j, j.mundo.getEntityStore().getStore());
            detectarRapido(j);
        }
        if (ahora < proximoCalculo || j.apertura.activa()) {
            return;
        }
        proximoCalculo = ahora + 1000;
        if (partida != Partida.P.numero) {
            reiniciar();
            primeros = false;
            tut = false;
            hudTut = null;
            Faro.apagar();
        }
        if (primeros && ahora - primerosDesde > PRIMEROS_MAX_MS) {
            primeros = false;
        }
        if (tramoAnuncios != j.tramo) {
            tramoAnuncios = j.tramo;
            anunciados.clear();
        }
        Store<EntityStore> st = j.mundo.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        Cubi c = Cubi.de(j.mundo);
        if (tut && j.estado != Juego.Estado.ESPERA) {
            try {
                if (tutorial(j, st, c, ahora)) {
                    return;
                }
            } catch (Throwable fallo) {
                Entidades.aviso1("tutorial", "Tutorial por pasos: " + fallo);
            }
        }
        if (!j.abierto && j.vueltas > 0 && tapiaTramo != j.tramo && j.estado == Juego.Estado.MARCHA && !Cinematica.activa) {
            tapiaTramo = j.tramo;
            String falta = Partida.P.faltaTexto();
            if (!falta.isEmpty() && !urgenteEnCurso(c)) {
                c.ir('P');
                decir(j.mundo, T.r("hstren.guia.vuelta", "falta", falta), "Pensar");
                c.animo('H', 4.0);
                ultimoAvance = ahora;
                proximaPista = ahora + ATASCO_MS;
                return;
            }
        }
        String[] o = calcular(j, st);
        String clave = o == null ? null : o[0];
        if (clave == null) {
            if (objetivo != null && punto == 'X') {
                c.ir('P');
            }
            objetivo = null;
            candidato = null;
            return;
        }
        if (!clave.equals(objetivo)) {
            if (!clave.equals(candidato)) {
                candidato = clave;
                candidatoDesde = ahora;
                return;
            }
            if (ahora - candidatoDesde < ESTABLE_MS && !"apagada".equals(clave)) {
                return;
            }
            boolean avanzo = objetivo != null;
            objetivo = clave;
            objetivoTexto = o[1];
            pistas = new String[]{o[2], o[3]};
            punto = o[4].charAt(0);
            gestoObj = o[5];
            objetivoDesde = ahora;
            pistaN = 0;
            proximaPista = ahora + (primeros ? ATASCO_PRIMEROS_MS : ATASCO_MS);
            if (avanzo) {
                feedback(j.mundo, anunciados.size());
            }
            irA(c, j);
        } else {
            if (punto == 'X') {
                irA(c, j);
            }
            objetivoTexto = o[1];
            pistas = new String[]{o[2], o[3]};
        }
        if (callado && ahora - ultimoAvance < CALLADO_ATASCO_MS) {
            return;
        }
        if (urgenteEnCurso(c) || ahora - ultimaFraseMs < ENTRE_FRASES_MS) {
            return;
        }
        if (!anunciados.contains(objetivo)) {
            boolean callar = !primeros && !anunciados.isEmpty() && !"apagada".equals(objetivo) && !objetivo.startsWith("mejora:");
            anunciados.add(objetivo);
            if (callar) {
                return;
            }
            decir(j.mundo, objetivoTexto, gestoObj);
            proximaPista = Math.max(proximaPista, ahora + (primeros ? ATASCO_PRIMEROS_MS : ATASCO_MS));
            return;
        }
        long sinAvanzar = ahora - Math.max(ultimoAvance, objetivoDesde);
        long umbral = primeros ? ATASCO_PRIMEROS_MS : ATASCO_MS;
        if (sinAvanzar >= umbral && ahora >= proximaPista) {
            String p = pistas[pistaN % pistas.length];
            if (p == null || p.equals(ultimaDicha)) {
                p = pistas[(pistaN + 1) % pistas.length];
            }
            pistaN++;
            if (p != null && !p.equals(ultimaDicha)) {
                irA(c, j);
                decir(j.mundo, p, "Pensar");
            }
            proximaPista = ahora + Math.min(ATASCO_TOPE_MS, umbral + pistaN * 20_000L);
        }
    }

    private static void irA(Cubi c, Juego j) {
        double[] g = punto == 'X' ? Enlace.guiaPunto(j) : null;
        if (g != null) {
            c.ir(g);
        } else {
            c.ir(punto == 'X' ? 'M' : punto);
        }
    }

    private static boolean urgenteEnCurso(Cubi c) {
        return c.ocupado() && c.nivel < 2;
    }

    private static void decir(World w, String txt, String gesto) {
        Cubi.de(w).decir(txt, gesto, 0);
        ultimaDicha = txt;
        ultimaFraseMs = System.currentTimeMillis();
    }

    private static String[] calcular(Juego j, Store<EntityStore> st) {
        if (Cinematica.activa || j.estado == Juego.Estado.JEFE || j.estado == Juego.Estado.FINAL || j.estado == Juego.Estado.TUNEL) {
            return null;
        }
        Partida pa = Partida.P;
        Fases.Fase f = Fases.actual();
        if (j.estado == Juego.Estado.ESPERA) {
            return null;
        }
        if (j.velocidadForzada == 0) {
            return new String[]{"apagada", T.r("hstren.guia.apagada", "caldera", f.dondeCaldera),
                    T.r("hstren.guia.apagada.r1", "caldera", f.dondeCaldera), T.r("hstren.guia.apagada.r2", "caldera", f.dondeCaldera), "P", "Ups"};
        }
        String[] gm = Enlace.guiaAhora(j.mundo);
        if (gm != null) {
            return new String[]{"mejora:" + gm[0], gm[1], gm[2], gm[3], "X", "Inclinar"};
        }
        if (j.abierto || (pa.ultimo() && Aros.encargoNave())) {
            return null;
        }
        Map<String, Integer> falta = new HashMap<>();
        Tramos.Pedido[] encargo = pa.encargo();
        for (Tramos.Pedido p : encargo) {
            int r = p.cantidad() - pa.entregado.getOrDefault(p.item(), 0);
            if (r > 0) {
                falta.put(p.item(), r);
            }
        }
        if (falta.isEmpty()) {
            return null;
        }
        String faltaTxt = pa.faltaTexto();
        Map<String, Integer> aLlevar = new HashMap<>(falta);
        aLlevar.keySet().removeIf(Vitrina::esMejora);
        String llevado = aLlevar.isEmpty() ? null : llevado(j.mundo, st, aLlevar);
        if (llevado != null) {
            String it = Tramos.item(llevado);
            return new String[]{"lleva:" + llevado, T.r("hstren.guia.lleva", "item", it, "caldera", f.dondeCaldera),
                    T.r("hstren.guia.lleva.r1", "caldera", f.dondeCaldera), T.r("hstren.guia.lleva.r2", "item", it, "caldera", f.dondeCaldera), "P", "Inclinar"};
        }
        Tramos.Tramo t = Tramos.TRAMOS[Math.max(0, Math.min(Tramos.TRAMOS.length - 1, j.tramo))];
        for (Tramos.Pedido p : encargo) {
            Integer r = falta.get(p.item());
            if (r != null && pescable(t, p.item())) {
                String it = Tramos.item(p.item());
                return new String[]{"pesca:" + p.item(), T.r("hstren.guia.pesca", "n", r, "item", it),
                        T.r("hstren.guia.pesca.r1"), T.r("hstren.guia.pesca.r2", "n", r, "item", it, "falta", faltaTxt), "P", "Pensar"};
            }
        }
        for (Tramos.Pedido p : encargo) {
            if (falta.containsKey(p.item())) {
                String it = Tramos.item(p.item());
                return new String[]{"fabrica:" + p.item(), T.r("hstren.guia.fabrica", "item", it, "mesas", f.dondeMesas),
                        T.r("hstren.guia.fabrica.r1", "item", it), T.r("hstren.guia.fabrica.r2", "item", it), "M", "Inclinar"};
            }
        }
        return null;
    }

    private static boolean pescable(Tramos.Tramo t, String item) {
        for (Tramos.Botin b : t.botin()) {
            if (b.item().equals(item)) {
                return true;
            }
        }
        return false;
    }

    private static String llevado(World w, Store<EntityStore> st, Map<String, Integer> falta) {
        for (PlayerRef pr : w.getPlayerRefs()) {
            try {
                Ref<EntityStore> ref = pr.getReference();
                if (ref == null || !ref.isValid()) {
                    continue;
                }
                CombinedItemContainer inv = InventoryComponent.getCombined(st, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
                if (inv == null) {
                    continue;
                }
                for (short s = 0; s < inv.getCapacity(); s++) {
                    ItemStack it = inv.getItemStack(s);
                    if (!ItemStack.isEmpty(it) && falta.containsKey(it.getItemId())) {
                        return it.getItemId();
                    }
                }
            } catch (Throwable uno) {
            }
        }
        return null;
    }

    static void alEvento(World w, String clave) {
        if (clave == null) {
            return;
        }
        if ("mesa_gancho".equals(clave) || clave.startsWith("mejora:")) {
            marcar(P_MESA);
        }
        switch (clave) {
            case "monton", "botin", "cajas", "craft", "palo", "entrega", "grua", "arpon" -> {
                ultimoAvance = System.currentTimeMillis();
                if (!"craft".equals(clave) && !"palo".equals(clave)) {
                    marcar(P_PESCA);
                }
                if ("entrega".equals(clave)) {
                    marcar(P_CALDERA);
                }
                if ("craft".equals(clave)) {
                    marcar(P_MESA);
                }
                if ("entrega".equals(clave)) {
                    primeros = false;
                }
            }
            default -> {
            }
        }
    }

    private static void feedback(World w, int n) {
        try {
            Vector3d pies = Cubi.de(w).pies();
            if (pies != null) {
                Efectos.fx(w, Efectos.P_BOTIN, new Vector3d(pies).add(0, 1.4, 0), 0.5f);
            }
            int idx = Cubi.sonido(Efectos.CLACK);
            if (idx < 0) {
                return;
            }
            float tono = (float) (1.0 + 0.02 * Math.min(n, 6) + ThreadLocalRandom.current().nextDouble(-0.04, 0.04));
            for (PlayerRef pr : w.getPlayerRefs()) {
                try {
                    if (MenuCubi.vozPara(pr.getUuid(), 0)) {
                        SoundUtil.playSoundEvent2dToPlayer(pr, idx, SoundCategory.SFX, 0.7f, tono);
                    }
                } catch (Throwable uno) {
                }
            }
        } catch (Throwable sinFeedback) {
        }
    }

    static String objetivoAhora() {
        return objetivo == null ? null : objetivoTexto;
    }

    static void saltarPaso(World w) {
        if (w != null && objetivoTexto != null && objetivo != null) {
            decir(w, objetivoTexto, gestoObj);
        }
    }

    static void repetir(World w) {
        reiniciar();
        primeros = true;
        primerosDesde = System.currentTimeMillis();
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        empezarTut(j);
        Enlace.guiaOrdenPedida = 1;
        if (j != null) {
            intro(j);
        } else if (w != null) {
            saludar(w);
        }
    }

    static void saltarTodo(World w) {
        if (!activo() && !enTutorial()) {
            return;
        }
        if (tut) {
            tut = false;
            hudTut = null;
            Faro.apagar();
            Enlace.guiaOrdenPedida = 2;
        }
        primeros = false;
        callado = true;
        if (w != null) {
            decir(w, T.r("hstren.tutorial.callo"), "Saltito");
        }
    }
}
