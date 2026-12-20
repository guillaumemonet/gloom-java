package gloom.tools;

import gloom.Sfx;
import gloom.Vars;

/** Smoke test du son du kit : ouvre la sortie et joue quelques sons (tolère l'absence de périphérique audio). */
public final class AudioSmoke {
    public static void main(String[] args) throws Exception {
        Sfx.loadSamples();
        gloom.KitAudio audio = new gloom.KitAudio(fr.eloane.kit.audio.desktop.DesktopAudio.open());
        Sfx.setSink(audio);
        System.out.println("[info] lecture shoot/die/door…");
        Sfx.playsfx(Vars.shootsfx, 64, 0); steps(audio, 20);
        Sfx.playsfx(Vars.diesfx, 64, 2);   steps(audio, 30);
        Sfx.playsfx(Mem(Vars.doorsfx), 64, 2); steps(audio, 30);
        audio.shutdown();
        System.out.println("TOUT OK");
    }
    private static int Mem(int ptr) { return gloom.Mem.l(ptr); }

    /** n pas de jeu à 50 par seconde : le son suit les pas. */
    private static void steps(gloom.KitAudio audio, int n) throws InterruptedException {
        for (int i = 0; i < n; i++) { audio.updateMusic(); Thread.sleep(20); }
    }
}
