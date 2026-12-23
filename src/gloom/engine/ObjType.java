package gloom.engine;

import gloom.res.AnimSet;

/**
 * Définition d'un type d'objet (table {@code objinfo} de l'original) : 24 types, numérotés comme
 * dans les cartes. {@link #copyTo} pose ces valeurs sur un objet qui apparaît.
 */
public final class ObjType {

    /** Où l'objet créé est retenu : un seul joueur 1, un seul joueur 2, les autres sans limite. */
    public enum Slot { PLAYER1, PLAYER2, DUMMY }

    /** Fichier de sprites d'un type, chargé à la demande, et ses morceaux (même nom suivi de « 2 »). */
    public static final class Shape {
        final String file;
        AnimSet main, chunks;

        Shape(String file) {
            this.file = file;
        }
    }

    public static final Shape PLAYER = new Shape("objs/player"), TOKENS = new Shape("objs/tokens"),
            MARINE = new Shape("objs/marine"), BALDY = new Shape("objs/baldy"), TERRA = new Shape("objs/terra"),
            GHOUL = new Shape("objs/ghoul"), DEMON = new Shape("objs/demon"), PHANTOM = new Shape("objs/phantom"),
            LIZARD = new Shape("objs/lizard"), DEATHHEAD = new Shape("objs/deathhead"), DRAGON = new Shape("objs/dragon"),
            TROLL = new Shape("objs/troll");
    /** Armes : balle et étincelles de chacune des 5 armes (fichiers inclus à la compilation). */
    public static final Shape[] WEAPON = {new Shape(null), new Shape(null), new Shape(null), new Shape(null), new Shape(null)};

    static final Shape[] MONSTERS = {MARINE, BALDY, TERRA, GHOUL, DEMON, PHANTOM, LIZARD, DEATHHEAD, DRAGON, TROLL};

    final Slot slot;
    final int rotspeed, movspeed;
    final Shape shape;
    final Logic logic;
    final Draw render;
    final Hit hit;
    final Die die;
    final short eyey, firey, gutsy, othery, colltype, collwith, cntrl, damage, hitpoints, think;
    final int frame, framespeed;
    final short base, range, weapon;
    final int reload, reloadcnt;
    final short hurtpause, punchrate, bouncecnt, something, scale, apad, blood, ypad;

    private ObjType(Slot slot, int rotspeed, int movspeed, Shape shape, Logic logic, Draw render, Hit hit, Die die,
                    int eyey, int firey, int gutsy, int othery, int colltype, int collwith, int cntrl, int damage,
                    int hitpoints, int think, int frame, int framespeed, int base, int range, int weapon, int reload,
                    int reloadcnt, int hurtpause, int punchrate, int bouncecnt, int something, int scale, int apad,
                    int blood, int ypad) {
        this.slot = slot;
        this.rotspeed = rotspeed;
        this.movspeed = movspeed;
        this.shape = shape;
        this.logic = logic;
        this.render = render;
        this.hit = hit;
        this.die = die;
        this.eyey = (short) eyey;
        this.firey = (short) firey;
        this.gutsy = (short) gutsy;
        this.othery = (short) othery;
        this.colltype = (short) colltype;
        this.collwith = (short) collwith;
        this.cntrl = (short) cntrl;
        this.damage = (short) damage;
        this.hitpoints = (short) hitpoints;
        this.think = (short) think;
        this.frame = frame;
        this.framespeed = framespeed;
        this.base = (short) base;
        this.range = (short) range;
        this.weapon = (short) weapon;
        this.reload = reload & 0xff;
        this.reloadcnt = reloadcnt & 0xff;
        this.hurtpause = (short) hurtpause;
        this.punchrate = (short) punchrate;
        this.bouncecnt = (short) bouncecnt;
        this.something = (short) something;
        this.scale = (short) scale;
        this.apad = (short) apad;
        this.blood = (short) blood;
        this.ypad = (short) ypad;
    }

    /** Pose les valeurs du type sur {@code o} (sprites compris). */
    void copyTo(Obj o) {
        o.rotspeed = rotspeed;
        o.movspeed = movspeed;
        o.shape = shape.main;
        o.chunks = shape.chunks;
        o.logic = logic;
        o.render = render;
        o.hit = hit;
        o.die = die;
        o.eyey = eyey;
        o.firey = firey;
        o.gutsy = gutsy;
        o.mega = othery;
        o.colltype = colltype;
        o.collwith = collwith;
        o.cntrl = cntrl;
        o.damage = damage;
        o.hitpoints = hitpoints;
        o.think = think;
        o.frame = frame;
        o.framespeed = framespeed;
        o.base = base;
        o.range = range;
        o.weapon = weapon;
        o.reload = reload;
        o.reloadcnt = reloadcnt;
        o.hurtpause = hurtpause;
        o.firerate = punchrate;
        o.bouncecnt = bouncecnt;
        o.firecnt = something;
        o.scale = scale;
        o.lastbut = apad;
        o.blood = blood;
        o.ypad = ypad;
    }

    private static final Slot P1 = Slot.PLAYER1, P2 = Slot.PLAYER2, D = Slot.DUMMY;
    private static final Draw S1 = Draw.SHAPE_1, S8 = Draw.SHAPE_8;

    /** Les 24 types, dans l'ordre des cartes (pl_eyey=110, pl_firey=60, pl_gutsy=64, ireload=5). */
    public static final ObjType[] TYPES = {
        //  slot rotsp      movsp    shape        logic            render hit            die              eyey firey gutsy oth ct cw cn dmg hp th frame    fspd   bs rg wp rl rc hp pn bc sm scale apd blood  ypad
        new ObjType(P1, 0,          0xd0000, PLAYER,     Logic.PLAYER,    S8, Hit.PLAYERHIT,  Die.PLAYERDIE,  -110, -60, -64, 0,  8, 6, 0, 1, 25, 0, 0,       0x6000, 1, 1, 0, 5, 0, 5, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(P2, 0,          0xd0000, PLAYER,     Logic.PLAYER,    S8, Hit.PLAYERHIT,  Die.PLAYERDIE,  -110, -60, -64, 0, 16, 5, 1, 1, 25, 0, 0,       0x6000, 1, 1, 0, 5, 0, 5, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(D,  0,          0,       TOKENS,     Logic.RTS,       S1, Hit.HEALTHGOT,  Die.HEALTHGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0x20000, 0,      0, 0, 0, 0, 0, 5, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(D,  0,          0,       WEAPON[1],  Logic.WEAPON,    S1, Hit.WEAPONGOT,  Die.WEAPONGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0,       0x8000, 4, 4, 1, 0, 0, 0, 0, 0, 0, 0x200, 0, 0,     0),
        new ObjType(D,  0,          0,       TOKENS,     Logic.RTS,       S1, Hit.THERMOGOT,  Die.THERMOGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0,       0,      0, 0, 0, 0, 0, 5, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(D,  0,          0,       TOKENS,     Logic.RTS,       S1, Hit.THERMOGOT,  Die.THERMOGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0,       0,      0, 0, 0, 0, 0, 5, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(D,  0,          0,       TOKENS,     Logic.RTS,       S1, Hit.INVISIGOT,  Die.INVISIGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0x10000, 0,      0, 0, 0, 0, 0, 5, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(D,  0,          0,       TOKENS,     Logic.RTS,       S1, Hit.INVINCGOT,  Die.INVINCGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0x20000, 0,      0, 0, 0, 0, 0, 5, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(D,  0xffff0000, 0xc0000, DRAGON,     Logic.DRAGON,    S8, Hit.RTS,        Die.BLOWDRAGON,  -64,-144, -64, 0,  0,27, 0,10,250, 0, 0,       0x4000,16,32, 0, 0, 0, 5, 0, 0, 0, 0x300, 0, 0xf00, 1),
        new ObjType(D,  0,          0,       TOKENS,     Logic.BOUNCY,    S1, Hit.BOUNCYGOT,  Die.BOUNCYGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0x30000, 0,      0, 0, 0, 0, 0, 0, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(D,  0x30000,    0x60000, MARINE,     Logic.MONSTER,   S8, Hit.HURTNGRUNT, Die.BLOWOBJECT,  -64, -60, -64, 0,  0,27, 0, 1,  5, 0, 0,       0x6000,16,32, 0, 0, 0, 5, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(D,  0x30000,    0x40000, BALDY,      Logic.BALDY,     S8, Hit.HURTNGRUNT, Die.BLOWOBJECT,  -64, -60, -64, 0,  0,27, 0, 2, 10, 0, 0,       0x4000, 8,16, 0, 0, 0, 3, 4, 0, 0, 0x220, 0, 0xf00, 1),
        new ObjType(D,  0x30000,    0x20000, TERRA,      Logic.TERRA,     S8, Hit.HURTTERRA,  Die.BLOWTERRA,   -64, -60, -64, 0,  0,27, 0, 1, 35, 0, 0,       0x6000,32,48, 0, 0, 0, 0,12, 0, 5, 0x280, 0, 0xfff, 1),
        new ObjType(D,  0,          0x80000, GHOUL,      Logic.GHOUL,     S8, Hit.HURTGHOUL,  Die.BLOWOBJECT,  -64, -64, -64, 0,  0,27, 0, 0,  5, 0, 0,       0,     32,48, 0, 0, 0, 5,12, 0, 5, 0x200, 0, 0x80f0,1),
        new ObjType(D,  0x30000,    0xa0000, PHANTOM,    Logic.PHANTOM,   S8, Hit.HURTNGRUNT, Die.BLOWOBJECT,  -64, -60, -64, 0,  0, 3, 0, 3, 10, 0, 0,       0xa000, 8,16, 0, 0, 0, 7, 0, 0, 0, 0x280, 0, 0xff0, 1),
        new ObjType(D,  0x30000,    0x70000, DEMON,      Logic.DEMON,     S8, Hit.HURTNGRUNT, Die.BLOWOBJECT,  -64, -90, -72, 0,  0, 3, 0, 5, 25, 0, 0,       0x7000,32, 4, 0, 0, 0, 5, 0, 0, 0, 0x380, 0, 0xf00, 1),
        new ObjType(D,  0,          0,       WEAPON[0],  Logic.WEAPON,    S1, Hit.WEAPONGOT,  Die.WEAPONGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0,       0x8000, 4, 4, 0, 0, 0, 0, 0, 0, 0, 0x200, 0, 0,     0),
        new ObjType(D,  0,          0,       WEAPON[1],  Logic.WEAPON,    S1, Hit.WEAPONGOT,  Die.WEAPONGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0,       0x8000, 4, 4, 1, 0, 0, 0, 0, 0, 0, 0x200, 0, 0,     0),
        new ObjType(D,  0,          0,       WEAPON[2],  Logic.WEAPON,    S1, Hit.WEAPONGOT,  Die.WEAPONGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0,       0x8000, 4, 4, 2, 0, 0, 0, 0, 0, 0, 0x200, 0, 0,     0),
        new ObjType(D,  0,          0,       WEAPON[3],  Logic.WEAPON,    S1, Hit.WEAPONGOT,  Die.WEAPONGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0,       0x8000, 4, 4, 3, 0, 0, 0, 0, 0, 0, 0x200, 0, 0,     0),
        new ObjType(D,  0,          0,       WEAPON[4],  Logic.WEAPON,    S1, Hit.WEAPONGOT,  Die.WEAPONGOT,     0,   0,   0, 0,  0,24, 0, 0,  0, 0, 0,       0x8000, 4, 4, 4, 0, 0, 0, 0, 0, 0, 0x200, 0, 0,     0),
        new ObjType(D,  0x30000,    0x60000, LIZARD,     Logic.LIZARD,    S8, Hit.LIZHURT,    Die.BLOWOBJECT,  -64, -60, -64, 0,  0,27, 0, 2, 10, 0, 0,       0x4000, 8, 8, 0, 0, 0, 2, 3, 0, 0, 0x240, 0, 0xf0f, 1),
        new ObjType(D,  0,          0xc0000, DEATHHEAD,  Logic.DEATHHEAD, S8, Hit.HURTDEATH,  Die.BLOWDEATH,   -64, -60, -96, 0,  0,27, 0, 3, 35, 0, 0x8000, 0x6000,-8,16, 0, 0, 0,10, 0, 0, 0, 0x200, 0, 0xf00, 1),
        new ObjType(D,  0x30000,    0x60000, TROLL,      Logic.TROLL,     S8, Hit.TROLLHURT,  Die.BLOWOBJECT,  -64, -60, -64, 0,  0,27, 0, 3, 18, 0, 0,       0x4000, 8, 8, 0, 0, 0, 2, 3, 0, 0, 0x240, 0, 0xf00, 1),
    };
}
