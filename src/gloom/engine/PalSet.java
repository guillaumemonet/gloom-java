package gloom.engine;

/**
 * Un jeu de 16 palettes (une par niveau d'ombrage) : normal, flash blanc ou flash rouge. Les 16
 * palettes se suivent dans un même tableau ; une couleur se lit à {@code offset(ombre) + index}.
 * Comme dans l'original, un index au-delà de la palette déborde sur la suivante.
 */
public final class PalSet {

    final short[] data;

    PalSet(short[] data) {
        this.data = data;
    }

    /** Couleur ($0RGB, bit 15 éventuel) de l'index {@code texel} au niveau d'ombre {@code shade}. */
    public int color(int shade, int texel) {
        return data[Palettes.offs[shade] + texel] & 0xffff;
    }

    /** Début de la palette d'ombre {@code shade} dans {@link #data}. */
    public int base(int shade) {
        return Palettes.offs[shade];
    }

    public short[] data() {
        return data;
    }
}
