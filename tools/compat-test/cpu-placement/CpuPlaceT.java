import io.github.clre20.foliage.compat.CpuPlacement;
import io.papermc.paper.threadedregions.commands.FoliageMetrics;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** Test only: turns the background limit on and off in turn and logs what the tick threads get in each block. */
public class CpuPlaceT extends JavaPlugin {
    private volatile Thread run;

    private static String read(final String file) {
        try {
            return Files.readString(Path.of(file)).strip();
        } catch (final IOException e) {
            return "";
        }
    }

    /** {time on a CPU, time waiting for one} of the region tick threads, ns. */
    private static long[] ticks() {
        final long[] out = new long[2];
        final List<String> tids = new ArrayList<>(List.of(new File("/proc/self/task").list()));
        for (final String tid : tids) {
            if (read("/proc/self/task/" + tid + "/comm").equals("Foliage Region")) {
                final String[] f = read("/proc/self/task/" + tid + "/schedstat").split(" ");
                out[0] += Long.parseLong(f[0]);
                out[1] += Long.parseLong(f[1]);
            }
        }
        return out;
    }

    /** {CPU time in microseconds, periods, periods stopped} */
    private static long[] group() {
        final long[] out = new long[3];
        for (final String line : read("/sys/fs/cgroup/cpu.stat").split("\n")) {
            final String[] f = line.split(" ");
            switch (f[0]) {
                case "usage_usec" -> out[0] = Long.parseLong(f[1]);
                case "nr_periods" -> out[1] = Long.parseLong(f[1]);
                case "nr_throttled" -> out[2] = Long.parseLong(f[1]);
                default -> { }
            }
        }
        return out;
    }

    private void block(final boolean on, final int seconds) throws InterruptedException {
        CpuPlacement.backgroundCpus = on ? -1 : 0;
        Thread.sleep(30_000L); // it decides every 5 s; TPS is an average of 15 s
        final long[] t0 = ticks();
        final long[] g0 = group();
        final long start = System.nanoTime();
        double felt = 0.0;
        double lagging = 0.0;
        int n = 0;
        while (System.nanoTime() - start < seconds * 1_000_000_000L) {
            Thread.sleep(5_000L);
            final FoliageMetrics.Snapshot now = FoliageMetrics.compute();
            felt += now.feltTps();
            lagging += now.laggingPercent();
            ++n;
        }
        final double nanos = System.nanoTime() - start;
        final long[] t1 = ticks();
        final long[] g1 = group();
        this.getLogger().info(String.format(Locale.ROOT, "limit=%s felt=%.2f lagging=%.1f%% waiting=%.1f%% cores=%.2f stopped=%.0f%% | %s", on ? "on" : "off", felt / n, lagging / n,
            (t1[1] - t0[1]) * 100.0 / (t1[1] - t0[1] + t1[0] - t0[0]), (g1[0] - g0[0]) * 1000.0 / nanos, (g1[2] - g0[2]) * 100.0 / Math.max(1, g1[1] - g0[1]), CpuPlacement.status()));
    }

    @Override
    public void onEnable() {
        this.getServer().getCommandMap().register("cpuplacet", new Command("cpuplacet") {
            @Override
            public boolean execute(final CommandSender sender, final String label, final String[] args) {
                if (!(sender instanceof ConsoleCommandSender) || args.length != 2 || CpuPlaceT.this.run != null) {
                    return true;
                }
                final int seconds = Integer.parseInt(args[0]);
                final int rounds = Integer.parseInt(args[1]);
                CpuPlaceT.this.run = new Thread(() -> {
                    try {
                        for (int i = 0; i < rounds * 2; ++i) {
                            CpuPlaceT.this.block((i + i / 2) % 2 == 0, seconds); // on off, off on, ...
                        }
                    } catch (final InterruptedException ignored) {
                    } finally {
                        CpuPlacement.backgroundCpus = -1;
                        CpuPlaceT.this.run = null;
                    }
                }, "CpuPlaceT");
                CpuPlaceT.this.run.start();
                return true;
            }
        });
    }

    @Override
    public void onDisable() {
        final Thread thread = this.run;
        if (thread != null) {
            thread.interrupt();
        }
    }
}
