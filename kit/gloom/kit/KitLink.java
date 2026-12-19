package gloom.kit;

import fr.eloane.kit.display.Button;
import fr.eloane.kit.display.Geometry;
import fr.eloane.kit.display.Pad;
import fr.eloane.kit.display.ThreadedGame;
import gloom.Mem;

/**
 * Le pont entre le moteur et l'affichage de la bibliothèque commune des portages (amiga-port-kit),
 * sur desktop ({@code KitWindow}) comme sur Android ({@code GameScreen}).
 *
 * Le jeu tourne sur son propre fil ({@link ThreadedGame}) : {@link #frame()} attend le pas suivant,
 * que le kit donne au rythme de l'écran — 50 pas par seconde, le VBL PAL qui cadençait déjà la
 * simulation (cf. {@code host.Clock}) ; {@link #present(int)} convertit le framebuffer chunky
 * {@code $0RGB} (un mot par pixel dans {@code Mem}, l'héritage de la copperlist) en pixels
 * {@code 0x00RRGGBB} pour le kit, qui les rend (net, lissé, scanlines, CRT).
 *
 * La manette logique du kit (clavier, manettes, pad tactile) devient les quatre entiers que lit
 * {@code getcntrl} ({@code LevelScene.setInput(joyx, joyy, joyb, joys)}) :
 * <ul>
 *   <li>haut/bas avancent et reculent, gauche/droite tournent ;</li>
 *   <li>FIRE tire et valide menus et écrans d'histoire ;</li>
 *   <li>FIRE2 (B de la manette) est le second bouton de l'original : tenu, gauche/droite font un
 *       pas de côté au lieu de tourner ;</li>
 *   <li>L et R (gâchettes hautes, A/D au clavier, boutons de strafe du pad tactile) font un pas
 *       de côté à gauche et à droite ;</li>
 *   <li>SELECT recule d'un cran (partie → menu, menu → quitter), comme Retour sur Android.</li>
 * </ul>
 */
public final class KitLink {

    /** Table $0RGB (12 bits) → 0x00RRGGBB. Précalculée une fois. */
    private static final int[] LUT = new int[4096];

    static {
        for (int c = 0; c < 4096; c++) {
            int r = ((c >> 8) & 15) * 17, g = ((c >> 4) & 15) * 17, b = (c & 15) * 17;
            LUT[c] = (r << 16) | (g << 8) | b;
        }
    }

    private final ThreadedGame link = new ThreadedGame();
    private final int w, h;
    private final int[] rgb;
    private final Geometry geometry;
    private Pad pad = Pad.NONE;
    private volatile boolean back;

    /** @param w @param h résolution interne du moteur (framebuffer {@code Vars.cop}) */
    public KitLink(int w, int h) {
        this.w = w;
        this.h = h;
        this.rgb = new int[w * h];
        // basse résolution : un pixel du framebuffer par pixel Amiga
        this.geometry = Geometry.of(w, h);
    }

    /** Ce que l'affichage du kit fait tourner. */
    public ThreadedGame game() {
        return link;
    }

    public Geometry geometry() {
        return geometry;
    }

    // ------------------------------------------------------------------ fil du jeu

    /** Attend le pas suivant et lit la manette ; false quand l'affichage est fermé. */
    public boolean frame() {
        if (!link.waitFrame()) return false;
        pad = link.pad();
        if (pad.pressed(Button.SELECT)) back = true;
        return true;
    }

    /** Convertit le framebuffer $0RGB (à l'adresse Mem fbAddr) et le pose pour l'affichage. */
    public void present(int fbAddr) {
        for (int i = 0; i < w * h; i++) {
            rgb[i] = LUT[Mem.uw(fbAddr + i * 2) & 0x0fff];   // 1 lookup, 1 écriture / pixel
        }
        link.present(rgb, w, h);
    }

    /** Oublie les pas en retard (après le chargement d'un niveau : pas de rattrapage). */
    public void reset() {
        link.reset();
    }

    /** Ferme le lien : {@link #frame()} renvoie false (fin du jeu, fermeture de l'activité). */
    public void close() {
        link.close();
    }

    public boolean closed() {
        return link.closed();
    }

    /** Demande de reculer d'un cran (touche Retour d'Android), depuis n'importe quel fil. */
    public void back() {
        back = true;
    }

    /** Un « reculer » demandé depuis le dernier appel (SELECT ou Retour). */
    public boolean consumeBack() {
        boolean b = back;
        back = false;
        return b;
    }

    // ------------------------------------------------------------------ commandes façon Gloom

    /** Pas de côté : L/R, ou FIRE2 tenu avec gauche/droite (le second bouton de l'original). */
    private boolean strafing() {
        return pad.held(Button.L) || pad.held(Button.R) || pad.held(Button.FIRE2);
    }

    /** Tourner (±1), ou pas de côté quand {@link #joys()} est actif. */
    public int joyx() {
        if (pad.held(Button.L)) return -1;
        if (pad.held(Button.R)) return 1;
        if (pad.left()) return -1;
        if (pad.right()) return 1;
        return 0;
    }

    /** Avancer (-1) / reculer (+1). */
    public int joyy() {
        if (pad.up()) return -1;
        if (pad.down()) return 1;
        return 0;
    }

    public int joyb() {
        return pad.fire() ? -1 : 0;
    }

    /** Mode « pas de côté » : joyx devient un strafe (rotplayer ne tourne que si joys == 0). */
    public int joys() {
        return strafing() ? -1 : 0;
    }

    public boolean fire() {
        return pad.fire();
    }

    /** Navigation de menu. */
    public boolean up() {
        return pad.up();
    }

    public boolean down() {
        return pad.down();
    }
}
