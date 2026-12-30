package io.github.clre20.foliage.launcher;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Entry point of the Foliage jar. Off by default: goes straight on to Paperclip. With {@code enabled: true} in
 * config/foliage-launcher.yml this JVM only starts the server in a second one with the configured flags, passes its
 * console through and records the state of the machine.
 */
public final class Main {

    /** Set in the server's JVM: it must not start another one. */
    private static final String STARTED = "foliage.launcher.started";
    private static final String JAR_NAME = "[A-Za-z0-9_][A-Za-z0-9._+-]*\\.jar";

    private Main() {
    }

    public static void main(final String[] args) throws Throwable {
        if (System.getProperty(STARTED) == null && !Boolean.getBoolean("paperclip.patchonly") && !isQuery(args)) {
            final Settings settings = Settings.read();
            Settings.complete(settings);
            if (settings != null && settings.flag("enabled", false)) {
                System.exit(launch(settings, args));
            }
        }
        try {
            Class.forName("io.papermc.paperclip.Main").getMethod("main", String[].class).invoke(null, (Object) args);
        } catch (final java.lang.reflect.InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /** In UTF-8 outside of Windows: containers often have no locale, and Java would print question marks. */
    static void say(final String text) {
        final String line = "[Foliage] " + text;
        if (File.separatorChar == '\\') {
            System.out.println(line);
            return;
        }
        final byte[] bytes = (line + "\n").getBytes(StandardCharsets.UTF_8);
        System.out.write(bytes, 0, bytes.length);
        System.out.flush();
    }

    private static boolean isQuery(final String[] args) {
        for (final String arg : args) {
            if (arg.equals("--help") || arg.equals("--version") || arg.equals("-v") || arg.equals("-?")) {
                return true;
            }
        }
        return false;
    }

    private static int launch(final Settings settings, final String[] args) throws Exception {
        if (settings.flag("join-uploaded-jar", false)) {
            joinUploadedJar();
        }
        final HostInfo.Cpu cpu = HostInfo.cpu();
        final List<String> command = command(settings, args, cpu);
        final HostLog log = new HostLog((int) settings.number("keep-logs", 1, 10_000, 30));
        say("內建啟動器：" + HostInfo.environment() + "，伺服器使用 " + command.stream().filter(a -> a.startsWith("-XX:ActiveProcessorCount="))
            .reduce((a, b) -> b).map(a -> a.substring(a.indexOf('=') + 1)).orElse("?") + " 核");
        say("啟動指令：" + shown(command));
        say("母機狀態紀錄：" + HostLog.FILE + "｜設定：" + Settings.FILE);
        for (final String own : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
            if (own.startsWith("-Xms") || own.equals("-XX:+AlwaysPreTouch")) {
                say("面板指令的 " + own + " 會讓啟動器自己多佔記憶體，請改成 java -Xmx32m -jar 核心檔名.jar，伺服器的參數寫在 " + Settings.FILE);
                break;
            }
        }

        final long begin = System.nanoTime();
        final Process server;
        try {
            server = new ProcessBuilder(command).inheritIO().start();
        } catch (final IOException e) {
            say("無法開啟伺服器：" + e.getMessage() + "。請檢查 " + Settings.FILE + " 的 java-path");
            return 1;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> stop(server), "Foliage launcher shutdown"));
        log.write(startReport(command, server.pid(), cpu));
        final Thread monitor = new Thread(() -> monitor(server, log), "Foliage host monitor");
        monitor.setDaemon(true);
        monitor.start();

        final int code = server.waitFor();
        final Duration ran = Duration.ofNanos(System.nanoTime() - begin);
        log.line(String.format(Locale.ROOT, "伺服器結束：執行 %d 小時 %02d 分 %02d 秒，結束碼 %d%s", ran.toHours(), ran.toMinutesPart(), ran.toSecondsPart(), code, meaning(code)));
        if (code != 0) {
            say("伺服器異常結束，結束碼 " + code + meaning(code));
            if (ran.toSeconds() < 5) {
                say("開服幾秒內就結束：請檢查 " + Settings.FILE + " 的 jvm-args，或把 enabled 改成 false 用面板的指令開服");
            }
        }
        return code;
    }

    private static String meaning(final int code) {
        return switch (code) {
            case 0 -> "（正常關閉）";
            case 137 -> "（被強制結束，多半是超過記憶體上限或按了強制關閉）";
            case 143 -> "（收到關閉訊號）";
            default -> "（異常）";
        };
    }

    /** The launcher was told to end (Ctrl+C, docker stop): the server saves and stops first. */
    private static void stop(final Process server) {
        if (!server.isAlive()) {
            return;
        }
        server.destroy();
        try {
            server.waitFor(10, TimeUnit.MINUTES); // whoever stops the container kills both when it takes too long
        } catch (final InterruptedException ignored) {
        }
    }

    // ---------------------------------------------------------------- command

    static List<String> command(final Settings settings, final String[] args, final HostInfo.Cpu cpu) throws Exception {
        final int cores = (int) settings.number("processors", 1, 1024, cpu.cores());
        final List<String> command = new ArrayList<>();
        final String java = settings.text("java-path");
        command.add(java.isEmpty() ? Path.of(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java").toString() : java);
        for (final String own : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
            if (own.startsWith("-D") && !own.startsWith("-Djava.class.path")) {
                command.add(own);
            }
        }
        command.add("-XX:MaxRAMPercentage=" + String.format(Locale.ROOT, "%.1f", ramPercentage(settings)));
        command.add("-XX:ActiveProcessorCount=" + cores);
        if (settings.flag("optimized-flags", true)) {
            final int half = Math.max(1, cores / 2);
            command.addAll(List.of(
                "-Xms128M",
                "-XX:+UseCompactObjectHeaders",
                "-XX:+AlwaysPreTouch",
                "-XX:+DisableExplicitGC",
                "-XX:+PerfDisableSharedMem",
                "-XX:+UnlockExperimentalVMOptions",
                "-XX:+UseG1GC",
                "-XX:G1HeapRegionSize=8M",
                "-XX:G1NewSizePercent=30",
                "-XX:G1MaxNewSizePercent=40",
                "-XX:G1MixedGCCountTarget=4",
                "-XX:G1MixedGCLiveThresholdPercent=90",
                "-XX:G1RSetUpdatingPauseTimePercent=5",
                "-XX:G1ReservePercent=20",
                "-XX:InitiatingHeapOccupancyPercent=15",
                "-XX:MaxTenuringThreshold=1",
                "-XX:SurvivorRatio=32",
                "-XX:ParallelGCThreads=" + cores,
                "-XX:ConcGCThreads=" + half,
                "-Djava.util.concurrent.ForkJoinPool.common.parallelism=" + half
            ));
        }
        if (System.getenv("P_SERVER_UUID") != null) { // the console of the panel is not a terminal
            command.add("-Dterminal.jline=false");
            command.add("-Dterminal.ansi=true");
        }
        if (File.separatorChar != '\\') { // see say()
            command.add("-Dstdout.encoding=UTF-8");
            command.add("-Dstderr.encoding=UTF-8");
        }
        command.addAll(settings.list("jvm-args"));
        command.add("-D" + STARTED + "=true");
        command.add("-jar");
        command.add(serverJar(settings));
        command.addAll(List.of(args));
        for (final String arg : settings.list("server-args")) {
            if (!command.contains(arg)) {
                command.add(arg);
            }
        }
        return command;
    }

    private static double ramPercentage(final Settings settings) {
        final double total = HostInfo.memoryLimit();
        final double keep = Math.max(3.0 * (1L << 30), total * 0.25);
        return settings.number("max-ram-percentage", 10, 90, total > 0 ? Math.max(50.0, 100.0 * (total - keep) / total) : 75.0);
    }

    /** server-jar, as a file name in the server folder; otherwise the jar this launcher is in. */
    private static String serverJar(final Settings settings) throws Exception {
        final String jar = settings.text("server-jar");
        if (!jar.isEmpty()) {
            if (jar.matches(JAR_NAME) && Files.isRegularFile(Path.of(jar))) {
                return jar;
            }
            say("找不到 server-jar 指定的 " + jar + "（只接受根目錄的 .jar 檔名），改用面板指定的核心");
        }
        return Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
    }

    /** Joins scratch/up/part.* to the jar named in join.txt ("name.jar SHA-256"); a wrong checksum is not used. */
    private static void joinUploadedJar() {
        final Path dir = Path.of("scratch", "up");
        final Path order = dir.resolve("join.txt");
        if (!Files.isRegularFile(order)) {
            return;
        }
        try {
            final String[] f = Files.readString(order).strip().split("\\s+");
            Files.delete(order);
            if (f.length != 2 || !f[0].matches(JAR_NAME) || !f[1].matches("[0-9a-f]{64}")) {
                say("join.txt 格式不正確，略過");
                return;
            }
            final List<Path> parts = new ArrayList<>();
            try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "part.*")) {
                files.forEach(parts::add);
            }
            parts.sort(null);
            final Path joined = dir.resolve("joined.tmp");
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (OutputStream out = new DigestOutputStream(Files.newOutputStream(joined), digest)) {
                for (final Path part : parts) {
                    Files.copy(part, out);
                }
            }
            if (!HexFormat.of().formatHex(digest.digest()).equals(f[1])) {
                Files.delete(joined);
                say("分塊合併後雜湊不符，未使用");
                return;
            }
            Files.move(joined, Path.of(f[0]), StandardCopyOption.REPLACE_EXISTING);
            for (final Path part : parts) {
                Files.delete(part);
            }
            say("已合併 " + parts.size() + " 個分塊為 " + f[0]);
        } catch (final Exception e) {
            say("合併分塊失敗：" + e);
        }
    }

    // ---------------------------------------------------------------- monitor

    private static String startReport(final List<String> command, final long pid, final HostInfo.Cpu cpu) {
        final long limit = HostInfo.memoryLimit();
        return "================================================================================\n"
            + "[" + HostLog.now() + "] 伺服器啟動（PID " + pid + "）\n"
            + "  * Java          : " + System.getProperty("java.version") + "（" + System.getProperty("java.vendor") + "）\n"
            + "  * 環境          : " + HostInfo.environment() + "\n"
            + "  * CPU 型號      : " + HostInfo.cpuModel() + "\n"
            + "  * CPU           : " + cpu + "\n"
            + "  * 記憶體上限    : " + (limit > 0 ? gigabytes(limit) : "無限制") + "\n"
            + HostInfo.topology()
            + "  * 面板參數      : " + shown(ManagementFactory.getRuntimeMXBean().getInputArguments()) + "\n"
            + "  * 實際啟動指令  : " + shown(command) + "\n"
            + "================================================================================\n";
    }

    /** For the console and the log, which people pass on: without the values of passwords and tokens. */
    static String shown(final List<String> command) {
        final List<String> out = new ArrayList<>();
        for (final String arg : command) {
            out.add(arg.replaceFirst("(?i)^(-+[^=]*(?:pass|token|secret|key|credential)[^=]*=).+", "$1***"));
        }
        return String.join(" ", out);
    }

    private static String gigabytes(final long bytes) {
        return String.format(Locale.ROOT, "%.2f GB", bytes / (double) (1L << 30));
    }

    private static void monitor(final Process server, final HostLog log) {
        final HostInfo.Load load = new HostInfo.Load();
        final long limit = HostInfo.memoryLimit();
        boolean paused = false;
        while (server.isAlive()) {
            long seconds = 60;
            try {
                final Settings read = Settings.read();
                final Settings settings = read == null ? Settings.parse("") : read;
                seconds = (long) settings.number("monitor-interval-seconds", 10, 86_400, 60);
                log.keep((int) settings.number("keep-logs", 1, 10_000, 30));
                if (settings.flag("monitor", true)) {
                    paused = false;
                    final long[] process = HostInfo.process(server.pid());
                    final long[] machine = HostInfo.machineMemory();
                    if (process != null) {
                        log.line("伺服器：執行緒 " + process[0] + " 條 | 實體記憶體 " + gigabytes(process[1]) + (limit > 0 ? " / " + gigabytes(limit) : "")
                            + (machine == null ? "" : " | 母機可用記憶體 " + gigabytes(machine[0]) + " / " + gigabytes(machine[1])));
                    }
                    if (settings.flag("monitor-cpus", true) && load.sample()) {
                        log.line("母機各 CPU 忙碌% " + java.util.Arrays.toString(load.busy).replace(",", "")
                            + (load.interrupts == null ? "" : " | 中斷/秒 " + java.util.Arrays.toString(load.interrupts).replace(",", "")));
                    }
                } else if (!paused) {
                    paused = true;
                    log.line("已依 " + Settings.FILE + " 暫停記錄");
                }
                Thread.sleep(seconds * 1000L);
            } catch (final InterruptedException e) {
                return;
            } catch (final RuntimeException e) { // an unreadable /proc entry must not end the monitor
                try {
                    Thread.sleep(seconds * 1000L);
                } catch (final InterruptedException i) {
                    return;
                }
            }
        }
    }
}
