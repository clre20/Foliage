import java.io.*; import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.command.*; import org.bukkit.entity.*; import org.bukkit.inventory.*; import org.bukkit.inventory.meta.*; import org.bukkit.persistence.*; import org.bukkit.plugin.java.JavaPlugin; import org.bukkit.scoreboard.*;
import me.mrCookieSlime.Slimefun.api.*; import me.mrCookieSlime.Slimefun.api.inventory.*;
public class HangT extends JavaPlugin {
  final Object LOCK=new Object(), M1=new Object(), M2=new Object(); final Map<String,Integer> last=new ConcurrentHashMap<>(); volatile String token; volatile int late; boolean needLock; final int[] XS={8,2008,5000}; final NamespacedKey K=new NamespacedKey("hangt","n");
  int ok,bad; void t(String n, boolean b){ if(b) ok++; else bad++; getLogger().info((b?"OK   ":"WRONG ")+n); }
  File f(String n){ getDataFolder().mkdirs(); return new File(getDataFolder(),n); }
  void write(String n,String s){ try{ Files.writeString(f(n).toPath(),s); }catch(IOException e){ throw new RuntimeException(e);} }
  String read(String n){ try{ return Files.readString(f(n).toPath()); }catch(IOException e){ return ""; } }
  public void onEnable(){ for(World w:Bukkit.getWorlds()) for(int x:XS) for(int i=-1;i<=1;i++) for(int j=-1;j<=1;j++) w.addPluginChunkTicket((x>>4)+i,j,this); }
  public void onDisable(){ if(needLock) synchronized(LOCK){ } StringBuilder s=new StringBuilder(token+"\n"); last.forEach((k,v)->s.append(k+"="+v+"\n")); write("disable.txt",s.toString()); getLogger().info("自己的資料已寫入"); }
  static ItemStack item(String n){ ItemStack i=new ItemStack(Material.PAPER,7); ItemMeta m=i.getItemMeta(); m.setDisplayName(n); i.setItemMeta(m); return i; }
  static final String MACHINE="ELECTRIC_FURNACE_2";
  void setup(){ token="HT"+Long.toHexString(System.nanoTime()); write("token.txt",token);
    for(World w:Bukkit.getWorlds()) for(int x:XS){ Location l=new Location(w,x,100,8); Block b=l.getBlock(); b.setType(Material.CHEST); ((Chest)b.getState()).getInventory().setItem(3,item(token)); w.getBlockAt(x,101,8).setType(Material.DIAMOND_BLOCK);
      String key=w.getName()+","+x; ArmorStand a=w.spawn(l.clone().add(3,0,0),ArmorStand.class,s->{ s.setGravity(false); s.setCustomName(token); s.setPersistent(true); });
      a.getScheduler().runAtFixedRate(this,k->{ int n=last.merge(key,1,Integer::sum); a.getPersistentDataContainer().set(K,PersistentDataType.INTEGER,n); Block c=w.getBlockAt(x,102,8); if(n%2==0) c.setType(Material.EMERALD_BLOCK); else c.setType(Material.GOLD_BLOCK); },null,1,1); }
    World w=Bukkit.getWorlds().get(0); w.getPersistentDataContainer().set(K,PersistentDataType.STRING,token); w.setTime(1234);
    for(int x:XS){ Block m=w.getBlockAt(x+1,100,8); m.setType(Material.FURNACE); BlockStorage.addBlockInfo(m,"id",MACHINE,true); BlockStorage.addBlockInfo(m,"ht",token,false); BlockMenu bm=BlockStorage.getInventory(m); getLogger().info("黏液機器選單 "+(bm!=null)); if(bm!=null) bm.replaceExistingItem(19,item(token)); }
    Scoreboard sb=Bukkit.getScoreboardManager().getMainScoreboard(); Objective o=sb.getObjective("ht"); if(o==null) o=sb.registerNewObjective("ht",Criteria.DUMMY,"ht"); o.getScore(token).setScore(42);
    for(Player p:Bukkit.getOnlinePlayers()){ p.getInventory().setItem(20,item(token)); p.getEnderChest().setItem(5,item(token)); p.setLevel(33); getLogger().info("玩家 "+p.getName()+" 已設定"); }
    getLogger().info("SETUP "+token); }
  void sleepForever(){ while(true) try{ Thread.sleep(100000); }catch(InterruptedException e){ throw new RuntimeException("interrupted"); } }
  void hang(String m){ getLogger().info("HANG "+m); World w=Bukkit.getWorlds().get(0); Location r=new Location(w,2008,100,8);
    switch(m){ case "g","x"-> new CompletableFuture<Void>().join();
      case "l"-> { needLock=true; synchronized(LOCK){ sleepForever(); } }
      case "r"-> Bukkit.getRegionScheduler().run(this,r,k->{ long z=0; while(z>=0) z=(z+1)&0xffffff; });
      case "m"-> { Bukkit.getRegionScheduler().run(this,r,k->{ synchronized(M1){ nap(); synchronized(M2){ } } }); new Thread(()->{ synchronized(M2){ nap(); synchronized(M1){ } } }).start(); }
      case "p"-> { Player p=Bukkit.getOnlinePlayers().iterator().next(); p.getScheduler().run(this,k->{ p.getInventory().setItem(21,item(token+"B")); new CompletableFuture<Void>().join(); },null); } } }
  static void nap(){ try{ Thread.sleep(300);}catch(Exception e){} }
  boolean playerHas(String s){ boolean[] r={false}; for(File d:new File[]{new File("world/players/data"),new File("world/playerdata")}){ File[] fs=d.listFiles((a,n)->n.endsWith(".dat")); if(fs!=null) for(File x:fs) try(InputStream in=new java.util.zip.GZIPInputStream(new FileInputStream(x))){ String c=new String(in.readAllBytes(),"ISO-8859-1"); if(c.split(java.util.regex.Pattern.quote(s),-1).length>2||(s.endsWith("B")&&c.contains(s))) r[0]=true; }catch(IOException e){} } return r[0]; }
  void check(boolean player, boolean b){ String tk=read("token.txt").strip(); Map<String,Integer> m=new HashMap<>(); String[] d=read("disable.txt").split("\n"); for(int i=1;i<d.length;i++) m.put(d[i].split("=")[0],Integer.parseInt(d[i].split("=")[1]));
    t("插件自己的資料 "+m.size()+" 筆",d[0].equals(tk)&&m.size()==9);
    for(World w:Bukkit.getWorlds()) for(int x:XS){ String key=w.getName()+","+x; int want=m.getOrDefault(key,-1); Block c=w.getBlockAt(x,100,8); boolean chest=c.getState() instanceof Chest h&&h.getInventory().getItem(3)!=null&&h.getInventory().getItem(3).getItemMeta().getDisplayName().equals(tk);
      int n=-2; for(Entity e:w.getChunkAt((x+3)>>4,0).getEntities()) if(tk.equals(e.getCustomName())) n=e.getPersistentDataContainer().getOrDefault(K,PersistentDataType.INTEGER,-3);
      Material mt=w.getBlockAt(x,102,8).getType(); t(key+" 箱子、方塊、實體（"+n+"/"+want+"）",chest&&w.getBlockAt(x,101,8).getType()==Material.DIAMOND_BLOCK&&n==want&&mt==(want%2==0?Material.EMERALD_BLOCK:Material.GOLD_BLOCK)); }
    World w=Bukkit.getWorlds().get(0); t("世界自訂資料",tk.equals(w.getPersistentDataContainer().get(K,PersistentDataType.STRING)));
    for(int x:XS){ Block q=w.getBlockAt(x+1,100,8); BlockMenu bm=BlockStorage.getInventory(q); ItemStack it=bm==null?null:bm.getItemInSlot(19); t("黏液科技機器 "+x+"（方塊資料、機器內物品）",MACHINE.equals(BlockStorage.checkID(q))&&tk.equals(BlockStorage.getLocationInfo(q.getLocation(),"ht"))&&it!=null&&it.getAmount()==7&&it.getItemMeta().getDisplayName().equals(tk)); }
    Objective o=Bukkit.getScoreboardManager().getMainScoreboard().getObjective("ht"); t("計分板",o!=null&&o.getScore(tk).getScore()==42);
    if(player) t("玩家背包與終界箱",playerHas(tk)); if(b) t("玩家在卡住那一刻拿到的物品",playerHas(tk+"B")); getLogger().info("CHECK 對 "+ok+" 錯 "+bad); }
  public boolean onCommand(CommandSender s, Command c, String l, String[] a){ switch(a[0]){ case "setup"->setup(); case "hang"->Bukkit.getScheduler().runTask(this,()->hang(a[1])); case "check"->check(a.length>1&&a[1].contains("p"),a.length>1&&a[1].contains("b")); } return true; }
}
