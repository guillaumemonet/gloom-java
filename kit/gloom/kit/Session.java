package gloom.kit;

import gloom.AudioBackend;
import gloom.Mem;
import gloom.Vars;
import gloom.host.Font;
import gloom.host.Game;
import gloom.host.LevelScene;
import gloom.host.Menu;

/**
 * Le fil du jeu, commun au desktop et à Android (équivalent de entrypoint/mainloop de gloom.s) :
 * logo → menu → partie (script, écrans d'histoire, HUD) → écran de fin → menu.
 *
 * Chaque tour de boucle est un pas du kit ({@link KitLink#frame()}, 50 par seconde, calé sur
 * l'écran) : un pas de simulation puis une image, comme le VBL de l'Amiga — la logique, elle,
 * tourne un pas sur deux ({@code LevelScene.tick}). SELECT de la manette (ou Retour sur Android)
 * recule d'un cran : partie → menu, menu → on quitte. Rend la main quand on quitte, ou quand
 * l'affichage se ferme.
 */
public final class Session {

    private final KitLink link;
    private final int w, h;
    private final AudioBackend audio;
    private final String portLine;

    /**
     * @param audio    backend audio (pour pomper le streaming de la musique à chaque image), ou null
     * @param portLine ligne « portage » de l'écran « about »
     */
    public Session(KitLink link, int w, int h, AudioBackend audio, String portLine) {
        this.link = link;
        this.w = w;
        this.h = h;
        this.audio = audio;
        this.portLine = portLine;
    }

    /** Partie complète : logo, puis menu et parties jusqu'à EXIT, SELECT/Retour au menu, ou fermeture. */
    public void run() {
        showLogo();
        while (!link.closed()) {
            Menu menu = new Menu();
            menu.init(w, h);
            link.consumeBack();                              // ignore l'appui qui nous a amenés ici
            while (menu.selectedAction == Menu.Action.NONE) {
                if (!link.frame() || link.consumeBack()) return;
                menu.update(link.up(), link.down(), link.fire());
                menu.render();
                present(Mem.l(Vars.cop));
            }
            if (menu.selectedAction == Menu.Action.EXIT) return;
            if (menu.selectedAction == Menu.Action.ABOUT) { about(); continue; }
            play(menu.selectedAction == Menu.Action.CONTINUE ? menu.selectedCheckpoint : 0);
        }
    }

    /** Un seul niveau (test/visite libre : {@code -Dmap=com2_1 -Dtile=1}), jusqu'à SELECT ou fermeture. */
    public void runMap(String map, String tile) {
        LevelScene scene = new LevelScene();
        scene.init(w, h, map, tile);
        link.reset();                                        // le chargement ne se rattrape pas
        link.consumeBack();
        while (link.frame() && !link.consumeBack()) {
            scene.setInput(link.joyx(), link.joyy(), link.joyb(), link.joys());
            scene.tick();
            scene.renderFrame();
            present(Mem.l(Vars.cop));
        }
    }

    /** Une partie (nouvelle ou reprise depuis un point de contrôle). Revient au menu à la fin. */
    private void play(int checkpoint) {
        Game game = new Game();
        game.boot(w, h, checkpoint);
        link.reset();
        link.consumeBack();
        while (link.frame()) {
            if (link.consumeBack()) return;                  // abandon → menu
            if (game.scene != null) {
                game.scene.setInput(link.joyx(), link.joyy(), link.joyb(), link.joys());
            }
            String map = game.currentMap;
            game.update(link.fire());
            if (!map.equals(game.currentMap)) link.reset();  // niveau suivant chargé : pas de rattrapage
            game.render();
            present(Mem.l(Vars.cop));
            if (game.over) { waitFire(game); return; }      // écran de fin puis retour menu
        }
    }

    /** Écran de fin : redessine jusqu'au front montant du feu (ou SELECT/Retour). */
    private void waitFire(Game game) {
        boolean prev = true;
        while (link.frame() && !link.consumeBack()) {
            game.render();
            present(Mem.l(Vars.cop));
            boolean fire = link.fire();
            if (fire && !prev) return;
            prev = fire;
        }
    }

    private void about() {
        boolean prev = true;
        link.consumeBack();
        while (link.frame() && !link.consumeBack()) {
            int fb = Mem.l(Vars.cop);
            for (int i = 0; i < w * h; i++) Mem.ww(fb + i * 2, 0);
            Font.drawCenteredBig(fb, w, h, h / 2 - 46, "GLOOM", 0xf00);
            Font.drawCentered(fb, w, h, h / 2 - 14, "BLACK MAGIC SOFTWARE 1995", 0x0f0);
            Font.drawCentered(fb, w, h, h / 2 - 2, portLine, 0x0ff);
            Font.drawCentered(fb, w, h, h / 2 + 12, "PORTED BY GUILLAUME MONET", 0xfd9);
            Font.drawCenteredBig(fb, w, h, h - 24, "PRESS FIRE", 0xff0);
            present(fb);
            boolean fire = link.fire();
            if (fire && !prev) return;
            prev = fire;
        }
    }

    /**
     * Écran logo « Black Magic Software » à l'amorçage (gloom.s:9394-9402 : makeiff/showiff sur
     * pics/blackmagic, puis attente). Affiché ~2,4 s (120 pas) ou jusqu'à l'appui-feu / SELECT.
     */
    private void showLogo() {
        gloom.Render.setupFramebuffer(w, h);
        int fb = Mem.l(Vars.cop);
        gloom.Iff logo;
        try {
            logo = gloom.Iff.decode(gloom.Assets.incbin("pics/blackmagic"),
                                    gloom.Assets.incbin("pics/blackmagic.pal"));
        } catch (RuntimeException e) { return; }            // pas de logo → on passe directement au menu
        logo.blitTo(fb, w, h);
        boolean prevFire = true;                            // ignore un feu déjà tenu
        for (int f = 0; f < 120 && link.frame() && !link.consumeBack(); f++) {
            present(fb);
            boolean fire = link.fire();
            if (fire && !prevFire) break;                   // skip au feu
            prevFire = fire;
        }
    }

    /** Pose une image ET fait avancer le streaming de la musique MED (sans thread). */
    private void present(int fb) {
        if (audio != null) audio.updateMusic();
        link.present(fb);
    }
}
