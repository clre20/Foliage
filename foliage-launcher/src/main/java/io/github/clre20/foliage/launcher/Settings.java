package io.github.clre20.foliage.launcher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** config/foliage-launcher.yml: flat keys with one value or a list. Read before any library is available, hence the small parser. */
final class Settings {

    static final Path FILE = Path.of("config", "foliage-launcher.yml");

    /** Every option with its comment, in file order. Missing ones are added to an existing file; values are never changed. */
    private static final Map<String, String> DEFAULTS = new LinkedHashMap<>();

    static {
        DEFAULTS.put("enabled", """
            # 是否啟用內建啟動器。false = 照面板的啟動指令直接開服，下面的設定都不生效（預設）。
            # true  = 先用很小的 Java 啟動，再依下面的設定用最佳化參數開啟真正的伺服器，並記錄母機狀態。
            #         啟用後，面板的啟動指令請用：java -Xmx32m -jar 核心檔名.jar
            #         （面板指令裡的 -D 參數會帶給伺服器；-Xmx、-Xms、-XX 這類參數只影響啟動器自己）
            enabled: false
            """);
        DEFAULTS.put("max-ram-percentage", """
            # Java 堆積最多用容器（或主機）記憶體的百分之幾。auto = 留 3 GB 或 25% 給堆積以外的記憶體（建議）；也可填 10～90。
            # 填太高時，伺服器會因為超過容器上限被直接砍掉（結束碼 137），沒有任何錯誤訊息。
            max-ram-percentage: auto
            """);
        DEFAULTS.put("processors", """
            # 伺服器使用的 CPU 核心數。auto = 依容器的 CPU 額度計算（建議）；也可填數字，不要填母機的總核心數。
            processors: auto
            """);
        DEFAULTS.put("optimized-flags", """
            # 是否加上內建的最佳化參數（G1GC、緊湊物件標頭等）。false = 只用 jvm-args。
            optimized-flags: true
            """);
        DEFAULTS.put("jvm-args", """
            # 自訂的 Java 啟動參數，一行一個。放在內建參數後面，相同的參數以這裡為準。例如：
            # jvm-args:
            #   - -Xms4G
            #   - -Dpaper.playerconnection.keepalive=60
            jvm-args: []
            """);
        DEFAULTS.put("server-args", """
            # 自訂的伺服器參數（放在 jar 後面），一行一個，例如 nogui。面板指令裡 jar 後面的參數也會保留。
            server-args: []
            """);
        DEFAULTS.put("java-path", """
            # 開啟伺服器用的 java 執行檔。留空 = 和啟動器相同。
            java-path: ""
            """);
        DEFAULTS.put("server-jar", """
            # 要啟動的核心檔名（放在根目錄，只接受 .jar 檔名）。留空 = 面板指定的這個核心。換版時不必改面板。
            server-jar: ""
            """);
        DEFAULTS.put("join-uploaded-jar", """
            # 開服前合併分塊上傳的核心：scratch/up/join.txt 內容為「檔名.jar SHA-256」時，把同資料夾的 part.* 依序合併到根目錄。
            join-uploaded-jar: false
            """);
        DEFAULTS.put("monitor", """
            # 是否定時記錄伺服器的執行緒數、記憶體與母機狀態（logs/host/host.log）。可在執行中修改。
            monitor: true
            """);
        DEFAULTS.put("monitor-interval-seconds", """
            # 記錄間隔（秒），最少 10。可在執行中修改。
            monitor-interval-seconds: 60
            """);
        DEFAULTS.put("monitor-cpus", """
            # 每次記錄時多寫一行母機每顆 CPU 的忙碌率與中斷次數，用來找出被其他程式或網卡中斷佔住的 CPU。可在執行中修改。
            monitor-cpus: true
            """);
        DEFAULTS.put("keep-logs", """
            # logs/host 最多保留幾個舊紀錄檔（每次開服或滿 10 MB 會壓縮換檔），超過時刪除最舊的。
            keep-logs: 30
            """);
    }

    private final Map<String, String> values = new HashMap<>();
    private final Map<String, List<String>> lists = new HashMap<>();

    /** Null when there is no file or it cannot be read. */
    static Settings read() {
        try {
            return Files.isRegularFile(FILE) ? parse(Files.readString(FILE, StandardCharsets.UTF_8)) : null;
        } catch (final IOException e) {
            Main.say("讀不到 " + FILE + "，不使用內建啟動器：" + e);
            return null;
        }
    }

    /** Writes the file, or adds the options an older one does not have yet. */
    static void complete(final Settings current) {
        try {
            final StringBuilder add = new StringBuilder();
            if (current == null) {
                if (Files.exists(FILE)) {
                    return;
                }
                Files.createDirectories(FILE.getParent());
                add.append("# Foliage 內建啟動器（預設停用）。修改後重新開服生效，標明「可在執行中修改」的除外。\n");
            }
            for (final Map.Entry<String, String> option : DEFAULTS.entrySet()) {
                if (current == null || !(current.values.containsKey(option.getKey()) || current.lists.containsKey(option.getKey()))) {
                    add.append('\n').append(option.getValue());
                }
            }
            if (!add.isEmpty()) {
                Files.writeString(FILE, add, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
        } catch (final IOException e) {
            Main.say("無法寫入 " + FILE + "：" + e);
        }
    }

    static Settings parse(final String text) {
        final Settings settings = new Settings();
        List<String> list = null;
        for (final String raw : text.replace("\uFEFF", "").split("\\R")) {
            final String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.equals("-") || line.startsWith("- ")) {
                final String item = scalar(line.substring(1));
                if (list != null && !item.isEmpty()) {
                    list.add(item);
                }
                continue;
            }
            list = null;
            final int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            final String key = line.substring(0, colon).strip();
            final String value = line.substring(colon + 1).strip();
            if (value.startsWith("[") && value.contains("]")) {
                final List<String> inline = new ArrayList<>();
                for (final String item : value.substring(1, value.lastIndexOf(']')).split(",")) {
                    if (!scalar(item).isEmpty()) {
                        inline.add(scalar(item));
                    }
                }
                settings.lists.put(key, inline);
            } else if (value.isEmpty() || value.startsWith("#")) {
                settings.lists.put(key, list = new ArrayList<>());
            } else {
                settings.values.put(key, scalar(value));
            }
        }
        return settings;
    }

    private static String scalar(final String raw) {
        final String value = raw.strip();
        if (value.length() >= 2 && (value.charAt(0) == '"' || value.charAt(0) == '\'')) {
            final int end = value.indexOf(value.charAt(0), 1);
            return end < 0 ? value.substring(1) : value.substring(1, end);
        }
        final int comment = value.indexOf(" #");
        return comment < 0 ? value : value.substring(0, comment).strip();
    }

    String text(final String key) {
        return this.values.getOrDefault(key, "");
    }

    List<String> list(final String key) {
        return this.lists.getOrDefault(key, List.of());
    }

    boolean flag(final String key, final boolean def) {
        final String value = this.text(key);
        return value.equalsIgnoreCase("true") || (def && !value.equalsIgnoreCase("false"));
    }

    /** The number, or {@code def} for auto, a missing or an impossible value. */
    double number(final String key, final double min, final double max, final double def) {
        try {
            final double value = Double.parseDouble(this.text(key));
            return value >= min && value <= max ? value : def;
        } catch (final NumberFormatException e) {
            return def;
        }
    }
}
