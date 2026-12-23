package gloom.tools;

import gloom.engine.Blood;
import gloom.engine.Gore;
import gloom.engine.Messages;
import gloom.engine.Obj;
import gloom.engine.Palettes;
import gloom.engine.Players;
import gloom.engine.World;
import gloom.engine.Zone;
import gloom.host.LevelScene;

/** Adaptateur du moteur natif pour {@link Trace} : mêmes textes d'état que {@link TraceOld}. */
public final class TraceNative implements Trace.Engine {

    private LevelScene scene;

    @Override public void init(int w, int h, String map, String tile) {
        scene = new LevelScene();
        scene.init(w, h, map, tile);
        scene.player.lives = 5;
        scene.player.hitpoints = 25;
        Players.reset(scene.player);
        World.finished = 0;
        World.finished2 = 0;
    }

    @Override public void input(int x, int y, int b, int s) { scene.setInput(x, y, b, s); }
    @Override public void tick() { scene.tick(); }
    /** {@code -Dtrace.bare=true} : vue 3D seule, sans arme ni panneau (pour comparer avec {@link OldScene}). */
    private static final boolean BARE = Boolean.getBoolean("trace.bare");

    @Override public void render() {
        if (!BARE) {
            scene.renderFrame();
            return;
        }
        scene.renderer.render(scene.player);
        Messages.current(scene.player);
    }
    @Override public int pixel(int i) { return scene.framebuffer()[i] & 0xffff; }

    @Override public String objects() {
        StringBuilder sb = new StringBuilder();
        for (Obj o = World.objects.first(); o != null; o = World.objects.next(o)) {
            sb.append('[').append(o.x).append(',').append(o.y).append(',').append(o.z)
              .append(" r").append(o.rot).append(" f").append(o.frame).append(" hp").append(o.hitpoints)
              .append(" d").append(o.delay).append(" v").append(o.xvec).append(',').append(o.yvec).append(',').append(o.zvec)
              .append(' ').append(o.logic.name())
              .append('/').append(o.hit.name())
              .append('/').append(o.die == gloom.engine.Die.NONE ? "?0" : o.die.name())
              .append('/').append(o.render.id)
              .append(" c").append(o.colltype & 0xffff).append(',').append(o.collwith & 0xffff)
              .append(" ms").append(o.movspeed).append(" b").append(o.bounce & 0xffff)
              .append(" i").append(o.invisible).append(" sc").append(o.scale & 0xffff)
              .append(" rad").append(o.rad).append("] ");
        }
        return sb.toString();
    }

    @Override public String blood() {
        StringBuilder sb = new StringBuilder();
        for (Blood b = World.blood.first(); b != null; b = World.blood.next(b)) {
            sb.append('[').append(b.x).append(',').append(b.y).append(',').append(b.z).append(' ').append(b.color).append("] ");
        }
        return sb.toString();
    }

    @Override public String gore() {
        StringBuilder sb = new StringBuilder();
        for (Gore g = World.gore.first(); g != null; g = World.gore.next(g)) {
            sb.append('[').append(g.x).append(',').append(g.z).append("] ");
        }
        return sb.toString();
    }

    @Override public String zones() {
        StringBuilder sb = new StringBuilder();
        for (Zone z : World.zones) {
            sb.append(z.lx).append(',').append(z.lz).append(',').append(z.rx).append(',').append(z.rz).append(',')
              .append(z.a).append(',').append(z.b).append(',').append(z.na).append(',').append(z.nb).append(',')
              .append(z.open).append(',').append(z.t[0] & 0xff).append(' ');
        }
        return sb.toString();
    }

    @Override public String player() {
        Obj p = World.player1;
        if (p == null) return "-";
        String pk = p.palette == Palettes.NORMAL ? "n" : p.palette == Palettes.RED ? "r" : p.palette == Palettes.WHITE ? "w" : "?";
        return "hp" + p.hitpoints + " w" + p.weapon + " rl" + p.reload + " rc" + p.reloadcnt + " l" + p.lives
                + " m" + p.mega + " t" + p.thermo + " iv" + p.invisible + " px" + p.pixsize + " pa" + pk
                + " mt" + p.messtimer + " bc" + p.bouncecnt + " fin" + World.finished + "," + World.finished2
                + " ey" + p.eyey + " mess=" + Messages.lastText() + "#" + Messages.seq();
    }
}
