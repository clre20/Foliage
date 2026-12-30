package c;
import org.bukkit.*; import org.bukkit.entity.*; import org.bukkit.plugin.java.JavaPlugin; import java.util.*;
/** Spawns many entities in one call, like a plugin that puts holograms on every machine of a chunk. */
public class LockC extends JavaPlugin { public int calls; public volatile long worst, sum, n;
  public void onEnable(){ World w=getServer().getWorlds().get(0); getServer().getScheduler().runTaskLater(this,()->{ for(int r=0;r<2;r++){ int cx=600*(r+1); w.setChunkForceLoaded(cx,0,true); getServer().getRegionScheduler().runAtFixedRate(this,w,cx,0,t->{ long s=System.nanoTime(); List<Entity> l=new ArrayList<>(); for(int i=0;i<800;i++) l.add(w.spawn(new Location(w,cx*16+8,150,8),ArmorStand.class,a->{ a.setMarker(true); a.setGravity(false); a.setPersistent(false); })); for(Entity e:l) e.remove(); long d=System.nanoTime()-s; synchronized(this){ sum+=d; n++; worst=Math.max(worst,d); } },20+r*3,10); } },40); }
  public void call(){ calls++; } }
