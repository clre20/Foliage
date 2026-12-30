# 慢區域測試

一般 Paper 插件，在四個相距 6000 格的區域各跑計數，第四個區域每 tick 固定佔用 `-Dslow.ms`（預設 100）毫秒，20 秒後印出每個區域與全域定時任務的 TPS：`SLOW mode=… r0= r1= r2= r3= global=`。

分成兩個插件：`Slow`（一般 Paper 插件）與 `Load`（`folia-supported: true`，只當區域任務的擁有者，讓四個區域真的同時跑）。加 `-Dslow.own=true` 改由 `Slow` 自己擁有，區域任務會拿同一把插件鎖，全部只會跟慢區域一樣快，但 `early`、`order` 仍必須是 0。

| `-Dslow.mode=` | 每 tick 的定時任務 | 應該看到 |
|---|---|---|
| 0 | 不碰任何區域 | r0–r2 與 global 都是 20 |
| 1 | 碰四個區域（含慢的） | r0–r2 20，global 與慢區域相同 |
| 2 | 每秒一次 `World#getEntities` | r0–r2 20 |
| 3 | 碰三個正常區域 | r0–r2 與 global 都是 20 |
| 4 | 區域 tick 裡呼叫 `runTask` | `early=0`（不會在該 tick 結束前執行）、`order=0`（順序不變） |
| 5 | 同一個任務讀同一隻實體兩次 | `early=0`（兩次相同） |
| 6 | 在慢區域旁載入新區塊並放傳送門 | `early=0`、`order=0`（沒有例外、方塊都在） |
| 7 | 區域在事件裡停下全部區域，同時有大量跨區讀取 | `borrows=` 很小（每個任務只借一次） |
| 8 | 光錐：高速實體讓兩個區域合併、停下後拆開（6 輪），再放 200 個 TNT | `fast regions=1`、`calm regions=2`、`errs=0`。要先開 `light-cone.enabled` 並把模擬距離設為 32 |
| 9 | 三個各有 500 隻生物的區域，任務每 tick 輪流讀它們（加 `-Dslow.ms=1`） | r0–r2 接近 20；`early` ÷ `runs` 是任務平均微秒數，`order` 是最久的一次 |
| 10 | 區域切分隨機測試：直接對分區器隨機加入、移除區塊與 tick，逐步檢查規則（`-Dfuzz.n=` 次數） | 每一行 `errors=0`，最後的區域數等於預期值 |
| 11 | 存檔：60 個相鄰但各自獨立的區域寫方塊、箱子與實體，重開後核對（`-Dkeep.round=` 從 0 開始遞增；奇數輪可直接 kill -9） | `KEEP` 行 `lost=0` |
| 12 | 插件用方法參照（`Entity::setCustomName` 等）跨區操作 | `REF ok=7`、`API ok=10`、`ASYNC ok` |
| 13 | 邊界：兩區貼到最近，邊緣放滿所有種類的生物、烽火台、潮湧核心（`-Dborder.dist=` 區塊距離，`-Dborder.seconds=`） | 後台沒有例外；`BORDER DONE … wrong=0`（插件跨區搜尋每次都看到兩邊全部的牛） |
| 14 | 區域 tick 生成實體（登記事件要等插件鎖），同時定時任務在同一區塊生成與移除實體 | `ADD … bad=0 timeouts=0`，後台沒有 `receiving update` |
| 15 | 看著地圖展示框的玩家在區域內被傳走，區域隨即拆開（要 ViaVersion 與假玩家：`node ../farm/afk.js <連接埠> 3 290`） | `FRAME DONE`，`splits` 大於 0，後台沒有 `failed to tick` |
| 16 | 伺服器從事件、排程、指令以外的入口呼叫插件程式碼時，不能和同插件的其他程式碼重疊；屬性、尋路、AI 目標、物品等「屬於別區實體」的物件，操作時要在該區執行 | `PARTS ok=10 of 10`，`STOPS for own parts` 全部為 0，`CALL ... overlaps={}` |
