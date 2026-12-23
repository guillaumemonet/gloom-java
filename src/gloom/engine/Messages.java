package gloom.engine;

/**
 * Le bandeau de texte du jeu : « health bonus! », « new weapon! », et les avertissements de fin de
 * bonus (« thermo glasses out... »).
 *
 * <p>Minuterie d'origine : {@link #message} pose {@code messtimer = -127} (à afficher) ; à chaque
 * image rendue, {@link #current} l'incrémente : à 0 le message est fini, sinon il devient positif
 * (+127) et s'affiche ; la logique le décompte ensuite de 2 en 2 et, 127 étant impair, il retombe
 * sur -1, ce qui l'efface. Durée : 64 passes de logique.</p>
 */
public final class Messages {

    private static String text = "", last = "";
    private static int seq;

    private Messages() {
    }

    /** Affiche {@code s} pour le joueur {@code p}. */
    public static void message(Obj p, String s) {
        if (p == null) return;
        text = s;
        last = s;
        seq++;
        p.messlen = (short) s.length();
        p.messtimer = -127;
    }

    /** À appeler une fois par image rendue : le texte à afficher, ou "". */
    public static String current(Obj p) {
        if (p == null) return "";
        int t = p.messtimer;
        if (t >= 0) return t > 0 ? text : "";
        if (t + 1 == 0) {
            p.messtimer = 0;
            text = "";
            return "";
        }
        p.messtimer = (short) -t;
        return text;
    }

    /** Numéro du dernier message posé. */
    public static int seq() {
        return seq;
    }

    /** Texte du dernier message posé. */
    public static String lastText() {
        return last;
    }

    public static void clear() {
        text = "";
    }
}
