package gloom.engine;

/**
 * Un groupe de polygones consécutifs qui tourne autour de son centre (bit 0 de {@code flags} nul) ou
 * qui se déforme entre deux positions (bit 0 posé ; bit 1 : aller-retour).
 */
public final class RotPoly extends Pool.Node {
    public short speed, rot, flags, cx, cz, num;
    /** Indice du premier polygone. */
    public int first;
    /** Par sommet : rotation (x, z, na, nb) relatifs au centre ; déformation (dx, dz, x0, z0). */
    public final short[] verts = new short[4 * 32];
}
