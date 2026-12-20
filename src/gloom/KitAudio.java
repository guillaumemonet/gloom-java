package gloom;

import fr.eloane.kit.audio.OctaMed;
import fr.eloane.kit.audio.Paula;
import fr.eloane.kit.audio.Speaker;

import java.util.HashMap;
import java.util.Map;

/**
 * Son de Gloom sur le kit (kit-audio), commun au desktop, à Android et à la vue 3D (gloom-rebirth) :
 * seule l'ouverture du {@link Speaker} dépend de la plateforme ({@code DesktopAudio.open()} ou
 * {@code AndroidAudio.open()} du kit).
 *
 * <ul>
 *   <li>Musique : le lecteur {@link OctaMed} du kit, calqué sur le {@code medplay} 68000 d'origine
 *       de Gloom, sur la Paula du mélangeur.</li>
 *   <li>Bruitages : {@code playsfx} (gloom.s:898) sur une seconde {@link Paula}. Dans l'original la
 *       musique s'arrête au début de la partie et les bruitages prennent les quatre voies ; le
 *       portage garde la musique pendant le jeu, d'où des voies à part pour ne pas la couper.
 *       Attribution comme l'original : une voie libre, sinon la première voie de priorité
 *       strictement plus basse, sinon rien. Les voies 0 et 3 sont à gauche, 1 et 2 à droite.</li>
 *   <li>Rythme : {@link #updateMusic} est appelé à chaque pas du jeu (50 par seconde) et donne au
 *       {@link Speaker} le son de ce pas ({@link Speaker#step}).</li>
 * </ul>
 */
public final class KitAudio implements AudioBackend {

    private static final int CHANNELS = 4;

    private final Speaker speaker;
    private final Paula sfx;
    private final int[] priority = new int[CHANNELS];
    /** Échantillons déjà copiés hors de {@code Mem}, par adresse : [période][longueur-mots][PCM]. */
    private final Map<Integer, byte[]> samples = new HashMap<>();
    private OctaMed music;

    public KitAudio(Speaker speaker) {
        this.speaker = speaker;
        this.sfx = new Paula(speaker.rate());
        speaker.mixer().add(sfx);
        speaker.pace(50);
    }

    /** playsfx : échantillon Gloom en {@code Mem} ({@code sample}), volume 0-64, priorité. */
    @Override
    public void play(int sample, int vol, int pri) {
        if (sample == 0) return;
        byte[] pcm = samples.computeIfAbsent(sample, KitAudio::copy);
        int period = Mem.uw(sample);
        if (pcm.length == 0 || period == 0) return;
        int chan = -1;
        for (int i = 0; i < CHANNELS && chan < 0; i++) {
            if (!sfx.channel(i).playing()) chan = i;            // tst fx_status ; beq makesfx
        }
        for (int i = 0; i < CHANNELS && chan < 0; i++) {
            if (pri > priority[i]) chan = i;                     // cmp fx_priority,d1 ; bgt queuesfx
        }
        if (chan < 0) return;                                    // no-can-do!
        priority[chan] = pri;
        sfx.channel(chan).play(pcm, 0, pcm.length, period, vol);
    }

    private static byte[] copy(int sample) {
        int bytes = Mem.uw(sample + 2) * 2;
        byte[] pcm = new byte[bytes];
        for (int i = 0; i < bytes; i++) pcm[i] = (byte) Mem.b(sample + 4 + i);
        return pcm;
    }

    /** Démarre (ou remplace) la musique depuis un module MED brut ; sans effet si {@code null}. */
    @Override
    public void playMusic(byte[] module) {
        if (music != null) music.stop();
        music = null;
        if (module == null) return;
        try {
            music = OctaMed.of(module, speaker.mixer().paula());
            music.start();
        } catch (java.io.IOException e) {
            System.err.println("[Audio] module MED illisible : " + e.getMessage());
        }
    }

    /** Un pas du jeu : le son de ce pas part vers la sortie. */
    @Override
    public void updateMusic() {
        speaker.step();
    }

    /** Silence pendant une pause (fenêtre réduite, application en arrière-plan). */
    public void pause(boolean on) {
        speaker.pause(on);
    }

    @Override
    public void shutdown() {
        if (music != null) music.stop();
        speaker.close();
    }
}
