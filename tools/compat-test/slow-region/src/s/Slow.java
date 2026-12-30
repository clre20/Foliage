package s;
import org.bukkit.*; import org.bukkit.entity.*; import org.bukkit.plugin.java.JavaPlugin; import java.util.concurrent.atomic.*;
public class Slow extends JavaPlugin {
    static void burn(long ms) { long e = System.nanoTime() + ms * 1_000_000L; while (System.nanoTime() < e) Thread.onSpinWait(); }
    final AtomicLong[] n = new AtomicLong[4]; final AtomicLong g = new AtomicLong(); int mode = Integer.getInteger("slow.mode", 0); int slowMs = Integer.getInteger("slow.ms", 100);
    @Override public void onEnable() { if (mode == 10) { long t = System.nanoTime(); int n = Integer.getInteger("fuzz.n", 300); for (int i = 0; i < n; i++) try { Fuzz.run(getLogger(), 1000L + i, 400, i % 3, i % 3 == 0 ? 1 + i % 2 : 1); } catch (Throwable th) { getLogger().log(java.util.logging.Level.SEVERE, "FUZZ seed=" + (1000 + i), th); } getLogger().info("FUZZ DONE used=" + Fuzz.used + " runs=" + Fuzz.done + "/" + n + " most regions=" + Fuzz.max + " s=" + (System.nanoTime() - t) / 1000000000L); getLogger().info("SLOW mode=10"); return; }
        org.bukkit.plugin.Plugin other = getServer().getPluginManager().getPlugin("Load"), load = other == null || Boolean.getBoolean("slow.own") ? this : other; // -Dslow.own=true: the region tasks take this plugin's lock
        if (mode == 16) { Call.run(this, load); return; }
        if (mode == 15) { Frame.run(this, load); return; }
        if (mode == 14) { Add.run(this, load); return; }
        if (mode == 13) { Border.run(this); return; }
        if (mode == 11) { Keep.run(this, Integer.getInteger("keep.round", 0)); return; }
        if (mode == 8) { Cone.run(this); return; }
        World w = Bukkit.getWorlds().get(0); int[] xs = {0, 6000, 12000, 18000};
        for (int i = 0; i < 4; i++) { n[i] = new AtomicLong(); w.setChunkForceLoaded(xs[i] >> 4, 0, true); }
        Bukkit.getScheduler().runTaskLater(this, () -> {
            Entity[] es = new Entity[4];
            for (int i = 0; i < 4; i++) { es[i] = w.spawn(new Location(w, xs[i] + 8, 100, 8), ArmorStand.class, a -> a.setGravity(false)); final int k = i; Location l = new Location(w, xs[i] + 8, 100, 8);
                Bukkit.getRegionScheduler().runAtFixedRate(load, l, t -> { n[k].incrementAndGet(); if (k == 3 && started) burn(slowMs); }, 1, 1); }
            if (mode == 4) for (int i = 0; i < 3; i++) { final int k = i; final boolean[] in = new boolean[1]; final long[] seq = new long[2];
                Bukkit.getRegionScheduler().runAtFixedRate(load, new Location(w, xs[i] + 8, 100, 8), t -> { V v = new V(); marks[k] = v; v.on = true; burn(1);
                    for (int a = 0; a < 3; a++) { long id = ++seq[0]; Bukkit.getScheduler().runTask(this, () -> { runs.incrementAndGet(); if (v.on) early.incrementAndGet(); if (id != seq[1] + 1) { order.incrementAndGet(); getLogger().info("ORDER region " + k + " id " + id + " after " + seq[1] + " tick " + Bukkit.getCurrentTick()); } seq[1] = id; }); burn(2); }
                    burn(5); v.on = false; }, 1, 1); }
            if (mode == 12) { AtomicInteger good = new AtomicInteger(); Entity[] v = new Entity[3]; for (int i = 0; i < 3; i++) v[i] = w.spawnEntity(new Location(w, xs[i] + 8, 101, 8), EntityType.ZOMBIE);
                java.util.List<Entity> list = java.util.Arrays.asList(v); org.bukkit.block.Block bl = w.getBlockAt(xs[1] + 3, 100, 3);
                Bukkit.getScheduler().runTaskLater(this, () -> { try { list.forEach(Entity::eject); if (list.stream().map(Entity::getLocation).count() == 3) good.incrementAndGet(); if (list.stream().mapToInt(Entity::getTicksLived).sum() > 0) good.incrementAndGet(); java.util.function.Consumer<Material> set = bl::setType; set.accept(Material.STONE); java.util.function.Supplier<Material> type = bl::getType; if (type.get() == Material.STONE) good.incrementAndGet(); java.util.function.BiConsumer<Entity, String> name = Entity::setCustomName; name.accept(v[2], "x"); java.util.function.Function<Entity, String> get = Entity::getCustomName; if ("x".equals(get.apply(v[2]))) good.incrementAndGet(); } catch (Throwable t) { t.printStackTrace(); } }, 20);
                for (Entity e : v) Bukkit.getScheduler().runTaskLater(this, e::remove, 40);
                Bukkit.getScheduler().runTaskLater(this, () -> { for (Entity e : v) if (e.isDead()) good.incrementAndGet(); getLogger().info("REF ok=" + good + " of 7"); }, 60); Bukkit.getScheduler().runTaskLater(this, () -> { int ok = 0; String err = ""; Location far = new Location(w, xs[1] + 8, 100, 8); w.getBlockAt(far); Runnable[] calls = { () -> far.getChunk().getX(), () -> w.getChunkAt(w.getBlockAt(far)).getX(), () -> far.getBlock().getChunk().getX(), () -> { if (far.getNearbyEntities(5, 5, 5).isEmpty()) throw new IllegalStateException("no entity"); }, () -> { if (w.getNearbyEntities(org.bukkit.util.BoundingBox.of(far, 5, 5, 5)).isEmpty()) throw new IllegalStateException("no entity in box"); }, () -> far.toHighestLocation(), () -> far.isGenerated(), () -> es[0].getNearbyEntities(7000, 50, 50).size(),
                    // a bound reference to a method that a parent interface declares (player::closeInventory)
                    () -> { org.bukkit.entity.Zombie z = w.spawn(far, org.bukkit.entity.Zombie.class); Runnable r = z::remove; r.run(); if (z.isValid()) throw new IllegalStateException("bound reference"); },
                    () -> { org.bukkit.entity.Zombie z = w.spawn(far, org.bukkit.entity.Zombie.class); java.util.function.Supplier<Location> r = z::getLocation; java.util.function.Consumer<String> c = z::setCustomName; c.accept("x"); if (r.get().getBlockX() != far.getBlockX() || !"x".equals(z.getCustomName())) throw new IllegalStateException("bound reference 2"); z.remove(); } };
                    // async tasks may read blocks of chunks that are not loaded; the server loads them meanwhile
                    Bukkit.getScheduler().runTaskAsynchronously(this, () -> { long t0 = System.nanoTime(); try { getLogger().info("ASYNC ok " + w.getBlockAt(90000, w.getMinHeight(), 90000).getType() + " " + (System.nanoTime() - t0) / 1000000 + " ms"); } catch (Throwable t) { getLogger().info("ASYNC failed " + t); } });
                    for (Runnable r : calls) try { r.run(); ok++; } catch (Throwable t) { err += " " + t; } getLogger().info("API ok=" + ok + " of " + calls.length + err); }, 80); }
            if (mode == 9) { for (int i = 0; i < 3; i++) for (int k = 0; k < Integer.getInteger("slow.mobs", 500); k++) w.spawnEntity(new Location(w, xs[i] + 2 + k % 12, -60, 2 + k / 12 % 12), k % 2 == 0 ? EntityType.VILLAGER : EntityType.COW);
                Bukkit.getScheduler().runTaskTimer(this, () -> { if (!started) return; long t0 = System.nanoTime(); for (int a = 0; a < 5; a++) for (int i = 0; i < 3; i++) es[i].getLocation(); long d = System.nanoTime() - t0; runs.incrementAndGet(); early.addAndGet(d / 1000); if (d / 1000 > order.get()) order.set(d / 1000); }, 1, 1); }
            if (mode == 7) { for (int i = 0; i < 3; i++) { final int k = i; Bukkit.getRegionScheduler().runAtFixedRate(load, new Location(w, xs[i] + 8, 100, 8), t -> { runs.incrementAndGet(); Bukkit.getPluginManager().callEvent(new Ev()); burn(3); }, 1, 1); }
                Bukkit.getPluginManager().registerEvent(Ev.class, new org.bukkit.event.Listener() { }, org.bukkit.event.EventPriority.NORMAL, (l, e) -> w.getEntities().size(), this);
                Bukkit.getScheduler().runTaskTimer(this, () -> { for (int a = 0; a < 2000; a++) for (int i = 0; i < 3; i++) es[i].getLocation(); }, 1, 1); }
            if (mode == 6) Bukkit.getScheduler().runTaskTimer(this, () -> { int k = (int) runs.incrementAndGet(); int x = 18000 + (k % 40) * 48, z = 48 + (k / 40) * 48;
                try { w.getChunkAt(x >> 4, z >> 4); for (int i = 0; i < 4; i++) for (int j = 0; j < 5; j++) { boolean edge = i == 0 || i == 3 || j == 0 || j == 4; org.bukkit.block.Block b = w.getBlockAt(x + i, 180 + j, z); b.setType(edge ? Material.OBSIDIAN : Material.NETHER_PORTAL, false); if (!edge) { var o = (org.bukkit.block.data.Orientable) b.getBlockData(); o.setAxis(Axis.X); b.setBlockData(o, false); } }
                    if (w.getBlockAt(x + 1, 181, z).getType() != Material.NETHER_PORTAL) order.incrementAndGet();
                } catch (Throwable t) { if (early.incrementAndGet() < 3) t.printStackTrace(); } }, 1, 1);
            if (mode == 5) { for (int i = 0; i < 3; i++) { final int k = i; Bukkit.getRegionScheduler().runAtFixedRate(load, new Location(w, xs[i] + 8, 100, 8), t -> { es[k].setRotation((float) (Math.random() * 90), 0); burn(1); }, 1, 1); }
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
