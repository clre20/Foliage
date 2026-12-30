import io.github.clre20.foliage.compat.ParallelSearch;
import io.papermc.paper.threadedregions.commands.FoliageMetrics;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Bed;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Villager;
import org.bukkit.plugin.java.JavaPlugin;

/** Test only: a village hall in a world of its own, and its region's tick time with and without parallel path searches. */
public class HallT extends JavaPlugin {
    private static final String WORLD = "foliage_hall_test";
    /** Hilly: from many places the bed or the workstation cannot be reached, and those searches are the long ones. */
    private static final long SEED = 20261224L;
    private static final int CX = 200;
    private static final int CZ = 200;
    private volatile Thread run;

    private World world() {
        return Bukkit.getWorld(WORLD);
    }

    private void make(final int villagers) {
        final World w = Bukkit.createWorld(new WorldCreator(WORLD).generateStructures(false).seed(SEED));
        w.setAutoSave(false); // or the villagers of this run are there again the next time
        w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        w.setTime(3000L);
        ((CraftWorld) w).getHandle().spigotConfig.villagerActivationRange = 0; // nobody is there
        final int half = (int) Math.ceil(40.0 * Math.sqrt(villagers / 150.0));
        for (int x = CX - half - 16 >> 4; x <= CX + half + 16 >> 4; x++) {
            for (int z = CZ - half - 16 >> 4; z <= CZ + half + 16 >> 4; z++) {
                w.setChunkForceLoaded(x, z, true);
            }
        }
        final Random random = new Random(42L);
        final Material[] stations = {Material.COMPOSTER, Material.LECTERN, Material.BARREL, Material.SMITHING_TABLE, Material.LOOM};
        Bukkit.getRegionScheduler().runDelayed(this, new Location(w, CX, 0, CZ), task -> {
            final int side = (int) Math.ceil(Math.sqrt(villagers));
            for (int i = 0; i < villagers; i++) {
                final int x = CX - half + 2 + i % side * (2 * half - 4) / side;
                final int z = CZ - half + 2 + i / side * (2 * half - 4) / side;
                final Block b = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).getRelative(0, 1, 0);
                b.setType(stations[i % stations.length]);
                final Block foot = b.getRelative(2, 0, 0);
                final Bed bed = (Bed) Material.RED_BED.createBlockData();
                bed.setFacing(BlockFace.SOUTH);
                bed.setPart(Bed.Part.FOOT);
                foot.setBlockData(bed, false);
                bed.setPart(Bed.Part.HEAD);
                foot.getRelative(0, 0, 1).setBlockData(bed, false);
                final int vx = CX - half + 1 + random.nextInt(2 * half - 2);
                final int vz = CZ - half + 1 + random.nextInt(2 * half - 2);
                final Villager v = w.spawn(w.getHighestBlockAt(vx, vz, HeightMap.MOTION_BLOCKING_NO_LEAVES).getLocation().add(0.5, 1, 0.5), Villager.class);
                v.setRemoveWhenFarAway(false);
            }
            this.getLogger().info("made " + villagers);
        }, 200L);
    }

    private static long helpers() {
        final ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        long sum = 0L;
        for (final long id : bean.getAllThreadIds()) {
            final ThreadInfo info = bean.getThreadInfo(id);
            if (info != null && info.getThreadName().startsWith("Foliage Helper")) {
                sum += Math.max(0L, bean.getThreadCpuTime(id));
            }
        }
        return sum;
    }

    private static long stopped() throws java.io.IOException {
        for (final String line : Files.exists(Path.of("/sys/fs/cgroup/cpu.stat")) ? Files.readAllLines(Path.of("/sys/fs/cgroup/cpu.stat")) : java.util.List.<String>of()) {
            if (line.startsWith("nr_throttled ")) {
                return Long.parseLong(line.substring(13));
            }
        }
        return 0L;
    }

    private void block(final boolean on, final int seconds) throws Exception {
        ParallelSearch.active = on;
        Thread.sleep(20_000L); // the averages are of 15 s
        final long h0 = helpers();
        final long s0 = stopped();
        final long t0 = System.nanoTime();
        final long n0 = ParallelSearch.HANDED.sum();
        double mspt = 0.0;
        double tps = 0.0;
        double felt = 0.0;
        double lagging = 0.0;
        int n = 0;
        while (System.nanoTime() - t0 < seconds * 1_000_000_000L) {
            Thread.sleep(5_000L);
            final FoliageMetrics.Snapshot now = FoliageMetrics.compute();
            double worst = 0.0;
            double worstTps = 20.0;
            for (final FoliageMetrics.RegionEntry region : now.regions()) {
                if (region.report() != null && region.region().regioniser.world.getWorld().getName().equals(WORLD)) {
                    worst = Math.max(worst, region.report().timePerTickData().segmentAll().average() / 1.0e6);
                    worstTps = Math.min(worstTps, region.tps());
                }
            }
            mspt += worst;
            tps += worstTps;
            felt += now.feltTps();
            lagging += now.laggingPercent();
            ++n;
        }
        final double secs = (System.nanoTime() - t0) / 1.0e9;
        final String line = String.format(Locale.ROOT, "H %s mspt=%.2f tps=%.2f felt=%.2f lag=%.1f helpers=%.3f handed=%.0f stopped=%.1f", on ? "on" : "off", mspt / n, tps / n, felt / n, lagging / n,
            (helpers() - h0) / 1.0e9 / secs, (ParallelSearch.HANDED.sum() - n0) / secs, (stopped() - s0) * 10.0 / secs);
        this.getLogger().info(line);
        this.getDataFolder().mkdirs();
        Files.writeString(this.getDataFolder().toPath().resolve("out.txt"), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    /** Makes the hall's region lag for a while, then shows whether it recovers by itself. */
    private void lag(final int seconds, final int millis) {
        final World w = this.world();
        final long end = System.nanoTime() + seconds * 1_000_000_000L;
        Bukkit.getRegionScheduler().runAtFixedRate(this, w, CX >> 4, CZ >> 4, task -> {
            if (System.nanoTime() > end) {
                task.cancel();
                return;
            }
            java.util.concurrent.locks.LockSupport.parkNanos(millis * 1_000_000L);
        }, 1L, 1L);
        this.run = new Thread(() -> {
            try {
                for (int t = 5; t <= seconds + 90; t += 5) {
                    Thread.sleep(5_000L);
                    double tps = 20.0;
                    double mspt = 0.0;
                    for (final FoliageMetrics.RegionEntry region : FoliageMetrics.compute().regions()) {
                        if (region.report() != null && region.region().regioniser.world.getWorld().getName().equals(WORLD)) {
                            tps = Math.min(tps, region.tps());
                            mspt = Math.max(mspt, region.report().timePerTickData().segmentAll().average() / 1.0e6);
                        }
                    }
                    this.getLogger().info(String.format(Locale.ROOT, "L %3ds %s tps=%.2f mspt=%.1f", t, t <= seconds ? "lagging" : "after", tps, mspt));
                }
                this.getLogger().info("H done");
            } catch (final InterruptedException ignored) {
            }
        }, "HallT");
        this.run.start();
    }

    @Override
    public void onEnable() {
        this.getServer().getCommandMap().register("hallt", new Command("hallt") {
            @Override
            public boolean execute(final CommandSender sender, final String label, final String[] args) {
                if (!(sender instanceof ConsoleCommandSender) || args.length == 0) {
                    return true;
                }
                switch (args[0]) {
                    case "make" -> HallT.this.make(Integer.parseInt(args[1]));
                    case "lag" -> HallT.this.lag(Integer.parseInt(args[1]), Integer.parseInt(args[2]));
                    case "clean" -> {
                        final World w = HallT.this.world();
                        if (w != null) {
                            HallT.this.getLogger().info("unloaded " + Bukkit.unloadWorld(w, false) + " " + w.getWorldFolder());
                        }
                    }
                    case "run" -> {
                        final int seconds = Integer.parseInt(args[1]);
                        final int rounds = Integer.parseInt(args[2]);
                        HallT.this.run = new Thread(() -> {
                            try {
                                for (int i = 0; i < rounds * 2; ++i) {
                                    HallT.this.block((i + i / 2) % 2 == 0, seconds);
                                }
                                HallT.this.getLogger().info("H done");
                            } catch (final InterruptedException ignored) {
                            } catch (final Exception e) {
                                e.printStackTrace();
                            } finally {
                                ParallelSearch.active = true;
                            }
                        }, "HallT");
                        HallT.this.run.start();
                    }
                    default -> {
                    }
                }
                return true;
            }
        });
    }

    @Override
    public void onDisable() {
        if (this.run != null) {
            this.run.interrupt();
        }
    }
}
