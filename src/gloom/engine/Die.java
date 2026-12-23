package gloom.engine;

/** Ce qui arrive quand les points de vie d'un objet tombent à zéro (mort, ou ramassage d'un bonus). */
public enum Die {
    NONE, PLAYERDIE, HEALTHGOT, WEAPONGOT, THERMOGOT, INVISIGOT, INVINCGOT, BOUNCYGOT, BLOWDRAGON, BLOWOBJECT,
    BLOWTERRA, BLOWDEATH, KILL, BLOWDB
}
