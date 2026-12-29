# villager-hall
在自己的世界 `foliage_hall_test` 放一個村民大廳，比較尋路平行開與關時那個區域的每 tick 時間。要有 `threaded-regions.parallel-pathfinding: true`。

後台指令：`hallt make <村民數>` → 等 60 秒 → `hallt run <每段秒數> <輪數>`（開、關各一段，先等 20 秒再量）→ `hallt clean`（卸載世界，不存檔；資料夾要自己刪）。結果在 log 與 `plugins/HallT/out.txt`。
