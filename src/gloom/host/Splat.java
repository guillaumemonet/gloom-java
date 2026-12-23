package gloom.host;

import gloom.engine.Renderer;
import gloom.engine.Rng;

/**
 * L'éclaboussure de sang sur la vue — {@code scrnblood} (gloom.s:5411) et le bloc {@code .done}
 * de {@code drawblood} (gloom.s:5500).
 *
 * Quand une goutte de sang passe à moins de 40 unités de la caméra, {@code drawblood} ne la dessine
 * pas comme un pixel dans la scène : il lève {@code scrnblood} et éteint la goutte
 * ({@code bl_color = 0}). En fin de passe, l'original blitte alors UN des 4 glyphes-éclaboussures
 * de la fonte (indices 51 à 54) à une position tirée au hasard dans la vue — du sang qui gicle sur
 * l'écran du joueur.
 *
 * Les tirages passent par {@code rndw2}/{@code rndn2}, le SECOND flux d'aléatoire, précisément
 * pour que l'affichage ne perturbe pas la suite pseudo-aléatoire de la simulation.
 */
public final class Splat {

    /** Premier glyphe d'éclaboussure dans la fonte, et leur nombre (gloom.s:5502 `add #51,d0`). */
    public static final int FIRST = 51, COUNT = 4;

    /** Glyphe et position tirés par le dernier {@link #take} ayant renvoyé true. */
    public static int idx, x, y;

    private Splat() {
    }

    /**
     * Consomme {@code scrnblood} et tire le glyphe puis la position (dans l'ordre de l'original :
     * glyphe, Y, X). Renvoie false s'il n'y a rien à dessiner cette frame.
     */
    public static boolean take(Renderer r, int viewW, int viewH) {
        if (!r.scrnblood) return false;                 // tst scrnblood ; beq .rts
        r.scrnblood = false;                            // clr scrnblood
        // rndw2 ne garde que le mot bas : seuls ses 2 bits faibles choisissent le glyphe.
        idx = FIRST + (Rng.FX.nextWord() & 3);              // rndw2 ; and #3 ; add #51
        y = Rng.FX.below(Math.max(1, viewH - 8));   // wi_bh - 8
        x = Rng.FX.below(Math.max(1, viewW - 8));   // wi_bw - 8 (+ wi_x)
        return true;
    }

    /** Chemin 2D : consomme et dessine directement dans le framebuffer du jeu. */
    public static void drawInto(Renderer r, int[] fb, int w, int h) {
        if (take(r, w, h)) Font.drawGlyph(fb, w, h, x, y, idx, 0xf00);
    }
}
