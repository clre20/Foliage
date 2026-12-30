package s;
import org.bukkit.*; import org.bukkit.entity.*; import org.bukkit.event.*; import org.bukkit.plugin.*; import org.bukkit.plugin.java.JavaPlugin; import java.util.concurrent.atomic.*;
/** Entities come into the world in region ticks while a scheduler task spawns and removes others in the same chunks; both need the plugin's lock. */
class Add {
    static void run(JavaPlugin p, Plugin load) {
        World w = Bukkit.getWorlds().get(0); int[] xs = {0, 6000, 12000}; AtomicInteger bad = new AtomicInteger(), made = new AtomicInteger(), events = new AtomicInteger(), cme = new AtomicInteger(); for (int x : xs) w.setChunkForceLoaded(x >> 4, 0, true);
        Bukkit.getPluginManager().registerEvent(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent.class, new Listener() { }, EventPriority.NORMAL, (l, e) -> { events.incrementAndGet(); Slow.burn(1); }, p);
        Bukkit.getScheduler().runTaskLater(p, () -> {
            for (int x : xs) { Location at = new Location(w, x + 8, 200, 8); Bukkit.getRegionScheduler().runAtFixedRate(load, at, t -> { for (int i = 0; i < 4; i++) { Entity e = w.spawn(at, ArmorStand.class, a -> a.setGravity(false)); if (!e.isValid()) bad.incrementAndGet(); e.remove(); if (e.isValid()) bad.incrementAndGet(); made.incrementAndGet(); } }, 1, 1); }
            Bukkit.getScheduler().runTaskTimer(p, () -> { for (int x : xs) { Entity e = w.spawnEntity(new Location(w, x + 8, 201, 8), EntityType.ARMOR_STAND); made.incrementAndGet(); if (!e.isValid()) bad.incrementAndGet(); e.remove(); if (e.isValid()) bad.incrementAndGet(); } }, 1, 1);
            // a plugin's own list, searched with equals() in every region: only one of them may be in it at a time
            java.util.ArrayList<Entity> list = new java.util.ArrayList<>(); for (int x : xs) for (int i = 0; i < 20; i++) list.add(w.spawn(new Location(w, x + 8, 210, 8), ArmorStand.class, a -> a.setGravity(false)));
            for (int x : xs) { Location at = new Location(w, x + 8, 200, 8); Bukkit.getRegionScheduler().runAtFixedRate(p, at, t -> { try { Entity last = list.get(list.size() - 1); int k = 0; for (Entity e : list) { k++; if (e.equals(last)) break; } list.remove(last); list.add(0, last); } catch (RuntimeException ex) { if (cme.incrementAndGet() == 1) ex.printStackTrace(); } }, 1, 1); }
            Bukkit.getScheduler().runTaskLater(p, () -> { p.getLogger().info("ADD made=" + made + " events=" + events + " bad=" + bad + " list=" + cme + " borrows=" + io.github.clre20.foliage.compat.ParallelTicks.BORROWS + " timeouts=" + io.github.clre20.foliage.compat.ParallelTicks.TIMEOUTS); p.getLogger().info("SLOW mode=14"); }, 600);
        }, 100);
    }
}
