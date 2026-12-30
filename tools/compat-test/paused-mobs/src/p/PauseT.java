package p;
import java.util.*; import java.util.concurrent.*; import java.util.concurrent.atomic.*; import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.entity.*; import org.bukkit.event.*; import org.bukkit.event.entity.*; import org.bukkit.plugin.java.JavaPlugin;
import com.destroystokyo.paper.event.entity.*; import io.papermc.paper.event.entity.*;
/**
 * Mobs that search all the time, while plugin code moves, kills, removes, mounts and teleports them, changes blocks and asks for paths itself.
 * Every tick of every mob has to begin and end once: ticksLived of the ones left alone grows by one per tick.
 */
public class PauseT extends JavaPlugin implements Listener {
    final Random rnd = new Random(7); final Set<Mob> mobs = ConcurrentHashMap.newKeySet(); final AtomicLong ticks = new AtomicLong(), kills = new AtomicLong(), removes = new AtomicLong(), tps = new AtomicLong(), far = new AtomicLong(), rides = new AtomicLong(), asks = new AtomicLong(), events = new AtomicLong(), bad = new AtomicLong(), blocks = new AtomicLong(), nested = new AtomicLong();
    final Map<UUID, int[]> lived = new HashMap<>(); int depth; World w, other; final int cx = 200, cz = 200;
    @Override public void onEnable() {
        w = Bukkit.getWorlds().get(0); other = Bukkit.getWorlds().get(1); w.setGameRule(GameRule.DO_MOB_SPAWNING, false); w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false); w.setTime(14000); w.setGameRule(GameRule.MAX_ENTITY_CRAMMING, 0);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) w.setChunkForceLoaded((cx >> 4) + x, (cz >> 4) + z, true);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { w.setChunkForceLoaded(200 + x, 200 + z, true); other.setChunkForceLoaded(x, z, true); }
        Bukkit.getPluginManager().registerEvents(this, this);
        Location c = new Location(w, cx, 100, cz); Bukkit.getRegionScheduler().runAtFixedRate(this, c, t -> { try { tick(); } catch (Throwable e) { bad.incrementAndGet(); e.printStackTrace(); } }, 100, 1);
    }
    Mob spawn() { EntityType[] T = { EntityType.VILLAGER, EntityType.VILLAGER, EntityType.ZOMBIE, EntityType.HUSK, EntityType.SPIDER, EntityType.BEE, EntityType.CREEPER, EntityType.IRON_GOLEM, EntityType.PIGLIN, EntityType.WOLF, EntityType.DROWNED, EntityType.ALLAY };
        int x = cx - 40 + rnd.nextInt(80), z = cz - 40 + rnd.nextInt(80); Mob m = (Mob) w.spawnEntity(w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).getLocation().add(0.5, 1, 0.5), T[rnd.nextInt(T.length)]); m.setRemoveWhenFarAway(false); mobs.add(m); return m; }
    void tick() {
        long n = ticks.incrementAndGet(); mobs.removeIf(m -> !m.isValid()); while (mobs.size() < 260) spawn();
        List<Mob> l = new ArrayList<>(mobs); Set<UUID> here = new HashSet<>();
        for (Mob m : l) { if (m.getWorld() != w || Math.abs(m.getX() - cx) > 72 || Math.abs(m.getZ() - cz) > 72) { lived.remove(m.getUniqueId()); continue; } here.add(m.getUniqueId()); int[] p = lived.get(m.getUniqueId()); int now = m.getTicksLived(); if (p != null && p[1] == n - 1 && now - p[0] != 1) { if (bad.incrementAndGet() < 20) getLogger().warning("ticksLived " + m.getType() + " " + p[0] + " -> " + now); } lived.put(m.getUniqueId(), new int[]{now, (int) n}); }
        lived.keySet().retainAll(here);
        if (n % 200 == 0) getLogger().info("PT tick " + n + " mobs " + mobs.size() + " kills " + kills + " removes " + removes + " tp " + tps + " far " + far + " rides " + rides + " asks " + asks + " events " + events + " blocks " + blocks + " nested " + nested + " BAD " + bad + " | " + io.github.clre20.foliage.compat.ParallelSearch.status() + " plugin " + io.github.clre20.foliage.compat.ParallelSearch.PLUGIN_ON_STACK);
    }
    /** Runs inside the tick of some mob and picks others, which may be paused. */
    void mess() {
        if (++depth > 1) { nested.incrementAndGet(); depth--; return; }
        try { List<Mob> l = new ArrayList<>(mobs); if (l.isEmpty()) return; Mob m = l.get(rnd.nextInt(l.size())); if (!m.isValid() || !Bukkit.isOwnedByCurrentRegion(m)) return;
            switch (rnd.nextInt(12)) { case 0 -> { m.setHealth(0); kills.incrementAndGet(); } case 1 -> { m.remove(); removes.incrementAndGet(); }
                case 2 -> { m.teleport(m.getLocation().add(rnd.nextInt(9) - 4, 1, rnd.nextInt(9) - 4)); tps.incrementAndGet(); }
                case 3 -> { m.teleportAsync(rnd.nextBoolean() ? new Location(w, 3208, w.getHighestBlockYAt(3208, 3208) + 1, 3208) : new Location(other, 8, 80, 8)); far.incrementAndGet(); }
                case 4 -> { Mob v = l.get(rnd.nextInt(l.size())); if (v != m && v.isValid() && Bukkit.isOwnedByCurrentRegion(v)) { v.addPassenger(m); rides.incrementAndGet(); } }
                case 5 -> { m.leaveVehicle(); m.eject(); }
                case 6, 7 -> { m.getPathfinder().moveTo(m.getLocation().add(rnd.nextInt(41) - 20, 0, rnd.nextInt(41) - 20)); asks.incrementAndGet(); }
                case 8 -> m.getPathfinder().stopPathfinding();
                case 9 -> { if (Boolean.getBoolean("pt.noblocks")) return; Block b = m.getLocation().getBlock().getRelative(rnd.nextInt(7) - 3, -1 + rnd.nextInt(3), rnd.nextInt(7) - 3); b.setType(new Material[]{ Material.WATER, Material.COBBLESTONE, Material.AIR, Material.OAK_FENCE, Material.CACTUS, Material.LAVA }[rnd.nextInt(6)], true); blocks.incrementAndGet(); }
                case 10 -> { LivingEntity t = l.get(rnd.nextInt(l.size())); if (t.isValid() && Bukkit.isOwnedByCurrentRegion(t)) m.setTarget(t); }
                default -> m.damage(1); }
        } catch (Throwable e) { if (bad.incrementAndGet() < 20) e.printStackTrace(); } finally { depth--; } }
    @EventHandler public void a(EntityPathfindEvent e) { events.incrementAndGet(); if (rnd.nextInt(3) == 0) mess(); if (rnd.nextInt(50) == 0) e.setCancelled(true); }
    @EventHandler public void b(EntityTargetEvent e) { events.incrementAndGet(); if (rnd.nextInt(4) == 0) mess(); }
    @EventHandler public void c(EntityMoveEvent e) { if (rnd.nextInt(400) == 0) { events.incrementAndGet(); mess(); } }
    @EventHandler public void d(EntityDamageEvent e) { if (rnd.nextInt(10) == 0) mess(); }
}
