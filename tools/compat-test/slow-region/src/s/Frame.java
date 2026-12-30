package s;
import org.bukkit.*; import org.bukkit.block.BlockFace; import org.bukkit.entity.*; import org.bukkit.event.*; import org.bukkit.inventory.ItemStack; import org.bukkit.inventory.meta.MapMeta; import org.bukkit.plugin.Plugin; import org.bukkit.plugin.java.JavaPlugin; import java.util.concurrent.atomic.*;
/** A player looking at framed maps is moved away inside a region that splits right after; needs one bot (farm/afk.js). */
class Frame {
    static void run(JavaPlugin p, Plugin load) {
        World w = Bukkit.getWorlds().get(0); int cx = 1000, cz = 1000; int d = 20; AtomicInteger moves = new AtomicInteger(), splits = new AtomicInteger(), seen = new AtomicInteger(), untracked = new AtomicInteger();
        w.setChunkForceLoaded(cx, cz, true); w.setChunkForceLoaded(cx + d, cz, true); Location a = new Location(w, cx * 16 + 8.5, 101, cz * 16 + 8.5), b = a.clone().add(d * 16, 0, 0);
        Bukkit.getScheduler().runTaskLater(p, () -> { for (Location l : new Location[]{a, b}) { for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) w.getBlockAt(l.clone().add(x, -1, z)).setType(Material.STONE, false);
            for (int i = -4; i <= 4; i++) { w.getBlockAt(l.clone().add(i, 1, 4)).setType(Material.STONE, false); ItemFrame f = w.spawn(w.getBlockAt(l.clone().add(i, 1, 3)).getLocation(), ItemFrame.class, x -> x.setFacingDirection(BlockFace.NORTH, true)); ItemStack m = new ItemStack(Material.FILLED_MAP); MapMeta mm = (MapMeta) m.getItemMeta(); mm.setMapView(Bukkit.createMap(w)); m.setItemMeta(mm); f.setItem(m); } } }, 60);
        Bukkit.getPluginManager().registerEvents(new Listener() { @EventHandler void track(io.papermc.paper.event.player.PlayerTrackEntityEvent e) { if (e.getEntity() instanceof ItemFrame) seen.incrementAndGet(); } @EventHandler void un(io.papermc.paper.event.player.PlayerUntrackEntityEvent e) { if (e.getEntity() instanceof ItemFrame) untracked.incrementAndGet(); }
            @EventHandler void join(org.bukkit.event.player.PlayerJoinEvent e) { Player q = e.getPlayer(); q.setGameMode(GameMode.CREATIVE); q.setViewDistance(2); q.setSimulationDistance(2); q.setSendViewDistance(2); int[] n = {0}; boolean[] two = {true}, first = {true};
                Bukkit.getScheduler().runTaskTimer(p, () -> { if (!q.isOnline()) return; int t = n[0]++ % 120; if (t == 0) w.setChunkForceLoaded(cx + d / 2, cz, true); if (t == 60) w.setChunkForceLoaded(cx + d / 2, cz, false); // the bridge between both places
                    boolean now = Border.region(w, cx << 4, cz << 4) != Border.region(w, (cx + d) << 4, cz << 4); if (now && !two[0]) splits.incrementAndGet(); two[0] = now;
                    if (false) {  } }, 100, 1);
                if (first[0]) { first[0] = false; for (Location l : new Location[]{a, b}) Bukkit.getScheduler().runTaskLater(p, () -> Mover.add(l, l == a ? b : a, moves), 40); }
                Bukkit.getScheduler().runTaskLater(p, () -> q.teleport(a), 80); } }, p);
        int secs = Integer.getInteger("frame.seconds", 240); Bukkit.getScheduler().runTaskLater(p, () -> { p.getLogger().info("FRAME DONE moves=" + moves + " splits=" + splits + " tracked=" + seen + " untracked=" + untracked); p.getLogger().info("SLOW mode=15"); }, secs * 20L);
    }
    /** Moves players on in the entity phase of the region tick, which comes after the tracker. */
    static class Mover extends net.minecraft.world.entity.decoration.ArmorStand {
        final Location from, to; final AtomicInteger moves; int n;
        Mover(Location from, Location to, AtomicInteger moves) { super(net.minecraft.world.entity.EntityTypes.ARMOR_STAND, ((org.bukkit.craftbukkit.CraftWorld) from.getWorld()).getHandle()); this.from = from; this.to = to; this.moves = moves; this.setPos(from.getX(), from.getY(), from.getZ()); this.setNoGravity(true); }
        static void add(Location from, Location to, AtomicInteger moves) { ((org.bukkit.craftbukkit.CraftWorld) from.getWorld()).getHandle().addFreshEntity(new Mover(from, to, moves)); }
        @Override public void tick() { super.tick(); if (++n % 14 != 0) return; for (Player q : from.getWorld().getPlayers()) if (Border.region(from.getWorld(), q.getLocation().getBlockX(), q.getLocation().getBlockZ()) == Border.region(from.getWorld(), from.getBlockX(), from.getBlockZ()) && q.getLocation().distanceSquared(from) < 400) { q.teleport(to); moves.incrementAndGet(); ((net.minecraft.server.level.ServerLevel) this.level()).regioniser.checkSplit(((net.minecraft.server.level.ServerLevel) this.level()).regioniser.getRegionAtUnsynchronised(from.getBlockX() >> 4, from.getBlockZ() >> 4)); } }
    }
}
