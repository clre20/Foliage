package s;
import org.bukkit.*; import org.bukkit.entity.*; import org.bukkit.plugin.java.JavaPlugin; import java.util.concurrent.atomic.*;
public class Slow extends JavaPlugin {
    static void burn(long ms) { long e = System.nanoTime() + ms * 1_000_000L; while (System.nanoTime() < e) Thread.onSpinWait(); }
    final AtomicLong[] n = new AtomicLong[4]; final AtomicLong g = new AtomicLong(); int mode = Integer.getInteger("slow.mode", 0); int slowMs = Integer.getInteger("slow.ms", 100);
    @Override public void onEnable() { if (mode == 8) { Cone.run(this); return; }
        World w = Bukkit.getWorlds().get(0); int[] xs = {0, 6000, 12000, 18000};
        for (int i = 0; i < 4; i++) { n[i] = new AtomicLong(); w.setChunkForceLoaded(xs[i] >> 4, 0, true); }
        Bukkit.getScheduler().runTaskLater(this, () -> {
            Entity[] es = new Entity[4];
            for (int i = 0; i < 4; i++) { es[i] = w.spawn(new Location(w, xs[i] + 8, 100, 8), ArmorStand.class, a -> a.setGravity(false)); final int k = i; Location l = new Location(w, xs[i] + 8, 100, 8);
                Bukkit.getRegionScheduler().runAtFixedRate(this, l, t -> { n[k].incrementAndGet(); if (k == 3 && started) burn(slowMs); }, 1, 1); }
            if (mode == 4) for (int i = 0; i < 3; i++) { final int k = i; final boolean[] in = new boolean[1]; final long[] seq = new long[2];
                Bukkit.getRegionScheduler().runAtFixedRate(this, new Location(w, xs[i] + 8, 100, 8), t -> { V v = new V(); marks[k] = v; v.on = true; burn(1);
                    for (int a = 0; a < 3; a++) { long id = ++seq[0]; Bukkit.getScheduler().runTask(this, () -> { runs.incrementAndGet(); if (v.on) early.incrementAndGet(); if (id != seq[1] + 1) order.incrementAndGet(); seq[1] = id; }); burn(2); }
                    burn(5); v.on = false; }, 1, 1); }
            if (mode == 9) { for (int i = 0; i < 3; i++) for (int k = 0; k < Integer.getInteger("slow.mobs", 500); k++) w.spawnEntity(new Location(w, xs[i] + 2 + k % 12, -60, 2 + k / 12 % 12), k % 2 == 0 ? EntityType.VILLAGER : EntityType.COW);
                Bukkit.getScheduler().runTaskTimer(this, () -> { if (!started) return; long t0 = System.nanoTime(); for (int a = 0; a < 5; a++) for (int i = 0; i < 3; i++) es[i].getLocation(); long d = System.nanoTime() - t0; runs.incrementAndGet(); early.addAndGet(d / 1000); if (d / 1000 > order.get()) order.set(d / 1000); }, 1, 1); }
            if (mode == 7) { for (int i = 0; i < 3; i++) { final int k = i; Bukkit.getRegionScheduler().runAtFixedRate(this, new Location(w, xs[i] + 8, 100, 8), t -> { runs.incrementAndGet(); Bukkit.getPluginManager().callEvent(new Ev()); burn(3); }, 1, 1); }
                Bukkit.getPluginManager().registerEvent(Ev.class, new org.bukkit.event.Listener() { }, org.bukkit.event.EventPriority.NORMAL, (l, e) -> w.getEntities().size(), this);
                Bukkit.getScheduler().runTaskTimer(this, () -> { for (int a = 0; a < 2000; a++) for (int i = 0; i < 3; i++) es[i].getLocation(); }, 1, 1); }
            if (mode == 6) Bukkit.getScheduler().runTaskTimer(this, () -> { int k = (int) runs.incrementAndGet(); int x = 18000 + (k % 40) * 48, z = 48 + (k / 40) * 48;
                try { w.getChunkAt(x >> 4, z >> 4); for (int i = 0; i < 4; i++) for (int j = 0; j < 5; j++) { boolean edge = i == 0 || i == 3 || j == 0 || j == 4; org.bukkit.block.Block b = w.getBlockAt(x + i, 180 + j, z); b.setType(edge ? Material.OBSIDIAN : Material.NETHER_PORTAL, false); if (!edge) { var o = (org.bukkit.block.data.Orientable) b.getBlockData(); o.setAxis(Axis.X); b.setBlockData(o, false); } }
                    if (w.getBlockAt(x + 1, 181, z).getType() != Material.NETHER_PORTAL) order.incrementAndGet();
                } catch (Throwable t) { if (early.incrementAndGet() < 3) t.printStackTrace(); } }, 1, 1);
            if (mode == 5) { for (int i = 0; i < 3; i++) { final int k = i; Bukkit.getRegionScheduler().runAtFixedRate(this, new Location(w, xs[i] + 8, 100, 8), t -> { es[k].setRotation((float) (Math.random() * 90), 0); burn(1); }, 1, 1); }
                Bukkit.getScheduler().runTaskTimer(this, () -> { for (int i = 0; i < 3; i++) { float a = es[i].getLocation().getYaw(); burn(12); float b = es[i].getLocation().getYaw(); runs.incrementAndGet(); if (a != b) early.incrementAndGet(); } }, 1, 1); }
            Bukkit.getScheduler().runTaskTimer(this, () -> { g.incrementAndGet(); burn(2);
                if (mode == 1) for (Entity e : es) e.getLocation(); // every tick: touches all regions
                if (mode == 2 && g.get() % 20 == 0) w.getEntities().size(); // once a second: whole world
                if (mode == 3) for (int i = 0; i < 3; i++) es[i].getLocation();
            }, 1, 1);
            Bukkit.getScheduler().runTaskLater(this, () -> { started = true; long[] b = new long[5]; for (int i = 0; i < 4; i++) b[i] = n[i].get(); b[4] = g.get(); long t0 = System.nanoTime();
                Thread th = new Thread(() -> { try { Thread.sleep(20000); } catch (InterruptedException e) {} double s = (System.nanoTime() - t0) / 1e9; StringBuilder sb = new StringBuilder("SLOW mode=" + mode); for (int i = 0; i < 4; i++) sb.append(String.format(" r%d=%.1f", i, (n[i].get() - b[i]) / s)); sb.append(String.format(" global=%.1f tps", (g.get() - b[4]) / s)); if (mode >= 4) sb.append(" runs=" + runs + " early=" + early + " order=" + order); sb.append(" borrows=" + io.github.clre20.foliage.compat.ParallelTicks.BORROWS.sum() + " waits=" + io.github.clre20.foliage.compat.ParallelTicks.BRIDGE_WAITS.sum() + " waitMs=" + io.github.clre20.foliage.compat.ParallelTicks.BRIDGE_WAIT_NANOS.sum() / 1000000 + " " + io.github.clre20.foliage.compat.ParallelTicks.report(false)); getLogger().info(sb.toString()); }); th.start(); }, 100);
        }, 60);
    }
    volatile boolean started; static class V { volatile boolean on; } final V[] marks = new V[4]; final AtomicLong runs = new AtomicLong(), early = new AtomicLong(), order = new AtomicLong();
    public static class Ev extends org.bukkit.event.Event { static final org.bukkit.event.HandlerList H = new org.bukkit.event.HandlerList(); public org.bukkit.event.HandlerList getHandlers() { return H; } public static org.bukkit.event.HandlerList getHandlerList() { return H; } }
}
