import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Asks every class of every plugin for its members, as event registration, Gson and the like do, and lists what fails. */
public final class ScanT extends JavaPlugin {
    @Override public boolean onCommand(final CommandSender s, final Command c, final String l, final String[] a) {
        new Thread(this::scan, "class-scan").start();
        return true;
    }
    private void scan() {
        final List<String> out = new ArrayList<>(); int all = 0;
        for (final Plugin p : Bukkit.getPluginManager().getPlugins()) {
            final ClassLoader cl = p.getClass().getClassLoader();
            try (JarFile jar = new JarFile(Path.of(p.getClass().getProtectionDomain().getCodeSource().getLocation().toURI()).toFile())) {
                for (final JarEntry e : Collections.list(jar.entries())) {
                    final String n = e.getName();
                    if (!n.endsWith(".class") || n.startsWith("META-INF/") || n.endsWith("module-info.class")) continue;
                    all++;
                    try {
                        final Class<?> k = Class.forName(n.substring(0, n.length() - 6).replace('/', '.'), false, cl);
                        k.getDeclaredMethods(); k.getDeclaredFields(); k.getDeclaredConstructors();
                    } catch (final Throwable t) {
                        out.add(p.getName() + "\t" + n + "\t" + t.getClass().getSimpleName() + "\t" + String.valueOf(t.getMessage()).split("\n")[0]);
                    }
                }
            } catch (final Exception e) { out.add(p.getName() + "\t-\t" + e); }
        }
        Collections.sort(out);
        try { this.getDataFolder().mkdirs(); Files.write(this.getDataFolder().toPath().resolve("result.txt"), out); } catch (final Exception e) { e.printStackTrace(); }
        this.getLogger().info("SCAN done, " + all + " classes, " + out.size() + " fail");
    }
}
