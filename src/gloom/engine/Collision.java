package gloom.engine;

/**
 * Collisions avec les murs : recherche du mur le plus proche d'une position candidate dans les 9
 * cellules de grille voisines (et les polygones tournants), glissement le long du mur heurté, et
 * détection des polygones déclencheurs d'événements.
 *
 * <p>La position candidate ({@link #nx}, {@link #nz}, en 16.16) est partagée par toute la chaîne,
 * comme dans l'original : chaque étape la modifie et la suivante repart de là.</p>
 */
public final class Collision {

    /** Position candidate. */
    public static int nx, nz;
    /** Distance au mur le plus proche, ce mur, et la pénétration (négative = collision). */
    public static int closest;
    public static Zone closewall;
    public static int penet;

    private static final int GRDSHFT = 8;
    private static final int[] CHECKOFFS = {0, 0, -256, 0, 256, 0, 0, -256, 0, 256, -256, -256, 256, -256, -256, 256, 256, 256};

    private Collision() {
    }

    /** checknewslow : vrai si la position candidate entre dans un mur (rayon de l'objet). */
    public static boolean check(Obj o) {
        int px = (short) (nx >> 16), pz = (short) (nz >> 16);
        World.nextPass();
        int frame = World.frame;
        closest = 0x3fff;
        for (int c = 0; c < 9; c++) {
            int gx = px + CHECKOFFS[c * 2], gz = pz + CHECKOFFS[c * 2 + 1];
            if (Integer.compareUnsigned(gx, 32 << GRDSHFT) >= 0) continue;
            if (Integer.compareUnsigned(gz, 32 << GRDSHFT) >= 0) continue;
            int idx = ((gz >>> GRDSHFT) << 5) + (gx >>> GRDSHFT);
            int n = World.map.cell(idx, 0);
            if (n < 0) continue;
            int off = World.map.cell(idx, 1) & 0xffff;
            for (int k = 0; k <= n; k++) wallDistance(World.zones[World.map.polyRef(off + k)], frame, px, pz);
        }
        for (RotPoly rp = World.rotpolys.first(); rp != null; rp = World.rotpolys.next(rp)) {
            for (int i = 0; i < rp.num; i++) wallDistance(World.zones[rp.first + i], frame, px, pz);
        }
        penet = (short) (closest - o.rad);
        return penet < 0;
    }

    /** checkpolydist : retient le mur s'il est le plus proche (distance perpendiculaire, dans le segment). */
    private static void wallDistance(Zone z, int frame, int px, int pz) {
        if (z.done == frame) return;
        z.done = frame;
        int along = ((Fixed.muls(z.rx - px, z.na) + Fixed.muls(z.rz - pz, z.nb)) << 1) >>> 16;
        if (along >= (z.ln & 0xffff)) return;
        int p = (Fixed.muls(z.rx - px, z.a) + Fixed.muls(z.rz - pz, z.b)) << 1;
        if (p < 0) p = -p;
        p >>>= 16;
        if (p < (closest & 0xffff)) {
            closest = p;
            closewall = z;
        }
    }

    /** findsegdist : distance perpendiculaire au segment, ou $3fff hors du segment. */
    static int segmentDistance(Zone z, int px, int pz) {
        int along = ((Fixed.muls(z.rx - px, z.na) + Fixed.muls(z.rz - pz, z.nb)) << 1) >>> 16;
        if (along >= (z.ln & 0xffff)) return 0x3fff;
        int p = (Fixed.muls(z.rx - px, z.a) + Fixed.muls(z.rz - pz, z.b)) << 1;
        if (p < 0) p = -p;
        return p >>> 16;
    }

    /** adjustposq : fait glisser la position candidate hors du mur heurté. */
    static void slide() {
        int d = -penet;
        nx -= Fixed.muls(d, closewall.a) * 2;
        nz -= Fixed.muls(d, closewall.b) * 2;
    }

    /** adjustpos : glisse puis reteste ; vrai si toujours en collision. */
    static boolean slideAndCheck(Obj o) {
        slide();
        return check(o);
    }

    /** Valide la position candidate. */
    static void commit(Obj o) {
        o.x = nx;
        o.z = nz;
    }

    /** checkvecs : avance l'objet de son vecteur si possible ; vrai s'il a heurté un mur. */
    public static boolean move(Obj o) {
        nx = o.xvec + o.x;
        nz = o.zvec + o.z;
        boolean hit = false;
        if (check(o)) {
            nx = o.x;
            nz = o.z;
            if (!check(o)) return true;
            slide();
            hit = true;
        }
        commit(o);
        return hit;
    }

    /** checknew2 : premier polygone déclencheur touché par l'objet à la position candidate, ou null. */
    static Zone trigger(Obj o) {
        int px = (short) (nx >> 16), pz = (short) (nz >> 16);
        World.nextPass();
        int frame = World.frame;
        int rad = o.rad;
        for (int c = 0; c < 9; c++) {
            int gx = px + CHECKOFFS[c * 2], gz = pz + CHECKOFFS[c * 2 + 1];
            if (Integer.compareUnsigned(gx, 32 << GRDSHFT) >= 0) continue;
            if (Integer.compareUnsigned(gz, 32 << GRDSHFT) >= 0) continue;
            int idx = ((gz >>> GRDSHFT) << 5) + (gx >>> GRDSHFT);
            int n = World.map.cell(idx, 2);
            if (n < 0) continue;
            int off = World.map.cell(idx, 3) & 0xffff;
            for (int k = 0; k <= n; k++) {
                Zone z = World.zones[World.map.polyRef(off + k)];
                if (z.done != frame) {
                    z.done = frame;
                    if ((short) (segmentDistance(z, px, pz) - rad) < 0) return z;
                }
            }
        }
        return null;
    }
}
