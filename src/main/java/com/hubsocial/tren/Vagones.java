package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.joml.Vector3d;

final class Vagones {
    private static final Registro LOG = Registro.R;
    static final boolean ACTIVO = !Boolean.getBoolean("hs.tren.sinVagones");
    static final int N = 5, PRINCIPAL = 1;
    static final int[] CORTE = {9, -9, -27, -45};
    static final double DESPEGA = 0.6, ATERRIZA = 0.05;
    static final boolean SIN_PITCH = Boolean.getBoolean("hs.tren.sinPitch");
    static final double PEND_MAX = 0.75;
    static final double MORRO_B = 2.2;
    static final double BAM_MAX = 0.13, BAM_APAGA = 2.6, BAM_W = 9.5;
    static final float SIGNO = Float.parseFloat(System.getProperty("hs.tren.signoPitch", "1"));
    static final double CABEZA_ADELANTA = 1.0;

    static boolean pitch() {
        return ACTIVO && Inclina.giran && !SIN_PITCH;
    }

    static double cabeceoPrincipal(Tren t) {
        return t == null || !pitch() ? 0 : SIGNO * Math.atan(t.vag.pend[PRINCIPAL]);
    }

    static double centro(Fases.Fase f, int s) {
        int[] r = rango(f, s);
        return r == null ? 0 : (r[0] + r[1] + 1) / 2.0;
    }

    static double saltoEn(Tren t, double px, double dx) {
        Fases.Fase f = Fases.actual();
        double off = dx - centro(f, lider(f));
        if (off < -0.25) {
            return Rampa.altoPivote(t.mundo, px + off);
        }
        double a = t.salto.alto;
        return a <= 0 || !t.salto.enAire() ? a : Math.max(0, a + Math.max(0, off) * t.vag.morro);
    }

    private static void morro(Tren t, double px) {
        Estado e = t.vag;
        double dx = px - e.mX, da = t.salto.alto - e.mA;
        e.mX = px;
        e.mA = t.salto.alto;
        if (!(dx >= 0 && dx < 6)) {
            e.morro = 0;
        } else if (dx > 1e-3) {
            double quiere = t.salto.enAire() ? tope(da / dx, PEND_MAX) : 0;
            e.morro += (quiere - e.morro) * (1 - Math.exp(-dx / MORRO_B));
        }
    }

    private static double sueloEn(double x) {
        try {
            return Rampa.alto(x);
        } catch (RuntimeException fallo) {
            return 0;
        }
    }

    static double[] cadena(Tren t, double px, int s) {
        int[] r = rango(Fases.actual(), s);
        if (r == null) {
            return null;
        }
        double a = r[0], b = r[1] + 1;
        double ja = saltoEn(t, px, a), jb = saltoEn(t, px, b), ra = sueloEn(px + a), rb = sueloEn(px + b);
        double p = ((jb + rb) - (ja + ra)) / (b - a);
        return new double[]{(ja + jb) / 2, (ra + rb) / 2, Math.max(-PEND_MAX, Math.min(PEND_MAX, p))};
    }

    private Vagones() {
    }

    static final class Estado {
        final double[] y = new double[N], z = new double[N];
        final double[] alto = new double[N], rampa = new double[N], sy = new double[N], sz = new double[N], vdz = new double[N];
        final double[] pend = new double[N], cx = new double[N];
        boolean girados;
        final boolean[] aire = new boolean[N];
        final double[] cae = new double[N];
        volatile int despegues, aterrizajes;
        final double[] golpe = new double[N];
        volatile boolean conSueltos;
        static final int H = 2048;
        final double[] ht = new double[H], hx = new double[H], hy = new double[H], hz = new double[H], ha = new double[H];
        int hN, hI;
        double reloj, onda, amp, ultX, ultY, ultZ;
        volatile boolean serpiente;
        double cad;
        final double[] ca = new double[N], cg = new double[N], cc = new double[N], kx = new double[N], ky = new double[N], kz = new double[N];
        final double[] ra = new double[N], rg = new double[N], rc = new double[N], sx = new double[N], pd = new double[N];
        final double[][] m = new double[N][9];
        final boolean[] gir = new boolean[N];
        volatile boolean algunGiro;
        double morro, mX = Double.NaN, mA;
        final double[] bam = new double[N], bamT = new double[N];
    }

    static volatile Tren ultimo;

    static int slotDe(int px) {
        if (!ACTIVO) {
            return PRINCIPAL;
        }
        for (int s = 0; s < CORTE.length; s++) {
            if (px >= CORTE[s]) {
                return s;
            }
        }
        return CORTE.length;
    }

    static int slotGrid(int gx) {
        return slotDe(gx - (int) Diseno.PIVOTE_X);
    }

    static int slotGrid(double gx) {
        return slotGrid((int) Math.floor(gx));
    }

    static int[] rango(Fases.Fase f, int s) {
        if (!ACTIVO) {
            return s == PRINCIPAL ? new int[]{f.x0, f.x1} : null;
        }
        int hi = s == 0 ? f.x1 : Math.min(f.x1, CORTE[s - 1] - 1);
        int lo = s >= CORTE.length ? f.x0 : Math.max(f.x0, CORTE[s]);
        return lo <= hi ? new int[]{lo, hi} : null;
    }

    static boolean hay(int fase, int s) {
        return rango(Fases.de(fase), s) != null;
    }

    static int lider(Fases.Fase f) {
        for (int s = 0; s < N; s++) {
            if (rango(f, s) != null) {
                return s;
            }
        }
        return PRINCIPAL;
    }

    static Ref<EntityStore> portadorLider(Tren t) {
        int s = lider(Fases.actual());
        Tren v = s == PRINCIPAL ? null : t.sueltos[s];
        return v != null && v.portador.isValid() ? v.portador : t.portador;
    }

    static double atras(Fases.Fase f, int s) {
        int[] r = rango(f, s);
        return r == null ? 0 : f.x1 - r[1];
    }

    static int[] juntas(Fases.Fase f) {
        int n = 0;
        int[] r = new int[CORTE.length];
        for (int s = 0; s < CORTE.length; s++) {
            if (rango(f, s) != null && rango(f, s + 1) != null) {
                r[n++] = CORTE[s];
            }
        }
        return java.util.Arrays.copyOf(r, n);
    }

    static double rampa(double px, int s) {
        Fases.Fase f = Fases.actual();
        int[] r = rango(f, s);
        if (r == null) {
            return Rampa.tren(px);
        }
        double m = 0;
        boolean alguno = false;
        for (int e : Diseno.forma().ejes()) {
            if (e >= r[0] && e <= r[1]) {
                alguno = true;
                m = Math.max(m, Rampa.alto(px + e + 0.5));
            }
        }
        if (!alguno) {
            m = Math.max(Rampa.alto(px + r[0] + 1), Rampa.alto(px + r[1]));
        }
        return m;
    }

    static double[] principal(Tren t, double px) {
        Fases.Fase f = Fases.actual();
        t.vag.pend[PRINCIPAL] = 0;
        morro(t, px);
        if (pitch()) {
            try {
                double[] c = cadena(t, px, PRINCIPAL);
                if (c != null) {
                    double k = -centro(f, PRINCIPAL) * c[2];
                    t.vag.pend[PRINCIPAL] = c[2];
                    return new double[]{c[0] + k, c[1]};
                }
            } catch (RuntimeException fallo) {
                t.vag.pend[PRINCIPAL] = 0;
            }
        }
        double a = ACTIVO ? Rampa.altoDetras(t.mundo, t, px, atras(f, PRINCIPAL)) : t.salto.alto;
        double r;
        try {
            r = ACTIVO ? rampa(px, PRINCIPAL) : Rampa.tren(px);
        } catch (RuntimeException fallo) {
            r = 0;
        }
        return new double[]{a, r};
    }

    static void moverTick(Juego j, Store<EntityStore> st, Vector3d piv, float dt) {
        Tren t = j.tren;
        Estado e = t.vag;
        ultimo = t;
        Fases.Fase f = Fases.actual();
        e.y[PRINCIPAL] = piv.y;
        e.z[PRINCIPAL] = piv.z;
        e.rampa[PRINCIPAL] = t.salto.rampa;
        e.ra[PRINCIPAL] = Inclina.alabeoTotal();
        e.rg[PRINCIPAL] = Inclina.guinadaCabeza();
        e.rc[PRINCIPAL] = Inclina.cabeceoCabeza() + cabeceoPrincipal(t);
        e.sx[PRINCIPAL] = 0;
        e.pd[PRINCIPAL] = 0;
        girado(e, PRINCIPAL);
        e.algunGiro = e.gir[PRINCIPAL];
        for (int s = 0; s < N; s++) {
            e.bamT[s] += Math.max(0, dt);
        }
        if (!ACTIVO) {
            e.alto[PRINCIPAL] = t.altoPrincipal;
            e.conSueltos = false;
            return;
        }
        culebreo(j, e, piv, dt);
        cadena(j, e, piv, dt);
        boolean alguno = false, gira = pitch(), enCadena = e.cad > 0;
        double base = t.baseY + t.flota + t.navY;
        int[] rp = rango(f, PRINCIPAL);
        double tp = Math.atan(e.pend[PRINCIPAL]);
        double[] jd = rp == null ? null : new double[]{piv.x + Math.cos(tp) * (rp[1] + 1), piv.y + Math.sin(tp) * (rp[1] + 1)};
        double[] jt = rp == null ? null : new double[]{piv.x + Math.cos(tp) * rp[0], piv.y + Math.sin(tp) * rp[0]};
        for (int s = 0; s < N; s++) {
            if (s == PRINCIPAL) {
                detectar(e, s, t.altoPrincipal, dt);
                continue;
            }
            Tren v = t.sueltos[s];
            e.gir[s] = false;
            e.sx[s] = 0;
            if (v == null || rango(f, s) == null) {
                e.y[s] = piv.y;
                e.z[s] = piv.z;
                e.alto[s] = t.altoPrincipal;
                e.rampa[s] = t.salto.rampa;
                e.pend[s] = e.pend[PRINCIPAL];
                e.cx[s] = 0;
                e.pd[s] = 0;
                e.ra[s] = e.ra[PRINCIPAL];
                e.rg[s] = e.rg[PRINCIPAL];
                e.rc[s] = e.rc[PRINCIPAL];
                girado(e, s);
                continue;
            }
            alguno = true;
            double a, r, pe = 0;
            double[] c = pitch() ? cadena(t, piv.x, s) : null;
            if (c != null) {
                a = c[0];
                r = c[1];
                pe = c[2];
            } else {
                a = Rampa.altoDetras(t.mundo, t, piv.x, atras(f, s));
                try {
                    r = rampa(piv.x, s);
                } catch (RuntimeException fallo) {
                    r = 0;
                }
            }
            detectar(e, s, a, dt);
            e.alto[s] = a;
            e.rampa[s] = r;
            e.pend[s] = pe;
            e.cx[s] = c != null ? centro(f, s) : 0;
            e.y[s] = base + a + r + e.sy[s];
            e.z[s] = piv.z + e.sz[s];
            double px = piv.x + v.pivDx, py = e.y[s] + (v.pivDx - e.cx[s]) * pe, pz = e.z[s];
            e.pd[s] = v.pivDx;
            double[] junta = s < PRINCIPAL ? jd : jt;
            if (c != null && junta != null) {
                double[] h = colgar(t, piv.x, base, junta, rango(f, s), v.pivDx, s < PRINCIPAL, pe);
                px = h[0];
                py = h[1] + e.sy[s];
                pe = h[2];
            }
            double ga = 0, gg = 0, gc = gira ? SIGNO * Math.atan(pe) : 0;
            if (enCadena) {
                double w = e.cad;
                px += (e.kx[s] - px) * w;
                py += (e.ky[s] - py) * w;
                pz += (e.kz[s] - pz) * w;
                ga += (e.ca[s] - ga) * w;
                gg += (e.cg[s] - gg) * w;
                gc += (e.cc[s] - gc) * w;
                pe = Math.tan(SIGNO * gc);
            }
            ga += alabeoExtra(t, s);
            e.sx[s] = px - (piv.x + v.pivDx);
            e.y[s] = py;
            e.z[s] = pz;
            e.cx[s] = v.pivDx;
            e.pend[s] = pe;
            e.ra[s] = ga;
            e.rg[s] = gg;
            e.rc[s] = gc;
            girado(e, s);
            e.algunGiro |= e.gir[s];
            if (v.portador.isValid()) {
                TransformComponent tc = st.getComponent(v.portador, TransformComponent.getComponentType());
                if (tc != null) {
                    tc.setPosition(new Vector3d(px, py, pz));
                    if (gira || enCadena || e.girados) {
                        tc.setRotation(new Rotation3f((float) ga, (float) gg, (float) gc));
                    }
                }
            }
        }
        e.conSueltos = alguno;
        e.girados = gira || enCadena;
    }

    private static void girado(Estado e, int s) {
        e.gir[s] = Math.abs(e.ra[s]) + Math.abs(e.rg[s]) + Math.abs(e.rc[s]) > 1e-4 || Math.abs(e.sx[s]) > 1e-3;
        if (e.gir[s]) {
            Inclina.matriz(e.m[s], e.ra[s], e.rg[s], e.rc[s]);
        }
    }

    private static double[] colgar(Tren t, double px, double base, double[] j, int[] r, double pd, boolean delante, double pe) {
        double largo = r[1] + 1 - r[0], sg = delante ? 1 : -1, max = Math.atan(PEND_MAX), a = Math.atan(pe);
        for (int i = 0; i < 4; i++) {
            double corre = largo * Math.cos(a), dx = j[0] + sg * corre - px;
            double y = base + saltoEn(t, px, dx) + sueloEn(px + dx);
            a = tope(Math.atan2(sg * (y - j[1]), corre), max);
        }
        double hasta = delante ? pd - r[0] : r[1] + 1 - pd, ca = Math.cos(a), sa = Math.sin(a);
        double[] h = {j[0] + sg * hasta * ca, j[1] + sg * hasta * sa, Math.tan(a)};
        j[0] += sg * largo * ca;
        j[1] += sg * largo * sa;
        return h;
    }

    static double alabeoExtra(Tren t, int s) {
        if (t == null || !pitch()) {
            return 0;
        }
        Estado e = t.vag;
        double b = e.bam[s] == 0 || e.bamT[s] > 3 ? 0 : e.bam[s] * Math.exp(-BAM_APAGA * e.bamT[s]) * Math.sin(BAM_W * e.bamT[s]);
        return b + Nave.tonel(s) + Despegue.alabeo(t, s);
    }

    static final double CAD_TAU = 0.45, CAD_TAU_LOCO = 0.08, CAD_TAU_COLA = 0.12, CAD_TUERCE = 0.6, CAD_CABECEA = 0.45,
            CAD_GUINADA_MAX = 0.95, CAD_CABECEO_MAX = 0.5;

    private static void cadena(Juego j, Estado e, Vector3d piv, float dt) {
        if (dt <= 0 || dt > 0.5) {
            dt = 0;
        }
        boolean quiere = Inclina.ahora();
        e.cad += ((quiere ? 1 : 0) - e.cad) * (1 - Math.exp(-dt / CAD_TAU));
        if (quiere && e.cad > 0.998) {
            e.cad = 1;
        } else if (!quiere && e.cad < 0.002) {
            e.cad = 0;
        }
        Tren t = j.tren;
        Fases.Fase f = Fases.actual();
        int[] rp = rango(f, PRINCIPAL);
        if (e.cad <= 0 || rp == null) {
            e.cad = 0;
            for (int s = 0; s < N; s++) {
                e.ca[s] = 0;
                e.cg[s] = 0;
                e.cc[s] = 0;
            }
            return;
        }
        double[] mp = new double[9], m = new double[9];
        double pg = Inclina.guinadaCabeza(), pc = Inclina.cabeceoCabeza() + cabeceoPrincipal(t);
        Inclina.matriz(mp, Inclina.alabeoTotal(), pg, pc);
        double kl = 1 - Math.exp(-dt / CAD_TAU_LOCO);
        double la = quiere ? tope(Nave.alabeo(), Inclina.MAX_ALABEO) : 0, lg = quiere ? tope(Nave.guinada(), Inclina.MAX_GUINADA) : 0;
        double lc = quiere ? tope(Nave.cabeceo(), Inclina.MAX_CABECEO) : 0;
        double jx = piv.x + mp[0] * (rp[1] + 1), jy = piv.y + mp[3] * (rp[1] + 1), jz = piv.z + mp[6] * (rp[1] + 1);
        for (int s = PRINCIPAL - 1; s >= 0; s--) {
            int[] r = rango(f, s);
            if (r == null) {
                break;
            }
            e.ca[s] += (la - e.ca[s]) * kl;
            e.cg[s] += (lg - e.cg[s]) * kl;
            e.cc[s] += (lc - e.cc[s]) * kl;
            Inclina.matriz(m, e.ca[s], e.cg[s], e.cc[s]);
            double pdx = pivDx(t, f, s), atras = pdx - r[0], alante = r[1] + 1 - pdx;
            e.kx[s] = jx + m[0] * atras;
            e.ky[s] = jy + m[3] * atras;
            e.kz[s] = jz + m[6] * atras;
            jx = e.kx[s] + m[0] * alante;
            jy = e.ky[s] + m[3] * alante;
            jz = e.kz[s] + m[6] * alante;
        }
        double kc = 1 - Math.exp(-dt / CAD_TAU_COLA);
        double base = t.baseY + t.flota + t.navY;
        jx = piv.x + mp[0] * rp[0];
        jy = piv.y + mp[3] * rp[0];
        jz = piv.z + mp[6] * rp[0];
        int detras = 0;
        for (int s = PRINCIPAL + 1; s < N; s++) {
            if (rango(f, s) != null) {
                detras++;
            }
        }
        double antG = pg, antC = pc, wyAnt = 0, wzAnt = 0;
        for (int s = PRINCIPAL + 1; s < N; s++) {
            int[] r = rango(f, s);
            if (r == null) {
                break;
            }
            int i = s - PRINCIPAL;
            double largo = r[1] + 1 - r[0];
            double xf = jx, xr = jx - largo * Math.max(0.3, Math.cos(e.cg[s]));
            double[] hf = camino(e, e.reloj - Math.max(0, piv.x - xf) / Serpiente.V_TOPE, xf, base, piv.z);
            double[] hr = camino(e, e.reloj - Math.max(0, piv.x - xr) / Serpiente.V_TOPE, xr, base, piv.z);
            double cola = 0.6 + 0.4 * i / Math.max(1, detras);
            double wy = e.amp * cola * Serpiente.ONDA_Y * Math.sin(e.onda - i * Serpiente.ONDA_DESFASE + 1.3);
            double wz = e.amp * cola * Serpiente.ONDA_Z * Math.sin(e.onda - i * Serpiente.ONDA_DESFASE);
            double dx = Math.max(1, xf - xr), dy = (hf[0] + wyAnt) - (hr[0] + wy), dz = (hf[1] + wzAnt) - (hr[1] + wz);
            double tg = 0, tc = 0, ta = 0;
            if (quiere) {
                tg = Math.atan2(-dz, dx);
                tc = Math.atan2(dy, Math.hypot(dx, dz));
                tg = tope(antG + tope(tg - antG, CAD_TUERCE), CAD_GUINADA_MAX);
                tc = tope(antC + tope(tc - antC, CAD_CABECEA), CAD_CABECEO_MAX);
                ta = tope((hf[2] + hr[2]) / 2, Inclina.MAX_ALABEO);
            }
            e.ca[s] += (ta - e.ca[s]) * kc;
            e.cg[s] += (tg - e.cg[s]) * kc;
            e.cc[s] += (tc - e.cc[s]) * kc;
            Inclina.matriz(m, e.ca[s], e.cg[s], e.cc[s]);
            double pdx = pivDx(t, f, s), alante = r[1] + 1 - pdx, atras = pdx - r[0];
            e.kx[s] = jx - m[0] * alante;
            e.ky[s] = jy - m[3] * alante;
            e.kz[s] = jz - m[6] * alante;
            jx = e.kx[s] - m[0] * atras;
            jy = e.ky[s] - m[3] * atras;
            jz = e.kz[s] - m[6] * atras;
            antG = e.cg[s];
            antC = e.cc[s];
            wyAnt = wy;
            wzAnt = wz;
        }
    }

    private static double pivDx(Tren t, Fases.Fase f, int s) {
        Tren v = t.sueltos[s];
        return v != null ? v.pivDx : Math.round(centro(f, s) * 2) / 2.0;
    }

    private static double tope(double v, double max) {
        return Math.max(-max, Math.min(max, v));
    }

    static Vector3d girar(Tren t, double gx, Vector3d p, Vector3d piv) {
        return girarSlot(t, t != null && t.vag.conSueltos ? slotGrid(gx) : PRINCIPAL, p, piv);
    }

    static Vector3d girarSlot(Tren t, int s, Vector3d p, Vector3d piv) {
        if (t == null) {
            return Inclina.girar(piv, p);
        }
        Estado e = t.vag;
        if (s < 0 || s >= N || !e.gir[s] || piv == null || p == null) {
            return p;
        }
        double pe = e.pend[s], yp = piv.y + e.y[s] - e.y[PRINCIPAL] + (e.pd[s] - e.cx[s]) * pe;
        Vector3d q = Inclina.aplicar(e.m[s], new Vector3d(piv.x + e.pd[s], yp, piv.z + e.z[s] - e.z[PRINCIPAL]),
                new Vector3d(p.x, p.y - (p.x - piv.x - e.pd[s]) * pe, p.z));
        q.x += e.sx[s];
        return q;
    }

    static Vector3d aLocal(Tren t, Vector3d piv, Vector3d p) {
        if (t == null) {
            return new Vector3d(p).sub(piv);
        }
        Estado e = t.vag;
        Fases.Fase f = Fases.actual();
        Vector3d mejor = null;
        double md = Double.MAX_VALUE;
        for (int s = 0; s < N; s++) {
            int[] r = e.conSueltos ? rango(f, s) : s == PRINCIPAL ? new int[]{f.x0, f.x1} : null;
            if (r == null) {
                continue;
            }
            double pe = e.pend[s];
            double x = p.x - piv.x - e.pd[s] - e.sx[s], y = p.y - piv.y - e.y[s] + e.y[PRINCIPAL] - (e.pd[s] - e.cx[s]) * pe;
            double z = p.z - piv.z - e.z[s] + e.z[PRINCIPAL];
            Vector3d q;
            if (e.gir[s]) {
                double[] m = e.m[s];
                q = new Vector3d(m[0] * x + m[3] * y + m[6] * z, m[1] * x + m[4] * y + m[7] * z, m[2] * x + m[5] * y + m[8] * z);
            } else {
                q = new Vector3d(x, y - x * pe, z);
            }
            q.x += e.pd[s];
            double fuera = Math.max(0, Math.max(r[0] - q.x, q.x - (r[1] + 1)));
            if (fuera < md) {
                md = fuera;
                mejor = q;
            }
        }
        return mejor == null ? new Vector3d(p).sub(piv) : mejor;
    }

    static Vector3d relativo(Tren t, Vector3d piv, double dx, double dy, double dz) {
        return enTren(t, piv, dx, dy, dz).sub(piv);
    }

    static Rotation3f orientar(Tren t, double gx, float x, float y, float z) {
        return orientarSlot(t, slotGrid(gx), x, y, z);
    }

    static Rotation3f orientarSlot(Tren t, int s, float x, float y, float z) {
        if (t == null) {
            return Inclina.orientar(x, y, z);
        }
        Estado e = t.vag;
        if (!e.conSueltos) {
            s = PRINCIPAL;
        }
        return s >= 0 && s < N && e.gir[s] ? Inclina.componer(e.m[s], x, y, z) : new Rotation3f(x, y, z);
    }

    static int slotVivo(double dx) {
        Fases.Fase f = Fases.actual();
        return slotDe(Math.max(f.x0, Math.min(f.x1, (int) Math.floor(dx))));
    }

    static double culebreoY(Tren t, int s) {
        Estado e = t.vag;
        return e.gir[s] ? e.y[s] - (t.baseY + t.flota + t.navY) - e.alto[s] - e.rampa[s] : e.sy[s];
    }

    static boolean torcido(Tren t) {
        return t != null && (t.vag.algunGiro || t.vag.conSueltos && (t.vag.cad > 0 || t.vag.serpiente));
    }

    static Vector3d enTren(Tren t, Vector3d piv, double dx, double dy, double dz) {
        Vector3d p = new Vector3d(piv.x + dx, piv.y + dy, piv.z + dz);
        if (t == null) {
            return p;
        }
        if (!t.vag.conSueltos) {
            p.y += dx * t.vag.pend[PRINCIPAL];
            return girarSlot(t, PRINCIPAL, p, piv);
        }
        Estado e = t.vag;
        int s = slotVivo(dx);
        p.y += e.y[s] + (dx - e.cx[s]) * e.pend[s] - e.y[PRINCIPAL];
        p.z += e.z[s] - e.z[PRINCIPAL];
        return girarSlot(t, s, p, piv);
    }

    static com.hypixel.hytale.math.vector.Rotation3f giro(double p) {
        return new com.hypixel.hytale.math.vector.Rotation3f(0f, 0f, (float) (SIGNO * Math.atan(p)));
    }

    static void sacudir(Tren t, double cuanto) {
        Estado e = t.vag;
        for (int s = 0; s < N; s++) {
            e.bam[s] = (s % 2 == 0 ? 1 : -1) * Math.min(BAM_MAX, cuanto * (1 - 0.12 * s));
            e.bamT[s] = 0;
        }
    }

    private static void detectar(Estado e, int s, double a, float dt) {
        double antes = e.alto[s];
        if (!e.aire[s] && antes < DESPEGA && a >= DESPEGA) {
            e.aire[s] = true;
            e.despegues |= 1 << s;
        } else if (e.aire[s] && a <= ATERRIZA) {
            e.aire[s] = false;
            e.golpe[s] = dt > 0 ? Math.max(0, (antes - a) / dt) : 0;
            e.aterrizajes |= 1 << s;
            if (e.golpe[s] > 3) {
                e.bam[s] = (s % 2 == 0 ? 1 : -1) * Math.min(BAM_MAX, 0.03 + e.golpe[s] * 0.007);
                e.bamT[s] = 0;
            }
        }
        e.alto[s] = a;
    }

    private static void culebreo(Juego j, Estado e, Vector3d piv, float dt) {
        if (dt <= 0 || dt > 0.5) {
            return;
        }
        boolean quiere, ondula;
        try {
            quiere = Serpiente.quiereVagones(j);
            ondula = quiere && Serpiente.zona3(j);
        } catch (RuntimeException fallo) {
            quiere = false;
            ondula = false;
        }
        Tren t = j.tren;
        double base = t.baseY + t.flota + t.navY;
        e.serpiente = quiere || e.amp > 0.01;
        e.reloj += dt;
        if (e.hN > 0 && (Math.abs(piv.x - e.ultX) > 8 || Math.abs(base - e.ultY) > 8 || Math.abs(piv.z - e.ultZ) > 8)) {
            e.hN = 0;
        }
        e.ultX = piv.x;
        e.ultY = base;
        e.ultZ = piv.z;
        e.hI = (e.hI + 1) % Estado.H;
        e.ht[e.hI] = e.reloj;
        e.hx[e.hI] = piv.x;
        e.hy[e.hI] = base;
        e.hz[e.hI] = piv.z;
        e.ha[e.hI] = Inclina.alabeoCabeza();
        e.hN = Math.min(Estado.H, e.hN + 1);
        e.amp = ondula ? Math.min(1, e.amp + dt / 2.0) : Math.max(0, e.amp - dt / 0.8);
        e.onda += dt * Serpiente.ONDA_W * Math.max(0.02, Math.min(1, t.salto.escala));
        double v = Math.max(Serpiente.V_MIN, t.velocidad);
        Fases.Fase f = Fases.actual();
        int detras = 0;
        for (int s = PRINCIPAL + 1; s < N; s++) {
            if (rango(f, s) != null) {
                detras++;
            }
        }
        for (int s = 0; s < N; s++) {
            int[] r = rango(f, s);
            if (s == PRINCIPAL || r == null) {
                e.sy[s] = 0;
                e.sz[s] = 0;
                e.vdz[s] = 0;
                continue;
            }
            double centro = (r[0] + r[1] + 1) / 2.0, ty = 0, tz = 0;
            if (s < PRINCIPAL) {
                if (quiere) {
                    ty = t.navVY / v * centro * CABEZA_ADELANTA;
                    tz = t.navVZ / v * centro * CABEZA_ADELANTA;
                }
            } else {
                int i = s - PRINCIPAL;
                if (quiere) {
                    double d = Math.max(0, -centro);
                    double[] h = camino(e, e.reloj - d / Serpiente.V_TOPE, piv.x - d, base, piv.z);
                    ty = h[0] - base;
                    tz = h[1] - piv.z;
                }
                double cola = 0.6 + 0.4 * i / Math.max(1, detras);
                ty += e.amp * cola * Serpiente.ONDA_Y * Math.sin(e.onda - i * Serpiente.ONDA_DESFASE + 1.3);
                tz += e.amp * cola * Serpiente.ONDA_Z * Math.sin(e.onda - i * Serpiente.ONDA_DESFASE);
            }
            ty = Math.max(-Serpiente.DES_MAX, Math.min(Serpiente.DES_MAX, ty));
            tz = Math.max(-Serpiente.DES_MAX, Math.min(Serpiente.DES_MAX, tz));
            double k = 1 - Math.exp(-dt / (quiere ? Serpiente.TAU : Serpiente.TAU_VUELTA));
            double antes = e.sz[s];
            e.sy[s] += (ty - e.sy[s]) * k;
            e.sz[s] += (tz - e.sz[s]) * k;
            e.vdz[s] = (e.sz[s] - antes) / dt;
            if (!quiere && e.amp <= 0.01 && Math.abs(e.sy[s]) < 0.02 && Math.abs(e.sz[s]) < 0.02) {
                e.sy[s] = 0;
                e.sz[s] = 0;
            }
        }
    }

    private static double[] camino(Estado e, double tCap, double xObj, double y, double z) {
        if (e.hN == 0) {
            return new double[]{y, z, 0};
        }
        int H = Estado.H;
        for (int n = 0; n < e.hN; n++) {
            int a = (e.hI - n + H) % H;
            boolean porX = e.hx[a] <= xObj, porT = e.ht[a] <= tCap;
            if (porX || porT) {
                if (n == 0) {
                    return new double[]{e.hy[a], e.hz[a], e.ha[a]};
                }
                int b = (a + 1) % H;
                double fx = porX ? (xObj - e.hx[a]) / Math.max(1e-6, e.hx[b] - e.hx[a]) : 0;
                double ft = porT ? (tCap - e.ht[a]) / Math.max(1e-6, e.ht[b] - e.ht[a]) : 0;
                double fr = Math.max(0, Math.min(1, Math.max(fx, ft)));
                return new double[]{e.hy[a] + (e.hy[b] - e.hy[a]) * fr, e.hz[a] + (e.hz[b] - e.hz[a]) * fr, e.ha[a] + (e.ha[b] - e.ha[a]) * fr};
            }
        }
        int o = (e.hI - e.hN + 1 + H) % H;
        return new double[]{e.hy[o], e.hz[o], e.ha[o]};
    }

    static double dy(Tren t, double gx) {
        if (t == null) {
            return 0;
        }
        Estado e = t.vag;
        if (!e.conSueltos) {
            return (gx - Diseno.PIVOTE_X) * e.pend[PRINCIPAL];
        }
        int s = slotGrid(gx);
        double lx = gx - Diseno.PIVOTE_X;
        return e.y[s] + (lx - e.cx[s]) * e.pend[s] - e.y[PRINCIPAL];
    }

    static double dz(Tren t, double gx) {
        if (t == null || !t.vag.conSueltos) {
            return 0;
        }
        int s = slotGrid(gx);
        return t.vag.z[s] - t.vag.z[PRINCIPAL];
    }

    static void paso(Juego j) {
        Tren t = j.tren;
        if (!ACTIVO || t == null) {
            return;
        }
        Store<EntityStore> st = j.mundo.getEntityStore().getStore();
        if (!st.isProcessing() && !j.mundo.getChunkStore().getStore().isProcessing()) {
            try {
                t.asegurarSueltos();
                for (var g : t.porAnclar) {
                    j.anclas.anclarGrid(g);
                }
                t.porAnclar.clear();
            } catch (Throwable fallo) {
                Entidades.aviso1("vagones-crear", "Vagones: no se pudo crear un vagon: " + fallo);
            }
        }
        Estado e = t.vag;
        int des = e.despegues, ate = e.aterrizajes;
        if (des == 0 && ate == 0) {
            return;
        }
        e.despegues = 0;
        e.aterrizajes = 0;
        Vector3d p = t.posicion();
        if (p == null || st.isProcessing()) {
            return;
        }
        Fases.Fase f = Fases.actual();
        int lider = lider(f);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int s = 0; s < N; s++) {
            int[] rg = rango(f, s);
            if (rg == null) {
                continue;
            }
            if ((des & (1 << s)) != 0 && s != lider) {
                for (PlayerRef pr : Despegue.enCurso(t) ? java.util.List.<PlayerRef>of() : j.mundo.getPlayerRefs()) {
                    Ref<EntityStore> ref = pr.getReference();
                    TransformComponent tc = ref == null || !ref.isValid() || ref.getStore() != st ? null
                            : st.getComponent(ref, TransformComponent.getComponentType());
                    if (tc == null) {
                        continue;
                    }
                    Vector3d q = tc.getPosition();
                    double lx = q.x - p.x;
                    if (lx >= rg[0] && lx < rg[1] + 1 && t.encima(p, q)) {
                        Momentos.empujar(ref, st, new Vector3d(0, 9, 0));
                    }
                }
                for (double x = rg[0] + 1; x <= rg[1]; x += 5) {
                    Efectos.fx(j.mundo, Efectos.P_VAPOR, enTren(t, p, x, -2.6, r.nextBoolean() ? 4 : -4), 1.4f);
                }
            }
            if ((des & (1 << s)) != 0) {
                Escena.suena3(j, "Sale", enTren(t, p, (rg[0] + rg[1]) / 2.0, 0, 0), 1f, 1.08f - 0.05f * s);
            }
            if ((ate & (1 << s)) != 0 && e.golpe[s] > 3) {
                for (double x = rg[0] + 1; x <= rg[1]; x += 4) {
                    for (int l = -1; l <= 1; l += 2) {
                        Efectos.fx(j.mundo, Efectos.P_CHISPAS, enTren(t, p, x, -2.8, l * 4.4));
                    }
                }
                Vector3d bajo = enTren(t, p, (rg[0] + rg[1]) / 2.0, -3, 0);
                Efectos.fx(j.mundo, Efectos.P_POLVAREDA, bajo, 1.2f);
                Escena.suena3(j, "Cae", bajo, (float) Math.min(1, 0.55 + e.golpe[s] * 0.05), (float) Math.max(0.8, 1.12 - e.golpe[s] * 0.025));
            }
        }
    }

    static void comprobar(Fases.Fase f, Diseno.Forma forma) {
        if (!ACTIVO) {
            return;
        }
        int[] fill = forma.fill();
        for (int k = 0; k < fill.length; k++) {
            int fl = fill[k];
            if (fl == 0 || forma.id()[k] == 0) {
                continue;
            }
            int x = k % Diseno.LX;
            int ox = x - com.hypixel.hytale.server.core.util.FillerBlockUtil.unpackX(fl);
            if (slotGrid(x) != slotGrid(ox)) {
                LOG.log(Level.WARNING, "[OffTheRails] Vagones: una pieza de la fase " + f.n + " cruza la junta en x " + (x - (int) Diseno.PIVOTE_X));
                return;
            }
        }
    }
}
