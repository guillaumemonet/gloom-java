package gloom.engine;

import gloom.Assets;
import gloom.res.AnimSet;
import gloom.res.LevelMap;
import gloom.res.Tables;

import java.io.IOException;

/**
 * L'état du niveau en cours : carte, polygones, textures, listes d'objets, entrées des joueurs,
 * drapeaux de fin. Charge un niveau ({@link #load}) et fait avancer la géométrie animée (textures
 * animées, polygones tournants, portes) et les programmes d'événements de la carte.
 */
public final class World {

    public static final int MAXOBJECTS = 256, MAXDOORS = 16, MAXBLOOD = 128, MAXGORE = 128, MAXROTPOLYS = 32;

    public static Pool<Obj> objects;
    public static Pool<Door> doors;
    public static Pool<Blood> blood;
    public static Pool<Gore> gore;
    public static Pool<RotPoly> rotpolys;

    /** Joueurs ; {@link #BLOCKED} marque une place réservée (partie à un joueur : pas de joueur 2). */
    public static Obj player1, player2;
    public static final Obj BLOCKED = new Obj();

    public static LevelMap map;
    public static Zone[] zones;
    /** 8 écrans × 20 textures de 64 colonnes × 65 octets (1er octet de colonne : transparence). */
    public static final TexRef[] textures = new TexRef[160];
    private static int[][] anims;

    /** Sol et plafond (128×128) ; null si la tuile n'en a pas. */
    public static byte[] floor, roof;

    /** Balles et étincelles des 5 armes. */
    public static final AnimSet[] bullets = new AnimSet[5], sparks = new AnimSet[5];

    /** Entrées par manette : (tourner, avancer, tirer, pas de côté) ; et celles du joueur en cours. */
    public static final short[][] joy = new short[8][4];
    public static short joyx, joyy, joyb, joys;

    /** Numéro de passe pour ne traiter qu'une fois chaque polygone (zone.done). */
    public static int frame;
    /** Compteur d'images : la logique tourne une image sur deux. */
    public static int framecnt;
    /** Fin de niveau : 1 quitter, 2 mort, 3 terminé ; finished2 = sortie en cours. */
    public static short finished, finished2;
    /** 0 : les morceaux disparaissent au sol ; sinon ils y restent. */
    public static short mode;
    /** Tête de mort qui aspire l'âme d'un joueur, le joueur aspiré, et l'angle d'aspiration (-1 = aucun). */
    public static Obj sucking, sucker;
    public static int suckAngle = -1;
    /** Points de réapparition des joueurs 1 et 2. */
    public static short p1x, p1z, p1r, p2x, p2z, p2r;
    /**
     * Type de partie (gametype) : 0 un joueur, 1 deux joueurs ensemble, 2 combat à deux. À deux, la
     * carte fait apparaître le joueur 2 et les monstres visent le joueur le plus proche.
     */
    public static int gametype;
    /** Objet qui a déclenché l'événement en cours. */
    public static Obj eventobj;
    static boolean doorsfxflag;
    public static short changedtxt;

    private World() {
    }

    /**
     * Démarre le niveau : graines du hasard, chargement, apparition des objets de l'événement 1 ;
     * renvoie le joueur (ou une caméra de secours si la carte n'en a pas) et retient son point de
     * réapparition.
     */
    public static Obj start(String mapName, String tile) {
        mode = 1;
        Rng.MAIN.seed(12345);
        Rng.FX.seed(54321);
        load(mapName, tile);
        Obj p = player1;
        if (p == null) {
            p = new Obj();
            p.eyey = -110;
            p.x = (16 * 256 + 128) << 16;
            p.z = (16 * 256 + 128) << 16;
        }
        p1x = (short) p.xw();
        p1z = (short) p.zw();
        p1r = (short) p.rotw();
        Obj q = player2;
        if (gametype != 0 && q != null) {
            p2x = (short) q.xw();
            p2z = (short) q.zw();
            p2r = (short) q.rotw();
        }
        return p;
    }

    // ------------------------------------------------------------------
    // Chargement
    // ------------------------------------------------------------------

    /** Charge la carte {@code maps/<mapName>} avec la tuile sol/plafond {@code tile}. */
    public static void load(String mapName, String tile) {
        if (!Palettes.permanentDone()) {
            Palettes.beginPermanent();
            loadWeapons();
            loadShape(ObjType.TYPES[0].shape);              // joueur
            loadShape(ObjType.TYPES[2].shape);              // bonus
            Palettes.endPermanent();
        }
        loadTile(tile);
        byte[] data = read("maps/" + mapName);
        if (data == null) throw new IllegalStateException("map introuvable: maps/" + mapName);
        map = new LevelMap(data);
        zones = Zone.load(map);
        Palettes.beginTextures();
        loadTextures();
        anims = loadAnims();

        objects = new Pool<>(MAXOBJECTS, Obj::new);
        doors = new Pool<>(MAXDOORS, Door::new);
        blood = new Pool<>(MAXBLOOD, Blood::new);
        gore = new Pool<>(MAXGORE, Gore::new);
        rotpolys = new Pool<>(MAXROTPOLYS, RotPoly::new);

        for (ObjType.Shape s : ObjType.MONSTERS) { s.main = null; s.chunks = null; }
        preloadObjects(1);
        Palettes.build();

        player1 = null;
        player2 = gametype == 0 ? BLOCKED : null;
        execEvent(1);
    }

    private static void loadWeapons() {
        for (int i = 0; i < 5; i++) bullets[i] = anim(read("bullet" + (i + 1) + ".bin"));
        for (int i = 0; i < 5; i++) sparks[i] = anim(read("sparks" + (i + 1) + ".bin"));
        for (AnimSet a : bullets) remapAnim(a);
        for (AnimSet a : sparks) remapAnim(a);
        for (int i = 0; i < 5; i++) { ObjType.WEAPON[i].main = bullets[i]; ObjType.WEAPON[i].chunks = sparks[i]; }
    }

    private static void loadTile(String tile) {
        floor = read("txts/floor" + tile);
        roof = read("txts/roof" + tile);
        Palettes.beginLevel();
        if (floor != null) { Palettes.addPalette(palette(floor, 128 * 128)); Palettes.remap(floor, 0, 128 * 128); }
        if (roof != null) { Palettes.addPalette(palette(roof, 128 * 128)); Palettes.remap(roof, 0, 128 * 128); }
        Palettes.endTile();
    }

    /** loadtxts : 20 textures par fichier ; un fichier absent ne fait pas avancer les emplacements. */
    private static void loadTextures() {
        // pas de remise à zéro : un emplacement non rechargé garde la texture du niveau précédent
        int slot = 0;
        for (String name : map.textureNames()) {
            if (name.isEmpty()) continue;
            byte[] t = read("txts/" + name);
            if (t == null) continue;
            int pal = s32(t, 0);
            Palettes.addPalette(palette(t, pal));
            Palettes.remap(t, 4, pal);
            for (int i = 0; i < 20; i++) textures[slot++] = new TexRef(t, 4 + i * 64 * 65);
        }
    }

    /** Texture {@code i} (une texture absente se lit comme des zéros). */
    public static TexRef texture(int i) {
        TexRef t = i >= 0 && i < textures.length ? textures[i] : null;
        return t != null ? t : TexRef.NONE;
    }

    private static int[][] loadAnims() {
        java.util.List<int[]> l = new java.util.ArrayList<>();
        for (int o = map.anim; ; o += 8) {
            int n = map.u16(o);
            if (n == 0) break;
            l.add(new int[]{n, map.u16(o + 2), map.u16(o + 4), map.s16(o + 6)});
        }
        return l.toArray(new int[0][]);
    }

    /** loadanobj : charge (une seule fois) les sprites d'un type et ses morceaux, et les renumérote. */
    static void loadShape(ObjType.Shape s) {
        if (s.file == null) return;
        if (s.main == null) {
            s.main = anim(read(s.file));
            if (s.main != null) remapAnim(s.main);
        }
        if (s.chunks != null) return;
        s.chunks = anim(read(s.file + "2"));
        if (s.chunks != null) remapAnim(s.chunks);
    }

    /** remapanim : ajoute la palette du sprite et renumérote toutes ses images. */
    static void remapAnim(AnimSet a) {
        Palettes.addPalette(a.palette);
        for (AnimSet.Frame f : a.frame) Palettes.remap(f.data, f.off, f.off + (f.w & 0xffff) * (f.h & 0xffff));
    }

    /** Charge les sprites des types listés par les opérations « charger » de l'événement {@code ev}. */
    private static void preloadObjects(int ev) {
        int o = map.eventStart(ev);
        while (true) {
            int op = map.u16(o);
            o += 2;
            switch (op) {
                case 0: return;
                case 1: o += 10; break;
                case 2: o += 2; break;
                case 3: o += 8; break;
                case 5: o += 4; break;
                case 6: o += 8; break;
                case 4:
                    while (map.s16(o) >= 0) { loadShape(ObjType.TYPES[map.u16(o)].shape); o += 2; }
                    o += 2;
                    break;
                default: return;
            }
        }
    }

    private static AnimSet anim(byte[] b) {
        return b == null ? null : new AnimSet(b);
    }

    private static short[] palette(byte[] b, int o) {
        int n = ((b[o] & 0xff) << 8) | (b[o + 1] & 0xff);
        short[] p = new short[n + 1];
        p[0] = (short) n;
        for (int i = 0; i < n; i++) p[i + 1] = (short) (((b[o + 2 + 2 * i] & 0xff) << 8) | (b[o + 3 + 2 * i] & 0xff));
        return p;
    }

    private static int s32(byte[] b, int o) {
        return ((b[o] & 0xff) << 24) | ((b[o + 1] & 0xff) << 16) | ((b[o + 2] & 0xff) << 8) | (b[o + 3] & 0xff);
    }

    static byte[] read(String path) {
        try {
            return Assets.read(path);
        } catch (IOException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Une passe de logique
    // ------------------------------------------------------------------

    /** Une image : la logique (géométrie, sang, objets) tourne une image sur deux. */
    public static boolean tick() {
        framecnt = (framecnt + 1) & 0xffff;
        if ((framecnt & 1) == 0) return false;
        animateTextures();
        rotatePolys();
        moveDoors();
        Actors.moveBlood();
        Actors.run();
        return true;
    }

    /** Pose les entrées de la manette {@code n}. */
    public static void setInput(int n, int x, int y, int b, int s) {
        joy[n][0] = (short) x;
        joy[n][1] = (short) y;
        joy[n][2] = (short) b;
        joy[n][3] = (short) s;
    }

    /** incframe : nouvelle passe ; au bouclage du compteur, les marques des polygones sont effacées. */
    public static void nextPass() {
        frame = (frame + 1) & 0xffff;
        if (frame != 0) return;
        for (Zone z : zones) z.done = 0;
        frame = 1;
    }

    // ------------------------------------------------------------------
    // Géométrie animée
    // ------------------------------------------------------------------

    /** doanims : fait tourner les images des textures animées. */
    static void animateTextures() {
        for (int[] a : anims) {
            int n = a[0], first = a[1], delay = a[2];
            a[3] = (short) (a[3] - 1);
            if (a[3] > 0) continue;
            a[3] = delay;
            TexRef save = textures[first];
            for (int i = 0; i < n - 1; i++) textures[first + i] = textures[first + i + 1];
            textures[first + n - 1] = save;
        }
    }

    /** dorots : polygones tournants et déformations. */
    static void rotatePolys() {
        for (RotPoly rp = rotpolys.first(); rp != null; rp = rotpolys.next(rp)) {
            if (rp.speed == 0) continue;
            rp.rot = (short) (rp.rot + rp.speed);
            int r = rp.rot;
            if ((rp.flags & 1) != 0) { morph(rp, r); continue; }
            int m = (r & 1023) * 4;
            short[] t = Tables.CAMROTS2;
            int prev = rp.first + rp.num - 1, cur = rp.first, v = 0;
            for (int i = 0; i < rp.num; i++, v += 4) {
                Zone z = zones[cur], p = zones[prev];
                short x = (short) (rotX(rp.verts[v], rp.verts[v + 1], t, m) + rp.cx);
                short zz = (short) (rotZ(rp.verts[v], rp.verts[v + 1], t, m) + rp.cz);
                z.lx = x; z.lz = zz;
                p.rx = x; p.rz = zz;
                short na = (short) rotX(rp.verts[v + 2], rp.verts[v + 3], t, m);
                short nb = (short) rotZ(rp.verts[v + 2], rp.verts[v + 3], t, m);
                z.na = na; z.nb = nb;
                z.a = (short) -nb; z.b = na;
                prev = cur;
                cur++;
            }
        }
    }

    private static int rotX(int x, int z, short[] t, int m) {
        return Fixed.hi((Fixed.muls(x, t[m]) + Fixed.muls(z, t[m + 1])) << 1);
    }

    private static int rotZ(int x, int z, short[] t, int m) {
        return Fixed.hi((Fixed.muls(x, t[m + 2]) + Fixed.muls(z, t[m + 3])) << 1);
    }

    private static void morph(RotPoly rp, int r) {
        if (r <= 0) {
            r = 0;
            rp.speed = (short) -rp.speed;
            rp.rot = 0;
        } else if (r >= 0x4000) {
            r = 0x4000;
            if ((rp.flags & 2) != 0) rp.speed = (short) -rp.speed; else rp.speed = 0;
            rp.rot = (short) r;
        }
        int prev = rp.first + rp.num - 1, cur = rp.first;
        for (int i = 0, v = 0; i < rp.num; i++, v += 4) {
            short x = (short) (Fixed.hi(Fixed.muls(rp.verts[v], r) << 2) + rp.verts[v + 2]);
            short z = (short) (Fixed.hi(Fixed.muls(rp.verts[v + 1], r) << 2) + rp.verts[v + 3]);
            zones[cur].lx = x; zones[cur].lz = z;
            zones[prev].rx = x; zones[prev].rz = z;
            prev = cur;
            cur++;
        }
        for (int i = 0; i < rp.num; i++) {
            Zone z = zones[rp.first + i];
            int[] n = normal((short) (z.rx - z.lx), (short) (z.rz - z.lz));
            z.na = (short) n[0]; z.nb = (short) n[1];
            z.a = (short) -n[1]; z.b = (short) n[0];
        }
    }

    /** calcnormvec : vecteur (x, z) ramené à une longueur de 32766. */
    static int[] normal(int x, int z) {
        int sq = Fixed.muls(x, x) + Fixed.muls(z, z);
        int k = 0x10000;
        while (Integer.compareUnsigned(sq, 16384) >= 0) {
            sq >>= 1;
            k = (int) (((k & 0xffffffffL) * 92681L) >> 16);
        }
        int root = Tables.SQR[(sq & 0xfffe) >> 1];
        int len = Fixed.hi((int) ((root & 0xffffffffL) * (k & 0xffffffffL)));
        int big = Math.max(Math.abs((short) x), Math.abs((short) z));
        if (Fixed.ltu(len, big)) len = big;
        int d = (short) len;
        int nx = ((x & 0xffff) << 16) / d * 32766;
        int nz = ((z & 0xffff) << 16) / d * 32766;
        return new int[]{Fixed.hi(nx), Fixed.hi(nz)};
    }

    /** dodoors : avance l'ouverture des portes ; une porte arrivée en butée est retirée. */
    static void moveDoors() {
        for (Door d = doors.first(); d != null; ) {
            Door next = doors.next(d);
            Zone z = d.zone;
            d.frac = (short) (d.frac + d.fracadd);
            int f = d.frac;
            z.open = (short) (f + f);
            int dx = (short) (d.rx - d.lx);
            short lx = (short) (d.lx - (short) Fixed.hi(Fixed.muls(dx, f) << 2));
            z.lx = lx;
            z.rx = (short) (lx + dx);
            int dz = (short) (d.rz - d.lz);
            short lz = (short) (d.lz - (short) Fixed.hi(Fixed.muls(dz, f) << 2));
            z.lz = lz;
            z.rz = (short) (lz + dz);
            if (f == 0 || f == 0x4000) doors.remove(d);
            d = next;
        }
    }

    // ------------------------------------------------------------------
    // Événements
    // ------------------------------------------------------------------

    /** execevent : exécute le programme de l'événement {@code n}. */
    public static void execEvent(int n) {
        doorsfxflag = false;
        int o = map.eventStart(n);
        while (true) {
            int op = map.u16(o);
            o += 2;
            if (op == 0) break;
            switch (op) {
                case 1 -> o = Actors.addObject(o);
                case 2 -> o = openDoor(o);
                case 3 -> o = teleport(o);
                case 4 -> {
                    while (map.s16(o) >= 0) { loadShape(ObjType.TYPES[map.u16(o)].shape); o += 2; }
                    o += 2;
                }
                case 5 -> o = changeTexture(o);
                case 6 -> o = startRotPolys(o);
                default -> System.err.println("[execevent] opcode inconnu " + op);
            }
        }
        if (doorsfxflag) {
            doorsfxflag = false;
            Sound.play(Sound.door, 64, 2);
        }
    }

    private static int openDoor(int o) {
        doorsfxflag = true;
        Door d = doors.addLast();
        Zone z = zones[map.u16(o)];
        d.zone = z;
        d.lx = z.lx; d.lz = z.lz;
        d.rx = z.rx; d.rz = z.rz;
        d.frac = 0;
        d.fracadd = 0x100;
        return o + 2;
    }

    private static int changeTexture(int o) {
        Zone z = zones[map.u16(o)];
        int t = map.u16(o + 2);
        changedtxt = (short) t;
        z.t[0] = (byte) t;
        return o + 4;
    }

    private static int startRotPolys(int o) {
        RotPoly rp = rotpolys.addLast();
        if (rp == null) return o + 8;
        doorsfxflag = true;
        int first = map.u16(o), num = map.u16(o + 2), speed = map.u16(o + 4), flags = map.u16(o + 6);
        rp.rot = 0;
        rp.num = (short) num;
        rp.speed = (short) speed;
        rp.flags = (short) flags;
        rp.first = first;
        if ((flags & 1) != 0) {
            for (int i = 0, v = 0; i < num; i++, v += 4) {
                Zone to = zones[first + num + i], from = zones[first + i];
                rp.verts[v] = (short) (to.lx - from.lx);
                rp.verts[v + 1] = (short) (to.lz - from.lz);
                rp.verts[v + 2] = from.lx;
                rp.verts[v + 3] = from.lz;
            }
        } else {
            int sx = 0, sz = 0;
            for (int i = 0; i < num; i++) { sx += zones[first + i].lx; sz += zones[first + i].lz; }
            int cx = Fixed.divu(sx, num), cz = Fixed.divu(sz, num);
            rp.cx = (short) cx;
            rp.cz = (short) cz;
            for (int i = 0, v = 0; i < num; i++, v += 4) {
                Zone z = zones[first + i];
                rp.verts[v] = (short) (z.lx - (short) cx);
                rp.verts[v + 1] = (short) (z.lz - (short) cz);
                rp.verts[v + 2] = z.na;
                rp.verts[v + 3] = z.nb;
            }
        }
        return o + 8;
    }

    /** exec_teleport : arme la téléportation de l'objet déclencheur (pas la machine « lock »). */
    private static int teleport(int o) {
        Obj p = eventobj;
        p.telex = (short) map.s16(o);
        int lock = map.s16(o + 2);
        p.telez = (short) map.s16(o + 4);
        p.telerot = (short) map.s16(o + 6);
        o += 8;
        if ((finished | finished2) != 0) return o;
        if (lock != 0) return o;
        p.pixsizeadd = 2;
        Sound.play(Sound.teleport, 64, 10);
        return o;
    }
}
