package gloom.engine;

/** Une goutte de sang (ou une particule d'âme aspirée par une tête de mort, si {@code y > 0}). */
public final class Blood extends Pool.Node {
    public int x, y, z, xvec, yvec, zvec;
    /** Tête de mort vers laquelle file une particule d'âme. */
    public Obj dest;
    /** Couleur $0RGB (0 = goutte projetée sur l'écran). */
    public short color;
}
