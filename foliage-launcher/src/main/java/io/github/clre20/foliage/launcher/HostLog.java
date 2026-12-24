package io.github.clre20.foliage.launcher;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.GZIPOutputStream;

/** logs/host/host.log, packed to logs/host/DATE-N.log.gz at every start and every 10 MB. */
final class HostLog {

    static final Path DIR = Path.of("logs", "host");
    static final Path FILE = DIR.resolve("host.log");
    private static final long MAX_BYTES = 10L << 20;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int keep;
    private boolean failed;

    HostLog(final int keep) {
        this.keep = keep;
        this.rotate();
    }

    void keep(final int keep) {
        this.keep = keep;
    }

    static String now() {
        return LocalDateTime.now().format(TIME);
    }

    synchronized void line(final String text) {
        this.write("[" + now() + "] " + text + "\n");
    }

    synchronized void write(final String text) {
        try {
            if (Files.exists(FILE) && Files.size(FILE) > MAX_BYTES) {
                this.rotate();
            }
            Files.createDirectories(DIR);
            Files.writeString(FILE, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (final IOException e) {
            if (!this.failed) {
                this.failed = true;
                Main.say("無法寫入 " + FILE + "：" + e);
            }
        }
    }

    private static List<Path> packed() throws IOException {
        final List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(DIR, p -> p.getFileName().toString().matches("\\d{4}-\\d\\d-\\d\\d-\\d{1,6}\\.log\\.gz"))) {
            files.forEach(out::add);
        }
        return out;
    }

    private void rotate() {
        try {
            if (!Files.exists(FILE) || Files.size(FILE) == 0) {
                return;
            }
            final LocalDate date = LocalDate.ofInstant(Files.getLastModifiedTime(FILE).toInstant(), ZoneId.systemDefault());
            int n = 1;
            for (final Path file : packed()) {
                final String name = file.getFileName().toString();
                if (name.startsWith(date + "-")) { // one more than the last, also when older ones are gone already
                    n = Math.max(n, Integer.parseInt(name.substring(11, name.length() - 7)) + 1);
                }
            }
            try (InputStream in = Files.newInputStream(FILE);
                 OutputStream out = new GZIPOutputStream(Files.newOutputStream(DIR.resolve(date + "-" + n + ".log.gz"), StandardOpenOption.CREATE_NEW))) {
                in.transferTo(out);
            }
            Files.delete(FILE);
            final List<Path> old = packed();
            old.sort(Comparator.comparingLong(p -> p.toFile().lastModified()));
            for (int i = 0; i < old.size() - this.keep; i++) {
                Files.deleteIfExists(old.get(i));
            }
        } catch (final IOException e) {
            Main.say("無法壓縮舊的 " + FILE + "：" + e);
        }
    }
}
