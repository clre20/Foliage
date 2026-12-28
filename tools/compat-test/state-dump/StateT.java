import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.event.*;
import org.bukkit.inventory.Recipe;
import org.bukkit.permissions.Permission;
import org.bukkit.plugin.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.*;

/** Writes what the plugins have registered, to be compared between Paper and Foliage. */
public final class StateT extends JavaPlugin {
    @Override public boolean onCommand(final CommandSender s, final Command c, final String l, final String[] a) {
        final TreeMap<String, Integer> out = new TreeMap<>();
        add(out, "server", Bukkit.getName() + " " + this.getServer().getName());
        add(out, "folia", found("io.papermc.paper.threadedregions.RegionizedServer"));
        for (final Plugin p : Bukkit.getPluginManager().getPlugins()) add(out, "plugin", p.getName() + " " + p.isEnabled());
        for (final HandlerList h : HandlerList.getHandlerLists()) for (final RegisteredListener r : h.getRegisteredListeners())
            add(out, "handler", r.getPlugin().getName() + " " + eventOf(h) + " " + name(r.getListener().getClass()) + " " + r.getPriority() + " " + r.isIgnoringCancelled());
        for (final Map.Entry<String, Command> e : Bukkit.getCommandMap().getKnownCommands().entrySet())
            add(out, "command", e.getKey() + " " + name(e.getValue().getClass()) + " " + e.getValue().getPermission() + " " + new TreeSet<>(e.getValue().getAliases()));
        for (final Permission p : Bukkit.getPluginManager().getPermissions()) add(out, "permission", p.getName() + " " + p.getDefault() + " " + new TreeMap<>(p.getChildren()));
        for (final Class<?> k : Bukkit.getServicesManager().getKnownServices()) for (final RegisteredServiceProvider<?> r : Bukkit.getServicesManager().getRegistrations(k))
            add(out, "service", k.getName() + " " + r.getPlugin().getName() + " " + name(r.getProvider().getClass()) + " " + r.getPriority());
        for (final Iterator<Recipe> i = Bukkit.recipeIterator(); i.hasNext();) { final Recipe r = i.next(); add(out, "recipe", (r instanceof Keyed k ? k.getKey() + " " : "") + r.getClass().getSimpleName() + " " + r.getResult().getType() + " " + r.getResult().getAmount()); }
        for (final BukkitTask t : Bukkit.getScheduler().getPendingTasks()) add(out, "task", t.getOwner().getName() + " " + (t.isSync() ? "sync " : "async ") + taskOf(t));
        for (final String ch : new TreeSet<>(Bukkit.getMessenger().getIncomingChannels())) add(out, "channel-in", ch);
        for (final String ch : new TreeSet<>(Bukkit.getMessenger().getOutgoingChannels())) add(out, "channel-out", ch);
        for (final World w : Bukkit.getWorlds()) add(out, "world", w.getName() + " " + w.getEnvironment() + " " + w.getDifficulty() + " " + w.getPVP() + " " + w.getSpawnLocation().toVector() + " " + (w.getGenerator() == null ? null : name(w.getGenerator().getClass())) + " " + w.getViewDistance() + " " + w.getSimulationDistance());
        try {
            final Class<?> papi = Class.forName("me.clip.placeholderapi.PlaceholderAPI", true, Bukkit.getPluginManager().getPlugin("PlaceholderAPI").getClass().getClassLoader());
            for (final Object id : (Collection<?>) papi.getMethod("getRegisteredIdentifiers").invoke(null)) add(out, "placeholder", String.valueOf(id));
        } catch (final Throwable t) { add(out, "placeholder", "none " + t); }
        try {
            this.getDataFolder().mkdirs(); final List<String> lines = new ArrayList<>();
            out.forEach((k, n) -> lines.add(n + "\t" + k)); Files.write(this.getDataFolder().toPath().resolve("result.txt"), lines);
        } catch (final Exception e) { e.printStackTrace(); }
        this.getLogger().info("STATE done, " + out.size() + " lines");
        return true;
    }
    private static String found(final String k) { try { Class.forName(k); return "yes"; } catch (final ClassNotFoundException e) { return "no"; } }
    private static void add(final Map<String, Integer> m, final String kind, final String v) { m.merge(kind + "\t" + v, 1, Integer::sum); }
    private static String name(final Class<?> k) { return k.getName().replaceAll("(/0x|\\$\\$Lambda|@).*", "").replaceAll("GeneratedMethodAccessor\\d+", ""); }
    private static final Map<HandlerList, String> EVENTS = new IdentityHashMap<>();
    private static String eventOf(final HandlerList h) {
        for (final RegisteredListener r : h.getRegisteredListeners()) for (final Method m : methods(r.getListener().getClass())) if (m.isAnnotationPresent(EventHandler.class) && m.getParameterCount() == 1) {
            for (Class<?> k = m.getParameterTypes()[0]; k != null && Event.class.isAssignableFrom(k); k = k.getSuperclass()) try {
                final Method g = k.getDeclaredMethod("getHandlerList"); g.setAccessible(true); EVENTS.putIfAbsent((HandlerList) g.invoke(null), k.getSimpleName()); break;
            } catch (final Throwable ignored) { }
        }
        return EVENTS.getOrDefault(h, "?");
    }
    private static Method[] methods(final Class<?> k) { try { return k.getDeclaredMethods(); } catch (final Throwable t) { return new Method[0]; } }
    private static String taskOf(final BukkitTask t) {
        for (Class<?> k = t.getClass(); k != null; k = k.getSuperclass()) for (final Field f : k.getDeclaredFields()) if (f.getName().equals("rTask") || f.getName().equals("cTask")) try {
            f.setAccessible(true); final Object o = f.get(t); if (o != null) return name(o.getClass());
        } catch (final Throwable ignored) { }
        return "?";
    }
}
