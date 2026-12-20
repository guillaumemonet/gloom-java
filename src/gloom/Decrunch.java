package gloom;

import fr.eloane.kit.amiga.pack.CrunchMania;

/**
 * Décompression Crunch-Mania (`decrm.s`, Thomas Schwarz) : `CrM!` (FastDecruncher) et `CrM2`
 * (LZHDecruncher). Le décodeur est celui du kit ({@link CrunchMania}, kit-amiga), porté de ce même
 * `decrm.s` et vérifié octet pour octet contre l'ancien portage de Gloom sur tous les fichiers du
 * jeu ; cette classe garde l'interface du moteur (adresses {@code Mem}).
 *
 * En-tête (14 octets) : magic(4) + MinSecDist(2) + destLen(4) + srcLen(4).
 */
public final class Decrunch {

    private Decrunch() {
    }

    /**
     * Décrunche `srcHeader` (avec en-tête) vers un nouveau tampon et renvoie son adresse, ou
     * `srcHeader` si le fichier n'est pas crunché.
     */
    public static int decrunch(int srcHeader) {
        if (!isCrunched(srcHeader)) return srcHeader;
        int dest = Mem.alloc(Mem.l(srcHeader + 6));
        decrunchTo(srcHeader, dest);
        return dest;
    }

    /**
     * Décrunche `srcHeader` (avec en-tête) vers `dest`, déjà réservé — c'est l'appel de
     * {@code jsr decrm+32} dans loadfile, qui décompacte SUR PLACE (dest = src + 14 + MinSecDist,
     * les deux zones se recouvrent) : le fichier packé est copié avant d'écrire la sortie.
     */
    public static void decrunchTo(int srcHeader, int dest) {
        int packed = CrunchMania.HEADER + Mem.l(srcHeader + 10);
        byte[] file = new byte[packed];
        System.arraycopy(Mem.RAM, srcHeader, file, 0, packed);
        Mem.load(dest, CrunchMania.unpack(file));
    }

    /** True si les octets commencent par un magique Crunch-Mania (et ont un en-tête complet). */
    public static boolean isCrunched(byte[] data) {
        return data != null && CrunchMania.is(data);
    }

    /** True si le fichier en {@code Mem} commence par un magique Crunch-Mania. */
    public static boolean isCrunched(int srcHeader) {
        int magic = Mem.l(srcHeader);
        return magic == CrunchMania.MAGIC_FAST || magic == CrunchMania.MAGIC_LZH;
    }

    /**
     * Décompacte un fichier lu hors {@code loadfile} (polices, images, script…) et rend les octets
     * décompactés ; rend {@code data} tel quel s'il n'est pas compacté. {@code Mem} n'est pas touché.
     */
    public static byte[] unpack(byte[] data) {
        return isCrunched(data) ? CrunchMania.unpack(data) : data;
    }
}
