package gloom.engine;

import gloom.Assets;

/**
 * Effets sonores. Un échantillon ({@code sfxs/*.bin}) : période Paula, longueur en mots, puis le son
 * 8 bits signé. La lecture est confiée à un {@link Sink} (le mélangeur du kit) ; sans lui, rien.
 */
public final class Sound {

    /** Un échantillon prêt à jouer. */
    public static final class Sample {
        public final int period;
        public final byte[] pcm;

        public Sample(byte[] file) {
            period = ((file[0] & 0xff) << 8) | (file[1] & 0xff);
            int len = (((file[2] & 0xff) << 8) | (file[3] & 0xff)) * 2;
            pcm = java.util.Arrays.copyOfRange(file, 4, 4 + Math.min(len, file.length - 4));
        }
    }

    /** Destination des sons. */
    public interface Sink {
        /** Joue {@code s} au volume 0..64, avec la priorité {@code pri} (une voix occupée cède si plus faible). */
        void play(Sample s, int vol, int pri);
    }

    private static Sink sink;

    public static Sample shoot, shoot2, shoot3, shoot4, shoot5, door, teleport, die, splat, token, footstep,
            robodie, lizhit, trollhit, ghoul, lizard, troll, robot, dragon;
    /** Les quatre grognements, tirés au hasard. */
    public static final Sample[] GRUNTS = new Sample[4];

    private Sound() {
    }

    public static void setSink(Sink s) {
        sink = s;
    }

    public static void play(Sample s, int vol, int pri) {
        if (sink != null && s != null) sink.play(s, vol, pri);
    }

    /** Charge tous les échantillons du jeu. */
    public static void load() {
        shoot = load("shoot");
        shoot2 = load("shoot2");
        shoot3 = load("shoot3");
        shoot4 = load("shoot4");
        shoot5 = load("shoot5");
        door = load("door");
        teleport = load("teleport");
        die = load("die");
        splat = load("splat");
        token = load("token");
        footstep = load("footstep");
        robodie = load("robodie");
        GRUNTS[0] = load("grunt");
        GRUNTS[1] = load("grunt2");
        GRUNTS[2] = load("grunt3");
        GRUNTS[3] = load("grunt4");
        lizhit = load("lizhit");
        trollhit = load("trollhit");
        ghoul = load("ghoul");
        lizard = load("lizard");
        troll = load("trollmad");
        robot = load("robot");
        dragon = load("dragon");
    }

    private static Sample load(String name) {
        try {
            return new Sample(Assets.read("sfxs/" + name + ".bin"));
        } catch (Exception e) {
            return null;
        }
    }
}
