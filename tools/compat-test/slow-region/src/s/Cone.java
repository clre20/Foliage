package s;
import org.bukkit.*; import org.bukkit.entity.*; import org.bukkit.util.Vector; import org.bukkit.plugin.java.JavaPlugin; import java.util.concurrent.atomic.*;
/** Light cone in parallel mode: a fast entity merges two regions, they split again after it stops; TNT blasts between them. */
class Cone {
    static void run(JavaPlugin p) {
        World w = Bukkit.getWorlds().get(0); int ax = 16000, bx = ax + Integer.getInteger("cone.dist", 54) * 16, z = 16000;
        for (int x : new int[]{ax, bx}) for (int i = -1; i < 2; i++) for (int j = -1; j < 2; j++) w.setChunkForceLoaded((x >> 4) + i, (z >> 4) + j, true);
        if (Integer.getInteger("cone.sweep") != null) { sweep(p, w); return; } AtomicInteger max = new AtomicInteger(), min = new AtomicInteger(99), errs = new AtomicInteger(); AtomicLong ticksA = new AtomicLong(), ticksB = new AtomicLong();
        Bukkit.getScheduler().runTaskLater(p, () -> {
            Location a = new Location(w, ax + 8, 100, z + 8), b = new Location(w, bx + 8, 100, z + 8);
            Entity e = w.spawn(a, ArmorStand.class, s -> s.setGravity(false)); Entity eb = w.spawn(b, ArmorStand.class, s -> s.setGravity(false));
            Bukkit.getRegionScheduler().runAtFixedRate(p, a, t -> ticksA.incrementAndGet(), 1, 1); Bukkit.getRegionScheduler().runAtFixedRate(p, b, t -> ticksB.incrementAndGet(), 1, 1);
            for (int c = 0; c < 6; c++) { final int cy = c;
                Bukkit.getScheduler().runTaskLater(p, () -> { int[] k = {0}; Bukkit.getRegionScheduler().runAtFixedRate(p, a, t -> { if (k[0]++ >= 100) { t.cancel(); e.setVelocity(new Vector(0, 0, 0)); return; } var h = ((org.bukkit.craftbukkit.entity.CraftEntity) e).getHandle(); h.setPos(a.getX(), 100, a.getZ()); h.setDeltaMovement(new net.minecraft.world.phys.Vec3(19.5, 0, 0)); }, 1, 1); }, 60 + cy * 400L);
                Bukkit.getScheduler().runTaskLater(p, () -> say(p, "cycle " + cy + " fast", w), 60 + cy * 400L + 95); Bukkit.getScheduler().runTaskLater(p, () -> say(p, "cycle " + cy + " calm", w), 60 + cy * 400L + 390); }
            Bukkit.getScheduler().runTaskLater(p, () -> { for (int i = 0; i < 200; i++) { final int k = i; w.spawn(new Location(w, ax + 8, 120, z + 8), org.bukkit.entity.TNTPrimed.class, t -> { t.setFuseTicks(40); t.setVelocity(new Vector(8 + k % 10, 0.3, 0)); }); } }, 2500);
            Bukkit.getScheduler().runTaskLater(p, () -> { say(p, "after tnt", w); p.getLogger().info("CONE DONE errs=" + errs + " ticksA=" + ticksA + " ticksB=" + ticksB + " aliveB=" + eb.isValid()); p.getLogger().info("SLOW mode=8"); }, 2700);
        }, 100);
    }
    static void say(JavaPlugin p, String what, World w) { AtomicInteger n = new AtomicInteger(); ((org.bukkit.craftbukkit.CraftWorld) w).getHandle().regioniser.computeForAllRegionsUnsynchronised(r -> n.incrementAndGet()); p.getLogger().info("CONE " + what + " regions=" + n + " raises=" + io.github.clre20.foliage.compat.LightCone.RAISES + " lowers=" + io.github.clre20.foliage.compat.LightCone.LOWERS + " merges=" + io.papermc.paper.threadedregions.ThreadedRegionizer.FOLIAGE_MERGES + " splits=" + io.papermc.paper.threadedregions.ThreadedRegionizer.FOLIAGE_SPLITS); }
    /** Pairs of force-loaded chunks at growing distance, 4000 blocks apart from each other: which ones share a region. */
    static void sweep(JavaPlugin p, World w) {
        int[] d = {8, 10, 12, 14, 16, 18, 20, 22, 24, 26, 28, 30, 32, 34, 36, 40}; for (int i = 0; i < d.length; i++) { int z = 20000 + i * 4000; w.setChunkForceLoaded(1000, z >> 4, true); w.setChunkForceLoaded(1000 + d[i], z >> 4, true); }
        Bukkit.getScheduler().runTaskLater(p, () -> { StringBuilder sb = new StringBuilder("CONE same region at chunk distance:"); var rz = ((org.bukkit.craftbukkit.CraftWorld) w).getHandle().regioniser;
            for (int i = 0; i < d.length; i++) { int z = (20000 + i * 4000) >> 4; sb.append(' ').append(d[i]).append(rz.getRegionAtUnsynchronised(1000, z) == rz.getRegionAtUnsynchronised(1000 + d[i], z) ? "=yes" : "=no"); }
            p.getLogger().info(sb.toString()); p.getLogger().info("SLOW mode=8"); }, 400);
    }
}
