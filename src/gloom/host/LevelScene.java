package gloom.host;

import gloom.engine.Messages;
import gloom.engine.Obj;
import gloom.engine.Renderer;
import gloom.engine.World;

/**
 * Un niveau en cours : charge la carte, fait tourner la logique et dessine l'image complète (vue
 * 3D, arme, éclaboussure, panneau ou message).
 */
public final class LevelScene {

    /** Le joueur (la caméra). */
    public Obj player;
    /** À deux sur le réseau : cette machine joue le joueur 2 (sa caméra est la sienne). */
    public boolean second;
    public int width, height;
    /** Hauteur de la vue 3D : height, ou height − 16 quand le panneau Deluxe occupe le bas. */
    public int viewHeight;
    public Renderer renderer;

    public void init(int w, int h, String mapName, String tile) {
        width = w;
        height = h;
        viewHeight = Panel.available() ? h - Panel.HEIGHT : h;   // Deluxe : vue 320×224 + panneau 320×16
        renderer = new Renderer(Screen.setup(w, h), w, h, viewHeight);
        Panel.reset();
        player = World.start(mapName, tile);
        if (second && World.player2 != null && World.player2 != World.BLOCKED) player = World.player2;
    }

    /** L'image : {@code width × height} mots $0RGB. */
    public int[] framebuffer() {
        return renderer.fb;
    }

    public void renderFrame() {
        int[] fb = renderer.fb;
        renderer.render(player);
        Gun.draw(fb, width, width, viewHeight, width / 2.0, player);   // arme à l'écran (Deluxe : F = largeur/2)
        Splat.drawInto(renderer, fb, width, viewHeight);              // goutte sur l'écran
        // message centré au quart de la hauteur ; avec le panneau Deluxe, il défile dans le panneau.
        String mess = Messages.current(player);
        if (Panel.available()) Panel.draw(fb, width, height, player);
        else if (!mess.isEmpty()) Font.drawCentered(fb, width, viewHeight, viewHeight / 4, mess, 0xfff);
    }

    public void setInput(int joyx, int joyy, int joyb, int joys) {
        World.setInput(0, joyx, joyy, joyb, joys);
    }

    public void tick() {
        if (World.tick()) {
            Panel.tick();                                            // défileur de messages (Deluxe)
            Obj me = second ? World.player2 : World.player1;
            if (me != null && me != World.BLOCKED) player = me;
        }
    }
}
