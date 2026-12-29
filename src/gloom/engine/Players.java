package gloom.engine;

import gloom.res.Tables;

/**
 * Le joueur : commandes, déplacement avec glissement le long des murs, minuteries des bonus,
 * déclencheurs de la carte, mort et réapparition.
 */
public final class Players {

    private static final int MAXROTSP = 0x40000, ROTACC = 0x20000, ROTREVACC = 0x40000, ROTSETACC = 0x20000;
    private static final int MAXSIZE = 0x280;

    private Players() {
    }

    private static void getControls(Obj a) {
        short[] j = World.joy[a.cntrl & 7];
        World.joyx = j[0];
        World.joyy = j[1];
        World.joyb = j[2];
        World.joys = j[3];
    }

    /** playerlogic. */
    static void logic(Obj a) {
        timers(a);
        getControls(a);
        Collision.nx = a.x;
        Collision.nz = a.z;
        if (Collision.check(a)) {
            if (!Collision.slideAndCheck(a)) {
                Collision.commit(a);
            } else if (!Collision.slideAndCheck(a)) {
                Collision.commit(a);
            } else {
                // coincé : écrasé par un mur qui bouge
                a.hitpoints = (short) (a.hitpoints - 1);
                if (a.hitpoints <= 0) {
                    die(a);
                    return;
                }
                a.update = -1;
                redPalette(a);
            }
        }
        checkSuck(a);
        checkEvent(a);
        rotate(a);
        move(a);
        Actors.checkFire(a);
    }

    private static void rotate(Obj a) {
        if (World.joys == 0 && World.joyx != 0) {
            int d0 = World.joyx;
            int d1 = ROTACC;
            int rs = a.rotspeed;
            if (rs != 0 && (d0 ^ rs) < 0) d1 = ROTREVACC;
            if (World.joyx < 0) d1 = -d1;
            rs += d1;
            if (rs > MAXROTSP) rs = MAXROTSP;
            else if (rs < -MAXROTSP) rs = -MAXROTSP;
            a.rotspeed = rs;
        } else {
            int rs = a.rotspeed;
            if (rs != 0) {
                if (rs < 0) {
                    rs += ROTSETACC;
                    if (rs > 0) rs = 0;
                } else {
                    rs -= ROTSETACC;
                    if (rs < 0) rs = 0;
                }
                a.rotspeed = rs;
            }
        }
        a.rot += a.rotspeed;
    }

    private static void move(Obj a) {
        int joyy = World.joyy, joys = World.joys, joyx = World.joyx;
        if (joyy == 0) {
            if (joys == 0 || joyx == 0) {
                unbounce(a);
                if ((a.bounce & 0xffff) == 0) return;
                a.frame = (a.frame + a.framespeed) & 3;
                return;
            }
            strafe(a, joyx);
        } else {
            int d0 = Fixed.muls((short) -joyy, a.movw());
            int r = a.rotw() & 255;
            int vx = Fixed.muls(d0, Tables.CAMROTS[r * 4 + 1]);
            vx += vx;
            int vz = Fixed.muls(d0, Tables.CAMROTS[r * 4 + 3]);
            vz += vz;
            Collision.nx += -vx;
            Collision.nz += vz;
            if (joys != 0 && joyx != 0) strafe(a, joyx);
        }
        if (!Collision.check(a)) Collision.commit(a);
        else if (!Collision.slideAndCheck(a)) Collision.commit(a);
        else if (!Collision.slideAndCheck(a)) Collision.commit(a);
        else {
            Collision.nx = a.x;
            Collision.nz = a.z;
        }
        int d2 = a.bounce & 0xffff;
        a.bounce = (short) (d2 + 20);
        int d1 = a.bounce & 255;
        if ((d2 & 255) < 64 && d1 < 64) footstep();
        a.frame = (a.frame + a.framespeed) & 3;
    }

    private static void strafe(Obj a, int joyx) {
        int r = (((joyx << 6) & 0xffff) + (a.rotw() & 0xffff)) & 255;
        int sp = a.movw();
        int vx = Fixed.muls(sp, Tables.CAMROTS[r * 4 + 1]);
        vx += vx;
        int vz = Fixed.muls(sp, Tables.CAMROTS[r * 4 + 3]);
        vz += vz;
        Collision.nx += -vx;
        Collision.nz += vz;
    }

    private static void unbounce(Obj a) {
        if ((a.bounce & 0xffff) == 0) return;
        a.bounce = (short) (a.bounce + 30);
        if ((a.bounce & 127) >= 30) return;
        a.bounce = 0;
        a.frame = 0;
        footstep();
    }

    private static void footstep() {
        Sound.play(Sound.footstep, 16, 0);
    }

    static void redPalette(Obj a) {
        a.palette = Palettes.RED;
        a.paltimer = 2;
    }

    /** playerhit : flash rouge (si le coup fait mal). */
    static void hit(Obj a, Obj by) {
        if (by.damage == 0) return;
        a.update = -1;
        redPalette(a);
    }

    /** playerdie. */
    static void die(Obj a) {
        redPalette(a);
        a.hitpoints = 0;
        a.update = -1;
        a.logic = Logic.PLAYERDEATH;
        a.colltype = 0;
        a.collwith = 0;
    }

    /** playerdeath : vrille et chute de la caméra, puis une vie de moins. */
    static void death(Obj a) {
        getControls(a);
        a.rotw(a.rotw() + 4);
        a.eyey = (short) (a.eyey + 4);
        if (a.eyey < -32) return;
        a.eyey = -32;
        a.logic = Logic.PLAYERDEAD;
        a.delay = 63;
        if (World.gametype == 2) {                       // combat : l'autre gagne la manche
            Obj o = other(a);
            o.collwith = 0;
            o.colltype = 0;
            Messages.message(o, "winner!");
            a.lives = (short) (a.lives - 1);
            a.update = -1;
            Messages.message(a, "loser!");
            return;
        }
        a.lives = (short) (a.lives - 1);
        a.update = -1;
        if (World.gametype == 1) {                       // à deux : les vies sont communes
            Obj o = other(a);
            if (a.lives != 0) {
                o.lives = a.lives;
                o.update = -1;
            } else if (o.lives == 0) {
                Messages.message(o, "game over");
                Messages.message(a, "game over");
            }
        }
    }

    /** getother : l'autre joueur. */
    static Obj other(Obj a) {
        return a == World.player1 ? World.player2 : World.player1;
    }

    /** playerdead : attend, puis réapparition ou fin de partie. */
    static void dead(Obj a) {
        getControls(a);
        a.delay = (short) (a.delay - 1);
        if (a.delay > 0) return;
        if (World.gametype == 2) {                       // combat : fin de manche, les deux s'effacent
            World.finished2 = 4;
            a.pixsizeadd = 1;
            a.logic = Logic.RTS;
            other(a).pixsizeadd = 1;
            return;
        }
        if (a.lives != 0) {
            a.logic = Logic.WAITRESTART;
            return;
        }
        a.logic = Logic.RTS;
        if (World.gametype == 0 || other(a).lives == 0) World.finished = 2;
    }

    /** waitrestart : au tir, réapparaît au point de départ avec l'arme qu'il avait. */
    static void waitRestart(Obj a) {
        getControls(a);
        if (!Actors.fireButton(a)) return;
        short weapon = a.weapon;
        boolean two = a == World.player2;
        type(a).copyTo(a);
        a.colltype = 0;
        a.collwith = 0;
        a.delay = 75;
        a.logic = Logic.PLAYERLOGIC0;
        a.xw(two ? World.p2x : World.p1x);
        a.zw(two ? World.p2z : World.p1z);
        a.rotw(two ? World.p2r : World.p1r);
        a.weapon = weapon;
        a.bounce = 0;
        reset(a);
        a.update = -1;
        a.lastbut = -1;
    }

    /** playerlogic0 : invulnérable quelques instants après la réapparition. */
    static void logic0(Obj a) {
        a.delay = (short) (a.delay - 1);
        if (a.delay > 0) {
            logic(a);
            return;
        }
        ObjType t = type(a);
        a.colltype = t.colltype;
        a.collwith = Actors.playerCollwith(t, t.collwith);
        a.logic = Logic.PLAYER;
        logic(a);
    }

    /** Le type du joueur : celui du joueur 2 pour lui, sinon celui du joueur 1. */
    private static ObjType type(Obj a) {
        return ObjType.TYPES[World.gametype != 0 && a == World.player2 ? 1 : 0];
    }

    /** resetplayer : plus aucun bonus en cours. */
    public static void reset(Obj a) {
        a.update = -1;
        a.mega = 0;
        a.thermo = 0;
        a.infra = 0;
        a.invisible = 0;
        a.pixsize = 0;
        a.pixsizeadd = 0;
        a.bouncecnt = 0;
        a.messtimer = -1;
        a.palette = Palettes.NORMAL;
    }

    private static void checkSuck(Obj a) {
        if (World.sucking != a) return;
        int s = World.suckAngle;
        if (s < 0) return;
        Collision.nx += -Fixed.muls(25, Tables.CAMROTS[s * 4 + 1]);
        Collision.nz += Fixed.muls(25, Tables.CAMROTS[s * 4 + 3]);
        if (!Collision.check(a)) { Collision.commit(a); return; }
        if (!Collision.slideAndCheck(a)) { Collision.commit(a); return; }
        if (!Collision.slideAndCheck(a)) { Collision.commit(a); return; }
        Collision.nx = a.x;
        Collision.nz = a.z;
    }

    /** playertimers : fins de bonus, message, flash, téléportation, hyper. */
    private static void timers(Obj a) {
        if (a.mega != 0) {
            a.mega = (short) (a.mega - 1);
            if (a.mega == 0) Messages.message(a, "mega weapon out...");
        }
        if (a.thermo != 0) {
            a.thermo = (short) (a.thermo - 1);
            if (a.thermo == 0) Messages.message(a, "thermo glasses out...");
        }
        if (a.messtimer > 0) a.messtimer = (short) (a.messtimer - 2);
        if (a.invisible != 0) {
            a.invisible = (short) (a.invisible - 1);
            if (a.invisible == 0) Messages.message(a, "invisibility out...");
        }
        if (a.paltimer != 0) {
            a.paltimer = (short) (a.paltimer - 1);
            if (a.paltimer == 0) a.palette = Palettes.NORMAL;
        }
        int d0 = a.pixsizeadd;
        if (d0 != 0) {
            int ps = (short) (a.pixsize + d0);
            a.pixsize = (short) ps;
            if (ps == 0) {
                a.pixsizeadd = 0;
            } else if (ps == 24) {
                World.finished = World.finished2;
                if (World.finished2 == 0) {
                    a.xw(a.telex);
                    a.zw(a.telez);
                    a.rotw(a.telerot);
                    a.pixsizeadd = (short) -d0;
                }
            }
        }
        int hy = a.hyper;
        if (hy != 0) {
            if (hy < 0) {
                int hd0 = (short) (hy - 4);
                int hd1 = (short) -hd0;
                if ((hd1 & 0xffff) == MAXSIZE) hd0 = (short) ((750 << 2) + MAXSIZE);
                hyperScale(a, hd1);
                a.hyper = (short) hd0;
            } else {
                int hd0 = (short) (hy - 4);
                if (Integer.compareUnsigned(hd0 & 0xffff, MAXSIZE) > 0) {
                    a.hyper = (short) hd0;
                } else {
                    if ((hd0 & 0xffff) == MAXSIZE) {
                        hd0 = MAXSIZE;
                        Messages.message(a, "hyper out...");
                    }
                    int hd1 = hd0;
                    if (hd0 == 0x200) hd0 = 0;
                    hyperScale(a, hd1);
                    a.hyper = (short) hd0;
                }
            }
        }
    }

    private static void hyperScale(Obj a, int d1) {
        d1 &= 0xffff;
        a.scale = (short) d1;
        a.eyey = (short) (-((d1 * ((110 << 16) / 0x200)) >>> 16));
        a.firey = (short) (-((d1 * ((60 << 16) / 0x200)) >>> 16));
        a.gutsy = (short) (-((d1 * ((64 << 16) / 0x200)) >>> 16));
    }

    /** checkevent : le joueur entre dans un polygone déclencheur. */
    private static void checkEvent(Obj a) {
        Zone z = Collision.trigger(a);
        if (z == null) return;
        if ((a.pixsizeadd | World.finished2) != 0) return;
        int ev = z.open;
        if (ev < 0) return;
        if (ev == 24) {
            World.finished2 = 3;
            a.pixsizeadd = 1;
            if (World.gametype != 0) other(a).pixsizeadd = 2;   // l'autre joueur s'efface aussi
            Sound.play(Sound.teleport, 64, 10);
        }
        if (ev < 19) {
            for (Zone o : World.zones) if (o.open == ev) o.open = (short) -o.open;
        }
        World.eventobj = a;
        World.execEvent(ev);
    }
}
