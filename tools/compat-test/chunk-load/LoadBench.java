import java.util.*; import java.util.concurrent.*; import java.util.concurrent.atomic.*; import org.bukkit.*; import org.bukkit.plugin.java.JavaPlugin;
/** Many new chunks are being generated while players arrive at places that exist. */
public class LoadBench extends JavaPlugin { World w;
  void later(long d, Runnable r){ Bukkit.getScheduler().runTaskLater(this,r,d); }
  public void onEnable(){ w=Bukkit.getWorlds().get(0); long t=System.nanoTime(); List<CompletableFuture<Chunk>> l=new ArrayList<>(); for(int g=0;g<12;g++) for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) l.add(w.getChunkAtAsync(3000+g*60+x,z,true)); 
    CompletableFuture.allOf(l.toArray(new CompletableFuture[0])).thenRun(()->{ getLogger().info("準備好 "+l.size()+" 個區塊 "+(System.nanoTime()-t)/1000000+" ms"); l.clear(); later(20,()->w.save()); later(500,this::test); }); }
  void test(){ int loaded=0; for(int g=0;g<12;g++) if(w.isChunkLoaded(3000+g*60,0)) loaded++; getLogger().info("還載入著的地點 "+loaded); long t=System.nanoTime(); AtomicInteger gen=new AtomicInteger(); int N=900; List<CompletableFuture<Chunk>> n=new ArrayList<>(); for(int i=0;i<N;i++) n.add(w.getChunkAtAsync(-3000+i%30,-3000+i/30,true).whenComplete((c,e)->gen.incrementAndGet()));
    CompletableFuture.allOf(n.toArray(new CompletableFuture[0])).thenRun(()->getLogger().info("BENCH 新地形 "+N+" 個全部完成 "+(System.nanoTime()-t)/1000000+" ms"));
    for(int g=0;g<12;g++){ int gg=g; later(40+g*30,()->{ long s=System.nanoTime(); w.getChunkAtAsync(3000+gg*60,0,true).thenRun(()->getLogger().info("BENCH 地點 "+gg+" 腳下 "+(System.nanoTime()-s)/1000000+" ms（新地形已完成 "+gen.get()+"）")); List<CompletableFuture<Chunk>> m=new ArrayList<>(); for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) m.add(w.getChunkAtAsync(3000+gg*60+x,z,true)); CompletableFuture.allOf(m.toArray(new CompletableFuture[0])).thenRun(()->getLogger().info("BENCH 地點 "+gg+" 周圍 81 個 "+(System.nanoTime()-s)/1000000+" ms")); }); }
    later(1800,()->getLogger().info("BENCH 完")); } }
