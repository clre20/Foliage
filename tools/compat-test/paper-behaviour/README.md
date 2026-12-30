# Paper 行為測試

一般 Paper 插件（沒有標示 folia-supported），逐項檢查 Foliage 的行為是否與 Paper 相同，結果以 `VT ...` 印在後台，最後一行是 `VT DONE ok= bad=`。

| 啟動參數 | 內容 | 機器人 |
|---|---|---|
| （無） | 世界、實體、方塊、玩家的所有讀取 API，指令方塊、對話、舊版聊天與登入事件、`/tick`、重載資料包 | `bot1.js <port> 60` |
| `-Dvt.cmd=1` | 原版指令的回傳值（`execute store result`）與先後順序 | 不用 |
| `-Dvt.two=1` | 定位條、存檔、終界珍珠跟著玩家、終界平台、衝刺 tick | `bot2.js <port> 50` |
| `-Dvt.far=1` | 對遠處玩家下指令、片尾 | `bot2.js <port> 60` |
| `-Dvt.ev=1` | 傳送、傳送門、換世界、重生事件（取消、改目的地） | `bot2.js <port> 200` |

需要 `online-mode=false`、ViaVersion 與 ViaBackwards；機器人用 mineflayer 4.39。`/debug`、`/perf` 顯示未註冊是已知限制。
