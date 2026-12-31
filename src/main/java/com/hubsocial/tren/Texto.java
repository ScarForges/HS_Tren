package com.hubsocial.tren;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Texto {
    private Texto() {
    }

    static final String DIR = "Items/HS_Tren/Bocadillo";
    static double UPB = 64, P = 0.75, Q = 0.5, Y_PLACA = 9.5;
    static int LIM = 96, LIM_N = 24, PASO = 13, LINEAS = 3, ANCHO_T = 204, PICO_T = 9, ESPACIO = 2;
    static int TAB_LIM_SALTAR = 56, TAB_LIM_SEGUIR = 28;
    static final Map<Integer, Integer> ANCHO = new HashMap<>();
    static final Set<Integer> NOMBRE = new HashSet<>();
    static volatile boolean cargada;
    static volatile String origen = "sin tabla";

    static synchronized void cargar() {
        if (cargada) {
            return;
        }
        cargada = true;
        try (InputStream in = Texto.class.getResourceAsStream("/hstren/bocadillo.tsv")) {
            if (in == null) {
                origen = "FALTA /hstren/bocadillo.tsv";
                return;
            }
            BufferedReader b = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            int nl = 0;
            for (String l; (l = b.readLine()) != null; ) {
                if (l.startsWith("#")) {
                    cabecera(l);
                    continue;
                }
                if (l.isBlank()) {
                    continue;
                }
                String[] p = l.split("\t");
                int cp = Integer.parseInt(p[0].trim(), 16);
                ANCHO.put(cp, Integer.parseInt(p[1].trim()));
                if (p.length > 2 && p[2].contains("N")) {
                    NOMBRE.add(cp);
                }
                nl++;
            }
            origen = nl + " glifos";
        } catch (Throwable t) {
            origen = "tabla ilegible: " + t;
        }
    }

    private static final Pattern KV = Pattern.compile("([A-Z_]+)=(-?[0-9.]+)");
    private static final Pattern TAB = Pattern.compile("TAB_LIM saltar=(\\d+) seguir=(\\d+)");

    private static void cabecera(String l) {
        Matcher t = TAB.matcher(l);
        if (t.find()) {
            TAB_LIM_SALTAR = Integer.parseInt(t.group(1));
            TAB_LIM_SEGUIR = Integer.parseInt(t.group(2));
            return;
        }
        if (!l.contains("UPB=")) {
            return;
        }
        Matcher m = KV.matcher(l);
        while (m.find()) {
            String k = m.group(1);
            String v = m.group(2);
            switch (k) {
                case "UPB" -> UPB = Double.parseDouble(v);
                case "P" -> P = Double.parseDouble(v);
                case "Q" -> Q = Double.parseDouble(v);
                case "Y_PLACA" -> Y_PLACA = Double.parseDouble(v);
                case "LIM" -> LIM = Integer.parseInt(v);
                case "LIM_N" -> LIM_N = Integer.parseInt(v);
                case "PASO" -> PASO = Integer.parseInt(v);
                case "LINEAS" -> LINEAS = Integer.parseInt(v);
                case "ANCHO_T" -> ANCHO_T = Integer.parseInt(v);
                case "PICO_T" -> PICO_T = Integer.parseInt(v);
                case "ESPACIO" -> ESPACIO = Integer.parseInt(v);
                default -> {
                }
            }
        }
    }

    static boolean tiene(int cp) {
        cargar();
        return ANCHO.containsKey(cp);
    }

    static int anchoG(int cp) {
        cargar();
        return ANCHO.getOrDefault(cp, 4);
    }

    public static int medir(String s) {
        int w = 0;
        for (int k = 0; k < s.length(); k++) {
            char c = s.charAt(k);
            w += c == ' ' ? ESPACIO : anchoG(c) + 1;
        }
        return Math.max(0, w - 1);
    }

    private static boolean soloSignos(String p) {
        for (int k = 0; k < p.length(); k++) {
            if (":;!?»".indexOf(p.charAt(k)) < 0) {
                return false;
            }
        }
        return true;
    }

    static String glifos(String s) {
        if (s == null || s.isEmpty()) {
            return s;
        }
        cargar();
        if (ANCHO.isEmpty()) {
            return s;
        }
        StringBuilder sb = null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\n' || ANCHO.containsKey((int) c)) {
                if (sb != null) {
                    sb.append(c);
                }
                continue;
            }
            if (sb == null) {
                sb = new StringBuilder(s.length() + 8).append(s, 0, i);
            }
            sb.append(sustituto(c));
        }
        return sb == null ? s : sb.toString();
    }

    private static String sustituto(char c) {
        switch (c) {
            case '‘', '’', '‚', '‛', '′', '´', '`':
                return "'";
            case '“', '”', '„', '‟', '″':
                return "\"";
            case '…':
                return "...";
            case '‐', '‑', '‒', '–', '—', '―', '−':
                return "-";
            case '‹':
                return "<";
            case '›':
                return ">";
            case ' ', ' ', ' ', ' ':
                return " ";
            case 'Æ':
                return "AE";
            case 'æ':
                return "ae";
            case 'Ø':
                return "O";
            case 'ø':
                return "o";
            case 'Ð':
                return "D";
            case 'ð':
                return "d";
            case 'Þ':
                return "Th";
            case 'þ':
                return "th";
            case 'Ł':
                return "L";
            case 'ł':
                return "l";
            default:
                break;
        }
        String d = java.text.Normalizer.normalize(String.valueOf(c), java.text.Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < d.length(); k++) {
            char x = d.charAt(k);
            if (ANCHO.containsKey((int) x)) {
                b.append(x);
            }
        }
        return b.length() > 0 ? b.toString() : String.valueOf(c);
    }

    public static List<String> palabras(String texto) {
        texto = glifos(texto);
        List<String> out = new ArrayList<>();
        boolean pega = false;
        for (String p : texto.split(" ", -1)) {
            if (p.isEmpty()) {
                continue;
            }
            if (p.equals("\n")) {
                out.add(p);
                pega = false;
                continue;
            }
            if (!out.isEmpty() && (pega || soloSignos(p))) {
                out.set(out.size() - 1, out.get(out.size() - 1) + " " + p);
            } else {
                out.add(p);
            }
            pega = p.equals("«");
        }
        return out;
    }

    static List<List<Integer>> voraz(List<String> pal, int tope) {
        List<List<Integer>> lineas = new ArrayList<>();
        List<Integer> cur = new ArrayList<>();
        String curS = "";
        for (int k = 0; k < pal.size(); k++) {
            String p = pal.get(k);
            String c = curS.isEmpty() ? p : curS + " " + p;
            if (medir(c) <= tope || curS.isEmpty()) {
                curS = c;
                cur.add(k);
            } else {
                lineas.add(cur);
                cur = new ArrayList<>();
                cur.add(k);
                curS = p;
            }
        }
        if (!curS.isEmpty()) {
            lineas.add(cur);
        }
        return lineas;
    }

    static List<List<Integer>> partirIdx(List<String> pal) {
        int tope = 2 * LIM;
        if (pal.isEmpty()) {
            return new ArrayList<>();
        }
        int salto = pal.indexOf("\n");
        if (salto >= 0) {
            List<List<Integer>> todo = new ArrayList<>(partirIdx(pal.subList(0, salto)));
            for (List<Integer> l : partirIdx(pal.subList(salto + 1, pal.size()))) {
                List<Integer> m = new ArrayList<>();
                for (int k : l) {
                    m.add(k + salto + 1);
                }
                todo.add(m);
            }
            return todo;
        }
        int n = voraz(pal, tope).size();
        int lo = 0;
        for (String p : pal) {
            lo = Math.max(lo, medir(p));
        }
        int hi = tope;
        while (lo < hi) {
            int m = (lo + hi) / 2;
            if (voraz(pal, m).size() <= n) {
                hi = m;
            } else {
                lo = m + 1;
            }
        }
        return voraz(pal, lo);
    }

    public static List<String> partir(String texto) {
        List<String> pal = palabras(texto);
        List<String> out = new ArrayList<>();
        for (List<Integer> l : partirIdx(pal)) {
            out.add(unir(pal, l));
        }
        return out;
    }

    private static String unir(List<String> pal, List<Integer> l) {
        StringBuilder sb = new StringBuilder();
        for (int k : l) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(pal.get(k));
        }
        return sb.toString();
    }

    public static List<int[]> maquetar(String linea) {
        List<int[]> out = new ArrayList<>();
        int pen = -(medir(linea) / 2);
        for (int k = 0; k < linea.length(); k++) {
            char c = linea.charAt(k);
            if (c == ' ') {
                pen += 2;
                continue;
            }
            out.add(new int[]{c, pen, k});
            pen += anchoG(c) + 1;
        }
        return out;
    }

    public static int lineasSinTope(String texto) {
        return (texto == null || texto.isEmpty()) ? 1 : Math.max(1, partirIdx(palabras(texto)).size());
    }

    public static int lineas(String texto) {
        int n = (texto == null || texto.isEmpty()) ? 1 : partirIdx(palabras(texto)).size();
        return Math.max(1, Math.min(LINEAS, n));
    }

    public static int visibles(String texto, int hasta) {
        if (texto == null || hasta <= 0) {
            return 0;
        }
        if (hasta >= texto.length()) {
            return palabras(texto).size();
        }
        String pre = texto.substring(0, hasta);
        if (texto.charAt(hasta) != ' ') {
            int sp = pre.lastIndexOf(' ');
            pre = sp < 0 ? "" : pre.substring(0, sp);
        }
        return palabras(pre).size();
    }

    public static List<String[]> piezas(String texto, int visibles, String nombre, String saltar, String seguir) {
        cargar();
        List<String[]> out = new ArrayList<>();
        List<String> pal = (texto == null || texto.isEmpty()) ? new ArrayList<>() : palabras(texto);
        List<List<Integer>> lin = pal.isEmpty() ? new ArrayList<>() : partirIdx(pal);
        int n = Math.max(1, Math.min(LINEAS, lin.isEmpty() ? 1 : lin.size()));
        out.add(new String[]{String.format("%s/P/Placa%d.blockymodel", DIR, n), String.format("%s/Placa_%d.png", DIR, n)});
        for (int k = 0; k < lin.size() && k < LINEAS; k++) {
            int r = n - 1 - k;
            List<Integer> idx = lin.get(k);
            String linea = unir(pal, idx);
            int[] palDe = new int[linea.length()];
            int pos = 0;
            for (int q = 0; q < idx.size(); q++) {
                if (q > 0) {
                    palDe[pos++] = idx.get(q - 1);
                }
                String w = pal.get(idx.get(q));
                for (int z = 0; z < w.length(); z++) {
                    palDe[pos++] = idx.get(q);
                }
            }
            for (int[] g : maquetar(linea)) {
                if (visibles >= 0 && palDe[g[2]] >= visibles) {
                    continue;
                }
                int i = g[1] + LIM;
                if (i >= 0 && i < 2 * LIM && tiene(g[0])) {
                    out.add(new String[]{String.format("%s/H/T%d%03d.blockymodel", DIR, r, i), String.format("%s/T/%04X.png", DIR, g[0])});
                }
            }
        }
        if (nombre != null) {
            for (int[] g : maquetar(nombre)) {
                int i = g[1] + LIM_N;
                if (i >= 0 && i < 2 * LIM_N && g[0] < 0x80 && NOMBRE.contains(g[0])) {
                    out.add(new String[]{String.format("%s/H/N%d%02d.blockymodel", DIR, n, i), String.format("%s/N/%04X.png", DIR, g[0])});
                }
            }
        }
        pista(out, "L", TAB_LIM_SALTAR, saltar);
        pista(out, "R", TAB_LIM_SEGUIR, seguir);
        return out;
    }

    private static void pista(List<String[]> out, String le, int lim, String txt) {
        if (txt == null || txt.isEmpty()) {
            return;
        }
        txt = glifos(txt);
        out.add(new String[]{String.format("%s/P/Tab%s.blockymodel", DIR, le), String.format("%s/Tab_%s.png", DIR, le)});
        for (int[] g : maquetar(txt)) {
            int i = g[1] + lim;
            if (i >= 0 && i < 2 * lim && tiene(g[0])) {
                out.add(new String[]{String.format("%s/H/S%s%03d.blockymodel", DIR, le, i), String.format("%s/S/%04X.png", DIR, g[0])});
            }
        }
    }

    static int altoT(int n) {
        return PASO * n + 16;
    }
}
