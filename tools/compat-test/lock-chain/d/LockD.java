package d;
import org.bukkit.plugin.java.JavaPlugin;
/** A timer task that needs the locks of all three. */
public class LockD extends JavaPlugin { public void onEnable(){ a.LockA x=getPlugin(a.LockA.class); b.LockB y=getPlugin(b.LockB.class); c.LockC z=getPlugin(c.LockC.class);
  getServer().getScheduler().runTaskTimer(this,()->{ x.call(); y.call(); z.call(); },30,1);
  getServer().getScheduler().runTaskTimer(this,()->{ if(z.n>0) getLogger().info(String.format("CHAIN n=%d avg=%.1f ms worst=%.1f ms spawns=%d overlap=%d tps=%.1f",z.n,z.sum/1e6/z.n,z.worst/1e6,x.seen,x.overlap+y.overlap,getServer().getTPS()[0])); z.worst=0; z.sum=0; z.n=0; },240,200); } }
