import org.bukkit.*; import org.bukkit.plugin.java.JavaPlugin; import org.bukkit.entity.*; import org.bukkit.command.*;
public class C37B extends JavaPlugin { int c; final Object LOCK="c37-lock".intern();
 public boolean onCommand(CommandSender s, Command m, String l, String[] a){ Bukkit.getWorlds().get(0).getEntities().size(); synchronized(LOCK){ c++; } return true; }
 public void onEnable(){ 
  Bukkit.getScheduler().runTaskTimer(this,task->{ if(!(System.getProperties().get("c37.e1") instanceof Entity e1)) return; task.cancel(); long[] d={0,0};
    e1.getScheduler().runAtFixedRate(this,k->{ try{Thread.sleep(35);}catch(Exception x){} long s=System.nanoTime(); Bukkit.dispatchCommand(e1,"c37b"); long u=System.nanoTime()-s; d[0]+=u; d[1]=Math.max(d[1],u); if(c==200){ k.cancel(); getLogger().info("B 做完 200 次，平均 "+d[0]/200000+" us，最久 "+d[1]/1000+" us"); System.getProperties().put("c37.b","1"); } },null,1,1); },1,1); } }
