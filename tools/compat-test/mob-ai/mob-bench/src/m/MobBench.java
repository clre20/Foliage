package m;
import java.lang.management.*; import java.util.*; import java.util.concurrent.*; import java.util.concurrent.atomic.*; import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.entity.*; import org.bukkit.plugin.java.JavaPlugin; import org.bukkit.potion.*;
/** Many mobs without players in one fixed place: CPU time of the ticking threads per tick, and how often AI does what. */
public class MobBench extends JavaPlugin {
    static final String SCENE = System.getProperty("mb.scene", "mix"); static final int WARM = Integer.getInteger("mb.warm", 40), SECS = Integer.getInteger("mb.secs", 60); static final double SCALE = Double.parseDouble(System.getProperty("mb.scale", "1"));
    final int cx = Integer.getInteger("mb.x", 200), cz = Integer.getInteger("mb.z", 200); final Random rnd = new Random(42); final List<LivingEntity> mobs = new CopyOnWriteArrayList<>(); final AtomicLong ticks = new AtomicLong();
    static final Object[][] MIX = { {EntityType.ZOMBIE, 40}, {EntityType.SKELETON, 40}, {EntityType.CREEPER, 30}, {EntityType.SPIDER, 30}, {EntityType.ENDERMAN, 15}, {EntityType.WITCH, 15}, {EntityType.PILLAGER, 15}, {EntityType.WOLF, 15}, {EntityType.FOX, 15}, {EntityType.CAT, 15}, {EntityType.BEE, 20}, {EntityType.PARROT, 15}, {EntityType.GOAT, 15}, {EntityType.FROG, 15}, {EntityType.SHEEP, 30}, {EntityType.CHICKEN, 30} };
    static final Object[][] WAR = { {EntityType.ZOMBIE, 150}, {EntityType.VILLAGER, 80}, {EntityType.IRON_GOLEM, 15} };
    static final Object[][] FARM = { {EntityType.COW, 80}, {EntityType.SHEEP, 80}, {EntityType.PIG, 80}, {EntityType.CHICKEN, 80} };
    static final Object[][] HALL = { {EntityType.VILLAGER, 150} };
    static final Object[][] BRAIN = { {EntityType.PIGLIN, 60}, {EntityType.HOGLIN, 30}, {EntityType.AXOLOTL, 30}, {EntityType.GOAT, 30}, {EntityType.FROG, 30}, {EntityType.CAMEL, 20}, {EntityType.ALLAY, 20} };
    static final Object[][] PILE = { {EntityType.ZOMBIE, 150}, {EntityType.SKELETON, 100}, {EntityType.CREEPER, 50}, {EntityType.COW, 50}, {EntityType.IRON_GOLEM, 10} };
    static final int PS = Integer.getInteger("mb.pile", 12);
    Object[][] scene() { return switch (SCENE) { case "war" -> WAR; case "pile" -> PILE; case "farm" -> FARM; case "hall" -> HALL; case "brain" -> BRAIN; default -> MIX; }; }
    @Override public void onEnable() {
        World w = Bukkit.getWorlds().get(0); w.setGameRule(GameRule.DO_MOB_SPAWNING, false); w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false); w.setGameRule(GameRule.MOB_GRIEFING, false); w.setGameRule(GameRule.RANDOM_TICK_SPEED, 0); w.setTime(SCENE.equals("hall") || SCENE.equals("farm") ? 3000 : 14000); w.setStorm(false);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) w.setChunkForceLoaded((cx >> 4) + x, (cz >> 4) + z, true);
        Location c = new Location(w, cx, 100, cz);
        Bukkit.getRegionScheduler().runDelayed(this, c, t -> spawn(w), 100);
        Bukkit.getRegionScheduler().runAtFixedRate(this, c, t -> ticks.incrementAndGet(), 1, 1);
        Thread th = new Thread(this::measure, "MobBench"); th.setDaemon(true); th.start();
    }
    void spawn(World w) {
        boolean pile = SCENE.equals("pile"); if (pile) { w.setGameRule(GameRule.MAX_ENTITY_CRAMMING, 0); for (int x = -1; x <= PS; x++) for (int z = -1; z <= PS; z++) for (int y = 0; y < 6; y++) w.getBlockAt(cx + x, 150 + y, cz + z).setType(y == 0 || x < 0 || z < 0 || x == PS || z == PS ? Material.STONE : Material.AIR, false); }
        for (Object[] o : scene()) for (int i = 0, n = (int) Math.round((Integer) o[1] * SCALE); i < n; i++) {
            int x = cx - 40 + rnd.nextInt(80), z = cz - 40 + rnd.nextInt(80); Block top = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            LivingEntity e = (LivingEntity) w.spawnEntity(pile ? new Location(w, cx + 0.5 + rnd.nextInt(PS), 151, cz + 0.5 + rnd.nextInt(PS)) : top.getLocation().add(0.5, 1, 0.5), (EntityType) o[0]); e.setRemoveWhenFarAway(false); e.setPersistent(true); e.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, -1, 5, false, false)); e.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, -1, 0, false, false)); e.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, -1, 0, false, false));
            if (e instanceof Piglin p) p.setImmuneToZombification(true); if (e instanceof Hoglin h) h.setImmuneToZombification(true); if (e instanceof Ageable a) a.setAdult(); mobs.add(e); }
        if (SCENE.equals("hall")) for (int i = 0; i < 150; i++) { int x = cx - 36 + (i % 15) * 5, z = cz - 30 + (i / 15) * 6; Block b = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).getRelative(0, 1, 0); b.setType(new Material[]{Material.COMPOSTER, Material.LECTERN, Material.BARREL, Material.SMITHING_TABLE, Material.LOOM}[i % 5]);
            Block f = b.getRelative(2, 0, 0); org.bukkit.block.data.type.Bed d = (org.bukkit.block.data.type.Bed) Material.RED_BED.createBlockData(); d.setFacing(BlockFace.SOUTH); d.setPart(org.bukkit.block.data.type.Bed.Part.FOOT); f.setBlockData(d, false); d.setPart(org.bukkit.block.data.type.Bed.Part.HEAD); f.getRelative(0, 0, 1).setBlockData(d, false); if (i == 75) b.getRelative(0, 0, 3).setType(Material.BELL); }
        getLogger().info("MB spawned " + mobs.size());
    }
    static long helpers() { ThreadMXBean b = ManagementFactory.getThreadMXBean(); long s = 0; for (long id : b.getAllThreadIds()) { ThreadInfo i = b.getThreadInfo(id); if (i != null && i.getThreadName().startsWith("Foliage Helper")) { long c = b.getThreadCpuTime(id); if (c > 0) s += c; } } return s; }
    /** Wall time of the busiest region's tick, 15 s average, ms; -1 on Paper. */
    static double wall() { try { return Wall.get(); } catch (Throwable t) { return -1; } }
    static long cpu() { ThreadMXBean b = ManagementFactory.getThreadMXBean(); long s = 0; for (long id : b.getAllThreadIds()) { ThreadInfo i = b.getThreadInfo(id); if (i != null && (i.getThreadName().equals("Server thread") || i.getThreadName().startsWith("Foliage Region Scheduler Thread"))) { long c = b.getThreadCpuTime(id); if (c > 0) s += c; } } return s; }
    void measure() { try { while (mobs.isEmpty()) Thread.sleep(500); Thread.sleep(WARM * 1000L); List<Double> r = new ArrayList<>(); long t0 = 0, c0 = 0; int parts = SECS / 10;
        jdk.jfr.Recording rec = new jdk.jfr.Recording(); rec.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(10)); rec.start(); final long h0 = helpers(), k0 = ticks.get(); double wall = 0;
        for (int i = 0; i < parts; i++) { t0 = ticks.get(); c0 = cpu(); Thread.sleep(10000); r.add((cpu() - c0) / 1e6 / (ticks.get() - t0)); wall += wall() / parts; } final double help = (helpers() - h0) / 1e6 / (ticks.get() - k0);
        rec.stop(); rec.dump(java.nio.file.Path.of("mb.jfr")); double sum = 0; for (double d : r) sum += d; long moved = 0, target = 0, alive = 0; for (LivingEntity e : mobs) if (!e.isDead()) alive++;
        StringBuilder sb = new StringBuilder(); for (double d : r) sb.append(String.format(" %.2f", d));
        getLogger().info(String.format("MB RESULT scene=%s alive=%d cpu/tick=%.2f ms helpers=%.2f wall=%.2f parts:%s", SCENE, alive, sum / r.size(), help, wall, sb)); } catch (Throwable t) { t.printStackTrace(); } }
}
