package gloom.host;

import gloom.Assets;
import gloom.engine.Obj;
import gloom.engine.Players;
import gloom.engine.World;
import gloom.res.Picture;

/**
 * Sous-système 10 + 06 — Flot de jeu : interprète le script (`misc/script`) qui enchaîne **écrans
 * d'histoire** et **niveaux**, lance chaque niveau via {@link LevelScene}, affiche le **HUD**, et
 * réagit au code `finished` (1=quitter, 2=mort, 3=niveau terminé, 4=combat).
 *
 * Machine à états : STORY (image+texte, attend feu) / PLAYING (un niveau) / OVER (fin).
 *
 * Traduit la logique de gloom.s (`execscript` 9945, `scriptplay`, `scriptpict`/`text`/`wait`,
 * `mainloop`/`levelover` 10590/10638). L'affichage IFF/fonte (origine : fenêtres/copper/blitter)
 * est rendu côté hôte (divergence sanctionnée). Reporté : musique MED, Defender (gametype 2).
 */
public final class Game {

    public enum Phase { STORY, PLAYING, OVER }

    private static final int CMD_PICT = cmd("pict"), CMD_TEXT = cmd("text"), CMD_WAIT = cmd("wait"),
            CMD_PLAY = cmd("play"), CMD_DONE = cmd("done"), CMD_DARK = cmd("dark"),
            CMD_LOOP = cmd("loop"), CMD_TILE = cmd("tile"), CMD_REST = cmd("rest");

    private static final int IRELOAD = 5;

    private byte[] script = new byte[0];
    private int scriptat;
    private int width, height;
    private String currentTile = "1";
    private int p1health, p1lives, p1weapon, p1reload;
    private int p2health, p2lives, p2weapon, p2reload;
    /** Type de partie (0 un joueur, 1 à deux, 2 combat) ; cette machine joue-t-elle le joueur 2. */
    public int gametype;
    public boolean second;
    /** Combat : série (1 vaisseau, 2 tombeau gothique, 3 enfer) ; manche finie, carte suivante attendue. */
    public int comSeries = 1;
    public boolean needCombatMap;
    private int checkpointsPassed;           // nb de « rest_ » franchis (= épisodes terminés)
    private int skipCheckpoints;             // au boot : sauter les niveaux jusqu'à ce point de contrôle

    public Phase phase = Phase.STORY;
    public LevelScene scene;                 // niveau courant (null hors PLAYING)
    public boolean over;                     // = (phase == OVER)
    public String endReason = "";
    public String currentMap = "";

    private Picture bg;                          // image de fond d'histoire (null = noir)
    private boolean darkBg;                  // dark_ : fond assombri (texte sur noir)
    private String storyText = "";
    private boolean prevFire;                // détection de front montant du feu

    /** Démarre une nouvelle partie depuis le début. */
    public void boot(int w, int h) {
        boot(w, h, 0);
    }

    /**
     * Démarre la partie, en reprenant au `skipCheckpoints`-ième point de contrôle (0 = début).
     * Les niveaux situés avant ce point sont sautés (le script les survole en posant tile/pict).
     */
    public void boot(int w, int h, int skipCheckpoints) {
        width = w; height = h;
        Screen.setup(w, h);                  // framebuffer pour écrans d'histoire/menu
        try {
            script = Assets.read("misc/script");
        } catch (java.io.IOException e) {
            script = new byte[0];
        }
        scriptat = 0;
        p1health = 0; p1lives = 5; p1weapon = 0; p1reload = IRELOAD;
        checkpointsPassed = 0;
        this.skipCheckpoints = skipCheckpoints;
        advance();
    }

    /** Interprète le script jusqu'à un état bloquant (STORY/PLAYING) ou la fin (OVER). */
    private void advance() {
        while (true) {
            int c = parseCommand();
            if (c == -1 || c == CMD_DONE) { setOver("Fin de la partie"); return; }
            else if (c == CMD_TILE) currentTile = fetchrest().trim();
            else if (c == CMD_PICT) loadPic(fetchrest().trim());
            else if (c == CMD_TEXT) storyText = fetchrest().trim();
            else if (c == CMD_DARK) { darkBg = true; }
            else if (c == CMD_LOOP) scriptat = 0;
            else if (c == CMD_REST) {                    // point de contrôle (début d'épisode)
                fetchrest();
                checkpointsPassed++;
                if (checkpointsPassed > skipCheckpoints) Progress.unlock(checkpointsPassed);
            }
            else if (c == CMD_WAIT) {
                if (checkpointsPassed < skipCheckpoints) continue;   // en avance rapide : pas d'attente
                phase = Phase.STORY; prevFire = true; return;        // attend le relâché+appui
            }
            else if (c == CMD_PLAY) {
                if (checkpointsPassed < skipCheckpoints) { fetchrest(); continue; } // saute ce niveau
                loadLevel(fetchrest().trim()); phase = Phase.PLAYING; storyText = ""; return;
            }
            else fetchrest();                            // draw/show/hide : cosmétique
        }
    }

    private void loadPic(String name) {
        try {
            bg = Picture.decode(Assets.read("pics/" + name), Assets.read("pics/" + name + ".pal"));
            darkBg = false;
        } catch (RuntimeException | java.io.IOException e) {
            bg = null;                                   // image absente → fond noir
        }
    }

    /** scriptplay : charge un niveau et restaure les stats reportées du joueur. */
    private void loadLevel(String map) {
        currentMap = map;
        World.gametype = gametype;
        scene = new LevelScene();
        scene.second = second;
        scene.init(width, height, map, currentTile);
        if (gametype != 0) { loadLevelTwo(); return; }
        Obj p = scene.player;
        p.lives = (short) p1lives;
        if (p1health == 0) { p1health = 25; p1reload = IRELOAD; }
        p.hitpoints = (short) p1health;
        p.weapon = (short) p1weapon;
        p.reload = p1reload & 0xff;
        Players.reset(p);
        World.p1x = (short) p.xw();
        World.p1z = (short) p.zw();
        World.p1r = (short) p.rotw();
        World.finished = 0;
        World.finished2 = 0;
    }

    /** À deux : vies, santé, arme des deux joueurs (le combat garde ceux de la table), compteurs à zéro. */
    private void loadLevelTwo() {
        Obj a = World.player1, b = World.player2;
        if (b == null || b == World.BLOCKED) b = null;
        a.lives = (short) p1lives;
        if (gametype != 2) {
            if (p1health == 0) { p1health = 25; p1reload = IRELOAD; }
            a.hitpoints = (short) p1health; a.weapon = (short) p1weapon; a.reload = p1reload & 0xff;
        }
        Players.reset(a);
        if (b != null) {
            b.lives = (short) p2lives;
            if (gametype != 2) {
                if (p2health == 0) { p2health = 25; p2reload = IRELOAD; }
                b.hitpoints = (short) p2health; b.weapon = (short) p2weapon; b.reload = p2reload & 0xff;
            }
            Players.reset(b);
        }
        World.p1x = (short) a.xw(); World.p1z = (short) a.zw(); World.p1r = (short) a.rotw();
        if (b != null) { World.p2x = (short) b.xw(); World.p2z = (short) b.zw(); World.p2r = (short) b.rotw(); }
        World.framecnt = 0;                         // les deux machines comptent leurs images ensemble
        World.finished = 0;
        World.finished2 = 0;
    }

    /** Partie à deux sur le réseau (gametype 1), depuis le point de contrôle choisi par le joueur 1. */
    public void bootTwo(int w, int h, boolean second, int skipCheckpoints) {
        gametype = 1;
        this.second = second;
        p2health = 0; p2lives = 5; p2weapon = 0; p2reload = IRELOAD;
        boot(w, h, skipCheckpoints);
    }

    /** Combat à deux (gametype 2) : {@code wins} manches gagnantes ; la carte vient de {@link #combatRound}. */
    public void bootCombat(int w, int h, boolean second, int series, int wins) {
        width = w; height = h;
        Screen.setup(w, h);
        gametype = 2;
        this.second = second;
        comSeries = series;
        p1lives = wins; p2lives = wins;
        loadPic("combat");
        needCombatMap = true;
        phase = Phase.STORY;
        storyText = "";
    }

    /** Manche de combat suivante sur la carte {@code map} (1 à 8) de la série choisie. */
    public void combatRound(int map) {
        needCombatMap = false;
        currentTile = String.valueOf(comSeries);
        loadLevel("com" + comSeries + "_" + map);
        phase = Phase.PLAYING;
    }

    private void saveStats() {
        Obj p = scene.player;
        p1health = p.hitpoints;
        p1lives = p.lives;
        p1weapon = p.weapon;
        p1reload = (byte) p.reload;
    }

    /** mainloop : dispatch de `finished` à la fin d'un niveau. */
    private void onFinished(int code) {
        code &= 127;
        if (gametype != 0) { onFinishedTwo(code); return; }
        switch (code) {
            case 3 -> { saveStats(); scene = null; advance(); }    // stats AVANT de libérer la scène
            case 2 -> setOver("Game over");                        // mort
            case 1 -> setOver("Abandon");                          // quitter
            default -> setOver("Partie terminée");
        }
    }

    /** À deux : vies communes au niveau suivant ; combat : manche suivante ou vainqueur. */
    private void onFinishedTwo(int code) {
        Obj a = World.player1, b = World.player2;
        switch (code) {
            case 3 -> {
                p1health = a.hitpoints; p1lives = a.lives; p1weapon = a.weapon; p1reload = (byte) a.reload;
                p2health = b.hitpoints; p2lives = b.lives; p2weapon = b.weapon; p2reload = (byte) b.reload;
                int l = Math.max(p1lives & 0xffff, p2lives & 0xffff);
                p1lives = l; p2lives = l;
                scene = null;
                advance();
            }
            case 4 -> {
                p1lives = a.lives;
                p2lives = b.lives;
                scene = null;
                if (p1lives == 0 || p2lives == 0) {
                    boolean iLost = second ? p2lives == 0 : p1lives == 0;
                    loadPic("combat");
                    setOver(iLost ? "player loses combat game!" : "player wins combat game!");
                } else {
                    loadPic("combat");
                    needCombatMap = true;
                    phase = Phase.STORY;
                }
            }
            case 2 -> setOver("Game over");
            case 1 -> setOver("Abandon");
            default -> setOver("Partie terminée");
        }
    }

    private void setOver(String why) { phase = Phase.OVER; over = true; scene = null; endReason = why; }

    /** Une frame : `fire` = bouton feu enfoncé (pour valider les écrans d'histoire). */
    public void update(boolean fire) {
        switch (phase) {
            case PLAYING -> {
                if (scene == null) return;
                scene.tick();
                int f = World.finished;
                if (f != 0) onFinished(f);
            }
            case STORY -> {
                if (gametype == 2) return;                         // combat : la carte vient du réseau
                if (fire && !prevFire) advance();                  // front montant → écran suivant
                prevFire = fire;
            }
            case OVER -> { }
        }
    }

    /** À deux : passe l'écran d'histoire quand les deux joueurs ont appuyé (rendez-vous du réseau). */
    public void storyAdvance() {
        if (phase == Phase.STORY && gametype != 2) advance();
    }

    /** Partie terminée par la fin de la liaison (l'autre joueur est parti). */
    public void abort(String why) {
        setOver(why);
    }

    /** Rend la frame courante dans le framebuffer ($0RGB). */
    public void render() {
        switch (phase) {
            case PLAYING -> { if (scene != null) { scene.renderFrame(); if (!Panel.available()) Hud.draw(Screen.fb, width, height, scene.player); } }
            case STORY -> renderStory();
            case OVER -> renderOver();
        }
    }

    private void renderStory() {
        int[] fb = Screen.fb;
        if (bg != null && !darkBg) bg.blitTo(fb, width, height);
        else fillBlack(fb);
        if (!storyText.isEmpty()) drawWrapped(fb, storyText, 0x0ff);   // texte d'histoire en cyan (cf. original)
        Font.drawCenteredBig(fb, width, height, 4, "PRESS FIRE", 0xff0);
    }

    private void renderOver() {
        int[] fb = Screen.fb;
        if (gametype == 2 && bg != null) bg.blitTo(fb, width, height);
        else fillBlack(fb);
        Font.drawCenteredBig(fb, width, height, height / 2 - Font.CH * 2, endReason.toUpperCase(java.util.Locale.ROOT), 0xf00);
        Font.drawCenteredBig(fb, width, height, height / 2 + 8, "PRESS FIRE", 0xff0);
    }

    private void fillBlack(int[] fb) {
        java.util.Arrays.fill(fb, 0, width * height, 0);
    }

    /** Affiche un texte multi-ligne centré (découpe sur les mots, '\' = saut de ligne explicite). */
    private void drawWrapped(int[] fb, String text, int color) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        int maxChars = width / Font.CW;
        for (String para : text.split("\\\\")) {
            StringBuilder line = new StringBuilder();
            for (String word : para.trim().split(" ")) {
                if (line.length() > 0 && line.length() + 1 + word.length() > maxChars) {
                    lines.add(line.toString()); line = new StringBuilder();
                }
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
            if (line.length() > 0) lines.add(line.toString());
        }
        int y = height - lines.size() * (Font.CH + 2) - 4;        // ancré en bas de l'écran (cf. original)
        for (String l : lines) { Font.drawCentered(fb, width, height, y, l, color); y += Font.CH + 2; }
    }

    /** Redémarre une partie (depuis l'écran de fin). */
    public void restart() {
        scriptat = 0;
        currentTile = "1"; bg = null; darkBg = false; storyText = "";
        p1health = 0; p1lives = 5; p1weapon = 0; p1reload = IRELOAD;
        checkpointsPassed = 0; skipCheckpoints = 0;
        over = false; scene = null;
        advance();
    }

    // ------------------------------------------------------------------
    // Parseur de script (execscript, gloom.s:9945)
    // ------------------------------------------------------------------

    private int parseCommand() {
        int a0 = scriptat;
        while (true) {
            int c = sb(a0++);
            if (c == 0) { scriptat = a0 - 1; return -1; }
            if (c == 10) continue;
            if ((c & 31) == 0 || (c & 31) >= 27) { a0 = skipLine(a0); continue; }
            int d0 = (c & 31) + 96;
            for (int i = 0; i < 3; i++) d0 = (d0 << 8) | ((sb(a0++) & 31) + 96);
            a0++;
            scriptat = a0;
            return d0;
        }
    }

    private int skipLine(int a0) {
        int c;
        while ((c = sb(a0++)) != 10 && c != 0) { }
        return a0;
    }

    private String fetchrest() {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = sb(scriptat++)) != 10 && c != 0) sb.append((char) c);
        return sb.toString();
    }

    private static int cmd(String s) {
        return (s.charAt(0) << 24) | (s.charAt(1) << 16) | (s.charAt(2) << 8) | s.charAt(3);
    }

    /** Octet {@code i} du script (0 au-delà de la fin). */
    private int sb(int i) {
        return i >= 0 && i < script.length ? script[i] & 0xff : 0;
    }
}
