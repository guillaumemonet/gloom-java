package gloom.engine;

import gloom.res.Tables;

/**
 * Palette globale du niveau et tables d'ombrage.
 *
 * <p>Chaque texture ou sprite chargé ajoute ses couleurs à la palette globale ({@link #addPalette}) et
 * reçoit une table de correspondance qui renumérote ses pixels ({@link #remap}). Les couleurs des
 * armes, du joueur et des bonus sont ajoutées une seule fois, au premier niveau : elles gardent des
 * index fixes. Ensuite {@link #build} calcule 15 versions assombries, puis les versions « flash blanc »
 * et « flash rouge ».</p>
 */
public final class Palettes {

    /** Profondeur maximale ombrée. */
    public static final int MAXZ = 16 << 7;

    static final short[] base = new short[8192], white = new short[8192], red = new short[8192];
    /** Début de chacune des 16 palettes d'ombre (identique pour les trois jeux). */
    static final int[] offs = new int[16];
    /** Fin de la palette de base, fin des couleurs permanentes, fin de la tuile sol/plafond, fin de tout. */
    static int at, from, from2, end;
    /** Correspondance index du fichier → index global de la dernière palette ajoutée. */
    static final byte[] maptable = new byte[256];
    /** Niveau d'ombre (0..15) selon la profondeur. */
    public static final short[] darktable = new short[MAXZ];

    public static final PalSet NORMAL = new PalSet(base), WHITE = new PalSet(white), RED = new PalSet(red);

    private static boolean permanent;

    private Palettes() {
    }

    /** Vrai une fois les couleurs permanentes posées (premier niveau chargé). */
    public static boolean permanentDone() {
        return permanent;
    }

    /** Début des couleurs permanentes : couleur 0 = drapeau $ffff. */
    static void beginPermanent() {
        base[0] = -1;
        at = 1;
    }

    static void endPermanent() {
        from = at;
        permanent = true;
    }

    /** Début des couleurs du niveau (après les permanentes). */
    static void beginLevel() {
        at = from;
    }

    /** Fin des couleurs de la tuile sol/plafond. */
    static void endTile() {
        from2 = at;
    }

    /** Début des couleurs des textures (initmap). */
    static void beginTextures() {
        at = from2;
    }

    /**
     * Ajoute une palette de fichier ({@code pal[0]} = nombre de couleurs, puis les couleurs) à la
     * palette globale et remplit {@link #maptable}.
     */
    static void addPalette(short[] pal) {
        int n = pal[0] & 0xffff;
        maptable[0] = 0;
        for (int k = 249; k <= 255; k++) maptable[k] = (byte) k;
        for (int i = 1; i <= n; i++) {
            int c = pal[i];
            if (c < 0) continue;                               // couleur inutilisée
            int idx = -1;
            for (int j = 0; j < at; j++) {
                if ((base[j] & 0xffff) == (c & 0xffff)) { idx = j; break; }
            }
            if (idx < 0) { base[at] = (short) c; idx = at++; }
            if (idx >= 256) System.err.println("[palette] AVERTISSEMENT >256 couleurs");
            if (i < 256) maptable[i] = (byte) idx;
        }
    }

    /** Renumérote des pixels avec {@link #maptable}. */
    static void remap(byte[] px, int from, int to) {
        for (int i = from; i < to; i++) px[i] = maptable[px[i] & 0xff];
    }

    /** calcpalettes + makepalettes + initdarktable : à appeler quand toutes les couleurs sont posées. */
    static void build() {
        offs[0] = 0;
        int n = at, w = at;
        for (int k = 1; k < 16; k++) {
            offs[k] = w;
            int i = 0;
            do {
                int c = base[i++];
                int r = Math.max(0, ((c & 0xf00) >>> 8) - k);
                int g = Math.max(0, ((c & 0x0f0) >>> 4) - k);
                int b = Math.max(0, (c & 0x00f) - k);
                base[w++] = (short) ((r << 8) | (g << 4) | b | 0x8000);
            } while (i < n);
        }
        end = w;
        grey(white, 0xffff, 0);
        grey(red, 0xff00, 16);
        for (int i = 0, z = MAXZ - 1; z >= 0; i++, z--) {
            int s = Tables.SQR[z * 4] & 0xffff;
            darktable[i] = (short) ((s >>> 3) ^ 15);
        }
    }

    /** Version monochrome (luminosité) de toutes les palettes, masquée (makeapal). */
    private static void grey(short[] dest, int mask, int gamma) {
        int i = 0;
        do {
            int c = base[i];
            int lum = ((c & 0xf00) >>> 8) + ((c & 0x0f0) >>> 4) + (c & 0x00f) + gamma;
            if ((lum & 0xffff) >= 48) lum = 47;
            lum = (lum & 0xffff) / 3;
            dest[i] = (short) (((lum << 8) | (lum << 4) | lum) & mask);
            i++;
        } while (i < end);
    }
}
