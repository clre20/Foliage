package s;
import java.util.*; import java.util.concurrent.*; import java.util.concurrent.atomic.*; import org.bukkit.*; import org.bukkit.entity.*; import org.bukkit.plugin.Plugin;
/** Mode 16: plugin code the server calls outside events, tasks and commands never overlaps with the plugin's event handlers. */
class Call {
    static final AtomicReference<String> BUSY = new AtomicReference<>(); static final Map<String, AtomicInteger> RUNS = new ConcurrentSkipListMap<>(), BAD = new ConcurrentSkipListMap<>();
    static void enter(String kind, int ms) {
        RUNS.computeIfAbsent(kind, k -> new AtomicInteger()).incrementAndGet(); boolean mine = BUSY.compareAndSet(null, kind);
        if (!mine) { String o = BUSY.get(); BAD.computeIfAbsent(kind + "+" + o, k -> new AtomicInteger()).incrementAndGet(); }
        Slow.burn(ms); if (mine) BUSY.set(null);
    }
    static class NmsGoal extends net.minecraft.world.entity.ai.goal.Goal { public boolean canUse() { return true; } public boolean requiresUpdateEveryTick() { return true; } public void tick() { enter("nms-goal", 2); } }
    static class Npc extends net.minecraft.world.entity.decoration.ArmorStand { Npc(net.minecraft.world.level.Level l) { super(l, 0, 0, 0); } public void tick() { enter("entity", 2); super.tick(); } }
    static class ApiGoal implements com.destroystokyo.paper.entity.ai.Goal<Mob> { final Plugin p; ApiGoal(Plugin p) { this.p = p; } public boolean shouldActivate() { return true; } public void tick() { enter("api-goal", 2); }
        public com.destroystokyo.paper.entity.ai.GoalKey<Mob> getKey() { return com.destroystokyo.paper.entity.ai.GoalKey.of(Mob.class, new NamespacedKey(p, "x")); } public EnumSet<com.destroystokyo.paper.entity.ai.GoalType> getTypes() { return EnumSet.of(com.destroystokyo.paper.entity.ai.GoalType.UNKNOWN_BEHAVIOR); } }
    static class Map1 extends org.bukkit.map.MapRenderer { public void render(org.bukkit.map.MapView v, org.bukkit.map.MapCanvas c, Player p) { enter("map", 2); c.setPixel(1, 1, (byte) 5); } }
    static class Pop extends org.bukkit.generator.BlockPopulator { @Override public void populate(World w, Random r, Chunk c) { enter("populator", 1); } }
    static void run(Slow s, Plugin load) {
        World w = Bukkit.getWorlds().get(0); int[] xs = {0, 6000, 12000, 18000}; for (int x : xs) w.setChunkForceLoaded(x >> 4, 0, true);
        w.getPopulators().add(new Pop());
        Bukkit.getPluginManager().registerEvent(Slow.Ev.class, new org.bukkit.event.Listener() { }, org.bukkit.event.EventPriority.NORMAL, (l, e) -> enter("event", 6), s);
        Bukkit.getScheduler().runTaskLater(s, () -> {
            Zombie a = w.spawn(new Location(w, 8, 100, 8), Zombie.class); a.setPersistent(true); a.setRemoveWhenFarAway(false); a.getScheduler().run(s, t -> { Bukkit.getMobGoals().removeAllGoals(a); Bukkit.getMobGoals().addGoal(a, 1, new ApiGoal(s)); }, null);
            Zombie b = w.spawn(new Location(w, 6008, 100, 8), Zombie.class); b.setPersistent(true); b.setRemoveWhenFarAway(false); b.getScheduler().run(s, t -> { Bukkit.getMobGoals().removeAllGoals(b); ((org.bukkit.craftbukkit.entity.CraftMob) b).getHandle().getGoalSelector().addGoal(1, new NmsGoal()); }, null);
            var level = ((org.bukkit.craftbukkit.CraftWorld) w).getHandle(); Npc n = new Npc(level); n.setPos(12008, 100, 8); n.setNoGravity(true); level.addFreshEntity(n);
            org.bukkit.map.MapView v = Bukkit.createMap(w); for (var r : new ArrayList<>(v.getRenderers())) v.removeRenderer(r); v.addRenderer(new Map1());
            Bukkit.getRegionScheduler().runAtFixedRate(load, new Location(w, 18008, 100, 8), t -> Bukkit.getPluginManager().callEvent(new Slow.Ev()), 1, 1);
            final AtomicInteger k = new AtomicInteger();
            Bukkit.getRegionScheduler().runAtFixedRate(load, new Location(w, 8, 100, 8), t -> { byte[] out = ((org.bukkit.craftbukkit.map.CraftMapView) v).render(null).buffer; if (out[129] != 5) BAD.computeIfAbsent("map-pixel", x -> new AtomicInteger()).incrementAndGet(); }, 1, 1);
            Bukkit.getRegionScheduler().runAtFixedRate(load, new Location(w, 6008, 100, 8), t -> { CompletableFuture<Integer> f = new CompletableFuture<>(); f.thenApply(i -> { enter("future", 1); return i; }).whenComplete((i, e) -> enter("future2", 1)); f.complete(1);
                int i = k.incrementAndGet(); if (i % 5 == 0) w.getChunkAtAsync(400 + i, 300, true, c -> enter("chunk-async", 1)); }, 1, 1);
        }, 60);
        // objects that belong to an entity of another region, used from a task of the scheduler
        Bukkit.getScheduler().runTaskLater(s, () -> { int ok = 0; StringBuilder err = new StringBuilder(); Location far = new Location(w, 12008, 100, 8);
            Zombie z = w.spawn(far, Zombie.class); z.setRemoveWhenFarAway(false); Villager v = w.spawn(far, Villager.class); net.minecraft.world.entity.Entity nz = ((org.bukkit.craftbukkit.entity.CraftEntity) z).getHandleRaw(), nv = ((org.bukkit.craftbukkit.entity.CraftEntity) v).getHandleRaw();
            w.getBlockAt(far).setType(Material.CHEST); org.bukkit.inventory.Inventory chest = ((org.bukkit.block.Chest) w.getBlockAt(far).getState()).getBlockInventory(); chest.setItem(0, new org.bukkit.inventory.ItemStack(Material.STONE, 3)); org.bukkit.inventory.ItemStack inChest = chest.getItem(0); v.getInventory().setItem(0, new org.bukkit.inventory.ItemStack(Material.WHEAT, 3)); org.bukkit.inventory.ItemStack inVillager = v.getInventory().getItem(0);
            var attr = z.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH); var path = z.getPathfinder(); final boolean[] in = new boolean[1];
            Runnable[] c = {
                () -> { Bukkit.getMobGoals().removeAllGoals(z); Bukkit.getMobGoals().addGoal(z, 3, new ApiGoal(s) { public void tick() { } public EnumSet<com.destroystokyo.paper.entity.ai.GoalType> getTypes() { in[0] = ca.spottedleaf.moonrise.common.util.TickThread.isTickThreadFor(nz); return super.getTypes(); } }); if (!in[0]) throw new IllegalStateException("goals ran elsewhere"); },
                () -> { attr.setBaseValue(33); if (z.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getBaseValue() != 33) throw new IllegalStateException(); }, () -> path.moveTo(far.clone().add(3, 0, 0)), () -> path.stopPathfinding(),
                () -> { inChest.setAmount(7); if (chest.getItem(0).getAmount() != 7) throw new IllegalStateException(); }, () -> { inChest.editMeta(m -> { in[0] = ca.spottedleaf.moonrise.common.util.TickThread.isTickThreadFor(nz); m.setCustomModelData(5); }); if (!in[0] || chest.getItem(0).getItemMeta().getCustomModelData() != 5) throw new IllegalStateException("edit " + in[0]); },
                () -> { inVillager.editMeta(m -> in[0] = ca.spottedleaf.moonrise.common.util.TickThread.isTickThreadFor(nv)); if (!in[0]) throw new IllegalStateException("villager"); }, () -> { org.bukkit.inventory.ItemStack own = new org.bukkit.inventory.ItemStack(Material.STONE); own.setAmount(3); own.add(2); if (own.getAmount() != 5) throw new IllegalStateException(); },
                () -> { ((org.bukkit.inventory.Merchant) v).getRecipeCount(); }, () -> { z.getPersistentDataContainer().set(new NamespacedKey(s, "a"), org.bukkit.persistence.PersistentDataType.INTEGER, 4); if (z.getPersistentDataContainer().get(new NamespacedKey(s, "a"), org.bukkit.persistence.PersistentDataType.INTEGER) != 4) throw new IllegalStateException(); } };
            Zombie near = w.spawn(new Location(w, 8, 100, 8), Zombie.class); var nm = ((org.bukkit.craftbukkit.entity.CraftMob) near).getHandleRaw() instanceof net.minecraft.world.entity.Mob m0 ? m0 : null; final StringBuilder stops = new StringBuilder();
            Runnable[] parts = { () -> nm.getEntityData().isDirty(), () -> nm.getSensing().tick(), () -> nm.getGoalSelector().tick(), () -> nm.getLookControl().tick(), () -> nm.getNavigation().isDone(), () -> ((net.minecraft.server.level.ServerLevel) nm.level()).getWaypointManager().transmitters().contains(nm), () -> nm.getHealth() };
            for (int i = 0; i < parts.length; i++) { final int k = i; near.getScheduler().runDelayed(s, q -> { long before = io.github.clre20.foliage.compat.ParallelTicks.STOPS.sum(); parts[k].run(); stops.append(' ').append(k).append('=').append(io.github.clre20.foliage.compat.ParallelTicks.STOPS.sum() - before); if (k == parts.length - 1) s.getLogger().info("SLOW mode=16 STOPS for own parts:" + stops + " top " + io.github.clre20.foliage.compat.ParallelTicks.topStops(9)); }, null, 2 + i); }
            for (int i = 0; i < c.length; i++) try { c[i].run(); ok++; } catch (Throwable t) { err.append(" #" + i + " " + t); } s.getLogger().info("SLOW mode=16 PARTS ok=" + ok + " of " + c.length + err); }, 300);
        Bukkit.getScheduler().runTaskLater(s, () -> s.getLogger().info("SLOW mode=16 CALL runs=" + RUNS + " overlaps=" + BAD), 600);
    }
}
