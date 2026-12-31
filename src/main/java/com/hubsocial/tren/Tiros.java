package com.hubsocial.tren;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.joml.Vector3d;

final class Tiros {
    enum Clase { COHETE, BUSCADOR, BARRIL, DORADO }

    static final String M_COHETE = "HS_Tren_Cohete", M_LISTO = "HS_Tren_Cohete_Listo", M_BARRIL = "Goblin_Gobliterator_Explosive_Barrel";
    static final String FX_DORADO = "HS_Tren_Dorado";
    static final String P_BARRIL = "Gobliterator_Explosive_Barrel_Explosion", S_BARRIL = "SFX_Gobliterator_Barrel_Explosion";
    static final float ESC_COHETE = 5f, ESC_BUSCADOR = 4.2f, ESC_BARRIL = 6.5f, ESC_LISTO = 3.4f;
    static final float ESC_MARCO = 13f;
    static final double GOLPE = 3.5, GOLPE_BARRIL = 3.9, CASI = 2.4;
    static final double COGE = 5.5, COGE_TONEL = 8;
    static final int ARSENAL = 6;
    static final double IMAN_X = 14, IMAN = 9, IMAN_K = 4;
    private static final double ABRE = 0.55;
    private static final double GIRO = 0.8, VIVE = 8, CADENA = 10, MECHA = 0.12;
    private static final double ATRAS = -42, PROPIO_S = 0.9;

    static final class Tiro {
        final Clase clase;
        Entidades.Ent ent, marca;
        double x, y, z;
        double x0, y0, z0, ty, tz, xm;
        double vel, dano, edad, dibujo, mecha = -1, minima = 1e9;
        final Vector3d dir = new Vector3d(-1, 0, 0);
        float yaw = (float) (Math.PI / 2), pitch, roll;
        int vida = 1;
        boolean pasado;

        Tiro(Clase clase) {
            this.clase = clase;
        }
    }

    static final class Marca {
        Entidades.Ent ent;
        double y, z, hasta, edad;
        float escala;
    }

    private static final class Propio {
        Entidades.Ent ent;
        final Vector3d a = new Vector3d(), c = new Vector3d(), p = new Vector3d(), antes = new Vector3d();
        double edad;
        Ref<EntityStore> tirador;
    }

    private static final class Fuego {
        Entidades.Ent ent;
        Vector3d p, v;
        double vida;
    }

    private final Jefe jefe;
    private final Juego j;
    private final List<Tiro> vivos = new ArrayList<>();
    private final List<Marca> marcas = new ArrayList<>();
    private final List<Propio> propios = new ArrayList<>();
    private final List<Entidades.Ent> arsenal = new ArrayList<>();
    private final List<Fuego> fuegos = new ArrayList<>();
    private int guardados;
    private double reloj;

    Tiros(Jefe jefe, Juego j) {
        this.jefe = jefe;
        this.j = j;
    }

    void cohete(Store<EntityStore> st, Vector3d b, double ty, double tz, double vel, double dano) {
        Tiro t = recto(Clase.COHETE, b, ty, tz, vel);
        t.dano = dano;
        t.ent = Entidades.crear(st, Entidades.modelo(M_COHETE, ESC_COHETE), mundo(t), t.yaw, 1f, false, "Idle");
        t.marca = Entidades.crear(st, Entidades.modelo(Acoso.M_ROJO, 1f), plano(ty, tz), 0f, ESC_MARCO * 0.4f, false, null);
        vivos.add(t);
    }

    void barril(Store<EntityStore> st, Vector3d b, double ty, double tz, double vel, double dano) {
        Tiro t = recto(Clase.BARRIL, b, ty, tz, vel);
        t.dano = dano;
        t.ent = Entidades.crear(st, Entidades.modelo(M_BARRIL, 1f), mundo(t), t.yaw, ESC_BARRIL, false, null);
        vivos.add(t);
    }

    void dorado(Store<EntityStore> st, Vector3d b, double ty, double tz, double vel) {
        Tiro t = recto(Clase.DORADO, b, ty, tz, vel);
        t.ent = Entidades.crear(st, Entidades.modelo(M_COHETE, ESC_COHETE), mundo(t), t.yaw, 1f, false, "Idle");
        Entidades.efecto(st, t.ent, FX_DORADO, true);
        vivos.add(t);
    }

    void buscador(Store<EntityStore> st, Vector3d b, Vector3d hacia, double vel, double dano) {
        Tiro t = new Tiro(Clase.BUSCADOR);
        t.x = b.x;
        t.y = b.y;
        t.z = b.z;
        t.vel = vel;
        t.dano = dano;
        t.vida = 2;
        t.dir.set(hacia).sub(b).normalize();
        t.ent = Entidades.crear(st, Entidades.modelo(M_COHETE, ESC_BUSCADOR), mundo(t), t.yaw, 1f, false, "Idle");
        vivos.add(t);
    }

    private Tiro recto(Clase c, Vector3d b, double ty, double tz, double vel) {
        Tiro t = new Tiro(c);
        t.x = t.x0 = b.x;
        t.y = t.y0 = b.y;
        t.z = t.z0 = b.z;
        t.ty = ty;
        t.tz = tz;
        t.xm = jefe.morro();
        t.vel = vel;
        return t;
    }

    Marca marco(Store<EntityStore> st, String modelo, double y, double z, float escala, double dura) {
        Marca m = new Marca();
        m.y = y;
        m.z = z;
        m.escala = escala;
        m.hasta = reloj + dura;
        m.ent = Entidades.crear(st, Entidades.modelo(modelo, 1f), plano(y, z), 0f, escala * 0.4f, false, null);
        marcas.add(m);
        return m;
    }

    void paso(Store<EntityStore> st, Vector3d piv, float dt) {
        reloj += dt;
        Vector3d cab = jefe.cabeza();
        double morro = jefe.morro();
        List<Vector3d> cuerpo = vivos.isEmpty() ? List.of() : Acoso.cuerpo(piv, Diseno.x1() - 16);
        for (Tiro t : new ArrayList<>(vivos)) {
            if (!vivos.contains(t)) {
                continue;
            }
            t.edad += dt;
            double ax = t.x, ay = t.y, az = t.z;
            avanzar(t, cab, morro, dt);
            if (t.clase == Clase.BARRIL) {
                t.roll += 1.6f * dt;
                t.pitch = (float) (0.5 * Math.sin(t.edad * 2.1));
                if (t.mecha >= 0 && (t.mecha -= dt) <= 0) {
                    reventar(t, true);
                    continue;
                }
            } else {
                double dx = t.x - ax, dy = t.y - ay, dz = t.z - az, l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (l > 1e-4) {
                    t.yaw = (float) Math.atan2(-dx, -dz);
                    t.pitch = (float) Math.asin(dy / l);
                }
            }
            if (t.marca != null) {
                double llega = (t.x - morro) / t.vel;
                Entidades.escala(st, t.marca, (float) (ESC_MARCO * (Math.min(1, 0.4 + t.edad * 5) + (llega < 0.6 ? 0.12 * Math.sin(t.edad * 24) : 0))));
                if (t.x < morro) {
                    Entidades.quitar(t.marca);
                    t.marca = null;
                }
            }
            if (t.clase == Clase.DORADO) {
                t.dibujo -= dt;
                if (t.dibujo <= 0) {
                    t.dibujo = 0.3;
                    Efectos.fx(j.mundo, Aros.P_ARO_ORO, mundo(t));
                }
                if (t.x <= cab.x) {
                    boolean cogido = Math.hypot(t.y - cab.y, t.z - cab.z) <= (Nave.enTonel() ? COGE_TONEL : COGE);
                    Vector3d w = mundo(t);
                    borrar(t);
                    if (cogido) {
                        jefe.cogido(w);
                    } else {
                        jefe.perdido();
                    }
                }
                continue;
            }
            if (!t.pasado) {
                Vector3d w = mundo(t);
                double md = 1e9;
                for (Vector3d q : cuerpo) {
                    double dx = w.x - q.x, dy = w.y - (q.y + Acoso.CENTRO_Y), dz = w.z - q.z;
                    md = Math.min(md, dx * dx + dy * dy + dz * dz);
                }
                md = Math.sqrt(md);
                t.minima = Math.min(t.minima, md);
                double radio = t.clase == Clase.BARRIL ? GOLPE_BARRIL : GOLPE;
                if (md < radio) {
                    if (t.clase == Clase.BARRIL) {
                        reventar(t, false);
                    } else {
                        borrar(t);
                    }
                    jefe.alcanza(t.clase, t.dano, w);
                    continue;
                }
                if (t.x < morro - 18) {
                    t.pasado = true;
                    jefe.esquivado(t.minima < radio + CASI ? w : null);
                }
            }
            if (t.x < ATRAS || t.clase == Clase.BUSCADOR && t.edad > VIVE) {
                Efectos.fx(j.mundo, Jefe.P_BOCA, mundo(t), 1.2f);
                borrar(t);
            }
        }
        for (Iterator<Marca> it = marcas.iterator(); it.hasNext(); ) {
            Marca m = it.next();
            m.edad += dt;
            Entidades.escala(st, m.ent, (float) (m.escala * Math.min(1, 0.4 + m.edad * 4)));
            if (reloj >= m.hasta) {
                Entidades.quitar(m.ent);
                it.remove();
            }
        }
        for (Iterator<Propio> it = propios.iterator(); it.hasNext(); ) {
            Propio c = it.next();
            c.edad += dt;
            double u = Math.min(1, c.edad / PROPIO_S), e = u * u * (1.6 - 0.6 * u), v = 1 - e;
            Vector3d b = jefe.pecho();
            c.antes.set(c.p);
            c.p.set(c.a.x * v * v + 2 * c.c.x * v * e + b.x * e * e, c.a.y * v * v + 2 * c.c.y * v * e + b.y * e * e,
                    c.a.z * v * v + 2 * c.c.z * v * e + b.z * e * e);
            if (u >= 1) {
                Entidades.quitar(c.ent);
                it.remove();
                jefe.impactoCohete(c.tirador);
            }
        }
    }

    private void avanzar(Tiro t, Vector3d cab, double morro, float dt) {
        if (t.clase == Clase.BUSCADOR) {
            if (t.x > morro - 2) {
                Vector3d q = new Vector3d(cab).sub(t.x, t.y, t.z);
                if (q.lengthSquared() > 1e-6) {
                    q.normalize();
                    double ang = Math.acos(Math.max(-1, Math.min(1, t.dir.dot(q)))), f = ang < 1e-4 ? 0 : Math.min(1, GIRO * dt / ang);
                    Vector3d n = new Vector3d(t.dir).mul(1 - f).add(q.mul(f));
                    if (n.lengthSquared() > 1e-8) {
                        t.dir.set(n.normalize());
                    }
                }
            }
            t.x += t.dir.x * t.vel * dt;
            t.y += t.dir.y * t.vel * dt;
            t.z += t.dir.z * t.vel * dt;
            return;
        }
        t.x -= t.vel * dt;
        if (t.clase == Clase.DORADO && t.x - cab.x < IMAN_X && Math.hypot(t.y - cab.y, t.z - cab.z) < IMAN) {
            double f = Math.min(1, IMAN_K * dt);
            t.ty += (cab.y - t.ty) * f;
            t.tz += (cab.z - t.tz) * f;
        }
        double k = Math.max(0, Math.min(1, (t.x0 - t.x) / Math.max(1, t.x0 - t.xm) / ABRE)), s = k * k * (3 - 2 * k);
        t.y = t.y0 + (t.ty - t.y0) * s;
        t.z = t.z0 + (t.tz - t.z0) * s;
        if (t.clase != Clase.COHETE) {
            t.y += 0.5 * s * Math.sin(t.edad * 2.6);
        }
    }

    List<Tiro> blancos() {
        List<Tiro> l = new ArrayList<>();
        double morro = jefe.morro();
        for (Tiro t : vivos) {
            if ((t.clase == Clase.BARRIL && t.mecha < 0 || t.clase == Clase.BUSCADOR) && !t.pasado && t.x > morro - 2) {
                l.add(t);
            }
        }
        return l;
    }

    Vector3d centro(Tiro t) {
        return mundo(t);
    }

    static Vector3d doradoEnMira(Vector3d[] rayo, double cono) {
        Juego j = Partida.P.activo;
        if (j == null || j.jefe == null || !j.jefe.activo() || rayo == null) {
            return null;
        }
        Vector3d mejor = null;
        double menos = cono;
        for (Tiro t : j.jefe.tiros.vivos) {
            if (t.clase != Clase.DORADO || t.x <= t.xm - 2) {
                continue;
            }
            Vector3d w = j.jefe.tiros.mundo(t), v = new Vector3d(w).sub(rayo[0]);
            double a = Math.acos(Math.max(-1, Math.min(1, v.dot(rayo[1]) / Math.max(1e-6, v.length()))));
            if (a < menos) {
                menos = a;
                mejor = w;
            }
        }
        return mejor;
    }

    void impacto(Tiro t) {
        if (t == null || !vivos.contains(t)) {
            return;
        }
        Vector3d w = mundo(t);
        Efectos.fx(j.mundo, Jefe.P_BOCA, w, 1.2f);
        if (--t.vida > 0) {
            return;
        }
        if (t.clase == Clase.BARRIL) {
            reventar(t, true);
            return;
        }
        borrar(t);
        Efectos.fx(j.mundo, Jefe.P_EXPLOSION, w, 1.5f);
        Aros.a2(j, Aros.S_EXPLOTA, 1f, 1.1f);
        Nave.recargarBoost(1);
    }

    private void reventar(Tiro t, boolean nuestro) {
        Vector3d w = mundo(t);
        borrar(t);
        Efectos.fx(j.mundo, P_BARRIL, new Vector3d(w).add(0, -2.5, 0), 0.9f);
        if (!nuestro) {
            return;
        }
        Aros.a2(j, S_BARRIL, 1f, 1f);
        Nave.recargarBoost(0.5);
        for (Tiro o : vivos) {
            if (o.clase == Clase.BARRIL && o.mecha < 0 && Math.sqrt(sq(o.x - t.x) + sq(o.y - t.y) + sq(o.z - t.z)) < CADENA) {
                o.mecha = MECHA;
            }
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    int guardados() {
        return guardados;
    }

    int enVuelo() {
        return propios.size();
    }

    boolean guardar(Store<EntityStore> st) {
        if (guardados >= ARSENAL) {
            return false;
        }
        Vector3d p = j.tren.posicion();
        guardados++;
        if (p != null) {
            Entidades.Ent e = Entidades.crear(st, Entidades.modelo(M_LISTO, ESC_LISTO), hueco(p, arsenal.size()), (float) Nave.YAW_ADELANTE, 1f, false, null);
            if (e != null) {
                Entidades.efecto(st, e, FX_DORADO, true);
                arsenal.add(e);
            }
        }
        return true;
    }

    private Vector3d hueco(Vector3d p, int i) {
        return Vagones.enTren(j.tren, p, dentro(i), 4.2, i % 2 == 0 ? 5.6 : -5.6);
    }

    private static double dentro(int i) {
        return Math.max(Fases.actual().x0 + 1, Fases.actual().x1 - 9 - 5 * (i / 2));
    }

    boolean disparar(Store<EntityStore> st, Ref<EntityStore> tirador) {
        Vector3d p = j.tren.posicion();
        if (guardados <= 0 || p == null) {
            return false;
        }
        guardados--;
        int i = guardados;
        Vector3d w = hueco(p, i);
        if (i < arsenal.size()) {
            Entidades.quitar(arsenal.remove(arsenal.size() - 1));
        }
        Propio c = new Propio();
        c.tirador = tirador;
        c.a.set(w.x - p.x, w.y - j.tren.baseY, w.z - j.tren.baseZ);
        double lado = i % 2 == 0 ? 1 : -1;
        c.c.set(c.a).add(10, 7 + 2 * ThreadLocalRandom.current().nextDouble(), lado * 13);
        c.p.set(c.a);
        c.antes.set(c.a).add(-1, 0, 0);
        c.ent = Entidades.crear(st, Entidades.modelo(M_COHETE, ESC_COHETE), w, (float) Nave.YAW_ADELANTE, 1f, false, "Idle");
        Entidades.efecto(st, c.ent, FX_DORADO, true);
        propios.add(c);
        Efectos.fx(j.mundo, Jefe.P_BOCA, w, 1.4f);
        Escena.llama(j, w, 1.6f);
        return true;
    }

    boolean peligro() {
        double morro = jefe.morro();
        for (Tiro t : vivos) {
            if (t.clase != Clase.DORADO && t.x > morro - 6) {
                return true;
            }
        }
        return false;
    }

    boolean dorados() {
        for (Tiro t : vivos) {
            if (t.clase == Clase.DORADO) {
                return true;
            }
        }
        return false;
    }

    private Vector3d mundo(Tiro t) {
        return jefe.mundo(t.x, t.y, t.z);
    }

    private Vector3d plano(double y, double z) {
        return jefe.mundo(jefe.morro() + 1.5, y, z);
    }

    void colocar(Store<EntityStore> st, Vector3d p) {
        for (Tiro t : vivos) {
            Entidades.colocar(st, t.ent, mundo(t), new Rotation3f(t.pitch, t.yaw, t.roll));
            if (t.marca != null) {
                Entidades.colocar(st, t.marca, plano(t.ty, t.tz), 0f);
            }
        }
        for (Marca m : marcas) {
            Entidades.colocar(st, m.ent, plano(m.y, m.z), 0f);
        }
        for (Propio c : propios) {
            double dx = c.p.x - c.antes.x, dy = c.p.y - c.antes.y, dz = c.p.z - c.antes.z, l = Math.max(1e-4, Math.sqrt(dx * dx + dy * dy + dz * dz));
            Entidades.colocar(st, c.ent, jefe.mundo(c.p.x, c.p.y, c.p.z),
                    new Rotation3f((float) Math.asin(dy / l), (float) Math.atan2(-dx, -dz), 0f));
        }
        for (int i = 0; i < arsenal.size(); i++) {
            Entidades.colocar(st, arsenal.get(i), hueco(p, i),
                    Vagones.orientar(j.tren, Diseno.PIVOTE_X + dentro(i), 0f, (float) Nave.YAW_ADELANTE, 0f));
        }
    }

    void fuegos(Store<EntityStore> st, Vector3d c) {
        piezas(st, c, 10);
    }

    void piezas(Store<EntityStore> st, Vector3d c, int n) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (c == null || fuegos.size() > 24) {
            return;
        }
        double gira = n < 10 ? r.nextDouble() : 0;
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * (gira + (i + r.nextDouble() * 0.6) / n), s = r.nextDouble(-0.35, 0.9), h = Math.sqrt(Math.max(0.1, 1 - s * s));
            Fuego f = new Fuego();
            f.p = new Vector3d(c);
            f.v = new Vector3d(Math.cos(a) * h, s, Math.sin(a) * h).mul(15 + r.nextDouble() * 9);
            f.vida = 1.3 + r.nextDouble() * 1.3;
            f.ent = Entidades.crear(st, Entidades.modelo(M_COHETE, 3.6f), f.p, 0f, 1f, false, "Idle");
            fuegos.add(f);
        }
    }

    void pasoFuegos(Store<EntityStore> st, float dt) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Iterator<Fuego> it = fuegos.iterator(); it.hasNext(); ) {
            Fuego f = it.next();
            f.vida -= dt;
            f.v.add(r.nextDouble(-26, 26) * dt, r.nextDouble(-26, 26) * dt, r.nextDouble(-26, 26) * dt);
            f.p.add(new Vector3d(f.v).mul(dt));
            double l = Math.max(1e-4, f.v.length());
            Entidades.colocar(st, f.ent, new Vector3d(f.p),
                    new Rotation3f((float) Math.asin(f.v.y / l), (float) Math.atan2(-f.v.x, -f.v.z), 0f));
            if (f.vida <= 0) {
                Entidades.quitar(f.ent);
                it.remove();
                Efectos.fx(j.mundo, Jefe.P_EXPLOSION, f.p, 1.6f);
                Aros.a3(j, Jefe.S_EXPLOSION, f.p, 0.6f, (float) r.nextDouble(0.9, 1.15));
            }
        }
    }

    void despejar(Store<EntityStore> st) {
        for (Tiro t : new ArrayList<>(vivos)) {
            Efectos.fx(j.mundo, Jefe.P_BOCA, mundo(t), 1.3f);
            borrar(t);
        }
        quitarMarcas();
        int vuelven = propios.size();
        for (Propio c : propios) {
            Entidades.quitar(c.ent);
        }
        propios.clear();
        for (int i = 0; i < vuelven; i++) {
            guardar(st);
        }
    }

    void quitarMarcas() {
        for (Marca m : marcas) {
            Entidades.quitar(m.ent);
        }
        marcas.clear();
    }

    private void borrar(Tiro t) {
        Entidades.quitar(t.ent);
        Entidades.quitar(t.marca);
        t.marca = null;
        vivos.remove(t);
    }

    void quitar() {
        for (Tiro t : new ArrayList<>(vivos)) {
            borrar(t);
        }
        quitarMarcas();
        for (Propio c : propios) {
            Entidades.quitar(c.ent);
        }
        propios.clear();
        for (Entidades.Ent e : arsenal) {
            Entidades.quitar(e);
        }
        arsenal.clear();
        guardados = 0;
        for (Fuego f : fuegos) {
            Entidades.quitar(f.ent);
        }
        fuegos.clear();
    }
}
