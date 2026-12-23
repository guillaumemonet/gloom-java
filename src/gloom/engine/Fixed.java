package gloom.engine;

/**
 * Arithmétique entière du jeu d'origine, regroupée ici parce qu'elle change les trajectoires.
 *
 * <p>Le jeu calcule en mots de 16 bits signés et en virgule fixe 16.16 ; ces opérations reproduisent
 * exactement ses résultats (produit 16×16 sur 32 bits, échange des moitiés, division avec débordement
 * qui laisse l'opérande inchangée…). Aucune mémoire ni registre n'est simulé : ce sont de simples
 * fonctions sur des {@code int}.</p>
 */
public final class Fixed {

    private Fixed() {
    }

    /** Mot de 16 bits signé. */
    public static int w(int v) {
        return (short) v;
    }

    /** Partie entière (mot fort, signé) d'une valeur 16.16. */
    public static int hi(int v) {
        return (short) (v >> 16);
    }

    /** Remplace la partie entière d'une valeur 16.16, en gardant la partie fractionnaire. */
    public static int setHi(int v, int high) {
        return (high << 16) | (v & 0xffff);
    }

    /** Remplace le mot faible d'un entier 32 bits, en gardant le mot fort. */
    public static int setLo(int v, int low) {
        return (v & 0xffff0000) | (low & 0xffff);
    }

    /** Produit signé de deux mots, sur 32 bits. */
    public static int muls(int a, int b) {
        return (short) a * (short) b;
    }

    /** Produit non signé de deux mots, sur 32 bits. */
    public static int mulu(int a, int b) {
        return (a & 0xffff) * (b & 0xffff);
    }

    /** Échange des deux moitiés de 16 bits. */
    public static int swap(int v) {
        return (v << 16) | (v >>> 16);
    }

    /**
     * Division signée 32/16 : quotient dans le mot faible, reste dans le mot fort. Si le quotient ne
     * tient pas sur 16 bits, le dividende est rendu tel quel.
     */
    public static int divs(int dividend, int divisor) {
        int d = (short) divisor;
        int q = dividend / d;
        int r = dividend % d;
        if (q < -32768 || q > 32767) return dividend;
        return (r << 16) | (q & 0xffff);
    }

    /** Division non signée 32/16, mêmes règles que {@link #divs}. */
    public static int divu(int dividend, int divisor) {
        long n = dividend & 0xffffffffL;
        int d = divisor & 0xffff;
        if (d == 0) throw new ArithmeticException("division par zéro");
        long q = n / d;
        if (q > 0xffff) return dividend;
        return (int) (((n % d) << 16) | q);
    }

    /** Comparaison non signée de deux mots : vrai si {@code a < b}. */
    public static boolean ltu(int a, int b) {
        return (a & 0xffff) < (b & 0xffff);
    }
}
