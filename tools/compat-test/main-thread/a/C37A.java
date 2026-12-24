import java.util.*; import java.util.concurrent.*; import java.util.function.*; import org.bukkit.*; import org.bukkit.plugin.java.JavaPlugin; import org.bukkit.entity.*;
public class C37A extends JavaPlugin {
  static volatile Thread main; static volatile Thread lazy; int ok,bad; void t(String n, boolean b){ if(b) ok++; else bad++; getLogger().info((b?"OK   ":"WRONG ")+n); }
  static Thread main(){ if(lazy==null&&Bukkit.isPrimaryThread()) lazy=Thread.currentThread(); return lazy; }
  static boolean ctx(Thread t){ return t==main(); }
  boolean ne(){ return Thread.currentThread()!=main; }
  static boolean eq(){ return Thread.currentThread().equals(main); }
  <T> T syncJoin(Supplier<T> s){ CompletableFuture<T> f=new CompletableFuture<>(); if(ctx(Thread.currentThread())) f.complete(s.get()); else Bukkit.getScheduler().runTask(this,()->f.complete(s.get())); try{ return f.get(3,TimeUnit.SECONDS);}catch(Exception e){ return null; } }
  public void onLoad(){ }
  public void onEnable(){ main=Thread.currentThread(); World w=Bukkit.getWorlds().get(0); Object LOCK="c37-lock".intern();
    t("enable 時相等", !ne()&&eq()&&ctx(Thread.currentThread())); lazy=null; Object p=new Object(), q=p; t("一般物件比較", p==q);
    for(int x:new int[]{0,130}) for(int i=-1;i<=1;i++) for(int j=-1;j<=1;j++) w.addPluginChunkTicket(x+i,100+j,this);
    int[] n={0};
    Bukkit.getScheduler().runTaskTimer(this,()->{ if(n[0]++<20) { if(ne()||!eq()||!ctx(Thread.currentThread())) n[0]=1000; if(n[0]==20) t("全域任務 20 次都算主執行緒",true); if(n[0]==1000) t("全域任務算主執行緒",false);} },1,1);
    Entity far=(Entity)java.lang.reflect.Proxy.newProxyInstance(getClassLoader(),new Class[]{ArmorStand.class},(px,m,ar)->{ if(m.isDefault()) return java.lang.reflect.InvocationHandler.invokeDefault(px,m,ar); return m.getName().equals("getLocation")?new Location(w,900000,70,900000):m.getName().equals("getWorld")?w:null; });
    Bukkit.getScheduler().runTaskLater(this,()->{ boolean loaded=w.isChunkLoaded(900000>>4,900000>>4); try{ t("讀還沒載入的方塊（API 預設方法）"+loaded, !far.isInBubbleColumn()&&!loaded); }catch(Throwable e){ t("讀還沒載入的方塊 "+e.getMessage(),false);} },25);
    Bukkit.getScheduler().runTaskLater(this,()->t("同步等待自己的工作", "x".equals(syncJoin(()->"x"))),30);
    Bukkit.getScheduler().runTaskAsynchronously(this,()->{ boolean a=ne()&&!eq()&&!ctx(Thread.currentThread()); String r=syncJoin(()->Bukkit.isPrimaryThread()?"y":"n"); Bukkit.getScheduler().runTask(this,()->{ t("非同步執行緒不算主執行緒",a); t("非同步等同步",  "y".equals(r)); }); });
    Bukkit.getScheduler().runTaskLater(this,()->{ ArmorStand e1=w.spawn(new Location(w,5,90,1605),ArmorStand.class,s->s.setGravity(false)), e2=w.spawn(new Location(w,130*16+5,90,1605),ArmorStand.class,s->s.setGravity(false)); System.getProperties().put("c37.e1",e1); System.getProperties().put("c37.e2",e2);
      for(ArmorStand e:new ArmorStand[]{e1,e2}) e.getScheduler().runAtFixedRate(this,k->{ if(e==e1){ if(cnt.incrementAndGet()==1) t("區域執行緒算主執行緒", !ne()&&eq()&&ctx(Thread.currentThread())); } },null,1,1);
      long[] d={0,0}; int[] c={0}; e2.getScheduler().runAtFixedRate(this,k->{ long s=System.nanoTime(); synchronized(LOCK){ try{Thread.sleep(3);}catch(Exception x){} e1.setFireTicks(0); e1.getHealth(); } long u=System.nanoTime()-s; d[0]+=u; d[1]=Math.max(d[1],u); if(++c[0]==200){ k.cancel(); getLogger().info("A 做完 200 次，平均 "+d[0]/200000+" us，最久 "+d[1]/1000+" us"); System.getProperties().put("c37.a","1"); } },null,1,1);
    },40);
    long t0=System.nanoTime(); Thread th=new Thread(()->{ boolean f=false; for(int i=0;i<60&&!f;i++){ try{Thread.sleep(1000);}catch(Exception x){} f=System.getProperties().get("c37.a")!=null&&System.getProperties().get("c37.b")!=null; } t("區域與 Java 鎖互等不會卡死",f); getLogger().info("C36 完成 對 "+ok+" 錯 "+bad); }); th.setDaemon(true); th.start(); }
  static final java.util.concurrent.atomic.AtomicInteger cnt=new java.util.concurrent.atomic.AtomicInteger();
}
