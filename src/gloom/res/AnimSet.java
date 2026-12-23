package gloom.res;

/**
 * Fichier d'animation d'objet (sprites des monstres, du joueur, des bonus, balles, étincelles, morceaux).
 *
 * <p>Format : {@code rotshft.w frames.w maxw.w maxh.w pal.l} puis {@code frames << rotshft} décalages
 * (longs) vers les images ; chaque image : {@code xhandle.w yhandle.w largeur.w hauteur.w} puis les
 * pixels colonne par colonne (index de couleur, 0 = transparent). La palette ({@code pal}) :
 * {@code n.w} puis {@code n} couleurs $0RGB (bit 15 = couleur inutilisée).</p>
 */
public final class AnimSet {

    /** Une image : point d'accroche, taille, pixels en colonnes ({@code px(col * h + ligne)}). */
    public static final class Frame {
        public final int xhandle, yhandle, w, h;
        /** Fichier entier, et début des pixels de l'image dans ce fichier. */
        public final byte[] data;
        public final int off;

        Frame(int xhandle, int yhandle, int w, int h, byte[] data, int off) {
            this.xhandle = xhandle;
            this.yhandle = yhandle;
            this.w = w;
            this.h = h;
            this.data = data;
            this.off = off;
        }

        /** Octet du pixel d'indice {@code i} (lu dans le fichier, comme l'original ; 0 au-delà). */
        public int px(int i) {
            int o = off + i;
            return o >= 0 && o < data.length ? data[o] & 0xff : 0;
        }
    }

    public final int rotshft, frames, maxw, maxh;
    /** Palette propre au fichier : nombre de couleurs puis couleurs ($0RGB, bit 15 = inutilisée). */
    public final short[] palette;
    /** Les images, {@code frames << rotshft}. */
    public final Frame[] frame;

    public AnimSet(byte[] b) {
        rotshft = s16(b, 0);
        frames = s16(b, 2);
        maxw = s16(b, 4);
        maxh = s16(b, 6);
        int pal = s32(b, 8);
        int n = frames << rotshft;
        frame = new Frame[n];
        for (int i = 0; i < n; i++) {
            int o = s32(b, 12 + i * 4);
            int w = s16(b, o + 4), h = s16(b, o + 6);
            frame[i] = new Frame(s16(b, o), s16(b, o + 2), w, h, b, o + 8);
        }
        int nc = s16(b, pal) & 0xffff;
        palette = new short[nc + 1];
        palette[0] = (short) nc;
        for (int c = 0; c < nc; c++) palette[c + 1] = (short) s16(b, pal + 2 + c * 2);
    }

    static int s16(byte[] b, int o) {
        return (short) (((b[o] & 0xff) << 8) | (b[o + 1] & 0xff));
    }

    static int s32(byte[] b, int o) {
        return ((b[o] & 0xff) << 24) | ((b[o + 1] & 0xff) << 16) | ((b[o + 2] & 0xff) << 8) | (b[o + 3] & 0xff);
    }
}
