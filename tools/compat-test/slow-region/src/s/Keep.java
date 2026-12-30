package s;
import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.entity.*; import org.bukkit.inventory.ItemStack; import org.bukkit.plugin.java.JavaPlugin; import java.util.*;
/** Persistence with touching shells: every round checks what the last one wrote, then writes new values, unloads half of the spots, saves; the server is killed after "KEEP READY". */
class Keep {
    static List<int[]> spots() { List<int[]> l = new ArrayList<>(); Random r = new Random(7); int x = 2000, z; for (int i = 0; i < 10; i++) { z = 2000; for (int j = 0; j < 6; j++) { l.add(new int[]{x, z}); z += 12 + r.nextInt(9); } x += 12 + r.nextInt(9); } return l; }
    static void run(JavaPlugin p, int round) {
        World w = Bukkit.getWorlds().get(0); List<int[]> s = spots(); for (int[] c : s) w.setChunkForceLoaded(c[0], c[1], true);
        Bukkit.getScheduler().runTaskLater(p, () -> { int bad = 0; StringBuilder why = new StringBuilder();
            for (int[] c : s) { int bx = c[0] * 16 + 5, bz = c[1] * 16 + 5;
                if (round > 0) { Block b = w.getBlockAt(bx, 100, bz); String e = null; if (!(b.getState() instanceof Chest ch)) e = "no chest"; else { ItemStack it = ch.getInventory().getItem(3); if (it == null || it.getAmount() != round) e = "item " + it; } if (w.getBlockAt(bx + 1, 100, bz).getType() != mat(round)) e = "block " + w.getBlockAt(bx + 1, 100, bz).getType();
                    int stands = 0; for (Entity en : w.getChunkAt(c[0], c[1]).getEntities()) if (en instanceof ArmorStand && ("k" + round).equals(en.getCustomName())) stands++; if (stands != 1) e = "stands " + stands; if (e != null) { bad++; why.append(" [").append(c[0]).append(',').append(c[1]).append(' ').append(e).append(']'); } } }
            var rz = ((org.bukkit.craftbukkit.CraftWorld) w).getHandle().regioniser; Set<Object> regs = new HashSet<>(); for (int[] c : s) regs.add(rz.getRegionAtUnsynchronised(c[0], c[1]));
            p.getLogger().info("KEEP round " + round + " checked=" + (round > 0 ? s.size() : 0) + " bad=" + bad + " regions=" + regs.size() + " " + why + " " + rz.validate());
            int next = round + 1; for (int[] c : s) { int bx = c[0] * 16 + 5, bz = c[1] * 16 + 5; Block b = w.getBlockAt(bx, 100, bz); b.setType(Material.CHEST); Chest ch = (Chest) b.getState(); ch.getInventory().setItem(3, new ItemStack(Material.DIAMOND, next)); w.getBlockAt(bx + 1, 100, bz).setType(mat(next)); w.getBlockAt(bx + 2, 100, bz).setType(next % 2 == 0 ? Material.LECTERN : Material.COMPOSTER);
                for (Entity en : w.getChunkAt(c[0], c[1]).getEntities()) if (en instanceof ArmorStand) en.remove(); w.spawn(new Location(w, bx + 0.5, 103, bz + 2.5), ArmorStand.class, a -> { a.setGravity(false); a.setCustomName("k" + next); }); }
            Random r = new Random(round); for (int[] c : s) if (r.nextBoolean()) w.setChunkForceLoaded(c[0], c[1], false);
            Bukkit.getScheduler().runTaskLater(p, () -> { int loaded = 0; for (int[] c : s) if (w.isChunkLoaded(c[0], c[1])) loaded++; final int l = loaded; Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "save-all flush"); Bukkit.getScheduler().runTaskLater(p, () -> { p.getLogger().info("KEEP READY round " + round + " still loaded " + l + " " + rz.validate()); p.getLogger().info("SLOW mode=11"); }, 60); }, 500);
        }, 120);
    }
    static Material mat(int r) { return new Material[]{Material.STONE, Material.GOLD_BLOCK, Material.IRON_BLOCK, Material.EMERALD_BLOCK, Material.LAPIS_BLOCK}[r % 5]; }
}
