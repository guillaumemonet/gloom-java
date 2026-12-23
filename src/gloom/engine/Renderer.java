package gloom.engine;

import gloom.res.AnimSet;
import gloom.res.Tables;

/**
 * Le rendu de la vue 3D dans une image de mots $0RGB : murs lancés colonne par colonne, sols et
 * plafonds texturés, sprites triés en profondeur, gouttes de sang.
 *
 * <p>Les murs vus sont triés par occultation ; chaque colonne retient le mur plein le plus proche
 * (et, devant lui, les murs ajourés, dessinés avec les sprites). Les calculs suivent l'arithmétique
 * entière de l'original pour donner exactement les mêmes pixels.</p>
 */
public final class Renderer {

    /** Les deux variantes de projection : Gloom (focale 64) et Gloom 2 (focale 128). */
    public static boolean gloom2 = "gloom2".equals(System.getProperty("engine"));

    private static final int EXSHFT = 3, GRDSHFT = 8, MAXZ = 16 << 7;
    /** Masques de teinte des murs ajourés (indexés par l'octet d'en-tête, négatif), suivis des gris du sang. */
    private static final int[] STRIPANDS = {0xf0ff, 0xff0f, 0xfff0, 0xf00f, 0xf0f0, 0xff00, 0xffff,
        0xccc, 0xbbb, 0xaaa, 0x999, 0x888, 0x777, 0x666, 0x555, 0x444, 0x333, 0x222, 0x111, 0x111, 0x111, 0x111, 0x111};
    private static final int BLCOLS = 7;

    /** Image : {@code width × height} mots $0RGB. */
    public final int[] fb;
    public final int width, height;
    private final int focshft;
    private final short[] castrots;
    private int hite, minx, maxx, miny, maxy;

    // caméra
    private int camx, camy, camz, cm1, cm2, cm3, cm4, icm1, icm2, icm3, icm4;
    private PalSet palette = Palettes.NORMAL;
    private int thermo;
    /** Une goutte a touché l'écran pendant cette image. */
    public boolean scrnblood;

    /** Un mur vu (wl_*). */
    private static final class Wall {
        Wall next;
        int lsx, rsx, nz, fz, lx, lz, rx, rz, a, b, c, sc, open;
        final byte[] t = new byte[8];
    }

    /** Une colonne de mur à dessiner (vd_*). */
    private static final class Column {
        int z, pal, y, h, ystep;
        /** Texture et position du premier octet de la colonne (après l'en-tête) ; null = rien. */
        byte[] data;
        int off;
    }

    /** Une entrée de la liste triée des choses à dessiner après les murs : sprite ou mur ajouré. */
    private static final class Shape {
        Shape next;
        int x, y, z, scale, mode;
        AnimSet.Frame frame;
        Column strip;
    }

    private static final int OBJ_NORM = 0, OBJ_INVS = 1, OBJ_TRANS = 2;

    private final Column[] columns;
    private Wall[] walls = new Wall[64];
    private int nwalls;
    private Shape[] shapes = new Shape[64];
    private int nshapes;
    private Column[] strips = new Column[64];
    private int nstrips;
    private Wall inlist, outlist;
    private Shape shapelist;

    /** Dessine dans {@code fb} ({@code width × height}) ; la vue occupe les {@code viewHeight} premières lignes. */
    public Renderer(int[] fb, int width, int height, int viewHeight) {
        this.width = width;
        this.height = height;
        this.fb = fb;
        focshft = gloom2 ? 7 : 6;
        castrots = gloom2 ? Tables.CASTROTS128 : Tables.CASTROTS64;
        maxx = width / 2;
        minx = -(width / 2);
        hite = viewHeight;
        maxy = viewHeight / 2;
        miny = -(viewHeight / 2);
        columns = new Column[width];
        for (int i = 0; i < width; i++) columns[i] = new Column();
    }

    public int viewHeight() {
        return hite;
    }

    // ------------------------------------------------------------------
    // Image complète
    // ------------------------------------------------------------------

    /** Dessine la vue du joueur {@code p} (sans arme, panneau ni message). */
    public void render(Obj p) {
        nwalls = 0;
        nshapes = 0;
        nstrips = 0;
        calcScene(p);
        java.util.Arrays.fill(fb, 0, width * hite, 0);
        castWalls();
        renderWalls();
        if (World.floor != null) flat(-camy, -1, maxy - 1, World.floor);
        if (World.roof != null) flat(-255 - camy, 1, miny, World.roof);
        drawShapes();
        drawBlood();
        if (p.pixsize != 0 && !gloom2) pixelate(p.pixsize);   // gloom2.s : pixelate est un simple rts
    }

    /**
     * pixelate : la vue en gros pixels (téléport, sortie de niveau). Chaque bloc prend la couleur de
     * son coin haut-gauche (taille 1 : rien). Les premiers blocs, en X comme en Y, font une demi-taille, comme dans
     * l'original, si bien que la grille est centrée sur la taille courante.
     */
    private void pixelate(int size) {
        int d1 = size;
        int d2 = 0;                                     // x du bloc
        int d6 = d1 >>> 1;                              // largeur du premier bloc
        for (;;) {
            int d5 = Math.min(d2 + d6, width) - d2;     // colonnes du bloc
            if (d5 <= 0) return;
            for (int col = d2; col < d2 + d5; col++) {
                int d3 = 0;                             // y du bloc
                int d7 = d1 >>> 1;                      // hauteur du premier bloc
                for (;;) {
                    int d4 = Math.min(d3 + d7, hite) - d3;
                    if (d4 <= 0) break;
                    int d0 = fb[d3 * width + d2];       // couleur : colonne d'origine du bloc
                    for (int y = d3; y < d3 + d4; y++) fb[y * width + col] = d0;
                    d3 += d7;
                    d7 = d1;
                }
            }
            d2 += d6;
            d6 = d1;
        }
    }

    /** calcscene : caméra, murs, puis les objets et les morceaux au sol projetés en sprites. */
    private void calcScene(Obj p) {
        palette = p.palette != null ? p.palette : Palettes.NORMAL;
        thermo = p.thermo;
        shapelist = null;
        camera(p);
        makeWalls();
        for (Obj o = World.objects.first(); o != null; o = World.objects.next(o)) {
            if (o == p) continue;
            int mode = OBJ_NORM;
            if (o.invisible != 0) mode = o.invisible < 0 ? OBJ_TRANS : OBJ_INVS;
            switch (o.render) {
                case SHAPE_8 -> {
                    int d0 = ((angleTo(o) + 16) - (o.rotw() & 0xffff)) & 0xffff;
                    d0 = (d0 >>> 5) & 7;
                    int d1 = (o.framew() << 3) & 0xffff;
                    d0 = (d0 | d1) & 0xffff;
                    project(o.shape.frame[d0], o.xw(), o.yw(), o.zw(), o.scale & 0xffff, mode);
                }
                case SHAPE_1SC -> project(o.shape.frame[o.framew()], o.xw(), o.yw(), o.zw(), o.scale & 0xffff, mode);
                default -> project(o.shape.frame[o.framew()], o.xw(), o.yw(), o.zw(), 0x200, mode);
            }
        }
        for (Gore g = World.gore.first(); g != null; g = World.gore.next(g)) {
            project(g.shape, g.x, 0, g.z, 0x200, OBJ_NORM);
        }
    }

    /** calcangle2 : angle de la caméra vers l'objet. */
    private int angleTo(Obj o) {
        int d0 = (short) (camx - o.xw());
        int d1 = (short) (camz - o.zw());
        return Tables.angle(d0, d1) & 0xff;
    }

    /** calccamera. */
    private void camera(Obj p) {
        camx = (short) p.xw();
        int d0 = (short) (p.yw() + p.eyey);
        int d1 = Tables.CAMROTS[(p.bounce & 255) * 4 + 1];
        d1 = Fixed.hi(Fixed.muls(d1, 20));
        camy = (short) (d0 + d1);
        camz = (short) p.zw();
        int r = p.rotw() & 255;
        cm1 = Tables.CAMROTS[r * 4];
        cm2 = Tables.CAMROTS[r * 4 + 1];
        cm3 = Tables.CAMROTS[r * 4 + 2];
        cm4 = Tables.CAMROTS[r * 4 + 3];
        int ir = (-r) & 255;
        icm1 = Tables.CAMROTS[ir * 4];
        icm2 = Tables.CAMROTS[ir * 4 + 1];
        icm3 = Tables.CAMROTS[ir * 4 + 2];
        icm4 = Tables.CAMROTS[ir * 4 + 3];
    }

    // ------------------------------------------------------------------
    // Murs visibles
    // ------------------------------------------------------------------

    private Wall newWall() {
        if (nwalls == walls.length) walls = java.util.Arrays.copyOf(walls, nwalls * 2);
        Wall w = walls[nwalls];
        if (w == null) walls[nwalls] = w = new Wall();
        return w;
    }

    /** makewalls : les polygones des cellules proches, puis les polygones tournants. */
    private void makeWalls() {
        World.nextPass();
        inlist = null;
        Wall[] tail = {null};
        int d6 = (camx & 0xffff) >>> GRDSHFT, d7 = (camz & 0xffff) >>> GRDSHFT;
        short[] go = Tables.GRIDOFFS;
        for (int i = 0; i + 1 < go.length; i += 2) {
            int gx = go[i] + d6;
            if (Integer.compareUnsigned(gx, 32) >= 0) continue;
            int gz = go[i + 1] + d7;
            if (Integer.compareUnsigned(gz, 32) >= 0) continue;
            int idx = (gx + ((gz << 5) & 0xffff)) & 0xffff;
            int n = World.map.cell(idx, 0);
            if (n < 0) continue;
            int off = World.map.cell(idx, 1) & 0xffff;
            for (int k = 0; k <= n; k++) zone(World.zones[World.map.polyRef(off + k)], false, tail);
        }
        for (RotPoly rp = World.rotpolys.first(); rp != null; rp = World.rotpolys.next(rp)) {
            for (int i = 0; i < rp.num; i++) zone(World.zones[rp.first + i], true, tail);
        }
        makeOutList();
    }

    /** dothezone / dothezone2 / dothezone3 : transforme un polygone et l'ajoute s'il est vu de face. */
    private void zone(Zone z, boolean rot, Wall[] tail) {
        if (z.done == World.frame) return;
        z.done = World.frame;
        if (z.open < 0) return;
        int d0 = (short) (z.lx - camx), d1 = (short) (z.lz - camz);
        int d2 = (short) (z.rx - camx), d3 = (short) (z.rz - camz);
        if (rot) {
            if (d0 >= MAXZ || d0 <= -MAXZ) return;
            if (d1 >= MAXZ || d1 <= -MAXZ) return;
            if (d2 >= MAXZ || d2 <= -MAXZ) return;
            if (d3 >= MAXZ || d3 <= -MAXZ) return;
        }
        int lx = Fixed.swap((Fixed.muls(d0, cm1) + Fixed.muls(d1, cm2)) << 1);
        int lz = Fixed.swap((Fixed.muls(d0, cm3) + Fixed.muls(d1, cm4)) << 1);
        int rx = Fixed.swap((Fixed.muls(d2, cm1) + Fixed.muls(d3, cm2)) << 1);
        int rz = Fixed.swap((Fixed.muls(d2, cm3) + Fixed.muls(d3, cm4)) << 1);
        if (!((short) lz > 0) && (short) rz <= 0) return;
        if (!((short) lz < MAXZ) && (short) rz >= MAXZ) return;
        lx = Integer.rotateLeft(lx, EXSHFT);
        lz = Integer.rotateLeft(lz, EXSHFT);
        rx = Integer.rotateLeft(rx, EXSHFT);
        rz = Integer.rotateLeft(rz, EXSHFT);
        int a = (short) (lz - rz);
        int b = (short) (rx - lx);
        int c = Fixed.muls(lx, a) + Fixed.muls(lz, b);
        if (c < 0) return;
        Wall w = newWall();
        w.lx = (short) lx;
        w.lz = (short) lz;
        w.rx = (short) rx;
        w.rz = (short) rz;
        w.a = a;
        w.b = b;
        w.c = c;
        if ((short) lz > 0) {
            int q = ((short) lx << focshft) / (short) lz;
            if (q < -32768 || q > 32767) {
                w.lsx = minx;
            } else {
                q = (short) (q - 1);
                if (q >= maxx) return;
                w.lsx = q;
            }
        } else {
            w.lsx = minx;
        }
        if ((short) rz > 0) {
            int q = ((short) rx << focshft) / (short) rz;
            if (q < -32768 || q > 32767) {
                w.rsx = maxx;
            } else {
                q = (short) (q + 1);
                if (q < minx) return;
                w.rsx = q;
            }
        } else {
            w.rsx = maxx;
        }
        int nz = (short) lz, fz = (short) rz;
        if ((short) rz < (short) lz) {
            nz = (short) rz;
            fz = (short) lz;
        }
        w.nz = nz;
        w.fz = fz;
        System.arraycopy(z.t, 0, w.t, 0, 8);
        w.sc = z.sc;
        w.open = z.open & 0xffff;
        w.next = null;
        if (tail[0] == null) inlist = w;
        else tail[0].next = w;
        tail[0] = w;
        nwalls++;
    }

    /** makeoutlist : sort les murs du plus proche au plus lointain (tri par occultation). */
    private void makeOutList() {
        outlist = null;
        Wall outTail = null;
        while (inlist != null) {
            Wall a0 = inlist;
            Wall a2 = null;                      // prédécesseur de a0 (null = tête)
            Wall prev = null;
            for (Wall a1 = inlist; a1 != null; a1 = a1.next) {
                if (a1 != a0 && inFront(a0, a1)) {
                    a0 = a1;
                    a2 = prev;
                }
                prev = a1;
            }
            if (a2 == null) inlist = a0.next;
            else a2.next = a0.next;
            a0.next = null;
            if (outTail == null) outlist = a0;
            else outTail.next = a0;
            outTail = a0;
        }
    }

    private static boolean inFront(Wall a0, Wall a1) {
        if (a0.rsx < a1.lsx) return false;
        if (a0.lsx > a1.rsx) return false;
        if (a1.nz >= a0.fz) return false;
        if (a1.fz <= a0.nz) return true;
        if (a1.open != 0) return true;
        int e0 = (Fixed.muls(a1.lx - a0.lx, a1.a) + Fixed.muls(a1.lz - a0.lz, a1.b)) ^ a1.c;
        int e1 = (Fixed.muls(a1.lx - a0.rx, a1.a) + Fixed.muls(a1.lz - a0.rz, a1.b)) ^ a1.c;
        if ((e0 | e1) >= 0) return false;
        if ((e0 & e1) < 0) return true;
        int f0 = (Fixed.muls(a0.lx - a1.lx, a0.a) + Fixed.muls(a0.lz - a1.lz, a0.b)) ^ a0.c;
        int f1 = (Fixed.muls(a0.lx - a1.rx, a0.a) + Fixed.muls(a0.lz - a1.rz, a0.b)) ^ a0.c;
        if ((f0 & f1) < 0) return false;
        return (f0 | f1) >= 0;
    }

    // ------------------------------------------------------------------
    // Lancer de rayons par colonne
    // ------------------------------------------------------------------

    private static int divuRaw(int dividend, int divisorWord) {
        int div = divisorWord & 0xffff;
        if (div == 0) return -1;
        long dd = dividend & 0xffffffffL;
        long q = dd / div;
        if (q > 0xffff) return -1;
        return (int) (((dd % div) << 16) | q);
    }

    /** castwalls : pour chaque colonne, le mur plein le plus proche et les murs ajourés devant lui. */
    private void castWalls() {
        int ci = 0;
        int rot = (minx + 160) * 4;                 // la table commence à la colonne -160
        for (int d7 = minx; ; d7++, ci++, rot += 4) {
            int cr0 = castrots[rot], cr1 = castrots[rot + 1], cr2 = castrots[rot + 2], cr3 = castrots[rot + 3];
            Column vd = columns[ci];
            Wall w = outlist;
            boolean filled = false;
            for (; w != null; w = w.next) {
                if (d7 < w.lsx || d7 > w.rsx) continue;
                int d0 = Fixed.muls(w.lx, cr0) + Fixed.muls(w.lz, cr1);
                if (d0 > 0) continue;
                int d1 = Fixed.muls(w.rx, cr0) + Fixed.muls(w.rz, cr1);
                if (d1 < 0) continue;
                d1 = Fixed.swap(d1 - d0);
                int frac;
                if ((short) d1 <= 0) frac = 0x7fff;
                else frac = ((divuRaw(-d0, d1) & 0xffff) >>> 1);
                frac &= 0xffff;
                if (Integer.compareUnsigned(frac, w.open & 0xffff) < 0) continue;
                int lz = (Fixed.muls(w.lx, cr2) + Fixed.muls(w.lz, cr3)) << 1;
                int rz = (Fixed.muls(w.rx, cr2) + Fixed.muls(w.rz, cr3)) << 1;
                int d2 = Fixed.swap(rz - lz);
                d2 = Fixed.muls(d2, frac);
                d2 = (d2 << 1) + lz;
                d2 = Fixed.swap(d2);
                if ((short) d2 < 8) continue;
                if (Integer.compareUnsigned(d2 & 0xffff, (MAXZ << EXSHFT) & 0xffff) >= 0) break;
                if (fillColumn(vd, w, frac, d2, d7)) continue;
                filled = true;
                break;
            }
            if (!filled && w == null) {
                vd.z = 32767;
                vd.data = null;
            }
            if (d7 + 1 >= maxx) return;
        }
    }

    /** Remplit la colonne {@code vd} (ou, pour un mur ajouré, une bande triée avec les sprites). */
    private boolean fillColumn(Column vd, Wall w, int frac, int d2z, int d7) {
        Column a0 = vd;
        int d0 = frac;
        int d1 = (short) w.sc;
        if (d1 > 0) d0 = Fixed.mulu(d1, d0);
        else d0 = (d0 << 1) >>> (-d1 & 63);
        int tsel = Fixed.swap(d0) & 7;
        int tex = w.t[tsel] & 0xff;
        TexRef t = World.texture(tex);
        d0 = Fixed.swap(d0 << 6) & 63;
        int off = t.off() + d0 * 65;
        int z = ((short) d2z >> EXSHFT) & 0xffff;
        if (t.data()[off] != 0) a0 = makeStrip(d7, z);
        off += 1;
        a0.data = t.data();
        a0.off = off;
        a0.z = z;
        a0.pal = Palettes.darktable[z] & 0xffff;
        int y1 = ((short) (-256 - camy) << focshft) / (short) z;
        int y2 = ((short) (-camy) << focshft) / (short) z;
        a0.y = (short) y1;
        a0.h = (short) (y2 - y1);
        int d5 = (short) -(short) (-256 - camy);
        int adj = (short) camy <= -128 ? -1 : 0;
        d5 = (short) (d5 + adj);
        d5 = (d5 & 0xffff) << 16;
        int d3b = (short) -y1;
        if (d3b != 0) d5 = (int) ((d5 & 0xffffffffL) / (d3b & 0xffffffffL));
        d5 >>= 2;
        a0.ystep = d5;
        return a0 != vd;
    }

    /** makestrip : une bande de mur ajouré, insérée dans la liste triée des sprites. */
    private Column makeStrip(int x, int z) {
        if (nstrips == strips.length) strips = java.util.Arrays.copyOf(strips, nstrips * 2);
        Column c = strips[nstrips];
        if (c == null) strips[nstrips] = c = new Column();
        nstrips++;
        Shape s = newShape();
        s.x = x;
        s.z = (short) z;
        s.frame = null;
        s.strip = c;
        insertSorted(s, false);
        return c;
    }

    private Shape newShape() {
        if (nshapes == shapes.length) shapes = java.util.Arrays.copyOf(shapes, nshapes * 2);
        Shape s = shapes[nshapes];
        if (s == null) shapes[nshapes] = s = new Shape();
        nshapes++;
        return s;
    }

    /**
     * Insère {@code s} dans la liste triée par Z décroissant. Un sprite passe devant les entrées de
     * même Z ({@code ble}), une bande derrière ({@code blt}).
     */
    private void insertSorted(Shape s, boolean sprite) {
        Shape prev = null;
        for (Shape c = shapelist; c != null; prev = c, c = c.next) {
            boolean before = sprite ? s.z > c.z : s.z >= c.z;
            if (before) {
                s.next = c;
                if (prev == null) shapelist = s;
                else prev.next = s;
                return;
            }
        }
        s.next = null;
        if (prev == null) shapelist = s;
        else prev.next = s;
    }

    /** drawshape_q : projette un sprite et l'insère dans la liste triée. */
    private void project(AnimSet.Frame f, int x, int y, int z, int scale, int mode) {
        int d0 = (short) (x - camx);
        int d1 = (short) (y - camy);
        int d2 = (short) (z - camz);
        int zz = Fixed.swap((Fixed.muls(d0, cm3) + Fixed.muls(d2, cm4)) << 1);
        if ((short) zz <= 0) return;
        if (Integer.compareUnsigned(zz & 0xffff, MAXZ) >= 0) return;
        zz = (short) zz;
        int xx = (short) Fixed.swap((Fixed.muls(d0, cm1) + Fixed.muls(d2, cm2)) << 1);
        Shape s = newShape();
        s.x = xx;
        s.y = d1;
        s.z = zz;
        s.frame = f;
        s.scale = scale;
        s.mode = mode;
        s.strip = null;
        insertSorted(s, true);
    }

    // ------------------------------------------------------------------
    // Dessin des murs
    // ------------------------------------------------------------------

    private void renderWalls() {
        for (int col = 0; col < width; col++) drawStrip(col, columns[col], false);
    }

    /** drawstrip : une colonne de mur ; {@code holed} = mur ajouré (les trous teintent le fond). */
    private void drawStrip(int col, Column vd, boolean holed) {
        int d6 = hite;
        byte[] data = vd.data;
        if (data == null) return;
        int d5 = (short) vd.h;
        int d1 = vd.ystep;
        int d0 = (short) (vd.y + maxy);
        int p = col;
        if (d0 >= 0) {
            p += d0 * width;
            int d2 = d0 + d5 - d6;
            if (d2 > 0) {
                d5 -= d2;
                if (d5 <= 0) return;
            }
            d0 = 0;
        } else {
            d5 += d0;
            if (d5 <= 0) return;
            d0 = -d0;
            d0 = (int) ((d0 & 0xffffffffL) * (d1 & 0xffffffffL));
            if (d6 < d5) d5 = d6;
        }
        d5 -= 1;
        int vs = Fixed.swap(d0);
        int step = Fixed.swap(d1);
        int mask = 0;
        if (holed) {
            int i = BLCOLS + (vd.off >= 1 ? data[vd.off - 1] : 0);
            mask = i >= 0 && i < STRIPANDS.length ? STRIPANDS[i] : 0;
            vs = vs - step;
        } else {
            int low = (vs & 0xffff) - (step & 0xffff);
            vs = (vs & 0xffff0000) | (low & 0xffff);
        }
        long prime = (vs & 0xffffffffL) + (step & 0xffffffffL);
        vs = (int) prime;
        int x = (int) (prime >>> 32) & 1;
        short[] pal = palette.data;
        int pbase = Palettes.offs[vd.pal];
        for (int i = 0; i <= d5; i++) {
            int ti = vd.off + (short) vs;
            int texel = ti >= 0 && ti < data.length ? data[ti] & 0xff : 0;
            if (!holed || texel != 0) fb[p] = pal[pbase + texel] & 0xffff;
            else fb[p] &= mask;
            p += width;
            long s = (vs & 0xffffffffL) + (step & 0xffffffffL) + x;
            vs = (int) s;
            x = (int) (s >>> 32) & 1;
        }
    }

    // ------------------------------------------------------------------
    // Sols et plafonds
    // ------------------------------------------------------------------

    /** flat : sol ({@code yadd} = -1) ou plafond (+1), ligne par ligne, sur le fond encore vide. */
    private void flat(int ypos, int yadd, int firsty, byte[] tex) {
        int flatcam = ((short) ypos) << focshft;
        int d7 = firsty;
        int row = d7 + maxy;
        short[] pal = palette.data;
        while (true) {
            if ((short) d7 == 0) return;
            int z = flatcam / (short) d7;
            if (Integer.compareUnsigned(z & 0xffff, MAXZ) >= 0) return;
            z = (short) z;
            int pbase = Palettes.offs[Palettes.darktable[z] & 0xffff];
            int leftX = Fixed.muls(z, minx) >> focshft;
            int rightX = Fixed.muls(z, maxx) >> focshft;
            int wX1 = (Fixed.muls(leftX, icm1) + Fixed.muls(z, icm2)) << 1;
            int wZ1 = (Fixed.muls(leftX, icm3) + Fixed.muls(z, icm4)) << 1;
            int wX2 = (Fixed.muls(rightX, icm1) + Fixed.muls(z, icm2)) << 1;
            int wZ2 = (Fixed.muls(rightX, icm3) + Fixed.muls(z, icm4)) << 1;
            int xadd = (wX2 - wX1) / width;
            int zadd = (wZ2 - wZ1) / width;
            int X = wX1 + (camx << 16);
            int Z = wZ1 + (camz << 16);
            int p = row * width;
            for (int px = 0; px < width; px++, p++) {
                if (fb[p] == 0) {
                    int xi = (X >> 16) & 127, zi = (Z >> 16) & 127;
                    fb[p] = pal[pbase + (tex[(xi << 7) + zi] & 0xff)] & 0xffff;
                }
                X += xadd;
                Z += zadd;
            }
            d7 = (short) (d7 + yadd);
            row += yadd;
        }
    }

    // ------------------------------------------------------------------
    // Sprites, murs ajourés, sang
    // ------------------------------------------------------------------

    private void drawShapes() {
        for (Shape s = shapelist; s != null; s = s.next) {
            if (s.frame == null) drawStrip(s.x + maxx, s.strip, true);
            else drawSprite(s);
        }
    }

    private void drawSprite(Shape s) {
        AnimSet.Frame f = s.frame;
        int d2 = s.z;
        int d7 = (short) s.scale;
        int d0 = s.x - (Fixed.muls(f.xhandle, d7) >> 8);
        int d1 = s.y - (Fixed.muls(f.yhandle, d7) >> 8);
        if (d2 == 0) return;
        int sx = (d0 << focshft) / d2;
        if (sx >= maxx) return;
        int sy = (d1 << focshft) / d2;
        if (sy >= maxy) return;
        int spriteW = (short) f.w, spriteH = (short) f.h;
        int sw = (Fixed.muls(spriteW, d7) >> (8 - focshft)) / d2;
        if (sw <= 0) return;
        int sh = (Fixed.muls(spriteH, d7) >> (8 - focshft)) / d2;
        if (sh <= 0) return;
        int xstep = (spriteW << 16) / sw;
        int startcol, srcX, scw = sw;
        sx += maxx;
        if (sx < 0) {
            scw += sx;
            if (scw <= 0) return;
            srcX = (-sx) * xstep;
            startcol = 0;
            if (scw > width) scw = width;
        } else {
            startcol = sx;
            int over = sx + scw - width;
            if (over > 0) {
                scw -= over;
                if (scw <= 0) return;
            }
            srcX = xstep >> 1;
        }
        int ystep = (spriteH << 16) / sh;
        int base = 0, sch = sh, srcY;
        sy += maxy;
        if (sy < 0) {
            sch += sy;
            if (sch <= 0) return;
            srcY = (-sy) * ystep;
            if (sch > hite) sch = hite;
        } else {
            base = sy * width;
            int over = sy + sch - hite;
            if (over > 0) {
                sch -= over;
                if (sch <= 0) return;
            }
            srcY = ystep >> 1;
        }
        short[] pal = palette.data;
        int pbase = Palettes.offs[Palettes.darktable[d2] & 0xffff];
        int height = f.h & 0xffff;
        int zu = d2 & 0xffff;
        for (int c = 0; c < scw; c++, srcX += xstep) {
            int col = startcol + c;
            int p = base + col;
            int colOff = (srcX >> 16) * height;
            if (Integer.compareUnsigned(zu, columns[col].z & 0xffff) < 0) {
                int y = srcY;
                for (int r = 0; r < sch; r++, y += ystep, p += width) {
                    int texel = f.px(colOff + (y >> 16));
                    if (texel == 0) continue;
                    switch (s.mode) {
                        case OBJ_INVS -> fb[p] = (fb[p] & 0xeee) >>> 1;
                        case OBJ_TRANS -> fb[p] = ((pal[pbase + texel] & 0xeee) + (fb[p] & 0xeee)) >>> 1;
                        default -> fb[p] = pal[pbase + texel] & 0xffff;
                    }
                }
            } else if (s.mode == OBJ_NORM && thermo != 0) {
                int y = srcY;
                for (int r = 0; r < sch; r++, y += ystep, p += width) {
                    int texel = f.px(colOff + (y >> 16));
                    if (texel != 0) fb[p] = pal[pbase + texel] & 0x00f;
                }
            }
        }
    }

    /** drawblood : une goutte par pixel ; trop près, elle éclabousse l'écran ({@link #scrnblood}). */
    private void drawBlood() {
        scrnblood = false;
        for (Blood b = World.blood.first(); b != null; b = World.blood.next(b)) {
            int d6 = b.color;
            if (d6 == 0) continue;
            int d0 = (short) (Fixed.hi(b.x) - camx);
            int d1 = Fixed.hi(b.y);
            if ((short) d1 > 0) d1 = (short) -d1;
            d1 = (short) (d1 - camy);
            int d2 = (short) (Fixed.hi(b.z) - camz);
            int x = (short) Fixed.swap((Fixed.muls(d0, cm1) + Fixed.muls(d2, cm2)) << 1);
            int z = (short) Fixed.swap((Fixed.muls(d0, cm3) + Fixed.muls(d2, cm4)) << 1);
            if (z == 0) continue;
            if (Integer.compareUnsigned(z & 0xffff, MAXZ) >= 0) continue;
            int px = ((short) x << focshft) / z;
            if (px < minx || px >= maxx) continue;
            int py = ((short) d1 << focshft) / z;
            if (py < miny || py >= maxy) continue;
            if (Integer.compareUnsigned(z & 0xffff, 40) >= 0 || Fixed.hi(b.y) > 0) {
                px += maxx;
                py += maxy;
                int dark = Palettes.darktable[z] & 0xffff;
                fb[py * width + px] = STRIPANDS[BLCOLS + dark] & d6 & 0xffff;
            } else {
                scrnblood = true;
                b.color = 0;
            }
        }
    }
}
