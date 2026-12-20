package gloom.host;

import fr.eloane.kit.display.Button;
import fr.eloane.kit.display.Mouse;
import fr.eloane.kit.display.desktop.KitWindow;
import gloom.kit.KitLink;
import gloom.kit.Session;

import static org.lwjgl.glfw.GLFW.*;

/**
 * Point d'entrée desktop (équivalent de entrypoint/mainloop de gloom.s).
 *
 * Deux modes :
 *   gradle run                      → partie complète pilotée par le script (sous-système 10),
 *                                      qui enchaîne les niveaux (map1_1, map1_2, …).
 *   gradle run -Dmap=com2_1 -Dtile=1 → un seul niveau (test/visite libre).
 *
 * L'affichage est la fenêtre de la bibliothèque commune des portages (amiga-port-kit,
 * {@link KitWindow}) : OpenGL calé sur l'écran, rendus (net, lissé, scanlines, CRT ; F12 passe au
 * suivant), F11 ou Alt+Entrée plein écran, manettes. Le jeu tourne sur son propre fil
 * ({@link Session}), au rythme que lui donne la fenêtre (50 pas par seconde).
 *
 * Contrôles : W/S ou ↑/↓ avancer/reculer, ←/→ tourner, A/D pas de côté, Ctrl/Espace/Entrée tirer,
 * Échap quitter. Manette : croix ou stick, A tire, B tenu + gauche/droite ou gâchettes hautes pour
 * le pas de côté, Select recule d'un cran (partie → menu → quitter).
 */
public final class Main {

    public static void main(String[] args) {
        // Données du jeu : les disquettes Gloom Deluxe (trouvées, ou téléchargées avec accord).
        if (!gloom.boot.Boot.ensure(DesktopAsk.INSTANCE)) return;
        // Résolution interne configurable. La largeur est plafonnée à 320 (limite de la table
        // castrots ; au-delà il faudrait régénérer les rayons). Défaut 320×240 (≈ pleine résolution
        // « 1x1 » Gloom Deluxe RTG) au lieu de l'ancien 224×160. `-Dw=` `-Dh=`. La taille de la
        // fenêtre et le rendu sont dans ~/.amiga-ports/gloom/display.properties (réglages du kit).
        int W = Math.min(320, Integer.getInteger("w", 320));
        int H = Math.min(256, Integer.getInteger("h", 240));
        String map = System.getProperty("map");         // null → mode script (partie complète)

        KitLink link = new KitLink(W, H);
        KitWindow window = KitWindow.open("Gloom", "gloom", link.geometry());
        // flèches et Ctrl : liés par le kit ; W/S avancent/reculent, A/D font un pas de côté
        window.bind(GLFW_KEY_W, Button.UP).bind(GLFW_KEY_S, Button.DOWN)
                .bind(GLFW_KEY_A, Button.L).bind(GLFW_KEY_D, Button.R)
                .bind(GLFW_KEY_SPACE, Button.FIRE).bind(GLFW_KEY_ENTER, Button.FIRE)
                .bind(GLFW_KEY_KP_ENTER, Button.FIRE)
                .bindMouse(Mouse.LEFT, Button.FIRE);
        window.onKey((key, scancode, pressed, mods) -> {
            if (pressed && key == GLFW_KEY_ESCAPE) window.close();   // Échap : quitter, de partout
        });

        gloom.Sfx.loadSamples();                        // charge les échantillons SFX (09)
        gloom.KitAudio audio = new gloom.KitAudio(fr.eloane.kit.audio.desktop.DesktopAudio.open()); // son du kit
        gloom.Sfx.setSink(audio);
        audio.playMusic(loadModule("sfxs/med1"));       // musique MED (jouée tout au long)

        Session session = new Session(link, W, H, audio, "PORTAGE JAVA - CLASSIC 2D");
        Thread game = new Thread(() -> {
            try {
                if (map != null) session.runMap(map, System.getProperty("tile", "2"));
                else session.run();                     // menu → partie complète (script) → fin → menu
            } finally {
                window.close();                         // le jeu a quitté : la fenêtre aussi
            }
        }, "gloom-game");
        game.start();
        try {
            window.run(link.game());                    // rend la main à la fermeture de la fenêtre
        } finally {
            link.close();
            try { game.join(2000); } catch (InterruptedException ignored) { }
            audio.shutdown();
        }
        System.exit(0);
    }

    /** Charge un module musical (MMD0/MMD1) ; null si introuvable. */
    private static byte[] loadModule(String name) {
        try {
            return gloom.Assets.read(name);
        } catch (Exception e) {
            System.err.println("[Main] musique introuvable : " + name);
            return null;
        }
    }
}
