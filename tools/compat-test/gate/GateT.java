import org.bukkit.*; import org.bukkit.plugin.java.JavaPlugin; import java.util.*; import java.util.concurrent.atomic.*;
/** Eight regions that are always behind (every tick takes 70 ms) on four tick threads; how long the global tick has to wait. */
public class GateT extends JavaPlugin { long last, worst, sum; int n; final AtomicLong regionTicks=new AtomicLong();
  public void onEnable(){ World w=Bukkit.getWorlds().get(0); for(int i=0;i<8;i++){ int cx=i*400; w.addPluginChunkTicket(cx,0,this); Location l=new Location(w,cx*16+8,100,8); Bukkit.getRegionScheduler().runAtFixedRate(this,l,t->{ long e=System.nanoTime()+70_000_000L; long z=0; while(System.nanoTime()<e) z++; regionTicks.incrementAndGet(); },1,1); }
    Bukkit.getGlobalRegionScheduler().runAtFixedRate(this,t->{ long now=System.nanoTime(); if(last!=0&&n>40){ long d=now-last; worst=Math.max(worst,d); sum+=d; } last=now; n++; if(n%50==0) getLogger().info("GATE 全域 tick "+n+" 平均間隔 "+(n>41?sum/(n-41)/1000000:0)+" ms 最久 "+worst/1000000+" ms 區域 tick "+regionTicks.get()); },1,1); }
}
