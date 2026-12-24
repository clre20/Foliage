package io.github.clre20.foliage.launcher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The machine and container the server runs on, from /proc and /sys (no disk access). On other systems only what Java
 * knows. Used by the launcher and by /foliage host.
 */
public final class HostInfo {

    private static final Path CPUS = Path.of("/sys/devices/system/cpu");

    private HostInfo() {
    }

    private static String read(final String path) {
        return read(Path.of(path));
    }

    private static String read(final Path path) {
        try {
            return Files.readString(path, StandardCharsets.ISO_8859_1).strip();
        } catch (final IOException | RuntimeException e) {
            return null;
        }
    }

    private static boolean linux() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
    }

    // ---------------------------------------------------------------- limits

    /** {@code quota}: CPU quota of the container in cores, {@code cpuset} and {@code online}: number of CPUs; -1 = no limit or unknown. */
    public record Cpu(int cores, double quota, int cpuset, int online) {

        @Override
        public String toString() {
            return this.cores + " 核（容器額度 " + (this.quota > 0 ? String.format(Locale.ROOT, "%.2f 核", this.quota) : "無限制")
                + "｜可用 CPU " + (this.cpuset > 0 ? this.cpuset + " 顆" : "-") + "｜母機 " + (this.online > 0 ? this.online + " 顆" : "-") + "）";
        }
    }

    /** Cores the server may use: the smallest of the cgroup quota (rounded up), the cpuset and the CPUs of the machine. */
    public static Cpu cpu() {
        final int java = Math.max(1, Runtime.getRuntime().availableProcessors());
        if (!linux()) {
            return new Cpu(java, -1, -1, -1);
        }
        final String group = group();
        double quota = -1;
        for (String dir = group; ; dir = dir.substring(0, Math.max(0, dir.lastIndexOf('/')))) { // every level may have its own limit
            final String max = read("/sys/fs/cgroup" + dir + "/cpu.max");
            if (max != null) {
                final String[] f = max.split("\\s+");
                quota = smaller(quota, f.length == 2 ? ratio(f[0], f[1]) : -1);
            }
            if (dir.isEmpty()) {
                break;
            }
        }
        for (final String dir : new String[] {"/sys/fs/cgroup/cpu,cpuacct", "/sys/fs/cgroup/cpu"}) { // cgroup v1
            quota = smaller(quota, ratio(read(dir + "/cpu.cfs_quota_us"), read(dir + "/cpu.cfs_period_us")));
        }
        int cpuset = -1;
        for (final String file : new String[] {group + "/cpuset.cpus.effective", "/cpuset.cpus.effective", "/cpuset/cpuset.effective_cpus", "/cpuset/cpuset.cpus"}) {
            if (cpuset < 0) {
                cpuset = count(read("/sys/fs/cgroup" + file));
            }
        }
        final int online = count(read("/sys/devices/system/cpu/online"));
        int cores = Integer.MAX_VALUE;
        if (quota > 0) {
            cores = (int) Math.ceil(quota - 1e-9);
        }
        if (cpuset > 0) {
            cores = Math.min(cores, cpuset);
        }
        if (online > 0) {
            cores = Math.min(cores, online);
        }
        return new Cpu(cores == Integer.MAX_VALUE ? java : Math.max(1, cores), quota, cpuset, online);
    }

    /** The cgroup v2 path of this process, "" for the root (the usual case inside a container). */
    private static String group() {
        final String own = read("/proc/self/cgroup");
        if (own != null) {
            for (final String line : own.split("\n")) {
                if (line.startsWith("0::/") && !line.contains("..")) {
                    final String path = line.substring(3).strip();
                    return path.equals("/") ? "" : path;
                }
            }
        }
        return "";
    }

    private static double smaller(final double a, final double b) {
        return a <= 0 ? b : b <= 0 ? a : Math.min(a, b);
    }

    private static double ratio(final String quota, final String period) {
        try {
            final double value = Double.parseDouble(quota) / Double.parseDouble(period);
            return value > 0 && !Double.isInfinite(value) ? value : -1;
        } catch (final NumberFormatException | NullPointerException e) {
            return -1; // "max" or not there
        }
    }

    /** "0-3,8" is 5; -1 if it is not such a list. */
    static int count(final String cpus) {
        if (cpus == null || cpus.isEmpty()) {
            return -1;
        }
        int n = 0;
        try {
            for (final String part : cpus.split(",")) {
                final String[] range = part.strip().split("-");
                n += Integer.parseInt(range[range.length - 1]) - Integer.parseInt(range[0]) + 1;
            }
        } catch (final NumberFormatException e) {
            return -1;
        }
        return n > 0 ? n : -1;
    }

    /** Memory limit of the container in bytes, 0 without one. */
    public static long memoryLimit() {
        long limit = 0;
        for (final String file : new String[] {group() + "/memory.max", "/memory.max", "/memory/memory.limit_in_bytes"}) {
            try {
                final long value = Long.parseLong(String.valueOf(read("/sys/fs/cgroup" + file)));
                if (value > 0 && value < 1L << 50) {
                    limit = limit == 0 ? value : Math.min(limit, value);
                }
            } catch (final NumberFormatException ignored) { // "max" or not there
            }
        }
        return limit;
    }

    public static String environment() {
        if (!linux()) {
            return System.getProperty("os.name") + "（直接執行）";
        }
        final String panel = System.getenv("P_SERVER_UUID") != null ? "翼龍面板 " : "";
        final String init = read("/proc/1/cgroup");
        if (Files.exists(Path.of("/.dockerenv"))) {
            return panel + "Docker 容器";
        }
        if (Files.exists(Path.of("/run/.containerenv"))) {
            return panel + "Podman 容器";
        }
        if (!panel.isEmpty() || init != null && (init.contains("docker") || init.contains("containerd") || init.contains("kubepods") || init.contains("lxc"))) {
            return panel + "容器";
        }
        return "Linux（直接執行）";
    }

    // ---------------------------------------------------------------- machine

    public static String cpuModel() {
        final String info = read("/proc/cpuinfo");
        if (info != null) {
            for (final String line : info.split("\n")) {
                if (line.startsWith("model name")) {
                    return line.substring(line.indexOf(':') + 1).strip();
                }
            }
        }
        return System.getProperty("os.arch");
    }

    /** Memory of the whole machine as {available, total} in bytes, or null. */
    public static long[] machineMemory() {
        final String info = read("/proc/meminfo");
        if (info == null) {
            return null;
        }
        final long[] out = new long[2];
        for (final String line : info.split("\n")) {
            final String[] f = line.split("\\s+");
            if (line.startsWith("MemAvailable:")) {
                out[0] = Long.parseLong(f[1]) << 10;
            } else if (line.startsWith("MemTotal:")) {
                out[1] = Long.parseLong(f[1]) << 10;
            }
        }
        return out[1] == 0 ? null : out;
    }

    /** One line per CPU: clock, L3 cache, SMT siblings, socket and core. For choosing CPUs to pin to. */
    static String topology() {
        final StringBuilder sb = new StringBuilder();
        final String performance = read("/sys/devices/cpu_core/cpus");
        final String efficiency = read("/sys/devices/cpu_atom/cpus");
        if (performance != null && efficiency != null) {
            sb.append("  * 大小核        : 大核(P) ").append(performance).append(" | 小核(E) ").append(efficiency).append('\n');
        }
        sb.append("  * 每顆 CPU      : 編號 | 最高 MHz | L3 快取 | 同實體核心 | 封裝/核心\n");
        for (int i = 0; i < 1024 && Files.isDirectory(CPUS.resolve("cpu" + i)); i++) {
            final Path cpu = CPUS.resolve("cpu" + i);
            final String khz = read(cpu.resolve("cpufreq/cpuinfo_max_freq"));
            sb.append("      cpu").append(i).append(" | ").append(khz == null || khz.length() < 4 ? "-" : khz.substring(0, khz.length() - 3))
                .append(" | ").append(or(read(cpu.resolve("cache/index3/size"))))
                .append(" | ").append(or(read(cpu.resolve("topology/thread_siblings_list"))))
                .append(" | ").append(or(read(cpu.resolve("topology/physical_package_id")))).append('/').append(or(read(cpu.resolve("topology/core_id")))).append('\n');
        }
        return sb.toString();
    }

    private static String or(final String value) {
        return value == null ? "-" : value;
    }

    // ---------------------------------------------------------------- process

    /** {threads, resident memory in bytes} of a process, or null where /proc is missing. */
    public static long[] process(final long pid) {
        final String status = read("/proc/" + pid + "/status");
        if (status == null) {
            return null;
        }
        final long[] out = new long[2];
        for (final String line : status.split("\n")) {
            if (line.startsWith("Threads:")) {
                out[0] = Long.parseLong(line.split("\\s+")[1]);
            } else if (line.startsWith("VmRSS:")) {
                out[1] = Long.parseLong(line.split("\\s+")[1]) << 10;
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- load

    /** Busy share and interrupts of every CPU of the machine between two calls. Not thread-safe. */
    public static final class Load {
        private long[][] last;
        private long[] lastInterrupts;
        private long lastNanos;
        /** Percent per CPU and interrupts per second per CPU since the call before; null before the second call or where /proc is missing. */
        public int[] busy;
        public long[] interrupts;

        public boolean sample() {
            final long[][] now = stat();
            final long[] irq = now == null ? null : interrupts(now.length);
            final long nanos = System.nanoTime();
            this.busy = null;
            this.interrupts = null;
            if (now != null && this.last != null && this.last.length == now.length) {
                this.busy = new int[now.length];
                for (int i = 0; i < now.length; i++) {
                    final long total = now[i][1] - this.last[i][1];
                    this.busy[i] = total <= 0 ? 0 : (int) Math.max(0, Math.round((now[i][0] - this.last[i][0]) * 100.0 / total));
                }
                if (irq != null && this.lastInterrupts != null) {
                    this.interrupts = new long[irq.length];
                    for (int i = 0; i < irq.length; i++) {
                        this.interrupts[i] = Math.round((irq[i] - this.lastInterrupts[i]) / Math.max(1e-3, (nanos - this.lastNanos) / 1e9));
                    }
                }
            }
            this.last = now;
            this.lastInterrupts = irq;
            this.lastNanos = nanos;
            return this.busy != null;
        }

        public double averageBusy() {
            return this.busy == null ? 0 : java.util.Arrays.stream(this.busy).average().orElse(0);
        }

        /** {busy, total} jiffies per CPU. */
        private static long[][] stat() {
            final String stat = read("/proc/stat");
            if (stat == null) {
                return null;
            }
            final List<long[]> rows = new ArrayList<>();
            for (final String line : stat.split("\n")) {
                if (!line.startsWith("cpu") || line.startsWith("cpu ")) {
                    continue;
                }
                final String[] f = line.split("\\s+");
                long total = 0;
                for (int i = 1; i < Math.min(f.length, 9); i++) { // guest time is part of user time already
                    total += Long.parseLong(f[i]);
                }
                rows.add(new long[] {total - Long.parseLong(f[4]) - (f.length > 5 ? Long.parseLong(f[5]) : 0), total}); // without idle and iowait
            }
            return rows.isEmpty() ? null : rows.toArray(new long[0][]);
        }

        private static long[] interrupts(final int cpus) {
            final String table = read("/proc/interrupts");
            if (table == null) {
                return null;
            }
            final String[] lines = table.split("\n");
            if (lines[0].strip().split("\\s+").length != cpus) {
                return null;
            }
            final long[] sum = new long[cpus];
            for (int l = 1; l < lines.length; l++) {
                final String[] f = lines[l].strip().split("\\s+");
                for (int i = 0; i < cpus && i + 1 < f.length && f[i + 1].matches("\\d{1,18}"); i++) {
                    sum[i] += Long.parseLong(f[i + 1]);
                }
            }
            return sum;
        }
    }
}
