import org.bukkit.*; import org.bukkit.block.*; import org.bukkit.plugin.java.JavaPlugin; import org.bukkit.block.sign.Side;
/** What plugins do in async tasks: Paper lets them, so the result has to be there on Foliage too. */
public class AsyncT extends JavaPlugin { int ok,bad; void t(String n, boolean b){ if(b) ok++; else bad++; getLogger().info((b?"OK   ":"WRONG ")+n); }
  public void onEnable(){ World w=Bukkit.getWorlds().get(0); int[] xs={8,3008}; for(int x:xs) w.addPluginChunkTicket(x>>4,0,this);
    Bukkit.getScheduler().runTaskLater(this,()->{ for(int x:xs){ w.getBlockAt(x,100,8).setType(Material.OAK_SIGN); w.getBlockAt(x,102,8).setType(Material.CHEST); }
      Sign[] s=new Sign[2]; for(int i=0;i<2;i++) s[i]=(Sign)w.getBlockAt(xs[i],100,8).getState();
      Bukkit.getScheduler().runTaskAsynchronously(this,()->{ try{ for(int i=0;i<2;i++){ s[i].getSide(Side.FRONT).setLine(1,"hi"+i); t("update 回傳 "+xs[i],s[i].update()); }
          t("世界底部以下（未載入）",w.getBlockAt(40000,-200,8).getType()==Material.VOID_AIR); t("getTPS",Bukkit.getTPS().length==3); t("getChunkAt 已載入",w.getChunkAt(187,0,true).getX()==187); long a=System.nanoTime(); Chunk far=w.getChunkAt(900,900); t("getChunkAt 未載入（"+(System.nanoTime()-a)/1000000+" ms）",far.getX()==900); w.setBiome(8,100,8,org.bukkit.block.Biome.DESERT); w.refreshChunk(0,0); t("最高方塊",w.getHighestBlockYAt(8,8)==102);
        }catch(Throwable x){ bad++; x.printStackTrace(); } }); },40);
    Bukkit.getScheduler().runTaskLater(this,()->{ for(int i=0;i<2;i++) t("告示牌文字已寫入 "+xs[i],((Sign)w.getBlockAt(xs[i],100,8).getState()).getSide(Side.FRONT).getLine(1).equals("hi"+i)); t("世界底部以下（未載入，主執行緒）",w.getBlockAt(41000,-200,8).getType()==Material.VOID_AIR); t("生態域",w.getBiome(8,100,8)==org.bukkit.block.Biome.DESERT); getLogger().info("ASYNC 對 "+ok+" 錯 "+bad); },160); } }
