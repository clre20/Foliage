import java.util.*;
import java.util.function.*;
import opt.Missing;
import opt.MissingItf;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.plugin.java.JavaPlugin;

/** A listener that uses classes of an optional dependency that is not there ({@code opt.*} is left out of the jar). */
public final class OptT extends JavaPlugin implements Listener {

    /** Own types in the calls that get a bridge. */
    interface Helper { Box[] boxes(Entity e, Box one, long n); }
    static final class Box implements Helper {
        final Object v; Box(final Object v) { this.v = v; }
        public Box[] boxes(final Entity e, final Box one, final long n) { return new Box[] {one, new Box(e.getUniqueId() + "/" + n)}; }
    }
    static Box make(final Entity e, final Box[] in, final double d) { return new Box(e.getType() + ":" + in.length + ":" + d); }
    static Box nothing(final Entity e) { return null; }
    static int count(final Entity e, final int a, final long b) { return (int) (a + b); }

    private boolean has;

    @Override public void onEnable() {
        this.has = false; // the optional plugin is not installed
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            final World w = Bukkit.getWorlds().get(0);
            final Cow cow = w.spawn(new Location(w, 8, 100, 8), Cow.class);
            this.calls(cow);
            cow.remove();
        }, 40);
    }

    @EventHandler public void onSpawn(final EntitySpawnEvent e) {
        if (e.getEntityType() == EntityType.COW) this.getLogger().info("OPT event OK");
        if (this.has) {
            final Missing m = Missing.of(e.getEntity());
            m.rename((LivingEntity) e.getEntity(), new Missing[] {m});
            final MissingItf itf = m.itf(e.getEntity());
            final Function<Entity, MissingItf> ref = m::itf;
            itf.accept(e.getEntity(), ref);
        }
    }

    private void calls(final Cow cow) {
        final StringBuilder bad = new StringBuilder();
        final Box one = make(cow, new Box[] {new Box(1), null}, 2.5);
        if (!"COW:2:2.5".equals(one.v)) bad.append(" make=").append(one.v);
        final Box[] two = ((Helper) one).boxes(cow, one, 7L);
        if (two[0] != one || !two[1].v.equals(cow.getUniqueId() + "/7")) bad.append(" boxes");
        if (nothing(cow) != null || count(cow, 3, 4L) != 7) bad.append(" nothing/count");
        final Supplier<Location> at = cow::getLocation; // captured, the declaring interface is Entity
        final Consumer<Boolean> silent = cow::setSilent;
        final Function<Entity, Location> of = Entity::getLocation; // not captured
        final BiFunction<Entity, Box[], Box> own = (e, b) -> make(e, b, 1);
        silent.accept(true);
        if (!at.get().equals(of.apply(cow)) || !cow.isSilent() || !"COW:0:1.0".equals(own.apply(cow, new Box[0]).v)) bad.append(" refs");
        final IntSupplier age = cow::getAge;
        final Runnable run = (Runnable & java.io.Serializable) cow::setAdult;
        run.run();
        if (age.getAsInt() != cow.getAge()) bad.append(" age");
        int n = 0;
        for (final java.lang.reflect.Method m : this.getClass().getDeclaredMethods()) if (!m.isSynthetic()) n++;
        this.getLogger().info((bad.isEmpty() ? "OPT calls OK" : "OPT calls BAD" + bad) + ", methods " + n);
    }
}
