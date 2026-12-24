package f;
import me.mrCookieSlime.Slimefun.api.BlockStorage; import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.block.data.Directional; import org.bukkit.inventory.ItemStack;
/** Slimefun cargo lines: source chest - input node - connectors - manager - connectors - output node - target chest. */
class Sf {
    static void put(Block b, Material m, String id, BlockFace facing, String... kv) { org.bukkit.block.data.BlockData d = m.createBlockData(); if (facing != null && d instanceof Directional x) x.setFacing(facing); b.setBlockData(d, false); BlockStorage.addBlockInfo(b, "id", id, true); BlockStorage.addBlockInfo(b, "owner", "00000000-0000-0000-0000-000000000001"); for (int i = 0; i < kv.length; i += 2) BlockStorage.addBlockInfo(b, kv[i], kv[i + 1]); }
    /** East-west line of the given length starting at the chest; the target chest is at its end. Returns the target. */
    static Block line(Block chest, int length, boolean base) {
        World w = chest.getWorld(); int y = chest.getY(), z = chest.getZ(), x0 = chest.getX(); if (base) for (int x = x0 - 1; x <= x0 + length + 1; x++) { w.getBlockAt(x, y - 1, z).setType(Material.STONE, false); }
        chest.setType(Material.CHEST, false); Chest c = (Chest) chest.getState(); for (int i = 0; i < 27; i++) c.getInventory().setItem(i, new ItemStack(Material.IRON_INGOT, 64));
        Block target = w.getBlockAt(x0 + length, y, z); target.setType(Material.CHEST, false);
        put(chest.getRelative(1, 0, 0), Material.PLAYER_WALL_HEAD, "CARGO_NODE_INPUT", BlockFace.EAST, "frequency", "0", "index", "0", "filter-type", "blacklist", "filter-lore", "true", "filter-durability", "false", "round-robin", "false", "smart-fill", "false");
        put(target.getRelative(-1, 0, 0), Material.PLAYER_WALL_HEAD, "CARGO_NODE_OUTPUT", BlockFace.WEST, "frequency", "0");
        put(w.getBlockAt(x0 + 4, y, z), Material.PLAYER_HEAD, "CARGO_MANAGER", null);
        for (int x = x0 + 8; x < x0 + length - 1; x += 4) put(w.getBlockAt(x, y, z), Material.END_ROD, "CARGO_NODE", null);
        return target;
    }
}
