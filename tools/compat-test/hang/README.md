# hang
卡死後有沒有回溯。需要 Slimefun（main 會放三台電爐並放入物品）；`stuck-plugin` 是關閉時也會卡住的插件（伺服器根目錄有 `hangx` 檔案時）。

1. `ht setup`：三個世界、每個三個地點放箱子、方塊、實體，之後每 tick 更新；另設定玩家、計分板、世界自訂資料。
2. `ht hang <模式>`：`g` 全域 tick 永遠等待、`l` 拿著插件關閉時需要的鎖、`r` 區域無限迴圈、`m` Java 鎖互等、`p` 玩家所在區域、`x` 搭配 stuck-plugin。
3. 伺服器自己結束後重開，`ht check p`（模式 p 用 `pb`）逐項比對。
