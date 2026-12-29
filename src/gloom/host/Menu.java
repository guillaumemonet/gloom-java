package gloom.host;

import gloom.Assets;
import gloom.res.Picture;

import java.util.ArrayList;
import java.util.List;

/**
 * Écran-titre / menu (sous-système 06 : dointro/initmenu/selmenu de gloom.s).
 *
 * Affiche l'image titre (IFF) et une liste d'options navigable. Les parties à deux (ensemble ou en
 * combat) passent par le réseau local, à la place du câble série de l'original ; l'écran partagé sur
 * une seule machine n'est pas repris. « CONTINUE FROM <épisode> » apparaît pour chaque point de
 * contrôle déverrouillé (cf. {@link Progress}). {@link #initList} sert aux petits menus (liaison,
 * menu des joueurs reliés). Rendu côté hôte.
 */
public final class Menu {

    /** Action choisie par l'utilisateur. */
    public enum Action { NONE, NEW_GAME, CONTINUE, TWO_PLAYER, COMBAT, ABOUT, OPTIONS, EXIT, ITEM }

    private static final class Entry {
        final String label; final Action action; final int checkpoint;
        Entry(String label, Action action, int checkpoint) {
            this.label = label; this.action = action; this.checkpoint = checkpoint;
        }
    }

    private int width, height;
    private Picture title;
    private int curr = 0;
    private boolean pUp, pDown, pFire;
    private final List<Entry> entries = new ArrayList<>();

    public Action selectedAction = Action.NONE;   // action validée
    public int selectedCheckpoint = 0;            // point de contrôle pour CONTINUE
    public int selectedIndex = -1;                // entrée choisie (menus de {@link #initList})
    private String header = "";                   // ligne au-dessus des entrées (menus de liste)

    public void init(int w, int h) {
        init(w, h, false);
    }

    /** {@code withOptions} ajoute l'entrée OPTIONS (mode 3D ; le 2D Classic ne l'utilise pas). */
    public void init(int w, int h, boolean withOptions) {
        width = w; height = h;
        Screen.setup(w, h);
        try {
            title = Picture.decode(Assets.read("title"), Assets.read("title.pal"));
        } catch (RuntimeException | java.io.IOException e) { title = null; }

        // construit le menu : nouvelle partie, reprises déverrouillées, à propos, quitter.
        entries.clear();
        entries.add(new Entry("ONE PLAYER GAME", Action.NEW_GAME, 0));
        entries.add(new Entry("TWO PLAYER GAME", Action.TWO_PLAYER, 0));
        entries.add(new Entry("TWO PLAYER COMBAT", Action.COMBAT, 0));
        List<String> labels = Progress.labels();
        int unlocked = Progress.loadUnlocked();
        for (int i = 1; i <= unlocked && i <= labels.size(); i++) {
            entries.add(new Entry("CONTINUE FROM " + labels.get(i - 1), Action.CONTINUE, i));
        }
        if (withOptions) entries.add(new Entry("OPTIONS", Action.OPTIONS, 0));
        entries.add(new Entry("ABOUT GLOOM", Action.ABOUT, 0));
        entries.add(new Entry("EXIT GLOOM", Action.EXIT, 0));

        selectedAction = Action.NONE; selectedCheckpoint = 0; selectedIndex = -1; header = "";
        curr = 0; pUp = pDown = pFire = true;   // ignore les touches déjà tenues
    }

    /** Petit menu sur l'image titre : {@code header} (peut être vide) puis les entrées ; voir {@link #selectedIndex}. */
    public void initList(int w, int h, String header, String... labels) {
        init(w, h, false);
        entries.clear();
        for (int i = 0; i < labels.length; i++) entries.add(new Entry(labels[i], Action.ITEM, i));
        this.header = header;
    }

    /** Remplace le texte d'une entrée (compteur de vies du combat). */
    public void relabel(int i, String label) {
        Entry e = entries.get(i);
        entries.set(i, new Entry(label, e.action, e.checkpoint));
    }

    /** Entrée sélectionnée. */
    public int current() {
        return curr;
    }

    /** Ligne au-dessus des entrées (message d'attente ou d'erreur). */
    public void header(String s) {
        header = s;
    }

    /** Navigation (fronts montants) ; valide l'option sur appui-feu. */
    public void update(boolean up, boolean down, boolean fire) {
        int n = entries.size();
        if (up && !pUp) curr = (curr + n - 1) % n;
        if (down && !pDown) curr = (curr + 1) % n;
        if (fire && !pFire) {
            selectedAction = entries.get(curr).action;
            selectedCheckpoint = entries.get(curr).checkpoint;
            if (selectedAction == Action.ITEM) selectedIndex = curr;
        }
        pUp = up; pDown = down; pFire = fire;
    }

    public void render() {
        int[] fb = Screen.fb;
        if (title != null) title.blitTo(fb, width, height);
        else java.util.Arrays.fill(fb, 0, width * height, 0);
        int lh = Font.BH + 2;                                // hauteur de ligne (grande fonte 8×10)
        int y = height - entries.size() * lh - 8;
        if (!header.isEmpty()) Font.drawCenteredBig(fb, width, height, y - lh - 4, header, 0xff0);
        for (int i = 0; i < entries.size(); i++) {
            String s = (i == curr ? "> " : "  ") + entries.get(i).label;
            // couleurs d'origine : texte violet (sélection plus claire), comme l'écran-titre Gloom
            Font.drawCenteredBig(fb, width, height, y, s, i == curr ? 0xd9f : 0x96f);
            y += lh;
        }
    }
}
