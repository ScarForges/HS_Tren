package com.hubsocial.tren.gancho;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

final class MejorasTren {
    record Rama(String id, String nombre, String modelo, boolean activa, List<Mejoras.Nivel> niveles, int[] desde) {
        int maximo() {
            return niveles.size() - 1;
        }

        int desdeNivel(int n) {
            return desde == null || n < 1 || n > desde.length ? 0 : desde[n - 1];
        }
    }

    private static Mejoras.Material palos(int n) {
        return new Mejoras.Material("Ingredient_Stick", n, Mejoras.PALO);
    }

    private static Mejoras.Material piedra(int n) {
        return new Mejoras.Material("Rubble_Stone", n, Mejoras.ROCA);
    }

    private static Mejoras.Material railes(int n) {
        return new Mejoras.Material("Rail", n, Mejoras.RAIL);
    }

    private static Mejoras.Material barra(String metal, int n) {
        return new Mejoras.Material("Ingredient_Bar_" + metal, n, Mejoras.LINGOTE);
    }

    private static Mejoras.Nivel nv(String nombre, Mejoras.Material... c) {
        return new Mejoras.Nivel(nombre, List.of(c), 1, 1, 1);
    }

    private static final Mejoras.Nivel BASE = new Mejoras.Nivel("base", List.of(), 1, 1, 1);

    static final Rama MOTOR = new Rama("motor", "Motor", Mejoras.RAIL, true, List.of(BASE,
            nv("turbo de 7 segundos", palos(5)),
            nv("turbo de 8 segundos", palos(8), piedra(4)),
            nv("turbo de 9 segundos", piedra(8), barra("Copper", 2)),
            nv("turbo de 10 segundos", piedra(10), barra("Iron", 2)),
            nv("turbo de 11 segundos", barra("Silver", 2), barra("Gold", 1))), new int[]{0, 1, 2, 3, 4});
    static final Rama CALDERA = new Rama("caldera", "Caldera", Mejoras.PALO, true, List.of(BASE,
            nv("la chimenea escupe cajas", palos(4), piedra(4)),
            nv("la chimenea escupe 2 cajas", palos(8), piedra(6)),
            nv("la chimenea escupe 3 cajas", piedra(10), barra("Copper", 2)),
            nv("la chimenea escupe 4 cajas", barra("Iron", 2), barra("Silver", 2))), new int[]{0, 1, 3, 4});
    static final Rama CARGA = new Rama("carga", "Carga", Mejoras.CAJA, false, List.of(BASE,
            nv("cofre y montones que revientan", palos(8), piedra(4)),
            nv("cofre grande y más reventones", piedra(8), barra("Copper", 2)),
            nv("dos cofres y reventones a lo loco", barra("Iron", 3), barra("Silver", 1))), new int[]{1, 2, 4});
    static final Rama GRUA = new Rama("grua", "Grua", Mejoras.GANCHO, true, List.of(BASE,
            nv("vagón con grúa automática", palos(8), piedra(6)),
            nv("grúa con ráfaga de 2 tirones", piedra(8), barra("Copper", 3)),
            nv("grúa con ráfaga de 3 tirones", barra("Iron", 3), barra("Silver", 2))), new int[]{1, 2, 4});
    static final Rama MIRADOR = new Rama("mirador", "Mirador", Mejoras.MIRADOR, false, List.of(BASE,
            nv("vetas de oro que dan x5", palos(12), piedra(10), railes(2)),
            nv("más vetas de oro", piedra(16), barra("Copper", 3)),
            nv("vetas de oro que dan x8", piedra(16), barra("Iron", 3), barra("Silver", 2))), new int[]{0, 3, 4});
    static final Rama BLINDAJE = new Rama("blindaje", "Blindaje", Mejoras.LINGOTE, true, List.of(BASE,
            nv("coraza que lanza a 2 enemigos", piedra(6)),
            nv("coraza que lanza a 3 enemigos", palos(4), piedra(10)),
            nv("coraza que lanza a 4 enemigos", piedra(10), barra("Iron", 2)),
            nv("coraza que lanza a 5 enemigos", barra("Silver", 2), barra("Gold", 1)),
            nv("coraza que lanza a 6 enemigos", barra("Gold", 1), barra("Cobalt", 2))), new int[]{1, 1, 3, 4, 5});
    static final Rama VAGONES = new Rama("vagones", "Vagones", Mejoras.RAIL, true, List.of(BASE,
            nv("locomotora y un cañón"),
            nv("vagón de trabajo y 2 cañones"),
            nv("torre de vigía y 3 cañones"),
            nv("vagón de guerra y 4 cañones")), new int[]{0, 1, 2, 3});

    static synchronized boolean vagonDelEncargo(int encargos) {
        int n = nivel(VAGONES);
        if (encargos <= n || n >= VAGONES.maximo()) {
            return false;
        }
        fijar(VAGONES, n + 1);
        return true;
    }
    static final List<Rama> RAMAS = List.of(MOTOR, CALDERA, CARGA, GRUA, MIRADOR, BLINDAJE, VAGONES);

    static final String[] TRAMOS = {"Pradera", "Bosque", "Cañón de cobre", "Tundra de hierro", "Mar de sal", "Abismo rojo", "El Espacio"};
    static volatile int tramo = -1;

    static boolean abierta(Rama r) {
        int t = tramo;
        return r != VAGONES && (t < 0 || r.desdeNivel(nivel(r) + 1) <= t && !sinSitio(r));
    }

    static boolean sinSitio(Rama r) {
        return (r == GRUA || r == BLINDAJE) && nivel(r) == 0 && nivel(VAGONES) < 1;
    }

    static final List<Rama> COMPRABLES = List.of(MOTOR, CALDERA, GRUA, BLINDAJE);

    static int canones() {
        int n = nivel(BLINDAJE);
        return Math.min(n >= 3 ? 2 : n >= 1 ? 1 : 0, nivel(VAGONES));
    }

    static boolean empezada(Rama r) {
        int t = tramo;
        return t < 0 || nivel(r) > 0 || r.desdeNivel(1) <= t;
    }

    static String cuando(Rama r) {
        if (r == VAGONES) {
            return T.r("hsgancho.cuando.encargo");
        }
        int d = r.desdeNivel(nivel(r) + 1);
        if (d <= tramo && sinSitio(r)) {
            return T.r("hsgancho.cuando.noCabe");
        }
        return d < TRAMOS.length ? T.r("hsgancho.cuando.tramo", "n", d + 1, "tramo", T.r("hstren.tramo." + d)) : T.r("hsgancho.cuando.tramoN", "n", d + 1);
    }

    static String ramaT(Rama r) {
        return switch (r.id()) {
            case "motor" -> T.r("hsgancho.rama.motor");
            case "caldera" -> T.r("hsgancho.rama.caldera");
            case "carga" -> T.r("hsgancho.rama.carga");
            case "grua" -> T.r("hsgancho.rama.grua");
            case "mirador" -> T.r("hsgancho.rama.mirador");
            case "blindaje" -> T.r("hsgancho.rama.blindaje");
            case "vagones" -> T.r("hsgancho.rama.vagones");
            default -> Pulido.conTilde(r.nombre());
        };
    }

    static String abiertosEn(int t) {
        StringBuilder sb = new StringBuilder();
        for (Rama r : RAMAS) {
            if (!r.activa() || r == VAGONES) {
                continue;
            }
            for (int n = 1; n <= r.maximo(); n++) {
                if (r.desdeNivel(n) == t) {
                    sb.append(sb.length() == 0 ? "" : ", ").append(ramaT(r)).append(' ').append(n);
                }
            }
        }
        return sb.toString();
    }

    private static final int[] NIVEL = new int[RAMAS.size()];
    private static final int[] PASO = new int[RAMAS.size()];

    static final int PASOS = 5, HITO = 10;
    static final double BONUS_HITO = 0.10, BONUS_NIVEL = 0.02;
    private static final double[] ACUM_COMUN = {0, 0.10, 0.25, 0.45, 0.70, 1}, ACUM_ESCASO = {0, 0, 0, 0.3, 0.6, 1};

    static synchronized int paso(Rama r) {
        return siguiente(r) == null ? 0 : PASO[RAMAS.indexOf(r)];
    }

    static int pasosDe(Rama r) {
        return nivel(r) * PASOS + paso(r);
    }

    private static double avance(Rama r) {
        return nivel(r) + paso(r) / (double) PASOS;
    }

    static List<Mejoras.Material> costePaso(Rama r) {
        return costePaso(r, nivel(r), paso(r));
    }

    static List<Mejoras.Material> costePaso(Rama r, int n, int p) {
        if (n >= r.maximo()) {
            return List.of();
        }
        List<Mejoras.Material> l = new java.util.ArrayList<>();
        for (Mejoras.Material m : r.niveles().get(n + 1).coste()) {
            double[] a = m.item().equals("Ingredient_Stick") || m.item().equals("Rubble_Stone") ? ACUM_COMUN : ACUM_ESCASO;
            int q = (int) (Math.round(m.cantidad() * a[p + 1]) - Math.round(m.cantidad() * a[p]));
            if (q > 0) {
                l.add(new Mejoras.Material(m.item(), q, m.modelo()));
            }
        }
        return l;
    }

    static List<Mejoras.Material> costeRango(Rama r) {
        java.util.Map<String, Mejoras.Material> l = new java.util.LinkedHashMap<>();
        for (int p = paso(r); p < PASOS; p++) {
            for (Mejoras.Material m : costePaso(r, nivel(r), p)) {
                l.merge(m.item(), m, (a, b) -> new Mejoras.Material(a.item(), a.cantidad() + b.cantidad(), a.modelo()));
            }
        }
        return new java.util.ArrayList<>(l.values());
    }

    static String nivelT(Rama r, int n) {
        String c = "hsgancho.nivel." + r.id();
        return switch (r.id()) {
            case "motor" -> T.r(c, "s", Math.round(Inventos.turboDura(n)));
            case "caldera", "grua" -> n == 1 ? T.r(c + ".1") : T.r(c, "n", n);
            case "blindaje" -> n == 1 ? T.r(c + ".1") : n == 3 ? T.r(c + ".3") : T.r(c, "n", n + 1);
            case "carga" -> T.r(c + "." + n);
            case "vagones" -> T.r("hstren.fase." + (n + 1) + ".nombre");
            default -> r.niveles().get(n).nombre();
        };
    }

    static int botinMas(int nivelTren) {
        return (int) Math.round(100 * (multBotin(nivelTren + PASOS) - multBotin(nivelTren)));
    }

    static String botinT(int nivelTren, boolean luego) {
        String a = decT(multBotin(nivelTren));
        return luego ? T.r("hsgancho.botin.sube", "a", a, "b", decT(multBotin(nivelTren + PASOS))) : T.r("hsgancho.botin", "a", a);
    }

    private static String decT(double d) {
        return T.dec(String.format(java.util.Locale.ROOT, "%.2f", d));
    }

    static synchronized boolean darPaso(Rama r, boolean guardar) {
        int i = RAMAS.indexOf(r);
        if (NIVEL[i] >= r.maximo()) {
            return false;
        }
        boolean rango = ++PASO[i] >= PASOS;
        if (rango) {
            PASO[i] = 0;
            NIVEL[i]++;
        }
        if (guardar) {
            guardar();
        }
        return rango;
    }

    static int nivelTren() {
        int n = 0;
        for (Rama r : RAMAS) {
            n += r == CARGA ? 0 : pasosDe(r);
        }
        return n;
    }

    static int nivelTrenMaximo() {
        int n = 0;
        for (Rama r : RAMAS) {
            n += r == CARGA ? 0 : r.maximo() * PASOS;
        }
        return n;
    }

    static double bonusBotin(int nivelTren) {
        return nivelTren * BONUS_NIVEL + nivelTren / HITO * BONUS_HITO;
    }

    static double multBotin(int nivelTren) {
        return 1 + bonusBotin(nivelTren) + Eleccion.bonusBotin();
    }

    static int conBonus(int n) {
        double extra = n * (multBotin(nivelTren()) * Inventos.multBotin - 1);
        int e = (int) extra;
        return n + e + (java.util.concurrent.ThreadLocalRandom.current().nextDouble() < extra - e ? 1 : 0);
    }

    private static volatile Path fichero;

    private MejorasTren() {
    }

    static synchronized int nivel(Rama r) {
        if (r == CARGA) {
            return Math.min(CARGA.maximo(), nivel(GRUA));
        }
        return Math.max(0, Math.min(r.maximo(), NIVEL[RAMAS.indexOf(r)]));
    }

    static Mejoras.Nivel siguiente(Rama r) {
        int n = nivel(r);
        return n >= r.maximo() ? null : r.niveles().get(n + 1);
    }

    static void fijar(Rama r, int n) {
        fijar(r, n, true);
    }

    static synchronized void fijar(Rama r, int n, boolean guardar) {
        NIVEL[RAMAS.indexOf(r)] = Math.max(0, Math.min(r.maximo(), n));
        PASO[RAMAS.indexOf(r)] = 0;
        if (guardar) {
            guardar();
        }
    }

    static double multVelocidad() {
        return (1 + 0.1 * avance(MOTOR) + 0.05 * avance(CALDERA)) * Eleccion.multVelocidad();
    }

    static double multDeposito() {
        double a = avance(CALDERA);
        return (1 + 0.25 * Math.min(1, a) + 0.25 * Math.max(0, Math.min(1, a - 2))) * Eleccion.multDeposito();
    }

    static double multConsumo() {
        double a = avance(CALDERA);
        return (1 - 0.1 * Math.max(0, Math.min(1, a - 1)) - 0.1 * Math.max(0, Math.min(1, a - 3))) * Eleccion.multConsumo();
    }

    static double multBlindaje() {
        return (1 - 0.1 * avance(BLINDAJE)) * Eleccion.multDano();
    }

    static double cadaGrua() {
        double a = avance(GRUA);
        return (a < 1 ? 0 : a < 2 ? 12 - 4 * (a - 1) : a < 3 ? 8 - 2 * (a - 2) : 6) * Eleccion.multGrua();
    }

    static String efecto(Rama r) {
        int n = nivel(r);
        return n == 0 ? "sin mejorar" : r.niveles().get(n).nombre();
    }

    static synchronized void reiniciarTodo() {
        java.util.Arrays.fill(NIVEL, 0);
        java.util.Arrays.fill(PASO, 0);
        guardar();
    }

    static void cargar(Path carpeta) {
        try {
            Files.createDirectories(carpeta);
            fichero = carpeta.resolve("mejoras-tren.properties");
            if (!Files.exists(fichero)) {
                return;
            }
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(fichero)) {
                p.load(in);
            }
            Mejoras.leerPartida(p);
            for (Rama r : RAMAS) {
                try {
                    fijar(r, Integer.parseInt(p.getProperty(r.id(), "0").trim()), false);
                    PASO[RAMAS.indexOf(r)] = Math.max(0, Math.min(PASOS - 1, Integer.parseInt(p.getProperty(r.id() + ".paso", "0").trim())));
                } catch (RuntimeException ignorado) {
                }
            }
        } catch (IOException e) {
            Bloques.aviso("[HS_TrenGancho] No se pudieron leer las mejoras del tren", e);
        }
    }

    private static synchronized void guardar() {
        Path f = fichero;
        if (f == null) {
            return;
        }
        Properties p = new Properties();
        for (Rama r : RAMAS) {
            p.setProperty(r.id(), String.valueOf(NIVEL[RAMAS.indexOf(r)]));
            p.setProperty(r.id() + ".paso", String.valueOf(PASO[RAMAS.indexOf(r)]));
        }
        p.setProperty("partida", String.valueOf(ReinicioMejoras.partida));
        Path tmp = f.resolveSibling("mejoras-tren.properties.tmp");
        try (OutputStream out = Files.newOutputStream(tmp)) {
            p.store(out, "HS_TrenGancho: niveles de la mesa del tren (rama=nivel)");
            out.close();
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Bloques.aviso("[HS_TrenGancho] No se pudieron guardar las mejoras del tren", e);
        }
    }
}
