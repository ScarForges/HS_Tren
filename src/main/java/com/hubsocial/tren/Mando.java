package com.hubsocial.tren;

final class Mando {
    static final double ACEL = 2.2, FRENO = 3.2;
    static final double TURBO_MULT = 1.7, TURBO_DURA = 6, TURBO_ESPERA = 8, TURBO_TOPE = 21;
    static final double SALTO_TURBO = 1.3;
    static final double FRENO_SUAVE = 1.4, BAJADA_DURA = 8;

    double dura = TURBO_DURA;

    void recargar(double s) {
        if (!turbo() && !listo()) {
            turboListo -= s;
        }
    }

    double reloj;
    double turboHasta = -1, turboListo;
    boolean palancaAvisada, turboExplicado;
    boolean espacioAvisado;
    boolean naveAvisada;
    boolean bajandoTurbo;

    boolean turbo() {
        return reloj < turboHasta;
    }

    boolean listo() {
        return reloj >= turboListo;
    }

    int faltan() {
        return (int) Math.ceil(Math.max(0, turbo() ? turboHasta - reloj : turboListo - reloj));
    }

    double carga() {
        if (turbo()) {
            return Math.min(1, (turboHasta - reloj) / dura);
        }
        if (listo()) {
            return 1;
        }
        double tramo = turboListo - Math.max(0, turboHasta);
        return tramo <= 0 ? 1 : Math.max(0, Math.min(1, (reloj - Math.max(0, turboHasta)) / tramo));
    }

    void disparar() {
        turboHasta = reloj + dura;
        turboListo = turboHasta + TURBO_ESPERA;
        usos++;
        listoAvisado = false;
        recordarSig = 0;
    }

    int usos;
    boolean listoAvisado;
    private double fxSig, recordarSig;
    static final String P_PALANCA = "Block_Treasure_Sparks";
    static final String SON_LISTO = "HS_Tren_SFX_Turbo_Listo";
    static final String ROTULO = "turbo:palanca";
    static final double FX_CADA = 0.75, RECORDAR_CADA = 22, LEJOS = 9;

    static double[] palanca() {
        int n = Fases.actual().n;
        return n < 2 ? null : new double[]{n == 2 ? 14 : 16, 3};
    }

    static boolean turboListo(com.hypixel.hytale.server.core.universe.world.World w) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        return j != null && palanca() != null && j.tren.mando.listo() && !j.tren.mando.turbo();
    }

    static int turboUsado(com.hypixel.hytale.server.core.universe.world.World w) {
        Juego j = w == null ? null : Juego.PARTIDAS.get(w);
        return j == null ? 0 : j.tren.mando.usos;
    }

    static void cadaCuarto(Juego j, boolean enMarcha) {
        Mando m = j.tren.mando;
        double[] pl = palanca();
        boolean listo = enMarcha && !Nave.enEspacio && pl != null && j.velocidadForzada != 0 && m.listo() && !m.turbo();
        if (!listo) {
            Rotulos.registrar(ROTULO, null, 0, 0, 0);
            return;
        }
        Rotulos.registrar(ROTULO, T.r("hstren.turbo.rotulo"), (int) Diseno.PIVOTE_X + (int) pl[0], Diseno.ZC + (int) pl[1], 1.45);
        org.joml.Vector3d p = j.ultimaPos;
        if (p == null) {
            return;
        }
        org.joml.Vector3d dondePalanca = new org.joml.Vector3d(p.x + pl[0] + 0.5, p.y + 0.9, p.z + pl[1]);
        if (m.reloj >= m.fxSig) {
            m.fxSig = m.reloj + FX_CADA;
            Efectos.fx(j.mundo, P_PALANCA, dondePalanca, 1.3f);
        }
        if (!m.listoAvisado) {
            m.listoAvisado = true;
            m.recordarSig = m.reloj + RECORDAR_CADA;
            Efectos.turboListo(j.tren, j.mundo);
            if (!Nave.enEspacio) {
                Efectos.sonido2d(j.mundo, SON_LISTO);
                j.titularTodosPeq(T.r("hstren.turbo.listo"), T.r("hstren.turbo.listo.sub"));
            }
            return;
        }
        if (m.reloj < m.recordarSig) {
            return;
        }
        m.recordarSig = m.reloj + RECORDAR_CADA;
        com.hypixel.hytale.component.Store<com.hypixel.hytale.server.core.universe.world.storage.EntityStore> st =
                j.mundo.getEntityStore().getStore();
        if (st.isProcessing()) {
            return;
        }
        for (com.hypixel.hytale.server.core.universe.PlayerRef pr : j.mundo.getPlayerRefs()) {
            var r = pr.getReference();
            var t = r == null || !r.isValid() ? null
                    : st.getComponent(r, com.hypixel.hytale.server.core.modules.entity.component.TransformComponent.getComponentType());
            if (t != null && t.getPosition().distance(dondePalanca) > LEJOS) {
                Juego.titulo(pr, T.r("hstren.turbo.listo"), T.r("hstren.turbo.recordar"), false);
            }
        }
    }

    double conTurbo(double v) {
        return turbo() && v > 0.5 ? Math.max(v, Math.min(v * TURBO_MULT, TURBO_TOPE)) : v;
    }

    static double rampa(double v, double objetivo, double dt) {
        return rampa(v, objetivo, dt, FRENO);
    }

    static double rampa(double v, double objetivo, double dt, double freno) {
        return objetivo > v ? Math.min(objetivo, v + ACEL * dt) : Math.max(objetivo, v - freno * dt);
    }
}
