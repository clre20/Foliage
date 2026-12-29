import java.lang.ref.WeakReference;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.world.*;
import org.bukkit.plugin.java.JavaPlugin;

/** Loads and unloads worlds the way plugins do and checks that nothing of an unloaded world lives on. Runs on Paper too. */
public class UnloadT extends JavaPlugin implements Listener {
    private final int rounds = Integer.getInteger("unload.rounds", 12);
    private final List<WeakReference<Object>> old = new ArrayList<>();
    private Material kept = Material.AIR; // what the last saving round left
    private int round, bad, saves, unloadedSaves;
    private final Set<UUID> gone = new HashSet<>();

    @Override public void onEnable() { getServer().getPluginManager().registerEvents(this, this); Bukkit.getScheduler().runTaskLater(this, this::next, 60); }

    @EventHandler public void save(final WorldSaveEvent e) { saves++; if (gone.contains(e.getWorld().getUID()) && Bukkit.getWorld(e.getWorld().getUID()) != e.getWorld()) { unloadedSaves++; fail("a world is saved after it was unloaded: " + e.getWorld().getName()); } }

    private void fail(final String m) { bad++; getLogger().warning("BAD " + m); }

    private void next() {
        if (round++ >= rounds) { finish(); return; }
        final int r = round; final boolean save = r % 2 == 1; // odd rounds save, the round after them must find the block
        final World w = new WorldCreator("unload_test").type(WorldType.FLAT).generateStructures(false).createWorld();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) w.addPluginChunkTicket(x, z, this);
        for (final int[] c : new int[][] {{5, 5}, {-40, 38}, {30, -45}}) { final Block b = w.getBlockAt(c[0], 100, c[1]); if (b.getType() != kept) fail("round " + r + ": block is " + b.getType() + ", expected " + kept); }
        final Material now = save ? r % 4 == 1 ? Material.GOLD_BLOCK : Material.IRON_BLOCK : Material.DIRT;
        final List<Entity> mobs = new ArrayList<>(); for (int i = 0; i < 40; i++) mobs.add(w.spawnEntity(new Location(w, i % 7 * 5 - 15, -58, i / 7 * 5 - 15), i % 2 == 0 ? EntityType.COW : EntityType.ZOMBIE));
        Bukkit.getScheduler().runTaskLater(this, () -> {
            final int[] lived = mobs.stream().mapToInt(Entity::getTicksLived).toArray(); int moving = 0; for (final int l : lived) if (l > 5) moving++;
            if (moving < 30) fail("round " + r + ": only " + moving + " of 40 mobs tick before the unload");
            final Runnable unload = () -> { for (final int[] c : new int[][] {{5, 5}, {-40, 38}, {30, -45}}) w.getBlockAt(c[0], 100, c[1]).setType(now); if (save) kept = now; w.removePluginChunkTickets(this); final UUID id = w.getUID(); if (!Bukkit.unloadWorld(w, save)) fail("unloadWorld refused"); if (Bukkit.getWorld("unload_test") != null) fail("still listed"); gone.add(id); old.add(new WeakReference<>(w)); };
            final Runnable check = () -> { final int[] at = mobs.stream().mapToInt(Entity::getTicksLived).toArray(); Bukkit.getScheduler().runTaskLater(this, () -> { int ghosts = 0; for (int i = 0; i < at.length; i++) if (mobs.get(i).getTicksLived() != at[i]) ghosts++; if (ghosts != 0) fail("round " + r + ": " + ghosts + " mobs of the unloaded world still tick"); mobs.clear(); next(); }, 25); };
            if (r % 3 == 0) Bukkit.getRegionScheduler().run(this, Bukkit.getWorlds().get(0), 0, 0, t -> { unload.run(); Bukkit.getScheduler().runTaskLater(this, check, 2); }); // from another region's tick
            else { unload.run(); Bukkit.getScheduler().runTaskLater(this, check, 2); }
        }, 30);
    }

    private void finish() {
        Bukkit.getScheduler().runTaskLater(this, () -> { for (int i = 0; i < 4; i++) System.gc(); int alive = 0; for (final WeakReference<Object> o : old) if (o.get() != null) alive++;
            getLogger().info("UNLOAD DONE rounds=" + rounds + " bad=" + bad + " saves=" + saves + " savesOfUnloaded=" + unloadedSaves + " worldsStillInMemory=" + alive + "/" + old.size()); Bukkit.shutdown(); }, Integer.getInteger("unload.wait", 200));
    }
}
