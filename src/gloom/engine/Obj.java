package gloom.engine;

import gloom.res.AnimSet;

/**
 * Un objet du jeu : joueur, monstre, bonus, balle, étincelle, morceau de corps.
 *
 * <p>Positions, angle, image et vitesses sont en virgule fixe 16.16 ({@code int}, partie entière dans
 * le mot fort, lue par {@link Fixed#hi}) ; les autres grandeurs sont des mots de 16 bits
 * ({@code short}). Certains mots ont deux usages selon le type d'objet, comme dans l'original :
 * ils sont signalés en commentaire.</p>
 */
public final class Obj extends Pool.Node {

    public int x, y, z, rot;

    // --- bloc copié depuis la définition du type (ObjType) ---
    public int rotspeed, movspeed;
    public AnimSet shape;
    public Logic logic = Logic.RTS;
    public Draw render = Draw.NONE;
    public Hit hit = Hit.RTS;
    public Die die = Die.NONE;
    public short eyey, firey, gutsy;
    /** Méga-arme (joueur) ; « othery » pour les autres. */
    public short mega;
    public short colltype, collwith, cntrl, damage, hitpoints, think;
    public int frame, framespeed;
    public short base, range, weapon;
    /** Octets non signés : cadence de tir et compte à rebours avant le prochain tir. */
    public int reload, reloadcnt;
    public short hurtpause;
    /** Cadence de tir (terra) ou de coup de poing (baldy). */
    public short firerate;
    public short bouncecnt;
    /** Nombre de tirs d'une rafale (terra). */
    public short firecnt;
    public short scale, lastbut, blood, ypad;

    // --- état ---
    public Logic oldlogic = Logic.RTS, oldlogic2 = Logic.RTS;
    public Hit oldhit = Hit.RTS;
    public Die olddie = Die.NONE;
    public short oldrot, newrot;
    public int yvec, xvec, zvec, radsq;
    public short rad, delay;
    /** Balancement de la marche (joueur, armes au sol) ; second délai (terra). */
    public short bounce;
    public short hurtwait;
    /** Dernier objet touché (une collision par contact). */
    public Obj washit;
    /** Vies (joueur) ; composante X du vecteur unitaire de tir (balles). */
    public short lives;
    /** Vision infrarouge (joueur) ; composante Z du vecteur unitaire de tir (balles). */
    public short infra;
    public short thermo, invisible, hyper, update;
    public short messlen, messtimer;
    public PalSet palette;
    public short paltimer, pixsize, pixsizeadd, telex, telez, telerot;
    public AnimSet chunks;

    // --- accès au mot fort (partie entière) des champs 16.16, comme les move.w de l'original ---
    public int xw() { return Fixed.hi(x); }
    public int yw() { return Fixed.hi(y); }
    public int zw() { return Fixed.hi(z); }
    public int rotw() { return Fixed.hi(rot); }
    public int framew() { return Fixed.hi(frame); }
    public int movw() { return Fixed.hi(movspeed); }
    public int rotspw() { return Fixed.hi(rotspeed); }
    public void xw(int v) { x = Fixed.setHi(x, v); }
    public void yw(int v) { y = Fixed.setHi(y, v); }
    public void zw(int v) { z = Fixed.setHi(z, v); }
    public void rotw(int v) { rot = Fixed.setHi(rot, v); }
    public void framew(int v) { frame = Fixed.setHi(frame, v); }
    public void movw(int v) { movspeed = Fixed.setHi(movspeed, v); }
    public void rotspw(int v) { rotspeed = Fixed.setHi(rotspeed, v); }
}
