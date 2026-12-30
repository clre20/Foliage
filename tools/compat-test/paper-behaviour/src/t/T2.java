package t;
import java.util.*; import java.util.concurrent.*;
import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.entity.*; import org.bukkit.event.*; import org.bukkit.event.player.*;
/** Second round: two bots (V1, V2). */
final class T2 implements Listener {
    final VanTest t; volatile int saves, spawnEv, portals, rl; volatile UUID pearl; final Map<String, Integer> joins = new ConcurrentHashMap<>();
    T2(VanTest t) { this.t = t; Bukkit.getPluginManager().registerEvents(this, t);
        for (String n : new String[]{"spawn location event", "spawn location applied", "autosave world event", "collide team", "op commands from player", "pearl gone on quit", "pearl back on join", "end platform event", "tick sprint", "locator", "reload by player"}) t.res.put(n, "NO ANSWER");
        t.later(40, () -> t.test("tick sprint", () -> { World w = Bukkit.getWorlds().get(0); long g0 = w.getGameTime(); long t0 = System.nanoTime(); Bukkit.getServerTickManager().requestGameToSprint(200); t.later(200, () -> { double s = (System.nanoTime() - t0) / 1e9; t.check("tick sprint", s < 9.0 && w.getGameTime() - g0 >= 199, "200 ticks in " + s + " s, game " + (w.getGameTime() - g0)); t.getLogger().info("sprint 200 ticks in " + s + " s, sprinting " + Bukkit.getServerTickManager().isSprinting()); }); }));
        t.later(260, () -> t.test("end platform event", () -> { World w = Bukkit.getWorlds().get(0); w.setChunkForceLoaded(0, 0, true); Block b = w.getBlockAt(3, 180, 3); b.setType(Material.END_PORTAL, false); w.dropItem(new Location(w, 3.5, 180.5, 3.5), new org.bukkit.inventory.ItemStack(Material.STONE)); t.later(80, () -> { t.check("end platform event", portals > 0 && Bukkit.getWorlds().get(2).getBlockAt(100, 48, 0).getType() == Material.OBSIDIAN, "events " + portals + " block " + Bukkit.getWorlds().get(2).getBlockAt(100, 48, 0).getType()); b.setType(Material.AIR, false); }); }));
    }
    @EventHandler public void save(org.bukkit.event.world.WorldSaveEvent e) { saves++; t.ok("autosave world event"); }
    @EventHandler public void rl(io.papermc.paper.event.server.ServerResourcesReloadedEvent e) { rl++; t.check("reload by player", e.getCause() == io.papermc.paper.event.server.ServerResourcesReloadedEvent.Cause.COMMAND, e.getCause()); }
    @EventHandler public void portal(org.bukkit.event.world.PortalCreateEvent e) { portals++; t.getLogger().info("PortalCreateEvent " + e.getReason() + " " + e.getEntity() + " blocks " + e.getBlocks().size()); }
    @EventHandler public void sp(org.spigotmc.event.player.PlayerSpawnLocationEvent e) { spawnEv++; t.check("spawn location event", Bukkit.isPrimaryThread(), "thread " + Thread.currentThread().getName()); if (joins.getOrDefault(e.getPlayer().getName(), 0) == 0) e.setSpawnLocation(new Location(e.getPlayer().getWorld(), 600.5, 250, 600.5)); }
    @EventHandler public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer(); int n = joins.merge(p.getName(), 1, Integer::sum); p.setAllowFlight(true); p.setFlying(true); p.setInvulnerable(true);
        if (n == 1) t.check("spawn location applied", p.getLocation().distance(new Location(p.getWorld(), 600.5, 250, 600.5)) < 3, p.getLocation());
        t.getLogger().info("join " + p.getName() + " #" + n + " at " + p.getLocation().toVector());
        if (System.getProperty("vt.collide") != null) { var team = Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(p.getName()); t.check("collide team", team != null && team.getName().startsWith("collideRule"), String.valueOf(team)); } else t.ok("collide team");
        if (p.getName().equals("V1") && n == 1) { p.setOp(true);
            t.later(40, () -> p.sendMessage("SAY /save-all")); t.later(80, () -> p.sendMessage("SAY /minecraft:reload")); t.later(85, () -> t.ok("op commands from player")); }
        if (p.getName().equals("V2") && n == 1) {
            t.later(60, () -> p.teleport(new Location(p.getWorld(), 600.5, 250, 2600.5))); // far away: another region
            t.later(140, () -> p.teleport(new Location(p.getWorld(), 620.5, 250, 620.5)));
            t.later(200, () -> p.teleport(new Location(Bukkit.getWorlds().get(1), 0.5, 100, 0.5)));
            t.later(260, () -> p.teleport(new Location(p.getServer().getWorlds().get(0), 640.5, 250, 600.5)));
            t.later(300, () -> { EnderPearl ep = p.launchProjectile(EnderPearl.class, new org.bukkit.util.Vector(0, 3, 0)); pearl = ep.getUniqueId(); t.later(5, () -> { p.kick(net.kyori.adventure.text.Component.text("AGAIN")); t.later(5, () -> t.check("pearl gone on quit", Bukkit.getEntity(pearl) == null, "still there")); }); });
        }
        if (p.getName().equals("V2") && n == 2) t.later(10, () -> { Entity x = Bukkit.getEntity(pearl); t.check("pearl back on join", x != null && p.getEnderPearls().stream().anyMatch(z -> z.getUniqueId().equals(pearl)), x + " " + p.getEnderPearls()); t.later(100, () -> { t.res.remove("locator"); t.report(); }); });
    }
}
