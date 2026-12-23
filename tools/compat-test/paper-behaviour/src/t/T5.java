package t;
import java.util.*; import java.util.concurrent.*; import java.util.function.*;
import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.block.data.*; import org.bukkit.entity.*; import org.bukkit.event.*; import org.bukkit.event.entity.*; import org.bukkit.event.player.*; import org.bukkit.util.Vector;
/** Teleport, portal and respawn events, as plugins use them. */
final class T5 implements Listener {
    final VanTest t; Player p; final List<String> log = new CopyOnWriteArrayList<>(); volatile Consumer<Event> hook = e -> { }; World w, n, end;
    T5(VanTest t) { this.t = t; Bukkit.getPluginManager().registerEvents(this, t); w = Bukkit.getWorlds().get(0); n = Bukkit.getWorlds().get(1); end = Bukkit.getWorlds().get(2); }
    void on(Event e, String s) { log.add(s); hook.accept(e); }
    @EventHandler public void a(PlayerTeleportEvent e) { if (!(e instanceof PlayerPortalEvent)) on(e, "TP:" + e.getCause()); }
    @EventHandler public void b(PlayerPortalEvent e) { on(e, "PORTAL:" + e.getCause()); }
    @EventHandler public void c(PlayerChangedWorldEvent e) { on(e, "WORLD:" + e.getFrom().getKey().getKey() + ">" + e.getPlayer().getWorld().getKey().getKey()); }
    @EventHandler public void d(PlayerRespawnEvent e) { on(e, "RESPAWN:" + e.getRespawnReason() + (e.isBedSpawn() ? ":bed" : "") + (e.isAnchorSpawn() ? ":anchor" : "") + (e.isMissingRespawnBlock() ? ":missing" : "")); }
    @EventHandler public void f(com.destroystokyo.paper.event.player.PlayerPostRespawnEvent e) { on(e, "POST"); }
    @EventHandler public void g(EntityPortalEvent e) { on(e, "EPORTAL:" + e.getPortalType()); }
    @EventHandler public void h(EntityTeleportEvent e) { if (e.getEntity() instanceof Item) on(e, "ETP"); }
    @EventHandler public void i(EntityPortalExitEvent e) { on(e, "EEXIT"); }
    @EventHandler public void r(io.papermc.paper.event.entity.EntityPortalReadyEvent e) { on(e, "READY"); }
    @EventHandler public void join(PlayerJoinEvent e) { if (p != null) return; p = e.getPlayer(); p.setGameMode(GameMode.CREATIVE); p.setAllowFlight(true); p.setFlying(true); t.later(40, this::go); }
    int at = 10;
    void step(String name, int wait, Consumer<Event> h, Runnable act, String wantLog, BooleanSupplier ok) { t.res.put(name, "NO ANSWER"); t.later(at, () -> { log.clear(); hook = h; t.test(name, act::run); t.later(wait, () -> { hook = x -> { }; String got = String.join(",", log); boolean good = false; try { good = ok.getAsBoolean(); } catch (Throwable x) { got += " " + x; } t.check(name, good && got.matches(wantLog), "log [" + got + "] want [" + wantLog + "] at " + p.getWorld().getKey().getKey() + p.getLocation().toVector() + " state " + good); }); }); at += wait + 10; }
    Location l(World w, double x, double y, double z) { return new Location(w, x, y, z); } boolean near(Location a) { return p.getWorld() == a.getWorld() && Math.hypot(p.getLocation().getX() - a.getX(), p.getLocation().getZ() - a.getZ()) < 20; }
    boolean cancelled; Object ret;
    void portal(World w, int x, int y, int z) { w.getChunkAt(x >> 4, z >> 4); for (int i = 0; i < 4; i++) for (int j = 0; j < 5; j++) { boolean edge = i == 0 || i == 3 || j == 0 || j == 4; Block b = w.getBlockAt(x + i, y + j, z); b.setType(edge ? Material.OBSIDIAN : Material.NETHER_PORTAL, false); if (!edge) { Orientable o = (Orientable) b.getBlockData(); o.setAxis(Axis.X); b.setBlockData(o, false); } } }
    void go() {
        for (World x : Bukkit.getWorlds()) x.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        Consumer<Event> no = e -> { }; Location far = l(w, 3000, 200, 3000), home = l(w, 0.5, 200, 0.5);
        step("tp home", 40, no, () -> p.teleport(home), "(TP:PLUGIN)?", () -> near(home));
        step("tp far event", 60, no, () -> ret = p.teleport(far), "TP:PLUGIN", () -> near(far) && ret.equals(true));
        step("tp far cancelled", 40, e -> { if (e instanceof PlayerTeleportEvent x) x.setCancelled(true); }, () -> ret = p.teleport(home), "TP:PLUGIN", () -> near(far) && ret.equals(false));
        step("tp far changed", 60, e -> { if (e instanceof PlayerTeleportEvent x) x.setTo(l(w, -2000, 180, 0)); }, () -> p.teleport(home), "TP:PLUGIN", () -> near(l(w, -2000, 180, 0)));
        step("tp command event", 60, no, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "minecraft:tp " + p.getUniqueId() + " 0.5 200 0.5"), "TP:COMMAND", () -> near(home));
        step("tp while riding", 60, no, () -> { Entity c = p.getWorld().spawn(p.getLocation(), org.bukkit.entity.minecart.RideableMinecart.class); c.addPassenger(p); t.check("riding", p.isInsideVehicle(), "not riding"); ret = p.teleport(far); }, "TP:PLUGIN", () -> near(far) && ret.equals(true) && !p.isInsideVehicle());
        step("tp world while riding", 60, no, () -> { Entity c = p.getWorld().spawn(p.getLocation(), org.bukkit.entity.minecart.RideableMinecart.class); c.addPassenger(p); ret = p.teleport(l(n, 5, 100, 5)); }, "TP:PLUGIN,WORLD:overworld>the_nether", () -> near(l(n, 5, 100, 5)) && ret.equals(true));
        step("home again", 60, no, () -> p.teleport(home), "TP:PLUGIN,WORLD:the_nether>overworld", () -> near(home));
        step("tp world events", 60, no, () -> p.teleport(l(end, 80, 100, 80)), "TP:PLUGIN,WORLD:overworld>the_end", () -> near(l(end, 80, 100, 80)));
        step("tp world to nether by event", 60, e -> { if (e instanceof PlayerTeleportEvent x && x.getTo().getWorld() == w) x.setTo(l(n, 5, 100, 5)); }, () -> p.teleport(home), "TP:PLUGIN,WORLD:the_end>the_nether", () -> near(l(n, 5, 100, 5)));
        step("back home", 60, no, () -> p.teleport(home), "TP:PLUGIN,WORLD:the_nether>overworld", () -> near(home));
        step("portal event cancelled", 60, e -> { if (e instanceof PlayerPortalEvent x) x.setCancelled(true); }, () -> { portal(w, 800, 180, 800); p.teleport(l(w, 801.5, 181, 800.5)); }, "TP:PLUGIN,READY,PORTAL:NETHER_PORTAL", () -> near(l(w, 801, 181, 800)));
        step("out 1", 30, no, () -> p.teleport(l(w, 801.5, 190, 803)), ".*", () -> true); step("cooldown 1", 340, no, () -> { }, ".*", () -> true);
        step("portal teleport cancelled", 160, e -> { if (e instanceof PlayerTeleportEvent x && !(e instanceof PlayerPortalEvent) && x.getCause() == PlayerTeleportEvent.TeleportCause.NETHER_PORTAL) x.setCancelled(true); }, () -> p.teleport(l(w, 801.5, 181, 800.5)), "TP:PLUGIN,READY,PORTAL:NETHER_PORTAL,TP:NETHER_PORTAL", () -> near(l(w, 801, 181, 800)) && p.isValid());
        step("out 2", 30, no, () -> p.teleport(l(w, 801.5, 190, 803)), ".*", () -> true); step("cooldown 2", 340, no, () -> { }, ".*", () -> true);
        step("portal may not create", 160, e -> { if (e instanceof PlayerPortalEvent x) { x.setTo(l(n, 3000, 100, 3000)); x.setCanCreatePortal(false); x.setSearchRadius(16); } }, () -> p.teleport(l(w, 801.5, 181, 800.5)), "TP:PLUGIN,READY,PORTAL:NETHER_PORTAL", () -> near(l(w, 801, 181, 800)) && p.isValid());
        step("out 3", 30, no, () -> p.teleport(l(w, 801.5, 190, 803)), ".*", () -> true); step("cooldown 3", 340, no, () -> { }, ".*", () -> true);
        step("portal works", 200, no, () -> p.teleport(l(w, 801.5, 181, 800.5)), "TP:PLUGIN,READY,PORTAL:NETHER_PORTAL,TP:NETHER_PORTAL,WORLD:overworld>the_nether.*", () -> p.getWorld() == n && p.getLocation().distance(l(n, 100, p.getLocation().getY(), 100)) < 30);
        step("item portal", 100, no, () -> { w.setChunkForceLoaded(50, 50, true); Item it = w.dropItem(l(w, 801.5, 181.2, 800.5), new org.bukkit.inventory.ItemStack(Material.DIAMOND)); it.setVelocity(new Vector()); it.setPortalCooldown(0); }, "READY,EPORTAL:NETHER,ETP,EEXIT", () -> n.getEntitiesByClass(Item.class).stream().anyMatch(x -> x.getItemStack().getType() == Material.DIAMOND) || p.getInventory().contains(Material.DIAMOND));
        step("anchor respawn", 100, no, () -> { p.getInventory().clear(); p.setGameMode(GameMode.SURVIVAL); for (int x = -2; x < 3; x++) for (int z = -2; z < 3; z++) { n.getBlockAt(200 + x, 99, 200 + z).setType(Material.STONE, false); for (int y = 100; y < 104; y++) n.getBlockAt(200 + x, y, 200 + z).setType(Material.AIR, false); } Block b = n.getBlockAt(200, 100, 200); b.setType(Material.RESPAWN_ANCHOR); org.bukkit.block.data.type.RespawnAnchor ra = (org.bukkit.block.data.type.RespawnAnchor) b.getBlockData(); ra.setCharges(3); b.setBlockData(ra); p.setRespawnLocation(b.getLocation(), false); t.later(5, () -> p.setHealth(0)); }, "RESPAWN:DEATH:anchor,POST", () -> p.getWorld() == n && p.getLocation().distance(l(n, 200, 100, 200)) < 4 && ((org.bukkit.block.data.type.RespawnAnchor) n.getBlockAt(200, 100, 200).getBlockData()).getCharges() == 2 && !p.isDead());
        step("respawn moved by event", 100, e -> { if (e instanceof PlayerRespawnEvent x) x.setRespawnLocation(l(end, 100.5, 60, 0.5)); }, () -> p.setHealth(0), "RESPAWN:DEATH:anchor,WORLD:the_nether>the_end,POST", () -> p.getWorld() == end && ((org.bukkit.block.data.type.RespawnAnchor) n.getBlockAt(200, 100, 200).getBlockData()).getCharges() == 2);
        step("missing block respawn", 100, no, () -> { n.getBlockAt(200, 100, 200).setType(Material.AIR); p.setHealth(0); }, "RESPAWN:DEATH:missing,WORLD:the_end>overworld,POST", () -> p.getWorld() == w && !p.isDead());
        step("pearl cancelled", 80, e -> { if (e instanceof PlayerTeleportEvent x && x.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL) x.setCancelled(true); }, () -> { p.setInvulnerable(true); Location a = p.getLocation(); a.setPitch(20); ret = a; p.launchProjectile(EnderPearl.class, new Vector(0.9, 0.1, 0)); }, "TP:ENDER_PEARL", () -> p.getLocation().distance((Location) ret) < 3);
        step("pearl", 80, no, () -> { p.launchProjectile(EnderPearl.class, new Vector(0.9, 0.1, 0)); }, "TP:ENDER_PEARL", () -> p.getLocation().distance((Location) ret) > 0.5);
        t.later(at + 10, t::report);
    }
}
