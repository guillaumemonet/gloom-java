package gloom.tools;

import fr.eloane.kit.audio.Mixer;
import fr.eloane.kit.audio.OctaMed;
import gloom.Assets;

import java.io.DataOutputStream;
import java.io.FileOutputStream;

/**
 * Harnais : musique MED par le lecteur OctaMed du kit (calqué sur le medplay d'origine). Charge
 * sfxs/med1, mixe quelques secondes, exporte un WAV stéréo (med1.wav) pour écoute, et vérifie que
 * l'audio n'est pas silencieux. `gradle medTest`.
 */
public final class MedTest {
    public static void main(String[] args) throws Exception {
        String name = System.getProperty("mod", "sfxs/med1");
        int seconds = Integer.getInteger("sec", 20);
        byte[] mod = Assets.read(name);
        Mixer mixer = new Mixer();
        OctaMed p = OctaMed.of(mod, mixer.paula());
        p.start();

        int rate = mixer.rate();
        int total = rate * seconds;
        short[] pcm = new short[total * 2];                   // stéréo entrelacé
        int chunk = 4096;
        short[] buf = new short[chunk * 2];
        for (int off = 0; off < total; off += chunk) {
            int n = Math.min(chunk, total - off);
            mixer.render(buf, n);
            System.arraycopy(buf, 0, pcm, off * 2, n * 2);
        }

        long sumSq = 0; int peak = 0, nonZero = 0;
        for (short s : pcm) {
            sumSq += (long) s * s; int a = Math.abs(s);
            if (a > peak) peak = a; if (a > 64) nonZero++;
        }
        double rms = Math.sqrt((double) sumSq / pcm.length);
        System.out.printf("[info] %s \"%s\" : %ds @%dHz stéréo | RMS=%.0f peak=%d non-silence=%.0f%%%n",
                name, p.title(), seconds, rate, rms, peak, 100.0 * nonZero / pcm.length);

        // durée d'UN passage complet du morceau (jusqu'au premier retour en arrière)
        Mixer m2 = new Mixer();
        OctaMed p2 = OctaMed.of(mod, m2.paula());
        p2.start();
        int frames = 0, cap = rate * 600;
        short[] one = new short[2048 * 2];
        while (p2.loops() == 0 && frames < cap) { m2.render(one, 2048); frames += 2048; }
        System.out.printf("[info] durée d'un passage ≈ %.1f s | longueur=%d%n", frames / (double) rate, p2.length());

        String wav = name.replaceAll(".*/", "") + ".wav";
        writeWav(wav, pcm, rate);
        System.out.println("[info] WAV écrit : " + wav);

        if (rms > 200 && peak > 2000) System.out.println("TOUT OK");
        else { System.out.println("ECHEC : audio quasi silencieux (parsing/mixage ?)"); System.exit(1); }
    }

    private static void writeWav(String path, short[] pcm, int rate) throws Exception {
        int dataLen = pcm.length * 2;
        try (DataOutputStream o = new DataOutputStream(new FileOutputStream(path))) {
            o.writeBytes("RIFF"); le32(o, 36 + dataLen); o.writeBytes("WAVE");
            o.writeBytes("fmt "); le32(o, 16); le16(o, 1); le16(o, 2);       // PCM stéréo
            le32(o, rate); le32(o, rate * 4); le16(o, 4); le16(o, 16);
            o.writeBytes("data"); le32(o, dataLen);
            for (short s : pcm) le16(o, s & 0xffff);
        }
    }
    private static void le16(DataOutputStream o, int v) throws Exception { o.write(v & 0xff); o.write((v >> 8) & 0xff); }
    private static void le32(DataOutputStream o, int v) throws Exception { le16(o, v & 0xffff); le16(o, (v >> 16) & 0xffff); }
}
