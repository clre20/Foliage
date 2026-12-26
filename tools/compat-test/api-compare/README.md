# 整個 Bukkit API 和 Paper 逐項比對

`Gen.java` 讀 API 的類別，把每個方法（約 3,650 個）展開成一個呼叫，參數盡量放在另一個區域或另一個世界；
`Fuzz.java` 逐一執行並記下結果（回傳的種類或例外訊息）。

1. 產生：`java -Dout=src -cp <Paper 的所有函式庫> Gen.java`，加 `-Drefl=1` 會改用反射呼叫（像 CMI 這類插件）。
2. 把 `src` 和 `Fuzz.java`、`plugin.yml` 一起編譯成插件，用平坦世界開服，任何一個玩家進服就開始。
3. 四輪：排程任務（遠處、別的世界）、玩家所在區域（遠處、別的世界）。加 `-Dfz.tp=1` 則是每次先傳送玩家，馬上再呼叫。
   加 `-Dfz.ev=1` 則是每個呼叫都放進事件處理器裡執行（事件裡的傳送晚一點才到，所以「剛傳送完」的項目會多幾個不同）。
   加 `-Dfz.async=1` 則是在背景執行緒呼叫（準備工作仍在主執行緒，只跑一輪），`-Dfz.from=<數字>` 從第幾個開始，方便分段。
   `plugin.yml` 加上 `folia-supported: true` 再跑一次：標示支援 Folia 的插件走的是另一條路。
4. 後台出現 `TWOARG 完成 FUZZ` 後，比對 `result.txt`：`python3 compare.py Paper的結果 Foliage的結果 [Paper 的第二次結果]`。
   給第二次的 Paper 結果，會排除本來就隨機的項目（動物花色之類）。

正常的差異：`Server.getRegionTPS`（Paper 沒有這個方法）、不同世界的 `Location.distance`（Foliage 回傳最大值，見 `RegionContext.distance`）。

`GenInternals.java` 對伺服器內部方法（`ServerLevel`、`Entity`、`ServerPlayer`、`LevelChunk` 等約 2,200 個，WorldEdit 這類插件直接使用的）做同樣的事，
用法相同，編譯時同樣搭配 `Fuzz.java`；加 `-Dfz.only=<正規表示式>` 可以只跑一部分。
內部方法在背景執行緒呼叫時，只剩核心自己用的資料不能讀（`getBlockTicks`、`getFluidTicks`、`getPathTypeCache`、`tickBlockEntities` 等 11 個），因為它們分屬各區域。
