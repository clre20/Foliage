package t;
import java.util.*; import java.util.concurrent.*;
import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.entity.*; import org.bukkit.event.*; import org.bukkit.event.player.*;
/** An op (V1) uses vanilla commands on a player far away (V2); then the End credits. */
final class T4 implements Listener {
    final VanTest t; Player a, b; volatile PlayerRespawnEvent.RespawnReason why;
    T4(VanTest t) { this.t = t; Bukkit.getPluginManager().registerEvents(this, t); }
    void say(String c) { a.sendMessage("SAY /minecraft:" + c.replace("V2", b.getName())); }
    @EventHandler public void rs(PlayerRespawnEvent e) { why = e.getRespawnReason(); }
    @EventHandler public void join(PlayerJoinEvent e) { Player p = e.getPlayer(); p.setAllowFlight(true); p.setFlying(true); if (p.getName().equals("V1")) { a = p; p.setOp(true); } else { b = p; t.later(20, this::go); } }
    void step(int at, String n, String cmd, java.util.concurrent.Callable<Boolean> c) { t.res.put(n, "NO ANSWER"); t.later(at, () -> say(cmd)); t.later(at + 12, () -> t.test(n, () -> t.check(n, c.call(), "after /" + cmd + ": " + b.getLocation() + " hp " + b.getHealth() + " " + b.getGameMode() + " lvl " + b.getLevel() + " " + b.getActivePotionEffects()))); }
    void go() {
        World w = Bukkit.getWorlds().get(0), end = Bukkit.getWorlds().get(2); b.teleport(new Location(w, 3000.5, 200, 3000.5)); int k = 60;
        step(k += 15, "far effect", "effect give V2 speed 100", () -> b.hasPotionEffect(org.bukkit.potion.PotionEffectType.SPEED));
        step(k += 15, "far give", "give V2 stone 5", () -> b.getInventory().contains(Material.STONE, 5));
        step(k += 15, "far clear", "clear V2", () -> !b.getInventory().contains(Material.STONE));
        step(k += 15, "far gamemode", "gamemode creative V2", () -> b.getGameMode() == GameMode.CREATIVE);
        step(k += 15, "far attribute", "attribute V2 max_health base set 30", () -> b.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue() == 30);
        step(k += 15, "far xp", "xp add V2 7 levels", () -> b.getLevel() == 7);
        step(k += 15, "far xp set", "xp set V2 3 levels", () -> b.getLevel() == 3);
        step(k += 15, "far advancement", "advancement grant V2 only minecraft:story/mine_diamond", () -> b.getAdvancementProgress(Bukkit.getAdvancement(NamespacedKey.minecraft("story/mine_diamond"))).isDone());
        step(k += 15, "far recipe", "recipe give V2 *", () -> b.getDiscoveredRecipes().size() > 100);
        step(k += 15, "far spawnpoint", "spawnpoint V2 0 100 0", () -> b.getRespawnLocation(false) != null);
        step(k += 15, "tp far to me", "tp V2 V1", () -> b.getLocation().distance(a.getLocation()) < 60);
        step(k += 30, "tp me far", "tp V1 5000 200 5000", () -> a.getLocation().distance(new Location(w, 5000, 200, 5000)) < 120);
        step(k += 30, "tp other world", "execute in minecraft:the_end run tp V2 80 90 80", () -> b.getWorld() == end);
        step(k += 30, "rotate far", "rotate V2 90 10", () -> Math.abs(b.getLocation().getYaw() - 90) < 1);
        k += 40; t.res.put("credits", "NO ANSWER"); t.res.put("credits respawn", "NO ANSWER");
        t.later(k, () -> { end.setChunkForceLoaded(5, 5, true); for (int i = 78; i < 83; i++) for (int j = 78; j < 83; j++) { end.getBlockAt(i, 79, j).setType(Material.BEDROCK, false); end.getBlockAt(i, 80, j).setType(Material.END_PORTAL, false); } b.teleport(new Location(end, 80.5, 80.1, 80.5)); });
        t.later(k + 30, () -> t.check("credits", b.hasSeenWinScreen() && ((org.bukkit.craftbukkit.entity.CraftPlayer) b).getHandle().wonGame && b.getWorld() == end, "seen " + b.hasSeenWinScreen() + " " + b.getLocation()));
        t.later(k + 140, () -> { t.check("credits respawn", why == PlayerRespawnEvent.RespawnReason.END_PORTAL && b.getWorld() == w && !((org.bukkit.craftbukkit.entity.CraftPlayer) b).getHandle().wonGame && b.isOnline(), why + " " + b.getLocation()); t.report(); });
    }
}
