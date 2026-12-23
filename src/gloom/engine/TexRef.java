package gloom.engine;

/** Une texture de mur : son fichier et la position de sa première colonne. */
public record TexRef(byte[] data, int off) {

    /** Emplacement sans texture : ne lit que des zéros. */
    public static final TexRef NONE = new TexRef(new byte[3 * 64 * 65], 64 * 65);
}
