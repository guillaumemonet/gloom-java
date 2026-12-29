package gloom.engine;

import gloom.res.AnimSet;
import gloom.res.Tables;

import java.util.ArrayList;
import java.util.LinkedHashSet;

/**
 * Les objets du niveau : apparition, boucle de logique et collisions entre objets, comportement de
 * chaque monstre, tirs, bonus, sang et morceaux.
 *
 * <p>Les objets retirés pendant la boucle ne le sont qu'à la fin de la passe, dans l'ordre où ils
 * sont morts ; les objets créés pendant la passe n'agissent qu'à la suivante.</p>
 */
public final class Actors {

    /** Seuil « ultra mega overkill ». */
    private static final int OK = 750 + 125;
    /** Valeur de rechargement donnée par une nouvelle arme. */
    private static final int IRELOAD = 5;

    /** Points de vie, dégâts et vitesse des balles de chaque arme. */
    static final int[] WT_HP = {1, 5, 10, 15, 20};
    static final int[] WT_DMG = {1, 2, 2, 3, 5};
    static final int[] WT_SPEED = {32, 36, 40, 40, 24};

    /** Images restantes du flash de l'arme à l'écran (Deluxe). */
    public static int gunFlash;

    private static LinkedHashSet<Obj> dead;
    private static int lastgrunt;

    private Actors() {
    }

    private static Rng rnd() {
        return Rng.MAIN;
    }

    private static int rndw() {
        return Rng.MAIN.nextWord();
    }

    private static int sin(int a) {
        return Tables.CAMROTS[(a & 255) * 4 + 1];
    }

    private static int cos(int a) {
        return Tables.CAMROTS[(a & 255) * 4 + 3];
    }

    private static Sound.Sample shootSfx(int w) {
        return switch (w) {
            case 0 -> Sound.shoot3;
            case 1 -> Sound.shoot5;
            case 2 -> Sound.shoot;
            case 3 -> Sound.shoot4;
            default -> Sound.shoot5;
        };
    }

    // ------------------------------------------------------------------
    // Apparition
    // ------------------------------------------------------------------

    /** exec_addobj : opération « ajouter un objet » d'un événement ; renvoie la suite du programme. */
    static int addObject(int o) {
        LevelMapView m = new LevelMapView();
        int type = m.u16(o);
        o += 2;
        ObjType t = ObjType.TYPES[type];
        if (t.slot == ObjType.Slot.PLAYER1 && World.player1 != null) return o + 8;
        if (t.slot == ObjType.Slot.PLAYER2 && World.player2 != null) return o + 8;
        Obj a = Integer.compareUnsigned(type, 2) < 0 ? World.objects.addFirst() : World.objects.addLast();
        if (a == null) return o + 8;
        if (t.slot == ObjType.Slot.PLAYER1) World.player1 = a;
        else if (t.slot == ObjType.Slot.PLAYER2) World.player2 = a;
        a.xw(m.s16(o));
        a.yw(m.s16(o + 2));
        a.zw(m.s16(o + 4));
        a.rotw(m.s16(o + 6));
        o += 8;
        t.copyTo(a);
        if (t.slot != ObjType.Slot.DUMMY) a.collwith = playerCollwith(t, a.collwith);
        a.invisible = (short) (a.blood < 0 ? -1 : 0);
        calcvecs(a);
        int maxw = a.shape.maxw & 0xffff;
        a.rad = (short) maxw;
        a.radsq = maxw * maxw;
        a.washit = null;
        rnddelay(a);
        return o;
    }

    /** Lecture de la carte courante. */
    private static final class LevelMapView {
        int u16(int o) {
            return World.map.u16(o);
        }

        int s16(int o) {
            return World.map.s16(o);
        }
    }

    /** calcvecs : vecteur de déplacement selon l'angle et la vitesse. */
    static void calcvecs(Obj a) {
        int r = a.rotw() & 255;
        int sp = a.movw();
        int d4 = Fixed.muls(sp, sin(r));
        a.xvec = -(d4 + d4);
        int d5 = Fixed.muls(sp, cos(r));
        a.zvec = d5 + d5;
    }

    /** rnddelay : délai = base + hasard(range). */
    static void rnddelay(Obj a) {
        int d0 = rnd().below(a.range);
        a.delay = (short) (d0 + a.base);
    }

    // ------------------------------------------------------------------
    // Boucle des objets
    // ------------------------------------------------------------------

    /** obj_loop : logique de chaque objet, puis échange de coups entre objets qui se touchent. */
    static void run() {
        ArrayList<Obj> objs = new ArrayList<>();
        for (Obj o = World.objects.first(); o != null; o = World.objects.next(o)) objs.add(o);
        dead = new LinkedHashSet<>();
        for (Obj a5 : objs) {
            if (dead.contains(a5)) continue;
            logic(a5);
            int collwith = a5.collwith & 0xffff;
            if (collwith == 0) {
                a5.washit = null;
                continue;
            }
            int rad = a5.rad, cx = a5.xw(), cz = a5.zw();
            for (Obj a0 : objs) {
                if (a0 == a5 || dead.contains(a0)) continue;
                if (((a0.colltype & 0xffff) & collwith) == 0) continue;
                int rsum = a0.rad + rad;
                int dx = Math.abs(a0.xw() - cx);
                if (dx >= rsum) continue;
                int dz = Math.abs(a0.zw() - cz);
                if (dz >= rsum) continue;
                if (dx * dx + dz * dz >= rsum * rsum) continue;
                if (a5.washit == a0) continue;
                a5.washit = a0;
                if (World.finished2 != 0) continue;
                hitOne(a0, a5);
                hitOne(a5, a0);
            }
        }
        for (Obj d : dead) World.objects.remove(d);
        dead = null;
    }

    static void kill(Obj a) {
        if (dead != null) dead.add(a);
        else World.objects.remove(a);
    }

    private static void hitOne(Obj hit, Obj attacker) {
        if (dead.contains(hit)) return;
        hit.hitpoints = (short) (hit.hitpoints - attacker.damage);
        if (hit.hitpoints > 0) onHit(hit, attacker);
        else onDie(hit, attacker);
    }

    private static void logic(Obj a) {
        switch (a.logic) {
            case PLAYER -> Players.logic(a);
            case PLAYERDEATH -> Players.death(a);
            case PLAYERDEAD -> Players.dead(a);
            case WAITRESTART -> Players.waitRestart(a);
            case PLAYERLOGIC0 -> Players.logic0(a);
            case FIRE -> fireLogic(a);
            case PAUSE -> pauseLogic(a);
            case PAUSE2 -> pauseLogic2(a);
            case SPARKS -> sparksLogic(a);
            case CHUNK -> chunkLogic(a);
            case BALDY -> baldyLogic(a);
            case BALDYCHARGE -> baldyCharge(a);
            case BALDYPUNCH -> baldyPunch(a);
            case LIZARD -> lizardLogic(a);
            case TROLL -> trollLogic(a);
            case TROLLLOGIC2 -> trollLogic2(a);
            case TERRA -> terraLogic(a);
            case TERRALOGIC2 -> terraLogic2(a);
            case GHOUL -> ghoulLogic(a);
            case DEMON -> demonLogic(a);
            case DEMONPAUSE -> demonPause(a);
            case PHANTOM -> phantomLogic(a);
            case DRAGON -> dragonLogic(a);
            case DEATHHEAD -> deathheadLogic(a);
            case DEATHCHARGE -> deathCharge(a);
            case DEATHSUCK -> deathSuck(a);
            case HOMEIN -> homeinLogic(a);
            case DRAGONDEAD -> dragonDead(a);
            case WEAPON -> weaponLogic(a);
            case BOUNCY -> bouncyLogic(a);
            case RTS -> { }
            default -> monsterLogic(a);
        }
    }

    private static void onHit(Obj hit, Obj attacker) {
        switch (hit.hit) {
            case PLAYERHIT -> Players.hit(hit, attacker);
            case HURTDEATH -> hurtDeath(hit);
            case MAKESPARKSQ -> makeSparks(hit);
            case HURTGHOUL -> bloodyMess(hit, 31, false);
            case HURTNGRUNT -> {
                int d0 = rndw() & 3;
                if (d0 == lastgrunt) d0 = (d0 + 1) & 3;
                lastgrunt = d0;
                Sound.play(Sound.GRUNTS[d0], 64, 1);
                hurtObject(hit, attacker);
            }
            case HURTTERRA -> {
                Sound.play(Sound.shoot2, 64, 2);
                hurtObject(hit, attacker);
            }
            case LIZHURT -> {
                Sound.play(Sound.lizhit, 64, 1);
                hurtObject(hit, attacker);
            }
            case TROLLHURT -> {
                Sound.play(Sound.trollhit, 64, 1);
                hurtObject(hit, attacker);
            }
            default -> { }
        }
    }

    private static boolean isPlayer(Obj o) {
        return o == World.player1 || o == World.player2;
    }

    private static void token() {
        Sound.play(Sound.token, 64, 0);
    }

    private static void onDie(Obj hit, Obj by) {
        switch (hit.die) {
            case KILL -> kill(hit);
            case HEALTHGOT -> {
                if (isPlayer(by)) { token(); incHealth(by); }
                kill(hit);
            }
            case WEAPONGOT -> {
                if (isPlayer(by)) { token(); giveWeapon(by, hit.weapon); }
                kill(hit);
            }
            case THERMOGOT -> {
                if (isPlayer(by)) {
                    token();
                    by.thermo = (short) (by.thermo + 1500);
                    Messages.message(by, "got the thermo glasses!");
                }
                kill(hit);
            }
            case INVISIGOT -> {
                if (isPlayer(by)) {
                    token();
                    by.invisible = (short) (by.invisible + 1500);
                    Messages.message(by, "invisibility!");
                }
                kill(hit);
            }
            case INVINCGOT -> {
                if (isPlayer(by)) {
                    token();
                    if (by.hyper == 0) by.hyper = -0x200;
                    Messages.message(by, "hyper!");
                }
                kill(hit);
            }
            case BOUNCYGOT -> {
                if (isPlayer(by)) {
                    token();
                    if (by.bouncecnt < 3) by.bouncecnt = (short) (by.bouncecnt + 1);
                    Messages.message(by, "bouncy bullets!");
                }
                kill(hit);
            }
            case BLOWOBJECT -> {
                Sound.play(Sound.die, 64, 2);
                blowQuick(hit);
            }
            case BLOWTERRA -> {
                Sound.play(Sound.robodie, 64, 20);
                blowQuick(hit);
            }
            case BLOWDRAGON -> blowDragon(hit);
            case BLOWDEATH -> {
                if (hit == World.sucker) {
                    World.sucker = null;
                    World.sucking = null;
                }
                Sound.play(Sound.die, 64, 2);
                blowQuick(hit);
            }
            case BLOWDB -> {
                makeSparks(hit);
                kill(hit);
            }
            case PLAYERDIE -> Players.die(hit);
            default -> { }
        }
    }

    /** weapond0 : nouvelle arme, ou renforcement de l'arme déjà en main. */
    static void giveWeapon(Obj a, int w) {
        if (w != a.weapon) {
            a.weapon = (short) w;
            a.reload = IRELOAD;
            a.update = -1;
            Messages.message(a, "new weapon!");
            return;
        }
        int r = (a.reload - 1) & 0xff;
        if (r != 0) {
            a.reload = r;
            Messages.message(a, r == 1 ? "weapon boosted to full!" : "weapon boost!");
            a.update = -1;
            return;
        }
        a.reload = 1;
        int mg = (short) (a.mega + 250);
        a.mega = (short) mg;
        Messages.message(a, Integer.compareUnsigned(mg, OK) < 0 ? "mega weapon boost!" : "ultra mega overkill!!!");
    }

    private static void incHealth(Obj a) {
        int hp = a.hitpoints + 5;
        if (hp > 25) hp = 25;
        a.hitpoints = (short) hp;
        Messages.message(a, "health bonus!");
        a.update = -1;
    }

    // ------------------------------------------------------------------
    // Monstres
    // ------------------------------------------------------------------

    private static int dec(int v) {
        return (short) (v - 1);
    }

    static void monsterLogic(Obj a) {
        a.oldrot = (short) a.rotw();
        a.delay = (short) dec(a.delay);
        if (a.delay <= 0) {
            fire1(a);
            return;
        }
        monsterMove(a);
    }

    private static void monsterMove(Obj a) {
        if (!Collision.move(a)) {
            monsterNew(a);
            return;
        }
        monsterFix(a);
    }

    private static void monsterFix(Obj a) {
        int d1 = (short) rndw() >= 0 ? 64 : -64;
        a.rotw(a.rotw() + d1);
        calcvecs(a);
        if (!Collision.move(a)) { monsterNew(a); return; }
        a.rotw(a.rotw() + 128);
        calcvecs(a);
        if (!Collision.move(a)) { monsterNew(a); return; }
        a.rotw((a.oldrot & 0xffff) + 128);
        calcvecs(a);
        Collision.move(a);
        monsterNew(a);
    }

    private static void monsterNew(Obj a) {
        a.frame = (a.frame + a.framespeed) & 3;
    }

    private static boolean touching(Obj a, Obj b) {
        if (b == null) return false;
        int rsum = a.rad + b.rad;
        int dx = Math.abs((short) (b.xw() - a.xw()));
        if (dx >= rsum) return false;
        int dz = Math.abs((short) (b.zw() - a.zw()));
        if (dz >= rsum) return false;
        return dx * dx + dz * dz < rsum * rsum;
    }

    /** bl2 : charge (baldy, lézard, troll) — vise, vitesse et animation ×4. */
    private static void charge(Obj a) {
        a.rotw(aim(a));
        a.movspeed <<= 2;
        a.framespeed <<= 2;
        calcvecs(a);
        a.oldlogic = a.logic;
        a.logic = Logic.BALDYCHARGE;
    }

    private static void baldyLogic(Obj a) {
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) { monsterMove(a); return; }
        charge(a);
    }

    private static void lizardLogic(Obj a) {
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) { monsterMove(a); return; }
        aim(a);
        if (Integer.compareUnsigned(distSqToPlayer(a), 256 * 256) < 0) Sound.play(Sound.lizard, 32, 5);
        charge(a);
    }

    private static void trollLogic(Obj a) {
        int d0 = Fixed.hi(Fixed.mulu(a.rad, 0xa000)) & 0xffff;
        a.rad = (short) d0;
        a.radsq = Fixed.mulu(d0, d0);
        a.logic = Logic.TROLLLOGIC2;
        trollLogic2(a);
    }

    private static void trollLogic2(Obj a) {
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) { monsterMove(a); return; }
        aim(a);
        if (Integer.compareUnsigned(distSqToPlayer(a), 320 * 320) < 0) Sound.play(Sound.troll, 64, 5);
        charge(a);
    }

    private static void baldyCharge(Obj a) {
        if (!Collision.move(a)) { baldySkip(a); return; }
        baldyToNorm(a);
    }

    private static void baldyToNorm(Obj a) {
        a.movspeed >>= 2;
        a.framespeed >>= 2;
        a.logic = a.oldlogic;
        rnddelay(a);
        monsterFix(a);
    }

    private static void baldySkip(Obj a) {
        int d0 = (short) (aim(a) - a.rotw());
        if (d0 > 32 || d0 < -32) { baldyToNorm(a); return; }
        Obj p = pickPlayer(a);
        a.washit = p;
        if (!touching(a, p)) { monsterNew(a); return; }
        a.logic = Logic.BALDYPUNCH;
        a.delay = a.firerate;
        a.frame = 0;
    }

    private static void baldyPunch(Obj a) {
        Obj p = pickPlayer(a);
        if (!touching(a, p)) {
            a.frame = 0;
            baldyToNorm(a);
            return;
        }
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) return;
        a.delay = a.firerate;
        if (a.framew() == 0) {
            a.washit = null;
            a.rotw(aim(a));
            a.framew(5);
        } else {
            a.framew(0);
        }
    }

    private static void terraLogic(Obj a) {
        a.oldrot = (short) a.rotw();
        a.delay = (short) dec(a.delay);
        if (a.delay <= 0) {
            a.framew(0);
            a.delay = 1;
            a.bounce = a.firecnt;
            a.logic = Logic.TERRALOGIC2;
            return;
        }
        if ((a.delay & 31) == 0) Sound.play(Sound.robot, 64, 10);
        monsterMove(a);
    }

    private static void terraLogic2(Obj a) {
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) return;
        a.delay = a.firerate;
        a.rotw(aim(a));
        calcvecs(a);
        shoot(a, 4, 0, 1, 3, 16, 3);
        Sound.play(Sound.shoot3, 32, 5);
        a.bounce = (short) dec(a.bounce);
        if (a.bounce > 0) return;
        rnddelay(a);
        a.logic = Logic.TERRA;
    }

    private static void ghoulLogic(Obj a) {
        a.bounce = (short) (a.bounce + 8);
        int s = Tables.CAMROTS[(a.bounce & 255) * 4];
        a.yw(((s << 5) >> 16) - 32);
        a.rotw(aim(a));
        a.delay = (short) dec(a.delay);
        if (a.delay <= 0) {
            a.framew(1);
            a.framespeed = 0x2000;
            shoot(a, 4, 0, 1, 3, 20, 1);
            rnddelay(a);
        }
        if (Integer.compareUnsigned(rndw() & 0xffff, (a.movw() << 8) & 0xffff) < 0) {
            calcvecs(a);
            Sound.play(Sound.ghoul, 32, -5);
        }
        a.x += a.xvec;
        a.z += a.zvec;
        int fs = a.framespeed;
        if (fs == 0) return;
        a.frame += fs;
        if (Integer.compareUnsigned(a.framew() & 0xffff, 3) < 0) return;
        a.frame = 0;
        a.framespeed = 0;
    }

    private static void demonLogic(Obj a) {
        a.oldrot = (short) a.rotw();
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) { monsterMove(a); return; }
        a.rotw(aim(a));
        calcvecs(a);
        a.delay = 5 * 8 - 1;
        a.oldlogic = a.logic;
        a.logic = Logic.DEMONPAUSE;
    }

    private static void demonPause(Obj a) {
        int d0 = a.delay;
        a.framew((d0 & 4) != 0 ? 5 : 0);
        if ((d0 & 7) == 7) {
            int w = (d0 >> 3) & 7;
            if (w > 4) w = 4;
            int dmg = Fixed.hi(Fixed.mulu(WT_DMG[w], 0xc000)) & 0xffff;
            shoot(a, 4, 0, WT_HP[w], dmg, WT_SPEED[w], w);
            Sound.play(shootSfx(w), 32, 0);
        }
        a.delay = (short) (d0 - 1);
        if (a.delay > 0) return;
        rnddelay(a);
        a.logic = a.oldlogic;
    }

    private static void phantomLogic(Obj a) {
        a.oldrot = (short) a.rotw();
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) { monsterMove(a); return; }
        a.rotw(aim(a));
        calcvecs(a);
        a.delay = 7;
        a.oldlogic = a.logic;
        a.logic = Logic.PAUSE;
        a.framew(5);
        shoot(a, 4, 0, 1, 3, 20, 2);
    }

    // ------------------------------------------------------------------
    // Dragon et tête de mort
    // ------------------------------------------------------------------

    private static int dragonRotSpeed(Obj a) {
        int d0 = a.rotspw();
        if (d0 != 0) return d0;
        d0 = (rndw() & 1) != 0 ? 1 : -1;
        d0 <<= 2;
        a.rotspw(d0);
        return d0;
    }

    private static void dragonLogic(Obj a) {
        a.frame = (a.frame + a.framespeed) & 3;
        dragonFire(a);
        if (Collision.move(a)) {
            int d0 = dragonRotSpeed(a) << 2;
            a.rotw((short) (a.rotw() + d0));
            calcvecs(a);
            return;
        }
        int target = aim(a);
        int d1 = (short) ((a.rotw() & 0xff) - target);
        if (d1 < 0) d1 = -d1;
        int near = a.rotspw() != 0 ? 6 : 24;
        if (Integer.compareUnsigned(d1, near) >= 0) {
            a.rotw((short) (a.rotw() + dragonRotSpeed(a)));
            calcvecs(a);
            return;
        }
        if (a.rotspw() != 0) {
            a.rotspw(0);
            Sound.play(Sound.dragon, 64, 20);
        }
    }

    private static void dragonFire(Obj a) {
        a.delay = (short) dec(a.delay);
        int d0 = a.delay;
        if (d0 >= 0) return;
        if (d0 <= -16 * 8) {
            a.delay = 47;
            return;
        }
        if ((d0 & 7) != 0) return;
        Obj b = World.objects.addLast();
        if (b == null) return;
        b.bouncecnt = a.bouncecnt;
        b.xw(a.xw());
        b.yw((short) (a.yw() + a.firey));
        b.zw(a.zw());
        b.logic = Logic.HOMEIN;
        b.render = Draw.SHAPE_1;
        b.hit = Hit.MAKESPARKSQ;
        b.die = Die.BLOWDB;
        b.colltype = 0;
        b.collwith = 24 + 3;
        b.hitpoints = 1;
        b.damage = 3;
        int speed = 16;
        b.movw(speed);
        b.shape = World.bullets[4];
        b.invisible = 0;
        b.framew(0);
        b.chunks = World.sparks[4];
        int r = a.rotw() & 255;
        int cx = sin(r);
        b.lives = (short) cx;
        int xv = Fixed.muls(-cx, speed);
        int cz = cos(r);
        b.infra = (short) cz;
        int zv = Fixed.muls(cz, speed);
        b.xvec = xv + xv;
        b.zvec = zv + zv;
        b.rad = 32;
        b.radsq = 32 * 32;
    }

    private static void homeinLogic(Obj a) {
        if (Collision.move(a)) {
            makeSparks(a);
            kill(a);
            return;
        }
        int d0 = aim(a);
        int d4 = ((short) -sin(d0)) << 2;
        int d5 = cos(d0) << 2;
        d4 += a.xvec;
        if (Integer.compareUnsigned(Math.abs(d4), 0x200000) < 0) a.xvec = d4;
        d5 += a.zvec;
        if (Integer.compareUnsigned(Math.abs(d5), 0x200000) < 0) a.zvec = d5;
        putFire(a);
    }

    private static void blowDragon(Obj a) {
        Sound.play(Sound.die, 64, 50);
        Sound.play(Sound.robodie, 64, 50);
        bloodyMess(a, 63, true);
        if (a.chunks != null) for (int i = 0; i < 4; i++) blowChunks(a, a.chunks);
        a.logic = Logic.DRAGONDEAD;
        a.render = Draw.NONE;
        a.colltype = 0;
        a.collwith = 0;
        a.delay = 127;
    }

    private static void dragonDead(Obj a) {
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) return;
        World.finished = 3;
    }

    private static void deathBounce(Obj a) {
        a.bounce = (short) (a.bounce + 4);
        int d0 = Tables.CAMROTS[(a.bounce & 255) * 4];
        d0 = (d0 << 5) >> 16;
        a.yw((short) (d0 - 48));
    }

    private static void deathAnim(Obj a) {
        int fs = a.framespeed;
        int f = a.frame + fs;
        if (f < 0x8000 || f >= 0x28000) {
            fs = -fs;
            f += fs;
            a.framespeed = fs;
        }
        a.frame = f;
    }

    private static void deathheadLogic(Obj a) {
        deathBounce(a);
        if (Collision.move(a)) {
            a.rotw((short) (a.rotw() + 128));
            rnddelay(a);
        } else {
            int d0 = aim(a);
            int d1 = (short) ((a.rotw() & 0xff) - d0);
            if (d1 < 0) d1 = -d1;
            if (Integer.compareUnsigned(d1, 16) < 0) {
                a.rotw(d0);
                a.logic = Logic.DEATHCHARGE;
                calcvecs(a);
                return;
            }
        }
        a.rotw((short) (a.rotw() + a.delay));
        calcvecs(a);
    }

    private static void deathCharge(Obj a) {
        deathBounce(a);
        deathAnim(a);
        int d0 = (short) (aim(a) - (a.rotw() & 0xff));
        if (d0 < 0) d0 = -d0;
        boolean revert = Integer.compareUnsigned(d0, 128) >= 0;
        if (!revert) {
            if (!Collision.move(a)) return;
            a.rotw((short) (a.rotw() + 128));
        }
        a.logic = Logic.DEATHHEAD;
        a.frame = 0x8000;
        rnddelay(a);
    }

    private static void hurtDeath(Obj a) {
        if (World.sucking != null) return;
        Obj p = pickPlayer(a);
        if (p == null || p.logic != Logic.PLAYER) return;
        World.sucking = p;
        World.sucker = a;
        a.oldrot = (short) a.rotw();
        a.oldlogic = a.logic;
        a.logic = Logic.DEATHSUCK;
        a.hit = Hit.RTS;
        a.delay = 64;
        deathSuck(a);
    }

    private static void deathSuck(Obj a) {
        deathBounce(a);
        deathAnim(a);
        a.delay = (short) dec(a.delay);
        if (a.delay <= 0) {
            a.rotw(a.oldrot);
            a.logic = a.oldlogic;
            a.hit = Hit.HURTDEATH;
            World.sucker = null;
            World.sucking = null;
            rnddelay(a);
            return;
        }
        Obj p = World.sucking;
        int dx = (short) (p.xw() - a.xw());
        int dz = (short) (p.zw() - a.zw());
        int r = Tables.angle(dx, dz) & 0xff;
        a.rotw(r);
        int sa = (r + 128) & 255;
        World.suckAngle = sa;
        for (int i = 0; i < 4; i++) addSoul(a, p, sa);
    }

    private static void addSoul(Obj a, Obj p, int sa) {
        Blood b = World.blood.addLast();
        if (b == null) return;
        int d2 = -(sin(sa) << 5);
        int d3 = cos(sa) << 5;
        b.xvec = d2;
        b.dest = a;
        b.zvec = d3;
        int px = (short) ((d2 >> 16) * 2 + p.xw());
        int pz = (short) ((d3 >> 16) * 2 + p.zw());
        b.x = Fixed.setHi(b.x, (rndw() & 63) - 32 + px);
        b.y = Fixed.setHi(b.y, (rndw() & 63) - 32 + 110);
        b.z = Fixed.setHi(b.z, (rndw() & 63) - 32 + pz);
        b.color = (short) ((rndw() & 1) != 0 ? 0x0f0 : 0x0ff);
    }

    /**
     * Collisions d'un joueur (p1_ob_collwith / p2_ob_collwith) : à deux, 4 pour les deux joueurs
     * ensemble, 6 et 5 en combat (les valeurs de la table) ; à un joueur, la table, inchangée.
     */
    static short playerCollwith(ObjType t, short table) {
        return World.gametype == 1 ? 4 : table;
    }

    /**
     * pickplayer : le joueur visé par un monstre. À un joueur, le joueur 1 ; à deux, le plus proche
     * des deux joueurs vivants (le joueur 2 à égalité, comme l'original).
     */
    static Obj pickPlayer(Obj a) {
        Obj p1 = World.player1;
        if (World.gametype == 0) return p1;
        Obj p2 = World.player2;
        if (p1 == null || p2 == null || p2 == World.BLOCKED) return p1 != null ? p1 : p2;
        if (p1.hitpoints == 0) return p2;
        if (p2.hitpoints == 0) return p1;
        int dx = (short) (a.xw() - p1.xw()), dz = (short) (a.zw() - p1.zw());
        long d0 = (dx * dx + dz * dz) & 0xffffffffL;
        int ex = (short) (a.xw() - p2.xw()), ez = (short) (a.zw() - p2.zw());
        long d1 = (ex * ex + ez * ez) & 0xffffffffL;
        return d0 < d1 ? p1 : p2;
    }

    /** pickcalc : angle vers le joueur (imprécis s'il est invisible). */
    static int aim(Obj a) {
        Obj p = pickPlayer(a);
        if (p == null) return a.rotw() & 0xff;
        int dx = (short) (p.xw() - a.xw());
        int dz = (short) (p.zw() - a.zw());
        int d0 = Tables.angle(dx, dz) & 0xff;
        if (p.invisible != 0) d0 = (d0 + (rndw() & 63) - 32) & 0xff;
        return d0;
    }

    private static int distSqToPlayer(Obj a) {
        Obj p = pickPlayer(a);
        if (p == null) return Integer.MAX_VALUE;
        int d0 = (short) (a.xw() - p.xw());
        int d1 = (short) (a.zw() - p.zw());
        return Fixed.muls(d0, d0) + Fixed.muls(d1, d1);
    }

    // ------------------------------------------------------------------
    // Tirs
    // ------------------------------------------------------------------

    /** shoot : crée une balle de l'arme {@code w} en tête de liste. */
    static void shoot(Obj a, int colltype, int collwith, int hp, int dmg, int speed, int w) {
        Obj b = World.objects.addFirst();
        if (b == null) return;
        b.bouncecnt = a.bouncecnt;
        b.xw(a.xw());
        b.yw((short) (a.yw() + a.firey));
        b.zw(a.zw());
        b.logic = Logic.FIRE;
        b.render = Draw.SHAPE_1;
        b.hit = Hit.RTS;
        b.die = Die.KILL;
        b.colltype = (short) colltype;
        b.collwith = (short) collwith;
        b.hitpoints = (short) hp;
        b.damage = (short) dmg;
        b.movw(speed);
        b.shape = World.bullets[w];
        b.invisible = 0;
        b.framew(0);
        b.chunks = World.sparks[w];
        int r = a.rotw() & 255;
        int cx = sin(r);
        b.lives = (short) cx;
        int xv = Fixed.muls(-cx, speed);
        b.xvec = xv + xv;
        int cz = cos(r);
        b.infra = (short) cz;
        int zv = Fixed.muls(cz, speed);
        b.zvec = zv + zv;
        b.rad = 32;
        b.radsq = 32 * 32;
    }

    private static void fireLogic(Obj a) {
        if (Collision.move(a)) bounce(a);
        else putFire(a);
    }

    private static void putFire(Obj a) {
        int f = (short) (a.framew() + 1);
        if (Integer.compareUnsigned(f & 0xffff, a.shape.frames & 0xffff) >= 0) f = 0;
        a.framew(f);
    }

    /** calcbounce : réfléchit la balle sur le mur touché, ou la détruit. */
    private static void bounce(Obj a) {
        while (true) {
            a.bouncecnt = (short) dec(a.bouncecnt);
            if (a.bouncecnt < 0) {
                makeSparks(a);
                kill(a);
                return;
            }
            Zone w = Collision.closewall;
            int d0 = a.lives, d1 = a.infra;
            int d2 = (short) -w.na;
            int d3 = w.nb;
            int d4 = Fixed.muls(d0, d2) + Fixed.muls(d1, d3);
            d4 = Fixed.hi(d4 + d4);
            d2 = Fixed.hi((Fixed.muls(d4, d2) << 2) - (d0 << 16));
            d3 = Fixed.hi((Fixed.muls(d4, d3) << 2) - (d1 << 16));
            a.lives = (short) d2;
            a.infra = (short) d3;
            int sp = a.movw();
            int xv = Fixed.muls(-d2, sp);
            a.xvec = xv + xv;
            int zv = Fixed.muls(d3, sp);
            a.zvec = zv + zv;
            if (!Collision.move(a)) {
                putFire(a);
                return;
            }
        }
    }

    /** fire1 : le monstre vise (avec imprécision), tire, puis marque une pause. */
    private static void fire1(Obj a) {
        int d0 = aim(a);
        d0 = ((rndw() & 31) - 16 + d0) & 255;
        a.rotw(d0);
        calcvecs(a);
        a.delay = 7;
        a.oldlogic = a.logic;
        a.logic = Logic.PAUSE;
        a.frame = 0;
        shoot(a, 4, 0, 1, 1, 20, 0);
    }

    private static void pauseLogic(Obj a) {
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) return;
        rnddelay(a);
        a.logic = a.oldlogic;
        Obj p = pickPlayer(a);
        if (p == null) return;
        int d0 = aim(a);
        int d1 = (short) ((p.rotw() & 255) - d0);
        if (d1 < 0) d1 = -d1;
        if (d1 < 64 || d1 >= 192) return;
        a.rotw(a.oldrot);
        calcvecs(a);
    }

    private static void pauseLogic2(Obj a) {
        a.hurtwait = (short) dec(a.hurtwait);
        if (a.hurtwait > 0) return;
        a.framew(0);
        a.logic = a.oldlogic2;
        a.hit = a.oldhit;
    }

    /** hurtobject : un monstre touché par une balle saigne et, selon son type, bronche. */
    private static void hurtObject(Obj a, Obj by) {
        if ((by.colltype & 24) != 0) return;
        bloodyMess(a, 23, false);
        a.hurtwait = a.hurtpause;
        if (a.hurtpause == 0) return;
        a.framew(4);
        a.oldlogic2 = a.logic;
        a.oldhit = a.hit;
        a.logic = Logic.PAUSE2;
        a.hit = Hit.RTS;
    }

    /** checkfire : tir du joueur, au front montant du bouton et hors rechargement. */
    static void checkFire(Obj a) {
        if (gunFlash > 0) gunFlash--;
        if (!fireButton(a)) {
            if (a.reloadcnt != 0) a.reloadcnt = (a.reloadcnt - 1) & 0xff;
            return;
        }
        if (a.reloadcnt != 0) {
            a.reloadcnt = (a.reloadcnt - 1) & 0xff;
            return;
        }
        gunFlash = 4;
        int ct = ((a.collwith & 0xffff) & 3) ^ 3;
        int w = a.weapon & 0xffff;
        int hp = WT_HP[w], dmg = WT_DMG[w], sp = WT_SPEED[w];
        int mega = a.mega;
        int rot0 = a.rotw() & 0xffff;
        if (mega == 0) {
            shoot(a, ct, 0, hp, dmg, sp, w);
        } else if (Integer.compareUnsigned(mega, OK) >= 0) {
            a.rotw(rot0 + 8);
            shoot(a, ct, 0, hp, dmg, sp, w);
            a.rotw(rot0 - 8);
            shoot(a, ct, 0, hp, dmg, sp, w);
            a.rotw(rot0);
            shoot(a, ct, 0, hp, dmg, sp, w);
        } else {
            a.rotw(rot0 + 4);
            shoot(a, ct, 0, hp, dmg, sp, w);
            a.rotw(rot0 - 4);
            shoot(a, ct, 0, hp, dmg, sp, w);
            a.rotw(rot0);
        }
        Sound.play(shootSfx(w), 32, 0);
        a.reloadcnt = a.reload;
    }

    /** checkfireb : vrai au seul front montant du bouton de tir. */
    static boolean fireButton(Obj a) {
        int d0 = World.joyb;
        if (d0 == 0) {
            a.lastbut = 0;
            return false;
        }
        if (a.lastbut != 0) return false;
        a.lastbut = (short) d0;
        return true;
    }

    // ------------------------------------------------------------------
    // Bonus
    // ------------------------------------------------------------------

    private static void weaponLogic(Obj a) {
        int ms = (short) (a.movw() + 8);
        a.movw(ms);
        a.yw(Tables.CAMROTS[(ms & 127) * 4 + 1] >> 8);
        a.frame += a.framespeed;
        if (Integer.compareUnsigned(a.framew() & 0xffff, a.shape.frames & 0xffff) >= 0) a.framew(0);
        a.delay = (short) dec(a.delay);
        if (a.delay > 0) return;
        rnddelay(a);
        AnimSet sp = a.chunks;
        if (sp == null) return;
        Obj o = World.objects.addLast();
        if (o == null) return;
        o.x = a.x;
        o.y = a.y;
        o.z = a.z;
        o.xvec = speed2();
        o.yvec = speed2();
        o.zvec = speed2();
        o.shape = sp;
        o.framew(rnd().below(sp.frames));
        o.logic = Logic.SPARKS;
        o.render = Draw.SHAPE_1;
        o.invisible = 0;
        o.colltype = 0;
        o.collwith = 0;
        o.delay = (short) ((rndw() & 15) + 15);
    }

    private static final int[] BNC = {3, 4, 3, 5};

    private static void bouncyLogic(Obj a) {
        a.delay = (short) (a.delay + 1);
        a.framew(BNC[(a.delay >> 1) & 3]);
    }

    // ------------------------------------------------------------------
    // Étincelles, sang, morceaux
    // ------------------------------------------------------------------

    private static int speed1() {
        return ((short) rndw()) << 2;
    }

    private static int speed2() {
        return ((short) rndw()) << 5;
    }

    private static int speed3() {
        return ((short) rndw()) << 4;
    }

    /** makesparks : une étincelle par image de la forme d'étincelles de l'objet. */
    static void makeSparks(Obj a) {
        AnimSet sp = a.chunks;
        if (sp == null) return;
        int x = a.x, y = a.y, z = a.z;
        for (int n = (short) (sp.frames - 1); n >= 0; n--) {
            Obj o = World.objects.addLast();
            if (o == null) return;
            o.x = x;
            o.y = y;
            o.z = z;
            o.xvec = speed2();
            o.yvec = speed2();
            o.zvec = speed2();
            o.shape = sp;
            o.framew(n);
            o.logic = Logic.SPARKS;
            o.render = Draw.SHAPE_1;
            o.invisible = 0;
            o.colltype = 0;
            o.collwith = 0;
            o.delay = (short) ((rndw() & 15) + 15);
        }
    }

    private static void sparksLogic(Obj a) {
        a.delay = (short) dec(a.delay);
        if (a.delay <= 0) {
            kill(a);
            return;
        }
        a.x += a.xvec;
        a.y += a.yvec;
        a.z += a.zvec;
    }

    /** bloodymess : {@code n+1} gouttes ; {@code fast} = bloodymess2 (gerbe plus large). */
    private static void bloodyMess(Obj a, int n, boolean fast) {
        int x = speed2() + a.x;
        int y = speed2() + ((a.gutsy << 16) | (a.mega & 0xffff));
        int z = speed2() + a.z;
        for (; n >= 0; n--) {
            Blood b = World.blood.addLast();
            if (b == null) return;
            b.x = x;
            b.y = y;
            b.z = z;
            b.xvec = fast ? speed3() : speed1();
            b.yvec = fast ? speed3() : speed1();
            b.zvec = fast ? speed3() : speed1();
            b.color = a.blood;
        }
    }

    private static void blowQuick(Obj a) {
        bloodyMess(a, 31, true);
        if (a.chunks == null) {
            bloodyMess(a, 15, true);
            kill(a);
            return;
        }
        blowChunks(a, a.chunks);
        kill(a);
    }

    private static void blowChunks(Obj a, AnimSet c) {
        for (int n = (short) (c.frames - 1); n >= 0; n--) {
            Obj o = World.objects.addLast();
            if (o == null) {
                kill(a);
                return;
            }
            o.x = a.x;
            o.y = -64 << 16;
            o.z = a.z;
            o.xvec = speed3();
            o.yvec = speed3() - 0x40000;
            o.zvec = speed3();
            o.invisible = 0;
            o.colltype = 0;
            o.collwith = 0;
            o.logic = Logic.CHUNK;
            o.shape = c;
            o.render = Draw.SHAPE_1SC;
            o.framew(n);
            o.scale = a.scale;
            int mw = (short) c.maxw;
            o.rad = (short) mw;
            o.radsq = mw * mw;
        }
    }

    private static void chunkLogic(Obj a) {
        if (World.mode == 0) {
            a.yvec += 0x8000;
            a.y += a.yvec;
            if (a.y >= 0) {
                kill(a);
                return;
            }
            a.x += a.xvec;
            a.z += a.zvec;
            return;
        }
        a.yvec += 0x8000;
        int d0 = a.yvec + a.y;
        if (d0 < 0) {
            a.y = d0;
            if (Collision.move(a)) {
                a.xvec = 0;
                a.zvec = 0;
            }
            return;
        }
        Sound.play(Sound.splat, 32, -1);
        Gore g = World.gore.addLast();
        if (g == null) {
            World.gore.remove(World.gore.first());
            g = World.gore.addLast();
            if (g == null) {
                kill(a);
                return;
            }
        }
        g.x = (short) a.xw();
        g.z = (short) a.zw();
        g.shape = a.shape.frame[a.framew()];
        kill(a);
    }

    /** moveblood : gravité des gouttes ; les particules d'âme filent vers la tête de mort. */
    static void moveBlood() {
        ArrayList<Blood> list = new ArrayList<>();
        for (Blood b = World.blood.first(); b != null; b = World.blood.next(b)) list.add(b);
        for (Blood b : list) {
            if (Fixed.hi(b.y) > 0) {
                if (World.sucking == null) {
                    World.blood.remove(b);
                    continue;
                }
                b.x += b.xvec;
                b.z += b.zvec;
                Obj d = b.dest;
                int dx = (short) (Fixed.hi(b.x) - d.xw());
                int dz = (short) (Fixed.hi(b.z) - d.zw());
                int dist = Fixed.muls(dx, dx) + Fixed.muls(dz, dz);
                if (Integer.compareUnsigned(dist, 64 * 64) >= 0) continue;
                World.blood.remove(b);
                continue;
            }
            b.yvec += 0x8000;
            int ny = b.y + b.yvec;
            b.y = ny;
            if (ny >= 0) {
                World.blood.remove(b);
                continue;
            }
            b.x += b.xvec;
            b.z += b.zvec;
        }
    }
}
