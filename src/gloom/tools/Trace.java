package gloom.tools;

import gloom.Assets;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.zip.CRC32;

/**
 * Traces de non-régression du moteur : chaque niveau du script est joué avec des entrées
 * pseudo-aléatoires reproductibles (graine fixe), et chaque image donne une ligne de CRC (image
 * affichée, objets, sang, gore, zones, état du joueur).
 *
 * <ul>
 *   <li>{@code -Dtrace.record=dossier} : écrit les traces de référence ;</li>
 *   <li>{@code -Dtrace.check=dossier} : rejoue et compare, s'arrête à la première image qui
 *       diverge en affichant le détail de la composante fautive.</li>
 * </ul>
 * {@code -Dtrace.ticks=N} (1200 par défaut), {@code -Dtrace.only=nom_de_carte},
 * {@code -Dtrace.continue=true}.
 */
public final class Trace {

    /** Ce qu'un moteur doit exposer pour être tracé. */
    public interface Engine {
        void init(int w, int h, String map, String tile);
        void input(int joyx, int joyy, int joyb, int joys);
        void tick();
        void render();
        /** Image affichée : w*h valeurs 16 bits ($0RGB, bit 15 éventuel). */
        int pixel(int i);
        /** Composantes d'état, dans un ordre fixe, sous forme de texte lisible. */
        String objects();
        String blood();
        String gore();
        String zones();
        String player();
    }

    static final String[] PARTS = {"fb", "objects", "blood", "gore", "zones", "player"};

    /** {@code -Dtrace.continue=true} : après une divergence, joue le niveau jusqu'au bout et compte les images qui diffèrent, par composante. */
    private static final boolean CONTINUE = Boolean.getBoolean("trace.continue");

    public static void main(String[] args) throws Exception {
        String rec = System.getProperty("trace.record");
        String chk = System.getProperty("trace.check");
        int ticks = Integer.getInteger("trace.ticks", 1200);
        String only = System.getProperty("trace.only");
        Engine engine = newEngine();
        int w = 320, h = 240;
        List<String[]> levels = levels();
        int fails = 0;
        for (String[] lv : levels) {
            String map = lv[0], tile = lv[1];
            if (only != null && !only.equals(map)) continue;
            engine.init(w, h, map, tile);
            Random rnd = new Random(map.hashCode() + Long.getLong("trace.seed", 0L));
            List<String> lines = new ArrayList<>();
            List<String> ref = chk != null ? Files.readAllLines(Path.of(chk, map + ".trace")) : null;
            int[] in = new int[4];
            int hold = 0;
            boolean failed = false;
            int[] diffs = new int[PARTS.length];
            for (int t = 0; t < ticks; t++) {
                if (hold-- <= 0) {                       // nouvelle action tenue 8..40 images
                    hold = 8 + rnd.nextInt(33);
                    in[0] = rnd.nextInt(3) - 1;          // tourner
                    in[1] = rnd.nextInt(4) == 0 ? 1 : (rnd.nextInt(3) == 0 ? 0 : -1); // surtout avancer
                    in[3] = rnd.nextInt(5) == 0 ? -1 : 0; // pas de côté
                }
                int fire = rnd.nextInt(3) == 0 ? -1 : 0;
                engine.input(in[0], in[1], fire, in[3]);
                engine.tick();
                engine.render();
                String[] parts = parts(engine, w * h);
                StringBuilder line = new StringBuilder().append(t);
                for (String p : parts) line.append(' ').append(crc(p));
                lines.add(line.toString());
                if (ref != null && failed && CONTINUE) {
                    String[] e = (t < ref.size() ? ref.get(t) : "").split(" "), g = line.toString().split(" ");
                    for (int k = 1; k < g.length; k++) if (k >= e.length || !e[k].equals(g[k])) diffs[k - 1]++;
                } else if (ref != null && !failed) {
                    String exp = t < ref.size() ? ref.get(t) : "";
                    if (!exp.equals(line.toString())) {
                        failed = true;
                        fails++;
                        System.out.println("[trace] " + map + " : divergence à l'image " + t);
                        String[] e = exp.split(" "), g = line.toString().split(" ");
                        for (int k = 1; k < g.length; k++) {
                            if (k >= e.length || !e[k].equals(g[k])) {
                                diffs[k - 1]++;
                                System.out.println("  composante " + PARTS[k - 1] + " :");
                                String d = parts[k - 1];
                                System.out.println("  " + (d.length() > 4000 ? d.substring(0, 4000) + "…" : d));
                            }
                        }
                        if (!CONTINUE) break;
                    }
                }
            }
            if (failed && CONTINUE) {
                StringBuilder sb = new StringBuilder("  images divergentes :");
                for (int k = 0; k < PARTS.length; k++) if (diffs[k] > 0) sb.append(' ').append(PARTS[k]).append('=').append(diffs[k]);
                System.out.println(sb);
            }
            if (rec != null) {
                Path dir = Path.of(rec);
                Files.createDirectories(dir);
                Files.write(dir.resolve(map + ".trace"), lines, StandardCharsets.US_ASCII);
                if (Boolean.getBoolean("trace.dump")) dump(engine, dir.resolve(map + ".last.txt"), w * h);
                System.out.println("[trace] " + map + " : " + lines.size() + " images enregistrées");
            } else if (ref != null && !failed) {
                System.out.println("[trace] " + map + " : identique (" + ticks + " images)");
            }
        }
        if (chk != null) System.out.println(fails == 0 ? "TOUT OK" : "ÉCHEC : " + fails + " niveau(x) divergent(s)");
        System.exit(fails == 0 ? 0 : 1);
    }

    static String[] parts(Engine e, int n) {
        StringBuilder fb = new StringBuilder(n * 5);
        for (int i = 0; i < n; i++) fb.append(Integer.toHexString(e.pixel(i))).append(',');
        return new String[]{fb.toString(), e.objects(), e.blood(), e.gore(), e.zones(), e.player()};
    }

    private static void dump(Engine e, Path f, int n) throws IOException {
        String[] p = parts(e, n);
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(f))) {
            for (int k = 1; k < p.length; k++) w.println(PARTS[k] + ": " + p[k]);
        }
    }

    static String crc(String s) {
        CRC32 c = new CRC32();
        c.update(s.getBytes(StandardCharsets.ISO_8859_1));
        return String.format("%08x", c.getValue());
    }

    private static Engine newEngine() throws Exception {
        String cls = System.getProperty("trace.engine", "gloom.tools.TraceNative");
        return (Engine) Class.forName(cls).getDeclaredConstructor().newInstance();
    }

    /** Les niveaux du script (misc/script) avec leur tuile sol/plafond, dans l'ordre de la partie. */
    static List<String[]> levels() throws IOException {
        byte[] s = Assets.read("misc/script");
        String text = new String(s, StandardCharsets.ISO_8859_1);
        List<String[]> out = new ArrayList<>();
        String tile = "1";
        for (String line : text.split("\n")) {
            String l = line.trim();
            if (l.length() < 5) continue;
            String cmd = l.substring(0, 4).toLowerCase(java.util.Locale.ROOT);
            String arg = l.substring(5).trim();
            if (cmd.equals("tile")) tile = arg;
            else if (cmd.equals("play") && out.stream().noneMatch(x -> x[0].equals(arg))) out.add(new String[]{arg, tile});
        }
        return out;
    }
}
