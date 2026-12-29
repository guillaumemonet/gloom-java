package gloom.android;

import gloom.KitAudio;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.List;

import fr.eloane.kit.data.DiskSet;
import fr.eloane.kit.display.Button;
import fr.eloane.kit.display.TouchKey;
import fr.eloane.kit.display.android.GameScreen;
import fr.eloane.kit.launcher.android.PortDisks;
import gloom.engine.Sound;
import gloom.boot.Boot;
import gloom.kit.KitLink;
import gloom.kit.Session;

/**
 * Point d'entrée Android — l'équivalent de {@code host.Main} côté desktop.
 *
 * Les disquettes ont été trouvées avant par le lanceur du kit ({@code PortLauncherActivity} :
 * logo, import, téléchargement proposé), et lues ici par {@link PortDisks} ; puis le jeu dans l'écran de la bibliothèque commune des portages (amiga-port-kit,
 * {@link GameScreen}) : image et rendus, pad tactile habillé, manettes, écran « Options » en jeu.
 * Le jeu tourne sur son propre fil ({@link Session}, le même que sur desktop) ; aucune ligne de
 * moteur ici.
 */
public final class GloomActivity extends Activity {

    /** Résolution interne, celle du port desktop (plafonnée à 320 par la table castrots). */
    private static final int W = 320, H = 240;

    /**
     * Pad tactile : la croix (ou le stick) à gauche avance, recule et tourne ; à droite TIR, qui
     * valide aussi menus et écrans d'histoire, et les deux pas de côté ; MENU recule d'un cran.
     */
    private static final List<TouchKey> TOUCH = List.of(
            TouchKey.action(Button.FIRE, "FIRE"),
            TouchKey.action(Button.L, "< STRAFE"),
            TouchKey.action(Button.R, "STRAFE >"),
            TouchKey.top(Button.SELECT, "MENU", TouchKey.Place.TOP_RIGHT));

    private FrameLayout root;
    private GameScreen screen;
    private KitLink link;
    private volatile KitAudio audio;
    private volatile boolean resumed;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        setContentView(root);
        immersive();
        // les disquettes ont été trouvées (ou importées / téléchargées) par le lanceur du kit
        DiskSet disks = PortDisks.get(this);
        if (disks.isEmpty()) {                           // ouverte sans passer par le lanceur
            message("Disquettes Gloom Deluxe absentes\n\nRelance Gloom depuis son icone.");
            return;
        }
        Boot.use(disks);
        play();
    }

    private TextView message(String text) {
        root.removeAllViews();
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(Color.WHITE);
        v.setTextSize(18);
        v.setGravity(Gravity.CENTER);
        root.addView(v);
        return v;
    }

    /** Disquettes prêtes : l'écran du kit et le fil du jeu. */
    private void play() {
        root.removeAllViews();
        link = new KitLink(W, H);
        screen = new GameScreen(this, link.game(), link.geometry(), TOUCH);
        // clavier physique : Espace/Entrée tirent, W/S avancent/reculent, A/D font un pas de côté
        screen.input().bind(KeyEvent.KEYCODE_SPACE, Button.FIRE).bind(KeyEvent.KEYCODE_ENTER, Button.FIRE)
                .bind(KeyEvent.KEYCODE_W, Button.UP).bind(KeyEvent.KEYCODE_S, Button.DOWN)
                .bind(KeyEvent.KEYCODE_A, Button.L).bind(KeyEvent.KEYCODE_D, Button.R)
                .bind(KeyEvent.KEYCODE_ESCAPE, Button.SELECT);
        root.addView(screen.view());
        if (!resumed) screen.onPause();

        new Thread(() -> {
            // À partir d'ici seulement on touche au moteur : Font, Menu, Hud… chargent des assets
            // dans leurs initialiseurs statiques.
            Sound.load();
            KitAudio a = new KitAudio(fr.eloane.kit.audio.android.AndroidAudio.open());
            Sound.setSink(a);
            a.playMusic(loadModule("sfxs/med1"));
            audio = a;
            a.pause(!resumed);                           // activité déjà en pause : silence
            Session session = new Session(link, W, H, a, "PORTAGE JAVA - ANDROID");
            session.playerName = android.os.Build.MODEL;
            // jeu à deux : le Wi-Fi ne laisse passer la recherche (multicast) que si on la tient
            session.multicast = () -> new fr.eloane.kit.net.android.MulticastHold(this);
            session.run();
            Sound.setSink(null);
            a.shutdown();
            audio = null;
            runOnUiThread(() -> {                        // le jeu a quitté (EXIT, ou MENU au menu)
                if (!isDestroyed()) finishAndRemoveTask();
            });
        }, "gloom-game").start();
        immersive();
    }

    private static byte[] loadModule(String name) {
        try {
            return gloom.Assets.read(name);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    protected void onPause() {
        resumed = false;
        if (screen != null) screen.onPause();            // plus d'images : le fil du jeu attend
        KitAudio a = audio;
        if (a != null) a.pause(true);                    // ni son en arrière-plan
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        KitAudio a = audio;
        if (a != null) a.pause(false);
        if (screen != null) screen.onResume();
        immersive();
    }

    @Override
    protected void onDestroy() {
        if (link != null) link.close();                  // le fil du jeu sort au pas suivant
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    /** Plein écran sans barres système (elles mangeraient la zone des commandes tactiles). */
    @SuppressWarnings("deprecation")                     // la seule façon commune à Android 8 et aux suivants
    private void immersive() {
        View d = getWindow().getDecorView();
        d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    /** RETOUR : referme les options s'il y en a, sinon recule d'un cran (partie → menu → quitter). */
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (screen != null && screen.onBack()) return;
        if (link != null) link.back();
        else finishAndRemoveTask();
    }

    /** Options ouvertes : tout va à leur écran ; sinon directions, tir et boutons vont au pad du kit. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (screen == null) return super.dispatchKeyEvent(e);
        if (screen.optionsOpen()) return screen.onKey(e);
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e);
        return screen.onKey(e) || super.dispatchKeyEvent(e);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent e) {
        return screen != null && screen.onMotion(e) || super.dispatchGenericMotionEvent(e);
    }
}
