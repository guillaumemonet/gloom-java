package gloom.engine;

/**
 * Générateur aléatoire additif du jeu (suite de Fibonacci retardée, retards 24 et 55, sur des mots).
 * Le jeu en a deux, indépendants : {@link #MAIN} pour la logique, {@link #FX} pour les effets d'écran.
 */
public final class Rng {

    public static final Rng MAIN = new Rng();
    public static final Rng FX = new Rng();

    private final int[] table = new int[55];
    private int j, k;

    /** Remplit la table à partir d'une graine de 16 bits. */
    public void seed(int s) {
        int v = s & 0xffff;
        for (int i = 0; i < 55; i++) {
            table[i] = v;
            v = (v * 0x1efd + 0xdff) & 0xffff;
        }
        k = 55;
        j = 24;
    }

    /** Empreinte de l'état (vérification du jeu à deux : les deux machines doivent l'avoir égale). */
    public int state() {
        int h = j * 31 + k;
        for (int v : table) h = h * 31 + v;
        return h;
    }

    /** Mot aléatoire 0..65535. */
    public int nextWord() {
        int v = table[--j];
        if (j == 0) j = 55;
        --k;
        v = (v + table[k]) & 0xffff;
        table[k] = v;
        if (k == 0) k = 55;
        return v;
    }

    /** Nombre aléatoire 0..n-1 (n sur 16 bits), par mise à l'échelle. */
    public int below(int n) {
        return ((n & 0xffff) * nextWord()) >>> 16;
    }
}
