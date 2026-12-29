package gloom.kit;

import fr.eloane.kit.net.LanGame;
import fr.eloane.kit.net.LinkException;
import fr.eloane.kit.net.PendingLink;
import fr.eloane.kit.net.SerialLink;
import gloom.AudioBackend;
import gloom.engine.Obj;
import gloom.engine.Rng;
import gloom.engine.World;
import gloom.host.Progress;
import gloom.net.NetPlay;
import gloom.host.Font;
import gloom.host.Game;
import gloom.host.LevelScene;
import gloom.host.Menu;
import gloom.host.Screen;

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

    /** Nom montré à l'autre joueur. */
    public String playerName = System.getProperty("user.name", "GLOOM");
    /**
     * Ce que le maître tient pendant qu'il attend (Android : le verrou multicast du Wi-Fi) ; null
     * sur desktop.
     */
    public java.util.function.Supplier<AutoCloseable> multicast = () -> null;

    // Essais sans joueur (deux instances sur une machine) : -Dgloom.net=host|join, -Dgloom.net.mode=coop|combat,
    // -Dgloom.net.address=127.0.0.1, -Dgloom.net.steps=N (fin après N pas joués), -Dgloom.net.check=true
    // (empreinte de la partie tous les 100 pas), manettes au hasard (-Dgloom.net.seed).
    private static final String AUTO = System.getProperty("gloom.net");
    private static final boolean CHECK = Boolean.getBoolean("gloom.net.check");
    private final java.util.Random bot = new java.util.Random(Long.getLong("gloom.net.seed", 1));
    private int botx, boty, botb, bots, botLeft, totalSteps;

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
        if (AUTO != null) { autoTwo(); return; }
        showLogo();
        while (!link.closed()) {
            Menu menu = new Menu();
            menu.init(w, h);
            link.consumeBack();                              // ignore l'appui qui nous a amenés ici
            while (menu.selectedAction == Menu.Action.NONE) {
                if (!link.frame() || link.consumeBack()) return;
                menu.update(link.up(), link.down(), link.fire());
                menu.render();
                present(Screen.fb);
            }
            if (menu.selectedAction == Menu.Action.EXIT) return;
            if (menu.selectedAction == Menu.Action.ABOUT) { about(); continue; }
            if (menu.selectedAction == Menu.Action.TWO_PLAYER) { twoPlayers(false); continue; }
            if (menu.selectedAction == Menu.Action.COMBAT) { twoPlayers(true); continue; }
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
            present(Screen.fb);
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
            present(Screen.fb);
            if (game.over) { waitFire(game); return; }      // écran de fin puis retour menu
        }
    }

    /** Écran de fin : redessine jusqu'au front montant du feu (ou SELECT/Retour). */
    private void waitFire(Game game) {
        boolean prev = true;
        while (link.frame() && !link.consumeBack()) {
            game.render();
            present(Screen.fb);
            boolean fire = link.fire();
            if (fire && !prev) return;
            prev = fire;
        }
    }

    private void about() {
        boolean prev = true;
        link.consumeBack();
        while (link.frame() && !link.consumeBack()) {
            int[] fb = Screen.fb;
            java.util.Arrays.fill(fb, 0, w * h, 0);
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
        int[] fb = Screen.setup(w, h);
        gloom.res.Picture logo;
        try {
            logo = gloom.res.Picture.decode(gloom.Assets.read("pics/blackmagic"),
                                            gloom.Assets.read("pics/blackmagic.pal"));
        } catch (RuntimeException | java.io.IOException e) { return; }            // pas de logo → on passe directement au menu
        logo.blitTo(fb, w, h);
        boolean prevFire = true;                            // ignore un feu déjà tenu
        for (int f = 0; f < 120 && link.frame() && !link.consumeBack(); f++) {
            present(fb);
            boolean fire = link.fire();
            if (fire && !prevFire) break;                   // skip au feu
            prevFire = fire;
        }
    }

    // ------------------------------------------------------------------ à deux sur le réseau

    /** Menu « liaison » (à la place de REMOTE LINK OPTIONS), puis les parties à deux jusqu'à la déconnexion. */
    private void twoPlayers(boolean combat) {
        Menu m = new Menu();
        m.initList(w, h, combat ? "TWO PLAYER COMBAT" : "TWO PLAYER GAME",
                "HOST GAME - PLAYER 1", "JOIN GAME - PLAYER 2", "CANCEL");
        int choice = choose(m);
        if (choice < 0 || choice == 2) return;
        linked(choice == 0, combat, -1);
    }

    /** Relie les deux machines puis enchaîne les parties ; toute fin de liaison ramène au menu principal. */
    private void linked(boolean host, boolean combat, int autoMode) {
        NetPlay net = connect(host);
        if (net == null) return;
        try {
            int mode = combat ? 2 : 1;
            while (!link.closed()) {
                int[] cmd = net.master ? masterChoice(net, mode, autoMode) : clientWait(net);
                if (cmd == null) return;                           // déconnexion demandée
                if (!playTwo(net, cmd)) return;
                if (AUTO != null) return;
                mode = 0;                                          // ensuite : menu des joueurs reliés
            }
        } catch (LinkException e) {
            notice(reason(e));
        } finally {
            net.close();
        }
    }

    /** Attend l'autre joueur (le maître se montre, le client cherche) ; null si on renonce. */
    private NetPlay connect(boolean host) {
        LanGame lan = new LanGame("gloom", 1);
        String address = System.getProperty("gloom.net.address");
        AutoCloseable hold = host ? multicast.get() : null;
        PendingLink pending = null;
        try {
            pending = host ? lan.host(playerName)
                    : address != null ? lan.join(playerName, address, LanGame.PORT) : lan.join(playerName);
            Menu m = new Menu();
            m.initList(w, h, host ? "WAITING FOR PLAYER 2" : "LOOKING FOR PLAYER 1", "CANCEL");
            link.consumeBack();
            while (link.frame()) {
                if (link.consumeBack()) return null;
                m.update(false, false, link.fire());
                if (m.selectedIndex == 0) return null;
                if (pending.incompatible()) m.header("OTHER PLAYER HAS ANOTHER VERSION");
                SerialLink l = pending.poll();
                if (l != null) { PendingLink done = pending; pending = null; done.close(); return new NetPlay(l); }
                m.render();
                present(Screen.fb);
            }
            return null;
        } catch (LinkException e) {
            notice(reason(e));
            return null;
        } finally {
            if (pending != null) pending.close();
            if (hold != null) try { hold.close(); } catch (Exception ignored) { }
        }
    }

    /**
     * Le joueur 1 choisit la partie et l'envoie : {type, a, b, retard} — à deux {1, point de contrôle},
     * en combat {2, série, vies}. {@code mode} 0 : menu des joueurs reliés (startmenu2).
     */
    private int[] masterChoice(NetPlay net, int mode, int autoMode) {
        if (AUTO != null) mode = autoMode;
        if (mode == 0) {
            Menu m = new Menu();
            m.initList(w, h, "LINKED TO " + net.link.peerName().toUpperCase(java.util.Locale.ROOT),
                    "TWO PLAYER GAME", "TWO PLAYER COMBAT GAME", "UNLINK FROM REMOTE PLAYER");
            int c = choose(m);
            if (c < 0 || c == 2) return null;
            mode = c + 1;
        }
        int a, b = 0;
        if (mode == 1) {
            a = AUTO != null ? 0 : chooseCheckpoint();
            if (a < 0) return null;
        } else {
            int[] sw = AUTO != null ? new int[] {Integer.getInteger("gloom.net.series", 1), Integer.getInteger("gloom.net.wins", 3)}
                    : chooseCombat();
            if (sw == null) return null;
            a = sw[0]; b = sw[1];
        }
        int lag = net.measureLag();
        net.link.send(new byte[] {(byte) mode, (byte) a, (byte) b, (byte) lag});
        return new int[] {mode, a, b, lag};
    }

    /** Le joueur 2 attend le choix du joueur 1 ; null s'il se déconnecte. */
    private int[] clientWait(NetPlay net) {
        Menu m = new Menu();
        m.initList(w, h, "WAITING FOR PLAYER 1", "UNLINK FROM REMOTE PLAYER");
        link.consumeBack();
        while (link.frame()) {
            if (link.consumeBack()) return null;
            m.update(false, false, AUTO == null && link.fire());
            if (m.selectedIndex == 0) return null;
            byte[] c = net.read(4);
            if (c != null) {
                net.lag(c[3]);
                return new int[] {c[0], c[1] & 0xff, c[2] & 0xff, c[3]};
            }
            m.render();
            present(Screen.fb);
        }
        return null;
    }

    /** Nouvelle partie ou reprise à un point de contrôle déverrouillé (contmenu) ; -1 : annulé. */
    private int chooseCheckpoint() {
        java.util.List<String> labels = Progress.labels();
        int unlocked = Math.min(Progress.loadUnlocked(), labels.size());
        if (unlocked == 0) return 0;
        String[] items = new String[unlocked + 1];
        items[0] = "START NEW GAME";
        for (int i = 1; i <= unlocked; i++) items[i] = "CONTINUE FROM " + labels.get(i - 1);
        Menu m = new Menu();
        m.initList(w, h, "", items);
        return choose(m);
    }

    /** combatmenu : la série (1 à 3) et le nombre de vies (2 à 9, 3 au départ) ; null : annulé. */
    private int[] chooseCombat() {
        int wins = 3;
        Menu m = new Menu();
        m.initList(w, h, "", "PLAY SPACEHULK SERIES", "PLAY GOTHIC TOMB SERIES", "PLAY HELL SERIES",
                "START WITH " + wins + " LIVES");
        link.consumeBack();
        while (link.frame()) {
            if (link.consumeBack()) return null;
            m.update(link.up(), link.down(), link.fire());
            if (m.selectedIndex == 3) {
                wins = wins >= 9 ? 2 : wins + 1;
                m.relabel(3, "START WITH " + wins + " LIVES");
                m.selectedIndex = -1;
                m.selectedAction = Menu.Action.NONE;
            } else if (m.selectedIndex >= 0) {
                return new int[] {m.selectedIndex + 1, wins};
            }
            m.render();
            present(Screen.fb);
        }
        return null;
    }

    /** Une partie à deux ; false : la liaison est finie (déconnexion), true : retour au menu des reliés. */
    private boolean playTwo(NetPlay net, int[] cmd) {
        Game game = new Game();
        if (cmd[0] == 2) game.bootCombat(w, h, !net.master, cmd[1], cmd[2]);
        else game.bootTwo(w, h, !net.master, cmd[1]);
        int[] comMaps = {1, 2, 3, 4, 5, 6, 7, 8};
        int comsLeft = 7;
        java.util.Random rnd = new java.util.Random();
        boolean levelSync = game.phase == Game.Phase.PLAYING, storyWait = false, mapSync = false, overWait = false;
        boolean prevFire = true;
        link.reset();
        link.consumeBack();
        while (link.frame()) {
            boolean back = link.consumeBack();
            boolean fire = AUTO != null ? autoFire() : link.fire();
            boolean edge = fire && !prevFire;
            prevFire = fire;
            String wait = null;
            switch (game.phase) {
                case PLAYING -> {
                    if (levelSync) {
                        if (!net.sync()) { wait = "WAITING FOR OTHER PLAYER"; break; }
                        net.startLevel();
                        link.reset();
                        levelSync = false;
                    }
                    if (back) net.quit();
                    int jx, jy, jb, js;
                    if (AUTO != null) { autoPad(); jx = botx; jy = boty; jb = botb; js = bots; }
                    else { jx = link.joyx(); jy = link.joyy(); jb = link.joyb(); js = link.joys(); }
                    if (net.step(jx, jy, jb, js)) {
                        LevelScene before = game.scene;
                        game.update(false);
                        totalSteps++;
                        if (CHECK && net.steps() % 100 == 0) checksum(game, net);
                        if (game.scene != before && game.phase == Game.Phase.PLAYING) levelSync = true;
                        if (AUTO != null && totalSteps >= Integer.getInteger("gloom.net.steps", 3000)) {
                            checksum(game, net);
                            return false;
                        }
                    }
                }
                case STORY -> {
                    if (back) return false;                        // abandon : l'autre joueur est prévenu
                    if (game.needCombatMap) {                      // pickcombat : le maître tire la carte
                        if (!mapSync) {
                            if (!net.sync()) { wait = "WAITING FOR OTHER PLAYER"; break; }
                            mapSync = true;
                            if (net.master) {
                                if (comsLeft == 0) comsLeft = 7;
                                int i = rnd.nextInt(comsLeft);
                                comsLeft--;
                                int map = comMaps[i];
                                comMaps[i] = comMaps[comsLeft];
                                comMaps[comsLeft] = map;
                                net.link.send(map);
                                game.combatRound(map);
                                mapSync = false;
                                levelSync = true;
                            }
                        } else {
                            byte[] map = net.read(1);
                            if (map != null) { game.combatRound(map[0]); mapSync = false; levelSync = true; }
                            else wait = "WAITING FOR OTHER PLAYER";
                        }
                        break;
                    }
                    if (edge) storyWait = true;
                    if (storyWait) {
                        if (!net.sync()) { wait = "WAITING FOR OTHER PLAYER"; break; }
                        storyWait = false;
                        prevFire = true;
                        game.storyAdvance();
                        if (game.phase == Game.Phase.PLAYING) levelSync = true;
                    }
                }
                case OVER -> {
                    if (edge || back) overWait = true;
                    if (overWait) {
                        if (net.sync()) return true;               // les deux ont quitté l'écran de fin
                        wait = "WAITING FOR OTHER PLAYER";
                    }
                }
            }
            game.render();
            if (wait != null) Font.drawCenteredBig(Screen.fb, w, h, h / 2 - 5, wait, 0xff0);
            present(Screen.fb);
        }
        return false;
    }

    /** Empreinte de la partie (objets, hasard, compteur) : égale sur les deux machines si elles ne divergent pas. */
    private void checksum(Game game, NetPlay net) {
        int hsh = Rng.MAIN.state() * 31 + World.framecnt;
        for (Obj o = World.objects.first(); o != null; o = World.objects.next(o)) {
            hsh = hsh * 31 + o.x;
            hsh = hsh * 31 + o.z;
            hsh = hsh * 31 + o.rotw();
            hsh = hsh * 31 + o.hitpoints;
            hsh = hsh * 31 + o.lives;
            hsh = hsh * 31 + o.logic.ordinal();
        }
        System.out.printf("[net] %s map=%s step=%d total=%d sum=%08x%n", net.master ? "P1" : "P2",
                game.currentMap, net.steps(), totalSteps, hsh);
    }

    /** Manette au hasard pour les essais : une direction tenue un moment, des tirs. */
    private void autoPad() {
        if (--botLeft <= 0) {
            botLeft = 10 + bot.nextInt(40);
            botx = bot.nextInt(3) - 1;
            boty = bot.nextInt(4) == 0 ? 1 : -1;
            bots = bot.nextInt(4) == 0 ? -1 : 0;
        }
        botb = bot.nextInt(3) == 0 ? -1 : 0;
    }

    private int autoTick;

    private boolean autoFire() {
        return (++autoTick / 10) % 2 == 0;
    }

    /** Essai sans joueur : se relie et joue directement. */
    private void autoTwo() {
        boolean combat = "combat".equals(System.getProperty("gloom.net.mode"));
        linked("host".equals(AUTO), combat, combat ? 2 : 1);
    }

    /** Choix dans un petit menu ; -1 : retour. */
    private int choose(Menu m) {
        link.consumeBack();
        while (link.frame()) {
            if (link.consumeBack()) return -1;
            m.update(link.up(), link.down(), link.fire());
            if (m.selectedIndex >= 0) return m.selectedIndex;
            m.render();
            present(Screen.fb);
        }
        return -1;
    }

    /** Un message sur l'image titre, jusqu'au feu ou au retour (3 s au plus). */
    private void notice(String text) {
        Menu m = new Menu();
        m.initList(w, h, text, "OK");
        link.consumeBack();
        for (int f = 0; f < 150 && link.frame() && !link.consumeBack(); f++) {
            m.update(false, false, link.fire());
            if (m.selectedIndex == 0) return;
            m.render();
            present(Screen.fb);
        }
    }

    private static String reason(LinkException e) {
        return switch (e.reason()) {
            case PEER_LEFT -> "OTHER PLAYER LEFT";
            case PEER_LOST -> "LINK LOST";
            case INCOMPATIBLE -> "OTHER PLAYER HAS ANOTHER VERSION";
            case NOT_FOUND -> "NO OTHER PLAYER FOUND";
            case FAILED -> "NETWORK UNAVAILABLE";
            default -> "LINK CLOSED";
        };
    }

    /** Pose une image ET fait avancer le streaming de la musique MED (sans thread). */
    private void present(int[] fb) {
        if (audio != null) audio.updateMusic();
        link.present(fb);
    }
}
