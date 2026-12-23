package gloom;

/**
 * Contrat commun des backends audio : effets (via {@link gloom.engine.Sound.Sink}) + musique MED.
 *
 * Implémentée par {@code gloom.KitAudio} (le son du kit) sur desktop comme sur Android. La vue 3D
 * (projet voisin {@code gloom-rebirth}) ne connaît que cette interface.
 */
public interface AudioBackend extends gloom.engine.Sound.Sink {

    /** Démarre (ou remplace) la musique depuis un module MED MMD0/MMD1 brut. */
    void playMusic(byte[] module);

    /** À appeler à chaque pas du jeu (50 par seconde) : le son de ce pas part vers la sortie. */
    void updateMusic();

    /** Libère les ressources audio. */
    void shutdown();
}
