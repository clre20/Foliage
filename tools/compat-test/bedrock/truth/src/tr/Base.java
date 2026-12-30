package tr;
import me.mrCookieSlime.Slimefun.api.BlockStorage; import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.inventory.*; import java.util.*;
/** How much machines around a place work: every 5 s compares all containers and Slimefun menus with the time before. */
class Base {
    static void watch(Truth p, World w, int x, int y, int z, int seconds) {
        Location at = new Location(w, x, y, z); Map<Location, int[]> last = new HashMap<>(); long[] r = new long[6]; Set<Location> active = new HashSet<>(); int[] n = {0};
        Bukkit.getRegionScheduler().runAtFixedRate(p, at, t -> {
            int seen = 0, menus = 0; Set<Location> now = new HashSet<>();
            for (int cx = (x >> 4) - 5; cx <= (x >> 4) + 5; cx++) for (int cz = (z >> 4) - 5; cz <= (z >> 4) + 5; cz++) { if (!w.isChunkLoaded(cx, cz)) continue;
                for (BlockState s : w.getChunkAt(cx, cz).getTileEntities(false)) if (s instanceof Container c) { compare(s.getLocation(), c.getInventory().getContents(), last, r, active); now.add(s.getLocation()); seen++; } }
            BlockStorage st = BlockStorage.getStorage(w); if (st != null) for (Location l : st.getRawStorage().keySet()) if (Math.abs(l.getBlockX() - x) <= 80 && Math.abs(l.getBlockZ() - z) <= 80 && w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4) && BlockStorage.hasInventory(l.getBlock())) { compare(l.clone().add(0.5, 0, 0), BlockStorage.getInventory(l).toInventory().getContents(), last, r, active); menus++; }
            if (++n[0] * 5 > seconds) { t.cancel(); p.getLogger().info("BASE " + x + "," + z + " containers=" + seen + " menus=" + menus + " working=" + active.size() + " slotChanges=" + r[0] + " itemsMoved=" + r[1] + " tps=" + String.format("%.1f", Bukkit.getServer().getRegionTPS(at)[0])); }
        }, 1, 100);
    }
    static void compare(Location k, ItemStack[] c, Map<Location, int[]> last, long[] r, Set<Location> active) {
        int[] a = new int[c.length * 2]; for (int i = 0; i < c.length; i++) if (c[i] != null) { a[2 * i] = c[i].getAmount(); a[2 * i + 1] = c[i].getType().ordinal() + 1; }
        int[] b = last.put(k, a); if (b == null || b.length != a.length) return;
        for (int i = 0; i < a.length; i += 2) if (a[i] != b[i] || a[i + 1] != b[i + 1]) { r[0]++; r[1] += a[i + 1] == b[i + 1] ? Math.abs(a[i] - b[i]) : a[i] + b[i]; active.add(k); }
    }
}
