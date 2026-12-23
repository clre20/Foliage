# 慢區域測試

一般 Paper 插件，在四個相距 6000 格的區域各跑計數，第四個區域每 tick 固定佔用 `-Dslow.ms`（預設 100）毫秒，20 秒後印出每個區域與全域定時任務的 TPS：`SLOW mode=… r0= r1= r2= r3= global=`。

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
