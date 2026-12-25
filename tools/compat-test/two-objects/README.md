# 兩個物件在不同區域

插件一次呼叫常常會用到兩個物件，例如 `player.showEntity(plugin, entity)`、`mob.setTarget(player)`、`vehicle.addPassenger(entity)`、
`player.openInventory(別的世界的箱子)`。在 Paper 上兩個物件在哪裡都可以；這個插件檢查 Foliage 也一樣。

- `TwoArg.java`：約 160 種呼叫，各用 5 種情況跑一次：排程任務（遠處、別的世界、旁邊）、玩家指令（遠處、別的世界）。
- 用平坦世界開服，任何一個玩家進服就會開始，結果寫在伺服器資料夾的 `result.txt`，後台會出現 `TWOARG 完成`。
- 在 Paper 和 Foliage 各跑一次，用 `../api-compare/compare.py Paper的結果 Foliage的結果` 比對。

刻意的差異只有一項：`passengerLoc`。遠處的乘客在 Foliage 會立刻移到坐騎旁邊，Paper 則是下一個 tick。
