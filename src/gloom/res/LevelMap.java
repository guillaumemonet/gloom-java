package gloom.res;

/**
 * Fichier de carte ({@code maps/*}) lu tel quel.
 *
 * <p>En-tête : cinq longs, décalages depuis le début du fichier vers la grille, les polygones, les
 * listes de polygones par cellule, les animations de texture et les noms de textures. La table des
 * 25 événements (décalages des programmes) se trouve juste avant la grille.</p>
 *
 * <ul>
 *   <li>grille : 32×32 cellules de 4 mots {@code (nb murs - 1, indice dans les listes,
 *       nb déclencheurs - 1, indice)} ; un nombre négatif = cellule vide ;</li>
 *   <li>polygones (zones) : enregistrements de 32 octets, cf. {@code gloom.engine.Zone} ;</li>
 *   <li>animations : {@code (nb images, première, délai, compteur)} jusqu'à un nombre nul ;</li>
 *   <li>programmes d'événements : suites de mots (opcode puis arguments), 0 = fin.</li>
 * </ul>
 */
public final class LevelMap {

    public final byte[] data;
    public final int grid, poly, ppnt, anim, txts, events;

    public LevelMap(byte[] data) {
        this.data = data;
        grid = s32(0);
        poly = s32(4);
        ppnt = s32(8);
        anim = s32(12);
        txts = s32(16);
        events = grid - 25 * 4;
    }

    /** Nombre de polygones (zones). */
    public int zoneCount() {
        return (ppnt - poly) >> 5;
    }

    /** Mot signé à l'octet {@code o} du fichier. */
    public int s16(int o) {
        return (short) (((data[o] & 0xff) << 8) | (data[o + 1] & 0xff));
    }

    /** Mot non signé. */
    public int u16(int o) {
        return ((data[o] & 0xff) << 8) | (data[o + 1] & 0xff);
    }

    public int s32(int o) {
        return (u16(o) << 16) | u16(o + 2);
    }

    /** Mot {@code k} (0..3) de la cellule (gx, gz). */
    public int cell(int index, int k) {
        return s16(grid + index * 8 + k * 2);
    }

    /** Numéro de polygone en position {@code i} des listes par cellule. */
    public int polyRef(int i) {
        return u16(ppnt + i * 2);
    }

    /** Début (octet) du programme de l'événement {@code n}. */
    public int eventStart(int n) {
        return s32(events + n * 4);
    }

    /** Les 8 noms de textures (chaîne vide = pas de texture). */
    public String[] textureNames() {
        String[] names = new String[8];
        int o = txts;
        for (int i = 0; i < 8; i++) {
            int start = o;
            while (data[o] != 0) o++;
            names[i] = new String(data, start, o - start, java.nio.charset.StandardCharsets.ISO_8859_1);
            o++;
        }
        return names;
    }
}
