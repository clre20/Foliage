package b;
import org.bukkit.event.*; import org.bukkit.event.entity.CreatureSpawnEvent; import org.bukkit.plugin.java.JavaPlugin;
/** A listener for spawns, and something other plugins call. */
public class LockB extends JavaPlugin implements Listener { private int inside; public int seen, overlap; public void onEnable(){ getServer().getPluginManager().registerEvents(this,this); }
  private void work(){ if(inside++!=0) overlap++; seen++; inside--; }
  @EventHandler public void spawn(CreatureSpawnEvent e){ work(); } public void call(){ work(); } }
