package s;
import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.entity.*; import org.bukkit.plugin.java.JavaPlugin; import java.util.*; import java.util.concurrent.atomic.*;
/** Two regions as close as they get, with every kind of mob, beacons and conduits at the edges: nothing may throw, mobs must not hit an invisible wall, plugin searches see both sides. */
class Border {
    static final int N = 3, Y = 150; // pairs: 0 and 1 all mobs, 2 calm (conduit, beacon, cows, a moving minecart line)
    static Object region(World w, int x, int z) { return ((org.bukkit.craftbukkit.CraftWorld) w).getHandle().regioniser.getRegionAtUnsynchronised(x >> 4, z >> 4); }
    static void run(JavaPlugin p) {
        World w = Bukkit.getWorlds().get(0); w.setDifficulty(Difficulty.HARD); w.setTime(18000); int d = Integer.getInteger("border.dist", 12); int ax = 30000;
        for (int k = 0; k < N; k++) for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) { int z = (30000 + k * 3000) >> 4; w.setChunkForceLoaded((ax >> 4) - i, z + j, true); w.setChunkForceLoaded((ax >> 4) + d + i, z + j, true); }
        Bukkit.getScheduler().runTaskLater(p, () -> { StringBuilder sb = new StringBuilder(); int kinds = 0;
            for (int k = 0; k < N; k++) { int z = 30000 + k * 3000; z = z >> 4 << 4; int bx = (ax >> 4 << 4) + d * 16; sb.append(region(w, ax, z) == region(w, bx, z) ? " same" : " two");
                for (int side = 0; side < 2; side++) { int x0 = side == 0 ? (ax >> 4 << 4) : bx; int from = side == 0 ? x0 - 16 : x0 - 32, to = side == 0 ? x0 + 47 : x0 + 31; // out to the last loaded chunk on the side of the other region
                    for (int x = from; x <= to; x++) for (int zz = z; zz < z + 32; zz++) w.getBlockAt(x, Y, zz).setType(Material.STONE, false);
                    int cx = side == 0 ? x0 + 8 : x0 + 8; Location at = new Location(w, cx, Y + 1, z + 8);
                    if (k < 2) { kinds = 0; for (EntityType t : EntityType.values()) { if (!t.isSpawnable() || !t.isAlive() || t == EntityType.PLAYER || t == EntityType.ENDER_DRAGON || t == EntityType.MANNEQUIN) continue; if (k == 0 && (t == EntityType.WITHER || t == EntityType.WARDEN)) continue; kinds++; for (int n = 0; n < (t == EntityType.WITHER || t == EntityType.WARDEN ? 1 : 3); n++) try { w.spawnEntity(at.clone().add(n * 2 - 4, 0, (kinds % 14)), t, false); } catch (IllegalArgumentException ex) { kinds--; break; } } }
                    else { for (int n = 0; n < 20; n++) w.spawnEntity(at, EntityType.COW, false); beacon(w, cx + 4, Y + 1, z + 20); conduit(w, cx + 4, Y + 14, z + 8); }
                } }
            p.getLogger().info("BORDER built kinds=" + kinds + sb); }, 100);
        // plugin searches from inside one region over the other one; Paper sees the cows of both sides
        AtomicInteger bad = new AtomicInteger(), n = new AtomicInteger(); AtomicInteger[] walked = {new AtomicInteger(), new AtomicInteger()}; int z2 = (30000 + 2 * 3000) >> 4 << 4; Location mid = new Location(w, ax, Y + 1, z2 + 8);
        Bukkit.getScheduler().runTaskLater(p, () -> { Bukkit.getRegionScheduler().runAtFixedRate(p, mid, t -> { long c = w.getNearbyEntities(mid, 260, 60, 60).stream().filter(e -> e instanceof Cow).count(); n.incrementAndGet(); if (c != 40) { if (bad.getAndIncrement() < 3) p.getLogger().info("BORDER search saw " + c + " of 40 cows"); } }, 1, 20);
            // a cow walked over the last ticking chunk border must not be stopped before the loaded area ends
            for (int side = 0; side < 2; side++) { final int s = side; int x0 = side == 0 ? (ax >> 4 << 4) + 6 : (ax >> 4 << 4) + d * 16 + 9; Location l = new Location(w, x0, Y + 1, z2 + 28); w.spawn(l, Pig.class, c -> { c.setAware(false); Bukkit.getRegionScheduler().runAtFixedRate(p, l, t -> { if (!c.isValid()) { t.cancel(); return; } c.setVelocity(new org.bukkit.util.Vector(s == 0 ? 0.4 : -0.4, 0, 0)); walked[s].set((int) Math.abs(c.getLocation().getX() - x0)); }, 1, 1); }); }
        }, 160);
        int secs = Integer.getInteger("border.seconds", 90); int[] tick = new int[1]; for (int s = 10; s <= secs; s += 20) { Bukkit.getScheduler().runTaskLater(p, () -> { StringBuilder sb = new StringBuilder(); for (int k = 0; k < N; k++) { int z = 30000 + k * 3000; sb.append(region(w, ax, z) == region(w, ax + d * 16, z) ? " same" : " two"); } p.getLogger().info("BORDER regions" + sb + " entities=" + w.getEntities().size() + " raises=" + io.github.clre20.foliage.compat.LightCone.RAISES); }, 100 + s * 20L); }
        Bukkit.getScheduler().runTaskLater(p, () -> { p.getLogger().info("BORDER DONE searches=" + n + " wrong=" + bad + " walked=" + walked[0] + "," + walked[1] + " blocks"); p.getLogger().info("SLOW mode=13"); }, 100 + secs * 20L);
    }
    static void beacon(World w, int x, int y, int z) { for (int l = 0; l < 4; l++) for (int i = -4 + l; i <= 4 - l; i++) for (int j = -4 + l; j <= 4 - l; j++) w.getBlockAt(x + i, y + l, z + j).setType(Material.IRON_BLOCK, false); Block b = w.getBlockAt(x, y + 4, z); b.setType(Material.BEACON, false); Beacon s = (Beacon) b.getState(); s.setPrimaryEffect(org.bukkit.potion.PotionEffectType.SPEED); s.update(true, false); }
    static void conduit(World w, int x, int y, int z) { for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) for (int l = -2; l <= 2; l++) { int a = Math.abs(i), b = Math.abs(j), c = Math.abs(l); Block o = w.getBlockAt(x + i, y + l, z + j); if (a <= 1 && b <= 1 && c <= 1) o.setType(Material.WATER, false); else if (i == 0 && Math.max(b, c) == 2 || j == 0 && Math.max(a, c) == 2 || l == 0 && Math.max(a, b) == 2) o.setType(Material.PRISMARINE, false); } w.getBlockAt(x, y, z).setType(Material.CONDUIT, false); }
}
