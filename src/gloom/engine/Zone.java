package gloom.engine;

import gloom.res.LevelMap;

/**
 * Un polygone de la carte : un segment de mur (gauche → droite) avec sa normale, sa longueur, ses
 * 8 textures et son état d'ouverture. Les portes, les polygones tournants et les événements le
 * modifient en cours de partie.
 */
public final class Zone {

    /** Numéro de passe où le polygone a déjà été traité (évite les doublons entre cellules). */
    public int done;
    public short lx, lz, rx, rz;
    /** Normale (a, b) = (-nb, na), vecteur directeur unitaire (na, nb), longueur. */
    public short a, b, na, nb, ln;
    /** Textures le long du mur. */
    public final byte[] t = new byte[8];
    /** Échelle de texture. */
    public short sc;
    /**
     * Ouverture d'une porte (0 = fermée, $8000 = ouverte, négatif = invisible) ; pour un polygone
     * déclencheur, c'est le numéro d'événement (négatif une fois déclenché). Même mot dans l'original.
     */
    public short open;

    static Zone[] load(LevelMap map) {
        Zone[] z = new Zone[map.zoneCount()];
        for (int i = 0; i < z.length; i++) {
            int o = map.poly + i * 32;
            Zone p = new Zone();
            p.done = map.u16(o);
            p.lx = (short) map.s16(o + 2);
            p.lz = (short) map.s16(o + 4);
            p.rx = (short) map.s16(o + 6);
            p.rz = (short) map.s16(o + 8);
            p.a = (short) map.s16(o + 10);
            p.b = (short) map.s16(o + 12);
            p.na = (short) map.s16(o + 14);
            p.nb = (short) map.s16(o + 16);
            p.ln = (short) map.s16(o + 18);
            System.arraycopy(map.data, o + 20, p.t, 0, 8);
            p.sc = (short) map.s16(o + 28);
            p.open = (short) map.s16(o + 30);
            z[i] = p;
        }
        return z;
    }
}
