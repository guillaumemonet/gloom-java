package gloom.res;

import gloom.Assets;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Tables précalculées du jeu, incluses à la compilation dans l'exécutable d'origine
 * ({@code src/gloom/data/incbin}) : sinus/cosinus, rayons par colonne, racines carrées, arc tangente,
 * ordre de parcours de la grille.
 *
 * <p>Les tables d'angles donnent, pour chaque angle, quatre mots {@code (c, s, -s, c)} au format
 * 1.15 : {@code rot(a, 0..3)}.</p>
 */
public final class Tables {

    /** 256 angles × 4 mots. */
    public static final short[] CAMROTS = words("camrots.bin");
    /** 1024 angles × 4 mots (polygones tournants). */
    public static final short[] CAMROTS2 = words("camrots2.bin");
    /** Rayons par colonne d'écran, focale 64 (gloom.s) : 320 colonnes × 4 mots, colonne 0 = -160. */
    public static final short[] CASTROTS64 = words("castrots64.bin");
    /** Rayons par colonne d'écran, focale 128 (gloom2.s). */
    public static final short[] CASTROTS128 = words("castrots128.bin");
    /** Racines carrées (mots). */
    public static final short[] SQR = words("sqr.bin");
    /** Arc tangente, 512 mots. */
    public static final short[] ARC = words("arc.bin");
    /** Ordre de parcours des cellules autour de la caméra : paires (dx, dz). */
    public static final short[] GRIDOFFS = words("gridoffs4.bin");

    private Tables() {
    }

    /** Mot {@code i} (0..3) de l'entrée {@code a} (0..255) de {@link #CAMROTS}. */
    public static int rot(int a, int i) {
        return CAMROTS[(a & 255) * 4 + i];
    }

    /** Sinus de l'angle (mot 1 de camrots), 1.15. */
    public static int sin(int a) {
        return CAMROTS[(a & 255) * 4 + 1];
    }

    /** Cosinus (mot 3 de camrots), 1.15. */
    public static int cos(int a) {
        return CAMROTS[(a & 255) * 4 + 3];
    }

    /**
     * Angle 0..255 du vecteur (x, y), par octants et table d'arc tangente (calcangle).
     */
    public static int angle(int x, int y) {
        int oct = 0;
        x = (short) x;
        y = (short) y;
        if (y < 0) { oct = 16; y = (short) -y; }
        if (x < 0) { oct ^= 8; x = (short) -x; }
        int a;
        if (x == y) {
            a = 0x2000;
        } else {
            if (x > y) { oct ^= 4; int t = x; x = y; y = t; }
            if (y == 0) {
                a = 0;
            } else {
                int q = gloom.engine.Fixed.divu(x << 16, y) & 0xffff;
                a = ARC[((q >>> 6) & 1022) >> 1] & 0xffff;
            }
        }
        // octants : (masque xor, base) pour chaque cas, cf. .oct
        int[] o = OCT;
        int base = o[oct >> 1], mask = o[(oct >> 1) + 1];
        a = (a ^ mask) & 0xffff;
        return ((base + a) & 0xffff) >>> 8;
    }

    private static final int[] OCT = {0, 0, 0x4000, 0xffff, 0, 0xffff, 0xc000, 0,
                                      0x8000, 0xffff, 0x4000, 0, 0x8000, 0, 0xc000, 0xffff};

    /** Sens (+1/-1) du plus court chemin de l'angle {@code from} vers l'angle {@code to}. */
    public static int turnSign(int to, int from) {
        int d = (short) ((from & 255) - (to & 255));
        if (d >= 0) return d >= 128 ? -1 : 1;
        return d > -128 ? -1 : 1;
    }

    static short[] words(String name) {
        try {
            byte[] b = Assets.read(name);
            short[] s = new short[b.length / 2];
            for (int i = 0; i < s.length; i++) s[i] = (short) (((b[2 * i] & 0xff) << 8) | (b[2 * i + 1] & 0xff));
            return s;
        } catch (IOException e) {
            throw new UncheckedIOException("table introuvable : " + name, e);
        }
    }
}
