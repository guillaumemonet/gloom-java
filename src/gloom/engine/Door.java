package gloom.engine;

/** Une porte qui s'ouvre ou se ferme : interpole la position de son polygone. */
public final class Door extends Pool.Node {
    public Zone zone;
    public short lx, lz, rx, rz, frac, fracadd;
}
