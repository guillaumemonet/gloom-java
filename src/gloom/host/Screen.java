package gloom.host;

/** L'image affichée : {@code width × height} mots $0RGB, partagée par la vue, les menus et l'histoire. */
public final class Screen {

    public static int[] fb = new int[0];
    public static int width, height;

    private Screen() {
    }

    /** Nouvelle image noire de {@code w × h}. */
    public static int[] setup(int w, int h) {
        width = w;
        height = h;
        fb = new int[w * h];
        return fb;
    }

    public static void clear() {
        java.util.Arrays.fill(fb, 0);
    }
}
