package gloom.net;

import fr.eloane.kit.net.SerialLink;
import gloom.engine.World;

import java.util.ArrayDeque;

/**
 * La liaison série de Gloom, sur le réseau local du kit ({@code kit-net}) : les deux machines font
 * tourner la même partie et s'échangent, à chaque pas, un octet de manette.
 *
 * <p>Comme l'original ({@code readjoy}, {@code encodejoy}, {@code syncup} de gloom.s) : chaque octet
 * local part aussitôt et entre dans une file de {@code lag} pas, si bien que la manette locale est
 * jouée en même temps que celle de l'autre machine, qui arrive avec le même retard. Le bit 7 porte
 * un code de fin ({@code finished}) : quitter s'applique sur les deux machines au même pas. Le
 * joueur 1 est le maître, le joueur 2 le client ; la manette 0 est toujours celle du joueur 1.
 *
 * <p>Rien ne bloque le fil du jeu : {@link #step} dit si le pas peut être joué (sinon on redessine
 * la même image), {@link #sync} est le rendez-vous {@code qsync} ($8f), {@link #read} attend un
 * message sans bloquer. Une liaison perdue lance la {@code LinkException} du kit.
 */
public final class NetPlay {

    /** Rendez-vous (qsync) : aucune manette ne l'envoie (bit 7 et code 15). */
    private static final int SYNC = 0x8f;

    public final SerialLink link;
    public final boolean master;
    private int lag = 2;
    private final ArrayDeque<Integer> local = new ArrayDeque<>(), remote = new ArrayDeque<>();
    private boolean sent, syncSent;
    private int finishing;           // code de fin demandé par ce joueur (0 : aucun)
    private int steps;               // pas joués dans le niveau (vérification)

    public NetPlay(SerialLink link) {
        this.link = link;
        this.master = link.isMaster();
    }

    /**
     * Retard en pas, choisi par le maître d'après l'aller-retour mesuré (la moitié du trajet, en pas
     * de 20 ms, plus une marge), comme {@code syncup} ; 2 au moins.
     */
    public int measureLag() {
        long rtt = link.latency().toMillis();
        lag = (int) Math.max(2, Math.min(25, (rtt / 2 + 19) / 20 + 1));
        return lag;
    }

    public int lag() {
        return lag;
    }

    public void lag(int lag) {
        this.lag = Math.max(1, lag);
    }

    /** Début de niveau : files remplies de {@code lag} manettes au repos (initlag). */
    public void startLevel() {
        local.clear();
        remote.clear();
        for (int i = 0; i < lag; i++) { local.add(0); remote.add(0); }
        sent = false;
        finishing = 0;
        steps = 0;
    }

    /** Ce joueur quitte la partie : le code part avec la prochaine manette (bit 7). */
    public void quit() {
        if (finishing == 0) finishing = 1;
    }

    /**
     * Un pas : envoie la manette locale (une fois par pas), puis, si celle de l'autre machine est là,
     * pose les deux manettes ({@code World.joy[0]} joueur 1, {@code [1]} joueur 2) et un éventuel
     * code de fin ; false : rien reçu encore, ne pas faire avancer la partie.
     */
    public boolean step(int joyx, int joyy, int joyb, int joys) {
        if (!sent) {
            int b = finishing != 0 ? 0x80 | finishing : encode(joyx, joyy, joyb, joys);
            link.send(b);
            local.add(b);
            sent = true;
        }
        while (link.available() > 0) remote.add(link.receive());
        if (remote.isEmpty()) return false;
        int mine = local.poll(), his = remote.poll();
        sent = false;
        steps++;
        apply(master ? 0 : 1, mine);
        apply(master ? 1 : 0, his);
        return true;
    }

    /** Pas joués depuis le début du niveau. */
    public int steps() {
        return steps;
    }

    private static void apply(int slot, int b) {
        if ((b & 0x80) != 0) {
            if (World.finished == 0) World.finished = (short) (b & 0x7f);
            World.setInput(slot, 0, 0, 0, 0);
            return;
        }
        int x = (b & 1) != 0 ? -1 : (b & 2) != 0 ? 1 : 0;
        int y = (b & 4) != 0 ? -1 : (b & 8) != 0 ? 1 : 0;
        World.setInput(slot, x, y, (b & 16) != 0 ? -1 : 0, (b & 32) != 0 ? -1 : 0);
    }

    /** encodejoy : bit 0 gauche, 1 droite, 2 avant, 3 arrière, 4 tir, 5 pas de côté. */
    public static int encode(int joyx, int joyy, int joyb, int joys) {
        int b = 0;
        if (joyx < 0) b |= 1; else if (joyx > 0) b |= 2;
        if (joyy < 0) b |= 4; else if (joyy > 0) b |= 8;
        if (joyb != 0) b |= 16;
        if (joys != 0) b |= 32;
        return b;
    }

    /**
     * Rendez-vous (qsync2) : envoie $8f une fois, puis jette ce qui précède le $8f de l'autre machine
     * (les manettes envoyées en avance à la fin du niveau). true quand les deux sont au rendez-vous.
     */
    public boolean sync() {
        if (!syncSent) { link.send(SYNC); syncSent = true; }
        while (link.available() > 0) {
            if (link.receive() == SYNC) { syncSent = false; return true; }
        }
        return false;
    }

    /** {@code n} octets s'ils sont tous arrivés, sinon null (sans attendre). */
    public byte[] read(int n) {
        return link.available() >= n ? link.receive(n) : null;
    }

    public void close() {
        link.close();
    }
}
