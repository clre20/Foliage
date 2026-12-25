import org.bukkit.*; import org.bukkit.plugin.java.JavaPlugin; import java.util.*; import java.util.concurrent.atomic.*;
/** Wakes far chunks that nothing keeps loaded, from the global tick, like a player joining whose spawn ticket ran out. */
public class TickingT extends JavaPlugin { public void onEnable(){ var w=((org.bukkit.craftbukkit.CraftWorld)Bukkit.getWorlds().get(0)).getHandle(); AtomicInteger done=new AtomicInteger(); int n=20;
  Bukkit.getScheduler().runTaskLater(this,()->{ for(int i=0;i<n;i++) w.moonrise$getChunkTaskScheduler().scheduleTickingState(1000+i*200+i%2,501,net.minecraft.server.level.FullChunkStatus.ENTITY_TICKING,true,ca.spottedleaf.concurrentutil.util.Priority.HIGHER,c->done.incrementAndGet()); },60);
  Bukkit.getScheduler().runTaskTimer(this,()->getLogger().info("TICKING 完成 "+done.get()+" / "+n),260,200); } }
