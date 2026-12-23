package gloom.res;

/**
 * Image d'histoire ou de titre : en-tête (largeur, hauteur, plans), lignes planaires compressées
 * ByteRun1, et palette séparée (4 octets par couleur, le mot fort donne $0RGB).
 */
public final class Picture {

    public final int width, height, depth;
    /** Pixels $0RGB, ligne par ligne. */
    public final int[] rgb;

    private Picture(int width, int height, int depth, int[] rgb) {
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.rgb = rgb;
    }

    public static Picture decode(byte[] img, byte[] pal) {
        int w = u16(img, 0), h = u16(img, 2), depth = u16(img, 4);
        if (h > 240) h = 240;
        int p = 12;
        int byteW = w >> 3, stride = 40;
        byte[] planar = new byte[stride * depth * h];
        int line = 0;
        for (int row = 0; row < h; row++) {
            for (int pl = 0; pl < depth; pl++) {
                int q = line;
                int left = byteW;
                while (left > 0) {
                    int c = b(img, p++);
                    if (c >= 0) {
                        left -= c + 1;
                        for (int i = 0; i <= c; i++) put(planar, q++, b(img, p++));
                    } else {
                        if (c == -128) continue;
                        c = -c;
                        left -= c + 1;
                        int v = b(img, p++);
                        for (int i = 0; i <= c; i++) put(planar, q++, v);
                    }
                }
                line += stride;
            }
        }
        int[] out = new int[w * h];
        int rowBytes = stride * depth;
        for (int y = 0; y < h; y++) {
            int rowBase = y * rowBytes;
            for (int x = 0; x < w; x++) {
                int byteIdx = x >> 3, bit = 7 - (x & 7), idx = 0;
                for (int pl = 0; pl < depth; pl++) {
                    int o = rowBase + pl * stride + byteIdx;
                    int v = o < planar.length ? planar[o] & 0xff : 0;
                    idx |= ((v >> bit) & 1) << pl;
                }
                out[y * w + x] = u16(pal, idx * 4) & 0x0fff;
            }
        }
        return new Picture(w, h, depth, out);
    }

    /** Copie l'image, mise à l'échelle, dans {@code fb}. */
    public void blitTo(int[] fb, int fbW, int fbH) {
        for (int y = 0; y < fbH; y++) {
            int sy = y * height / fbH;
            for (int x = 0; x < fbW; x++) fb[y * fbW + x] = rgb[sy * width + x * width / fbW];
        }
    }

    /** $0RGB → 0xRRGGBB. */
    public static int rgb24(int rgb12) {
        int r = ((rgb12 >> 8) & 15) * 17, g = ((rgb12 >> 4) & 15) * 17, bl = (rgb12 & 15) * 17;
        return (r << 16) | (g << 8) | bl;
    }

    private static void put(byte[] a, int i, int v) {
        if (i >= 0 && i < a.length) a[i] = (byte) v;
    }

    private static int b(byte[] a, int i) {
        return i < a.length ? a[i] : 0;
    }

    private static int u16(byte[] a, int i) {
        return i + 1 < a.length ? ((a[i] & 0xff) << 8) | (a[i + 1] & 0xff) : 0;
    }
}
